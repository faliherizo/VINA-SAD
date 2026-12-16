import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_REGLES_DES_TYPES_DE_PARTENAIRES } from './libelles-regles-des-types-de-partenaires';

export interface Choix {
  readonly identifiant: string;
  readonly libelle: string;
}

export interface Plage {
  readonly jours: readonly string[];
  readonly debut: string;
  readonly fin: string;
}

export interface Regles {
  readonly fonctions: readonly string[];
  readonly renseignements: readonly string[];
  readonly piecesVisibles: readonly Choix[];
  readonly piecesDeposables: readonly Choix[];
  readonly dureeMaximaleDuMandat: number | null;
  /** Le second facteur que le type exige de chaque compte : jamais « aucun » (addenda no 3, Q16; ADR-0234). */
  readonly secondFacteur: string;
  readonly plages: readonly Plage[];
  readonly comptesMaximum: number | null;
  readonly approbationDesServicesDeclares: boolean;
}

export interface Version {
  readonly numero: number;
  readonly par: string;
  readonly le: string;
  readonly motif: string;
  readonly regles: Regles;
}

export interface TypeRegle {
  readonly type: Choix;
  readonly actif: boolean;
  readonly regle: boolean;
  readonly version: Version | null;
  readonly regles: Regles;
}

export interface VueReglesDesTypes {
  readonly types: readonly TypeRegle[];
  readonly fonctions: readonly string[];
  readonly renseignements: readonly string[];
  readonly categoriesDePieces: readonly Choix[];
}

/** La saisie d'un type : ce que la publication enverra. Une limite nulle est « sans limite », cochée comme telle. */
export interface Saisie {
  readonly fonctions: readonly string[];
  readonly renseignements: readonly string[];
  readonly piecesVisibles: readonly string[];
  readonly piecesDeposables: readonly string[];
  readonly duree: number | null;
  readonly comptes: number | null;
  readonly secondFacteur: string;
  readonly approbationDesServicesDeclares: boolean;
  readonly plages: readonly Plage[];
  readonly motif: string;
}

type Liste = 'fonctions' | 'renseignements' | 'piecesVisibles' | 'piecesDeposables';
type Cle = keyof typeof LIBELLES_REGLES_DES_TYPES_DE_PARTENAIRES;

export const JOURS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const;
const PLAGE_PAR_DEFAUT: Plage = { jours: JOURS, debut: '00:00', fin: '23:59' };

/** La clé de libellé d'une valeur codée : « CONFIRMATION_DES_SERVICES » devient « confirmation-des-services ». */
function suffixe(code: string): string {
  return code.toLowerCase().replaceAll('_', '-');
}

/** La saisie qui reprend des règles en vigueur, motif vide. */
export function saisieDe(regles: Regles): Saisie {
  return {
    fonctions: regles.fonctions,
    renseignements: regles.renseignements,
    piecesVisibles: regles.piecesVisibles.map((choix) => choix.identifiant),
    piecesDeposables: regles.piecesDeposables.map((choix) => choix.identifiant),
    duree: regles.dureeMaximaleDuMandat ?? null,
    comptes: regles.comptesMaximum ?? null,
    secondFacteur: regles.secondFacteur,
    approbationDesServicesDeclares: regles.approbationDesServicesDeclares,
    plages: regles.plages,
    motif: '',
  };
}

/**
 * Règles par type de prestataire (critère 8.3, ADR-0141) — l'administration règle, pour chaque type, les fonctions du
 * portail, les renseignements et catégories de pièces que ses partenaires voient, la durée maximale d'un mandat, le
 * second facteur, les plages d'accès, le nombre maximal de comptes et l'approbation des services déclarés, puis publie
 * une version motivée. Un type non réglé est fermé.
 *
 * <p>L'écran ne valide rien lui-même : le serveur refuse ce qui viole une règle (motif absent, règles inchangées,
 * heure mal formée) et son message s'affiche dans la région « Messages ».
 */
@Component({
  selector: 'ts-regles-des-types-de-partenaires',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.regles-des-types-de-partenaires.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.regles-des-types-de-partenaires.precision') }}</p>
      </div>
    </header>

    @if (vue(); as v) {
      <p class="ts-avis ts-avis--information">{{ t('ecran.regles-des-types-de-partenaires.refus-par-defaut') }}</p>

      <div class="ts-champ choix-du-type">
        <label class="ts-champ__intitule" for="type-choisi">{{ t('ecran.regles-des-types-de-partenaires.type') }}</label>
        <select id="type-choisi" class="ts-champ__controle" [value]="choisi() ?? ''"
                (change)="choisir($any($event.target).value)">
          @for (un of v.types; track un.type.identifiant) {
            <option [value]="un.type.identifiant" [selected]="un.type.identifiant === choisi()">{{ libelleDuType(un) }}</option>
          }
        </select>
      </div>

      @if (type(); as courant) {
        @if (saisie(); as s) {
          <section class="ts-carte" aria-labelledby="titre-regles">
            <div class="ts-carte__entete">
              <h2 id="titre-regles">{{ t('ecran.regles-des-types-de-partenaires.regles-du-type', { type: courant.type.libelle }) }}</h2>
            </div>
            <form class="ts-carte__corps" novalidate (submit)="$event.preventDefault(); publier()">
              @if (courant.version; as version) {
                <p class="attenue">
                  {{ t('ecran.regles-des-types-de-partenaires.en-vigueur', { numero: version.numero, par: version.par, le: (version.le | date: 'medium'), motif: version.motif }) }}
                </p>
              } @else {
                <p class="ts-avis ts-avis--avertissement">{{ t('ecran.regles-des-types-de-partenaires.jamais-regle') }}</p>
              }

              <fieldset class="groupe">
                <legend>{{ t('ecran.regles-des-types-de-partenaires.fonctions') }}</legend>
                @for (code of v.fonctions; track code) {
                  <label class="case">
                    <input type="checkbox" [checked]="s.fonctions.includes(code)"
                           (change)="cocher('fonctions', code, $any($event.target).checked)" />
                    <span>{{ libelleDeFonction(code) }}</span>
                  </label>
                }
                @if (s.fonctions.length === 0) {
                  <p class="attenue">{{ t('ecran.regles-des-types-de-partenaires.fonctions.aucune') }}</p>
                }
              </fieldset>

              <fieldset class="groupe">
                <legend>{{ t('ecran.regles-des-types-de-partenaires.renseignements') }}</legend>
                <p class="attenue">{{ t('ecran.regles-des-types-de-partenaires.renseignements.precision') }}</p>
                @for (code of v.renseignements; track code) {
                  <label class="case">
                    <input type="checkbox" [checked]="s.renseignements.includes(code)"
                           (change)="cocher('renseignements', code, $any($event.target).checked)" />
                    <span>{{ libelleDeRenseignement(code) }}</span>
                  </label>
                }
              </fieldset>

              <div class="deux">
                <fieldset class="groupe">
                  <legend>{{ t('ecran.regles-des-types-de-partenaires.pieces-visibles') }}</legend>
                  @for (categorie of v.categoriesDePieces; track categorie.identifiant) {
                    <label class="case">
                      <input type="checkbox" [checked]="s.piecesVisibles.includes(categorie.identifiant)"
                             (change)="cocher('piecesVisibles', categorie.identifiant, $any($event.target).checked)" />
                      <span>{{ categorie.libelle }}</span>
                    </label>
                  } @empty {
                    <p class="attenue">{{ t('ecran.regles-des-types-de-partenaires.aucune-categorie') }}</p>
                  }
                </fieldset>
                <fieldset class="groupe">
                  <legend>{{ t('ecran.regles-des-types-de-partenaires.pieces-deposables') }}</legend>
                  @for (categorie of v.categoriesDePieces; track categorie.identifiant) {
                    <label class="case">
                      <input type="checkbox" [checked]="s.piecesDeposables.includes(categorie.identifiant)"
                             (change)="cocher('piecesDeposables', categorie.identifiant, $any($event.target).checked)" />
                      <span>{{ categorie.libelle }}</span>
                    </label>
                  } @empty {
                    <p class="attenue">{{ t('ecran.regles-des-types-de-partenaires.aucune-categorie') }}</p>
                  }
                </fieldset>
              </div>

              <fieldset class="groupe">
                <legend>{{ t('ecran.regles-des-types-de-partenaires.conditions') }}</legend>
                <div class="deux">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="regle-duree">{{ t('ecran.regles-des-types-de-partenaires.duree') }}</label>
                    <input id="regle-duree" class="ts-champ__controle" type="number" min="1" max="3650" inputmode="numeric"
                           [disabled]="s.duree === null" [value]="s.duree ?? ''"
                           (input)="limiter('duree', $any($event.target).value)" />
                    <label class="case">
                      <input type="checkbox" [checked]="s.duree === null"
                             (change)="sansLimite('duree', $any($event.target).checked)" />
                      <span>{{ t('ecran.regles-des-types-de-partenaires.duree.sans-limite') }}</span>
                    </label>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="regle-comptes">{{ t('ecran.regles-des-types-de-partenaires.comptes') }}</label>
                    <input id="regle-comptes" class="ts-champ__controle" type="number" min="0" max="10000" inputmode="numeric"
                           [disabled]="s.comptes === null" [value]="s.comptes ?? ''"
                           (input)="limiter('comptes', $any($event.target).value)" />
                    <label class="case">
                      <input type="checkbox" [checked]="s.comptes === null"
                             (change)="sansLimite('comptes', $any($event.target).checked)" />
                      <span>{{ t('ecran.regles-des-types-de-partenaires.comptes.sans-limite') }}</span>
                    </label>
                  </div>
                </div>
                <!--
                  Addenda no 3, Q16 (ADR-0234) : tout compte de partenaire exige un second facteur. Le type nomme
                  lequel; il n'y a pas de case pour l'écarter, et une seule valeur existe aujourd'hui.
                -->
                <div class="second-facteur" role="group" aria-labelledby="regle-second-facteur"
                     aria-describedby="regle-second-facteur-aide">
                  <p id="regle-second-facteur" class="ts-champ__intitule">{{ t('ecran.regles-des-types-de-partenaires.second-facteur') }}</p>
                  <p class="second-facteur__valeur">{{ libelleDuSecondFacteur(s.secondFacteur) }}</p>
                  <p id="regle-second-facteur-aide" class="attenue">{{ t('ecran.regles-des-types-de-partenaires.second-facteur.obligatoire') }}</p>
                </div>
                <label class="case">
                  <input type="checkbox" aria-describedby="regle-approbation-aide" [checked]="s.approbationDesServicesDeclares"
                         (change)="basculer('approbationDesServicesDeclares', $any($event.target).checked)" />
                  <span>{{ t('ecran.regles-des-types-de-partenaires.approbation') }}</span>
                </label>
                <p id="regle-approbation-aide" class="attenue">{{ t('ecran.regles-des-types-de-partenaires.approbation.precision') }}</p>
              </fieldset>

              <fieldset class="groupe">
                <legend>{{ t('ecran.regles-des-types-de-partenaires.plages') }}</legend>
                @for (plage of s.plages; track $index; let rang = $index) {
                  <fieldset class="plage">
                    <legend>{{ t('ecran.regles-des-types-de-partenaires.plage', { rang: rang + 1 }) }}</legend>
                    <div class="jours">
                      @for (jour of jours; track jour) {
                        <label class="case">
                          <input type="checkbox" [checked]="plage.jours.includes(jour)"
                                 (change)="cocherLeJour(rang, jour, $any($event.target).checked)" />
                          <span>{{ libelleDuJour(jour) }}</span>
                        </label>
                      }
                    </div>
                    <div class="heures">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'plage-debut-' + rang">{{ t('ecran.regles-des-types-de-partenaires.plage.debut') }}</label>
                        <input class="ts-champ__controle" type="time" [id]="'plage-debut-' + rang" [value]="plage.debut"
                               (change)="heure(rang, 'debut', $any($event.target).value)" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'plage-fin-' + rang">{{ t('ecran.regles-des-types-de-partenaires.plage.fin') }}</label>
                        <input class="ts-champ__controle" type="time" [id]="'plage-fin-' + rang" [value]="plage.fin"
                               (change)="heure(rang, 'fin', $any($event.target).value)" />
                      </div>
                      <button type="button" class="ts-bouton" (click)="retirerLaPlage(rang)">
                        {{ t('ecran.regles-des-types-de-partenaires.plage.retirer', { rang: rang + 1 }) }}
                      </button>
                    </div>
                  </fieldset>
                } @empty {
                  <p class="attenue">{{ t('ecran.regles-des-types-de-partenaires.plages.aucune') }}</p>
                }
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ajouterUnePlage()">{{ t('ecran.regles-des-types-de-partenaires.plage.ajouter') }}</button>
                </div>
              </fieldset>

              <div class="ts-champ motif">
                <label class="ts-champ__intitule" for="regle-motif">{{ t('ecran.regles-des-types-de-partenaires.motif') }}</label>
                <textarea id="regle-motif" class="ts-champ__controle" rows="2" maxlength="500"
                          aria-describedby="regle-motif-aide" [value]="s.motif"
                          (input)="motiver($any($event.target).value)"></textarea>
                <p id="regle-motif-aide" class="attenue">{{ t('ecran.regles-des-types-de-partenaires.motif.precision') }}</p>
              </div>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">
                  {{ t('ecran.regles-des-types-de-partenaires.publier', { numero: (courant.version?.numero ?? 0) + 1 }) }}
                </button>
              </div>
            </form>
          </section>

          <section class="ts-carte" aria-labelledby="titre-historique">
            <div class="ts-carte__entete"><h2 id="titre-historique">{{ t('ecran.regles-des-types-de-partenaires.historique') }}</h2></div>
            <div class="ts-carte__corps">
              @if (versions(); as liste) {
                <ul class="versions">
                  @for (version of liste; track version.numero) {
                    <li>
                      <p class="version__titre">{{ t('ecran.regles-des-types-de-partenaires.historique.version', { numero: version.numero, par: version.par, le: (version.le | date: 'medium') }) }}</p>
                      <p>{{ version.motif }}</p>
                      <p class="attenue">{{ resumeDesFonctions(version.regles) }}</p>
                    </li>
                  } @empty {
                    <li class="attenue">{{ t('ecran.regles-des-types-de-partenaires.historique.aucune') }}</li>
                  }
                </ul>
              } @else {
                <button type="button" class="ts-bouton" (click)="voirLesVersions()">
                  {{ t('ecran.regles-des-types-de-partenaires.historique.voir', { type: courant.type.libelle }) }}
                </button>
              }
            </div>
          </section>
        }
      }
    } @else {
      <p class="attenue" role="status">{{ t(chargement() ? 'ecran.regles-des-types-de-partenaires.chargement' : 'ecran.regles-des-types-de-partenaires.illisible') }}</p>
    }
  `,
  styles: `
    .choix-du-type {
      max-width: 36rem;
      margin-bottom: var(--ts-espace-3);
    }

    .deux {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-2) var(--ts-espace-3);
    }

    .groupe,
    .plage {
      margin: var(--ts-espace-3) 0 0;
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-s);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      min-width: 0;
    }

    .second-facteur {
      margin-top: var(--ts-espace-2);
    }

    .second-facteur p {
      margin: 0;
    }

    .second-facteur__valeur {
      font-weight: 600;
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 32px;
      margin-top: var(--ts-espace-2);
    }

    .case input {
      width: 24px;
      height: 24px;
      flex: none;
    }

    .jours {
      display: flex;
      flex-wrap: wrap;
      gap: 0 var(--ts-espace-3);
    }

    .heures {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-2) var(--ts-espace-3);
      margin-top: var(--ts-espace-2);
    }

    .motif {
      margin-top: var(--ts-espace-3);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    .versions {
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .versions li + li {
      margin-top: var(--ts-espace-3);
    }

    .versions p {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .version__titre {
      font-weight: var(--ts-graisse-forte);
    }

    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-3);
    }

    .attenue {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class ReglesDesTypesDePartenaires implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_REGLES_DES_TYPES_DE_PARTENAIRES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly jours = JOURS;
  protected readonly vue = signal<VueReglesDesTypes | null>(null);
  protected readonly chargement = signal(true);
  protected readonly choisi = signal<string | null>(null);
  protected readonly saisie = signal<Saisie | null>(null);
  protected readonly versions = signal<readonly Version[] | null>(null);
  protected readonly type = computed(() => this.vue()?.types.find((un) => un.type.identifiant === this.choisi()) ?? null);

  ngOnInit(): void {
    void this.charger();
  }

  protected libelleDuType(un: TypeRegle): string {
    const nom = un.actif ? un.type.libelle : this.t('ecran.regles-des-types-de-partenaires.type.inactif', { type: un.type.libelle });
    return un.version
      ? this.t('ecran.regles-des-types-de-partenaires.type.regle', { type: nom, numero: un.version.numero })
      : this.t('ecran.regles-des-types-de-partenaires.type.non-regle', { type: nom });
  }

  protected libelleDeFonction(code: string): string {
    return this.t(`ecran.regles-des-types-de-partenaires.fonction.${suffixe(code)}` as Cle);
  }

  protected libelleDeRenseignement(code: string): string {
    return this.t(`ecran.regles-des-types-de-partenaires.renseignement.${suffixe(code)}` as Cle);
  }

  protected libelleDuJour(jour: string): string {
    return this.t(`ecran.regles-des-types-de-partenaires.jour.${suffixe(jour)}` as Cle);
  }

  protected resumeDesFonctions(regles: Regles): string {
    return regles.fonctions.length === 0
      ? this.t('ecran.regles-des-types-de-partenaires.historique.rien')
      : this.t('ecran.regles-des-types-de-partenaires.historique.ouvre', {
          fonctions: regles.fonctions.map((code) => this.libelleDeFonction(code)).join(', '),
        });
  }

  protected choisir(identifiant: string): void {
    this.choisi.set(identifiant);
    this.versions.set(null);
    this.saisie.set(this.type() ? saisieDe(this.type()!.regles) : null);
  }

  protected cocher(liste: Liste, code: string, coche: boolean): void {
    this.modifier((s) => {
      const autres = s[liste].filter((un) => un !== code);
      return { ...s, [liste]: coche ? [...autres, code] : autres };
    });
  }

  protected limiter(champ: 'duree' | 'comptes', valeur: string): void {
    this.modifier((s) => ({ ...s, [champ]: valeur === '' ? 0 : Number(valeur) }));
  }

  protected sansLimite(champ: 'duree' | 'comptes', sans: boolean): void {
    this.modifier((s) => ({ ...s, [champ]: sans ? null : champ === 'duree' ? 1 : 0 }));
  }

  /** Le libellé du second facteur exigé; une valeur que l'écran ne connaît pas encore se lit sous son code. */
  protected libelleDuSecondFacteur(code: string): string {
    const cle = `ecran.regles-des-types-de-partenaires.second-facteur.${suffixe(code)}`;
    return cle in LIBELLES_REGLES_DES_TYPES_DE_PARTENAIRES ? this.t(cle as Cle) : code;
  }

  protected basculer(champ: 'approbationDesServicesDeclares', coche: boolean): void {
    this.modifier((s) => ({ ...s, [champ]: coche }));
  }

  protected cocherLeJour(rang: number, jour: string, coche: boolean): void {
    this.modifierLaPlage(rang, (plage) => {
      const autres = plage.jours.filter((un) => un !== jour);
      return { ...plage, jours: coche ? JOURS.filter((un) => un === jour || autres.includes(un)) : autres };
    });
  }

  protected heure(rang: number, borne: 'debut' | 'fin', valeur: string): void {
    this.modifierLaPlage(rang, (plage) => ({ ...plage, [borne]: valeur }));
  }

  protected ajouterUnePlage(): void {
    this.modifier((s) => ({ ...s, plages: [...s.plages, PLAGE_PAR_DEFAUT] }));
  }

  protected retirerLaPlage(rang: number): void {
    this.modifier((s) => ({ ...s, plages: s.plages.filter((_, autre) => autre !== rang) }));
  }

  protected motiver(motif: string): void {
    this.modifier((s) => ({ ...s, motif }));
  }

  protected async publier(): Promise<void> {
    const type = this.type();
    const s = this.saisie();
    if (!type || !s) return;
    try {
      const vue = await firstValueFrom(
        this.http.post<VueReglesDesTypes>(
          urlApi(`/api/administration/regles-des-types-de-partenaires/${encodeURIComponent(type.type.identifiant)}/versions`),
          {
            fonctions: s.fonctions,
            renseignements: s.renseignements,
            piecesVisibles: s.piecesVisibles,
            piecesDeposables: s.piecesDeposables,
            dureeMaximaleDuMandat: s.duree,
            secondFacteur: s.secondFacteur,
            plages: s.plages,
            comptesMaximum: s.comptes,
            approbationDesServicesDeclares: s.approbationDesServicesDeclares,
            motif: s.motif.trim(),
          },
        ),
      );
      this.vue.set(vue);
      const publie = this.type();
      this.notifications.succes(
        this.t('ecran.regles-des-types-de-partenaires.publiee'),
        this.t('ecran.regles-des-types-de-partenaires.publiee.detail', { numero: publie?.version?.numero ?? 1, type: type.type.libelle }),
      );
      this.choisir(type.type.identifiant);
    } catch {
      // Le refus du serveur (motif absent, règles inchangées, heure mal formée) est affiché par l'intercepteur.
    }
  }

  protected async voirLesVersions(): Promise<void> {
    const type = this.type();
    if (!type) return;
    try {
      this.versions.set(
        await firstValueFrom(
          this.http.get<Version[]>(
            urlApi(`/api/administration/regles-des-types-de-partenaires/${encodeURIComponent(type.type.identifiant)}/versions`),
          ),
        ),
      );
    } catch {
      this.versions.set(null);
    }
  }

  private modifier(changement: (saisie: Saisie) => Saisie): void {
    this.saisie.update((s) => (s ? changement(s) : s));
  }

  private modifierLaPlage(rang: number, changement: (plage: Plage) => Plage): void {
    this.modifier((s) => ({ ...s, plages: s.plages.map((plage, autre) => (autre === rang ? changement(plage) : plage)) }));
  }

  private async charger(): Promise<void> {
    this.chargement.set(true);
    try {
      const vue = await firstValueFrom(this.http.get<VueReglesDesTypes>(urlApi('/api/administration/regles-des-types-de-partenaires')));
      this.vue.set(vue);
      this.choisir(this.choisi() ?? vue.types[0]?.type.identifiant ?? '');
    } catch {
      this.vue.set(null);
    } finally {
      this.chargement.set(false);
    }
  }
}

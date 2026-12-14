import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_PARTENAIRES_DU_PLAN } from './libelles-partenaires-du-plan';

export type PorteeDeLaLecture = 'ELEMENTS_QUI_LE_CONCERNENT' | 'PLAN_COMPLET';
export type EtatDeLAcces = 'EN_VIGUEUR' | 'ECHU' | 'RETIRE';

export interface Choix {
  readonly identifiant: string;
  readonly libelle: string;
}

export interface ReglesDuType {
  readonly ouvreLesPlans: boolean;
  readonly montreLePlanComplet: boolean;
}

export interface Retrait {
  readonly par: string;
  readonly le: string;
  readonly motif: string;
}

export interface AccesAuPlan {
  readonly identifiant: string;
  readonly portee: PorteeDeLaLecture;
  readonly jusquAu: string;
  readonly accordePar: string;
  readonly accordeLe: string;
  readonly etat: EtatDeLAcces;
  readonly retrait: Retrait | null;
}

export interface Nomination {
  readonly identifiant: string;
  readonly partenaire: Choix;
  readonly type: Choix | null;
  readonly role: string;
  readonly personneRessource: string | null;
  readonly nommePar: string;
  readonly nommeLe: string;
  readonly retrait: Retrait | null;
  readonly regles: ReglesDuType;
  readonly acces: readonly AccesAuPlan[];
}

export interface PartenairePossible {
  readonly identifiant: string;
  readonly nom: string;
  readonly type: Choix;
  readonly comptes: readonly string[];
  readonly regles: ReglesDuType;
}

export interface PartenairesDuPlanLus {
  readonly plan: { readonly plan: string; readonly type: string; readonly titre: string;
    readonly admetDesPartenaires: boolean; readonly usagerAdmetLePartage: boolean };
  readonly nominations: readonly Nomination[];
  readonly consultations: readonly { readonly le: string; readonly partenaire: string; readonly compte: string;
    readonly version: number }[];
  readonly possibles: readonly PartenairePossible[];
  readonly dureeMaximaleEnJours: number;
}

const BADGES: Record<EtatDeLAcces, { readonly classe: string; readonly cle: 'ecran.partenaires-du-plan.etat-en-vigueur'
  | 'ecran.partenaires-du-plan.etat-echu' | 'ecran.partenaires-du-plan.etat-retire-acces' }> = {
  EN_VIGUEUR: { classe: 'ts-badge--succes', cle: 'ecran.partenaires-du-plan.etat-en-vigueur' },
  ECHU: { classe: 'ts-badge--vigilance', cle: 'ecran.partenaires-du-plan.etat-echu' },
  RETIRE: { classe: 'ts-badge--information', cle: 'ecran.partenaires-du-plan.etat-retire-acces' },
};

/**
 * Les partenaires externes nommés au plan d'un usager, et leur accès sécurisé en lecture seule (addenda 1, Q18;
 * critères 4.2 et 8.2; ADR-0178). Seul un plan d'un type intersectoriel (le PSI semé) en nomme. L'équipe qui rédige
 * le plan nomme un partenaire du répertoire avec son rôle — et, au besoin, la personne-ressource —, lui ouvre la
 * version en vigueur jusqu'à une date, et retire l'un ou l'autre, motivé. Chaque lecture du partenaire, depuis son
 * portail, s'affiche ici. Les états sont dits en mots, jamais par la seule couleur.
 */
@Component({
  selector: 'ts-partenaires-du-plan',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    @if (vue(); as v) {
      <section class="ts-carte" aria-labelledby="titre-partenaires-du-plan">
        <div class="ts-carte__entete"><h2 id="titre-partenaires-du-plan">{{ t('ecran.partenaires-du-plan.titre') }}</h2></div>
        <div class="ts-carte__corps">
          <p class="attenue">{{ t('ecran.partenaires-du-plan.precision') }}</p>
          @if (!v.plan.usagerAdmetLePartage) {
            <p class="avertissement" role="note">{{ t('ecran.partenaires-du-plan.consentement-refuse') }}</p>
          }

          <h3 id="titre-nommes">{{ t('ecran.partenaires-du-plan.nommes') }}</h3>
          <ul class="liste" aria-labelledby="titre-nommes">
            @for (nomination of v.nominations; track nomination.identifiant) {
              <li class="nomination">
                <p class="entete-ligne">
                  <strong>{{ nomination.partenaire.libelle }}</strong>
                  @if (nomination.type) { <span class="attenue"> · {{ nomination.type.libelle }}</span> }
                  <span class="ts-badge" [class.ts-badge--succes]="!nomination.retrait"
                        [class.ts-badge--information]="nomination.retrait">
                    {{ nomination.retrait ? t('ecran.partenaires-du-plan.etat-retire') : t('ecran.partenaires-du-plan.etat-nomme') }}
                  </span>
                </p>
                <p>{{ t('ecran.partenaires-du-plan.role', { role: nomination.role }) }}</p>
                <p class="attenue">
                  {{ t('ecran.partenaires-du-plan.personne-ressource', { compte: nomination.personneRessource ?? t('ecran.partenaires-du-plan.tout-compte') }) }}
                  · {{ t('ecran.partenaires-du-plan.nomme-par', { par: nomination.nommePar, le: (nomination.nommeLe | date: 'mediumDate') }) }}
                </p>
                @if (nomination.retrait; as retrait) {
                  <p class="attenue">{{ t('ecran.partenaires-du-plan.retire-par', { par: retrait.par, le: (retrait.le | date: 'mediumDate'), motif: retrait.motif }) }}</p>
                } @else if (!nomination.regles.ouvreLesPlans) {
                  <p class="avertissement" role="note">{{ t('ecran.partenaires-du-plan.type-sans-lecture') }}</p>
                }

                <p class="sous-titre" [id]="'acces-' + nomination.identifiant">{{ t('ecran.partenaires-du-plan.acces') }}</p>
                <ul class="liste" [attr.aria-labelledby]="'acces-' + nomination.identifiant">
                  @for (acces of nomination.acces; track acces.identifiant) {
                    <li class="ligne">
                      <span>
                        <span [class]="'ts-badge ' + badge(acces.etat).classe">{{ t(badge(acces.etat).cle) }}</span>
                        {{ t('ecran.partenaires-du-plan.acces-ligne', { portee: portee(acces.portee), jusquAu: (acces.jusquAu | date: 'mediumDate'), par: acces.accordePar, le: (acces.accordeLe | date: 'mediumDate') }) }}
                        @if (acces.retrait; as retrait) {
                          — {{ t('ecran.partenaires-du-plan.retire-par', { par: retrait.par, le: (retrait.le | date: 'mediumDate'), motif: retrait.motif }) }}
                        }
                      </span>
                      @if (peutRediger() && acces.etat === 'EN_VIGUEUR') {
                        <form class="retrait" (submit)="$event.preventDefault(); retirerLAcces(acces.identifiant)">
                          <div class="ts-champ">
                            <label class="ts-champ__intitule" [for]="'motif-' + acces.identifiant">{{ t('ecran.partenaires-du-plan.motif') }}</label>
                            <input [id]="'motif-' + acces.identifiant" class="ts-champ__controle" maxlength="500" required
                                   [value]="motif(acces.identifiant)" (input)="ecrireLeMotif(acces.identifiant, $any($event.target).value)" />
                          </div>
                          <button type="submit" class="ts-bouton" [disabled]="!motif(acces.identifiant).trim() || envoi()"
                                  [attr.aria-label]="t('ecran.partenaires-du-plan.retirer-l-acces-de', { nom: nomination.partenaire.libelle })">
                            {{ t('ecran.partenaires-du-plan.retirer-l-acces') }}
                          </button>
                        </form>
                      }
                    </li>
                  } @empty {
                    <li class="attenue">{{ t('ecran.partenaires-du-plan.aucun-acces') }}</li>
                  }
                </ul>

                @if (peutOuvrir(v, nomination)) {
                  <form class="formulaire ts-formulaire" (submit)="$event.preventDefault(); ouvrir(nomination.identifiant)"
                        [attr.aria-label]="t('ecran.partenaires-du-plan.ouvrir-a', { nom: nomination.partenaire.libelle })">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'portee-' + nomination.identifiant">{{ t('ecran.partenaires-du-plan.portee') }}</label>
                      <select [id]="'portee-' + nomination.identifiant" class="ts-champ__controle" [value]="porteeChoisie()"
                              (change)="porteeChoisie.set($any($event.target).value)">
                        <option value="ELEMENTS_QUI_LE_CONCERNENT">{{ t('ecran.partenaires-du-plan.portee-elements') }}</option>
                        <option value="PLAN_COMPLET" [disabled]="!nomination.regles.montreLePlanComplet">
                          {{ nomination.regles.montreLePlanComplet ? t('ecran.partenaires-du-plan.portee-plan-complet') : t('ecran.partenaires-du-plan.portee-non-permise') }}
                        </option>
                      </select>
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'fin-' + nomination.identifiant">{{ t('ecran.partenaires-du-plan.jusqu-au') }}</label>
                      <input [id]="'fin-' + nomination.identifiant" type="date" class="ts-champ__controle" required
                             [attr.aria-describedby]="'fin-aide-' + nomination.identifiant"
                             [value]="finChoisie()" (input)="finChoisie.set($any($event.target).value)" />
                      <p class="attenue" [id]="'fin-aide-' + nomination.identifiant">{{ t('ecran.partenaires-du-plan.jusqu-au-aide', { jours: v.dureeMaximaleEnJours }) }}</p>
                    </div>
                    <div class="ts-formulaire__actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!finChoisie() || envoi()">
                        {{ t('ecran.partenaires-du-plan.ouvrir') }}
                      </button>
                    </div>
                  </form>
                }

                @if (peutRediger() && !nomination.retrait) {
                  <form class="retrait" (submit)="$event.preventDefault(); retirerLaNomination(nomination.identifiant)">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'motif-' + nomination.identifiant">{{ t('ecran.partenaires-du-plan.motif') }}</label>
                      <input [id]="'motif-' + nomination.identifiant" class="ts-champ__controle" maxlength="500" required
                             [value]="motif(nomination.identifiant)" (input)="ecrireLeMotif(nomination.identifiant, $any($event.target).value)" />
                    </div>
                    <button type="submit" class="ts-bouton" [disabled]="!motif(nomination.identifiant).trim() || envoi()"
                            [attr.aria-label]="t('ecran.partenaires-du-plan.retirer-du-plan-de', { nom: nomination.partenaire.libelle })">
                      {{ t('ecran.partenaires-du-plan.retirer-du-plan') }}
                    </button>
                  </form>
                }
              </li>
            } @empty {
              <li class="attenue">{{ t('ecran.partenaires-du-plan.aucun-nomme') }}</li>
            }
          </ul>

          @if (peutRediger() && v.possibles.length) {
            <form class="formulaire ts-formulaire" aria-labelledby="titre-nommer" (submit)="$event.preventDefault(); nommer()">
              <h3 id="titre-nommer">{{ t('ecran.partenaires-du-plan.nommer') }}</h3>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="nommer-partenaire">{{ t('ecran.partenaires-du-plan.partenaire') }}</label>
                <select id="nommer-partenaire" class="ts-champ__controle" required [value]="partenaireChoisi()"
                        (change)="choisirLePartenaire($any($event.target).value)">
                  <option value="">{{ t('ecran.partenaires-du-plan.choisir') }}</option>
                  @for (possible of v.possibles; track possible.identifiant) {
                    <option [value]="possible.identifiant">{{ possible.nom }} · {{ possible.type.libelle }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="nommer-role">{{ t('ecran.partenaires-du-plan.role-au-plan') }}</label>
                <input id="nommer-role" class="ts-champ__controle" maxlength="300" required [value]="role()"
                       (input)="role.set($any($event.target).value)" />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="nommer-personne">{{ t('ecran.partenaires-du-plan.personne') }}</label>
                <select id="nommer-personne" class="ts-champ__controle" [value]="personne()"
                        (change)="personne.set($any($event.target).value)">
                  <option value="">{{ t('ecran.partenaires-du-plan.tout-compte') }}</option>
                  @for (compte of comptesDuChoisi(v); track compte) {
                    <option [value]="compte">{{ compte }}</option>
                  }
                </select>
              </div>
              <div class="ts-formulaire__actions">
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!partenaireChoisi() || !role().trim() || envoi()">
                  {{ t('ecran.partenaires-du-plan.nommer-au-plan') }}
                </button>
              </div>
            </form>
          }

          <h3 id="titre-lectures">{{ t('ecran.partenaires-du-plan.lectures') }}</h3>
          <ul class="liste" aria-labelledby="titre-lectures">
            @for (lue of v.consultations; track $index) {
              <li>{{ t('ecran.partenaires-du-plan.lecture', { le: (lue.le | date: 'medium'), partenaire: lue.partenaire, compte: lue.compte, version: lue.version }) }}</li>
            } @empty {
              <li class="attenue">{{ t('ecran.partenaires-du-plan.aucune-lecture') }}</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
  styles: `
    :host { display: block; min-width: 0; }
    section { margin-top: var(--ts-espace-5); }
    .liste { list-style: none; margin: 0; padding: 0; min-width: 0; display: grid; gap: var(--ts-espace-3); }
    .liste > li { min-width: 0; overflow-wrap: anywhere; }
    .nomination { border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-m); padding: var(--ts-espace-3); }
    .nomination p { margin: 0 0 var(--ts-espace-2); }
    .entete-ligne { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: baseline; }
    .ligne { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: end; justify-content: space-between; }
    .sous-titre { font-weight: 600; margin: var(--ts-espace-3) 0 var(--ts-espace-2); }
    .formulaire, .retrait { margin-top: var(--ts-espace-3); min-width: 0; }
    .retrait { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: end; }
    .retrait .ts-champ { flex: 1 1 14rem; min-width: 0; }
    .formulaire select, .formulaire input, .retrait input { width: 100%; max-width: 100%; min-width: 0; min-height: 44px; }
    .formulaire .ts-bouton, .retrait .ts-bouton { min-height: 44px; }
    .attenue { color: var(--ts-texte-attenue); }
    .avertissement { border-left: 4px solid var(--ts-vigilance); padding-left: var(--ts-espace-2); }
  `,
})
export class PartenairesDuPlan {
  protected readonly t = libellesDeLEcran(LIBELLES_PARTENAIRES_DU_PLAN);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  readonly usager = input.required<string>();
  readonly plan = input.required<string>();
  /** Vrai si la personne rédige les plans : elle nomme, ouvre et retire. */
  readonly peutRediger = input<boolean>(false);

  protected readonly vue = signal<PartenairesDuPlanLus | null>(null);
  protected readonly envoi = signal(false);
  protected readonly partenaireChoisi = signal('');
  protected readonly role = signal('');
  protected readonly personne = signal('');
  protected readonly porteeChoisie = signal<PorteeDeLaLecture>('ELEMENTS_QUI_LE_CONCERNENT');
  protected readonly finChoisie = signal('');
  private readonly motifs = signal<Readonly<Record<string, string>>>({});

  constructor() {
    effect(() => {
      const adresse = this.adresse();
      untracked(() => void this.charger(adresse));
    });
  }

  private adresse(): string {
    return urlApi(`/api/partenaires-des-plans/usagers/${encodeURIComponent(this.usager())}/plans/${encodeURIComponent(this.plan())}`);
  }

  private async charger(adresse: string): Promise<void> {
    try {
      this.vue.set(await firstValueFrom(this.http.get<PartenairesDuPlanLus>(adresse)));
    } catch {
      // Sans droit sur les plans, module des partenaires inactif ou plan hors de portée : la carte ne s'affiche pas.
      this.vue.set(null);
    }
  }

  protected badge(etat: EtatDeLAcces): (typeof BADGES)[EtatDeLAcces] {
    return BADGES[etat];
  }

  protected portee(portee: PorteeDeLaLecture): string {
    return portee === 'PLAN_COMPLET' ? this.t('ecran.partenaires-du-plan.portee-plan-complet')
      : this.t('ecran.partenaires-du-plan.portee-elements');
  }

  protected motif(cle: string): string {
    return this.motifs()[cle] ?? '';
  }

  protected ecrireLeMotif(cle: string, motif: string): void {
    this.motifs.update((motifs) => ({ ...motifs, [cle]: motif }));
  }

  protected peutOuvrir(vue: PartenairesDuPlanLus, nomination: Nomination): boolean {
    return this.peutRediger() && !nomination.retrait && nomination.regles.ouvreLesPlans
      && vue.plan.usagerAdmetLePartage && !nomination.acces.some((acces) => acces.etat === 'EN_VIGUEUR');
  }

  protected choisirLePartenaire(identifiant: string): void {
    this.partenaireChoisi.set(identifiant);
    this.personne.set('');
  }

  protected comptesDuChoisi(vue: PartenairesDuPlanLus): readonly string[] {
    return vue.possibles.find((possible) => possible.identifiant === this.partenaireChoisi())?.comptes ?? [];
  }

  protected async nommer(): Promise<void> {
    const personne = this.personne();
    if (await this.envoyer(this.adresse(), { partenaire: this.partenaireChoisi(), role: this.role().trim(),
      ...(personne ? { personneRessource: personne } : {}) })) {
      const nom = this.vue()?.nominations.at(-1)?.partenaire.libelle ?? '';
      this.partenaireChoisi.set('');
      this.role.set('');
      this.personne.set('');
      this.notifications.succes(this.t('ecran.partenaires-du-plan.nomme'),
        this.t('ecran.partenaires-du-plan.nomme-detail', { nom }));
    }
  }

  protected async ouvrir(nomination: string): Promise<void> {
    if (await this.envoyer(`${this.adresse()}/nominations/${encodeURIComponent(nomination)}/acces`,
      { portee: this.porteeChoisie(), jusquAu: this.finChoisie() })) {
      this.finChoisie.set('');
      this.porteeChoisie.set('ELEMENTS_QUI_LE_CONCERNENT');
      this.notifications.succes(this.t('ecran.partenaires-du-plan.acces-ouvert'),
        this.t('ecran.partenaires-du-plan.acces-ouvert-detail'));
    }
  }

  protected async retirerLaNomination(nomination: string): Promise<void> {
    await this.retirer(nomination, `${this.adresse()}/nominations/${encodeURIComponent(nomination)}/retrait`);
  }

  protected async retirerLAcces(acces: string): Promise<void> {
    await this.retirer(acces, `${this.adresse()}/acces/${encodeURIComponent(acces)}/retrait`);
  }

  private async retirer(cle: string, adresse: string): Promise<void> {
    if (await this.envoyer(adresse, { motif: this.motif(cle).trim() })) {
      this.ecrireLeMotif(cle, '');
      this.notifications.succes(this.t('ecran.partenaires-du-plan.retrait-fait'),
        this.t('ecran.partenaires-du-plan.retrait-fait-detail'));
    }
  }

  /** Envoie le geste; la vue relue le remplace. Un refus du serveur est dit par l'intercepteur. */
  private async envoyer(adresse: string, corps: object): Promise<boolean> {
    this.envoi.set(true);
    try {
      this.vue.set(await firstValueFrom(this.http.post<PartenairesDuPlanLus>(adresse, corps)));
      return true;
    } catch {
      return false;
    } finally {
      this.envoi.set(false);
    }
  }
}

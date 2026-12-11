import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { CiblageDeGabarit } from '../../partage/service-redaction-de-note';
import { Dimension, ServiceFormulairesEnrichis } from './service-formulaires-enrichis';
import {
  DefinitionDeGabarit,
  ServiceGabaritsDeNotes,
  SituationDExemple,
  VueEssaiDeGabarit,
  VueGabaritAdministre,
} from './service-gabarits-de-notes';
import { libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { LIBELLES_GABARITS_DE_NOTES } from './libelles-gabarits-de-notes';

type Cle = keyof typeof LIBELLES_GABARITS_DE_NOTES;

const DIMENSIONS = (traduire: Traduction<Cle>): readonly { readonly cle: Dimension; readonly libelle: string }[] => ([
  { cle: 'professions', get libelle() { return traduire('ecran.gabarits-de-notes.professions'); } },
  { cle: 'roles', get libelle() { return traduire('ecran.gabarits-de-notes.roles'); } },
  { cle: 'services', get libelle() { return traduire('ecran.gabarits-de-notes.services'); } },
  { cle: 'programmes', get libelle() { return traduire('ecran.gabarits-de-notes.programmes'); } },
  { cle: 'territoires', get libelle() { return traduire('ecran.gabarits-de-notes.territoires'); } },
  { cle: 'contextes', get libelle() { return traduire('ecran.gabarits-de-notes.contextes-d-intervention'); } },
]);

const AUCUN_CIBLAGE: CiblageDeGabarit = {
  professions: [],
  roles: [],
  services: [],
  programmes: [],
  territoires: [],
  contextes: [],
};

const AUCUN_EXEMPLE: Readonly<Record<Dimension, string>> = {
  professions: '',
  roles: '',
  services: '',
  programmes: '',
  territoires: '',
  contextes: '',
};

const ETATS: Readonly<Record<VueGabaritAdministre['etat'], Cle>> = {
  PROPOSEE: 'ecran.gabarits-de-notes.version-propose',
  RETRAIT_PREVU: 'ecran.gabarits-de-notes.version-retrait-prevu',
  RETIREE: 'ecran.gabarits-de-notes.version-retire',
};

/**
 * Gabarits de notes d'intervention (critères 4.9 et 4.10 du Devis, ADR-0057, ADR-0219) : un texte de départ, le
 * type de note qu'il amorce, et son ciblage par profession, rôle, service, programme, territoire et contexte
 * d'intervention — les dimensions mêmes des formulaires, lues du même service.
 *
 * <p>Le cycle est celui des formulaires (US-615) : une version s'essaie sur une situation d'exemple sans être
 * publiée, se publie, puis se retire par un retrait daté et motivé qui ne se reprend pas. Les versions publiées
 * restent lisibles avec leur retrait; les brouillons déjà amorcés et les notes inscrites ne changent pas.
 */
@Component({
  selector: 'ts-gabarits-de-notes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  providers: [ServiceGabaritsDeNotes],
  template: `
    <section class="ts-carte gabarits" aria-labelledby="titre-gabarits-de-notes">
      <div class="ts-carte__entete">
        <h2 id="titre-gabarits-de-notes">{{ t('ecran.gabarits-de-notes.gabarits-de-notes-d-intervention') }}</h2>
      </div>
      <p class="precision">
        {{ t('ecran.gabarits-de-notes.un-gabarit-propose-un-texte-de-depart') }}
      </p>
      <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

      @if (service.gabarits().length === 0) {
        <p class="precision">{{ t('ecran.gabarits-de-notes.aucun-gabarit-n-est-encore-defini') }}</p>
      } @else {
        <ul class="liste">
          @for (gabarit of service.gabarits(); track gabarit.code) {
            <li>
              <span class="liste__resume">
                <strong>{{ gabarit.libelle }}</strong> {{ t(etat(gabarit), { gabarit: gabarit.code, version: gabarit.version, ciblage: ciblage(gabarit), date: (gabarit.retrait?.effectifA | date: 'd MMMM y, HH:mm') }) }}
                @if (gabarit.retrait; as retrait) {
                  <span class="motif">{{ t('ecran.gabarits-de-notes.motif-du-retrait', { motif: retrait.motif }) }}</span>
                }
              </span>
              <span class="liste__actions">
                <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.gabarits-de-notes.modifier-le-gabarit', { gabarit: gabarit.libelle })"
                        (click)="modifier(gabarit)">
                  {{ t('ecran.gabarits-de-notes.modifier') }}
                </button>
                <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.gabarits-de-notes.voir-les-versions-du-gabarit', { gabarit: gabarit.libelle })"
                        [attr.aria-expanded]="versionsDe()?.code === gabarit.code" (click)="voirLesVersions(gabarit)">
                  {{ t('ecran.gabarits-de-notes.versions') }}
                </button>
                @if (gabarit.etat === 'PROPOSEE') {
                  <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.gabarits-de-notes.retirer-le-gabarit', { gabarit: gabarit.libelle })"
                          [attr.aria-expanded]="aRetirer()?.code === gabarit.code" (click)="ouvrirLeRetrait(gabarit)">
                    {{ t('ecran.gabarits-de-notes.retirer') }}
                  </button>
                } @else {
                  <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.gabarits-de-notes.retablir-le-gabarit', { gabarit: gabarit.libelle })"
                          (click)="retablir(gabarit)">
                    {{ t('ecran.gabarits-de-notes.retablir') }}
                  </button>
                }
              </span>
            </li>
          }
        </ul>
      }

      @if (aRetirer(); as gabarit) {
        <section class="panneau" aria-labelledby="titre-retrait-du-gabarit">
          <h3 id="titre-retrait-du-gabarit">{{ t('ecran.gabarits-de-notes.retrait-date-du-gabarit', { gabarit: gabarit.libelle, version: gabarit.version }) }}</h3>
          <p class="precision">{{ t('ecran.gabarits-de-notes.un-retrait-ne-se-reprend-pas') }}</p>
          <div class="retrait">
            <div class="ts-champ large">
              <label class="ts-champ__intitule" for="motif-du-retrait">{{ t('ecran.gabarits-de-notes.motif-obligatoire') }}</label>
              <textarea id="motif-du-retrait" class="ts-champ__controle" rows="2" maxlength="500" required
                        [value]="motif()" (input)="motif.set($any($event.target).value)"></textarea>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="date-du-retrait">{{ t('ecran.gabarits-de-notes.a-compter-du-facultatif') }}</label>
              <input id="date-du-retrait" type="datetime-local" class="ts-champ__controle"
                     aria-describedby="aide-date-du-retrait" [value]="effectifA()"
                     (input)="effectifA.set($any($event.target).value)" />
              <span id="aide-date-du-retrait" class="ts-champ__aide">{{ t('ecran.gabarits-de-notes.vide-maintenant-jamais-dans-le-passe') }}</span>
            </div>
          </div>
          <div class="actions">
            <button id="confirmer-le-retrait" type="button" class="ts-bouton ts-bouton--principal"
                    [disabled]="!motif().trim()" (click)="retirer(gabarit)">
              {{ t('ecran.gabarits-de-notes.confirmer-le-retrait') }}
            </button>
            <button type="button" class="ts-bouton" (click)="fermerLeRetrait()">{{ t('ecran.gabarits-de-notes.annuler') }}</button>
          </div>
        </section>
      }

      @if (versionsDe(); as gabarit) {
        <section class="panneau" aria-labelledby="titre-versions-du-gabarit">
          <h3 id="titre-versions-du-gabarit">{{ t('ecran.gabarits-de-notes.versions-de', { gabarit: gabarit.libelle }) }}</h3>
          <ul class="versions">
            @for (version of versions(); track version.version) {
              <li>
                @if (version.retrait; as retrait) {
                  {{ t(version.etat === 'RETRAIT_PREVU' ? 'ecran.gabarits-de-notes.version-n-retrait-prevu' : 'ecran.gabarits-de-notes.version-n-retiree', { version: version.version, effectif: (retrait.effectifA | date: 'd MMMM y, HH:mm'), auteur: retrait.auteur, motif: retrait.motif }) }}
                } @else {
                  {{ t(version.actif ? 'ecran.gabarits-de-notes.version-n-proposee' : 'ecran.gabarits-de-notes.version-n-inactive', { version: version.version, date: (version.definiA | date: 'd MMMM y, HH:mm'), auteur: version.definiPar }) }}
                }
              </li>
            }
          </ul>
          <div class="actions">
            <button type="button" class="ts-bouton" (click)="fermerLesVersions()">{{ t('ecran.gabarits-de-notes.fermer-les-versions') }}</button>
          </div>
        </section>
      }

      <form class="formulaire" (submit)="enregistrer($event)">
        <h3>{{ t(edite() ? 'ecran.gabarits-de-notes.modifier-le-gabarit-2' : 'ecran.gabarits-de-notes.nouveau-gabarit') }}</h3>
        <div class="champs">
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.code-du-gabarit') }}</span>
            <input id="code-du-gabarit" type="text" class="ts-champ__controle" maxlength="64" autocomplete="off"
                   required [value]="code()" [readOnly]="edite()" aria-describedby="aide-code-du-gabarit"
                   (input)="code.set($any($event.target).value)" />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.libelle-du-gabarit') }}</span>
            <input id="libelle-du-gabarit" type="text" class="ts-champ__controle" maxlength="120" autocomplete="off"
                   required [value]="libelle()" (input)="libelle.set($any($event.target).value)" />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.type-de-note-amorce') }}</span>
            <select id="type-du-gabarit" class="ts-champ__controle" (change)="type.set($any($event.target).value)">
              <option value="" [selected]="type() === ''">{{ t('ecran.gabarits-de-notes.au-choix-de-l-intervenante') }}</option>
              @for (valeur of service.types(); track valeur.id) {
                <option [value]="valeur.id" [selected]="valeur.id === type()">{{ valeur.libelle }}</option>
              }
            </select>
          </label>
        </div>
        <p id="aide-code-du-gabarit" class="precision">
          {{ t('ecran.gabarits-de-notes.lettres-chiffres-ou-le-code-ne-change-plus-il') }}
        </p>
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.texte-de-depart') }}</span>
          <textarea id="texte-du-gabarit" class="ts-champ__controle" rows="4" maxlength="4000" required
                    [value]="texte()" (input)="texte.set($any($event.target).value)"></textarea>
        </label>

        @if (enrichi.dimensions(); as offertes) {
          <div class="dimensions">
            @for (dimension of dimensions; track dimension.cle) {
              <fieldset class="dimension">
                <legend>{{ dimension.libelle }}<span class="ts-lecteur-ecran"> {{ t('ecran.gabarits-de-notes.du-gabarit') }}</span></legend>
                @for (option of offertes[dimension.cle]; track option.code) {
                  <label class="case">
                    <input type="checkbox" [checked]="estCochee(dimension.cle, option.code)"
                           (change)="basculer(dimension.cle, option.code, $event)" />
                    <span>{{ option.libelle }}{{ (option.active ? '' : ' ' + t('ecran.gabarits-de-notes.desactivee')) }}</span>
                  </label>
                } @empty {
                  <p class="precision">{{ t('ecran.gabarits-de-notes.aucune-valeur-declaree') }}</p>
                }
              </fieldset>
            }
          </div>

          <fieldset class="dimension exemple">
            <legend>{{ t('ecran.gabarits-de-notes.situation-d-exemple') }}</legend>
            <p class="precision">{{ t('ecran.gabarits-de-notes.l-essai-n-ecrit-rien') }}</p>
            <div class="champs">
              @for (dimension of dimensions; track dimension.cle) {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'exemple-' + dimension.cle">{{ dimension.libelle }}<span class="ts-lecteur-ecran"> {{ t('ecran.gabarits-de-notes.de-l-exemple') }}</span></label>
                  <select class="ts-champ__controle" [id]="'exemple-' + dimension.cle"
                          (change)="choisirExemple(dimension.cle, $any($event.target).value)">
                    <option value="" [selected]="exemple()[dimension.cle] === ''">{{ t('ecran.gabarits-de-notes.aucune') }}</option>
                    @for (option of offertes[dimension.cle]; track option.code) {
                      <option [value]="option.code" [selected]="exemple()[dimension.cle] === option.code">{{ option.libelle }}</option>
                    }
                  </select>
                </div>
              }
            </div>
          </fieldset>
        } @else {
          <p class="precision">{{ t('ecran.gabarits-de-notes.les-dimensions-de-l-etablissement-ne-sont-pas') }}</p>
        }

        @if (essai(); as resultat) {
          <section class="panneau" aria-labelledby="titre-resultat-de-l-essai">
            <h4 id="titre-resultat-de-l-essai">{{ t('ecran.gabarits-de-notes.resultat-de-l-essai') }}</h4>
            <p>{{ t(resultat.propose ? 'ecran.gabarits-de-notes.essai-propose' : 'ecran.gabarits-de-notes.essai-non-propose', { version: resultat.version, motifs: resultat.motifs.join('; ') }) }}</p>
            <p class="amorce">{{ t('ecran.gabarits-de-notes.essai-amorce', { texte: resultat.texte }) }}</p>
          </section>
        }

        <div class="actions">
          <button id="essayer-le-gabarit" type="button" class="ts-bouton" [disabled]="!pret()" (click)="essayer()">
            {{ t('ecran.gabarits-de-notes.essayer-sans-publier') }}
          </button>
          <button id="enregistrer-le-gabarit" type="submit" class="ts-bouton ts-bouton--principal"
                  [disabled]="!pret()">
            {{ t('ecran.gabarits-de-notes.publier-le-gabarit') }}
          </button>
          @if (edite()) {
            <button type="button" class="ts-bouton" (click)="reinitialiser()">{{ t('ecran.gabarits-de-notes.nouveau-gabarit') }}</button>
          }
        </div>
      </form>
    </section>
  `,
  styles: `
    .gabarits,
    .formulaire,
    .panneau {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .gabarits {
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .panneau {
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      overflow-wrap: anywhere;
    }

    h2,
    h3,
    h4,
    .panneau p {
      margin: 0;
    }

    .precision {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 70ch;
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .liste li {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
    }

    .liste__resume {
      flex: 1 1 18rem;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .motif {
      display: block;
      color: var(--ts-texte-attenue);
    }

    .versions {
      margin: 0;
      padding-left: var(--ts-espace-4);
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
    }

    .amorce {
      white-space: pre-wrap;
    }

    .liste__actions,
    .actions,
    .retrait {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: flex-end;
      min-width: 0;
    }

    .retrait .ts-champ {
      min-width: 0;
      flex: 1 1 12rem;
    }

    .retrait .large {
      flex: 2 1 18rem;
    }

    button {
      min-height: 2.75rem;
      max-width: 100%;
      white-space: normal;
    }

    .champs,
    .dimensions {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .dimension {
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      margin: 0;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .exemple {
      flex-direction: column;
      flex-wrap: nowrap;
    }

    .dimension legend {
      font-weight: 600;
      padding: 0 var(--ts-espace-1);
    }

    .case {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 2.75rem;
      overflow-wrap: anywhere;
    }

    /* WCAG 2.2 (2.5.8) : une case à cocher atteint 24 px, sans compter son libellé. */
    input[type='checkbox'] {
      inline-size: 1.5rem;
      block-size: 1.5rem;
    }
  `,
})
export class GabaritsDeNotes implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_GABARITS_DE_NOTES);
  protected readonly service = inject(ServiceGabaritsDeNotes);
  protected readonly enrichi = inject(ServiceFormulairesEnrichis);
  protected readonly dimensions = DIMENSIONS(this.t);

  protected readonly code = signal('');
  protected readonly libelle = signal('');
  protected readonly type = signal('');
  protected readonly texte = signal('');
  protected readonly selection = signal<CiblageDeGabarit>(AUCUN_CIBLAGE);
  protected readonly edite = signal(false);
  protected readonly annonce = signal('');

  protected readonly exemple = signal<Readonly<Record<Dimension, string>>>(AUCUN_EXEMPLE);
  protected readonly essai = signal<VueEssaiDeGabarit | null>(null);
  protected readonly aRetirer = signal<VueGabaritAdministre | null>(null);
  protected readonly motif = signal('');
  protected readonly effectifA = signal('');
  protected readonly versionsDe = signal<VueGabaritAdministre | null>(null);
  protected readonly versions = signal<readonly VueGabaritAdministre[]>([]);

  ngOnInit(): void {
    void this.service.charger();
    void this.enrichi.chargerLesDimensions();
  }

  protected pret(): boolean {
    return [this.code(), this.libelle(), this.texte()].every((valeur) => valeur.trim().length > 0);
  }

  protected etat(gabarit: VueGabaritAdministre): Cle {
    return ETATS[gabarit.etat];
  }

  /** Le ciblage en mots : « pour tous », ou les dimensions qui restreignent. */
  protected ciblage(gabarit: VueGabaritAdministre): string {
    const restreintes = DIMENSIONS(this.t).filter((dimension) => gabarit.applicabilite[dimension.cle].length > 0)
      .map((dimension) => `${dimension.libelle.toLowerCase()} : ${gabarit.applicabilite[dimension.cle].join(', ')}`);
    return restreintes.length === 0 ? this.t('ecran.gabarits-de-notes.propose-a-tous') : restreintes.join(' · ');
  }

  protected estCochee(dimension: Dimension, code: string): boolean {
    return this.selection()[dimension].includes(code);
  }

  protected basculer(dimension: Dimension, code: string, evenement: Event): void {
    const cochee = (evenement.target as HTMLInputElement).checked;
    this.selection.update((selection) => {
      const autres = selection[dimension].filter((valeur) => valeur !== code);
      return { ...selection, [dimension]: cochee ? [...autres, code] : autres };
    });
  }

  protected choisirExemple(dimension: Dimension, code: string): void {
    this.exemple.update((exemple) => ({ ...exemple, [dimension]: code }));
  }

  protected modifier(gabarit: VueGabaritAdministre): void {
    this.code.set(gabarit.code);
    this.libelle.set(gabarit.libelle);
    this.type.set(gabarit.type ?? '');
    this.texte.set(gabarit.texte);
    this.selection.set({ ...AUCUN_CIBLAGE, ...gabarit.applicabilite });
    this.essai.set(null);
    this.edite.set(true);
    this.annonce.set(this.t('ecran.gabarits-de-notes.gabarit-ouvert-pour-modification', { gabarit: gabarit.libelle }));
  }

  protected ouvrirLeRetrait(gabarit: VueGabaritAdministre): void {
    this.aRetirer.set(gabarit);
    this.motif.set('');
    this.effectifA.set('');
  }

  protected fermerLeRetrait(): void {
    this.aRetirer.set(null);
  }

  protected async retirer(gabarit: VueGabaritAdministre): Promise<void> {
    const date = this.effectifA();
    const retire = await this.service.retirer(gabarit.code, gabarit.version, this.motif().trim(),
      date ? new Date(date).toISOString() : null);
    if (retire) {
      this.aRetirer.set(null);
      this.annonce.set(this.t('ecran.gabarits-de-notes.version-retiree', { gabarit: gabarit.libelle, version: gabarit.version }));
    }
  }

  /** Republie la version en vigueur, telle quelle : une version nouvelle, proposée, que rien ne retire. */
  protected async retablir(gabarit: VueGabaritAdministre): Promise<void> {
    await this.service.definir(gabarit.code, { libelle: gabarit.libelle, type: gabarit.type, texte: gabarit.texte,
      applicabilite: gabarit.applicabilite, actif: true });
  }

  protected async voirLesVersions(gabarit: VueGabaritAdministre): Promise<void> {
    this.versionsDe.set(gabarit);
    this.versions.set(await this.service.versions(gabarit.code));
  }

  protected fermerLesVersions(): void {
    this.versionsDe.set(null);
    this.versions.set([]);
  }

  protected async essayer(): Promise<void> {
    if (!this.pret()) {
      return;
    }
    const resultat = await this.service.essayer(this.code().trim(), this.definition(), this.situation());
    this.essai.set(resultat);
    if (resultat) {
      this.annonce.set(this.t(resultat.propose ? 'ecran.gabarits-de-notes.essai-propose'
        : 'ecran.gabarits-de-notes.essai-non-propose', { version: resultat.version, motifs: resultat.motifs.join('; ') }));
    }
  }

  protected async enregistrer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    if (!this.pret()) {
      return;
    }
    const enregistre = await this.service.definir(this.code().trim(), this.definition());
    if (enregistre) {
      this.reinitialiser();
      this.annonce.set(this.t('ecran.gabarits-de-notes.gabarit-enregistre'));
    }
  }

  protected reinitialiser(): void {
    this.code.set('');
    this.libelle.set('');
    this.type.set('');
    this.texte.set('');
    this.selection.set(AUCUN_CIBLAGE);
    this.exemple.set(AUCUN_EXEMPLE);
    this.essai.set(null);
    this.edite.set(false);
  }

  private definition(): DefinitionDeGabarit {
    return {
      libelle: this.libelle().trim(),
      type: this.type() || null,
      texte: this.texte(),
      applicabilite: this.selection(),
      actif: true,
    };
  }

  private situation(): SituationDExemple {
    const exemple = this.exemple();
    const liste = (valeur: string): readonly string[] => (valeur ? [valeur] : []);
    return {
      profession: exemple.professions || null,
      roles: liste(exemple.roles),
      services: liste(exemple.services),
      programmes: liste(exemple.programmes),
      territoire: exemple.territoires || null,
      contexte: exemple.contextes || null,
    };
  }
}

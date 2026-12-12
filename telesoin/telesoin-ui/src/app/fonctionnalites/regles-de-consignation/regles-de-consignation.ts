import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import { ChampAutocompletion } from '../../partage/champ-autocompletion';
import { IntervenantsConnus } from '../../partage/intervenants-connus';
import { refusEnClair } from '../../partage/refus-en-clair';
import {
  ChampsDuCompte,
  NatureDeConsignation,
  OptionDeReferentiel,
  ReferenceConsignable,
  RegleDeConsignation,
  ServiceReglesDeConsignation,
} from './service-regles-de-consignation';
import { libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { LIBELLES_REGLES_DE_CONSIGNATION } from './libelles-regles-de-consignation';
import { LIBELLES_REFUS_EN_CLAIR } from '../../partage/libelles-refus-en-clair';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/** Les catégories d'information clinique qu'une règle désigne, dans l'ordre du serveur (ADR-0039, ADR-0056). */
const NATURES = (traduire: Traduction<keyof typeof LIBELLES_REGLES_DE_CONSIGNATION>): readonly { readonly valeur: NatureDeConsignation; readonly libelle: string }[] => ([
  { valeur: 'TYPE_DE_NOTE', get libelle() { return traduire('ecran.regles-de-consignation.type-de-note'); } },
  { valeur: 'FICHE_DE_FORMULAIRE', get libelle() { return traduire('ecran.regles-de-consignation.formulaire-clinique'); } },
  { valeur: 'TYPE_DE_PLAN', get libelle() { return traduire('ecran.regles-de-consignation.type-de-plan-d-intervention'); } },
  { valeur: 'PARAMETRE_DE_MESURE', get libelle() { return traduire('ecran.regles-de-consignation.parametre-mesure'); } },
  { valeur: 'PROBLEME_DE_SANTE', get libelle() { return traduire('ecran.regles-de-consignation.problemes-de-sante'); } },
  { valeur: 'ALLERGIE', get libelle() { return traduire('ecran.regles-de-consignation.allergies'); } },
  { valeur: 'MEDICATION', get libelle() { return traduire('ecran.regles-de-consignation.medication'); } },
  { valeur: 'CONSULTATION', get libelle() { return traduire('ecran.regles-de-consignation.consultations'); } },
  // Addenda 1, Q40 (ADR-0176) : l'acte délégué d'administrer, par voie, et le suivi infirmier de la médication.
  { valeur: 'ADMINISTRATION_DE_MEDICAMENT', get libelle() { return traduire('ecran.regles-de-consignation.administration-de-medicament'); } },
  { valeur: 'SUIVI_DE_LA_MEDICATION', get libelle() { return traduire('ecran.regles-de-consignation.suivi-de-la-medication'); } },
]);

/**
 * Règles de consignation et champs d'exercice (Devis 4.1, 4.7; ADR-0039, ADR-0056).
 *
 * <p>Deux décisions de l'établissement, sur un même écran : quels champs d'exercice peuvent consigner
 * chaque type de note, formulaire clinique, type de plan et paramètre mesuré, et si leur correction exige un
 * motif; puis quels champs d'exercice il reconnaît à chaque compte. La référence d'une règle se choisit dans
 * le catalogue de sa catégorie; un refus du serveur se lit sous le formulaire. Le serveur vérifie les règles à
 * chaque consignation; les écrans des notes, des plans et du dossier de santé ne proposent que ce qui est permis.
 *
 * <p>Les formulaires sont dans le flux, sans panneau superposé; chaque case et chaque bouton mesure au
 * moins 44 px.
 */
@Component({
  selector: 'ts-regles-de-consignation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, ChampAutocompletion, DateRegionale, FormsModule],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.regles-de-consignation.regles-de-consignation') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.regles-de-consignation.qui-peut-consigner-chaque-type-de-note-chaque') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-regles">
      <div class="ts-carte__entete">
        <h2 id="titre-regles">{{ t('ecran.regles-de-consignation.regles-definies') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (regles().length === 0) {
          <p class="vide">{{ t('ecran.regles-de-consignation.aucune-regle-definie-chaque-type-suit-la-regle') }}</p>
        } @else {
          <ul class="liste" [attr.aria-label]="t('ecran.regles-de-consignation.regles-definies')">
            @for (regle of regles(); track regle.nature + regle.reference) {
              <li class="ligne">
                <p class="ligne__titre">{{ libelleDe(regle) }}</p>
                <p class="ligne__meta">
                  {{ t(regle.motifDeCorrectionExige ? 'ecran.regles-de-consignation.motif-de-correction-exige' : 'ecran.regles-de-consignation.motif-de-correction-facultatif', { libelleDeLaNature: libelleDeLaNature(regle.nature), regle: regle.champs.length === 0 ? t('ecran.regles-de-consignation.tous-les-champs-d-exercice') : nomsDesChamps(regle) }) }}
                </p>
                @if (regle.definiePar) {
                  <p class="ligne__meta">{{ t('ecran.regles-de-consignation.definie', { definiePar: regle.definiePar, definieA: (regle.definieA | date: 'medium') }) }}</p>
                }
              </li>
            }
          </ul>
        }

        <form class="formulaire" (ngSubmit)="definir()" aria-labelledby="titre-definition">
          <h3 id="titre-definition">{{ t('ecran.regles-de-consignation.definir-une-regle') }}</h3>
          <div class="grille">
            <div class="champ">
              <label for="nature-de-la-regle">{{ t('ecran.regles-de-consignation.type-d-information') }}</label>
              <select id="nature-de-la-regle" class="ts-champ__controle" name="nature" [ngModel]="nature"
                      (ngModelChange)="changerLaNature($event)">
                @for (option of natures; track option.valeur) {
                  <option [value]="option.valeur">{{ option.libelle }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label for="reference-de-la-regle">{{ libelleDeLaNature(nature) }}</label>
              <select id="reference-de-la-regle" class="ts-champ__controle" name="reference" required
                      aria-describedby="aide-reference" [(ngModel)]="reference">
                <option value="">{{ t('ecran.regles-de-consignation.choisir') }}</option>
                @for (offerte of referencesOffertes(); track offerte.reference) {
                  <option [value]="offerte.reference">{{ offerte.libelle }}</option>
                }
              </select>
              <p id="aide-reference" class="precision">
                @if (referencesOffertes().length === 0) {
                  {{ t('ecran.regles-de-consignation.aucune-valeur-offerte-pour-cette-categorie') }}
                } @else {
                  {{ t('ecran.regles-de-consignation.seules-les-valeurs-du-catalogue') }}
                }
              </p>
            </div>
          </div>
          <fieldset class="champs">
            <legend>{{ t('ecran.regles-de-consignation.champs-d-exercice-autorises-aucun-coche-tous') }}</legend>
            @for (profession of professions(); track profession.id) {
              <label class="case">
                <input type="checkbox" [checked]="champsCoches().has(profession.id)"
                       (change)="basculerLeChamp(profession.id)" />
                {{ profession.libelle }}
              </label>
            }
          </fieldset>
          <label class="case">
            <input type="checkbox" name="motif" [(ngModel)]="motifExige" />
            {{ t('ecran.regles-de-consignation.toute-correction-exige-un-motif') }}
          </label>
          @if (erreurDeRegle()) {
            <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeRegle()">{{ erreurDeRegle() }}</p>
          }
          <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!reference.trim()">
            {{ t('ecran.regles-de-consignation.enregistrer-la-regle') }}
          </button>
        </form>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-comptes">
      <div class="ts-carte__entete">
        <h2 id="titre-comptes">{{ t('ecran.regles-de-consignation.champs-d-exercice-d-un-compte') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="precision">
          {{ t('ecran.regles-de-consignation.le-champ-d-exercice-est-reconnu') }}
        </p>
        <form class="recherche" (ngSubmit)="chargerLeCompte()">
          <!-- US-635 : le compte se choisit dès trois caractères, plutôt que par son identifiant exact. -->
          <ts-champ-autocompletion
            class="champ"
            identifiant="compte-vise"
            nom="compte"
            [intitule]="t('ecran.regles-de-consignation.identifiant-du-compte')"
            [requis]="true"
            [rechercher]="intervenantsConnus.chercher"
            [(valeur)]="compte"
          />
          <button type="submit" class="ts-bouton" [disabled]="!compte.trim()">{{ t('ecran.regles-de-consignation.afficher') }}</button>
        </form>

        @if (champsDuCompte(); as vue) {
          <h3>{{ t('ecran.regles-de-consignation.champs', { compte: vue.compte }) }}</h3>
          @if (vue.champs.length === 0) {
            <p class="vide">{{ t('ecran.regles-de-consignation.aucun-champ-d-exercice-reconnu-a-ce-compte') }}</p>
          } @else {
            <ul class="liste" [attr.aria-label]="t('ecran.regles-de-consignation.champs', { compte: vue.compte })">
              @for (champ of vue.champs; track champ.identifiant) {
                <li class="ligne ligne--action">
                  <span>{{ champ.libelle }}{{ (champ.actif ? '' : ' ' + t('ecran.regles-de-consignation.valeur-desactivee')) }}</span>
                  <button type="button" class="ts-bouton ts-bouton--compact"
                          [attr.aria-label]="t('ecran.regles-de-consignation.retirer-le-champ', { champ: champ.libelle, compte: vue.compte })"
                          (click)="retirer(vue.compte, champ.identifiant, champ.libelle)">
                    {{ t('ecran.regles-de-consignation.retirer') }}
                  </button>
                </li>
              }
            </ul>
          }
          <form class="recherche" (ngSubmit)="attribuer(vue.compte)">
            <div class="champ">
              <label for="champ-a-attribuer">{{ t('ecran.regles-de-consignation.champ-a-reconnaitre') }}</label>
              <select id="champ-a-attribuer" class="ts-champ__controle" name="champ" [(ngModel)]="champAAttribuer">
                <option value="">{{ t('ecran.regles-de-consignation.choisir') }}</option>
                @for (profession of professionsAAttribuer(); track profession.id) {
                  <option [value]="profession.id">{{ profession.libelle }}</option>
                }
              </select>
            </div>
            <button type="submit" class="ts-bouton" [disabled]="!champAAttribuer">{{ t('ecran.regles-de-consignation.reconnaitre-ce-champ') }}</button>
          </form>
          @if (vue.mouvements.length > 0) {
            <h4>{{ t('ecran.regles-de-consignation.registre') }}</h4>
            <ul class="registre" [attr.aria-label]="t('ecran.regles-de-consignation.registre-des-champs', { compte: vue.compte })">
              @for (mouvement of vue.mouvements; track $index) {
                <li>
                  {{ t(mouvement.attribution ? 'ecran.regles-de-consignation.attribue' : 'ecran.regles-de-consignation.retire', { champ: mouvement.champ.libelle, par: mouvement.par, le: (mouvement.le | date: 'medium') }) }}
                </li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-4);
    }
    .vide,
    .precision {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 68ch;
    }
    .erreur {
      margin: 0;
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
      max-width: 68ch;
      overflow-wrap: anywhere;
    }
    .liste,
    .registre {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-2);
    }
    .ligne {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-2);
      overflow-wrap: anywhere;
    }
    .ligne--action {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
    }
    .ligne__titre {
      margin: 0;
      font-weight: 600;
    }
    .ligne__meta {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
    }
    .formulaire,
    .recherche {
      display: grid;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-4);
      min-width: 0;
    }
    .recherche {
      grid-template-columns: minmax(0, 1fr);
    }
    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }
    .champ {
      display: grid;
      gap: var(--ts-espace-1);
      min-width: 0;
    }
    .champ .ts-champ__controle {
      min-height: 44px;
      box-sizing: border-box;
      inline-size: 100%;
      max-inline-size: 100%;
      min-inline-size: 0;
    }
    .champ > label {
      overflow-wrap: anywhere;
    }
    .champs {
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      padding: var(--ts-espace-3);
      margin: 0;
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-2);
      min-width: 0;
    }
    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
    }
    /* Cible de 44 px, comme les boutons de l'écran : la case, non seulement son libellé. */
    .case input {
      inline-size: 44px;
      block-size: 44px;
      margin: 0;
      flex: none;
    }
    button {
      min-height: 44px;
      justify-self: start;
      max-width: 100%;
      white-space: normal;
    }
  `,
})
export class ReglesDeConsignation implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_REGLES_DE_CONSIGNATION, ...LIBELLES_REFUS_EN_CLAIR });
  private readonly service = inject(ServiceReglesDeConsignation);
  private readonly notifications = inject(Notifications);

  protected readonly natures = NATURES(this.t);
  protected readonly regles = signal<readonly RegleDeConsignation[]>([]);
  protected readonly references = signal<readonly ReferenceConsignable[]>([]);
  protected readonly professions = signal<readonly OptionDeReferentiel[]>([]);
  protected readonly champsCoches = signal<ReadonlySet<string>>(new Set());
  protected readonly champsDuCompte = signal<ChampsDuCompte | null>(null);
  protected readonly annonce = signal('');
  protected readonly erreurDeRegle = signal('');
  private readonly natureChoisie = signal<NatureDeConsignation>('TYPE_DE_NOTE');

  /** Les valeurs actives que le catalogue de la nature choisie offre. */
  protected readonly referencesOffertes = computed(() =>
    this.references().filter((offerte) => offerte.nature === this.natureChoisie() && offerte.actif));

  protected get nature(): NatureDeConsignation {
    return this.natureChoisie();
  }
  protected reference = '';
  protected motifExige = true;
  protected compte = '';
  protected readonly intervenantsConnus = inject(IntervenantsConnus);
  protected champAAttribuer = '';

  /** Les champs qu'on peut encore reconnaître au compte affiché. */
  protected readonly professionsAAttribuer = computed(() => {
    const detenus = new Set((this.champsDuCompte()?.champs ?? []).map((champ) => champ.identifiant));
    return this.professions().filter((profession) => !detenus.has(profession.id));
  });

  async ngOnInit(): Promise<void> {
    const [references, professions] = await Promise.all([
      this.service.references(),
      this.service.options('profession'),
    ]);
    this.references.set(references);
    this.professions.set(professions);
    await this.rafraichir();
  }

  /** Le libellé que le catalogue donne à la référence; à défaut — valeur retirée —, la référence telle quelle. */
  protected libelleDe(regle: RegleDeConsignation): string {
    return this.references().find((offerte) => offerte.nature === regle.nature
      && offerte.reference === regle.reference)?.libelle ?? regle.reference;
  }

  protected libelleDeLaNature(nature: NatureDeConsignation): string {
    return NATURES(this.t).find((option) => option.valeur === nature)?.libelle ?? nature;
  }

  protected nomsDesChamps(regle: RegleDeConsignation): string {
    return regle.champs.map((champ) => champ.libelle).join(', ');
  }

  /** Chaque catégorie a son catalogue : la référence repart à vide. */
  protected changerLaNature(nature: NatureDeConsignation): void {
    this.natureChoisie.set(nature);
    this.reference = '';
    this.erreurDeRegle.set('');
  }

  protected basculerLeChamp(identifiant: string): void {
    const coches = new Set(this.champsCoches());
    if (coches.has(identifiant)) {
      coches.delete(identifiant);
    } else {
      coches.add(identifiant);
    }
    this.champsCoches.set(coches);
  }

  protected async definir(): Promise<void> {
    const reference = this.reference.trim();
    if (!reference) {
      return;
    }
    this.erreurDeRegle.set('');
    try {
      await this.service.definir(this.nature, reference, [...this.champsCoches()], this.motifExige);
    } catch (erreur) {
      // Le refus se lit dans le flux, sous le formulaire qui l'a provoqué; la saisie reste.
      this.erreurDeRegle.set(refusEnClair(erreur, this.t));
      return;
    }
    this.notifications.succes(this.t('ecran.regles-de-consignation.regle-de-consignation-enregistree'));
    this.annonce.set(this.t('ecran.regles-de-consignation.regle-de-consignation-enregistree'));
    this.reference = '';
    this.champsCoches.set(new Set());
    this.motifExige = true;
    await this.rafraichir();
  }

  protected async chargerLeCompte(): Promise<void> {
    const compte = this.compte.trim();
    if (!compte) {
      return;
    }
    await this.afficher(() => this.service.champsDe(compte), this.t('ecran.regles-de-consignation.champs-de-affiches', { compte }));
  }

  protected async attribuer(compte: string): Promise<void> {
    const champ = this.champAAttribuer;
    if (!champ) {
      return;
    }
    await this.afficher(() => this.service.attribuer(compte, champ), this.t('ecran.regles-de-consignation.champ-d-exercice-reconnu'));
    this.champAAttribuer = '';
  }

  protected async retirer(compte: string, champ: string, libelle: string): Promise<void> {
    await this.afficher(() => this.service.retirer(compte, champ), this.t('ecran.regles-de-consignation.champ-retire', { libelle }));
  }

  private async afficher(appel: () => Promise<ChampsDuCompte>, message: string): Promise<void> {
    try {
      this.champsDuCompte.set(await appel());
      this.annonce.set(message);
    } catch {
      // L'intercepteur explique le refus; l'affichage précédent reste.
    }
  }

  private async rafraichir(): Promise<void> {
    try {
      this.regles.set(await this.service.regles());
    } catch {
      this.regles.set([]);
    }
  }
}

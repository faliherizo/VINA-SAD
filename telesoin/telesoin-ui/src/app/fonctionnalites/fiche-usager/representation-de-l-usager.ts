import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  Injector,
  afterNextRender,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { ChampAutocompletion, Suggestion } from '../../partage/champ-autocompletion';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { ValeurDeReferentiel } from '../../partage/selection-referentiel';
import { ChoixDeLaRemise } from './choix-de-la-remise';
import { LIBELLES_REPRESENTATION_DE_L_USAGER } from './libelles-representation-de-l-usager';
import { RemiseDeLInvitation } from './remise-de-l-invitation';
import { ServiceFicheUsager } from './service-fiche-usager';
import { DemandeDeRemise, InvitationRemise } from './service-portail-de-l-usager';
import {
  EtatDeLaRepresentation,
  MotifDeFinDeRepresentation,
  Representant,
  ServiceRepresentationDeLUsager,
  TitreDuRepresentant,
  VueRepresentation,
} from './service-representation-de-l-usager';

/** Un code remis, et à qui : il ne vit que dans ce signal, le temps de le remettre. */
interface CodeAffiche {
  readonly remise: InvitationRemise;
  readonly qui: string;
}

/** Le formulaire ouvert : un seul à la fois, dans le flux de la carte. */
type Formulaire =
  | { readonly geste: 'consigner' }
  | { readonly geste: 'designer' }
  | { readonly geste: 'inviter' }
  | { readonly geste: 'reviser'; readonly representant: Representant };

/** Le geste qui attend sa confirmation, dans le flux de la carte : aucune fenêtre ne recouvre la fiche. */
type Confirmation = { readonly geste: 'lever' } | { readonly geste: 'fin'; readonly representant: Representant };

/** Le titre en saisie : la qualité, la pièce, l'échéance (vide : celle que l'établissement propose). */
interface TitreSaisi {
  qualite: string;
  nature: string;
  reference: string;
  echeance: string;
}

const ATTRIBUT_EXIGE_UNE_PIECE = 'exigeUnePieceJustificative';

type CleDeLibelle = keyof typeof LIBELLES_REPRESENTATION_DE_L_USAGER;

/**
 * La représentation et l'inaptitude, à la fiche de l'usager (US-646, ADR-0263) : l'âge et le seuil du compte propre,
 * l'inaptitude consignée et levée, le représentant désigné par son compte ou invité, sa revue et sa fin.
 *
 * <p>Comme l'accès au portail, chaque formulaire et chaque confirmation s'ouvrent dans le flux de la carte, le code de
 * remise ne s'affiche qu'une fois, et chaque résultat s'annonce dans une région polie.
 */
@Component({
  selector: 'ts-representation-de-l-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChampAutocompletion, ChoixDeLaRemise, DateRegionale, FormsModule, NgTemplateOutlet, Pagination,
    RemiseDeLInvitation],
  styles: `
    :host {
      display: block;
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    .aide,
    .vide,
    .ligne__meta {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .proprietes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
      gap: var(--ts-espace-3) var(--ts-espace-5);
      margin: var(--ts-espace-2) 0;
    }

    .proprietes div {
      min-width: 0;
    }

    .proprietes dt {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .proprietes dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .liste {
      list-style: none;
      margin: 0 0 var(--ts-espace-3);
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne__principal {
      min-width: 0;
      flex: 1 1 14rem;
      overflow-wrap: anywhere;
    }

    .ligne__principal p {
      margin: var(--ts-espace-1) 0 0;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    .ts-bouton {
      min-height: 44px;
      max-width: 100%;
      white-space: normal;
    }

    .encadre {
      display: grid;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      margin: var(--ts-espace-3) 0;
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .encadre h3,
    .encadre p {
      margin: 0;
    }

    .avertissement {
      margin: var(--ts-espace-2) 0;
      padding: var(--ts-espace-3);
      border-left: 4px solid var(--ts-vigilance);
      background: var(--ts-surface-attenuee);
      overflow-wrap: anywhere;
    }

    fieldset {
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
      display: grid;
      gap: var(--ts-espace-3);
    }

    legend {
      padding: 0 var(--ts-espace-1);
      font-weight: 600;
    }

    .ts-champ__controle {
      min-height: 44px;
      max-width: 100%;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
    }

    .annonce:empty {
      display: none;
    }

    .annonce {
      margin: 0 0 var(--ts-espace-3);
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-representation">
      <div class="ts-carte__entete">
        <h2 id="titre-representation" tabindex="-1">{{ t('ecran.representation-de-l-usager.titre') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">{{ t('ecran.representation-de-l-usager.precision-du-titre') }}</p>
        <p class="annonce" role="status" aria-live="polite">{{ annonce() }}</p>

        @if (indisponible()) {
          <p class="vide">{{ t('ecran.representation-de-l-usager.indisponible') }}</p>
        } @else if (vue(); as carte) {
          @if (code(); as affiche) {
            <ts-remise-de-l-invitation [remise]="affiche.remise" [qui]="affiche.qui" (retiree)="retirerLeCode()"
                                       (annonce)="annoncer($event)" />
          }

          <dl class="proprietes">
            <div>
              <dt>{{ t('ecran.representation-de-l-usager.age') }}</dt>
              <dd>{{ t('ecran.representation-de-l-usager.age-valeur', { age: carte.age }) }}</dd>
            </div>
            <div>
              <dt>{{ t('ecran.representation-de-l-usager.seuil') }}</dt>
              <dd>{{ t('ecran.representation-de-l-usager.seuil-valeur', { seuil: carte.seuil }) }}</dd>
            </div>
          </dl>
          @if (carte.sousLeSeuil) {
            <p class="avertissement">{{ t('ecran.representation-de-l-usager.sous-le-seuil', { seuil: carte.seuil }) }}</p>
          }
          <p class="aide">{{ regles(carte) }}</p>

          <h3 id="titre-inaptitude">{{ t('ecran.representation-de-l-usager.titre-inaptitude') }}</h3>
          @if (carte.inaptitude; as inaptitude) {
            <div class="avertissement">
              <p><strong>{{ t('ecran.representation-de-l-usager.inaptitude-en-vigueur', { le: (inaptitude.constateeLe | date: 'longDate') }) }}</strong></p>
              <p>{{ inaptitude.precision }}</p>
              <p class="ligne__meta">{{ t('ecran.representation-de-l-usager.inaptitude-consignee-par', { par: inaptitude.consigneePar, le: (inaptitude.consigneeLe | date: 'medium') }) }}</p>
            </div>
            <p class="aide">{{ t('ecran.representation-de-l-usager.effet-inaptitude') }}</p>
          } @else {
            <p class="vide">{{ t('ecran.representation-de-l-usager.aucune-inaptitude') }}</p>
          }
          @if (confirmation()?.geste === 'lever') {
            <ng-container [ngTemplateOutlet]="confirmer" />
          } @else if (formulaire()?.geste === 'consigner') {
            <form class="encadre" novalidate (ngSubmit)="consigner()" aria-labelledby="titre-formulaire-inaptitude"
                  [attr.aria-describedby]="erreur() ? 'erreur-representation' : null">
              <h3 id="titre-formulaire-inaptitude" tabindex="-1">{{ t('ecran.representation-de-l-usager.titre-consigner') }}</h3>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="inaptitude-constatee-le">{{ t('ecran.representation-de-l-usager.constatee-le') }}</label>
                <input id="inaptitude-constatee-le" class="ts-champ__controle" type="date" name="constateeLe" required
                       aria-describedby="aide-inaptitude-constatee-le" [(ngModel)]="constateeLe" />
                <span id="aide-inaptitude-constatee-le" class="ts-champ__aide">{{ t('ecran.representation-de-l-usager.aide-constatee-le') }}</span>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="inaptitude-precision">{{ t('ecran.representation-de-l-usager.precision') }}</label>
                <textarea id="inaptitude-precision" class="ts-champ__controle" name="precision" rows="3" maxlength="500" required
                          aria-describedby="aide-inaptitude-precision" [(ngModel)]="precision"></textarea>
                <span id="aide-inaptitude-precision" class="ts-champ__aide">{{ t('ecran.representation-de-l-usager.aide-precision') }}</span>
              </div>
              <ng-container [ngTemplateOutlet]="erreurEtActions"
                            [ngTemplateOutletContext]="{ soumettre: t('ecran.representation-de-l-usager.confirmer-consigner') }" />
            </form>
          } @else if (!confirmation() && !formulaire()) {
            <div class="actions">
              @if (carte.inaptitude) {
                <button id="representation-lever" type="button" class="ts-bouton ts-bouton--danger" (click)="demanderDeLever()">
                  {{ t('ecran.representation-de-l-usager.lever') }}
                </button>
              } @else {
                <button id="representation-consigner" type="button" class="ts-bouton" (click)="ouvrir({ geste: 'consigner' })">
                  {{ t('ecran.representation-de-l-usager.consigner') }}
                </button>
              }
            </div>
          }
          @if (carte.inaptitudesLevees.length > 0) {
            <h4 id="titre-inaptitudes-levees" class="aide">{{ t('ecran.representation-de-l-usager.inaptitudes-levees') }}</h4>
            <ul class="liste" aria-labelledby="titre-inaptitudes-levees">
              @for (levee of carte.inaptitudesLevees; track levee.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p>{{ levee.precision }}</p>
                    <p class="ligne__meta">{{ t('ecran.representation-de-l-usager.inaptitude-levee-meta', { constatee: (levee.constateeLe | date: 'longDate'), par: levee.leveePar, le: (levee.leveeLe | date: 'medium') }) }}</p>
                  </div>
                </li>
              }
            </ul>
          }

          <h3 id="titre-representants">{{ t('ecran.representation-de-l-usager.titre-representants') }}</h3>
          @if (carte.representants.length > 0) {
            <ul class="liste" aria-labelledby="titre-representants">
              @for (representant of pagesDesRepresentants.elements(); track representant.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ representant.nom }}</strong> · {{ qualiteEnClair(representant.qualite) }}
                    <p><span [class]="'ts-badge ' + badge(representant.etat)">{{ etatEnClair(representant.etat) }}</span></p>
                    <p class="ligne__meta">{{ representant.compte ? t('ecran.representation-de-l-usager.compte', { compte: representant.compte }) : t('ecran.representation-de-l-usager.sans-compte') }}</p>
                    <p class="ligne__meta">{{ representant.piece ? t('ecran.representation-de-l-usager.piece', { nature: representant.piece.nature, reference: representant.piece.reference }) : t('ecran.representation-de-l-usager.sans-piece') }}</p>
                    <p class="ligne__meta">{{ t('ecran.representation-de-l-usager.revue-le', { le: (representant.echeanceDeRevue | date: 'longDate') }) }}</p>
                    <p class="ligne__meta">{{ t('ecran.representation-de-l-usager.designe-par', { par: representant.gestes.designePar, le: (representant.gestes.designeLe | date: 'medium') }) }}</p>
                    @if (representant.gestes.revuePar) {
                      <p class="ligne__meta">{{ t('ecran.representation-de-l-usager.revu-par', { par: representant.gestes.revuePar, le: (representant.gestes.revueLe | date: 'medium') }) }}</p>
                    }
                    @if (representant.gestes.finPar && representant.motifDeFin) {
                      <p class="ligne__meta">{{ t('ecran.representation-de-l-usager.fin-par', { par: representant.gestes.finPar, le: (representant.gestes.finLe | date: 'medium'), motif: motifEnClair(representant.motifDeFin) }) }}</p>
                    }
                  </div>
                  @if (representant.etat !== 'TERMINEE' && !confirmation() && !formulaire()) {
                    <div class="actions">
                      <button type="button" class="ts-bouton" (click)="ouvrir({ geste: 'reviser', representant })">
                        {{ t('ecran.representation-de-l-usager.reviser', { nom: representant.nom }) }}
                      </button>
                      <button type="button" class="ts-bouton ts-bouton--danger" (click)="demanderLaFin(representant)">
                        {{ t('ecran.representation-de-l-usager.mettre-fin', { nom: representant.nom }) }}
                      </button>
                    </div>
                  }
                </li>
              }
            </ul>
            <ts-pagination [pagination]="pagesDesRepresentants" [objet]="t('ecran.representation-de-l-usager.representants')" />
          } @else {
            <p class="vide">{{ t('ecran.representation-de-l-usager.aucun-representant') }}</p>
          }
          @if (confirmation()?.geste === 'fin') {
            <ng-container [ngTemplateOutlet]="confirmer" />
          }

          @if (formulaireDuTitre(); as ouvert) {
            <form class="encadre" novalidate (ngSubmit)="soumettreLeTitre(ouvert)" aria-labelledby="titre-formulaire-representant"
                  [attr.aria-describedby]="erreur() ? 'erreur-representation' : null">
              <h3 id="titre-formulaire-representant" tabindex="-1">{{ titreDuFormulaire(ouvert) }}</h3>
              @if (ouvert.geste === 'designer') {
                <ts-champ-autocompletion
                  identifiant="representation-representant"
                  nom="representation-representant"
                  [intitule]="t('ecran.representation-de-l-usager.representant')"
                  [indication]="t('ecran.representation-de-l-usager.indication-representant')"
                  [aide]="t('ecran.representation-de-l-usager.aide-representant')"
                  [requis]="true"
                  [afficherLeLibelle]="true"
                  [rechercher]="chercherDesProches"
                  [(valeur)]="representantSaisi"
                  (choisie)="retenirLeRepresentant($event)"
                />
              } @else if (ouvert.geste === 'inviter') {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="representation-nom">{{ t('ecran.representation-de-l-usager.nom') }}</label>
                  <input id="representation-nom" class="ts-champ__controle" name="nom" maxlength="128" required autocomplete="off"
                         aria-describedby="aide-representation-nom" [(ngModel)]="nom" />
                  <span id="aide-representation-nom" class="ts-champ__aide">{{ t('ecran.representation-de-l-usager.aide-nom') }}</span>
                </div>
              }
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="representation-qualite">{{ t('ecran.representation-de-l-usager.qualite') }}</label>
                <select id="representation-qualite" class="ts-champ__controle" name="qualite" required
                        aria-describedby="aide-representation-qualite" [(ngModel)]="titre.qualite">
                  <option value="" disabled>—</option>
                  @for (qualite of qualitesActives(); track qualite.id) {
                    <option [value]="qualite.id">{{ qualite.libelle }}</option>
                  }
                </select>
                <span id="aide-representation-qualite" class="ts-champ__aide">{{ t('ecran.representation-de-l-usager.aide-qualite') }}</span>
              </div>
              <fieldset aria-describedby="aide-representation-piece">
                <legend>{{ t('ecran.representation-de-l-usager.legende-piece') }}</legend>
                <p id="aide-representation-piece" class="aide">{{ t('ecran.representation-de-l-usager.aide-piece') }}</p>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="representation-nature">{{ t('ecran.representation-de-l-usager.nature') }}</label>
                  <input id="representation-nature" class="ts-champ__controle" name="nature" maxlength="200" autocomplete="off"
                         [attr.aria-required]="exigeUnePiece()" [(ngModel)]="titre.nature" />
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="representation-reference">{{ t('ecran.representation-de-l-usager.reference') }}</label>
                  <input id="representation-reference" class="ts-champ__controle" name="reference" maxlength="200" autocomplete="off"
                         [attr.aria-required]="exigeUnePiece()" [(ngModel)]="titre.reference" />
                </div>
              </fieldset>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="representation-echeance">{{ t('ecran.representation-de-l-usager.echeance') }}</label>
                <input id="representation-echeance" class="ts-champ__controle" type="date" name="echeance"
                       aria-describedby="aide-representation-echeance" [(ngModel)]="titre.echeance" />
                <span id="aide-representation-echeance" class="ts-champ__aide">{{ aideDeLEcheance(carte) }}</span>
              </div>
              @if (ouvert.geste === 'inviter') {
                <ts-choix-de-la-remise identifiant="remise-representant" [enMainPropreSeulement]="true" [(remise)]="remise" />
              }
              <ng-container [ngTemplateOutlet]="erreurEtActions" [ngTemplateOutletContext]="{ soumettre: soumission(ouvert) }" />
            </form>
          } @else if (!confirmation() && !formulaire()) {
            <div class="actions">
              <button id="representation-designer" type="button" class="ts-bouton" (click)="ouvrir({ geste: 'designer' })">
                {{ t('ecran.representation-de-l-usager.designer') }}
              </button>
              <button id="representation-inviter" type="button" class="ts-bouton" (click)="ouvrir({ geste: 'inviter' })">
                {{ t('ecran.representation-de-l-usager.inviter') }}
              </button>
            </div>
          }
        } @else {
          <p class="vide">{{ t('ecran.representation-de-l-usager.chargement') }}</p>
        }
      </div>
    </section>

    <ng-template #erreurEtActions let-soumettre="soumettre">
      @if (erreur(); as message) {
        <p id="erreur-representation" class="erreur" role="alert">{{ message }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours()">{{ soumettre }}</button>
        <button type="button" class="ts-bouton" (click)="fermerLeFormulaire()">{{ t('ecran.representation-de-l-usager.annuler') }}</button>
      </div>
    </ng-template>

    <ng-template #confirmer>
      @if (confirmation(); as attente) {
        <div class="encadre" role="group" aria-labelledby="question-representation">
          <p id="question-representation" tabindex="-1">{{ question(attente) }}</p>
          <div class="actions">
            <button type="button" class="ts-bouton ts-bouton--danger" [disabled]="enCours()" (click)="confirmerLeGeste(attente)">
              {{ attente.geste === 'lever' ? t('ecran.representation-de-l-usager.oui-lever') : t('ecran.representation-de-l-usager.oui-mettre-fin') }}
            </button>
            <button type="button" class="ts-bouton" (click)="annulerLeGeste()">{{ t('ecran.representation-de-l-usager.annuler') }}</button>
          </div>
        </div>
      }
    </ng-template>
  `,
})
export class RepresentationDeLUsager {
  protected readonly t = libellesDeLEcran(LIBELLES_REPRESENTATION_DE_L_USAGER);
  private readonly service = inject(ServiceRepresentationDeLUsager);
  private readonly fiches = inject(ServiceFicheUsager);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injecteur = inject(Injector);
  private readonly dates = new DateRegionale();
  private readonly libelles = inject(LibellesDeLInterface);

  /** Identifiant de l'usager. */
  readonly usager = input.required<string>();

  protected readonly vue = signal<VueRepresentation | null>(null);
  protected readonly qualites = signal<readonly ValeurDeReferentiel[]>([]);
  protected readonly indisponible = signal(false);
  protected readonly code = signal<CodeAffiche | null>(null);
  protected readonly confirmation = signal<Confirmation | null>(null);
  protected readonly formulaire = signal<Formulaire | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly annonce = signal('');
  protected readonly enCours = signal(false);

  protected constateeLe = '';
  protected precision = '';
  protected representantSaisi = '';
  protected nom = '';
  protected titre: TitreSaisi = { qualite: '', nature: '', reference: '', echeance: '' };
  protected remise: DemandeDeRemise = this.remiseParDefaut();
  private representantChoisi: Suggestion | null = null;

  protected readonly pagesDesRepresentants = new PaginationLocale(() => this.vue()?.representants);

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
    effect(() => {
      this.libelles.langueChoisie();
      void this.lireLesQualites();
    });
    // Quitter l'écran efface le code : il ne survit pas au composant qui l'a montré.
    inject(DestroyRef).onDestroy(() => this.code.set(null));
  }

  /** Les comptes de proche de l'établissement, dès trois lettres (ADR-0239); la valeur est le compte. */
  protected readonly chercherDesProches = async (saisie: string): Promise<readonly Suggestion[]> =>
    (await this.fiches.chercherDesProches(saisie)).map((proche) => ({
      valeur: proche.details ?? proche.valeur, libelle: proche.libelle, details: proche.details,
    }));

  /** Le formulaire du titre — désigner, inviter ou revoir —, que l'inaptitude n'ouvre pas. */
  protected formulaireDuTitre(): Exclude<Formulaire, { geste: 'consigner' }> | null {
    const ouvert = this.formulaire();
    return ouvert && ouvert.geste !== 'consigner' ? ouvert : null;
  }

  protected qualitesActives(): readonly ValeurDeReferentiel[] {
    return this.qualites().filter((qualite) => qualite.active);
  }

  protected exigeUnePiece(): boolean {
    const choisie = this.qualites().find((qualite) => qualite.id === this.titre.qualite);
    return choisie?.attributs?.[ATTRIBUT_EXIGE_UNE_PIECE] !== 'false';
  }

  protected qualiteEnClair(qualite: string): string {
    return this.qualites().find((valeur) => valeur.id === qualite)?.libelle
      ?? this.t('ecran.representation-de-l-usager.qualite-inconnue');
  }

  protected etatEnClair(etat: EtatDeLaRepresentation): string {
    return this.t(`ecran.representation-de-l-usager.etat.${enCle(etat)}` as CleDeLibelle);
  }

  protected motifEnClair(motif: MotifDeFinDeRepresentation): string {
    return this.t(`ecran.representation-de-l-usager.motif.${enCle(motif)}` as CleDeLibelle);
  }

  protected badge(etat: EtatDeLaRepresentation): string {
    switch (etat) {
      case 'EN_VIGUEUR':
        return 'ts-badge--succes';
      case 'A_REVISER':
      case 'REVUE_ECHUE':
        return 'ts-badge--vigilance';
      case 'EN_ATTENTE_DE_L_ACTIVATION':
        return 'ts-badge--information';
      default:
        return 'ts-badge--neutre';
    }
  }

  protected regles(carte: VueRepresentation): string {
    return this.t('ecran.representation-de-l-usager.regles', {
      retrait: this.t(carte.regles.retraitALEcheance ? 'ecran.representation-de-l-usager.regles.retrait'
        : 'ecran.representation-de-l-usager.regles.sans-retrait'),
      parent: this.t(carte.regles.accesDuParentApresLeSeuil ? 'ecran.representation-de-l-usager.regles.parent-maintenu'
        : 'ecran.representation-de-l-usager.regles.parent-retire'),
    });
  }

  protected aideDeLEcheance(carte: VueRepresentation): string {
    return this.t('ecran.representation-de-l-usager.aide-echeance', {
      le: this.dates.transform(carte.echeanceProposee, 'longDate') ?? carte.echeanceProposee,
      mois: carte.regles.delaiDeRevueEnMois, jours: carte.regles.preavisDeRevueEnJours,
    });
  }

  protected titreDuFormulaire(ouvert: Exclude<Formulaire, { geste: 'consigner' }>): string {
    switch (ouvert.geste) {
      case 'designer':
        return this.t('ecran.representation-de-l-usager.titre-designer');
      case 'inviter':
        return this.t('ecran.representation-de-l-usager.titre-inviter');
      default:
        return this.t('ecran.representation-de-l-usager.titre-reviser', { nom: ouvert.representant.nom });
    }
  }

  protected soumission(ouvert: Exclude<Formulaire, { geste: 'consigner' }>): string {
    switch (ouvert.geste) {
      case 'designer':
        return this.t('ecran.representation-de-l-usager.confirmer-designer');
      case 'inviter':
        return this.t('ecran.representation-de-l-usager.emettre-invitation');
      default:
        return this.t('ecran.representation-de-l-usager.confirmer-reviser');
    }
  }

  protected question(attente: Confirmation): string {
    return attente.geste === 'lever'
      ? this.t('ecran.representation-de-l-usager.confirmer-lever')
      : this.t('ecran.representation-de-l-usager.confirmer-fin', { nom: attente.representant.nom });
  }

  protected ouvrir(formulaire: Formulaire): void {
    this.formulaire.set(formulaire);
    this.erreur.set(null);
    this.constateeLe = '';
    this.precision = '';
    this.representantSaisi = '';
    this.representantChoisi = null;
    this.nom = '';
    this.remise = this.remiseParDefaut();
    this.titre = formulaire.geste === 'reviser'
      ? { qualite: formulaire.representant.qualite, nature: formulaire.representant.piece?.nature ?? '',
        reference: formulaire.representant.piece?.reference ?? '', echeance: '' }
      : { qualite: '', nature: '', reference: '', echeance: '' };
    this.focaliser(formulaire.geste === 'consigner' ? '#titre-formulaire-inaptitude' : '#titre-formulaire-representant');
  }

  protected fermerLeFormulaire(): void {
    const ferme = this.formulaire();
    this.formulaire.set(null);
    this.erreur.set(null);
    this.focaliser(ferme?.geste === 'consigner' ? '#representation-consigner' : '#titre-representants');
  }

  protected retenirLeRepresentant(representant: Suggestion): void {
    this.representantChoisi = representant;
    this.erreur.set(null);
  }

  protected demanderDeLever(): void {
    this.confirmation.set({ geste: 'lever' });
    this.focaliser('#question-representation');
  }

  protected demanderLaFin(representant: Representant): void {
    this.confirmation.set({ geste: 'fin', representant });
    this.focaliser('#question-representation');
  }

  protected annulerLeGeste(): void {
    this.confirmation.set(null);
    this.focaliser('#titre-representation');
  }

  protected async confirmerLeGeste(attente: Confirmation): Promise<void> {
    await this.agir(async () => {
      if (attente.geste === 'lever') {
        await this.service.leverLInaptitude(this.usager());
        this.annoncer(this.t('ecran.representation-de-l-usager.inaptitude-levee'));
      } else {
        await this.service.mettreFin(this.usager(), attente.representant.identifiant);
        this.annoncer(this.t('ecran.representation-de-l-usager.fin-prononcee', { nom: attente.representant.nom }));
      }
      this.confirmation.set(null);
      await this.relire();
      this.focaliser('#titre-representation');
    });
  }

  protected async consigner(): Promise<void> {
    if (!this.constateeLe || !this.precision.trim()) {
      this.erreur.set(this.t('ecran.representation-de-l-usager.inaptitude-incomplete'));
      return;
    }
    this.erreur.set(null);
    await this.agir(async () => {
      await this.service.consignerLInaptitude(this.usager(), this.constateeLe, this.precision);
      this.formulaire.set(null);
      this.annoncer(this.t('ecran.representation-de-l-usager.inaptitude-consignee'));
      await this.relire();
      this.focaliser('#titre-inaptitude');
    });
  }

  protected async soumettreLeTitre(ouvert: Exclude<Formulaire, { geste: 'consigner' }>): Promise<void> {
    const manque = this.manque(ouvert);
    this.erreur.set(manque);
    if (manque) {
      return;
    }
    const titre = this.titreSaisi();
    await this.agir(async () => {
      if (ouvert.geste === 'designer') {
        await this.service.designer(this.usager(), this.representantChoisi!.valeur, titre);
        this.annoncer(this.t('ecran.representation-de-l-usager.designe', { nom: this.representantChoisi!.libelle }));
      } else if (ouvert.geste === 'inviter') {
        const invitee = await this.service.inviter(this.usager(), this.nom, titre, this.remise);
        this.code.set({ remise: invitee.invitation, qui: this.nom.trim() });
        this.annoncer(this.t('ecran.representation-de-l-usager.invitation-emise'));
      } else {
        await this.service.reviser(this.usager(), ouvert.representant.identifiant, titre);
        this.annoncer(this.t('ecran.representation-de-l-usager.revue-enregistree'));
      }
      this.formulaire.set(null);
      await this.relire();
      this.focaliser(ouvert.geste === 'inviter' ? '#titre-code' : '#titre-representants');
    });
  }

  protected retirerLeCode(): void {
    this.code.set(null);
    this.annoncer(this.t('ecran.representation-de-l-usager.code-retire'));
    this.focaliser('#titre-representation');
  }

  protected annoncer(message: string): void {
    this.annonce.set(message);
  }

  private manque(ouvert: Exclude<Formulaire, { geste: 'consigner' }>): string | null {
    if (ouvert.geste === 'designer'
      && (!this.representantChoisi || this.representantChoisi.libelle !== this.representantSaisi)) {
      return this.t('ecran.representation-de-l-usager.choisir-un-representant');
    }
    if (ouvert.geste === 'inviter' && !this.nom.trim()) {
      return this.t('ecran.representation-de-l-usager.nom-vide');
    }
    if (!this.titre.qualite) {
      return this.t('ecran.representation-de-l-usager.qualite-vide');
    }
    return !this.titre.nature.trim() === !this.titre.reference.trim()
      ? null : this.t('ecran.representation-de-l-usager.piece-incomplete');
  }

  private titreSaisi(): TitreDuRepresentant {
    return {
      qualite: this.titre.qualite,
      natureDeLaPiece: this.titre.nature.trim() || null,
      referenceDeLaPiece: this.titre.reference.trim() || null,
      echeanceDeRevue: this.titre.echeance || null,
    };
  }

  /** Un geste à la fois; un refus est présenté par l'intercepteur, la carte reste telle quelle. */
  private async agir(geste: () => Promise<void>): Promise<void> {
    this.enCours.set(true);
    try {
      await geste();
    } catch {
      // L'intercepteur annonce le refus traduit : pièce exigée, échéance invalide, représentant déjà désigné…
    } finally {
      this.enCours.set(false);
    }
  }

  private async relire(): Promise<void> {
    await this.lire(this.usager());
  }

  private async lire(usager: string): Promise<void> {
    try {
      this.vue.set(await this.service.lire(usager));
      this.indisponible.set(false);
    } catch {
      // L'intercepteur l'a dit; la carte le redit sans rien montrer d'autre.
      this.indisponible.set(true);
    }
  }

  private async lireLesQualites(): Promise<void> {
    try {
      this.qualites.set(await this.service.qualites());
    } catch {
      // Sans le référentiel, la carte nomme la qualité « retirée » et le formulaire ne propose rien : rien n'est inventé.
      this.qualites.set([]);
    }
  }

  /** À l'écran, messages dans la langue de l'interface : le personnel choisit autrement au besoin. */
  private remiseParDefaut(): DemandeDeRemise {
    return { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE',
      langue: this.libelles.langueServie() === 'en' ? 'en-CA' : 'fr-CA' };
  }

  private focaliser(selecteur: string): void {
    afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>(selecteur)?.focus(),
      { injector: this.injecteur });
  }
}

/** « EN_ATTENTE_DE_L_ACTIVATION » → « en-attente-de-l-activation ». */
function enCle(valeur: string): string {
  return valeur.toLowerCase().replaceAll('_', '-');
}

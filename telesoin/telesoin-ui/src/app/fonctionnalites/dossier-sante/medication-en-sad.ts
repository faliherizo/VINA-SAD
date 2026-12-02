import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Choix, choixProposes } from '../organisation/service-organisation';
import { LIBELLES_MEDICATION_EN_SAD } from './libelles-medication-en-sad';
import {
  Administration,
  EtatDAdministration,
  IssueDAdministration,
  MedicationEnSad as VueDeLaMedication,
  Observation,
  SaisieDAdministration,
  SaisieDeSuivi,
  ServiceMedicationEnSad,
} from './service-medication-en-sad';

type Cle = keyof typeof LIBELLES_MEDICATION_EN_SAD;

/** Le badge de chaque état : la couleur double le texte, jamais seule (WCAG 1.4.1). */
const BADGES: Readonly<Record<EtatDAdministration, { classe: string; cle: Cle }>> = {
  A_FAIRE: { classe: 'ts-badge--information', cle: 'ecran.medication-en-sad.etat-a-faire' },
  REALISEE: { classe: 'ts-badge--neutre', cle: 'ecran.medication-en-sad.etat-realisee' },
  CONSIGNEE: { classe: 'ts-badge--succes', cle: 'ecran.medication-en-sad.etat-consignee' },
  CORRIGEE: { classe: 'ts-badge--neutre', cle: 'ecran.medication-en-sad.etat-corrigee' },
};

const ISSUES: Readonly<Record<IssueDAdministration, Cle>> = {
  PREVUE: 'ecran.medication-en-sad.issue-prevue',
  DONNEE: 'ecran.medication-en-sad.issue-donnee',
  NON_DONNEE: 'ecran.medication-en-sad.issue-non-donnee',
};

/** L'heure locale d'un instant, au format d'un champ date et heure (« 2026-12-01T08:00 »). */
function heureLocale(instant: Date): string {
  const decale = new Date(instant.getTime() - instant.getTimezoneOffset() * 60_000);
  return decale.toISOString().slice(0, 16);
}

/**
 * La médication en SAD de l'usager (addenda 1, Q40; critères 4.1 et 3.2; ADR-0176) : les administrations des
 * médicaments du profil — prévues, données, non données, corrigées par addendum — et le suivi infirmier — adhésion,
 * effets, réactions, intervention, réaction versée au volet allergique, tâche de suivi. Le circuit pharmaceutique n'y
 * est pas : rien ne valide, ne prépare ni ne distribue.
 *
 * <p>Les droits se décident au serveur — consignation, champ d'exercice de l'acte délégué par voie, portée d'équipe —;
 * l'écran ne fait que masquer ce que la permission ne permet pas. Les formulaires s'ouvrent dans le flux de la carte, à
 * la place des boutons : rien ne recouvre la page.
 */
@Component({
  selector: 'ts-medication-en-sad',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: `
    .aide,
    .vide,
    .ligne__meta {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    /* À 320 px, texte espacé (WCAG 1.4.12), le titre et ses deux boutons passent sur deux lignes plutôt que déborder. */
    .ts-carte__entete {
      flex-wrap: wrap;
      row-gap: var(--ts-espace-2);
    }

    .boutons,
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      min-width: 0;
      max-width: 100%;
    }

    .boutons .ts-bouton {
      white-space: normal;
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ligne__titre {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: center;
    }

    .ligne__titre .boutons {
      margin-inline-start: auto;
    }

    .ligne__texte {
      margin: var(--ts-espace-2) 0 0;
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
      margin: var(--ts-espace-3) 0 var(--ts-espace-4);
    }

    .formulaire h3 {
      margin: 0;
    }

    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(13rem, 1fr));
      gap: var(--ts-espace-3);
    }

    .ts-champ {
      min-width: 0;
    }

    .case {
      display: flex;
      gap: var(--ts-espace-2);
      align-items: center;
      min-height: 44px;
    }

    .case input {
      width: 1.5rem;
      height: 1.5rem;
      flex: none;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-medication-en-sad">
      <div class="ts-carte__entete">
        <h2 id="titre-medication-en-sad">{{ t('ecran.medication-en-sad.titre') }}</h2>
        @if (peutConsigner() && lu() && !indisponible() && !formulaireOuvert()) {
          <div class="boutons">
            <button type="button" class="ts-bouton" [disabled]="actifs().length === 0" (click)="ouvrirAdministration(null, null)">
              {{ t('ecran.medication-en-sad.administrer') }}
            </button>
            <button type="button" class="ts-bouton" (click)="ouvrirSuivi(null)">{{ t('ecran.medication-en-sad.suivre') }}</button>
          </div>
        }
      </div>
      <div class="ts-carte__corps">
        <p class="aide">{{ t('ecran.medication-en-sad.precision-du-titre') }}</p>

        @if (administration(); as formulaire) {
          <form class="formulaire" novalidate (ngSubmit)="enregistrerAdministration()" aria-labelledby="titre-saisie-administration"
                [attr.aria-describedby]="incomplet() ? 'erreur-medication-en-sad' : null">
            <h3 id="titre-saisie-administration">{{ titreDeLAdministration() }}</h3>
            <div class="grille">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="administration-medicament">{{ t('ecran.medication-en-sad.medicament') }}</label>
                <select id="administration-medicament" class="ts-champ__controle" name="medicament" required
                        [disabled]="!!formulaire.realise || !!formulaire.corrige"
                        [(ngModel)]="formulaire.medicament" (ngModelChange)="choisirLeMedicament($event)">
                  <option value="">{{ t('ecran.medication-en-sad.choisir-un-medicament') }}</option>
                  @for (medicament of medicamentsProposes(); track medicament.identifiant) {
                    <option [value]="medicament.identifiant">{{ medicament.denomination }} — {{ medicament.posologie }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="administration-issue">{{ t('ecran.medication-en-sad.issue') }}</label>
                <select id="administration-issue" class="ts-champ__controle" name="issue" [(ngModel)]="formulaire.issue">
                  @for (issue of issuesProposees(); track issue) {
                    <option [value]="issue">{{ t(libelleDIssue(issue)) }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="administration-voie">{{ t('ecran.medication-en-sad.voie') }}</label>
                <select id="administration-voie" class="ts-champ__controle" name="voie" [(ngModel)]="formulaire.voie">
                  @for (voie of voiesProposees(); track voie.id) {
                    <option [value]="voie.id">{{ voie.libelle }}</option>
                  }
                </select>
              </div>
            </div>
            <div class="grille">
              @if (formulaire.issue === 'PREVUE') {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="administration-prevue-a">{{ t('ecran.medication-en-sad.heure-prevue') }}</label>
                  <input id="administration-prevue-a" type="datetime-local" class="ts-champ__controle" name="prevueA" required
                         [(ngModel)]="formulaire.prevueA" />
                </div>
              }
              @if (formulaire.issue === 'DONNEE') {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="administration-administree-a">{{ t('ecran.medication-en-sad.heure-d-administration') }}</label>
                  <input id="administration-administree-a" type="datetime-local" class="ts-champ__controle" name="administreeA"
                         required [(ngModel)]="formulaire.administreeA" />
                </div>
              }
              @if (formulaire.issue !== 'NON_DONNEE') {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="administration-dose">{{ t('ecran.medication-en-sad.dose') }}</label>
                  <input id="administration-dose" class="ts-champ__controle" name="dose" maxlength="120" required
                         aria-describedby="aide-administration-dose" [(ngModel)]="formulaire.dose" />
                  <span id="aide-administration-dose" class="ts-champ__aide">{{ t('ecran.medication-en-sad.aide-dose') }}</span>
                </div>
              } @else {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="administration-motif">{{ t('ecran.medication-en-sad.motif-de-non-administration') }}</label>
                  <input id="administration-motif" class="ts-champ__controle" name="motif" maxlength="500" required
                         [(ngModel)]="formulaire.motif" />
                </div>
              }
            </div>
            @if (formulaire.corrige) {
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="administration-motif-de-correction">{{ t('ecran.medication-en-sad.motif-de-correction') }}</label>
                <input id="administration-motif-de-correction" class="ts-champ__controle" name="motifDeCorrection" maxlength="500"
                       required aria-describedby="aide-administration-correction" [(ngModel)]="formulaire.motifDeCorrection" />
                <span id="aide-administration-correction" class="ts-champ__aide">{{ t('ecran.medication-en-sad.aide-motif-de-correction') }}</span>
              </div>
            }
            @if (incomplet(); as cle) {
              <p id="erreur-medication-en-sad" class="erreur" role="alert">{{ t(cle) }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.medication-en-sad.enregistrer') }}</button>
              <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.medication-en-sad.annuler') }}</button>
            </div>
          </form>
        }

        @if (suivi(); as formulaire) {
          <form class="formulaire" novalidate (ngSubmit)="enregistrerSuivi()" aria-labelledby="titre-saisie-suivi"
                [attr.aria-describedby]="incomplet() ? 'erreur-medication-en-sad' : null">
            <h3 id="titre-saisie-suivi">{{ titreDuSuivi() }}</h3>
            <div class="grille">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suivi-medicament">{{ t('ecran.medication-en-sad.medicament') }}</label>
                <select id="suivi-medicament" class="ts-champ__controle" name="medicament" [(ngModel)]="formulaire.medicament">
                  <option value="">{{ t('ecran.medication-en-sad.toute-la-medication') }}</option>
                  @for (medicament of vue()?.medicaments ?? []; track medicament.identifiant) {
                    <option [value]="medicament.identifiant">{{ medicament.denomination }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suivi-observee-a">{{ t('ecran.medication-en-sad.heure-d-observation') }}</label>
                <input id="suivi-observee-a" type="datetime-local" class="ts-champ__controle" name="observeeA" required
                       [(ngModel)]="formulaire.observeeA" />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suivi-adhesion">{{ t('ecran.medication-en-sad.adhesion') }}</label>
                <select id="suivi-adhesion" class="ts-champ__controle" name="adhesion" required [(ngModel)]="formulaire.adhesion">
                  <option value="">{{ t('ecran.medication-en-sad.choisir-une-adhesion') }}</option>
                  @for (adhesion of vue()?.adhesions ?? []; track adhesion.id) {
                    <option [value]="adhesion.id">{{ adhesion.libelle }}</option>
                  }
                </select>
              </div>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="suivi-effets">{{ t('ecran.medication-en-sad.effets-secondaires') }}</label>
              <textarea id="suivi-effets" class="ts-champ__controle" name="effetsSecondaires" rows="2" maxlength="1000"
                        [(ngModel)]="formulaire.effetsSecondaires"></textarea>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="suivi-reaction">{{ t('ecran.medication-en-sad.reaction-observee') }}</label>
              <textarea id="suivi-reaction" class="ts-champ__controle" name="reaction" rows="2" maxlength="1000"
                        [(ngModel)]="formulaire.reaction"></textarea>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="suivi-intervention">{{ t('ecran.medication-en-sad.intervention') }}</label>
              <textarea id="suivi-intervention" class="ts-champ__controle" name="intervention" rows="2" maxlength="1000"
                        aria-describedby="aide-suivi-intervention" [(ngModel)]="formulaire.intervention"></textarea>
              <span id="aide-suivi-intervention" class="ts-champ__aide">{{ t('ecran.medication-en-sad.aide-intervention') }}</span>
            </div>
            @if (!formulaire.corrige) {
              <label class="case">
                <input type="checkbox" name="verserLAllergie" aria-describedby="aide-suivi-verser"
                       [(ngModel)]="formulaire.verserLAllergie" (ngModelChange)="chargerLesListesDAllergie($event)" />
                {{ t('ecran.medication-en-sad.verser-l-allergie') }}
              </label>
              <span id="aide-suivi-verser" class="aide">{{ t('ecran.medication-en-sad.aide-verser') }}</span>
              @if (formulaire.verserLAllergie) {
                <div class="grille">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="suivi-substance">{{ t('ecran.medication-en-sad.substance') }}</label>
                    <input id="suivi-substance" class="ts-champ__controle" name="substance" maxlength="160" required
                           [(ngModel)]="formulaire.substance" />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="suivi-categorie">{{ t('ecran.medication-en-sad.categorie') }}</label>
                    <select id="suivi-categorie" class="ts-champ__controle" name="categorie" required [(ngModel)]="formulaire.categorie">
                      <option value="">{{ t('ecran.medication-en-sad.choisir') }}</option>
                      @for (categorie of categories(); track categorie.id) {
                        <option [value]="categorie.id">{{ categorie.libelle }}</option>
                      }
                    </select>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="suivi-criticite">{{ t('ecran.medication-en-sad.criticite') }}</label>
                    <select id="suivi-criticite" class="ts-champ__controle" name="criticite" required [(ngModel)]="formulaire.criticite">
                      <option value="">{{ t('ecran.medication-en-sad.choisir') }}</option>
                      @for (criticite of criticites(); track criticite.id) {
                        <option [value]="criticite.id">{{ criticite.libelle }}</option>
                      }
                    </select>
                  </div>
                </div>
              }
              <label class="case">
                <input type="checkbox" name="ouvrirUneSuite" [(ngModel)]="formulaire.ouvrirUneSuite" />
                {{ t('ecran.medication-en-sad.ouvrir-une-suite') }}
              </label>
              @if (formulaire.ouvrirUneSuite) {
                <div class="grille">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="suivi-libelle">{{ t('ecran.medication-en-sad.libelle-de-la-suite') }}</label>
                    <input id="suivi-libelle" class="ts-champ__controle" name="libelleDeLaSuite" maxlength="200" required
                           [(ngModel)]="formulaire.libelleDeLaSuite" />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="suivi-echeance">{{ t('ecran.medication-en-sad.echeance') }}</label>
                    <input id="suivi-echeance" type="datetime-local" class="ts-champ__controle" name="echeance" required
                           [(ngModel)]="formulaire.echeance" />
                  </div>
                </div>
              }
            } @else {
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suivi-motif-de-correction">{{ t('ecran.medication-en-sad.motif-de-correction') }}</label>
                <input id="suivi-motif-de-correction" class="ts-champ__controle" name="motifDeCorrection" maxlength="500" required
                       aria-describedby="aide-suivi-correction" [(ngModel)]="formulaire.motifDeCorrection" />
                <span id="aide-suivi-correction" class="ts-champ__aide">{{ t('ecran.medication-en-sad.aide-motif-de-correction') }}</span>
              </div>
            }
            @if (incomplet(); as cle) {
              <p id="erreur-medication-en-sad" class="erreur" role="alert">{{ t(cle) }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.medication-en-sad.enregistrer') }}</button>
              <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.medication-en-sad.annuler') }}</button>
            </div>
          </form>
        }

        @if (indisponible()) {
          <p class="vide">{{ t('ecran.medication-en-sad.indisponible') }}</p>
        } @else if (vue(); as medication) {
          @if (peutConsigner() && actifs().length === 0) {
            <p class="vide">{{ t('ecran.medication-en-sad.aucun-medicament') }}</p>
          }

          <h3 id="titre-administrations">{{ t('ecran.medication-en-sad.administrations') }}</h3>
          @if (medication.administrations.length === 0) {
            <p class="vide">{{ t('ecran.medication-en-sad.aucune-administration') }}</p>
          } @else {
            <ul class="liste" aria-labelledby="titre-administrations">
              @for (administration of medication.administrations; track administration.identifiant) {
                <li class="ligne">
                  <div class="ligne__titre">
                    <strong>{{ administration.denomination }} — {{ t(libelleDIssue(administration.issue)) }}</strong>
                    <span class="ts-badge {{ badge(administration).classe }}">{{ t(badge(administration).cle) }}</span>
                    @if (peutConsigner() && !formulaireOuvert() && administration.etat !== 'CORRIGEE') {
                      <span class="boutons">
                        @if (administration.etat === 'A_FAIRE') {
                          <button type="button" class="ts-bouton" (click)="ouvrirAdministration(administration, null)"
                                  [attr.aria-label]="t('ecran.medication-en-sad.documenter-la-prise', { medicament: administration.denomination })">
                            {{ t('ecran.medication-en-sad.documenter') }}
                          </button>
                        }
                        @if (administration.etat !== 'REALISEE') {
                          <button type="button" class="ts-bouton" (click)="ouvrirAdministration(null, administration)"
                                  [attr.aria-label]="t('ecran.medication-en-sad.corriger-l-administration', { medicament: administration.denomination })">
                            {{ t('ecran.medication-en-sad.corriger') }}
                          </button>
                        }
                      </span>
                    }
                  </div>
                  @if (administration.dose) {
                    <p class="ligne__texte">{{ t('ecran.medication-en-sad.voie-et-dose', { dose: administration.dose, voie: administration.voie.libelle }) }}</p>
                  }
                  @if (administration.motif) {
                    <p class="ligne__texte">{{ t('ecran.medication-en-sad.motif', { motif: administration.motif }) }}</p>
                  }
                  @if (administration.motifDeCorrection) {
                    <p class="ligne__texte">{{ t('ecran.medication-en-sad.addendum', { motif: administration.motifDeCorrection }) }}</p>
                  }
                  @if (administration.administreeA) {
                    <p class="ligne__meta">{{ t('ecran.medication-en-sad.administree-a', { le: moment(administration.administreeA) }) }}</p>
                  } @else if (administration.prevueA) {
                    <p class="ligne__meta">{{ t('ecran.medication-en-sad.prevue-a', { le: moment(administration.prevueA) }) }}</p>
                  }
                  <p class="ligne__meta">{{ t('ecran.medication-en-sad.consignee-par', { par: administration.consigneePar, le: moment(administration.consigneeA) }) }}</p>
                </li>
              }
            </ul>
          }

          <h3 id="titre-suivis">{{ t('ecran.medication-en-sad.suivis') }}</h3>
          @if (medication.observations.length === 0) {
            <p class="vide">{{ t('ecran.medication-en-sad.aucun-suivi') }}</p>
          } @else {
            <ul class="liste" aria-labelledby="titre-suivis">
              @for (observation of medication.observations; track observation.identifiant) {
                <li class="ligne">
                  <div class="ligne__titre">
                    <strong>{{ observation.denomination ?? t('ecran.medication-en-sad.toute-la-medication') }} — {{ observation.adhesion.libelle }}</strong>
                    <span class="ts-badge {{ observation.ecart ? 'ts-badge--vigilance' : 'ts-badge--succes' }}">
                      {{ t(observation.ecart ? 'ecran.medication-en-sad.ecart' : 'ecran.medication-en-sad.sans-ecart') }}
                    </span>
                    @if (observation.corrigeePar) {
                      <span class="ts-badge ts-badge--neutre">{{ t('ecran.medication-en-sad.etat-corrigee') }}</span>
                    } @else if (peutConsigner() && !formulaireOuvert()) {
                      <span class="boutons">
                        <button type="button" class="ts-bouton" (click)="ouvrirSuivi(observation)"
                                [attr.aria-label]="t('ecran.medication-en-sad.corriger-le-suivi', { le: moment(observation.observeeA) })">
                          {{ t('ecran.medication-en-sad.corriger') }}
                        </button>
                      </span>
                    }
                  </div>
                  @if (observation.effetsSecondaires) {
                    <p class="ligne__texte">{{ t('ecran.medication-en-sad.effets', { texte: observation.effetsSecondaires }) }}</p>
                  }
                  @if (observation.reaction) {
                    <p class="ligne__texte">{{ t('ecran.medication-en-sad.reaction', { texte: observation.reaction }) }}</p>
                  }
                  @if (observation.intervention) {
                    <p class="ligne__texte">{{ t('ecran.medication-en-sad.intervention-faite', { texte: observation.intervention }) }}</p>
                  }
                  @if (observation.motifDeCorrection) {
                    <p class="ligne__texte">{{ t('ecran.medication-en-sad.addendum', { motif: observation.motifDeCorrection }) }}</p>
                  }
                  @if (observation.allergie) {
                    <p class="ligne__meta">{{ t('ecran.medication-en-sad.allergie-versee') }}</p>
                  }
                  @if (observation.tache) {
                    <p class="ligne__meta">{{ t('ecran.medication-en-sad.tache-ouverte') }}</p>
                  }
                  <p class="ligne__meta">{{ t('ecran.medication-en-sad.observee-a', { le: moment(observation.observeeA) }) }}</p>
                  <p class="ligne__meta">{{ t('ecran.medication-en-sad.consignee-par', { par: observation.consigneePar, le: moment(observation.consigneeA) }) }}</p>
                </li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
})
export class MedicationEnSad {
  protected readonly t = libellesDeLEcran(LIBELLES_MEDICATION_EN_SAD);
  private readonly service = inject(ServiceMedicationEnSad);
  private readonly notifications = inject(Notifications);
  private readonly dates = new DateRegionale();

  /** Identifiant de l'usager. */
  readonly usager = input.required<string>();
  /** Vrai si la personne peut consigner (permission de consignation du dossier); le serveur décide de toute façon. */
  readonly peutConsigner = input(false);

  protected readonly vue = signal<VueDeLaMedication | null>(null);
  protected readonly lu = signal(false);
  protected readonly indisponible = signal(false);
  protected readonly administration = signal<SaisieDAdministration | null>(null);
  protected readonly suivi = signal<SaisieDeSuivi | null>(null);
  protected readonly cible = signal('');
  protected readonly incomplet = signal<Cle | null>(null);
  protected readonly categories = signal<readonly Choix[]>([]);
  protected readonly criticites = signal<readonly Choix[]>([]);

  protected readonly formulaireOuvert = computed(() => this.administration() !== null || this.suivi() !== null);
  protected readonly actifs = computed(() => (this.vue()?.medicaments ?? []).filter((medicament) => medicament.actif));

  /** Les médicaments actifs, plus celui d'une administration documentée ou corrigée, même arrêté depuis. */
  protected readonly medicamentsProposes = computed(() => {
    const choisi = this.administration()?.medicament;
    return (this.vue()?.medicaments ?? []).filter((medicament) => medicament.actif || medicament.identifiant === choisi);
  });

  /** Les voies actives, plus celle du médicament choisi, même désactivée depuis. */
  protected readonly voiesProposees = computed(() => {
    const choisi = (this.vue()?.medicaments ?? []).find((un) => un.identifiant === this.administration()?.medicament);
    return choixProposes(this.vue()?.voies ?? [], choisi ? [choisi.voie] : []);
  });

  /** Un addendum garde la nature de ce qu'il corrige; documenter une prise prévue, c'est la donner ou non. */
  protected readonly issuesProposees = computed((): IssueDAdministration[] => {
    const saisie = this.administration();
    if (saisie?.realise || (saisie?.corrige && saisie.issue !== 'PREVUE')) {
      return ['DONNEE', 'NON_DONNEE'];
    }
    return saisie?.corrige ? ['PREVUE'] : ['PREVUE', 'DONNEE', 'NON_DONNEE'];
  });

  protected readonly titreDeLAdministration = computed(() => {
    const saisie = this.administration();
    if (saisie?.realise) {
      return this.t('ecran.medication-en-sad.documenter-la-prise', { medicament: this.cible() });
    }
    return saisie?.corrige
      ? this.t('ecran.medication-en-sad.corriger-l-administration', { medicament: this.cible() })
      : this.t('ecran.medication-en-sad.administrer');
  });

  protected readonly titreDuSuivi = computed(() =>
    this.suivi()?.corrige
      ? this.t('ecran.medication-en-sad.corriger-le-suivi', { le: this.cible() })
      : this.t('ecran.medication-en-sad.suivre'),
  );

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
  }

  private async lire(usager: string): Promise<void> {
    try {
      this.vue.set(await this.service.lire(usager));
      this.indisponible.set(false);
    } catch {
      // L'intercepteur l'a dit; la carte le redit sans rien montrer d'autre.
      this.indisponible.set(true);
    }
    this.lu.set(true);
  }

  /**
   * Ouvre le formulaire d'une administration : nouvelle, qui documente une prise prévue (`prevue`), ou addendum qui en
   * corrige une (`corrigee`). Le médicament, la voie et la dose sont repris de ce qui est documenté ou corrigé.
   */
  protected ouvrirAdministration(prevue: Administration | null, corrigee: Administration | null): void {
    const modele = prevue ?? corrigee;
    // Sans médicament actif, le bouton est désactivé : il y a toujours un premier quand rien n'est repris.
    const premier = this.actifs()[0];
    const issue: IssueDAdministration = prevue ? 'DONNEE' : (corrigee?.issue ?? 'DONNEE');
    this.incomplet.set(null);
    this.cible.set(modele?.denomination ?? '');
    this.administration.set({
      medicament: modele?.medicament ?? premier.identifiant,
      issue,
      prevueA: modele?.prevueA ? heureLocale(new Date(modele.prevueA)) : '',
      administreeA: heureLocale(modele?.administreeA ? new Date(modele.administreeA) : new Date()),
      dose: modele?.dose ?? '',
      voie: modele?.voie.id ?? premier.voie.id,
      motif: '',
      realise: prevue?.identifiant ?? '',
      corrige: corrigee?.identifiant ?? '',
      motifDeCorrection: '',
    });
  }

  /** La voie du médicament choisi devient la voie proposée. */
  protected choisirLeMedicament(identifiant: string): void {
    const choisi = this.vue()?.medicaments.find((medicament) => medicament.identifiant === identifiant);
    const saisie = this.administration();
    if (choisi && saisie) {
      this.administration.set({ ...saisie, medicament: identifiant, voie: choisi.voie.id });
    }
  }

  /** Ouvre le formulaire du suivi : nouveau, ou addendum qui reprend l'observation corrigée. */
  protected ouvrirSuivi(corrigee: Observation | null): void {
    this.incomplet.set(null);
    this.cible.set(corrigee ? this.moment(corrigee.observeeA) : '');
    this.suivi.set({
      medicament: corrigee?.medicament ?? '',
      observeeA: corrigee ? heureLocale(new Date(corrigee.observeeA)) : heureLocale(new Date()),
      adhesion: corrigee?.adhesion.id ?? '',
      effetsSecondaires: corrigee?.effetsSecondaires ?? '',
      reaction: corrigee?.reaction ?? '',
      intervention: corrigee?.intervention ?? '',
      verserLAllergie: false, substance: '', categorie: '', criticite: '',
      ouvrirUneSuite: false, libelleDeLaSuite: '', echeance: '',
      corrige: corrigee?.identifiant ?? '',
      motifDeCorrection: '',
    });
  }

  /** Les catégories et criticités d'allergie, lues la première fois qu'on verse une réaction. */
  protected async chargerLesListesDAllergie(verser: boolean): Promise<void> {
    if (!verser || this.categories().length > 0) {
      return;
    }
    try {
      const [categories, criticites] = await Promise.all([this.service.referentiel('categorie-d-allergie'),
        this.service.referentiel('criticite-d-allergie')]);
      this.categories.set(categories);
      this.criticites.set(criticites);
    } catch {
      // L'intercepteur l'a dit; les listes restent vides et le serveur refusera une valeur absente.
    }
  }

  protected fermer(): void {
    this.administration.set(null);
    this.suivi.set(null);
    this.cible.set('');
    this.incomplet.set(null);
  }

  protected async enregistrerAdministration(): Promise<void> {
    const saisie = this.administration()!;
    this.incomplet.set(this.manqueALAdministration(saisie));
    if (this.incomplet()) {
      return;
    }
    try {
      this.vue.set(await this.service.administrer(this.usager(), saisie));
      this.fermer();
      this.notifications.succes(this.t('ecran.medication-en-sad.administration-consignee'));
    } catch {
      // Présenté par l'intercepteur : champ d'exercice, prise déjà documentée, médicament arrêté.
    }
  }

  protected async enregistrerSuivi(): Promise<void> {
    const saisie = this.suivi()!;
    this.incomplet.set(this.manqueAuSuivi(saisie));
    if (this.incomplet()) {
      return;
    }
    try {
      this.vue.set(await this.service.suivre(this.usager(), saisie));
      this.fermer();
      this.notifications.succes(this.t('ecran.medication-en-sad.suivi-consigne'));
    } catch {
      // Présenté par l'intercepteur : écart sans intervention, réaction absente, champ d'exercice.
    }
  }

  private manqueALAdministration(saisie: SaisieDAdministration): Cle | null {
    const exigences: Record<IssueDAdministration, boolean> = {
      PREVUE: !!saisie.prevueA && !!saisie.dose.trim(),
      DONNEE: !!saisie.administreeA && !!saisie.dose.trim(),
      NON_DONNEE: !!saisie.motif.trim(),
    };
    if (!saisie.medicament || !exigences[saisie.issue]) {
      return 'ecran.medication-en-sad.incomplet-administration';
    }
    return saisie.corrige && !saisie.motifDeCorrection.trim() ? 'ecran.medication-en-sad.incomplet-correction' : null;
  }

  private manqueAuSuivi(saisie: SaisieDeSuivi): Cle | null {
    if (!saisie.observeeA || !saisie.adhesion) {
      return 'ecran.medication-en-sad.incomplet-suivi';
    }
    return saisie.corrige && !saisie.motifDeCorrection.trim() ? 'ecran.medication-en-sad.incomplet-correction' : null;
  }

  protected badge(administration: Administration): (typeof BADGES)[EtatDAdministration] {
    return BADGES[administration.etat];
  }

  protected libelleDIssue(issue: IssueDAdministration): Cle {
    return ISSUES[issue];
  }

  protected moment(instant: string): string {
    return String(this.dates.transform(instant, 'medium'));
  }
}

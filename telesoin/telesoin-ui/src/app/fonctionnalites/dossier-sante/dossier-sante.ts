import { DatePipe } from '@angular/common';
import { SelectionReferentiel } from '../../partage/selection-referentiel';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import {
  Allergie,
  Consultation,
  EntreeChronologie,
  Medicament,
  NatureChronologie,
  Probleme,
  Produit,
  ListesDuDossier,
  AUCUN_VOLET_PERMIS,
  ValeurAttribuee,
  VoletsPermis,
  attributVrai,
  tonDeGravite,
} from '../../partage/modeles-sante';
import { ServiceSante } from './service-sante';
import { enInstantDuJour } from '../../partage/dates';
import { Horloge } from '../../noyau/horloge';

type Onglet = 'problemes' | 'allergies' | 'medication' | 'consultations' | 'chronologie';

/**
 * Dossier de santé d'un usager — la « fiche maladie », son profil médicamenteux, ses consultations.
 *
 * <p>Cinq volets sous cinq onglets, et un seul chargement : les cinq s'affichent ensemble, et cinq
 * requêtes produiraient cinq états de chargement décalés.
 *
 * <p>Trois traits d'interface méritent leur justification :
 *
 * <ul>
 *   <li>le volet allergique <strong>dit son état</strong> — « non documentées » n'est pas une liste
 *       vide. La première situation impose de poser la question, la seconde autorise ; les confondre
 *       serait exactement l'erreur que le champ de texte libre du socle laissait faire ;</li>
 *   <li>l'autocomplétion des produits <strong>pousse la liste dans le flux</strong> au lieu de la
 *       superposer. La mise en page bouge, ce qui vaut mieux qu'un champ devenu inatteignable ;</li>
 *   <li>une criticité n'est <strong>jamais portée par la seule couleur</strong> : le libellé
 *       l'accompagne partout, y compris dans le nom accessible.</li>
 * </ul>
 */
@Component({
  selector: 'ts-dossier-sante',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, FormsModule, DatePipe, SelectionReferentiel],
  styleUrl: './dossier-sante.css',
  template: `
    <nav class="fil" aria-label="Fil d'Ariane">
      <a routerLink="/tableau-bord">Tableau de bord</a>
      <span aria-hidden="true">›</span>
      <a [routerLink]="['/usagers', identifiant()]">Dossier de télésuivi</a>
      <span aria-hidden="true">›</span>
      <span>Dossier de santé</span>
    </nav>

    <section class="entete">
      <div>
        <h1>Dossier de santé</h1>
        <p class="sous-titre">
          Problèmes, allergies, médication et consultations consignés dans votre établissement.
        </p>
      </div>
    </section>

    @if (service.enChargement()) {
      <div class="ts-squelette" style="height: 18rem"></div>
    } @else if (service.estIntrouvable()) {
      <div class="ts-carte ts-etat-vide">
        <strong>Dossier de santé indisponible</strong>
        <span>Ce dossier n'est pas accessible depuis votre établissement.</span>
      </div>
    } @else if (service.dossier(); as dossier) {
      @if (allergiesOpposables().length > 0) {
        <p class="avertissement">
          <strong>Allergies&nbsp;:</strong>
          @for (allergie of allergiesOpposables(); track allergie.identifiant) {
            <span class="criticite" [class]="'criticite criticite--' + ton(allergie.gravite)">
              {{ allergie.substance }} — {{ allergie.criticiteLibelle }}
            </span>
          }
        </p>
      }

      <div class="onglets" role="tablist" aria-label="Volets du dossier de santé">
        @for (onglet of onglets; track onglet.cle) {
          <button
            type="button"
            class="onglet"
            role="tab"
            [id]="'onglet-' + onglet.cle"
            [attr.aria-selected]="ongletActif() === onglet.cle"
            [attr.aria-controls]="'volet-' + onglet.cle"
            [attr.tabindex]="ongletActif() === onglet.cle ? 0 : -1"
            (click)="choisirLOnglet(onglet.cle)"
            (keydown)="naviguerAuClavier($event)"
          >
            {{ onglet.libelle }}
            <span class="onglet__compte" aria-hidden="true">{{ compte(onglet.cle) }}</span>
            <span class="ts-lecteur-ecran">{{ compte(onglet.cle) }} élément(s)</span>
          </button>
        }
      </div>

      <!-- ------------------------------------------------------------ Problèmes -->
      @if (ongletActif() === 'problemes') {
        <section
          class="ts-carte"
          role="tabpanel"
          id="volet-problemes"
          aria-labelledby="onglet-problemes"
          tabindex="0"
        >
          <div class="ts-carte__entete">
            <h2>Problèmes de santé</h2>
            @if (peutEcrire() && volets().problemes) {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculerLaSaisie('probleme')">
                {{ saisieOuverte() === 'probleme' ? 'Annuler' : 'Consigner un problème' }}
              </button>
            }
          </div>

          <div class="ts-carte__corps">
            @if (saisieOuverte() === 'probleme') {
              <form class="formulaire" (ngSubmit)="enregistrerLeProbleme()">
                <div class="formulaire__grille">
                  <div class="champ">
                    <label for="probleme-libelle">Problème constaté</label>
                    <input
                      id="probleme-libelle"
                      class="ts-champ__controle"
                      name="libelle"
                      [(ngModel)]="formProbleme.libelle"
                      required
                      maxlength="200"
                      aria-describedby="probleme-libelle-aide"
                    />
                    <span class="champ__aide" id="probleme-libelle-aide">
                      Le libellé tel qu'une collègue le lira. La précision se saisit plus bas.
                    </span>
                  </div>

                  <div class="champ">
                    <label for="probleme-date">Constaté le</label>
                    <input
                      id="probleme-date"
                      class="ts-champ__controle"
                      type="date"
                      name="constateA"
                      [(ngModel)]="formProbleme.constateA"
                      required
                      [max]="aujourdHui"
                    />
                  </div>

                  <div class="champ">
                    <label for="probleme-systeme">Terminologie (facultatif)</label>
                    <select
                      id="probleme-systeme"
                      class="ts-champ__controle"
                      name="systemeDeCodage"
                      [(ngModel)]="formProbleme.systemeDeCodage"
                      aria-describedby="probleme-codage-aide"
                    >
                      <option value="">Aucune</option>
                      <option value="CIM_10">CIM-10</option>
                      <option value="SNOMED_CT">SNOMED CT</option>
                    </select>
                    <span class="champ__aide" id="probleme-codage-aide">
                      Le code se donne entier ou pas du tout. Sans code, aucun doublon n'est détecté.
                    </span>
                  </div>

                  <div class="champ">
                    <label for="probleme-code">Code (facultatif)</label>
                    <input
                      id="probleme-code"
                      class="ts-champ__controle"
                      name="code"
                      [(ngModel)]="formProbleme.code"
                      maxlength="32"
                    />
                  </div>
                </div>

                <div class="champ">
                  <label for="probleme-precision">Précision clinique (facultatif)</label>
                  <textarea
                    id="probleme-precision"
                    class="ts-champ__controle"
                    name="precision"
                    rows="2"
                    maxlength="2000"
                    [(ngModel)]="formProbleme.precision"
                  ></textarea>
                </div>

                <div class="formulaire__actions">
                  <button type="submit" class="ts-bouton" [disabled]="enregistrement()">
                    Consigner
                  </button>
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                    Annuler
                  </button>
                </div>
              </form>
            }

            @if (dossier.problemes.length === 0) {
              <p class="vide">Aucun problème de santé consigné dans ce dossier.</p>
            } @else {
              <ul class="liste">
                @for (probleme of dossier.problemes; track probleme.identifiant) {
                  <li
                    class="ligne"
                    [class.ligne--inactive]="!probleme.actif"
                    [class.ligne--erronee]="probleme.statut === 'ERRONE'"
                  >
                    <div class="ligne__principal">
                      <p class="ligne__titre">
                        {{ probleme.libelle }}
                        @if (probleme.code) {
                          <span class="ts-etiquette">{{ probleme.systemeDeCodage }} {{ probleme.code }}</span>
                        }
                      </p>
                      @if (probleme.precision) {
                        <p class="ligne__detail">{{ probleme.precision }}</p>
                      }
                      @if (probleme.motifDErreur) {
                        <p class="ligne__detail">
                          <strong>Consigné par erreur&nbsp;:</strong> {{ probleme.motifDErreur }}
                        </p>
                      }
                      <p class="ligne__meta">
                        {{ probleme.statutLibelle }} · constaté le
                        {{ probleme.constateA | date: 'longDate' }}
                        @if (probleme.resoluA) {
                          , résolu le {{ probleme.resoluA | date: 'longDate' }}
                          par {{ probleme.resoluPar }}
                        }
                        · consigné par {{ probleme.consignePar }}
                      </p>
                    </div>

                    @if (peutEcrire() && volets().problemes && probleme.actif) {
                      <div class="ligne__actions">
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="resoudre(probleme)"
                        >
                          Résoudre
                        </button>
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--discret ts-bouton--compact"
                          (click)="signalerUneErreur(probleme)"
                        >
                          Signaler une erreur
                        </button>
                      </div>
                    }
                  </li>
                }
              </ul>
            }
          </div>
        </section>
      }

      <!-- ------------------------------------------------------------ Allergies -->
      @if (ongletActif() === 'allergies') {
        <section
          class="ts-carte"
          role="tabpanel"
          id="volet-allergies"
          aria-labelledby="onglet-allergies"
          tabindex="0"
        >
          <div class="ts-carte__entete">
            <h2>Allergies et intolérances</h2>
            @if (peutEcrire() && volets().allergies) {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculerLaSaisie('allergie')">
                {{ saisieOuverte() === 'allergie' ? 'Annuler' : 'Consigner une allergie' }}
              </button>
            }
          </div>

          <div class="ts-carte__corps">
            <p class="ligne__meta">
              <strong>{{ dossier.allergies.statut.libelle }}</strong>
              @if (dossier.allergies.statut.declarePar) {
                — déclaré par {{ dossier.allergies.statut.declarePar }}
                le {{ dossier.allergies.statut.declareA | date: 'longDate' }}
              }
            </p>

            @if (peutEcrire() && volets().allergies && !dossier.allergies.statut.questionPosee) {
              <p class="vide">
                Personne n'a encore posé la question à cette personne. Tant qu'elle ne l'est pas,
                l'absence de ligne ne veut pas dire qu'il n'y a pas d'allergie.
              </p>
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="declarerAucuneAllergie()">
                Déclarer « aucune allergie connue »
              </button>
            }

            @if (saisieOuverte() === 'allergie') {
              <form class="formulaire" (ngSubmit)="enregistrerLAllergie()">
                <div class="formulaire__grille">
                  <div class="champ">
                    <label for="allergie-substance">Substance en cause</label>
                    <input
                      id="allergie-substance"
                      class="ts-champ__controle"
                      name="substance"
                      [(ngModel)]="formAllergie.substance"
                      required
                      maxlength="160"
                    />
                  </div>

                  <!-- Catégories et criticités tirées des référentiels de l'établissement (FONC-T03). -->
                  <ts-selection-referentiel
                    class="champ"
                    type="categorie-d-allergie"
                    libelle="Catégorie"
                    aide="Une catégorie médicamenteuse permet d'alerter à la saisie d'un traitement."
                    [(valeur)]="formAllergie.categorie"
                  />

                  <ts-selection-referentiel
                    class="champ"
                    type="criticite-d-allergie"
                    libelle="Criticité"
                    [(valeur)]="formAllergie.criticite"
                  />
                </div>

                <div class="champ">
                  <label for="allergie-reaction">Réaction observée</label>
                  <textarea
                    id="allergie-reaction"
                    class="ts-champ__controle"
                    name="reaction"
                    rows="2"
                    maxlength="1000"
                    [(ngModel)]="formAllergie.reaction"
                    [required]="reactionExigee()"
                    aria-describedby="allergie-reaction-aide"
                  ></textarea>
                  <span class="champ__aide" id="allergie-reaction-aide">
                    @if (reactionExigee()) {
                      Obligatoire pour cette criticité : c'est la réaction qui permet à un soignant
                      de juger, non l'étiquette.
                    } @else {
                      Facultative pour cette criticité, mais toujours utile au soignant suivant.
                    }
                  </span>
                </div>

                <div class="formulaire__actions">
                  <button type="submit" class="ts-bouton" [disabled]="enregistrement()">
                    Consigner
                  </button>
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                    Annuler
                  </button>
                </div>
              </form>
            }

            @if (dossier.allergies.allergies.length === 0) {
              <p class="vide">Aucune allergie consignée.</p>
            } @else {
              <ul class="liste">
                @for (allergie of dossier.allergies.allergies; track allergie.identifiant) {
                  <li class="ligne" [class.ligne--inactive]="!allergie.opposable">
                    <div class="ligne__principal">
                      <p class="ligne__titre">
                        {{ allergie.substance }}
                        <span
                          class="criticite"
                          [class]="'criticite criticite--' + ton(allergie.gravite)"
                        >{{ allergie.criticiteLibelle }}</span>
                      </p>
                      @if (allergie.reaction) {
                        <p class="ligne__detail">{{ allergie.reaction }}</p>
                      }
                      @if (allergie.motifDeRevision) {
                        <p class="ligne__detail">
                          <strong>{{ allergie.statutLibelle }}&nbsp;:</strong>
                          {{ allergie.motifDeRevision }}
                        </p>
                      }
                      <p class="ligne__meta">
                        {{ allergie.categorieLibelle }} · {{ allergie.statutLibelle }} · consignée
                        par {{ allergie.consigneePar }} le
                        {{ allergie.consigneeA | date: 'longDate' }}
                      </p>
                    </div>

                    @if (peutEcrire() && volets().allergies && allergie.statut === 'CONFIRMEE') {
                      <div class="ligne__actions">
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--discret ts-bouton--compact"
                          (click)="reviser(allergie, 'INFIRMEE')"
                        >
                          Infirmer
                        </button>
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--discret ts-bouton--compact"
                          (click)="reviser(allergie, 'REQUALIFIEE')"
                        >
                          Requalifier
                        </button>
                      </div>
                    }
                  </li>
                }
              </ul>
            }
          </div>
        </section>
      }

      <!-- ------------------------------------------------------------ Médication -->
      @if (ongletActif() === 'medication') {
        <section
          class="ts-carte"
          role="tabpanel"
          id="volet-medication"
          aria-labelledby="onglet-medication"
          tabindex="0"
        >
          <div class="ts-carte__entete">
            <h2>Profil médicamenteux</h2>
            @if (peutEcrire() && volets().medication) {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculerLaSaisie('medicament')">
                {{ saisieOuverte() === 'medicament' ? 'Annuler' : 'Consigner un médicament' }}
              </button>
            }
          </div>

          <div class="ts-carte__corps">
            @if (saisieOuverte() === 'medicament') {
              <form class="formulaire" (ngSubmit)="enregistrerLeMedicament()">
                <div class="formulaire__grille">
                  <div class="champ combo">
                    <label for="medicament-nom">Médicament</label>
                    <input
                      id="medicament-nom"
                      class="ts-champ__controle"
                      name="denomination"
                      role="combobox"
                      autocomplete="off"
                      [attr.aria-expanded]="produits().length > 0"
                      aria-controls="medicament-suggestions"
                      aria-autocomplete="list"
                      [attr.aria-activedescendant]="optionActive()"
                      [(ngModel)]="formMedicament.denomination"
                      (ngModelChange)="chercherUnProduit($event)"
                      (keydown)="naviguerDansLesProduits($event)"
                      required
                      maxlength="240"
                      aria-describedby="medicament-nom-aide"
                    />
                    <span class="champ__aide" id="medicament-nom-aide">
                      Trois caractères suffisent. Un produit absent du répertoire se saisit
                      librement — il ne sera pas perdu.
                    </span>
                    <p class="ts-lecteur-ecran" role="status">{{ annonceDesProduits() }}</p>
                    @if (produits().length > 0) {
                      <ul class="combo__liste" id="medicament-suggestions" role="listbox" aria-label="Produits proposés">
                        @for (produit of produits(); track produit.code; let i = $index) {
                          <li role="presentation">
                            <button
                              type="button"
                              class="combo__option"
                              role="option"
                              [id]="'produit-' + i"
                              [attr.aria-selected]="indexActif() === i"
                              (click)="choisirLeProduit(produit)"
                            >
                              {{ produit.libelle }}
                              @if (produit.nomGenerique) {
                                <span class="combo__retire"> — {{ produit.nomGenerique }}</span>
                              }
                              @if (!produit.actif) {
                                <span class="combo__retire"> (retiré du répertoire)</span>
                              }
                            </button>
                          </li>
                        }
                      </ul>
                    }
                  </div>

                  <div class="champ">
                    <label for="medicament-posologie">Posologie</label>
                    <input
                      id="medicament-posologie"
                      class="ts-champ__controle"
                      name="posologie"
                      [(ngModel)]="formMedicament.posologie"
                      required
                      maxlength="240"
                    />
                  </div>

                  <!-- Liste tirée du référentiel de l'établissement (FONC-T03) : ses valeurs, dans son ordre. -->
                  <ts-selection-referentiel
                    class="champ"
                    type="voie-d-administration"
                    libelle="Voie d'administration"
                    [(valeur)]="formMedicament.voie"
                  />

                  <!-- Sources tirées du référentiel; leur attribut décide du prescripteur (FONC-T03). -->
                  <ts-selection-referentiel
                    class="champ"
                    type="source-de-la-medication"
                    libelle="Source de l'information"
                    aide="Tenir pour prescrit ce qui a été déclaré de mémoire ferait conclure à tort à une non-observance."
                    [(valeur)]="formMedicament.source"
                  />

                  @if (prescripteurExige()) {
                    <div class="champ">
                      <label for="medicament-prescripteur">Prescripteur</label>
                      <input
                        id="medicament-prescripteur"
                        class="ts-champ__controle"
                        name="prescripteur"
                        [(ngModel)]="formMedicament.prescripteur"
                        required
                        maxlength="160"
                      />
                    </div>
                  }

                  <div class="champ">
                    <label for="medicament-debut">Débuté le</label>
                    <input
                      id="medicament-debut"
                      class="ts-champ__controle"
                      type="date"
                      name="debutA"
                      [(ngModel)]="formMedicament.debutA"
                      required
                      [max]="aujourdHui"
                    />
                  </div>
                </div>

                @if (derogationRequise()) {
                  <div class="champ">
                    <label for="medicament-derogation">Motif de dérogation à l'allergie</label>
                    <textarea
                      id="medicament-derogation"
                      class="ts-champ__controle"
                      name="derogationAllergie"
                      rows="2"
                      maxlength="500"
                      [(ngModel)]="formMedicament.derogationAllergie"
                      aria-describedby="medicament-derogation-aide"
                    ></textarea>
                    <span class="champ__aide" id="medicament-derogation-aide">
                      Cette personne est allergique à ce produit. La dérogation est possible — une
                      désensibilisation, par exemple — mais elle se motive et reste au dossier.
                    </span>
                  </div>
                }

                <div class="formulaire__actions">
                  <button type="submit" class="ts-bouton" [disabled]="enregistrement()">
                    Consigner
                  </button>
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                    Annuler
                  </button>
                </div>
              </form>
            }

            @if (dossier.medication.length === 0) {
              <p class="vide">Profil médicamenteux non documenté.</p>
            } @else {
              <ul class="liste">
                @for (ligne of dossier.medication; track ligne.identifiant) {
                  <li class="ligne" [class.ligne--inactive]="!ligne.active">
                    <div class="ligne__principal">
                      <p class="ligne__titre">
                        {{ ligne.denomination }}
                        @if (ligne.derogee) {
                          <span class="criticite criticite--grave">Dérogation à une allergie</span>
                        }
                      </p>
                      <p class="ligne__detail">
                        {{ ligne.posologie }} · {{ ligne.voieLibelle }}
                      </p>
                      @if (ligne.motifDArret) {
                        <p class="ligne__detail">
                          <strong>Arrêté&nbsp;:</strong> {{ ligne.motifDArret }}
                        </p>
                      }
                      @if (ligne.derogationAllergie) {
                        <p class="ligne__detail">
                          <strong>Dérogation&nbsp;:</strong> {{ ligne.derogationAllergie }}
                        </p>
                      }
                      <p class="ligne__meta">
                        {{ ligne.sourceLibelle }}
                        @if (ligne.prescripteur) {
                          — {{ ligne.prescripteur }}
                        }
                        · depuis le {{ ligne.debutA | date: 'longDate' }}
                        @if (ligne.finA) {
                          jusqu'au {{ ligne.finA | date: 'longDate' }}
                        }
                      </p>
                    </div>

                    @if (peutEcrire() && volets().medication && ligne.active) {
                      <div class="ligne__actions">
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--discret ts-bouton--compact"
                          (click)="arreter(ligne)"
                        >
                          Arrêter
                        </button>
                      </div>
                    }
                  </li>
                }
              </ul>
            }
          </div>
        </section>
      }

      <!-- ------------------------------------------------------------ Consultations -->
      @if (ongletActif() === 'consultations') {
        <section
          class="ts-carte"
          role="tabpanel"
          id="volet-consultations"
          aria-labelledby="onglet-consultations"
          tabindex="0"
        >
          <div class="ts-carte__entete">
            <h2>Consultations</h2>
            @if (peutEcrire() && volets().consultations) {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculerLaSaisie('consultation')">
                {{ saisieOuverte() === 'consultation' ? 'Annuler' : 'Consigner une consultation' }}
              </button>
            }
          </div>

          <div class="ts-carte__corps">
            @if (saisieOuverte() === 'consultation') {
              <form class="formulaire" (ngSubmit)="enregistrerLaConsultation()">
                <div class="formulaire__grille">
                  <!-- Types tirés du référentiel de l'établissement (FONC-T03). -->
                  <ts-selection-referentiel
                    class="champ"
                    type="type-de-consultation"
                    libelle="Type de consultation"
                    [(valeur)]="formConsultation.type"
                  />

                  <div class="champ">
                    <label for="consultation-date">Réalisée le</label>
                    <input
                      id="consultation-date"
                      class="ts-champ__controle"
                      type="date"
                      name="realiseeA"
                      [(ngModel)]="formConsultation.realiseeA"
                      required
                      [max]="aujourdHui"
                    />
                  </div>
                </div>

                <div class="champ">
                  <label for="consultation-motif">Motif</label>
                  <input
                    id="consultation-motif"
                    class="ts-champ__controle"
                    name="motif"
                    [(ngModel)]="formConsultation.motif"
                    required
                    maxlength="500"
                  />
                </div>

                <fieldset class="formulaire__grille" style="border: 0; padding: 0; margin: 0">
                  <legend class="ts-lecteur-ecran">Signes vitaux relevés (facultatifs)</legend>
                  <div class="champ">
                    <label for="signes-temperature">Température (°C)</label>
                    <input
                      id="signes-temperature"
                      class="ts-champ__controle"
                      type="number"
                      step="0.1"
                      name="temperature"
                      [(ngModel)]="formConsultation.temperature"
                      aria-describedby="signes-temperature-aide"
                    />
                    <span class="champ__aide" id="signes-temperature-aide">
                      La voie de mesure devient obligatoire : 38,2 axillaire et rectal ne décrivent
                      pas le même état.
                    </span>
                  </div>

                  <div class="champ">
                    <label for="signes-voie">Voie de mesure</label>
                    <select
                      id="signes-voie"
                      class="ts-champ__controle"
                      name="voieDeTemperature"
                      [(ngModel)]="formConsultation.voieDeTemperature"
                      [required]="!!formConsultation.temperature"
                    >
                      <option value="">—</option>
                      <!-- Voies tirées du référentiel (FONC-T03); « — » reste possible sans température. -->
                      @for (voie of voiesDeTemperature(); track voie.id) {
                        <option [value]="voie.id">{{ voie.libelle }}</option>
                      }
                    </select>
                  </div>

                  <div class="champ">
                    <label for="signes-systolique">Tension systolique (mm Hg)</label>
                    <input id="signes-systolique" class="ts-champ__controle" type="number" name="tensionSystolique" [(ngModel)]="formConsultation.tensionSystolique" />
                  </div>
                  <div class="champ">
                    <label for="signes-diastolique">Tension diastolique (mm Hg)</label>
                    <input id="signes-diastolique" class="ts-champ__controle" type="number" name="tensionDiastolique" [(ngModel)]="formConsultation.tensionDiastolique" />
                  </div>
                  <div class="champ">
                    <label for="signes-cardiaque">Fréquence cardiaque (/min)</label>
                    <input id="signes-cardiaque" class="ts-champ__controle" type="number" name="frequenceCardiaque" [(ngModel)]="formConsultation.frequenceCardiaque" />
                  </div>
                  <div class="champ">
                    <label for="signes-respiratoire">Fréquence respiratoire (/min)</label>
                    <input id="signes-respiratoire" class="ts-champ__controle" type="number" name="frequenceRespiratoire" [(ngModel)]="formConsultation.frequenceRespiratoire" />
                  </div>
                  <div class="champ">
                    <label for="signes-saturation">Saturation (%)</label>
                    <input id="signes-saturation" class="ts-champ__controle" type="number" name="saturation" [(ngModel)]="formConsultation.saturation" />
                  </div>
                  <div class="champ">
                    <label for="signes-glycemie">Glycémie (mmol/L)</label>
                    <input id="signes-glycemie" class="ts-champ__controle" type="number" step="0.1" name="glycemie" [(ngModel)]="formConsultation.glycemie" />
                  </div>
                  <div class="champ">
                    <label for="signes-poids">Poids (kg)</label>
                    <input id="signes-poids" class="ts-champ__controle" type="number" step="0.1" name="poids" [(ngModel)]="formConsultation.poids" />
                  </div>
                </fieldset>

                <div class="formulaire__grille">
                  <div class="champ">
                    <label for="consultation-referentiel">Référentiel appliqué (facultatif)</label>
                    <input
                      id="consultation-referentiel"
                      class="ts-champ__controle"
                      name="referentielCode"
                      [(ngModel)]="formConsultation.referentielCode"
                      maxlength="64"
                      aria-describedby="consultation-referentiel-aide"
                    />
                    <span class="champ__aide" id="consultation-referentiel-aide">
                      Conservé avec sa version : un protocole révisé ne réécrit pas les consultations
                      passées.
                    </span>
                  </div>
                  <div class="champ">
                    <label for="consultation-version">Version du référentiel</label>
                    <input
                      id="consultation-version"
                      class="ts-champ__controle"
                      type="number"
                      min="1"
                      name="referentielVersion"
                      [(ngModel)]="formConsultation.referentielVersion"
                    />
                  </div>
                </div>

                <div class="formulaire__actions">
                  <button type="submit" class="ts-bouton" [disabled]="enregistrement()">
                    Consigner
                  </button>
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                    Annuler
                  </button>
                </div>
              </form>
            }

            @if (dossier.consultations.length === 0) {
              <p class="vide">Aucune consultation consignée.</p>
            } @else {
              <ul class="liste">
                @for (consultation of dossier.consultations; track consultation.identifiant) {
                  <li class="ligne" [class.ligne--inactive]="!consultation.faitFoi">
                    <div class="ligne__principal">
                      <p class="ligne__titre">
                        {{ consultation.typeLibelle }} — {{ consultation.motif }}
                        @if (consultation.statut === 'EN_COURS') {
                          <span class="criticite criticite--attention">En cours</span>
                        }
                        @if (consultation.statut === 'RECTIFIEE') {
                          <span class="criticite criticite--neutre">Rectifiée</span>
                        }
                      </p>

                      @if (consultation.signesVitaux.lignes.length > 0) {
                        <ul class="signes">
                          @for (signe of consultation.signesVitaux.lignes; track signe) {
                            <li>{{ signe }}</li>
                          }
                        </ul>
                      }

                      @if (consultation.constat) {
                        <p class="ligne__detail"><strong>Constat&nbsp;:</strong> {{ consultation.constat }}</p>
                      }
                      @if (consultation.suite) {
                        <p class="ligne__detail"><strong>Suite décidée&nbsp;:</strong> {{ consultation.suite }}</p>
                      }
                      @if (consultation.niveauDUrgenceLibelle) {
                        <p class="ligne__detail">
                          <strong>Urgence retenue&nbsp;:</strong> {{ consultation.niveauDUrgenceLibelle }}
                        </p>
                      }

                      @if (consultation.problemesFiges.length > 0) {
                        <dl class="contexte-fige">
                          <dt>Ce qui était su au moment de la décision</dt>
                          <dd>Problèmes actifs&nbsp;: {{ consultation.problemesFiges.join(' ; ') }}</dd>
                          @if (consultation.medicationFigee.length > 0) {
                            <dd>Médication&nbsp;: {{ consultation.medicationFigee.join(' ; ') }}</dd>
                          }
                          @if (consultation.allergiesFigees.length > 0) {
                            <dd>Allergies&nbsp;: {{ consultation.allergiesFigees.join(' ; ') }}</dd>
                          }
                        </dl>
                      }

                      <p class="ligne__meta">
                        Réalisée le {{ consultation.realiseeA | date: 'longDate' }} par
                        {{ consultation.auteur }}
                        @if (consultation.referentielCode) {
                          · référentiel {{ consultation.referentielTitre }}
                          (version {{ consultation.referentielVersion }})
                        }
                      </p>
                    </div>

                    @if (peutEcrire() && volets().consultations) {
                      <div class="ligne__actions">
                        @if (consultation.statut === 'EN_COURS') {
                          <button
                            type="button"
                            class="ts-bouton ts-bouton--compact"
                            (click)="clore(consultation)"
                          >
                            Conclure
                          </button>
                        } @else if (consultation.statut === 'CLOSE') {
                          <button
                            type="button"
                            class="ts-bouton ts-bouton--discret ts-bouton--compact"
                            (click)="rectifier(consultation)"
                          >
                            Rectifier
                          </button>
                        }
                      </div>
                    }
                  </li>
                }
              </ul>
            }
          </div>
        </section>
      }

      <!-- ------------------------------------------------------------ Chronologie -->
      @if (ongletActif() === 'chronologie') {
        <section
          class="ts-carte"
          role="tabpanel"
          id="volet-chronologie"
          aria-labelledby="onglet-chronologie"
          tabindex="0"
        >
          <div class="ts-carte__entete">
            <h2>Chronologie du dossier</h2>
            <span class="ts-etiquette">{{ chronologieFiltree().length }} entrée(s)</span>
          </div>

          <div class="ts-carte__corps">
            <div class="filtres" role="group" aria-label="Filtrer par type d'entrée">
              @for (nature of natures; track nature.code) {
                <button
                  type="button"
                  class="filtre"
                  [attr.aria-pressed]="naturesRetenues().has(nature.code)"
                  (click)="basculerLeFiltre(nature.code)"
                >
                  {{ nature.libelle }}
                </button>
              }
            </div>

            <p class="ts-lecteur-ecran" role="status">
              {{ chronologieFiltree().length }} entrée(s) affichée(s){{ resumeDesFiltres() }}
            </p>

            @if (chronologieFiltree().length === 0) {
              <p class="vide">Aucune entrée ne correspond aux filtres retenus.</p>
            } @else {
              <ol class="chronologie">
                @for (entree of chronologieFiltree(); track entree.identifiant) {
                  <li class="entree">
                    <div class="entree__date">
                      {{ entree.survenueA | date: 'longDate' }}
                      @if (saisieDecalee(entree)) {
                        <span class="entree__decalage">
                          consigné le {{ entree.saisieA | date: 'shortDate' }}
                        </span>
                      }
                    </div>
                    <div>
                      <p class="ligne__titre">
                        {{ entree.titre }}
                        <span class="ts-etiquette">{{ entree.natureLibelle }}</span>
                      </p>
                      @if (entree.detail) {
                        <p class="ligne__detail">{{ entree.detail }}</p>
                      }
                      <p class="ligne__meta">{{ entree.auteur }}</p>
                    </div>
                  </li>
                }
              </ol>
            }
          </div>
        </section>
      }
    }
  `,
})
export class DossierSante {
  readonly identifiant = input.required<string>();
  readonly peutEcrire = input(true);

  protected readonly service = inject(ServiceSante);

  protected readonly ongletActif = signal<Onglet>('problemes');
  protected readonly saisieOuverte = signal<string | null>(null);
  protected readonly enregistrement = signal(false);
  protected readonly produits = signal<readonly Produit[]>([]);
  protected readonly indexActif = signal(-1);
  protected readonly naturesRetenues = signal(new Set<NatureChronologie>());

  private readonly horloge = inject(Horloge);

  /** Au jour civil local : en UTC, la date proposée passait au lendemain dès 19 h au Québec. */
  protected readonly aujourdHui = this.horloge.aujourdHui();

  protected readonly onglets: readonly { cle: Onglet; libelle: string }[] = [
    { cle: 'problemes', libelle: 'Problèmes' },
    { cle: 'allergies', libelle: 'Allergies' },
    { cle: 'medication', libelle: 'Médication' },
    { cle: 'consultations', libelle: 'Consultations' },
    { cle: 'chronologie', libelle: 'Chronologie' },
  ];

  /** Voies de mesure du référentiel de l'établissement; vide tant qu'elles ne sont pas chargées. */
  protected readonly voiesDeTemperature = signal<readonly { id: string; libelle: string }[]>([]);

  protected readonly natures: readonly { code: NatureChronologie; libelle: string }[] = [
    { code: 'PROBLEME', libelle: 'Problèmes' },
    { code: 'ALLERGIE', libelle: 'Allergies' },
    { code: 'MEDICATION', libelle: 'Médication' },
    { code: 'CONSULTATION', libelle: 'Consultations' },
    { code: 'MESURE', libelle: 'Mesures' },
    { code: 'ALERTE', libelle: 'Alertes' },
    { code: 'INTERPRETATION', libelle: 'Aide à l’interprétation' },
  ];

  protected formProbleme = {
    libelle: '',
    systemeDeCodage: '',
    code: '',
    constateA: this.aujourdHui,
    precision: '',
  };

  /** Catégories et criticités : identifiants de valeurs; chaque liste retient la première à son chargement. */
  protected formAllergie = {
    substance: '',
    categorie: null as string | null,
    criticite: null as string | null,
    reaction: '',
  };

  protected formMedicament = {
    codeProduit: '',
    denomination: '',
    posologie: '',
    /** Identifiant d'une valeur du référentiel; la liste retient la première à son chargement. */
    voie: null as string | null,
    source: null as string | null,
    prescripteur: '',
    debutA: this.aujourdHui,
    derogationAllergie: '',
  };

  protected formConsultation: {
    /** Identifiant d'une valeur du référentiel des types; la liste retient la première à son chargement. */
    type: string | null;
    motif: string;
    realiseeA: string;
    temperature: number | null;
    voieDeTemperature: string;
    tensionSystolique: number | null;
    tensionDiastolique: number | null;
    frequenceCardiaque: number | null;
    frequenceRespiratoire: number | null;
    saturation: number | null;
    glycemie: number | null;
    poids: number | null;
    referentielCode: string;
    referentielVersion: number | null;
  } = {
    type: null,
    motif: '',
    realiseeA: this.aujourdHui,
    temperature: null,
    voieDeTemperature: '',
    tensionSystolique: null,
    tensionDiastolique: null,
    frequenceCardiaque: null,
    frequenceRespiratoire: null,
    saturation: null,
    glycemie: null,
    poids: null,
    referentielCode: '',
    referentielVersion: null,
  };

  private rectificationDe: string | null = null;

  constructor() {
    effect(() => {
      const identifiant = this.identifiant();
      void this.service.charger(identifiant);
    });
    void this.service.voiesDeTemperature().then((voies) => this.voiesDeTemperature.set(voies));
    void this.service.listesDuDossier().then((listes) => this.listes.set(listes));
    void this.service.voletsPermis().then((volets) => this.volets.set(volets));
  }

  /**
   * Les volets que la personne peut écrire, selon sa permission et son champ d'exercice (Devis 4.1, US-452).
   * Aucun tant que le serveur n'a pas répondu : l'écran n'offre pas un geste qu'il refuserait.
   */
  protected readonly volets = signal<VoletsPermis>(AUCUN_VOLET_PERMIS);

  /** Listes du dossier avec leurs attributs : l'écran annonce les règles, sans connaître aucun code. */
  protected readonly listes = signal<ListesDuDossier>({ categories: [], criticites: [], sources: [], niveaux: [] });

  /** La criticité choisie exige-t-elle la réaction ? Son attribut le dit (ADR-0004). */
  protected reactionExigee(): boolean {
    return attributVrai(this.valeur(this.listes().criticites, this.formAllergie.criticite), 'exigeLaReaction');
  }

  /** La source choisie exige-t-elle un prescripteur ? Si non, le champ disparaît : le serveur le refuserait. */
  protected prescripteurExige(): boolean {
    return attributVrai(this.valeur(this.listes().sources, this.formMedicament.source), 'exigeUnPrescripteur');
  }

  private valeur(liste: readonly ValeurAttribuee[], id: string | null): ValeurAttribuee | undefined {
    return liste.find((valeur) => valeur.id === id);
  }

  protected readonly allergiesOpposables = computed(() =>
    (this.service.dossier()?.allergies.allergies ?? []).filter(
      (allergie) => allergie.opposable && allergie.gravite >= 3,
    ),
  );

  protected readonly chronologieFiltree = computed(() => {
    const retenues = this.naturesRetenues();
    const entrees = this.service.chronologie();
    return retenues.size === 0
      ? entrees
      : entrees.filter((entree) => retenues.has(entree.nature));
  });

  protected readonly optionActive = computed(() =>
    this.indexActif() >= 0 ? `produit-${this.indexActif()}` : null,
  );

  protected readonly annonceDesProduits = computed(() => {
    const nombre = this.produits().length;
    if (nombre === 0) {
      return '';
    }
    return `${nombre} produit(s) proposé(s). Utilisez les flèches pour parcourir la liste.`;
  });

  protected ton(gravite: number): string {
    return tonDeGravite(gravite);
  }

  protected compte(onglet: Onglet): number {
    const dossier = this.service.dossier();
    if (!dossier) {
      return 0;
    }
    switch (onglet) {
      case 'problemes':
        return dossier.problemes.filter((probleme) => probleme.actif).length;
      case 'allergies':
        return dossier.allergies.allergies.length;
      case 'medication':
        return dossier.medication.filter((ligne) => ligne.active).length;
      case 'consultations':
        return dossier.consultations.length;
      case 'chronologie':
        return this.service.chronologie().length;
    }
  }

  protected async choisirLOnglet(onglet: Onglet): Promise<void> {
    this.ongletActif.set(onglet);
    this.saisieOuverte.set(null);
    if (onglet === 'chronologie' && this.service.chronologie().length === 0) {
      await this.service.chargerLaChronologie();
    }
  }

  /**
   * Navigation au clavier entre les onglets.
   *
   * <p>Les flèches déplacent la sélection, Origine et Fin vont aux extrémités : c'est le
   * comportement qu'attend une personne qui navigue au clavier, et l'absence de cette gestion est
   * ce qui rend la plupart des jeux d'onglets inutilisables sans souris.
   */
  protected naviguerAuClavier(evenement: KeyboardEvent): void {
    const position = this.onglets.findIndex((onglet) => onglet.cle === this.ongletActif());
    let cible = position;
    if (evenement.key === 'ArrowRight') {
      cible = (position + 1) % this.onglets.length;
    } else if (evenement.key === 'ArrowLeft') {
      cible = (position - 1 + this.onglets.length) % this.onglets.length;
    } else if (evenement.key === 'Home') {
      cible = 0;
    } else if (evenement.key === 'End') {
      cible = this.onglets.length - 1;
    } else {
      return;
    }
    evenement.preventDefault();
    void this.choisirLOnglet(this.onglets[cible].cle);
    queueMicrotask(() => {
      document.getElementById(`onglet-${this.onglets[cible].cle}`)?.focus();
    });
  }

  protected basculerLaSaisie(saisie: string | null): void {
    this.saisieOuverte.set(this.saisieOuverte() === saisie ? null : saisie);
    this.rectificationDe = null;
  }

  protected basculerLeFiltre(nature: NatureChronologie): void {
    const retenues = new Set(this.naturesRetenues());
    if (retenues.has(nature)) {
      retenues.delete(nature);
    } else {
      retenues.add(nature);
    }
    this.naturesRetenues.set(retenues);
  }

  protected resumeDesFiltres(): string {
    const retenues = this.naturesRetenues();
    return retenues.size === 0 ? ', aucun filtre actif.' : `, ${retenues.size} filtre(s) actif(s).`;
  }

  protected saisieDecalee(entree: EntreeChronologie): boolean {
    return entree.survenueA.slice(0, 10) !== entree.saisieA.slice(0, 10);
  }

  // ------------------------------------------------------------------ Problèmes

  protected async enregistrerLeProbleme(): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.consignerUnProbleme({
        libelle: this.formProbleme.libelle,
        systemeDeCodage: this.formProbleme.systemeDeCodage || null,
        code: this.formProbleme.code || null,
        constateA: enInstantDuJour(this.formProbleme.constateA, this.horloge.maintenant()),
        precision: this.formProbleme.precision || null,
      });
      this.formProbleme = {
        libelle: '',
        systemeDeCodage: '',
        code: '',
        constateA: this.aujourdHui,
        precision: '',
      };
      this.saisieOuverte.set(null);
    });
  }

  protected async resoudre(probleme: Probleme): Promise<void> {
    const date = window.prompt(
      `Date de résolution de « ${probleme.libelle} » (AAAA-MM-JJ)`,
      this.aujourdHui,
    );
    if (date) {
      await this.avecEnregistrement(() =>
        this.service.resoudreUnProbleme(probleme.identifiant, enInstantDuJour(date, this.horloge.maintenant())),
      );
    }
  }

  protected async signalerUneErreur(probleme: Probleme): Promise<void> {
    const motif = window.prompt(`Pourquoi « ${probleme.libelle} » a-t-il été consigné par erreur ?`);
    if (motif) {
      await this.avecEnregistrement(() =>
        this.service.signalerUneErreur(probleme.identifiant, motif),
      );
    }
  }

  // ------------------------------------------------------------------ Allergies

  protected async enregistrerLAllergie(): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.consignerUneAllergie({
        substance: this.formAllergie.substance,
        categorie: this.formAllergie.categorie,
        criticite: this.formAllergie.criticite,
        reaction: this.formAllergie.reaction || null,
      });
      // Les listes gardent la catégorie et la criticité choisies : la saisie suivante est souvent
      // de même nature.
      this.formAllergie = { ...this.formAllergie, substance: '', reaction: '' };
      this.saisieOuverte.set(null);
    });
  }

  protected async declarerAucuneAllergie(): Promise<void> {
    await this.avecEnregistrement(() => this.service.declarerAucuneAllergie());
  }

  protected async reviser(allergie: Allergie, statut: string): Promise<void> {
    const motif = window.prompt(
      statut === 'INFIRMEE'
        ? `Sur quoi vous fondez-vous pour infirmer l'allergie à « ${allergie.substance} » ?`
        : `Sur quoi vous fondez-vous pour requalifier « ${allergie.substance} » ?`,
    );
    if (motif) {
      await this.avecEnregistrement(() =>
        this.service.reviserUneAllergie(allergie.identifiant, { statut, motif }),
      );
    }
  }

  // ------------------------------------------------------------------ Médication

  protected async chercherUnProduit(terme: string): Promise<void> {
    this.formMedicament.codeProduit = '';
    this.indexActif.set(-1);
    this.produits.set(await this.service.chercherUnProduit(terme ?? ''));
  }

  protected choisirLeProduit(produit: Produit): void {
    this.formMedicament.codeProduit = produit.code;
    this.formMedicament.denomination = produit.libelle;
    this.produits.set([]);
    this.indexActif.set(-1);
  }

  protected naviguerDansLesProduits(evenement: KeyboardEvent): void {
    const nombre = this.produits().length;
    if (nombre === 0) {
      return;
    }
    if (evenement.key === 'ArrowDown') {
      evenement.preventDefault();
      this.indexActif.set((this.indexActif() + 1) % nombre);
    } else if (evenement.key === 'ArrowUp') {
      evenement.preventDefault();
      this.indexActif.set((this.indexActif() - 1 + nombre) % nombre);
    } else if (evenement.key === 'Enter' && this.indexActif() >= 0) {
      evenement.preventDefault();
      this.choisirLeProduit(this.produits()[this.indexActif()]);
    } else if (evenement.key === 'Escape') {
      this.produits.set([]);
      this.indexActif.set(-1);
    }
  }

  /**
   * La dérogation n'est demandée que lorsqu'elle a lieu d'être.
   *
   * <p>Le rapprochement local reproduit celui du domaine, et il n'en tient pas lieu : le serveur
   * refuse de toute façon. Il sert à ce que la personne voie le champ apparaître <em>avant</em> de
   * cliquer, plutôt que de se voir refuser sa saisie après l'avoir terminée.
   */
  protected derogationRequise(): boolean {
    const denomination = (this.formMedicament.denomination ?? '').toLowerCase();
    if (denomination.length < 3) {
      return false;
    }
    const categories = this.listes().categories;
    return (this.service.dossier()?.allergies.allergies ?? []).some((allergie) => {
      const medicamenteuse = attributVrai(this.valeur(categories, allergie.categorie), 'estMedicamenteuse');
      if (!medicamenteuse || !allergie.opposable) {
        return false;
      }
      const substance = allergie.substance.toLowerCase();
      return denomination.includes(substance) || substance.includes(denomination);
    });
  }

  protected async enregistrerLeMedicament(): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.consignerUnMedicament({
        codeProduit: this.formMedicament.codeProduit || null,
        denomination: this.formMedicament.denomination,
        posologie: this.formMedicament.posologie,
        voie: this.formMedicament.voie,
        source: this.formMedicament.source,
        prescripteur: this.prescripteurExige() ? this.formMedicament.prescripteur || null : null,
        debutA: enInstantDuJour(this.formMedicament.debutA, this.horloge.maintenant()),
        derogationAllergie: this.formMedicament.derogationAllergie || null,
      });
      // Voie et source restent celles choisies : ce sont des identifiants du référentiel.
      this.formMedicament = {
        ...this.formMedicament,
        codeProduit: '',
        denomination: '',
        posologie: '',
        prescripteur: '',
        debutA: this.aujourdHui,
        derogationAllergie: '',
      };
      this.produits.set([]);
      this.saisieOuverte.set(null);
    });
  }

  protected async arreter(ligne: Medicament): Promise<void> {
    const motif = window.prompt(`Pourquoi « ${ligne.denomination} » est-il arrêté ?`);
    if (motif) {
      await this.avecEnregistrement(() =>
        this.service.arreterUnTraitement(
          ligne.identifiant,
          enInstantDuJour(this.aujourdHui, this.horloge.maintenant()),
          motif,
        ),
      );
    }
  }

  // ------------------------------------------------------------------ Consultations

  protected async enregistrerLaConsultation(): Promise<void> {
    await this.avecEnregistrement(async () => {
      const form = this.formConsultation;
      await this.service.consignerUneConsultation({
        type: form.type,
        motif: form.motif,
        realiseeA: enInstantDuJour(form.realiseeA, this.horloge.maintenant()),
        signesVitaux: {
          temperature: form.temperature || null,
          voieDeTemperature: form.voieDeTemperature || null,
          tensionSystolique: form.tensionSystolique || null,
          tensionDiastolique: form.tensionDiastolique || null,
          frequenceCardiaque: form.frequenceCardiaque || null,
          frequenceRespiratoire: form.frequenceRespiratoire || null,
          saturation: form.saturation || null,
          glycemie: form.glycemie || null,
          poids: form.poids || null,
        },
        referentielCode: form.referentielCode || null,
        referentielTitre: form.referentielCode || null,
        referentielVersion: form.referentielVersion || null,
        consultationRectifiee: this.rectificationDe,
      });
      if (this.rectificationDe) {
        await this.service.rechargerApresRectification();
      }
      this.rectificationDe = null;
      this.saisieOuverte.set(null);
    });
  }

  protected async clore(consultation: Consultation): Promise<void> {
    const constat = window.prompt(`Constat de la consultation « ${consultation.motif} »`);
    if (!constat) {
      return;
    }
    // Les niveaux viennent du référentiel de l'établissement (FONC-T03) : on les propose par leur
    // numéro et leur libellé, jamais par un code.
    const niveaux = this.listes().niveaux;
    const proposition = Math.max(0, niveaux.findIndex((valeur) => !attributVrai(valeur, 'exigeUneSuite'))) + 1;
    const reponse = window.prompt(
      'Niveau d’urgence retenu (numéro) : ' +
        niveaux.map((valeur, rang) => `${rang + 1}. ${valeur.libelle}`).join(' ; '),
      String(proposition),
    );
    const niveau = niveaux[Number(reponse) - 1];
    if (!niveau) {
      return;
    }
    const suite = attributVrai(niveau, 'exigeUneSuite')
      ? window.prompt('Suite décidée (obligatoire à ce niveau d’urgence)')
      : window.prompt('Suite décidée (facultatif)');
    await this.avecEnregistrement(() =>
      this.service.cloreUneConsultation(consultation.identifiant, {
        constat,
        niveauDUrgence: niveau.id,
        suite: suite || null,
      }),
    );
  }

  protected rectifier(consultation: Consultation): void {
    this.rectificationDe = consultation.identifiant;
    this.formConsultation = {
      ...this.formConsultation,
      type: consultation.type,
      motif: consultation.motif,
      realiseeA: consultation.realiseeA.slice(0, 10),
    };
    this.saisieOuverte.set('consultation');
  }

  // ------------------------------------------------------------------ Utilitaires


  private async avecEnregistrement(action: () => Promise<void>): Promise<void> {
    this.enregistrement.set(true);
    try {
      await action();
    } catch {
      // L'intercepteur d'erreurs a présenté le refus du serveur — souvent une règle métier que
      // l'écran ne pouvait pas anticiper. Le formulaire reste ouvert avec sa saisie.
    } finally {
      this.enregistrement.set(false);
    }
  }
}

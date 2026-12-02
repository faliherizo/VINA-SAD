import { DateRegionale } from '../../noyau/formats-regionaux';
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
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DOSSIER_SANTE } from './libelles-dossier-sante';
import { ChampDeSaisie, SaisieDansLeFlux, ValeursSaisies } from '../../partage/saisie-dans-le-flux';

/** Les volets qui se comptent; la chronologie dit son propre nombre d'entrées. */
type Volet = 'problemes' | 'allergies' | 'medication' | 'consultations';

type NatureDuGeste = 'resolution' | 'erreur' | 'infirmation' | 'requalification' | 'arret' | 'conclusion';

interface GesteSurUneLigne {
  readonly nature: NatureDuGeste;
  readonly cible: string;
}

/**
 * Dossier de santé d'un usager — la « fiche maladie », son profil médicamenteux, ses consultations.
 *
 * <p>Cinq volets, l'un sous l'autre, chacun une section titrée que l'onglet « Santé » de l'espace de l'usager
 * désigne par un lien d'ancrage (US-571, maquette E07) — et non des onglets imbriqués dans l'onglet : l'espace
 * n'a qu'un niveau d'onglets. Le dossier se lit en une requête, puis sa chronologie.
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
  imports: [FormsModule, DateRegionale, SelectionReferentiel, SaisieDansLeFlux],
  styleUrl: './dossier-sante.css',
  template: `
    @if (service.enChargement()) {
      <div class="ts-squelette" style="height: 18rem"></div>
    } @else if (service.estIntrouvable()) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.dossier-sante.dossier-de-sante-indisponible') }}</strong>
        <span>{{ t('ecran.dossier-sante.ce-dossier-n-est-pas-accessible-depuis-votre') }}</span>
      </div>
    } @else if (service.dossier(); as dossier) {
      <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
      @if (allergiesOpposables().length > 0) {
        <p class="avertissement">
          <strong>{{ t('ecran.dossier-sante.allergies') }}</strong>
          @for (allergie of allergiesOpposables(); track allergie.identifiant) {
            <span class="criticite" [class]="'criticite criticite--' + ton(allergie.gravite)">
              {{ allergie.substance }} — {{ allergie.criticiteLibelle }}
            </span>
          }
        </p>
      }

      <!-- ------------------------------------------------------------ Problèmes -->
      <section class="ts-carte" id="volet-problemes" aria-labelledby="titre-volet-problemes">
        <div class="ts-carte__entete">
          <h2 id="titre-volet-problemes" tabindex="-1">{{ t('ecran.dossier-sante.problemes-de-sante') }}</h2>
          <span class="ts-etiquette">{{ t('ecran.dossier-sante.actifs', { compte: compte('problemes') }) }}</span>
          @if (peutEcrire() && volets().problemes) {
            <button type="button" class="ts-bouton" (click)="basculerLaSaisie('probleme')">
              {{ t(saisieOuverte() === 'probleme' ? 'ecran.dossier-sante.annuler' : 'ecran.dossier-sante.consigner-un-probleme') }}
            </button>
          }
        </div>

        <div class="ts-carte__corps">
          @if (saisieOuverte() === 'probleme') {
            <form class="formulaire" (ngSubmit)="enregistrerLeProbleme()">
              <div class="formulaire__grille">
                <div class="champ">
                  <label for="probleme-libelle">{{ t('ecran.dossier-sante.probleme-constate') }}</label>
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
                    {{ t('ecran.dossier-sante.le-libelle-tel-qu-une-collegue-le-lira') }}
                  </span>
                </div>

                <div class="champ">
                  <label for="probleme-date">{{ t('ecran.dossier-sante.constate') }}</label>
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
                  <label for="probleme-systeme">{{ t('ecran.dossier-sante.terminologie-facultatif') }}</label>
                  <select
                    id="probleme-systeme"
                    class="ts-champ__controle"
                    name="systemeDeCodage"
                    [(ngModel)]="formProbleme.systemeDeCodage"
                    aria-describedby="probleme-codage-aide"
                  >
                    <option value="">{{ t('ecran.dossier-sante.aucune') }}</option>
                    <option value="CIM_10">{{ t('ecran.dossier-sante.cim-10') }}</option>
                    <option value="SNOMED_CT">{{ t('ecran.dossier-sante.snomed-ct') }}</option>
                  </select>
                  <span class="champ__aide" id="probleme-codage-aide">
                    {{ t('ecran.dossier-sante.le-code-se-donne-entier-ou-pas-du-tout') }}
                  </span>
                </div>

                <div class="champ">
                  <label for="probleme-code">{{ t('ecran.dossier-sante.code-facultatif') }}</label>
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
                <label for="probleme-precision">{{ t('ecran.dossier-sante.precision-clinique-facultatif') }}</label>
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
                  {{ t('ecran.dossier-sante.consigner') }}
                </button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                  {{ t('ecran.dossier-sante.annuler') }}
                </button>
              </div>
            </form>
          }

          @if (dossier.problemes.length === 0) {
            <p class="vide">{{ t('ecran.dossier-sante.aucun-probleme-de-sante-consigne') }}</p>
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
                        <strong>{{ t('ecran.dossier-sante.consigne-par-erreur') }}</strong> {{ probleme.motifDErreur }}
                      </p>
                    }
                    <p class="ligne__meta">
                      {{ t('ecran.dossier-sante.constate-2', { statutLibelle: probleme.statutLibelle, constateA: (probleme.constateA | date: 'longDate') }) }}
                      @if (probleme.resoluA) {
                        {{ t('ecran.dossier-sante.resolu', { resoluA: (probleme.resoluA | date: 'longDate'), resoluPar: probleme.resoluPar }) }}
                      }
                      {{ t('ecran.dossier-sante.consigne', { consignePar: probleme.consignePar }) }}
                    </p>
                  </div>

                  @if (peutEcrire() && volets().problemes && probleme.actif) {
                    <div class="ligne__actions">
                      <button
                        #declencheurResolution
                        type="button"
                        class="ts-bouton"
                        [attr.aria-label]="t('ecran.dossier-sante.resoudre-le-probleme', { probleme: probleme.libelle })"
                        [attr.aria-expanded]="estOuvert('resolution', probleme.identifiant)"
                        (click)="ouvrir('resolution', probleme.identifiant, declencheurResolution)"
                      >
                        {{ t('ecran.dossier-sante.resoudre') }}
                      </button>
                      <button
                        #declencheurErreur
                        type="button"
                        class="ts-bouton ts-bouton--discret"
                        [attr.aria-label]="t('ecran.dossier-sante.signaler-une-erreur-sur', { probleme: probleme.libelle })"
                        [attr.aria-expanded]="estOuvert('erreur', probleme.identifiant)"
                        (click)="ouvrir('erreur', probleme.identifiant, declencheurErreur)"
                      >
                        {{ t('ecran.dossier-sante.signaler-une-erreur') }}
                      </button>
                    </div>
                  @if (estOuvert('resolution', probleme.identifiant)) {
                    <ts-saisie-dans-le-flux
                      class="ligne__saisie"
                      [identifiant]="'resolution-' + probleme.identifiant"
                      [titre]="t('ecran.dossier-sante.resoudre-le-probleme', { probleme: probleme.libelle })"
                      [champs]="champsDeLaResolution()"
                      [enCours]="enregistrement()"
                      [origine]="origine"
                      [repli]="'#titre-volet-problemes'"
                      (confirme)="resoudre(probleme, $event)"
                      (annule)="fermerLeGeste()"
                    />
                  }
                  @if (estOuvert('erreur', probleme.identifiant)) {
                    <ts-saisie-dans-le-flux
                      class="ligne__saisie"
                      [identifiant]="'erreur-' + probleme.identifiant"
                      [titre]="t('ecran.dossier-sante.pourquoi-a-t-il-ete-consigne-par-erreur', { probleme: probleme.libelle })"
                      [champs]="champsDuMotif()"
                      [enCours]="enregistrement()"
                      [origine]="origine"
                      [repli]="'#titre-volet-problemes'"
                      (confirme)="signalerUneErreur(probleme, $event)"
                      (annule)="fermerLeGeste()"
                    />
                  }
                  }
                </li>
              }
            </ul>
          }
        </div>
      </section>

      <!-- ------------------------------------------------------------ Allergies -->
      <section class="ts-carte" id="volet-allergies" aria-labelledby="titre-volet-allergies">
        <div class="ts-carte__entete">
          <h2 id="titre-volet-allergies" tabindex="-1">{{ t('ecran.dossier-sante.allergies-et-intolerances') }}</h2>
          <span class="ts-etiquette">{{ t('ecran.dossier-sante.element', { compte: compte('allergies') }) }}</span>
          @if (peutEcrire() && volets().allergies) {
            <button type="button" class="ts-bouton" (click)="basculerLaSaisie('allergie')">
              {{ t(saisieOuverte() === 'allergie' ? 'ecran.dossier-sante.annuler' : 'ecran.dossier-sante.consigner-une-allergie') }}
            </button>
          }
        </div>

        <div class="ts-carte__corps">
          <p class="ligne__meta">
            <strong>{{ dossier.allergies.statut.libelle }}</strong>
            @if (dossier.allergies.statut.declarePar) {
              {{ t('ecran.dossier-sante.declare', { declarePar: dossier.allergies.statut.declarePar, declareA: (dossier.allergies.statut.declareA | date: 'longDate') }) }}
            }
          </p>

          @if (peutEcrire() && volets().allergies && !dossier.allergies.statut.questionPosee) {
            <p class="vide">
              {{ t('ecran.dossier-sante.personne-n-a-encore-pose-la-question') }}
            </p>
            <button type="button" class="ts-bouton" (click)="declarerAucuneAllergie()">
              {{ t('ecran.dossier-sante.declarer-aucune-allergie-connue') }}
            </button>
          }

          @if (saisieOuverte() === 'allergie') {
            <form class="formulaire" (ngSubmit)="enregistrerLAllergie()">
              <div class="formulaire__grille">
                <div class="champ">
                  <label for="allergie-substance">{{ t('ecran.dossier-sante.substance-en-cause') }}</label>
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
                  [libelle]="t('ecran.dossier-sante.categorie')"
                  [aide]="t('ecran.dossier-sante.une-categorie-medicamenteuse-permet-d-alerter')"
                  [(valeur)]="formAllergie.categorie"
                />

                <ts-selection-referentiel
                  class="champ"
                  type="criticite-d-allergie"
                  [libelle]="t('ecran.dossier-sante.criticite')"
                  [(valeur)]="formAllergie.criticite"
                />
              </div>

              <div class="champ">
                <label for="allergie-reaction">{{ t('ecran.dossier-sante.reaction-observee') }}</label>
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
                    {{ t('ecran.dossier-sante.obligatoire-pour-cette-criticite-c') }}
                  } @else {
                    {{ t('ecran.dossier-sante.facultative-pour-cette-criticite-mais-toujours') }}
                  }
                </span>
              </div>

              <div class="formulaire__actions">
                <button type="submit" class="ts-bouton" [disabled]="enregistrement()">
                  {{ t('ecran.dossier-sante.consigner') }}
                </button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                  {{ t('ecran.dossier-sante.annuler') }}
                </button>
              </div>
            </form>
          }

          @if (dossier.allergies.allergies.length === 0) {
            <p class="vide">{{ t('ecran.dossier-sante.aucune-allergie-consignee') }}</p>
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
                      {{ t('ecran.dossier-sante.consignee', { categorieLibelle: allergie.categorieLibelle, statutLibelle: allergie.statutLibelle, consigneePar: allergie.consigneePar, consigneeA: (allergie.consigneeA | date: 'longDate') }) }}
                    </p>
                  </div>

                  @if (peutEcrire() && volets().allergies && allergie.statut === 'CONFIRMEE') {
                    <div class="ligne__actions">
                      <button
                        #declencheurInfirmation
                        type="button"
                        class="ts-bouton ts-bouton--discret"
                        [attr.aria-label]="t('ecran.dossier-sante.infirmer-l-allergie', { substance: allergie.substance })"
                        [attr.aria-expanded]="estOuvert('infirmation', allergie.identifiant)"
                        (click)="ouvrir('infirmation', allergie.identifiant, declencheurInfirmation)"
                      >
                        {{ t('ecran.dossier-sante.infirmer') }}
                      </button>
                      <button
                        #declencheurRequalification
                        type="button"
                        class="ts-bouton ts-bouton--discret"
                        [attr.aria-label]="t('ecran.dossier-sante.requalifier-l-allergie', { substance: allergie.substance })"
                        [attr.aria-expanded]="estOuvert('requalification', allergie.identifiant)"
                        (click)="ouvrir('requalification', allergie.identifiant, declencheurRequalification)"
                      >
                        {{ t('ecran.dossier-sante.requalifier') }}
                      </button>
                    </div>
                  @if (estOuvert('infirmation', allergie.identifiant)) {
                    <ts-saisie-dans-le-flux
                      class="ligne__saisie"
                      [identifiant]="'infirmation-' + allergie.identifiant"
                      [titre]="t('ecran.dossier-sante.sur-quoi-vous-fondez-vous-pour-infirmer', { substance: allergie.substance })"
                      [champs]="champsDuMotif()"
                      [enCours]="enregistrement()"
                      [origine]="origine"
                      [repli]="'#titre-volet-allergies'"
                      (confirme)="reviser(allergie, 'INFIRMEE', $event)"
                      (annule)="fermerLeGeste()"
                    />
                  }
                  @if (estOuvert('requalification', allergie.identifiant)) {
                    <ts-saisie-dans-le-flux
                      class="ligne__saisie"
                      [identifiant]="'requalification-' + allergie.identifiant"
                      [titre]="t('ecran.dossier-sante.sur-quoi-vous-fondez-vous-pour-requalifier', { substance: allergie.substance })"
                      [champs]="champsDuMotif()"
                      [enCours]="enregistrement()"
                      [origine]="origine"
                      [repli]="'#titre-volet-allergies'"
                      (confirme)="reviser(allergie, 'REQUALIFIEE', $event)"
                      (annule)="fermerLeGeste()"
                    />
                  }
                  }
                </li>
              }
            </ul>
          }
        </div>
      </section>

      <!-- ------------------------------------------------------------ Médication -->
      <section class="ts-carte" id="volet-medication" aria-labelledby="titre-volet-medication">
        <div class="ts-carte__entete">
          <h2 id="titre-volet-medication" tabindex="-1">{{ t('ecran.dossier-sante.profil-medicamenteux') }}</h2>
          <span class="ts-etiquette">{{ t('ecran.dossier-sante.actifs', { compte: compte('medication') }) }}</span>
          @if (peutEcrire() && volets().medication) {
            <button type="button" class="ts-bouton" (click)="basculerLaSaisie('medicament')">
              {{ t(saisieOuverte() === 'medicament' ? 'ecran.dossier-sante.annuler' : 'ecran.dossier-sante.consigner-un-medicament') }}
            </button>
          }
        </div>

        <div class="ts-carte__corps">
          @if (saisieOuverte() === 'medicament') {
            <form class="formulaire" (ngSubmit)="enregistrerLeMedicament()">
              <div class="formulaire__grille">
                <div class="champ combo">
                  <label for="medicament-nom">{{ t('ecran.dossier-sante.medicament') }}</label>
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
                    {{ t('ecran.dossier-sante.trois-caracteres-suffisent-un-produit-absent') }}
                  </span>
                  <p class="ts-lecteur-ecran" role="status">{{ annonceDesProduits() }}</p>
                  @if (produits().length > 0) {
                    <ul class="combo__liste" id="medicament-suggestions" role="listbox" [attr.aria-label]="t('ecran.dossier-sante.produits-proposes')">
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
                              <span class="combo__retire"> {{ t('ecran.dossier-sante.retire-du-repertoire') }}</span>
                            }
                          </button>
                        </li>
                      }
                    </ul>
                  }
                </div>

                <div class="champ">
                  <label for="medicament-posologie">{{ t('ecran.dossier-sante.posologie') }}</label>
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
                  [libelle]="t('ecran.dossier-sante.voie-d-administration')"
                  [(valeur)]="formMedicament.voie"
                />

                <!-- Sources tirées du référentiel; leur attribut décide du prescripteur (FONC-T03). -->
                <ts-selection-referentiel
                  class="champ"
                  type="source-de-la-medication"
                  [libelle]="t('ecran.dossier-sante.source-de-l-information')"
                  [aide]="t('ecran.dossier-sante.tenir-pour-prescrit-ce-qui-a-ete-declare')"
                  [(valeur)]="formMedicament.source"
                />

                @if (prescripteurExige()) {
                  <div class="champ">
                    <label for="medicament-prescripteur">{{ t('ecran.dossier-sante.prescripteur') }}</label>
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
                  <label for="medicament-debut">{{ t('ecran.dossier-sante.debute') }}</label>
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
                  <label for="medicament-derogation">{{ t('ecran.dossier-sante.motif-de-derogation-a-l-allergie') }}</label>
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
                    {{ t('ecran.dossier-sante.cette-personne-est-allergique-a-ce-produit') }}
                  </span>
                </div>
              }

              <div class="formulaire__actions">
                <button type="submit" class="ts-bouton" [disabled]="enregistrement()">
                  {{ t('ecran.dossier-sante.consigner') }}
                </button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                  {{ t('ecran.dossier-sante.annuler') }}
                </button>
              </div>
            </form>
          }

          @if (dossier.medication.length === 0) {
            <p class="vide">{{ t('ecran.dossier-sante.profil-medicamenteux-non-documente') }}</p>
          } @else {
            <ul class="liste">
              @for (ligne of dossier.medication; track ligne.identifiant) {
                <li class="ligne" [class.ligne--inactive]="!ligne.active">
                  <div class="ligne__principal">
                    <p class="ligne__titre">
                      {{ ligne.denomination }}
                      @if (ligne.derogee) {
                        <span class="criticite criticite--grave">{{ t('ecran.dossier-sante.derogation-a-une-allergie') }}</span>
                      }
                    </p>
                    <p class="ligne__detail">
                      {{ ligne.posologie }} · {{ ligne.voieLibelle }}
                    </p>
                    @if (ligne.motifDArret) {
                      <p class="ligne__detail">
                        <strong>{{ t('ecran.dossier-sante.arrete') }}</strong> {{ ligne.motifDArret }}
                      </p>
                    }
                    @if (ligne.derogationAllergie) {
                      <p class="ligne__detail">
                        <strong>{{ t('ecran.dossier-sante.derogation') }}</strong> {{ ligne.derogationAllergie }}
                      </p>
                    }
                    <p class="ligne__meta">
                      {{ ligne.sourceLibelle }}
                      @if (ligne.prescripteur) {
                        — {{ ligne.prescripteur }}
                      }
                      {{ t('ecran.dossier-sante.depuis', { debutA: (ligne.debutA | date: 'longDate') }) }}
                      @if (ligne.finA) {
                        {{ t('ecran.dossier-sante.jusqu', { finA: (ligne.finA | date: 'longDate') }) }}
                      }
                    </p>
                  </div>

                  @if (peutEcrire() && volets().medication && ligne.active) {
                    <div class="ligne__actions">
                      <button
                        #declencheurArret
                        type="button"
                        class="ts-bouton ts-bouton--discret"
                        [attr.aria-label]="t('ecran.dossier-sante.arreter-le-traitement', { denomination: ligne.denomination })"
                        [attr.aria-expanded]="estOuvert('arret', ligne.identifiant)"
                        (click)="ouvrir('arret', ligne.identifiant, declencheurArret)"
                      >
                        {{ t('ecran.dossier-sante.arreter') }}
                      </button>
                    </div>
                  @if (estOuvert('arret', ligne.identifiant)) {
                    <ts-saisie-dans-le-flux
                      class="ligne__saisie"
                      [identifiant]="'arret-' + ligne.identifiant"
                      [titre]="t('ecran.dossier-sante.pourquoi-est-il-arrete', { denomination: ligne.denomination })"
                      [champs]="champsDuMotif()"
                      [enCours]="enregistrement()"
                      [origine]="origine"
                      [repli]="'#titre-volet-medication'"
                      (confirme)="arreter(ligne, $event)"
                      (annule)="fermerLeGeste()"
                    />
                  }
                  }
                </li>
              }
            </ul>
          }
        </div>
      </section>

      <!-- ------------------------------------------------------------ Consultations -->
      <section class="ts-carte" id="volet-consultations" aria-labelledby="titre-volet-consultations">
        <div class="ts-carte__entete">
          <h2 id="titre-volet-consultations" tabindex="-1">{{ t('ecran.dossier-sante.consultations') }}</h2>
          <span class="ts-etiquette">{{ t('ecran.dossier-sante.element', { compte: compte('consultations') }) }}</span>
          @if (peutEcrire() && volets().consultations) {
            <button type="button" class="ts-bouton" (click)="basculerLaSaisie('consultation')">
              {{ t(saisieOuverte() === 'consultation' ? 'ecran.dossier-sante.annuler' : 'ecran.dossier-sante.consigner-une-consultation') }}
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
                  [libelle]="t('ecran.dossier-sante.type-de-consultation')"
                  [(valeur)]="formConsultation.type"
                />

                <div class="champ">
                  <label for="consultation-date">{{ t('ecran.dossier-sante.realisee') }}</label>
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
                <label for="consultation-motif">{{ t('ecran.dossier-sante.motif') }}</label>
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
                <legend class="ts-lecteur-ecran">{{ t('ecran.dossier-sante.signes-vitaux-releves-facultatifs') }}</legend>
                <div class="champ">
                  <label for="signes-temperature">{{ t('ecran.dossier-sante.temperature-c') }}</label>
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
                    {{ t('ecran.dossier-sante.la-voie-de-mesure-devient-obligatoire-38-2') }}
                  </span>
                </div>

                <div class="champ">
                  <label for="signes-voie">{{ t('ecran.dossier-sante.voie-de-mesure') }}</label>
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
                  <label for="signes-systolique">{{ t('ecran.dossier-sante.tension-systolique-mm-hg') }}</label>
                  <input id="signes-systolique" class="ts-champ__controle" type="number" name="tensionSystolique" [(ngModel)]="formConsultation.tensionSystolique" />
                </div>
                <div class="champ">
                  <label for="signes-diastolique">{{ t('ecran.dossier-sante.tension-diastolique-mm-hg') }}</label>
                  <input id="signes-diastolique" class="ts-champ__controle" type="number" name="tensionDiastolique" [(ngModel)]="formConsultation.tensionDiastolique" />
                </div>
                <div class="champ">
                  <label for="signes-cardiaque">{{ t('ecran.dossier-sante.frequence-cardiaque-min') }}</label>
                  <input id="signes-cardiaque" class="ts-champ__controle" type="number" name="frequenceCardiaque" [(ngModel)]="formConsultation.frequenceCardiaque" />
                </div>
                <div class="champ">
                  <label for="signes-respiratoire">{{ t('ecran.dossier-sante.frequence-respiratoire-min') }}</label>
                  <input id="signes-respiratoire" class="ts-champ__controle" type="number" name="frequenceRespiratoire" [(ngModel)]="formConsultation.frequenceRespiratoire" />
                </div>
                <div class="champ">
                  <label for="signes-saturation">{{ t('ecran.dossier-sante.saturation') }}</label>
                  <input id="signes-saturation" class="ts-champ__controle" type="number" name="saturation" [(ngModel)]="formConsultation.saturation" />
                </div>
                <div class="champ">
                  <label for="signes-glycemie">{{ t('ecran.dossier-sante.glycemie-mmol') }}</label>
                  <input id="signes-glycemie" class="ts-champ__controle" type="number" step="0.1" name="glycemie" [(ngModel)]="formConsultation.glycemie" />
                </div>
                <div class="champ">
                  <label for="signes-poids">{{ t('ecran.dossier-sante.poids-kg') }}</label>
                  <input id="signes-poids" class="ts-champ__controle" type="number" step="0.1" name="poids" [(ngModel)]="formConsultation.poids" />
                </div>
              </fieldset>

              <div class="formulaire__grille">
                <div class="champ">
                  <label for="consultation-referentiel">{{ t('ecran.dossier-sante.referentiel-applique-facultatif') }}</label>
                  <input
                    id="consultation-referentiel"
                    class="ts-champ__controle"
                    name="referentielCode"
                    [(ngModel)]="formConsultation.referentielCode"
                    maxlength="64"
                    aria-describedby="consultation-referentiel-aide"
                  />
                  <span class="champ__aide" id="consultation-referentiel-aide">
                    {{ t('ecran.dossier-sante.conserve-avec-sa-version-un-protocole-revise') }}
                  </span>
                </div>
                <div class="champ">
                  <label for="consultation-version">{{ t('ecran.dossier-sante.version-du-referentiel') }}</label>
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
                  {{ t('ecran.dossier-sante.consigner') }}
                </button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaSaisie(null)">
                  {{ t('ecran.dossier-sante.annuler') }}
                </button>
              </div>
            </form>
          }

          @if (dossier.consultations.length === 0) {
            <p class="vide">{{ t('ecran.dossier-sante.aucune-consultation-consignee') }}</p>
          } @else {
            <ul class="liste">
              @for (consultation of dossier.consultations; track consultation.identifiant) {
                <li class="ligne" [class.ligne--inactive]="!consultation.faitFoi">
                  <div class="ligne__principal">
                    <p class="ligne__titre">
                      {{ consultation.typeLibelle }} — {{ consultation.motif }}
                      @if (consultation.statut === 'EN_COURS') {
                        <span class="criticite criticite--attention">{{ t('ecran.dossier-sante.en-cours') }}</span>
                      }
                      @if (consultation.statut === 'RECTIFIEE') {
                        <span class="criticite criticite--neutre">{{ t('ecran.dossier-sante.rectifiee') }}</span>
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
                      <p class="ligne__detail"><strong>{{ t('ecran.dossier-sante.constat') }}</strong> {{ consultation.constat }}</p>
                    }
                    @if (consultation.suite) {
                      <p class="ligne__detail"><strong>{{ t('ecran.dossier-sante.suite-decidee') }}</strong> {{ consultation.suite }}</p>
                    }
                    @if (consultation.niveauDUrgenceLibelle) {
                      <p class="ligne__detail">
                        <strong>{{ t('ecran.dossier-sante.urgence-retenue') }}</strong> {{ consultation.niveauDUrgenceLibelle }}
                      </p>
                    }

                    @if (consultation.problemesFiges.length > 0) {
                      <dl class="contexte-fige">
                        <dt>{{ t('ecran.dossier-sante.ce-qui-etait-su-au-moment-de-la-decision') }}</dt>
                        <dd>{{ t('ecran.dossier-sante.problemes-actifs', { problemesFiges: consultation.problemesFiges.join(' ; ') }) }}</dd>
                        @if (consultation.medicationFigee.length > 0) {
                          <dd>{{ t('ecran.dossier-sante.medication', { medicationFigee: consultation.medicationFigee.join(' ; ') }) }}</dd>
                        }
                        @if (consultation.allergiesFigees.length > 0) {
                          <dd>{{ t('ecran.dossier-sante.allergies-2', { allergiesFigees: consultation.allergiesFigees.join(' ; ') }) }}</dd>
                        }
                      </dl>
                    }

                    <p class="ligne__meta">
                      {{ t('ecran.dossier-sante.realisee-2', { realiseeA: (consultation.realiseeA | date: 'longDate'), auteur: consultation.auteur }) }}
                      @if (consultation.referentielCode) {
                        {{ t('ecran.dossier-sante.referentiel-version', { referentielTitre: consultation.referentielTitre, referentielVersion: consultation.referentielVersion }) }}
                      }
                    </p>
                  </div>

                  @if (peutEcrire() && volets().consultations) {
                    <div class="ligne__actions">
                      @if (consultation.statut === 'EN_COURS') {
                        <button
                          #declencheurConclusion
                          type="button"
                          class="ts-bouton"
                          [attr.aria-label]="t('ecran.dossier-sante.conclure-la-consultation', { motif: consultation.motif })"
                          [attr.aria-expanded]="estOuvert('conclusion', consultation.identifiant)"
                          (click)="ouvrir('conclusion', consultation.identifiant, declencheurConclusion)"
                        >
                          {{ t('ecran.dossier-sante.conclure') }}
                        </button>
                      } @else if (consultation.statut === 'CLOSE') {
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--discret"
                          [attr.aria-label]="t('ecran.dossier-sante.rectifier-la-consultation', { motif: consultation.motif })"
                          (click)="rectifier(consultation)"
                        >
                          {{ t('ecran.dossier-sante.rectifier') }}
                        </button>
                      }
                    </div>
                  @if (estOuvert('conclusion', consultation.identifiant)) {
                    <ts-saisie-dans-le-flux
                      class="ligne__saisie"
                      [identifiant]="'conclusion-' + consultation.identifiant"
                      [titre]="t('ecran.dossier-sante.conclure-la-consultation', { motif: consultation.motif })"
                      [champs]="champsDeLaConclusion()"
                      [enCours]="enregistrement()"
                      [origine]="origine"
                      [repli]="'#titre-volet-consultations'"
                      (confirme)="clore(consultation, $event)"
                      (annule)="fermerLeGeste()"
                    />
                  }
                  }
                </li>
              }
            </ul>
          }
        </div>
      </section>

      <!-- ------------------------------------------------------------ Chronologie -->
      <section class="ts-carte" id="volet-chronologie" aria-labelledby="titre-volet-chronologie">
        <div class="ts-carte__entete">
          <h2 id="titre-volet-chronologie" tabindex="-1">{{ t('ecran.dossier-sante.chronologie-du-dossier') }}</h2>
          <span class="ts-etiquette">{{ t('ecran.dossier-sante.entree', { chronologieFiltree: chronologieFiltree().length }) }}</span>
        </div>

        <div class="ts-carte__corps">
          <div class="filtres" role="group" [attr.aria-label]="t('ecran.dossier-sante.filtrer-par-type-d-entree')">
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
            {{ t('ecran.dossier-sante.entree-s-affichee', { chronologieFiltree: chronologieFiltree().length, resumeDesFiltres: resumeDesFiltres() }) }}
          </p>

          @if (chronologieFiltree().length === 0) {
            <p class="vide">{{ t('ecran.dossier-sante.aucune-entree-ne-correspond-aux-filtres') }}</p>
          } @else {
            <ol class="chronologie">
              @for (entree of chronologieFiltree(); track entree.identifiant) {
                <li class="entree">
                  <div class="entree__date">
                    {{ entree.survenueA | date: 'longDate' }}
                    @if (saisieDecalee(entree)) {
                      <span class="entree__decalage">
                        {{ t('ecran.dossier-sante.consigne-2', { saisieA: (entree.saisieA | date: 'shortDate') }) }}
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
  `,
})
export class DossierSante {
  protected readonly t = libellesDeLEcran(LIBELLES_DOSSIER_SANTE);
  readonly identifiant = input.required<string>();
  readonly peutEcrire = input(true);

  protected readonly service = inject(ServiceSante);

  protected readonly saisieOuverte = signal<string | null>(null);
  protected readonly enregistrement = signal(false);
  protected readonly annonce = signal('');
  /** Le geste ouvert sur une ligne du dossier, dans le flux (ADR-0146) : il remplace les fenêtres du navigateur. */
  private readonly geste = signal<GesteSurUneLigne | null>(null);
  protected origine: HTMLElement | null = null;
  protected readonly produits = signal<readonly Produit[]>([]);
  protected readonly indexActif = signal(-1);
  protected readonly naturesRetenues = signal(new Set<NatureChronologie>());

  private readonly horloge = inject(Horloge);

  /** Au jour civil local : en UTC, la date proposée passait au lendemain dès 19 h au Québec. */
  protected readonly aujourdHui = this.horloge.aujourdHui();

  /** Voies de mesure du référentiel de l'établissement; vide tant qu'elles ne sont pas chargées. */
  protected readonly voiesDeTemperature = signal<readonly { id: string; libelle: string }[]>([]);

  protected readonly natures: readonly { code: NatureChronologie; libelle: string }[] = ((t) => ([
    { code: 'PROBLEME', get libelle() { return t('ecran.dossier-sante.problemes'); } },
    { code: 'ALLERGIE', get libelle() { return t('ecran.dossier-sante.allergies-3'); } },
    { code: 'MEDICATION', get libelle() { return t('ecran.dossier-sante.medication-2'); } },
    { code: 'CONSULTATION', get libelle() { return t('ecran.dossier-sante.consultations'); } },
    { code: 'MESURE', get libelle() { return t('ecran.dossier-sante.mesures'); } },
    { code: 'ALERTE', get libelle() { return t('ecran.dossier-sante.alertes'); } },
    { code: 'INTERPRETATION', get libelle() { return t('ecran.dossier-sante.aide-a-l-interpretation'); } },
  ]))(this.t);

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
      void this.chargerLeDossier(this.identifiant());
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
    return this.t('ecran.dossier-sante.produit-s-propose-s-utilisez-les-fleches', { nombre });
  });

  protected ton(gravite: number): string {
    return tonDeGravite(gravite);
  }

  protected compte(volet: Volet): number {
    const dossier = this.service.dossier();
    if (!dossier) {
      return 0;
    }
    switch (volet) {
      case 'problemes':
        return dossier.problemes.filter((probleme) => probleme.actif).length;
      case 'allergies':
        return dossier.allergies.allergies.length;
      case 'medication':
        return dossier.medication.filter((ligne) => ligne.active).length;
      case 'consultations':
        return dossier.consultations.length;
    }
  }

  /**
   * Le dossier, puis sa chronologie : les volets s'affichent ensemble, l'un sous l'autre (maquette E07), si bien
   * que la chronologie n'attend plus qu'on ouvre son onglet. Un dossier illisible n'a pas de chronologie à demander.
   */
  private async chargerLeDossier(identifiant: string): Promise<void> {
    await this.service.charger(identifiant);
    if (this.service.dossier() && !this.service.estIntrouvable()) {
      await this.service.chargerLaChronologie();
    }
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
    return retenues.size === 0 ? this.t('ecran.dossier-sante.aucun-filtre-actif') : this.t('ecran.dossier-sante.filtre-s-actif', { retenues: retenues.size });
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

  protected async resoudre(probleme: Probleme, saisie: ValeursSaisies): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.resoudreUnProbleme(probleme.identifiant, enInstantDuJour(saisie['date'], this.horloge.maintenant()));
      this.conclureLeGeste('ecran.dossier-sante.probleme-resolu');
    });
  }

  protected async signalerUneErreur(probleme: Probleme, saisie: ValeursSaisies): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.signalerUneErreur(probleme.identifiant, saisie['motif']);
      this.conclureLeGeste('ecran.dossier-sante.erreur-signalee');
    });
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

  protected async reviser(allergie: Allergie, statut: string, saisie: ValeursSaisies): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.reviserUneAllergie(allergie.identifiant, { statut, motif: saisie['motif'] });
      this.conclureLeGeste('ecran.dossier-sante.allergie-revisee');
    });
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

  protected async arreter(ligne: Medicament, saisie: ValeursSaisies): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.arreterUnTraitement(
        ligne.identifiant,
        enInstantDuJour(this.aujourdHui, this.horloge.maintenant()),
        saisie['motif'],
      );
      this.conclureLeGeste('ecran.dossier-sante.traitement-arrete');
    });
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

  protected async clore(consultation: Consultation, saisie: ValeursSaisies): Promise<void> {
    await this.avecEnregistrement(async () => {
      await this.service.cloreUneConsultation(consultation.identifiant, {
        constat: saisie['constat'],
        niveauDUrgence: saisie['niveau'],
        suite: saisie['suite'] || null,
      });
      this.conclureLeGeste('ecran.dossier-sante.consultation-conclue');
    });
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

  // ------------------------------------------------------------------ Gestes sur une ligne

  protected estOuvert(nature: NatureDuGeste, cible: string): boolean {
    const geste = this.geste();
    return geste?.nature === nature && geste.cible === cible;
  }

  /** Un seul geste ouvert à la fois, sous la ligne qu'il touche; un second clic le referme. */
  protected ouvrir(nature: NatureDuGeste, cible: string, declencheur: HTMLElement): void {
    if (this.estOuvert(nature, cible)) {
      this.fermerLeGeste();
      return;
    }
    this.origine = declencheur;
    this.geste.set({ nature, cible });
  }

  protected fermerLeGeste(): void {
    this.geste.set(null);
  }

  protected readonly champsDeLaResolution = computed<readonly ChampDeSaisie[]>(() => [
    { nom: 'date', libelle: this.t('ecran.dossier-sante.date-de-resolution'), nature: 'date', obligatoire: true, valeurInitiale: this.aujourdHui },
  ]);

  protected readonly champsDuMotif = computed<readonly ChampDeSaisie[]>(() => [
    { nom: 'motif', libelle: this.t('ecran.dossier-sante.motif'), nature: 'zone', obligatoire: true, longueurMax: 1000 },
  ]);

  /**
   * Les niveaux viennent du référentiel de l'établissement (FONC-T03) et se choisissent par leur libellé; le
   * premier qui n'exige pas de suite est proposé. La suite devient obligatoire dès qu'un niveau l'exige.
   */
  protected readonly champsDeLaConclusion = computed<readonly ChampDeSaisie[]>(() => {
    const niveaux = this.listes().niveaux;
    const exigeUneSuite = (id: string) => attributVrai(niveaux.find((niveau) => niveau.id === id), 'exigeUneSuite');
    const propose = niveaux.find((niveau) => !attributVrai(niveau, 'exigeUneSuite')) ?? niveaux[0];
    return [
      { nom: 'constat', libelle: this.t('ecran.dossier-sante.constat-2'), nature: 'zone', obligatoire: true, longueurMax: 2000 },
      {
        nom: 'niveau',
        libelle: this.t('ecran.dossier-sante.niveau-d-urgence-retenu'),
        nature: 'choix',
        obligatoire: true,
        valeurInitiale: propose?.id ?? '',
        options: niveaux.map((niveau) => ({ valeur: niveau.id, libelle: niveau.libelle })),
      },
      {
        nom: 'suite',
        libelle: this.t('ecran.dossier-sante.suite-decidee-2'),
        nature: 'zone',
        obligatoire: (valeurs) => exigeUneSuite(valeurs['niveau']),
        longueurMax: 2000,
      },
    ];
  });

  /** Le geste accepté se referme (le focus revient à son bouton) et son résultat s'annonce. */
  private conclureLeGeste(cle: Parameters<typeof this.t>[0]): void {
    this.geste.set(null);
    this.annonce.set(this.t(cle));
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

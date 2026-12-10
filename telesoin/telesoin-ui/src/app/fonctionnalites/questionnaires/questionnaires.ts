import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';

import { Pagination } from '../../partage/pagination';
import { Dialogue } from '../../partage/dialogue';
import { ConceptionEnrichie } from './conception-enrichie';
import { GabaritsDeNotes } from './gabarits-de-notes';
import { ServiceFormulairesEnrichis } from './service-formulaires-enrichis';
import {
  ChampReferentiel,
  Destination,
  Licence,
  OptionSaisie,
  QuestionSaisie,
  ServiceQuestionnaires,
  TypeQuestion,
  VueSerie,
} from './service-questionnaires';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_QUESTIONNAIRES } from './libelles-questionnaires';

const CHAMP_REFERENTIEL_VIDE: ChampReferentiel = {
  typeDeReferentiel: '',
  codeQuestion: '',
  libelle: '',
  obligatoire: true,
};

/** Question en cours d'édition — miroir modifiable de {@link QuestionSaisie}. */
interface QuestionEditable {
  code: string;
  libelle: string;
  aide: string;
  type: TypeQuestion;
  /** Options saisies en une ligne : « CODE = libellé », séparées par des points-virgules. */
  choix: string;
  obligatoire: boolean;
  /** Code de la question dont dépend l'affichage — vide si la question est toujours posée. */
  conditionQuestion: string;
  /** Codes de réponse qui l'appellent, séparés par des virgules. */
  conditionValeurs: string;
  /** Lot A3 (ADR-0032) : code de section, condition et calcul exprimés, source de préremplissage. */
  section: string;
  afficherSi: string;
  calcul: string;
  source: string;
}

/**
 * Éditeur de questionnaires — sections 8 et 10.3 de l'avis (lot G).
 *
 * <p>C'est le dernier morceau du « sans programmation » exigé par l'avis : jusqu'ici, un
 * questionnaire passait par une insertion en base.
 *
 * <p>L'écran <strong>n'anticipe aucune règle du domaine</strong>. Il n'empêche pas de saisir deux
 * questions de même code ni une échelle à une seule graduation : c'est le serveur qui refuse, avec
 * son message. Recopier ces règles ici les ferait diverger au premier ajustement, et l'écran
 * finirait par interdire ce que le domaine autorise.
 */
@Component({
  selector: 'ts-questionnaires',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, ConceptionEnrichie, DateRegionale, GabaritsDeNotes, Dialogue],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.questionnaires.questionnaires') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.questionnaires.creation-et-modification-sans-programmation') }}
        </p>
      </div>

      <button
        type="button"
        class="ts-bouton ts-bouton--principal"
        [attr.aria-expanded]="formulaireOuvert()"
        aria-controls="formulaire-questionnaire"
        (click)="basculerLeFormulaire()"
      >
        {{ t('ecran.questionnaires.nouveau-questionnaire') }}
      </button>
    </section>

    @if (formulaireOuvert()) {
      <section
        id="formulaire-questionnaire"
        class="ts-carte formulaire"
        [attr.aria-label]="t('ecran.questionnaires.creation-d-un-questionnaire')"
      >
        <h2>{{ t('ecran.questionnaires.nouveau-questionnaire') }}</h2>
        <div class="formulaire__champs">
          <!-- Le code est normalisé pendant la frappe plutôt que refusé à l'envoi : le pilote
               écrivait « cat mpoc », lisait « ne convient pas », et devait deviner la règle. Ce
               qu'il tape devient ce qui sera enregistré, sous ses yeux. -->
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.questionnaires.code') }}</span>
            <input
              #code
              type="text"
              class="ts-champ__controle"
              autocomplete="off"
              required
              maxlength="64"
              [value]="codeSaisi()"
              (input)="normaliserLeCode($any($event.target).value)"
              [attr.aria-invalid]="codeDejaPris() ? 'true' : null"
              aria-describedby="aide-code"
            />
            <span id="aide-code" class="ts-champ__aide">
              {{ t('ecran.questionnaires.majuscules-chiffres-et-tirets-il-identifie') }}
              @if (codeDejaPris()) {
                <strong class="alerte-code">
                  {{ t('ecran.questionnaires.ce-code-est-deja-pris-par-un-brouillon') }}
                </strong>
              }
            </span>
          </label>

          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.questionnaires.titre') }}</span>
            <input #titre type="text" class="ts-champ__controle" autocomplete="off" required />
          </label>
        </div>

        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="basculerLeFormulaire()">{{ t('ecran.questionnaires.annuler') }}</button>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            [disabled]="codeSaisi().length === 0 || codeDejaPris()"
            (click)="creer(titre)"
          >
            {{ t('ecran.questionnaires.creer-le-brouillon') }}
          </button>
        </div>
      </section>
    }

    <div class="colonnes">
      <section class="ts-carte liste" [attr.aria-label]="t('ecran.questionnaires.brouillons-de-questionnaires')">
        <div class="ts-carte__entete">
          <h2>{{ t('ecran.questionnaires.brouillons') }}</h2>
          <span class="ts-etiquette">{{ service.total() }}</span>
        </div>

        <div class="ts-carte__corps">
          @if (service.elements().length === 0) {
            <p class="vide">{{ t('ecran.questionnaires.aucun-brouillon-pour-le-moment') }}</p>
          } @else {
            <ul class="brouillons">
              @for (brouillon of service.elements(); track brouillon.code) {
                <li>
                  <button
                    type="button"
                    class="brouillon"
                    [class.actif]="service.brouillon()?.code === brouillon.code"
                    [attr.aria-pressed]="service.brouillon()?.code === brouillon.code"
                    (click)="ouvrir(brouillon.code)"
                  >
                    <strong>{{ brouillon.titre }}</strong>
                    <span class="ts-chiffres">{{ brouillon.code }}</span>
                    <span class="meta">
                      {{ t('ecran.questionnaires.question', { questions: brouillon.questions.length }) }}
                      @if (brouillon.modifieA) {
                        {{ t('ecran.questionnaires.modifie', { modifieA: (brouillon.modifieA | date: 'mediumDate') }) }}
                      }
                    </span>
                  </button>
                </li>
              }
            </ul>

            <ts-pagination [pagination]="service.pages" [objet]="t('ecran.questionnaires.brouillons-de-questionnaires')" />
          }
        </div>
      </section>

      @if (service.brouillon(); as brouillon) {
        <section class="ts-carte editeur" [attr.aria-label]="t('ecran.questionnaires.edition-du-questionnaire')">
          <div class="ts-carte__entete">
            <div>
              <h2>{{ brouillon.titre }}</h2>
              <p class="meta ts-chiffres">{{ brouillon.code }}</p>
            </div>
            <button type="button" class="ts-bouton ts-bouton--compact" (click)="fermer()">
              {{ t('ecran.questionnaires.fermer') }}
            </button>
          </div>

          <div class="ts-carte__corps">
            <label class="ts-champ">
              <span class="ts-champ__intitule">{{ t('ecran.questionnaires.titre') }}</span>
              <input
                type="text"
                class="ts-champ__controle"
                [value]="titreEdite()"
                (input)="majTitre($event)"
              />
            </label>

            <!--
              Provenance et droits d'usage — section 10.3 de l'avis.

              Un instrument sous licence publié sans droit acquis engage l'établissement, et la
              question ne se pose plus qu'au moment d'un audit. Le bloc est donc placé dans
              l'éditeur, à côté de la publication, et non relégué dans un écran d'administration
              que personne n'ouvre.
            -->
            <details class="provenance">
              <summary>
                {{ t('ecran.questionnaires.provenance-et-droits-d-usage') }}
                @if (provenance(); as declaree) {
                  <span class="etiquette" [attr.data-publiable]="declaree.publiable">
                    {{ declaree.libelleLicence }}
                  </span>
                } @else {
                  <span class="etiquette" data-publiable="true">{{ t('ecran.questionnaires.non-declaree') }}</span>
                }
              </summary>

              @if (provenance(); as declaree) {
                @if (!declaree.publiable) {
                  <p class="ts-avis ts-avis--avertissement" role="status">
                    {{ t('ecran.questionnaires.instrument-sous-licence-de-dont-le-droit', { source: declaree.source }) }}
                  </p>
                }
                @if (declaree.droitDUsageConfirme) {
                  <p class="precision">
                    {{ t('ecran.questionnaires.droit-d-usage-confirme', { confirmePar: declaree.confirmePar, confirmeA: (declaree.confirmeA | date: 'longDate') }) }}
                  </p>
                }
              }

              <div class="provenance__champs">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="licence">{{ t('ecran.questionnaires.regime-de-droits') }}</label>
                  <select
                    id="licence"
                    class="ts-champ__controle"
                    [value]="licenceEditee()"
                    (change)="majLicence($event)"
                  >
                    <option value="A_ETABLIR">{{ t('ecran.questionnaires.regime-a-etablir') }}</option>
                    <option value="LIBRE">{{ t('ecran.questionnaires.libre-de-droits-ou-redige-sur-place') }}</option>
                    <option value="SOUS_LICENCE">{{ t('ecran.questionnaires.sous-licence-droit-d-usage-requis') }}</option>
                  </select>
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="source">{{ t('ecran.questionnaires.detenteur-ou-source') }}</label>
                  <input
                    id="source"
                    type="text"
                    class="ts-champ__controle"
                    [value]="sourceEditee()"
                    (input)="majSource($event)"
                  />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="reference">{{ t('ecran.questionnaires.reference') }}</label>
                  <input
                    id="reference"
                    type="text"
                    class="ts-champ__controle"
                    [value]="referenceEditee()"
                    (input)="majReference($event)"
                  />
                </div>
              </div>

              <div class="provenance__actions">
                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact"
                  (click)="declarerLaProvenance(brouillon.code)"
                >
                  {{ t('ecran.questionnaires.enregistrer-la-provenance') }}
                </button>

                @if (provenance()?.droitDUsageConfirme) {
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    (click)="retirerLeDroit(brouillon.code)"
                  >
                    {{ t('ecran.questionnaires.retirer-le-droit-d-usage') }}
                  </button>
                } @else if (licenceEditee() === 'SOUS_LICENCE') {
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    (click)="confirmerLeDroit(brouillon.code)"
                  >
                    {{ t('ecran.questionnaires.confirmer-le-droit-d-usage') }}
                  </button>
                }
              </div>
            </details>

            <details class="provenance formulaire-dynamique">
              <summary>{{ t('ecran.questionnaires.destination-et-champs-tires-d-un-referentiel') }}</summary>
              <p class="precision">
                {{ t('ecran.questionnaires.un-questionnaire-de-l-usager-se-remplit') }}
              </p>
              <fieldset class="destination">
                <legend>{{ t('ecran.questionnaires.destine') }}</legend>
                <label class="destination__choix">
                  <input
                    type="radio"
                    name="destination"
                    value="USAGER"
                    [checked]="destinationEditee() === 'USAGER'"
                    (change)="destinationChoisie.set('USAGER')"
                  />
                  {{ t('ecran.questionnaires.l-usager-dans-son-espace') }}
                </label>
                <label class="destination__choix">
                  <input
                    type="radio"
                    name="destination"
                    value="INTERVENANT"
                    [checked]="destinationEditee() === 'INTERVENANT'"
                    (change)="destinationChoisie.set('INTERVENANT')"
                  />
                  {{ t('ecran.questionnaires.l-intervenant-au-dossier-de-l-usager') }}
                </label>
              </fieldset>
              <div class="provenance__actions">
                <button type="button" class="ts-bouton ts-bouton--compact" (click)="destiner(brouillon.code)">
                  {{ t('ecran.questionnaires.enregistrer-la-destination') }}
                </button>
              </div>

              @if (service.referentiels().length > 0) {
                <h4>{{ t('ecran.questionnaires.question-tiree-d-un-referentiel') }}</h4>
                <p class="precision">
                  {{ t('ecran.questionnaires.les-options-sont-copiees-des-valeurs-actives') }}
                </p>
                <div class="provenance__champs">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="champ-referentiel-type">{{ t('ecran.questionnaires.referentiel') }}</label>
                    <select
                      id="champ-referentiel-type"
                      class="ts-champ__controle"
                      [value]="champReferentiel().typeDeReferentiel"
                      (change)="majChampReferentiel('typeDeReferentiel', $event)"
                    >
                      <option value="">{{ t('ecran.questionnaires.choisir') }}</option>
                      @for (referentiel of service.referentiels(); track referentiel.type) {
                        <option [value]="referentiel.type">{{ referentiel.libelle }}</option>
                      }
                    </select>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="champ-referentiel-code">{{ t('ecran.questionnaires.code-de-la-question') }}</label>
                    <input
                      id="champ-referentiel-code"
                      type="text"
                      class="ts-champ__controle"
                      [value]="champReferentiel().codeQuestion"
                      (input)="majChampReferentiel('codeQuestion', $event)"
                    />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="champ-referentiel-libelle">{{ t('ecran.questionnaires.libelle-de-la-question') }}</label>
                    <input
                      id="champ-referentiel-libelle"
                      type="text"
                      class="ts-champ__controle"
                      [value]="champReferentiel().libelle"
                      (input)="majChampReferentiel('libelle', $event)"
                    />
                  </div>
                </div>
                <label class="destination__choix">
                  <input
                    type="checkbox"
                    [checked]="champReferentiel().obligatoire"
                    (change)="majObligatoireReferentiel($event)"
                  />
                  {{ t('ecran.questionnaires.reponse-obligatoire') }}
                </label>
                <div class="provenance__actions">
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    [disabled]="!champReferentielComplet()"
                    (click)="insererLeReferentiel(brouillon.code)"
                  >
                    {{ t('ecran.questionnaires.ajouter-la-question') }}
                  </button>
                </div>
              }
            </details>

            @if (service.series().length > 0) {
              <details class="series">
                <summary>{{ t('ecran.questionnaires.partir-d-une-serie-clinique') }}</summary>
                <p class="precision">
                  {{ t('ecran.questionnaires.un-point-de-depart-non-un-instrument-valide') }}
                </p>
                <ul class="catalogue-series">
                  @for (serie of service.series(); track serie.code) {
                    <li>
                      <div>
                        <strong>{{ serie.titre }}</strong>
                        <span class="meta">{{ serie.intention }}</span>
                      </div>
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        (click)="insererLaSerie(serie)"
                      >
                        {{ t('ecran.questionnaires.inserer-question', { nombreDeQuestions: serie.nombreDeQuestions }) }}
                        <span class="ts-lecteur-ecran">{{ t('ecran.questionnaires.serie', { serie: serie.titre }) }}</span>
                      </button>
                    </li>
                  }
                </ul>
              </details>
            }

            <h3>{{ t('ecran.questionnaires.questions') }}</h3>
            @if (questions().length === 0) {
              <p class="vide">
                {{ t('ecran.questionnaires.aucune-question-un-questionnaire-sans-question') }}
              </p>
            }

            <ol class="questions">
              @for (question of questions(); track $index; let index = $index) {
                <li class="question">
                  <div class="question__champs">
                    <label class="ts-champ">
                      <span class="ts-champ__intitule">{{ t('ecran.questionnaires.code') }}</span>
                      <input
                        type="text"
                        class="ts-champ__controle"
                        [value]="question.code"
                        (input)="majQuestion(index, 'code', $event)"
                      />
                    </label>

                    <label class="ts-champ large">
                      <span class="ts-champ__intitule">{{ t('ecran.questionnaires.libelle-presente-a-l-usager') }}</span>
                      <input
                        type="text"
                        class="ts-champ__controle"
                        [value]="question.libelle"
                        (input)="majQuestion(index, 'libelle', $event)"
                      />
                    </label>

                    <label class="ts-champ">
                      <span class="ts-champ__intitule">{{ t('ecran.questionnaires.type') }}</span>
                      <select
                        class="ts-champ__controle"
                        [value]="question.type"
                        (change)="majType(index, $event)"
                      >
                        @for (type of service.types(); track type.code) {
                          <option [value]="type.code">{{ type.libelle }}</option>
                        }
                      </select>
                    </label>

                    <label class="ts-champ large">
                      <span class="ts-champ__intitule">{{ t('ecran.questionnaires.texte-d-aide-facultatif') }}</span>
                      <input
                        type="text"
                        class="ts-champ__controle"
                        [value]="question.aide"
                        (input)="majQuestion(index, 'aide', $event)"
                        [attr.aria-describedby]="'aide-aide-' + index"
                      />
                      <span [id]="'aide-aide-' + index" class="ts-champ__aide">
                        {{ t('ecran.questionnaires.s-affiche-sous-la-question-il-permet-de-garder') }}
                      </span>
                    </label>

                    @if (exigeDesChoix(question.type)) {
                      <label class="ts-champ large">
                        <span class="ts-champ__intitule">{{ t('ecran.questionnaires.choix') }}</span>
                        <input
                          type="text"
                          class="ts-champ__controle"
                          [value]="question.choix"
                          (input)="majQuestion(index, 'choix', $event)"
                          [attr.aria-describedby]="'aide-choix-' + index"
                        />
                        <span [id]="'aide-choix-' + index" class="ts-champ__aide">
                          {{ t('ecran.questionnaires.une-option-par-point-virgule-sous-la-forme') }}
                        </span>
                      </label>
                    }

                    <label class="ts-champ interrupteur">
                      <input
                        type="checkbox"
                        [checked]="question.obligatoire"
                        (change)="majObligatoire(index, $event)"
                      />
                      <span>{{ t('ecran.questionnaires.reponse-obligatoire') }}</span>
                    </label>

                    <!-- Lot A3 (ADR-0032) : section, condition et calcul déclaratifs, préremplissage. -->
                    <div class="enrichi" role="group" [attr.aria-label]="t('ecran.questionnaires.proprietes-enrichies-de-la-question', { index: index + 1 })">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'question-section-' + index">{{ t('ecran.questionnaires.section-code') }}</label>
                        <input
                          type="text"
                          class="ts-champ__controle"
                          [id]="'question-section-' + index"
                          [value]="question.section"
                          (input)="majQuestion(index, 'section', $event)"
                          [attr.aria-describedby]="'aide-section-' + index"
                        />
                        <span [id]="'aide-section-' + index" class="ts-champ__aide">
                          {{ t('ecran.questionnaires.code-d-une-section-declaree-plus-bas') }}
                        </span>
                      </div>
                      <div class="ts-champ large">
                        <label class="ts-champ__intitule" [for]="'question-afficher-si-' + index">
                          {{ t('ecran.questionnaires.n-afficher-que-si-expression') }}
                        </label>
                        <input
                          type="text"
                          class="ts-champ__controle"
                          [id]="'question-afficher-si-' + index"
                          [value]="question.afficherSi"
                          (input)="majQuestion(index, 'afficherSi', $event)"
                          [attr.aria-describedby]="'aide-afficher-si-' + index"
                        />
                        <span [id]="'aide-afficher-si-' + index" class="ts-champ__aide">
                          {{ t('ecran.questionnaires.facultatif-par-exemple-poids-100-et-chute') }}
                        </span>
                      </div>
                      @if (question.type === 'CALCUL') {
                        <div class="ts-champ large">
                          <label class="ts-champ__intitule" [for]="'question-calcul-' + index">
                            {{ t('ecran.questionnaires.calcul-expression') }}
                          </label>
                          <input
                            type="text"
                            class="ts-champ__controle"
                            [id]="'question-calcul-' + index"
                            [value]="question.calcul"
                            (input)="majQuestion(index, 'calcul', $event)"
                            [attr.aria-describedby]="'aide-calcul-' + index"
                          />
                          <span [id]="'aide-calcul-' + index" class="ts-champ__aide">
                            {{ t('ecran.questionnaires.par-exemple-arrondi-poids-taille-taille-1') }}
                          </span>
                        </div>
                      } @else {
                        <div class="ts-champ">
                          <label class="ts-champ__intitule" [for]="'question-source-' + index">
                            {{ t('ecran.questionnaires.preremplir-depuis-le-dossier') }}
                          </label>
                          <select
                            class="ts-champ__controle"
                            [id]="'question-source-' + index"
                            [value]="question.source"
                            (change)="majQuestion(index, 'source', $event)"
                          >
                            <option value="">{{ t('ecran.questionnaires.aucune') }}</option>
                            @for (source of enrichi.sources(); track source.code) {
                              <option [value]="source.code" [selected]="source.code === question.source">
                                {{ source.libelle }}
                              </option>
                            }
                          </select>
                        </div>
                      }
                    </div>

                    <!-- Parcours adaptatif (section 10.3). Offert à partir de la deuxième
                         question seulement : une condition ne peut porter que sur une réponse
                         déjà donnée, et proposer l'inverse ferait saisir une règle que le
                         serveur refuserait. -->
                    @if (index > 0) {
                      <div class="condition" role="group" [attr.aria-label]="t('ecran.questionnaires.condition-d-affichage-de-la-question', { index: index + 1 })">
                        <label class="ts-champ">
                          <span class="ts-champ__intitule">{{ t('ecran.questionnaires.ne-poser-que-si-la-question') }}</span>
                          <select
                            class="ts-champ__controle"
                            [value]="question.conditionQuestion"
                            (change)="majQuestion(index, 'conditionQuestion', $event)"
                          >
                            <option value="">{{ t('ecran.questionnaires.toujours-poser-cette-question') }}</option>
                            @for (anterieure of questionsAnterieures(index); track anterieure.code) {
                              <option [value]="anterieure.code">
                                {{ anterieure.code }} — {{ anterieure.libelle }}
                              </option>
                            }
                          </select>
                        </label>

                        @if (question.conditionQuestion) {
                          <label class="ts-champ">
                            <span class="ts-champ__intitule">{{ t('ecran.questionnaires.vaut-l-une-de-ces-reponses') }}</span>
                            <input
                              type="text"
                              class="ts-champ__controle"
                              [value]="question.conditionValeurs"
                              (input)="majQuestion(index, 'conditionValeurs', $event)"
                              [attr.aria-describedby]="'aide-condition-' + index"
                            />
                            <span [id]="'aide-condition-' + index" class="ts-champ__aide">
                              {{ t('ecran.questionnaires.codes-d-option-separes-par-des-virgules', { codesOffertsPar: codesOffertsPar(index, question.conditionQuestion) }) }}
                            </span>
                          </label>
                        }
                      </div>
                    }
                  </div>

                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    (click)="retirer(index)"
                  >
                    {{ t('ecran.questionnaires.retirer') }}
                    <span class="ts-lecteur-ecran">{{ t('ecran.questionnaires.la-question', { index: index + 1 }) }}</span>
                  </button>
                </li>
              }
            </ol>

            <div class="actions">
              <button type="button" class="ts-bouton" (click)="ajouter()">{{ t('ecran.questionnaires.ajouter-une-question') }}</button>
              <button type="button" class="ts-bouton ts-bouton--principal" (click)="enregistrer()">
                {{ t('ecran.questionnaires.enregistrer-le-brouillon') }}
              </button>
              <button type="button" class="ts-bouton" (click)="publier()">{{ t('ecran.questionnaires.publier-une-version') }}</button>
              <!-- US-608 : un brouillon jamais publié s'abandonne; publié, sa version se retire à date. -->
              @if (service.versions().length === 0) {
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="abandonDemande.set(true)">
                  {{ t('ecran.questionnaires.abandonner-le-brouillon') }}
                </button>
              }
            </div>

            <ts-dialogue
              [titre]="t('ecran.questionnaires.abandonner-le-brouillon-titre')"
              [ouvert]="abandonDemande()"
              (ferme)="abandonDemande.set(false)"
            >
              <p class="dialogue__contexte">{{ brouillon.code }} — {{ brouillon.titre }}</p>
              <p>{{ t('ecran.questionnaires.l-abandon-efface-le-brouillon') }}</p>
              <div class="actions">
                <button type="button" class="ts-bouton ts-bouton--danger" (click)="abandonner(brouillon.code)">
                  {{ t('ecran.questionnaires.abandonner-definitivement') }}
                </button>
                <button type="button" class="ts-bouton" (click)="abandonDemande.set(false)">
                  {{ t('ecran.questionnaires.garder-le-brouillon') }}
                </button>
              </div>
            </ts-dialogue>

            @if (questions().length > 0) {
              <h3>{{ t('ecran.questionnaires.apercu-ce-que-l-usager-verra') }}</h3>
              <p class="precision">
                {{ t('ecran.questionnaires.une-question-a-la-fois-comme-dans-l-espace') }}
              </p>

              @if (apercu(); as vue) {
                <section class="apercu" [attr.aria-label]="t('ecran.questionnaires.apercu-de-la-question')">
                  <p class="apercu__rang">
                    {{ t('ecran.questionnaires.question-2', { rangApercu: rangApercu() + 1, questions: questions().length }) }}
                  </p>
                  <h4 class="apercu__question">{{ vue.libelle || t('ecran.questionnaires.libelle-a-saisir') }}</h4>
                  @if (vue.aide) {
                    <p class="apercu__aide">{{ vue.aide }}</p>
                  }

                  @if (vue.type === 'OUI_NON') {
                    <div class="apercu__options">
                      <span class="apercu__option">{{ t('ecran.questionnaires.oui') }}</span>
                      <span class="apercu__option">{{ t('ecran.questionnaires.non') }}</span>
                    </div>
                  } @else if (exigeDesChoix(vue.type)) {
                    <div class="apercu__options">
                      @for (option of optionsDe(vue); track option.code) {
                        <span class="apercu__option">{{ option.libelle }}</span>
                      } @empty {
                        <span class="apercu__manque">{{ t('ecran.questionnaires.aucun-choix-saisi') }}</span>
                      }
                    </div>
                  } @else if (vue.type === 'NUMERIQUE') {
                    <div class="apercu__champ">{{ t('ecran.questionnaires.une-valeur-chiffree') }}</div>
                  } @else if (vue.type === 'DATE') {
                    <div class="apercu__champ">{{ t('ecran.questionnaires.une-date') }}</div>
                  } @else if (vue.type === 'CALCUL') {
                    <div class="apercu__champ">{{ t('ecran.questionnaires.une-valeur-calculee', { calcul: vue.calcul || t('ecran.questionnaires.expression-a-saisir') }) }}</div>
                  } @else {
                    <div class="apercu__champ">{{ t('ecran.questionnaires.une-reponse-ecrite') }}</div>
                  }

                  @if (!vue.obligatoire) {
                    <p class="apercu__mention">{{ t('ecran.questionnaires.cette-question-peut-etre-laissee-sans-reponse') }}</p>
                  }

                  <div class="apercu__actions">
                    <button
                      type="button"
                      class="ts-bouton"
                      [disabled]="rangApercu() === 0"
                      (click)="apercuPrecedent()"
                    >
                      {{ t('ecran.questionnaires.precedent') }}
                    </button>
                    <button
                      type="button"
                      class="ts-bouton ts-bouton--principal"
                      [disabled]="rangApercu() >= questions().length - 1"
                      (click)="apercuSuivant()"
                    >
                      {{ t('ecran.questionnaires.continuer') }}
                    </button>
                  </div>
                </section>
              }
            }

            <ts-conception-enrichie [brouillon]="brouillon" [versions]="service.versions()" />

            @if (service.versions().length > 0) {
              <h3>{{ t('ecran.questionnaires.versions-publiees') }}</h3>
              <ul class="versions">
                @for (version of service.versions(); track version.numeroVersion) {
                  <li>
                    <strong>{{ t('ecran.questionnaires.version', { numeroVersion: version.numeroVersion }) }}</strong>
                    {{ t('ecran.questionnaires.question-s-en-vigueur-depuis', { nombreDeQuestions: version.nombreDeQuestions, entreeEnVigueur: (version.entreeEnVigueur | date: 'longDate') }) }}
                  </li>
                }
              </ul>
            }
          </div>
        </section>
      }
    </div>

    <!-- Devis 4.9 (ADR-0057) : les gabarits de notes, outils cliniques ciblés comme les formulaires. -->
    <ts-gabarits-de-notes />
  `,
  styles: `
    /* WCAG 2.2 (2.5.8) : une case à cocher atteint 24 px, sans compter son libellé. */
    input[type='checkbox'] {
      inline-size: 1.5rem;
      block-size: 1.5rem;
    }
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      max-width: 52ch;
    }

    .colonnes {
      display: grid;
      grid-template-columns: minmax(min(16rem, 100%), 22rem) minmax(0, 1fr);
      gap: var(--ts-espace-4);
      align-items: start;
    }

    @media (max-width: 60rem) {
      .colonnes {
        grid-template-columns: minmax(0, 1fr);
      }
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      padding: var(--ts-espace-5);
    }

    .formulaire h2,
    .editeur h2,
    .liste h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .alerte-code {
      display: block;
      margin-top: var(--ts-espace-1);
      color: var(--ts-critique);
    }

    .formulaire__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-4);
    }

    .formulaire__actions,
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      justify-content: flex-end;
    }

    .brouillons {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .brouillon {
      display: flex;
      flex-direction: column;
      gap: 2px;
      width: 100%;
      padding: var(--ts-espace-3);
      text-align: left;
      font: inherit;
      color: inherit;
      background: none;
      /* Le cadre est la limite du bouton : 3:1 au moins (1.4.11, ADR-0146). */
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      cursor: pointer;
    }

    .brouillon.actif {
      border-color: var(--ts-accent);
      box-shadow: inset 0 0 0 1px var(--ts-accent);
    }

    .meta {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
      margin: 0;
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--ts-texte-attenue);
    }

    .questions {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .question {
      display: flex;
      /* « Retirer » passe sous les champs quand la largeur manque : sous l'espacement de texte de 1.4.12,
         à 320 px, il sortait de 17 px de la page (ADR-0146). */
      flex-wrap: wrap;
      align-items: flex-start;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .question__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(11rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      flex: 1 1 14rem;
      min-width: 0;
    }

    .question__champs .large {
      grid-column: 1 / -1;
    }

    .interrupteur {
      flex-direction: row;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .series {
      margin-top: var(--ts-espace-3);
    }

    .provenance {
      margin-top: var(--ts-espace-3);
    }

    .destination {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      padding: var(--ts-espace-3);
      margin: var(--ts-espace-3) 0 0;
    }

    .destination__choix {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 2.75rem;
    }

    .destination__choix input {
      inline-size: 1.25rem;
      block-size: 1.25rem;
    }

    .provenance__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(15rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-3);
    }

    .provenance__actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    /*
      L'étiquette dit le régime d'un coup d'œil. La couleur ne le dit jamais seule : le libellé
      porte l'information, faute de quoi elle disparaît pour qui ne distingue pas les teintes.
    */
    .etiquette {
      margin-left: var(--ts-espace-2);
      padding: 0.1rem 0.5rem;
      border-radius: var(--ts-rayon-s);
      border: 1px solid var(--ts-bordure);
      font-size: 0.85rem;
      color: var(--ts-texte-attenue);
    }

    .etiquette[data-publiable='false'] {
      border-color: var(--ts-critique);
      color: var(--ts-critique);
    }

    .catalogue-series {
      list-style: none;
      margin: var(--ts-espace-3) 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .catalogue-series li {
      display: flex;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .catalogue-series .meta {
      display: block;
      margin-top: 2px;
      max-width: 62ch;
    }

    .precision {
      margin: var(--ts-espace-2) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 68ch;
    }

    /* L'aperçu emprunte les proportions de l'espace usager : gros caractères, options espacées,
       une seule question visible. Un aperçu miniature ne montrerait pas ce qu'on cherche à voir. */
    .apercu {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-5);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
    }

    .apercu__rang {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }

    .apercu__question {
      margin: 0;
      font-size: var(--ts-taille-l);
      line-height: 1.3;
    }

    .apercu__aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 60ch;
    }

    .apercu__options {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .apercu__option {
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-height: 44px;
      display: flex;
      align-items: center;
    }

    .apercu__champ {
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      color: var(--ts-texte-attenue);
    }

    .apercu__manque,
    .apercu__mention {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      margin: 0;
    }

    .apercu__actions {
      display: flex;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .versions {
      margin: 0;
      padding-left: var(--ts-espace-4);
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 60ch;
    }

    .enrichi {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      min-width: 0;
      flex-basis: 100%;
    }

    .enrichi .ts-champ {
      min-width: 0;
      overflow-wrap: anywhere;
    }
  `,
})
export class Questionnaires implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_QUESTIONNAIRES);
  protected readonly service = inject(ServiceQuestionnaires);
  protected readonly enrichi = inject(ServiceFormulairesEnrichis);

  private readonly formulaire = signal(false);

  /** Code en cours de saisie, déjà normalisé — ce qu'on voit est ce qui sera enregistré. */
  protected readonly codeSaisi = signal('');

  /**
   * Ce code est-il déjà celui d'un brouillon ?
   *
   * <p>Vérifié pendant la frappe plutôt qu'au retour du serveur : découvrir la collision après
   * avoir rédigé le titre oblige à tout recommencer, et n'apprend rien sur ce qui est libre.
   */
  protected readonly codeDejaPris = computed(() =>
    this.service.elements().some((ligne) => ligne.code === this.codeSaisi()),
  );
  private readonly questionsEditees = signal<readonly QuestionEditable[]>([]);
  private readonly titre = signal('');
  private readonly licence = signal<Licence>('A_ETABLIR');
  private readonly source = signal('');
  private readonly reference = signal('');
  private readonly rangDeLApercu = signal(0);

  protected readonly formulaireOuvert = this.formulaire.asReadonly();
  protected readonly questions = this.questionsEditees.asReadonly();
  protected readonly titreEdite = this.titre.asReadonly();
  protected readonly licenceEditee = this.licence.asReadonly();
  protected readonly sourceEditee = this.source.asReadonly();
  protected readonly referenceEditee = this.reference.asReadonly();

  /** DYN-07 : destination choisie à l'écran, celle du brouillon tant que rien n'est touché. */
  protected readonly destinationChoisie = signal<Destination | null>(null);
  protected readonly destinationEditee = computed(
    () => this.destinationChoisie() ?? this.service.brouillon()?.destination ?? 'USAGER',
  );
  protected readonly champReferentiel = signal<ChampReferentiel>(CHAMP_REFERENTIEL_VIDE);
  protected readonly champReferentielComplet = computed(() => {
    const champ = this.champReferentiel();
    return (
      champ.typeDeReferentiel !== '' && champ.codeQuestion.trim() !== '' && champ.libelle.trim() !== ''
    );
  });

  /** Provenance déclarée du brouillon ouvert, s'il en existe une. */
  protected readonly provenance = computed(() => {
    const brouillon = this.service.brouillon();
    return brouillon ? this.service.provenanceDe(brouillon.code) : null;
  });

  /**
   * Rang courant de l'aperçu, borné aux questions existantes.
   *
   * <p>Le calcul est dérivé plutôt que corrigé à chaque retrait : supprimer la dernière question
   * laisserait sinon l'aperçu pointer au-delà de la liste.
   */
  protected readonly rangApercu = computed(() =>
    Math.min(this.rangDeLApercu(), Math.max(0, this.questionsEditees().length - 1)),
  );

  protected readonly apercu = computed(() => this.questionsEditees()[this.rangApercu()] ?? null);

  private readonly typesAvecChoix = computed(
    () => new Set(this.service.types().filter((type) => type.exigeDesChoix).map((type) => type.code)),
  );

  ngOnInit(): void {
    void this.service.rafraichir();
    void this.enrichi.chargerLesSources();
  }

  protected basculerLeFormulaire(): void {
    this.formulaire.update((ouvert) => !ouvert);
  }

  /**
   * Normalise le code à la frappe.
   *
   * <p>Le domaine n'accepte que majuscules, chiffres et tirets. Le refuser à l'envoi obligeait le
   * pilote à déduire la règle d'un message d'erreur ; la lui appliquer sous les yeux la lui apprend
   * sans l'énoncer. Les espaces deviennent des tirets — c'est ce qu'on veut dire en les tapant.
   */
  protected normaliserLeCode(saisie: string): void {
    const code = saisie
      .normalize('NFD')
      .replace(/\p{M}/gu, '')
      .toUpperCase()
      .replace(/[^A-Z0-9-]+/g, '-')
      .replace(/-{2,}/g, '-')
      .replace(/^-/, '');
    this.codeSaisi.set(code);
  }

  protected async creer(titre: HTMLInputElement): Promise<void> {
    const code = this.codeSaisi();
    if (!code || !titre.value.trim() || this.codeDejaPris()) {
      return;
    }
    if (await this.service.creer(code, titre.value.trim())) {
      this.codeSaisi.set('');
      titre.value = '';
      this.formulaire.set(false);
      this.recopierLeBrouillon();
    }
  }

  protected async ouvrir(code: string): Promise<void> {
    await this.service.ouvrir(code);
    this.recopierLeBrouillon();
  }

  protected fermer(): void {
    this.service.fermer();
    this.questionsEditees.set([]);
  }

  protected exigeDesChoix(type: TypeQuestion): boolean {
    return this.typesAvecChoix().has(type);
  }

  protected ajouter(): void {
    this.questionsEditees.update((questions) => [
      ...questions,
      {
        code: `Q${questions.length + 1}`,
        libelle: '',
        aide: '',
        type: 'OUI_NON',
        choix: '',
        obligatoire: true,
        conditionQuestion: '',
        conditionValeurs: '',
        section: '',
        afficherSi: '',
        calcul: '',
        source: '',
      },
    ]);
  }

  protected retirer(index: number): void {
    this.questionsEditees.update((questions) => questions.filter((_, rang) => rang !== index));
  }

  protected majTitre(evenement: Event): void {
    this.titre.set((evenement.target as HTMLInputElement).value);
  }

  protected majLicence(evenement: Event): void {
    this.licence.set((evenement.target as HTMLSelectElement).value as Licence);
  }

  protected majSource(evenement: Event): void {
    this.source.set((evenement.target as HTMLInputElement).value);
  }

  protected majReference(evenement: Event): void {
    this.reference.set((evenement.target as HTMLInputElement).value);
  }

  protected async declarerLaProvenance(code: string): Promise<void> {
    await this.service.declarerLaProvenance(
      code,
      this.licence(),
      this.source().trim() || null,
      this.reference().trim() || null,
    );
  }

  protected async confirmerLeDroit(code: string): Promise<void> {
    await this.service.confirmerLeDroitDUsage(code);
  }

  protected async retirerLeDroit(code: string): Promise<void> {
    await this.service.retirerLeDroitDUsage(code);
  }

  protected apercuPrecedent(): void {
    this.rangDeLApercu.update((rang) => Math.max(0, rang - 1));
  }

  protected apercuSuivant(): void {
    this.rangDeLApercu.update((rang) =>
      Math.min(this.questionsEditees().length - 1, rang + 1),
    );
  }

  /**
   * Questions qui précèdent celle-ci — les seules dont une condition puisse dépendre.
   *
   * <p>Une question qui dépendrait d'une réponse ultérieure ne s'afficherait jamais. Le serveur le
   * refuse ; ne pas la proposer ici évite au pilote de saisir une règle qu'il verra rejetée.
   */
  protected questionsAnterieures(index: number): readonly QuestionEditable[] {
    return this.questionsEditees()
      .slice(0, index)
      .filter((question) => question.code.trim().length > 0);
  }

  /** Codes que la question source propose — écrits en clair pour éviter la faute de frappe. */
  protected codesOffertsPar(index: number, codeQuestion: string): string {
    const source = this.questionsAnterieures(index).find(
      (question) => question.code.trim() === codeQuestion,
    );
    if (!source) {
      return this.t('ecran.questionnaires.aucune-choisissez-d-abord-une-question');
    }
    if (source.type === 'OUI_NON') {
      return 'OUI, NON';
    }
    const codes = this.versOptions(source.choix).map((option) => option.code);
    return codes.length > 0 ? codes.join(', ') : this.t('ecran.questionnaires.aucune-option-definie');
  }

  /** Options de la question en cours d'aperçu, relues depuis la ligne « CODE = libellé ». */
  protected optionsDe(question: QuestionEditable): readonly OptionSaisie[] {
    return this.versOptions(question.choix);
  }

  protected async destiner(code: string): Promise<void> {
    if (await this.service.destiner(code, this.destinationEditee())) {
      this.destinationChoisie.set(null);
    }
  }

  protected majChampReferentiel(
    champ: 'typeDeReferentiel' | 'codeQuestion' | 'libelle',
    evenement: Event,
  ): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.champReferentiel.update((courant) => ({
      ...courant,
      [champ]: champ === 'codeQuestion' ? valeur.toUpperCase() : valeur,
    }));
  }

  protected majObligatoireReferentiel(evenement: Event): void {
    const obligatoire = (evenement.target as HTMLInputElement).checked;
    this.champReferentiel.update((courant) => ({ ...courant, obligatoire }));
  }

  protected async insererLeReferentiel(code: string): Promise<void> {
    const champ = this.champReferentiel();
    if (await this.service.insererUnReferentiel(code, { ...champ, codeQuestion: champ.codeQuestion.trim() })) {
      this.champReferentiel.set(CHAMP_REFERENTIEL_VIDE);
      this.recopierLeBrouillon();
    }
  }

  protected async insererLaSerie(serie: VueSerie): Promise<void> {
    const brouillon = this.service.brouillon();
    if (!brouillon) {
      return;
    }
    if (await this.service.insererUneSerie(brouillon.code, serie.code)) {
      this.recopierLeBrouillon();
    }
  }

  protected majQuestion(
    index: number,
    champ:
      | 'code'
      | 'libelle'
      | 'aide'
      | 'choix'
      | 'conditionQuestion'
      | 'conditionValeurs'
      | 'section'
      | 'afficherSi'
      | 'calcul'
      | 'source',
    evenement: Event,
  ): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.questionsEditees.update((questions) =>
      questions.map((question, rang) =>
        rang === index ? { ...question, [champ]: valeur } : question,
      ),
    );
  }

  protected majType(index: number, evenement: Event): void {
    const type = (evenement.target as HTMLSelectElement).value as TypeQuestion;
    this.questionsEditees.update((questions) =>
      questions.map((question, rang) => (rang === index ? { ...question, type } : question)),
    );
  }

  protected majObligatoire(index: number, evenement: Event): void {
    const obligatoire = (evenement.target as HTMLInputElement).checked;
    this.questionsEditees.update((questions) =>
      questions.map((question, rang) => (rang === index ? { ...question, obligatoire } : question)),
    );
  }

  protected async enregistrer(): Promise<void> {
    const brouillon = this.service.brouillon();
    if (!brouillon) {
      return;
    }

    const questions: QuestionSaisie[] = this.questionsEditees().map((question) => ({
      code: question.code.trim(),
      libelle: question.libelle.trim(),
      aide: question.aide.trim() || null,
      type: question.type,
      choix: this.exigeDesChoix(question.type) ? this.versOptions(question.choix) : [],
      obligatoire: question.obligatoire,
      condition: question.conditionQuestion.trim()
        ? {
            codeQuestion: question.conditionQuestion.trim(),
            valeursAttendues: question.conditionValeurs
              .split(',')
              .map((valeur) => valeur.trim().toUpperCase())
              .filter((valeur) => valeur.length > 0),
          }
        : null,
      section: question.section.trim().toUpperCase() || null,
      afficherSi: question.afficherSi.trim() || null,
      calcul: question.type === 'CALCUL' ? question.calcul.trim() || null : null,
      source: question.type === 'CALCUL' ? null : question.source || null,
    }));

    if (await this.service.enregistrer(brouillon.code, this.titre().trim(), questions)) {
      this.recopierLeBrouillon();
    }
  }

  /** US-608 : la confirmation d'abandon est ouverte. */
  protected readonly abandonDemande = signal(false);

  protected async abandonner(code: string): Promise<void> {
    if (await this.service.abandonner(code)) {
      this.abandonDemande.set(false);
    }
  }

  protected async publier(): Promise<void> {
    const brouillon = this.service.brouillon();
    if (brouillon) {
      await this.service.publier(brouillon.code);
    }
  }

  /**
   * Relit une ligne « CODE = libellé ; CODE = libellé ».
   *
   * <p>Une entrée sans « = » donne un code dérivé du libellé : c'est la commodité de saisie, et le
   * serveur renvoie ensuite le code retenu, que l'écran réaffiche. Le pilote voit donc tout de
   * suite ce qui sera réellement enregistré, au lieu de le découvrir dans une extraction.
   */
  private versOptions(ligne: string): readonly OptionSaisie[] {
    return ligne
      .split(';')
      .map((entree) => entree.trim())
      .filter((entree) => entree.length > 0)
      .map((entree) => {
        const separation = entree.indexOf('=');
        if (separation < 0) {
          return { code: this.codeDerive(entree), libelle: entree };
        }
        const libelle = entree.slice(separation + 1).trim();
        return {
          code: entree.slice(0, separation).trim().toUpperCase() || this.codeDerive(libelle),
          libelle,
        };
      })
      .filter((option) => option.libelle.length > 0);
  }

  private codeDerive(libelle: string): string {
    const code = libelle
      .normalize('NFD')
      .replace(/\p{M}/gu, '')
      .toUpperCase()
      .replace(/[^A-Z0-9]+/g, '_')
      .replace(/^_+|_+$/g, '');
    return code || 'OPTION';
  }

  /** Recopie le brouillon du serveur dans l'état d'édition — la source de vérité reste le serveur. */
  private recopierLeBrouillon(): void {
    const brouillon = this.service.brouillon();
    if (!brouillon) {
      this.questionsEditees.set([]);
      this.titre.set('');
      return;
    }
    this.titre.set(brouillon.titre);
    this.questionsEditees.set(
      brouillon.questions.map((question) => ({
        code: question.code,
        libelle: question.libelle,
        aide: question.aide ?? '',
        type: question.type,
        choix: question.choix.map((option) => `${option.code} = ${option.libelle}`).join(' ; '),
        obligatoire: question.obligatoire,
        conditionQuestion: question.condition?.codeQuestion ?? '',
        conditionValeurs: (question.condition?.valeursAttendues ?? []).join(', '),
        section: question.section ?? '',
        afficherSi: question.afficherSi ?? '',
        calcul: question.calcul ?? '',
        source: question.source ?? '',
      })),
    );
  }
}

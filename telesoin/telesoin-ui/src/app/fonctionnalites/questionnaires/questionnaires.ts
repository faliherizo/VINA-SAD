import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';

import { ChargeurProgressif } from '../../partage/chargeur-progressif';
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
  imports: [ChargeurProgressif, ConceptionEnrichie, DatePipe, GabaritsDeNotes],
  template: `
    <section class="entete">
      <div>
        <h1>Questionnaires</h1>
        <p class="sous-titre">
          Création et modification sans programmation. Publier fige une version ; les réponses déjà
          recueillies restent attachées à la leur.
        </p>
      </div>

      <button
        type="button"
        class="ts-bouton ts-bouton--principal"
        [attr.aria-expanded]="formulaireOuvert()"
        aria-controls="formulaire-questionnaire"
        (click)="basculerLeFormulaire()"
      >
        Nouveau questionnaire
      </button>
    </section>

    @if (formulaireOuvert()) {
      <section
        id="formulaire-questionnaire"
        class="ts-carte formulaire"
        aria-label="Création d'un questionnaire"
      >
        <h2>Nouveau questionnaire</h2>
        <div class="formulaire__champs">
          <!-- Le code est normalisé pendant la frappe plutôt que refusé à l'envoi : le pilote
               écrivait « cat mpoc », lisait « ne convient pas », et devait deviner la règle. Ce
               qu'il tape devient ce qui sera enregistré, sous ses yeux. -->
          <label class="ts-champ">
            <span class="ts-champ__intitule">Code</span>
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
              Majuscules, chiffres et tirets. Il identifie le questionnaire dans les extractions, et
              ne changera plus une fois des réponses recueillies.
              @if (codeDejaPris()) {
                <strong class="alerte-code">
                  Ce code est déjà pris par un brouillon existant — ouvrez-le, ou choisissez-en un
                  autre.
                </strong>
              }
            </span>
          </label>

          <label class="ts-champ">
            <span class="ts-champ__intitule">Titre</span>
            <input #titre type="text" class="ts-champ__controle" autocomplete="off" required />
          </label>
        </div>

        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="basculerLeFormulaire()">Annuler</button>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            [disabled]="codeSaisi().length === 0 || codeDejaPris()"
            (click)="creer(titre)"
          >
            Créer le brouillon
          </button>
        </div>
      </section>
    }

    <div class="colonnes">
      <section class="ts-carte liste" aria-label="Brouillons de questionnaires">
        <div class="ts-carte__entete">
          <h2>Brouillons</h2>
          <span class="ts-etiquette">{{ service.total() }}</span>
        </div>

        <div class="ts-carte__corps">
          @if (service.elements().length === 0) {
            <p class="vide">Aucun brouillon pour le moment.</p>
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
                      {{ brouillon.questions.length }} question(s)
                      @if (brouillon.modifieA) {
                        · modifié le {{ brouillon.modifieA | date: 'mediumDate' }}
                      }
                    </span>
                  </button>
                </li>
              }
            </ul>

            <ts-chargeur-progressif
              [charges]="service.nombreCharges()"
              [total]="service.total()"
              libelle="questionnaires"
              [resteACharger]="service.resteACharger()"
              [enChargement]="service.enChargement()"
              (chargerLaSuite)="service.chargerLaSuite()"
            />
          }
        </div>
      </section>

      @if (service.brouillon(); as brouillon) {
        <section class="ts-carte editeur" aria-label="Édition du questionnaire">
          <div class="ts-carte__entete">
            <div>
              <h2>{{ brouillon.titre }}</h2>
              <p class="meta ts-chiffres">{{ brouillon.code }}</p>
            </div>
            <button type="button" class="ts-bouton ts-bouton--compact" (click)="fermer()">
              Fermer
            </button>
          </div>

          <div class="ts-carte__corps">
            <label class="ts-champ">
              <span class="ts-champ__intitule">Titre</span>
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
                Provenance et droits d'usage
                @if (provenance(); as declaree) {
                  <span class="etiquette" [attr.data-publiable]="declaree.publiable">
                    {{ declaree.libelleLicence }}
                  </span>
                } @else {
                  <span class="etiquette" data-publiable="true">Non déclarée</span>
                }
              </summary>

              @if (provenance(); as declaree) {
                @if (!declaree.publiable) {
                  <p class="ts-avis ts-avis--avertissement" role="status">
                    Instrument sous licence de {{ declaree.source }}, dont le droit d'usage n'a pas
                    été confirmé. La publication est refusée tant qu'il ne l'est pas.
                  </p>
                }
                @if (declaree.droitDUsageConfirme) {
                  <p class="precision">
                    Droit d'usage confirmé par {{ declaree.confirmePar }}
                    le {{ declaree.confirmeA | date: 'longDate' : undefined : 'fr-CA' }}.
                  </p>
                }
              }

              <div class="provenance__champs">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="licence">Régime de droits</label>
                  <select
                    id="licence"
                    class="ts-champ__controle"
                    [value]="licenceEditee()"
                    (change)="majLicence($event)"
                  >
                    <option value="A_ETABLIR">Régime à établir</option>
                    <option value="LIBRE">Libre de droits ou rédigé sur place</option>
                    <option value="SOUS_LICENCE">Sous licence : droit d'usage requis</option>
                  </select>
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="source">Détenteur ou source</label>
                  <input
                    id="source"
                    type="text"
                    class="ts-champ__controle"
                    [value]="sourceEditee()"
                    (input)="majSource($event)"
                  />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="reference">Référence</label>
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
                  Enregistrer la provenance
                </button>

                @if (provenance()?.droitDUsageConfirme) {
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    (click)="retirerLeDroit(brouillon.code)"
                  >
                    Retirer le droit d'usage
                  </button>
                } @else if (licenceEditee() === 'SOUS_LICENCE') {
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    (click)="confirmerLeDroit(brouillon.code)"
                  >
                    Confirmer le droit d'usage
                  </button>
                }
              </div>
            </details>

            <details class="provenance formulaire-dynamique">
              <summary>Destination et champs tirés d'un référentiel</summary>
              <p class="precision">
                Un questionnaire de l'usager se remplit dans son espace; un formulaire de
                l'intervenant (évaluation, grille) se remplit depuis le dossier de l'usager. La
                destination vaut pour la prochaine version publiée : les fiches déjà remplies gardent
                la leur.
              </p>
              <fieldset class="destination">
                <legend>Destiné à</legend>
                <label class="destination__choix">
                  <input
                    type="radio"
                    name="destination"
                    value="USAGER"
                    [checked]="destinationEditee() === 'USAGER'"
                    (change)="destinationChoisie.set('USAGER')"
                  />
                  L'usager, dans son espace
                </label>
                <label class="destination__choix">
                  <input
                    type="radio"
                    name="destination"
                    value="INTERVENANT"
                    [checked]="destinationEditee() === 'INTERVENANT'"
                    (change)="destinationChoisie.set('INTERVENANT')"
                  />
                  L'intervenant, au dossier de l'usager
                </label>
              </fieldset>
              <div class="provenance__actions">
                <button type="button" class="ts-bouton ts-bouton--compact" (click)="destiner(brouillon.code)">
                  Enregistrer la destination
                </button>
              </div>

              @if (service.referentiels().length > 0) {
                <h4>Question tirée d'un référentiel</h4>
                <p class="precision">
                  Les options sont copiées des valeurs actives du référentiel, puis figées à la
                  publication : réorganiser le référentiel ne change pas une version publiée.
                </p>
                <div class="provenance__champs">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="champ-referentiel-type">Référentiel</label>
                    <select
                      id="champ-referentiel-type"
                      class="ts-champ__controle"
                      [value]="champReferentiel().typeDeReferentiel"
                      (change)="majChampReferentiel('typeDeReferentiel', $event)"
                    >
                      <option value="">Choisir…</option>
                      @for (type of service.referentiels(); track type) {
                        <option [value]="type">{{ type }}</option>
                      }
                    </select>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="champ-referentiel-code">Code de la question</label>
                    <input
                      id="champ-referentiel-code"
                      type="text"
                      class="ts-champ__controle"
                      [value]="champReferentiel().codeQuestion"
                      (input)="majChampReferentiel('codeQuestion', $event)"
                    />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="champ-referentiel-libelle">Libellé de la question</label>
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
                  Réponse obligatoire
                </label>
                <div class="provenance__actions">
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    [disabled]="!champReferentielComplet()"
                    (click)="insererLeReferentiel(brouillon.code)"
                  >
                    Ajouter la question
                  </button>
                </div>
              }
            </details>

            @if (service.series().length > 0) {
              <details class="series">
                <summary>Partir d'une série clinique</summary>
                <p class="precision">
                  Un point de départ, non un instrument validé : ces séries ne portent ni score ni
                  interprétation automatique. Elles évitent la page blanche, devant laquelle chaque
                  établissement recompose un questionnaire que l'évaluation ne pourra pas comparer.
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
                        Insérer {{ serie.nombreDeQuestions }} question(s)
                        <span class="ts-lecteur-ecran">— série {{ serie.titre }}</span>
                      </button>
                    </li>
                  }
                </ul>
              </details>
            }

            <h3>Questions</h3>
            @if (questions().length === 0) {
              <p class="vide">
                Aucune question. Un questionnaire sans question ne peut pas être publié : il
                apparaîtrait à l'usager comme une tâche vide.
              </p>
            }

            <ol class="questions">
              @for (question of questions(); track $index; let index = $index) {
                <li class="question">
                  <div class="question__champs">
                    <label class="ts-champ">
                      <span class="ts-champ__intitule">Code</span>
                      <input
                        type="text"
                        class="ts-champ__controle"
                        [value]="question.code"
                        (input)="majQuestion(index, 'code', $event)"
                      />
                    </label>

                    <label class="ts-champ large">
                      <span class="ts-champ__intitule">Libellé présenté à l'usager</span>
                      <input
                        type="text"
                        class="ts-champ__controle"
                        [value]="question.libelle"
                        (input)="majQuestion(index, 'libelle', $event)"
                      />
                    </label>

                    <label class="ts-champ">
                      <span class="ts-champ__intitule">Type</span>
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
                      <span class="ts-champ__intitule">Texte d'aide (facultatif)</span>
                      <input
                        type="text"
                        class="ts-champ__controle"
                        [value]="question.aide"
                        (input)="majQuestion(index, 'aide', $event)"
                        [attr.aria-describedby]="'aide-aide-' + index"
                      />
                      <span [id]="'aide-aide-' + index" class="ts-champ__aide">
                        S'affiche sous la question. Il permet de garder la question courte tout en
                        précisant ce qu'on entend par là.
                      </span>
                    </label>

                    @if (exigeDesChoix(question.type)) {
                      <label class="ts-champ large">
                        <span class="ts-champ__intitule">Choix</span>
                        <input
                          type="text"
                          class="ts-champ__controle"
                          [value]="question.choix"
                          (input)="majQuestion(index, 'choix', $event)"
                          [attr.aria-describedby]="'aide-choix-' + index"
                        />
                        <span [id]="'aide-choix-' + index" class="ts-champ__aide">
                          Une option par point-virgule, sous la forme « CODE = libellé ». Le code
                          part à l'extraction, le libellé s'adresse à l'usager : reformuler le
                          libellé ne coupe donc pas la série de réponses en deux.
                        </span>
                      </label>
                    }

                    <label class="ts-champ interrupteur">
                      <input
                        type="checkbox"
                        [checked]="question.obligatoire"
                        (change)="majObligatoire(index, $event)"
                      />
                      <span>Réponse obligatoire</span>
                    </label>

                    <!-- Lot A3 (ADR-0032) : section, condition et calcul déclaratifs, préremplissage. -->
                    <div class="enrichi" role="group" [attr.aria-label]="'Propriétés enrichies de la question ' + (index + 1)">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'question-section-' + index">Section (code)</label>
                        <input
                          type="text"
                          class="ts-champ__controle"
                          [id]="'question-section-' + index"
                          [value]="question.section"
                          (input)="majQuestion(index, 'section', $event)"
                          [attr.aria-describedby]="'aide-section-' + index"
                        />
                        <span [id]="'aide-section-' + index" class="ts-champ__aide">
                          Code d'une section déclarée plus bas; les questions d'une section se suivent.
                        </span>
                      </div>
                      <div class="ts-champ large">
                        <label class="ts-champ__intitule" [for]="'question-afficher-si-' + index">
                          N'afficher que si (expression)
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
                          Facultatif, par exemple « POIDS &gt; 100 et CHUTE ». Ne lit que des questions
                          antérieures; à la place de la condition simple, pas en plus.
                        </span>
                      </div>
                      @if (question.type === 'CALCUL') {
                        <div class="ts-champ large">
                          <label class="ts-champ__intitule" [for]="'question-calcul-' + index">
                            Calcul (expression)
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
                            Par exemple « arrondi(POIDS / (TAILLE * TAILLE), 1) ». La valeur est
                            recalculée par le serveur à l'enregistrement de la fiche.
                          </span>
                        </div>
                      } @else {
                        <div class="ts-champ">
                          <label class="ts-champ__intitule" [for]="'question-source-' + index">
                            Préremplir depuis le dossier
                          </label>
                          <select
                            class="ts-champ__controle"
                            [id]="'question-source-' + index"
                            [value]="question.source"
                            (change)="majQuestion(index, 'source', $event)"
                          >
                            <option value="">Aucune</option>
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
                      <div class="condition" role="group" [attr.aria-label]="'Condition d’affichage de la question ' + (index + 1)">
                        <label class="ts-champ">
                          <span class="ts-champ__intitule">Ne poser que si la question</span>
                          <select
                            class="ts-champ__controle"
                            [value]="question.conditionQuestion"
                            (change)="majQuestion(index, 'conditionQuestion', $event)"
                          >
                            <option value="">— toujours poser cette question —</option>
                            @for (anterieure of questionsAnterieures(index); track anterieure.code) {
                              <option [value]="anterieure.code">
                                {{ anterieure.code }} — {{ anterieure.libelle }}
                              </option>
                            }
                          </select>
                        </label>

                        @if (question.conditionQuestion) {
                          <label class="ts-champ">
                            <span class="ts-champ__intitule">vaut l'une de ces réponses</span>
                            <input
                              type="text"
                              class="ts-champ__controle"
                              [value]="question.conditionValeurs"
                              (input)="majQuestion(index, 'conditionValeurs', $event)"
                              [attr.aria-describedby]="'aide-condition-' + index"
                            />
                            <span [id]="'aide-condition-' + index" class="ts-champ__aide">
                              Codes d'option séparés par des virgules. Réponses possibles :
                              {{ codesOffertsPar(index, question.conditionQuestion) }}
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
                    Retirer
                    <span class="ts-lecteur-ecran">la question {{ index + 1 }}</span>
                  </button>
                </li>
              }
            </ol>

            <div class="actions">
              <button type="button" class="ts-bouton" (click)="ajouter()">Ajouter une question</button>
              <button type="button" class="ts-bouton ts-bouton--principal" (click)="enregistrer()">
                Enregistrer le brouillon
              </button>
              <button type="button" class="ts-bouton" (click)="publier()">Publier une version</button>
            </div>

            @if (questions().length > 0) {
              <h3>Aperçu — ce que l'usager verra</h3>
              <p class="precision">
                Une question à la fois, comme dans l'espace de l'usager. C'est la seule façon de
                voir qu'une question est trop longue, qu'un choix manque, ou qu'un libellé se
                comprend mal une fois isolé de sa liste.
              </p>

              @if (apercu(); as vue) {
                <section class="apercu" aria-label="Aperçu de la question">
                  <p class="apercu__rang">
                    Question {{ rangApercu() + 1 }} sur {{ questions().length }}
                  </p>
                  <h4 class="apercu__question">{{ vue.libelle || '(libellé à saisir)' }}</h4>
                  @if (vue.aide) {
                    <p class="apercu__aide">{{ vue.aide }}</p>
                  }

                  @if (vue.type === 'OUI_NON') {
                    <div class="apercu__options">
                      <span class="apercu__option">Oui</span>
                      <span class="apercu__option">Non</span>
                    </div>
                  } @else if (exigeDesChoix(vue.type)) {
                    <div class="apercu__options">
                      @for (option of optionsDe(vue); track option.code) {
                        <span class="apercu__option">{{ option.libelle }}</span>
                      } @empty {
                        <span class="apercu__manque">Aucun choix saisi.</span>
                      }
                    </div>
                  } @else if (vue.type === 'NUMERIQUE') {
                    <div class="apercu__champ">Une valeur chiffrée</div>
                  } @else if (vue.type === 'DATE') {
                    <div class="apercu__champ">Une date</div>
                  } @else if (vue.type === 'CALCUL') {
                    <div class="apercu__champ">Une valeur calculée : {{ vue.calcul || '(expression à saisir)' }}</div>
                  } @else {
                    <div class="apercu__champ">Une réponse écrite</div>
                  }

                  @if (!vue.obligatoire) {
                    <p class="apercu__mention">Cette question peut être laissée sans réponse.</p>
                  }

                  <div class="apercu__actions">
                    <button
                      type="button"
                      class="ts-bouton"
                      [disabled]="rangApercu() === 0"
                      (click)="apercuPrecedent()"
                    >
                      Précédent
                    </button>
                    <button
                      type="button"
                      class="ts-bouton ts-bouton--principal"
                      [disabled]="rangApercu() >= questions().length - 1"
                      (click)="apercuSuivant()"
                    >
                      Continuer
                    </button>
                  </div>
                </section>
              }
            }

            <ts-conception-enrichie [brouillon]="brouillon" [versions]="service.versions()" />

            @if (service.versions().length > 0) {
              <h3>Versions publiées</h3>
              <ul class="versions">
                @for (version of service.versions(); track version.numeroVersion) {
                  <li>
                    <strong>Version {{ version.numeroVersion }}</strong>
                    — {{ version.nombreDeQuestions }} question(s), en vigueur depuis le
                    {{ version.entreeEnVigueur | date: 'longDate' }}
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
      border: 1px solid var(--ts-bordure);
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
      flex: 1;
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
      return 'aucune (choisissez d’abord une question)';
    }
    if (source.type === 'OUI_NON') {
      return 'OUI, NON';
    }
    const codes = this.versOptions(source.choix).map((option) => option.code);
    return codes.length > 0 ? codes.join(', ') : 'aucune option définie';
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

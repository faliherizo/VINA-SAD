import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';

import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import {
  NIVEAUX,
  NiveauAlerte,
  PARAMETRES,
  Parametre,
  ParametreSaisi,
  RegleSaisie,
  ServiceProtocoles,
  TYPES_DE_REGLE,
  TypeRegle,
} from './service-protocoles';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_PROTOCOLES } from './libelles-protocoles';
import { LIBELLES_SERVICE_PROTOCOLES } from './libelles-service-protocoles';

/**
 * Éditeur de protocoles — section 10.3 de l'avis (lot C).
 *
 * <p>Trois temps distincts et visibles : on rédige un brouillon, on le simule sur l'historique réel,
 * puis on le publie. Un protocole enregistré n'a aucun effet ; seule la publication en a un. Confondre
 * les deux ferait basculer une cohorte entière sur une règle jamais éprouvée.
 *
 * <p>La simulation ne produit aucune alerte : elle rejoue les mesures déjà reçues et compte ce qui se
 * serait déclenché. C'est ce qui permet de découvrir avant publication qu'une règle produirait
 * quatre-vingts alertes par jour.
 */
@Component({
  selector: 'ts-protocoles',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [TuileIndicateur, ChargeurProgressif, DateRegionale],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.protocoles.protocoles-de-telesuivi') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.protocoles.parametres-surveilles-frequences-et-regles') }}
        </p>
      </div>

      <button type="button" class="ts-bouton ts-bouton--principal" (click)="basculerLaCreation()">
        {{ t('ecran.protocoles.nouveau-protocole') }}
      </button>
    </section>

    @if (creationOuverte()) {
      <section class="ts-carte formulaire" [attr.aria-label]="t('ecran.protocoles.creation-d-un-protocole')">
        <h2>{{ t('ecran.protocoles.nouveau-protocole') }}</h2>
        <div class="formulaire__champs">
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.protocoles.code') }}</span>
            <input
              #code
              type="text"
              class="ts-champ__controle"
              autocomplete="off"
              aria-describedby="aide-code"
            />
            <span id="aide-code" class="ts-champ__aide">
              {{ t('ecran.protocoles.court-et-stable-il-figurera-dans-les-dossiers') }}
            </span>
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.protocoles.intitule') }}</span>
            <input #libelle type="text" class="ts-champ__controle" autocomplete="off" />
          </label>
        </div>
        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="basculerLaCreation()">{{ t('ecran.protocoles.annuler') }}</button>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            (click)="creer(code, libelle)"
          >
            {{ t('ecran.protocoles.creer-le-brouillon') }}
          </button>
        </div>
      </section>
    }

    <div class="colonnes">
      <section class="liste" [attr.aria-label]="t('ecran.protocoles.protocoles-de-l-etablissement')">
        @if (service.enChargement() && service.elements().length === 0) {
          @for (rang of squelettes; track rang) {
            <div class="ts-squelette squelette-ligne"></div>
          }
        } @else if (service.elements().length === 0) {
          <div class="ts-carte ts-etat-vide">
            <strong>{{ t('ecran.protocoles.aucun-protocole') }}</strong>
            <span>{{ t('ecran.protocoles.creez-un-premier-brouillon-pour-commencer') }}</span>
          </div>
        } @else {
          <div class="ts-carte">
            <ul class="protocoles">
              @for (protocole of service.elements(); track protocole.code) {
                <li>
                  <button
                    type="button"
                    class="protocole"
                    [class.protocole--actif]="service.brouillon()?.code === protocole.code"
                    [attr.aria-current]="
                      service.brouillon()?.code === protocole.code ? 'true' : null
                    "
                    (click)="ouvrir(protocole.code)"
                  >
                    <strong>{{ protocole.libelle }}</strong>
                    <span class="protocole__code ts-chiffres">{{ protocole.code }}</span>
                    <span class="protocole__resume">
                      {{ t('ecran.protocoles.parametre-s-regle', { parametres: protocole.parametres.length, regles: protocole.regles.length }) }}
                    </span>
                  </button>
                </li>
              }
            </ul>

            <ts-chargeur-progressif
              [charges]="service.nombreCharges()"
              [total]="service.total()"
              libelle="protocoles"
              [resteACharger]="service.resteACharger()"
              [enChargement]="service.enChargement()"
              (chargerLaSuite)="service.chargerLaSuite()"
            />
          </div>
        }
      </section>

      <section class="editeur" [attr.aria-label]="t('ecran.protocoles.edition-du-protocole')">
        @if (service.brouillon(); as brouillon) {
          <div class="ts-carte bloc">
            <header class="bloc__entete">
              <div>
                <h2>{{ brouillon.libelle }}</h2>
                <p class="bloc__precision">
                  {{ t('ecran.protocoles.brouillon') }}
                  @if (brouillon.modifieA) {
                    {{ t('ecran.protocoles.modifie', { modifieA: (brouillon.modifieA | date: 'medium') }) }}
                    @if (brouillon.modifiePar) {
                      {{ t('ecran.protocoles.par', { modifiePar: brouillon.modifiePar }) }}
                    }
                  }
                </p>
              </div>
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="service.fermer()">
                {{ t('ecran.protocoles.fermer') }}
              </button>
            </header>

            <h3>{{ t('ecran.protocoles.parametres-surveilles') }}</h3>
            @if (parametres().length === 0) {
              <p class="vide">{{ t('ecran.protocoles.aucun-parametre-un-protocole-sans-parametre') }}</p>
            } @else {
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">
                    {{ t('ecran.protocoles.parametres-du-protocole', { brouillon: brouillon.code }) }}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">{{ t('ecran.protocoles.parametre') }}</th>
                      <th scope="col" class="numerique">{{ t('ecran.protocoles.frequence-h') }}</th>
                      <th scope="col" class="numerique">{{ t('ecran.protocoles.tolerance-h') }}</th>
                      <th scope="col" class="numerique">{{ t('ecran.protocoles.seuil-bas') }}</th>
                      <th scope="col" class="numerique">{{ t('ecran.protocoles.seuil-haut') }}</th>
                      <th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.protocoles.actions') }}</span></th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (ligne of parametres(); track ligne.parametre; let rang = $index) {
                      <tr>
                        <td>{{ libelleParametre(ligne.parametre) }}</td>
                        <td class="ts-chiffres numerique">{{ ligne.frequenceHeures }}</td>
                        <td class="ts-chiffres numerique">{{ ligne.toleranceHeures }}</td>
                        <td class="ts-chiffres numerique">{{ ligne.seuilInferieur ?? '—' }}</td>
                        <td class="ts-chiffres numerique">{{ ligne.seuilSuperieur ?? '—' }}</td>
                        <td>
                          <button
                            type="button"
                            class="ts-bouton ts-bouton--compact"
                            (click)="retirerParametre(rang)"
                          >
                            {{ t('ecran.protocoles.retirer') }}
                            <span class="ts-lecteur-ecran">
                              {{ t('ecran.protocoles.le-parametre', { libelleParametre: libelleParametre(ligne.parametre) }) }}
                            </span>
                          </button>
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }

            <div class="ajout" role="group" [attr.aria-label]="t('ecran.protocoles.ajouter-un-parametre')">
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.parametre') }}</span>
                <select #pParametre class="ts-champ__controle">
                  @for (option of tousLesParametres; track option.code) {
                    <option [value]="option.code">{{ option.libelle }}</option>
                  }
                </select>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.frequence-h') }}</span>
                <input #pFrequence type="number" min="1" value="24" class="ts-champ__controle" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.tolerance-h') }}</span>
                <input #pTolerance type="number" min="1" value="4" class="ts-champ__controle" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.seuil-bas') }}</span>
                <input #pBas type="number" step="0.1" class="ts-champ__controle" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.seuil-haut') }}</span>
                <input #pHaut type="number" step="0.1" class="ts-champ__controle" />
              </label>
              <button
                type="button"
                class="ts-bouton"
                (click)="ajouterParametre(pParametre, pFrequence, pTolerance, pBas, pHaut)"
              >
                {{ t('ecran.protocoles.ajouter') }}
              </button>
            </div>

            <h3>{{ t('ecran.protocoles.regles-d-alerte') }}</h3>
            @if (regles().length === 0) {
              <p class="vide">
                {{ t('ecran.protocoles.aucune-regle-le-protocole-collectera') }}
              </p>
            } @else {
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">
                    {{ t('ecran.protocoles.regles-d-alerte-du-protocole', { brouillon: brouillon.code }) }}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">{{ t('ecran.protocoles.code') }}</th>
                      <th scope="col">{{ t('ecran.protocoles.type') }}</th>
                      <th scope="col">{{ t('ecran.protocoles.parametre') }}</th>
                      <th scope="col">{{ t('ecran.protocoles.niveau') }}</th>
                      <th scope="col">{{ t('ecran.protocoles.reglage') }}</th>
                      <th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.protocoles.actions') }}</span></th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (regle of regles(); track regle.code; let rang = $index) {
                      <tr>
                        <td class="ts-chiffres">{{ regle.code }}</td>
                        <td>{{ libelleType(regle.type) }}</td>
                        <td>{{ libelleParametre(regle.parametre) }}</td>
                        <td>
                          <span class="ts-badge" [class]="classeNiveau(regle.niveau)">
                            {{ libelleNiveau(regle.niveau) }}
                          </span>
                        </td>
                        <td class="reglage">{{ reglageDe(regle) }}</td>
                        <td>
                          <button
                            type="button"
                            class="ts-bouton ts-bouton--compact"
                            (click)="retirerRegle(rang)"
                          >
                            {{ t('ecran.protocoles.retirer') }}<span class="ts-lecteur-ecran"> {{ t('ecran.protocoles.la-regle', { regle: regle.code }) }}</span>
                          </button>
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }

            <div class="ajout" role="group" [attr.aria-label]="t('ecran.protocoles.ajouter-une-regle')">
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.code') }}</span>
                <input #rCode type="text" class="ts-champ__controle" autocomplete="off" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.type') }}</span>
                <select
                  #rType
                  class="ts-champ__controle"
                  (change)="typeEnCours.set($any($event.target).value)"
                >
                  @for (option of typesDeRegle; track option.code) {
                    <option [value]="option.code">{{ option.libelle }}</option>
                  }
                </select>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.parametre') }}</span>
                <select #rParametre class="ts-champ__controle">
                  @for (option of tousLesParametres; track option.code) {
                    <option [value]="option.code">{{ option.libelle }}</option>
                  }
                </select>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.niveau') }}</span>
                <select #rNiveau class="ts-champ__controle">
                  @for (option of niveaux; track option.code) {
                    <option [value]="option.code">{{ option.libelle }}</option>
                  }
                </select>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.ecart-occurrences') }}</span>
                <input
                  #rReglage
                  type="number"
                  step="0.1"
                  class="ts-champ__controle"
                  aria-describedby="aide-reglage"
                />
                <span id="aide-reglage" class="ts-champ__aide">
                  {{ t('ecran.protocoles.ecart-declencheur-pour-une-variation-nombre') }}
                </span>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.protocoles.fenetre-j') }}</span>
                <input #rFenetre type="number" min="1" value="3" class="ts-champ__controle" />
              </label>

              <!-- Combinaison mesure ⊕ réponse (section 10.2). Ces champs n'apparaissent que pour
                   la règle qui les emploie : les montrer toujours ferait quatre champs vides sur
                   cinq règles, et c'est ainsi qu'un formulaire cesse d'être rempli avec soin. -->
              @if (typeEnCours() === 'SUR_REPONSE') {
                <label class="ts-champ">
                  <span class="ts-champ__intitule">{{ t('ecran.protocoles.questionnaire') }}</span>
                  <select
                    class="ts-champ__controle"
                    [value]="questionnaireObserve()"
                    (change)="questionnaireObserve.set($any($event.target).value)"
                  >
                    <option value="">{{ t('ecran.protocoles.choisir') }}</option>
                    @for (code of service.brouillon()?.questionnaires ?? []; track code) {
                      <option [value]="code">{{ code }}</option>
                    }
                  </select>
                </label>
                <label class="ts-champ">
                  <span class="ts-champ__intitule">{{ t('ecran.protocoles.code-de-la-question') }}</span>
                  <input
                    type="text"
                    class="ts-champ__controle"
                    autocomplete="off"
                    [value]="questionObservee()"
                    (input)="questionObservee.set($any($event.target).value)"
                  />
                </label>
                <label class="ts-champ">
                  <span class="ts-champ__intitule">{{ t('ecran.protocoles.reponses-declenchantes') }}</span>
                  <input
                    type="text"
                    class="ts-champ__controle"
                    aria-describedby="aide-reponses"
                    [value]="reponsesDeclenchantes()"
                    (input)="reponsesDeclenchantes.set($any($event.target).value)"
                  />
                  <span id="aide-reponses" class="ts-champ__aide">
                    {{ t('ecran.protocoles.codes-d-option-separes-par-des-virgules-tels') }}
                  </span>
                </label>
                <label class="ts-champ">
                  <span class="ts-champ__intitule">{{ t('ecran.protocoles.fraicheur-h') }}</span>
                  <input
                    type="number"
                    min="1"
                    class="ts-champ__controle"
                    [value]="fraicheurHeures()"
                    (input)="fraicheurHeures.set(+$any($event.target).value || 24)"
                    aria-describedby="aide-fraicheur"
                  />
                  <span id="aide-fraicheur" class="ts-champ__aide">
                    {{ t('ecran.protocoles.au-dela-la-reponse-est-trop-ancienne') }}
                  </span>
                </label>
                <label class="ts-champ interrupteur">
                  <input
                    type="checkbox"
                    [checked]="exigeMesureHorsSeuil()"
                    (change)="exigeMesureHorsSeuil.set($any($event.target).checked)"
                  />
                  <span>{{ t('ecran.protocoles.exiger-aussi-une-mesure-hors-seuil') }}</span>
                </label>
              }

              <button
                type="button"
                class="ts-bouton"
                (click)="ajouterRegle(rCode, rType, rParametre, rNiveau, rReglage, rFenetre)"
              >
                {{ t('ecran.protocoles.ajouter') }}
              </button>
            </div>

            <footer class="bloc__actions">
              <button type="button" class="ts-bouton" (click)="enregistrer()">
                {{ t('ecran.protocoles.enregistrer-le-brouillon') }}
              </button>
              <button type="button" class="ts-bouton" (click)="simuler()">
                {{ t('ecran.protocoles.simuler-sur-jours', { joursDeSimulation: joursDeSimulation() }) }}
              </button>
              <button
                type="button"
                class="ts-bouton ts-bouton--principal"
                [disabled]="!simulationConcluante()"
                (click)="publier()"
              >
                {{ t('ecran.protocoles.publier') }}
              </button>
            </footer>

            @if (!simulationConcluante()) {
              <p class="garde-fou" role="note">
                {{ t('ecran.protocoles.la-publication-reste-fermee-tant') }}
              </p>
            }
          </div>

          @if (service.apercu(); as apercu) {
            <div class="ts-carte bloc" aria-live="polite">
              <h3>{{ t('ecran.protocoles.apercu-de-la-simulation') }}</h3>
              <p class="bloc__precision">
                {{ t('ecran.protocoles.rejoue-sur-jours-d-historique-reel-aucune', { joursSimules: apercu.joursSimules }) }}
              </p>

              <div class="indicateurs">
                <ts-tuile-indicateur
                  [intitule]="t('ecran.protocoles.declenchements')"
                  [valeur]="apercu.declenchements"
                  [saillante]="apercu.declenchements > apercu.usagersExamines * 3"
                />
                <ts-tuile-indicateur
                  [intitule]="t('ecran.protocoles.usagers-concernes')"
                  [valeur]="apercu.usagersConcernes"
                  [precision]="t('ecran.protocoles.sur-examines', { usagersExamines: apercu.usagersExamines })"
                />
                <ts-tuile-indicateur [intitule]="t('ecran.protocoles.mesures-examinees')" [valeur]="apercu.mesuresExaminees" />
              </div>

              @if (apercu.avertissement) {
                <p class="avertissement" role="status">{{ apercu.avertissement }}</p>
              }

              @if (apercu.parRegle.length > 0) {
                <div class="tableau-defilant">
                  <table>
                    <caption class="ts-lecteur-ecran">
                      {{ t('ecran.protocoles.declenchements-par-regle') }}
                    </caption>
                    <thead>
                      <tr>
                        <th scope="col">{{ t('ecran.protocoles.regle') }}</th>
                        <th scope="col" class="numerique">{{ t('ecran.protocoles.declenchements') }}</th>
                      </tr>
                    </thead>
                    <tbody>
                      @for (ligne of apercu.parRegle; track ligne.codeRegle) {
                        <tr>
                          <td class="ts-chiffres">{{ ligne.codeRegle }}</td>
                          <td class="ts-chiffres numerique">{{ ligne.declenchements }}</td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              }

              @if (apercu.echantillon.length > 0) {
                <h4>{{ t('ecran.protocoles.echantillon') }}</h4>
                <ul class="echantillon">
                  @for (exemple of apercu.echantillon; track exemple) {
                    <li>{{ exemple }}</li>
                  }
                </ul>
              }
            </div>
          }

          @if (service.versions().length > 0) {
            <div class="ts-carte bloc">
              <h3>{{ t('ecran.protocoles.versions-publiees') }}</h3>
              <p class="bloc__precision">
                {{ t('ecran.protocoles.un-suivi-ouvert-conserve-la-version-sous') }}
              </p>
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">
                    {{ t('ecran.protocoles.versions-publiees-du-protocole') }}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col" class="numerique">{{ t('ecran.protocoles.version') }}</th>
                      <th scope="col">{{ t('ecran.protocoles.intitule') }}</th>
                      <th scope="col">{{ t('ecran.protocoles.publiee') }}</th>
                      <th scope="col">{{ t('ecran.protocoles.par-2') }}</th>
                      <th scope="col" class="numerique">{{ t('ecran.protocoles.parametres') }}</th>
                      <th scope="col" class="numerique">{{ t('ecran.protocoles.regles') }}</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (version of service.versions(); track version.numeroVersion) {
                      <tr>
                        <td class="ts-chiffres numerique">{{ version.numeroVersion }}</td>
                        <td>{{ version.libelle }}</td>
                        <td>{{ version.publieeA | date: 'medium' }}</td>
                        <td>{{ version.publieePar }}</td>
                        <td class="ts-chiffres numerique">{{ version.nombreDeParametres }}</td>
                        <td class="ts-chiffres numerique">{{ version.nombreDeRegles }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </div>
          }
        } @else {
          <div class="ts-carte ts-etat-vide">
            <strong>{{ t('ecran.protocoles.aucun-protocole-ouvert') }}</strong>
            <span>{{ t('ecran.protocoles.choisissez-un-protocole-dans-la-liste') }}</span>
          </div>
        }
      </section>
    </div>
  `,
  styles: `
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
      max-width: 46rem;
      color: var(--ts-texte-attenue);
    }

    .colonnes {
      display: grid;
      grid-template-columns: minmax(min(16rem, 100%), 22rem) minmax(0, 1fr);
      align-items: start;
      gap: var(--ts-espace-5);
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .formulaire h2,
    .bloc h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .formulaire__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-4);
    }

    .formulaire__actions,
    .bloc__actions {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: var(--ts-espace-3);
    }

    .protocoles {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
    }

    .protocole {
      display: flex;
      flex-direction: column;
      gap: 2px;
      width: 100%;
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-3);
      text-align: left;
      background: transparent;
      border: 1px solid transparent;
      border-radius: var(--ts-rayon-m);
      cursor: pointer;
      color: inherit;
      font: inherit;
    }

    .protocole:hover {
      background: var(--ts-surface-attenuee);
    }

    .protocole--actif {
      background: var(--ts-accent-doux);
      border-color: var(--ts-accent);
    }

    .protocole__code,
    .protocole__resume {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .editeur {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      min-width: 0;
    }

    .bloc {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .bloc__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .bloc__precision {
      margin: var(--ts-espace-1) 0 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    h3 {
      margin: 0;
      font-size: var(--ts-taille-s);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--ts-texte-discret);
    }

    h4 {
      margin: 0;
      font-size: var(--ts-taille-s);
    }

    .ajout {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(9rem, 100%), 1fr));
      align-items: end;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
    }

    /* Le tableau défile dans son propre cadre : la page ne défile jamais latéralement.

       « contain: paint » est indispensable, et non décoratif : avec « overflow-x: auto » seul, le
       débordement du tableau remontait jusqu'à la racine du document, qui se mettait à défiler
       horizontalement — 458 px de dérive sur un téléphone, alors que le cadre, lui, était bien
       dimensionné. Déclarer que la peinture est confinée à la boîte supprime cette propagation
       sans rien retirer au défilement intérieur. */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      text-align: left;
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-discret);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      border-bottom: 1px solid var(--ts-bordure);
      white-space: nowrap;
    }

    td {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-bottom: 1px solid var(--ts-bordure);
      vertical-align: middle;
    }

    tbody tr:last-child td {
      border-bottom: none;
    }

    .numerique {
      text-align: right;
    }

    .reglage {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-attenue);
    }

    .vide,
    .garde-fou,
    .avertissement {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .avertissement {
      padding: var(--ts-espace-3);
      color: var(--ts-vigilance);
      background: var(--ts-vigilance-fond);
      border-radius: var(--ts-rayon-m);
    }

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .echantillon {
      margin: 0;
      padding-left: var(--ts-espace-5);
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .squelette-ligne {
      height: 4rem;
      margin-bottom: var(--ts-espace-2);
    }

    @media (max-width: 64rem) {
      .colonnes {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class Protocoles implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PROTOCOLES, ...LIBELLES_SERVICE_PROTOCOLES });
  protected readonly service = inject(ServiceProtocoles);

  protected readonly squelettes = [1, 2, 3, 4] as const;
  protected readonly tousLesParametres = PARAMETRES(this.t);
  protected readonly niveaux = NIVEAUX(this.t);
  protected readonly typesDeRegle = TYPES_DE_REGLE(this.t);

  /** Type sélectionné dans le formulaire : il commande l'affichage des champs qui le concernent. */
  protected readonly typeEnCours = signal<TypeRegle>('HORS_SEUIL');
  protected readonly questionnaireObserve = signal('');
  protected readonly questionObservee = signal('');
  protected readonly reponsesDeclenchantes = signal('');
  protected readonly fraicheurHeures = signal(24);
  protected readonly exigeMesureHorsSeuil = signal(true);

  private readonly creation = signal(false);
  private readonly parametresEnCours = signal<readonly ParametreSaisi[]>([]);
  private readonly reglesEnCours = signal<readonly RegleSaisie[]>([]);
  private readonly simule = signal(false);

  protected readonly creationOuverte = computed(() => this.creation());
  protected readonly parametres = this.parametresEnCours.asReadonly();
  protected readonly regles = this.reglesEnCours.asReadonly();
  protected readonly joursDeSimulation = signal(30).asReadonly();

  /**
   * La publication n'est ouverte qu'après une simulation portant sur l'état courant du brouillon.
   * Toute modification l'invalide : publier sur la foi d'un aperçu périmé ne vaut pas mieux que
   * publier sans aperçu du tout.
   */
  protected readonly simulationConcluante = computed(
    () => this.simule() && this.service.apercu() !== null,
  );

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  protected basculerLaCreation(): void {
    this.creation.update((ouverte) => !ouverte);
  }

  protected async creer(code: HTMLInputElement, libelle: HTMLInputElement): Promise<void> {
    if (code.value.trim().length === 0 || libelle.value.trim().length === 0) {
      code.focus();
      return;
    }
    const cree = await this.service.creer(code.value.trim().toUpperCase(), libelle.value.trim());
    if (cree) {
      code.value = '';
      libelle.value = '';
      this.creation.set(false);
      this.recopierLeBrouillon();
    }
  }

  protected async ouvrir(code: string): Promise<void> {
    await this.service.ouvrir(code);
    this.recopierLeBrouillon();
  }

  protected ajouterParametre(
    parametre: HTMLSelectElement,
    frequence: HTMLInputElement,
    tolerance: HTMLInputElement,
    bas: HTMLInputElement,
    haut: HTMLInputElement,
  ): void {
    const choisi = parametre.value as Parametre;
    if (this.parametresEnCours().some((ligne) => ligne.parametre === choisi)) {
      return;
    }

    this.parametresEnCours.update((lignes) => [
      ...lignes,
      {
        parametre: choisi,
        frequenceHeures: Number(frequence.value) || 24,
        toleranceHeures: Number(tolerance.value) || 4,
        seuilInferieur: bas.value === '' ? null : Number(bas.value),
        seuilSuperieur: haut.value === '' ? null : Number(haut.value),
      },
    ]);
    this.invaliderLApercu();
    bas.value = '';
    haut.value = '';
  }

  protected retirerParametre(rang: number): void {
    this.parametresEnCours.update((lignes) => lignes.filter((_, index) => index !== rang));
    this.invaliderLApercu();
  }

  protected ajouterRegle(
    code: HTMLInputElement,
    type: HTMLSelectElement,
    parametre: HTMLSelectElement,
    niveau: HTMLSelectElement,
    reglage: HTMLInputElement,
    fenetre: HTMLInputElement,
  ): void {
    if (code.value.trim().length === 0) {
      code.focus();
      return;
    }

    const typeChoisi = type.value as TypeRegle;
    const valeur = reglage.value === '' ? null : Number(reglage.value);

    this.reglesEnCours.update((lignes) => [
      ...lignes,
      {
        code: code.value.trim().toUpperCase(),
        type: typeChoisi,
        parametre: parametre.value as Parametre,
        niveau: niveau.value as NiveauAlerte,
        deltaDeclencheur: typeChoisi === 'VARIATION_SUR_FENETRE' ? valeur : null,
        fenetreJours: typeChoisi === 'VARIATION_SUR_FENETRE' ? Number(fenetre.value) || 3 : null,
        occurrencesConsecutives:
          typeChoisi === 'ABSENCE_DE_MESURE' ? Math.trunc(valeur ?? 2) : null,
        codeQuestionnaire: typeChoisi === 'SUR_REPONSE' ? this.questionnaireObserve() : null,
        codeQuestion:
          typeChoisi === 'SUR_REPONSE' ? this.questionObservee().trim().toUpperCase() : null,
        reponsesDeclenchantes:
          typeChoisi === 'SUR_REPONSE'
            ? this.reponsesDeclenchantes()
                .split(',')
                .map((valeur) => valeur.trim().toUpperCase())
                .filter((valeur) => valeur.length > 0)
            : null,
        fenetreHeures: typeChoisi === 'SUR_REPONSE' ? this.fraicheurHeures() : null,
        exigeMesureHorsSeuil: typeChoisi === 'SUR_REPONSE' ? this.exigeMesureHorsSeuil() : null,
      },
    ]);
    this.invaliderLApercu();
    code.value = '';
    reglage.value = '';
  }

  protected retirerRegle(rang: number): void {
    this.reglesEnCours.update((lignes) => lignes.filter((_, index) => index !== rang));
    this.invaliderLApercu();
  }

  protected async enregistrer(): Promise<void> {
    const brouillon = this.service.brouillon();
    if (!brouillon) {
      return;
    }
    await this.service.enregistrer(brouillon.code, {
      libelle: brouillon.libelle,
      parametres: this.parametresEnCours(),
      regles: this.reglesEnCours(),
      questionnaires: brouillon.questionnaires,
    });
    this.recopierLeBrouillon();
  }

  protected async simuler(): Promise<void> {
    const brouillon = this.service.brouillon();
    if (!brouillon) {
      return;
    }
    // On simule ce qui est enregistré côté serveur : simuler un brouillon local jamais transmis
    // donnerait un aperçu de règles que la publication ne reprendrait pas.
    await this.enregistrer();
    await this.service.simuler(brouillon.code, this.joursDeSimulation());
    this.simule.set(this.service.apercu() !== null);
  }

  protected async publier(): Promise<void> {
    const brouillon = this.service.brouillon();
    if (!brouillon) {
      return;
    }
    const publie = await this.service.publier(brouillon.code);
    if (publie) {
      this.simule.set(false);
      this.recopierLeBrouillon();
    }
  }

  protected libelleParametre(parametre: Parametre): string {
    return PARAMETRES(this.t).find((option) => option.code === parametre)?.libelle ?? parametre;
  }

  protected libelleNiveau(niveau: NiveauAlerte): string {
    return NIVEAUX(this.t).find((option) => option.code === niveau)?.libelle ?? niveau;
  }

  protected libelleType(type: TypeRegle): string {
    return TYPES_DE_REGLE(this.t).find((option) => option.code === type)?.libelle ?? type;
  }

  protected reglageDe(regle: RegleSaisie): string {
    switch (regle.type) {
      case 'VARIATION_SUR_FENETRE':
        return this.t('ecran.protocoles.ecart-sur-j', { deltaDeclencheur: regle.deltaDeclencheur ?? '—', fenetreJours: regle.fenetreJours ?? '—' });
      case 'ABSENCE_DE_MESURE':
        return this.t('ecran.protocoles.occurrence-s-manquee', { occurrencesConsecutives: regle.occurrencesConsecutives ?? '—' });
      case 'HORS_SEUIL':
        return this.t('ecran.protocoles.seuils-du-parametre');
      case 'SUR_REPONSE':
        return regle.exigeMesureHorsSeuil
          ? this.t('ecran.protocoles.hors-seuil-et-h', { codeQuestion: regle.codeQuestion, reponsesDeclenchantes: (regle.reponsesDeclenchantes ?? []).join(' ou '), fenetreHeures: regle.fenetreHeures })
          : this.t('ecran.protocoles.h', { codeQuestion: regle.codeQuestion, reponsesDeclenchantes: (regle.reponsesDeclenchantes ?? []).join(' ou '), fenetreHeures: regle.fenetreHeures });
    }
  }

  protected classeNiveau(niveau: NiveauAlerte): string {
    switch (niveau) {
      case 'CRITIQUE':
        return 'ts-badge--critique';
      case 'URGENTE':
        return 'ts-badge--urgente';
      case 'VIGILANCE':
        return 'ts-badge--vigilance';
      case 'INFORMATION':
        return 'ts-badge--information';
    }
  }

  /** Recopie le brouillon du serveur dans l'état local d'édition. */
  private recopierLeBrouillon(): void {
    const brouillon = this.service.brouillon();
    this.parametresEnCours.set(brouillon?.parametres ?? []);
    this.reglesEnCours.set(brouillon?.regles ?? []);
    this.simule.set(false);
  }

  private invaliderLApercu(): void {
    this.simule.set(false);
  }
}

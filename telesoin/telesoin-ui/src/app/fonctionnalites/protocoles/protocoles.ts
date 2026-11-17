import { DatePipe } from '@angular/common';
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
  imports: [TuileIndicateur, ChargeurProgressif, DatePipe],
  template: `
    <section class="entete">
      <div>
        <h1>Protocoles de télésuivi</h1>
        <p class="sous-titre">
          Paramètres surveillés, fréquences et règles d'alerte. Le brouillon se modifie librement ;
          la publication engage les prochains suivis.
        </p>
      </div>

      <button type="button" class="ts-bouton ts-bouton--principal" (click)="basculerLaCreation()">
        Nouveau protocole
      </button>
    </section>

    @if (creationOuverte()) {
      <section class="ts-carte formulaire" aria-label="Création d'un protocole">
        <h2>Nouveau protocole</h2>
        <div class="formulaire__champs">
          <label class="ts-champ">
            <span class="ts-champ__intitule">Code</span>
            <input
              #code
              type="text"
              class="ts-champ__controle"
              autocomplete="off"
              aria-describedby="aide-code"
            />
            <span id="aide-code" class="ts-champ__aide">
              Court et stable — il figurera dans les dossiers des usagers suivis.
            </span>
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">Intitulé</span>
            <input #libelle type="text" class="ts-champ__controle" autocomplete="off" />
          </label>
        </div>
        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="basculerLaCreation()">Annuler</button>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            (click)="creer(code, libelle)"
          >
            Créer le brouillon
          </button>
        </div>
      </section>
    }

    <div class="colonnes">
      <section class="liste" aria-label="Protocoles de l'établissement">
        @if (service.enChargement() && service.elements().length === 0) {
          @for (rang of squelettes; track rang) {
            <div class="ts-squelette squelette-ligne"></div>
          }
        } @else if (service.elements().length === 0) {
          <div class="ts-carte ts-etat-vide">
            <strong>Aucun protocole</strong>
            <span>Créez un premier brouillon pour commencer.</span>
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
                      {{ protocole.parametres.length }} paramètre(s) ·
                      {{ protocole.regles.length }} règle(s)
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

      <section class="editeur" aria-label="Édition du protocole">
        @if (service.brouillon(); as brouillon) {
          <div class="ts-carte bloc">
            <header class="bloc__entete">
              <div>
                <h2>{{ brouillon.libelle }}</h2>
                <p class="bloc__precision">
                  Brouillon
                  @if (brouillon.modifieA) {
                    · modifié le {{ brouillon.modifieA | date: 'medium' }}
                    @if (brouillon.modifiePar) {
                      par {{ brouillon.modifiePar }}
                    }
                  }
                </p>
              </div>
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="service.fermer()">
                Fermer
              </button>
            </header>

            <h3>Paramètres surveillés</h3>
            @if (parametres().length === 0) {
              <p class="vide">Aucun paramètre. Un protocole sans paramètre ne collecte rien.</p>
            } @else {
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">
                    Paramètres du protocole {{ brouillon.code }}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">Paramètre</th>
                      <th scope="col" class="numerique">Fréquence (h)</th>
                      <th scope="col" class="numerique">Tolérance (h)</th>
                      <th scope="col" class="numerique">Seuil bas</th>
                      <th scope="col" class="numerique">Seuil haut</th>
                      <th scope="col"><span class="ts-lecteur-ecran">Actions</span></th>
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
                            Retirer
                            <span class="ts-lecteur-ecran">
                              le paramètre {{ libelleParametre(ligne.parametre) }}
                            </span>
                          </button>
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }

            <div class="ajout" role="group" aria-label="Ajouter un paramètre">
              <label class="ts-champ">
                <span class="ts-champ__intitule">Paramètre</span>
                <select #pParametre class="ts-champ__controle">
                  @for (option of tousLesParametres; track option.code) {
                    <option [value]="option.code">{{ option.libelle }}</option>
                  }
                </select>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Fréquence (h)</span>
                <input #pFrequence type="number" min="1" value="24" class="ts-champ__controle" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Tolérance (h)</span>
                <input #pTolerance type="number" min="1" value="4" class="ts-champ__controle" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Seuil bas</span>
                <input #pBas type="number" step="0.1" class="ts-champ__controle" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Seuil haut</span>
                <input #pHaut type="number" step="0.1" class="ts-champ__controle" />
              </label>
              <button
                type="button"
                class="ts-bouton"
                (click)="ajouterParametre(pParametre, pFrequence, pTolerance, pBas, pHaut)"
              >
                Ajouter
              </button>
            </div>

            <h3>Règles d'alerte</h3>
            @if (regles().length === 0) {
              <p class="vide">
                Aucune règle. Le protocole collectera des mesures sans jamais rien signaler.
              </p>
            } @else {
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">
                    Règles d'alerte du protocole {{ brouillon.code }}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">Code</th>
                      <th scope="col">Type</th>
                      <th scope="col">Paramètre</th>
                      <th scope="col">Niveau</th>
                      <th scope="col">Réglage</th>
                      <th scope="col"><span class="ts-lecteur-ecran">Actions</span></th>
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
                            Retirer<span class="ts-lecteur-ecran"> la règle {{ regle.code }}</span>
                          </button>
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }

            <div class="ajout" role="group" aria-label="Ajouter une règle">
              <label class="ts-champ">
                <span class="ts-champ__intitule">Code</span>
                <input #rCode type="text" class="ts-champ__controle" autocomplete="off" />
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Type</span>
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
                <span class="ts-champ__intitule">Paramètre</span>
                <select #rParametre class="ts-champ__controle">
                  @for (option of tousLesParametres; track option.code) {
                    <option [value]="option.code">{{ option.libelle }}</option>
                  }
                </select>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Niveau</span>
                <select #rNiveau class="ts-champ__controle">
                  @for (option of niveaux; track option.code) {
                    <option [value]="option.code">{{ option.libelle }}</option>
                  }
                </select>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Écart / occurrences</span>
                <input
                  #rReglage
                  type="number"
                  step="0.1"
                  class="ts-champ__controle"
                  aria-describedby="aide-reglage"
                />
                <span id="aide-reglage" class="ts-champ__aide">
                  Écart déclencheur pour une variation, nombre d'occurrences pour une absence.
                </span>
              </label>
              <label class="ts-champ">
                <span class="ts-champ__intitule">Fenêtre (j)</span>
                <input #rFenetre type="number" min="1" value="3" class="ts-champ__controle" />
              </label>

              <!-- Combinaison mesure ⊕ réponse (section 10.2). Ces champs n'apparaissent que pour
                   la règle qui les emploie : les montrer toujours ferait quatre champs vides sur
                   cinq règles, et c'est ainsi qu'un formulaire cesse d'être rempli avec soin. -->
              @if (typeEnCours() === 'SUR_REPONSE') {
                <label class="ts-champ">
                  <span class="ts-champ__intitule">Questionnaire</span>
                  <select
                    class="ts-champ__controle"
                    [value]="questionnaireObserve()"
                    (change)="questionnaireObserve.set($any($event.target).value)"
                  >
                    <option value="">— choisir —</option>
                    @for (code of service.brouillon()?.questionnaires ?? []; track code) {
                      <option [value]="code">{{ code }}</option>
                    }
                  </select>
                </label>
                <label class="ts-champ">
                  <span class="ts-champ__intitule">Code de la question</span>
                  <input
                    type="text"
                    class="ts-champ__controle"
                    autocomplete="off"
                    [value]="questionObservee()"
                    (input)="questionObservee.set($any($event.target).value)"
                  />
                </label>
                <label class="ts-champ">
                  <span class="ts-champ__intitule">Réponses déclenchantes</span>
                  <input
                    type="text"
                    class="ts-champ__controle"
                    aria-describedby="aide-reponses"
                    [value]="reponsesDeclenchantes()"
                    (input)="reponsesDeclenchantes.set($any($event.target).value)"
                  />
                  <span id="aide-reponses" class="ts-champ__aide">
                    Codes d'option séparés par des virgules, tels qu'ils figurent au questionnaire.
                  </span>
                </label>
                <label class="ts-champ">
                  <span class="ts-champ__intitule">Fraîcheur (h)</span>
                  <input
                    type="number"
                    min="1"
                    class="ts-champ__controle"
                    [value]="fraicheurHeures()"
                    (input)="fraicheurHeures.set(+$any($event.target).value || 24)"
                    aria-describedby="aide-fraicheur"
                  />
                  <span id="aide-fraicheur" class="ts-champ__aide">
                    Au-delà, la réponse est trop ancienne pour se rapporter à la mesure reçue.
                  </span>
                </label>
                <label class="ts-champ interrupteur">
                  <input
                    type="checkbox"
                    [checked]="exigeMesureHorsSeuil()"
                    (change)="exigeMesureHorsSeuil.set($any($event.target).checked)"
                  />
                  <span>Exiger aussi une mesure hors seuil</span>
                </label>
              }

              <button
                type="button"
                class="ts-bouton"
                (click)="ajouterRegle(rCode, rType, rParametre, rNiveau, rReglage, rFenetre)"
              >
                Ajouter
              </button>
            </div>

            <footer class="bloc__actions">
              <button type="button" class="ts-bouton" (click)="enregistrer()">
                Enregistrer le brouillon
              </button>
              <button type="button" class="ts-bouton" (click)="simuler()">
                Simuler sur {{ joursDeSimulation() }} jours
              </button>
              <button
                type="button"
                class="ts-bouton ts-bouton--principal"
                [disabled]="!simulationConcluante()"
                (click)="publier()"
              >
                Publier
              </button>
            </footer>

            @if (!simulationConcluante()) {
              <p class="garde-fou" role="note">
                La publication reste fermée tant que le brouillon n'a pas été simulé : c'est le seul
                moment où l'on découvre qu'une règle produirait des dizaines d'alertes par jour.
              </p>
            }
          </div>

          @if (service.apercu(); as apercu) {
            <div class="ts-carte bloc" aria-live="polite">
              <h3>Aperçu de la simulation</h3>
              <p class="bloc__precision">
                Rejoué sur {{ apercu.joursSimules }} jours d'historique réel — aucune alerte n'a été
                produite.
              </p>

              <div class="indicateurs">
                <ts-tuile-indicateur
                  intitule="Déclenchements"
                  [valeur]="apercu.declenchements"
                  [saillante]="apercu.declenchements > apercu.usagersExamines * 3"
                />
                <ts-tuile-indicateur
                  intitule="Usagers concernés"
                  [valeur]="apercu.usagersConcernes"
                  [precision]="'sur ' + apercu.usagersExamines + ' examinés'"
                />
                <ts-tuile-indicateur intitule="Mesures examinées" [valeur]="apercu.mesuresExaminees" />
              </div>

              @if (apercu.avertissement) {
                <p class="avertissement" role="status">{{ apercu.avertissement }}</p>
              }

              @if (apercu.parRegle.length > 0) {
                <div class="tableau-defilant">
                  <table>
                    <caption class="ts-lecteur-ecran">
                      Déclenchements par règle
                    </caption>
                    <thead>
                      <tr>
                        <th scope="col">Règle</th>
                        <th scope="col" class="numerique">Déclenchements</th>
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
                <h4>Échantillon</h4>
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
              <h3>Versions publiées</h3>
              <p class="bloc__precision">
                Un suivi ouvert conserve la version sous laquelle il a commencé : publier ne
                rattrape jamais un usager en cours de route.
              </p>
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">
                    Versions publiées du protocole
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col" class="numerique">Version</th>
                      <th scope="col">Intitulé</th>
                      <th scope="col">Publiée le</th>
                      <th scope="col">Par</th>
                      <th scope="col" class="numerique">Paramètres</th>
                      <th scope="col" class="numerique">Règles</th>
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
            <strong>Aucun protocole ouvert</strong>
            <span>Choisissez un protocole dans la liste pour le modifier.</span>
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
  protected readonly service = inject(ServiceProtocoles);

  protected readonly squelettes = [1, 2, 3, 4] as const;
  protected readonly tousLesParametres = PARAMETRES;
  protected readonly niveaux = NIVEAUX;
  protected readonly typesDeRegle = TYPES_DE_REGLE;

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
    return PARAMETRES.find((option) => option.code === parametre)?.libelle ?? parametre;
  }

  protected libelleNiveau(niveau: NiveauAlerte): string {
    return NIVEAUX.find((option) => option.code === niveau)?.libelle ?? niveau;
  }

  protected libelleType(type: TypeRegle): string {
    return TYPES_DE_REGLE.find((option) => option.code === type)?.libelle ?? type;
  }

  protected reglageDe(regle: RegleSaisie): string {
    switch (regle.type) {
      case 'VARIATION_SUR_FENETRE':
        return `écart ${regle.deltaDeclencheur ?? '—'} sur ${regle.fenetreJours ?? '—'} j`;
      case 'ABSENCE_DE_MESURE':
        return `${regle.occurrencesConsecutives ?? '—'} occurrence(s) manquée(s)`;
      case 'HORS_SEUIL':
        return 'seuils du paramètre';
      case 'SUR_REPONSE':
        return regle.exigeMesureHorsSeuil
          ? `hors seuil ET « ${regle.codeQuestion} » = ${(regle.reponsesDeclenchantes ?? []).join(' ou ')} (${regle.fenetreHeures} h)`
          : `« ${regle.codeQuestion} » = ${(regle.reponsesDeclenchantes ?? []).join(' ou ')} (${regle.fenetreHeures} h)`;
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

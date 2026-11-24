import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import {
  CalendrierDeConservation,
  CategorieDeConservation,
  ActionALEcheance,
  ResumeDEpuration,
  ServiceConservation,
  VueArchive,
  VueEpuration,
  VueGel,
  bilanEnClair,
  effetDeLaRegle,
  tailleEnClair,
} from './service-conservation';

type ModeDeDuree = 'A_FIXER' | 'MOIS' | 'PERMANENTE';

/** Forme d'un identifiant d'usager : l'écran le dit avant que le serveur ne le refuse. */
const IDENTIFIANT = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Conservation, gel et épuration (critère 16.19 du Devis, ADR-0036).
 *
 * <p>Trois temps : le calendrier dit, par catégorie, combien de temps on conserve et à partir de
 * quoi; un gel suspend toute épuration de ce qu'il vise; une épuration repère ce qui est échu, est
 * proposée, puis approuvée — par une autre personne que celle qui l'a proposée — avant toute
 * destruction, et laisse un rapport d'exécution. Sans règle fixée, rien n'est détruit.
 *
 * <p>Une version du dossier de l'usager peut dire « archiver » à l'échéance (ADR-0092) : le dossier approuvé est
 * scellé dans un paquet d'archive et passe en lecture seule; la section « Dossiers archivés » le liste et en
 * relit le paquet.
 */
@Component({
  selector: 'ts-conservation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule],
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .liste,
    .historique {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      align-items: flex-start;
      justify-content: space-between;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne--attenuee {
      background: var(--ts-surface-attenuee);
    }

    .ligne__principal {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .ligne__titre {
      margin: 0 0 var(--ts-espace-1);
      font-size: var(--ts-taille-m);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .ligne__meta,
    .vide,
    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .effaces {
      margin: 0;
      padding-left: var(--ts-espace-5);
    }

    .effet {
      margin: var(--ts-espace-1) 0 0;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      flex: 1 1 100%;
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    .cases {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      padding: 0;
      border: 0;
      min-width: 0;
    }

    .cases legend {
      padding: 0;
      margin-bottom: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .case {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
      min-height: 44px;
      font-size: var(--ts-taille-s);
    }

    /* La pastille garde 24 px; la boîte occupe toute la hauteur de la cible (44 px). */
    .case input {
      width: 24px;
      height: 44px;
      margin: 0;
      flex: 0 0 auto;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .traces {
      flex: 1 1 100%;
      min-width: 0;
    }

    .traces > summary {
      display: flex;
      align-items: center;
      min-height: 44px;
      cursor: pointer;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .historique > li {
      padding: var(--ts-espace-2) 0;
      border-top: 1px solid var(--ts-bordure);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .entete-actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-bottom: var(--ts-espace-4);
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Conservation et épuration</h1>
        <p class="ts-entete-page__precision">
          Le calendrier de conservation approuvé par votre organisme, les gels qui suspendent toute
          épuration, et les épurations proposées puis approuvées avant toute destruction.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-calendrier">
      <div class="ts-carte__entete">
        <h2 id="titre-calendrier">Calendrier de conservation</h2>
      </div>
      <div class="ts-carte__corps">
        @if (calendrier(); as cal) {
          <p class="aide">
            Dates lues au fuseau de l’établissement ({{ cal.fuseau }}), aujourd’hui {{ cal.aujourdhui }}.
            Une catégorie dont la durée est à fixer n’est jamais épurée.
          </p>
          <ul class="liste">
            @for (categorie of cal.categories; track categorie.identifiant) {
              <li class="ligne" [class.ligne--attenuee]="!categorie.active">
                <div class="ligne__principal">
                  <h3 class="ligne__titre">
                    {{ categorie.libelle }}
                    @if (!categorie.active) {
                      <span class="ts-etiquette">Retirée de la liste</span>
                    }
                  </h3>
                  <p class="ligne__meta">
                    {{ categorie.objetEnClair }}
                    @if (categorie.categorieDePiece) {
                      — catégorie de pièce jointe « {{ categorie.categorieDePiece }} »
                    }
                  </p>
                  @if (categorie.enVigueur; as regle) {
                    <p class="ligne__meta">
                      Version {{ regle.version }} en vigueur depuis le {{ regle.enVigueurLe }} :
                      {{ regle.dureeEnClair }} · {{ regle.pointDeDepartEnClair }} · {{ regle.referenceDApprobation }}
                      @if (regle.aLEcheance === 'ARCHIVER') {
                        · {{ regle.aLEcheanceEnClair }}
                      }
                    </p>
                  }
                  <p class="effet">{{ effet(categorie) }}</p>
                </div>
                @if (peutAdministrer()) {
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="edition() === categorie.identifiant"
                    [attr.aria-label]="'Consigner une nouvelle version pour ' + categorie.libelle"
                    (click)="ouvrirLaRegle(categorie)"
                  >
                    Nouvelle version
                  </button>
                }
                @if (edition() === categorie.identifiant) {
                  <form class="formulaire" novalidate (ngSubmit)="consignerLaRegle(categorie)">
                    <fieldset class="cases">
                      <legend>Durée de conservation</legend>
                      <label class="case">
                        <input type="radio" name="mode" value="A_FIXER" [(ngModel)]="regle.mode" />
                        À fixer (rien n’est détruit)
                      </label>
                      <label class="case">
                        <input type="radio" name="mode" value="MOIS" [(ngModel)]="regle.mode" />
                        Durée en mois
                      </label>
                      <label class="case">
                        <input type="radio" name="mode" value="PERMANENTE" [(ngModel)]="regle.mode" />
                        Conservation permanente
                      </label>
                    </fieldset>
                    @if (regle.mode === 'MOIS') {
                      <div class="champ">
                        <label for="regle-mois">Nombre de mois (1 à 1200)</label>
                        <input
                          id="regle-mois"
                          class="ts-champ__controle"
                          type="number"
                          name="mois"
                          min="1"
                          max="1200"
                          [(ngModel)]="regle.mois"
                        />
                      </div>
                    }
                    <div class="champ">
                      <label for="regle-depart">Point de départ</label>
                      <select id="regle-depart" class="ts-champ__controle" name="depart" [(ngModel)]="regle.pointDeDepart">
                        <option value="">—</option>
                        @for (point of pointsAdmis(categorie); track point.code) {
                          <option [value]="point.code">{{ point.libelle }}</option>
                        }
                      </select>
                    </div>
                    @if (categorie.objet === 'DOSSIER_DE_L_USAGER') {
                      <div class="champ">
                        <label for="regle-echeance">À l’échéance</label>
                        <select
                          id="regle-echeance"
                          class="ts-champ__controle"
                          name="echeance"
                          aria-describedby="regle-echeance-aide"
                          [(ngModel)]="regle.aLEcheance"
                        >
                          @for (action of actions(); track action.code) {
                            <option [value]="action.code">{{ action.libelle }}</option>
                          }
                        </select>
                        <p class="aide" id="regle-echeance-aide">
                          Archiver scelle le dossier dans un paquet d’archive et le met en lecture seule; il n’est
                          pas détruit.
                        </p>
                      </div>
                    }
                    <div class="champ">
                      <label for="regle-vigueur">En vigueur le</label>
                      <input id="regle-vigueur" class="ts-champ__controle" type="date" name="vigueur" [(ngModel)]="regle.enVigueurLe" />
                    </div>
                    <div class="champ">
                      <label for="regle-reference">Référence de l’approbation du calendrier</label>
                      <input
                        id="regle-reference"
                        class="ts-champ__controle"
                        name="reference"
                        maxlength="300"
                        aria-describedby="regle-reference-aide"
                        [(ngModel)]="regle.reference"
                      />
                      <p class="aide" id="regle-reference-aide">
                        Numéro de la règle au calendrier approuvé et date de son approbation.
                      </p>
                    </div>
                    @if (erreurRegle()) {
                      <p class="erreur" role="alert">{{ erreurRegle() }}</p>
                    }
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">Consigner la version</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">Annuler</button>
                    </div>
                  </form>
                }
                @if (categorie.versions.length > 0) {
                  <details class="traces">
                    <summary>Versions de {{ categorie.libelle }} ({{ categorie.versions.length }})</summary>
                    <ol class="historique">
                      @for (version of categorie.versions; track version.identifiant) {
                        <li>
                          <strong>Version {{ version.version }}</strong>, en vigueur le {{ version.enVigueurLe }} :
                          {{ version.dureeEnClair }} · {{ version.pointDeDepartEnClair }} ·
                          {{ version.referenceDApprobation }}
                          @if (version.aLEcheance === 'ARCHIVER') {
                            · {{ version.aLEcheanceEnClair }}
                          }
                          — consignée par {{ version.consigneePar }}
                          le {{ version.consigneeA | date: 'medium' }}
                        </li>
                      }
                    </ol>
                  </details>
                }
              </li>
            } @empty {
              <li class="vide">Aucune catégorie de conservation : complétez la liste à l’écran Référentiels.</li>
            }
          </ul>
        } @else {
          <p class="vide">Le calendrier n’a pas pu être lu.</p>
        }
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-gels">
      <div class="ts-carte__entete">
        <h2 id="titre-gels">Gels</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">
          Un gel suspend toute épuration de l’usager ou de la catégorie visée, jusqu’à sa levée. Tant
          qu’un gel est actif, le journal d’utilisation n’est pas épuré non plus.
        </p>
        @if (peutGerer()) {
          <div class="entete-actions">
            <button type="button" class="ts-bouton" [attr.aria-expanded]="gelOuvert()" (click)="ouvrirLeGel()">
              Poser un gel
            </button>
          </div>
          @if (gelOuvert()) {
            <form class="formulaire" novalidate (ngSubmit)="poserLeGel()">
              <fieldset class="cases">
                <legend>Ce que le gel vise</legend>
                <label class="case">
                  <input type="radio" name="portee" value="USAGER" [(ngModel)]="gel.portee" />
                  Un usager
                </label>
                <label class="case">
                  <input type="radio" name="portee" value="CATEGORIE" [(ngModel)]="gel.portee" />
                  Une catégorie
                </label>
              </fieldset>
              @if (gel.portee === 'USAGER') {
                <div class="champ">
                  <label for="gel-usager">Identifiant de l’usager</label>
                  <input
                    id="gel-usager"
                    class="ts-champ__controle"
                    name="usager"
                    aria-describedby="gel-usager-aide"
                    [(ngModel)]="gel.usager"
                  />
                  <p class="aide" id="gel-usager-aide">L’identifiant affiché à la fiche de l’usager (36 caractères).</p>
                </div>
              } @else {
                <div class="champ">
                  <label for="gel-categorie">Catégorie</label>
                  <select id="gel-categorie" class="ts-champ__controle" name="categorie" [(ngModel)]="gel.categorie">
                    <option value="">—</option>
                    @for (categorie of categories(); track categorie.identifiant) {
                      <option [value]="categorie.identifiant">{{ categorie.libelle }}</option>
                    }
                  </select>
                </div>
              }
              <div class="champ">
                <label for="gel-motif">Motif du gel</label>
                <textarea id="gel-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="1000" [(ngModel)]="gel.motif"></textarea>
              </div>
              <div class="champ">
                <label for="gel-autorite">Autorité qui l’ordonne</label>
                <input id="gel-autorite" class="ts-champ__controle" name="autorite" maxlength="300" [(ngModel)]="gel.autorite" />
              </div>
              @if (erreurGel()) {
                <p class="erreur" role="alert">{{ erreurGel() }}</p>
              }
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">Poser le gel</button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="gelOuvert.set(false)">Annuler</button>
              </div>
            </form>
          }
        }
        <ul class="liste">
          @for (unGel of gels(); track unGel.identifiant) {
            <li class="ligne" [class.ligne--attenuee]="!unGel.actif">
              <div class="ligne__principal">
                <h3 class="ligne__titre">
                  {{ cibleDuGel(unGel) }} — {{ unGel.actif ? 'Actif' : 'Levé' }}
                </h3>
                <p class="ligne__meta">
                  Posé par {{ unGel.posePar }} le {{ unGel.poseA | date: 'medium' }} · autorité : {{ unGel.autorite }}
                </p>
                <p class="ligne__meta">Motif : {{ unGel.motif }}</p>
                @if (unGel.levee; as levee) {
                  <p class="ligne__meta">
                    Levé par {{ levee.par }} le {{ levee.a | date: 'medium' }} · autorité : {{ levee.autorite }} ·
                    motif : {{ levee.motif }}
                  </p>
                }
              </div>
              @if (unGel.actif && peutGerer()) {
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-expanded]="leveeOuverte() === unGel.identifiant"
                  [attr.aria-label]="'Lever le gel visant ' + cibleDuGel(unGel)"
                  (click)="ouvrirLaLevee(unGel)"
                >
                  Lever
                </button>
              }
              @if (leveeOuverte() === unGel.identifiant) {
                <form class="formulaire" novalidate (ngSubmit)="leverLeGel(unGel)">
                  <div class="champ">
                    <label for="levee-motif">Motif de la levée</label>
                    <textarea id="levee-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="1000" [(ngModel)]="formulaireLevee.motif"></textarea>
                  </div>
                  <div class="champ">
                    <label for="levee-autorite">Autorité qui la décide</label>
                    <input id="levee-autorite" class="ts-champ__controle" name="autorite" maxlength="300" [(ngModel)]="formulaireLevee.autorite" />
                  </div>
                  @if (erreurLevee()) {
                    <p class="erreur" role="alert">{{ erreurLevee() }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">Lever le gel</button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="leveeOuverte.set(null)">Annuler</button>
                  </div>
                </form>
              }
            </li>
          } @empty {
            <li class="vide">Aucun gel n’a été posé.</li>
          }
        </ul>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-epurations">
      <div class="ts-carte__entete">
        <h2 id="titre-epurations">Épurations</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">
          L’ordonnanceur repère chaque jour ce qui est échu et n’est pas gelé, et le propose. Rien n’est
          détruit avant qu’une autre personne que celle qui a proposé ne l’approuve.
        </p>
        @if (peutProposer()) {
          <div class="entete-actions">
            <button type="button" class="ts-bouton" (click)="proposer()">Proposer une épuration</button>
          </div>
        }
        <ul class="liste">
          @for (resume of epurations(); track resume.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <h3 class="ligne__titre">
                  Proposée le {{ resume.proposeeA | date: 'medium' }} — {{ resume.situationEnClair }}
                </h3>
                <p class="ligne__meta">
                  Par {{ resume.proposeePar }} · {{ resume.elements }} élément(s)
                  @if (resume.decideePar) {
                    · décidée par {{ resume.decideePar }} le {{ resume.decideeA | date: 'medium' }}
                  }
                </p>
                @if (resume.situation === 'APPROUVEE') {
                  <p class="ligne__meta">{{ bilan(resume) }}</p>
                }
              </div>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-pressed]="detail()?.identifiant === resume.identifiant"
                [attr.aria-label]="'Voir le détail de l’épuration proposée par ' + resume.proposeePar"
                (click)="voir(resume)"
              >
                Voir le détail
              </button>
            </li>
          } @empty {
            <li class="vide">Aucune épuration n’a été proposée.</li>
          }
        </ul>
      </div>
    </section>

    @if (detail(); as epuration) {
      <section class="ts-carte" aria-labelledby="titre-detail">
        <div class="ts-carte__entete">
          <h2 id="titre-detail" tabindex="-1">Épuration proposée par {{ epuration.proposeePar }} — {{ epuration.situationEnClair }}</h2>
        </div>
        <div class="ts-carte__corps">
          <h3 class="ligne__titre">Ce qui est échu</h3>
          <ul class="liste">
            @for (element of epuration.elements; track element.rang) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ element.rang }}. {{ element.objetEnClair }}
                    @if (element.usager) {
                      — usager {{ element.usager }}
                    }
                  </p>
                  @if (element.aLEcheance === 'ARCHIVER') {
                    <p class="ligne__meta">
                      Échu depuis le {{ element.echeance }} · à archiver : le dossier sera scellé dans un paquet
                      d’archive et mis en lecture seule, sans être détruit
                    </p>
                  } @else if (element.objet === 'PIECES_JOINTES') {
                    <p class="ligne__meta">
                      Pièces déposées avant le {{ element.echeance }} · {{ element.volume }} pièce(s) · seules ces
                      pièces seront effacées, le reste du dossier demeure
                    </p>
                  } @else {
                    <p class="ligne__meta">Échu depuis le {{ element.echeance }} · volume : {{ element.volume }}</p>
                  }
                  <p class="ligne__meta">{{ element.fondement }}</p>
                </div>
              </li>
            }
          </ul>

          @if (epuration.situation === 'EN_ATTENTE' && peutApprouver()) {
            <div class="ts-avis ts-avis--avertissement" role="note">
              L’approbation détruit aussitôt, de façon définitive, les données des éléments ci-dessus — sauf les
              dossiers à archiver, scellés puis mis en lecture seule. Chaque élément est revérifié au moment
              d’agir : un élément gelé ou qui n’est plus échu est épargné.
            </div>
            <form class="formulaire" novalidate (ngSubmit)="approuver(epuration)">
              <label class="case">
                <input type="checkbox" name="compris" [(ngModel)]="decision.compris" />
                Je comprends que cette destruction est irréversible.
              </label>
              <div class="champ">
                <label for="decision-motif">Motif de la décision (obligatoire pour refuser)</label>
                <textarea id="decision-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="1000" [(ngModel)]="decision.motif"></textarea>
              </div>
              @if (erreurDecision()) {
                <p class="erreur" role="alert">{{ erreurDecision() }}</p>
              }
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--danger">Approuver et détruire</button>
                <button type="button" class="ts-bouton" (click)="refuser(epuration)">Refuser l’épuration</button>
              </div>
            </form>
          }

          @if (epuration.decision; as decidee) {
            <p class="ligne__meta">
              {{ decidee.approuvee ? 'Approuvée' : 'Refusée' }} par {{ decidee.par }} le {{ decidee.a | date: 'medium' }}
              @if (decidee.motif) {
                · motif : {{ decidee.motif }}
              }
            </p>
          }

          @if (epuration.rapport; as rapport) {
            <h3 class="ligne__titre">Rapport d’exécution</h3>
            <p class="ligne__meta">
              Exécutée par {{ rapport.executeePar }}, du {{ rapport.debut | date: 'medium' }} au
              {{ rapport.fin | date: 'medium' }} : {{ bilan(rapport) }}.
            </p>
            <ul class="liste">
              @for (resultat of rapport.resultats; track resultat.rang) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ resultat.rang }}. {{ resultat.issueEnClair }}</p>
                    <p class="ligne__meta">{{ resultat.detail }}</p>
                    @if (resultat.instruction) {
                      <p class="ligne__meta">Instruction de destruction : {{ resultat.instruction }}</p>
                    }
                    @if ((resultat.volume ?? null) !== null) {
                      <p class="ligne__meta">Volume : {{ resultat.volume }}</p>
                    }
                    @if (resultat.paquet; as paquet) {
                      <p class="ligne__meta">
                        Paquet d’archive « {{ paquet.nomDuFichier }} » · {{ taille(paquet.taille) }} ·
                        {{ paquet.chiffre ? 'chiffré pour la clé du destinataire' : 'non chiffré' }}
                      </p>
                      <p class="ligne__meta">Empreinte SHA-256 : {{ paquet.empreinte }}</p>
                    }
                    @if (resultat.effaces?.length) {
                      <p class="ligne__meta" [id]="'effaces-' + resultat.rang">Éléments effacés ({{ resultat.effaces?.length }}) :</p>
                      <ul class="effaces" [attr.aria-labelledby]="'effaces-' + resultat.rang">
                        @for (efface of resultat.effaces; track efface) {
                          <li class="ligne__meta">Pièce jointe {{ efface }}</li>
                        }
                      </ul>
                    }
                  </div>
                </li>
              }
            </ul>
          }
        </div>
      </section>
    }

    @if (peutConsulterLesArchives()) {
      <section class="ts-carte" aria-labelledby="titre-archives">
        <div class="ts-carte__entete">
          <h2 id="titre-archives">Dossiers archivés</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="aide">
            Conservation semi-active : un dossier archivé est en lecture seule et retiré des listes courantes
            (filtre « Dossiers archivés seulement » au registre). Son paquet scellé se télécharge ici; chaque
            relecture est journalisée. Le versement à BAnQ se fait hors de la plateforme.
          </p>
          <ul class="liste">
            @for (archive of archives(); track archive.usager) {
              <li class="ligne">
                <div class="ligne__principal">
                  <h3 class="ligne__titre">{{ archive.nomAffichage ?? 'Usager ' + archive.usager }}</h3>
                  <p class="ligne__meta">
                    Archivé le {{ archive.archiveLe | date: 'medium' }} par {{ archive.archivePar }} ·
                    {{ archive.formatEnClair }} · {{ taille(archive.taille) }} ·
                    {{ archive.chiffrePour ? 'chiffré pour la clé ' + archive.chiffrePour : 'non chiffré' }}
                  </p>
                  <p class="ligne__meta">Usager {{ archive.usager }} · empreinte SHA-256 : {{ archive.empreinte }}</p>
                </div>
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-label]="'Télécharger le paquet d’archive de ' + (archive.nomAffichage ?? archive.usager)"
                  (click)="telecharger(archive)"
                >
                  Télécharger le paquet
                </button>
              </li>
            } @empty {
              <li class="vide">Aucun dossier n’est archivé.</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class Conservation {
  private readonly service = inject(ServiceConservation);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly calendrier = signal<CalendrierDeConservation | null>(null);
  protected readonly gels = signal<readonly VueGel[]>([]);
  protected readonly epurations = signal<readonly ResumeDEpuration[]>([]);
  protected readonly detail = signal<VueEpuration | null>(null);
  protected readonly archives = signal<readonly VueArchive[]>([]);
  protected readonly edition = signal<string | null>(null);
  protected readonly gelOuvert = signal(false);
  protected readonly leveeOuverte = signal<string | null>(null);
  protected readonly erreurRegle = signal<string | null>(null);
  protected readonly erreurGel = signal<string | null>(null);
  protected readonly erreurLevee = signal<string | null>(null);
  protected readonly erreurDecision = signal<string | null>(null);
  protected readonly annonce = signal('');

  protected readonly categories = computed(() => this.calendrier()?.categories ?? []);
  protected readonly actions = computed(() => this.calendrier()?.actionsALEcheance ?? []);
  protected readonly peutConsulterLesArchives = computed(() =>
    this.contexte.possedeLaPermission('conservation.archives.consulter', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutAdministrer = computed(() =>
    this.contexte.possedeLaPermission('conservation.calendrier.administrer', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutGerer = computed(() =>
    this.contexte.possedeLaPermission('conservation.gels.gerer', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutProposer = computed(() =>
    this.contexte.possedeLaPermission('conservation.epurations.proposer', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutApprouver = computed(() =>
    this.contexte.possedeLaPermission('conservation.epurations.approuver', 'ROLE_TS_ADMINISTRATION'),
  );

  protected regle: {
    mode: ModeDeDuree;
    mois: number | null;
    pointDeDepart: string;
    enVigueurLe: string;
    reference: string;
    aLEcheance: ActionALEcheance;
  } = { mode: 'A_FIXER', mois: null, pointDeDepart: '', enVigueurLe: '', reference: '', aLEcheance: 'DETRUIRE' };
  protected gel: { portee: 'USAGER' | 'CATEGORIE'; usager: string; categorie: string; motif: string; autorite: string } =
    { portee: 'USAGER', usager: '', categorie: '', motif: '', autorite: '' };
  protected formulaireLevee = { motif: '', autorite: '' };
  protected decision = { compris: false, motif: '' };

  constructor() {
    void this.toutCharger();
  }

  protected effet(categorie: CategorieDeConservation): string {
    return effetDeLaRegle(categorie);
  }

  protected bilan(resume: { detruits: number; archives?: number; epargnes: number; echecs: number }): string {
    return bilanEnClair(resume);
  }

  protected taille(octets: number): string {
    return tailleEnClair(octets);
  }

  protected pointsAdmis(categorie: CategorieDeConservation) {
    const tous = this.calendrier()?.pointsDeDepart ?? [];
    return tous.filter((point) => categorie.pointsDeDepartAdmis.includes(point.code));
  }

  protected cibleDuGel(gel: VueGel): string {
    return gel.portee === 'USAGER' ? `Usager ${gel.usager}` : `Catégorie « ${gel.categorieLibelle ?? gel.categorie} »`;
  }

  protected ouvrirLaRegle(categorie: CategorieDeConservation): void {
    if (this.edition() === categorie.identifiant) {
      this.edition.set(null);
      return;
    }
    const enVigueur = categorie.enVigueur;
    this.regle = {
      mode: enVigueur?.permanente ? 'PERMANENTE' : enVigueur?.dureeMois ? 'MOIS' : 'A_FIXER',
      mois: enVigueur?.dureeMois ?? null,
      pointDeDepart: enVigueur?.pointDeDepart ?? categorie.pointsDeDepartAdmis[0] ?? '',
      enVigueurLe: this.calendrier()?.aujourdhui ?? '',
      reference: '',
      aLEcheance: enVigueur?.aLEcheance ?? 'DETRUIRE',
    };
    this.erreurRegle.set(null);
    this.edition.set(categorie.identifiant);
  }

  protected async consignerLaRegle(categorie: CategorieDeConservation): Promise<void> {
    const erreur = this.erreurDeLaRegle();
    this.erreurRegle.set(erreur);
    if (erreur) {
      return;
    }
    try {
      await this.service.consignerUneRegle({
        categorie: categorie.identifiant,
        dureeMois: this.regle.mode === 'MOIS' ? Number(this.regle.mois) : null,
        permanente: this.regle.mode === 'PERMANENTE',
        pointDeDepart: this.regle.pointDeDepart,
        enVigueurLe: this.regle.enVigueurLe,
        referenceDApprobation: this.regle.reference.trim(),
        aLEcheance: categorie.objet === 'DOSSIER_DE_L_USAGER' ? this.regle.aLEcheance : 'DETRUIRE',
      });
    } catch {
      // Le refus du serveur (journal sous 12 mois, date antérieure…) est présenté par l'intercepteur;
      // le formulaire reste ouvert pour corriger.
      return;
    }
    this.edition.set(null);
    this.signaler(`Nouvelle version consignée pour « ${categorie.libelle} ».`);
    await this.chargerLeCalendrier();
  }

  protected ouvrirLeGel(): void {
    this.gel = { portee: 'USAGER', usager: '', categorie: '', motif: '', autorite: '' };
    this.erreurGel.set(null);
    this.gelOuvert.set(!this.gelOuvert());
  }

  protected async poserLeGel(): Promise<void> {
    const erreur = this.erreurDuGel();
    this.erreurGel.set(erreur);
    if (erreur) {
      return;
    }
    const surUsager = this.gel.portee === 'USAGER';
    try {
      await this.service.poserUnGel({
        usager: surUsager ? this.gel.usager.trim() : null,
        categorie: surUsager ? null : this.gel.categorie,
        motif: this.gel.motif.trim(),
        autorite: this.gel.autorite.trim(),
      });
    } catch {
      return;
    }
    this.gelOuvert.set(false);
    this.signaler('Gel posé : toute épuration de ce qu’il vise est suspendue.');
    await this.chargerLesGels();
  }

  protected ouvrirLaLevee(gel: VueGel): void {
    this.formulaireLevee = { motif: '', autorite: '' };
    this.erreurLevee.set(null);
    this.leveeOuverte.set(this.leveeOuverte() === gel.identifiant ? null : gel.identifiant);
  }

  protected async leverLeGel(gel: VueGel): Promise<void> {
    const erreur = this.erreurMotifEtAutorite(this.formulaireLevee, 'de la levée', 'la levée');
    this.erreurLevee.set(erreur);
    if (erreur) {
      return;
    }
    try {
      await this.service.leverUnGel(gel.identifiant, {
        motif: this.formulaireLevee.motif.trim(),
        autorite: this.formulaireLevee.autorite.trim(),
      });
    } catch {
      return;
    }
    this.leveeOuverte.set(null);
    this.signaler('Gel levé.');
    await this.chargerLesGels();
  }

  protected async proposer(): Promise<void> {
    try {
      const proposee = await this.service.proposer();
      this.afficher(proposee);
    } catch {
      // « Rien n'est échu » ou « une proposition attend déjà » : l'intercepteur le dit.
      return;
    }
    this.signaler('Épuration proposée : elle attend l’approbation d’une autre personne.');
    await this.chargerLesEpurations();
  }

  protected async voir(resume: ResumeDEpuration): Promise<void> {
    try {
      this.afficher(await this.service.epuration(resume.identifiant));
    } catch {
      this.detail.set(null);
    }
  }

  protected async approuver(epuration: VueEpuration): Promise<void> {
    if (!this.decision.compris) {
      this.erreurDecision.set('Cochez « Je comprends que cette destruction est irréversible » pour approuver.');
      return;
    }
    const executee = await this.decider(
      () => this.service.approuver(epuration.identifiant, this.decision.motif.trim() || null),
      'Épuration approuvée et exécutée : le rapport d’exécution est affiché.',
    );
    if (executee) {
      await this.chargerLesArchives();
    }
  }

  protected async refuser(epuration: VueEpuration): Promise<void> {
    if (!this.decision.motif.trim()) {
      this.erreurDecision.set('Indiquez le motif du refus.');
      return;
    }
    await this.decider(() => this.service.refuser(epuration.identifiant, this.decision.motif.trim()),
      'Épuration refusée : rien n’a été détruit.');
  }

  /** Rend vrai si la décision a été prise : un refus du serveur garde la proposition affichée. */
  private async decider(geste: () => Promise<VueEpuration>, message: string): Promise<boolean> {
    this.erreurDecision.set(null);
    try {
      this.afficher(await geste());
    } catch {
      return false;
    }
    this.signaler(message);
    await this.chargerLesEpurations();
    return true;
  }

  /** Le paquet tel qu'il a été scellé, enregistré sous son nom (ADR-0092). */
  protected async telecharger(archive: VueArchive): Promise<void> {
    let paquet: Blob;
    try {
      paquet = await this.service.paquet(archive.usager);
    } catch {
      // Refus ou paquet altéré : l'intercepteur le dit.
      return;
    }
    const adresse = URL.createObjectURL(paquet);
    const lien = document.createElement('a');
    lien.href = adresse;
    lien.download = archive.nomDuFichier;
    lien.click();
    URL.revokeObjectURL(adresse);
    this.signaler(`Paquet d’archive « ${archive.nomDuFichier} » téléchargé.`);
  }

  private afficher(epuration: VueEpuration): void {
    this.decision = { compris: false, motif: '' };
    this.erreurDecision.set(null);
    this.detail.set(epuration);
  }

  private erreurDeLaRegle(): string | null {
    const mois = Number(this.regle.mois);
    if (this.regle.mode === 'MOIS' && (!Number.isInteger(mois) || mois < 1 || mois > 1200)) {
      return 'Indiquez une durée entière de 1 à 1200 mois.';
    }
    if (!this.regle.pointDeDepart) {
      return 'Choisissez le point de départ de la durée.';
    }
    if (!this.regle.enVigueurLe) {
      return 'Indiquez la date d’entrée en vigueur.';
    }
    if (!this.regle.reference.trim()) {
      return 'Indiquez la référence de l’approbation du calendrier.';
    }
    return null;
  }

  private erreurDuGel(): string | null {
    if (this.gel.portee === 'USAGER' && !IDENTIFIANT.test(this.gel.usager.trim())) {
      return 'Indiquez l’identifiant de l’usager, tel qu’il figure à sa fiche (36 caractères).';
    }
    if (this.gel.portee === 'CATEGORIE' && !this.gel.categorie) {
      return 'Choisissez la catégorie à geler.';
    }
    return this.erreurMotifEtAutorite(this.gel, 'du gel', 'le gel');
  }

  private erreurMotifEtAutorite(saisie: { motif: string; autorite: string }, de: string, quoi: string): string | null {
    if (!saisie.motif.trim()) {
      return `Indiquez le motif ${de}.`;
    }
    if (!saisie.autorite.trim()) {
      return `Indiquez l’autorité qui ordonne ${quoi}.`;
    }
    return null;
  }

  private signaler(message: string): void {
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private async toutCharger(): Promise<void> {
    await Promise.all([this.chargerLeCalendrier(), this.chargerLesGels(), this.chargerLesEpurations(),
      this.chargerLesArchives()]);
  }

  private async chargerLeCalendrier(): Promise<void> {
    try {
      this.calendrier.set(await this.service.calendrier());
    } catch {
      this.calendrier.set(null);
    }
  }

  private async chargerLesGels(): Promise<void> {
    try {
      this.gels.set(await this.service.gels());
    } catch {
      this.gels.set([]);
    }
  }

  private async chargerLesArchives(): Promise<void> {
    if (!this.peutConsulterLesArchives()) {
      return;
    }
    try {
      this.archives.set(await this.service.archives());
    } catch {
      this.archives.set([]);
    }
  }

  private async chargerLesEpurations(): Promise<void> {
    try {
      this.epurations.set(await this.service.epurations());
    } catch {
      this.epurations.set([]);
    }
  }
}

import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { MasqueNam, NamPipe, namEstValide, normaliserNam } from '../../partage/nam';
import { IndexPatient } from './index-patient';
import { RechercheDetaillee } from '../fiche-usager/recherche-detaillee';
import { ServiceRegistre, VueIdentite } from './service-registre';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_REGISTRE } from './libelles-registre';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

type Onglet = 'registre' | 'dossier-clinique' | 'index-patient' | 'fichier';

/**
 * Registre des usagers : les trois voies d'entrée d'une fiche, sur un seul écran.
 *
 * <p>L'API existait depuis le lot précédent, éprouvée de bout en bout ; aucun écran ne s'en
 * servait. Une fiche ne pouvait donc naître que par une requête HTTP écrite à la main — c'est-à-dire
 * pas du tout, et le registre restait vide sur un pilote qui commence par inscrire quatre cents
 * personnes.
 *
 * <p>Trois voies, un seul écran, parce qu'elles alimentent une seule liste : après un rapatriement
 * ou un import, c'est le même registre qui doit être à jour. Les répartir sur trois écrans aurait
 * obligé à naviguer pour vérifier que le geste a produit son effet.
 *
 * <p>Les onglets d'import ne s'affichent qu'à l'inscription. La recherche, elle, est ouverte à
 * l'intervenante et au pilotage : c'est leur moyen de retrouver une personne par son nom, et le
 * serveur l'autorise. Montrer un onglet dont chaque geste serait refusé apprend à ignorer les
 * refus.
 */
@Component({
  selector: 'ts-registre',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, FormsModule, RouterLink, ChargeurProgressif, TuileIndicateur, DateRegionale, NamPipe, MasqueNam, RechercheDetaillee, IndexPatient],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.registre.usagers') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.registre.rechercher-une-personne-suivie-en-inscrire') }}
        </p>
      </div>

      <div class="indicateurs">
        <ts-tuile-indicateur [intitule]="t('ecran.registre.fiches-au-registre')" [valeur]="service.total()" />
      </div>
    </header>

    @if (!peutImporter()) {
      <!-- Dit, plutôt que simplement absent : un pilote clinique voyait une liste nue, sans rien
           qui explique pourquoi l'inscription et les deux imports ne s'y trouvaient pas. Une
           fonction qu'on ne voit pas est indiscernable d'une fonction qui n'existe pas — et c'est
           la conclusion qu'on en tire. -->
      <p class="reserve" role="note">
        {{ t('ecran.registre.l-inscription-d-un-usager-a-la-main-depuis') }}
      </p>
    }

    @if (peutImporter()) {
      <div class="ts-onglets" role="tablist" [attr.aria-label]="t('ecran.registre.voies-d-entree-d-une-fiche')">
        @for (onglet of onglets; track onglet.cle) {
          <button
            type="button"
            role="tab"
            class="ts-onglet"
            [id]="'onglet-' + onglet.cle"
            [class.ts-onglet--actif]="actif() === onglet.cle"
            [attr.aria-selected]="actif() === onglet.cle"
            [attr.aria-controls]="'panneau-' + onglet.cle"
            [attr.tabindex]="actif() === onglet.cle ? 0 : -1"
            (keydown)="naviguerAuClavier($event)"
            (click)="ouvrir(onglet.cle)"
          >
            {{ onglet.libelle }}
          </button>
        }
      </div>
    }

    @switch (actif()) {
      @case ('registre') {
        <section
          class="ts-panneau"
          role="tabpanel"
          id="panneau-registre"
          aria-labelledby="onglet-registre"
          [attr.tabindex]="peutImporter() ? 0 : null"
        >
          <div class="ts-barre-outils">
            <label class="recherche">
              <span class="ts-lecteur-ecran">{{ t('ecran.registre.rechercher-par-nom-ou-numero-d-assurance') }}</span>
              <input
                type="search"
                class="ts-champ__controle"
                [attr.placeholder]="t('ecran.registre.nom-prenom-ou-numero-d-assurance-maladie')"
                [value]="service.terme()"
                (input)="rechercher($event)"
              />
            </label>

            @if (peutConsulterLesArchives()) {
              <label class="filtre-archives">
                <input
                  type="checkbox"
                  [checked]="service.archives()"
                  (change)="filtrerLesArchives($event)"
                />
                {{ t('ecran.registre.dossiers-archives-seulement') }}
              </label>
            }

            @if (peutImporter()) {
              <button
                type="button"
                class="ts-bouton ts-bouton--principal"
                [attr.aria-expanded]="creationOuverte()"
                (click)="basculerLaCreation()"
              >
                {{ t(creationOuverte() ? 'ecran.registre.fermer-le-formulaire' : 'ecran.registre.nouvelle-fiche') }}
              </button>
            }
          </div>

          <!-- Critère 3.3 : les critères distincts, repliés sous la recherche rapide qu'ils complètent. -->
          <ts-recherche-detaillee />

          @if (creationOuverte()) {
            <form class="formulaire" (ngSubmit)="creer()">
              <!-- Intitulé et aide sont séparés : « for » nomme le champ, « aria-describedby »
                   le décrit. Imbriqués dans une même étiquette, les deux textes se seraient
                   agglomérés en un seul nom — « Numéro d'assurance maladie Douze caractères… » —
                   annoncé tel quel par un lecteur d'écran à chaque prise de focus. -->
              <div class="formulaire__grille">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-nam">
                    {{ t('ecran.registre.numero-d-assurance-maladie') }}
                  </label>
                  <input
                    tsMasqueNam
                    id="saisie-nam"
                    class="ts-champ__controle"
                    name="nam"
                    autocomplete="off"
                    aria-describedby="aide-nam"
                    [attr.aria-invalid]="namFautif()"
                    [(ngModel)]="nam"
                  />
                  <!-- Validé ici comme au serveur : la clé de contrôle du NAM se vérifie sans
                       réseau, et laisser partir une saisie fautive ferait revenir un refus dont
                       l'utilisateur ne saurait pas quel caractère corriger. -->
                  <span id="aide-nam" class="ts-champ__aide" [class.ts-champ__aide--erreur]="namFautif()">
                    {{ t(namFautif() ? 'ecran.registre.ce-numero-ne-passe-pas-la-cle-de-controle' : 'ecran.registre.douze-caracteres-quatre-lettres-puis-huit') }}
                  </span>
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-nom">{{ t('ecran.registre.nom-de-famille') }}</label>
                  <input id="saisie-nom" class="ts-champ__controle" name="nom" autocomplete="off" [(ngModel)]="nom" />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-prenom">{{ t('ecran.registre.prenom') }}</label>
                  <input id="saisie-prenom" class="ts-champ__controle" name="prenom" autocomplete="off" [(ngModel)]="prenom" />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-naissance">{{ t('ecran.registre.date-de-naissance') }}</label>
                  <input id="saisie-naissance" type="date" class="ts-champ__controle" name="naissance" [(ngModel)]="dateDeNaissance" />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-telephone">{{ t('ecran.registre.telephone') }}</label>
                  <input id="saisie-telephone" class="ts-champ__controle" name="telephone" autocomplete="off" aria-describedby="aide-telephone" [(ngModel)]="telephone" />
                  <span id="aide-telephone" class="ts-champ__aide">{{ t('ecran.registre.facultatif') }}</span>
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-courriel">{{ t('ecran.registre.courriel') }}</label>
                  <input id="saisie-courriel" type="email" class="ts-champ__controle" name="courriel" autocomplete="off" aria-describedby="aide-courriel" [(ngModel)]="courriel" />
                  <span id="aide-courriel" class="ts-champ__aide">{{ t('ecran.registre.facultatif') }}</span>
                </div>
              </div>

              <div class="formulaire__actions">
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!saisieComplete()">
                  {{ t('ecran.registre.creer-la-fiche') }}
                </button>
                <button type="button" class="ts-bouton" (click)="basculerLaCreation()">{{ t('ecran.registre.annuler') }}</button>
              </div>
            </form>
          }

          @if (service.elements().length === 0 && !service.enChargement()) {
            <p class="ts-etat-vide">
              {{ service.terme() ? t('ecran.registre.aucune-fiche-ne-correspond-a-cette-recherche') : t(peutImporter() ? 'ecran.registre.le-registre-est-vide-inscrivez-une-personne' : 'ecran.registre.le-registre-est-vide-un-agent-d-inscription') }}
            </p>
          } @else {
            <div class="ts-tableau-cadre">
              <table class="ts-tableau">
                <caption class="ts-lecteur-ecran">{{ t('ecran.registre.fiches-du-registre-des-usagers') }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.registre.personne') }}</th>
                    <th scope="col">{{ t('ecran.registre.numero-d-assurance-maladie') }}</th>
                    <th scope="col">{{ t('ecran.registre.naissance') }}</th>
                    <th scope="col">{{ t('ecran.registre.coordonnees') }}</th>
                    <th scope="col">{{ t('ecran.registre.origine') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (fiche of service.elements(); track fiche.identifiant) {
                    <tr>
                      <th scope="row">
                        @if (peutLireLaFiche()) {
                          <a [routerLink]="['/usagers', fiche.identifiant, 'fiche']">{{ fiche.nomAffichage }}</a>
                        } @else {
                          {{ fiche.nomAffichage }}
                        }
                      </th>
                      <td class="chiffres">{{ fiche.nam | nam }}</td>
                      <td>{{ fiche.dateDeNaissance | date: 'longDate' }}</td>
                      <td>
                        {{ fiche.telephone || '—' }}
                        @if (fiche.courriel) {
                          <span class="secondaire">{{ fiche.courriel }}</span>
                        }
                      </td>
                      <td>
                        <span class="ts-badge ts-badge--neutre">{{ fiche.libelleSource }}</span>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>

            <ts-chargeur-progressif
              [charges]="service.elements().length"
              [total]="service.total()"
              libelle="fiches"
              [resteACharger]="service.resteACharger()"
              [enChargement]="service.enChargement()"
              (chargerLaSuite)="service.chargerLaSuite()"
            />
          }
        </section>
      }

      @case ('index-patient') {
        <section
          class="ts-panneau"
          role="tabpanel"
          id="panneau-index-patient"
          aria-labelledby="onglet-index-patient"
          tabindex="0"
        >
          <ts-index-patient (retenue)="service.rafraichir()" />
        </section>
      }

      @case ('dossier-clinique') {
        <section
          class="ts-panneau"
          role="tabpanel"
          id="panneau-dossier-clinique"
          aria-labelledby="onglet-dossier-clinique"
          tabindex="0"
        >
          <div class="ts-barre-outils">
            <label class="recherche">
              <span class="ts-lecteur-ecran">{{ t('ecran.registre.chercher-au-dossier-clinique') }}</span>
              <input
                type="search"
                class="ts-champ__controle"
                [attr.placeholder]="t('ecran.registre.nom-prenom-ou-numero-d-assurance-maladie')"
                [(ngModel)]="termeAnnuaire"
                (keydown.enter)="chercherAuDossierClinique()"
              />
            </label>
            <button
              type="button"
              class="ts-bouton ts-bouton--principal"
              [disabled]="service.enRechercheAnnuaire()"
              (click)="chercherAuDossierClinique()"
            >
              {{ t('ecran.registre.chercher') }}
            </button>
          </div>

          @if (service.annuaire(); as annuaire) {
            <!-- La source est nommée, et le dire n'est pas un détail : rapatrier une identité
                 fictive dans un suivi réel est une erreur difficile à défaire. -->
            <p class="source" role="status">{{ t('ecran.registre.source', { source: annuaire.source }) }}</p>

            @if (annuaire.identites.length === 0) {
              <p class="ts-etat-vide">{{ t('ecran.registre.aucune-identite-ne-correspond') }}</p>
            } @else {
              <ul class="identites">
                @for (identite of pagesDeLAnnuaire.elements(); track identite.nam) {
                  <li class="identite">
                    <div class="identite__qui">
                      <strong>{{ identite.nom }}, {{ identite.prenom }}</strong>
                      <span class="secondaire chiffres">{{ identite.nam | nam }}</span>
                      <!-- « Naissance », non « né » ou « née » : le genre ne se déduit pas d'une
                           identité, et le numéro d'assurance maladie ne renseigne que le sexe
                           inscrit à l'état civil. Se tromper sur la personne qu'on inscrit est le
                           genre d'erreur qu'on ne rattrape pas d'un mot. -->
                      <span class="secondaire">
                        {{ t('ecran.registre.naissance-2', { dateDeNaissance: (identite.dateDeNaissance | date: 'longDate') }) }}
                        @if (identite.telephone) {
                          · {{ identite.telephone }}
                        }
                      </span>
                    </div>

                    @if (identite.dejaInscrit) {
                      <span class="ts-badge ts-badge--succes">{{ t('ecran.registre.deja-au-registre') }}</span>
                    }
                    <button type="button" class="ts-bouton" (click)="examiner(identite)">
                      {{ t(identite.dejaInscrit ? 'ecran.registre.comparer' : 'ecran.registre.examiner') }}
                      <span class="ts-lecteur-ecran">{{ identite.nom }}, {{ identite.prenom }}</span>
                    </button>
                  </li>
                }
              </ul>
              <ts-pagination [pagination]="pagesDeLAnnuaire" [objet]="t('ecran.registre.chercher-au-dossier-clinique')" />
            }
          } @else if (!service.enRechercheAnnuaire()) {
            <p class="ts-etat-vide">
              {{ t('ecran.registre.cherchez-une-personne-au-dossier-clinique') }}
            </p>
          }

          @if (service.comparaison(); as rapprochement) {
            <div class="arbitrage" role="group" [attr.aria-label]="t('ecran.registre.rapprochement', { nam: rapprochement.nam })">
              <h2>{{ titreDuRapprochement(rapprochement.issue) }}</h2>

              @if (rapprochement.issue === 'NOUVEAU') {
                <p class="precision">
                  {{ t('ecran.registre.cette-personne-n-est-pas-encore-au-registre') }}
                </p>
              } @else if (rapprochement.issue === 'IDENTIQUE') {
                <p class="precision">
                  {{ t('ecran.registre.la-fiche-locale-et-le-dossier-clinique-disent') }}
                </p>
              } @else {
                <p class="precision">
                  {{ t('ecran.registre.votre-equipe-a-pu-corriger-une-coordonnee') }}
                </p>

                <div class="ts-tableau-cadre">
                  <table class="ts-tableau">
                    <caption class="ts-lecteur-ecran">{{ t('ecran.registre.ecarts-entre-le-dossier-clinique-et-la-fiche') }}</caption>
                    <thead>
                      <tr>
                        <th scope="col">{{ t('ecran.registre.champ') }}</th>
                        <th scope="col">{{ t('ecran.registre.dossier-clinique') }}</th>
                        <th scope="col">{{ t('ecran.registre.fiche-locale') }}</th>
                      </tr>
                    </thead>
                    <tbody>
                      @for (ecart of service.ecartsReels(); track ecart.champ) {
                        <tr>
                          <th scope="row">{{ ecart.libelle }}</th>
                          <td>{{ ecart.dossierClinique || '—' }}</td>
                          <td>{{ ecart.local || '—' }}</td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              }

              <div class="arbitrage__actions">
                <button
                  type="button"
                  class="ts-bouton ts-bouton--principal"
                  (click)="rapatrier(rapprochement.nam, rapprochement.issue === 'DIVERGENT')"
                >
                  {{ t(rapprochement.issue === 'DIVERGENT' ? 'ecran.registre.rapatrier-et-ecraser-les-ecarts' : 'ecran.registre.rapatrier-au-registre') }}
                </button>
                <button type="button" class="ts-bouton" (click)="service.oublierLaComparaison()">
                  {{ t('ecran.registre.renoncer') }}
                </button>
              </div>
            </div>
          }
        </section>
      }

      @case ('fichier') {
        <section
          class="ts-panneau"
          role="tabpanel"
          id="panneau-fichier"
          aria-labelledby="onglet-fichier"
          tabindex="0"
        >
          <p class="precision">
            {{ t('ecran.registre.un-fichier-separe-par-des-points-virgules') }}
          </p>

          @if (service.format(); as format) {
            <dl class="format">
              <dt>{{ t('ecran.registre.colonnes-reconnues') }}</dt>
              <dd>
                @for (colonne of format.attendues; track colonne) {
                  <code>{{ colonne }}</code>
                }
              </dd>
              <dt>{{ t('ecran.registre.premiere-ligne') }}</dt>
              <dd><code class="format__exemple">{{ format.exemple }}</code></dd>
            </dl>
          }

          <div class="depot">
            <label class="ts-champ__intitule" for="depot-fichier">{{ t('ecran.registre.fichier-d-usagers') }}</label>
            <input
              id="depot-fichier"
              type="file"
              class="ts-champ__controle depot__champ"
              accept=".csv,.txt,.tsv,text/csv,text/plain,text/tab-separated-values"
              aria-describedby="aide-depot"
              [disabled]="service.enImport()"
              (change)="importer($event)"
            />
            <span id="aide-depot" class="ts-champ__aide">
              {{ t('ecran.registre.une-ligne-par-personne-le-numero-d-assurance') }}
            </span>
          </div>

          @if (service.enImport()) {
            <p role="status" class="precision">{{ t('ecran.registre.lecture-du-fichier') }}</p>
          }

          @if (service.compteRendu(); as compte) {
            <div class="compte-rendu" role="status">
              <h2>{{ t('ecran.registre.compte-rendu-de-l-import') }}</h2>

              <div class="indicateurs">
                <ts-tuile-indicateur [intitule]="t('ecran.registre.lignes-lues')" [valeur]="compte.lues" />
                <ts-tuile-indicateur [intitule]="t('ecran.registre.fiches-creees')" [valeur]="compte.creees" />
                <ts-tuile-indicateur [intitule]="t('ecran.registre.deja-au-registre')" [valeur]="compte.deja" />
                <!-- Saillante seulement s'il y a des refus : une tuile toujours mise en avant
                     cesse d'être un signal. -->
                <ts-tuile-indicateur
                  [intitule]="t('ecran.registre.lignes-refusees')"
                  [valeur]="compte.refusees"
                  [saillante]="compte.refusees > 0"
                />
              </div>

              @if (compte.refus.length > 0) {
                <!-- Ligne par ligne, avec son motif : un import partiel se corrige dans le fichier
                     d'origine, et « 12 lignes refusées » ne dit pas lesquelles. -->
                <div class="ts-tableau-cadre">
                  <table class="ts-tableau">
                    <caption class="ts-lecteur-ecran">{{ t('ecran.registre.lignes-refusees-et-motif-du-refus') }}</caption>
                    <thead>
                      <tr>
                        <th scope="col">{{ t('ecran.registre.ligne') }}</th>
                        <th scope="col">{{ t('ecran.registre.motif-du-refus') }}</th>
                      </tr>
                    </thead>
                    <tbody>
                      @for (refus of pagesDesRefus.elements(); track refus.numeroLigne) {
                        <tr>
                          <th scope="row" class="chiffres">{{ refus.numeroLigne }}</th>
                          <td>{{ refus.motif }}</td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
                <ts-pagination [pagination]="pagesDesRefus" [objet]="t('ecran.registre.lignes-refusees')" />
              }

              <button type="button" class="ts-bouton" (click)="service.oublierLeCompteRendu()">
                {{ t('ecran.registre.fermer-le-compte-rendu') }}
              </button>
            </div>
          }
        </section>
      }
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .reserve {
      margin: 0;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
      max-width: 80ch;
    }

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .recherche {
      flex: 1 1 18rem;
      display: flex;
    }

    .recherche .ts-champ__controle {
      width: 100%;
    }

    /* La case garde 24 px; l'étiquette occupe toute la hauteur de la cible (44 px). */
    .filtre-archives {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .filtre-archives input {
      width: 24px;
      height: 24px;
      margin: 0;
      flex: 0 0 auto;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      padding: var(--ts-espace-4);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
    }

    .formulaire__grille {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(15rem, 100%), 1fr));
      gap: var(--ts-espace-4);
    }

    .formulaire__actions,
    .arbitrage__actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .secondaire {
      display: block;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-discret);
    }

    .chiffres {
      font-family: var(--ts-police-chiffres);
      font-variant-numeric: tabular-nums;
    }

    .source {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .identites {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .identite {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .identite__qui {
      flex: 1 1 16rem;
    }

    .arbitrage {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      background: var(--ts-accent-doux);
      border: 1px solid var(--ts-accent-contour);
      border-radius: var(--ts-rayon-m);
    }

    .arbitrage h2,
    .compte-rendu h2 {
      margin: 0;
      font-size: var(--ts-taille-l);
    }

    .precision {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      max-width: 70ch;
    }

    .format {
      display: grid;
      grid-template-columns: auto 1fr;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      margin: 0;
      font-size: var(--ts-taille-s);
    }

    .format dt {
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-attenue);
    }

    .format dd {
      margin: 0;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .format code {
      padding: 2px var(--ts-espace-2);
      font-family: var(--ts-police-chiffres);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-s);
    }

    .format__exemple {
      overflow-wrap: anywhere;
    }

    .depot {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-5);
      border: 2px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
    }

    .depot__champ {
      min-height: var(--ts-cible-min);
      padding-block: var(--ts-espace-2);
    }

    .compte-rendu {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: var(--ts-espace-4);
      padding: var(--ts-espace-4);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
    }
  `,
})
export class Registre implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_REGISTRE);
  protected readonly pagesDesRefus = new PaginationLocale(() => this.service.compteRendu()?.refus);
  protected readonly pagesDeLAnnuaire = new PaginationLocale(() => this.service.annuaire()?.identites);
  protected readonly service = inject(ServiceRegistre);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly onglets = ((t) => ([
    { cle: 'registre' as const, get libelle() { return t('ecran.registre.registre'); } },
    { cle: 'dossier-clinique' as const, get libelle() { return t('ecran.registre.dossier-clinique'); } },
    { cle: 'index-patient' as const, get libelle() { return t('ecran.registre.index-patient'); } },
    { cle: 'fichier' as const, get libelle() { return t('ecran.registre.fichier'); } },
  ]))(this.t);

  private readonly ongletActif = signal<Onglet>('registre');
  protected readonly actif = this.ongletActif.asReadonly();

  private readonly creation = signal(false);
  protected readonly creationOuverte = this.creation.asReadonly();

  /**
   * Qui peut alimenter le registre.
   *
   * <p>La liste reproduit celle du serveur : la recherche est ouverte à l'intervenante et au
   * pilotage, la création et les deux imports sont réservés à l'inscription. Présenter les onglets
   * d'import à qui ne peut pas s'en servir ferait découvrir le refus après la saisie.
   */
  protected readonly peutImporter = computed(() =>
    // Même permission que la création et les imports de GererLesUsagers (DYN-09).
    this.contexte.possedeLaPermission('usager.usagers.inscrire', 'ROLE_TS_INSCRIPTION'),
  );

  /**
   * ADR-0092 : la liste courante écarte les dossiers archivés (conservation semi-active); le filtre « archivés »
   * les montre seuls, sous la permission de consulter les archives.
   */
  protected readonly peutConsulterLesArchives = computed(() =>
    this.contexte.possedeLaPermission('conservation.archives.consulter', 'ROLE_TS_ADMINISTRATION'),
  );

  /** La fiche SAD de chaque personne (critère 3.2), sous sa propre permission (GererLaFicheUsager). */
  protected readonly peutLireLaFiche = computed(() =>
    this.contexte.possedeLaPermission(
      'usager.fiches.consulter',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_INSCRIPTION',
      'ROLE_TS_PILOTAGE',
    ),
  );

  protected nam = '';
  protected nom = '';
  protected prenom = '';
  protected dateDeNaissance = '';
  protected telephone = '';
  protected courriel = '';
  protected termeAnnuaire = '';

  /**
   * Une méthode, non un signal calculé : les champs du formulaire sont liés par `ngModel`, et un
   * calcul mémorisé sur des propriétés ordinaires ne se réévaluerait jamais — l'aide resterait
   * figée sur son premier état, ce qui est pire que de ne rien dire.
   */
  protected namFautif(): boolean {
    return normaliserNam(this.nam).length > 0 && !namEstValide(this.nam);
  }

  ngOnInit(): void {
    void this.service.rafraichir();
    if (this.peutImporter()) {
      void this.service.chargerLeFormat();
    }
  }

  protected ouvrir(onglet: Onglet): void {
    this.ongletActif.set(onglet);
  }

  /** Flèches et Origine/Fin : comportement attendu d'un jeu d'onglets, exigé au clavier. */
  protected naviguerAuClavier(evenement: KeyboardEvent): void {
    const cles = this.onglets.map((onglet) => onglet.cle);
    const position = cles.indexOf(this.ongletActif());
    const suivant =
      evenement.key === 'ArrowRight'
        ? (position + 1) % cles.length
        : evenement.key === 'ArrowLeft'
          ? (position - 1 + cles.length) % cles.length
          : evenement.key === 'Home'
            ? 0
            : evenement.key === 'End'
              ? cles.length - 1
              : -1;

    if (suivant < 0) {
      return;
    }
    evenement.preventDefault();
    const cible = cles[suivant];
    if (cible) {
      this.ongletActif.set(cible);
      (document.getElementById(`onglet-${cible}`) as HTMLButtonElement | null)?.focus();
    }
  }

  protected filtrerLesArchives(evenement: Event): void {
    this.service.filtrerLesArchives((evenement.target as HTMLInputElement).checked);
  }

  protected rechercher(evenement: Event): void {
    this.service.rechercher((evenement.target as HTMLInputElement).value);
  }

  protected basculerLaCreation(): void {
    this.creation.update((ouverte) => !ouverte);
  }

  protected saisieComplete(): boolean {
    return (
      namEstValide(this.nam) &&
      this.nom.trim().length > 0 &&
      this.prenom.trim().length > 0 &&
      this.dateDeNaissance.length > 0
    );
  }

  protected async creer(): Promise<void> {
    if (!this.saisieComplete()) {
      return;
    }
    const cree = await this.service.creer({
      nam: normaliserNam(this.nam),
      nom: this.nom.trim(),
      prenom: this.prenom.trim(),
      dateDeNaissance: this.dateDeNaissance,
      telephone: this.telephone.trim(),
      courriel: this.courriel.trim(),
    });

    if (cree) {
      this.nam = '';
      this.nom = '';
      this.prenom = '';
      this.dateDeNaissance = '';
      this.telephone = '';
      this.courriel = '';
      this.creation.set(false);
    }
  }

  protected async chercherAuDossierClinique(): Promise<void> {
    await this.service.chercherAuDossierClinique(this.termeAnnuaire.trim());
  }

  protected async examiner(identite: VueIdentite): Promise<void> {
    await this.service.comparer(identite);
  }

  protected async rapatrier(nam: string, ecraserLesEcarts: boolean): Promise<void> {
    await this.service.rapatrier(nam, ecraserLesEcarts);
  }

  protected titreDuRapprochement(issue: 'NOUVEAU' | 'IDENTIQUE' | 'DIVERGENT'): string {
    switch (issue) {
      case 'NOUVEAU':
        return this.t('ecran.registre.personne-encore-inconnue-du-registre');
      case 'IDENTIQUE':
        return this.t('ecran.registre.aucun-ecart-avec-le-dossier-clinique');
      case 'DIVERGENT':
        return this.t('ecran.registre.ecarts-a-arbitrer-avant-le-rapatriement');
    }
  }

  protected async importer(evenement: Event): Promise<void> {
    const champ = evenement.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    if (!fichier) {
      return;
    }
    await this.service.importer(fichier);
    // Le champ est vidé : sans cela, réimporter le même fichier après correction ne déclenche
    // aucun événement, et l'écran paraît ignorer le second essai.
    champ.value = '';
  }
}

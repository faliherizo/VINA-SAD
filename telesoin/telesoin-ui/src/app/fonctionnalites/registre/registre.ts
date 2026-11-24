import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { MasqueNam, NamPipe, namEstValide, normaliserNam } from '../../partage/nam';
import { RechercheDetaillee } from '../fiche-usager/recherche-detaillee';
import { ServiceRegistre, VueIdentite } from './service-registre';

type Onglet = 'registre' | 'dossier-clinique' | 'fichier';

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
  imports: [FormsModule, RouterLink, ChargeurProgressif, TuileIndicateur, DatePipe, NamPipe, MasqueNam, RechercheDetaillee],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Usagers</h1>
        <p class="ts-entete-page__precision">
          Rechercher une personne suivie, en inscrire une, ou en importer plusieurs — depuis le
          dossier clinique ou depuis un fichier.
        </p>
      </div>

      <div class="indicateurs">
        <ts-tuile-indicateur intitule="Fiches au registre" [valeur]="service.total()" />
      </div>
    </header>

    @if (!peutImporter()) {
      <!-- Dit, plutôt que simplement absent : un pilote clinique voyait une liste nue, sans rien
           qui explique pourquoi l'inscription et les deux imports ne s'y trouvaient pas. Une
           fonction qu'on ne voit pas est indiscernable d'une fonction qui n'existe pas — et c'est
           la conclusion qu'on en tire. -->
      <p class="reserve" role="note">
        L'inscription d'un usager — à la main, depuis le dossier clinique ou depuis un fichier —
        est réservée aux agents d'inscription. Vous pouvez consulter le registre et y rechercher
        une personne.
      </p>
    }

    @if (peutImporter()) {
      <div class="ts-onglets" role="tablist" aria-label="Voies d'entrée d'une fiche">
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
              <span class="ts-lecteur-ecran">Rechercher par nom ou numéro d'assurance maladie</span>
              <input
                type="search"
                class="ts-champ__controle"
                placeholder="Nom, prénom ou numéro d'assurance maladie"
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
                Dossiers archivés seulement
              </label>
            }

            @if (peutImporter()) {
              <button
                type="button"
                class="ts-bouton ts-bouton--principal"
                [attr.aria-expanded]="creationOuverte()"
                (click)="basculerLaCreation()"
              >
                {{ creationOuverte() ? 'Fermer le formulaire' : 'Nouvelle fiche' }}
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
                    Numéro d'assurance maladie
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
                    {{
                      namFautif()
                        ? 'Ce numéro ne passe pas la clé de contrôle. Vérifiez la saisie.'
                        : 'Douze caractères : quatre lettres puis huit chiffres.'
                    }}
                  </span>
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-nom">Nom de famille</label>
                  <input id="saisie-nom" class="ts-champ__controle" name="nom" autocomplete="off" [(ngModel)]="nom" />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-prenom">Prénom</label>
                  <input id="saisie-prenom" class="ts-champ__controle" name="prenom" autocomplete="off" [(ngModel)]="prenom" />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-naissance">Date de naissance</label>
                  <input id="saisie-naissance" type="date" class="ts-champ__controle" name="naissance" [(ngModel)]="dateDeNaissance" />
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-telephone">Téléphone</label>
                  <input id="saisie-telephone" class="ts-champ__controle" name="telephone" autocomplete="off" aria-describedby="aide-telephone" [(ngModel)]="telephone" />
                  <span id="aide-telephone" class="ts-champ__aide">Facultatif.</span>
                </div>

                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="saisie-courriel">Courriel</label>
                  <input id="saisie-courriel" type="email" class="ts-champ__controle" name="courriel" autocomplete="off" aria-describedby="aide-courriel" [(ngModel)]="courriel" />
                  <span id="aide-courriel" class="ts-champ__aide">Facultatif.</span>
                </div>
              </div>

              <div class="formulaire__actions">
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!saisieComplete()">
                  Créer la fiche
                </button>
                <button type="button" class="ts-bouton" (click)="basculerLaCreation()">Annuler</button>
              </div>
            </form>
          }

          @if (service.elements().length === 0 && !service.enChargement()) {
            <p class="ts-etat-vide">
              {{
                service.terme()
                  ? 'Aucune fiche ne correspond à cette recherche.'
                  : peutImporter()
                    ? 'Le registre est vide. Inscrivez une personne, ou importez-en depuis le dossier clinique ou un fichier.'
                    : 'Le registre est vide. Un agent d’inscription doit y inscrire les personnes suivies.'
              }}
            </p>
          } @else {
            <div class="ts-tableau-cadre">
              <table class="ts-tableau">
                <caption class="ts-lecteur-ecran">Fiches du registre des usagers</caption>
                <thead>
                  <tr>
                    <th scope="col">Personne</th>
                    <th scope="col">Numéro d'assurance maladie</th>
                    <th scope="col">Naissance</th>
                    <th scope="col">Coordonnées</th>
                    <th scope="col">Origine</th>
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
              <span class="ts-lecteur-ecran">Chercher au dossier clinique</span>
              <input
                type="search"
                class="ts-champ__controle"
                placeholder="Nom, prénom ou numéro d'assurance maladie"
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
              Chercher
            </button>
          </div>

          @if (service.annuaire(); as annuaire) {
            <!-- La source est nommée, et le dire n'est pas un détail : rapatrier une identité
                 fictive dans un suivi réel est une erreur difficile à défaire. -->
            <p class="source" role="status">Source : {{ annuaire.source }}</p>

            @if (annuaire.identites.length === 0) {
              <p class="ts-etat-vide">Aucune identité ne correspond à cette recherche.</p>
            } @else {
              <ul class="identites">
                @for (identite of annuaire.identites; track identite.nam) {
                  <li class="identite">
                    <div class="identite__qui">
                      <strong>{{ identite.nom }}, {{ identite.prenom }}</strong>
                      <span class="secondaire chiffres">{{ identite.nam | nam }}</span>
                      <!-- « Naissance », non « né » ou « née » : le genre ne se déduit pas d'une
                           identité, et le numéro d'assurance maladie ne renseigne que le sexe
                           inscrit à l'état civil. Se tromper sur la personne qu'on inscrit est le
                           genre d'erreur qu'on ne rattrape pas d'un mot. -->
                      <span class="secondaire">
                        Naissance : {{ identite.dateDeNaissance | date: 'longDate' }}
                        @if (identite.telephone) {
                          · {{ identite.telephone }}
                        }
                      </span>
                    </div>

                    @if (identite.dejaInscrit) {
                      <span class="ts-badge ts-badge--succes">Déjà au registre</span>
                    }
                    <button type="button" class="ts-bouton" (click)="examiner(identite)">
                      {{ identite.dejaInscrit ? 'Comparer' : 'Examiner' }}
                      <span class="ts-lecteur-ecran">{{ identite.nom }}, {{ identite.prenom }}</span>
                    </button>
                  </li>
                }
              </ul>
            }
          } @else if (!service.enRechercheAnnuaire()) {
            <p class="ts-etat-vide">
              Cherchez une personne au dossier clinique pour en rapatrier l'identité.
            </p>
          }

          @if (service.comparaison(); as rapprochement) {
            <div class="arbitrage" role="group" [attr.aria-label]="'Rapprochement de ' + rapprochement.nam">
              <h2>{{ titreDuRapprochement(rapprochement.issue) }}</h2>

              @if (rapprochement.issue === 'NOUVEAU') {
                <p class="precision">
                  Cette personne n'est pas encore au registre. Le rapatriement créera sa fiche.
                </p>
              } @else if (rapprochement.issue === 'IDENTIQUE') {
                <p class="precision">
                  La fiche locale et le dossier clinique disent la même chose. Rien à arbitrer.
                </p>
              } @else {
                <p class="precision">
                  Votre équipe a pu corriger une coordonnée que le dossier clinique n'a pas encore.
                  Rapatrier écrase la valeur locale : la comparaison est faite champ par champ, avant
                  le geste.
                </p>

                <div class="ts-tableau-cadre">
                  <table class="ts-tableau">
                    <caption class="ts-lecteur-ecran">Écarts entre le dossier clinique et la fiche locale</caption>
                    <thead>
                      <tr>
                        <th scope="col">Champ</th>
                        <th scope="col">Dossier clinique</th>
                        <th scope="col">Fiche locale</th>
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
                  {{
                    rapprochement.issue === 'DIVERGENT'
                      ? 'Rapatrier et écraser les écarts'
                      : 'Rapatrier au registre'
                  }}
                </button>
                <button type="button" class="ts-bouton" (click)="service.oublierLaComparaison()">
                  Renoncer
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
            Un fichier séparé par des points-virgules, des virgules ou des tabulations. La première
            ligne porte les noms de colonnes. Les accents d'un export de tableur Windows sont lus
            sans conversion préalable.
          </p>

          @if (service.format(); as format) {
            <dl class="format">
              <dt>Colonnes reconnues</dt>
              <dd>
                @for (colonne of format.attendues; track colonne) {
                  <code>{{ colonne }}</code>
                }
              </dd>
              <dt>Première ligne</dt>
              <dd><code class="format__exemple">{{ format.exemple }}</code></dd>
            </dl>
          }

          <div class="depot">
            <label class="ts-champ__intitule" for="depot-fichier">Fichier d'usagers</label>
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
              Une ligne par personne. Le numéro d'assurance maladie sert de clé : relancer le même
              fichier ne crée pas de doublon.
            </span>
          </div>

          @if (service.enImport()) {
            <p role="status" class="precision">Lecture du fichier…</p>
          }

          @if (service.compteRendu(); as compte) {
            <div class="compte-rendu" role="status">
              <h2>Compte rendu de l'import</h2>

              <div class="indicateurs">
                <ts-tuile-indicateur intitule="Lignes lues" [valeur]="compte.lues" />
                <ts-tuile-indicateur intitule="Fiches créées" [valeur]="compte.creees" />
                <ts-tuile-indicateur intitule="Déjà au registre" [valeur]="compte.deja" />
                <!-- Saillante seulement s'il y a des refus : une tuile toujours mise en avant
                     cesse d'être un signal. -->
                <ts-tuile-indicateur
                  intitule="Lignes refusées"
                  [valeur]="compte.refusees"
                  [saillante]="compte.refusees > 0"
                />
              </div>

              @if (compte.refus.length > 0) {
                <!-- Ligne par ligne, avec son motif : un import partiel se corrige dans le fichier
                     d'origine, et « 12 lignes refusées » ne dit pas lesquelles. -->
                <div class="ts-tableau-cadre">
                  <table class="ts-tableau">
                    <caption class="ts-lecteur-ecran">Lignes refusées et motif du refus</caption>
                    <thead>
                      <tr>
                        <th scope="col">Ligne</th>
                        <th scope="col">Motif du refus</th>
                      </tr>
                    </thead>
                    <tbody>
                      @for (refus of compte.refus; track refus.numeroLigne) {
                        <tr>
                          <th scope="row" class="chiffres">{{ refus.numeroLigne }}</th>
                          <td>{{ refus.motif }}</td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              }

              <button type="button" class="ts-bouton" (click)="service.oublierLeCompteRendu()">
                Fermer le compte rendu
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
  protected readonly service = inject(ServiceRegistre);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly onglets = [
    { cle: 'registre' as const, libelle: 'Registre' },
    { cle: 'dossier-clinique' as const, libelle: 'Dossier clinique' },
    { cle: 'fichier' as const, libelle: 'Fichier' },
  ];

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
        return 'Personne encore inconnue du registre';
      case 'IDENTIQUE':
        return 'Aucun écart avec le dossier clinique';
      case 'DIVERGENT':
        return 'Écarts à arbitrer avant le rapatriement';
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

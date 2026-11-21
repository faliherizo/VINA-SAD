import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import { BandeauConsignes } from '../../partage/bandeau-consignes';
import { ExportDuDossier } from './export-du-dossier';
import { DossierDeSante } from '../../partage/modeles-sante';
import {
  CategorieDeConsigne,
  ConsigneDeSecurite,
  SaisieConsigne,
  ServiceConsignes,
  etatEnClair,
} from '../../partage/service-consignes';
import { Choix, choixProposes } from '../organisation/service-organisation';
import {
  FicheUsager as Fiche,
  ListesDeLaFiche,
  SaisieFiche,
  ServiceFicheUsager,
  adresseEnClair,
  saisieDe,
} from './service-fiche-usager';

/**
 * Fiche usager SAD (critères 3.2 à 3.5 du Devis, ADR-0026) : une synthèse unique — identité,
 * coordonnées, adresses et lieu de prestation, personnes-ressources, préférences, langue,
 * identifiants sources, allergies et problèmes de santé —, les consignes de sécurité mises en
 * évidence, et l'accès à l'historique de la fiche.
 *
 * <p>Les formulaires s'ouvrent dans le flux de la page, à la place de ce qu'ils modifient : aucun
 * panneau ne recouvre la fiche. Ce qui ne relève pas de la permission de la personne est dit, non
 * caché sans explication.
 */
@Component({
  selector: 'ts-fiche-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, RouterLink, BandeauConsignes, ExportDuDossier],
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .fil {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      margin-bottom: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }

    /* Cibles d'au moins 44 px, liens du fil d'Ariane compris. */
    .fil a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
    }

    .liens {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .proprietes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
      gap: var(--ts-espace-3) var(--ts-espace-5);
      margin: 0;
    }

    .proprietes div {
      min-width: 0;
    }

    .proprietes dt {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .proprietes dd {
      margin: 0;
      overflow-wrap: anywhere;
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
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      align-items: flex-start;
      justify-content: space-between;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne__principal {
      flex: 1 1 16rem;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ligne__texte {
      margin: var(--ts-espace-1) 0 0;
    }

    .ligne__meta,
    .vide,
    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    fieldset {
      display: grid;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }

    legend {
      padding: 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-moyenne);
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
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
    }

    .case input {
      width: var(--ts-cible-min);
      height: var(--ts-cible-min);
      margin: 0;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .etat {
      font-weight: var(--ts-graisse-moyenne);
    }
  `,
  template: `
    <nav class="fil" aria-label="Fil d'Ariane">
      <a routerLink="/registre-usagers">Usagers</a>
      <span aria-hidden="true">›</span>
      <span>Fiche de l'usager</span>
    </nav>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>Fiche indisponible</strong>
        <span>{{ raison }}</span>
        <a routerLink="/registre-usagers" class="ts-bouton">Revenir aux usagers</a>
      </div>
    } @else if (fiche(); as vue) {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ vue.identite.nomAffichage }}</h1>
          <p class="ts-entete-page__precision">
            Fiche de l'usager — identité, coordonnées, personnes-ressources, préférences et consignes de
            sécurité, en une synthèse.
          </p>
        </div>
        <div class="liens">
          <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'fiche', 'historique']">
            Historique de la fiche
          </a>
          @if (peutLireLaChronologie()) {
            <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'chronologie']">
              Chronologie du dossier
            </a>
            <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'historique']">
              Historique du dossier
            </a>
          }
          @if (peutLireLaSante()) {
            <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'sante']">
              Dossier de santé
            </a>
          }
          @if (peutExporter()) {
            <ts-export-du-dossier [usager]="identifiant()" />
          }
        </div>
      </header>

      <ts-bandeau-consignes [usager]="identifiant()" [rafraichir]="versionDesConsignes()" />

      <section class="ts-carte" aria-labelledby="titre-identite">
        <div class="ts-carte__entete">
          <h2 id="titre-identite">Identité et coordonnées</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="proprietes">
            <div><dt>Numéro d'assurance maladie</dt><dd>{{ vue.identite.namFormate }}</dd></div>
            <div><dt>Date de naissance</dt><dd>{{ vue.identite.dateDeNaissance | date: 'longDate' }}</dd></div>
            <div><dt>Téléphone</dt><dd>{{ vue.identite.telephone || 'Non indiqué' }}</dd></div>
            <div><dt>Courriel</dt><dd>{{ vue.identite.courriel || 'Non indiqué' }}</dd></div>
            <div><dt>Origine de la fiche</dt><dd>{{ vue.identite.libelleSource }}</dd></div>
            <div><dt>Numéro de dossier</dt><dd>{{ vue.numeroDeDossier || 'Non attribué' }}</dd></div>
          </dl>
          <p class="aide">L'identité se corrige à l'écran Usagers, qui la rapproche du dossier clinique.</p>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-fiche">
        <div class="ts-carte__entete">
          <h2 id="titre-fiche">Fiche SAD</h2>
          @if (peutModifier() && !edition()) {
            <button type="button" class="ts-bouton" (click)="ouvrirLaModification()">
              Modifier la fiche
            </button>
          }
        </div>
        <div class="ts-carte__corps">
          @if (edition(); as saisie) {
            <form class="formulaire" (ngSubmit)="enregistrer()">
              <div class="grille">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="fiche-numero">Numéro de dossier</label>
                  <input id="fiche-numero" class="ts-champ__controle" name="numero" [(ngModel)]="saisie.numeroDeDossier"
                         aria-describedby="aide-fiche-numero" />
                  <span id="aide-fiche-numero" class="ts-champ__aide">Lettres, chiffres, points, tirets ou barres obliques.</span>
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="fiche-langue">Langue de communication</label>
                  <select id="fiche-langue" class="ts-champ__controle" name="langue" [(ngModel)]="saisie.langue">
                    <option value="">Non indiquée</option>
                    @for (langue of proposes(listes()?.langues, vue.langue ? [vue.langue] : []); track langue.id) {
                      <option [value]="langue.id">{{ langue.libelle }}</option>
                    }
                  </select>
                </div>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="fiche-preferences">Préférences</label>
                <textarea id="fiche-preferences" class="ts-champ__controle" name="preferences" rows="3"
                          [(ngModel)]="saisie.preferences" aria-describedby="aide-fiche-preferences"></textarea>
                <span id="aide-fiche-preferences" class="ts-champ__aide">Moment des visites, façon d'être joint…</span>
              </div>

              <fieldset>
                <legend>Adresses</legend>
                @for (adresse of saisie.adresses; track $index; let rang = $index) {
                  <fieldset>
                    <legend>Adresse {{ rang + 1 }}</legend>
                    <div class="grille">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-type-' + rang">Nature de l'adresse</label>
                        <select [id]="'adresse-type-' + rang" class="ts-champ__controle" [name]="'adresse-type-' + rang"
                                [(ngModel)]="adresse.type" required>
                          <option value="">—</option>
                          @for (type of proposes(listes()?.typesDAdresse, typesRetenus(vue)); track type.id) {
                            <option [value]="type.id">{{ type.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-civique-' + rang">Numéro civique et rue</label>
                        <input [id]="'adresse-civique-' + rang" class="ts-champ__controle" [name]="'adresse-civique-' + rang"
                               [(ngModel)]="adresse.adresseCivique" required />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-complement-' + rang">Appartement ou complément</label>
                        <input [id]="'adresse-complement-' + rang" class="ts-champ__controle"
                               [name]="'adresse-complement-' + rang" [(ngModel)]="adresse.complement" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-municipalite-' + rang">Municipalité</label>
                        <input [id]="'adresse-municipalite-' + rang" class="ts-champ__controle"
                               [name]="'adresse-municipalite-' + rang" [(ngModel)]="adresse.municipalite" required />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-province-' + rang">Province</label>
                        <input [id]="'adresse-province-' + rang" class="ts-champ__controle" [name]="'adresse-province-' + rang"
                               [(ngModel)]="adresse.province" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-code-postal-' + rang">Code postal</label>
                        <input [id]="'adresse-code-postal-' + rang" class="ts-champ__controle"
                               [name]="'adresse-code-postal-' + rang" [(ngModel)]="adresse.codePostal"
                               [attr.aria-describedby]="'aide-code-postal-' + rang" />
                        <span [id]="'aide-code-postal-' + rang" class="ts-champ__aide">Forme A1A 1A1.</span>
                      </div>
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'adresse-indications-' + rang">Indications d'accès</label>
                      <input [id]="'adresse-indications-' + rang" class="ts-champ__controle"
                             [name]="'adresse-indications-' + rang" [(ngModel)]="adresse.indications" />
                    </div>
                    <label class="case">
                      <input type="checkbox" [name]="'adresse-prestation-' + rang" [ngModel]="adresse.lieuDePrestation"
                             (ngModelChange)="designerLeLieu(rang, $event)" />
                      Lieu de prestation des services
                    </label>
                    <div class="actions">
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirer(saisie.adresses, rang)"
                              [attr.aria-label]="'Retirer l’adresse ' + (rang + 1)">
                        Retirer l'adresse
                      </button>
                    </div>
                  </fieldset>
                } @empty {
                  <p class="vide">Aucune adresse.</p>
                }
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ajouterUneAdresse()">Ajouter une adresse</button>
                </div>
              </fieldset>

              <fieldset>
                <legend>Personnes-ressources</legend>
                @for (personne of saisie.personnesRessources; track $index; let rang = $index) {
                  <fieldset>
                    <legend>Personne-ressource {{ rang + 1 }}</legend>
                    <div class="grille">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-nom-' + rang">Nom</label>
                        <input [id]="'personne-nom-' + rang" class="ts-champ__controle" [name]="'personne-nom-' + rang"
                               [(ngModel)]="personne.nom" required />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-lien-' + rang">Lien avec l'usager</label>
                        <select [id]="'personne-lien-' + rang" class="ts-champ__controle" [name]="'personne-lien-' + rang"
                                [(ngModel)]="personne.lien" required>
                          <option value="">—</option>
                          @for (lien of proposes(listes()?.liens, liensRetenus(vue)); track lien.id) {
                            <option [value]="lien.id">{{ lien.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-role-' + rang">Rôle</label>
                        <select [id]="'personne-role-' + rang" class="ts-champ__controle" [name]="'personne-role-' + rang"
                                [(ngModel)]="personne.role" required>
                          <option value="">—</option>
                          @for (role of proposes(listes()?.roles, rolesRetenus(vue)); track role.id) {
                            <option [value]="role.id">{{ role.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-telephone-' + rang">Téléphone</label>
                        <input [id]="'personne-telephone-' + rang" class="ts-champ__controle"
                               [name]="'personne-telephone-' + rang" [(ngModel)]="personne.telephone" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-courriel-' + rang">Courriel</label>
                        <input [id]="'personne-courriel-' + rang" type="email" class="ts-champ__controle"
                               [name]="'personne-courriel-' + rang" [(ngModel)]="personne.courriel"
                               [attr.aria-describedby]="'aide-personne-' + rang" />
                        <span [id]="'aide-personne-' + rang" class="ts-champ__aide">Un téléphone ou un courriel, au moins.</span>
                      </div>
                    </div>
                    <div class="actions">
                      <button type="button" class="ts-bouton ts-bouton--discret"
                              (click)="retirer(saisie.personnesRessources, rang)"
                              [attr.aria-label]="'Retirer la personne-ressource ' + (rang + 1)">
                        Retirer la personne
                      </button>
                    </div>
                  </fieldset>
                } @empty {
                  <p class="vide">Aucune personne-ressource.</p>
                }
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ajouterUnePersonne()">
                    Ajouter une personne-ressource
                  </button>
                </div>
              </fieldset>

              <fieldset>
                <legend>Identifiants sources</legend>
                @for (identifiant of saisie.identifiantsSources; track $index; let rang = $index) {
                  <div class="grille">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'source-systeme-' + rang">Système {{ rang + 1 }}</label>
                      <select [id]="'source-systeme-' + rang" class="ts-champ__controle" [name]="'source-systeme-' + rang"
                              [(ngModel)]="identifiant.systeme" required>
                        <option value="">—</option>
                        @for (systeme of proposes(listes()?.systemes, systemesRetenus(vue)); track systeme.id) {
                          <option [value]="systeme.id">{{ systeme.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'source-valeur-' + rang">Identifiant {{ rang + 1 }}</label>
                      <input [id]="'source-valeur-' + rang" class="ts-champ__controle" [name]="'source-valeur-' + rang"
                             [(ngModel)]="identifiant.valeur" required />
                    </div>
                    <div class="actions">
                      <button type="button" class="ts-bouton ts-bouton--discret"
                              (click)="retirer(saisie.identifiantsSources, rang)"
                              [attr.aria-label]="'Retirer l’identifiant source ' + (rang + 1)">
                        Retirer l'identifiant
                      </button>
                    </div>
                  </div>
                } @empty {
                  <p class="vide">Aucun identifiant source.</p>
                }
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ajouterUnIdentifiant()">
                    Ajouter un identifiant source
                  </button>
                </div>
              </fieldset>

              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer la fiche</button>
                <button type="button" class="ts-bouton" (click)="edition.set(null)">Annuler</button>
              </div>
            </form>
          } @else {
            <dl class="proprietes">
              <div><dt>Langue de communication</dt><dd>{{ vue.langue?.libelle || 'Non indiquée' }}</dd></div>
              <div><dt>Préférences</dt><dd>{{ vue.preferences || 'Aucune indiquée' }}</dd></div>
            </dl>

            <h3>Adresses</h3>
            <ul class="liste">
              @for (adresse of vue.adresses; track $index) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ adresse.type.libelle }}</strong>
                    @if (adresse.lieuDePrestation) {
                      <span class="ts-badge ts-badge--information">Lieu de prestation</span>
                    }
                    <p class="ligne__texte">{{ enClair(adresse) }}</p>
                    @if (adresse.indications) {
                      <p class="ligne__meta">Accès : {{ adresse.indications }}</p>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">Aucune adresse à la fiche.</li>
              }
            </ul>

            <h3>Personnes-ressources</h3>
            <ul class="liste">
              @for (personne of vue.personnesRessources; track $index) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ personne.nom }}</strong>
                    <p class="ligne__meta">{{ personne.lien.libelle }} · {{ personne.role.libelle }}</p>
                    <p class="ligne__texte">{{ coordonnees(personne.telephone, personne.courriel) }}</p>
                  </div>
                </li>
              } @empty {
                <li class="vide">Aucune personne-ressource à la fiche.</li>
              }
            </ul>

            <h3>Identifiants sources</h3>
            <ul class="liste">
              @for (identifiant of vue.identifiantsSources; track $index) {
                <li class="ligne">
                  <div class="ligne__principal">{{ identifiant.systeme.libelle }} : <strong>{{ identifiant.valeur }}</strong></div>
                </li>
              } @empty {
                <li class="vide">Aucun identifiant source à la fiche.</li>
              }
            </ul>
          }
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-sante">
        <div class="ts-carte__entete">
          <h2 id="titre-sante">Allergies et problèmes de santé</h2>
        </div>
        <div class="ts-carte__corps">
          @if (!peutLireLaSante()) {
            <p class="vide">Réservé à qui consulte le dossier de santé.</p>
          } @else if (sante(); as dossier) {
            <h3>Allergies et intolérances</h3>
            <p class="ligne__meta">{{ dossier.allergies.statut.libelle }}</p>
            <ul class="liste">
              @for (allergie of allergiesOpposables(dossier); track allergie.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ allergie.substance }}</strong> — {{ allergie.criticiteLibelle }}
                    @if (allergie.reaction) {
                      <p class="ligne__meta">Réaction : {{ allergie.reaction }}</p>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">Aucune allergie active au dossier.</li>
              }
            </ul>
            <h3>Problèmes de santé actifs</h3>
            <ul class="liste">
              @for (probleme of problemesActifs(dossier); track probleme.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ probleme.libelle }}</strong>
                    <p class="ligne__meta">Depuis le {{ probleme.constateA | date: 'longDate' }}</p>
                  </div>
                </li>
              } @empty {
                <li class="vide">Aucun problème de santé actif au dossier.</li>
              }
            </ul>
          } @else {
            <p class="vide">Chargement du dossier de santé…</p>
          }
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-consignes">
        <div class="ts-carte__entete">
          <h2 id="titre-consignes">Consignes de sécurité</h2>
          @if (peutGererLesConsignes() && !nouvelleConsigne()) {
            <button type="button" class="ts-bouton" (click)="ouvrirUneConsigne()">
              Ajouter une consigne
            </button>
          }
        </div>
        <div class="ts-carte__corps">
          @if (nouvelleConsigne(); as saisie) {
            <form class="formulaire" (ngSubmit)="consigner()">
              <div class="grille">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="consigne-categorie">Catégorie</label>
                  <select id="consigne-categorie" class="ts-champ__controle" name="categorie" [(ngModel)]="saisie.categorie" required>
                    <option value="">—</option>
                    @for (categorie of categories(); track categorie.id) {
                      <option [value]="categorie.id">{{ categorie.libelle }}</option>
                    }
                  </select>
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="consigne-debut">En vigueur à partir du</label>
                  <input id="consigne-debut" type="date" class="ts-champ__controle" name="debut" [(ngModel)]="saisie.debut" required />
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="consigne-fin">Jusqu'au</label>
                  <input id="consigne-fin" type="date" class="ts-champ__controle" name="fin" [(ngModel)]="saisie.fin"
                         aria-describedby="aide-consigne-fin" />
                  <span id="aide-consigne-fin" class="ts-champ__aide">Facultatif : sans fin, elle vaut jusqu'à son retrait.</span>
                </div>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="consigne-texte">Consigne</label>
                <textarea id="consigne-texte" class="ts-champ__controle" name="texte" rows="3" [(ngModel)]="saisie.texte" required></textarea>
              </div>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer la consigne</button>
                <button type="button" class="ts-bouton" (click)="nouvelleConsigne.set(null)">Annuler</button>
              </div>
            </form>
          }
          <ul class="liste">
            @for (consigne of consignes(); track consigne.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <strong>{{ consigne.categorie.libelle }}</strong> — <span class="etat">{{ etat(consigne) }}</span>
                  <p class="ligne__texte">{{ consigne.texte }}</p>
                  <p class="ligne__meta">
                    Du {{ consigne.debut | date: 'longDate' }}{{ consigne.fin ? ' au ' + (consigne.fin | date: 'longDate') : '' }}
                    · consignée par {{ consigne.auteur }}
                  </p>
                  @if (consigne.retiree) {
                    <p class="ligne__meta">
                      Retirée par {{ consigne.retireePar }} le {{ consigne.retireeA | date: 'longDate' }} : {{ consigne.motifDeRetrait }}
                    </p>
                  }
                </div>
                @if (peutGererLesConsignes() && !consigne.retiree) {
                  <button type="button" class="ts-bouton"
                          [attr.aria-expanded]="retrait() === consigne.identifiant"
                          [attr.aria-label]="'Retirer la consigne « ' + consigne.texte + ' »'"
                          (click)="ouvrirLeRetrait(consigne)">
                    Retirer
                  </button>
                }
                @if (retrait() === consigne.identifiant) {
                  <form class="formulaire" (ngSubmit)="retirerLaConsigne(consigne)">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'motif-' + consigne.identifiant">Motif du retrait</label>
                      <input [id]="'motif-' + consigne.identifiant" class="ts-champ__controle" name="motif"
                             [(ngModel)]="motifDeRetrait" required />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--danger">Confirmer le retrait</button>
                      <button type="button" class="ts-bouton" (click)="retrait.set(null)">Annuler</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">Aucune consigne de sécurité au dossier.</li>
            }
          </ul>
        </div>
      </section>
    } @else {
      <div class="ts-squelette" aria-hidden="true"></div>
    }
  `,
})
export class FicheUsager {
  private readonly service = inject(ServiceFicheUsager);
  private readonly serviceConsignes = inject(ServiceConsignes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly horloge = inject(Horloge);

  /** Identifiant de l'usager, tiré de l'adresse. */
  readonly identifiant = input.required<string>();

  protected readonly fiche = signal<Fiche | null>(null);
  protected readonly refus = signal<string | null>(null);
  protected readonly listes = signal<ListesDeLaFiche | null>(null);
  protected readonly edition = signal<SaisieFiche | null>(null);
  protected readonly sante = signal<DossierDeSante | null>(null);
  protected readonly consignes = signal<readonly ConsigneDeSecurite[]>([]);
  protected readonly categories = signal<readonly CategorieDeConsigne[]>([]);
  protected readonly nouvelleConsigne = signal<SaisieConsigne | null>(null);
  protected readonly retrait = signal<string | null>(null);
  protected readonly versionDesConsignes = signal(0);
  protected readonly annonce = signal('');
  protected motifDeRetrait = '';

  protected readonly peutModifier = computed(() =>
    this.contexte.possedeLaPermission('usager.fiches.modifier', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'),
  );
  protected readonly peutGererLesConsignes = computed(() =>
    this.contexte.possedeLaPermission('usager.consignes.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly peutLireLesConsignes = computed(() =>
    this.contexte.possedeLaPermission(
      'usager.consignes.consulter',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_INSCRIPTION',
      'ROLE_TS_PILOTAGE',
    ),
  );
  /** Recopie l'appel exigerPermission de la chronologie et de l'historique du dossier (ADR-0042). */
  protected readonly peutLireLaChronologie = computed(() =>
    this.contexte.possedeLaPermission('usager.chronologie.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );
  /** Recopie l'appel exigerPermission de l'export du dossier (ExporterLeDossier, ADR-0054). */
  protected readonly peutExporter = computed(() =>
    this.contexte.possedeLaPermission('usager.dossier.exporter', 'ROLE_TS_PILOTAGE'),
  );
  /** Recopie l'appel exigerPermission de la consultation du dossier de santé. */
  protected readonly peutLireLaSante = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.dossier.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    effect(() => {
      void this.charger(this.identifiant());
    });
  }

  protected enClair = adresseEnClair;
  protected etat = etatEnClair;

  protected coordonnees(telephone?: string | null, courriel?: string | null): string {
    return [telephone, courriel].filter((valeur) => !!valeur).join(' · ');
  }

  /** Les valeurs actives, plus celles que la fiche retient déjà, même désactivées depuis. */
  protected proposes(actives: readonly Choix[] | undefined, retenues: readonly Choix[]): Choix[] {
    return choixProposes(actives ?? [], retenues);
  }

  protected typesRetenus(fiche: Fiche): Choix[] {
    return fiche.adresses.map((adresse) => adresse.type);
  }

  protected liensRetenus(fiche: Fiche): Choix[] {
    return fiche.personnesRessources.map((personne) => personne.lien);
  }

  protected rolesRetenus(fiche: Fiche): Choix[] {
    return fiche.personnesRessources.map((personne) => personne.role);
  }

  protected systemesRetenus(fiche: Fiche): Choix[] {
    return fiche.identifiantsSources.map((identifiant) => identifiant.systeme);
  }

  protected allergiesOpposables(dossier: DossierDeSante) {
    return dossier.allergies.allergies.filter((allergie) => allergie.opposable);
  }

  protected problemesActifs(dossier: DossierDeSante) {
    return dossier.problemes.filter((probleme) => probleme.actif);
  }

  protected async ouvrirLaModification(): Promise<void> {
    const fiche = this.fiche();
    if (!fiche) {
      return;
    }
    this.edition.set(saisieDe(fiche));
    if (!this.listes()) {
      try {
        this.listes.set(await this.service.listes());
      } catch {
        // L'intercepteur a présenté la panne; le formulaire propose ce que la fiche retient déjà.
      }
    }
  }

  /** Une seule adresse est le lieu de prestation : en cocher une décoche les autres. */
  protected designerLeLieu(rang: number, coche: boolean): void {
    this.edition()?.adresses.forEach((adresse, autre) => {
      if (autre === rang) {
        adresse.lieuDePrestation = coche;
      } else if (coche) {
        adresse.lieuDePrestation = false;
      }
    });
  }

  protected retirer<T>(liste: T[], rang: number): void {
    liste.splice(rang, 1);
  }

  protected ajouterUneAdresse(): void {
    this.edition()?.adresses.push({
      type: '',
      adresseCivique: '',
      complement: '',
      municipalite: '',
      province: '',
      codePostal: '',
      lieuDePrestation: false,
      indications: '',
    });
  }

  protected ajouterUnePersonne(): void {
    this.edition()?.personnesRessources.push({ nom: '', lien: '', role: '', telephone: '', courriel: '' });
  }

  protected ajouterUnIdentifiant(): void {
    this.edition()?.identifiantsSources.push({ systeme: '', valeur: '' });
  }

  protected async enregistrer(): Promise<void> {
    const fiche = this.fiche();
    const saisie = this.edition();
    if (!fiche || !saisie) {
      return;
    }
    try {
      this.fiche.set(await this.service.enregistrer(this.identifiant(), fiche.version, saisie));
      this.edition.set(null);
      this.dire('Fiche enregistrée.');
    } catch {
      // Le refus du serveur — saisie concurrente, valeur désactivée, numéro déjà pris — est
      // affiché par l'intercepteur; le formulaire reste ouvert pour être corrigé.
    }
  }

  protected async ouvrirUneConsigne(): Promise<void> {
    this.nouvelleConsigne.set({ categorie: '', texte: '', debut: this.horloge.aujourdHui(), fin: '' });
    try {
      this.categories.set(await this.serviceConsignes.categories());
    } catch {
      this.categories.set([]);
    }
  }

  protected async consigner(): Promise<void> {
    const saisie = this.nouvelleConsigne();
    if (!saisie) {
      return;
    }
    try {
      await this.serviceConsignes.consigner(this.identifiant(), saisie);
      this.nouvelleConsigne.set(null);
      await this.chargerLesConsignes();
      this.dire('Consigne de sécurité enregistrée.');
    } catch {
      // Refus affiché par l'intercepteur; la saisie reste ouverte.
    }
  }

  protected ouvrirLeRetrait(consigne: ConsigneDeSecurite): void {
    this.motifDeRetrait = '';
    this.retrait.set(this.retrait() === consigne.identifiant ? null : consigne.identifiant);
  }

  protected async retirerLaConsigne(consigne: ConsigneDeSecurite): Promise<void> {
    try {
      await this.serviceConsignes.retirer(this.identifiant(), consigne.identifiant, this.motifDeRetrait);
      this.retrait.set(null);
      await this.chargerLesConsignes();
      this.dire('Consigne de sécurité retirée.');
    } catch {
      // Refus affiché par l'intercepteur.
    }
  }

  private async charger(identifiant: string): Promise<void> {
    try {
      this.fiche.set(await this.service.fiche(identifiant));
      this.refus.set(null);
    } catch {
      this.refus.set('La fiche de cet usager ne peut pas être lue avec votre habilitation, ou elle n’existe pas.');
      return;
    }
    await Promise.all([this.chargerLaSante(identifiant), this.chargerLesConsignes()]);
  }

  private async chargerLaSante(identifiant: string): Promise<void> {
    if (!this.peutLireLaSante()) {
      return;
    }
    try {
      this.sante.set(await this.service.sante(identifiant));
    } catch {
      this.sante.set(null);
    }
  }

  private async chargerLesConsignes(): Promise<void> {
    if (!this.peutLireLesConsignes()) {
      return;
    }
    try {
      this.consignes.set(await this.serviceConsignes.consignes(this.identifiant(), true));
      this.versionDesConsignes.update((version) => version + 1);
    } catch {
      this.consignes.set([]);
    }
  }

  private dire(message: string): void {
    this.notifications.succes(message);
    this.annonce.set(message);
  }
}

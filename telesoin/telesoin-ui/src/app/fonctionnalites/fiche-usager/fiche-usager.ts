import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import { BandeauConsignes } from '../../partage/bandeau-consignes';
import { EvaluationsRsipa } from './evaluations-rsipa';
import { ExportDuDossier } from './export-du-dossier';
import { HeuresAutorisees } from './heures-autorisees';
import { MilieuDeVie } from './milieu-de-vie';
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
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_FICHE_USAGER } from './libelles-fiche-usager';
import { LIBELLES_SERVICE_CONSIGNES } from '../../partage/libelles-service-consignes';

/**
 * Fiche usager SAD (critères 3.2 à 3.5 du Devis, ADR-0026) : une synthèse unique — identité,
 * coordonnées, adresses et lieu de prestation, personnes-ressources, préférences, langue,
 * identifiants sources, allergies et problèmes de santé —, le milieu de vie (ADR-0172), les heures
 * autorisées en allocation directe (ADR-0174), les évaluations du RSIPA (ADR-0177), les consignes de sécurité mises en évidence, et l'accès
 * à l'historique de la fiche.
 *
 * <p>Les formulaires s'ouvrent dans le flux de la page, à la place de ce qu'ils modifient : aucun
 * panneau ne recouvre la fiche. Ce qui ne relève pas de la permission de la personne est dit, non
 * caché sans explication.
 */
@Component({
  selector: 'ts-fiche-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, RouterLink, BandeauConsignes, ExportDuDossier, MilieuDeVie, HeuresAutorisees,
    EvaluationsRsipa],
  styles: `
    .ts-carte + .ts-carte,
    ts-milieu-de-vie + .ts-carte,
    ts-heures-autorisees + .ts-carte,
    ts-evaluations-rsipa + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    /*
     * Les cartes du milieu de vie (ADR-0172) et des heures autorisées (ADR-0174) s'espacent comme les autres : leur
     * hôte est un bloc du flux.
     */
    ts-milieu-de-vie,
    ts-heures-autorisees,
    ts-evaluations-rsipa {
      display: block;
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
    <nav class="fil" [attr.aria-label]="t('ecran.fiche-usager.fil-d-ariane')">
      <a routerLink="/registre-usagers">{{ t('ecran.fiche-usager.usagers') }}</a>
      <span aria-hidden="true">›</span>
      <span>{{ t('ecran.fiche-usager.fiche-de-l-usager') }}</span>
    </nav>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>{{ t('ecran.fiche-usager.fiche-indisponible') }}</strong>
        <span>{{ raison }}</span>
        <a routerLink="/registre-usagers" class="ts-bouton">{{ t('ecran.fiche-usager.revenir-aux-usagers') }}</a>
      </div>
    } @else if (fiche(); as vue) {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ vue.identite.nomAffichage }}</h1>
          <p class="ts-entete-page__precision">
            {{ t('ecran.fiche-usager.fiche-de-l-usager-identite-coordonnees') }}
          </p>
        </div>
        <div class="liens">
          <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'fiche', 'historique']">
            {{ t('ecran.fiche-usager.historique-de-la-fiche') }}
          </a>
          @if (peutLireLaChronologie()) {
            <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'chronologie']">
              {{ t('ecran.fiche-usager.chronologie-du-dossier') }}
            </a>
            <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'historique']">
              {{ t('ecran.fiche-usager.historique-du-dossier') }}
            </a>
          }
          @if (peutLireLaSante()) {
            <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'sante']">
              {{ t('ecran.fiche-usager.dossier-de-sante') }}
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
          <h2 id="titre-identite">{{ t('ecran.fiche-usager.identite-et-coordonnees') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="proprietes">
            <div><dt>{{ t('ecran.fiche-usager.numero-d-assurance-maladie') }}</dt><dd>{{ vue.identite.namFormate }}</dd></div>
            <div><dt>{{ t('ecran.fiche-usager.date-de-naissance') }}</dt><dd>{{ vue.identite.dateDeNaissance | date: 'longDate' }}</dd></div>
            <div><dt>{{ t('ecran.fiche-usager.telephone') }}</dt><dd>{{ vue.identite.telephone || t('ecran.fiche-usager.non-indique') }}</dd></div>
            <div><dt>{{ t('ecran.fiche-usager.courriel') }}</dt><dd>{{ vue.identite.courriel || t('ecran.fiche-usager.non-indique') }}</dd></div>
            <div><dt>{{ t('ecran.fiche-usager.origine-de-la-fiche') }}</dt><dd>{{ vue.identite.libelleSource }}</dd></div>
            <div><dt>{{ t('ecran.fiche-usager.numero-de-dossier') }}</dt><dd>{{ vue.numeroDeDossier || t('ecran.fiche-usager.non-attribue') }}</dd></div>
          </dl>
          <p class="aide">{{ t('ecran.fiche-usager.l-identite-se-corrige-a-l-ecran-usagers') }}</p>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-fiche">
        <div class="ts-carte__entete">
          <h2 id="titre-fiche">{{ t('ecran.fiche-usager.fiche-sad') }}</h2>
          @if (peutModifier() && !edition()) {
            <button type="button" class="ts-bouton" (click)="ouvrirLaModification()">
              {{ t('ecran.fiche-usager.modifier-la-fiche') }}
            </button>
          }
        </div>
        <div class="ts-carte__corps">
          @if (edition(); as saisie) {
            <form class="formulaire" (ngSubmit)="enregistrer()">
              <div class="grille">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="fiche-numero">{{ t('ecran.fiche-usager.numero-de-dossier') }}</label>
                  <input id="fiche-numero" class="ts-champ__controle" name="numero" [(ngModel)]="saisie.numeroDeDossier"
                         aria-describedby="aide-fiche-numero" />
                  <span id="aide-fiche-numero" class="ts-champ__aide">{{ t('ecran.fiche-usager.lettres-chiffres-points-tirets-ou-barres') }}</span>
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="fiche-langue">{{ t('ecran.fiche-usager.langue-de-communication') }}</label>
                  <select id="fiche-langue" class="ts-champ__controle" name="langue" [(ngModel)]="saisie.langue">
                    <option value="">{{ t('ecran.fiche-usager.non-indiquee') }}</option>
                    @for (langue of proposes(listes()?.langues, vue.langue ? [vue.langue] : []); track langue.id) {
                      <option [value]="langue.id">{{ langue.libelle }}</option>
                    }
                  </select>
                </div>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="fiche-preferences">{{ t('ecran.fiche-usager.preferences') }}</label>
                <textarea id="fiche-preferences" class="ts-champ__controle" name="preferences" rows="3"
                          [(ngModel)]="saisie.preferences" aria-describedby="aide-fiche-preferences"></textarea>
                <span id="aide-fiche-preferences" class="ts-champ__aide">{{ t('ecran.fiche-usager.moment-des-visites-facon-d-etre-joint') }}</span>
              </div>

              <fieldset>
                <legend>{{ t('ecran.fiche-usager.adresses') }}</legend>
                @for (adresse of saisie.adresses; track $index; let rang = $index) {
                  <fieldset>
                    <legend>{{ t('ecran.fiche-usager.adresse', { rang: rang + 1 }) }}</legend>
                    <div class="grille">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-type-' + rang">{{ t('ecran.fiche-usager.nature-de-l-adresse') }}</label>
                        <select [id]="'adresse-type-' + rang" class="ts-champ__controle" [name]="'adresse-type-' + rang"
                                [(ngModel)]="adresse.type" required>
                          <option value="">—</option>
                          @for (type of proposes(listes()?.typesDAdresse, typesRetenus(vue)); track type.id) {
                            <option [value]="type.id">{{ type.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-civique-' + rang">{{ t('ecran.fiche-usager.numero-civique-et-rue') }}</label>
                        <input [id]="'adresse-civique-' + rang" class="ts-champ__controle" [name]="'adresse-civique-' + rang"
                               [(ngModel)]="adresse.adresseCivique" required />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-complement-' + rang">{{ t('ecran.fiche-usager.appartement-ou-complement') }}</label>
                        <input [id]="'adresse-complement-' + rang" class="ts-champ__controle"
                               [name]="'adresse-complement-' + rang" [(ngModel)]="adresse.complement" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-municipalite-' + rang">{{ t('ecran.fiche-usager.municipalite') }}</label>
                        <input [id]="'adresse-municipalite-' + rang" class="ts-champ__controle"
                               [name]="'adresse-municipalite-' + rang" [(ngModel)]="adresse.municipalite" required />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-province-' + rang">{{ t('ecran.fiche-usager.province') }}</label>
                        <input [id]="'adresse-province-' + rang" class="ts-champ__controle" [name]="'adresse-province-' + rang"
                               [(ngModel)]="adresse.province" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'adresse-code-postal-' + rang">{{ t('ecran.fiche-usager.code-postal') }}</label>
                        <input [id]="'adresse-code-postal-' + rang" class="ts-champ__controle"
                               [name]="'adresse-code-postal-' + rang" [(ngModel)]="adresse.codePostal"
                               [attr.aria-describedby]="'aide-code-postal-' + rang" />
                        <span [id]="'aide-code-postal-' + rang" class="ts-champ__aide">{{ t('ecran.fiche-usager.forme-a1a-1a1') }}</span>
                      </div>
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'adresse-indications-' + rang">{{ t('ecran.fiche-usager.indications-d-acces') }}</label>
                      <input [id]="'adresse-indications-' + rang" class="ts-champ__controle"
                             [name]="'adresse-indications-' + rang" [(ngModel)]="adresse.indications" />
                    </div>
                    <label class="case">
                      <input type="checkbox" [name]="'adresse-prestation-' + rang" [ngModel]="adresse.lieuDePrestation"
                             (ngModelChange)="designerLeLieu(rang, $event)" />
                      {{ t('ecran.fiche-usager.lieu-de-prestation-des-services') }}
                    </label>
                    <div class="actions">
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirer(saisie.adresses, rang)"
                              [attr.aria-label]="t('ecran.fiche-usager.retirer-l-adresse', { rang: rang + 1 })">
                        {{ t('ecran.fiche-usager.retirer-l-adresse-2') }}
                      </button>
                    </div>
                  </fieldset>
                } @empty {
                  <p class="vide">{{ t('ecran.fiche-usager.aucune-adresse') }}</p>
                }
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ajouterUneAdresse()">{{ t('ecran.fiche-usager.ajouter-une-adresse') }}</button>
                </div>
              </fieldset>

              <fieldset>
                <legend>{{ t('ecran.fiche-usager.personnes-ressources') }}</legend>
                @for (personne of saisie.personnesRessources; track $index; let rang = $index) {
                  <fieldset>
                    <legend>{{ t('ecran.fiche-usager.personne-ressource', { rang: rang + 1 }) }}</legend>
                    <div class="grille">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-nom-' + rang">{{ t('ecran.fiche-usager.nom') }}</label>
                        <input [id]="'personne-nom-' + rang" class="ts-champ__controle" [name]="'personne-nom-' + rang"
                               [(ngModel)]="personne.nom" required />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-lien-' + rang">{{ t('ecran.fiche-usager.lien-avec-l-usager') }}</label>
                        <select [id]="'personne-lien-' + rang" class="ts-champ__controle" [name]="'personne-lien-' + rang"
                                [(ngModel)]="personne.lien" required>
                          <option value="">—</option>
                          @for (lien of proposes(listes()?.liens, liensRetenus(vue)); track lien.id) {
                            <option [value]="lien.id">{{ lien.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-role-' + rang">{{ t('ecran.fiche-usager.role') }}</label>
                        <select [id]="'personne-role-' + rang" class="ts-champ__controle" [name]="'personne-role-' + rang"
                                [(ngModel)]="personne.role" required>
                          <option value="">—</option>
                          @for (role of proposes(listes()?.roles, rolesRetenus(vue)); track role.id) {
                            <option [value]="role.id">{{ role.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-telephone-' + rang">{{ t('ecran.fiche-usager.telephone') }}</label>
                        <input [id]="'personne-telephone-' + rang" class="ts-champ__controle"
                               [name]="'personne-telephone-' + rang" [(ngModel)]="personne.telephone" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'personne-courriel-' + rang">{{ t('ecran.fiche-usager.courriel') }}</label>
                        <input [id]="'personne-courriel-' + rang" type="email" class="ts-champ__controle"
                               [name]="'personne-courriel-' + rang" [(ngModel)]="personne.courriel"
                               [attr.aria-describedby]="'aide-personne-' + rang" />
                        <span [id]="'aide-personne-' + rang" class="ts-champ__aide">{{ t('ecran.fiche-usager.un-telephone-ou-un-courriel-au-moins') }}</span>
                      </div>
                    </div>
                    <div class="actions">
                      <button type="button" class="ts-bouton ts-bouton--discret"
                              (click)="retirer(saisie.personnesRessources, rang)"
                              [attr.aria-label]="t('ecran.fiche-usager.retirer-la-personne-ressource', { rang: rang + 1 })">
                        {{ t('ecran.fiche-usager.retirer-la-personne') }}
                      </button>
                    </div>
                  </fieldset>
                } @empty {
                  <p class="vide">{{ t('ecran.fiche-usager.aucune-personne-ressource') }}</p>
                }
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ajouterUnePersonne()">
                    {{ t('ecran.fiche-usager.ajouter-une-personne-ressource') }}
                  </button>
                </div>
              </fieldset>

              <fieldset>
                <legend>{{ t('ecran.fiche-usager.identifiants-sources') }}</legend>
                @for (identifiant of saisie.identifiantsSources; track $index; let rang = $index) {
                  <div class="grille">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'source-systeme-' + rang">{{ t('ecran.fiche-usager.systeme', { rang: rang + 1 }) }}</label>
                      <select [id]="'source-systeme-' + rang" class="ts-champ__controle" [name]="'source-systeme-' + rang"
                              [(ngModel)]="identifiant.systeme" required>
                        <option value="">—</option>
                        @for (systeme of proposes(listes()?.systemes, systemesRetenus(vue)); track systeme.id) {
                          <option [value]="systeme.id">{{ systeme.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'source-valeur-' + rang">{{ t('ecran.fiche-usager.identifiant', { rang: rang + 1 }) }}</label>
                      <input [id]="'source-valeur-' + rang" class="ts-champ__controle" [name]="'source-valeur-' + rang"
                             [(ngModel)]="identifiant.valeur" required />
                    </div>
                    <div class="actions">
                      <button type="button" class="ts-bouton ts-bouton--discret"
                              (click)="retirer(saisie.identifiantsSources, rang)"
                              [attr.aria-label]="t('ecran.fiche-usager.retirer-l-identifiant-source', { rang: rang + 1 })">
                        {{ t('ecran.fiche-usager.retirer-l-identifiant') }}
                      </button>
                    </div>
                  </div>
                } @empty {
                  <p class="vide">{{ t('ecran.fiche-usager.aucun-identifiant-source') }}</p>
                }
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ajouterUnIdentifiant()">
                    {{ t('ecran.fiche-usager.ajouter-un-identifiant-source') }}
                  </button>
                </div>
              </fieldset>

              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.fiche-usager.enregistrer-la-fiche') }}</button>
                <button type="button" class="ts-bouton" (click)="edition.set(null)">{{ t('ecran.fiche-usager.annuler') }}</button>
              </div>
            </form>
          } @else {
            <dl class="proprietes">
              <div><dt>{{ t('ecran.fiche-usager.langue-de-communication') }}</dt><dd>{{ vue.langue?.libelle || t('ecran.fiche-usager.non-indiquee') }}</dd></div>
              <div><dt>{{ t('ecran.fiche-usager.preferences') }}</dt><dd>{{ vue.preferences || t('ecran.fiche-usager.aucune-indiquee') }}</dd></div>
            </dl>

            <h3>{{ t('ecran.fiche-usager.adresses') }}</h3>
            <ul class="liste">
              @for (adresse of vue.adresses; track $index) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ adresse.type.libelle }}</strong>
                    @if (adresse.lieuDePrestation) {
                      <span class="ts-badge ts-badge--information">{{ t('ecran.fiche-usager.lieu-de-prestation') }}</span>
                    }
                    <p class="ligne__texte">{{ enClair(adresse) }}</p>
                    @if (adresse.indications) {
                      <p class="ligne__meta">{{ t('ecran.fiche-usager.acces', { indications: adresse.indications }) }}</p>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.fiche-usager.aucune-adresse-a-la-fiche') }}</li>
              }
            </ul>

            <h3>{{ t('ecran.fiche-usager.personnes-ressources') }}</h3>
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
                <li class="vide">{{ t('ecran.fiche-usager.aucune-personne-ressource-a-la-fiche') }}</li>
              }
            </ul>

            <h3>{{ t('ecran.fiche-usager.identifiants-sources') }}</h3>
            <ul class="liste">
              @for (identifiant of vue.identifiantsSources; track $index) {
                <li class="ligne">
                  <div class="ligne__principal">{{ identifiant.systeme.libelle }} : <strong>{{ identifiant.valeur }}</strong></div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.fiche-usager.aucun-identifiant-source-a-la-fiche') }}</li>
              }
            </ul>
          }
        </div>
      </section>

      <ts-milieu-de-vie [usager]="identifiant()" [adresseDePrestation]="adresseDePrestation(vue)" />

      <ts-heures-autorisees [usager]="identifiant()" />

      <ts-evaluations-rsipa [usager]="identifiant()" />

      <section class="ts-carte" aria-labelledby="titre-sante">
        <div class="ts-carte__entete">
          <h2 id="titre-sante">{{ t('ecran.fiche-usager.allergies-et-problemes-de-sante') }}</h2>
        </div>
        <div class="ts-carte__corps">
          @if (!peutLireLaSante()) {
            <p class="vide">{{ t('ecran.fiche-usager.reserve-a-qui-consulte-le-dossier-de-sante') }}</p>
          } @else if (sante(); as dossier) {
            <h3>{{ t('ecran.fiche-usager.allergies-et-intolerances') }}</h3>
            <p class="ligne__meta">{{ dossier.allergies.statut.libelle }}</p>
            <ul class="liste">
              @for (allergie of allergiesOpposables(dossier); track allergie.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ allergie.substance }}</strong> — {{ allergie.criticiteLibelle }}
                    @if (allergie.reaction) {
                      <p class="ligne__meta">{{ t('ecran.fiche-usager.reaction', { reaction: allergie.reaction }) }}</p>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.fiche-usager.aucune-allergie-active-au-dossier') }}</li>
              }
            </ul>
            <h3>{{ t('ecran.fiche-usager.problemes-de-sante-actifs') }}</h3>
            <ul class="liste">
              @for (probleme of problemesActifs(dossier); track probleme.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <strong>{{ probleme.libelle }}</strong>
                    <p class="ligne__meta">{{ t('ecran.fiche-usager.depuis', { constateA: (probleme.constateA | date: 'longDate') }) }}</p>
                  </div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.fiche-usager.aucun-probleme-de-sante-actif-au-dossier') }}</li>
              }
            </ul>
          } @else {
            <p class="vide">{{ t('ecran.fiche-usager.chargement-du-dossier-de-sante') }}</p>
          }
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-consignes">
        <div class="ts-carte__entete">
          <h2 id="titre-consignes">{{ t('ecran.fiche-usager.consignes-de-securite') }}</h2>
          @if (peutGererLesConsignes() && !nouvelleConsigne()) {
            <button type="button" class="ts-bouton" (click)="ouvrirUneConsigne()">
              {{ t('ecran.fiche-usager.ajouter-une-consigne') }}
            </button>
          }
        </div>
        <div class="ts-carte__corps">
          @if (nouvelleConsigne(); as saisie) {
            <form class="formulaire" (ngSubmit)="consigner()">
              <div class="grille">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="consigne-categorie">{{ t('ecran.fiche-usager.categorie') }}</label>
                  <select id="consigne-categorie" class="ts-champ__controle" name="categorie" [(ngModel)]="saisie.categorie" required>
                    <option value="">—</option>
                    @for (categorie of categories(); track categorie.id) {
                      <option [value]="categorie.id">{{ categorie.libelle }}</option>
                    }
                  </select>
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="consigne-debut">{{ t('ecran.fiche-usager.en-vigueur-a-partir') }}</label>
                  <input id="consigne-debut" type="date" class="ts-champ__controle" name="debut" [(ngModel)]="saisie.debut" required />
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="consigne-fin">{{ t('ecran.fiche-usager.jusqu') }}</label>
                  <input id="consigne-fin" type="date" class="ts-champ__controle" name="fin" [(ngModel)]="saisie.fin"
                         aria-describedby="aide-consigne-fin" />
                  <span id="aide-consigne-fin" class="ts-champ__aide">{{ t('ecran.fiche-usager.facultatif-sans-fin-elle-vaut-jusqu') }}</span>
                </div>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="consigne-texte">{{ t('ecran.fiche-usager.consigne') }}</label>
                <textarea id="consigne-texte" class="ts-champ__controle" name="texte" rows="3" [(ngModel)]="saisie.texte" required></textarea>
              </div>
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.fiche-usager.enregistrer-la-consigne') }}</button>
                <button type="button" class="ts-bouton" (click)="nouvelleConsigne.set(null)">{{ t('ecran.fiche-usager.annuler') }}</button>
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
                    {{ t('ecran.fiche-usager.du-consignee', { debut: (consigne.debut | date: 'longDate'), fin: (consigne.fin ? (' ' + t('ecran.fiche-usager.au', { fin: (consigne.fin | date: 'longDate') })) : ''), auteur: consigne.auteur }) }}
                  </p>
                  @if (consigne.retiree) {
                    <p class="ligne__meta">
                      {{ t('ecran.fiche-usager.retiree', { retireePar: consigne.retireePar, retireeA: (consigne.retireeA | date: 'longDate'), motifDeRetrait: consigne.motifDeRetrait }) }}
                    </p>
                  }
                </div>
                @if (peutGererLesConsignes() && !consigne.retiree) {
                  <button type="button" class="ts-bouton"
                          [attr.aria-expanded]="retrait() === consigne.identifiant"
                          [attr.aria-label]="t('ecran.fiche-usager.retirer-la-consigne', { texte: consigne.texte })"
                          (click)="ouvrirLeRetrait(consigne)">
                    {{ t('ecran.fiche-usager.retirer') }}
                  </button>
                }
                @if (retrait() === consigne.identifiant) {
                  <form class="formulaire" (ngSubmit)="retirerLaConsigne(consigne)">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" [for]="'motif-' + consigne.identifiant">{{ t('ecran.fiche-usager.motif-du-retrait') }}</label>
                      <input [id]="'motif-' + consigne.identifiant" class="ts-champ__controle" name="motif"
                             [(ngModel)]="motifDeRetrait" required />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--danger">{{ t('ecran.fiche-usager.confirmer-le-retrait') }}</button>
                      <button type="button" class="ts-bouton" (click)="retrait.set(null)">{{ t('ecran.fiche-usager.annuler') }}</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.fiche-usager.aucune-consigne-de-securite-au-dossier') }}</li>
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
  protected readonly t = libellesDeLEcran({ ...LIBELLES_FICHE_USAGER, ...LIBELLES_SERVICE_CONSIGNES });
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
  protected etat = (valeur: Parameters<typeof etatEnClair>[0]) => etatEnClair(valeur, this.t);

  /** Le lieu de prestation de la fiche, en clair : l'adresse proposée pour un milieu « domicile » (ADR-0172). */
  protected adresseDePrestation(fiche: Fiche): string | null {
    const lieu = fiche.adresses.find((adresse) => adresse.lieuDePrestation);
    return lieu ? adresseEnClair(lieu) : null;
  }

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
      this.dire(this.t('ecran.fiche-usager.fiche-enregistree'));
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
      this.dire(this.t('ecran.fiche-usager.consigne-de-securite-enregistree'));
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
      this.dire(this.t('ecran.fiche-usager.consigne-de-securite-retiree'));
    } catch {
      // Refus affiché par l'intercepteur.
    }
  }

  private async charger(identifiant: string): Promise<void> {
    try {
      this.fiche.set(await this.service.fiche(identifiant));
      this.refus.set(null);
    } catch {
      this.refus.set(this.t('ecran.fiche-usager.la-fiche-de-cet-usager-ne-peut-pas-etre-lue'));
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

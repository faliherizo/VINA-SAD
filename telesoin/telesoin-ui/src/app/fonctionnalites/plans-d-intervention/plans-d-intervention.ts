import { NgTemplateOutlet } from '@angular/common';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { ChampAutocompletion, Suggestion, suggererParmi } from '../../partage/champ-autocompletion';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { PanneauDeSignature } from '../../partage/panneau-de-signature';
import { PartenairesDuPlan } from '../partenaires/partenaires-du-plan';
import { refusEnClair } from '../../partage/refus-en-clair';
import { AvancementDeLaSignature } from './avancement-de-la-signature';
import { LectureDesRegistres } from './lecture-des-registres';
import { RegistresDuPlan } from './registres-du-plan';
import { RemiseDuPlan } from './remise-du-plan';
import { GabaritDePlan, ServiceGabaritsDePlan, inscriptionsAReviser, selonLaLangue } from './service-gabarits-de-plan';
import {
  Comparaison,
  ContenuSaisi,
  ContexteDIntervention,
  DemandeDOrigine,
  ElementSaisi,
  EtatDeLElement,
  NatureDuResponsable,
  PlanLu,
  ProblemeDuDossier,
  ResponsablesPossibles,
  ResumeDuPlan,
  ServicePlansDIntervention,
  TypePropose,
  UsagerTrouve,
  VersionLue,
  bilanEnClair,
  elementVierge,
  elementsAReviser,
  etatEnClair,
  natureEnClair,
  valeurEnClair,
} from './service-plans-d-intervention';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_PLANS_D_INTERVENTION } from './libelles-plans-d-intervention';
import { LIBELLES_SERVICE_PLANS_D_INTERVENTION } from './libelles-service-plans-d-intervention';
import { LIBELLES_REFUS_EN_CLAIR } from '../../partage/libelles-refus-en-clair';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/** Le responsable en cours d'ajout sous un élément. */
interface AjoutDeResponsable {
  nature: NatureDuResponsable;
  reference: string;
  libelle: string;
}

const ETATS: readonly EtatDeLElement[] = ['ACTIF', 'ATTEINT', 'CESSE'];

/**
 * Les sections de l'écran qu'un lien d'ancrage peut désigner, dans l'onglet « Plans » de l'espace (US-572) : leur
 * ancre est l'identifiant de l'élément qui les porte.
 */
export type SectionDesPlans =
  | 'plans-de-l-usager'
  | 'plan-affiche'
  | 'signature-de-la-version'
  | 'remise-du-plan'
  | 'chronologie-des-versions'
  | 'partenaires-au-plan';

/**
 * Plans d'intervention (critères 4.2 et 4.11 du Devis, ADR-0030) : pour un usager, ses plans — PTI,
 * plans de soins, PI, PII, PSI —, leur version en vigueur, leur chronologie, la lecture d'une version et
 * la comparaison de deux versions; l'intervenante en ouvre et les révise.
 *
 * <p>Réviser ajoute une version : rien ne s'efface. Un élément ne se retire pas, il cesse avec son motif
 * ou il est atteint. La comparaison dit « ajouté », « modifié », « atteint », « cessé » en mots, jamais
 * par la couleur seule. Les formulaires s'ouvrent dans le flux de la page, sans rien recouvrir.
 *
 * <p>À l'ouverture, seuls les types que la règle de consignation (Devis 4.1) et le ciblage (Devis 4.9)
 * permettent sont proposés; les autres sont nommés avec leur raison, en clair (ADR-0056). Le pilotage cible
 * les types de plan dans l'administration (« Types et gabarits de plan », US-579), où cet écran le mène.
 *
 * <p>Un type qui suit un gabarit (ADR-0142) rend ses rubriques : les éléments sous les noms du gabarit, s'il en
 * prévoit, et ses registres — constats, directives, révisions — numérotés, datés, paraphés, clos sans s'effacer. Le
 * pilotage importe et active les gabarits au même endroit que le ciblage.
 */
@Component({
  selector: 'ts-plans-d-intervention',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, AvancementDeLaSignature, ChampAutocompletion, DateRegionale, FormsModule, LectureDesRegistres, NgTemplateOutlet, Pagination, PanneauDeSignature, PartenairesDuPlan, RegistresDuPlan, RemiseDuPlan, RouterLink],
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .liste,
    .chronologie,
    .changements,
    .responsables {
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

    .meta,
    .vide,
    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .recherche,
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: flex-end;
    }

    .recherche {
      margin-bottom: var(--ts-espace-4);
    }

    .actions {
      margin-top: var(--ts-espace-3);
    }

    /* Le refus du serveur, sous le formulaire qui l'a provoqué : jamais un panneau qui recouvre. */
    .erreur {
      margin: var(--ts-espace-3) 0 0;
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }

    .non-proposes {
      margin-top: var(--ts-espace-3);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }

    .non-proposes h4 {
      margin: 0 0 var(--ts-espace-2);
      font-size: var(--ts-taille-s);
    }

    .non-proposes ul {
      margin: 0;
      padding-left: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .non-proposes__type {
      font-weight: var(--ts-graisse-moyenne);
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      flex: 1 1 14rem;
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 16rem), 1fr));
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-4);
      margin-top: var(--ts-espace-4);
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    .element {
      display: grid;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .element legend {
      padding: 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
    }

    .responsables > li {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: center;
      justify-content: space-between;
      overflow-wrap: anywhere;
    }

    .contenu {
      display: grid;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-3);
    }

    .objectif {
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .objectif h4 {
      margin: 0 0 var(--ts-espace-2);
      overflow-wrap: anywhere;
    }

    .proprietes {
      display: grid;
      grid-template-columns: minmax(0, max-content) minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      font-size: var(--ts-taille-s);
    }

    .proprietes dt {
      font-weight: var(--ts-graisse-moyenne);
    }

    .proprietes dd {
      margin: 0;
      overflow-wrap: anywhere;
      white-space: pre-line;
    }

    .chronologie > li,
    .changements > li {
      padding: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
      overflow-wrap: anywhere;
    }

    .ecarts {
      margin: var(--ts-espace-2) 0 0;
      padding-left: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }

    .ecarts li + li {
      margin-top: var(--ts-espace-1);
    }

    .nature {
      font-weight: var(--ts-graisse-forte);
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }
  `,
  template: `
    <!-- Dans l'espace de l'usager, l'onglet porte le titre (h2) : aucun h1 ici (US-572). -->
    @if (!usagerDeLEspace()) {
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.plans-d-intervention.plans-d-intervention') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.plans-d-intervention.pti-plans-de-soins-pi-pii-psi-problematiques') }}
        </p>
      </div>
    </header>
    }

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <!-- Dans l'espace de l'usager (US-569), l'usager est donné : la recherche n'a plus d'objet. -->
    @if (!usagerDeLEspace()) {
    <section class="ts-carte" aria-labelledby="titre-usager">
      <div class="ts-carte__entete">
        <h2 id="titre-usager">{{ t('ecran.plans-d-intervention.usager') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="recherche" role="search" (ngSubmit)="rechercher()">
          <div class="champ">
            <label for="plans-terme">{{ t('ecran.plans-d-intervention.nom-prenom-ou-numero-d-assurance-maladie') }}</label>
            <input id="plans-terme" class="ts-champ__controle" name="terme" [(ngModel)]="terme" />
          </div>
          <button type="submit" class="ts-bouton">{{ t('ecran.plans-d-intervention.rechercher') }}</button>
        </form>
        <ul class="liste">
          @for (usager of usagers(); track usager.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ usager.nomAffichage }}</p>
                @if (usager.namFormate) {
                  <p class="meta">{{ usager.namFormate }}</p>
                }
              </div>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-pressed]="choisi()?.identifiant === usager.identifiant"
                [attr.aria-label]="t('ecran.plans-d-intervention.voir-les-plans', { nomAffichage: usager.nomAffichage })"
                (click)="choisir(usager)"
              >
                {{ t('ecran.plans-d-intervention.voir-ses-plans') }}
              </button>
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.plans-d-intervention.aucun-usager-ne-correspond') }}</li>
          }
        </ul>
        <ts-pagination [pagination]="pages" [objet]="t('ecran.plans-d-intervention.usager')" />
      </div>
    </section>
    }

    @if (choisi(); as usager) {
      <section id="plans-de-l-usager" class="ts-carte" aria-labelledby="titre-plans">
        <div class="ts-carte__entete">
          <h2 id="titre-plans" tabindex="-1">{{ t('ecran.plans-d-intervention.plans', { nomAffichage: usager.nomAffichage }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste">
            @for (resume of plans(); track resume.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ resume.titre }}</p>
                  <p class="meta">{{ resume.type }}</p>
                  <p class="meta">
                    @if (resume.versionEnVigueur) {
                      {{ t('ecran.plans-d-intervention.version-en-vigueur', { versionEnVigueur: resume.versionEnVigueur }) }}
                    } @else {
                      {{ t('ecran.plans-d-intervention.aucune-version-en-vigueur') }}
                    }
                    {{ t('ecran.plans-d-intervention.version-s-element-s-actif-s-revise', { derniereVersion: resume.derniereVersion, elementsActifs: resume.elementsActifs, reviseA: (resume.reviseA | date: 'mediumDate') }) }}
                  </p>
                  <!-- Maquette E08 ⑤ : l'étape du circuit de la dernière version, en mots (Devis 4.8, Q25). -->
                  <ts-avancement-de-la-signature [usager]="usager.identifiant" [plan]="resume.identifiant"
                                                 [version]="resume.derniereVersion" />
                </div>
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-current]="plan()?.identifiant === resume.identifiant ? 'true' : null"
                  [attr.aria-label]="t('ecran.plans-d-intervention.lire-le-plan', { resume: resume.titre })"
                  (click)="lire(resume.identifiant)"
                >
                  {{ t('ecran.plans-d-intervention.lire-le-plan-2') }}
                </button>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.plans-d-intervention.aucun-plan-pour-cet-usager') }}</li>
            }
          </ul>
          @if (peutRediger()) {
            <div class="actions">
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-expanded]="mode() === 'ouverture'"
                (click)="preparerLOuverture()"
              >
                {{ t('ecran.plans-d-intervention.ouvrir-un-plan') }}
              </button>
            </div>
          }
          @if (mode() === 'ouverture') {
            <form class="formulaire" aria-labelledby="titre-ouverture" (ngSubmit)="enregistrerLOuverture()">
              <h3 id="titre-ouverture">{{ t('ecran.plans-d-intervention.nouveau-plan') }}</h3>
              <div class="grille">
                <div class="champ">
                  <label for="plan-contexte">{{ t('ecran.plans-d-intervention.contexte-d-intervention-facultatif') }}</label>
                  <select id="plan-contexte" class="ts-champ__controle" name="contexte" [ngModel]="contexteChoisi"
                          (ngModelChange)="changerDeContexte($event)" aria-describedby="plan-contexte-aide">
                    <option value="">{{ t('ecran.plans-d-intervention.non-precise') }}</option>
                    @for (contexte of contextes(); track contexte.code) {
                      <option [value]="contexte.code">{{ contexte.libelle }}</option>
                    }
                  </select>
                  <p class="aide" id="plan-contexte-aide">{{ t('ecran.plans-d-intervention.certains-types-de-plan-ne-sont-proposes') }}</p>
                </div>
                <div class="champ">
                  <label for="plan-type">{{ t('ecran.plans-d-intervention.type-de-plan') }}</label>
                  <select id="plan-type" class="ts-champ__controle" name="type" [ngModel]="typeChoisi" required
                          (ngModelChange)="changerDeType($event)" aria-describedby="plan-type-aide plan-gabarit-aide">
                    <option value="">—</option>
                    @for (type of types(); track type.identifiant) {
                      <option [value]="type.identifiant">{{ type.libelle }}</option>
                    }
                  </select>
                  <p class="aide" id="plan-type-aide">{{ caracteresDuType() }}</p>
                  <p class="aide" id="plan-gabarit-aide">{{ gabaritEnClair(gabarit()) }}</p>
                </div>
                <div class="champ">
                  <label for="plan-titre">{{ t('ecran.plans-d-intervention.titre-du-plan') }}</label>
                  <input id="plan-titre" class="ts-champ__controle" name="titre" maxlength="200" required
                         [(ngModel)]="titre" />
                </div>
                <div class="champ">
                  <label for="plan-demande">{{ t('ecran.plans-d-intervention.demande-de-services-facultative') }}</label>
                  <select id="plan-demande" class="ts-champ__controle" name="demande" [(ngModel)]="demandeChoisie"
                          aria-describedby="plan-demande-aide">
                    <option value="">{{ t('ecran.plans-d-intervention.aucune-demande') }}</option>
                    @for (demande of demandesPossibles(); track demande.identifiant) {
                      <option [value]="demande.identifiant">{{ t('ecran.plans-d-intervention.demande-option', { libelle: demande.libelle, etat: demande.etat, recueA: (demande.recueA | date: 'mediumDate') }) }}</option>
                    }
                  </select>
                  <p class="aide" id="plan-demande-aide">{{ t('ecran.plans-d-intervention.demande-de-services-aide') }}</p>
                </div>
              </div>
              @if (nonProposes().length > 0) {
                <div class="non-proposes" aria-labelledby="titre-non-proposes">
                  <h4 id="titre-non-proposes">{{ t('ecran.plans-d-intervention.types-non-proposes-pour-cet-usager') }}</h4>
                  <ul>
                    @for (examen of nonProposes(); track examen.type.identifiant) {
                      <li><span class="non-proposes__type">{{ examen.type.libelle }}</span> : {{ examen.motifs.join('; ') }}</li>
                    }
                  </ul>
                </div>
              }
              <ng-container *ngTemplateOutlet="editeur" />
            </form>
          }
        </div>
      </section>
    }

    @if (plan(); as lu) {
      <section id="plan-affiche" class="ts-carte" aria-labelledby="titre-plan">
        <div class="ts-carte__entete">
          <h2 id="titre-plan" tabindex="-1">{{ lu.titre }}</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="proprietes">
            <dt>{{ t('ecran.plans-d-intervention.type') }}</dt>
            <dd>{{ lu.type.libelle }}</dd>
            @if (lu.type.professionResponsable) {
              <dt>{{ t('ecran.plans-d-intervention.profession-responsable') }}</dt>
              <dd>{{ lu.type.professionResponsable }}</dd>
            }
            @if (lu.demandeDeService; as demande) {
              <dt>{{ t('ecran.plans-d-intervention.demande-de-services') }}</dt>
              <dd>
                @if (demande.lisible) {
                  <a [routerLink]="['/demandes', demande.identifiant]">{{ demande.libelle }}</a>
                  {{ t('ecran.plans-d-intervention.demande-etat-et-reception', { etat: demande.etat, recueA: (demande.recueA | date: 'mediumDate') }) }}
                } @else {
                  {{ t('ecran.plans-d-intervention.demande-non-lisible') }}
                }
              </dd>
            }
            <dt>{{ t('ecran.plans-d-intervention.gabarit') }}</dt>
            <dd>{{ gabaritEnClair(lu.gabarit ?? null) }}</dd>
            <dt>{{ t('ecran.plans-d-intervention.version-en-vigueur-2') }}</dt>
            <dd>{{ lu.versionEnVigueur ? t('ecran.plans-d-intervention.version', { versionEnVigueur: lu.versionEnVigueur }) : t('ecran.plans-d-intervention.aucune-la-premiere-version-est-a-venir') }}</dd>
          </dl>
          @if (peutRediger()) {
            <div class="actions">
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-expanded]="mode() === 'revision'"
                (click)="preparerLaRevision(lu)"
              >
                {{ t('ecran.plans-d-intervention.reviser-le-plan') }}
              </button>
            </div>
          }
          @if (mode() === 'revision') {
            <form class="formulaire" aria-labelledby="titre-revision" (ngSubmit)="enregistrerLaRevision(lu)">
              <h3 id="titre-revision">{{ t('ecran.plans-d-intervention.version-du-plan', { numero: lu.chronologie[0].numero + 1 }) }}</h3>
              <div class="champ">
                <label for="plan-motif">{{ t('ecran.plans-d-intervention.motif-de-la-revision') }}</label>
                <textarea id="plan-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="500" required
                          [(ngModel)]="contenu.motif"></textarea>
              </div>
              <ng-container *ngTemplateOutlet="editeur" />
            </form>
          }

          @if (versionLue(); as version) {
            <h3 id="titre-version" tabindex="-1">
              {{ t('ecran.plans-d-intervention.version-en-vigueur-3', { numero: version.resume.numero, situationEnClair: version.resume.situationEnClair, enVigueurLe: (version.resume.enVigueurLe | date: 'mediumDate') }) }}
            </h3>
            <div class="contenu">
              @for (element of version.elements; track element.cle) {
                <article class="objectif">
                  <h4>{{ element.intention.objectif }}</h4>
                  <dl class="proprietes">
                    <dt>{{ t('ecran.plans-d-intervention.etat') }}</dt>
                    <dd>{{ element.suivi.etatEnClair }}</dd>
                    @if (element.suivi.motifDeCessation) {
                      <dt>{{ t('ecran.plans-d-intervention.motif-de-cessation') }}</dt>
                      <dd>{{ element.suivi.motifDeCessation }}</dd>
                    }
                    <dt>{{ champDe(lu.gabarit, 'problematique', t('ecran.plans-d-intervention.problematique')) }}</dt>
                    <dd>{{ element.intention.problematique }}</dd>
                    @if (element.intention.problemeDeSanteLibelle) {
                      <dt>{{ t('ecran.plans-d-intervention.probleme-du-dossier') }}</dt>
                      <dd>{{ element.intention.problemeDeSanteLibelle }}</dd>
                    }
                    <dt>{{ champDe(lu.gabarit, 'moyens', t('ecran.plans-d-intervention.moyens')) }}</dt>
                    <dd>{{ element.intention.moyens }}</dd>
                    <dt>{{ champDe(lu.gabarit, 'responsables', t('ecran.plans-d-intervention.responsables')) }}</dt>
                    <dd>{{ responsablesEnClair(element.responsables) }}</dd>
                    <dt>{{ champDe(lu.gabarit, 'echeance', t('ecran.plans-d-intervention.echeance')) }}</dt>
                    <dd>{{ element.suivi.echeance ? (element.suivi.echeance | date: 'mediumDate') : t('ecran.plans-d-intervention.aucune') }}</dd>
                    <dt>{{ champDe(lu.gabarit, 'resultat-attendu', t('ecran.plans-d-intervention.resultat-attendu')) }}</dt>
                    <dd>{{ valeur(element.suivi.resultatAttendu) }}</dd>
                    <dt>{{ champDe(lu.gabarit, 'resultat-atteint', t('ecran.plans-d-intervention.resultat-atteint')) }}</dt>
                    <dd>{{ valeur(element.suivi.resultatAtteint) }}</dd>
                  </dl>
                </article>
              }
              @if (lu.gabarit; as gabaritDuPlan) {
                <ts-lecture-des-registres [gabarit]="gabaritDuPlan" [inscriptions]="version.inscriptions" />
              }
            </div>
            @if (choisi(); as usager) {
              <div id="signature-de-la-version">
                <ts-panneau-de-signature
                  [usager]="usager.identifiant"
                  type="version-de-plan"
                  [document]="lu.identifiant + '-v' + version.resume.numero"
                />
              </div>
              <div id="remise-du-plan">
                <ts-remise-du-plan [usager]="usager.identifiant" [plan]="lu.identifiant" [version]="version.resume.numero" />
              </div>
            }
          }

          <div id="chronologie-des-versions">
          <h3 id="titre-chronologie">{{ t('ecran.plans-d-intervention.chronologie') }}</h3>
          <ol class="chronologie" aria-labelledby="titre-chronologie">
            @for (version of lu.chronologie; track version.numero) {
              <li>
                <p class="ligne__titre">{{ t('ecran.plans-d-intervention.version-2', { numero: version.numero, situationEnClair: version.situationEnClair }) }}</p>
                <p class="meta">
                  {{ t('ecran.plans-d-intervention.en-vigueur-le-enregistree', { enVigueurLe: (version.enVigueurLe | date: 'mediumDate'), auteur: version.auteur, enregistreeA: (version.enregistreeA | date: 'medium'), bilan: bilan(version.bilan) }) }}
                </p>
                @if (version.motif) {
                  <p class="meta">{{ t('ecran.plans-d-intervention.motif', { motif: version.motif }) }}</p>
                }
                <button
                  type="button"
                  class="ts-bouton ts-bouton--discret"
                  [attr.aria-label]="t('ecran.plans-d-intervention.lire-la-version', { numero: version.numero })"
                  (click)="lireLaVersion(lu, version.numero)"
                >
                  {{ t('ecran.plans-d-intervention.lire-cette-version') }}
                </button>
              </li>
            }
          </ol>
          </div>

          @if (lu.chronologie.length > 1) {
            <h3 id="titre-comparer">{{ t('ecran.plans-d-intervention.comparer-deux-versions') }}</h3>
            <form class="ts-formulaire" aria-labelledby="titre-comparer" (ngSubmit)="comparer(lu)">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="comparer-de">{{ t('ecran.plans-d-intervention.version-la-plus-ancienne') }}</label>
                <select id="comparer-de" class="ts-champ__controle" name="de" [(ngModel)]="de">
                  @for (version of lu.chronologie; track version.numero) {
                    <option [ngValue]="version.numero">{{ t('ecran.plans-d-intervention.version-3', { numero: version.numero }) }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="comparer-a">{{ t('ecran.plans-d-intervention.version-la-plus-recente') }}</label>
                <select id="comparer-a" class="ts-champ__controle" name="a" [(ngModel)]="a">
                  @for (version of lu.chronologie; track version.numero) {
                    <option [ngValue]="version.numero">{{ t('ecran.plans-d-intervention.version-3', { numero: version.numero }) }}</option>
                  }
                </select>
              </div>
              <div class="ts-formulaire__actions">
                <button type="submit" class="ts-bouton">{{ t('ecran.plans-d-intervention.comparer') }}</button>
              </div>
            </form>
          }

          @if (comparaison(); as resultat) {
            <h3 id="titre-comparaison" tabindex="-1">
              {{ t('ecran.plans-d-intervention.de-la-version-a-la-version', { numero: resultat.de.numero, numero2: resultat.a.numero }) }}
            </h3>
            @if (resultat.dateDEntreeEnVigueurChangee) {
              <p class="meta">
                {{ t('ecran.plans-d-intervention.date-d-entree-en-vigueur', { enVigueurLe: (resultat.de.enVigueurLe | date: 'mediumDate'), enVigueurLe2: (resultat.a.enVigueurLe | date: 'mediumDate') }) }}
              </p>
            }
            <ul class="changements">
              @for (changement of resultat.changements; track changement.element) {
                <li>
                  <span class="nature">{{ changement.natureEnClair }}</span> : {{ changement.objectif }}
                  @if (changement.ecarts.length > 0) {
                    <ul class="ecarts">
                      @for (ecart of changement.ecarts; track ecart.champ) {
                        <li>{{ t('ecran.plans-d-intervention.avant-apres', { ecart: ecart.libelle, valeur: valeur(ecart.avant), valeur2: valeur(ecart.apres) }) }}</li>
                      }
                    </ul>
                  }
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.plans-d-intervention.aucun-element-n-a-change-entre-ces-deux') }}</li>
              }
            </ul>
            @if ((resultat.inscriptions ?? []).length > 0) {
              <ul class="changements" [attr.aria-label]="t('ecran.plans-d-intervention.inscriptions-changees')">
                @for (changement of resultat.inscriptions; track changement.inscription) {
                  <li><span class="nature">{{ changement.natureEnClair }}</span> : {{ t('ecran.plans-d-intervention.inscription-changee', { rubrique: rubrique(lu.gabarit, changement.section), numero: changement.numero }) }}</li>
                }
              </ul>
            }
          }
        </div>
      </section>
      @if (lu.type.intersectoriel) {
        @if (choisi(); as usager) {
          <div id="partenaires-au-plan">
            <ts-partenaires-du-plan [usager]="usager.identifiant" [plan]="lu.identifiant" [peutRediger]="peutRediger()" />
          </div>
        }
      }
    }

    <!-- US-579 : la configuration des types et des gabarits est passée à l'administration; l'écran transversal y mène. -->
    @if (peutCibler() && !usagerDeLEspace()) {
      <p class="vers-la-configuration">
        {{ t('ecran.plans-d-intervention.configuration-dans-l-administration') }}
        <a routerLink="/parametrage/types-de-plan">{{ t('ecran.plans-d-intervention.configurer-les-types-de-plan') }}</a>
      </p>
    }

    <ng-template #editeur>
      <div class="grille">
        <div class="champ">
          <label for="plan-en-vigueur">{{ t('ecran.plans-d-intervention.date-d-entree-en-vigueur-2') }}</label>
          <input id="plan-en-vigueur" type="date" class="ts-champ__controle" name="enVigueurLe" required
                 [(ngModel)]="contenu.enVigueurLe" />
        </div>
      </div>
      @if (gabarit(); as gabaritSuivi) {
        <ts-registres-du-plan [gabarit]="gabaritSuivi" [inscriptions]="contenu.inscriptions ?? []"
                              [jour]="contenu.enVigueurLe" />
      }
      @if (avecElements()) {
      @for (element of contenu.elements; track $index; let i = $index) {
        <fieldset class="element">
          <legend>{{ t(element.cle ? 'ecran.plans-d-intervention.element' : 'ecran.plans-d-intervention.element-nouveau', { i: i + 1 }) }}</legend>
          <div class="grille">
            <div class="champ">
              <label [for]="'problematique-' + i">{{ champ('problematique', t('ecran.plans-d-intervention.problematique')) }}</label>
              <textarea [id]="'problematique-' + i" class="ts-champ__controle" [name]="'problematique-' + i" rows="2"
                        maxlength="1000" required [(ngModel)]="element.problematique"></textarea>
            </div>
            <div class="champ">
              <label [for]="'probleme-' + i">{{ t('ecran.plans-d-intervention.probleme-du-dossier-vise-facultatif') }}</label>
              <select [id]="'probleme-' + i" class="ts-champ__controle" [name]="'probleme-' + i"
                      [(ngModel)]="element.problemeDeSante">
                <option value="">{{ t('ecran.plans-d-intervention.aucun') }}</option>
                @for (probleme of problemes(); track probleme.identifiant) {
                  <option [value]="probleme.identifiant">{{ probleme.libelle }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label [for]="'objectif-' + i">{{ champ('objectif', t('ecran.plans-d-intervention.objectif')) }}</label>
              <textarea [id]="'objectif-' + i" class="ts-champ__controle" [name]="'objectif-' + i" rows="2"
                        maxlength="1000" required [(ngModel)]="element.objectif"></textarea>
            </div>
            <div class="champ">
              <label [for]="'moyens-' + i">{{ champ('moyens', t('ecran.plans-d-intervention.moyens-et-interventions')) }}</label>
              <textarea [id]="'moyens-' + i" class="ts-champ__controle" [name]="'moyens-' + i" rows="2"
                        maxlength="2000" required [(ngModel)]="element.moyens"></textarea>
            </div>
            <div class="champ">
              <label [for]="'echeance-' + i">{{ champ('echeance', t('ecran.plans-d-intervention.echeance-facultative')) }}</label>
              <input [id]="'echeance-' + i" type="date" class="ts-champ__controle" [name]="'echeance-' + i"
                     [(ngModel)]="element.echeance" />
            </div>
            <div class="champ">
              <label [for]="'attendu-' + i">{{ champ('resultat-attendu', t('ecran.plans-d-intervention.resultat-attendu-facultatif')) }}</label>
              <textarea [id]="'attendu-' + i" class="ts-champ__controle" [name]="'attendu-' + i" rows="2"
                        maxlength="1000" [(ngModel)]="element.resultatAttendu"></textarea>
            </div>
            <div class="champ">
              <label [for]="'etat-' + i">{{ t('ecran.plans-d-intervention.etat') }}</label>
              <select [id]="'etat-' + i" class="ts-champ__controle" [name]="'etat-' + i" [(ngModel)]="element.etat">
                @for (etat of etats; track etat) {
                  <option [value]="etat">{{ libelleEtat(etat) }}</option>
                }
              </select>
            </div>
            <div class="champ">
              <label [for]="'atteint-' + i">{{ t(element.etat === 'ATTEINT' ? 'ecran.plans-d-intervention.resultat-atteint' : 'ecran.plans-d-intervention.resultat-atteint-facultatif') }}</label>
              <textarea [id]="'atteint-' + i" class="ts-champ__controle" [name]="'atteint-' + i" rows="2"
                        maxlength="1000" [required]="element.etat === 'ATTEINT'"
                        [(ngModel)]="element.resultatAtteint"></textarea>
            </div>
            @if (element.etat === 'CESSE') {
              <div class="champ">
                <label [for]="'motif-cessation-' + i">{{ t('ecran.plans-d-intervention.motif-de-cessation') }}</label>
                <textarea [id]="'motif-cessation-' + i" class="ts-champ__controle" [name]="'motif-cessation-' + i"
                          rows="2" maxlength="500" required [(ngModel)]="element.motifDeCessation"></textarea>
              </div>
            }
          </div>
          <div>
            <p class="champ"><strong>{{ champ('responsables', t('ecran.plans-d-intervention.responsables')) }}</strong></p>
            <ul class="responsables">
              @for (responsable of element.responsables; track $index; let r = $index) {
                <li>
                  <span>{{ libelleNature(responsable.nature) }} : {{ responsable.libelle }}</span>
                  <button type="button" class="ts-bouton ts-bouton--discret"
                          [attr.aria-label]="t('ecran.plans-d-intervention.retirer-de-l-element', { responsable: responsable.libelle, i: i + 1 })"
                          (click)="retirerLeResponsable(element, r)">
                    {{ t('ecran.plans-d-intervention.retirer') }}
                  </button>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.plans-d-intervention.aucun-responsable-nomme') }}</li>
              }
            </ul>
            <div class="grille">
              <div class="champ">
                <label [for]="'nature-' + i">{{ t('ecran.plans-d-intervention.ajouter-sorte-de-responsable') }}</label>
                <select [id]="'nature-' + i" class="ts-champ__controle" [name]="'nature-' + i"
                        [(ngModel)]="ajout(i).nature">
                  <option value="INTERVENANT">{{ t('ecran.plans-d-intervention.intervenant') }}</option>
                  <option value="EQUIPE">{{ t('ecran.plans-d-intervention.equipe') }}</option>
                  <option value="PARTENAIRE">{{ t('ecran.plans-d-intervention.partenaire-hors-etablissement') }}</option>
                </select>
              </div>
              @if (ajout(i).nature === 'PARTENAIRE') {
                <div class="champ">
                  <label [for]="'partenaire-' + i">{{ t('ecran.plans-d-intervention.nom-du-partenaire') }}</label>
                  <input [id]="'partenaire-' + i" class="ts-champ__controle" [name]="'partenaire-' + i" maxlength="200"
                         [(ngModel)]="ajout(i).libelle" />
                </div>
              } @else if (ajout(i).nature === 'EQUIPE') {
                <div class="champ">
                  <label [for]="'responsable-' + i">{{ t('ecran.plans-d-intervention.equipe') }}</label>
                  <select [id]="'responsable-' + i" class="ts-champ__controle" [name]="'responsable-' + i"
                          [(ngModel)]="ajout(i).reference">
                    <option value="">—</option>
                    @for (option of options(ajout(i).nature); track option.reference) {
                      <option [value]="option.reference">{{ option.libelle }}</option>
                    }
                  </select>
                </div>
              } @else {
                <!-- US-635 : une personne se choisit dès trois caractères, parmi les intervenants possibles déjà lus. -->
                <ts-champ-autocompletion
                  class="champ"
                  [identifiant]="'responsable-' + i"
                  [nom]="'responsable-' + i"
                  [intitule]="t('ecran.plans-d-intervention.intervenant')"
                  [rechercher]="chercherUnIntervenant"
                  [valeur]="ajout(i).reference"
                  (valeurChange)="ajout(i).reference = $event"
                />
              }
            </div>
            <div class="actions">
              <button type="button" class="ts-bouton ts-bouton--discret"
                      [attr.aria-label]="t('ecran.plans-d-intervention.ajouter-le-responsable-a-l-element', { i: i + 1 })"
                      (click)="ajouterLeResponsable(element, i)">
                {{ t('ecran.plans-d-intervention.ajouter-le-responsable') }}
              </button>
              @if (!element.cle) {
                <button type="button" class="ts-bouton ts-bouton--discret"
                        [attr.aria-label]="t('ecran.plans-d-intervention.retirer-l-element-du-formulaire', { i: i + 1 })"
                        (click)="retirerLElement(i)">
                  {{ t('ecran.plans-d-intervention.retirer-cet-element') }}
                </button>
              }
            </div>
          </div>
        </fieldset>
      }
      <div class="actions">
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="ajouterUnElement()">{{ t('ecran.plans-d-intervention.ajouter-un-element') }}</button>
      </div>
      }
      @if (erreurDEnregistrement()) {
        <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDEnregistrement()">{{ erreurDEnregistrement() }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton">{{ t('ecran.plans-d-intervention.enregistrer') }}</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="mode.set(null)">{{ t('ecran.plans-d-intervention.annuler') }}</button>
      </div>
    </ng-template>
  `,
})
export class PlansDIntervention {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_PLANS_D_INTERVENTION, ...LIBELLES_SERVICE_PLANS_D_INTERVENTION, ...LIBELLES_REFUS_EN_CLAIR });
  private readonly service = inject(ServicePlansDIntervention);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly route = inject(ActivatedRoute);
  private readonly gabarits = inject(ServiceGabaritsDePlan);
  private readonly langue = inject(LibellesDeLInterface).langueServie;

  /** L'usager de l'espace, quand l'écran est l'onglet « Plans » de son espace (US-569); rien sur l'écran transversal. */
  readonly usagerDeLEspace = input<string>();

  protected readonly usagers = signal<readonly UsagerTrouve[]>([]);
  protected readonly choisi = signal<UsagerTrouve | null>(null);
  protected readonly plans = signal<readonly ResumeDuPlan[]>([]);
  protected readonly plan = signal<PlanLu | null>(null);
  protected readonly versionLue = signal<VersionLue | null>(null);
  protected readonly comparaison = signal<Comparaison | null>(null);
  protected readonly proposes = signal<readonly TypePropose[]>([]);
  /** Les types qu'une ouverture peut viser : ceux que la règle et le ciblage permettent. */
  protected readonly types = computed(() =>
    this.proposes().filter((examen) => examen.propose).map((examen) => examen.type));
  protected readonly nonProposes = computed(() => this.proposes().filter((examen) => !examen.propose));
  protected readonly contextes = signal<readonly ContexteDIntervention[]>([]);
  /** Les demandes de services de l'usager d'où le plan ouvert peut découler (critère 4.2, ADR-0124). */
  protected readonly demandesPossibles = signal<readonly DemandeDOrigine[]>([]);
  protected readonly erreurDEnregistrement = signal('');
  protected readonly problemes = signal<readonly ProblemeDuDossier[]>([]);
  protected readonly possibles = signal<ResponsablesPossibles>({ equipes: [], intervenants: [] });
  protected readonly mode = signal<'ouverture' | 'revision' | null>(null);
  /** Le gabarit que suit le plan en cours de saisie (ADR-0142) : celui du type à l'ouverture, celui du plan ensuite. */
  protected readonly gabarit = signal<GabaritDePlan | null>(null);
  /** La section des éléments du gabarit suivi, s'il en prévoit une. */
  private readonly sectionDesElements = computed(() =>
    this.gabarit()?.sections.find((section) => section.nature === 'ELEMENTS'));
  /** Sans gabarit, ou avec un gabarit qui en prévoit, le plan porte des éléments. */
  protected readonly avecElements = computed(() => !this.gabarit() || !!this.sectionDesElements());
  protected readonly annonce = signal('');
  protected readonly peutRediger = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.plans.rediger', 'ROLE_TS_INTERVENANT'),
  );
  protected readonly peutCibler = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.plans.configurer', 'ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly etats = ETATS;
  private readonly dernierePage = signal<Page<UsagerTrouve>>(pageVide());
  /** Dix usagers par page, chacune demandée au serveur (ADR-0205). */
  protected readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.chargerLesUsagers(rang));
  private ajouts: AjoutDeResponsable[] = [];

  protected terme = '';
  protected typeChoisi = '';
  protected contexteChoisi = '';
  protected demandeChoisie = '';
  protected titre = '';
  protected contenu: ContenuSaisi = { enVigueurLe: '', motif: '', elements: [] };
  protected de = 1;
  protected a = 1;

  /** Les sections affichées, dans l'ordre de la page : l'onglet « Plans » en fait ses liens d'ancrage (US-572). */
  readonly sectionsAffichees = computed<readonly SectionDesPlans[]>(() => {
    const lu = this.plan();
    if (!this.choisi()) {
      return [];
    }
    if (!lu) {
      return ['plans-de-l-usager'];
    }
    return [
      'plans-de-l-usager',
      'plan-affiche',
      ...(this.versionLue() ? ['signature-de-la-version', 'remise-du-plan'] as const : []),
      'chronologie-des-versions',
      ...(lu.type.intersectoriel ? ['partenaires-au-plan'] as const : []),
    ];
  });

  /**
   * Dans l'espace, l'usager est donné et le plan nommé par l'adresse (« …/plans?plan=p1 ») s'ouvre — un lien depuis
   * une demande de services (ADR-0124) y est renvoyé (US-572). Sur l'écran transversal, la recherche d'usager.
   */
  constructor() {
    const plan = this.route.snapshot.queryParamMap.get('plan');
    effect(() => {
      const deLEspace = this.usagerDeLEspace();
      untracked(() => void (deLEspace ? this.ouvrirDepuisLeLien(deLEspace, plan) : this.chargerLesUsagers(0)));
    });
  }

  protected bilan = (valeur: Parameters<typeof bilanEnClair>[0]) => bilanEnClair(valeur, this.t);
  protected valeur = valeurEnClair;
  protected libelleEtat = (valeur: Parameters<typeof etatEnClair>[0]) => etatEnClair(valeur, this.t);
  protected libelleNature = (valeur: Parameters<typeof natureEnClair>[0]) => natureEnClair(valeur, this.t);

  protected responsablesEnClair(responsables: readonly { natureEnClair: string; libelle: string }[]): string {
    return responsables.length === 0
      ? this.t('ecran.plans-d-intervention.aucun')
      : responsables.map((responsable) => `${responsable.natureEnClair} : ${responsable.libelle}`).join('; ');
  }

  /** Le gabarit suivi, en mots; « forme libre » sans gabarit. */
  protected gabaritEnClair(gabarit: GabaritDePlan | null): string {
    if (!gabarit) {
      return this.t('ecran.plans-d-intervention.forme-libre');
    }
    const libelle = selonLaLangue(this.langue(), gabarit.libelle, gabarit.libelleAnglais);
    return this.t(gabarit.aConfirmer ? 'ecran.plans-d-intervention.suit-le-gabarit-a-confirmer'
      : 'ecran.plans-d-intervention.suit-le-gabarit', { libelle, version: gabarit.version });
  }

  /** Le libellé d'un champ d'élément selon le gabarit en saisie, ou le libellé de l'écran. */
  protected champ(code: string, parDefaut: string): string {
    const champ = this.sectionDesElements()?.champs.find((candidat) => candidat.code === code);
    if (!champ) {
      return parDefaut;
    }
    const libelle = selonLaLangue(this.langue(), champ.libelle, champ.libelleAnglais);
    return champ.obligatoire ? libelle : this.t('ecran.plans-d-intervention.champ-facultatif', { libelle });
  }

  /** Le libellé d'un champ d'élément selon le gabarit d'un plan lu, ou le libellé de l'écran. */
  protected champDe(gabarit: GabaritDePlan | null | undefined, code: string, parDefaut: string): string {
    const champ = gabarit?.sections.find((section) => section.nature === 'ELEMENTS')?.champs
      .find((candidat) => candidat.code === code);
    return champ ? selonLaLangue(this.langue(), champ.libelle, champ.libelleAnglais) : parDefaut;
  }

  /** Le nom d'une rubrique du gabarit d'un plan lu, ou son code. */
  protected rubrique(gabarit: GabaritDePlan | null | undefined, code: string): string {
    const section = gabarit?.sections.find((candidate) => candidate.code === code);
    return section ? selonLaLangue(this.langue(), section.libelle, section.libelleAnglais) : code;
  }

  /**
   * Choisir un type lit le gabarit qu'il suit : ses rubriques s'ouvrent dans le formulaire; un gabarit sans éléments
   * les retire du formulaire, un gabarit qui en prévoit en propose un.
   */
  protected async changerDeType(type: string): Promise<void> {
    this.typeChoisi = type;
    let suivi: GabaritDePlan | null = null;
    try {
      suivi = type ? await this.gabarits.applicable(type) : null;
    } catch {
      // L'intercepteur a présenté la panne : le formulaire reste en forme libre, le serveur vérifiera.
    }
    this.gabarit.set(suivi);
    this.contenu.inscriptions = [];
    if (suivi && !this.avecElements()) {
      this.contenu.elements = [];
    } else if (this.contenu.elements.length === 0) {
      this.contenu.elements = [elementVierge()];
    }
    this.annonce.set(this.gabaritEnClair(suivi));
  }

  protected caracteresDuType(): string {
    const type = this.types().find((candidat) => candidat.identifiant === this.typeChoisi);
    if (!type) {
      return this.t('ecran.plans-d-intervention.le-type-dit-qui-repond-du-plan-et-qui-peut-y');
    }
    const regles = [
      type.interdisciplinaire ? this.t('ecran.plans-d-intervention.chaque-element-actif-nomme-un-responsable') : null,
      type.intersectoriel ? this.t('ecran.plans-d-intervention.peut-engager-des-partenaires-hors') : null,
      type.professionResponsable ? this.t('ecran.plans-d-intervention.profession-responsable-2', { professionResponsable: type.professionResponsable }) : null,
    ].filter((regle): regle is string => regle !== null);
    return regles.length > 0 ? this.t('ecran.plans-d-intervention.ce-type', { regles: regles.join('; ') }) : this.t('ecran.plans-d-intervention.ce-type-n-impose-pas-de-regle-particuliere');
  }

  protected ajout(index: number): AjoutDeResponsable {
    this.ajouts[index] ??= { nature: 'INTERVENANT', reference: '', libelle: '' };
    return this.ajouts[index];
  }

  /** Les intervenants possibles déjà lus, donc déjà bornés à l'établissement (US-635, ADR-0239). */
  protected readonly chercherUnIntervenant = (saisie: string): Promise<readonly Suggestion[]> =>
    Promise.resolve(suggererParmi(
      this.possibles().intervenants.map((option) => ({ valeur: option.reference, libelle: option.libelle, details: option.reference })),
      saisie,
    ));

  protected options(nature: NatureDuResponsable): readonly { reference: string; libelle: string }[] {
    return nature === 'EQUIPE' ? this.possibles().equipes : this.possibles().intervenants;
  }

  protected async rechercher(): Promise<void> {
    this.usagers.set([]);
    await this.chargerLesUsagers(0);
  }


  protected async choisir(usager: UsagerTrouve): Promise<void> {
    this.choisi.set(usager);
    this.fermer();
    await this.chargerLesPlans(usager);
    this.annonce.set(this.t('ecran.plans-d-intervention.plans-de-affiches', { nomAffichage: usager.nomAffichage }));
  }

  protected async lire(identifiant: string): Promise<void> {
    const usager = this.choisi();
    if (!usager) {
      return;
    }
    this.fermer();
    try {
      const lu = await this.service.plan(usager.identifiant, identifiant);
      this.ouvrirLePlan(lu);
      this.annonce.set(this.t('ecran.plans-d-intervention.plan-affiche', { lu: lu.titre }));
      this.focaliser('titre-plan');
    } catch {
      // L'intercepteur a présenté le refus; la liste reste affichée.
    }
  }

  protected async lireLaVersion(lu: PlanLu, numero: number): Promise<void> {
    const usager = this.choisi();
    if (!usager) {
      return;
    }
    try {
      this.versionLue.set(await this.service.version(usager.identifiant, lu.identifiant, numero));
      this.annonce.set(this.t('ecran.plans-d-intervention.version-affichee', { numero }));
      this.focaliser('titre-version');
    } catch {
      // L'intercepteur a présenté la panne.
    }
  }

  protected async comparer(lu: PlanLu): Promise<void> {
    const usager = this.choisi();
    if (!usager) {
      return;
    }
    const [de, a] = this.de < this.a ? [this.de, this.a] : [this.a, this.de];
    try {
      const resultat = await this.service.comparer(usager.identifiant, lu.identifiant, de, a);
      this.comparaison.set(resultat);
      this.annonce.set(this.t('ecran.plans-d-intervention.comparaison-de-la-version-a-la-version', { de, a, changements: resultat.changements.length }));
      this.focaliser('titre-comparaison');
    } catch {
      // Deux fois la même version : le serveur l'a refusé, l'intercepteur l'a dit.
    }
  }

  protected async preparerLOuverture(): Promise<void> {
    if (this.mode() === 'ouverture') {
      this.mode.set(null);
      return;
    }
    this.typeChoisi = '';
    this.contexteChoisi = '';
    this.demandeChoisie = '';
    this.titre = '';
    this.gabarit.set(null);
    this.contenu = { enVigueurLe: aujourdhui(), motif: '', elements: [elementVierge()], inscriptions: [] };
    this.ajouts = [];
    this.erreurDEnregistrement.set('');
    this.mode.set('ouverture');
    await this.chargerLesListes(true);
  }

  /** Un autre contexte d'intervention change les types proposés : la liste se relit. */
  protected async changerDeContexte(contexte: string): Promise<void> {
    this.contexteChoisi = contexte;
    this.typeChoisi = '';
    await this.chargerLesTypesProposes();
    this.annonce.set(this.t('ecran.plans-d-intervention.type-s-de-plan-propose-s-dans-ce-contexte', { types: this.types().length }));
  }

  protected async preparerLaRevision(lu: PlanLu): Promise<void> {
    if (this.mode() === 'revision') {
      this.mode.set(null);
      return;
    }
    const usager = this.choisi();
    if (!usager) {
      return;
    }
    try {
      const derniere = await this.service.version(usager.identifiant, lu.identifiant, lu.chronologie[0].numero);
      this.contenu = { enVigueurLe: aujourdhui(), motif: '', elements: elementsAReviser(derniere),
        inscriptions: inscriptionsAReviser(derniere.inscriptions) };
      this.gabarit.set(lu.gabarit ?? null);
    } catch {
      return;
    }
    this.ajouts = [];
    this.erreurDEnregistrement.set('');
    this.mode.set('revision');
    await this.chargerLesListes(false);
  }

  protected ajouterUnElement(): void {
    this.contenu.elements.push(elementVierge());
  }

  protected retirerLElement(index: number): void {
    this.contenu.elements.splice(index, 1);
    this.ajouts.splice(index, 1);
  }

  protected ajouterLeResponsable(element: ElementSaisi, index: number): void {
    const ajout = this.ajout(index);
    const libelle = ajout.nature === 'PARTENAIRE'
      ? ajout.libelle.trim()
      : this.options(ajout.nature).find((option) => option.reference === ajout.reference)?.libelle;
    if (!libelle) {
      this.annonce.set(this.t('ecran.plans-d-intervention.choisissez-ou-nommez-le-responsable-avant'));
      return;
    }
    element.responsables.push({ nature: ajout.nature, reference: ajout.reference, libelle });
    this.ajouts[index] = { nature: ajout.nature, reference: '', libelle: '' };
    this.annonce.set(this.t('ecran.plans-d-intervention.ajoute-a-l-element', { libelle, index: index + 1 }));
  }

  protected retirerLeResponsable(element: ElementSaisi, index: number): void {
    element.responsables.splice(index, 1);
  }

  protected async enregistrerLOuverture(): Promise<void> {
    const usager = this.choisi();
    if (!usager) {
      return;
    }
    try {
      const identifiant = await this.service.ouvrir(usager.identifiant, this.typeChoisi, this.titre, this.contenu,
        this.contexteChoisi, this.demandeChoisie);
      this.succes(this.t('ecran.plans-d-intervention.plan-ouvert-version-1-enregistree'));
      await this.chargerLesPlans(usager);
      await this.lire(identifiant);
    } catch (erreur) {
      // Type désactivé, réservé à d'autres champs d'exercice, hors ciblage, partenaire hors d'un PSI : le refus
      // se lit sous le formulaire, qui garde la saisie.
      this.erreurDEnregistrement.set(refusEnClair(erreur, this.t));
    }
  }

  protected async enregistrerLaRevision(lu: PlanLu): Promise<void> {
    const usager = this.choisi();
    if (!usager) {
      return;
    }
    try {
      const numero = await this.service.reviser(usager.identifiant, lu.identifiant, lu.chronologie[0].numero,
        this.contenu);
      this.succes(this.t('ecran.plans-d-intervention.version-enregistree', { numero }));
      await this.chargerLesPlans(usager);
      await this.lire(lu.identifiant);
    } catch (erreur) {
      // Version dépassée, élément retiré, rien de changé, type réservé : le refus dit quoi corriger.
      this.erreurDEnregistrement.set(refusEnClair(erreur, this.t));
    }
  }

  private succes(message: string): void {
    this.mode.set(null);
    this.erreurDEnregistrement.set('');
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private ouvrirLePlan(lu: PlanLu): void {
    this.plan.set(lu);
    this.versionLue.set(lu.courante);
    const numeros = lu.chronologie.map((version) => version.numero);
    this.a = numeros[0] ?? 1;
    this.de = numeros[1] ?? this.a;
  }

  private fermer(): void {
    this.mode.set(null);
    this.plan.set(null);
    this.versionLue.set(null);
    this.comparaison.set(null);
  }

  private focaliser(identifiant: string): void {
    setTimeout(() => document.getElementById(identifiant)?.focus());
  }

  /** Les listes du formulaire; à l'ouverture seulement, les contextes et les types proposés. */
  private async chargerLesListes(aLOuverture: boolean): Promise<void> {
    const usager = this.choisi();
    const [possibles, problemes, contextes, demandes] = await Promise.allSettled([
      this.service.responsables(),
      usager ? this.service.problemes(usager.identifiant) : Promise.resolve([]),
      aLOuverture ? this.service.contextes() : Promise.resolve([]),
      aLOuverture && usager ? this.service.demandesPossibles(usager.identifiant) : Promise.resolve([]),
      aLOuverture ? this.chargerLesTypesProposes() : Promise.resolve(),
    ]);
    this.possibles.set(possibles.status === 'fulfilled' ? possibles.value : { equipes: [], intervenants: [] });
    this.problemes.set(problemes.status === 'fulfilled' ? problemes.value.filter((probleme) => probleme.actif) : []);
    this.contextes.set(contextes.status === 'fulfilled' ? contextes.value : []);
    this.demandesPossibles.set(demandes.status === 'fulfilled' ? demandes.value : []);
  }

  /** Les types examinés pour l'usager choisi, dans le contexte déclaré; aucun si la lecture échoue. */
  private async chargerLesTypesProposes(): Promise<void> {
    const usager = this.choisi();
    try {
      this.proposes.set(usager ? await this.service.typesProposes(usager.identifiant, this.contexteChoisi) : []);
    } catch {
      this.proposes.set([]);
    }
  }

  /** L'usager de l'espace, puis le plan si l'adresse en nomme un; un usager hors de portée ne montre aucun plan. */
  private async ouvrirDepuisLeLien(identifiant: string, plan: string | null): Promise<void> {
    try {
      await this.choisir(await this.service.usager(identifiant));
    } catch {
      // L'intercepteur a présenté le refus : usager introuvable ou hors de portée.
      return;
    }
    if (plan) {
      await this.lire(plan);
    }
  }

  private async chargerLesUsagers(rang: number): Promise<void> {
    try {
      const page = await this.service.usagers(this.terme, rang);
      this.dernierePage.set(page);
      this.usagers.set(page.elements);
    } catch {
      // L'intercepteur a présenté la panne; la page montrée reste.
    }
  }

  private async chargerLesPlans(usager: UsagerTrouve): Promise<void> {
    try {
      this.plans.set(await this.service.plans(usager.identifiant));
    } catch {
      this.plans.set([]);
    }
  }
}

/** Aujourd'hui, au format des champs de date, à l'heure du poste. */
function aujourdhui(): string {
  const maintenant = new Date();
  const mois = String(maintenant.getMonth() + 1).padStart(2, '0');
  const jour = String(maintenant.getDate()).padStart(2, '0');
  return `${maintenant.getFullYear()}-${mois}-${jour}`;
}

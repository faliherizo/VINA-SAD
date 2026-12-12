import { DateRegionale } from '../../noyau/formats-regionaux';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';

import { Dialogue } from '../../partage/dialogue';
import { Pagination } from '../../partage/pagination';
import { SelecteurUsager } from '../../partage/selecteur-usager';
import { ChampAutocompletion } from '../../partage/champ-autocompletion';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import {
  ETATS_TACHE,
  EtatTache,
  ServiceTaches,
  VueHistorique,
  VueTache,
  VueTransition,
} from './service-taches';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { erreurDOuverture } from './saisie-d-ouverture';
import { erreurDeSaisie, momentLocal } from './saisie-de-realisation';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_TACHES } from './libelles-taches';
import { LIBELLES_SERVICE_TACHES } from './libelles-service-taches';
import { LIBELLES_SAISIE_D_OUVERTURE } from './libelles-saisie-d-ouverture';
import { LIBELLES_SAISIE_DE_REALISATION } from './libelles-saisie-de-realisation';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { ChampDeSaisie, SaisieDansLeFlux, ValeursSaisies } from '../../partage/saisie-dans-le-flux';

/**
 * File des tâches de suivi — section 8 de l'avis (lot G).
 *
 * <p>Deux partis pris de conception :
 *
 * <ul>
 *   <li>l'écran <strong>ouvre par défaut sur ce qui reste à faire</strong>, pas sur l'historique
 *       complet. Une file qui commence par les tâches closes se lit comme une archive, et cesse
 *       d'être consultée ;</li>
 *   <li>le <strong>retard est signalé sur la ligne</strong>, non déduit d'une date à comparer
 *       mentalement. C'est la seule information qui doit sauter aux yeux dans une liste longue.</li>
 * </ul>
 */
@Component({
  selector: 'ts-taches',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, SelecteurUsager, ChampAutocompletion, TuileIndicateur, Pagination, DateRegionale, RouterLink, Dialogue, SaisieDansLeFlux],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.taches.taches-de-suivi') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.taches.ce-qui-reste-a-faire-pour-la-cohorte-du-plus') }}
        </p>
      </div>

      @if (service.compteurs(); as compteurs) {
        <div class="indicateurs">
          <ts-tuile-indicateur [intitule]="t('ecran.taches.ouvertes')" [valeur]="compteurs.ouvertes" />
          <ts-tuile-indicateur
            [intitule]="t('ecran.taches.a-voir')"
            [valeur]="compteurs.aVoir ?? 0"
            [precision]="t('ecran.taches.jamais-ouvertes')"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.taches.en-retard')"
            [valeur]="compteurs.enRetard"
            [precision]="t('ecran.taches.echeance-depassee')"
            [saillante]="compteurs.enRetard > 0"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.taches.achevees')"
            [valeur]="compteurs.faitesTrenteJours"
            [precision]="t('ecran.taches.30-derniers-jours')"
          />
        </div>
      }
    </section>

    <section class="barre-outils" [attr.aria-label]="t('ecran.taches.filtres-des-taches')">
      <div class="groupe" role="group" [attr.aria-label]="t('ecran.taches.filtrer-par-etat')" (focusin)="rapprocherLaPuce($event)">
        @for (option of etats; track option.libelle) {
          <button
            type="button"
            class="ts-bouton ts-bouton--compact"
            [attr.aria-pressed]="service.etat() === option.code"
            (click)="service.filtrerParEtat(option.code)"
          >
            {{ option.libelle }}
          </button>
        }
      </div>

      <button
        type="button"
        class="ts-bouton ts-bouton--compact"
        [attr.aria-pressed]="service.enRetardSeulement()"
        (click)="service.basculerLeRetard()"
      >
        {{ t('ecran.taches.en-retard-seulement') }}
      </button>

      <button
        type="button"
        class="ts-bouton ts-bouton--principal"
        [attr.aria-expanded]="formulaireOuvert()"
        aria-controls="formulaire-tache"
        (click)="basculerLeFormulaire()"
      >
        {{ t('ecran.taches.ouvrir-une-tache') }}
      </button>
    </section>

    @if (formulaireOuvert()) {
      <section id="formulaire-tache" class="ts-carte ts-carte--d-un-tenant formulaire" [attr.aria-label]="t('ecran.taches.ouverture-d-une-tache')">
        <h2>{{ t('ecran.taches.nouvelle-tache') }}</h2>
        <div class="formulaire__champs">
          <!-- Recherche, et non saisie d'un identifiant : demander de taper trente-six caractères
               garantissait une demande invalide, que le serveur ne pouvait même pas lire — « 400 »
               sans explication, et la tâche jamais ouverte. -->
          <ts-selecteur-usager [(usager)]="usagerChoisi" />
          <p class="formulaire__note">
            {{ t('ecran.taches.la-tache-revient-a-l-equipe-responsable') }}
          </p>

          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.taches.ce-qu-il-y-a-a-faire') }}</span>
            <input #libelle type="text" class="ts-champ__controle" autocomplete="off" required
                   [attr.aria-invalid]="erreurDOuverture() ? true : null" />
          </label>

          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.taches.echeance') }}</span>
            <input #echeance type="date" class="ts-champ__controle" required
                   [attr.aria-invalid]="erreurDOuverture() ? true : null" />
          </label>
        </div>

        @if (erreurDOuverture(); as erreur) {
          <p class="realisation__erreur" role="alert" [tsRefusDuServeur]="erreur">{{ erreur }}</p>
        }

        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="basculerLeFormulaire()">{{ t('ecran.taches.annuler') }}</button>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            [disabled]="usagerChoisi().length === 0"
            (click)="ouvrir(libelle, echeance)"
          >
            {{ t('ecran.taches.ouvrir-la-tache') }}
          </button>
        </div>
      </section>
    }

    @if (achevement(); as encours) {
      <!--
        Devis 5.7 : la réalisation se documente dans le flux de la page, au-dessus de la file, comme
        l'ouverture d'une tâche — jamais dans un panneau qui recouvrirait la ligne qu'on achève.
      -->
      <section
        id="realisation-tache"
        class="ts-carte ts-carte--d-un-tenant formulaire"
        aria-labelledby="titre-realisation"
      >
        <h2 id="titre-realisation" tabindex="-1">{{ t('ecran.taches.documenter-la-realisation') }}</h2>
        <p class="formulaire__note">
          {{ t('ecran.taches.la-note-est-consignee-a-l-historique', { tache: encours.tache.libelle, nomUsager: encours.tache.nomUsager }) }}
        </p>
        <form class="formulaire__champs realisation" (submit)="achever($event)" novalidate>
          <label class="ts-champ realisation__constat">
            <span class="ts-champ__intitule">{{ t('ecran.taches.constat-obligatoire') }}</span>
            <textarea
              id="constat-realisation"
              class="ts-champ__controle"
              name="constat"
              rows="3"
              maxlength="2000"
              required
              aria-describedby="aide-constat-realisation"
              [attr.aria-invalid]="erreurDeRealisation() ? true : null"
              [value]="constat()"
              (input)="changerLeConstat($event)"
            ></textarea>
          </label>
          <p id="aide-constat-realisation" class="realisation__aide">
            {{ t('ecran.taches.ce-qui-a-ete-fait-ou-constate-en-2000') }}
          </p>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.taches.duree-reelle-en-minutes-facultative') }}</span>
            <input
              id="duree-realisation"
              class="ts-champ__controle"
              name="duree"
              type="number"
              inputmode="numeric"
              min="1"
              max="1440"
              step="1"
              [value]="duree()"
              (input)="changerLaDuree($event)"
            />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.taches.realisee-le-heure-de-l-etablissement') }}</span>
            <input
              id="moment-realisation"
              class="ts-champ__controle"
              name="realiseeLe"
              type="datetime-local"
              required
              [max]="maintenantLocal()"
              [value]="moment()"
              (input)="changerLeMoment($event)"
            />
          </label>
          @if (erreurDeRealisation(); as erreur) {
            <p id="erreur-realisation" class="realisation__erreur" role="alert" [tsRefusDuServeur]="erreur">{{ erreur }}</p>
          }
          <div class="formulaire__actions realisation__actions">
            <button type="button" class="ts-bouton" (click)="fermerLAchevement()">{{ t('ecran.taches.annuler') }}</button>
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="envoiEnCours()">
              {{ t('ecran.taches.et-consigner', { transition: encours.transition.libelle }) }}
            </button>
          </div>
        </form>
      </section>
    }

    <section [attr.aria-label]="t('ecran.taches.file-des-taches')">
      @if (service.enChargement() && service.elements().length === 0) {
        @for (rang of squelettes; track rang) {
          <div class="ts-squelette squelette-ligne"></div>
        }
      } @else if (service.elements().length === 0) {
        <div class="ts-carte ts-etat-vide">
          <strong>{{ t('ecran.taches.aucune-tache') }}</strong>
          <span>{{ t('ecran.taches.rien-ne-correspond-aux-criteres-appliques') }}</span>
        </div>
      } @else {
        <div class="ts-carte">
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                {{ t('ecran.taches.taches-de-suivi-lignes-chargees', { nombreCharges: service.nombreCharges(), total: service.total() }) }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.taches.tache') }}</th>
                  <th scope="col">{{ t('ecran.taches.personne-concernee') }}</th>
                  <th scope="col">{{ t('ecran.taches.echeance') }}</th>
                  <th scope="col">{{ t('ecran.taches.porteur') }}</th>
                  <th scope="col">{{ t('ecran.taches.origine') }}</th>
                  <th scope="col">{{ t('ecran.taches.etat') }}</th>
                  <th scope="col">
                    <span class="ts-lecteur-ecran">{{ t('ecran.taches.actions') }}</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                @for (tache of service.elements(); track tache.identifiant) {
                  <tr [class.en-retard]="tache.enRetard">
                    <td>
                      {{ tache.libelle }}
                      <!-- US-632 : écrit, non seulement coloré; il disparaît dès que la personne ouvre la tâche. -->
                      @if (tache.aVoir) {
                        <span class="ts-badge ts-badge--information">{{ t('ecran.taches.a-voir-jamais-ouverte') }}</span>
                      }
                      @if (tache.motifDeCloture) {
                        <span class="motif">{{ t('ecran.taches.motif', { motifDeCloture: tache.motifDeCloture }) }}</span>
                      }
                    </td>
                    <td>
                      <!--
                        Qui, et où intervenir.
                        La file disait quoi faire et pour quand, jamais pour qui : il fallait ouvrir
                        chaque tâche pour savoir laquelle pressait. Le lien conduit là où le geste
                        se pose — le dossier de télésuivi, sauf pour une tâche née d'une lecture,
                        qui appelle l'aide à l'interprétation.
                        Il n'est offert qu'à qui peut l'ouvrir : un agent d'inscription ou un
                        magasinier voit la file, non les dossiers, et un lien refusé se lirait comme
                        une panne.
                      -->
                      @if (peutOuvrirLeDossier()) {
                        <a [routerLink]="destination(tache)" [fragment]="ancre(tache)">
                          {{ tache.nomUsager }}
                        </a>
                      } @else {
                        {{ tache.nomUsager }}
                      }
                    </td>
                    <td>
                      {{ tache.echeance | date: 'mediumDate' }}
                      @if (tache.enRetard) {
                        <span class="ts-badge ts-badge--urgente">{{ t('ecran.taches.en-retard') }}</span>
                      }
                    </td>
                    <td class="ts-chiffres identifiant">
                      {{ tache.assigneA ?? (t(tache.equipeAssignee ? 'ecran.taches.equipe' : 'ecran.taches.texte')) }}
                    </td>
                    <td>{{ tache.libelleOrigine }}</td>
                    <td>
                      <span class="ts-badge" [class]="classeEtat(tache.etat)">
                        {{ tache.libelleEtat }}
                      </span>
                    </td>
                    <td class="actions">
                      <!--
                        Les actions viennent du cycle de vie de l'établissement (DYN-08) : le serveur
                        ne propose que les transitions permises à cette personne, depuis cet état.
                      -->
                      @for (transition of tache.transitions; track transition.code) {
                        <button
                          #declencheurTransition
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          [attr.aria-controls]="transition.realisationExigee ? 'realisation-tache' : null"
                          [attr.aria-expanded]="
                            transition.realisationExigee
                              ? estEnCoursDAchevement(tache)
                              : transition.motifExige
                                ? motifDemandePour(tache)?.code === transition.code
                                : null
                          "
                          (click)="transiter(tache, transition, declencheurTransition)"
                        >
                          {{ transition.libelle
                          }}{{ transition.motifExige || transition.realisationExigee ? '…' : ''
                          }}<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span>
                        </button>
                      }
                      <!--
                        Une saisie de terrain en conflit (critère 6.9, ADR-0084) se réconcilie sur son
                        propre écran : la décision qu'on y prend achève la tâche.
                      -->
                      @if (tache.origine === 'SYNCHRONISATION' && peutReconcilier()) {
                        <a
                          class="ts-bouton ts-bouton--compact"
                          [routerLink]="['/taches', tache.identifiant, 'reconciliation']"
                          >{{ t('ecran.taches.reconcilier-la-saisie') }}<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span></a
                        >
                      }
                      <!--
                        L'historique est offert sur toute ligne, close comprise : c'est sur une
                        tâche close qu'on se demande le plus souvent qui l'a fait avancer, et pourquoi.
                      -->
                      <button
                        type="button"
                        class="ts-bouton ts-bouton--compact"
                        aria-haspopup="dialog"
                        [id]="'historique-' + tache.identifiant"
                        (click)="ouvrirLHistorique(tache)"
                      >
                        {{ t('ecran.taches.historique') }}<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span>
                      </button>
                      @if (tache.etat === 'A_FAIRE' || tache.etat === 'EN_COURS') {
                        <!--
                          La réassignation manquait, et son absence se contournait mal : une tâche
                          confiée à quelqu'un d'absent restait à son nom, ou se fermait pour être
                          rouverte au nom d'un autre — ce qui efface du même coup son historique et
                          son échéance d'origine.
                        -->
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="basculerLaReassignation(tache.identifiant)"
                        >
                          {{ t('ecran.taches.reassigner') }}<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span>
                        </button>
                      }
                    </td>
                  </tr>
                  <!-- Le motif d'une transition se saisit sous la ligne de la tâche, dans le flux (ADR-0146). -->
                  @if (motifDemandePour(tache); as transition) {
                    <tr class="saisie-du-motif">
                      <td colspan="7">
                        <ts-saisie-dans-le-flux
                          [identifiant]="'motif-' + tache.identifiant"
                          [titre]="t('ecran.taches.transition-de-la-tache', { transition: transition.libelle, tache: tache.libelle })"
                          [champs]="champsDuMotif()"
                          [confirmer]="transition.libelle"
                          [enCours]="envoiDuMotif()"
                          [origine]="origineDuMotif"
                          [repli]="'#historique-' + tache.identifiant"
                          (confirme)="transiterAvecMotif(tache, transition, $event)"
                          (annule)="motifDemande.set(null)"
                        />
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>

            <!--
      Réassigner quittait le tableau en y insérant une ligne : la file se décalait sous les yeux
      de la personne au moment même où elle désignait quelqu'un.
    -->
            <ts-dialogue
              [titre]="t('ecran.taches.reassigner-la-tache')"
              [ouvert]="reassignationOuverte() !== null"
              (ferme)="fermerLaReassignation()"
            >
              @if (tacheAReassigner(); as tache) {
                <p class="dialogue__contexte">{{ tache.libelle }} — {{ tache.nomUsager }}</p>
                <!--
                  Devis 2.7, 5.5 : la réassignation est consignée à l'historique de la tâche, avec
                  son motif. Qu'il soit exigé ou non est une règle de l'établissement, que la file
                  transmet ; le champ le dit en toutes lettres, et non par un astérisque seul.
                -->
                <form class="reassignation__forme" (submit)="reassigner($event, tache)">
                  <ts-champ-autocompletion
                    identifiant="qui-reassignation"
                    nom="assigneA"
                    [intitule]="t('ecran.taches.confier')"
                    [indication]="t('ecran.taches.identifiant-de-la-personne')"
                    [requis]="true"
                    [rechercher]="chercherDesPorteurs"
                    [valeur]="destinataire()"
                    (valeurChange)="destinataireSaisi.set($event)"
                  />
                  <label class="ts-champ reassignation__motif">
                    <span class="ts-champ__intitule">
                      {{ t(tache.motifDeReassignationExige ? 'ecran.taches.motif-obligatoire' : 'ecran.taches.motif-facultatif') }}
                    </span>
                    <textarea
                      id="motif-reassignation"
                      class="ts-champ__controle"
                      name="motif"
                      rows="2"
                      maxlength="512"
                      aria-describedby="aide-motif-reassignation"
                      [required]="tache.motifDeReassignationExige"
                      [value]="motifSaisi()"
                      (input)="changerLeMotif($event)"
                    ></textarea>
                  </label>
                  <p id="aide-motif-reassignation" class="reassignation__aide">
                    {{ t('ecran.taches.le-motif-est-consigne-a-l-historique') }}
                  </p>
                  <button
                    type="submit"
                    class="ts-bouton ts-bouton--principal"
                    [disabled]="!reassignationPrete(tache)"
                  >
                    {{ t('ecran.taches.reassigner-2') }}
                  </button>
                </form>
              }
            </ts-dialogue>
          </div>

            <!--
              Un dialogue plutôt qu'une ligne dépliée sous la tâche : l'historique peut compter
              dix pas, et la file ne doit pas se décaler sous les yeux de la personne.
            -->
            <ts-dialogue
              [titre]="t('ecran.taches.historique-de-la-tache')"
              [ouvert]="tacheDeLHistorique() !== null"
              (ferme)="fermerLHistorique()"
            >
              @if (tacheDeLHistorique(); as tache) {
                <p class="dialogue__contexte">{{ tache.libelle }} — {{ tache.nomUsager }}</p>
                @switch (etatDeLHistorique()) {
                  @case ('chargement') {
                    <p role="status">{{ t('ecran.taches.chargement-de-l-historique') }}</p>
                  }
                  @case ('echec') {
                    <p role="alert">
                      {{ t('ecran.taches.l-historique-n-a-pas-pu-etre-lu-refermez-puis') }}
                    </p>
                  }
                  @default {
                    @if (historique(); as lu) {
                      @if (!lu.complet) {
                        <!--
                          Une tâche ouverte avant la conservation de l'historique n'en a que le
                          début : le taire laisserait croire qu'elle a été close sans étape.
                        -->
                        <p class="historique__lacune">
                          {{ t('ecran.taches.historique-partiel-les-actions-faites-avant') }}
                        </p>
                      }
                      @if (lu.transitions.length === 0) {
                        <p>{{ t('ecran.taches.aucune-action-conservee-pour-cette-tache') }}</p>
                      } @else {
                        <ol class="historique">
                          @for (etape of lu.transitions; track $index) {
                            <li class="historique__etape">
                              <p class="historique__action">
                                @switch (etape.nature) {
                                  @case ('REASSIGNATION') {
                                    <!-- Le porteur change, non l'état : l'étape dit de qui à qui. -->
                                    <strong>{{ t('ecran.taches.reassignation') }}</strong>
                                    <span class="historique__etats">
                                      {{ porteur(etape.intervenantAvant) }}
                                      <span aria-hidden="true">→</span
                                      ><span class="ts-lecteur-ecran"> {{ t('ecran.taches.confiee') }} </span>
                                      {{ porteur(etape.intervenantApres) }}
                                    </span>
                                  }
                                  @default {
                                    <strong>{{ etape.libelleTransition ?? t('ecran.taches.ouverture') }}</strong>
                                    <span class="historique__etats">
                                      @if (etape.libelleDe) {
                                        {{ etape.libelleDe }}
                                        <span aria-hidden="true">→</span
                                        ><span class="ts-lecteur-ecran"> {{ t('ecran.taches.vers') }} </span>
                                      }
                                      {{ etape.libelleVers }}
                                    </span>
                                  }
                                }
                              </p>
                              <p class="historique__circonstances">
                                <time [attr.datetime]="etape.survenueA">{{
                                  etape.survenueA | date: 'medium'
                                }}</time>
                                — {{ etape.auteur }}
                              </p>
                              @if (etape.motif) {
                                <p class="historique__motif">{{ t('ecran.taches.motif-2', { motif: etape.motif }) }}</p>
                              }
                              @if (etape.realisation; as realisation) {
                                <!-- Devis 5.7 : la note de réalisation, à l'heure de l'établissement. -->
                                <div class="historique__realisation">
                                  <p>
                                    <strong>{{ t('ecran.taches.realisation') }}</strong> {{ t('ecran.taches.le') }}
                                    <time [attr.datetime]="realisation.realiseeA">{{
                                      realisation.realiseeLe | date: 'medium'
                                    }}</time>
                                    @if (realisation.dureeEnMinutes) {
                                      {{ t('ecran.taches.duree-reelle-min', { dureeEnMinutes: realisation.dureeEnMinutes }) }}
                                    }
                                  </p>
                                  <p>{{ t('ecran.taches.constat', { constat: realisation.constat }) }}</p>
                                </div>
                              }
                            </li>
                          }
                        </ol>
                      }
                    }
                  }
                }
              }
            </ts-dialogue>

          <ts-pagination [pagination]="service.pages" [objet]="t('ecran.taches.file-des-taches')" />
        </div>
      }
    </section>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    /* Chaque section doit pouvoir descendre sous la largeur de son contenu. Un enfant de conteneur
       flexible a « min-width: auto » par défaut : la section s'élargissait donc jusqu'à la table,
       et le cadre défilant intérieur ne servait à rien puisqu'il n'avait rien à contenir. */
    :host > * {
      min-width: 0;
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
    }

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .barre-outils {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    .groupe {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .barre-outils .ts-bouton--principal {
      margin-left: auto;
    }

    /*
     * Fenêtre compacte (ADR-0195) : les quatre compteurs tiennent en deux bandes de deux (US-632); les puces d'état restent sur une
     * rangée qui défile latéralement au lieu de s'enrouler, et « Ouvrir une tâche » prend la largeur. Chaque puce
     * est un bouton : le focus la ramène dans la vue, et le défilement reste atteignable au clavier.
     */
    @media (max-width: 37.4999rem) {
      .indicateurs {
        display: grid;
        grid-template-columns: repeat(2, minmax(0, 1fr));
        gap: var(--ts-espace-2);
      }

      .groupe {
        flex-basis: 100%;
        flex-wrap: nowrap;
        overflow-x: auto;
        scrollbar-width: none;
        scroll-padding-inline: var(--ts-espace-4);
        margin-inline: calc(-1 * var(--ts-espace-4));
        /* L'anneau de focus (2 px, décalé de 2) dépasse le bouton de 4 px : le cadre défilant lui réserve 6 px. */
        padding: 6px var(--ts-espace-4);
        margin-block: -4px;
      }

      .groupe .ts-bouton {
        flex: none;
      }

      .barre-outils .ts-bouton--principal {
        flex-basis: 100%;
        justify-content: center;
        margin-left: 0;
      }
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .formulaire h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .formulaire__note {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .formulaire__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-4);
    }

    .formulaire__actions {
      display: flex;
      justify-content: flex-end;
      gap: var(--ts-espace-3);
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5);
      min-width: 0;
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
      container-type: inline-size;
    }

    /*
     * La saisie ouverte sous une ligne reste dans la partie visible du tableau qui défile : sur téléphone, le
     * tableau est plus large que l'écran, et le champ s'étendait sous le bord, son anneau de focus rogné.
     */
    .saisie-du-motif ts-saisie-dans-le-flux {
      position: sticky;
      left: var(--ts-espace-3);
      max-width: calc(100cqi - 2 * var(--ts-espace-3));
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th,
    td {
      padding: var(--ts-espace-3);
      text-align: left;
      border-bottom: 1px solid var(--ts-bordure);
      vertical-align: top;
    }

    tr.en-retard td:first-child {
      border-left: 3px solid var(--ts-urgente);
      padding-left: calc(var(--ts-espace-3) - 3px);
    }

    .motif,
    /*
     * Pas de « display: block » ici : la règle porte sur une cellule de tableau.
     *
     * Le lui appliquer la sort de la disposition tabulaire — elle cesse d'appartenir à sa rangée et
     * se dessine en boîte autonome, avec sa propre largeur et son propre filet. C'est ce trait
     * court sous « Équipe », qui n'appartenait à aucune bordure de rangée.
     */
    .identifiant {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .reassignation__forme {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3) 0;
    }

    .reassignation__forme .ts-champ {
      flex: 1 1 18rem;
      min-width: 0;
    }

    /* Le motif prend toute la largeur : une phrase ne tient pas dans un demi-champ. */
    .reassignation__forme .reassignation__motif {
      flex-basis: 100%;
    }

    .reassignation__aide {
      flex-basis: 100%;
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .historique {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    /* Un filet à gauche marque la suite des pas, sans dépendre de la couleur : l'ordre se lit déjà
       dans la liste numérotée que la technologie d'assistance annonce. */
    .historique__etape {
      padding-left: var(--ts-espace-3);
      border-left: 2px solid var(--ts-bordure);
      min-width: 0;
    }

    .historique__etape p {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .historique__action {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .historique__circonstances {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .historique__lacune {
      margin: 0 0 var(--ts-espace-3);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-left: 3px solid var(--ts-vigilance);
    }

    /* Le constat et le message d'erreur prennent toute la largeur : une phrase ne tient pas dans un
       demi-champ. */
    .realisation__constat,
    .realisation__aide,
    .realisation__erreur,
    .realisation__actions {
      grid-column: 1 / -1;
    }

    .realisation__aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .realisation__erreur {
      margin: 0;
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-left: 3px solid var(--ts-urgente);
      overflow-wrap: anywhere;
    }

    .historique__realisation {
      margin-top: var(--ts-espace-2);
      padding-left: var(--ts-espace-3);
      border-left: 2px solid var(--ts-succes);
    }

    .squelette-ligne {
      height: 3rem;
      margin-bottom: var(--ts-espace-2);
    }
  `,
})
export class Taches implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_TACHES, ...LIBELLES_SERVICE_TACHES, ...LIBELLES_SAISIE_D_OUVERTURE, ...LIBELLES_SAISIE_DE_REALISATION });
  protected readonly service = inject(ServiceTaches);
  private readonly contexte = inject(ContexteUtilisateur);

  /**
   * Le dossier n'est offert qu'à qui peut l'ouvrir.
   *
   * <p>La file est ouverte à l'inscription et au magasin, qui y suivent leurs propres tâches ; les
   * dossiers, non. Leur proposer le lien produirait le défaut que la plateforme s'interdit :
   * offrir ce que le serveur refusera.
   */
  protected peutOuvrirLeDossier(): boolean {
    return this.contexte.possedeUnDes('ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE');
  }

  /** La réconciliation d'une saisie de terrain n'est offerte qu'à qui peut la faire (ADR-0084). */
  protected peutReconcilier(): boolean {
    return this.contexte.possedeLaPermission(
      'terrain.saisies.reconcilier',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_PILOTAGE',
    );
  }

  /** Là où le geste se pose, selon ce qui a fait naître la tâche. */
  protected destination(tache: VueTache): readonly string[] {
    return tache.origine === 'INTERPRETATION'
      ? ['/usagers', tache.usager, 'sante']
      : ['/usagers', tache.usager];
  }

  /** Une tâche retenue d'une lecture ouvre le dossier à l'endroit de cette lecture. */
  protected ancre(tache: VueTache): string | undefined {
    return tache.origine === 'INTERPRETATION' ? 'interpretation' : undefined;
  }
  protected readonly etats = ETATS_TACHE(this.t);
  protected readonly squelettes = [0, 1, 2, 3, 4];

  private readonly formulaire = signal(false);
  protected readonly formulaireOuvert = this.formulaire.asReadonly();

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  /** Ce qui empêche d'ouvrir la tâche, dit à côté de la saisie (Devis 5.7); `null` tant que rien n'est refusé. */
  protected readonly erreurDOuverture = signal<string | null>(null);

  /**
   * Ramène la puce focalisée dans la rangée défilante, anneau de focus compris (2.4.11) : le défilement natif du focus
   * s'arrête au bord du bouton et ignore « scroll-padding », ce qui rognait l'anneau de la dernière puce.
   */
  protected rapprocherLaPuce(evenement: FocusEvent): void {
    (evenement.target as HTMLElement).scrollIntoView({ block: 'nearest', inline: 'nearest' });
  }

  protected basculerLeFormulaire(): void {
    this.erreurDOuverture.set(null);
    this.formulaire.update((ouvert) => !ouvert);
  }

  /** Usager retenu dans le sélecteur ; vide tant qu'aucun n'est choisi. */
  protected readonly usagerChoisi = signal('');

  protected async ouvrir(libelle: HTMLInputElement, echeance: HTMLInputElement): Promise<void> {
    const usager = this.usagerChoisi();
    const erreur = erreurDOuverture(libelle.value, echeance.value, this.t);
    this.erreurDOuverture.set(erreur);
    if (!usager || erreur) {
      return;
    }

    // Le champ de date rend une date seule ; l'échéance est portée à la fin de la journée, sans
    // quoi une tâche créée pour aujourd'hui serait en retard dès sa création.
    const echeanceInstant = new Date(`${echeance.value}T23:59:00`).toISOString();

    if (await this.service.ouvrir(usager, libelle.value.trim(), echeanceInstant)) {
      this.usagerChoisi.set('');
      libelle.value = '';
      echeance.value = '';
      this.formulaire.set(false);
    }
  }
  private readonly reassignationEnCours = signal<string | null>(null);

  /**
   * Ce que vise le dialogue, relu dans la liste plutôt que recopié à l'ouverture.
   *
   * <p>La liste se rafraîchit ; un instantané pris à l'ouverture montrerait un état périmé. Si
   * la tâche en disparaît — quelqu'un d'autre s'en est chargé — le dialogue se vide plutôt que de
   * proposer une action devenue sans objet.
   */
  protected readonly tacheAReassigner = computed(
    () =>
      this.service
        .elements()
        .find((element) => element.identifiant === this.reassignationEnCours()) ?? null,
  );

  protected fermerLaReassignation(): void {
    this.reassignationEnCours.set(null);
  }
  protected readonly reassignationOuverte = this.reassignationEnCours.asReadonly();
  protected readonly destinataireSaisi = signal('');
  protected readonly destinataire = this.destinataireSaisi.asReadonly();
  /** Les suggestions du champ « Confier à », liées au service pour être passées telles quelles au champ. */
  protected readonly chercherDesPorteurs = (saisie: string) => this.service.chercherDesPorteurs(saisie);

  private readonly motifDeReassignation = signal('');
  protected readonly motifSaisi = this.motifDeReassignation.asReadonly();

  protected basculerLaReassignation(identifiant: string): void {
    this.reassignationEnCours.update((courant) => (courant === identifiant ? null : identifiant));
    this.destinataireSaisi.set('');
    this.motifDeReassignation.set('');
  }

  protected changerLeMotif(evenement: Event): void {
    this.motifDeReassignation.set((evenement.target as HTMLTextAreaElement).value);
  }

  /** Une personne désignée, et le motif quand l'établissement l'exige : le serveur refuserait sinon. */
  protected reassignationPrete(tache: VueTache): boolean {
    const motifManquant =
      tache.motifDeReassignationExige && this.motifDeReassignation().trim().length === 0;
    return this.destinataireSaisi().trim().length > 0 && !motifManquant;
  }

  protected async reassigner(evenement: Event, tache: VueTache): Promise<void> {
    evenement.preventDefault();
    if (!this.reassignationPrete(tache)) {
      return;
    }
    const reassignee = await this.service.reassigner(
      tache.identifiant,
      this.destinataireSaisi().trim(),
      this.motifDeReassignation().trim(),
    );
    if (reassignee) {
      this.reassignationEnCours.set(null);
      this.destinataireSaisi.set('');
      this.motifDeReassignation.set('');
    }
  }

  /** Un intervenant absent de l'historique signifie que la tâche est portée par son équipe seule. */
  protected porteur(intervenant: string | null): string {
    return intervenant ?? this.t('ecran.taches.l-equipe');
  }

  private readonly historiqueDe = signal<VueTache | null>(null);
  private readonly historiqueLu = signal<VueHistorique | null>(null);
  private readonly lectureDeLHistorique = signal<'chargement' | 'echec' | 'lu'>('chargement');
  /**
   * La tâche dont l'historique est ouvert, figée à l'ouverture : contrairement à la réassignation,
   * l'historique se lit, il n'agit pas — une file rafraîchie entre-temps n'y change rien.
   */
  protected readonly tacheDeLHistorique = this.historiqueDe.asReadonly();
  protected readonly historique = this.historiqueLu.asReadonly();
  protected readonly etatDeLHistorique = this.lectureDeLHistorique.asReadonly();

  /** Ouvrir l'historique, c'est ouvrir la tâche sur le poste : elle cesse d'être « à voir » (US-632). */
  protected async ouvrirLHistorique(tache: VueTache): Promise<void> {
    void this.service.consulter(tache);
    this.historiqueDe.set(tache);
    this.historiqueLu.set(null);
    this.lectureDeLHistorique.set('chargement');
    const lu = await this.service.historique(tache.identifiant);
    // Une réponse arrivée après la fermeture, ou pour une autre tâche ouverte depuis, est ignorée.
    if (this.historiqueDe()?.identifiant !== tache.identifiant) {
      return;
    }
    this.historiqueLu.set(lu);
    this.lectureDeLHistorique.set(lu ? 'lu' : 'echec');
  }

  protected fermerLHistorique(): void {
    this.historiqueDe.set(null);
    this.historiqueLu.set(null);
  }

  private readonly horloge = inject(Horloge);
  private readonly achevementEnCours = signal<{ tache: VueTache; transition: VueTransition } | null>(
    null,
  );
  private readonly constatSaisi = signal('');
  private readonly dureeSaisie = signal('');
  private readonly momentSaisi = signal('');
  private readonly erreurSaisie = signal<string | null>(null);
  private readonly envoi = signal(false);

  /** La tâche qu'on achève et la transition retenue ; `null` quand la saisie est fermée. */
  protected readonly achevement = this.achevementEnCours.asReadonly();
  protected readonly constat = this.constatSaisi.asReadonly();
  protected readonly duree = this.dureeSaisie.asReadonly();
  protected readonly moment = this.momentSaisi.asReadonly();
  protected readonly erreurDeRealisation = this.erreurSaisie.asReadonly();
  protected readonly envoiEnCours = this.envoi.asReadonly();

  /** Maintenant, au format du champ « date et heure » : borne haute de la saisie. */
  protected maintenantLocal(): string {
    return momentLocal(this.horloge.maintenant());
  }

  protected estEnCoursDAchevement(tache: VueTache): boolean {
    return this.achevementEnCours()?.tache.identifiant === tache.identifiant;
  }

  /**
   * Ouvre la saisie de la réalisation, préremplie à l'instant : le cas courant est la tâche qu'on
   * vient de faire. Le focus va au titre, pour que la personne sache où la saisie s'est ouverte.
   */
  protected ouvrirLAchevement(tache: VueTache, transition: VueTransition): void {
    this.achevementEnCours.set({ tache, transition });
    this.constatSaisi.set('');
    this.dureeSaisie.set('');
    this.momentSaisi.set(this.maintenantLocal());
    this.erreurSaisie.set(null);
    setTimeout(() => document.getElementById('titre-realisation')?.focus());
  }

  protected fermerLAchevement(): void {
    this.achevementEnCours.set(null);
    this.erreurSaisie.set(null);
  }

  protected changerLeConstat(evenement: Event): void {
    this.constatSaisi.set((evenement.target as HTMLTextAreaElement).value);
  }

  protected changerLaDuree(evenement: Event): void {
    this.dureeSaisie.set((evenement.target as HTMLInputElement).value);
  }

  protected changerLeMoment(evenement: Event): void {
    this.momentSaisi.set((evenement.target as HTMLInputElement).value);
  }

  /**
   * Vérifie ce que l'écran peut dire avant l'envoi, en clair et à côté des champs ; le serveur refait
   * tout, et son refus s'affiche au même endroit.
   */
  protected async achever(evenement: Event): Promise<void> {
    evenement.preventDefault();
    const encours = this.achevementEnCours();
    if (!encours || this.envoi()) {
      return;
    }
    const erreur = erreurDeSaisie(this.constatSaisi(), this.dureeSaisie(), this.momentSaisi(), this.maintenantLocal(), this.t);
    this.erreurSaisie.set(erreur);
    if (erreur) {
      return;
    }
    this.envoi.set(true);
    const refus = await this.service.achever(encours.tache.identifiant, encours.transition, {
      constat: this.constatSaisi().trim(),
      dureeEnMinutes: this.dureeSaisie().trim() ? Number(this.dureeSaisie()) : null,
      realiseeLe: this.momentSaisi(),
    });
    this.envoi.set(false);
    this.erreurSaisie.set(refus);
    if (!refus) {
      this.achevementEnCours.set(null);
    }
  }

  /** La transition à motif en attente de son motif, et la tâche qu'elle touche; une seule à la fois. */
  protected readonly motifDemande = signal<{ tache: string; transition: VueTransition } | null>(null);
  protected readonly envoiDuMotif = signal(false);
  protected origineDuMotif: HTMLElement | null = null;

  protected readonly champsDuMotif = computed<readonly ChampDeSaisie[]>(() => [
    { nom: 'motif', libelle: this.t('ecran.taches.motif-obligatoire'), nature: 'zone', obligatoire: true, mentionIncluse: true, longueurMax: 1000 },
  ]);

  protected motifDemandePour(tache: VueTache): VueTransition | null {
    const demande = this.motifDemande();
    return demande?.tache === tache.identifiant ? demande.transition : null;
  }

  /**
   * Une transition qui achève la tâche ouvre d'abord la saisie de sa réalisation (Devis 5.7) ; une
   * transition à motif ouvre son motif sous la ligne ; sans motif, elle n'est pas envoyée.
   */
  protected async transiter(tache: VueTache, transition: VueTransition, declencheur?: HTMLElement): Promise<void> {
    if (transition.realisationExigee) {
      this.ouvrirLAchevement(tache, transition);
      return;
    }
    if (!transition.motifExige) {
      await this.service.transiter(tache.identifiant, transition);
      return;
    }
    const dejaOuvert = this.motifDemandePour(tache)?.code === transition.code;
    this.origineDuMotif = declencheur ?? null;
    this.motifDemande.set(dejaOuvert ? null : { tache: tache.identifiant, transition });
  }

  /** Accepté, le motif se referme; refusé, il reste ouvert avec sa saisie, le refus étant dit par le service. */
  protected async transiterAvecMotif(tache: VueTache, transition: VueTransition, saisie: ValeursSaisies): Promise<void> {
    this.envoiDuMotif.set(true);
    const fait = await this.service.transiter(tache.identifiant, transition, saisie['motif']);
    this.envoiDuMotif.set(false);
    if (fait) {
      this.motifDemande.set(null);
    }
  }

  protected classeEtat(etat: EtatTache): string {
    return {
      A_FAIRE: 'ts-badge--vigilance',
      EN_COURS: 'ts-badge--information',
      FAITE: 'ts-badge--succes',
      ANNULEE: 'ts-badge--neutre',
    }[etat];
  }
}


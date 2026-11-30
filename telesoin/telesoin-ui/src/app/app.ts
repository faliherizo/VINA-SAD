import { ChangeDetectionStrategy, Component, HostListener, OnInit, computed, effect, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ViewportScroller } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';

import { config } from './noyau/configuration';
import { ContexteUtilisateur } from './noyau/contexte-utilisateur';
import { EcransOuverts, entreeDuPlan } from './noyau/ecrans-ouverts';
import { ModulesOfferts } from './noyau/modules-offerts';
import { Notifications } from './noyau/notifications';
import { LibellesDeLInterface, libellesDeLEcran } from './noyau/libelles';
import { LIBELLES_DE_LA_COQUILLE } from './noyau/libelles-de-la-coquille';
import { RefusDuServeur } from './noyau/refus-du-serveur';
import { autreLangue, langueDuContenu } from './noyau/langues';
import {
  EntreeDeNavigation,
  GroupeDeNavigation,
  PLAN_DE_NAVIGATION,
  cleDeLEntree,
  cleDuGroupe,
} from './noyau/plan-de-navigation';
import { Session } from './noyau/session';
import { ServiceMessagerie } from './fonctionnalites/messagerie/service-messagerie';
import { BanniereDuSoutien } from './partage/banniere-du-soutien';
import { ZoneDesNotifications } from './partage/zone-des-notifications';
import { DialogueReauthentification } from './partage/dialogue-reauthentification';

type Theme = 'clair' | 'sombre' | 'systeme';

/** Une entrée du menu, avec les libellés qu'elle affiche (critère 1.2, ADR-0087). */
interface EntreeAffichee extends EntreeDeNavigation {
  readonly affiche: string;
  readonly precisionAffichee: string;
}

/** Un groupe du menu, avec le libellé qu'il affiche; son identité reste celle du plan. */
interface GroupeAffiche extends GroupeDeNavigation {
  readonly affiche: string;
  readonly entrees: readonly EntreeAffichee[];
}

/** Le bandeau d'environnement livré; l'établissement peut le reformuler, en gardant son paramètre. */
const BANDEAU_D_ENVIRONNEMENT = 'Environnement de {{environnement}} — les données affichées ne sont pas réelles.';

/**
 * Coquille de l'application : en-tête, navigation, zone de contenu et messages.
 *
 * <p>Conception délibérément distincte du socle existant : navigation horizontale compacte plutôt
 * que menu latéral dense, un seul niveau de hiérarchie visible, et un bandeau d'environnement qui
 * ne s'affiche qu'en dehors de la production — pour qu'un intervenant ne saisisse jamais des
 * données réelles dans l'environnement de formation en croyant être en production.
 */
@Component({
  selector: 'ts-racine',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, DialogueReauthentification, BanniereDuSoutien, ZoneDesNotifications],
  template: `
    <!--
      Le lien d'évitement déplace le focus lui-même, et n'emprunte pas la navigation par ancre.
      Une ancre nue se résout contre la balise « base » : « #contenu » devient « /#contenu », la
      racine — la première tabulation de chaque page éjectait donc vers la page publique. Et
      défiler ne suffit pas : sans le focus, la tabulation suivante repart de l'en-tête qu'on
      venait précisément d'éviter.
    -->
    <a class="ts-evitement" href="#contenu" (click)="allerAuContenu($event)">
      {{ t('coquille.evitement') }}
    </a>

    @if (avecCoquille() && environnement() !== 'production') {
      <p class="bandeau-environnement" role="status">
        {{ bandeauDEnvironnement() }}
      </p>
    }

    @if (avecCoquille()) {
      <header class="entete">
      <div class="entete__marque">
        <span class="marque__sigle" aria-hidden="true">{{ t('coquille.marque.sigle') }}</span>
        <span class="marque__nom">
          <strong>{{ t('coquille.marque.nom') }}</strong>
          <span class="marque__precision">{{ t('coquille.marque.precision') }}</span>
        </span>
      </div>

      <!--
        La barre s'affiche dès qu'elle a quelque chose à offrir.

        Elle était auparavant réservée aux professionnels. Le raccourci se défendait tant que le
        plan de navigation ne contenait rien pour les personnes du domicile ; il est devenu un
        piège dès qu'il en a contenu, et il en était déjà un avant : une usagère arrivée sur son
        espace n'avait pas même le lien « Accueil » pour en repartir. Elle rechargeait l'adresse
        racine, ou refermait l'application.

        Cette condition-ci se maintient seule : un groupe ajouté pour un rôle fait apparaître la
        barre pour ce rôle, sans qu'il faille penser à en modifier la liste ici.
      -->
      @if (groupesVisibles().length > 0) {
        <nav class="entete__navigation" [attr.aria-label]="t('coquille.navigation.principale')">
          <a class="entete__lien" routerLink="/accueil" routerLinkActive="actif">{{ t('coquille.navigation.accueil') }}</a>

          @for (groupe of groupesVisibles(); track groupe.libelle) {
            <div class="groupe">
              <button
                type="button"
                class="entete__lien groupe__bouton"
                [class.actif]="groupeCourant() === groupe.libelle"
                [id]="identifiantDeGroupe(groupe.libelle)"
                [attr.aria-expanded]="groupeOuvert() === groupe.libelle"
                aria-haspopup="true"
                (click)="basculerLeGroupe(groupe.libelle)"
                (keydown)="auClavierSurLeBouton($event, groupe.libelle)"
              >
                {{ groupe.affiche }}
                <span class="groupe__chevron" aria-hidden="true">▾</span>
              </button>

              @if (groupeOuvert() === groupe.libelle) {
                <div class="groupe__menu" [attr.aria-labelledby]="identifiantDeGroupe(groupe.libelle)">
                  @for (entree of groupe.entrees; track entree.chemin) {
                    <a
                      class="groupe__entree"
                      [routerLink]="entree.chemin"
                      routerLinkActive="groupe__entree--actif"
                      (click)="fermerLesGroupes()"
                    >
                      <strong>{{ entree.affiche }}</strong>
                      <span class="groupe__precision">{{ entree.precisionAffichee }}</span>
                    </a>
                  }
                </div>
              }
            </div>
          }
        </nav>
      }

      <div class="entete__utilisateur">
        <!--
          Langue de l'interface (critère 1.2, ADR-0108) : le bouton porte le nom de l'autre langue, écrit
          et annoncé dans cette langue (WCAG 3.1.2); son nom accessible commence par ce nom (2.5.3).
        -->
        <button
          type="button"
          class="ts-bouton ts-bouton--discret ts-bouton--compact"
          [attr.lang]="langueProposee().code"
          (click)="changerDeLangue()"
        >
          {{ langueProposee().nom }}
        </button>

        <button
          type="button"
          class="ts-bouton ts-bouton--discret ts-bouton--compact"
          [attr.aria-label]="t('coquille.theme.changer', { theme: libelleTheme() })"
          (click)="changerTheme()"
        >
          {{ libelleTheme() }}
        </button>

        <!--
          Aide contextuelle (FONC-S10) : le même bouton ouvre la section de l'écran où l'on se
          trouve. Le nom accessible commence par le libellé visible (WCAG 2.5.3).
        -->
        <a
          class="ts-bouton ts-bouton--discret ts-bouton--compact"
          routerLink="/aide"
          [queryParams]="parametresDeLAide()"
          [attr.aria-label]="libelleDeLAide()"
        >
          {{ t('coquille.aide') }}
        </a>

        <!--
          L'indicateur de messagerie suit la personne partout.

          Jusqu'ici, un message ne se découvrait qu'en ouvrant le dossier de son destinataire : une
          intervenante qui n'ouvrait pas ce dossier-là ne voyait rien, et l'usager concluait qu'on
          ne lui répondait pas. Le compte est écrit, non seulement coloré, et annoncé aux
          technologies d'assistance dès qu'il change.
        -->
        @if (messagerie.messagesNonLus() > 0 || peutCorrespondre()) {
          <a
            class="ts-bouton ts-bouton--discret ts-bouton--compact messagerie"
            routerLink="/messagerie"
            routerLinkActive="actif"
            [attr.aria-label]="libelleMessagerie()"
          >
            {{ t('coquille.messagerie') }}
            @if (messagerie.messagesNonLus() > 0) {
              <span class="messagerie__compte" aria-hidden="true">
                {{ messagerie.messagesNonLus() }}
              </span>
            }
          </a>
          <p class="ts-lecteur-ecran" role="status">{{ libelleMessagerie() }}</p>
        }

        @if (contexte.utilisateur(); as utilisateur) {
          <!-- Un lien, non un simple affichage : c'est là que l'usager va chercher qui a accès à
               son dossier, et il n'y a pas d'autre chemin pour y arriver. -->
          <a class="utilisateur" routerLink="/mon-compte" routerLinkActive="actif">
            <strong>{{ utilisateur.nomAffichage }}</strong>
            <span class="utilisateur__etablissement">{{ utilisateur.nomEtablissement }}</span>
          </a>
        }
      </div>
      </header>
      <!--
        Les composants suivants annoncent eux-mêmes la langue qu'ils affichent (WCAG 3.1.2, ADR-0108).
      -->
      <!-- Devis 16.7 (ADR-0037) : un accès de soutien en cours est signalé à l'établissement. -->
      <ts-banniere-du-soutien />
      <!-- Critères 6.5 et 6.7 (ADR-0095) : notifications poussées, dans le flux de la page. -->
      <ts-notifications-poussees />
    }

    <!-- La langue du contenu : celle servie sur un écran traduit, le français ailleurs (ADR-0108). -->
    <main
      id="contenu"
      class="contenu"
      [class.contenu--pleine-largeur]="!avecCoquille()"
      [attr.lang]="langueDuContenu()"
      tabindex="-1"
    >
      <router-outlet />
    </main>

    <!-- Confirmation d'identité avant une action sensible (devis 18.9) : ouverte par l'intercepteur. -->
    <ts-dialogue-reauthentification />

    <div class="messages" role="region" aria-live="polite" [attr.aria-label]="t('coquille.messages.region')">
      @for (message of notifications.messages(); track message.identifiant) {
        <div class="message" [attr.data-ton]="message.ton">
          <div class="message__texte">
            <!-- Un message vient de l'écran affiché : il parle sa langue (ADR-0108). -->
            <strong [attr.lang]="message.langue ?? langueDuContenu()">{{ message.titre }}</strong>
            @if (message.detail) {
              <span [attr.lang]="refusDuServeur.estEnFrancais(message.detail) ? 'fr' : (message.langue ?? langueDuContenu())">{{ message.detail }}</span>
            }
            @if (message.lien) {
              <!--
                Un avis qui annonce sans conduire oblige à chercher soi-même l'écran concerné — et,
                le plus souvent, à ne rien faire. Le lien ferme l'avis en même temps qu'il navigue :
                le laisser derrière soi ferait croire que le message est toujours à lire.
              -->
              <a
                class="message__lien"
                [routerLink]="message.lien"
                (click)="notifications.fermer(message.identifiant)"
              >{{ message.libelleDuLien ?? t('coquille.message.ouvrir') }}</a>
            }
          </div>
          <button
            type="button"
            class="ts-bouton ts-bouton--discret ts-bouton--compact"
            [attr.aria-label]="t('coquille.message.fermer')"
            (click)="notifications.fermer(message.identifiant)"
          >
            ✕
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      min-height: 100vh;
    }

    /* Non fixé, à la différence de l'en-tête : deux éléments collants empilés supposent de
       connaître la hauteur du premier, qui dépend du texte et de la largeur. L'avertissement se
       lit à l'ouverture ; c'est la navigation qu'il faut garder à portée. */
    .bandeau-environnement {
      margin: 0;
      padding: var(--ts-espace-1) var(--ts-espace-4);
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-moyenne);
      text-align: center;
      color: var(--ts-vigilance);
      background: var(--ts-vigilance-fond);
    }

    /* En-tête fixé en haut : les écrans de suivi sont de longues listes, et il fallait remonter
       jusqu'en haut pour changer d'écran. La barre reste donc à portée, quel que soit le
       défilement. */
    /*
     * En-tête à deux étages : identité et commandes en haut, navigation en dessous.
     *
     * Sur une seule ligne, la barre de navigation partait de la gauche et le bloc de l'utilisateur
     * de la droite, tous deux vers le centre. Il suffisait d'un menu de plus ou d'un nom
     * d'établissement un peu long pour qu'ils se rejoignent : la barre passait à la ligne et
     * « Équipement » se retrouvait à côté de « Infirmière Tremblay », deux choses sans rapport
     * posées sur la même rangée. Les séparer par étage rend la collision impossible, à toute
     * largeur — plutôt que de la repousser en rognant les espacements jusqu'au prochain libellé
     * plus long.
     */
    .entete {
      position: sticky;
      top: 0;
      z-index: 40;
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3) var(--ts-espace-5);
      padding: var(--ts-espace-3) var(--ts-espace-5);
      background: var(--ts-surface);
      border-bottom: 1px solid var(--ts-bordure);
      box-shadow: var(--ts-ombre-1);
    }

    .entete__marque {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    .marque__sigle {
      display: grid;
      place-items: center;
      width: 2.25rem;
      height: 2.25rem;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-forte);
      letter-spacing: 0.02em;
      color: var(--ts-texte-inverse);
      /* Dégradé sur les deux teintes d'accent déjà définies : aucune couleur nouvelle n'entre par
         cette porte, et le contraste du sigle reste celui qui a été calculé. */
      background: linear-gradient(140deg, var(--ts-accent), var(--ts-accent-fort));
      border-radius: var(--ts-rayon-l);
      box-shadow: var(--ts-ombre-1);
    }

    .marque__nom {
      display: flex;
      flex-direction: column;
      line-height: 1.2;
    }

    /* Le nom de la marque ne se coupe pas (il portait une espace insécable dans le gabarit). */
    .marque__nom strong {
      white-space: nowrap;
    }

    .marque__precision {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .entete__navigation {
      display: flex;
      align-items: center;
      /* 8 px entre deux menus (ADR-0146) : à 4 px, deux boutons de menu se lisaient comme un seul. */
      gap: var(--ts-espace-2);
      /* Deuxième étage, sur toute la largeur : elle ne dispute plus sa place au bloc de droite. */
      order: 3;
      flex-basis: 100%;
      margin-left: calc(var(--ts-espace-5) * -1 + var(--ts-espace-1));
      /* Quatre menus plutôt qu'onze entrées : la barre tient désormais sans défiler. Elle passe à
         la ligne si la place manque — jamais elle ne défile : « overflow-x » découpait les menus
         déroulants au ras de la barre, puisqu'un conteneur de défilement rogne ce qui en sort. Le
         menu s'ouvrait, et n'affichait qu'un liseré. */
      flex-wrap: wrap;
    }

    .entete__lien {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
      min-height: var(--ts-cible-min);
      padding: 0 var(--ts-espace-4);
      font: inherit;
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-attenue);
      white-space: nowrap;
      background: transparent;
      border: 1px solid transparent;
      border-radius: var(--ts-rayon-m);
      text-decoration: none;
      cursor: pointer;
    }

    .entete__lien:hover {
      background: var(--ts-surface-attenuee);
      color: var(--ts-texte);
    }

    .entete__lien.actif {
      color: var(--ts-accent);
      background: var(--ts-accent-doux);
    }

    .groupe {
      position: relative;
    }

    .groupe__chevron {
      font-size: 0.7em;
      /* Le chevron pivote pour dire que le menu est ouvert ; l'état lisible par un lecteur
         d'écran est porté par aria-expanded, non par ce caractère. */
      transition: transform var(--ts-transition);
    }

    .groupe__bouton[aria-expanded='true'] .groupe__chevron {
      transform: rotate(180deg);
    }

    .groupe__menu {
      position: absolute;
      top: calc(100% + var(--ts-espace-1));
      left: 0;
      z-index: 30;
      display: flex;
      flex-direction: column;
      /* 8 px entre deux entrées (ADR-0146) : l'entrée active et celle survolée portent chacune un
         fond, et à 2 px les deux fonds se touchaient. */
      gap: var(--ts-espace-2);
      width: max-content;
      max-width: min(22rem, calc(100vw - 2rem));
      /* L'en-tête est collé en haut : faire défiler la page ne rapproche jamais le bas d'un menu
         plus haut que la fenêtre. Le menu défile donc lui-même, sinon ses dernières entrées
         restent inatteignables (« Administration » dépassait 720 px de haut). */
      max-height: 65dvh;
      overflow-y: auto;
      overscroll-behavior: contain;
      padding: var(--ts-espace-2);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-l);
      box-shadow: var(--ts-ombre-3);
    }

    /*
     * Garde-fou de bord droit.
     *
     * Le panneau s'ancre sur le bord gauche de son bouton : celui du dernier groupe, posé le plus
     * à droite, sortait donc de la fenêtre. Le limiter en largeur ne suffisait pas — c'est son
     * point de départ, non sa largeur, qui le faisait déborder.
     */
    .groupe:last-child .groupe__menu {
      left: auto;
      right: 0;
    }

    .groupe__entree {
      display: flex;
      flex-direction: column;
      gap: 2px;
      /* Cible confortable : un menu se manipule aussi au doigt, sur la tablette d'un poste de
         soins. */
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      color: var(--ts-texte);
      text-decoration: none;
      border-radius: var(--ts-rayon-m);
    }

    .groupe__entree:hover {
      background: var(--ts-surface-attenuee);
    }

    .groupe__entree--actif {
      color: var(--ts-accent);
      background: var(--ts-accent-doux);
    }

    .groupe__precision {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-attenue);
    }

    .groupe__entree--actif .groupe__precision {
      color: var(--ts-accent-fort);
    }

    a.utilisateur {
      display: flex;
      flex-direction: column;
      color: inherit;
      text-decoration: none;
      padding: var(--ts-espace-1) var(--ts-espace-2);
      border-radius: var(--ts-rayon-s);
      /* Cible confortable : c'est le seul chemin vers le retrait d'un consentement. */
      min-height: 44px;
      justify-content: center;
    }

    a.utilisateur:hover,
    a.utilisateur.actif {
      background: var(--ts-surface-attenuee);
    }

    /*
     * Le bloc de droite s'enroule plutôt que de déborder.
     *
     * Il a compté trois commandes, puis quatre avec l'indicateur de messagerie : à quatre, leur
     * largeur intrinsèque dépasse celle d'un téléphone, et un bloc qui ne s'enroule pas pousse la
     * page hors de l'écran. Le défaut n'apparaît qu'à la largeur la plus étroite, et seulement
     * après l'ajout de trop — c'est pourquoi la règle est posée ici une fois pour toutes, et non
     * dans la requête de média.
     */
    .entete__utilisateur {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: var(--ts-espace-3);
      margin-left: auto;
      min-width: 0;
    }

    /* Sans cela, un nom d'établissement long tient le bloc ouvert et l'enroulement ne sert à rien. */
    .entete__utilisateur .utilisateur {
      min-width: 0;
    }

    .entete__utilisateur .utilisateur__etablissement {
      overflow-wrap: anywhere;
    }

    /* Ce contrôle est aussi présenté dans l'espace de l'usager : il conserve une cible
       confortable, au-delà du minimum réglementaire. */
    .entete__utilisateur .ts-bouton {
      min-height: var(--ts-cible-min);
    }

    .utilisateur {
      display: flex;
      flex-direction: column;
      align-items: flex-end;
      line-height: 1.2;
      font-size: var(--ts-taille-s);
    }

    .utilisateur__etablissement {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .contenu {
      flex: 1;
      width: min(100%, 82rem);
      margin: 0 auto;
      padding: var(--ts-espace-6) var(--ts-espace-5) var(--ts-espace-7);
    }

    /* La page du produit gère elle-même sa largeur : la contraindre ici lui retirerait ses
       bandes pleine largeur, et le contenu flotterait au milieu d'une page vide. */
    .contenu--pleine-largeur {
      width: 100%;
      max-width: none;
      padding: 0;
    }

    .contenu:focus {
      outline: none;
    }

    .message__lien {
      align-self: flex-start;
      margin-top: var(--ts-espace-2);
      min-height: 44px;
      display: inline-flex;
      align-items: center;
      font-weight: var(--ts-graisse-moyenne);
    }

    .messagerie {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    /*
     * Le compte, écrit dans une pastille.
     *
     * Le contraste du chiffre est celui du texte inversé sur l'accent, calculé une fois dans les
     * jetons : une pastille dont le chiffre ne se lit pas ne compte rien.
     */
    .messagerie__compte {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-width: 1.5em;
      padding: 0 0.35em;
      border-radius: var(--ts-rayon-rond);
      background: var(--ts-accent);
      color: var(--ts-texte-inverse);
      font-family: var(--ts-police-chiffres);
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-forte);
    }

    .messages {
      position: fixed;
      right: var(--ts-espace-4);
      bottom: var(--ts-espace-4);
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      width: min(24rem, calc(100vw - 2rem));
      z-index: 50;
      /*
       * Le conteneur ne capte rien : seuls les messages eux-mêmes le font.
       *
       * Sans cela, la zone vide au-dessus de la pile interceptait les clics destinés à ce qui se
       * trouve dessous — un bouton du coin inférieur droit devenait inatteignable sans que rien ne
       * l'explique à l'écran, puisque le conteneur est invisible.
       */
      pointer-events: none;
    }

    .message {
      pointer-events: auto;
      display: flex;
      align-items: flex-start;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3) var(--ts-espace-3) var(--ts-espace-3) var(--ts-espace-4);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure-forte);
      border-left: 4px solid var(--ts-information);
      border-radius: var(--ts-rayon-m);
      box-shadow: var(--ts-ombre-3);
    }

    .message[data-ton='succes'] { border-left-color: var(--ts-succes); }
    .message[data-ton='avertissement'] { border-left-color: var(--ts-vigilance); }
    .message[data-ton='erreur'] { border-left-color: var(--ts-critique); }

    .message__texte {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
    }

    @media (max-width: 48rem) {
      /*
       * Sur téléphone et tablette debout, l'en-tête n'est plus collé en haut (ADR-0146).
       *
       * Sa navigation y passe en colonne : collé, il occupait jusqu'à la moitié de la fenêtre et
       * masquait le contrôle qui recevait le focus au clavier (WCAG 2.4.11) — le contrôle de focus
       * l'a relevé sur chaque écran. Il défile désormais avec la page, comme tout bloc.
       */
      .entete {
        position: static;
        flex-wrap: wrap;
        gap: var(--ts-espace-3);
      }

      .entete__navigation {
        width: 100%;
        margin-left: 0;
        /* La barre passe en colonne : quatre boutons de menu côte à côte sur un téléphone se
           réduisent à des libellés tronqués, et le panneau de l'un recouvre le bouton du
           suivant. */
        flex-direction: column;
        align-items: stretch;
      }

      /*
       * Sur les écrans étroits, le menu déroulant devient un accordéon.
       *
       * Un panneau flottant s'ancre au bord gauche de son bouton et s'étend vers la droite ; quand
       * la barre passe à la ligne, ce bord se retrouve n'importe où, et le panneau sortait de la
       * fenêtre — jusqu'à cent cinquante-neuf pixels de défilement latéral, ce qui décale toute la
       * page et fait se croiser la barre et le bloc de droite. Dans le flux, il ne peut plus sortir
       * de nulle part : il pousse ce qui suit, comme n'importe quel bloc.
       */
      .groupe {
        display: flex;
        flex-direction: column;
      }

      .groupe__menu {
        position: static;
        width: auto;
        max-width: none;
        margin: var(--ts-espace-1) 0 var(--ts-espace-2) var(--ts-espace-4);
        box-shadow: none;
        background: var(--ts-surface-attenuee);
      }

      .groupe:last-child .groupe__menu {
        right: auto;
      }

      .entete__lien {
        justify-content: flex-start;
      }

      /*
       * Sur téléphone, le bloc de droite prend sa propre ligne — mais aligné à gauche.
       *
       * Aligné à droite, ses quatre commandes s'éparpillaient sur trois lignes en drapeau, face à
       * une barre de navigation alignée à gauche juste en dessous : deux axes de lecture opposés
       * dans le même en-tête, et l'œil ne savait plus lequel suivre. Sur une ligne unique, la
       * marge automatique n'a plus rien à pousser ; on l'annule pour que tout parte du même bord.
       */
      .entete__utilisateur {
        order: 2;
        width: 100%;
        margin-left: 0;
        justify-content: flex-start;
        gap: var(--ts-espace-2);
        padding-top: var(--ts-espace-2);
        border-top: 1px solid var(--ts-bordure);
      }

      /* L'identité ferme le bloc, à l'opposé des commandes : c'est un état, non une action. */
      .entete__utilisateur .utilisateur {
        margin-left: auto;
        text-align: right;
      }

      .contenu {
        padding: var(--ts-espace-4) var(--ts-espace-4) var(--ts-espace-6);
      }
    }
  `,
})
export class App implements OnInit {
  protected readonly contexte = inject(ContexteUtilisateur);
  private readonly ecransOuverts = inject(EcransOuverts);
  private readonly modulesOfferts = inject(ModulesOfferts);
  private readonly libelles = inject(LibellesDeLInterface);
  protected readonly t = libellesDeLEcran(LIBELLES_DE_LA_COQUILLE, { annonce: false });
  protected readonly notifications = inject(Notifications);
  protected readonly refusDuServeur = inject(RefusDuServeur);
  protected readonly messagerie = inject(ServiceMessagerie);
  private readonly session = inject(Session);
  private readonly routeur = inject(Router);

  /**
   * Décalage appliqué à la navigation par ancre, mesuré sur l'en-tête réel.
   *
   * <p>« scroll-margin-top » ne suffit pas : le routeur d'Angular ne défile pas avec
   * {@code scrollIntoView} — qui le respecterait — mais avec {@code window.scrollTo}, qui l'ignore.
   * La section atterrissait donc pile sous la barre collante, et son titre disparaissait dessous.
   *
   * <p>La hauteur est <strong>mesurée</strong>, non écrite en dur : l'en-tête de la vitrine et
   * celui de l'application n'ont pas la même, et tous deux s'enroulent sur deux lignes quand la
   * fenêtre se rétrécit. Une constante aurait été juste à une largeur et fausse aux autres.
   */
  private readonly defilement = inject(ViewportScroller);

  private readonly theme = signal<Theme>('systeme');

  private readonly ouvert = signal<string | null>(null);
  private readonly cheminCourant = signal(this.routeur.url);

  protected readonly groupeOuvert = this.ouvert.asReadonly();

  /** L'écran du plan où l'on se trouve, transmis à l'aide pour ouvrir sa section (FONC-S10). */
  protected readonly parametresDeLAide = computed<{ ecran?: string }>(() => {
    const ecran = entreeDuPlan(this.cheminCourant());
    return ecran === null ? {} : { ecran };
  });

  protected readonly libelleDeLAide = computed(() =>
    this.parametresDeLAide().ecran ? this.t('coquille.aide.ecran') : null,
  );

  /** L'autre langue offerte, que propose le sélecteur (ADR-0108). */
  protected readonly langueProposee = computed(() => autreLangue(this.libelles.langueChoisie()));

  /** La langue que le contenu principal annonce : la servie sur un écran traduit, le français ailleurs. */
  protected readonly langueDuContenu = computed(() =>
    langueDuContenu(this.cheminCourant(), this.libelles.langueServie()),
  );

  /**
   * La coquille de l'application entoure-t-elle l'écran courant ?
   *
   * <p>Non sur la page publique du produit : elle porte son propre en-tête, sa propre navigation
   * et son pied de page. Superposer les deux annoncerait deux fois la même marque, et couperait la
   * page en son milieu.
   */
  protected readonly avecCoquille = computed(() => !this.estLaPagePublique(this.cheminCourant()));

  /**
   * Ce profil correspond-il avec quelqu'un ?
   *
   * <p>Le magasinier, l'administration des comptes et l'extraction n'ont pas de correspondance :
   * leur montrer une entrée « Messages » qui ouvre sur un refus serait pire que de ne rien montrer.
   *
   * <p>Il faut aussi que l'établissement offre la messagerie (FONC-T06) : sans elle, l'indicateur
   * disparaît de l'en-tête et son relevé périodique ne part pas — chaque passage aurait été refusé.
   * Pour l'usager et le proche, il faut de plus la fonctionnalité « messagerie avec l'usager », que
   * l'exploitation peut retirer (US-567); l'équipe et le milieu de vie gardent la leur.
   */
  protected readonly peutCorrespondre = computed(
    () =>
      this.modulesOfferts.aMontrer('communication') === true &&
      (!this.contexte.possedeUnDes('ROLE_TS_USAGER', 'ROLE_TS_PROCHE') ||
        this.modulesOfferts.aMontrer('communication.messagerieUsager') === true) &&
      this.contexte.possedeUnDes(
        'ROLE_TS_INTERVENANT',
        'ROLE_TS_PILOTAGE',
        'ROLE_TS_USAGER',
        'ROLE_TS_PROCHE',
        'ROLE_TS_MILIEU_VIE',
      ),
  );

  /**
   * Ce que le lecteur d'écran annonce.
   *
   * <p>« Messages, 3 » ne dit pas s'il y en a trois ou s'il s'agit du troisième. La phrase est donc
   * écrite en toutes lettres, et publiée dans une région annoncée : une pastille qui apparaît sans
   * être annoncée n'existe pas pour qui ne la voit pas.
   */
  protected readonly libelleMessagerie = computed(() => {
    const nombre = this.messagerie.messagesNonLus();
    if (nombre === 0) {
      return this.t('coquille.messagerie.aucun');
    }
    return nombre === 1
      ? this.t('coquille.messagerie.un')
      : this.t('coquille.messagerie.plusieurs', { nombre: String(nombre) });
  });

  /*
   * Le relevé de la messagerie ne démarre qu'une fois l'identité connue, et s'arrête à la
   * déconnexion.
   *
   * Déclaré comme champ, non dans `ngOnInit` : un effet exige un contexte d'injection, et l'écrire
   * dans un crochet de cycle de vie lève à l'exécution — une erreur qui ne se voit qu'au premier
   * chargement réel, jamais à la compilation.
   *
   * Le lancer d'emblée produirait une requête refusée à chaque affichage de la page publique, avant
   * même qu'on sache qui regarde.
   */
  /*
   * La liste des écrans ouverts suit l'identité : chargée à la connexion, oubliée à la
   * déconnexion — celle d'une personne ne doit pas servir à la suivante sur le même poste.
   */
  private readonly suiviDesEcransOuverts = effect(() => {
    const utilisateur = this.contexte.utilisateur();
    this.ecransOuverts.oublier();
    if (utilisateur) {
      void this.ecransOuverts.charger();
    }
  });

  /*
   * Les libellés renommés par l'établissement (critère 1.2, ADR-0087) suivent aussi l'identité : lus à la
   * connexion, dans la langue retenue au profil (ADR-0120), oubliés à la déconnexion — ceux d'un
   * établissement ne servent pas au suivant.
   */
  private readonly suiviDesLibelles = effect(() => {
    const utilisateur = this.contexte.utilisateur();
    this.libelles.oublier();
    if (utilisateur) {
      void this.libelles.chargerPourLaPersonne();
    }
  });

  /* L'offre de modules suit aussi l'identité (FONC-T06) : celle d'un établissement ne sert pas au suivant. */
  private readonly suiviDesModulesOfferts = effect(() => {
    this.modulesOfferts.suivre(this.contexte.utilisateur()?.identifiant ?? null);
  });

  private readonly suiviDeLaMessagerie = effect(() => {
    if (this.contexte.utilisateur() && this.peutCorrespondre()) {
      this.messagerie.demarrer();
    } else {
      this.messagerie.arreter();
    }
  });

  private estLaPagePublique(chemin: string): boolean {
    const sansParametres = chemin.split('?')[0] ?? '';
    return sansParametres === '' || sansParametres === '/';
  }

  /**
   * Groupes dont au moins une entrée est ouverte à cet utilisateur.
   *
   * <p>Un groupe entièrement refusé disparaît, plutôt que d'offrir un menu vide : le magasinier n'a
   * rien à configurer, et « Configuration » qui s'ouvre sur rien se lit comme une panne.
   */
  /**
   * Identifiant HTML d'un bouton de groupe, à partir de son libellé.
   *
   * <p>Le libellé était concaténé tel quel. Tant que les groupes s'appelaient « Suivi » ou
   * « Analyse », cela tenait par accident ; « Mon suivi » produisait {@code id="menu-Mon suivi"} —
   * un identifiant contenant une espace, et surtout un {@code aria-labelledby} rompu, cet attribut
   * se lisant comme une <em>liste</em> d'identifiants séparés par des espaces. Le menu perdait son
   * nom accessible sans que rien ne le signale à l'œil.
   */
  protected identifiantDeGroupe(libelle: string): string {
    return 'menu-' + libelle.toLowerCase().normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '').replace(/[^a-z0-9]+/g, '-');
  }

  protected readonly groupesVisibles = computed<readonly GroupeAffiche[]>(() => {
    // Lecture du signal d'identité : la barre se recompose si les habilitations changent.
    this.contexte.utilisateur();
    return PLAN_DE_NAVIGATION.map((groupe) => ({
      ...groupe,
      affiche: this.libelles.libelle(cleDuGroupe(groupe), groupe.libelle),
      entrees: groupe.entrees
        .filter((entree) => this.ecransOuverts.estVisible(entree, (roles) => this.contexte.possedeUnDes(...roles)))
        .map((entree) => ({
          ...entree,
          affiche: this.libelles.libelle(cleDeLEntree(groupe, entree, 'libelle'), entree.libelle),
          precisionAffichee: this.libelles.libelle(cleDeLEntree(groupe, entree, 'precision'), entree.precision),
        })),
    })).filter((groupe) => groupe.entrees.length > 0);
  });

  /**
   * Groupe auquel appartient l'écran affiché.
   *
   * <p>Sans lui, refermer un menu effacerait toute trace de l'endroit où l'on se trouve : la barre
   * n'indiquerait plus rien, alors que c'est sa fonction première.
   */
  protected readonly groupeCourant = computed(() => {
    const chemin = this.cheminCourant();
    return (
      this.groupesVisibles().find((groupe) =>
        groupe.entrees.some((entree) => chemin.startsWith(entree.chemin)),
      )?.libelle ?? null
    );
  });

  protected readonly environnement = signal(config().environnement).asReadonly();

  protected readonly bandeauDEnvironnement = computed(() =>
    this.libelles.libelle('coquille.environnement.bandeau', BANDEAU_D_ENVIRONNEMENT, {
      environnement: this.libelleEnvironnement() ?? '',
    }),
  );

  protected readonly libelleEnvironnement = computed(() => {
    switch (this.environnement()) {
      case 'developpement':
        return this.t('coquille.environnement.developpement');
      case 'recette':
        return this.t('coquille.environnement.recette');
      case 'formation':
        return this.t('coquille.environnement.formation');
      case 'production':
        return this.t('coquille.environnement.production');
    }
  });

  /**
   * La navigation professionnelle n'apparaît pas dans l'espace d'un usager : lui présenter un
   * tableau de bord populationnel qu'il ne peut pas ouvrir n'apporte rien et inquiète.
   */
  /**
   * Qui voit la navigation professionnelle.
   *
   * <p>Le magasinier et l'analyste en font partie : les en exclure les laissait sans aucun moyen
   * d'atteindre leurs écrans, qu'ils devaient joindre par l'adresse. Le proche aidant, l'usager et
   * le personnel de milieu de vie n'y figurent pas — leur espace se joint par l'accueil, et une
   * barre d'entrées toutes refusées serait une invitation à ignorer l'interface.
   */
  /**
   * Qui dispose d'une barre de navigation professionnelle.
   *
   * <p>L'administration des accès y figure désormais. Elle en était absente, et se retrouvait donc
   * sans barre du tout : elle atteignait ses écrans en connaissant leur adresse, ou pas du tout.
   * Ce n'est pas une donnée clinique de plus qui lui est ouverte — la barre ne montre que ce que
   * ses habilitations lui accordent déjà, écran par écran.
   *
   * <p>Les profils du domicile — usager, proche aidant, milieu de vie — n'y figurent pas, et c'est
   * délibéré : leur espace est unique, et une barre d'entrées toutes refusées serait une invitation
   * à ignorer l'interface.
   */

  protected readonly libelleTheme = computed(() => {
    switch (this.theme()) {
      case 'clair':
        return this.t('coquille.theme.clair');
      case 'sombre':
        return this.t('coquille.theme.sombre');
      case 'systeme':
        return this.t('coquille.theme.systeme');
    }
  });

  constructor() {
    this.routeur.events
      .pipe(
        filter((evenement): evenement is NavigationEnd => evenement instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe((evenement) => {
        this.cheminCourant.set(evenement.urlAfterRedirects);
        // Un menu resté ouvert par-dessus l'écran suivant masque son contenu, et rien ne le
        // referme : la navigation elle-même s'en charge.
        this.ouvert.set(null);
      });
  }

  protected basculerLeGroupe(libelle: string): void {
    this.ouvert.update((courant) => (courant === libelle ? null : libelle));
  }

  protected fermerLesGroupes(): void {
    this.ouvert.set(null);
  }

  /**
   * Clavier sur le bouton d'un groupe.
   *
   * <p>Échappement referme sans naviguer, flèche vers le bas ouvre et entre dans le menu. C'est ce
   * qu'attend quiconque se déplace au clavier ; sans cela, ouvrir un menu obligeait à le refermer
   * à la souris.
   */
  protected auClavierSurLeBouton(evenement: KeyboardEvent, libelle: string): void {
    if (evenement.key === 'Escape') {
      this.ouvert.set(null);
      return;
    }
    if (evenement.key === 'ArrowDown') {
      evenement.preventDefault();
      this.ouvert.set(libelle);
      // Après le rendu du menu : le premier lien n'existe pas encore à l'instant de la frappe.
      setTimeout(() => {
        const bouton = document.getElementById(`menu-${libelle}`);
        bouton?.parentElement?.querySelector<HTMLAnchorElement>('.groupe__entree')?.focus();
      });
    }
  }

  /** Un clic ailleurs referme : un menu qui subsiste recouvre l'écran qu'on essaie de lire. */
  @HostListener('document:pointerdown', ['$event'])
  protected auClicAilleurs(evenement: PointerEvent): void {
    if (this.ouvert() && !(evenement.target as HTMLElement | null)?.closest('.groupe')) {
      this.ouvert.set(null);
    }
  }

  @HostListener('document:keydown.escape')
  protected aLEchappement(): void {
    const libelle = this.ouvert();
    if (libelle) {
      this.ouvert.set(null);
      // Le focus revient sur le bouton : le laisser dans un menu disparu le renvoie au début de la
      // page, et l'on repart de zéro à chaque fermeture.
      document.getElementById(`menu-${libelle}`)?.focus();
    }
  }

  ngOnInit(): void {
    // Huit pixels de marge : coller le titre au bord de la barre le rend pénible à lire.
    this.defilement.setOffset(() => {
      const entete = document.querySelector('.entete');
      return [0, entete ? entete.getBoundingClientRect().height + 8 : 0];
    });

    // L'identité vient du service de session, jamais de la coquille : c'est ce qui permet de la
    // remplacer par une connexion OpenID Connect sans toucher à cet écran, et de la simuler dans
    // les scénarios de bout en bout.
    this.session.demarrer();
  }

  /** Porte le focus sur le contenu principal, sans passer par la navigation par ancre. */
  protected allerAuContenu(evenement: Event): void {
    evenement.preventDefault();
    const contenu = document.getElementById('contenu');
    contenu?.focus();
    contenu?.scrollIntoView({ block: 'start' });
  }

  /** Passe à l'autre langue offerte; les libellés sont relus, sans recharger la page (ADR-0108). */
  protected changerDeLangue(): void {
    const langue = this.langueProposee().code;
    // Sur l'écran de connexion, sans session : ses seuls libellés, lus sans session (ADR-0120).
    if (!this.contexte.utilisateur() && this.cheminCourant().split(/[?#]/)[0] === '/connexion') {
      void this.libelles.choisirAvantConnexion(langue);
      return;
    }
    void this.libelles.choisirLaLangue(langue);
  }

  protected changerTheme(): void {
    const suivant: Theme =
      this.theme() === 'systeme' ? 'clair' : this.theme() === 'clair' ? 'sombre' : 'systeme';
    this.theme.set(suivant);

    const racine = document.documentElement;
    if (suivant === 'systeme') {
      racine.removeAttribute('data-theme');
    } else {
      racine.setAttribute('data-theme', suivant);
    }
  }
}

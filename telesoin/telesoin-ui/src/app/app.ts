import {
  ChangeDetectionStrategy,
  Component,
  DOCUMENT,
  ElementRef,
  HostListener,
  OnInit,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { ViewportScroller } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';

import { config } from './noyau/configuration';
import { ContexteUtilisateur } from './noyau/contexte-utilisateur';
import { EcransOuverts } from './noyau/ecrans-ouverts';
import { ModulesOfferts } from './noyau/modules-offerts';
import { Notifications } from './noyau/notifications';
import { LibellesDeLInterface, libellesDeLEcran } from './noyau/libelles';
import { LIBELLES_DE_LA_COQUILLE } from './noyau/libelles-de-la-coquille';
import { NavigationOfferte } from './noyau/navigation-offerte';
import { RefusDuServeur } from './noyau/refus-du-serveur';
import { autreLangue, langueDuContenu } from './noyau/langues';
import { Session } from './noyau/session';
import { ThemeDeLInterface } from './noyau/theme-de-l-interface';
import { AccesRapides } from './coquille/acces-rapides';
import { EtatDeLaCoquille } from './coquille/etat-de-la-coquille';
import { FilDAriane } from './coquille/fil-d-ariane';
import { PanneauDuCompte, libelleDuTheme } from './coquille/panneau-du-compte';
import { RailDeNavigation } from './coquille/rail-de-navigation';
import { RechercheDUsager } from './coquille/recherche-d-usager';
import { BanniereDesTravaux } from './partage/banniere-des-travaux';
import { BanniereDuSoutien } from './partage/banniere-du-soutien';
import { ZoneDesNotifications } from './partage/zone-des-notifications';
import { DialogueReauthentification } from './partage/dialogue-reauthentification';

/** Le bandeau d'environnement livré; l'établissement peut le reformuler, en gardant son paramètre. */
const BANDEAU_D_ENVIRONNEMENT = 'Environnement de {{environnement}} — les données affichées ne sont pas réelles.';

/** Marge entre l'en-tête collé et le titre atteint par une ancre : collé au bord, il se lit mal. */
const MARGE_SOUS_L_ENTETE = 8;

/**
 * Coquille de l'application (US-568, ADR-0181) : barre supérieure, rail de navigation par rôle, fil d'Ariane,
 * zone de contenu et messages.
 *
 * <p>La barre porte ce qu'on cherche de partout — un usager, ses tâches, ses messages, la langue, son compte;
 * le rail range les écrans par ce qu'on vient y faire (maquette du SAD, § 3), et le serveur reste maître de ce
 * qui est offert. Le panneau du compte et la liste des résultats s'insèrent dans le flux et repoussent ce qui
 * suit; seuls le tiroir du rail et le panneau des notifications, menus que l'on ouvre pour les lire, se posent
 * par-dessus la page (ADR-0195, ADR-0268). Le bandeau d'environnement
 * ne s'affiche qu'en dehors de la production, pour qu'on ne saisisse jamais de données réelles en formation.
 */
/** L'espace laissé entre le bas du panneau des notifications et le haut de la pile des messages. */
const ECART_AU_DESSUS_DES_MESSAGES = 8;

@Component({
  selector: 'ts-racine',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [EtatDeLaCoquille],
  imports: [
    RouterLink,
    RouterOutlet,
    AccesRapides,
    BanniereDesTravaux,
    BanniereDuSoutien,
    DialogueReauthentification,
    FilDAriane,
    PanneauDuCompte,
    RailDeNavigation,
    RechercheDUsager,
    ZoneDesNotifications,
  ],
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
      <header #entete class="entete entete--compacte" [attr.inert]="etat.menu() ? '' : null">
        <div class="entete__barre">
          @if (avecRail()) {
            <!-- Sous 1024 px, le rail se replie derrière ce bouton (maquette § 3). -->
            <button
              id="bouton-menu"
              type="button"
              class="ts-bouton ts-bouton--discret entete__menu"
              aria-controls="rail"
              [attr.aria-expanded]="etat.menu()"
              (click)="basculerLeMenu()"
            >
              <svg class="ts-icone-compacte" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M3 6h18M3 12h18M3 18h18" stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none"/></svg>
              <span class="ts-libelle-large">{{ t('coquille.menu') }}</span>
            </button>
          }

          <div class="entete__marque">
            <span class="marque__sigle" aria-hidden="true">{{ t('coquille.marque.sigle') }}</span>
            <span class="marque__nom">
              <strong>{{ t('coquille.marque.nom') }}</strong>
              <span class="marque__precision">
                {{ contexte.utilisateur()?.nomEtablissement ?? t('coquille.marque.precision') }}
              </span>
            </span>
          </div>

          @if (rechercheOfferte()) {
            <ts-recherche-d-usager class="entete__recherche" />
          }

          <div class="entete__commandes">
            @if (contexte.utilisateur()) {
              <ts-acces-rapides />
            }
            <!-- Critères 6.5 et 6.7 (ADR-0095, ADR-0268) : notifications poussées, derrière une cloche et son panneau. -->
            <ts-notifications-poussees />

            <!--
              Langue de l'interface (critère 1.2, ADR-0108) : le bouton porte le nom de l'autre langue, écrit
              et annoncé dans cette langue (WCAG 3.1.2); son nom accessible commence par ce nom (2.5.3).
            -->
            <button
              type="button"
              class="ts-bouton ts-bouton--discret entete__langue"
              [class.entete__langue--au-tiroir]="avecRail()"
              [attr.lang]="langueProposee().code"
              (click)="changerDeLangue()"
            >
              {{ langueProposee().nom }}
            </button>

            @if (contexte.utilisateur(); as utilisateur) {
              <button
                id="bouton-compte"
                type="button"
                class="ts-bouton ts-bouton--discret entete__compte"
                aria-controls="panneau-du-compte"
                [attr.aria-expanded]="etat.compte()"
                (click)="etat.basculerLeCompte()"
              >
                <span class="entete__initiales" aria-hidden="true">{{ initiales(utilisateur.nomAffichage) }}</span>
                <span class="entete__nom ts-libelle-large">{{ utilisateur.nomAffichage }}</span>
                <span class="ts-lecteur-ecran">{{ t('coquille.compte.panneau') }}</span>
                <span class="entete__chevron" aria-hidden="true">▾</span>
              </button>
            } @else {
              <!-- Sans session, le thème reste à portée : c'est sur l'écran de connexion qu'on le cherche d'abord. -->
              <button
                type="button"
                class="ts-bouton ts-bouton--discret"
                [attr.aria-label]="t('coquille.theme.changer', { theme: libelleTheme() })"
                (click)="theme.changer()"
              >
                {{ libelleTheme() }}
              </button>
            }
          </div>
        </div>

        @if (contexte.utilisateur()) {
          <ts-panneau-du-compte id="panneau-du-compte" [hidden]="!etat.compte()" />
        }
      </header>
      <!-- Devis 16.7 (ADR-0037) : un accès de soutien en cours est signalé à l'établissement. -->
      <ts-banniere-du-soutien />
      <!-- Devis 14.8 et 17.1 (US-586) : les travaux planifiés qui touchent l'établissement, annoncés en bandeau. -->
      <ts-banniere-des-travaux />
    }

    <div
      class="corps"
      [class.corps--menu-ouvert]="etat.menu()"
      [class.corps--recherche-depliee]="etat.recherche()"
    >
      @if (avecRail()) {
        <!--
          Sous 1024 px, le rail devient un tiroir superposé (ADR-0195) : l'en-tête et le contenu sont inertes pendant
          l'ouverture, le voile et « Fermer le menu » le referment, et la langue passe dans son pied en fenêtre compacte.
        -->
        @if (etat.menu()) {
          <div class="voile" aria-hidden="true" (click)="fermerLeMenu()"></div>
        }
        <div id="rail" class="corps__rail">
          <div class="tiroir__entete">
            <span class="tiroir__marque" aria-hidden="true">
              <span class="marque__sigle">{{ t('coquille.marque.sigle') }}</span>
              <strong>{{ t('coquille.marque.nom') }}</strong>
            </span>
            <button type="button" class="ts-bouton ts-bouton--discret tiroir__fermer" (click)="fermerLeMenu()">
              <svg class="tiroir__croix" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M6 6l12 12M18 6L6 18" stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none"/></svg>
              <span class="ts-lecteur-ecran">{{ t('coquille.menu.fermer') }}</span>
            </button>
          </div>
          <ts-rail-de-navigation />
          <div class="tiroir__pied">
            <button
              type="button"
              class="ts-bouton ts-bouton--discret tiroir__langue"
              [attr.lang]="langueProposee().code"
              (click)="changerDeLangue()"
            >
              {{ langueProposee().nom }}
            </button>
          </div>
        </div>
      }

      <!-- La langue du contenu : celle servie sur un écran traduit, le français ailleurs (ADR-0108). -->
      <main
        id="contenu"
        class="contenu"
        [attr.inert]="etat.menu() ? '' : null"
        [class.contenu--pleine-largeur]="!avecCoquille()"
        [attr.lang]="langueDuContenu()"
        tabindex="-1"
      >
        @if (avecCoquille()) {
          <ts-fil-d-ariane />
        }
        <router-outlet />
      </main>
    </div>

    <!-- Confirmation d'identité avant une action sensible (devis 18.9) : ouverte par l'intercepteur. -->
    <ts-dialogue-reauthentification />

    <div #pileDesMessages class="messages" role="region" aria-live="polite" [attr.aria-label]="t('coquille.messages.region')">
      @for (message of notifications.messages(); track message.identifiant) {
        <!-- Fermeture automatique en 3 s, suspendue tant que le message est survolé ou a le focus (WCAG 2.2.1). -->
        <div
          class="message"
          [attr.data-ton]="message.ton"
          (mouseenter)="notifications.suspendre(message.identifiant)"
          (focusin)="notifications.suspendre(message.identifiant)"
          (mouseleave)="quitterLeMessage($event, message.identifiant)"
          (focusout)="quitterLeMessage($event, message.identifiant)"
        >
          <div class="message__texte">
            <!-- Un message vient de l'écran affiché : il parle sa langue (ADR-0108). -->
            <strong [attr.lang]="message.langue ?? langueDuContenu()">{{ message.titre }}</strong>
            @if (message.detail) {
              <span [attr.lang]="refusDuServeur.estEnFrancais(message.detail) ? 'fr' : (message.langue ?? langueDuContenu())">{{ message.detail }}</span>
            }
            @if (message.lien) {
              <!--
                Un avis qui annonce sans conduire oblige à chercher soi-même l'écran concerné. Le lien ferme
                l'avis en même temps qu'il navigue : le laisser derrière soi ferait croire qu'il reste à lire.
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
            class="ts-bouton ts-bouton--discret ts-bouton--compact message__fermer"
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

    /*
     * En-tête collé en haut à partir de 1024 px : les écrans de suivi sont de longues listes, et la
     * recherche, les tâches et les messages doivent rester à portée. Plus étroit, il défile avec la page
     * (ADR-0146) : collé, il masquait le contrôle qui recevait le focus (WCAG 2.4.11).
     */
    .entete {
      position: sticky;
      top: 0;
      z-index: 40;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-2) var(--ts-espace-5);
      background: var(--ts-surface);
      border-bottom: 1px solid var(--ts-bordure);
    }

    /*
     * Une rangée qui s'enroule plutôt que de déborder, alignée par le haut : la liste des résultats et le
     * panneau du compte grandissent vers le bas dans le flux, sans décaler les autres commandes.
     */
    .entete__barre {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      gap: var(--ts-espace-2) var(--ts-espace-4);
    }

    .entete__marque {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-3);
      min-height: var(--ts-cible-min);
      min-width: 0;
    }

    .marque__precision {
      overflow-wrap: anywhere;
    }

    .entete__menu {
      display: none;
    }

    .entete__recherche {
      flex: 1 1 18rem;
      max-width: 40rem;
    }

    .entete__commandes {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: flex-end;
      gap: var(--ts-espace-2);
      margin-left: auto;
      min-width: 0;
    }

    .entete__compte {
      max-width: 100%;
    }

    .entete__nom {
      overflow-wrap: anywhere;
    }

    .entete__chevron {
      font-size: 0.75em;
    }

    /* Les initiales ne servent qu'en fenêtre compacte, où le nom ne tient plus (ADR-0195). */
    .entete__initiales {
      display: none;
    }

    /* Le haut et le pied du tiroir n'existent que sous 1024 px, quand le rail se superpose. */
    .tiroir__entete,
    .tiroir__pied {
      display: none;
    }

    .corps {
      flex: 1;
      display: flex;
      min-width: 0;
    }

    /* Le rail suit le défilement sous l'en-tête collé, dont la hauteur est mesurée (« --ts-hauteur-entete »). */
    /*
     * Le rail tient au moins la hauteur visible (ADR-0200) : son fond et son filet descendent jusqu'au bas de la
     * fenêtre, au lieu de s'arrêter sous la dernière rubrique. Il reste collé : sa hauteur ne dépasse pas la fenêtre.
     */
    .corps__rail {
      flex: 0 0 15rem;
      align-self: flex-start;
      position: sticky;
      top: var(--ts-hauteur-entete);
      min-height: calc(100dvh - var(--ts-hauteur-entete));
      max-height: calc(100dvh - var(--ts-hauteur-entete));
      overflow-y: auto;
      overscroll-behavior: contain;
      background: var(--ts-surface);
      border-right: 1px solid var(--ts-bordure);
    }

    .contenu {
      flex: 1;
      min-width: 0;
      width: min(100%, 82rem);
      margin: 0 auto;
      padding: var(--ts-espace-5) var(--ts-espace-5) var(--ts-espace-7);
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
      background: var(--ts-degrade-marque);
      border-radius: var(--ts-rayon-m);
      box-shadow: var(--ts-ombre-1);
    }

    .marque__nom {
      display: flex;
      flex-direction: column;
      line-height: 1.2;
    }

    .marque__nom strong {
      white-space: nowrap;
    }

    .marque__precision {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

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
      border-radius: var(--ts-rayon-l);
      box-shadow: var(--ts-ombre-3);
    }

    /* La notification paraît aussi dans l'espace de l'usager, destiné au grand public : sa fermeture est une
       cible de 44 px, et non les 32 px du bouton compact. */
    .message__fermer {
      min-width: 44px;
      min-height: 44px;
      flex: none;
    }

    .message__texte {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
    }

    .message[data-ton='succes'] { border-left-color: var(--ts-succes); }
    .message[data-ton='avertissement'] { border-left-color: var(--ts-vigilance); }
    .message[data-ton='erreur'] { border-left-color: var(--ts-critique); }
    /* Sous 1024 px : le rail se replie derrière « Menu »; déplié, il prend place au-dessus du contenu. */
    @media (max-width: 1023.98px) {
      .entete {
        position: static;
      }

      .entete__menu {
        display: inline-flex;
      }

      .entete__recherche {
        order: 10;
        flex-basis: 100%;
        max-width: none;
      }

      .corps {
        flex-direction: column;
      }

      /*
       * Tiroir modal (ADR-0195; Material 3, fenêtres compacte et moyenne) : superposé à gauche, pleine hauteur
       * dynamique (la barre d'adresse du navigateur mobile change la hauteur utile), au-dessus d'un voile. L'en-tête
       * et le contenu sont inertes pendant l'ouverture : ni le focus ni un lecteur d'écran n'y vont.
       */
      .corps__rail {
        display: none;
        position: fixed;
        inset: 0 auto 0 0;
        z-index: 70;
        width: min(20rem, 85vw);
        max-height: none;
        height: 100dvh;
        flex-direction: column;
        border-right: 1px solid var(--ts-bordure);
        box-shadow: var(--ts-ombre-3);
      }

      .corps--menu-ouvert .corps__rail {
        display: flex;
      }

      .corps__rail ts-rail-de-navigation {
        flex: 1;
      }

      .voile {
        position: fixed;
        inset: 0;
        z-index: 65;
        background: rgb(12 21 27 / 0.5);
        backdrop-filter: blur(2px);
      }

      .tiroir__entete {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--ts-espace-2);
        padding: var(--ts-espace-2) var(--ts-espace-2) var(--ts-espace-2) var(--ts-espace-4);
        border-bottom: 1px solid var(--ts-bordure);
      }

      /* Rappel visuel de la marque : la barre est sous le voile; l'en-tête de page porte déjà le nom accessible. */
      .tiroir__marque {
        display: inline-flex;
        align-items: center;
        gap: var(--ts-espace-2);
        min-width: 0;
        font-size: var(--ts-taille-s);
        letter-spacing: 0.04em;
      }

      .tiroir__fermer {
        min-width: var(--ts-cible-min);
        min-height: var(--ts-cible-min);
        padding: 0;
        justify-content: center;
      }

      .tiroir__croix {
        width: 1.5rem;
        height: 1.5rem;
      }
    }

    /*
     * Sous 600 px : la recherche n'est d'abord qu'un bouton; dépliée, elle prend la rangée entière et
     * remplace le contenu, au lieu de s'y superposer.
     */
    @media (max-width: 599.98px) {
      /*
       * Barre d'application d'une rangée, collée (ADR-0195) : ☰, sigle, recherche, tâches, messages et compte en
       * cibles de 44 px; la langue passe au pied du tiroir. Quatre rangées enroulées prenaient 27 % d'un S21.
       */
      .entete {
        position: sticky;
        padding: var(--ts-espace-2) var(--ts-espace-3);
      }

      /* 8 px entre deux commandes (ADR-0146) : à 4 px, leurs cibles de 44 px se lisaient collées. */
      .entete__barre {
        flex-wrap: nowrap;
        align-items: center;
        gap: var(--ts-espace-2);
      }

      .entete__menu {
        min-width: var(--ts-cible-min);
        padding: 0;
        justify-content: center;
      }

      .marque__nom {
        display: none;
      }

      /* Sous 360 px (iPhone SE), le sigle décoratif cède sa place : six cibles de 44 px espacées de 8 n'y tiennent pas. */
      @media (max-width: 22.4999rem) {
        .entete__marque {
          display: none;
        }

        /*
         * À 320 px, six cibles de 44 px espacées de 8 demandent 304 px : avec 12 px de marge de chaque côté, il n'en
         * restait que 296, et la barre écrasait à zéro l'écart entre la recherche et les tâches. 8 px de marge suffisent.
         */
        .entete {
          padding-inline: var(--ts-espace-2);
        }
      }

      /* Avec la cloche, sept cibles de 44 px espacées de 8 : le sigle cède sa place jusqu'à 380 px (S21 compris). */
      @media (max-width: 23.7499rem) {
        .entete__barre:has(.avec-cloche) .entete__marque {
          display: none;
        }
      }

      .entete__commandes {
        flex-wrap: nowrap;
        gap: var(--ts-espace-2);
      }

      .entete__langue--au-tiroir,
      .entete__chevron {
        display: none;
      }

      .entete__compte {
        min-width: var(--ts-cible-min);
        padding: 0;
        justify-content: center;
      }

      .entete__initiales {
        display: grid;
        place-items: center;
        width: 2rem;
        height: 2rem;
        font-size: var(--ts-taille-xs);
        font-weight: var(--ts-graisse-forte);
        color: var(--ts-accent);
        background: var(--ts-accent-doux);
        border-radius: 50%;
      }

      .tiroir__pied {
        display: flex;
        padding: var(--ts-espace-3);
        border-top: 1px solid var(--ts-bordure);
      }

      .tiroir__langue {
        flex: 1;
        justify-content: flex-start;
      }

      .entete__recherche {
        order: 0;
        flex: 0 0 auto;
        margin-left: auto;
      }

      .entete__recherche.recherche--depliee {
        order: 10;
        flex: 1 1 100%;
      }

      /* Dépliée, la recherche prend une rangée à elle : seule exception à la barre d'une rangée. */
      .entete__barre:has(.recherche--depliee) {
        flex-wrap: wrap;
      }


      .corps--recherche-depliee {
        display: none;
      }

      /* La page publique garde sa pleine largeur : sans « :not », la marge compacte l'encadrait (ADR-0195). */
      .contenu:not(.contenu--pleine-largeur) {
        padding: var(--ts-espace-4) var(--ts-espace-4) var(--ts-espace-6);
      }
    }
  `,
})
export class App implements OnInit {
  protected readonly contexte = inject(ContexteUtilisateur);
  protected readonly etat = inject(EtatDeLaCoquille);
  protected readonly theme = inject(ThemeDeLInterface);
  protected readonly notifications = inject(Notifications);
  protected readonly refusDuServeur = inject(RefusDuServeur);
  protected readonly t = libellesDeLEcran(LIBELLES_DE_LA_COQUILLE, { annonce: false });
  private readonly navigation = inject(NavigationOfferte);
  private readonly ecransOuverts = inject(EcransOuverts);
  private readonly modulesOfferts = inject(ModulesOfferts);
  private readonly libelles = inject(LibellesDeLInterface);
  private readonly session = inject(Session);
  private readonly routeur = inject(Router);
  private readonly document = inject(DOCUMENT);
  private readonly entete = viewChild<ElementRef<HTMLElement>>('entete');
  private readonly pileDesMessages = viewChild<ElementRef<HTMLElement>>('pileDesMessages');

  /**
   * Décalage appliqué à la navigation par ancre, mesuré sur l'en-tête réel.
   *
   * <p>« scroll-margin-top » ne suffit pas : le routeur d'Angular défile avec {@code window.scrollTo}, qui
   * l'ignore. La hauteur est <strong>mesurée</strong>, non écrite en dur : elle change avec la largeur, et
   * quand le panneau du compte ou les résultats de recherche s'ouvrent.
   */
  private readonly defilement = inject(ViewportScroller);

  /** L'autre langue offerte, que propose le sélecteur (ADR-0108). */
  protected readonly langueProposee = computed(() => autreLangue(this.libelles.langueChoisie()));

  /** La langue que le contenu principal annonce : la servie sur un écran traduit, le français ailleurs. */
  protected readonly langueDuContenu = computed(() =>
    langueDuContenu(this.navigation.adresse(), this.libelles.langueServie()),
  );

  /**
   * La coquille de l'application entoure-t-elle l'écran courant ?
   *
   * <p>Non sur la page publique du produit : elle porte son propre en-tête, sa propre navigation et son pied
   * de page. Superposer les deux annoncerait deux fois la même marque.
   */
  protected readonly avecCoquille = computed(() => !estLaPagePublique(this.navigation.adresse()));

  /**
   * Le rail s'affiche dès qu'il a quelque chose à offrir — l'accueil, au moins, à toute personne connectée.
   * Une usagère arrivée sur son espace a donc toujours de quoi en repartir.
   */
  protected readonly avecRail = computed(() => this.avecCoquille() && this.navigation.rail().length > 0);

  /** La recherche d'usager suit l'offre du registre : le serveur décide qui peut chercher un usager. */
  protected readonly rechercheOfferte = computed(() => this.navigation.estOffert('/registre-usagers'));

  protected readonly libelleTheme = computed(() => libelleDuTheme(this.t, this.theme.theme()));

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

  /*
   * La liste des écrans ouverts suit l'identité : chargée à la connexion, oubliée à la déconnexion — celle
   * d'une personne ne doit pas servir à la suivante sur le même poste. Déclarée comme champ : un effet exige
   * un contexte d'injection.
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
   * connexion, dans la langue retenue au profil (ADR-0120), oubliés à la déconnexion.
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

  /*
   * La hauteur de l'en-tête, publiée sur le document : le rail collé se place dessous, et le défilement au
   * focus la réserve (base.css). Mesurée à chaque changement de taille, non une fois.
   */
  private readonly mesureDeLEntete = effect((nettoyer) => {
    const entete = this.entete()?.nativeElement;
    if (entete === undefined) {
      return;
    }
    const racine = this.document.documentElement;
    const observateur = new ResizeObserver(() =>
      racine.style.setProperty('--ts-hauteur-entete', `${entete.getBoundingClientRect().height}px`),
    );
    observateur.observe(entete);
    nettoyer(() => observateur.disconnect());
  });

  /*
   * La hauteur qu'occupe la pile des messages au bas de la fenêtre, publiée sur le document : le panneau des
   * notifications s'arrête au-dessus (« --ts-reserve-des-messages ») au lieu de passer dessous — les deux
   * partagent le coin droit de l'écran (signalé le 2026-12-14).
   */
  private readonly mesureDesMessages = effect((nettoyer) => {
    const pile = this.pileDesMessages()?.nativeElement;
    if (pile === undefined) {
      return;
    }
    const racine = this.document.documentElement;
    const observateur = new ResizeObserver(() => {
      const boite = pile.getBoundingClientRect();
      const reserve = boite.height > 0 ? Math.ceil(window.innerHeight - boite.top) + ECART_AU_DESSUS_DES_MESSAGES : 0;
      racine.style.setProperty('--ts-reserve-des-messages', `${reserve}px`);
    });
    observateur.observe(pile);
    nettoyer(() => observateur.disconnect());
  });

  /* Le tiroir ouvert, la page derrière ne défile plus : le geste reste au tiroir (ADR-0195). */
  private readonly verrouDuDefilement = effect(() => {
    this.document.body.style.overflow = this.etat.menu() ? 'hidden' : '';
  });

  constructor() {
    this.routeur.events
      .pipe(
        filter((evenement): evenement is NavigationEnd => evenement instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      // Un panneau resté ouvert par-dessus l'écran suivant le repousserait sans raison : la navigation referme.
      .subscribe(() => this.etat.fermerTout());
  }

  ngOnInit(): void {
    // Seul un en-tête collé masque le haut d'une section; celui qui défile avec la page ne masque rien.
    this.defilement.setOffset(() => {
      const entete = this.entete()?.nativeElement;
      if (entete === undefined || getComputedStyle(entete).position !== 'sticky') {
        return [0, 0];
      }
      return [0, entete.getBoundingClientRect().height + MARGE_SOUS_L_ENTETE];
    });

    // L'identité vient du service de session, jamais de la coquille : c'est ce qui permet de la remplacer
    // par une connexion OpenID Connect sans toucher à cet écran, et de la simuler dans les scénarios.
    this.session.demarrer();
  }

  /** Échap referme le rail déplié ou le panneau du compte, et rend le focus au bouton qui l'avait ouvert. */
  @HostListener('document:keydown.escape')
  protected aLEchappement(): void {
    const bouton = this.etat.menu() ? 'bouton-menu' : this.etat.compte() ? 'bouton-compte' : null;
    if (bouton === null) {
      return;
    }
    this.etat.fermerTout();
    // Après le rendu : l'en-tête, inerte tant que le tiroir était ouvert, ne recevait pas encore le focus.
    setTimeout(() => this.document.getElementById(bouton)?.focus());
  }

  /** Déplié, le rail reçoit le focus sur sa première entrée : on l'a ouvert pour y aller. */
  protected basculerLeMenu(): void {
    this.etat.basculerLeMenu();
    if (this.etat.menu()) {
      setTimeout(() => this.document.querySelector<HTMLAnchorElement>('#rail a')?.focus());
    }
  }

  /** Referme le tiroir et rend le focus au bouton qui l'avait ouvert (2.4.3). */
  /**
   * Le pointeur ou le focus quitte un message : son compte ne repart que si ni l'un ni l'autre n'y
   * reste — sortir la souris d'un message dont un lien a le focus ne doit pas le fermer sous le clavier.
   */
  protected quitterLeMessage(evenement: Event, identifiant: number): void {
    const message = evenement.currentTarget as HTMLElement;
    const resteLu =
      evenement.type === 'focusout'
        ? message.contains((evenement as FocusEvent).relatedTarget as Node | null) || message.matches(':hover')
        : message.contains(document.activeElement);
    if (!resteLu) {
      this.notifications.reprendre(identifiant);
    }
  }

  protected fermerLeMenu(): void {
    this.etat.fermerTout();
    setTimeout(() => this.document.getElementById('bouton-menu')?.focus());
  }

  /** Deux initiales du nom affiché, pour le bouton du compte en fenêtre compacte (ADR-0195). */
  protected initiales(nom: string): string {
    // « Nom, Prénom » (forme du registre) se lit « Prénom Nom » : les initiales suivent l'ordre parlé.
    const [famille, prenom] = nom.split(',', 2);
    return (prenom === undefined ? famille! : `${prenom} ${famille}`)
      .split(/[\s.-]+/)
      .filter((mot) => /^\p{L}/u.test(mot))
      .slice(0, 2)
      .map((mot) => mot[0]!.toLocaleUpperCase('fr-CA'))
      .join('');
  }

  /** Porte le focus sur le contenu principal, sans passer par la navigation par ancre. */
  protected allerAuContenu(evenement: Event): void {
    evenement.preventDefault();
    const contenu = this.document.getElementById('contenu');
    contenu?.focus();
    contenu?.scrollIntoView({ block: 'start' });
  }

  /** Passe à l'autre langue offerte; les libellés sont relus, sans recharger la page (ADR-0108). */
  protected changerDeLangue(): void {
    const langue = this.langueProposee().code;
    // Sur la connexion ou l'activation, sans session : leurs seuls libellés, lus sans session (ADR-0120).
    if (!this.contexte.utilisateur() && ECRANS_AVANT_CONNEXION.has(this.navigation.adresse().split(/[?#]/)[0] ?? '')) {
      void this.libelles.choisirAvantConnexion(langue);
      return;
    }
    void this.libelles.choisirLaLangue(langue);
  }
}

/** Les écrans publics dont les libellés se lisent avant la connexion (préfixe « ecran.connexion. », ADR-0120). */
const ECRANS_AVANT_CONNEXION: ReadonlySet<string> = new Set(['/connexion', '/activation']);

function estLaPagePublique(adresse: string): boolean {
  const chemin = adresse.split('?')[0] ?? '';
  return chemin === '' || chemin === '/';
}

import { ChangeDetectionStrategy, Component, computed, effect, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DE_LA_COQUILLE } from '../noyau/libelles-de-la-coquille';
import { NavigationOfferte } from '../noyau/navigation-offerte';
import { cheminDe } from '../noyau/rubriques';
import { ServiceMessagerie } from '../fonctionnalites/messagerie/service-messagerie';
import { OffreDesMessages, destinationDesMessages, vuesOffertes } from '../fonctionnalites/messages/offre-des-messages';
import { ReleveDesEchanges } from '../fonctionnalites/messages/releve-des-echanges';
import { ServiceTaches } from '../fonctionnalites/taches/service-taches';

/**
 * Accès « Tâches » et « Messages » de la barre, chacun avec son compte (US-568, maquette § 3); « Messages » réunit
 * les non-lus de la messagerie avec l'usager et des échanges entre intervenants (US-580, maquette E16).
 *
 * <p>Le compte est écrit, non seulement coloré, et la phrase complète est publiée dans une région annoncée :
 * « Messages, 3 » ne dit pas s'il y en a trois ou s'il s'agit du troisième, et une pastille qui apparaît sans
 * être annoncée n'existe pas pour qui ne la voit pas.
 */
@Component({
  selector: 'ts-acces-rapides',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, RouterLinkActive],
  template: `
    @if (tachesOffertes()) {
      <a class="ts-bouton ts-bouton--discret acces" routerLink="/taches" routerLinkActive="acces--actif" [attr.aria-label]="libelleTaches()">
        <svg class="ts-icone-compacte" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><rect x="3.5" y="3.5" width="17" height="17" rx="3" stroke="currentColor" stroke-width="2" fill="none"/><path d="M8 12.5l3 3 5-6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
        <span class="ts-libelle-large">{{ t('coquille.taches') }}</span>
        @if (tachesAVoir() > 0) {
          <span class="acces__compte taches__compte" aria-hidden="true">{{ tachesAVoir() }}</span>
        }
      </a>
      <p class="ts-lecteur-ecran" role="status">{{ libelleTaches() }}</p>
    }
    <!--
      L'indicateur de messages suit la personne partout : un message ne se découvrait autrefois qu'en ouvrant
      le dossier de son destinataire. Il réunit la messagerie avec l'usager et les échanges entre intervenants
      (US-580), et mène à la page « Messages ».
    -->
    @if (destinationDesMessages(); as destination) {
      <a
        class="ts-bouton ts-bouton--discret acces messagerie"
        [routerLink]="destination"
        [class.acces--actif]="surLaPageMessages()"
        [attr.aria-label]="libelleMessagerie()"
      >
        <svg class="ts-icone-compacte" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><rect x="3" y="5.5" width="18" height="13" rx="2" stroke="currentColor" stroke-width="2" fill="none"/><path d="M3.5 7l8.5 6 8.5-6" stroke="currentColor" stroke-width="2" stroke-linejoin="round" fill="none"/></svg>
        <span class="ts-libelle-large">{{ t('coquille.messagerie') }}</span>
        @if (nonLus() > 0) {
          <span class="acces__compte messagerie__compte" aria-hidden="true">{{ nonLus() }}</span>
        }
      </a>
      <p class="ts-lecteur-ecran" role="status">{{ libelleMessagerie() }}</p>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .acces {
      text-decoration: none;
    }

    .acces--actif {
      color: var(--ts-accent);
      background: var(--ts-accent-doux);
    }

    /* Le contraste du chiffre est celui du texte inversé sur l'accent, calculé une fois dans les jetons. */
    .acces__compte {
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

    /* Fenêtre compacte (ADR-0195) : icône de 44 px, le compte en pastille sur son coin; le nom accessible garde le libellé. */
    @media (max-width: 599.98px) {
      :host {
        flex-wrap: nowrap;
        gap: var(--ts-espace-2);
      }

      .acces {
        position: relative;
        min-width: var(--ts-cible-min);
        padding: 0;
        justify-content: center;
      }

      .acces__compte {
        position: absolute;
        top: 2px;
        right: 0;
      }
    }
  `,
})
export class AccesRapides {
  protected readonly t = libellesDeLEcran(LIBELLES_DE_LA_COQUILLE);
  private readonly messagerie = inject(ServiceMessagerie);
  private readonly echanges = inject(ReleveDesEchanges);
  private readonly offre = inject(OffreDesMessages);
  private readonly taches = inject(ServiceTaches);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly navigation = inject(NavigationOfferte);

  /** Le serveur décide : l'accès n'apparaît que si l'écran des tâches est offert. */
  protected readonly tachesOffertes = computed(() => this.navigation.estOffert('/taches'));
  /**
   * Les tâches ouvertes que la personne n'a pas encore ouvertes (US-632) : la pastille tombe quand on ouvre une tâche,
   * monte quand une autre personne en confie une. Le nombre des ouvertes, lui, se lit sur l'écran des tâches.
   */
  protected readonly tachesAVoir = computed(() => this.taches.compteurs()?.aVoir ?? 0);

  protected readonly libelleTaches = computed(() => {
    const nombre = this.tachesAVoir();
    if (nombre === 0) {
      return this.t('coquille.taches.aucune');
    }
    return nombre === 1 ? this.t('coquille.taches.une') : this.t('coquille.taches.plusieurs', { nombre });
  });

  /** Les non-lus réunis : la messagerie avec l'usager et les échanges entre intervenants. */
  protected readonly nonLus = computed(() => this.messagerie.messagesNonLus() + this.echanges.nonLus());

  /**
   * Où mène « Messages » : la vue de la page qui a du non-lu, sinon la première offerte; rien si aucune ne l'est.
   *
   * <p>Le magasinier, l'administration des comptes et l'extraction n'ont ni correspondance ni avis : leur montrer
   * « Messages » qui ouvre sur un refus serait pire que de ne rien montrer.
   */
  protected readonly destinationDesMessages = computed(() =>
    this.contexte.utilisateur() === null
      ? null
      : destinationDesMessages(this.offre.offre(), {
        echanges: this.echanges.nonLus(),
        messagerie: this.messagerie.messagesNonLus(),
      }),
  );

  /** Sur l'une des vues de la page « Messages », l'accès est marqué comme actif. */
  protected readonly surLaPageMessages = computed(() => {
    const chemin = cheminDe(this.navigation.adresse());
    return vuesOffertes(this.offre.offre()).some((une) => chemin === une.chemin || chemin.startsWith(une.chemin + '/'));
  });

  protected readonly libelleMessagerie = computed(() => {
    const nombre = this.nonLus();
    if (nombre === 0) {
      return this.t('coquille.messagerie.aucun');
    }
    return nombre === 1
      ? this.t('coquille.messagerie.un')
      : this.t('coquille.messagerie.plusieurs', { nombre: String(nombre) });
  });

  /*
   * Les relevés ne démarrent qu'une fois l'identité connue, et s'arrêtent à la déconnexion : les lancer d'emblée
   * produirait une requête refusée à chaque affichage de la page de connexion.
   */
  private readonly suiviDeLaMessagerie = effect(() => {
    if (this.contexte.utilisateur() && this.offre.messagerie()) {
      this.messagerie.demarrer();
    } else {
      this.messagerie.arreter();
    }
  });

  private readonly suiviDesEchanges = effect(() => {
    if (this.contexte.utilisateur() && this.offre.echanges()) {
      this.echanges.demarrer();
    } else {
      this.echanges.arreter();
    }
  });

  /* Les compteurs de tâches suivent l'identité et l'offre, relevés chaque minute comme les messages (US-632). */
  private readonly suiviDesTaches = effect(() => {
    if (this.contexte.utilisateur() && this.tachesOffertes()) {
      this.taches.demarrerLeReleve();
    } else {
      this.taches.arreterLeReleve();
    }
  });
}

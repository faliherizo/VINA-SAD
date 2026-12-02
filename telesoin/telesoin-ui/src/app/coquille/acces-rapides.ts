import { ChangeDetectionStrategy, Component, computed, effect, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DE_LA_COQUILLE } from '../noyau/libelles-de-la-coquille';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { NavigationOfferte } from '../noyau/navigation-offerte';
import { ServiceMessagerie } from '../fonctionnalites/messagerie/service-messagerie';
import { ServiceTaches } from '../fonctionnalites/taches/service-taches';

/**
 * Accès « Tâches » et « Messages » de la barre, chacun avec son compte (US-568, maquette § 3).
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
        {{ t('coquille.taches') }}
        @if (tachesOuvertes() > 0) {
          <span class="acces__compte" aria-hidden="true">{{ tachesOuvertes() }}</span>
        }
      </a>
    }
    <!--
      L'indicateur de messagerie suit la personne partout : un message ne se découvrait autrefois qu'en ouvrant
      le dossier de son destinataire.
    -->
    @if (messagerie.messagesNonLus() > 0 || peutCorrespondre()) {
      <a
        class="ts-bouton ts-bouton--discret acces messagerie"
        routerLink="/messagerie"
        routerLinkActive="acces--actif"
        [attr.aria-label]="libelleMessagerie()"
      >
        {{ t('coquille.messagerie') }}
        @if (messagerie.messagesNonLus() > 0) {
          <span class="acces__compte messagerie__compte" aria-hidden="true">{{ messagerie.messagesNonLus() }}</span>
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
  `,
})
export class AccesRapides {
  protected readonly t = libellesDeLEcran(LIBELLES_DE_LA_COQUILLE);
  protected readonly messagerie = inject(ServiceMessagerie);
  private readonly taches = inject(ServiceTaches);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly modulesOfferts = inject(ModulesOfferts);
  private readonly navigation = inject(NavigationOfferte);

  /** Le serveur décide : l'accès n'apparaît que si l'écran des tâches est offert. */
  protected readonly tachesOffertes = computed(() => this.navigation.estOffert('/taches'));
  protected readonly tachesOuvertes = computed(() => this.taches.compteurs()?.ouvertes ?? 0);

  protected readonly libelleTaches = computed(() => {
    const nombre = this.tachesOuvertes();
    if (nombre === 0) {
      return this.t('coquille.taches.aucune');
    }
    return nombre === 1 ? this.t('coquille.taches.une') : this.t('coquille.taches.plusieurs', { nombre });
  });

  /**
   * Ce profil correspond-il avec quelqu'un ?
   *
   * <p>Le magasinier, l'administration des comptes et l'extraction n'ont pas de correspondance : leur montrer
   * « Messages » qui ouvre sur un refus serait pire que de ne rien montrer. Il faut aussi que l'établissement
   * offre la messagerie (FONC-T06); pour l'usager et le proche, la fonctionnalité « messagerie avec l'usager »,
   * que l'exploitation peut retirer (US-567).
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
   * Le relevé de la messagerie ne démarre qu'une fois l'identité connue, et s'arrête à la déconnexion : le
   * lancer d'emblée produirait une requête refusée à chaque affichage de la page de connexion.
   */
  private readonly suiviDeLaMessagerie = effect(() => {
    if (this.contexte.utilisateur() && this.peutCorrespondre()) {
      this.messagerie.demarrer();
    } else {
      this.messagerie.arreter();
    }
  });

  /* Les compteurs de tâches suivent l'identité et l'offre; l'écran des tâches les relit ensuite lui-même. */
  private readonly suiviDesTaches = effect(() => {
    if (this.contexte.utilisateur() && this.tachesOffertes()) {
      void this.taches.rafraichirLesCompteurs();
    }
  });
}

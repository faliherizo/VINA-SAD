import { Injectable, computed, inject } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../../noyau/modules-offerts';
import { NavigationOfferte } from '../../noyau/navigation-offerte';

/** Les vues de la page « Messages » (maquette E16), chacune à son adresse. */
export type VueDesMessages = 'echanges' | 'messagerie' | 'avis';

/**
 * Les vues dans l'ordre de la maquette : les conversations d'abord (③ ④), les avis ensuite (⑤). Les échanges et la
 * messagerie gardent l'adresse qui était la leur; les avis réunis, qui n'en avaient pas, prennent celle de la page.
 */
export const VUES_DES_MESSAGES: readonly { readonly vue: VueDesMessages; readonly chemin: string }[] = [
  { vue: 'echanges', chemin: '/echanges' },
  { vue: 'messagerie', chemin: '/messagerie' },
  { vue: 'avis', chemin: '/messages' },
];

/** Les sources d'avis que la personne peut lire, chacune décidée par ce qui lui est offert. */
export interface SourcesDAvis {
  readonly affectations: boolean;
  readonly notifications: boolean;
  readonly changements: boolean;
  readonly corrections: boolean;
  readonly taches: boolean;
  readonly portail: boolean;
}

/** Ce que la page « Messages » offre à la personne connectée. */
export interface Offre {
  readonly echanges: boolean;
  readonly messagerie: boolean;
  readonly sources: SourcesDAvis;
}

/** Les avis sont offerts dès qu'une de leurs sources l'est. */
export function avisOfferts(offre: Offre): boolean {
  return Object.values(offre.sources).some((offerte) => offerte);
}

/** Les vues offertes, dans l'ordre de la page. */
export function vuesOffertes(offre: Offre): readonly { readonly vue: VueDesMessages; readonly chemin: string }[] {
  const offertes: Readonly<Record<VueDesMessages, boolean>> = {
    echanges: offre.echanges,
    messagerie: offre.messagerie,
    avis: avisOfferts(offre),
  };
  return VUES_DES_MESSAGES.filter((une) => offertes[une.vue]);
}

/**
 * Où mène l'entrée « Messages » de la barre : à la première vue qui a du non-lu, sinon à la première offerte.
 * « Messages, 2 non lus » qui ouvrirait une vue sans rien de neuf obligerait à chercher où ils sont.
 */
export function destinationDesMessages(
  offre: Offre,
  nonLus: Readonly<Partial<Record<VueDesMessages, number>>>,
): string | null {
  const offertes = vuesOffertes(offre);
  const avecDuNonLu = offertes.find((une) => (nonLus[une.vue] ?? 0) > 0);
  return (avecDuNonLu ?? offertes[0])?.chemin ?? null;
}

/**
 * L'offre de la page « Messages » (US-580, maquette E16) : le serveur décide de chaque écran réuni
 * (`NavigationOfferte`), et la page ne fait que les ranger. Une seule lecture pour la barre et pour la page : deux
 * filtres finiraient par diverger, et la barre mènerait à une vue que la page refuse.
 */
@Injectable({ providedIn: 'root' })
export class OffreDesMessages {
  private readonly navigation = inject(NavigationOfferte);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly modulesOfferts = inject(ModulesOfferts);

  /**
   * La messagerie avec l'usager : l'écran offert, et le module que l'établissement offre (FONC-T06); pour l'usager
   * et le proche, la fonctionnalité « messagerie avec l'usager », que l'exploitation peut retirer (US-567).
   */
  readonly messagerie = computed(
    () =>
      this.navigation.estOffert('/messagerie') &&
      this.modulesOfferts.aMontrer('communication') === true &&
      (!this.contexte.possedeUnDes('ROLE_TS_USAGER', 'ROLE_TS_PROCHE') ||
        this.modulesOfferts.aMontrer('communication.messagerieUsager') === true),
  );

  /** Les échanges sécurisés : l'écran offert à l'équipe, ou le portail qui y mène le partenaire (US-578). */
  readonly echanges = computed(
    () => this.navigation.estOffert('/echanges') || this.navigation.estOffert('/portail-partenaire'),
  );

  readonly offre = computed<Offre>(() => ({
    echanges: this.echanges(),
    messagerie: this.messagerie(),
    sources: {
      affectations: this.navigation.estOffert('/agenda'),
      // La coquille ne reçoit les notifications poussées qu'à qui l'agenda ou les routes sont ouverts (ADR-0095).
      notifications: this.navigation.estOffert('/agenda') || this.navigation.estOffert('/routes'),
      changements: this.navigation.estOffert('/changements-de-situation'),
      // Les corrections ne sont lues que par qui peut les trancher, comme sur la page Services rendus (US-577).
      corrections:
        this.navigation.estOffert('/services-rendus') &&
        this.contexte.possedeLaPermission('services-rendus.corrections.approuver', 'ROLE_TS_PILOTAGE'),
      taches: this.navigation.estOffert('/taches'),
      portail: this.navigation.estOffert('/portail-partenaire'),
    },
  }));
}

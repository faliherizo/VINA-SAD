import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from './configuration';
import { Role } from './contexte-utilisateur';
import { EntreeDeNavigation, PLAN_DE_NAVIGATION } from './plan-de-navigation';

/** Un écran que le serveur déclare ouvert à la personne connectée (US-105). */
export interface EcranOuvert {
  readonly chemin: string;
  readonly module: string;
}

/**
 * Écrans que le serveur ouvre à la personne connectée — modules actifs de son établissement, rôles
 * et permissions (US-105, DYN-09, FONC-T06).
 *
 * <p>Le serveur est la seule source : un module désactivé disparaît du menu au chargement suivant,
 * au lieu d'offrir un écran dont chaque action répondrait « Fonction non offerte ».
 *
 * <p>Tant que la réponse n'est pas connue — ou si elle n'a pas pu l'être —, rien n'est masqué :
 * le filtre par rôle du plan s'applique seul, et l'API refuse ce qu'elle doit refuser. Masquer tout
 * le menu parce qu'une requête a échoué transformerait une panne passagère en écran vide.
 */
@Injectable({ providedIn: 'root' })
export class EcransOuverts {
  private readonly http = inject(HttpClient);
  private readonly ouverts = signal<ReadonlySet<string> | null>(null);
  private chargement: Promise<void> | null = null;

  /** Décision du serveur pour ce chemin, ou {@code null} tant que sa réponse n'est pas connue. */
  ouvertParLeServeur(chemin: string): boolean | null {
    const ouverts = this.ouverts();
    return ouverts === null ? null : ouverts.has(chemin);
  }

  /**
   * Une entrée du menu est-elle à montrer (DYN-09, incrément 2) ?
   *
   * <p>La réponse du serveur fait foi : elle tient compte des rôles, des permissions et des modules
   * actifs — c'est ce qui montre à un rôle personnalisé les écrans de ses permissions, sans rôle
   * codé. Tant qu'elle n'est pas connue, les rôles du plan servent de premier filtre.
   *
   * <p>Un même écran figure parfois dans deux groupes, présenté à deux publics (la messagerie de
   * l'usager, celle de l'équipe) : chacun voit l'entrée de ses rôles. Qui n'a aucun de ces rôles —
   * l'écran lui est ouvert par permission — ne le voit qu'une fois, dans le dernier groupe, celui
   * de l'équipe.
   */
  estVisible(entree: EntreeDeNavigation, possede: (roles: readonly Role[]) => boolean): boolean {
    const servi = this.ouvertParLeServeur(entree.chemin);
    if (servi === null) {
      return possede(entree.roles);
    }
    if (!servi) {
      return false;
    }
    if (possede(entree.roles)) {
      return true;
    }
    const memeEcran = entreesDuChemin(entree.chemin);
    return !memeEcran.some((autre) => possede(autre.roles)) && memeEcran.at(-1) === entree;
  }

  /** Charge la liste une fois par session; les appels concurrents attendent la même requête. */
  charger(): Promise<void> {
    this.chargement ??= firstValueFrom(
      this.http.get<readonly EcranOuvert[]>(urlApi('/api/navigation'), {
        params: new HttpParams().set('surface', 'WEB'),
      }),
    ).then(
      (ecrans) => this.ouverts.set(new Set(ecrans.map((ecran) => ecran.chemin))),
      () => {
        this.ouverts.set(null);
        this.chargement = null;
      },
    );
    return this.chargement;
  }

  /** À la déconnexion, ou quand l'identité change : la liste suivante sera celle d'un autre. */
  oublier(): void {
    this.ouverts.set(null);
    this.chargement = null;
  }
}

/** Entrées du plan qui présentent ce chemin, dans l'ordre du plan. */
export function entreesDuChemin(chemin: string): readonly EntreeDeNavigation[] {
  return PLAN_DE_NAVIGATION.flatMap((groupe) => groupe.entrees).filter((entree) => entree.chemin === chemin);
}

/** Rôles qui ouvrent ce chemin d'après le plan, toutes entrées confondues. */
export function rolesDuChemin(chemin: string): readonly Role[] {
  return [...new Set(entreesDuChemin(chemin).flatMap((entree) => entree.roles))];
}

/**
 * Sous-chemins qui ne relèvent pas de l'entrée qui les préfixe : l'écran d'un objet, ouvert depuis des écrans de
 * publics différents, et dont l'accès se décide objet par objet au serveur.
 *
 * <p>Le service rendu d'une occurrence s'ouvre depuis l'agenda (l'équipe) et depuis le portail partenaire (critères
 * 7.6 et 8.5, ADR-0047) : rattaché à « /agenda », il était refusé au partenaire à qui le portail l'offre.
 */
const ECRANS_D_UN_OBJET: readonly RegExp[] = [/^\/agenda\/occurrences\/[^/]+\/service-rendu$/];

/**
 * Écrans qu'un autre écran offert ouvre aussi, sans les offrir au menu (US-578, US-580) : le partenaire entre aux
 * échanges par son portail — le serveur l'y admet par la permission du portail et les seuls groupes où l'établissement
 * l'invite (ADR-0182), sans lui déclarer l'écran. Sans cette porte, le lien « Échanges » du portail menait à un refus.
 */
const ECRANS_OUVERTS_PAR_UN_AUTRE: ReadonlyMap<string, string> = new Map([['/echanges', '/portail-partenaire']]);

/** L'écran offert qui ouvre aussi cette entrée du plan, s'il en est un. */
export function porteDeLEcran(entree: string): string | null {
  return ECRANS_OUVERTS_PAR_UN_AUTRE.get(entree) ?? null;
}

/**
 * Adresses déplacées par la refonte (ADR-0181, décision 5), vers l'entrée du plan qu'elles gardent tant que le plan
 * et le serveur nomment l'ancienne : la garde, l'aide et le rail les traitent comme avant.
 *
 * <p>US-574 : les listes d'attente sont devenues une vue de la page Demandes; rattachées à « /demandes » par leur
 * préfixe, elles s'ouvriraient sous la permission de la file au lieu de la leur (`demandes.listes-d-attente.consulter`).
 * US-577 : de même, le suivi des interventions et les factures des prestataires, devenus des vues de la page Services
 * rendus, gardent l'entrée et la permission qui étaient les leurs. US-579 : la configuration des types et des gabarits
 * de plan, sortie de l'écran des plans vers l'administration, garde son entrée.
 */
const ADRESSES_DEPLACEES: ReadonlyMap<string, string> = new Map([
  ['/demandes/listes-d-attente', '/listes-d-attente'],
  ['/services-rendus/suivi-des-interventions', '/suivi-des-interventions'],
  ['/services-rendus/factures-des-prestataires', '/factures-des-prestataires'],
  ['/parametrage/types-de-plan', '/plans-d-intervention'],
]);

/**
 * Entrée du plan qui couvre une adresse : la plus longue dont l'adresse est le chemin ou un
 * sous-chemin — « /exploitation/modules » relève de son entrée, non de « /exploitation ».
 */
export function entreeDuPlan(url: string): string | null {
  const lu = url.split(/[?#]/)[0] ?? '';
  const chemin = ADRESSES_DEPLACEES.get(lu) ?? lu;
  if (ECRANS_D_UN_OBJET.some((motif) => motif.test(chemin))) {
    return null;
  }
  let retenue: string | null = null;
  for (const groupe of PLAN_DE_NAVIGATION) {
    for (const entree of groupe.entrees) {
      const couvre = chemin === entree.chemin || chemin.startsWith(entree.chemin + '/');
      if (couvre && (retenue === null || entree.chemin.length > retenue.length)) {
        retenue = entree.chemin;
      }
    }
  }
  return retenue;
}

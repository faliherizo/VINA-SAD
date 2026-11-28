import { Page } from '@playwright/test';

import annule from '../donnees/changement-annule.json' with { type: 'json' };
import { simulerLApi } from './api-simulee';
import { simulerLesInterfaces } from './interfaces-simulees';
import { TACHE_SYNCHRONISATION } from './reconciliation-simulee';
import { RELEVE_DES_ANOMALIES } from './routes-simulees';
import { simulerLeTempsReel } from './temps-reel-simule';

/**
 * Simulations propres aux cas fonctionnels des sections 5 et 6 du Devis
 * (`e2e/exigences/fonctionnelles/cas-sections-05-a-06.md`).
 *
 * <p>Le reste vient du double d'API commun : ce fichier ne porte que ce qu'un cas nomme dans ses données — des
 * options du double (une file de tâches, un historique) et des refus du serveur que le double ne produit pas de
 * lui-même. Chaque refus reprend mot pour mot le message du domaine qui le lève, pour ne rien inventer.
 */
export type OptionsDuDouble = NonNullable<Parameters<typeof simulerLApi>[1]>;

/** Tâche ponctuelle à faire, à échéance, dont l'achèvement exige la note de réalisation (5.7). */
const TACHE_PONCTUELLE = {
  identifiant: 'c0000000-0000-4000-8000-000000000501',
  usager: '11111111-1111-4111-8111-111111111111',
  nomUsager: 'Tremblay, Louise',
  libelle: 'Rappeler pour la saturation',
  echeance: '2026-12-01T23:59:00Z',
  assigneA: 'inf.tremblay',
  equipeAssignee: null,
  etat: 'A_FAIRE',
  libelleEtat: 'À faire',
  origine: 'MANUELLE',
  libelleOrigine: 'Ouverte à la main',
  enRetard: false,
  motifDeCloture: null,
  creePar: 'inf.tremblay',
  creeeA: '2026-11-23T09:00:00Z',
  etatDuCycle: 'A_FAIRE',
  transitions: [
    { code: 'DEMARRER', libelle: 'Démarrer', motifExige: false, realisationExigee: false },
    { code: 'TERMINER', libelle: 'Terminer', motifExige: false, realisationExigee: true },
    { code: 'ANNULER', libelle: 'Annuler', motifExige: true, realisationExigee: false },
  ],
  // Critère 5.5 : la règle de l'établissement exige le motif d'une réassignation.
  motifDeReassignationExige: true,
};

/** Historique de la tâche : ouverture, puis achèvement documenté (constat, durée, heure de l'établissement). */
const HISTORIQUE_ACHEVE = {
  complet: true,
  transitions: [
    { nature: 'OUVERTURE', intervenantAvant: null, intervenantApres: null, de: null, libelleDe: null,
      vers: 'A_FAIRE', libelleVers: 'À faire', transition: null, libelleTransition: null, versionDuCycle: 1,
      auteur: 'inf.tremblay', survenueA: '2026-11-23T14:00:00Z', motif: null, realisation: null },
    { nature: 'TRANSITION', intervenantAvant: null, intervenantApres: null, de: 'A_FAIRE', libelleDe: 'À faire',
      vers: 'FAITE', libelleVers: 'Faite', transition: 'TERMINER', libelleTransition: 'Terminer', versionDuCycle: 1,
      auteur: 'inf.tremblay', survenueA: '2026-11-24T15:00:00Z', motif: null,
      realisation: { constat: 'Usager joint, saturation stable à 94 %', dureeEnMinutes: 20,
        realiseeLe: '2026-11-24T10:30:00', fuseau: 'America/Toronto', realiseeA: '2026-11-24T15:30:00Z' } },
  ],
};

const page1 = (elements: readonly unknown[]) => ({ elements, numeroPage: 0, taillePage: 25, total: elements.length });

/** Options du double nommées par les cas (champ « options » des données). */
export const OPTIONS_NOMMEES: Readonly<Record<string, OptionsDuDouble>> = {
  'tache-ponctuelle': { taches: page1([TACHE_PONCTUELLE]), historiqueTache: HISTORIQUE_ACHEVE },
  'tache-de-synchronisation': { taches: page1([TACHE_SYNCHRONISATION]) },
};

/**
 * Refus de l'ordre d'une route modifiée à la main (critère 6.2, ADR-0073) : message de
 * `ModificationDeRoute` quand une visite arriverait après sa fenêtre. Déclarée après le double, elle prend le pas
 * sur sa modification acceptée.
 */
async function modificationDeRouteRefusee(page: Page): Promise<void> {
  await page.route('**/api/planification/equipes/*/routes/modification', (route) => route.fulfill({
    status: 422,
    contentType: 'application/problem+json',
    json: { status: 422, title: 'Règle métier', detail: 'Dans cet ordre, la visite 2 arriverait après sa fenêtre.' },
  }));
}

/**
 * Hospitalisation déjà décidée (services suspendus), puis annulée par sa source : ADT^A11 de DCI_CHU (critère 5.4,
 * US-465). Mêmes données que `scenarios/interfaces.spec.ts`; déclarées après le double, elles s'ajoutent aux siennes.
 */
async function changementAnnuleParLaSource(page: Page): Promise<void> {
  await simulerLesInterfaces(page, [structuredClone(annule)]);
}

/** File individuelle des notifications de la personne connectée (ADR-0095). */
const FILE_DES_NOTIFICATIONS = '/user/queue/notifications';

/**
 * L'avis que la veille de l'agenda dépose (critère 6.7, ADR-0109) : le sujet `INTERVENTION_A_PLANIFIER` et son texte,
 * fixés par `SujetDeNotification` — sans usager, ni lieu, ni heure.
 */
const AVIS_DE_LA_VEILLE = {
  identifiant: 'b6700000-0000-4000-8000-000000000003',
  sujet: 'INTERVENTION_A_PLANIFIER',
  titre: 'Une intervention reste à planifier',
  corps: "Ouvrez l'écran des routes pour voir les anomalies.",
  lien: '/routes',
  le: '2026-11-24T09:15:00',
};

/** L'intervention que la veille a trouvée sans intervenant : son intervenant a quitté l'équipe. */
const ANOMALIE_DE_LA_VEILLE = {
  occurrence: 'o7000000-0000-4000-8000-000000000004', jour: '2026-11-25', debut: '2026-11-25T14:00',
  lieu: '25, rue Saint-Germain, Rimouski', nature: 'NON_ASSIGNEE', enClair: 'Intervention prévue que personne ne tient',
  intervenant: null, autre: null, raison: null,
};

/**
 * Passage de la veille de l'agenda hors de tout calcul de plan (critère 6.7, ADR-0109) : le courtier temps réel
 * publie son avis dès que l'application s'abonne à la file de la personne, et le relevé des anomalies compte
 * désormais l'intervention que personne ne tient. Le déclenchement de la veille est éprouvé côté serveur
 * (`VeilleDeLaPlanificationSurPostgresTest`); ce cas en éprouve l'effet visible.
 */
async function avisDeLaVeille(page: Page): Promise<void> {
  const courtier = await simulerLeTempsReel(page);
  void courtier.attendreLAbonnement(FILE_DES_NOTIFICATIONS)
    .then(() => courtier.publier(FILE_DES_NOTIFICATIONS, AVIS_DE_LA_VEILLE))
    // Sans abonnement, l'avis n'est jamais publié : c'est l'étape « voir » du cas qui échoue, en le disant.
    .catch(() => undefined);
  await page.route('**/api/planification/equipes/*/anomalies', (route) => route.fulfill({ json: {
    ...RELEVE_DES_ANOMALIES, anomalies: [...RELEVE_DES_ANOMALIES.anomalies, ANOMALIE_DE_LA_VEILLE] } }));
}

/** Simulations nommées par les cas (champ « simulations » des données), appliquées après le double commun. */
export const SIMULATIONS_NOMMEES: Readonly<Record<string, (page: Page) => Promise<void>>> = {
  'modification-de-route-refusee': modificationDeRouteRefusee,
  'changement-annule-par-la-source': changementAnnuleParLaSource,
  'avis-de-la-veille': avisDeLaVeille,
};

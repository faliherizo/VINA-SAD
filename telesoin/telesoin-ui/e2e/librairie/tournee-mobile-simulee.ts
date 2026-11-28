import { Page, Route } from '@playwright/test';

/**
 * Serveur simulé de l'application mobile de l'intervenant (« Ma tournée », critères 6.4, 6.8 et 6.9), pour les cas
 * 📱 de la campagne des exigences fonctionnelles (`e2e/exigences/fonctionnelles/cas-sections-05-a-06.md`).
 *
 * <p>Il rend la session, les onglets et le paquet de tournée décrits par les données, et répond aux lots de
 * synchronisation (`POST /api/terrain/synchronisations`) saisie par saisie, selon l'issue que le cas fixe pour chaque
 * nature — appliquée par défaut, en conflit avec sa tâche de réconciliation, ou refusée. Chaque lot reçu est gardé :
 * c'est ce qu'un cas constate pour dire « rien n'est parti » ou « la file est partie d'elle-même ».
 *
 * <p>Le réseau se coupe des deux côtés. `context.setOffline` dit à l'application qu'elle est hors ligne (NetInfo), mais
 * une requête que `page.route` intercepte aboutit quand même : sans plus, une saisie « hors ligne » partirait. Coupé,
 * le serveur simulé fait donc échouer chaque requête comme le ferait un téléphone en mode avion.
 */

export type IssueDeSaisie = 'APPLIQUEE' | 'EN_CONFLIT' | 'REFUSEE';

/** Les actions que l'interprète des cas 📱 sait exécuter; l'essai de cohérence des données les vérifie. */
export const ACTIONS_MOBILES: readonly string[] = [
  'seConnecter', 'voir', 'nePasVoir', 'cliquer', 'saisir', 'horsLigne', 'enLigne', 'envoi', 'aucunEnvoi', 'etat',
];

export interface DonneesDeLApplicationMobile {
  readonly session: unknown;
  readonly onglets: readonly string[];
  readonly tournee: unknown;
  readonly tacheDeReconciliation: string;
}

/** Une saisie telle que l'application l'envoie : seuls les champs que la simulation lit. */
export interface SaisieRecue {
  readonly identifiantClient: string;
  readonly nature: string;
}

export interface ServeurDeTournee {
  /** Les lots reçus, dans l'ordre d'arrivée. */
  readonly lots: readonly (readonly SaisieRecue[])[];
  /** Coupe ou rétablit le réseau, pour l'application comme pour le serveur simulé. */
  basculerLeReseau(enLigne: boolean): Promise<void>;
}

/** Motif rendu pour une saisie en conflit, celui que la réconciliation reprend (critère 6.9). */
const MOTIF_DU_CONFLIT = 'Le service a changé depuis le téléchargement de la tournée.';
const MOTIF_DU_REFUS = 'Saisie refusée par le serveur.';

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

function resultat(saisie: SaisieRecue, issue: IssueDeSaisie, tache: string) {
  return {
    identifiantClient: saisie.identifiantClient,
    issue,
    dejaRecue: false,
    motif: issue === 'EN_CONFLIT' ? MOTIF_DU_CONFLIT : issue === 'REFUSEE' ? MOTIF_DU_REFUS : null,
    tache: issue === 'EN_CONFLIT' ? tache : null,
  };
}

/**
 * Installe le serveur simulé. `issues` donne l'issue de chaque nature de saisie (`CONFIRMATION_DE_SERVICE`,
 * `NOTE_D_INTERVENTION`, `FORMULAIRE`); une nature absente est appliquée.
 */
export async function simulerLaTourneeMobile(
  page: Page,
  donnees: DonneesDeLApplicationMobile,
  issues: Readonly<Record<string, IssueDeSaisie>> = {},
): Promise<ServeurDeTournee> {
  const lots: SaisieRecue[][] = [];
  let enLigne = true;
  const synchroniser = (route: Route) => {
    const { saisies } = route.request().postDataJSON() as { saisies: SaisieRecue[] };
    lots.push(saisies);
    return route.fulfill(json({ resultats: saisies.map((saisie) =>
      resultat(saisie, issues[saisie.nature] ?? 'APPLIQUEE', donnees.tacheDeReconciliation)) }));
  };
  await page.route('**/api/**', (route) => {
    if (!enLigne) return route.abort('internetdisconnected');
    const url = route.request().url();
    if (url.includes('/api/terrain/synchronisations')) return synchroniser(route);
    if (url.includes('/api/terrain/tournee')) return route.fulfill(json(donnees.tournee));
    if (url.includes('/api/navigation')) {
      return route.fulfill(json(donnees.onglets.map((chemin) => ({ chemin, module: 'simule' }))));
    }
    if (url.includes('/api/session')) return route.fulfill(json(donnees.session));
    return route.fulfill(json(url.includes('/messages') ? { elements: [], page: 0, taille: 50, total: 0 } : []));
  });
  return {
    lots,
    async basculerLeReseau(etat) {
      enLigne = etat;
      await page.context().setOffline(!etat);
    },
  };
}

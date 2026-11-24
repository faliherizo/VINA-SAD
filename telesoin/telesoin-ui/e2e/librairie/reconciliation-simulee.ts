import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';

/**
 * Doublure de la réconciliation des saisies de terrain en conflit (critère 6.9, ADR-0084), avec un état propre à
 * la page que les décisions modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : appliquer renvoie la version lue, refusée (409) si
 * elle n'est plus la version du service; écarter exige un motif; une seule décision; la décision achève la tâche.
 */

export const TACHE_DE_RECONCILIATION = 'c0000000-0000-4000-8000-000000000436';
/** Une tâche dont le service a encore changé entre la lecture et la décision. */
export const TACHE_DEVANCEE = 'c0000000-0000-4000-8000-000000000437';

/** La tâche telle que la file la montre, née d'une synchronisation. */
export const TACHE_SYNCHRONISATION = {
  identifiant: TACHE_DE_RECONCILIATION,
  usager: '11111111-1111-4111-8111-111111111111',
  nomUsager: 'Tremblay, Louise',
  libelle: 'Saisie hors ligne à réconcilier (confirmation de service) : version 0 attendue, 1 trouvée',
  echeance: '2026-11-25T15:00:00Z',
  assigneA: null,
  equipeAssignee: 'e0000000-0000-4000-8000-000000000001',
  etat: 'A_FAIRE',
  libelleEtat: 'À faire',
  origine: 'SYNCHRONISATION',
  libelleOrigine: 'Saisie de terrain à réconcilier',
  enRetard: false,
  motifDeCloture: null,
  creePar: 'inf.terrain',
  creeeA: '2026-11-24T14:00:00Z',
  etatDuCycle: 'A_FAIRE',
  transitions: [],
  motifDeReassignationExige: true,
};

function conflit(tache: string) {
  return {
    tache,
    occurrence: 'e3100000-0000-4000-8000-000000000001',
    usager: '11111111-1111-4111-8111-111111111111',
    intervenant: 'inf.terrain',
    nature: 'CONFIRMATION_DE_SERVICE',
    libelleNature: 'Confirmation de service',
    saisieA: '2026-11-24T14:55:00Z',
    recueA: '2026-11-24T19:00:00Z',
    motifDuConflit: 'Le service de cette visite a été confirmé ou corrigé depuis le téléchargement de la tournée '
      + '(version 0 attendue, 1 trouvée).',
    saisie: [
      { libelle: 'Statut', valeur: 'Réalisé' },
      { libelle: 'Début', valeur: '2026-11-24 09:00' },
      { libelle: 'Fin', valeur: '2026-11-24 09:35' },
    ],
    serveur: [
      { libelle: 'Jour', valeur: '2026-11-24' },
      { libelle: 'Prévu', valeur: '2026-11-24 09:00 – 2026-11-24 10:00' },
      { libelle: 'Service', valeur: 'Soins infirmiers' },
      { libelle: 'Version', valeur: '1 (en vigueur)' },
      { libelle: 'Statut', valeur: 'Non réalisé' },
      { libelle: 'Motif de non-réalisation', valeur: 'Usager absent' },
      { libelle: 'Confirmé par', valeur: 'adm.saisie' },
    ],
    versionAttendue: 0,
    versionActuelle: 1,
    rejouable: true,
    decision: null as null | Record<string, unknown>,
    tacheAchevee: null as null | boolean,
  };
}

function probleme(route: Route, statut: number, detail: string) {
  return route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });
}

export async function simulerLaReconciliation(page: Page): Promise<void> {
  const conflits = new Map([TACHE_DE_RECONCILIATION, TACHE_DEVANCEE].map((tache) => [tache, conflit(tache)]));
  const moi = () => identiteDuScenario()?.identifiant ?? 'pilote.clinique';
  const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;

  await page.route('**/api/terrain/reconciliations/*', async (route) => {
    const tache = decodeURIComponent(new URL(route.request().url()).pathname.split('/').pop()!);
    const lu = conflits.get(tache);
    if (!lu) {
      await probleme(route, 404, `Aucune saisie en conflit pour cette tâche : ${tache}`);
      return;
    }
    await route.fulfill({ json: lu });
  });

  await page.route('**/api/terrain/reconciliations/*/*', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/');
    const geste = morceaux.pop();
    const lu = conflits.get(decodeURIComponent(morceaux.pop()!));
    if (!lu) {
      await probleme(route, 404, 'Aucune saisie en conflit pour cette tâche.');
      return;
    }
    if (lu.decision) {
      await probleme(route, 422, 'Cette saisie a déjà été appliquée ou écartée : la décision ne se reprend pas.');
      return;
    }
    const demande = corps(route);
    const le = '2026-11-24T20:00:00Z';
    if (geste === 'application') {
      if (lu.tache === TACHE_DEVANCEE || demande['versionLue'] !== lu.versionActuelle) {
        lu.versionActuelle = 2;
        await probleme(route, 409, 'Le service de cette visite a changé depuis votre lecture (version 1 lue, '
          + '2 maintenant) : relisez-le avant de décider.');
        return;
      }
      lu.decision = { sens: 'APPLIQUEE', versionDuService: lu.versionActuelle, motif: null, par: moi(), le };
    } else {
      const motif = String(demande['motif'] ?? '').trim();
      if (!motif) {
        await probleme(route, 422, 'Écarter une saisie de terrain exige un motif.');
        return;
      }
      lu.decision = { sens: 'ECARTEE', versionDuService: null, motif, par: moi(), le };
    }
    lu.tacheAchevee = true;
    await route.fulfill({ json: lu });
  });
}

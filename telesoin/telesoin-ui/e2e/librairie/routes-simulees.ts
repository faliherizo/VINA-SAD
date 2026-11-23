import { Page } from '@playwright/test';

/**
 * Routes d'une équipe (lot H, ADR-0062), simulées : un plan versionné — chaque optimisation en ajoute une version,
 * une réaffectation motivée aussi —, une intervention à l'adresse introuvable, et les verrous du répartiteur.
 */
export async function simulerLesRoutes(page: Page): Promise<void> {
  const versions: Record<string, unknown>[] = [];
  const verrous: Record<string, string> = {};

  const plan = (motif: string | null) => ({
    identifiant: `v-${versions.length + 1}`, equipe: 'e0000000-0000-4000-8000-000000000001', jour: '2026-11-24',
    version: versions.length + 1,
    origine: versions.length === 0 ? 'Optimisation' : motif ? 'Réaffectation' : 'Relance après verrouillage',
    par: 'pilote.clinique', le: '2026-11-23T15:00:00Z',
    routes: [
      { intervenant: 'inf.tremblay', departLatitude: 48.4489, departLongitude: -68.523, distanceKm: 6.4, trajetMinutes: 18,
        etapes: [
          { occurrence: 'o7000000-0000-4000-8000-000000000001', lieu: '12, rue des Érables, Rimouski',
            arrivee: '2026-11-24T14:00:00Z', depart: '2026-11-24T14:45:00Z', trajetMinutes: 9, distanceKm: 3.2,
            latitude: 48.43, longitude: -68.54 },
          { occurrence: 'o7000000-0000-4000-8000-000000000002', lieu: '150, avenue Rouleau, Rimouski',
            arrivee: '2026-11-24T15:00:00Z', depart: '2026-11-24T15:45:00Z', trajetMinutes: 7, distanceKm: 2.6,
            latitude: 48.443, longitude: -68.515 },
        ] },
    ],
    nonAffectees: [{ occurrence: 'o7000000-0000-4000-8000-000000000003', lieu: '1, rue Inconnue', raison: 'LIEU_INTROUVABLE',
      enClair: 'L\'adresse du lieu n\'a pas pu être localisée.' }],
    verrous: { ...verrous },
  });

  await page.route('**/api/planification/equipes/*/routes?**', async (route) => {
    if (versions.length === 0) {
      await route.fulfill({ status: 204, body: '' });
      return;
    }
    await route.fulfill({ json: versions.at(-1) });
  });
  await page.route('**/api/planification/equipes/*/routes/optimisation', async (route) => {
    const demande = route.request().postDataJSON() as { motif: string | null };
    const nouvelle = plan(demande.motif);
    versions.push(nouvelle);
    await route.fulfill({ status: 201, json: nouvelle });
  });
  await page.route('**/api/planification/equipes/*/routes/verrous', async (route) => {
    const demande = route.request().postDataJSON() as { occurrence: string; intervenant: string | null };
    if (demande.intervenant) {
      verrous[demande.occurrence] = demande.intervenant;
    } else {
      delete verrous[demande.occurrence];
    }
    await route.fulfill({ status: 204, body: '' });
  });
}

import { Page } from '@playwright/test';

import { identiteDuScenario } from './connexion';

/**
 * Routes d'une équipe (lot H, ADR-0062), simulées : un plan versionné — chaque optimisation en ajoute une version,
 * une réaffectation motivée aussi —, une intervention à l'adresse introuvable, et les verrous du répartiteur; son
 * application aux assignations (critère 6.5, ADR-0069) : la première visite n'avait personne, la seconde était à
 * inf.gagnon; chacun reçoit son avis, que l'intervenant connecté lit et dont il prend connaissance.
 */
export async function simulerLesRoutes(page: Page): Promise<void> {
  const versions: Record<string, unknown>[] = [];
  const verrous: Record<string, string> = {};
  const avis: { identifiant: string; occurrence: string; debut: string; nature: string; natureEnClair: string;
    motif: string; par: string; le: string; prisEnConnaissance: boolean; intervenant: string }[] = [];
  const MOTIFS: Record<string, string> = { 'e6000000-0000-4000-8000-000000000001': 'Absence de l\'intervenant' };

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
  await page.route('**/api/planification/equipes/*/routes/application', async (route) => {
    const demande = route.request().postDataJSON() as { motif: string | null; precision: string | null };
    const libelle = demande.motif ? MOTIFS[demande.motif] : undefined;
    if (!libelle) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { status: 422, detail: 'Une valeur de « motif-de-transfert » est obligatoire.' } });
      return;
    }
    if (versions.length === 0) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { status: 422, detail: 'Aucun plan de routes pour ce jour : optimisez d\'abord les routes.' } });
      return;
    }
    const motif = `Plan de routes — ${libelle}${demande.precision ? ` : ${demande.precision}` : ''}`;
    const emettre = (intervenant: string, occurrence: string, debut: string, retiree: boolean) => avis.unshift({
      identifiant: `a7000000-0000-4000-8000-00000000000${avis.length + 1}`, occurrence, debut, intervenant, motif,
      nature: retiree ? 'RETIREE' : 'CONFIEE',
      natureEnClair: retiree ? 'Intervention qui vous est retirée' : 'Intervention qui vous est confiée',
      par: identiteDuScenario()?.identifiant ?? 'pilote.clinique', le: '2026-11-23T10:05', prisEnConnaissance: false,
    });
    emettre('inf.tremblay', 'o7000000-0000-4000-8000-000000000001', '2026-11-24T09:00', false);
    emettre('inf.tremblay', 'o7000000-0000-4000-8000-000000000002', '2026-11-24T10:00', false);
    emettre('inf.gagnon', 'o7000000-0000-4000-8000-000000000002', '2026-11-24T10:00', true);
    await route.fulfill({ json: { version: versions.length,
      changements: [
        { occurrence: 'o7000000-0000-4000-8000-000000000001', sortant: null, entrant: 'inf.tremblay' },
        { occurrence: 'o7000000-0000-4000-8000-000000000002', sortant: 'inf.gagnon', entrant: 'inf.tremblay' }],
      maintenues: [{ occurrence: 'o7000000-0000-4000-8000-000000000004', intervenant: 'inf.tremblay',
        raison: 'CONJOINTE', enClair: 'Intervention conjointe : à réaffecter à la main.' }],
      avertissementsAcceptes: [], avisEmis: 3 } });
  });
  const vue = ({ intervenant: _, ...reste }: (typeof avis)[number]) => reste;
  await page.route('**/api/planification/mes-avis-d-affectation', async (route) => {
    const moi = identiteDuScenario()?.identifiant;
    await route.fulfill({ json: avis.filter((un) => un.intervenant === moi).map(vue) });
  });
  await page.route('**/api/planification/mes-avis-d-affectation/*/prise-de-connaissance', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2);
    const sien = avis.find((un) => un.identifiant === identifiant && un.intervenant === identiteDuScenario()?.identifiant);
    if (!sien) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json',
        json: { status: 404, detail: `Avis introuvable : ${identifiant}` } });
      return;
    }
    sien.prisEnConnaissance = true;
    await route.fulfill({ json: vue(sien) });
  });
}

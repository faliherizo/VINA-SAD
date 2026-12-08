import { Page } from '@playwright/test';

import { identiteDuScenario } from './connexion';

/**
 * Routes d'une équipe (lot H, ADR-0062), simulées : un plan versionné — chaque optimisation en ajoute une version,
 * une réaffectation motivée aussi —, une intervention à l'adresse introuvable, et les verrous du répartiteur; son
 * application aux assignations (critère 6.5, ADR-0069) : la première visite n'avait personne, la seconde était à
 * inf.gagnon; chacun reçoit son avis, que l'intervenant connecté lit et dont il prend connaissance.
 */
/** Encode des points latitude, longitude en polyligne de précision 5, comme le moteur d'itinéraires (ADR-0104). */
function polyligne(points: readonly (readonly [number, number])[]): string {
  let precedents = [0, 0];
  let texte = '';
  for (const point of points) {
    const entiers = point.map((valeur) => Math.round(valeur * 1e5));
    for (const ecart of [entiers[0] - precedents[0], entiers[1] - precedents[1]]) {
      let valeur = ecart < 0 ? -2 * ecart - 1 : 2 * ecart;
      while (valeur >= 0x20) {
        texte += String.fromCharCode((0x20 | (valeur % 32)) + 63);
        valeur = Math.floor(valeur / 32);
      }
      texte += String.fromCharCode(valeur + 63);
    }
    precedents = entiers;
  }
  return texte;
}

const CLSC: readonly [number, number] = [48.4489, -68.523];
/** Un coin de rue entre chaque étape : le tracé suit le réseau, il ne relie pas les visites en ligne droite. */
const COINS: Record<string, readonly [number, number]> = {
  'o7000000-0000-4000-8000-000000000001': [48.4402, -68.5381],
  'o7000000-0000-4000-8000-000000000002': [48.4466, -68.5178],
};

/** Le tracé simulé d'une route : départ, puis pour chaque visite un coin de rue et la visite, puis retour au départ. */
function trace(etapes: readonly { occurrence: string; latitude: number; longitude: number }[]): string {
  return polyligne([CLSC, ...etapes.flatMap((etape) => [COINS[etape.occurrence], [etape.latitude, etape.longitude] as const]),
    CLSC]);
}

/** Anomalies de planification de la semaine (critère 6.7, ADR-0072) : l'adresse introuvable, et un chevauchement de inf.tremblay. */
export const RELEVE_DES_ANOMALIES = {
  du: '2026-11-23', au: '2026-11-29', anomalies: [
    { occurrence: 'o7000000-0000-4000-8000-000000000003', jour: '2026-11-24', debut: '2026-11-24T11:00',
      lieu: '1, rue Inconnue', nature: 'IMPOSSIBLE_A_PLACER', enClair: 'Aucune route n\'a pu accueillir l\'intervention',
      intervenant: null, autre: null, raison: 'L\'adresse du lieu n\'a pas pu être localisée.' },
    { occurrence: 'o7000000-0000-4000-8000-000000000002', jour: '2026-11-24', debut: '2026-11-24T10:00',
      lieu: '150, avenue Rouleau, Rimouski', nature: 'CHEVAUCHEMENT',
      enClair: 'Deux interventions prévues du même intervenant se chevauchent', intervenant: 'inf.tremblay',
      autre: '2026-11-24T09:30', raison: null },
  ],
} as const;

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
            latitude: 48.43, longitude: -68.54,
            consignes: [{ categorie: 'Risque au domicile', texte: 'Chien non attaché : sonner et attendre' }] },
          { occurrence: 'o7000000-0000-4000-8000-000000000002', lieu: '150, avenue Rouleau, Rimouski',
            arrivee: '2026-11-24T15:00:00Z', depart: '2026-11-24T15:45:00Z', trajetMinutes: 7, distanceKm: 2.6,
            latitude: 48.443, longitude: -68.515 },
        ] },
    ].map((route) => ({ ...route, trace: trace(route.etapes) })),
    nonAffectees: [{ occurrence: 'o7000000-0000-4000-8000-000000000003', lieu: '1, rue Inconnue', raison: 'LIEU_INTROUVABLE',
      enClair: 'L\'adresse du lieu n\'a pas pu être localisée.' }],
    verrous: { ...verrous },
  });

  // Notifications poussées (critères 6.5 et 6.7, ADR-0095) : aucune à l'ouverture; les scénarios qui en éprouvent
  // l'arrivée la publient par le courtier STOMP simulé, sur la file individuelle.
  await page.route('**/api/notifications', async (route) => {
    await route.fulfill({ json: [] });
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
  // Modification à la main (critère 6.2, ADR-0073) : la route de inf.tremblay suit l'ordre demandé.
  await page.route('**/api/planification/equipes/*/routes/modification', async (route) => {
    const demande = route.request().postDataJSON() as { intervenant: string; ordre: string[] };
    const derniere = versions.at(-1) as ReturnType<typeof plan>;
    const etapes = derniere.routes[0].etapes;
    const ordonnees = demande.ordre.map((occurrence) => etapes.find((etape) => etape.occurrence === occurrence)!);
    // Le serveur retrace la route modifiée dans son nouvel ordre (ADR-0104).
    const nouvelle = { ...plan(null), origine: 'Modification à la main', routes: [{ ...derniere.routes[0],
      intervenant: demande.intervenant, etapes: ordonnees, trace: trace(ordonnees) }] };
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
        json: { status: 422, detail: 'Une valeur de « Motifs de remplacement et de transfert » est obligatoire.' } });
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
  // Route exécutée (critère 6.6, ADR-0070) : la première visite à l'heure, la seconde en retard, à motiver.
  const MOTIFS_D_ECART = [{ id: 'e6600000-0000-4000-8000-000000000001', code: 'CIRCULATION',
    libelle: 'Circulation ou conditions routières' }];
  let justification: { motif: string; precision: string | null; par: string; le: string } | null = null;
  const execution = () => ({ version: versions.length, jour: '2026-11-24', toleranceMinutes: 15, routes: [{
    intervenant: 'inf.tremblay', ecartsNonJustifies: justification ? 0 : 1, etapes: [
      { occurrence: 'o7000000-0000-4000-8000-000000000001', lieu: '12, rue des Érables, Rimouski', rangPrevu: 1,
        arriveePrevue: '2026-11-24T09:00', departPrevu: '2026-11-24T09:45', arriveeReelle: '2026-11-24T09:05',
        departReel: '2026-11-24T09:50', rangReel: 1, ponctualite: 'A_L_HEURE', enClair: 'À l\'heure', ecartMinutes: 5,
        horsSequence: false, aJustifier: false, justification: null },
      { occurrence: 'o7000000-0000-4000-8000-000000000002', lieu: '150, avenue Rouleau, Rimouski', rangPrevu: 2,
        arriveePrevue: '2026-11-24T10:00', departPrevu: '2026-11-24T10:45', arriveeReelle: '2026-11-24T10:40',
        departReel: '2026-11-24T11:20', rangReel: 2, ponctualite: 'EN_RETARD', enClair: 'Arrivée en retard',
        ecartMinutes: 40, horsSequence: false, aJustifier: true, justification },
    ] }] });
  await page.route('**/api/planification/equipes/*/anomalies', (route) => route.fulfill({ json: RELEVE_DES_ANOMALIES }));
  await page.route('**/api/referentiels/motif-d-ecart-de-route', (route) => route.fulfill({ json: MOTIFS_D_ECART }));
  await page.route('**/api/planification/equipes/*/routes/execution?**', async (route) => {
    if (versions.length === 0) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { status: 422, detail: 'Aucun plan de routes pour ce jour : la route exécutée se compare à un plan.' } });
      return;
    }
    await route.fulfill({ json: execution() });
  });
  await page.route('**/api/planification/equipes/*/routes/execution/justifications', async (route) => {
    const demande = route.request().postDataJSON() as { motif: string; precision: string | null };
    const motif = MOTIFS_D_ECART.find((un) => un.id === demande.motif);
    if (!motif) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { status: 422, detail: 'Une valeur de « Motifs d\'écart à la route » est obligatoire.' } });
      return;
    }
    justification = { motif: motif.libelle, precision: demande.precision,
      par: identiteDuScenario()?.identifiant ?? 'pilote.clinique', le: '2026-11-24T16:00' };
    await route.fulfill({ json: execution() });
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

import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';
import { EQUIPE_DE_PLANIFICATION } from './planification-simulee';

/**
 * Doublure des charges de travail et des charges de cas (lot E4, critères 5.9 et 5.10, ADR-0045), avec un état
 * propre à la page que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : seul le pilotage lit et attribue; une période se
 * lit du premier au dernier jour, 92 jours au plus; un rôle exclusif (pivot) n'a qu'un titulaire à la fois; on
 * n'attribue pas un usager deux fois au même intervenant; une fin d'attribution est motivée et n'arrive qu'une
 * fois. Les usagers sont ceux du registre simulé.
 */

export const USAGER_DES_CHARGES = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';
const NOMS: Record<string, string> = { [USAGER_DES_CHARGES]: 'Boucher, Sophie' };
const AUJOURD_HUI = '2026-11-24';

const ROLES = [
  { id: 'e5000000-0000-4000-8000-000000000001', libelle: 'Intervenant pivot', exclusif: true },
  { id: 'e5000000-0000-4000-8000-000000000002', libelle: 'Professionnel au dossier', exclusif: false },
];
const TERRITOIRES = [{ id: 'BAIE', libelle: 'La Baie-des-Chaleurs' }, { id: 'ROCHER', libelle: 'Le Rocher-Percé' }];
const PROGRAMMES = [
  { id: 'e5100000-0000-4000-8000-000000000001', libelle: 'Soutien à l\'autonomie des personnes âgées (SAPA)' },
  { id: 'e5100000-0000-4000-8000-000000000002', libelle: 'Santé physique' },
];
const MODES = [
  { id: 'e5200000-0000-4000-8000-000000000001', libelle: 'Visite à domicile' },
  { id: 'e5200000-0000-4000-8000-000000000002', libelle: 'Appel' },
];

interface AttributionSimulee {
  identifiant: string;
  usager: string;
  intervenant: string;
  role: { id: string; libelle: string };
  exclusif: boolean;
  debut: string;
  attribueePar: string;
  attribueeA: string;
  fin: string | null;
  motifDeFin: string | null;
  termineePar: string | null;
}

const refus = (route: Route, statut: number, detail: string) =>
  route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });

const heures = (planifiees: number, realisees: number, activites: number, directesPlanifiees = planifiees,
  directesRealisees = realisees) => ({
  minutesPlanifiees: planifiees, minutesRealisees: realisees, ecartMinutes: realisees - planifiees,
  tauxDeRealisation: planifiees > 0 ? Math.round((realisees * 100) / planifiees) : -1, activites,
  directesPlanifiees, directesRealisees,
});

const corps = (route: Route): Record<string, unknown> => {
  try {
    return JSON.parse(route.request().postData() ?? '{}') as Record<string, unknown>;
  } catch {
    return {};
  }
};

export async function simulerLesCharges(page: Page): Promise<void> {
  const attributions: AttributionSimulee[] = [{
    identifiant: 'e5900000-0000-4000-8000-000000000001', usager: USAGER_DES_CHARGES, intervenant: 'inf.gagnon',
    role: { id: ROLES[1].id, libelle: ROLES[1].libelle }, exclusif: false, debut: '2026-10-01',
    attribueePar: 'pilote.clinique', attribueeA: '2026-10-01T13:00:00Z', fin: null, motifDeFin: null,
    termineePar: null,
  }];
  let compteur = 1;
  const pilote = () => (identiteDuScenario()?.roles ?? []).includes('ROLE_TS_PILOTAGE');
  const moi = () => identiteDuScenario()?.identifiant ?? 'pilote.clinique';
  const actives = () => attributions.filter((a) => a.fin === null);
  const historique = (usager: string) => ({
    usager, nom: NOMS[usager] ?? 'Usager', le: AUJOURD_HUI, roles: ROLES.map(({ id, libelle }) => ({ id, libelle })),
    attributions: attributions.filter((a) => a.usager === usager)
      .sort((une, autre) => autre.debut.localeCompare(une.debut))
      .map((a) => ({ ...a, active: a.fin === null })),
  });
  const chargeDeCas = (url: URL) => {
    const territoire = url.searchParams.get('territoire');
    const programme = url.searchParams.get('programme');
    const nombre = (intervenant: string) => new Set(actives().filter((a) => a.intervenant === intervenant)
      .map((a) => a.usager)).size;
    const ligne = (intervenant: string, unite: string | null, cible: number, provenance: string) => {
      const usagers = nombre(intervenant);
      return { intervenant, unite, usagers, usagersRetenus: usagers, cible, provenance,
        depassement: cible > 0 ? Math.max(0, usagers - cible) : 0,
        placesLibres: cible > 0 ? Math.max(0, cible - usagers) : 0,
        pourcentage: cible > 0 ? Math.round((usagers * 100) / cible) : -1 };
    };
    const attribues = new Set(actives().map((a) => a.usager)).size;
    return {
      le: AUJOURD_HUI, territoire, programme, territoires: TERRITOIRES, programmes: PROGRAMMES,
      roles: ROLES.map(({ id, libelle }) => ({ id, libelle })),
      intervenants: [ligne('inf.gagnon', 'CLSC de Paspébiac', 1, 'UNITE'),
        ligne('inf.tremblay', 'CLSC de Paspébiac', 1, 'UNITE'), ligne('pilote.clinique', null, 0, 'DEFAUT')],
      parTerritoire: [{ code: 'BAIE', libelle: 'La Baie-des-Chaleurs', rattaches: 3, attribues,
        sansIntervenant: Math.max(0, 3 - attribues), capacite: 2, capacitePartielle: false,
        depassement: Math.max(0, attribues - 2), programmes: [{ programme: PROGRAMMES[0], rattaches: 3,
          attribues, sansIntervenant: Math.max(0, 3 - attribues) }] }],
    };
  };

  await page.route('**/api/charges/**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = decodeURIComponent(url.pathname.replace(/^.*\/api\/charges/, ''));
    const methode = requete.method();
    if (!pilote()) return refus(route, 403, 'Accès refusé.');

    if (chemin === '/travail' && methode === 'GET') {
      const du = url.searchParams.get('du') ?? '2026-11-01';
      const au = url.searchParams.get('au') ?? '2026-11-30';
      if (du > au) return refus(route, 422, 'La période va du premier au dernier jour, 92 jours au plus.');
      const modeVise = url.searchParams.get('mode');
      const visites = modeVise && modeVise !== MODES[0].id ? 0 : 1;
      return route.fulfill({ json: {
        du, au, equipe: url.searchParams.get('equipe') ?? EQUIPE_DE_PLANIFICATION,
        territoire: url.searchParams.get('territoire'), mode: modeVise,
        equipes: [{ id: EQUIPE_DE_PLANIFICATION, libelle: 'Soutien à domicile Est' }],
        territoires: TERRITOIRES, modes: MODES,
        deLEquipe: heures(90 * visites + 30, 75 * visites, visites + 1, 90 * visites, 75 * visites),
        nonAssignees: heures(30, 0, 1, 0, 0),
        intervenants: [
          { intervenant: 'inf.gagnon', membre: true, heures: heures(90 * visites, 75 * visites, visites) },
          { intervenant: 'inf.tremblay', membre: true, heures: heures(0, 0, 0) },
          { intervenant: 'pilote.clinique', membre: true, heures: heures(0, 0, 0) },
        ],
        parMode: visites ? [{ mode: MODES[0], heures: heures(90, 75, 1) }] : [],
      } });
    }

    if (chemin === '/cas' && methode === 'GET') return route.fulfill({ json: chargeDeCas(url) });

    const usager = /^\/cas\/usagers\/([^/]+)$/.exec(chemin);
    if (usager && methode === 'GET') {
      if (!NOMS[usager[1]]) return refus(route, 404, `Usager introuvable : ${usager[1]}`);
      return route.fulfill({ json: historique(usager[1]) });
    }

    if (chemin === '/cas/attributions' && methode === 'POST') {
      const saisie = corps(route);
      const vise = String(saisie['usager'] ?? '');
      if (!NOMS[vise]) return refus(route, 404, `Usager introuvable : ${vise}`);
      const intervenant = String(saisie['intervenant'] ?? '');
      if (!intervenant) return refus(route, 422, 'Choisissez un intervenant membre d\'une équipe active de votre portée.');
      const role = ROLES.find((r) => r.id === saisie['role']);
      if (!role) return refus(route, 422, 'Une valeur de « Rôles auprès de l\'usager » est obligatoire.');
      const siennes = actives().filter((a) => a.usager === vise);
      const meme = siennes.find((a) => a.intervenant === intervenant);
      if (meme) return refus(route, 422, `Cet usager est déjà attribué à ${intervenant} depuis le ${meme.debut} : `
        + 'terminez d\'abord cette attribution.');
      const titulaire = role.exclusif ? siennes.find((a) => a.role.id === role.id) : undefined;
      if (titulaire) return refus(route, 422, `Ce rôle n'a qu'un titulaire à la fois : il est tenu par `
        + `${titulaire.intervenant} depuis le ${titulaire.debut}. Terminez d'abord son attribution.`);
      attributions.push({ identifiant: `e5900000-0000-4000-8000-${String(++compteur).padStart(12, '0')}`,
        usager: vise, intervenant, role: { id: role.id, libelle: role.libelle }, exclusif: role.exclusif,
        debut: String(saisie['debut'] ?? '') || AUJOURD_HUI, attribueePar: moi(), attribueeA: '2026-11-24T15:00:00Z',
        fin: null, motifDeFin: null, termineePar: null });
      return route.fulfill({ status: 201, json: historique(vise) });
    }

    const fin = /^\/cas\/attributions\/([^/]+)\/fin$/.exec(chemin);
    if (fin && methode === 'POST') {
      const attribution = attributions.find((a) => a.identifiant === fin[1]);
      if (!attribution) return refus(route, 404, `Attribution introuvable : ${fin[1]}`);
      if (attribution.fin) return refus(route, 422, `Cette attribution a déjà pris fin le ${attribution.fin}.`);
      const motif = String(corps(route)['motif'] ?? '').trim();
      if (!motif) return refus(route, 422, 'Dites pourquoi l\'attribution prend fin.');
      attribution.fin = String(corps(route)['fin'] ?? '') || AUJOURD_HUI;
      attribution.motifDeFin = motif;
      attribution.termineePar = moi();
      return route.fulfill({ json: historique(attribution.usager) });
    }

    return refus(route, 404, `Adresse inconnue : ${chemin}`);
  });
}

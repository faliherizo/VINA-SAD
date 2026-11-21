import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';
import { CONSIGNES_DE_L_USAGER_SIMULE, EQUIPE_DE_PLANIFICATION } from './planification-simulee';

/**
 * Doublure du suivi des interventions (lot E5, critères 5.6 et 3.5, ADR-0051). Reprend les règles du serveur
 * qui se voient à l'écran : seul le pilotage suit les interventions; une période se lit du premier au dernier
 * jour, 92 jours au plus; le décompte suit le filtre d'intervenant, non celui d'état; l'état est toujours
 * accompagné de son libellé, et les consignes de l'usager accompagnent chacune de ses interventions.
 */

const ETATS = [
  ['PLANIFIEE', 'Planifiée'], ['NON_ASSIGNEE', 'Non assignée'], ['REALISEE', 'Réalisée'],
  ['PARTIELLEMENT_REALISEE', 'Partiellement réalisée'], ['NON_REALISEE', 'Non réalisée'], ['REFUSEE', 'Refusée'],
  ['REPORTEE', 'Reportée'], ['ANNULEE', 'Annulée'], ['SUSPENDUE', 'Suspendue avec les services de l\'usager'],
  ['REMPLACEE', 'Remplacée'],
] as const;
const LIBELLE = Object.fromEntries(ETATS) as Record<string, string>;
const MEMBRES = ['inf.gagnon', 'inf.tremblay', 'pilote.clinique'];
const VISITE = { id: 'e5200000-0000-4000-8000-000000000001', libelle: 'Visite à domicile' };
const COORDINATION = { id: 'e5200000-0000-4000-8000-000000000003', libelle: 'Coordination' };
const SOINS = { id: 'e5300000-0000-4000-8000-000000000001', libelle: 'Soins infirmiers' };
const SOPHIE = { identifiant: '9629ae7d-c43e-47d5-bb40-74b3af9d01a8', nom: 'Boucher, Sophie' };

interface Suivie {
  occurrence: string;
  jour: string;
  debut: string;
  fin: string;
  mode: typeof VISITE;
  usager: typeof SOPHIE | null;
  participants: string[];
  etat: string;
  statut: string | null;
  deplacee: boolean;
}

const INTERVENTIONS: readonly Suivie[] = [
  { occurrence: 'e5400000-0000-4000-8000-000000000001', jour: '2026-11-23', debut: '09:00', fin: '09:45',
    mode: VISITE, usager: SOPHIE, participants: ['inf.tremblay'], etat: 'REALISEE', statut: 'Réalisé',
    deplacee: false },
  { occurrence: 'e5400000-0000-4000-8000-000000000002', jour: '2026-11-23', debut: '11:00', fin: '11:30',
    mode: VISITE, usager: SOPHIE, participants: ['inf.gagnon'], etat: 'REFUSEE', statut: 'Refusé',
    deplacee: false },
  { occurrence: 'e5400000-0000-4000-8000-000000000003', jour: '2026-11-24', debut: '13:00', fin: '14:00',
    mode: COORDINATION, usager: null, participants: [], etat: 'NON_ASSIGNEE', statut: null, deplacee: false },
  { occurrence: 'e5400000-0000-4000-8000-000000000004', jour: '2026-11-25', debut: '10:00', fin: '10:45',
    mode: VISITE, usager: SOPHIE, participants: ['inf.tremblay'], etat: 'PLANIFIEE', statut: null, deplacee: true },
  { occurrence: 'e5400000-0000-4000-8000-000000000005', jour: '2026-11-26', debut: '09:00', fin: '09:45',
    mode: VISITE, usager: SOPHIE, participants: ['inf.gagnon'], etat: 'ANNULEE', statut: null, deplacee: false },
];

const refus = (route: Route, statut: number, detail: string) =>
  route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });

const jours = (du: string, au: string) => (Date.parse(au) - Date.parse(du)) / 86_400_000;

export async function simulerLeSuiviDesInterventions(page: Page): Promise<void> {
  const pilote = () => (identiteDuScenario()?.roles ?? []).includes('ROLE_TS_PILOTAGE');

  await page.route('**/api/services-rendus/suivi-des-interventions**', async (route) => {
    if (!pilote()) return refus(route, 403, 'Accès refusé.');
    const url = new URL(route.request().url());
    const du = url.searchParams.get('du') ?? '2026-11-01';
    const au = url.searchParams.get('au') ?? '2026-11-30';
    if (du > au || jours(du, au) >= 92) {
      return refus(route, 422, 'La période va du premier au dernier jour, 92 jours au plus.');
    }
    const etat = url.searchParams.get('etat');
    const intervenant = url.searchParams.get('intervenant');
    const retenues = parIntervenant(intervenant).filter((une) => une.jour >= du && une.jour <= au);
    return route.fulfill({ json: {
      du, au, equipe: url.searchParams.get('equipe') ?? EQUIPE_DE_PLANIFICATION, etat, intervenant,
      equipes: [{ id: EQUIPE_DE_PLANIFICATION, libelle: 'Soutien à domicile Est' }],
      etats: ETATS.map(([id, libelle]) => ({ id, libelle })), intervenants: MEMBRES,
      decompte: ETATS.map(([code, libelle]) => ({ etat: code, libelle,
        nombre: retenues.filter((une) => une.etat === code).length })),
      total: retenues.length,
      interventions: retenues.filter((une) => !etat || une.etat === etat).map((une) => ({
        ...une, service: SOINS, libelleEtat: LIBELLE[une.etat],
        consignes: une.usager ? CONSIGNES_DE_L_USAGER_SIMULE : [],
      })),
    } });
  });
}

function parIntervenant(intervenant: string | null): readonly Suivie[] {
  return intervenant ? INTERVENTIONS.filter((une) => une.participants.includes(intervenant)) : INTERVENTIONS;
}

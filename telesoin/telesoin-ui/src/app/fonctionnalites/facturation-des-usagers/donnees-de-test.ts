import { MoisClos, ReleveMensuel, TableauDeBordDeLaFacturation } from './service-facturation-des-usagers';

/** Données partagées par les essais de la facturation des usagers (US-630). */
export const RELEVE_PROVISOIRE: ReleveMensuel = {
  totaux: {
    etablissement: 'SQ-CN',
    mois: '2027-03',
    modele: 'USAGERS',
    anneeDuContrat: 1,
    versionDeLaGrille: 2,
    effectifs: {
      actifsAuDebut: 4,
      nouveaux: 2,
      termines: 1,
      actifsALaFin: 5,
      facturablesCourtTerme: 1,
      facturablesLongTerme: 5,
      basculesEnLongTerme: 1,
    },
    courtTerme: {
      type: 'COURT_TERME',
      facturables: 1,
      coutUnitaireAnnuel: '60.00',
      montant: '5.00',
      cumulUsagersMois: 3,
      volumeAnnuel: 5,
      consommation: 5,
      ecartAuProrata: -2,
      alerte: false,
    },
    longTerme: {
      type: 'LONG_TERME',
      facturables: 5,
      coutUnitaireAnnuel: '120.00',
      montant: '50.00',
      cumulUsagersMois: 15,
      volumeAnnuel: 10,
      consommation: 12,
      ecartAuProrata: 5,
      alerte: true,
    },
    montantTotal: '55.00',
  },
  etat: 'PROVISOIRE',
  cloture: null,
  avoirs: [],
  totalDesAvoirs: '0.00',
  montantNet: '55.00',
};

export const RELEVE_CLOS: ReleveMensuel = {
  ...RELEVE_PROVISOIRE,
  etat: 'CLOS',
  cloture: {
    empreinte: 'a'.repeat(64),
    closLe: '2027-04-02T15:00:00Z',
    closPar: 'vina',
    versionDuSel: 1,
    integre: true,
  },
  avoirs: [{ numero: 1, montant: '2.50', motif: 'Usager hospitalisé', emisLe: '2027-04-03T15:00:00Z', emisPar: 'vina' }],
  totalDesAvoirs: '2.50',
  montantNet: '52.50',
};

export const MOIS_CLOS: MoisClos = {
  mois: '2027-02',
  montantTotal: '40.00',
  totalDesAvoirs: '0.00',
  montantNet: '40.00',
  facturablesCourtTerme: 1,
  facturablesLongTerme: 3,
  empreinte: 'b'.repeat(64),
  closLe: '2027-03-02T15:00:00Z',
};

export const TABLEAU: TableauDeBordDeLaFacturation = {
  mois: '2027-03',
  etablissements: [
    {
      etablissement: 'SQ-CN',
      nom: 'Capitale-Nationale',
      situation: 'PROVISOIRE',
      modele: 'USAGERS',
      facturablesCourtTerme: 1,
      facturablesLongTerme: 5,
      montantTotal: '55.00',
      montantNet: '55.00',
      consommationCourtTerme: 5,
      consommationLongTerme: 12,
      alerte: true,
    },
    {
      etablissement: 'SQ-AT',
      nom: 'Abitibi',
      situation: 'SANS_GRILLE',
      modele: null,
      facturablesCourtTerme: 0,
      facturablesLongTerme: 0,
      montantTotal: null,
      montantNet: null,
      consommationCourtTerme: null,
      consommationLongTerme: null,
      alerte: false,
    },
  ],
  montantTotal: '55.00',
  montantNet: '55.00',
  tendance: [{ mois: '2027-02', montantNet: '40.00' }],
};

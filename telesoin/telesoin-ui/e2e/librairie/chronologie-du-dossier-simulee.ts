import { Page } from '@playwright/test';

/**
 * Doublure de la chronologie unifiée et de l'historique du dossier (lot B2, critères 3.4 et 3.6,
 * ADR-0042) : quatre éléments de rubriques différentes — une note tardive avec son addenda, une fiche
 * corrigée, une version de plan, une demande — et deux modifications de la fiche.
 *
 * <p>Les filtres sont appliqués comme au serveur : rubriques, période (début compris, fin exclue), auteur
 * et texte cherché sans égard à la casse ni aux accents; une période inversée est refusée (422). Rien
 * n'est inventé au-delà de ce que l'écran affiche.
 */

const RUBRIQUES = [
  { code: 'NOTE_D_INTERVENTION', libelle: 'Note d’intervention' },
  { code: 'FICHE_DE_FORMULAIRE', libelle: 'Fiche de formulaire' },
  { code: 'PLAN_D_INTERVENTION', libelle: 'Plan d’intervention' },
  { code: 'DEMANDE_DE_SERVICES', libelle: 'Demande de services' },
  { code: 'SERVICE_RENDU', libelle: 'Service rendu' },
];

/** Les valeurs citées : un service, deux tâches réalisées (critère 3.6). */
const SOINS = { identifiant: '0000b203-0000-4000-8000-000000000001', libelle: 'Soins infirmiers' };
const PANSEMENT = { identifiant: '0000b203-0000-4000-8000-000000000002', libelle: 'Pansement' };
const BAIN = { identifiant: '0000b203-0000-4000-8000-000000000003', libelle: 'Bain' };
type Valeur = typeof SOINS;

interface Element {
  identifiant: string;
  rubrique: string;
  rubriqueLibelle: string;
  titre: string;
  detail: string | null;
  effetA: string;
  consigneA: string;
  auteur: string | null;
  equipe: string | null;
  signalements: string[];
  complements: { nature: string; texte: string; auteur: string | null; consigneA: string }[];
  lieA: string | null;
  service?: Valeur;
  actes?: Valeur[];
}

const ELEMENTS: Element[] = [
  {
    identifiant: '0000b201-0000-4000-8000-000000000005', rubrique: 'SERVICE_RENDU', rubriqueLibelle: 'Service rendu',
    titre: 'Soins infirmiers — Réalisé', detail: 'Tâches réalisées : Bain, Pansement', effetA: '2026-11-13T14:00:00Z',
    consigneA: '2026-11-13T15:00:00Z', auteur: 'inf.tremblay', equipe: 'Équipe SAD Gaspé', signalements: [],
    complements: [], lieA: null, service: SOINS, actes: [BAIN, PANSEMENT],
  },
  {
    identifiant: '0000b201-0000-4000-8000-000000000001', rubrique: 'NOTE_D_INTERVENTION', rubriqueLibelle: 'Note d’intervention',
    titre: 'Visite à domicile', detail: 'Pansement refait, plaie propre.', effetA: '2026-11-12T14:00:00Z',
    consigneA: '2026-11-14T09:00:00Z', auteur: 'inf.tremblay', equipe: 'Équipe SAD Gaspé',
    signalements: ['Note tardive'],
    complements: [{ nature: 'Addenda', texte: 'Famille avisée du prochain passage.', auteur: 'inf.tremblay',
      consigneA: '2026-11-14T10:00:00Z' }],
    lieA: null,
  },
  {
    identifiant: '0000b201-0000-4000-8000-000000000002', rubrique: 'FICHE_DE_FORMULAIRE', rubriqueLibelle: 'Fiche de formulaire',
    titre: 'Évaluation du risque de chute', detail: null, effetA: '2026-11-10T15:30:00Z',
    consigneA: '2026-11-10T15:45:00Z', auteur: 'inf.tremblay', equipe: 'Équipe SAD Gaspé', signalements: ['Corrigée depuis'],
    complements: [], lieA: null,
  },
  {
    identifiant: '0000b201-0000-4000-8000-000000000003', rubrique: 'PLAN_D_INTERVENTION', rubriqueLibelle: 'Plan d’intervention',
    titre: 'Plan thérapeutique infirmier — version 2', detail: 'Objectif de cicatrisation révisé.',
    effetA: '2026-11-05T13:00:00Z', consigneA: '2026-11-05T13:10:00Z', auteur: 'inf.tremblay',
    equipe: 'Équipe SAD Gaspé', signalements: [], complements: [], lieA: null,
  },
  {
    identifiant: '0000b201-0000-4000-8000-000000000004', rubrique: 'DEMANDE_DE_SERVICES', rubriqueLibelle: 'Demande de services',
    titre: 'Demande de services reçue', detail: 'Soins de plaie à domicile.', effetA: '2026-11-01T12:00:00Z',
    consigneA: '2026-11-01T12:00:00Z', auteur: 'guichet.roy', equipe: null, signalements: [], complements: [],
    lieA: null, service: SOINS,
  },
];

const MODIFICATIONS = [
  { identifiant: '0000b202-0000-4000-8000-000000000001', rubrique: 'FICHE_USAGER', rubriqueLibelle: 'Fiche de l’usager',
    objet: 'Coordonnées', changements: ['Téléphone modifié'], auteur: 'adm.leblanc', consigneeA: '2026-11-08T16:00:00Z' },
  { identifiant: '0000b202-0000-4000-8000-000000000002', rubrique: 'FICHE_USAGER', rubriqueLibelle: 'Fiche de l’usager',
    objet: 'Personne ressource', changements: ['Personne ressource ajoutée'], auteur: 'adm.leblanc',
    consigneeA: '2026-11-03T10:00:00Z' },
];

function normaliser(texte: string): string {
  return texte.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
}

function page<T>(elements: T[], numero: number, taille: number): Record<string, unknown> {
  return { elements: elements.slice(numero * taille, (numero + 1) * taille), numeroPage: numero, taillePage: taille,
    total: elements.length };
}

function filtrer<T extends { rubrique: string; auteur: string | null }>(
  url: URL,
  elements: T[],
  date: (element: T) => string,
  texte: (element: T) => string,
): T[] | null {
  const rubriques = url.searchParams.getAll('rubriques');
  const du = url.searchParams.get('du');
  const au = url.searchParams.get('au');
  if (du && au && du > au) {
    return null;
  }
  const auteur = url.searchParams.get('auteur');
  const cherche = url.searchParams.get('texte');
  return elements.filter((element) =>
    (rubriques.length === 0 || rubriques.includes(element.rubrique))
    && (!du || date(element).slice(0, 10) >= du)
    && (!au || date(element).slice(0, 10) < au)
    && (!auteur || element.auteur === auteur)
    && (!cherche || normaliser(texte(element)).includes(normaliser(cherche))));
}

export async function simulerLaChronologieDuDossier(page_: Page): Promise<void> {
  await page_.route('**/api/registre-usagers/*/dossier/chronologie*', async (route) => {
    const url = new URL(route.request().url());
    const retenus = filtrer(url, ELEMENTS, (element) => element.effetA,
      (element) => `${element.titre} ${element.detail ?? ''}`);
    if (retenus === null) {
      await route.fulfill({ status: 422, json: { title: 'Règle métier non respectée',
        detail: 'La fin de la période précède son début.' } });
      return;
    }
    const service = url.searchParams.get('service');
    const acte = url.searchParams.get('acte');
    const prestes = retenus.filter((element) => (!service || element.service?.identifiant === service)
      && (!acte || (element.actes ?? []).some((cite) => cite.identifiant === acte)));
    const numero = Number(url.searchParams.get('page') ?? '0');
    const taille = Number(url.searchParams.get('taille') ?? '25');
    await route.fulfill({ json: { page: page(prestes, numero, taille), rubriques: RUBRIQUES,
      services: [SOINS], actes: [BAIN, PANSEMENT] } });
  });

  await page_.route('**/api/registre-usagers/*/dossier/historique*', async (route) => {
    const url = new URL(route.request().url());
    const retenues = filtrer(url, MODIFICATIONS, (modification) => modification.consigneeA,
      (modification) => `${modification.objet} ${modification.changements.join(' ')}`);
    if (retenues === null) {
      await route.fulfill({ status: 422, json: { title: 'Règle métier non respectée',
        detail: 'La fin de la période précède son début.' } });
      return;
    }
    const numero = Number(url.searchParams.get('page') ?? '0');
    const taille = Number(url.searchParams.get('taille') ?? '25');
    await route.fulfill({ json: { page: page(retenues, numero, taille),
      rubriques: [{ code: 'FICHE_USAGER', libelle: 'Fiche de l’usager' }] } });
  });
}

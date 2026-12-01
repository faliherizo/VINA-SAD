import { Page, Route } from '@playwright/test';

/**
 * Doublure des cibles de Santé Québec (addenda 1, Q33; ADR-0175) : les deux rapports du catalogue — usagers en attente
 * d'un premier service, durée de l'attente —, le détail nominatif d'une ligne, et les versions de cibles que
 * l'établissement déclare, en ajout seul.
 *
 * <p>Les règles sont celles du domaine : aucune cible livrée (statut « A_FIXER »), écart signé = mesure − cible,
 * atteinte tant que la mesure ne dépasse pas la cible, une version plus récente l'emporte, une cible négative est
 * refusée, une statistique qui n'est pas celle de l'indicateur aussi.
 */

type Colonne = { nom: string; description: string; type: string };

const colonne = (nom: string, type = 'texte'): Colonne => ({ nom, description: nom, type });
const CIBLE = [colonne('statistique_ciblee'), colonne('cible', 'décimal'), colonne('ecart', 'décimal'),
  colonne('statut_cible')];

export const USAGERS_EN_ATTENTE = {
  code: 'usagers_en_attente_premier_service',
  titre: "Usagers en attente d'un premier service",
  description: "Usagers dont une demande attend sa première intervention, comparés à la cible de l'établissement.",
  colonnes: [colonne('niveau'), colonne('regroupement'), colonne('usagers_en_attente', 'entier'),
    colonne('demandes_en_attente', 'entier'), colonne('inscrites_en_liste', 'entier'), ...CIBLE],
  dimensionsDuDetail: ['niveau', 'regroupement'],
};

export const DUREE_DE_L_ATTENTE = {
  code: 'duree_attente_premier_service',
  titre: "Durée de l'attente d'un premier service",
  description: "Attente en cours et attente écoulée jusqu'au premier service, comparées à la cible.",
  colonnes: [colonne('niveau'), colonne('regroupement'), colonne('attente'), colonne('demandes', 'entier'),
    colonne('moyenne_jours', 'décimal'), colonne('mediane_jours', 'décimal'), colonne('percentile_90_jours', 'décimal'),
    colonne('jusqu_a_30_jours', 'entier'), colonne('de_31_a_90_jours', 'entier'), colonne('de_91_a_180_jours', 'entier'),
    colonne('de_181_a_365_jours', 'entier'), colonne('plus_de_365_jours', 'entier'), ...CIBLE],
  dimensionsDuDetail: [] as string[],
};

const SOINS = { id: 'c0000560-0000-4000-8000-000000000001', code: 'SOINS_INFIRMIERS', libelle: 'Soins infirmiers', active: true };
const AIDE = { id: 'c0000560-0000-4000-8000-000000000002', code: 'AIDE_A_DOMICILE', libelle: 'Aide à domicile', active: true };
const URGENTE = { id: 'c0000560-0000-4000-8000-000000000003', code: 'URGENTE', libelle: 'Urgente', active: true };
const REGULIERE = { id: 'c0000560-0000-4000-8000-000000000004', code: 'REGULIERE', libelle: 'Régulière', active: true };
const SAPA = { id: 'c0000560-0000-4000-8000-000000000005', code: 'SAPA', libelle: 'SAPA', active: true };

/** Mesures de chaque regroupement : [niveau, regroupement, usagers, demandes, inscrites]. */
const ATTENTE: [string, string, number, number, number][] = [
  ['ETABLISSEMENT', '', 2, 3, 1],
  ['PROGRAMME', 'SAPA', 2, 3, 1],
  ['SERVICE', 'Aide à domicile', 1, 1, 0],
  ['SERVICE', 'Soins infirmiers', 2, 2, 1],
  ['PRIORITE', 'Régulière', 2, 2, 0],
  ['PRIORITE', 'Urgente', 1, 1, 1],
];

/** Durées de l'établissement : [attente, demandes, moyenne, médiane, 90e percentile, tranches…]. */
const DUREES: string[][] = [
  ['EN_COURS', '3', '18.4', '15.2', '27.0', '3', '0', '0', '0', '0'],
  ['ECOULEE', '1', '20.0', '20.0', '20.0', '1', '0', '0', '0', '0'],
];

const DETAIL = {
  colonnes: [colonne('usager'), colonne('equipe'), colonne('recue_a', 'horodatage'), colonne('service'),
    colonne('priorite'), colonne('attente_jours', 'décimal'), colonne('inscrite_en_liste', 'booléen')],
  elements: [
    { lien: '/demandes/d0000560-0000-4000-8000-000000000001', regroupements: ['', 'SAPA', 'Soins infirmiers', 'Urgente'],
      cellules: ['Gagnon, Robert', 'Équipe de télésuivi A', '2026-11-01T12:00:00Z', 'Soins infirmiers', 'Urgente', '29.2',
        'true'] },
    { lien: '/demandes/d0000560-0000-4000-8000-000000000002', regroupements: ['', 'SAPA', 'Aide à domicile', 'Régulière'],
      cellules: ['Gagnon, Robert', 'Équipe de télésuivi A', '2026-11-02T12:00:00Z', 'Aide à domicile', 'Régulière',
        '28.2', 'false'] },
    { lien: '/demandes/d0000560-0000-4000-8000-000000000003', regroupements: ['', 'SAPA', 'Soins infirmiers', 'Régulière'],
      cellules: ['Boucher, Sophie', 'Équipe de télésuivi A', '2026-11-15T12:00:00Z', 'Soins infirmiers', 'Régulière',
        '15.2', 'false'] },
  ],
};

const NIVEAUX = ['ETABLISSEMENT', 'PROGRAMME', 'SERVICE', 'PRIORITE'];

interface Version {
  identifiant: string;
  indicateur: string;
  unite: string;
  statistique: string;
  niveau: string;
  regroupement: typeof SOINS | null;
  valeur: number | null;
  du: string;
  au: string | null;
  source: string | null;
  etat: string;
  declareePar: string;
  declareeLe: string;
}

function refuser(route: Route, detail: string): Promise<void> {
  return route.fulfill({ status: 422, json: { title: 'Règle métier violée', detail } });
}

/** La version en vigueur pour un indicateur et un regroupement : la plus récemment déclarée. */
function enVigueur(versions: Version[], indicateur: string, niveau: string, libelle: string): Version | undefined {
  return versions.find((version) => version.etat === 'EN_VIGUEUR' && version.indicateur === indicateur
    && version.niveau === niveau && (version.regroupement?.libelle ?? '') === libelle);
}

/** Les cellules de comparaison, comme EcartALaCible : statistique, cible, écart signé, statut. */
function comparer(version: Version | undefined, mesure: number | null, jours: boolean): string[] {
  if (!version || version.valeur === null) return [version?.statistique ?? '', '', '', 'A_FIXER'];
  const ecrire = (nombre: number): string => (jours ? nombre.toFixed(1) : String(nombre));
  if (mesure === null) return [version.statistique, ecrire(version.valeur), '', 'SANS_MESURE'];
  const ecart = mesure - version.valeur;
  return [version.statistique, ecrire(version.valeur), (ecart > 0 ? '+' : '') + ecrire(ecart),
    ecart > 0 ? 'NON_ATTEINTE' : 'ATTEINTE'];
}

/** Filtres « égal » et « contient » sur les colonnes déclarées, comme AffichageDuRapport. */
function filtrer(url: URL, colonnes: Colonne[], lignes: string[][]): string[][] {
  let filtrees = lignes;
  for (const filtre of url.searchParams.getAll('filtre')) {
    const [nom, operateur, ...reste] = filtre.split(':');
    const valeur = reste.join(':').trim().toLowerCase();
    const rang = colonnes.findIndex((candidate) => candidate.nom === nom);
    filtrees = filtrees.filter((ligne) => operateur === 'CONTIENT' ? ligne[rang].toLowerCase().includes(valeur)
      : ligne[rang].toLowerCase() === valeur);
  }
  return filtrees;
}

function rapport(type: { code: string; titre: string; description: string; colonnes: Colonne[] },
                 lignes: string[][]): object {
  return {
    code: type.code, titre: type.titre, description: type.description, colonnes: type.colonnes.map((c) => c.nom),
    descriptionsColonnes: type.colonnes.map((c) => c.description), lignes, debut: '2026-10-31T04:00:00Z',
    fin: '2026-12-01T05:00:00Z', produitA: '2026-11-30T17:00:00Z', vide: lignes.length === 0,
  };
}

export async function simulerLesCiblesDeSanteQuebec(page: Page): Promise<void> {
  const versions: Version[] = [];
  let compteur = 0;

  const vue = (): object => ({
    aujourdHui: '2026-11-30',
    indicateurs: [
      { code: 'USAGERS_EN_ATTENTE', unite: 'USAGERS', statistiques: ['NOMBRE'], rapport: USAGERS_EN_ATTENTE.code },
      { code: 'DUREE_DE_L_ATTENTE', unite: 'JOURS', statistiques: ['MOYENNE', 'MEDIANE', 'PERCENTILE_90'],
        rapport: DUREE_DE_L_ATTENTE.code },
    ],
    regroupements: { PROGRAMME: [SAPA], SERVICE: [SOINS, AIDE], PRIORITE: [URGENTE, REGULIERE] },
    versions,
    peutDeclarer: true,
  });

  await page.route('**/api/rapports/cibles', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: vue() });
      return;
    }
    const saisie = route.request().postDataJSON() as Record<string, string | null>;
    const valeur = saisie['cible'] === null ? null : Number(saisie['cible']);
    if (valeur !== null && (Number.isNaN(valeur) || valeur < 0)) {
      await refuser(route, 'Une cible est un nombre positif ou nul, à une décimale au plus.');
      return;
    }
    if (saisie['indicateur'] === 'DUREE_DE_L_ATTENTE' && saisie['statistique'] === 'NOMBRE') {
      await refuser(route, "Cette statistique ne s'applique pas à cet indicateur.");
      return;
    }
    const regroupement = [SAPA, SOINS, AIDE, URGENTE, REGULIERE].find((choix) => choix.id === saisie['valeur']) ?? null;
    for (const ancienne of versions) {
      if (ancienne.etat === 'EN_VIGUEUR' && ancienne.indicateur === saisie['indicateur']
        && ancienne.niveau === saisie['niveau'] && ancienne.regroupement?.id === regroupement?.id) {
        ancienne.etat = 'REMPLACEE';
      }
    }
    compteur += 1;
    versions.unshift({
      identifiant: `c0000560-0000-4000-8000-1000000000${String(compteur).padStart(2, '0')}`,
      indicateur: saisie['indicateur'] ?? '', unite: saisie['indicateur'] === 'DUREE_DE_L_ATTENTE' ? 'JOURS' : 'USAGERS',
      statistique: saisie['statistique'] ?? '', niveau: NIVEAUX.includes(saisie['niveau'] ?? '') ? saisie['niveau']! : '',
      regroupement, valeur, du: saisie['du'] ?? '', au: saisie['au'], source: saisie['source'], etat: 'EN_VIGUEUR',
      declareePar: 'pilote.sad', declareeLe: '2026-11-30T17:00:00Z',
    });
    await route.fulfill({ status: 201, json: vue() });
  });

  await page.route(`**/api/rapports/${USAGERS_EN_ATTENTE.code}?**`, async (route) => {
    const lignes = ATTENTE.map(([niveau, libelle, usagers, demandes, inscrites]) => [niveau, libelle, String(usagers),
      String(demandes), String(inscrites),
      ...comparer(enVigueur(versions, 'USAGERS_EN_ATTENTE', niveau, libelle), usagers, false)]);
    await route.fulfill({ json: rapport(USAGERS_EN_ATTENTE,
      filtrer(new URL(route.request().url()), USAGERS_EN_ATTENTE.colonnes, lignes)) });
  });

  await page.route(`**/api/rapports/${DUREE_DE_L_ATTENTE.code}?**`, async (route) => {
    const lignes = DUREES.map((duree) => {
      const version = enVigueur(versions, 'DUREE_DE_L_ATTENTE', 'ETABLISSEMENT', '');
      const rang = { MOYENNE: 2, MEDIANE: 3, PERCENTILE_90: 4 }[version?.statistique ?? 'MEDIANE'] ?? 3;
      return ['ETABLISSEMENT', '', ...duree, ...comparer(version, Number(duree[rang]), true)];
    });
    await route.fulfill({ json: rapport(DUREE_DE_L_ATTENTE,
      filtrer(new URL(route.request().url()), DUREE_DE_L_ATTENTE.colonnes, lignes)) });
  });

  await page.route(`**/api/rapports/${USAGERS_EN_ATTENTE.code}/detail?**`, async (route) => {
    const url = new URL(route.request().url());
    const niveau = url.searchParams.get('ligne.niveau') ?? '';
    const regroupement = url.searchParams.get('ligne.regroupement') ?? '';
    const rang = NIVEAUX.indexOf(niveau);
    const elements = DETAIL.elements.filter((element) => element.regroupements[rang] === regroupement)
      .map(({ lien, cellules }) => ({ lien, cellules }));
    await route.fulfill({ json: { code: USAGERS_EN_ATTENTE.code, titre: USAGERS_EN_ATTENTE.titre,
      ligne: { niveau, regroupement }, colonnes: DETAIL.colonnes, elements, tronque: false,
      debut: '2026-10-31T04:00:00Z', fin: '2026-12-01T05:00:00Z' } });
  });
}

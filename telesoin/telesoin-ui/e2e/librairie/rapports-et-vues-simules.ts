import { Page, Route } from '@playwright/test';

import { DUREE_DE_L_ATTENTE, USAGERS_EN_ATTENTE } from './cibles-simulees';

/** Le jour du serveur simulé, comme le vrai : sans date saisie, une correspondance part d'aujourd'hui. */
const aujourdhui = (): string => new Date().toLocaleDateString('en-CA');

/**
 * Doublure du lot K1 (critères 11.2 à 11.4, ADR-0034) : le catalogue des rapports, le rapport des délais
 * des demandes filtré et trié comme le fait le serveur (colonnes déclarées seulement), son détail, les
 * vues enregistrées propres à la page, le dictionnaire de données et le dictionnaire des interventions.
 *
 * <p>Les règles sont celles du domaine : un filtre sur une colonne inconnue est refusé (422), « au moins »
 * et « au plus » comparent des nombres, une vue ne garde que des paramètres et n'appartient qu'à son
 * auteur, une nomenclature n'a qu'un code en vigueur à la fois pour une valeur.
 */

type Colonne = { nom: string; description: string; type: string };

const DELAIS: { code: string; titre: string; description: string; colonnes: Colonne[]; dimensionsDuDetail: string[] } = {
  code: 'delais_des_demandes',
  titre: 'Délais des demandes de services',
  description: 'Délais entre la réception d’une demande et son assignation, par service et par territoire.',
  colonnes: [
    { nom: 'service', description: 'Service demandé', type: 'texte' },
    { nom: 'territoire', description: 'Territoire de la demande', type: 'texte' },
    { nom: 'intervalle', description: 'Réception → assignation, première intervention ou prise en charge', type: 'texte' },
    { nom: 'demandes', description: 'Demandes ayant atteint le jalon', type: 'entier' },
    { nom: 'mediane_heures', description: 'Délai médian', type: 'décimal' },
  ],
  dimensionsDuDetail: ['service', 'territoire', 'intervalle'],
};

const PARC = {
  code: 'parc',
  titre: 'État du parc d’appareils',
  description: 'Répartition des appareils par famille et par état.',
  colonnes: [
    { nom: 'famille', description: 'Famille d’appareil', type: 'texte' },
    { nom: 'nombre', description: 'Nombre d’appareils', type: 'entier' },
  ],
  dimensionsDuDetail: [],
};

const LIGNES: string[][] = [
  ['Soins infirmiers', 'CN-EST', 'RECEPTION_ASSIGNATION', '2', '4.0'],
  ['Soins infirmiers', 'CN-EST', 'RECEPTION_PRISE_EN_CHARGE', '1', '30.5'],
  ['Aide à domicile', 'CN-OUEST', 'RECEPTION_ASSIGNATION', '3', '12.0'],
];

const DETAIL = {
  colonnes: [
    { nom: 'usager', description: 'Usager visé par la demande', type: 'texte' },
    { nom: 'equipe', description: 'Équipe qui porte la demande', type: 'texte' },
    { nom: 'recue_a', description: 'Réception de la demande (UTC)', type: 'horodatage' },
    { nom: 'jalon_a', description: 'Jalon atteint (UTC)', type: 'horodatage' },
    { nom: 'delai_heures', description: 'Délai entre la réception et le jalon', type: 'décimal' },
  ],
  elements: [
    { lien: '/demandes/d0000001-0000-4000-8000-000000000001', cellules: ['Boucher, Sophie', 'Équipe de télésuivi A',
      '2026-11-10T09:00:00Z', '2026-11-10T11:00:00Z', '2.0'] },
    { lien: '/demandes/d0000001-0000-4000-8000-000000000002', cellules: ['Gagnon, Robert', 'Équipe de télésuivi A',
      '2026-11-12T08:00:00Z', '2026-11-12T14:00:00Z', '6.0'] },
  ],
};

export const VUE_PARTAGEE = 'f0000081-0000-4000-8000-000000000001';

interface Vue {
  identifiant: string;
  nom: string;
  codeRapport: string;
  titreRapport: string;
  periodeJours: number;
  codeTerritoire: string | null;
  filtres: { colonne: string; operateur: string; valeur: string }[];
  triColonne: string | null;
  triSens: string | null;
  partage: string;
  equipe: string | null;
  libelleEquipe: string | null;
  mienne: boolean;
  modifieeA: string;
}

function numerique(type: string): boolean {
  return type === 'entier' || type === 'décimal';
}

function refuser(route: Route, detail: string): Promise<void> {
  return route.fulfill({ status: 422, json: { title: 'Règle métier violée', detail } });
}

/** Filtres et tri appliqués aux lignes, sur les colonnes déclarées seulement — comme AffichageDuRapport. */
function produire(url: URL): { lignes: string[][] } | string {
  const colonnes = DELAIS.colonnes;
  let lignes = [...LIGNES];
  for (const filtre of url.searchParams.getAll('filtre')) {
    const [colonne, operateur, ...reste] = filtre.split(':');
    const valeur = reste.join(':').trim();
    const rang = colonnes.findIndex((candidate) => candidate.nom === colonne);
    if (rang < 0) {
      return `Le rapport « delais_des_demandes » n'a pas de colonne « ${colonne} ».`;
    }
    const nombre = numerique(colonnes[rang].type);
    lignes = lignes.filter((ligne) => {
      const cellule = ligne[rang];
      if (nombre) {
        const comparaison = Number(cellule) - Number(valeur);
        return operateur === 'AU_MOINS' ? comparaison >= 0 : operateur === 'AU_PLUS' ? comparaison <= 0 : comparaison === 0;
      }
      return operateur === 'CONTIENT' ? cellule.toLowerCase().includes(valeur.toLowerCase())
        : cellule.toLowerCase() === valeur.toLowerCase();
    });
  }
  const tri = url.searchParams.get('tri');
  if (tri) {
    const rang = colonnes.findIndex((candidate) => candidate.nom === tri);
    if (rang < 0) {
      return `Le rapport « delais_des_demandes » n'a pas de colonne « ${tri} » à trier.`;
    }
    const signe = url.searchParams.get('sens') === 'DECROISSANT' ? -1 : 1;
    lignes.sort((a, b) => signe * (numerique(colonnes[rang].type) ? Number(a[rang]) - Number(b[rang])
      : a[rang].localeCompare(b[rang], 'fr-CA')));
  }
  return { lignes };
}

function rapport(lignes: string[][]): object {
  return {
    code: DELAIS.code, titre: DELAIS.titre, description: DELAIS.description,
    colonnes: DELAIS.colonnes.map((colonne) => colonne.nom),
    descriptionsColonnes: DELAIS.colonnes.map((colonne) => colonne.description),
    lignes, debut: '2026-10-20T12:00:00Z', fin: '2026-11-19T12:00:00Z', produitA: '2026-11-19T12:00:00Z',
    vide: lignes.length === 0,
  };
}

export async function simulerLesRapportsEtLesVues(page: Page): Promise<void> {
  const vues: Vue[] = [{
    identifiant: VUE_PARTAGEE, nom: 'Délais de l’établissement', codeRapport: DELAIS.code, titreRapport: DELAIS.titre,
    periodeJours: 90, codeTerritoire: null, filtres: [{ colonne: 'intervalle', operateur: 'EGAL', valeur: 'RECEPTION_ASSIGNATION' }],
    triColonne: 'mediane_heures', triSens: 'DECROISSANT', partage: 'ETABLISSEMENT', equipe: null, libelleEquipe: null,
    mienne: false, modifieeA: '2026-11-18T12:00:00Z',
  }];
  let compteur = 0;

  // Addenda 1, Q33 (ADR-0175) : les deux rapports des cibles de Santé Québec, servis par leur propre doublure.
  await page.route('**/api/rapports', async (route) =>
    route.fulfill({ json: [DELAIS, USAGERS_EN_ATTENTE, DUREE_DE_L_ATTENTE, PARC] }));
  await page.route('**/api/rapports/delais_des_demandes?**', async (route) => {
    const produit = produire(new URL(route.request().url()));
    await (typeof produit === 'string' ? refuser(route, produit) : route.fulfill({ json: rapport(produit.lignes) }));
  });
  await page.route('**/api/rapports/delais_des_demandes/detail?**', async (route) => {
    const url = new URL(route.request().url());
    const ligne = Object.fromEntries(DELAIS.dimensionsDuDetail.map((dimension) =>
      [dimension, url.searchParams.get(`ligne.${dimension}`) ?? '']));
    const elements = ligne['intervalle'] === 'RECEPTION_ASSIGNATION' && ligne['service'] === 'Soins infirmiers'
      ? DETAIL.elements : [];
    await route.fulfill({ json: { code: DELAIS.code, titre: DELAIS.titre, ligne, colonnes: DETAIL.colonnes, elements,
      tronque: false, debut: '2026-10-20T12:00:00Z', fin: '2026-11-19T12:00:00Z' } });
  });
  await page.route('**/api/rapports/vues', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: vues });
      return;
    }
    const saisie = route.request().postDataJSON() as Vue & { equipe: string | null };
    if (vues.some((vue) => vue.mienne && vue.nom === saisie.nom)) {
      await refuser(route, `Vous avez déjà une vue nommée « ${saisie.nom} ».`);
      return;
    }
    compteur += 1;
    const vue: Vue = {
      ...saisie, identifiant: `f0000081-0000-4000-8000-1000000000${String(compteur).padStart(2, '0')}`,
      titreRapport: saisie.codeRapport === DELAIS.code ? DELAIS.titre : PARC.titre,
      libelleEquipe: saisie.partage === 'EQUIPE' ? 'Équipe de télésuivi A' : null, mienne: true,
      modifieeA: '2026-11-19T12:00:00Z',
    };
    vues.unshift(vue);
    await route.fulfill({ status: 201, json: vue });
  });
  await page.route('**/api/rapports/vues/*', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').pop();
    const rang = vues.findIndex((vue) => vue.identifiant === identifiant);
    if (rang < 0) {
      await route.fulfill({ status: 404, json: { title: 'Introuvable', detail: 'Vue introuvable.' } });
    } else if (!vues[rang].mienne) {
      await route.fulfill({ status: 403, json: { title: 'Accès refusé',
        detail: 'Seule la personne qui a enregistré cette vue la modifie ou la supprime.' } });
    } else {
      vues.splice(rang, 1);
      await route.fulfill({ status: 204 });
    }
  });
  await simulerLeDictionnaireDeDonnees(page);
  await simulerLeDictionnaireDesInterventions(page);
}

async function simulerLeDictionnaireDeDonnees(page: Page): Promise<void> {
  const dictionnaire = {
    versionDuSchema: '081-rapports-vues-et-dictionnaire',
    tables: [
      { nom: 'demande_service', fichier: 'donnees/demande_service.csv', portee: 'établissement',
        signification: 'Demande de services adressée au soutien à domicile (critères 2.1 à 2.5 du Devis, ADR-0029).',
        colonnes: [
          { nom: 'identifiant', type: 'uuid', obligatoire: true, signification: 'Identifiant de la demande.' },
          { nom: 'recue_a', type: 'timestamp without time zone', obligatoire: true,
            signification: 'Instant de réception de la demande (UTC), premier jalon du critère 2.3.' },
        ] },
      { nom: 'vue_de_rapport', fichier: 'donnees/vue_de_rapport.csv', portee: 'établissement',
        signification: 'Vue de rapport enregistrée par une personne, partagée ou non (critère 11.2 du Devis, ADR-0034).',
        colonnes: [
          { nom: 'proprietaire', type: 'character varying', obligatoire: true,
            signification: 'Compte auteur de la vue, seul à la modifier ou à la supprimer.' },
        ] },
    ],
    exclusions: [{ objet: 'second_facteur', motif: 'Secret d’authentification : inutilisable hors de la plateforme.' }],
  };
  await page.route('**/api/rapports/dictionnaire-de-donnees', async (route) => route.fulfill({ json: dictionnaire }));
}

async function simulerLeDictionnaireDesInterventions(page: Page): Promise<void> {
  const unites = [
    { id: '00000081-0000-4000-8000-0000000000a1', code: 'INTERVENTION', libelle: 'Intervention (à l’acte)', active: true },
    { id: '00000081-0000-4000-8000-0000000000a2', code: 'HEURE', libelle: 'Heure de service', active: true },
  ];
  const nomenclatures = [
    { id: '00000081-0000-4000-8000-0000000000b1', code: 'I_CLSC', libelle: 'I-CLSC', active: true },
    { id: '00000081-0000-4000-8000-0000000000b2', code: 'LOCALE', libelle: 'Nomenclature locale de l’établissement', active: true },
  ];
  type Correspondance = { identifiant: string; nomenclature: { identifiant: string; code: string; libelle: string };
    code: string; libelle: string | null; valideDu: string; valideAu: string | null; enVigueur: boolean; retiree?: boolean };
  const fiches = [
    { type: 'type-d-intervention', valeur: '00000081-0000-4000-8000-0000000000c1', code: 'VISITE_A_DOMICILE',
      libelle: 'Visite à domicile', active: true, codeExterne: null, definition: 'Intervention faite au domicile de l’usager.',
      unite: { identifiant: unites[0].id, code: 'INTERVENTION', libelle: unites[0].libelle }, dureeNormeeMinutes: 60,
      valideDu: '2026-01-01', valideAu: null, correspondances: [{ identifiant: 'c-1',
        nomenclature: { identifiant: nomenclatures[0].id, code: 'I_CLSC', libelle: 'I-CLSC' }, code: 'VD-01', libelle: null,
        valideDu: '2026-01-01', valideAu: null, enVigueur: true }] as Correspondance[] },
    { type: 'service-offert', valeur: '00000081-0000-4000-8000-0000000000c2', code: 'SOINS_INFIRMIERS',
      libelle: 'Soins infirmiers', active: true, codeExterne: null, definition: null as string | null,
      unite: null as { identifiant: string; code: string; libelle: string } | null, dureeNormeeMinutes: null as number | null,
      valideDu: null as string | null, valideAu: null as string | null, correspondances: [] as Correspondance[] },
  ];
  let compteur = 0;

  await page.route('**/api/referentiels/unite-de-mesure', async (route) => route.fulfill({ json: unites }));
  await page.route('**/api/referentiels/nomenclature-externe', async (route) => route.fulfill({ json: nomenclatures }));
  await page.route('**/api/dictionnaire-des-interventions', async (route) => route.fulfill({ json: fiches }));
  await page.route('**/api/dictionnaire-des-interventions/*/*', async (route) => {
    const valeur = new URL(route.request().url()).pathname.split('/').pop();
    const fiche = fiches.find((candidate) => candidate.valeur === valeur);
    const saisie = route.request().postDataJSON() as { definition: string; unite: string | null;
      dureeNormeeMinutes: number | null; valideDu: string | null; valideAu: string | null };
    if (!fiche) {
      await route.fulfill({ status: 404, json: { title: 'Introuvable', detail: 'Valeur introuvable.' } });
      return;
    }
    if (!saisie.definition?.trim()) {
      await refuser(route, 'Une fiche du dictionnaire porte une définition.');
      return;
    }
    const unite = unites.find((candidate) => candidate.id === saisie.unite);
    Object.assign(fiche, { definition: saisie.definition.trim(), dureeNormeeMinutes: saisie.dureeNormeeMinutes,
      unite: unite ? { identifiant: unite.id, code: unite.code, libelle: unite.libelle } : null,
      valideDu: saisie.valideDu ?? '2026-11-19', valideAu: saisie.valideAu });
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/dictionnaire-des-interventions/*/*/correspondances', async (route) => {
    const valeur = new URL(route.request().url()).pathname.split('/').at(-2);
    const fiche = fiches.find((candidate) => candidate.valeur === valeur)!;
    const saisie = route.request().postDataJSON() as { nomenclature: string; code: string; libelle: string | null;
      valideDu: string | null };
    const nomenclature = nomenclatures.find((candidate) => candidate.id === saisie.nomenclature);
    if (!nomenclature || !saisie.code?.trim()) {
      await refuser(route, 'Une correspondance porte sa nomenclature et un code de 1 à 60 caractères.');
      return;
    }
    const enConflit = fiche.correspondances.find((c) => c.nomenclature.identifiant === nomenclature.id && !c.valideAu
      && !c.retiree);
    if (enConflit) {
      await refuser(route, `La nomenclature a déjà le code « ${enConflit.code} » sur cette période : fermez-le avant d'en ajouter un autre.`);
      return;
    }
    compteur += 1;
    fiche.correspondances.push({ identifiant: `c-n${compteur}`,
      nomenclature: { identifiant: nomenclature.id, code: nomenclature.code, libelle: nomenclature.libelle },
      code: saisie.code.trim(), libelle: saisie.libelle, valideDu: saisie.valideDu ?? aujourdhui(), valideAu: null,
      enVigueur: true, retiree: false });
    await route.fulfill({ status: 201 });
  });
  // Le simulateur suit la règle du serveur (US-608) : seule une correspondance qui n'a pas valu un jour passé se retire.
  await page.route('**/api/dictionnaire-des-interventions/*/*/correspondances/*/retrait', async (route) => {
    const segments = new URL(route.request().url()).pathname.split('/');
    const fiche = fiches.find((candidate) => candidate.valeur === segments.at(-4))!;
    const correspondance = fiche.correspondances.find((c) => c.identifiant === segments.at(-2))!;
    if (correspondance.valideDu < aujourdhui() || correspondance.retiree) {
      await refuser(route, `Le code « ${correspondance.code} » vaut depuis le ${correspondance.valideDu} : fermez-le plutôt, il a pu être transmis.`);
      return;
    }
    Object.assign(correspondance, { retiree: true, enVigueur: false });
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/dictionnaire-des-interventions/*/*/correspondances/*/fermeture', async (route) => {
    const segments = new URL(route.request().url()).pathname.split('/');
    const fiche = fiches.find((candidate) => candidate.valeur === segments.at(-4))!;
    const correspondance = fiche.correspondances.find((c) => c.identifiant === segments.at(-2))!;
    if (correspondance.valideDu >= aujourdhui()) {
      await refuser(route, "La fin d'une période de validité suit son premier jour.");
      return;
    }
    Object.assign(correspondance, { valideAu: aujourdhui(), enVigueur: false });
    await route.fulfill({ status: 204 });
  });
}

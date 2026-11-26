import { Page, Route } from '@playwright/test';

import registreUsagers from '../donnees/registre-usagers.json' with { type: 'json' };

/**
 * Doublure des plans d'intervention (lot D1, critères 4.2 et 4.11, ADR-0030) : les cinq types semés par
 * le serveur, les responsables possibles, et des plans propres à la page que l'ouverture et la révision
 * allongent et que les lectures relisent — comme le serveur.
 *
 * <p>Les règles sont celles du domaine (PlanDIntervention, TypeDePlan) : un élément ne se retire pas, la
 * version lue doit être la plus récente, un partenaire n'entre que dans un plan intersectoriel, et la
 * comparaison dit « ajouté », « modifié », « atteint » ou « cessé » élément par élément.
 */

type Etat = 'ACTIF' | 'ATTEINT' | 'CESSE';
type Nature = 'INTERVENANT' | 'EQUIPE' | 'PARTENAIRE';

interface Responsable {
  nature: Nature;
  natureEnClair: string;
  reference: string | null;
  libelle: string;
}

interface Element {
  cle: string;
  intention: { problematique: string; problemeDeSante: string | null; problemeDeSanteLibelle: string | null;
    objectif: string; moyens: string };
  responsables: Responsable[];
  suivi: { echeance: string | null; resultatAttendu: string | null; resultatAtteint: string | null; etat: Etat;
    etatEnClair: string; motifDeCessation: string | null };
}

interface Version {
  numero: number;
  enVigueurLe: string;
  auteur: string;
  enregistreeA: string;
  motif: string | null;
  elements: Element[];
}

interface Plan {
  identifiant: string;
  usager: string;
  type: (typeof TYPES)[number];
  titre: string;
  /** La demande de services d'où le plan découle (ADR-0124), parmi DEMANDES_D_ORIGINE. */
  demande?: string;
  versions: Version[];
}

/**
 * Les demandes de services que la page peut lire, telles que le port des plans les nomme (critère 4.2, ADR-0124) :
 * mêmes identifiants et usagers que la doublure des demandes (demandes-simulees.ts).
 */
const DEMANDES_D_ORIGINE = [
  { identifiant: 'd0000001-0000-4000-8000-000000000001', usager: '9629ae7d-c43e-47d5-bb40-74b3af9d01a8',
    libelle: 'Soins infirmiers — Soins de plaie après chirurgie de la hanche, congé prévu demain.', etat: 'Reçue',
    recueA: '2026-11-18T09:00:00Z', lisible: true },
  { identifiant: 'd0000001-0000-4000-8000-000000000002', usager: '0e8633a8-e99a-453c-bb22-c04341345641',
    libelle: 'Soins infirmiers — Aide au bain deux fois par semaine.', etat: 'En traitement',
    recueA: '2026-11-08T09:00:00Z', lisible: true },
];

function demandeDOrigine(plan: Plan) {
  const demande = DEMANDES_D_ORIGINE.find((candidate) => candidate.identifiant === plan.demande);
  if (!plan.demande) return null;
  if (!demande) return { identifiant: plan.demande, libelle: null, etat: null, recueA: null, lisible: false };
  const { usager: _usager, ...vue } = demande;
  return vue;
}

/** Aujourd'hui au calendrier du poste, comme le champ de date de l'écran. */
const AUJOURDHUI = ((jour: Date) => `${jour.getFullYear()}-${String(jour.getMonth() + 1).padStart(2, '0')}-${String(jour.getDate()).padStart(2, '0')}`)(new Date());

const TYPES = [
  { identifiant: '00000077-0000-4000-8000-000000000001', libelle: 'Plan thérapeutique infirmier (PTI)', interdisciplinaire: false, intersectoriel: false, professionResponsable: 'Infirmière ou infirmier' },
  { identifiant: '00000077-0000-4000-8000-000000000002', libelle: 'Plan de soins', interdisciplinaire: false, intersectoriel: false, professionResponsable: null },
  { identifiant: '00000077-0000-4000-8000-000000000003', libelle: 'Plan d\'intervention (PI)', interdisciplinaire: false, intersectoriel: false, professionResponsable: null },
  { identifiant: '00000077-0000-4000-8000-000000000004', libelle: 'Plan d\'intervention interdisciplinaire (PII)', interdisciplinaire: true, intersectoriel: false, professionResponsable: null },
  { identifiant: '00000077-0000-4000-8000-000000000005', libelle: 'Plan de services individualisé (PSI)', interdisciplinaire: true, intersectoriel: true, professionResponsable: null },
] as const;

const EQUIPES = [{ reference: '00000078-0000-4000-8000-000000000001', libelle: 'Soins infirmiers SAD — Est' }];
const INTERVENANTS = [
  { reference: 'inf.tremblay', libelle: 'Infirmière Tremblay' },
  { reference: 'ergo.cote', libelle: 'Marc Côté, ergothérapeute' },
];

const ETATS: Record<Etat, string> = { ACTIF: 'Actif', ATTEINT: 'Atteint', CESSE: 'Cessé' };
const NATURES: Record<Nature, string> = { INTERVENANT: 'Intervenant', EQUIPE: 'Équipe', PARTENAIRE: 'Partenaire' };
const CHAMPS: [string, string, (element: Element) => string | null][] = [
  ['problematique', 'Problématique', (element) => element.intention.problematique],
  ['problemeDeSante', 'Problème du dossier', (element) => element.intention.problemeDeSanteLibelle],
  ['objectif', 'Objectif', (element) => element.intention.objectif],
  ['moyens', 'Moyens et interventions', (element) => element.intention.moyens],
  ['responsables', 'Responsables', (element) => element.responsables.map((r) => `${r.natureEnClair} : ${r.libelle}`).join('; ') || null],
  ['echeance', 'Échéance', (element) => element.suivi.echeance],
  ['resultatAttendu', 'Résultat attendu', (element) => element.suivi.resultatAttendu],
  ['resultatAtteint', 'Résultat atteint', (element) => element.suivi.resultatAtteint],
  ['etat', 'État', (element) => element.suivi.etatEnClair],
  ['motifDeCessation', 'Motif de cessation', (element) => element.suivi.motifDeCessation],
];

function element(cle: string, objectif: string, etat: Etat, autres: Partial<Element['suivi']> = {},
                 responsables: Responsable[] = []): Element {
  return {
    cle,
    intention: { problematique: 'Plaie de pression au talon droit', problemeDeSante: null, problemeDeSanteLibelle: null,
      objectif, moyens: 'Pansement hydrocolloïde aux trois jours; repositionnement' },
    responsables,
    suivi: { echeance: null, resultatAttendu: 'Plaie refermée', resultatAtteint: null, etat, etatEnClair: ETATS[etat],
      motifDeCessation: null, ...autres },
  };
}

function planDeDepart(): Plan {
  const infirmiere: Responsable = { nature: 'INTERVENANT', natureEnClair: 'Intervenant', reference: 'inf.tremblay', libelle: 'Infirmière Tremblay' };
  return {
    identifiant: '00000079-0000-4000-8000-000000000001',
    usager: '9629ae7d-c43e-47d5-bb40-74b3af9d01a8',
    type: TYPES[0],
    titre: 'PTI — soins de plaie',
    demande: 'd0000001-0000-4000-8000-000000000001',
    versions: [
      { numero: 1, enVigueurLe: '2026-10-01', auteur: 'inf.tremblay', enregistreeA: '2026-10-01T14:00:00Z', motif: null,
        elements: [element('00000080-0000-4000-8000-000000000001', 'Cicatrisation de la plaie', 'ACTIF',
          { echeance: '2026-11-15' }, [infirmiere])] },
      { numero: 2, enVigueurLe: '2026-11-01', auteur: 'inf.tremblay', enregistreeA: '2026-11-01T14:00:00Z',
        motif: 'Réévaluation à quatre semaines',
        elements: [
          element('00000080-0000-4000-8000-000000000001', 'Cicatrisation complète de la plaie', 'ACTIF',
            { echeance: '2026-12-15' }, [infirmiere]),
          { ...element('00000080-0000-4000-8000-000000000002', 'Prévenir les chutes à domicile', 'ACTIF', {
            resultatAttendu: 'Aucune chute' }), intention: { problematique: 'Risque de chute', problemeDeSante: null,
            problemeDeSanteLibelle: null, objectif: 'Prévenir les chutes à domicile', moyens: 'Évaluation du domicile' } },
        ] },
    ],
  };
}

function situation(plan: Plan, version: Version): { situation: string; situationEnClair: string } {
  if (version.enVigueurLe > AUJOURDHUI) {
    return { situation: 'A_VENIR', situationEnClair: 'À venir' };
  }
  const enVigueur = [...plan.versions].reverse().find((candidate) => candidate.enVigueurLe <= AUJOURDHUI);
  return enVigueur?.numero === version.numero
    ? { situation: 'EN_VIGUEUR', situationEnClair: 'En vigueur' }
    : { situation: 'REMPLACEE', situationEnClair: 'Remplacée' };
}

function changements(de: Version | undefined, a: Version) {
  return a.elements.flatMap((apres) => {
    const avant = de?.elements.find((candidat) => candidat.cle === apres.cle);
    if (!avant) {
      return [{ element: apres.cle, nature: 'AJOUTE', natureEnClair: 'Ajouté', objectif: apres.intention.objectif, ecarts: [] }];
    }
    const ecarts = CHAMPS.filter(([, , lire]) => lire(avant) !== lire(apres))
      .map(([champ, libelle, lire]) => ({ champ, libelle, avant: lire(avant), apres: lire(apres) }));
    if (ecarts.length === 0) {
      return [];
    }
    const etatChange = avant.suivi.etat !== apres.suivi.etat && apres.suivi.etat !== 'ACTIF';
    const nature = etatChange ? apres.suivi.etat : 'MODIFIE';
    const natureEnClair = etatChange ? ETATS[apres.suivi.etat] : 'Modifié';
    return [{ element: apres.cle, nature, natureEnClair, objectif: apres.intention.objectif, ecarts }];
  });
}

function resume(plan: Plan, version: Version) {
  const precedente = plan.versions.find((candidate) => candidate.numero === version.numero - 1);
  const liste = changements(precedente, version);
  const compte = (nature: string) => liste.filter((changement) => changement.nature === nature).length;
  return {
    numero: version.numero, enVigueurLe: version.enVigueurLe, auteur: version.auteur, enregistreeA: version.enregistreeA,
    motif: version.motif, ...situation(plan, version),
    bilan: { ajouts: compte('AJOUTE'), modifications: compte('MODIFIE'), atteints: compte('ATTEINT'), cessations: compte('CESSE') },
  };
}

function vuePlan(plan: Plan) {
  const enVigueur = [...plan.versions].reverse().find((version) => version.enVigueurLe <= AUJOURDHUI);
  const courante = enVigueur ?? plan.versions.at(-1)!;
  return {
    identifiant: plan.identifiant, type: plan.type, titre: plan.titre, demandeDeService: demandeDOrigine(plan),
    versionEnVigueur: enVigueur?.numero ?? null,
    chronologie: [...plan.versions].reverse().map((version) => resume(plan, version)),
    courante: { resume: resume(plan, courante), elements: courante.elements },
  };
}

function vueResume(plan: Plan) {
  const enVigueur = [...plan.versions].reverse().find((version) => version.enVigueurLe <= AUJOURDHUI);
  const derniere = plan.versions.at(-1)!;
  return {
    identifiant: plan.identifiant, type: plan.type.libelle, titre: plan.titre, ouvertPar: plan.versions[0].auteur,
    ouvertA: plan.versions[0].enregistreeA, versionEnVigueur: enVigueur?.numero ?? null, derniereVersion: derniere.numero,
    reviseA: derniere.enregistreeA,
    elementsActifs: (enVigueur ?? derniere).elements.filter((candidat) => candidat.suivi.etat === 'ACTIF').length,
  };
}

interface ElementRecu {
  cle?: string;
  problematique: string;
  problemeDeSante?: string;
  objectif: string;
  moyens: string;
  responsables?: { nature: Nature; reference?: string; libelle?: string }[];
  echeance?: string;
  resultatAttendu?: string;
  resultatAtteint?: string;
  etat: Etat;
  motifDeCessation?: string;
}

interface ContenuRecu {
  enVigueurLe: string;
  motif?: string;
  elements: ElementRecu[];
}

function libelleDuResponsable(responsable: { nature: Nature; reference?: string; libelle?: string }): string | undefined {
  if (responsable.nature === 'PARTENAIRE') {
    return responsable.libelle;
  }
  const options = responsable.nature === 'EQUIPE' ? EQUIPES : INTERVENANTS;
  return options.find((option) => option.reference === responsable.reference)?.libelle;
}

function versElement(recu: ElementRecu, rang: number, compteur: number): Element {
  return {
    cle: recu.cle ?? `00000081-0000-4000-8000-${String(compteur * 100 + rang).padStart(12, '0')}`,
    intention: { problematique: recu.problematique, problemeDeSante: recu.problemeDeSante ?? null,
      problemeDeSanteLibelle: recu.problemeDeSante ? 'Problème du dossier' : null, objectif: recu.objectif,
      moyens: recu.moyens },
    responsables: (recu.responsables ?? []).map((responsable) => ({ nature: responsable.nature,
      natureEnClair: NATURES[responsable.nature], reference: responsable.nature === 'PARTENAIRE' ? null : responsable.reference ?? null,
      libelle: libelleDuResponsable(responsable) ?? '?' })),
    suivi: { echeance: recu.echeance ?? null, resultatAttendu: recu.resultatAttendu ?? null,
      resultatAtteint: recu.resultatAtteint ?? null, etat: recu.etat, etatEnClair: ETATS[recu.etat],
      motifDeCessation: recu.motifDeCessation ?? null },
  };
}

/** Le refus que le serveur opposerait à ce contenu pour ce type, ou null. */
function refus(type: Plan['type'], contenu: ContenuRecu, precedente?: Version, versionLue?: number): string | null {
  if (precedente && versionLue !== precedente.numero) {
    return `Une autre version (${precedente.numero}) a été enregistrée depuis que vous avez ouvert la version ${versionLue} : relisez le plan avant de le réviser.`;
  }
  if (precedente && !contenu.motif?.trim()) {
    return 'Une révision dit pourquoi le plan change : indiquez le motif.';
  }
  if (precedente?.elements.some((ancien) => !contenu.elements.some((recu) => recu.cle === ancien.cle))) {
    return 'Un élément ne se retire pas d\'un plan : indiquez qu\'il est cessé, avec son motif, ou atteint.';
  }
  if (contenu.elements.some((recu) => recu.etat === 'CESSE' && !recu.motifDeCessation?.trim())) {
    return 'Un élément cessé dit pourquoi : indiquez le motif de cessation.';
  }
  if (!type.intersectoriel && contenu.elements.some((recu) => recu.responsables?.some((r) => r.nature === 'PARTENAIRE'))) {
    return `Un ${type.libelle} n'engage pas de partenaire hors de l'établissement : seul un plan intersectoriel (PSI, par exemple) le fait. Nommez un intervenant ou une équipe.`;
  }
  return null;
}

/** Le type que la règle de consignation réserve à d'autres champs d'exercice que celui de l'intervenante. */
const TYPE_RESERVE = TYPES[2].identifiant;

interface Ciblage {
  type: string;
  libelle: string;
  actif: boolean;
  dimensions: Record<string, string[]>;
  definiPar: string;
  definiA: string;
}

const DIMENSIONS: Record<string, { code: string; libelle: string; active: boolean }[]> = {
  professions: [{ code: 'INFIRMIERE', libelle: 'Infirmière ou infirmier', active: true },
    { code: 'TRAVAILLEUR_SOCIAL', libelle: 'Travailleuse ou travailleur social', active: true }],
  roles: [{ code: 'ROLE_TS_INTERVENANT', libelle: 'ROLE_TS_INTERVENANT', active: true }],
  services: [],
  programmes: [{ code: 'SAD', libelle: 'Soutien à domicile', active: true }],
  territoires: [{ code: 'T-EST', libelle: 'Secteur Est', active: true }],
  contextes: [{ code: 'DOMICILE', libelle: 'Visite à domicile', active: true },
    { code: 'TELECONSULTATION', libelle: 'Téléconsultation', active: true }],
};

/** Chaque type, proposé ou non à l'intervenante, et pourquoi : règle de consignation, puis contexte ciblé. */
function typesProposes(ciblages: readonly Ciblage[], contexte: string | null): object[] {
  return TYPES.map((type) => {
    const motifs: string[] = [];
    if (type.identifiant === TYPE_RESERVE) {
      motifs.push('réservé par l\'établissement à d\'autres champs d\'exercice');
    }
    const contextes = ciblages.find((ciblage) => ciblage.type === type.identifiant)?.dimensions['contextes'] ?? [];
    if (contextes.length > 0 && !contextes.includes(contexte ?? '')) {
      motifs.push(`contexte d'intervention hors de : ${contextes.join(', ')}`);
    }
    return { type, propose: motifs.length === 0, motifs };
  });
}

async function refuser(route: Route, detail: string): Promise<void> {
  await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail } });
}

export async function simulerLesPlansDIntervention(page: Page): Promise<void> {
  const plans: Plan[] = [planDeDepart()];
  let compteur = 1;

  // Un usager du registre par son identifiant : le lien d'une demande vers ses plans l'ouvre ainsi (ADR-0124).
  await page.route(/\/api\/registre-usagers\/[0-9a-f-]{36}$/, async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-1);
    const usager = registreUsagers.elements.find((candidat) => candidat.identifiant === identifiant);
    await route.fulfill(usager ? { json: usager } : { status: 404, contentType: 'application/problem+json',
      json: { title: 'Introuvable', status: 404, detail: 'Usager introuvable.' } });
  });
  await page.route('**/api/plans-d-intervention/types', async (route) => {
    await route.fulfill({ json: TYPES });
  });
  await page.route('**/api/plans-d-intervention/responsables', async (route) => {
    await route.fulfill({ json: { equipes: EQUIPES, intervenants: INTERVENANTS } });
  });

  // Lot D3 (ADR-0056) : le PI est réservé à d'autres champs d'exercice que celui de l'intervenante; le PII est
  // ciblé sur le contexte « à domicile ». Le pilotage cible les types; un code inconnu est refusé.
  const ciblages: Ciblage[] = [{ type: TYPES[3].identifiant, libelle: TYPES[3].libelle, actif: true,
    dimensions: { contextes: ['DOMICILE'] }, definiPar: 'pilote.cn', definiA: '2026-11-20T14:00:00Z' }];
  await page.route('**/api/plans-d-intervention/ciblages', async (route) => {
    await route.fulfill({ json: { dimensions: DIMENSIONS, types: ciblages } });
  });
  await page.route('**/api/plans-d-intervention/ciblages/*', async (route) => {
    const type = TYPES.find((candidat) => route.request().url().endsWith(candidat.identifiant))!;
    const dimensions = route.request().postDataJSON() as Record<string, string[]>;
    const inconnus = Object.entries(dimensions).flatMap(([dimension, codes]) => codes.filter((code) =>
      !(DIMENSIONS[dimension] ?? []).some((option) => option.code === code)));
    if (inconnus.length > 0) {
      await refuser(route, `Valeur(s) inconnue(s) de l'établissement : ${inconnus.join(', ')}.`);
      return;
    }
    const ciblage = { type: type.identifiant, libelle: type.libelle, actif: true, dimensions,
      definiPar: 'pilote.cn', definiA: '2026-11-21T15:00:00Z' };
    ciblages.splice(0, ciblages.length, ...ciblages.filter((existant) => existant.type !== type.identifiant), ciblage);
    await route.fulfill({ json: ciblage });
  });

  await page.route('**/api/plans-d-intervention/usagers/**', async (route: Route) => {
    const url = new URL(route.request().url());
    const [, usager, identifiant, sorte, numero] = url.pathname.split('/api/plans-d-intervention/usagers')[1].split('/');
    const plan = plans.find((candidat) => candidat.identifiant === identifiant && candidat.usager === usager);
    if (identifiant === 'demandes-possibles') {
      await route.fulfill({ json: DEMANDES_D_ORIGINE.filter((demande) => demande.usager === usager)
        .map(({ usager: _usager, ...vue }) => vue) });
      return;
    }
    if (identifiant === 'types-proposes') {
      await route.fulfill({ json: typesProposes(ciblages, url.searchParams.get('contexte')) });
      return;
    }
    if (!identifiant) {
      if (route.request().method() !== 'POST') {
        await route.fulfill({ json: plans.filter((candidat) => candidat.usager === usager).map(vueResume) });
        return;
      }
      const corps = route.request().postDataJSON() as { type: string; titre: string; contenu: ContenuRecu;
        demandeDeService?: string };
      const type = TYPES.find((candidat) => candidat.identifiant === corps.type);
      if (!type || !corps.titre || !corps.contenu?.elements?.length) {
        await route.fulfill({ status: 400, contentType: 'application/problem+json', json: { title: 'Requête invalide', status: 400, detail: 'Indiquez le type, le titre et au moins un élément.' } });
        return;
      }
      if (type.identifiant === TYPE_RESERVE) {
        await route.fulfill({ status: 403, contentType: 'application/problem+json', json: { title: 'Accès refusé',
          status: 403, detail: 'Votre champ d\'exercice ne vous permet pas de rédiger ce type de plan '
            + 'd\'intervention : l\'établissement le réserve à d\'autres catégories d\'intervenants.' } });
        return;
      }
      const motifDuRefus = refus(type, corps.contenu);
      if (motifDuRefus) {
        await refuser(route, motifDuRefus);
        return;
      }
      // La demande choisie est une demande de cet usager, lisible : le serveur le vérifie (ADR-0124).
      const origine = DEMANDES_D_ORIGINE.find((demande) => demande.identifiant === corps.demandeDeService);
      if (corps.demandeDeService && !origine) {
        await refuser(route, 'La demande de services choisie est introuvable dans votre établissement ou hors de votre portée : choisissez-la parmi les demandes de l\'usager.');
        return;
      }
      if (origine && origine.usager !== usager) {
        await refuser(route, 'La demande de services choisie concerne un autre usager : un plan ne découle que d\'une demande de son propre usager.');
        return;
      }
      compteur++;
      const nouveau: Plan = { identifiant: `00000079-0000-4000-8000-${String(compteur).padStart(12, '0')}`, usager, type,
        titre: corps.titre, demande: origine?.identifiant, versions: [{ numero: 1, enVigueurLe: corps.contenu.enVigueurLe, auteur: 'inf.tremblay',
          enregistreeA: '2026-11-19T15:00:00Z', motif: null,
          elements: corps.contenu.elements.map((recu, rang) => versElement(recu, rang, compteur)) }] };
      plans.push(nouveau);
      await route.fulfill({ status: 201, json: { identifiant: nouveau.identifiant, message: 'Plan ouvert, version 1 enregistrée.' } });
      return;
    }
    if (!plan) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json', json: { title: 'Introuvable', status: 404, detail: 'Plan d\'intervention introuvable pour cet usager.' } });
      return;
    }
    if (sorte === 'comparaison') {
      const de = Number(url.searchParams.get('de'));
      const a = Number(url.searchParams.get('a'));
      const versionDe = plan.versions.find((version) => version.numero === de)!;
      const versionA = plan.versions.find((version) => version.numero === a)!;
      await route.fulfill({ json: { de: resume(plan, versionDe), a: resume(plan, versionA),
        dateDEntreeEnVigueurChangee: versionDe.enVigueurLe !== versionA.enVigueurLe, changements: changements(versionDe, versionA) } });
      return;
    }
    if (sorte === 'versions' && numero) {
      const version = plan.versions.find((candidate) => candidate.numero === Number(numero))!;
      await route.fulfill({ json: { resume: resume(plan, version), elements: version.elements } });
      return;
    }
    if (sorte === 'versions') {
      const corps = route.request().postDataJSON() as { versionLue: number; contenu: ContenuRecu };
      const motifDuRefus = refus(plan.type, corps.contenu, plan.versions.at(-1), corps.versionLue);
      if (motifDuRefus) {
        await refuser(route, motifDuRefus);
        return;
      }
      compteur++;
      const numeroNouveau = plan.versions.length + 1;
      plan.versions.push({ numero: numeroNouveau, enVigueurLe: corps.contenu.enVigueurLe, auteur: 'inf.tremblay',
        enregistreeA: '2026-11-19T15:00:00Z', motif: corps.contenu.motif ?? null,
        elements: corps.contenu.elements.map((recu, rang) => versElement(recu, rang, compteur)) });
      await route.fulfill({ status: 201, json: { numero: numeroNouveau, message: `Version ${numeroNouveau} enregistrée.` } });
      return;
    }
    await route.fulfill({ json: vuePlan(plan) });
  });
}

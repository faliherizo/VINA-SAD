import { Page, Route } from '@playwright/test';

import registreUsagers from '../donnees/registre-usagers.json' with { type: 'json' };
import identitesHorsRegistre from '../donnees/identites-hors-registre.json' with { type: 'json' };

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

interface Inscription {
  cle: string;
  section: string;
  numero: number;
  inscriteLe: string;
  initiales: string;
  valeurs: Record<string, string>;
  closeLe: string | null;
  closePar: string | null;
}

interface Version {
  numero: number;
  enVigueurLe: string;
  auteur: string;
  enregistreeA: string;
  motif: string | null;
  elements: Element[];
  /** Les inscriptions en registre, si le plan suit un gabarit (ADR-0142). */
  inscriptions?: Inscription[];
}

/** Un gabarit tel que le serveur le rend (VueGabarit, ADR-0142). */
interface GabaritVu {
  code: string;
  version: number;
  libelle: string;
  libelleAnglais: string | null;
  source: string | null;
  aConfirmer: boolean;
  sections: { code: string; libelle: string; libelleAnglais: string | null; nature: 'ELEMENTS' | 'REGISTRE';
    obligatoire: boolean; cloture: string | null; clotureAnglais: string | null;
    champs: { code: string; libelle: string; libelleAnglais: string | null; nature: string; obligatoire: boolean }[] }[];
  definiPar: string;
  definiA: string;
}

/** Un fichier de gabarit (format « telesoin.gabarit-de-plan/1 »), tel que l'écran l'envoie. */
interface FichierDeGabarit {
  format?: string;
  code: string;
  libelles: { fr: string; en?: string };
  source?: string;
  aConfirmer: boolean;
  sections: { code: string; libelles: { fr: string; en?: string }; nature: 'ELEMENTS' | 'REGISTRE'; obligatoire: boolean;
    cloture?: { fr: string; en?: string }; champs?: { code: string; libelles: { fr: string; en?: string };
      nature: string; obligatoire: boolean }[] }[];
}

/** Le fichier tel que le serveur le relirait, à cette version : la vue que l'écran reçoit. */
function vueDuGabarit(fichier: FichierDeGabarit, version: number): GabaritVu {
  return {
    code: fichier.code, version, libelle: fichier.libelles.fr, libelleAnglais: fichier.libelles.en ?? null,
    source: fichier.source ?? null, aConfirmer: fichier.aConfirmer, definiPar: 'pilote.cn',
    definiA: '2026-11-27T15:00:00Z',
    sections: fichier.sections.map((section) => ({ code: section.code, libelle: section.libelles.fr,
      libelleAnglais: section.libelles.en ?? null, nature: section.nature, obligatoire: section.obligatoire,
      cloture: section.cloture?.fr ?? null, clotureAnglais: section.cloture?.en ?? null,
      champs: (section.champs ?? []).map((champ) => ({ code: champ.code, libelle: champ.libelles.fr,
        libelleAnglais: champ.libelles.en ?? null, nature: champ.nature, obligatoire: champ.obligatoire })) })),
  };
}

interface InscriptionRecue {
  cle?: string;
  section: string;
  inscriteLe: string;
  initiales: string;
  valeurs?: Record<string, string>;
  closeLe?: string;
  closePar?: string;
}

/** Le refus que le domaine opposerait à ces inscriptions selon le gabarit (GabaritDePlan, PlanDIntervention). */
function refusDuGabarit(gabarit: GabaritVu, contenu: ContenuRecu, precedente?: Version): string | null {
  const recues = contenu.inscriptions ?? [];
  if (precedente?.inscriptions?.some((ancienne) => {
    const reprise = recues.find((recue) => recue.cle === ancienne.cle);
    return !reprise || (ancienne.closeLe !== null && reprise.closeLe !== ancienne.closeLe);
  })) {
    return 'Une inscription au registre ne se retire ni ne se réécrit, et une clôture est définitive : clôturez-la, datée et paraphée, puis inscrivez-en une nouvelle.';
  }
  for (const recue of recues) {
    const section = gabarit.sections.find((candidate) => candidate.code === recue.section);
    const manquant = section?.champs.find((champ) => champ.obligatoire && !recue.valeurs?.[champ.code]?.trim());
    if (section && manquant) {
      return `« ${manquant.libelle} » est obligatoire dans la rubrique « ${section.libelle} » (inscription 1).`;
    }
  }
  const vide = gabarit.sections.find((section) => section.obligatoire && (section.nature === 'ELEMENTS'
    ? contenu.elements.length === 0 : !recues.some((recue) => recue.section === section.code)));
  return vide ? `« ${vide.libelle} » est obligatoire dans ce plan : inscrivez-y au moins une entrée.` : null;
}

/** Les inscriptions de la version : reprises avec leur numéro, nouvelles au numéro suivant de leur rubrique. */
function versInscriptions(recues: InscriptionRecue[], precedente: Version | undefined, compteur: number): Inscription[] {
  const derniers = new Map<string, number>();
  for (const ancienne of precedente?.inscriptions ?? []) {
    derniers.set(ancienne.section, Math.max(derniers.get(ancienne.section) ?? 0, ancienne.numero));
  }
  return recues.map((recue, rang) => {
    const ancienne = precedente?.inscriptions?.find((candidate) => candidate.cle === recue.cle);
    const numero = ancienne?.numero ?? (derniers.get(recue.section) ?? 0) + 1;
    if (!ancienne) {
      derniers.set(recue.section, numero);
    }
    return { cle: ancienne?.cle ?? `00000142-0000-4000-8000-${String(compteur * 100 + rang).padStart(12, '0')}`,
      section: ancienne?.section ?? recue.section, numero, inscriteLe: recue.inscriteLe, initiales: recue.initiales,
      valeurs: recue.valeurs ?? {}, closeLe: recue.closeLe ?? null, closePar: recue.closeLe ? recue.closePar ?? null : null };
  });
}

/** Les inscriptions ajoutées ou closes d'une version à l'autre. */
function changementsDInscriptions(de: Version, a: Version) {
  return (a.inscriptions ?? []).flatMap((apres) => {
    const avant = de.inscriptions?.find((candidate) => candidate.cle === apres.cle);
    if (!avant) {
      return [{ inscription: apres.cle, section: apres.section, numero: apres.numero, nature: 'INSCRITE', natureEnClair: 'Inscrite' }];
    }
    return !avant.closeLe && apres.closeLe
      ? [{ inscription: apres.cle, section: apres.section, numero: apres.numero, nature: 'CLOSE', natureEnClair: 'Close' }] : [];
  });
}

interface Plan {
  identifiant: string;
  usager: string;
  type: (typeof TYPES)[number];
  titre: string;
  /** La demande de services d'où le plan découle (ADR-0124), parmi DEMANDES_D_ORIGINE. */
  demande?: string;
  /** Le gabarit que le plan suit depuis son ouverture (ADR-0142). */
  gabarit?: GabaritVu;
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
    courante: { resume: resume(plan, courante), elements: courante.elements, inscriptions: courante.inscriptions ?? [] },
    ...(plan.gabarit ? { gabarit: plan.gabarit } : {}),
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
  inscriptions?: InscriptionRecue[];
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

  // ADR-0142 : aucun gabarit n'est semé; le pilotage en importe un (aperçu sans écriture), puis l'active pour un type.
  const gabarits: GabaritVu[] = [];
  const activations = new Map<string, { code: string; version: number } | null>();
  const applicable = (type: string) => {
    const activation = activations.get(type);
    return activation ? gabarits.find((gabarit) => gabarit.code === activation.code
      && gabarit.version === activation.version) : undefined;
  };
  const prochaineVersion = (code: string) => gabarits.filter((gabarit) => gabarit.code === code).length + 1;
  const fichierRefuse = (fichier: FichierDeGabarit) => fichier.format !== 'telesoin.gabarit-de-plan/1'
    || !fichier.code || !fichier.sections?.length;
  await page.route('**/api/plans-d-intervention/gabarits/apercu', async (route) => {
    const fichier = route.request().postDataJSON() as FichierDeGabarit;
    if (fichierRefuse(fichier)) {
      await route.fulfill({ status: 400, contentType: 'application/problem+json', json: { title: 'Requête invalide',
        status: 400, detail: 'Le fichier n\'est pas un gabarit au format « telesoin.gabarit-de-plan/1 ».' } });
      return;
    }
    const version = prochaineVersion(fichier.code);
    await route.fulfill({ json: { gabarit: vueDuGabarit(fichier, version), ...(version > 1 ? { remplace: version - 1 } : {}) } });
  });
  await page.route('**/api/plans-d-intervention/gabarits', async (route) => {
    if (route.request().method() === 'POST') {
      const fichier = route.request().postDataJSON() as FichierDeGabarit;
      const vue = vueDuGabarit(fichier, prochaineVersion(fichier.code));
      gabarits.push(vue);
      await route.fulfill({ status: 201, json: vue });
      return;
    }
    await route.fulfill({ json: { versions: gabarits, activations: [...activations.entries()].map(([type, gabarit]) => ({
      type, libelleDuType: TYPES.find((candidat) => candidat.identifiant === type)!.libelle,
      ...(gabarit ? { gabarit: gabarit.code, version: gabarit.version } : {}), activePar: 'pilote.cn',
      activeA: '2026-11-27T15:00:00Z' })) } });
  });
  await page.route('**/api/plans-d-intervention/gabarits/activations/*', async (route) => {
    const type = TYPES.find((candidat) => route.request().url().endsWith(candidat.identifiant))!;
    const demande = route.request().postDataJSON() as { code?: string; version?: number };
    if (demande.code && !gabarits.some((gabarit) => gabarit.code === demande.code && gabarit.version === demande.version)) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json', json: { title: 'Introuvable', status: 404,
        detail: `Le gabarit « ${demande.code} » n'a pas de version ${demande.version} dans votre établissement : importez-le avant de l'activer.` } });
      return;
    }
    activations.set(type.identifiant, demande.code ? { code: demande.code, version: demande.version! } : null);
    await route.fulfill({ json: { type: type.identifiant, libelleDuType: type.libelle,
      ...(demande.code ? { gabarit: demande.code, version: demande.version } : {}), activePar: 'pilote.cn',
      activeA: '2026-11-27T15:00:00Z' } });
  });
  await page.route('**/api/plans-d-intervention/types/*/gabarit', async (route) => {
    const type = new URL(route.request().url()).pathname.split('/').at(-2)!;
    const gabarit = applicable(type);
    await route.fulfill({ json: gabarit ? { gabarit } : {} });
  });

  // Un usager du registre par son identifiant : le lien d'une demande vers ses plans l'ouvre ainsi (ADR-0124), et
  // le bandeau de l'espace de l'usager y lit son identité (US-569). L'usager suivi à domicile des scénarios
  // (comptes.json) et l'usager du dossier de télésuivi (dossier-usager.json) ne sont pas au registre importé : leur
  // identité vient d'un jeu à part.
  await page.route(/\/api\/registre-usagers\/[0-9a-f-]{36}$/, async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-1);
    const usager = [...registreUsagers.elements, ...identitesHorsRegistre.elements]
      .find((candidat) => candidat.identifiant === identifiant);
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
      if (!type || !corps.titre || (!corps.contenu?.elements?.length && !corps.contenu?.inscriptions?.length)) {
        await route.fulfill({ status: 400, contentType: 'application/problem+json', json: { title: 'Requête invalide', status: 400, detail: 'Indiquez le type, le titre et au moins un élément.' } });
        return;
      }
      if (type.identifiant === TYPE_RESERVE) {
        await route.fulfill({ status: 403, contentType: 'application/problem+json', json: { title: 'Accès refusé',
          status: 403, detail: 'Votre champ d\'exercice ne vous permet pas de rédiger ce type de plan '
            + 'd\'intervention : l\'établissement le réserve à d\'autres catégories d\'intervenants.' } });
        return;
      }
      const gabarit = applicable(type.identifiant);
      const motifDuRefus = refus(type, corps.contenu) ?? (gabarit ? refusDuGabarit(gabarit, corps.contenu) : null);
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
        titre: corps.titre, demande: origine?.identifiant, gabarit, versions: [{ numero: 1, enVigueurLe: corps.contenu.enVigueurLe, auteur: 'inf.tremblay',
          enregistreeA: '2026-11-19T15:00:00Z', motif: null,
          elements: corps.contenu.elements.map((recu, rang) => versElement(recu, rang, compteur)),
          inscriptions: versInscriptions(corps.contenu.inscriptions ?? [], undefined, compteur) }] };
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
        dateDEntreeEnVigueurChangee: versionDe.enVigueurLe !== versionA.enVigueurLe, changements: changements(versionDe, versionA),
        inscriptions: changementsDInscriptions(versionDe, versionA) } });
      return;
    }
    // Addenda 1, Q19 (ADR-0179) : le plan remis à l'usager, un PDF de la version et dans la langue demandées.
    if (sorte === 'remise') {
      const version = plan.versions.find((candidate) => candidate.numero === Number(url.searchParams.get('version')));
      const langue = url.searchParams.get('langue');
      if (!version || !langue) {
        await route.fulfill({ status: 400, contentType: 'application/problem+json', json: { title: 'Requête invalide',
          status: 400, detail: 'Indiquez la version et la langue du plan à remettre.' } });
        return;
      }
      await route.fulfill({ status: 200, contentType: 'application/pdf', body: `%PDF-1.7 plan ${version.numero} ${langue}`,
        headers: { 'Content-Disposition': `attachment; filename="plan-d-intervention-v${version.numero}.pdf"`,
          'Cache-Control': 'no-store' } });
      return;
    }
    if (sorte === 'versions' && numero) {
      const version = plan.versions.find((candidate) => candidate.numero === Number(numero))!;
      await route.fulfill({ json: { resume: resume(plan, version), elements: version.elements,
        inscriptions: version.inscriptions ?? [] } });
      return;
    }
    if (sorte === 'versions') {
      const corps = route.request().postDataJSON() as { versionLue: number; contenu: ContenuRecu };
      const motifDuRefus = refus(plan.type, corps.contenu, plan.versions.at(-1), corps.versionLue)
        ?? (plan.gabarit ? refusDuGabarit(plan.gabarit, corps.contenu, plan.versions.at(-1)) : null);
      if (motifDuRefus) {
        await refuser(route, motifDuRefus);
        return;
      }
      compteur++;
      const numeroNouveau = plan.versions.length + 1;
      plan.versions.push({ numero: numeroNouveau, enVigueurLe: corps.contenu.enVigueurLe, auteur: 'inf.tremblay',
        enregistreeA: '2026-11-19T15:00:00Z', motif: corps.contenu.motif ?? null,
        elements: corps.contenu.elements.map((recu, rang) => versElement(recu, rang, compteur)),
        inscriptions: versInscriptions(corps.contenu.inscriptions ?? [], plan.versions.at(-1), compteur) });
      await route.fulfill({ status: 201, json: { numero: numeroNouveau, message: `Version ${numeroNouveau} enregistrée.` } });
      return;
    }
    await route.fulfill({ json: vuePlan(plan) });
  });
}

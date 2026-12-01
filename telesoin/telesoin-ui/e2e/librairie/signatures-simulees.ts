import { Page, Route } from '@playwright/test';

import CIRCUITS from '../donnees/circuit-de-signatures.json' with { type: 'json' };
import { identiteDuScenario } from './connexion';

/**
 * Doublure de la signature des documents cliniques (lot A4, critère 4.8, ADR-0041) : une règle publiée
 * pour les versions de plan (cosignature par le pilotage clinique), la version 1 du PTI de démonstration
 * déjà signée et cosignée, et un état propre à la page que les gestes allongent.
 *
 * <p>Les règles sont celles du domaine : seul l'auteur signe; puis le circuit de la règle (ADR-0173) — des étapes
 * ordonnées, chacune confiée à un rôle ou à une équipe, avec le nombre de signatures qu'elle attend; une même personne
 * ne compte qu'une fois; un refus se motive et interrompt le circuit, comme une version remplacée; une étape décidée ne
 * se redécide pas (409). La règle propre au type de plan l'emporte sur la règle générale; le jeu « circuit de
 * signatures » (donnees/circuit-de-signatures.json) ajoute ses types de plan, son équipe et son PSI en cours. Comme
 * le serveur, chaque acte exige une preuve d'identité qu'il consomme : le premier essai répond 403
 * « reauthentification-exigee », l'écran ouvre « Confirmez votre identité », puis rejoue. La vérification d'un
 * document signé (ADR-0093) rend un sceau VinaSign valide et horodaté pour chaque acte accordé.
 */

type Etape = 'SIGNATURE' | 'COSIGNATURE' | 'APPROBATION';
type Nature = 'COSIGNATURE' | 'APPROBATION';

interface Role { code: string; libelle: string }
interface Groupe { nature: 'ROLE' | 'EQUIPE'; code: string; libelle: string }
interface EtapeDuCircuit { rang: number; nature: Nature; groupe: Groupe; signaturesRequises: number }
interface Regle {
  version: number; enVigueurLe: string | null; signatureRequise: boolean; cosignataire: Role | null;
  approbateur: Role | null; publication: { par: string; le: string; leLocal: string; motif: string } | null;
  declinaison: string; etapes: EtapeDuCircuit[];
}
interface Acte {
  etape: Etape; issue: 'ACCORDEE' | 'REFUSEE'; identifiant: string; nom: string; qualite: Role;
  profession: string | null; le: string; leLocal: string; motif: string | null; rang: number;
}
interface Dossier {
  usager: string; type: string; document: string; auteur: string; titre: string; regle: Regle; actes: Acte[];
  remplace: boolean;
}

const ROLES: Role[] = [
  { code: 'ADMINISTRATION', libelle: 'Administration de l’établissement' },
  { code: 'INSCRIPTION', libelle: 'Inscription' },
  { code: 'INTERVENANT', libelle: 'Intervenant' },
  { code: 'PILOTAGE', libelle: 'Pilotage clinique' },
];
const TYPES = [
  { code: 'fiche-de-formulaire', libelle: 'Fiche de formulaire clinique' },
  { code: 'version-de-plan', libelle: 'Version de plan d’intervention' },
];
const NOMS: Record<string, string> = {
  'inf.tremblay': 'Julie Tremblay', 'pilote.clinique': 'Marc Pilote', 'chef.lavoie': 'Lise Lavoie',
};
const GENERALE = '*';
const AUJOURDHUI = '2026-11-19';
const MAINTENANT = '2026-11-19T15:00:00Z';
const MAINTENANT_LOCAL = '2026-11-19 10:00';
const USAGER_DU_PLAN = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';
const PLAN = '00000079-0000-4000-8000-000000000001';
/** ADR-0173 : le PTI de démonstration est décliné par son type de plan. */
const TYPE_PTI = CIRCUITS.declinaisons[0].code;

/** Les dossiers de chaque page, pour qu'un scénario puisse simuler une révision du plan (ADR-0173). */
const DOSSIERS_DES_PAGES = new WeakMap<Page, Map<string, Dossier>>();

function role(code: string): Role {
  return ROLES.find((un) => un.code === code) ?? { code, libelle: code };
}

function groupe(nature: 'ROLE' | 'EQUIPE', code: string): Groupe {
  const libelle = nature === 'ROLE' ? role(code).libelle
    : CIRCUITS.equipes.find((equipe) => equipe.code === code)?.libelle ?? code;
  return { nature, code, libelle };
}

/** Une règle et son circuit; la cosignature et l'approbation d'avant la matrice se lisent sur ses étapes. */
function regle(base: Omit<Regle, 'cosignataire' | 'approbateur'>): Regle {
  const parRole = (nature: Nature) => base.etapes.find((etape) => etape.nature === nature && etape.groupe.nature === 'ROLE');
  const enRole = (etape: EtapeDuCircuit | undefined) => etape ? { code: etape.groupe.code, libelle: etape.groupe.libelle } : null;
  return { ...base, cosignataire: enRole(parRole('COSIGNATURE')), approbateur: enRole(parRole('APPROBATION')) };
}

function moi(): { identifiant: string; roles: Role[] } {
  const identite = identiteDuScenario();
  return {
    identifiant: identite?.identifiant ?? 'inf.tremblay',
    roles: (identite?.roles ?? ['ROLE_TS_INTERVENANT']).map((code) => role(code.replace('ROLE_TS_', ''))),
  };
}

async function probleme(route: Route, status: number, detail: string): Promise<void> {
  await route.fulfill({ status, contentType: 'application/problem+json', json: { status, title: 'Refus', detail } });
}

async function reauthentificationExigee(route: Route): Promise<void> {
  await route.fulfill({
    status: 403,
    headers: { 'X-Telesoin-Session': 'reauthentification-exigee', 'Access-Control-Expose-Headers': 'X-Telesoin-Session' },
    json: { code: 'reauthentification-exigee', detail: 'Chaque signature exige de confirmer votre identité.' },
  });
}

const refuse = (dossier: Dossier) => dossier.actes.some((acte) => acte.issue === 'REFUSEE');
const accordees = (dossier: Dossier) => dossier.actes.slice(1).filter((acte) => acte.issue === 'ACCORDEE').length;

/** L'étape ouverte : la première qui n'a pas reçu toutes ses signatures (comme DossierDeSignature). */
function enCours(dossier: Dossier): EtapeDuCircuit | null {
  if (refuse(dossier)) {
    return null;
  }
  let reste = accordees(dossier);
  for (const etape of dossier.regle.etapes) {
    if (reste < etape.signaturesRequises) {
      return etape;
    }
    reste -= etape.signaturesRequises;
  }
  return null;
}

function obtenues(dossier: Dossier, etape: EtapeDuCircuit): number {
  const avant = dossier.regle.etapes.filter((une) => une.rang < etape.rang)
    .reduce((somme, une) => somme + une.signaturesRequises, 0);
  return Math.min(Math.max(accordees(dossier) - avant, 0), etape.signaturesRequises);
}

function etat(dossier: Dossier | undefined, regleDuJour: Regle | null): string {
  if (!dossier) {
    return regleDuJour?.signatureRequise ? 'A_SIGNER' : 'NON_SIGNE';
  }
  if (refuse(dossier)) {
    return 'REFUSE';
  }
  const ouverte = enCours(dossier);
  if (!ouverte) {
    return 'SIGNE';
  }
  return ouverte.nature === 'COSIGNATURE' ? 'EN_ATTENTE_DE_COSIGNATURE' : 'EN_ATTENTE_D_APPROBATION';
}

function circuit(dossier: Dossier | undefined, regleDuJour: Regle | null, remplace: boolean) {
  if (!dossier) {
    return { remplace, etapes: (regleDuJour?.etapes ?? []).map((etape) => ({ ...etape, obtenues: 0,
      etat: remplace ? 'INTERROMPUE' : 'A_VENIR' })) };
  }
  const ouverte = enCours(dossier);
  const interrompu = remplace || refuse(dossier);
  return { remplace, etapes: dossier.regle.etapes.map((etape) => {
    const recues = obtenues(dossier, etape);
    const etatDeLEtape = recues === etape.signaturesRequises ? 'FAITE' : interrompu ? 'INTERROMPUE'
      : ouverte?.rang === etape.rang ? 'OUVERTE' : 'A_VENIR';
    return { ...etape, obtenues: recues, etat: etatDeLEtape };
  }) };
}

function comprend(un: Groupe, qui: { identifiant: string; roles: Role[] }): boolean {
  return un.nature === 'ROLE' ? qui.roles.some((tenu) => tenu.code === un.code)
    : (CIRCUITS.equipes.find((equipe) => equipe.code === un.code)?.membres ?? []).includes(qui.identifiant);
}

/** L'étape que la personne peut décider : l'ouverte, si elle n'est pas l'auteur, n'a pas déjà signé, et en est. */
function ouverteA(dossier: Dossier): Nature | null {
  const etape = enCours(dossier);
  const qui = moi();
  if (!etape || dossier.remplace || qui.identifiant === dossier.auteur
    || dossier.actes.some((acte) => acte.identifiant === qui.identifiant) || !comprend(etape.groupe, qui)) {
    return null;
  }
  return etape.nature;
}

function acte(etape: Etape, issue: 'ACCORDEE' | 'REFUSEE', qualite: Role, motif: string | null,
              identifiant = moi().identifiant, rang = 0): Acte {
  return {
    etape, issue, identifiant, nom: NOMS[identifiant] ?? identifiant, qualite,
    profession: identifiant === 'inf.tremblay' ? 'Infirmière ou infirmier' : null, le: MAINTENANT,
    leLocal: MAINTENANT_LOCAL, motif, rang,
  };
}

/**
 * Simule la révision d'un plan (ADR-0173) : une version plus récente existe, le circuit de celle-ci est interrompu.
 */
export function remplacerLaVersion(page: Page, type: string, document: string): void {
  const dossier = DOSSIERS_DES_PAGES.get(page)?.get(`${type}|${document}`);
  if (!dossier) {
    throw new Error(`Aucun dossier de signature simulé pour ${type}|${document}.`);
  }
  dossier.remplace = true;
}

/** Les dossiers du jeu « circuit de signatures » (donnees/circuit-de-signatures.json). */
function dossiersDuCircuit(): Dossier[] {
  return CIRCUITS.dossiers.map((donnee) => {
    const etapes = donnee.etapes.map((etape) => ({ rang: etape.rang, nature: etape.nature as Nature,
      groupe: groupe(etape.groupe.nature as 'ROLE' | 'EQUIPE', etape.groupe.code), signaturesRequises: etape.signaturesRequises }));
    return {
      usager: USAGER_DU_PLAN, type: 'version-de-plan', document: donnee.document, auteur: 'inf.tremblay',
      titre: donnee.titre, remplace: false,
      regle: regle({ version: 1, enVigueurLe: null, signatureRequise: true, publication: null,
        declinaison: donnee.declinaison, etapes }),
      // Le jeu ne garde que des actes de la première étape : l'auteur au rang 0, puis l'étape 1.
      actes: donnee.actes.map((un, indice) => acte(un.etape as Etape, 'ACCORDEE', role(un.qualite), null,
        un.identifiant, Math.min(indice, 1))),
    };
  });
}

export async function simulerLesSignatures(page: Page): Promise<void> {
  const regles: Record<string, Regle[]> = {
    [`fiche-de-formulaire|${GENERALE}`]: [],
    [`version-de-plan|${GENERALE}`]: [regle({
      version: 1, enVigueurLe: '2026-10-01', signatureRequise: true, declinaison: GENERALE,
      etapes: [{ rang: 1, nature: 'COSIGNATURE', groupe: groupe('ROLE', 'PILOTAGE'), signaturesRequises: 1 }],
      publication: { par: 'admin.capitale', le: '2026-10-01T13:00:00Z', leLocal: '2026-10-01 09:00',
        motif: 'Le PTI est cosigné par le pilotage clinique' },
    })],
  };
  const dossiers = new Map<string, Dossier>();
  DOSSIERS_DES_PAGES.set(page, dossiers);
  const reglePti = regles[`version-de-plan|${GENERALE}`][0];
  dossiers.set(`version-de-plan|${PLAN}-v1`, {
    usager: USAGER_DU_PLAN, type: 'version-de-plan', document: `${PLAN}-v1`, auteur: 'inf.tremblay',
    titre: 'PTI — soins de plaie — version 1', regle: reglePti, remplace: false,
    actes: [acte('SIGNATURE', 'ACCORDEE', role('INTERVENANT'), null, 'inf.tremblay'),
      acte('COSIGNATURE', 'ACCORDEE', role('PILOTAGE'), null, 'pilote.clinique', 1)],
  });
  // Signée par l'infirmière, la fiche d'évaluation attend la cosignature du pilotage clinique.
  dossiers.set('fiche-de-formulaire|00000087-0000-4000-8000-000000000001', {
    usager: USAGER_DU_PLAN, type: 'fiche-de-formulaire', document: '00000087-0000-4000-8000-000000000001',
    auteur: 'inf.tremblay', titre: 'Évaluation de plaie', regle: reglePti, remplace: false,
    actes: [acte('SIGNATURE', 'ACCORDEE', role('INTERVENANT'), null, 'inf.tremblay')],
  });
  for (const dossier of dossiersDuCircuit()) {
    dossiers.set(`${dossier.type}|${dossier.document}`, dossier);
  }
  let preuveFraiche = false;

  const enVigueurDe = (cle: string): Regle | null =>
    regles[cle]?.filter((un) => (un.enVigueurLe ?? '') <= AUJOURDHUI).at(-1) ?? null;
  /** La règle propre à la déclinaison du document si elle est en vigueur, sinon la règle générale (ADR-0173). */
  const enVigueur = (type: string, declinaison = GENERALE): Regle | null =>
    enVigueurDe(`${type}|${declinaison}`) ?? enVigueurDe(`${type}|${GENERALE}`);
  const declinaisonDe = (type: string) => type === 'version-de-plan' ? TYPE_PTI : GENERALE;
  const titre = (type: string, document: string) => {
    const version = document.match(/-v(\d+)$/)?.[1];
    return type === 'version-de-plan' ? `PTI — soins de plaie — version ${version}` : 'Évaluation clinique';
  };
  const vue = (usager: string, type: string, document: string) => {
    const dossier = dossiers.get(`${type}|${document}`);
    const regleDuJour = dossier ? dossier.regle : enVigueur(type, declinaisonDe(type));
    const remplace = dossier?.remplace ?? false;
    const ouverte = dossier ? ouverteA(dossier) : null;
    const actions = !dossier
      ? (moi().identifiant === 'inf.tremblay' ? ['SIGNER'] : [])
      : ouverte === 'COSIGNATURE' ? ['COSIGNER'] : ouverte === 'APPROBATION' ? ['APPROUVER'] : [];
    return {
      type, libelleDuType: TYPES.find((un) => un.code === type)?.libelle ?? type, document,
      titre: dossier?.titre ?? titre(type, document), auteur: 'inf.tremblay', etat: etat(dossier, regleDuJour),
      empreinte: dossier ? 'a3f1c0de'.repeat(8) : null, integre: dossier ? true : null, regle: regleDuJour,
      actes: dossier?.actes ?? [], actions, fuseau: 'America/Toronto', usager,
      circuit: circuit(dossier, regleDuJour, remplace),
    };
  };

  /** ADR-0093 : chaque acte accordé a été scellé par VinaSign; le contenu relu est intact. */
  const verification = (type: string, document: string) => {
    const dossier = dossiers.get(`${type}|${document}`);
    const empreinte = 'a3f1c0de'.repeat(8);
    return {
      empreinteSignee: empreinte, empreinteRecalculee: empreinte, contenuIntegre: true, fuseau: 'America/Toronto',
      sceaux: (dossier?.actes ?? []).filter((un) => un.issue === 'ACCORDEE').map((un) => ({
        etape: un.etape, nom: un.nom, fournisseur: 'vinasign', scelleLe: un.le, scelleLeLocal: un.leLocal,
        horodate: true, valide: true, signataire: 'C=CA,O=Vina IT Solution,CN=Cachet VinaSign',
        horodatage: un.le, horodatageLocal: un.leLocal, niveau: 'CAdES-B-T',
      })),
    };
  };

  await page.route('**/api/session/reauthentification', async (route) => {
    preuveFraiche = true;
    await route.fulfill({ status: 204, body: '' });
  });

  await page.route('**/api/signatures/usagers/**', async (route) => {
    const url = new URL(route.request().url());
    const [, usager, type, document, geste] =
      url.pathname.match(/\/api\/signatures\/usagers\/([^/]+)\/documents\/([^/]+)\/([^/]+)(?:\/([^/]+))?$/) ?? [];
    if (!TYPES.some((un) => un.code === type)) {
      await probleme(route, 404, `Type de document inconnu : « ${type} ».`);
      return;
    }
    if (route.request().method() === 'GET' && geste === 'verification') {
      await route.fulfill({ json: verification(type, document) });
      return;
    }
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: vue(usager, type, document) });
      return;
    }
    if (!preuveFraiche) {
      await reauthentificationExigee(route);
      return;
    }
    preuveFraiche = false;
    const cle = `${type}|${document}`;
    const dossier = dossiers.get(cle);
    if (geste === 'signature') {
      if (dossier) {
        await probleme(route, 409, 'Ce document est déjà signé : il ne se modifie plus et ne se signe pas deux fois.');
        return;
      }
      const applicable = enVigueur(type, declinaisonDe(type)) ?? regle({ version: 0, enVigueurLe: null,
        signatureRequise: false, publication: null, declinaison: GENERALE, etapes: [] });
      dossiers.set(cle, { usager, type, document, auteur: moi().identifiant, titre: titre(type, document),
        regle: { ...applicable, publication: null }, remplace: false,
        actes: [acte('SIGNATURE', 'ACCORDEE', moi().roles[0] ?? role('INTERVENANT'), null)] });
      await route.fulfill({ json: vue(usager, type, document) });
      return;
    }
    const ouverte = dossier ? ouverteA(dossier) : null;
    const corps = (route.request().postDataJSON() ?? {}) as { etape?: Etape; motif?: string };
    if (!dossier || !ouverte) {
      await probleme(route, 409, 'Ce document est dans un autre état : relisez-le.');
      return;
    }
    if (geste === 'refus' && !corps.motif?.trim()) {
      await probleme(route, 400, 'Dites pourquoi vous refusez.');
      return;
    }
    const etape = enCours(dossier)!;
    const qualite = { code: etape.groupe.code, libelle: etape.groupe.libelle };
    dossier.actes.push(acte(ouverte, geste === 'refus' ? 'REFUSEE' : 'ACCORDEE', qualite,
      geste === 'refus' ? corps.motif!.trim() : null, moi().identifiant, etape.rang));
    await route.fulfill({ json: vue(usager, type, document) });
  });

  await page.route('**/api/signatures/a-traiter', async (route) => {
    const file = [...dossiers.values()].filter((dossier) => ouverteA(dossier) !== null).map((dossier) => {
      const etape = enCours(dossier)!;
      return {
        usager: dossier.usager, nomDeLUsager: 'Boucher, Sophie', type: dossier.type,
        libelleDuType: TYPES.find((un) => un.code === dossier.type)?.libelle ?? dossier.type, document: dossier.document,
        titre: dossier.titre, auteur: NOMS[dossier.auteur] ?? dossier.auteur, signeLe: MAINTENANT,
        signeLeLocal: MAINTENANT_LOCAL, etape: etape.nature,
        role: { code: etape.groupe.code, libelle: etape.groupe.libelle }, rang: etape.rang,
      };
    });
    await route.fulfill({ json: file });
  });

  await page.route('**/api/signatures/regles', async (route) => {
    if (route.request().method() === 'POST') {
      await publier(route);
      return;
    }
    await route.fulfill({ json: lesRegles() });
  });

  /** Publie une version : un circuit (ADR-0173), ou la forme d'avant la matrice (cosignataire, approbateur). */
  async function publier(route: Route): Promise<void> {
    const nouvelle = route.request().postDataJSON() as { type: string; declinaison?: string | null;
      enVigueurLe: string; signatureRequise: boolean; roleCosignataire?: string | null; roleApprobateur?: string | null;
      etapes?: { nature: Nature; groupe: 'ROLE' | 'EQUIPE'; code: string; signaturesRequises: number }[];
      motif: string };
    if (!nouvelle.motif?.trim()) {
      await probleme(route, 400, 'Dites pourquoi la règle change.');
      return;
    }
    const etapes: EtapeDuCircuit[] = nouvelle.etapes
      ? nouvelle.etapes.map((etape, indice) => ({ rang: indice + 1, nature: etape.nature,
        groupe: groupe(etape.groupe, etape.code), signaturesRequises: etape.signaturesRequises }))
      : [
        ...(nouvelle.roleCosignataire ? [{ nature: 'COSIGNATURE' as Nature, code: nouvelle.roleCosignataire }] : []),
        ...(nouvelle.roleApprobateur ? [{ nature: 'APPROBATION' as Nature, code: nouvelle.roleApprobateur }] : []),
      ].map((etape, indice) => ({ rang: indice + 1, nature: etape.nature, groupe: groupe('ROLE', etape.code),
        signaturesRequises: 1 }));
    const declinaison = nouvelle.declinaison || GENERALE;
    const versions = (regles[`${nouvelle.type}|${declinaison}`] ??= []);
    versions.push(regle({ version: versions.length + 1, enVigueurLe: nouvelle.enVigueurLe,
      signatureRequise: nouvelle.signatureRequise, declinaison, etapes,
      publication: { par: moi().identifiant, le: MAINTENANT, leLocal: MAINTENANT_LOCAL, motif: nouvelle.motif.trim() } }));
    await route.fulfill({ status: 201, json: lesRegles() });
  }

  function lesRegles() {
    return {
      aujourdHui: AUJOURDHUI,
      types: TYPES.map((type) => ({
        ...type, enVigueur: enVigueurDe(`${type.code}|${GENERALE}`), versions: regles[`${type.code}|${GENERALE}`],
        declinaisons: type.code !== 'version-de-plan' ? [] : CIRCUITS.declinaisons.map((declinaison) => ({
          ...declinaison, enVigueur: enVigueurDe(`${type.code}|${declinaison.code}`),
          versions: regles[`${type.code}|${declinaison.code}`] ?? [],
        })),
      })),
      roles: ROLES,
      equipes: CIRCUITS.equipes.map(({ code, libelle }) => ({ code, libelle })),
    };
  }
}

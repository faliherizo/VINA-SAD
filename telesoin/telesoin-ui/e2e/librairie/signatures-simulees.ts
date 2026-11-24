import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';

/**
 * Doublure de la signature des documents cliniques (lot A4, critère 4.8, ADR-0041) : une règle publiée
 * pour les versions de plan (cosignature par le pilotage clinique), la version 1 du PTI de démonstration
 * déjà signée et cosignée, et un état propre à la page que les gestes allongent.
 *
 * <p>Les règles sont celles du domaine : seul l'auteur signe; une autre personne du rôle exigé cosigne
 * puis approuve; un refus se motive et clôt le circuit; une étape décidée ne se redécide pas (409). Comme
 * le serveur, chaque acte exige une preuve d'identité qu'il consomme : le premier essai répond 403
 * « reauthentification-exigee », l'écran ouvre « Confirmez votre identité », puis rejoue. La vérification d'un
 * document signé (ADR-0093) rend un sceau VinaSign valide et horodaté pour chaque acte accordé.
 */

type Etape = 'SIGNATURE' | 'COSIGNATURE' | 'APPROBATION';

interface Role { code: string; libelle: string }
interface Regle {
  version: number; enVigueurLe: string | null; signatureRequise: boolean; cosignataire: Role | null;
  approbateur: Role | null; publication: { par: string; le: string; leLocal: string; motif: string } | null;
}
interface Acte {
  etape: Etape; issue: 'ACCORDEE' | 'REFUSEE'; identifiant: string; nom: string; qualite: Role;
  profession: string | null; le: string; leLocal: string; motif: string | null;
}
interface Dossier { usager: string; type: string; document: string; auteur: string; titre: string; regle: Regle; actes: Acte[] }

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
const NOMS: Record<string, string> = { 'inf.tremblay': 'Julie Tremblay', 'pilote.clinique': 'Marc Pilote' };
const AUJOURDHUI = '2026-11-19';
const MAINTENANT = '2026-11-19T15:00:00Z';
const MAINTENANT_LOCAL = '2026-11-19 10:00';
const USAGER_DU_PLAN = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';
const PLAN = '00000079-0000-4000-8000-000000000001';

function role(code: string): Role {
  return ROLES.find((un) => un.code === code) ?? { code, libelle: code };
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

function etat(dossier: Dossier | undefined, regle: Regle | null): string {
  if (!dossier) {
    return regle?.signatureRequise ? 'A_SIGNER' : 'NON_SIGNE';
  }
  if (dossier.actes.some((acte) => acte.issue === 'REFUSEE')) {
    return 'REFUSE';
  }
  const donnee = (etape: Etape) => dossier.actes.some((acte) => acte.etape === etape);
  if (dossier.regle.cosignataire && !donnee('COSIGNATURE')) {
    return 'EN_ATTENTE_DE_COSIGNATURE';
  }
  return dossier.regle.approbateur && !donnee('APPROBATION') ? 'EN_ATTENTE_D_APPROBATION' : 'SIGNE';
}

/** L'étape attendue, et le rôle qu'elle exige. */
function attendue(dossier: Dossier): { etape: 'COSIGNATURE' | 'APPROBATION'; role: Role } | null {
  const courant = etat(dossier, dossier.regle);
  if (courant === 'EN_ATTENTE_DE_COSIGNATURE' && dossier.regle.cosignataire) {
    return { etape: 'COSIGNATURE', role: dossier.regle.cosignataire };
  }
  if (courant === 'EN_ATTENTE_D_APPROBATION' && dossier.regle.approbateur) {
    return { etape: 'APPROBATION', role: dossier.regle.approbateur };
  }
  return null;
}

function ouverteA(dossier: Dossier): 'COSIGNATURE' | 'APPROBATION' | null {
  const suite = attendue(dossier);
  const qui = moi();
  if (!suite || qui.identifiant === dossier.auteur || !qui.roles.some((un) => un.code === suite.role.code)) {
    return null;
  }
  return suite.etape;
}

function acte(etape: Etape, issue: 'ACCORDEE' | 'REFUSEE', qualite: Role, motif: string | null,
              identifiant = moi().identifiant): Acte {
  return {
    etape, issue, identifiant, nom: NOMS[identifiant] ?? identifiant, qualite,
    profession: identifiant === 'inf.tremblay' ? 'Infirmière ou infirmier' : null, le: MAINTENANT,
    leLocal: MAINTENANT_LOCAL, motif,
  };
}

export async function simulerLesSignatures(page: Page): Promise<void> {
  const regles: Record<string, Regle[]> = {
    'fiche-de-formulaire': [],
    'version-de-plan': [{
      version: 1, enVigueurLe: '2026-10-01', signatureRequise: true, cosignataire: role('PILOTAGE'), approbateur: null,
      publication: { par: 'admin.capitale', le: '2026-10-01T13:00:00Z', leLocal: '2026-10-01 09:00',
        motif: 'Le PTI est cosigné par le pilotage clinique' },
    }],
  };
  const dossiers = new Map<string, Dossier>();
  dossiers.set(`version-de-plan|${PLAN}-v1`, {
    usager: USAGER_DU_PLAN, type: 'version-de-plan', document: `${PLAN}-v1`, auteur: 'inf.tremblay',
    titre: 'PTI — soins de plaie — version 1', regle: regles['version-de-plan'][0],
    actes: [acte('SIGNATURE', 'ACCORDEE', role('INTERVENANT'), null, 'inf.tremblay'),
      acte('COSIGNATURE', 'ACCORDEE', role('PILOTAGE'), null, 'pilote.clinique')],
  });
  // Signée par l'infirmière, la fiche d'évaluation attend la cosignature du pilotage clinique.
  dossiers.set('fiche-de-formulaire|00000087-0000-4000-8000-000000000001', {
    usager: USAGER_DU_PLAN, type: 'fiche-de-formulaire', document: '00000087-0000-4000-8000-000000000001',
    auteur: 'inf.tremblay', titre: 'Évaluation de plaie', regle: regles['version-de-plan'][0],
    actes: [acte('SIGNATURE', 'ACCORDEE', role('INTERVENANT'), null, 'inf.tremblay')],
  });
  let preuveFraiche = false;

  const enVigueur = (type: string): Regle | null => regles[type]?.filter((un) => (un.enVigueurLe ?? '') <= AUJOURDHUI).at(-1) ?? null;
  const titre = (type: string, document: string) => {
    const version = document.match(/-v(\d+)$/)?.[1];
    return type === 'version-de-plan' ? `PTI — soins de plaie — version ${version}` : 'Évaluation clinique';
  };
  const vue = (usager: string, type: string, document: string) => {
    const dossier = dossiers.get(`${type}|${document}`);
    const regle = dossier ? dossier.regle : enVigueur(type);
    const ouverte = dossier ? ouverteA(dossier) : null;
    const actions = !dossier
      ? (moi().identifiant === 'inf.tremblay' ? ['SIGNER'] : [])
      : ouverte === 'COSIGNATURE' ? ['COSIGNER'] : ouverte === 'APPROBATION' ? ['APPROUVER'] : [];
    return {
      type, libelleDuType: TYPES.find((un) => un.code === type)?.libelle ?? type, document,
      titre: dossier?.titre ?? titre(type, document), auteur: 'inf.tremblay', etat: etat(dossier, regle),
      empreinte: dossier ? 'a3f1c0de'.repeat(8) : null, integre: dossier ? true : null, regle,
      actes: dossier?.actes ?? [], actions, fuseau: 'America/Toronto', usager,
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
      const regle = enVigueur(type) ?? { version: 0, enVigueurLe: null, signatureRequise: false, cosignataire: null,
        approbateur: null, publication: null };
      dossiers.set(cle, { usager, type, document, auteur: moi().identifiant, titre: titre(type, document),
        regle: { ...regle, publication: null }, actes: [acte('SIGNATURE', 'ACCORDEE', moi().roles[0] ?? role('INTERVENANT'), null)] });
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
    const exige = attendue(dossier)!.role;
    dossier.actes.push(acte(ouverte, geste === 'refus' ? 'REFUSEE' : 'ACCORDEE', exige,
      geste === 'refus' ? corps.motif!.trim() : null));
    await route.fulfill({ json: vue(usager, type, document) });
  });

  await page.route('**/api/signatures/a-traiter', async (route) => {
    const file = [...dossiers.values()].filter((dossier) => ouverteA(dossier) !== null).map((dossier) => ({
      usager: dossier.usager, nomDeLUsager: 'Boucher, Sophie', type: dossier.type,
      libelleDuType: TYPES.find((un) => un.code === dossier.type)?.libelle ?? dossier.type, document: dossier.document,
      titre: dossier.titre, auteur: NOMS[dossier.auteur] ?? dossier.auteur, signeLe: MAINTENANT,
      signeLeLocal: MAINTENANT_LOCAL, etape: attendue(dossier)!.etape, role: attendue(dossier)!.role,
    }));
    await route.fulfill({ json: file });
  });

  await page.route('**/api/signatures/regles', async (route) => {
    if (route.request().method() === 'POST') {
      const nouvelle = route.request().postDataJSON() as { type: string; enVigueurLe: string; signatureRequise: boolean;
        roleCosignataire: string | null; roleApprobateur: string | null; motif: string };
      if (!nouvelle.motif?.trim()) {
        await probleme(route, 400, 'Dites pourquoi la règle change.');
        return;
      }
      const versions = regles[nouvelle.type];
      versions.push({ version: versions.length + 1, enVigueurLe: nouvelle.enVigueurLe,
        signatureRequise: nouvelle.signatureRequise,
        cosignataire: nouvelle.roleCosignataire ? role(nouvelle.roleCosignataire) : null,
        approbateur: nouvelle.roleApprobateur ? role(nouvelle.roleApprobateur) : null,
        publication: { par: moi().identifiant, le: MAINTENANT, leLocal: MAINTENANT_LOCAL, motif: nouvelle.motif.trim() } });
      await route.fulfill({ status: 201, json: lesRegles() });
      return;
    }
    await route.fulfill({ json: lesRegles() });
  });

  function lesRegles() {
    return {
      aujourdHui: AUJOURDHUI,
      types: TYPES.map((type) => ({ ...type, enVigueur: enVigueur(type.code), versions: regles[type.code] })),
      roles: ROLES,
    };
  }
}

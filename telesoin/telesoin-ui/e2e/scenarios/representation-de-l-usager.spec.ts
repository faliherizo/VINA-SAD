import { Locator, Page, Request, expect, test } from '@playwright/test';

import DONNEES from '../donnees/representation-de-l-usager.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critères 18.6 et 16.18, US-646 (ADR-0263) — la représentation de l'usager inapte ou mineur, et l'inaptitude
 * consignée à sa fiche. Cas : `representation-de-l-usager.cas.md`.
 */

const CIBLE_DU_PERSONNEL = 24;
const REPRESENTATION = `**/api/registre-usagers/${DONNEES.usager}/representation`;
const [TUTEUR, AUTORITE_PARENTALE] = DONNEES.qualites;

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, CIBLE_DU_PERSONNEL);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

const bouton = (lieu: Page | Locator, nom: string) => lieu.getByRole('button', { name: nom, exact: true });

type Vue = Record<string, unknown>;

/** La vue que sert la doublure, modifiable d'un geste à l'autre comme le ferait le serveur. */
function vue(personne: { age: number; seuil: number }, suite: Partial<Vue> = {}): Vue {
  return {
    age: personne.age, seuil: personne.seuil, sousLeSeuil: personne.age < personne.seuil,
    inaptitude: null, inaptitudesLevees: [], representants: [],
    echeanceProposee: DONNEES.echeanceProposee, regles: DONNEES.regles, ...suite,
  };
}

/** Les requêtes d'écriture reçues par la doublure, par adresse relative à la représentation. */
type Recues = Map<string, Request[]>;

/**
 * La fiche de l'usager, sa carte « Représentation et inaptitude » servie par `etat.vue`. Chaque écriture est notée;
 * `etat.apres` donne la vue relue après elle, `etat.refus` un refus du serveur à rendre une fois.
 */
async function ouvrirLaFiche(page: Page, etat: { vue: Vue; apres?: (suite: string) => Vue; refus?: string }):
  Promise<{ carte: Locator; recues: Recues }> {
  const recues: Recues = new Map();
  await seConnecter(page, 'intervenant');
  await simulerLApi(page);
  await page.route('**/api/referentiels/qualite-du-representant', (route) =>
    route.fulfill({ json: DONNEES.qualites }));
  await page.route('**/api/registre-usagers/proches-connus?*', (route) =>
    route.fulfill({ json: [DONNEES.procheConnu] }));
  await page.route(`${REPRESENTATION}**`, async (route) => {
    const suite = new URL(route.request().url()).pathname.split('/representation')[1] ?? '';
    if (route.request().method() === 'GET') {
      await route.fulfill({ json: etat.vue });
      return;
    }
    recues.set(suite, [...(recues.get(suite) ?? []), route.request()]);
    if (etat.refus) {
      const detail = etat.refus;
      etat.refus = undefined;
      await route.fulfill({ status: 422, contentType: 'application/problem+json',
        json: { title: 'Règle métier', status: 422, detail } });
      return;
    }
    etat.vue = etat.apres?.(suite) ?? etat.vue;
    await route.fulfill(reponse(suite));
  });
  await page.goto(`/usagers/${DONNEES.usager}/fiche`);
  const carte = page.getByRole('region', { name: DONNEES.textes.region });
  await expect(carte.getByRole('heading', { name: 'Représentants' })).toBeVisible();
  return { carte, recues };
}

function reponse(suite: string): { status: number; json?: unknown; body?: string } {
  if (suite === '/inaptitude') {
    return { status: 201, json: { inaptitude: DONNEES.inaptitude.identifiant } };
  }
  if (suite === '/representants') {
    return { status: 201, json: { representation: DONNEES.tuteur.identifiant, consentement: 'c-646' } };
  }
  if (suite === '/representants/invitations') {
    const { invitation } = DONNEES;
    return { status: 201, json: { representation: invitation.representation, invitation: {
      invitation: { identifiant: '64600000-0000-4000-8000-0000000000d1', nature: 'PROCHE', etat: 'ACTIVE',
        emiseA: '2026-12-14T15:00:00Z', echeance: invitation.echeance, emisePar: 'inf.tremblay', revoqueeA: null,
        nomDuProche: invitation.nom },
      codeDeRemise: invitation.codeDeRemise, lienDActivation: invitation.lienDActivation,
      remise: { lien: 'EN_PERSONNE', code: 'EN_PERSONNE' } } } };
  }
  return { status: 204, body: '' };
}

const corps = (recues: Recues, suite: string) => (recues.get(suite) ?? []).map((requete) => requete.postDataJSON());

test.describe('Représentation, inaptitude et mineur (US-646)', () => {
  test('RE-1 à RE-3 — une inaptitude se consigne, puis se lève', async ({ page }) => {
    test.slow();
    const consignee = vue(DONNEES.majeur, { inaptitude: DONNEES.inaptitude });
    const levee = vue(DONNEES.majeur, { inaptitudesLevees: [{ ...DONNEES.inaptitude, leveePar: 'inf.tremblay',
      leveeLe: '2026-12-14T16:00:00Z' }] });
    const { carte, recues } = await ouvrirLaFiche(page, { vue: vue(DONNEES.majeur),
      apres: (suite) => (suite === '/inaptitude' ? consignee : levee) });
    await expect(carte).toContainText('82 ans');
    await expect(carte).toContainText('14 ans');
    await expect(carte).toContainText(DONNEES.textes.regles);
    await expect(carte).toContainText(DONNEES.textes.aucuneInaptitude);
    await expect(carte).toContainText(DONNEES.textes.aucunRepresentant);
    await expect(bouton(carte, 'Désigner un proche déjà inscrit')).toBeVisible();
    await expect(bouton(carte, 'Inviter un nouveau représentant')).toBeVisible();
    await verifierLEtat(page, 'Représentation — ni inaptitude ni représentant');

    await bouton(carte, 'Consigner une inaptitude').click();
    const formulaire = carte.getByRole('form', { name: "Consigner l'inaptitude de l'usager" });
    await bouton(formulaire, "Consigner l'inaptitude").click();
    await expect(carte.getByRole('alert')).toHaveText(DONNEES.textes.inaptitudeIncomplete);
    expect(recues.get('/inaptitude')).toBeUndefined();
    await verifierLEtat(page, 'Représentation — inaptitude incomplète');

    await formulaire.getByLabel('Constatée le').fill(DONNEES.inaptitude.constateeLe);
    await formulaire.getByLabel('Précision du constat').fill(`  ${DONNEES.inaptitude.precision}  `);
    await bouton(formulaire, "Consigner l'inaptitude").click();
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.inaptitudeConsignee);
    expect(corps(recues, '/inaptitude')).toEqual([{ constateeLe: DONNEES.inaptitude.constateeLe,
      precision: DONNEES.inaptitude.precision }]);
    await expect(carte).toContainText(DONNEES.inaptitude.precision);
    await verifierLEtat(page, 'Représentation — inaptitude en vigueur');

    await bouton(carte, "Lever l'inaptitude").click();
    await expect(carte.getByRole('group').filter({ hasText: DONNEES.textes.questionLever })).toBeVisible();
    await verifierLEtat(page, 'Représentation — levée à confirmer');
    await bouton(carte, 'Oui, lever').click();
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.inaptitudeLevee);
    expect(recues.get('/inaptitude/levee')).toHaveLength(1);
    await expect(carte.getByRole('heading', { name: 'Inaptitudes levées' })).toBeVisible();
    await verifierLEtat(page, 'Représentation — inaptitude levée');
  });

  test('RE-4 — un proche déjà inscrit est désigné tuteur, avec sa pièce', async ({ page }) => {
    test.slow();
    const inapte = vue(DONNEES.majeur, { inaptitude: DONNEES.inaptitude });
    const { carte, recues } = await ouvrirLaFiche(page, { vue: inapte,
      apres: () => vue(DONNEES.majeur, { inaptitude: DONNEES.inaptitude, representants: [
        { ...DONNEES.tuteur, etat: 'EN_VIGUEUR', echeanceDeRevue: DONNEES.echeanceProposee }] }) });
    await bouton(carte, 'Désigner un proche déjà inscrit').click();
    const formulaire = carte.getByRole('form', { name: 'Désigner un représentant déjà inscrit' });
    await formulaire.getByRole('combobox', { name: 'Représentant' }).fill(DONNEES.saisieDuProche);
    const option = page.locator('#representation-representant-suggestions').getByRole('option');
    await expect(option).toHaveCount(1);
    await verifierLEtat(page, 'Représentation — proches proposés');
    await option.first().click();
    await formulaire.getByLabel('Qualité').selectOption({ label: TUTEUR.libelle });
    await formulaire.getByLabel('Nature de la pièce').fill(DONNEES.tuteur.piece.nature);
    await formulaire.getByLabel('Référence de la pièce').fill(DONNEES.tuteur.piece.reference);
    await verifierLEtat(page, 'Représentation — désignation remplie');
    await bouton(formulaire, 'Désigner ce représentant').click();

    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.designe);
    expect(corps(recues, '/representants')).toEqual([{ compte: DONNEES.procheConnu.identifiant, titre: {
      qualite: TUTEUR.id, natureDeLaPiece: DONNEES.tuteur.piece.nature,
      referenceDeLaPiece: DONNEES.tuteur.piece.reference, echeanceDeRevue: null } }]);
    await expect(carte).toContainText('En vigueur');
    await expect(carte).toContainText(`Compte ${DONNEES.tuteur.compte}`);
    await verifierLEtat(page, 'Représentation — tuteur désigné');
  });

  test('RE-5 — sous le seuil, le parent est invité; la pièce exigée est dite par le serveur', async ({ page }) => {
    test.slow();
    const { invitation } = DONNEES;
    const etat = { vue: vue(DONNEES.mineur), refus: DONNEES.refusDeLaPiece,
      apres: () => vue(DONNEES.mineur, { representants: [{ ...DONNEES.tuteur,
        identifiant: invitation.representation, nom: invitation.nom, qualite: AUTORITE_PARENTALE.id, compte: null,
        piece: invitation.piece, etat: 'EN_ATTENTE_DE_L_ACTIVATION' }] }) };
    const { carte, recues } = await ouvrirLaFiche(page, etat);
    await expect(carte).toContainText('12 ans');
    await expect(carte).toContainText(DONNEES.textes.sousLeSeuil);
    await verifierLEtat(page, 'Représentation — mineur sous le seuil');

    await bouton(carte, 'Inviter un nouveau représentant').click();
    const formulaire = carte.getByRole('form', { name: 'Inviter un nouveau représentant' });
    await formulaire.getByLabel('Nom du représentant').fill(invitation.nom);
    await formulaire.getByLabel('Qualité').selectOption({ label: AUTORITE_PARENTALE.libelle });
    await bouton(formulaire, "Émettre l'invitation").click();
    // L'intercepteur présente le refus traduit dans la région « Messages »; le formulaire reste ouvert, rempli.
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText(DONNEES.refusDeLaPiece);
    await expect(formulaire.getByLabel('Nom du représentant')).toHaveValue(invitation.nom);
    await verifierLEtat(page, 'Représentation — pièce exigée');

    await formulaire.getByLabel('Nature de la pièce').fill(invitation.piece.nature);
    await formulaire.getByLabel('Référence de la pièce').fill(invitation.piece.reference);
    await bouton(formulaire, "Émettre l'invitation").click();
    await expect(carte.locator('[data-code]')).toHaveText(DONNEES.textes.code);
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.invitationEmise);
    const envoyees = corps(recues, '/representants/invitations');
    expect(envoyees).toHaveLength(2);
    expect(envoyees[1]).toEqual({ nom: invitation.nom, titre: { qualite: AUTORITE_PARENTALE.id,
      natureDeLaPiece: invitation.piece.nature, referenceDeLaPiece: invitation.piece.reference,
      echeanceDeRevue: null }, canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE', langue: 'fr-CA' });
    await expect(carte).toContainText("En attente de l'activation");
    await verifierLEtat(page, 'Représentation — invitation du parent émise');
  });

  test('RE-6 — le tuteur se revoit, puis sa représentation prend fin', async ({ page }) => {
    test.slow();
    const { tuteur } = DONNEES;
    const revu = { ...tuteur, etat: 'EN_VIGUEUR', echeanceDeRevue: '2028-01-05',
      gestes: { ...tuteur.gestes, revuePar: 'inf.tremblay', revueLe: '2026-12-14T15:00:00Z' } };
    const fini = { ...revu, etat: 'TERMINEE', motifDeFin: 'RETRAIT_PAR_L_EQUIPE',
      gestes: { ...revu.gestes, finPar: 'inf.tremblay', finLe: '2026-12-14T16:00:00Z' } };
    const { carte, recues } = await ouvrirLaFiche(page, {
      vue: vue(DONNEES.majeur, { inaptitude: DONNEES.inaptitude, representants: [tuteur] }),
      apres: (suite) => vue(DONNEES.majeur, { inaptitude: DONNEES.inaptitude,
        representants: [suite.endsWith('/fin') ? fini : revu] }) });
    await expect(carte).toContainText('À revoir bientôt');
    await expect(carte).toContainText(`Pièce : ${tuteur.piece.nature}, ${tuteur.piece.reference}`);
    await verifierLEtat(page, 'Représentation — tuteur à revoir');

    await bouton(carte, `Revoir ${tuteur.nom}`).click();
    const formulaire = carte.getByRole('form', { name: `Revoir la représentation de ${tuteur.nom}` });
    await expect(formulaire.getByLabel('Nature de la pièce')).toHaveValue(tuteur.piece.nature);
    await formulaire.getByLabel('Revue au plus tard le').fill('2028-01-05');
    await verifierLEtat(page, 'Représentation — revue remplie');
    await bouton(formulaire, 'Enregistrer la revue').click();
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.revueEnregistree);
    expect(corps(recues, `/representants/${tuteur.identifiant}/revue`)).toEqual([{ qualite: tuteur.qualite,
      natureDeLaPiece: tuteur.piece.nature, referenceDeLaPiece: tuteur.piece.reference,
      echeanceDeRevue: '2028-01-05' }]);
    await expect(carte).toContainText('En vigueur');

    await bouton(carte, `Mettre fin à la représentation de ${tuteur.nom}`).click();
    await expect(carte.getByRole('group').filter({ hasText: DONNEES.textes.questionFin })).toBeVisible();
    await verifierLEtat(page, 'Représentation — fin à confirmer');
    await bouton(carte, 'Oui, mettre fin').click();
    await expect(carte.getByRole('status').first()).toHaveText(DONNEES.textes.finPrononcee);
    expect(recues.get(`/representants/${tuteur.identifiant}/fin`)).toHaveLength(1);
    await expect(carte).toContainText('Terminée');
    await expect(bouton(carte, `Revoir ${tuteur.nom}`)).toHaveCount(0);
    await verifierLEtat(page, 'Représentation — représentation terminée');
  });
});

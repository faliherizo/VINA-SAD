import { execFileSync } from 'node:child_process';
import { createHash, createHmac, randomBytes } from 'node:crypto';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/connexion-federee-ovh.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Connexion fédérée à multifacteur sur le vrai déploiement OVH (US-631, ADR-0235; `connexion-federee-ovh.cas.md`) :
 * Télésoin → Keycloak de VinaSign (royaumes Télésoin, thème VINA) → second facteur TOTP ou WebAuthn → Télésoin.
 *
 * <p>Aucun secret dans le dépôt : le mot de passe des comptes de démonstration et la graine TOTP viennent de
 * l'environnement; sans eux, la suite est ignorée. Les codes TOTP sont calculés ici (RFC 6238).
 */
const MOT_DE_PASSE = process.env['OVH_KEYCLOAK_MOT_DE_PASSE'] ?? '';
const GRAINE = process.env['OVH_KEYCLOAK_GRAINE_TOTP'] ?? '';
const HOTE = process.env['OVH_KEYCLOAK_HOTE'] ?? '';
/** Répétition contre un Keycloak local (même version, mêmes royaumes) : commande qui remplace la réinitialisation. */
const REINITIALISATION_LOCALE = process.env['OVH_KEYCLOAK_REINITIALISATION_LOCALE'] ?? '';
const FOURNISSEUR = (process.env['OVH_KEYCLOAK_FOURNISSEUR'] ?? DONNEES.fournisseur).replace(/\/+$/, '');
const RETOUR = process.env['OVH_KEYCLOAK_RETOUR'] ?? DONNEES.retour;
const VIDEO = { width: 1280, height: 800 };

// ---------------------------------------------------------------------------------------------------------------
// TOTP (RFC 6238 : HMAC-SHA1, 6 chiffres, pas de 30 s), à partir de la clé base32 que lit l'application du téléphone.
// ---------------------------------------------------------------------------------------------------------------

function octetsBase32(texte: string): Buffer {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  let bits = '';
  for (const lettre of texte.replace(/[\s=]/g, '').toUpperCase()) {
    const rang = alphabet.indexOf(lettre);
    if (rang < 0) throw new Error('Clé TOTP : caractère hors de l’alphabet base32.');
    bits += rang.toString(2).padStart(5, '0');
  }
  const octets: number[] = [];
  for (let debut = 0; debut + 8 <= bits.length; debut += 8) octets.push(parseInt(bits.slice(debut, debut + 8), 2));
  return Buffer.from(octets);
}

export function codeTotp(cle: string, pas: number): string {
  const compteur = Buffer.alloc(8);
  compteur.writeBigUInt64BE(BigInt(pas));
  const empreinte = createHmac('sha1', octetsBase32(cle)).update(compteur).digest();
  const decalage = empreinte[empreinte.length - 1] & 0xf;
  const nombre = ((empreinte[decalage] & 0x7f) << 24) | (empreinte[decalage + 1] << 16)
    | (empreinte[decalage + 2] << 8) | empreinte[decalage + 3];
  return String(nombre % 1_000_000).padStart(6, '0');
}

/** Un code ne sert qu'une fois par compte (« otpPolicyCodeReusable » à faux) : on attend au besoin le pas suivant. */
const pasEmployes = new Map<string, number>();

async function codeFrais(page: Page, compte: string, cle: string): Promise<string> {
  let pas = Math.floor(Date.now() / 30_000);
  if (pasEmployes.get(compte) === pas || Date.now() % 30_000 > 27_000) {
    await page.waitForTimeout(30_000 - (Date.now() % 30_000) + 500);
    pas = Math.floor(Date.now() / 30_000);
  }
  pasEmployes.set(compte, pas);
  return codeTotp(cle, pas);
}

// ---------------------------------------------------------------------------------------------------------------
// Contrôles d'un état d'écran, à chaque largeur (SGQRI 008 3.0 / WCAG 2.2 AA, aucune superposition, cibles 44 px).
// ---------------------------------------------------------------------------------------------------------------

async function controler(page: Page, ecran: string): Promise<void> {
  for (const largeur of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: 900 });
    const nom = `${ecran} (${largeur} px)`;
    await verifierAucunDebordement(page, nom);
    await verifierAucunRecouvrementGeneral(page, nom);
    await verifierLesCibles(page, nom, 44);
    await verifierLAccessibilite(page, nom);
  }
  await page.setViewportSize(VIDEO);
}

// ---------------------------------------------------------------------------------------------------------------
// Gestes
// ---------------------------------------------------------------------------------------------------------------

const libelleDe = (code: string): string => DONNEES.etablissements.find((e) => e.code === code)!.libelle;

async function versLeFournisseur(page: Page, etablissement: string): Promise<void> {
  await page.goto('/connexion');
  await page.getByRole('button', { name: `Se connecter avec ${libelleDe(etablissement)}` }).click();
  // Navigation de page entière : la barre d'adresse montre le fournisseur.
  await page.waitForURL((adresse) => adresse.origin === FOURNISSEUR);
}

/**
 * Départ direct chez le fournisseur, pour les écrans propres à Keycloak qui ne reviennent pas à Télésoin (erreur,
 * étape dépassée, anglais) : même client, PKCE S256, état et nonce que Télésoin.
 */
async function autorisationDirecte(page: Page, royaume: string, supplement: Record<string, string> = {}): Promise<void> {
  const verificateur = randomBytes(48).toString('base64url');
  const parametres = new URLSearchParams({
    response_type: 'code', client_id: 'telesoin', scope: 'openid', redirect_uri: RETOUR,
    state: randomBytes(24).toString('base64url'), nonce: randomBytes(24).toString('base64url'),
    code_challenge: createHash('sha256').update(verificateur).digest('base64url'), code_challenge_method: 'S256',
    ...supplement,
  });
  await page.goto(`${FOURNISSEUR}/realms/${royaume}/protocol/openid-connect/auth?${parametres}`);
}

/** Départ d'une connexion qui revient : par Télésoin (le vrai chemin), ou directement en répétition locale. */
async function depart(page: Page, etablissement: string, royaume: string): Promise<void> {
  if (REINITIALISATION_LOCALE) {
    await autorisationDirecte(page, royaume);
    return;
  }
  await versLeFournisseur(page, etablissement);
}

/** Le fournisseur a rendu la main : on n'est plus chez lui. */
async function revenuDuFournisseur(page: Page): Promise<void> {
  await page.waitForURL((adresse) => adresse.origin !== FOURNISSEUR, { waitUntil: 'commit', timeout: 30_000 });
}

async function saisirLeMotDePasse(page: Page, utilisateur: string, motDePasse: string): Promise<void> {
  await page.locator('#username').fill(utilisateur);
  await page.locator('#password').fill(motDePasse);
  await page.locator('#kc-login').click();
}

async function saisirLeCode(page: Page, code: string): Promise<void> {
  await page.locator('#otp').fill(code);
  await page.locator('#kc-login').click();
}

async function connecteDansTelesoin(page: Page, identifiant: string, nom: string, etablissement: string): Promise<void> {
  await expect(page).toHaveURL(/\/(accueil|tableau-bord)/, { timeout: 30_000 });
  const vue = await (await page.request.get('/api/session')).json();
  expect(vue.identifiant).toBe(identifiant);
  expect(vue.nomAffichage, 'le nom vient du compte Télésoin, non du jeton').toBe(nom);
  expect(vue.etablissementFederation).toBe(etablissement);
  await verifierLAccessibilite(page, `accueil de ${identifiant} après la connexion fédérée`);
}

/** Retour à Télésoin, connecté; en répétition locale (aucun Télésoin), le seul retour du fournisseur. */
async function connecteApresLeFournisseur(page: Page, compte: { utilisateur: string; nomAffiche: string;
  etablissement: string }): Promise<void> {
  if (REINITIALISATION_LOCALE) {
    await revenuDuFournisseur(page);
    return;
  }
  await connecteDansTelesoin(page, compte.utilisateur, compte.nomAffiche, compte.etablissement);
  await seDeconnecterDeTelesoin(page);
}

async function seDeconnecterDeTelesoin(page: Page): Promise<void> {
  // Depuis la refonte de l'en-tête (ADR-0200), la fermeture de session est à l'écran « Mon compte », comme dans
  // les scénarios locaux (connexion-et-mon-compte, connexion-federee-keycloak).
  await page.goto('/mon-compte');
  await page.getByRole('button', { name: 'Se déconnecter' }).first().click();
  await expect(page).toHaveURL(/\/connexion/);
  expect((await page.request.get('/api/session')).status()).toBe(401);
}

/** Remet des comptes à leur état initial (aucun facteur inscrit), par le script d'importation, sur l'hôte. */
function reinitialiser(royaume: string, ...identifiants: string[]): void {
  if (REINITIALISATION_LOCALE) {
    execFileSync('bash', [REINITIALISATION_LOCALE, royaume, ...identifiants], { stdio: 'pipe', timeout: 120_000 });
    return;
  }
  const script = join(process.cwd(), '..', 'deploiement', 'ovh', 'keycloak', 'deposer-les-royaumes.sh');
  execFileSync('bash', [script, HOTE, 'reinitialiser', royaume, ...identifiants], { stdio: 'pipe', timeout: 120_000 });
}

/** Clé de l'application inscrite au cas KC-02, réutilisée au cas KC-03 (inscription, puis saisie). */
let cleInscrite = '';

test.describe('Connexion fédérée à multifacteur — Keycloak de VinaSign sur OVH (US-631)', () => {
  test.skip(!MOT_DE_PASSE || !GRAINE, 'OVH_KEYCLOAK_MOT_DE_PASSE et OVH_KEYCLOAK_GRAINE_TOTP requis (cas .md).');
  test.describe.configure({ timeout: 900_000 });

  test('KC-01 — l’écran de connexion de Télésoin offre le fournisseur de chaque établissement', async ({ page }) => {
    await page.goto('/connexion');
    for (const etablissement of DONNEES.etablissements) {
      await expect(page.getByRole('button', { name: `Se connecter avec ${etablissement.libelle}` })).toBeVisible();
    }
    await controler(page, 'Télésoin — connexion institutionnelle');
  });

  test('KC-02 — première connexion : erreurs, inscription du code TOTP (QR, puis clé), retour dans Télésoin', async ({
    page,
  }) => {
    test.skip(!HOTE && !REINITIALISATION_LOCALE, 'OVH_KEYCLOAK_HOTE requis pour réinitialiser le compte avant l’inscription.');
    const { inscription, textes } = DONNEES;
    reinitialiser(inscription.royaume, inscription.utilisateur);

    await depart(page, inscription.etablissement, inscription.royaume);
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
    await expect(page.locator('#kc-header-wrapper')).toContainText('VINA TÉLÉSOIN');
    await controler(page, 'Keycloak — connexion');

    await saisirLeMotDePasse(page, inscription.utilisateur, DONNEES.motDePasseFaux);
    await expect(page.locator('main')).toContainText(textes.erreurIdentifiants);
    await controler(page, 'Keycloak — connexion, mot de passe incorrect');

    await page.waitForTimeout(1500); // au-delà du contrôle des connexions trop rapprochées (force brute)
    await saisirLeMotDePasse(page, inscription.utilisateur, MOT_DE_PASSE);
    await expect(page.locator('#kc-page-title')).toContainText(textes.titreInscription);
    await expect(page.locator('#kc-totp-secret-qr-code')).toBeVisible();
    await controler(page, 'Keycloak — inscription du code TOTP (code QR)');

    await page.getByRole('link', { name: textes.afficherLaCle }).click();
    const cle = (await page.locator('#kc-totp-secret-key').innerText()).replace(/\s+/g, '');
    expect(cle).toMatch(/^[A-Z2-7]{16,}$/);
    await controler(page, 'Keycloak — inscription du code TOTP (clé à saisir)');

    await page.locator('#totp').fill(DONNEES.codeFaux);
    await page.locator('#saveTOTPBtn').click();
    await expect(page.locator('main')).toContainText(textes.erreurCode);
    await controler(page, 'Keycloak — inscription du code TOTP, code incorrect');

    // Après une erreur, la page reprend en mode code QR : la clé reste la même.
    await page.locator('#totp').fill(await codeFrais(page, `${inscription.royaume}/${inscription.utilisateur}`, cle));
    await page.locator('#userLabel').fill(inscription.appareil);
    await page.locator('#saveTOTPBtn').click();
    cleInscrite = cle;
    await connecteApresLeFournisseur(page, inscription);
  });

  test('KC-03 — saisie du code : celui de l’application inscrite, puis la graine préinscrite (erreur, réussite)', async ({
    page,
  }) => {
    const { inscription, preinscrit, textes } = DONNEES;
    if (cleInscrite) {
      await depart(page, inscription.etablissement, inscription.royaume);
      await saisirLeMotDePasse(page, inscription.utilisateur, MOT_DE_PASSE);
      await expect(page.locator('#otp')).toBeVisible();
      await saisirLeCode(page, await codeFrais(page, `${inscription.royaume}/${inscription.utilisateur}`, cleInscrite));
      await connecteApresLeFournisseur(page, inscription);
      // La déconnexion de Télésoin ne ferme pas la session du fournisseur (pas de déconnexion initiée par Télésoin) :
      // sans cela, le compte suivant du même royaume serait connecté d'office sous l'identité précédente.
      await page.context().clearCookies();
    }

    await depart(page, preinscrit.etablissement, preinscrit.royaume);
    await saisirLeMotDePasse(page, preinscrit.utilisateur, MOT_DE_PASSE);
    await expect(page.locator('#otp')).toBeVisible();
    await controler(page, 'Keycloak — saisie du code à 6 chiffres');

    await saisirLeCode(page, DONNEES.codeFaux);
    await expect(page.locator('main')).toContainText(textes.erreurCode);
    await controler(page, 'Keycloak — saisie du code, code incorrect');

    await page.waitForTimeout(1500);
    await saisirLeCode(page, await codeFrais(page, `${preinscrit.royaume}/${preinscrit.utilisateur}`, GRAINE));
    if (REINITIALISATION_LOCALE) {
      await revenuDuFournisseur(page);
      return;
    }
    await connecteDansTelesoin(page, preinscrit.utilisateur, preinscrit.nomAffiche, preinscrit.etablissement);
    const vue = await (await page.request.get('/api/session')).json();
    expect(vue.roles, 'les rôles sont ceux du compte Télésoin, jamais ceux du jeton').toContain('ROLE_TS_INTERVENANT');
    await seDeconnecterDeTelesoin(page);
  });

  test('KC-04 — refus : personne sans compte Télésoin, même identifiant dans le royaume d’un autre établissement', async ({
    page,
  }) => {
    test.skip(!!REINITIALISATION_LOCALE, 'Le refus est celui de Télésoin : sans objet en répétition locale.');
    for (const refuse of [DONNEES.sansCompte, DONNEES.autreLocataire]) {
      await versLeFournisseur(page, refuse.etablissement);
      await saisirLeMotDePasse(page, refuse.utilisateur, MOT_DE_PASSE);
      await saisirLeCode(page, await codeFrais(page, `${refuse.royaume}/${refuse.utilisateur}`, GRAINE));
      await expect(page).toHaveURL(/\/connexion\?federation=refus/);
      await expect(page.getByRole('alert')).toContainText(DONNEES.textes.refusTelesoin);
      expect((await page.request.get('/api/session')).status()).toBe(401);
      await verifierLAccessibilite(page, `Télésoin — connexion fédérée refusée (${refuse.utilisateur}, ${refuse.etablissement})`);
    }
  });

  test('KC-05 — clé de sécurité WebAuthn : inscription, puis choix de la clé au lieu du code', async ({ page }) => {
    test.skip(!HOTE && !REINITIALISATION_LOCALE,
      'OVH_KEYCLOAK_HOTE requis pour réinitialiser le compte avant l’inscription de la clé.');
    const { cle } = DONNEES;
    reinitialiser(cle.royaume, cle.utilisateur);
    const cdp = await page.context().newCDPSession(page);
    await cdp.send('WebAuthn.enable');
    await cdp.send('WebAuthn.addVirtualAuthenticator', {
      options: { protocol: 'ctap2', transport: 'internal', hasResidentKey: true, hasUserVerification: true,
        isUserVerified: true, automaticPresenceSimulation: true },
    });
    page.on('dialog', (fenetre) => void fenetre.accept(cle.libelleDeLaCle));

    await depart(page, 'SQ-CN', cle.royaume);
    await saisirLeMotDePasse(page, cle.utilisateur, MOT_DE_PASSE);
    await saisirLeCode(page, await codeFrais(page, `${cle.royaume}/${cle.utilisateur}`, GRAINE));
    await expect(page.locator('#registerWebAuthn')).toBeVisible();
    await controler(page, 'Keycloak — inscription d’une clé de sécurité');
    await page.locator('#registerWebAuthn').click();
    // demo.cle n'a pas de compte Télésoin : la connexion revient, refusée.
    await revenuDuFournisseur(page);

    await page.context().clearCookies();
    await depart(page, 'SQ-CN', cle.royaume);
    await saisirLeMotDePasse(page, cle.utilisateur, MOT_DE_PASSE);
    await page.getByRole('link', { name: DONNEES.textes.autreMethode }).or(
      page.getByRole('button', { name: DONNEES.textes.autreMethode })).first().click();
    const choixDeLaCle = page.getByRole('button', { name: /clé de sécurité/i });
    await expect(choixDeLaCle).toBeVisible();
    await controler(page, 'Keycloak — choix du second facteur');
    // Chaque méthode est un vrai bouton (gabarit select-authenticator.ftl du thème) : on la choisit au clavier.
    await choixDeLaCle.focus();
    await page.keyboard.press('Enter');
    await expect(page.locator('#authenticateWebAuthnButton')).toBeVisible();
    await controler(page, 'Keycloak — clé de sécurité');
    await page.locator('#authenticateWebAuthnButton').click();
    await revenuDuFournisseur(page);
  });

  test('KC-06 — page d’erreur, page expirée et version anglaise : des messages qui disent quoi faire', async ({
    page,
  }) => {
    const { preinscrit } = DONNEES;
    await autorisationDirecte(page, preinscrit.royaume, { redirect_uri: 'https://exemple.invalid/retour' });
    await expect(page.locator('#kc-page-title, .pf-v5-c-alert').first()).toBeVisible();
    await controler(page, 'Keycloak — page d’erreur (adresse de retour refusée)');

    await autorisationDirecte(page, preinscrit.royaume);
    const pageDeConnexion = page.url();
    await saisirLeMotDePasse(page, preinscrit.utilisateur, MOT_DE_PASSE);
    await expect(page.locator('#otp')).toBeVisible();
    await page.goBack();
    await page.goto(pageDeConnexion);
    await controler(page, 'Keycloak — reprise d’une étape dépassée');

    await page.context().clearCookies();
    await autorisationDirecte(page, preinscrit.royaume, { ui_locales: 'en' });
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.locator('#kc-login')).toBeVisible();
    await controler(page, 'Keycloak — sign in (English)');
  });

  test('KC-07 — déconnexion auprès du fournisseur : confirmation, puis fin de session', async ({ page }) => {
    const { preinscrit } = DONNEES;
    await depart(page, preinscrit.etablissement, preinscrit.royaume);
    await saisirLeMotDePasse(page, preinscrit.utilisateur, MOT_DE_PASSE);
    await saisirLeCode(page, await codeFrais(page, `${preinscrit.royaume}/${preinscrit.utilisateur}`, GRAINE));
    await revenuDuFournisseur(page);

    await page.goto(`${FOURNISSEUR}/realms/${preinscrit.royaume}/protocol/openid-connect/logout`);
    await expect(page.locator('#kc-logout')).toBeVisible();
    await controler(page, 'Keycloak — confirmation de la déconnexion');
    await page.locator('#kc-logout').click();
    await expect(page.locator('#kc-page-title')).toBeVisible();
    await controler(page, 'Keycloak — session fermée');
  });
});

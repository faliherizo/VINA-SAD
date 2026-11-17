import { expect, Page } from '@playwright/test';

/**
 * Connexion des scénarios exécutés contre la pile en conteneurs.
 *
 * <p>Ils déposaient auparavant une identité dans le stockage local, et le serveur les authentifiait
 * par en-têtes. Ce mécanisme n'existe plus hors développement : il acceptait l'identité — et
 * surtout l'<strong>établissement</strong> — telle que l'appelant la déclarait, ce qui laissait le
 * cloisonnement rigoureux en base et ouvert à la porte.
 *
 * <p>Ces scénarios se connectent donc comme un utilisateur : identifiant, mot de passe, session
 * côté serveur. C'est aussi ce qui leur donne leur valeur — ils éprouvent la chaîne complète, y
 * compris l'authentification et le témoin qui la porte.
 */

/**
 * Adresse de la pile visée.
 *
 * <p>La pile locale en conteneurs par défaut, pour que la suite se lance sans réglage. Une adresse
 * différente se donne par <code>TELESOIN_BASE</code> — c'est ce qui permet d'éprouver un
 * déploiement réel depuis le poste de développement, ce qu'aucun contrôle HTTP ne remplace.
 *
 * <p><strong>À viser une recette, jamais la production.</strong> Ces scénarios écrivent : ils
 * inscrivent des usagers, consignent des mesures, ouvrent des appels. Contre un environnement
 * portant des dossiers réels, ils y laisseraient des données d'essai mêlées à celles de vraies
 * personnes, et impossibles à distinguer ensuite.
 */
export const BASE = (process.env['TELESOIN_BASE'] ?? 'http://localhost:4200').replace(/\/+$/, '');

/** Publié : ces comptes n'existent que dans le jeu de démonstration. */
export const MOT_DE_PASSE = 'Telesoin2026!';

/** Comptes du jeu de démonstration, par le rôle qu'ils tiennent dans les scénarios. */
export const COMPTES = {
  intervenante: 'inf.tremblay',
  autreIntervenante: 'inf.cote',
  pilote: 'dr.gagnon',
  magasinier: 'magasin.capitale',
  inscription: 'agent.inscription',
  usagere: 'louise.tremblay',
  proche: 'proche.demonstration',
  administration: 'admin.capitale',
  // Personnel d'un milieu de vie : le profil le moins éprouvé, et celui qui saisit pour autrui.
  milieuDeVie: 'rpa.demonstration',
} as const;

export type NomDeCompte = keyof typeof COMPTES;

/**
 * Ouvre une session par mot de passe et attend d'avoir quitté l'écran de connexion.
 *
 * <p>Attendre le départ de l'écran, et non un délai : une connexion lente ferait sinon échouer le
 * scénario sur son propre outillage plutôt que sur l'application.
 */
export async function seConnecter(page: Page, compte: NomDeCompte): Promise<void> {
  await page.goto(`${BASE}/connexion`);
  await page.getByLabel('Identifiant').fill(COMPTES[compte]);
  await page.locator('input[type="password"]').fill(MOT_DE_PASSE);
  await page.getByRole('button', { name: 'Se connecter' }).click();
  await expect(page).not.toHaveURL(/\/connexion/);
}

/**
 * Session ouverte hors navigateur, pour les appels directs à l'API.
 *
 * <p>Rend de quoi composer les en-têtes d'une requête authentifiée : le témoin de session, et le
 * jeton d'anti-rejeu que toute écriture doit porter. Le navigateur fait les deux tout seul ; un
 * appel direct, non — et une écriture sans jeton se voit refusée par un « 403 » qui ressemble à s'y
 * méprendre à un refus d'habilitation.
 */
export interface SessionApi {
  readonly cookie: string;
  readonly jeton: string;
}

export async function ouvrirUneSessionApi(compte: NomDeCompte): Promise<SessionApi> {
  const reponse = await fetch(`${BASE}/api/session`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ identifiant: COMPTES[compte], motDePasse: MOT_DE_PASSE }),
  });
  expect(reponse.status, `ouverture de session pour « ${compte} »`).toBe(200);

  let temoins = decouper(reponse.headers.getSetCookie());
  expect(temoins.get('JSESSIONID'), 'le serveur dépose un témoin de session').toBeDefined();

  // Le jeton d'anti-rejeu n'est déposé qu'à la première requête qui le résout : l'ouverture de
  // session en est dispensée — on ne peut pas exiger la clé pour venir chercher la clé.
  if (!temoins.has('XSRF-TOKEN')) {
    const sonde = await fetch(`${BASE}/api/session`, { headers: { Cookie: entetes(temoins) } });
    decouper(sonde.headers.getSetCookie()).forEach((valeur, nom) => temoins.set(nom, valeur));
  }

  const jeton = temoins.get('XSRF-TOKEN');
  expect(jeton, "le serveur dépose un jeton d'anti-rejeu").toBeDefined();
  return { cookie: entetes(temoins), jeton: jeton ?? '' };
}

/** En-têtes d'écriture : témoin de session et jeton d'anti-rejeu, comme le navigateur les envoie. */
export function entetesDEcriture(session: SessionApi): Record<string, string> {
  return {
    'Content-Type': 'application/json',
    Cookie: session.cookie,
    'X-XSRF-TOKEN': session.jeton,
  };
}

function decouper(temoins: readonly string[]): Map<string, string> {
  const table = new Map<string, string>();
  for (const temoin of temoins) {
    const [paire] = temoin.split(';');
    const separateur = paire.indexOf('=');
    if (separateur > 0) {
      table.set(paire.slice(0, separateur), paire.slice(separateur + 1));
    }
  }
  return table;
}

function entetes(temoins: Map<string, string>): string {
  return [...temoins].map(([nom, valeur]) => `${nom}=${valeur}`).join('; ');
}

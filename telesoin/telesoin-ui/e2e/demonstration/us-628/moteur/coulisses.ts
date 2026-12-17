import { existsSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

import { APIRequestContext, expect, request } from '@playwright/test';

import { codeFrais } from '../../../ovh/librairie/totp';
import { MOT_DE_PASSE, RoleDuFilm, identifiantDe } from './comptes';
import { FILM_BASE } from './scene';

/**
 * Les coulisses du film : ce qu'un autre profil a dû faire pour que la diapositive ait un sens, fait par l'API sous
 * le compte de ce profil, hors champ et sans navigateur. La session d'un compte se garde d'une fois à l'autre : l'API
 * admet dix connexions par identifiant en quinze minutes (Devis 18.14).
 */

const SESSIONS = join(process.cwd(), 'e2e/resultats/demonstration/prises/.coulisses');
const AGE_MAXIMUM_MS = 10 * 60_000;

export interface Coulisses {
  lire<T>(chemin: string): Promise<T>;
  ecrire<T = unknown>(chemin: string, corps: unknown, methode?: 'post' | 'put' | 'delete'): Promise<T>;
  /** Identifiant de la valeur d'un référentiel, par son code ou son libellé. */
  valeur(type: string, codeOuLibelle: string): Promise<string>;
}

/** Clé de l'application d'authentification d'un compte enrôlé par le tournage (pile locale seulement, jamais versionnée). */
const fichierDeLaCle = (role: RoleDuFilm): string => join(SESSIONS, `${role}.totp`);

export function cleDuSecondFacteur(role: RoleDuFilm): string | null {
  return existsSync(fichierDeLaCle(role)) ? readFileSync(fichierDeLaCle(role), 'utf8') : null;
}

/** Garde la clé qu'un compte vient d'activer à l'écran : les connexions suivantes, en coulisses ou filmées, en tirent leur code. */
export function garderLaCleDuSecondFacteur(role: RoleDuFilm, cle: string): void {
  mkdirSync(SESSIONS, { recursive: true });
  writeFileSync(fichierDeLaCle(role), cle, { encoding: 'utf8', mode: 0o600 });
}

/** Le second facteur désarmé : la clé ne sert plus, et une prochaine activation en tirera une autre. */
export function oublierLaCleDuSecondFacteur(role: RoleDuFilm): void {
  rmSync(fichierDeLaCle(role), { force: true });
  for (const usage of ['coulisses', 'film']) rmSync(join(SESSIONS, `${role}-${usage}.json`), { force: true });
}

export const jetonAntiRejeu = async (contexte: APIRequestContext): Promise<Record<string, string>> => ({
  'X-XSRF-TOKEN': (await contexte.storageState()).cookies.find((temoin) => temoin.name === 'XSRF-TOKEN')?.value ?? '',
});

const patienter = (ms: number): Promise<void> => new Promise((resolution) => setTimeout(resolution, ms));

async function connecter(contexte: APIRequestContext, role: RoleDuFilm): Promise<void> {
  const reponse = await contexte.post('/api/session', {
    data: { identifiant: identifiantDe(role), motDePasse: MOT_DE_PASSE },
  });
  expect(reponse.status(), `session de ${role} en coulisses`).toBe(200);
  const { secondFacteurExige } = (await reponse.json()) as { secondFacteurExige?: boolean };
  await contexte.get('/api/session');
  const cle = cleDuSecondFacteur(role);
  if (!secondFacteurExige) return;
  if (!cle) throw new Error(`${role} exige un second facteur que le tournage n'a pas enrôlé.`);
  const code = await codeFrais({ waitForTimeout: patienter }, role, cle);
  const confirmation = await contexte.post('/api/session/second-facteur', {
    data: { code, codeDeSecours: false }, headers: await jetonAntiRejeu(contexte),
  });
  expect(confirmation.status(), `second facteur de ${role} en coulisses`).toBe(200);
}

/**
 * Une session du compte, reprise si elle est récente. `usage` sépare celle du navigateur filmé de celle des coulisses.
 */
async function ouvrirLaSession(role: RoleDuFilm, usage = 'coulisses'): Promise<APIRequestContext> {
  const fichier = join(SESSIONS, `${role}-${usage}.json`);
  const recente = existsSync(fichier) && Date.now() - statSync(fichier).mtimeMs < AGE_MAXIMUM_MS;
  const reprise = await request.newContext({ baseURL: FILM_BASE, ...(recente ? { storageState: fichier } : {}) });
  if (recente && (await reprise.get('/api/session')).ok()) return reprise;
  await reprise.dispose();
  const contexte = await request.newContext({ baseURL: FILM_BASE });
  await connecter(contexte, role);
  mkdirSync(SESSIONS, { recursive: true });
  writeFileSync(fichier, JSON.stringify(await contexte.storageState()), { encoding: 'utf8', mode: 0o600 });
  return contexte;
}

/** Les témoins d'une session du compte, à poser dans le navigateur filmé. */
export async function temoinsDeSession(role: RoleDuFilm): Promise<Awaited<ReturnType<APIRequestContext['storageState']>>['cookies']> {
  const contexte = await ouvrirLaSession(role, 'film');
  const { cookies } = await contexte.storageState();
  await contexte.dispose();
  return cookies;
}

/** Active le second facteur d'un compte qui y est tenu, et garde sa clé pour les connexions filmées. */
export async function enrolerLeSecondFacteur(role: RoleDuFilm): Promise<void> {
  if (cleDuSecondFacteur(role)) return;
  const contexte = await request.newContext({ baseURL: FILM_BASE });
  await connecter(contexte, role);
  const activation = await contexte.post('/api/second-facteur', { headers: await jetonAntiRejeu(contexte) });
  expect(activation.status(), `activation du second facteur de ${role}`).toBeLessThan(300);
  const reponse = (await activation.json()) as Readonly<Record<string, unknown>>;
  const cle = String(reponse['secret'] ?? reponse['cle'] ?? new URL(String(reponse['uri'])).searchParams.get('secret'));
  const confirmation = await contexte.post('/api/second-facteur/confirmation', {
    data: { code: await codeFrais({ waitForTimeout: patienter }, role, cle) }, headers: await jetonAntiRejeu(contexte),
  });
  expect(confirmation.status(), `confirmation du second facteur de ${role}`).toBeLessThan(300);
  garderLaCleDuSecondFacteur(role, cle);
  await contexte.dispose();
}

export async function enCoulisses<T>(role: RoleDuFilm, geste: (coulisses: Coulisses) => Promise<T>): Promise<T> {
  const contexte = await ouvrirLaSession(role);
  const lire = async <V>(chemin: string): Promise<V> => {
    const reponse = await contexte.get(chemin);
    expect(reponse.status(), `GET ${chemin} (${role})`).toBe(200);
    return (await reponse.json()) as V;
  };
  try {
    return await geste({
      lire,
      ecrire: async <V>(chemin: string, corps: unknown, methode: 'post' | 'put' | 'delete' = 'post'): Promise<V> => {
        const reponse = await contexte[methode](chemin, { data: corps, headers: await jetonAntiRejeu(contexte) });
        expect(reponse.status(), `${methode.toUpperCase()} ${chemin} (${role}) : ${await reponse.text()}`).toBeLessThan(300);
        return (await reponse.json().catch(() => undefined)) as V;
      },
      valeur: async (type, codeOuLibelle) => {
        const valeurs = await lire<readonly { id: string; code: string; libelle?: string; libelleFrancais?: string }[]>(`/api/referentiels/${type}`);
        const trouvee = valeurs.find((une) => [une.code, une.libelle, une.libelleFrancais].includes(codeOuLibelle));
        if (!trouvee) throw new Error(`Référentiel ${type} : « ${codeOuLibelle} » absent.`);
        return trouvee.id;
      },
    });
  } finally {
    await contexte.dispose();
  }
}

/** Le fil d'une personne existe dès qu'un message y est écrit : son infirmière lui écrit, si personne ne l'a fait. */
export const ouvrirLeFil = (usager: string): Promise<void> => enCoulisses('intervenante', async ({ lire, ecrire }) => {
  const adresse = `/api/communication/usagers/${usager}/messages`;
  if (JSON.stringify(await lire(adresse)).includes('"contenu"')) return;
  await ecrire(adresse, { contenu: 'Bonjour. Comment vous sentez-vous depuis ma dernière visite ?' });
});

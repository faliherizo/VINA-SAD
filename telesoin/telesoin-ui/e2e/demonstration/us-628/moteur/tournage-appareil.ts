import { execFileSync } from 'node:child_process';
import { mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { dureeDeLaPhrase } from '../../../ovh/librairie/narration';
import { Appareil, patienter } from './appareil';
import { montrerLeCarton } from './calques';
import { MOT_DE_PASSE, RoleDuFilm, identifiantDe } from './comptes';
import { REPETITION, motif } from './scene';
import { Diapositive, Scenario, diapositivesATourner, lireLeScenario } from './scenario';

/**
 * Tournage de l'application installée (US-654). Une prise par diapositive : le carton-titre, puis l'écran du
 * téléphone tel que `screenrecord` l'a enregistré. Le dossier rendu a la forme d'une prise du navigateur — même
 * carton, même repère, même journal —, si bien que le montage ne les distingue pas.
 */

export type GesteAuTelephone = (scene: SceneAuTelephone) => Promise<void>;
export interface MiseAuTelephone {
  readonly gestes: Readonly<Record<string, GesteAuTelephone>>;
  /** Hors champ : données, réseau, écran de départ. */
  readonly avant?: GesteAuTelephone;
  /** Hors champ : ce que le film affirme est vrai au serveur. */
  readonly apres?: GesteAuTelephone;
}

const EXECUTION = (process.env['OVH_EXECUTION'] ?? Date.now().toString(36)).toUpperCase();
const PRISES = join(process.cwd(), 'e2e/resultats/demonstration/prises');
const ECRAN = { width: 1280, height: 800 } as const;
const CARTON_MS = 4000;
const TENUE_DU_TITRE_MS = 1500;
const AMORCE_DE_LA_VOIX_MS = 500;
const TENUE_APRES_UN_GESTE_MS = 1500;
const TENUE_FINALE_MS = 2000;
const CONNEXION_MS = 90_000;

/** Même libellé, entier, quelle que soit l'apostrophe. */
export const exact = (libelle: string): RegExp => new RegExp(`^\\s*${motif(libelle)}\\s*$`);
export const contient = (libelle: string): RegExp => new RegExp(motif(libelle));

export class SceneAuTelephone {
  constructor(readonly telephone: Appareil, readonly diapositive: Diapositive, readonly compte: RoleDuFilm) {}

  readonly suffixe = (texte: string): string => (process.env['FILM_SANS_SUFFIXE'] === '1' ? texte : `${texte} ${EXECUTION}`);

  donnee(cle: string): string {
    const valeur = this.diapositive.donnees[cle];
    if (valeur === undefined) throw new Error(`${this.diapositive.id} : donnée « ${cle} » absente du scénario.`);
    return String(valeur);
  }

  async tenir(ms = TENUE_APRES_UN_GESTE_MS): Promise<void> {
    if (!REPETITION) await patienter(ms);
  }

  /** Amène l'élément sous les yeux et l'y laisse. */
  async montrer(libelle: RegExp, ms = TENUE_APRES_UN_GESTE_MS, sens: 'bas' | 'haut' = 'bas'): Promise<void> {
    await this.telephone.amener(libelle, { sens });
    await this.tenir(ms);
  }

  async toucher(libelle: RegExp, options: { sens?: 'bas' | 'haut'; rang?: number } = {}): Promise<void> {
    await this.telephone.toucher(await this.telephone.amener(libelle, options));
  }

  /** Un onglet reste au bas de l'écran : il se touche sans défiler. */
  async ouvrirLOnglet(nom: string): Promise<void> {
    await this.telephone.toucher(await this.telephone.attendre(new RegExp(`^${motif(nom)}(,|$)`)));
  }

  async ecrireDans(libelle: RegExp, texte: string, rang = 0): Promise<void> {
    await this.toucher(libelle, { rang });
    await this.telephone.ecrire(texte);
    await this.telephone.fermerLeClavier();
  }

  async seConnecter(): Promise<void> {
    const { telephone } = this;
    await telephone.attendre(/Votre identifiant/, CONNEXION_MS);
    await this.ecrireDans(/Votre identifiant/, identifiantDe(this.compte), -1);
    await this.ecrireDans(/Votre mot de passe/, MOT_DE_PASSE, -1);
    await this.toucher(exact('Me connecter'));
  }
}

export function filmerLApplicationInstallee(
  profil: string, nomDuProfil: string, mises: Readonly<Record<string, MiseAuTelephone>>): void {
  const scenario = lireLeScenario(profil);
  const retenues = diapositivesATourner(scenario);
  if (retenues.length === 0) return;
  test(`${profil} — appareil`, async ({ page }) => {
    test.setTimeout(retenues.length * 420_000);
    const telephone = new Appareil();
    await telephone.preparer();
    const echecs: string[] = [];
    for (const diapositive of retenues) {
      const erreur = await tournerUneDiapositive(page, telephone, scenario, nomDuProfil, diapositive, mises[diapositive.id]);
      if (erreur) echecs.push(`${diapositive.id} : ${erreur}`);
    }
    await telephone.rendre();
    expect(echecs, 'diapositives manquées').toEqual([]);
  });
}

interface PhraseNotee { readonly cle: string; readonly texte: string; readonly debutMs: number; readonly dureeMs: number }

async function tournerUneDiapositive(page: Page, telephone: Appareil, scenario: Scenario, nomDuProfil: string,
  diapositive: Diapositive, mise: MiseAuTelephone | undefined): Promise<string | null> {
  if (!mise) throw new Error(`${diapositive.id} : aucune mise en scène.`);
  expect(Object.keys(mise.gestes), `${diapositive.id} : un geste par clé, dans l'ordre`).toEqual(diapositive.gestes.map(({ cle }) => cle));
  const scene = new SceneAuTelephone(telephone, diapositive, diapositive.compte ?? scenario.compte);
  const dossier = join(PRISES, `${EXECUTION}-${diapositive.id.toLowerCase()}-appareil`);
  const brut = `${dossier}.mp4`;
  mkdirSync(join(PRISES, '.echecs'), { recursive: true });
  let camera: Awaited<ReturnType<Appareil['filmer']>> | null = null;
  try {
    if (mise.avant) await mise.avant(scene);
    if (!REPETITION) camera = await telephone.filmer(brut);
    const debut = camera?.debut ?? Date.now();
    const phrases = await jouerLesGestes(scene, mise, debut);
    const filmeMs = Date.now() - debut;
    await camera?.arreter();
    if (mise.apres) await mise.apres(scene);
    if (camera) await ranger(page, nomDuProfil, scenario.profil, diapositive, { dossier, brut, filmeMs, phrases });
    console.log(`✓ ${diapositive.id} (${Math.round(filmeMs / 1000)} s)`);
    return null;
  } catch (cause) {
    await camera?.arreter().catch(() => undefined);
    telephone.photographier(join(PRISES, '.echecs', `${diapositive.id}.png`));
    const erreur = (cause instanceof Error ? cause.message : String(cause)).slice(0, 1500);
    console.error(`✘ ${diapositive.id} : ${erreur}`);
    return erreur;
  } finally {
    rmSync(brut, { force: true });
  }
}

/** La voix commence, le geste la suit d'une demi-seconde, et son résultat reste à l'écran après les deux. */
async function jouerLesGestes(scene: SceneAuTelephone, mise: MiseAuTelephone, debutDuFilm: number): Promise<readonly PhraseNotee[]> {
  const phrases: PhraseNotee[] = [];
  await scene.tenir(TENUE_DU_TITRE_MS);
  for (const { cle, narration } of scene.diapositive.gestes) {
    const dureeMs = REPETITION ? 0 : dureeDeLaPhrase(narration);
    const debut = Date.now();
    phrases.push({ cle, texte: narration, debutMs: CARTON_MS + debut - debutDuFilm, dureeMs });
    await scene.tenir(AMORCE_DE_LA_VOIX_MS);
    await test.step(`${scene.diapositive.id} ${cle}`, () => mise.gestes[cle]!(scene));
    await scene.tenir(Math.max(TENUE_APRES_UN_GESTE_MS, debut + dureeMs + 400 - Date.now()));
  }
  await scene.tenir(TENUE_FINALE_MS - TENUE_APRES_UN_GESTE_MS);
  return phrases;
}

interface PriseBrute { readonly dossier: string; readonly brut: string; readonly filmeMs: number; readonly phrases: readonly PhraseNotee[] }

/**
 * Le carton, puis le téléphone centré, sans toucher à la vitesse : `screenrecord` n'écrit d'image que si l'écran
 * change, la dernière est donc tenue jusqu'à la fin du geste.
 */
async function ranger(page: Page, nomDuProfil: string, profil: string, diapositive: Diapositive, prise: PriseBrute): Promise<void> {
  mkdirSync(prise.dossier, { recursive: true });
  const carton = join(prise.dossier, 'carton.png');
  await page.setViewportSize(ECRAN);
  await page.goto('about:blank');
  await montrerLeCarton(page, { titre: `${diapositive.criteres.join(', ')} — ${diapositive.titre}`, profil: nomDuProfil, id: diapositive.id });
  await page.screenshot({ path: carton });
  const secondes = (ms: number): string => (ms / 1000).toFixed(3);
  const { width, height } = ECRAN;
  execFileSync('ffmpeg', ['-hide_banner', '-loglevel', 'error', '-y', '-loop', '1', '-t', secondes(CARTON_MS), '-i', carton, '-i', prise.brut,
    '-filter_complex', `[0:v]fps=25,scale=${width}:${height},setsar=1,format=yuv420p[c];`
      + `[1:v]fps=25,scale=${width}:${height}:force_original_aspect_ratio=decrease,pad=${width}:${height}:(ow-iw)/2:(oh-ih)/2:color=0x0b2f4a,`
      + `setsar=1,format=yuv420p,tpad=stop_mode=clone:stop_duration=${secondes(prise.filmeMs)},trim=duration=${secondes(prise.filmeMs)}[t];`
      + '[c][t]concat=n=2:v=1:a=0[v]',
    '-map', '[v]', '-c:v', 'libvpx', '-b:v', '4M', '-deadline', 'good', '-cpu-used', '5', join(prise.dossier, 'video.webm')]);
  writeFileSync(join(prise.dossier, 'journal.json'), `${JSON.stringify({
    execution: EXECUTION, profil, surface: 'appareil',
    diapositives: [{ id: diapositive.id, statut: 'reussie', erreur: null, cartonA: 0, dureeMs: CARTON_MS + prise.filmeMs, phrases: prise.phrases, adresses: [] }],
  }, null, 2)}\n`, 'utf8');
}

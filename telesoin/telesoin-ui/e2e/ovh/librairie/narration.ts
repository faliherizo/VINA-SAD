import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page } from '@playwright/test';

/**
 * Narration synchronisée de la campagne OVH (ADR-0201) : chaque phrase est dite au moment où l'écran montre ce
 * qu'elle annonce. Le cas appelle `dire('cle')` juste avant le geste; la phrase est synthétisée d'avance par la voix
 * du système (`say`) pour en connaître la durée, l'essai attend qu'elle soit dite, puis fait le geste. Le moment de
 * chaque phrase, mesuré depuis l'ouverture de la page — donc depuis la première image de la vidéo —, est noté pour
 * le montage, qui pose la voix exactement là. La vidéo reste à vitesse réelle : c'est l'essai qui suit la voix.
 */

/** Voix du montage (`outils/assembler-videos-ovh.mjs`) : la durée mesurée ici doit être celle de la voix posée. */
export const VOIX = process.env['OVH_VOIX'] ?? 'Amélie';
/** Respiration laissée après chaque phrase, avant le geste qu'elle annonce. */
export const PAUSE_APRES_LA_PHRASE_MS = 300;

const DOSSIER = join(process.cwd(), 'e2e/resultats/ovh/voix');

/** Une phrase dite pendant le cas. */
export interface PhraseDite {
  readonly cle: string;
  readonly texte: string;
  /** Depuis la première image de la vidéo du cas. */
  readonly debutMs: number;
  readonly dureeMs: number;
}

/** Durée de la phrase dite par la voix, en millisecondes; synthétisée une fois, puis lue du cache. */
export function dureeDeLaPhrase(texte: string, voix = VOIX): number {
  const empreinte = createHash('sha256').update(`${voix}\n${texte}`).digest('hex').slice(0, 24);
  const duree = join(DOSSIER, `${empreinte}.duree`);
  if (existsSync(duree)) return Number(readFileSync(duree, 'utf8'));
  mkdirSync(DOSSIER, { recursive: true });
  const fichier = join(DOSSIER, `${empreinte}.aiff`);
  execFileSync('say', ['-v', voix, '-o', fichier, texte]);
  const secondes = Number(execFileSync('ffprobe', [
    '-v', 'error', '-show_entries', 'format=duration', '-of', 'default=noprint_wrappers=1:nokey=1', fichier,
  ]).toString().trim());
  const millisecondes = Math.ceil(secondes * 1000);
  writeFileSync(duree, String(millisecondes), 'utf8');
  return millisecondes;
}

/**
 * Le narrateur d'un cas : ses phrases, dans l'ordre où le cas les dit. Une clé inconnue, une phrase dite deux fois ou
 * une phrase jamais dite sont des erreurs de campagne — la vidéo dirait alors autre chose que ce qu'elle montre.
 */
export class Narrateur {
  private readonly dites: PhraseDite[] = [];

  constructor(
    private readonly id: string,
    private readonly etapes: Readonly<Record<string, string>>,
    private readonly debutDeLaVideo: number,
    private readonly page: Page,
    private readonly duree: (texte: string) => number = dureeDeLaPhrase,
  ) {}

  /** Dit la phrase « cle » et attend qu'elle soit dite : le geste qui suit l'appel se voit pendant qu'on l'entend finir. */
  async dire(cle: string): Promise<void> {
    const texte = this.etapes[cle];
    if (texte === undefined) throw new Error(`${this.id} : aucune phrase « ${cle} » dans ses étapes.`);
    if (this.dites.some((phrase) => phrase.cle === cle)) throw new Error(`${this.id} : la phrase « ${cle} » est déjà dite.`);
    const dureeMs = this.duree(texte);
    this.dites.push({ cle, texte, debutMs: Date.now() - this.debutDeLaVideo, dureeMs });
    await this.page.waitForTimeout(dureeMs + PAUSE_APRES_LA_PHRASE_MS);
  }

  /** Les phrases dites; refuse un cas qui n'a pas tout dit. */
  phrases(): readonly PhraseDite[] {
    const oubliees = Object.keys(this.etapes).filter((cle) => !this.dites.some((phrase) => phrase.cle === cle));
    if (oubliees.length > 0) throw new Error(`${this.id} : phrases jamais dites : ${oubliees.join(', ')}.`);
    return [...this.dites];
  }
}

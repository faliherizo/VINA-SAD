#!/usr/bin/env node
/**
 * Assemble les vidéos narrées de la campagne OVH (ADR-0201, `e2e/ovh/campagne-ovh.md`).
 *
 * Entrée : `e2e/resultats/ovh/resultats.json` et les vidéos brutes `e2e/resultats/ovh/cas/<id>.webm`, écrits par
 * `e2e/ovh/rapporteur-ovh.ts` pendant `npm run e2e:ovh`.
 *
 * Pour chaque cas réussi : la narration du fichier de données est lue par la voix française du système (`say`,
 * voix Amélie), posée sur l'essai filmé à vitesse réelle; si la voix dure plus que l'essai, la dernière image est
 * tenue jusqu'à la fin de la phrase. Aucun texte n'est incrusté : la description écrite est à côté, dans le
 * manifeste.
 *
 * Sortie (jamais versionnée, `src/assets/videos-ovh/` par défaut) :
 *   - `cas/<id>.{mp4,jpg}`, `criteres/<x.y>.mp4`, `film/film-complet.{mp4,jpg}`;
 *   - `montage.json` — cas, descriptions, critères, durées, exclus, tels que le montage les a produits;
 *   - `manifeste.json` — ce que lit la vitrine (`videos-des-exigences.ts`) : tous les critères du Devis, leurs cas
 *     narrés et leur description écrite. Le dossier entier se publie tel quel sous `assets/videos-des-exigences/`.
 *
 * Emploi : node outils/assembler-videos-ovh.mjs [--sortie <dossier>] [--base <adresse>] [--voix <nom>] [--refaire]
 *           [--sans-duree-minimale]   (montage d'essai d'une partie de la campagne : le film fait au moins 50 min)
 * Un cas déjà monté dont ni la vidéo ni la narration n'ont changé n'est pas refait, sauf avec --refaire.
 */

import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

import { lireLesCriteres, lireLesSections } from './videos-des-exigences/catalogue.mjs';
import {
  dureeDuMontage, estSynchronise, etablirLeManifeste, formaterDuree, manifesteDeLaVitrine, planDeLaVoix,
  regrouperParCritere, texteAParler, trierLesCas, verifierLaDureeDuFilm, DECALAGE_DE_LA_VOIX,
} from './videos-ovh/montage.mjs';

const RACINE = process.cwd();
const RESULTATS = join(RACINE, 'e2e/resultats/ovh/resultats.json');
const DONNEES = join(RACINE, 'e2e/exigences/donnees');
const MATRICE = resolve(RACINE, '../../docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md');

function option(nom, defaut) {
  const rang = process.argv.indexOf(`--${nom}`);
  return rang > 0 && process.argv[rang + 1] !== undefined ? process.argv[rang + 1] : defaut;
}

const SORTIE = resolve(RACINE, option('sortie', 'src/assets/videos-ovh'));
const BASE = option('base', '');
const VOIX = option('voix', 'Amélie');
const REFAIRE = process.argv.includes('--refaire');
const TRAVAIL = join(SORTIE, '.travail');

/** Mêmes paramètres pour chaque cas : la mise bout à bout se fait alors sans réencodage. */
const LARGEUR = 1280;
const HAUTEUR = 800;
const CADENCE = 25;
const H264 = ['-c:v', 'libx264', '-preset', 'veryfast', '-crf', '26', '-pix_fmt', 'yuv420p', '-r', String(CADENCE)];
const AAC = ['-c:a', 'aac', '-b:a', '96k', '-ar', '44100', '-ac', '1'];

function ffmpeg(...argumentsDeLaCommande) {
  execFileSync('ffmpeg', ['-hide_banner', '-loglevel', 'error', '-y', ...argumentsDeLaCommande], { stdio: 'inherit' });
}

function duree(fichier) {
  const sortie = execFileSync('ffprobe', ['-v', 'error', '-show_entries', 'format=duration', '-of', 'default=noprint_wrappers=1:nokey=1', fichier]);
  return Number(sortie.toString().trim());
}

function empreinte(cas, video) {
  const { size, mtimeMs } = statSync(video);
  return createHash('sha256')
    .update(JSON.stringify([texteAParler(cas), cas.etapes ?? [], VOIX, size, mtimeMs, DECALAGE_DE_LA_VOIX])).digest('hex');
}

function monterLeCas(cas) {
  const video = join(RACINE, cas.video);
  const cible = join(SORTIE, 'cas', `${cas.id}.mp4`);
  const vignette = join(SORTIE, 'cas', `${cas.id}.jpg`);
  const marque = join(TRAVAIL, `${cas.id}.empreinte`);
  const cle = empreinte(cas, video);
  if (!REFAIRE && existsSync(cible) && existsSync(marque) && readFileSync(marque, 'utf8') === cle) {
    return { ...cas, duree: Math.round(duree(cible) * 10) / 10 };
  }
  const { total, prolongation, phrases, retardsMs } = preparerLaVoix(cas, video);
  // Chaque phrase retardée jusqu'à son moment dans l'essai, puis toutes mêlées sans en baisser le volume.
  const voix = phrases.map((_, rang) => `[${rang + 1}:a]adelay=${retardsMs[rang]}:all=1[p${rang}]`);
  const melange = phrases.length === 1
    ? '[p0]apad[a]'
    : `${phrases.map((_, rang) => `[p${rang}]`).join('')}amix=inputs=${phrases.length}:normalize=0:duration=longest,apad[a]`;
  ffmpeg(
    '-i', video, ...phrases.flatMap((fichier) => ['-i', fichier]),
    '-filter_complex',
    `[0:v]fps=${CADENCE},scale=${LARGEUR}:${HAUTEUR}:force_original_aspect_ratio=decrease,` +
      `pad=${LARGEUR}:${HAUTEUR}:(ow-iw)/2:(oh-ih)/2:color=white,tpad=stop_mode=clone:stop_duration=${prolongation}[v];` +
      `${voix.join(';')};${melange}`,
    '-map', '[v]', '-map', '[a]', '-t', String(total), ...H264, ...AAC, '-movflags', '+faststart', cible,
  );
  ffmpeg('-ss', String(Math.min(2, total / 2)), '-i', cible, '-frames:v', '1', '-q:v', '4', vignette);
  writeFileSync(marque, cle, 'utf8');
  return { ...cas, duree: Math.round(duree(cible) * 10) / 10 };
}

/**
 * Les phrases à poser et leur moment : chacune à l'instant où la campagne l'a dite (narration synchronisée), ou, pour
 * un cas d'un seul tenant, sa narration entière au début de l'essai.
 */
function preparerLaVoix(cas, video) {
  const dureeVideo = duree(video);
  const textes = estSynchronise(cas) ? cas.etapes.map((phrase) => phrase.texte) : [texteAParler(cas)];
  const phrases = textes.map((texte, rang) => {
    const fichier = join(TRAVAIL, `${cas.id}-${rang}.aiff`);
    execFileSync('say', ['-v', VOIX, '-o', fichier, texte]);
    return fichier;
  });
  if (estSynchronise(cas)) {
    // La durée réelle de chaque phrase posée : c'est elle qui décide d'une éventuelle prolongation.
    const etapes = cas.etapes.map((phrase, rang) => ({ ...phrase, dureeMs: Math.ceil(duree(phrases[rang]) * 1000) }));
    return { phrases, ...planDeLaVoix(etapes, dureeVideo) };
  }
  const { total, prolongation } = dureeDuMontage(dureeVideo, duree(phrases[0]));
  return { phrases, total, prolongation, retardsMs: [Math.round(DECALAGE_DE_LA_VOIX * 1000)] };
}

function mettreBoutABout(fichiers, cible) {
  const liste = join(TRAVAIL, 'liste.txt');
  writeFileSync(liste, fichiers.map((fichier) => `file '${fichier.replaceAll("'", "'\\''")}'`).join('\n'), 'utf8');
  ffmpeg('-f', 'concat', '-safe', '0', '-i', liste, '-c', 'copy', '-movflags', '+faststart', cible);
}

/** Les 70 critères du Devis, titrés et rangés par section comme sur la vitrine des exigences. */
function criteresDuDevis() {
  const lire = (fichier) => JSON.parse(readFileSync(join(DONNEES, fichier), 'utf8'));
  const sections = lireLesSections(readFileSync(MATRICE, 'utf8'));
  return lireLesCriteres({
    unAQuatre: lire('fonctionnelles-sections-01-a-04.json'),
    cinqASix: lire('fonctionnelles-sections-05-a-06.json'),
    septADouze: lire('fonctionnelles-sections-07-a-12.json'),
  }).map((critere) => {
    const section = Number(critere.id.split('.')[0]);
    return { id: critere.id, titre: critere.titre, statut: critere.statut, section, titreDeLaSection: sections.get(section) ?? '' };
  });
}

function principal() {
  if (!existsSync(RESULTATS)) {
    console.error(`Aucun résultat : ${RESULTATS}. Lancer d'abord « npm run e2e:ovh ».`);
    process.exit(1);
  }
  for (const dossier of ['cas', 'criteres', 'film', '.travail']) mkdirSync(join(SORTIE, dossier), { recursive: true });
  const { retenus, exclus } = trierLesCas(JSON.parse(readFileSync(RESULTATS, 'utf8')));
  const montes = retenus.map((cas, rang) => {
    process.stdout.write(`[${rang + 1}/${retenus.length}] ${cas.id}\n`);
    return monterLeCas(cas);
  });
  for (const groupe of regrouperParCritere(montes)) {
    mettreBoutABout(groupe.cas.map((id) => join(SORTIE, 'cas', `${id}.mp4`)), join(SORTIE, 'criteres', `${groupe.critere}.mp4`));
  }
  if (montes.length > 0) {
    const film = join(SORTIE, 'film', 'film-complet.mp4');
    mettreBoutABout(montes.map((cas) => join(SORTIE, 'cas', `${cas.id}.mp4`)), film);
    ffmpeg('-ss', '2', '-i', film, '-frames:v', '1', '-q:v', '4', join(SORTIE, 'film', 'film-complet.jpg'));
  }
  const manifeste = etablirLeManifeste({ montes, exclus, genereLe: new Date().toISOString() });
  // Le plancher se vérifie avant d'écrire le manifeste : un film trop court n'est jamais proposé à la vitrine.
  if (!process.argv.includes('--sans-duree-minimale')) verifierLaDureeDuFilm(manifeste.duree);
  writeFileSync(join(SORTIE, 'montage.json'), `${JSON.stringify(manifeste, null, 2)}\n`, 'utf8');
  const vitrine = manifesteDeLaVitrine(manifeste, criteresDuDevis(), BASE);
  writeFileSync(join(SORTIE, 'manifeste.json'), `${JSON.stringify(vitrine, null, 2)}\n`, 'utf8');
  rmSync(join(TRAVAIL, 'liste.txt'), { force: true });
  console.log(`${montes.length} cas montés, ${exclus.length} exclus — film complet : ${manifeste.dureeLisible}.`);
  for (const exclu of exclus) console.log(`  exclu ${exclu.id} : ${exclu.raison}`);
}

principal();

#!/usr/bin/env node
/**
 * Assemble les vidéos des exigences fonctionnelles montrées par la vitrine (ADR-0147, US-546).
 *
 * Entrée : les vidéos brutes (WebM VP8) que le projet Playwright « videos-des-exigences » a enregistrées, une par cas
 * EF-x.y-n, et leur résultat (`e2e/resultats/videos-des-exigences/resultats.json`, écrit par le rapporteur).
 *
 * Sortie, dans un dossier jamais versionné (`src/assets/videos-des-exigences/` par défaut) :
 *   - `cas/EF-x.y-n.{mp4,webm,jpg}` — chaque cas réussi, en H.264 et en VP9, et sa vignette;
 *   - `criteres/x.y.{mp4,webm,jpg}` — les cas réussis d'un critère, bout à bout;
 *   - `film/film-complet.{mp4,webm,jpg}` — les critères des sections 1 à 12, bout à bout;
 *   - `manifeste.json` — ce que la vitrine lit : critères, cas, résultats, durées, fichiers.
 *
 * Rien n'est accéléré, ralenti ni titré : la vitesse est celle de l'essai (1×), l'image est celle du navigateur.
 * Un cas en échec n'a pas de vidéo — il est exclu, signalé ici et dans le manifeste.
 *
 * Emploi : node outils/assembler-videos-des-exigences.mjs [--sortie <dossier>] [--base <adresse>]
 *   --base : adresse publique des fichiers quand ils sont servis par un stockage plutôt que par l'interface
 *            (ex. https://stockage.example/videos-des-exigences/); vide, ils sont lus à côté du manifeste.
 */

import { execFileSync } from 'node:child_process';
import { copyFileSync, existsSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

import {
  casFilmes,
  compterLesCas,
  etablirLeCatalogue,
  lireLesCriteres,
  lireLesSections,
} from './videos-des-exigences/catalogue.mjs';

const RACINE = process.cwd();
const BRUT = join(RACINE, 'e2e/resultats/videos-des-exigences');
const DONNEES = join(RACINE, 'e2e/exigences/donnees');
const MATRICE = resolve(RACINE, '../../docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md');

function option(nom, defaut) {
  const rang = process.argv.indexOf(`--${nom}`);
  return rang > 0 && process.argv[rang + 1] !== undefined ? process.argv[rang + 1] : defaut;
}

const SORTIE = resolve(RACINE, option('sortie', 'src/assets/videos-des-exigences'));
const BASE = option('base', '');

/** Images par seconde imposées : la mise bout à bout sans réencodage exige des flux de même cadence. */
const CADENCE = '25';
const H264 = ['-c:v', 'libx264', '-preset', 'veryfast', '-crf', '28', '-pix_fmt', 'yuv420p', '-movflags', '+faststart'];
const VP9 = ['-c:v', 'libvpx-vp9', '-b:v', '0', '-crf', '40', '-deadline', 'realtime', '-cpu-used', '8', '-row-mt', '1'];

function ffmpeg(...argumentsDeLaCommande) {
  execFileSync('ffmpeg', ['-hide_banner', '-loglevel', 'error', '-y', ...argumentsDeLaCommande], { stdio: 'inherit' });
}

function duree(fichier) {
  const sortie = execFileSync('ffprobe', [
    '-v', 'error', '-show_entries', 'format=duration', '-of', 'default=noprint_wrappers=1:nokey=1', fichier,
  ]).toString();
  return Math.round(Number(sortie.trim()) * 10) / 10;
}

function verifierFfmpeg() {
  try {
    execFileSync('ffmpeg', ['-version'], { stdio: 'ignore' });
    execFileSync('ffprobe', ['-version'], { stdio: 'ignore' });
  } catch {
    console.error('ffmpeg et ffprobe sont requis (brew install ffmpeg, apt install ffmpeg).');
    process.exit(1);
  }
}

/** Refait un fichier seulement si sa source est plus récente : un critère rejoué ne réencode pas les autres. */
function aJour(cible, source) {
  return existsSync(cible) && statSync(cible).mtimeMs >= statSync(source).mtimeMs;
}

/** Vignette prise aux trois cinquièmes : le premier instant d'un essai est une page blanche qui se charge. */
function vignette(video, cible) {
  ffmpeg('-ss', String(Math.max(0, duree(video) * 0.6)), '-i', video, '-frames:v', '1', '-q:v', '4', cible);
}

function convertirLeCas(cas) {
  const source = join(RACINE, cas.source.video);
  const base = join(SORTIE, 'cas', cas.id);
  if (!aJour(`${base}.mp4`, source)) {
    ffmpeg('-i', source, '-an', '-vf', `fps=${CADENCE}`, ...H264, `${base}.mp4`);
  }
  if (!aJour(`${base}.webm`, source)) {
    ffmpeg('-i', source, '-an', '-vf', `fps=${CADENCE}`, ...VP9, `${base}.webm`);
  }
  if (!aJour(`${base}.jpg`, `${base}.mp4`)) {
    vignette(`${base}.mp4`, `${base}.jpg`);
  }
  return { mp4: `cas/${cas.id}.mp4`, webm: `cas/${cas.id}.webm`, poster: `cas/${cas.id}.jpg`, duree: duree(`${base}.mp4`) };
}

/** Met bout à bout, sans réencoder, des vidéos de même format; la vitesse reste celle des morceaux. */
function mettreBoutABout(morceaux, cible) {
  const liste = `${cible}.liste.txt`;
  writeFileSync(liste, morceaux.map((morceau) => `file '${morceau.replaceAll("'", "'\\''")}'`).join('\n'), 'utf8');
  ffmpeg('-f', 'concat', '-safe', '0', '-i', liste, '-c', 'copy', ...(cible.endsWith('.mp4') ? ['-movflags', '+faststart'] : []), cible);
  rmSync(liste);
}

function assembler(dossier, nom, chemins) {
  const base = join(SORTIE, dossier, nom);
  mkdirSync(join(SORTIE, dossier), { recursive: true });
  mettreBoutABout(chemins.map((chemin) => join(SORTIE, `${chemin}.mp4`)), `${base}.mp4`);
  mettreBoutABout(chemins.map((chemin) => join(SORTIE, `${chemin}.webm`)), `${base}.webm`);
  // La vignette du premier morceau : prise au hasard dans un assemblage, elle tombe volontiers sur une page blanche
  // entre deux cas, ou sur le contrôle au format téléphone.
  copyFileSync(join(SORTIE, `${chemins[0]}.jpg`), `${base}.jpg`);
  return { mp4: `${dossier}/${nom}.mp4`, webm: `${dossier}/${nom}.webm`, poster: `${dossier}/${nom}.jpg`, duree: duree(`${base}.mp4`) };
}

/** Retire les fichiers d'un cas qui n'est plus réussi : sa vidéo d'hier montrerait ce qui ne marche plus. */
function retirerLesPerimes(retenus) {
  const dossier = join(SORTIE, 'cas');
  for (const fichier of existsSync(dossier) ? readdirSync(dossier) : []) {
    if (!retenus.has(fichier.replace(/\.(mp4|webm|jpg)$/, ''))) {
      rmSync(join(dossier, fichier));
    }
  }
  rmSync(join(SORTIE, 'criteres'), { recursive: true, force: true });
}

function lireJson(chemin) {
  return JSON.parse(readFileSync(chemin, 'utf8'));
}

function lireLeCatalogue() {
  const fichierDesResultats = join(BRUT, 'resultats.json');
  if (!existsSync(fichierDesResultats)) {
    console.error(`Aucun résultat : lancez d'abord « npm run videos:exigences » (attendu : ${fichierDesResultats}).`);
    process.exit(1);
  }
  const criteres = lireLesCriteres({
    unAQuatre: lireJson(join(DONNEES, 'fonctionnelles-sections-01-a-04.json')),
    cinqASix: lireJson(join(DONNEES, 'fonctionnelles-sections-05-a-06.json')),
    septADouze: lireJson(join(DONNEES, 'fonctionnelles-sections-07-a-12.json')),
  });
  return etablirLeCatalogue(criteres, lireLesSections(readFileSync(MATRICE, 'utf8')), lireJson(fichierDesResultats));
}

function decrireLeCas(cas, video) {
  return {
    id: cas.id,
    titre: cas.titre,
    compte: cas.compte,
    resultat: cas.resultat,
    ...(cas.nonApplicable !== null ? { motif: cas.nonApplicable } : {}),
    ...(video ? { video } : {}),
  };
}

function produire() {
  verifierFfmpeg();
  const catalogue = lireLeCatalogue();
  mkdirSync(join(SORTIE, 'cas'), { recursive: true });
  const filmes = casFilmes(catalogue);
  retirerLesPerimes(new Set(filmes.map((cas) => cas.id)));

  const videosDesCas = new Map();
  for (const [rang, cas] of filmes.entries()) {
    process.stdout.write(`\r${rang + 1}/${filmes.length} ${cas.id}        `);
    videosDesCas.set(cas.id, convertirLeCas(cas));
  }
  process.stdout.write('\n');

  const criteres = catalogue.map((critere) => {
    const siens = critere.cas.filter((cas) => videosDesCas.has(cas.id)).map((cas) => `cas/${cas.id}`);
    return {
      id: critere.id,
      titre: critere.titre,
      statut: critere.statut,
      section: critere.section,
      titreDeLaSection: critere.titreDeLaSection,
      video: siens.length > 0 ? assembler('criteres', critere.id, siens) : null,
      cas: critere.cas.map((cas) => decrireLeCas(cas, videosDesCas.get(cas.id))),
    };
  });

  const avecVideo = criteres.filter((critere) => critere.video !== null).map((critere) => `criteres/${critere.id}`);
  const film = avecVideo.length > 0 ? assembler('film', 'film-complet', avecVideo) : null;
  const manifeste = {
    version: 1,
    genereLe: new Date().toISOString(),
    base: BASE,
    vitesse: 1,
    largeur: 1280,
    hauteur: 800,
    totaux: { ...compterLesCas(catalogue), dureeDuFilm: film?.duree ?? 0 },
    film,
    criteres,
  };
  writeFileSync(join(SORTIE, 'manifeste.json'), `${JSON.stringify(manifeste, null, 2)}\n`, 'utf8');
  return manifeste;
}

function rendreCompte(manifeste) {
  const { totaux } = manifeste;
  console.log(`Critères : ${totaux.criteres} — cas : ${totaux.cas} (${totaux.applicables} applicables, ${totaux.nonApplicables} non applicables)`);
  console.log(`Filmés et réussis : ${totaux.reussis} — en échec, exclus : ${totaux.echoues} — non filmés : ${totaux.nonFilmes}`);
  console.log(`Film complet : ${totaux.dureeDuFilm} s — manifeste : ${join(SORTIE, 'manifeste.json')}`);
  for (const critere of manifeste.criteres) {
    for (const cas of critere.cas.filter((un) => un.resultat === 'echoue' || un.resultat === 'non-filme')) {
      console.log(`  ${cas.resultat === 'echoue' ? 'ÉCHEC, exclu' : 'non filmé'} : ${cas.id} — ${cas.titre}`);
    }
  }
}

rendreCompte(produire());

#!/usr/bin/env node
/**
 * Élague les vidéos des exigences publiées sur la vitrine (US-628), puis complète celles qui manquent.
 *
 * 1. Chaque vidéo de cas perd ses passages à la fois **muets** et **vides** (page blanche ou page d'accueil
 *    publique, filmée pendant qu'un profil se connecte) — décision dans `videos-ovh/elagage.mjs`. La narration
 *    n'est jamais coupée : elle parle pendant les images gardées et se tait pendant les images retirées.
 * 2. La vidéo de chaque critère touché est refaite en mettant bout à bout ses cas élagués, dans l'ordre du manifeste.
 * 3. Un critère qu'aucun cas de la campagne n'a filmé, mais que le film complet démontre, reçoit l'extrait de ces
 *    chapitres (vidéo de cas par chapitre, puis vidéo du critère).
 * 4. Les durées et les totaux du manifeste sont mis à jour. Le film complet n'est pas modifié : les instants de
 *    ses chapitres, cités dans la grille de conformité, restent exacts.
 *
 * Le dossier est celui que publie la vitrine (`assets/videos-des-exigences/` : `manifeste.json`, `cas/`,
 * `criteres/`, `film/film-complet.mp4`). Travailler sur une copie, puis la publier.
 *
 * Emploi : node outils/elaguer-videos-des-exigences.mjs --dossier <dossier> [--reference <png>] [--essai]
 *           [--depuis-le-film <critère,…> --acte <titre de l'acte>]
 *   --essai : rapporte ce qui serait retiré, sans rien réencoder ni écrire.
 *   --depuis-le-film : ajoute aussi, à ces critères déjà filmés, l'extrait des chapitres de l'acte donné (la preuve
 *     décisive, par exemple la transmission à un système externe simulé, quand le cas filmé ne la montre pas).
 */

import { execFileSync, spawnSync } from 'node:child_process';
import { existsSync, readFileSync, renameSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

import {
  chapitresDuCritere, dureeRetiree, filtreDeConservation, imagesVides, lireLesSilences, plagesAElaguer,
  plagesConservees, recompterLesTotaux,
} from './videos-ovh/elagage.mjs';

const ICI = dirname(fileURLToPath(import.meta.url));

function option(nom, defaut) {
  const rang = process.argv.indexOf(`--${nom}`);
  return rang > 0 && process.argv[rang + 1] !== undefined ? process.argv[rang + 1] : defaut;
}

const DOSSIER = option('dossier', '') && resolve(option('dossier', ''));
const REFERENCE = resolve(option('reference', join(ICI, 'videos-ovh/page-d-accueil.png')));
const ESSAI = process.argv.includes('--essai');
const DEPUIS_LE_FILM = option('depuis-le-film', '').split(',').filter(Boolean);
const ACTE = option('acte', null);

/** Analyse en vignettes grises : assez fin pour reconnaître une page, assez léger pour une heure et demie de vidéo. */
const LARGEUR = 64;
const HAUTEUR = 40;
const CADENCE = 5;
/** Sous ce niveau, la bande son est muette : la voix de synthèse est bien au-dessus. */
const SEUIL_DU_SILENCE = '-45dB';

/** Mêmes paramètres que le montage (`assembler-videos-ovh.mjs`) : la mise bout à bout reste sans réencodage. */
const H264 = ['-c:v', 'libx264', '-preset', 'veryfast', '-crf', '26', '-pix_fmt', 'yuv420p', '-r', '25'];
const AAC = ['-c:a', 'aac', '-b:a', '96k', '-ar', '44100', '-ac', '1'];

function ffmpeg(...argumentsDeLaCommande) {
  execFileSync('ffmpeg', ['-hide_banner', '-loglevel', 'error', '-y', ...argumentsDeLaCommande], { stdio: 'inherit' });
}

function duree(fichier) {
  const sortie = execFileSync('ffprobe', ['-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', fichier]);
  return Math.round(Number(sortie.toString().trim()) * 10) / 10;
}

function vignettes(fichier, filtre = `fps=${CADENCE},`) {
  const brut = execFileSync('ffmpeg', [
    '-v', 'error', '-i', fichier, '-vf', `${filtre}scale=${LARGEUR}:${HAUTEUR},format=gray`, '-f', 'rawvideo', '-',
  ], { maxBuffer: 1024 ** 3 });
  const taille = LARGEUR * HAUTEUR;
  return Array.from({ length: Math.floor(brut.length / taille) }, (_, rang) => brut.subarray(rang * taille, (rang + 1) * taille));
}

function silences(fichier) {
  // silencedetect écrit son rapport sur la sortie d'erreur.
  const { stderr: journal } = spawnSync('ffmpeg', [
    '-hide_banner', '-nostats', '-i', fichier, '-af', `silencedetect=n=${SEUIL_DU_SILENCE}:d=1.5`, '-vn', '-f', 'null', '-',
  ], { encoding: 'utf8', maxBuffer: 64 * 1024 ** 2 });
  return lireLesSilences(journal, duree(fichier));
}

function coupesDe(fichier, reference) {
  return plagesAElaguer({ vides: imagesVides(vignettes(fichier), reference), cadence: CADENCE, silences: silences(fichier) });
}

/** Réencode `fichier` sans les coupes, refait sa vignette, et rend sa nouvelle durée. */
function elaguer(fichier, coupes, vignette) {
  const provisoire = fichier.replace(/\.mp4$/, '.elague.mp4');
  ffmpeg('-i', fichier, '-filter_complex', filtreDeConservation(plagesConservees(coupes, duree(fichier))),
    '-map', '[v]', '-map', '[a]', ...H264, ...AAC, '-movflags', '+faststart', provisoire);
  renameSync(provisoire, fichier);
  if (vignette) ffmpeg('-ss', String(Math.min(2, duree(fichier) / 2)), '-i', fichier, '-frames:v', '1', '-q:v', '4', vignette);
  return duree(fichier);
}

function mettreBoutABout(fichiers, cible) {
  const liste = `${cible}.liste.txt`;
  writeFileSync(liste, fichiers.map((fichier) => `file '${fichier.replaceAll("'", "'\\''")}'`).join('\n'), 'utf8');
  ffmpeg('-f', 'concat', '-safe', '0', '-i', liste, '-c', 'copy', '-movflags', '+faststart', cible);
  execFileSync('rm', ['-f', liste]);
}

/** Élague les cas d'un critère; refait la vidéo du critère si l'un d'eux a changé. Rend les secondes retirées. */
function elaguerLeCritere(critere, reference) {
  const filmes = critere.cas.filter((cas) => cas.video);
  const avant = filmes.reduce((somme, cas) => somme + cas.video.duree, 0);
  if (critere.video && Math.abs(critere.video.duree - avant) > 1) {
    console.warn(`  ${critere.id} : la vidéo du critère (${critere.video.duree} s) n'est pas la somme de ses cas (${avant} s) — laissée telle quelle.`);
    return 0;
  }
  let retire = 0;
  for (const cas of filmes) {
    const fichier = join(DOSSIER, cas.video.mp4);
    const coupes = coupesDe(fichier, reference);
    if (coupes.length === 0) continue;
    retire += dureeRetiree(coupes);
    console.log(`  ${cas.id} : ${dureeRetiree(coupes)} s retirées (${coupes.map((c) => `${c.debut}–${c.fin}`).join(', ')})`);
    if (!ESSAI) cas.video = { ...cas.video, duree: elaguer(fichier, coupes, cas.video.poster && join(DOSSIER, cas.video.poster)) };
  }
  if (retire > 0 && !ESSAI && critere.video) {
    const cible = join(DOSSIER, critere.video.mp4);
    mettreBoutABout(filmes.map((cas) => join(DOSSIER, cas.video.mp4)), cible);
    critere.video = { ...critere.video, duree: duree(cible) };
  }
  return retire;
}

/** Le critère sans vidéo que le film démontre reçoit l'extrait de ses chapitres. */
function completerDepuisLeFilm(critere, film, reference, acte = null) {
  const dejaMontes = new Set(critere.cas.map((cas) => cas.id));
  const chapitres = chapitresDuCritere(film, critere.id, acte).filter((chapitre) => !dejaMontes.has(chapitre.id));
  const source = join(DOSSIER, film.mp4);
  if (chapitres.length === 0 || !existsSync(source)) return;
  console.log(`  ${critere.id} : extrait du film, ${chapitres.map((c) => `${c.id} (${c.debut}–${c.fin} s)`).join(', ')}`);
  if (ESSAI) return;
  const cas = chapitres.map((chapitre) => {
    const mp4 = `cas/${chapitre.id}.mp4`;
    const poster = `cas/${chapitre.id}.jpg`;
    const fichier = join(DOSSIER, mp4);
    ffmpeg('-ss', String(chapitre.debut), '-to', String(chapitre.fin), '-i', source, ...H264, ...AAC, '-movflags', '+faststart', fichier);
    const coupes = coupesDe(fichier, reference);
    const dureeDuCas = coupes.length > 0 ? elaguer(fichier, coupes, join(DOSSIER, poster)) : duree(fichier);
    if (coupes.length === 0) ffmpeg('-ss', String(Math.min(2, dureeDuCas / 2)), '-i', fichier, '-frames:v', '1', '-q:v', '4', join(DOSSIER, poster));
    return { id: chapitre.id, titre: `${chapitre.titre} (extrait du film de démonstration)`, resultat: 'reussi',
      description: chapitre.description, video: { mp4, poster, duree: dureeDuCas } };
  });
  const mp4 = `criteres/${critere.id}.mp4`;
  critere.cas = [...critere.cas, ...cas];
  const filmes = critere.cas.filter((un) => un.video);
  mettreBoutABout(filmes.map((un) => join(DOSSIER, un.video.mp4)), join(DOSSIER, mp4));
  critere.video = { mp4, poster: filmes[0].video.poster, duree: duree(join(DOSSIER, mp4)) };
}

function principal() {
  if (!DOSSIER || !existsSync(join(DOSSIER, 'manifeste.json'))) {
    console.error('Emploi : node outils/elaguer-videos-des-exigences.mjs --dossier <dossier contenant manifeste.json> [--essai]');
    process.exit(1);
  }
  const chemin = join(DOSSIER, 'manifeste.json');
  const manifeste = JSON.parse(readFileSync(chemin, 'utf8'));
  const [reference] = vignettes(REFERENCE, '');
  let retire = 0;
  for (const critere of manifeste.criteres) {
    process.stdout.write(`${critere.id}\n`);
    retire += elaguerLeCritere(critere, reference);
    if (!manifeste.film?.actes) continue;
    if (!critere.video) completerDepuisLeFilm(critere, manifeste.film, reference);
    else if (DEPUIS_LE_FILM.includes(critere.id)) completerDepuisLeFilm(critere, manifeste.film, reference, ACTE);
  }
  console.log(`${Math.round(retire)} s retirées au total${ESSAI ? ' (essai : rien n’a été écrit)' : ''}.`);
  if (ESSAI) return;
  manifeste.totaux = recompterLesTotaux(manifeste.criteres, manifeste.totaux);
  writeFileSync(chemin, `${JSON.stringify(manifeste, null, 2)}\n`, 'utf8');
}

principal();

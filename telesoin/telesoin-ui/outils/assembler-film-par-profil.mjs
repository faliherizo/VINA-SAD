#!/usr/bin/env node
/**
 * Monte le film par profil (US-628) à partir des prises de `playwright.tournage.config.ts`.
 *
 * Entrée : `e2e/resultats/demonstration/prises/<exécution>-<profil>-<surface>/{video.webm,journal.json}`.
 * Pour chaque diapositive, la dernière prise réussie est coupée à son carton-titre et reçoit sa narration (`say`, voix
 * Amélie), chaque phrase à l'instant noté au tournage. Rien n'est accéléré, aucun texte n'est ajouté au montage.
 *
 * Sortie (jamais versionnée) : `e2e/resultats/demonstration/film/` — `diapositives/<id>.{mp4,jpg}`,
 * `profils/<acte>-<profil>.mp4`, `film-complet.mp4` et `manifeste.json` (chapitres et description écrite).
 *
 * Emploi : node outils/assembler-film-par-profil.mjs [--partiel]
 * `--partiel` monte ce qui est tourné; sans lui, une diapositive absente ou un film de moins de 50 minutes est refusé.
 */
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

import {
  CADENCE, effacerLeRepere, formaterDuree, ordonnerLesActes, planifierLaDiapositive, refuserUnChangementDeVitesse, retenirLesPrises,
  situerLesDiapositives, trouverLesCartons,
} from './film-par-profil/montage.mjs';
import { verifierLaDureeDuFilm } from './videos-ovh/montage.mjs';

const RACINE = process.cwd();
const DONNEES = join(RACINE, 'e2e/demonstration/donnees');
const PRISES = join(RACINE, 'e2e/resultats/demonstration/prises');
const SORTIE = join(RACINE, 'e2e/resultats/demonstration/film');
const VOIX = 'Amélie';
const PARTIEL = process.argv.includes('--partiel');
const IMAGE = ['-c:v', 'libx264', '-preset', 'veryfast', '-crf', '23', '-pix_fmt', 'yuv420p', '-r', String(CADENCE)];
const SON = ['-c:a', 'aac', '-b:a', '96k', '-ar', '44100', '-ac', '1'];

const ffmpeg = (...args) => execFileSync('ffmpeg',
  ['-hide_banner', '-loglevel', 'error', '-y', ...refuserUnChangementDeVitesse(args)], { stdio: 'inherit' });
const dureeDe = (fichier) => Number(execFileSync('ffprobe',
  ['-v', 'error', '-show_entries', 'format=duration', '-of', 'default=noprint_wrappers=1:nokey=1', fichier]).toString().trim());
const empreinte = (...parts) => createHash('sha256').update(JSON.stringify(parts)).digest('hex').slice(0, 20);

function lireUnePrise(nom) {
  const video = join(PRISES, nom, 'video.webm');
  const couleurs = execFileSync('ffmpeg', ['-v', 'error', '-i', video, '-vf', `fps=${CADENCE},crop=16:16:8:8,scale=1:1`,
    '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'], { maxBuffer: 64 * 1024 * 1024 });
  const { diapositives } = JSON.parse(readFileSync(join(PRISES, nom, 'journal.json'), 'utf8'));
  return { video, diapositives: situerLesDiapositives(diapositives, trouverLesCartons(couleurs)) };
}

function lireLesPrises() {
  return readdirSync(PRISES).filter((nom) => existsSync(join(PRISES, nom, 'journal.json')))
    .map((nom) => ({ nom, le: statSync(join(PRISES, nom, 'journal.json')).mtimeMs }))
    .sort((un, autre) => un.le - autre.le)
    .flatMap(({ nom }) => {
      try {
        return [lireUnePrise(nom)];
      } catch (cause) {
        console.error(`prise écartée ${nom} : ${cause.message}`);
        return [];
      }
    });
}

function phraseDite(texte) {
  const fichier = join(SORTIE, '.travail', `${empreinte(VOIX, texte)}.aiff`);
  if (!existsSync(fichier)) execFileSync('say', ['-v', VOIX, '-o', fichier, texte]);
  return { fichier, duree: dureeDe(fichier) };
}

function monterUneDiapositive(une) {
  const cible = join(SORTIE, 'diapositives', `${une.id}.mp4`);
  const marque = join(SORTIE, '.travail', `${une.id}.empreinte`);
  const cle = empreinte(une, effacerLeRepere('0:v', 'net'));
  const voix = une.phrases.map((phrase) => phraseDite(phrase.texte));
  const { filmee, prolongation, total } = planifierLaDiapositive(une, voix.map(({ duree }) => duree));
  if (!existsSync(cible) || !existsSync(marque) || readFileSync(marque, 'utf8') !== cle) {
    const retards = une.phrases.map((phrase, rang) => `[${rang + 1}:a]adelay=${Math.round(phrase.debutMs)}:all=1[p${rang}]`);
    const melange = `${voix.map((_, rang) => `[p${rang}]`).join('')}amix=inputs=${voix.length}:normalize=0:duration=longest,apad[a]`;
    ffmpeg('-ss', une.debut.toFixed(3), '-t', filmee.toFixed(3), '-i', une.video, ...voix.flatMap(({ fichier }) => ['-i', fichier]),
      '-filter_complex', `${effacerLeRepere('0:v', 'net')};[net]fps=${CADENCE},scale=1280:800:force_original_aspect_ratio=decrease,`
        + `pad=1280:800:(ow-iw)/2:(oh-ih)/2:color=0x0b2f4a,tpad=stop_mode=clone:stop_duration=${prolongation.toFixed(3)}[v];`
        + `${retards.join(';')};${melange}`,
      '-map', '[v]', '-map', '[a]', '-t', total.toFixed(3), ...IMAGE, ...SON, '-movflags', '+faststart', cible);
    ffmpeg('-ss', String(Math.min(8, total / 2)), '-i', cible, '-frames:v', '1', '-q:v', '4', cible.replace('.mp4', '.jpg'));
    writeFileSync(marque, cle, 'utf8');
  }
  return dureeDe(cible);
}

function mettreBoutABout(fichiers, cible) {
  const liste = join(SORTIE, '.travail', 'liste.txt');
  writeFileSync(liste, fichiers.map((fichier) => `file '${fichier}'`).join('\n'), 'utf8');
  ffmpeg('-f', 'concat', '-safe', '0', '-i', liste, '-c', 'copy', '-movflags', '+faststart', cible);
}

function principal() {
  for (const dossier of ['diapositives', 'profils', '.travail']) mkdirSync(join(SORTIE, dossier), { recursive: true });
  const scenarios = readdirSync(DONNEES).filter((nom) => nom.startsWith('profil-')).map((fichier) => JSON.parse(readFileSync(join(DONNEES, fichier), 'utf8')));
  const retenues = retenirLesPrises(lireLesPrises());
  const absentes = scenarios.flatMap((un) => un.diapositives).map((une) => une.id).filter((id) => !retenues.has(id));
  if (absentes.length > 0) console.error(`${absentes.length} diapositive(s) sans prise réussie : ${absentes.join(', ')}`);
  if (absentes.length > 0 && !PARTIEL) process.exit(1);

  let debut = 0;
  const actes = ordonnerLesActes(scenarios).map((acte) => {
    const chapitres = acte.diapositives.filter((une) => retenues.has(une.id)).map((une) => {
      const prise = retenues.get(une.id);
      const duree = monterUneDiapositive(prise);
      const chapitre = { id: une.id, criteres: une.criteres, titre: une.titre, sujet: une.sujet, debut, duree,
        description: prise.phrases.map((phrase) => phrase.texte).join(' '), video: `diapositives/${une.id}.mp4` };
      debut += duree;
      return chapitre;
    });
    const video = `profils/${String(acte.numero).padStart(2, '0')}-${acte.profil}.mp4`;
    if (chapitres.length > 0) mettreBoutABout(chapitres.map((un) => join(SORTIE, un.video)), join(SORTIE, video));
    return { acte: acte.numero, profil: acte.profil, video, chapitres };
  }).filter((acte) => acte.chapitres.length > 0);
  if (!PARTIEL) verifierLaDureeDuFilm(debut);
  mettreBoutABout(actes.map((acte) => join(SORTIE, acte.video)), join(SORTIE, 'film-complet.mp4'));
  writeFileSync(join(SORTIE, 'manifeste.json'), `${JSON.stringify({
    genereLe: new Date().toISOString(), voix: 'Amélie (français du Canada)', duree: debut, dureeLisible: formaterDuree(debut),
    film: 'film-complet.mp4', actes, absentes,
  }, null, 2)}\n`, 'utf8');
  console.log(`${actes.reduce((somme, acte) => somme + acte.chapitres.length, 0)} diapositives montées — ${formaterDuree(debut)}.`);
}

principal();

#!/usr/bin/env node
/**
 * Assemble le film de démonstration à partir des segments enregistrés, et le commente à voix haute.
 *
 * Chaque segment produit sa propre vidéo et note ses chapitres avec l'instant *relatif à son
 * début*. L'assemblage les met bout à bout dans l'ordre de leurs noms, et décale les chapitres de
 * la durée cumulée des segments précédents. Écrits en absolu par les segments eux-mêmes, ces
 * horodatages seraient faux dès qu'un segment change de durée — et un horodatage faux ressemble à
 * un horodatage juste.
 *
 * La bande sonore est fabriquée ici, et non pendant les essais : la synthèse vocale est lente, et
 * la faire tourner au milieu d'un scénario allongerait chaque segment sans rien démontrer. Chaque
 * chapitre porte son commentaire dans le journal ; le montage le prononce et le place à la seconde
 * où le chapitre commence.
 *
 * Emploi : node e2e/demonstration/assembler.mjs   (après « npm run demonstration »)
 */

import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const RESULTATS = join(process.cwd(), 'e2e/resultats');
// Hors des fichiers servis et du dépôt (ADR-0147) : le film commenté n'est plus celui de la vitrine, qui montre
// les vidéos muettes des exigences fonctionnelles; il reste un support de présentation, produit à la demande.
const ASSETS = join(process.cwd(), 'e2e/resultats/film-commente');
const JOURNAL = join(RESULTATS, 'chapitres-bruts.jsonl');
const TRAVAIL = join(RESULTATS, 'assemblage');

/**
 * Voix du commentaire : français du Québec.
 *
 * <p>Ce n'est pas une préférence esthétique. Le film s'adresse à un établissement québécois et à ses
 * intervenantes ; une voix française de France s'entend comme un produit importé, et la première
 * impression compte davantage qu'on ne l'admet.
 */
const VOIX = process.env.TELESOIN_VOIX ?? 'Amélie';

if (!existsSync(JOURNAL)) {
  console.error(
    'Aucun chapitre enregistré. Lancez d’abord « npm run demonstration » — les segments écrivent\n'
      + `leur journal dans ${JOURNAL}.`,
  );
  process.exit(1);
}

/** Vidéos des segments, retrouvées par le préfixe numérique de leur fichier d'essai. */
const segments = readdirSync(RESULTATS)
  .filter((dossier) => /^\d\d-/.test(dossier))
  .map((dossier) => ({
    nom: dossier.slice(0, 2),
    video: join(RESULTATS, dossier, 'video.webm'),
  }))
  .filter((segment) => existsSync(segment.video))
  .sort((un, autre) => un.nom.localeCompare(autre.nom));

if (segments.length === 0) {
  console.error('Aucune vidéo de segment trouvée : les essais ont-ils été exécutés ?');
  process.exit(1);
}

/*
 * Un segment commenté mais sans image arrête le montage.
 *
 * Le filtre ci-dessus écartait sans rien dire les segments dont la vidéo manque. Le montage
 * réussissait alors, annonçait fièrement sa durée, et livrait un film amputé d'un huitième —
 * indiscernable d'un film complet pour qui ne compte pas les chapitres. C'est le pire des
 * comportements : une omission silencieuse dans le seul artefact que personne ne relit ligne à
 * ligne.
 */
const segmentsCommentes = new Set(
  readFileSync(JOURNAL, 'utf8')
    .split('\n')
    .filter(Boolean)
    .map((ligne) => JSON.parse(ligne).segment.slice(0, 2)),
);
const sansImage = [...segmentsCommentes]
  .filter((nom) => !segments.some((segment) => segment.nom === nom))
  .sort();

if (sansImage.length > 0) {
  console.error(
    `Segment(s) commenté(s) mais sans vidéo : ${sansImage.join(', ')}.\n` +
      "Le film serait amputé sans que rien ne le dise. Réenregistrez la totalité des segments en " +
      'une seule passe (« npx playwright test --project=demonstration ») : Playwright vide son ' +
      "répertoire de sortie à chaque exécution, relancer un seul segment efface les autres.",
  );
  process.exit(1);
}

console.log(`${segments.length} segment(s) à assembler :`);
segments.forEach((segment) => console.log(`  ${segment.nom}`));

rmSync(TRAVAIL, { recursive: true, force: true });
mkdirSync(TRAVAIL, { recursive: true });
mkdirSync(ASSETS, { recursive: true });

/*
 * Chaque segment est réencodé séparément avant d'être concaténé.
 *
 * La concaténation par flux exige des paramètres d'encodage identiques ; les vidéos de Playwright
 * ne le garantissent pas — leur cadence varie avec la charge de la machine. Réencoder d'abord évite
 * un film dont la seconde moitié se désynchronise sans qu'on comprenne pourquoi.
 */
const morceaux = segments.map((segment, rang) => {
  const sortie = join(TRAVAIL, `${String(rang).padStart(2, '0')}.mp4`);
  execFileSync('ffmpeg', [
    '-y', '-loglevel', 'error',
    '-i', segment.video,
    '-c:v', 'libx264', '-preset', 'slow', '-crf', '26',
    '-pix_fmt', 'yuv420p', '-r', '25', '-an',
    sortie,
  ]);
  return { ...segment, fichier: sortie, duree: dureeDe(sortie) };
});

const liste = join(TRAVAIL, 'liste.txt');
writeFileSync(liste, morceaux.map((m) => `file '${m.fichier}'`).join('\n'), 'utf8');

const filmMuet = join(TRAVAIL, 'muet.mp4');
execFileSync('ffmpeg', [
  '-y', '-loglevel', 'error',
  '-f', 'concat', '-safe', '0', '-i', liste,
  '-c', 'copy', '-movflags', '+faststart',
  filmMuet,
]);

const film = join(ASSETS, 'demonstration.mp4');

// ------------------------------------------------------------------- Chapitres absolus
const decalages = new Map();
let cumul = 0;
for (const morceau of morceaux) {
  decalages.set(morceau.nom, cumul);
  cumul += morceau.duree;
}

const chapitres = readFileSync(JOURNAL, 'utf8')
  .split('\n')
  .filter((ligne) => ligne.trim().length > 0)
  .map((ligne) => JSON.parse(ligne))
  .filter((chapitre) => decalages.has(chapitre.segment.slice(0, 2)))
  .map((chapitre) => ({
    seconde: Math.round((decalages.get(chapitre.segment.slice(0, 2)) + chapitre.seconde) * 10) / 10,
    titre: chapitre.titre,
    narration: chapitre.narration ?? chapitre.titre,
  }))
  .sort((un, autre) => un.seconde - autre.seconde);

writeFileSync(join(ASSETS, 'chapitres.json'), `${JSON.stringify(chapitres, null, 2)}\n`, 'utf8');

// ------------------------------------------------------------------- Bande sonore
const bande = fabriquerLaNarration(chapitres, cumul);

if (bande) {
  execFileSync('ffmpeg', [
    '-y', '-loglevel', 'error',
    '-i', filmMuet, '-i', bande,
    '-map', '0:v:0', '-map', '1:a:0',
    '-c:v', 'copy', '-c:a', 'aac', '-b:a', '128k',
    '-shortest', '-movflags', '+faststart',
    film,
  ]);
} else {
  // Sans synthèse vocale disponible, le film reste muet plutôt que de ne pas être produit.
  execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-i', filmMuet, '-c', 'copy', film]);
}

// Affiche : prise quelques secondes après le début, pour éviter une page encore blanche.
execFileSync('ffmpeg', [
  '-y', '-loglevel', 'error',
  '-ss', '4', '-i', film, '-frames:v', '1',
  join(ASSETS, 'affiche-demonstration.png'),
]);

console.log(`\nFilm assemblé : ${film}`);
console.log(`Durée : ${Math.round(cumul)} s · ${chapitres.length} chapitres`);
console.log(bande ? 'Bande sonore : commentaire parlé, voix québécoise.' : 'Bande sonore : aucune.');

/**
 * Fabrique la bande sonore : un commentaire parlé par chapitre, placé à sa seconde.
 *
 * <p>La voix est celle de la synthèse du système, en français du Québec — c'est la langue des
 * personnes à qui ce film s'adresse, et une voix française de France s'entend comme un produit
 * importé. Aucun service tiers n'est appelé : le film se fabrique hors ligne, sans qu'aucune phrase
 * du commentaire ne sorte de la machine.
 *
 * <p>Le silence entre deux commentaires est calculé à partir des horodatages des chapitres, non
 * supposé : la piste est construite bout à bout, silence puis parole, et sa durée totale suit celle
 * du film. Un commentaire plus long que l'intervalle disponible est signalé — c'est le signe que la
 * pause du scénario doit être allongée, pas que le montage doit couper la phrase.
 */
function fabriquerLaNarration(chapitres, dureeDuFilm) {
  const parlables = chapitres.filter((chapitre) => (chapitre.narration ?? '').trim().length > 0);
  if (parlables.length === 0) {
    return null;
  }

  const dossier = join(TRAVAIL, 'voix');
  mkdirSync(dossier, { recursive: true });

  const clips = [];
  for (const [rang, chapitre] of parlables.entries()) {
    const aiff = join(dossier, `${String(rang).padStart(3, '0')}.aiff`);
    const wav = join(dossier, `${String(rang).padStart(3, '0')}.wav`);
    try {
      execFileSync('say', ['-v', VOIX, '-o', aiff, '--', chapitre.narration]);
    } catch {
      console.warn(
        `Synthèse vocale indisponible (voix « ${VOIX} ») : le film sera muet.`,
      );
      return null;
    }
    execFileSync('ffmpeg', [
      '-y', '-loglevel', 'error', '-i', aiff,
      '-ar', '44100', '-ac', '2', wav,
    ]);
    clips.push({ debut: chapitre.seconde, fichier: wav, duree: dureeDe(wav) });
  }

  const morceauxSonores = [];
  let position = 0;
  let debordements = 0;

  for (const clip of clips) {
    const silence = clip.debut - position;
    if (silence > 0.05) {
      const blanc = join(dossier, `silence-${morceauxSonores.length}.wav`);
      execFileSync('ffmpeg', [
        '-y', '-loglevel', 'error',
        '-f', 'lavfi', '-i', 'anullsrc=channel_layout=stereo:sample_rate=44100',
        '-t', silence.toFixed(3), blanc,
      ]);
      morceauxSonores.push(blanc);
      position = clip.debut;
    } else if (silence < -0.35) {
      // Le commentaire précédent déborde sur celui-ci : la voix reste intelligible, mais le
      // scénario mériterait une pause plus longue à cet endroit.
      debordements += 1;
    }
    morceauxSonores.push(clip.fichier);
    position += clip.duree;
  }

  if (position < dureeDuFilm) {
    const queue = join(dossier, 'silence-final.wav');
    execFileSync('ffmpeg', [
      '-y', '-loglevel', 'error',
      '-f', 'lavfi', '-i', 'anullsrc=channel_layout=stereo:sample_rate=44100',
      '-t', (dureeDuFilm - position).toFixed(3), queue,
    ]);
    morceauxSonores.push(queue);
  }

  const listeSonore = join(dossier, 'liste.txt');
  writeFileSync(
    listeSonore,
    morceauxSonores.map((fichier) => `file '${fichier}'`).join('\n'),
    'utf8',
  );

  const bande = join(TRAVAIL, 'narration.wav');
  execFileSync('ffmpeg', [
    '-y', '-loglevel', 'error',
    '-f', 'concat', '-safe', '0', '-i', listeSonore,
    '-c', 'copy', bande,
  ]);

  ecrireLesSousTitres(clips, parlables);

  console.log(`\n${clips.length} commentaire(s) prononcé(s) — voix « ${VOIX} ».`);
  if (debordements > 0) {
    console.warn(
      `${debordements} commentaire(s) débordent sur l'étape suivante : allongez la pause de ces\n`
        + 'étapes dans les segments, plutôt que de raccourcir le texte.',
    );
  }
  return bande;
}

/**
 * Écrit les sous-titres du commentaire, au format WebVTT.
 *
 * <p>Ce n'est pas un supplément : dès qu'un film porte de la parole, le critère 1.2.2 de la WCAG
 * exige qu'elle soit sous-titrée. Ajouter une voix sans sous-titres rendrait la démonstration moins
 * accessible qu'elle ne l'était muette — l'inverse de ce qu'on cherchait.
 *
 * <p>Les temps viennent des clips réellement prononcés, non d'une estimation : un sous-titre qui
 * anticipe ou traîne d'une seconde se remarque autant qu'une faute de frappe.
 */
function ecrireLesSousTitres(clips, chapitres) {
  const lignes = ['WEBVTT', '', 'NOTE Commentaire de la démonstration VINA TÉLÉSOIN.', ''];

  clips.forEach((clip, rang) => {
    const debut = clip.debut;
    const fin = clip.debut + clip.duree;
    lignes.push(`${rang + 1}`);
    lignes.push(`${horodatage(debut)} --> ${horodatage(fin)}`);
    // Coupé en deux lignes au plus : un pavé de six lignes recouvre l'image qu'il commente.
    lignes.push(...decouper(chapitres[rang].narration));
    lignes.push('');
  });

  writeFileSync(join(ASSETS, 'demonstration.vtt'), `${lignes.join('\n')}\n`, 'utf8');
}

/** « 00:01:23.400 » — la forme qu'attend WebVTT, à la milliseconde. */
function horodatage(secondes) {
  const heures = Math.floor(secondes / 3600);
  const minutes = Math.floor((secondes % 3600) / 60);
  const reste = secondes % 60;
  return `${String(heures).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:`
    + `${reste.toFixed(3).padStart(6, '0')}`;
}

/**
 * Découpe un commentaire en morceaux lisibles.
 *
 * <p>Deux lignes d'environ quarante caractères : au-delà, le pavé de sous-titres mange le tiers bas
 * de l'image, c'est-à-dire précisément ce que le commentaire décrit. Les morceaux se succèdent dans
 * la même réplique plutôt que de défiler, la voix les lisant d'un trait.
 */
function decouper(texte) {
  const mots = texte.split(/\s+/);
  const lignes = [];
  let courante = '';
  for (const mot of mots) {
    if ((courante + ' ' + mot).trim().length > 42 && courante.length > 0) {
      lignes.push(courante.trim());
      courante = mot;
    } else {
      courante = `${courante} ${mot}`;
    }
  }
  if (courante.trim().length > 0) {
    lignes.push(courante.trim());
  }
  return lignes;
}

/** Durée d'un fichier, en secondes, telle que ffprobe la lit. */
function dureeDe(fichier) {
  const sortie = execFileSync('ffprobe', [
    '-v', 'error',
    '-show_entries', 'format=duration',
    '-of', 'default=noprint_wrappers=1:nokey=1',
    fichier,
  ], { encoding: 'utf8' });
  return Number.parseFloat(sortie.trim());
}

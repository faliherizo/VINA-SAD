#!/usr/bin/env node
/**
 * Prépare la publication de la vitrine avec le film par profil (US-628) : les vidéos des exigences de la campagne OVH
 * (`src/assets/videos-ovh` : cas et critères) restent, le film complet devient la démonstration par profil
 * (`e2e/resultats/demonstration/film`), décrite acte par acte à côté de lui (WCAG 1.2.1).
 *
 *   node outils/vitrine-du-film-par-profil.mjs <dossier de sortie>
 *   puis : TELESOIN_VIDEOS_SOURCE=<dossier de sortie> deploiement/ovh/deposer-les-videos.sh <hôte> <racine>
 *
 * Les cas et les critères sont liés en dur, pas copiés : la sortie ne double pas les gigaoctets de la campagne.
 */
import { execFileSync } from 'node:child_process';
import { existsSync, linkSync, mkdirSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const RACINE = join(dirname(fileURLToPath(import.meta.url)), '..');
const CAMPAGNE = join(RACINE, 'src/assets/videos-ovh');
const FILM = join(RACINE, 'e2e/resultats/demonstration/film');

/** Le nom que la vitrine donne à chaque profil; un profil inconnu garde son nom de dossier, lisiblement. */
const TITRES_DES_PROFILS = {
  'super-administration': 'Super-administration de la plateforme',
  administration: "Administration de l'établissement",
  'accueil-et-inscription': 'Accueil et inscription',
  'pilotage-clinique': 'Pilotage clinique',
  intervenante: 'Intervenante (infirmière)',
  partenaire: 'Partenaire du réseau',
  usager: 'Usager — portail web et application mobile',
  'proche-aidant': 'Proche aidant',
  'milieu-de-vie': 'Personnel de milieu de vie (résidence)',
  parc: "Parc d'appareils",
  isolation: 'Isolation entre établissements',
  'systèmes-externes': 'Systèmes externes simulés',
  'application-installee': 'Application mobile installée',
  'sécurité-et-ia': 'Sécurité du compte, VINA Time et IA',
};

export function titreDuProfil(profil) {
  const cle = profil.toLowerCase().replaceAll(' ', '-');
  if (TITRES_DES_PROFILS[cle]) return TITRES_DES_PROFILS[cle];
  const lisible = profil.replaceAll('-', ' ');
  return lisible.charAt(0).toUpperCase() + lisible.slice(1);
}

/**
 * Le manifeste de la vitrine, dont le film devient celui par profil : chaque acte commence où finit le précédent,
 * chaque diapositive est située depuis le début du film. `dureesDesActes` suit l'ordre de `film.actes`.
 */
export function manifesteDeLaVitrine(campagne, film, dureesDesActes) {
  if (dureesDesActes.length !== film.actes.length) throw new Error('une durée par acte est attendue');
  let debut = 0;
  const actes = film.actes.map((acte, rang) => {
    const ouverture = debut;
    debut += dureesDesActes[rang];
    return {
      titre: titreDuProfil(acte.profil),
      debut: arrondi(ouverture),
      chapitres: acte.chapitres.map((chapitre) => ({
        id: chapitre.id, titre: chapitre.titre, criteres: chapitre.criteres,
        debut: arrondi(ouverture + chapitre.debut), description: chapitre.description,
      })),
    };
  });
  const duree = arrondi(film.duree);
  return {
    ...campagne,
    totaux: { ...campagne.totaux, dureeDuFilm: duree },
    film: { mp4: 'film/film-complet.mp4', poster: 'film/film-complet.jpg', duree, actes },
  };
}

const arrondi = (secondes) => Math.round(secondes * 10) / 10;

const dureeDe = (fichier) => Number(execFileSync('ffprobe',
  ['-v', 'error', '-show_entries', 'format=duration', '-of', 'default=noprint_wrappers=1:nokey=1', fichier]).toString().trim());

function lierLeDossier(source, cible) {
  mkdirSync(cible, { recursive: true });
  for (const nom of readdirSync(source)) {
    if (!nom.startsWith('.')) linkSync(join(source, nom), join(cible, nom));
  }
}

function principal(sortie) {
  for (const attendu of [join(CAMPAGNE, 'manifeste.json'), join(FILM, 'manifeste.json'), join(FILM, 'film-complet.mp4')]) {
    if (!existsSync(attendu)) throw new Error(`absent : ${attendu}`);
  }
  const campagne = JSON.parse(readFileSync(join(CAMPAGNE, 'manifeste.json'), 'utf8'));
  const film = JSON.parse(readFileSync(join(FILM, 'manifeste.json'), 'utf8'));
  if (film.absentes?.length) throw new Error(`diapositives absentes du film : ${film.absentes.join(', ')}`);
  const durees = film.actes.map((acte) => dureeDe(join(FILM, acte.video)));

  rmSync(sortie, { recursive: true, force: true });
  lierLeDossier(join(CAMPAGNE, 'cas'), join(sortie, 'cas'));
  lierLeDossier(join(CAMPAGNE, 'criteres'), join(sortie, 'criteres'));
  mkdirSync(join(sortie, 'film'), { recursive: true });
  linkSync(join(FILM, 'film-complet.mp4'), join(sortie, 'film', 'film-complet.mp4'));
  // La vignette : une image du premier acte, passé son carton-titre.
  execFileSync('ffmpeg', ['-hide_banner', '-loglevel', 'error', '-y', '-ss', '8', '-i', join(FILM, 'film-complet.mp4'),
    '-frames:v', '1', '-q:v', '4', join(sortie, 'film', 'film-complet.jpg')]);
  const manifeste = manifesteDeLaVitrine(campagne, film, durees);
  writeFileSync(join(sortie, 'manifeste.json'), `${JSON.stringify(manifeste, null, 2)}\n`);
  const chapitres = manifeste.film.actes.reduce((somme, acte) => somme + acte.chapitres.length, 0);
  console.log(`${manifeste.film.actes.length} actes, ${chapitres} diapositives, ${Math.round(manifeste.film.duree / 60)} min — ${sortie}`);
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  if (!process.argv[2]) {
    console.error('Usage : node outils/vitrine-du-film-par-profil.mjs <dossier de sortie>');
    process.exit(64);
  }
  principal(process.argv[2]);
}

#!/usr/bin/env node
/**
 * Porte de couverture des tests unitaires de l'interface.
 *
 * Ce qu'elle mesure : la logique d'interface sans rendu propre — habilitations, gardes de
 * navigation, file de messages, intercepteurs. C'est là qu'un défaut échappe à un test de bout en
 * bout : un rôle mal évalué produit un écran qui *paraît* correct, et le refus n'apparaît qu'à
 * l'enregistrement.
 *
 * Ce qu'elle ne mesure pas : les écrans, vérifiés par les suites Playwright — rendu, navigation,
 * accessibilité axe-core dans chaque état, absence de chevauchement aux quatre largeurs de
 * référence. Les instrumenter ici les vérifierait deux fois, et moins bien.
 *
 * Le contrôle vit dans un script plutôt que dans karma.conf.js parce qu'une configuration Karma
 * fournie remplace celle du constructeur Angular au lieu de la compléter, et fait perdre
 * l'enregistrement de Jasmine.
 */
import { readFileSync, existsSync, readdirSync, statSync } from 'node:fs';
import { resolve, dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

import ts from 'typescript';

const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const LCOV = resolve(RACINE, 'coverage/telesoin-ui/lcov.info');
/** Un plancher par compteur, juste sous la mesure du moment : cliquet, il ne redescend pas. */
const PLANCHERS = { lignes: 99, branches: 94, fonctions: 99 };

/**
 * Plancher de lignes de chaque fichier instrumenté, pris isolément (porte « par classe »).
 *
 * <p>L'agrégé dit si le projet est éprouvé, celui-ci s'il l'est uniformément : à 98,8 % d'agrégé, la
 * chronologie du dossier était à 75 %. Un composant qu'un essai n'instrumente qu'en partie y entre
 * comme les autres : commencer à l'éprouver oblige à finir.
 */
const PLANCHER_PAR_FICHIER = 96;

/**
 * Part de la logique sans rendu qui doit être instrumentée : toute, hors exclusions nommées.
 *
 * <p>Sans ce second seuil, le premier ne veut rien dire. La porte a longtemps annoncé « 94,4 % —
 * plancher respecté » alors qu'elle mesurait <strong>sept fichiers sur quarante-six</strong> : un
 * pourcentage élevé sur un échantillon minuscule est ce à quoi ressemble une porte qui ne garde rien.
 */
const PART_MINIMALE = 100;

/** Fichiers sans code à l'exécution : la compilation n'en laisse rien. Le motif est vérifié, non cru. */
const TYPES_SEULS = new Set([
  // Une interface : le contrat d'un écran dont la saisie se protège.
  'src/app/noyau/saisie-protegee.ts',
]);

/** Fichiers écartés de la mesure, un par un, avec leur motif. Jamais par paquet. */
const EXCLUS = new Set([
  // Table de routes déclarative : ses seules fonctions sont les chargements différés, « import() » d'un
  // écran. Les appeler ici évaluerait chaque écran de l'application sans rien en vérifier; les scénarios
  // Playwright ouvrent chaque route. Ce que la table décide — la garde de chaque écran — est éprouvé par
  // app.config.spec.ts.
  'src/app/app.routes.ts',
]);

if (!existsSync(LCOV)) {
  console.error(
    `Aucun rapport de couverture à ${LCOV}.\n` +
      'Lancez « npm run test:couverture », qui produit le rapport avant de le contrôler.',
  );
  process.exit(1);
}

const lcov = readFileSync(LCOV, 'utf8');
const COMPTEURS = { LH: ['lignes', 0], LF: ['lignes', 1], BRH: ['branches', 0], BRF: ['branches', 1],
  FNH: ['fonctions', 0], FNF: ['fonctions', 1] };

/** Les compteurs d'un bloc LCOV, celui d'un fichier. */
function lireLeBloc(bloc) {
  const fichier = { nom: '', lignes: [0, 0], branches: [0, 0], fonctions: [0, 0] };
  for (const ligne of bloc.split('\n')) {
    const separateur = ligne.indexOf(':');
    const cle = ligne.slice(0, separateur);
    const valeur = ligne.slice(separateur + 1).trim();
    if (cle === 'SF') fichier.nom = valeur;
    else if (cle in COMPTEURS) fichier[COMPTEURS[cle][0]][COMPTEURS[cle][1]] = Number(valeur);
  }
  return fichier;
}

// Un compteur à zéro signifie « rien de ce genre dans le code instrumenté » (un fichier sans branche,
// par exemple) : le compter comme 0 % ferait échouer la porte sur du code sans défaut.
const tauxDe = ([couvert, total]) => (total === 0 ? 100 : (100 * couvert) / total);

const mesures = lcov.split('end_of_record').map(lireLeBloc)
  .filter((fichier) => fichier.nom !== '' && !EXCLUS.has(fichier.nom));
const totaux = { lignes: [0, 0], branches: [0, 0], fonctions: [0, 0] };
for (const fichier of mesures) {
  for (const compteur of Object.keys(totaux)) {
    totaux[compteur][0] += fichier[compteur][0];
    totaux[compteur][1] += fichier[compteur][1];
  }
}

/**
 * Fichiers de logique sans rendu — le dénominateur honnête.
 *
 * <p>Les composants sont exclus, et le motif tient : leur rendu, leur navigation, leur
 * accessibilité et leur mise en page sont éprouvés par les suites Playwright, dans chaque état et
 * à quatre largeurs. Les instrumenter ici les vérifierait deux fois, et moins bien.
 *
 * <p>Ce qui ne tient pas, en revanche, est d'exclure les <em>services</em> au même titre : leurs
 * chemins d'erreur ne sont parcourus par un scénario de bout en bout que par accident.
 */
function logiqueSansRendu(repertoire) {
  return readdirSync(repertoire).flatMap((entree) => {
    const chemin = join(repertoire, entree);
    if (statSync(chemin).isDirectory()) return logiqueSansRendu(chemin);
    if (!chemin.endsWith('.ts') || chemin.endsWith('.spec.ts')) return [];
    return readFileSync(chemin, 'utf8').includes('@Component')
      ? []
      : [relative(RACINE, chemin)];
  });
}

const tousLesFichiers = logiqueSansRendu(resolve(RACINE, 'src/app'));
const attendus = tousLesFichiers.filter((fichier) => !EXCLUS.has(fichier) && !TYPES_SEULS.has(fichier));
const instrumentes = new Set(mesures.map((fichier) => fichier.nom));
const manquants = attendus.filter((fichier) => !instrumentes.has(fichier));
const part = (100 * (attendus.length - manquants.length)) / attendus.length;
const fautifs = mesures.filter((fichier) => tauxDe(fichier.lignes) < PLANCHER_PAR_FICHIER)
  .sort((a, b) => tauxDe(a.lignes) - tauxDe(b.lignes));

/** Les exclusions qui ne tiennent plus : fichier disparu, ou « types seuls » qui ont reçu du code. */
function exclusionsPerimees() {
  const disparus = [...EXCLUS, ...TYPES_SEULS].filter((fichier) => !tousLesFichiers.includes(fichier))
    .map((fichier) => `${fichier} : n'existe plus`);
  const avecDuCode = [...TYPES_SEULS].filter((fichier) => tousLesFichiers.includes(fichier))
    .filter((fichier) => ts.transpileModule(readFileSync(resolve(RACINE, fichier), 'utf8'),
      { compilerOptions: { target: 'ES2022', module: 'ESNext', removeComments: true } })
      .outputText.replace('export {};', '').trim() !== '')
    .map((fichier) => `${fichier} : contient maintenant du code`);
  return [...disparus, ...avecDuCode];
}

let echec = false;
function refuser(titre, lignes) {
  echec = true;
  console.error(`\n${titre}`);
  for (const ligne of lignes) console.error(`  ${ligne}`);
}

console.log('Couverture unitaire de l’interface — planchers : lignes %d %, branches %d %, fonctions %d %\n',
  PLANCHERS.lignes, PLANCHERS.branches, PLANCHERS.fonctions);
for (const [nom, compteur] of Object.entries(totaux)) {
  const taux = tauxDe(compteur);
  const verdict = taux >= PLANCHERS[nom] ? '✓' : '✗';
  if (taux < PLANCHERS[nom]) echec = true;
  console.log(`  ${verdict} ${nom.padEnd(10)} ${taux.toFixed(2).padStart(6)} %   (${compteur.join('/')})`);
}
console.log(`\n  ${part >= PART_MINIMALE ? '✓' : '✗'} instrumenté ${part.toFixed(1).padStart(5)} %   ` +
  `(${attendus.length - manquants.length}/${attendus.length} fichiers de logique sans rendu, ` +
  `${EXCLUS.size + TYPES_SEULS.size} exclus nommément)`);
console.log(`  ${fautifs.length === 0 ? '✓' : '✗'} par fichier         ` +
  `(${mesures.length - fautifs.length}/${mesures.length} à ${PLANCHER_PAR_FICHIER} % de lignes ou plus)`);

if (part < PART_MINIMALE) {
  refuser(`Fichiers de logique sans rendu qu'aucun essai n'exerce :`, manquants);
}
if (fautifs.length > 0) {
  refuser(`Fichiers sous ${PLANCHER_PAR_FICHIER} % de lignes :`, fautifs.map((fichier) =>
    `${tauxDe(fichier.lignes).toFixed(1).padStart(5)} %  ${fichier.nom} (${fichier.lignes.join('/')})`));
}
const perimees = exclusionsPerimees();
if (perimees.length > 0) {
  refuser('Exclusions à revoir :', perimees);
}

if (echec) {
  console.error(`\nLa couverture unitaire de l’interface ne satisfait pas la porte.`);
  process.exit(1);
}
console.log('\nPlanchers, part instrumentée et couverture par fichier respectés.');

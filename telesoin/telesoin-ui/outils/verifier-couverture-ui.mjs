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

const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const LCOV = resolve(RACINE, 'coverage/telesoin-ui/lcov.info');
/** Un plancher par compteur, juste sous la mesure du moment : cliquet, il ne redescend pas. */
const PLANCHERS = { lignes: 98, branches: 92, fonctions: 98 };

/**
 * Part minimale de la logique sans rendu qui doit être instrumentée.
 *
 * <p>Sans ce second seuil, le premier ne veut rien dire. La porte a longtemps annoncé « 94,4 % —
 * plancher respecté » alors qu'elle mesurait <strong>sept fichiers sur quarante-six</strong> :
 * le taux était exact, et l'énoncé trompeur. Un pourcentage élevé sur un échantillon minuscule est
 * exactement ce à quoi ressemble une porte qui ne garde rien.
 *
 * <p>Cliquet, comme la couverture elle-même : il ne redescend pas. Écrire un essai pour un service
 * qui n'en avait pas fait monter cette part ; en supprimer un la fait échouer.
 */
const PART_MINIMALE = 35;

if (!existsSync(LCOV)) {
  console.error(
    `Aucun rapport de couverture à ${LCOV}.\n` +
      'Lancez « npm run test:couverture », qui produit le rapport avant de le contrôler.',
  );
  process.exit(1);
}

const lcov = readFileSync(LCOV, 'utf8');
const totaux = { lignes: [0, 0], branches: [0, 0], fonctions: [0, 0] };

for (const ligne of lcov.split('\n')) {
  const [cle, valeur] = ligne.split(':');
  const nombre = Number(valeur);
  if (cle === 'LF') totaux.lignes[1] += nombre;
  else if (cle === 'LH') totaux.lignes[0] += nombre;
  else if (cle === 'BRF') totaux.branches[1] += nombre;
  else if (cle === 'BRH') totaux.branches[0] += nombre;
  else if (cle === 'FNF') totaux.fonctions[1] += nombre;
  else if (cle === 'FNH') totaux.fonctions[0] += nombre;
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

const attendus = logiqueSansRendu(resolve(RACINE, 'src/app'));
const instrumentes = new Set(
  lcov.split('\n').filter((ligne) => ligne.startsWith('SF:')).map((ligne) => ligne.slice(3).trim()),
);
const couverts = attendus.filter((fichier) => instrumentes.has(fichier));
const part = (100 * couverts.length) / attendus.length;

let echec = false;
console.log('Couverture unitaire de l’interface — planchers : lignes %d %, branches %d %, fonctions %d %\n',
  PLANCHERS.lignes, PLANCHERS.branches, PLANCHERS.fonctions);
for (const [nom, [couvert, total]] of Object.entries(totaux)) {
  // Un compteur à zéro signifie « rien de ce genre dans le code instrumenté » (un fichier sans
  // branche, par exemple) : le compter comme 0 % ferait échouer la porte sur du code sans défaut.
  const taux = total === 0 ? 100 : (100 * couvert) / total;
  const verdict = taux >= PLANCHERS[nom] ? '✓' : '✗';
  if (taux < PLANCHERS[nom]) echec = true;
  console.log(`  ${verdict} ${nom.padEnd(10)} ${taux.toFixed(2).padStart(6)} %   (${couvert}/${total})`);
}

const verdictPart = part >= PART_MINIMALE ? '✓' : '✗';
console.log(
  `\n  ${verdictPart} instrumenté ${part.toFixed(1).padStart(5)} %   ` +
    `(${couverts.length}/${attendus.length} fichiers de logique sans rendu)`,
);

if (part < PART_MINIMALE) {
  const manquants = attendus.filter((fichier) => !instrumentes.has(fichier));
  console.error(
    `\nSeuls ${couverts.length} des ${attendus.length} fichiers de logique sans rendu sont ` +
      `instrumentés, pour un plancher de ${PART_MINIMALE} %.\n` +
      'Un taux élevé mesuré sur un échantillon minuscule est ce à quoi ressemble une porte qui ne ' +
      'garde rien.\n\nNon instrumentés :',
  );
  for (const fichier of manquants) console.error(`  ${fichier}`);
  echec = true;
}

if (echec) {
  console.error(`\nLa couverture unitaire de l’interface ne satisfait pas la porte.`);
  process.exit(1);
}
console.log('\nPlancher et part instrumentée respectés.');

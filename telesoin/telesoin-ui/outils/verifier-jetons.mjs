#!/usr/bin/env node
/**
 * Aucun jeton de conception invoqué sans être défini.
 *
 * Un `var(--ts-espace-m)` dont le jeton n'existe pas ne casse rien de visible : la déclaration est
 * simplement ignorée. L'écran perd sa marge, son espacement ou son rayon, et paraît « mal fichu »
 * sans qu'aucune erreur ne soit levée, ni à la compilation, ni à l'exécution. C'est exactement ce
 * qui était arrivé à l'écran « Lectures à relire » : cent quarante-quatre invocations mortes,
 * réparties sur seize fichiers, parce que deux vocabulaires coexistaient — l'espacement numéroté
 * (`--ts-espace-4`) et un `xs/s/m/l` qui n'a jamais existé.
 *
 * Le contrôle est ici, et non dans un balayage visuel : un écran sans marge tient dans sa fenêtre
 * et ne recouvre rien : il passe donc les vérifications de mise en page.
 */
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

const RACINE = 'src';
const JETONS = 'src/styles';

function fichiers(depuis, extensions) {
  return readdirSync(depuis, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(depuis, entree.name);
    if (entree.isDirectory()) return fichiers(chemin, extensions);
    return extensions.some((extension) => entree.name.endsWith(extension)) ? [chemin] : [];
  });
}

const definis = new Set();
for (const fichier of fichiers(JETONS, ['.css'])) {
  for (const [, nom] of readFileSync(fichier, 'utf8').matchAll(/(--ts-[\w-]+)\s*:/g)) {
    definis.add(nom);
  }
}

const orphelins = new Map();
for (const fichier of fichiers(RACINE, ['.css', '.ts'])) {
  for (const [, nom] of readFileSync(fichier, 'utf8').matchAll(/var\((--ts-[\w-]+)/g)) {
    if (!definis.has(nom)) {
      orphelins.set(nom, [...(orphelins.get(nom) ?? []), relative(RACINE, fichier)]);
    }
  }
}

console.log(`${definis.size} jeton(s) défini(s) dans ${JETONS}.`);

if (orphelins.size === 0) {
  console.log('\nAucun jeton invoqué sans être défini.');
  process.exit(0);
}

console.error(`\n${orphelins.size} jeton(s) invoqué(s) mais jamais défini(s) :\n`);
for (const [nom, ou] of [...orphelins].sort()) {
  console.error(`  ${nom}`);
  for (const fichier of [...new Set(ou)].sort()) {
    console.error(`      ${fichier}`);
  }
}
console.error(
  "\nCes déclarations sont ignorées en silence : l'écran perd sa marge sans qu'aucune erreur " +
    'ne le dise. Corrigez le nom, ou ajoutez le jeton à src/styles/jetons.css.',
);
process.exit(1);

#!/usr/bin/env node
/**
 * Aucune classe du système de conception employée sans être définie.
 *
 * Le pendant de `verifier-jetons` pour les classes. Une classe `ts-…` inconnue ne casse rien de
 * visible non plus : le navigateur ne signale pas une règle qui n'existe pas, et l'élément reste à
 * l'écran, simplement dépourvu de tout ce que la classe aurait dû lui donner.
 *
 * C'est ce qui était arrivé à l'écran « Horaire des rappels » : ses cinq champs portaient
 * `ts-champ__saisie`, une classe qui n'a jamais existé — la bonne est `ts-champ__controle`. Le
 * formulaire paraissait correct, mais ses contrôles n'avaient ni bordure, ni fond, ni hauteur
 * minimale. Le défaut n'a été révélé que par un `select` mesuré à 22 px, sous le minimum de
 * 24 px exigé par le critère 2.5.8 de la WCAG 2.2 — et il ne l'a été que parce que la hauteur
 * dépendait alors des métriques de la police, donc du hasard du chargement.
 *
 * Une cible de 24 px doit être une règle écrite, jamais un accident de rendu.
 */
import { readFileSync, readdirSync } from 'node:fs';
import { join, relative } from 'node:path';

const RACINE = 'src';
const STYLES = 'src/styles';

function fichiers(depuis, extensions) {
  return readdirSync(depuis, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(depuis, entree.name);
    if (entree.isDirectory()) return fichiers(chemin, extensions);
    return extensions.some((extension) => entree.name.endsWith(extension)) ? [chemin] : [];
  });
}

/*
 * Les classes définies viennent des feuilles globales *et* des styles de composants : une classe
 * `ts-…` déclarée dans le composant qui l'emploie est parfaitement légitime, et la refuser
 * obligerait à tout remonter dans le système de conception pour satisfaire l'outil.
 */
const definies = new Set();
for (const fichier of fichiers(RACINE, ['.css', '.ts'])) {
  const contenu = readFileSync(fichier, 'utf8');
  const styles = fichier.startsWith(STYLES) ? contenu : (contenu.match(/styles:\s*`[\s\S]*?`/g) ?? []).join('\n');
  for (const [, nom] of styles.matchAll(/\.(ts-[\w-]+)/g)) {
    definies.add(nom);
  }
}

const orphelines = new Map();
for (const fichier of fichiers(RACINE, ['.ts', '.html'])) {
  const contenu = readFileSync(fichier, 'utf8');
  // Les attributs « class » des gabarits seulement : une chaîne quelconque contenant « ts-… » n'est
  // pas une classe, et la compter ferait crier l'outil sur des noms de routes ou de jetons.
  for (const [, valeur] of contenu.matchAll(/\bclass\s*=\s*"([^"]*)"/g)) {
    for (const nom of valeur.split(/\s+/).filter((mot) => /^ts-[\w-]+$/.test(mot))) {
      if (!definies.has(nom)) {
        orphelines.set(nom, [...(orphelines.get(nom) ?? []), relative(RACINE, fichier)]);
      }
    }
  }
}

console.log(`${definies.size} classe(s) « ts- » définie(s).`);

if (orphelines.size === 0) {
  console.log('\nAucune classe employée sans être définie.');
  process.exit(0);
}

console.error(`\n${orphelines.size} classe(s) employée(s) mais jamais définie(s) :\n`);
for (const [nom, ou] of [...orphelines].sort()) {
  console.error(`  .${nom}`);
  for (const fichier of [...new Set(ou)].sort()) {
    console.error(`      ${fichier}`);
  }
}
console.error(
  "\nCes éléments n'ont rien reçu de ce que la classe devait leur donner — ni bordure, ni fond, " +
    'ni hauteur minimale de cible. Corrigez le nom, ou définissez la classe.',
);
process.exit(1);

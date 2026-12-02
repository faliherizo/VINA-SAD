#!/usr/bin/env node
/**
 * Aucune fenêtre native du navigateur (`prompt`, `confirm`, `alert`) dans l'interface (ADR-0146, ADR-0181 note 15).
 *
 * Une fenêtre native recouvre la page, affiche « OK / Annuler » dans la langue du navigateur et non dans
 * celle de l'écran, ne valide rien (un motif vide y passait pour une annulation) et perd le focus à sa
 * fermeture. Aucun vérificateur d'accessibilité ne la voit : elle n'existe pas dans le DOM que l'on
 * analyse, et les essais de bout en bout la referment d'office. Dix-huit s'étaient ainsi accumulées
 * sans qu'aucune porte ne les signale; elles sont remplacées par `partage/saisie-dans-le-flux.ts`.
 *
 * Les essais (`.spec.ts`) sont exclus : ils peuvent légitimement nommer ces fonctions pour prouver
 * qu'elles ne sont plus appelées.
 */
import { readFileSync, readdirSync } from 'node:fs';
import { join, relative } from 'node:path';

const RACINE = 'src/app';
const QUALIFIEE = /\b(?:window|globalThis|self)\s*\.\s*(prompt|confirm|alert)\b/g;
const NUE = /(?:^|[^.\w$])(prompt|confirm|alert)\s*\(/g;

function fichiers(depuis) {
  return readdirSync(depuis, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(depuis, entree.name);
    if (entree.isDirectory()) return fichiers(chemin);
    return entree.name.endsWith('.ts') && !entree.name.endsWith('.spec.ts') ? [chemin] : [];
  });
}

const fautes = [];
for (const fichier of fichiers(RACINE)) {
  readFileSync(fichier, 'utf8')
    .split('\n')
    .forEach((ligne, rang) => {
      for (const motif of [QUALIFIEE, NUE]) {
        for (const [, fonction] of ligne.matchAll(motif)) {
          fautes.push(`${relative(RACINE, fichier)}:${rang + 1} — ${fonction}()`);
        }
      }
    });
}

if (fautes.length > 0) {
  console.error(
    `${fautes.length} fenêtre(s) native(s) du navigateur; ouvrez plutôt la saisie dans le flux (partage/saisie-dans-le-flux.ts) :`,
  );
  fautes.forEach((faute) => console.error(`  ${faute}`));
  process.exit(1);
}
console.log('Aucune fenêtre native du navigateur dans src/app.');

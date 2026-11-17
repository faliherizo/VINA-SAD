#!/usr/bin/env node
/*
 * Toute fonction de « services/api.ts » doit être appelée par un écran.
 *
 * Même raison que le vérificateur homonyme de telesoin-ui : une fonction branchée sur une adresse
 * du serveur, typée, compilée, et que nul écran n'appelle, franchit toutes les portes de qualité
 * sans exister pour personne. Sur l'application mobile le risque est plus grand encore : rien n'y
 * ressemble à une barre d'adresse, et ce qui n'est pas dans un onglet n'est atteignable par aucun
 * moyen.
 */
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';

const API = 'src/services/api.ts';

function fichiers(repertoire) {
  return readdirSync(repertoire).flatMap((entree) => {
    const chemin = join(repertoire, entree);
    if (statSync(chemin).isDirectory()) return fichiers(chemin);
    return /\.tsx?$/.test(chemin) ? [chemin] : [];
  });
}

const tous = fichiers('src');
const corps = new Map(tous.map((chemin) => [chemin, readFileSync(chemin, 'utf8')]));

/*
 * Un service compte comme appelant seulement s'il est lui-même atteint.
 *
 * Naïvement, on ne regarderait que les écrans. Mais « session.ts » appelle légitimement l'API pour
 * le compte de l'écran de connexion : l'exclure ferait passer « configurer » pour morte alors
 * qu'elle s'exécute à chaque ouverture. À l'inverse, se contenter de « quelqu'un l'appelle »
 * laisserait passer deux services qui s'appellent l'un l'autre sans que rien ne les atteigne.
 *
 * La bonne question est donc l'accessibilité depuis un écran, de proche en proche.
 */
const atteints = new Set(tous.filter((chemin) => !chemin.startsWith('src/services/')));
for (let progresse = true; progresse; ) {
  progresse = false;
  for (const candidat of tous) {
    if (atteints.has(candidat) || candidat === API) continue;
    const module = candidat.replace(/\.tsx?$/, '').replace(/^src\//, '');
    const feuille = module.split('/').pop();
    const importe = [...atteints].some((chemin) =>
      new RegExp(`from '[^']*/${feuille}'`).test(corps.get(chemin)));
    if (importe) {
      atteints.add(candidat);
      progresse = true;
    }
  }
}

const declarations = [...corps.get(API)
  .matchAll(/^export (?:async )?function ([a-zA-Z][\w$]*)/gm)].map((trouve) => trouve[1]);

const appelants = [...atteints].map((chemin) => corps.get(chemin)).join('\n');
const orphelines = declarations.filter((nom) => !new RegExp(`\\b${nom}\\s*\\(`).test(appelants));

console.log(`${declarations.length} fonction(s) exportée(s) par ${API}.`);
if (orphelines.length === 0) {
  console.log('\nAucune fonction orpheline : chacune est atteignable depuis un écran.');
  process.exit(0);
}
console.error(`\n${orphelines.length} fonction(s) qu’aucun écran n’appelle :\n`);
for (const nom of orphelines) console.error(`  ${nom}()`);
console.error('\nUne fonction que personne n’appelle n’est pas livrée.');
process.exit(1);

#!/usr/bin/env node
/*
 * Toute méthode de service doit être appelée par un écran.
 *
 * « verifier-adresses.mjs » garantit que chaque adresse du serveur est appelée par une interface.
 * C'est nécessaire, et ce n'est pas suffisant : un service peut appeler une adresse sans qu'aucun
 * écran n'appelle ce service. La fonction est alors branchée de bout en bout, testée, comptée dans
 * la couverture — et invisible. C'est exactement ce qui est arrivé à plusieurs ajouts, jusqu'à ce
 * que l'utilisateur signale qu'il ne les voyait pas : aucune porte de qualité ne les avait vus non
 * plus, parce qu'aucune ne regardait ce lien-là.
 *
 * Ce vérificateur ferme l'écart : il liste les méthodes publiques des services de « src/app », puis
 * cherche un appel « .nomDeLaMethode(» ailleurs que dans le service qui la déclare et dans les
 * tests. Une méthode que seuls ses propres tests appellent n'est pas livrée.
 */
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';

const RACINE = 'src/app';

/**
 * Méthodes dont l'absence d'appelant est normale.
 *
 * Énumération limitative, et chaque ligne porte sa raison : une liste d'exclusions sans motif
 * redevient, au bout de quelques mois, une liste de fonctions oubliées.
 */
const TOLEREES = new Map([
  ['ngOnDestroy', 'appelée par Angular, jamais par du code applicatif'],
  ['ngOnInit', 'appelée par Angular, jamais par du code applicatif'],
  ['transform', 'point d’entrée d’un « pipe », invoqué par le gabarit sans nommer la méthode'],
  ['intercept', 'point d’entrée d’un intercepteur HTTP, invoqué par Angular'],
  ['handle', 'point d’entrée d’un intercepteur HTTP, invoqué par Angular'],
]);

function fichiers(repertoire) {
  return readdirSync(repertoire).flatMap((entree) => {
    const chemin = join(repertoire, entree);
    if (statSync(chemin).isDirectory()) return fichiers(chemin);
    return chemin.endsWith('.ts') ? [chemin] : [];
  });
}

const tous = fichiers(RACINE);
const services = tous.filter((chemin) => !chemin.endsWith('.spec.ts')
  && /@Injectable\s*\(/.test(readFileSync(chemin, 'utf8')));
const appelants = tous.filter((chemin) => !chemin.endsWith('.spec.ts'));

// Les corps sont lus une fois : le produit « méthodes × fichiers » relit sinon des mégaoctets.
const corps = new Map(appelants.map((chemin) => [chemin, readFileSync(chemin, 'utf8')]));

const orphelines = [];
let examinees = 0;

for (const service of services) {
  const source = corps.get(service);
  // Signature d'une méthode publique : ni « private », ni « protected », ni un mot-clé de bloc.
  const declarations = [...source.matchAll(/^ {2}(?:async )?([a-zA-Z][\w$]*)\s*(?:<[^>]*>)?\(/gm)]
    .map((trouve) => trouve[1])
    .filter((nom) => !['if', 'for', 'while', 'switch', 'catch', 'constructor', 'return']
      .includes(nom));

  for (const methode of new Set(declarations)) {
    if (TOLEREES.has(methode)) continue;
    examinees += 1;
    const appelle = appelants.some((chemin) => chemin !== service
      && corps.get(chemin).includes(`.${methode}(`));
    if (!appelle) orphelines.push({ service, methode });
  }
}

console.log(`${examinees} méthode(s) publique(s) de service examinée(s).`);
if (orphelines.length === 0) {
  console.log('\nAucune méthode orpheline : chaque fonction est atteignable depuis un écran.');
  process.exit(0);
}
console.error(`\n${orphelines.length} méthode(s) sans aucun appelant hors de leur service :\n`);
for (const { service, methode } of orphelines) console.error(`  ${service} → ${methode}()`);
console.error('\nUne fonction que personne n’appelle n’est pas livrée.');
process.exit(1);

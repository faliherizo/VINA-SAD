#!/usr/bin/env node
/*
 * Ce qui est proposé doit être ouvrable.
 *
 * Un lien offert par le menu ou par l'accueil, puis refusé par la garde de la route, ne se lit pas
 * comme un manque de droit : la personne conclut que l'application est cassée. Le défaut est
 * silencieux à la construction — la navigation et les routes déclarent chacune leurs rôles, sans
 * que rien ne les confronte.
 *
 * Ce contrôle les confronte. Pour chaque destination proposée, il exige que <strong>tout</strong>
 * rôle à qui elle est offerte figure parmi ceux que sa route accepte.
 */
import { readFileSync } from 'node:fs';

const ROUTES = 'src/app/app.routes.ts';
const NAVIGATION = 'src/app/noyau/plan-de-navigation.ts';
const ACCUEIL = 'src/app/fonctionnalites/accueil/accueil.ts';

/** Rôles acceptés par chaque chemin, lus dans la table de routage. */
function routesDeclarees() {
  const source = readFileSync(ROUTES, 'utf8');
  const routes = new Map();
  // Une entrée de route va de « path: » au « path: » suivant : les gardes sont entre les deux.
  const morceaux = source.split(/\n\s*\{\s*\n/).filter((bloc) => bloc.includes('path:'));

  for (const bloc of morceaux) {
    const chemin = bloc.match(/path:\s*'([^']*)'/)?.[1];
    if (chemin === undefined) continue;
    const gardes = bloc.match(/gardeRoles\(([^)]*)\)/s);
    routes.set('/' + chemin, {
      // Sans « gardeRoles », la route est ouverte à toute personne connectée.
      roles: gardes ? [...gardes[1].matchAll(/'([A-Z_]+)'/g)].map((trouve) => trouve[1]) : null,
      authentifiee: bloc.includes('gardeAuthentification'),
    });
  }
  return routes;
}

/** Destinations proposées, avec les rôles à qui elles le sont. */
function destinationsOffertes() {
  const offertes = [];
  for (const [fichier, origine] of [[NAVIGATION, 'menu'], [ACCUEIL, 'accueil']]) {
    const source = readFileSync(fichier, 'utf8');
    // Chaque entrée porte un « chemin » puis ses « roles » ; l'ordre est celui du fichier.
    for (const entree of source.matchAll(
      /chemin:\s*'([^']*)',\s*\n\s*roles:\s*\[([^\]]*)\]/g)) {
      offertes.push({
        origine,
        chemin: entree[1],
        roles: [...entree[2].matchAll(/'([A-Z_]+)'/g)].map((trouve) => trouve[1]),
      });
    }
  }
  return offertes;
}

const routes = routesDeclarees();
const offertes = destinationsOffertes();
const fautes = [];

for (const offre of offertes) {
  const route = routes.get(offre.chemin);
  if (!route) {
    fautes.push(`${offre.origine} → ${offre.chemin} : aucune route de ce nom`);
    continue;
  }
  if (route.roles === null) continue;
  const refuses = offre.roles.filter((role) => !route.roles.includes(role));
  if (refuses.length > 0) {
    fautes.push(
      `${offre.origine} → ${offre.chemin} : proposé à ${refuses.join(', ')} que la route refuse`,
    );
  }
}

console.log(
  `${offertes.length} destination(s) proposée(s), confrontée(s) à ${routes.size} route(s).`,
);
if (offertes.length === 0) {
  console.error('\nAucune destination lue : le contrôle passerait à vide.');
  process.exit(1);
}
if (fautes.length === 0) {
  console.log('\nToute destination proposée est ouverte à qui elle est proposée.');
  process.exit(0);
}
console.error(`\n${fautes.length} destination(s) proposée(s) puis refusée(s) :\n`);
for (const faute of fautes) console.error(`  ${faute}`);
console.error('\nUn lien refusé se lit comme une panne, non comme un manque de droit.');
process.exit(1);

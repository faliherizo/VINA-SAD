#!/usr/bin/env node
/*
 * Mesure reproductible de la bande passante d'un premier chargement (critères 23.2 et 23.10 du Devis).
 *
 * Lit la construction de production (« ng build », dist/telesoin-ui/browser) et, sans navigateur ni réseau, compte
 * ce que le navigateur télécharge à la première ouverture : la page, ses scripts et feuilles initiaux, et chaque
 * morceau chargé ensuite à la demande. Chaque fichier est mesuré brut, compressé gzip (niveau 9) et brotli (qualité
 * 11) — les deux encodages qu'un relais nginx sert —, puis la durée de téléchargement est estimée à quelques débits de
 * référence. Le même code donne toujours les mêmes chiffres : c'est ce qui en fait une mesure, non une impression.
 *
 * Ce qu'elle ne mesure pas : les échanges avec l'API pendant l'usage (ils dépendent des données de l'établissement),
 * la latence, ni le média des appels vidéo (dimensionné à part, fiche réseau §10).
 *
 * Usage : npm run build && node outils/mesurer-bande-passante.mjs [répertoire] [--json rapport.json]
 */
import { readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { join, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { brotliCompressSync, constants, gzipSync } from 'node:zlib';

const arguments_ = process.argv.slice(2);
const sortie = arguments_.includes('--json') ? arguments_[arguments_.indexOf('--json') + 1] : null;
const RACINE = arguments_.find((argument, rang) => !argument.startsWith('--') && arguments_[rang - 1] !== '--json')
  ?? 'dist/telesoin-ui/browser';

/** Débits de référence, en kilobits par seconde : réseau mobile dégradé, ADSL rural, LTE ordinaire. */
const DEBITS = [{ nom: '3G dégradée', kbps: 400 }, { nom: '1,5 Mbit/s', kbps: 1500 }, { nom: '10 Mbit/s', kbps: 10000 }];

function fichiers(repertoire) {
  return readdirSync(repertoire).flatMap((entree) => {
    const chemin = join(repertoire, entree);
    return statSync(chemin).isDirectory() ? fichiers(chemin) : [chemin];
  });
}

export function mesurer(contenu) {
  return {
    brut: contenu.length,
    gzip: gzipSync(contenu, { level: 9 }).length,
    brotli: brotliCompressSync(contenu, { params: { [constants.BROTLI_PARAM_QUALITY]: 11 } }).length,
  };
}

/** Les ressources que la page d'accueil demande d'elle-même : scripts et feuilles qu'elle référence. */
export function initiales(html) {
  return [...html.matchAll(/(?:src|href)="([^"]+\.(?:js|css))"/g)].map((trouve) => trouve[1]);
}

/** Les morceaux qu'un script importe statiquement (« import "./chunk-….js" », « from "./chunk-….js" »). */
export function importsStatiques(script) {
  return [...script.matchAll(/(?:import|from)\s*["']\.\/([^"']+\.js)["']/g)].map((trouve) => trouve[1]);
}

/** La fermeture des ressources initiales : la page, puis tout ce que leurs scripts importent statiquement. */
function fermeture(racine, depart) {
  const vus = new Set(depart);
  const aLire = [...depart].filter((fichier) => fichier.endsWith('.js'));
  while (aLire.length > 0) {
    const fichier = aLire.pop();
    for (const importe of importsStatiques(readFileSync(join(racine, fichier), 'utf8'))) {
      if (!vus.has(importe)) {
        vus.add(importe);
        aLire.push(importe);
      }
    }
  }
  return vus;
}

export function estimer(octets, kbps) {
  return Math.round((octets * 8) / kbps) / 1000;
}

function principal() {
  let html;
  try {
    html = readFileSync(join(RACINE, 'index.html'));
  } catch {
    console.error(`Aucune construction dans ${RACINE} : lancez d'abord « npm run build ».`);
    process.exit(1);
  }
  const tous = fichiers(RACINE).filter((chemin) => /\.(js|css|html)$/.test(chemin));
  const premiers = fermeture(RACINE, ['index.html', ...initiales(html.toString())]);
  const lignes = tous.map((chemin) => ({ fichier: relative(RACINE, chemin), ...mesurer(readFileSync(chemin)) }))
    .map((ligne) => ({ ...ligne, initial: premiers.has(ligne.fichier) }))
    .sort((a, b) => b.brotli - a.brotli);
  const somme = (filtre, cle) => lignes.filter(filtre).reduce((total, ligne) => total + ligne[cle], 0);
  const rapport = {
    racine: RACINE,
    premierChargement: { brut: somme((l) => l.initial, 'brut'), gzip: somme((l) => l.initial, 'gzip'),
      brotli: somme((l) => l.initial, 'brotli') },
    application: { brut: somme(() => true, 'brut'), gzip: somme(() => true, 'gzip'),
      brotli: somme(() => true, 'brotli') },
    durees: DEBITS.map((debit) => ({ ...debit,
      premierChargementSecondes: estimer(somme((l) => l.initial, 'gzip'), debit.kbps),
      applicationSecondes: estimer(somme(() => true, 'gzip'), debit.kbps) })),
    fichiers: lignes,
  };
  const ko = (octets) => `${(octets / 1024).toFixed(1)} Kio`;
  console.log(`Premier chargement : ${ko(rapport.premierChargement.brut)} brut, ${ko(rapport.premierChargement.gzip)}`
    + ` gzip, ${ko(rapport.premierChargement.brotli)} brotli.`);
  console.log(`Application entière (tous les morceaux) : ${ko(rapport.application.gzip)} gzip.`);
  for (const duree of rapport.durees) {
    console.log(`  à ${duree.nom} : premier chargement ${duree.premierChargementSecondes} s, tout ${duree.applicationSecondes} s`);
  }
  if (sortie) {
    writeFileSync(sortie, `${JSON.stringify(rapport, null, 2)}\n`);
    console.log(`Rapport : ${sortie}`);
  }
}

if (resolve(process.argv[1] ?? '') === fileURLToPath(import.meta.url)) {
  principal();
}

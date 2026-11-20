#!/usr/bin/env node
// Nomenclature logicielle CycloneDX 1.6 produite SANS RÉSEAU, à partir des fichiers de verrouillage
// (package-lock.json) et de la liste des dépendances résolues par Maven (`dependency:list`).
//
// Pourquoi ce générateur existe (ADR-0046) : les outils de référence — cyclonedx-maven-plugin et
// @cyclonedx/cyclonedx-npm — ne sont pas dans les dépôts locaux, et la construction doit rester
// possible hors ligne. Il est le repli, pas la référence : il ne produit ni le graphe des
// dépendances ni les licences Maven. La nomenclature jointe à une version livrée est celle des
// outils de référence (`produire-sbom.sh --reseau`, exécuté par la CI).
//
// Usage :
//   node nomenclature-hors-ligne.mjs npm   <package-lock.json>  <nom> <version> <sortie.cdx.json>
//   node nomenclature-hors-ligne.mjs maven <dependency-list.txt> <nom> <version> <sortie.cdx.json> [<dépôt ~/.m2>]

import { createHash, randomUUID } from 'node:crypto';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const OUTIL = { vendor: 'VINA TÉLÉSOIN', name: 'nomenclature-hors-ligne', version: '1.0.0' };

// Portées Maven livrées dans l'exécutable : `test` et `provided` n'y sont pas, donc pas à l'inventaire.
const PORTEES_LIVREES = new Set(['compile', 'runtime']);

// groupId:artifactId:type[:classifier]:version:scope, suivi éventuellement d'un commentaire.
const LIGNE_MAVEN = /^\s*([\w.-]+):([\w.-]+):([\w.-]+):(?:([\w.-]+):)?([\w.+-]+):(compile|runtime|provided|system|test)\b/;

export class ErreurDeNomenclature extends Error {}

export function purlNpm(nom, version) {
  const encode = nom.startsWith('@') ? `%40${nom.slice(1)}` : nom;
  return `pkg:npm/${encode}@${version}`;
}

export function purlMaven({ groupe, artefact, version, type, classifiant }) {
  const qualifiants = [classifiant && `classifier=${classifiant}`, `type=${type}`].filter(Boolean).join('&');
  return `pkg:maven/${groupe}/${artefact}@${version}?${qualifiants}`;
}

// L'intégrité npm est « algorithme-base64 »; CycloneDX attend un condensat hexadécimal nommé.
export function empreinteDepuisIntegrite(integrite) {
  const [algorithme, base64] = (integrite ?? '').split(' ')[0].split('-');
  const noms = { sha512: 'SHA-512', sha384: 'SHA-384', sha256: 'SHA-256', sha1: 'SHA-1' };
  if (!noms[algorithme] || !base64) return [];
  return [{ alg: noms[algorithme], content: Buffer.from(base64, 'base64').toString('hex') }];
}

function nomDepuisChemin(chemin) {
  return chemin.slice(chemin.lastIndexOf('node_modules/') + 'node_modules/'.length);
}

export function composantsNpm(verrou, { avecDeveloppement = false } = {}) {
  if (verrou?.lockfileVersion < 2 || !verrou?.packages) {
    throw new ErreurDeNomenclature('package-lock.json de version 2 ou plus attendu (champ « packages »)');
  }
  const parPurl = new Map();
  for (const [chemin, paquet] of Object.entries(verrou.packages)) {
    if (chemin === '' || paquet.link) continue;
    if (paquet.dev && !avecDeveloppement) continue;
    const nom = paquet.name ?? nomDepuisChemin(chemin);
    const purl = purlNpm(nom, paquet.version);
    if (parPurl.has(purl)) continue;
    parPurl.set(purl, composantNpm(nom, paquet, purl));
  }
  return trier([...parPurl.values()]);
}

function composantNpm(nom, paquet, purl) {
  const separation = nom.startsWith('@') ? nom.indexOf('/') : -1;
  const composant = {
    type: 'library',
    'bom-ref': purl,
    ...(separation > 0 && { group: nom.slice(0, separation) }),
    name: separation > 0 ? nom.slice(separation + 1) : nom,
    version: paquet.version,
    scope: paquet.optional ? 'optional' : 'required',
    purl,
  };
  const empreintes = empreinteDepuisIntegrite(paquet.integrity);
  if (empreintes.length) composant.hashes = empreintes;
  if (paquet.license) composant.licenses = [{ expression: paquet.license }];
  if (paquet.resolved) composant.externalReferences = [{ type: 'distribution', url: paquet.resolved }];
  return composant;
}

export function dependancesMaven(texte, { groupesExclus = [] } = {}) {
  const parPurl = new Map();
  for (const ligne of texte.split('\n')) {
    const trouve = LIGNE_MAVEN.exec(ligne);
    if (!trouve) continue;
    const [, groupe, artefact, type, classifiant, version, portee] = trouve;
    if (!PORTEES_LIVREES.has(portee) || groupesExclus.includes(groupe)) continue;
    const dependance = { groupe, artefact, type, classifiant, version };
    parPurl.set(purlMaven(dependance), dependance);
  }
  return [...parPurl.values()];
}

export function cheminDansLeDepot(depot, { groupe, artefact, version, type, classifiant }) {
  const fichier = `${artefact}-${version}${classifiant ? `-${classifiant}` : ''}.${type}`;
  return join(depot, ...groupe.split('.'), artefact, version, fichier);
}

// La lecture du fichier est injectée : l'essai fournit les octets sans dépôt Maven réel.
export function composantsMaven(dependances, lireArtefact = () => null) {
  return trier(dependances.map((dependance) => {
    const purl = purlMaven(dependance);
    const composant = {
      type: 'library',
      'bom-ref': purl,
      group: dependance.groupe,
      name: dependance.artefact,
      version: dependance.version,
      scope: 'required',
      purl,
    };
    const octets = lireArtefact(dependance);
    if (octets) composant.hashes = [{ alg: 'SHA-256', content: createHash('sha256').update(octets).digest('hex') }];
    return composant;
  }));
}

export function nomenclature({ nom, version, composants, horodatage, numeroDeSerie }) {
  return {
    bomFormat: 'CycloneDX',
    specVersion: '1.6',
    serialNumber: `urn:uuid:${numeroDeSerie}`,
    version: 1,
    metadata: {
      timestamp: horodatage,
      tools: { components: [{ type: 'application', ...OUTIL }] },
      component: { type: 'application', 'bom-ref': `${nom}@${version}`, name: nom, version },
    },
    components: composants,
  };
}

function trier(composants) {
  return composants.sort((a, b) => a.purl.localeCompare(b.purl));
}

function lireDepuisLeDepot(depot) {
  return (dependance) => {
    const chemin = cheminDansLeDepot(depot, dependance);
    return existsSync(chemin) ? readFileSync(chemin) : null;
  };
}

// SOURCE_DATE_EPOCH rend la nomenclature reproductible quand la CI le fixe à la date du commit.
function horodatageDeConstruction(environnement) {
  const epoque = Number(environnement.SOURCE_DATE_EPOCH);
  return (Number.isFinite(epoque) && epoque > 0 ? new Date(epoque * 1000) : new Date()).toISOString();
}

export function executer(argv, { environnement = process.env, ecrire = writeFileSync, lire = readFileSync } = {}) {
  const [ecosysteme, entree, nom, version, sortie, depot = join(homedir(), '.m2', 'repository')] = argv;
  if (!['npm', 'maven'].includes(ecosysteme) || !entree || !nom || !version || !sortie) {
    throw new ErreurDeNomenclature('usage : nomenclature-hors-ligne.mjs <npm|maven> <entrée> <nom> <version> <sortie> [<dépôt>]');
  }
  const composants = ecosysteme === 'npm'
    ? composantsNpm(JSON.parse(lire(entree, 'utf8')))
    : composantsMaven(dependancesMaven(lire(entree, 'utf8'), { groupesExclus: ['ca.vinaitsolution.telesoin'] }), lireDepuisLeDepot(depot));
  const document = nomenclature({
    nom, version, composants, horodatage: horodatageDeConstruction(environnement), numeroDeSerie: randomUUID(),
  });
  ecrire(sortie, `${JSON.stringify(document, null, 2)}\n`);
  return composants.length;
}

// Exclu de la couverture : point d'entrée en ligne de commande, sa logique est dans executer(), essayée.
/* node:coverage disable */
if (process.argv[1] === fileURLToPath(import.meta.url)) {
  try {
    const nombre = executer(process.argv.slice(2));
    console.log(`${process.argv[6]} : ${nombre} composants`);
  } catch (erreur) {
    console.error(erreur.message);
    process.exit(1);
  }
}
/* node:coverage enable */

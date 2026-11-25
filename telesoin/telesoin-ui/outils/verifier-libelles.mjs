#!/usr/bin/env node
/**
 * Les textes visibles encore écrits dans les gabarits ne font que diminuer (critère 1.2, ADR-0108).
 *
 * Un libellé écrit dans un gabarit ne se renomme pas par l'établissement et ne se traduit pas : il
 * s'affiche en français, quelle que soit la langue choisie. Le mécanisme de clés (ADR-0087) s'étend
 * écran par écran; ce vérificateur compte, fichier par fichier, ce qui reste à y passer et compare
 * le compte au plafond consigné dans `outils/libelles-en-dur.json` :
 *
 * - un compte qui **monte** fait échouer : un texte ajouté en dur est un texte que l'établissement ne
 *   pourra ni renommer ni traduire;
 * - un compte qui **baisse** fait échouer aussi, tant que le plafond n'est pas abaissé
 *   (`--consigner`) : un plafond resté haut laisserait revenir ce qui vient d'être migré;
 * - un écran déclaré traduit (`ECRANS_TRADUITS`, `noyau/langues.ts`) doit être à zéro : la page y
 *   annonce la langue choisie (WCAG 3.1.1), et un texte français resté en dur y mentirait.
 *
 * Ce qui est compté : les nœuds de texte des gabarits (`template:` des composants) et les attributs
 * statiques lus par une personne ou une technologie d'assistance (`aria-label`, `placeholder`,
 * `title`, `alt`, `label`). Les chaînes rédigées dans le code TypeScript (messages, valeurs calculées)
 * ne le sont pas : elles restent une limite connue, dite dans l'ADR.
 */
import { readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join, relative } from 'node:path';

const RACINE = 'src/app';
const PLAFONDS = 'outils/libelles-en-dur.json';
const LANGUES = 'src/app/noyau/langues.ts';
const CONSIGNER = process.argv.includes('--consigner');

function fichiers(depuis) {
  return readdirSync(depuis, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(depuis, entree.name);
    if (entree.isDirectory()) return fichiers(chemin);
    return entree.name.endsWith('.ts') && !entree.name.endsWith('.spec.ts') ? [chemin] : [];
  });
}

/** Les gabarits en ligne d'un composant : le texte entre `template: \`` et l'accent grave qui le ferme. */
export function gabarits(source) {
  const trouves = [];
  const debut = /template:\s*`/g;
  let ouverture;
  while ((ouverture = debut.exec(source)) !== null) {
    let fin = debut.lastIndex;
    while (fin < source.length && !(source[fin] === '`' && source[fin - 1] !== '\\')) fin += 1;
    trouves.push(source.slice(debut.lastIndex, fin));
    debut.lastIndex = fin + 1;
  }
  return trouves;
}

const CONTROLE = /@(?:if|else if|for|switch|case|defer|placeholder|loading|error)\s*(?:\([^{]*\))?\s*\{|@(?:else|default|empty)\s*\{|@let\s[^;]*;|[{}]/g;
const ATTRIBUT_LU = /(?<![[\w.-])(?:aria-label|placeholder|title|alt|label)\s*=\s*"([^"]*)"/g;
/** Une balise entière : un `>` écrit dans la valeur d'un attribut (`i > 0`) ne la ferme pas. */
const BALISE = /<\/?[a-zA-Z](?:[^>"']|"[^"]*"|'[^']*')*>/g;
const LETTRE = /\p{L}/u;

/** Les textes visibles d'un gabarit qui ne passent pas par une clé. */
export function textesEnDur(gabarit) {
  const sansCommentaires = gabarit.replace(/<!--[\s\S]*?-->/g, '');
  const sansInterpolations = sansCommentaires.replace(/\{\{[\s\S]*?\}\}/g, ' ');
  const textes = [];
  for (const [, valeur] of sansInterpolations.matchAll(ATTRIBUT_LU)) {
    if (LETTRE.test(valeur)) textes.push(valeur.trim());
  }
  const sansBalises = sansInterpolations.replace(BALISE, '\u0000');
  for (const morceau of sansBalises.split('\u0000')) {
    const texte = morceau.replace(CONTROLE, ' ').replace(/&[a-z]+;|&#\d+;/gi, ' ').trim();
    if (LETTRE.test(texte)) textes.push(texte.replace(/\s+/g, ' '));
  }
  return textes;
}

function ecransTraduits() {
  const source = readFileSync(LANGUES, 'utf8');
  const bloc = source.match(/ECRANS_TRADUITS[^=]*=\s*new Map\(\[([\s\S]*?)\]\);/);
  if (!bloc) throw new Error(`ECRANS_TRADUITS introuvable dans ${LANGUES}.`);
  return [...bloc[1].matchAll(/\[\s*'[^']+',\s*'([^']+)'\s*\]/g)].map(([, fichier]) => fichier);
}

/** L'écran se déclare lui-même encore rédigé en français : il ne peut pas être listé traduit. */
function restesEnFrancais(fichier) {
  return /\{ traduit: false \}/.test(readFileSync(join(RACINE, fichier), 'utf8'));
}

function mesurer() {
  const comptes = {};
  for (const fichier of fichiers(RACINE).sort()) {
    const textes = gabarits(readFileSync(fichier, 'utf8')).flatMap(textesEnDur);
    if (textes.length > 0) comptes[relative(RACINE, fichier)] = textes.length;
  }
  return comptes;
}

function comparer(comptes, plafonds) {
  const montes = [];
  const baisses = [];
  for (const fichier of new Set([...Object.keys(comptes), ...Object.keys(plafonds)])) {
    const compte = comptes[fichier] ?? 0;
    const plafond = plafonds[fichier] ?? 0;
    if (compte > plafond) montes.push(`  ${fichier} : ${compte} (plafond ${plafond})`);
    if (compte < plafond) baisses.push(`  ${fichier} : ${compte} (plafond ${plafond})`);
  }
  return { montes, baisses };
}

function principal() {
  const comptes = mesurer();
  const plafonds = JSON.parse(readFileSync(PLAFONDS, 'utf8')).plafonds;
  const { montes, baisses } = comparer(comptes, plafonds);
  const total = Object.values(comptes).reduce((somme, compte) => somme + compte, 0);
  const traduitsFautifs = ecransTraduits().filter((fichier) => (comptes[fichier] ?? 0) > 0 || restesEnFrancais(fichier));

  console.log(`${total} texte(s) visible(s) en dur dans ${Object.keys(comptes).length} fichier(s).`);
  if (traduitsFautifs.length > 0) {
    console.error('\nÉcrans déclarés traduits qui gardent du texte en dur :');
    traduitsFautifs.forEach((fichier) => console.error(`  ${fichier} : ${comptes[fichier] ?? 'servi en français (traduit: false)'}`));
    process.exit(1);
  }
  if (montes.length > 0) {
    console.error('\nTextes ajoutés en dur — passez-les par une clé (ADR-0087, ADR-0108) :');
    montes.forEach((ligne) => console.error(ligne));
    process.exit(1);
  }
  if (CONSIGNER) {
    writeFileSync(PLAFONDS, `${JSON.stringify({ total, plafonds: comptes }, null, 2)}\n`);
    console.log(`Plafonds consignés dans ${PLAFONDS}.`);
    return;
  }
  if (baisses.length > 0) {
    console.error('\nComptes en baisse : abaissez le plafond (`npm run verifier-libelles -- --consigner`) :');
    baisses.forEach((ligne) => console.error(ligne));
    process.exit(1);
  }
  console.log('Aucun texte ajouté en dur; plafonds à jour.');
}

if (import.meta.url === `file://${process.argv[1]}`) principal();

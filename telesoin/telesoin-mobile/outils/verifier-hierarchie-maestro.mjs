#!/usr/bin/env node
/*
 * Vérifie une hiérarchie d'accessibilité lue sur l'appareil par `maestro hierarchy` (ADR-0132, WCAG 2.2 2.5.8 et
 * 4.1.2) : chaque élément touchable porte un nom accessible et mesure au moins 44 points de côté — la cible que
 * l'application s'impose pour un public âgé (`theme.cibleMinimale` vaut 56). Ce que l'essai Node ne peut pas voir :
 * la taille réellement rendue par le système, police et zone sûre comprises.
 *
 * Deux touchables voisins sont aussi tenus à 8 points l'un de l'autre au moins (ADR-0146) : deux cibles jointives se
 * lisent comme un seul bloc, et un doigt qui tremble touche l'une pour l'autre. Seule exception, structurelle et non
 * nominative faute de rôle dans la hiérarchie : les segments d'une barre d'onglets — frères de même parent, même
 * taille, jointifs bord à bord sur une même rangée ou colonne. Une barre d'onglets est un seul contrôle segmenté.
 *
 * L'écart ne se mesure qu'entre touchables d'un même conteneur défilant (US-610) : entre une carte de la liste et la
 * barre d'onglets fixée sous elle, il dépend de la position du défilement — sur la démonstration OVH, la dernière
 * visite s'arrêtait à 5 points de la barre, et un geste de plus l'en éloignait. Un chevauchement, lui, est toujours
 * signalé : un contenu dessiné par-dessus la barre la rendrait inatteignable.
 *
 * Usage : node outils/verifier-hierarchie-maestro.mjs <hierarchie.json> <pixels par point>
 * (Android : densité / 160; iOS : 1, Maestro y donne déjà des points.) Code de sortie 1 au premier écart.
 */
import { readFileSync } from 'node:fs';

const CIBLE_MINIMALE_PT = 44;
/** Écart minimal entre deux touchables voisins, en points (ADR-0146). */
const ECART_MINIMAL_PT = 8;
/** Arrondis du système : une cible de 44 points rendue sur 115 pixels à 2,625 vaut 43,8. */
const TOLERANCE_PT = 0.5;

const [fichier, densiteTexte] = process.argv.slice(2);
const densite = Number(densiteTexte ?? 1);
const brut = readFileSync(fichier, 'utf8');
const racine = JSON.parse(brut.slice(brut.indexOf('{')));

/** « [x1,y1][x2,y2] » → largeur et hauteur en points. */
function dimensions(bornes) {
  const nombres = String(bornes ?? '').match(/-?\d+(\.\d+)?/g)?.map(Number);
  if (!nombres || nombres.length !== 4) {
    return null;
  }
  return { largeur: (nombres[2] - nombres[0]) / densite, hauteur: (nombres[3] - nombres[1]) / densite };
}

/** Le nom accessible : libellé, sinon texte; pour un champ, son libellé seulement (sa valeur n'en est pas un). */
function nomAccessible(attributs) {
  return [attributs.accessibilityText, attributs.text, attributs.hintText, attributs.title]
    .map((valeur) => (typeof valeur === 'string' ? valeur.trim() : ''))
    .find((valeur) => valeur.length > 0) ?? '';
}

/**
 * Touchable : déclaré tel par le système. Android le dit (`clickable`); iOS ne donne que le type d'élément XCUITest,
 * dont on retient boutons, champs, interrupteurs et onglets (un `TextView` d'Android n'est qu'un texte).
 */
function estTouchable(noeud) {
  const attributs = noeud.attributes ?? {};
  if ('clickable' in attributs) {
    return attributs.clickable === 'true';
  }
  return /^(Button|TextField|SecureTextField|TextView|Switch|Tab|RadioButton|CheckBox|Cell)$/i
    .test(String(attributs.elementType ?? ''));
}

/** Coupé par le bord d'un conteneur défilant : on n'en voit qu'une partie, sa taille réelle se lira une fois défilé. */
function estRogne(bornes, conteneur) {
  const element = String(bornes ?? '').match(/-?\d+/g)?.map(Number);
  const cadre = String(conteneur ?? '').match(/-?\d+/g)?.map(Number);
  if (!element || !cadre || element.length !== 4 || cadre.length !== 4) {
    return false;
  }
  return element[1] <= cadre[1] + 2 || element[3] >= cadre[3] - 2;
}

const ecarts = [];
let touchables = 0;
/** Touchables mesurés : bornes en points, nom, parent (pour reconnaître les segments d'une barre). */
const mesures = [];

function bornesEnPoints(bornes) {
  const n = String(bornes ?? '').match(/-?\d+(\.\d+)?/g)?.map(Number);
  return n && n.length === 4
    ? { gauche: n[0] / densite, haut: n[1] / densite, droite: n[2] / densite, bas: n[3] / densite }
    : null;
}

/** Segments d'une barre : même parent, même taille, jointifs (au plus 1 pt), alignés sur une rangée ou une colonne. */
function sontDesSegments(a, b) {
  if (a.parent !== b.parent) return false;
  const proche = (x, y) => Math.abs(x - y) <= 1;
  const rangee = proche(a.haut, b.haut) && proche(a.bas, b.bas)
    && proche(a.droite - a.gauche, b.droite - b.gauche)
    && (proche(a.droite, b.gauche) || proche(b.droite, a.gauche));
  const colonne = proche(a.gauche, b.gauche) && proche(a.droite, b.droite)
    && proche(a.bas - a.haut, b.bas - b.haut)
    && (proche(a.bas, b.haut) || proche(b.bas, a.haut));
  return rangee || colonne;
}

function contient(a, b) {
  return a.gauche <= b.gauche && a.haut <= b.haut && a.droite >= b.droite && a.bas >= b.bas;
}

/** Deux touchables côte à côte ou l'un sous l'autre à moins de 8 points (projections qui se croisent). */
function verifierLesEspacements() {
  for (let i = 0; i < mesures.length; i++) {
    for (let j = i + 1; j < mesures.length; j++) {
      const [a, b] = [mesures[i], mesures[j]];
      if (contient(a, b) || contient(b, a) || sontDesSegments(a, b)) continue;
      const horizontal = Math.max(a.gauche, b.gauche) - Math.min(a.droite, b.droite);
      const vertical = Math.max(a.haut, b.haut) - Math.min(a.bas, b.bas);
      if (horizontal < 0 && vertical < 0) {
        ecarts.push(`touchables superposés : « ${a.nom} » et « ${b.nom} »`);
        continue;
      }
      if (a.defilant !== b.defilant) continue;
      const colles = (vertical < 0 && horizontal + TOLERANCE_PT < ECART_MINIMAL_PT)
        || (horizontal < 0 && vertical + TOLERANCE_PT < ECART_MINIMAL_PT);
      if (colles) {
        const ecart = Math.max(0, vertical < 0 ? horizontal : vertical);
        ecarts.push(`touchables collés (${ecart.toFixed(1)} pt < ${ECART_MINIMAL_PT}) : « ${a.nom} » et « ${b.nom} »`);
      }
    }
  }
}

let rognes = 0;

function parcourir(noeud, defilant = null, enfants = noeud.children ?? [], parent = null) {
  const attributs = noeud.attributes ?? {};
  const taille = dimensions(attributs.bounds);
  const visible = taille && taille.largeur > 0 && taille.hauteur > 0 && attributs.enabled !== 'false';
  if (estTouchable(noeud) && visible && defilant && estRogne(attributs.bounds, defilant)) {
    rognes += 1;
  } else if (estTouchable(noeud) && visible) {
    touchables += 1;
    const nom = nomAccessible(attributs) || enfants.map((enfant) => nomAccessible(enfant.attributes ?? {})).join(' ');
    if (nom.trim() === '') {
      ecarts.push(`sans nom accessible : ${attributs.bounds}`);
    }
    const plusPetit = Math.min(taille.largeur, taille.hauteur);
    if (plusPetit + TOLERANCE_PT < CIBLE_MINIMALE_PT) {
      ecarts.push(`cible de ${plusPetit.toFixed(1)} pt (< ${CIBLE_MINIMALE_PT}) : « ${nom.trim()} » ${attributs.bounds}`);
    }
    mesures.push({ ...bornesEnPoints(attributs.bounds), nom: nom.trim(), parent, defilant });
  }
  const conteneur = attributs.scrollable === 'true' ? attributs.bounds : defilant;
  enfants.forEach((enfant) => parcourir(enfant, conteneur, enfant.children ?? [], noeud));
}

parcourir(racine);
verifierLesEspacements();
console.log(`${fichier} : ${touchables} élément(s) touchable(s) mesuré(s), ${rognes} rogné(s) par le défilement, `
  + `${ecarts.length} écart(s)`);
ecarts.forEach((ecart) => console.log(`  - ${ecart}`));
process.exit(ecarts.length === 0 && touchables > 0 ? 0 : 1);

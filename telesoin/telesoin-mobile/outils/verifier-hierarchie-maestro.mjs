#!/usr/bin/env node
/*
 * Vérifie une hiérarchie d'accessibilité lue sur l'appareil par `maestro hierarchy` (ADR-0132, WCAG 2.2 2.5.8 et
 * 4.1.2) : chaque élément touchable porte un nom accessible et mesure au moins 44 points de côté — la cible que
 * l'application s'impose pour un public âgé (`theme.cibleMinimale` vaut 56). Ce que l'essai Node ne peut pas voir :
 * la taille réellement rendue par le système, police et zone sûre comprises.
 *
 * Usage : node outils/verifier-hierarchie-maestro.mjs <hierarchie.json> <pixels par point>
 * (Android : densité / 160; iOS : 1, Maestro y donne déjà des points.) Code de sortie 1 au premier écart.
 */
import { readFileSync } from 'node:fs';

const CIBLE_MINIMALE_PT = 44;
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

let rognes = 0;

function parcourir(noeud, defilant = null, enfants = noeud.children ?? []) {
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
  }
  const conteneur = attributs.scrollable === 'true' ? attributs.bounds : defilant;
  enfants.forEach((enfant) => parcourir(enfant, conteneur));
}

parcourir(racine);
console.log(`${fichier} : ${touchables} élément(s) touchable(s) mesuré(s), ${rognes} rogné(s) par le défilement, `
  + `${ecarts.length} écart(s)`);
ecarts.forEach((ecart) => console.log(`  - ${ecart}`));
process.exit(ecarts.length === 0 && touchables > 0 ? 0 : 1);

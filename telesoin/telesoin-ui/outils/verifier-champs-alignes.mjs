#!/usr/bin/env node
/**
 * Aucun formulaire aligné par le bas (ADR-0269) : les champs d'une même rangée partagent leur ligne.
 *
 * Un conteneur `align-items: end` (ou `flex-end`) qui range plusieurs champs, ou un champ suivi d'une
 * aide ou d'une erreur, remonte le champ le plus long : sur « Routes de l'équipe », le motif flottait
 * 43 px au-dessus de l'équipe et du jour. Le contrôle e2e `verifierLesChampsAlignes` ne voit que les
 * états qu'un scénario ouvre; un formulaire révélé par un clic lui échappe. Cette porte lit donc le
 * code : chaque formulaire en rangées passe par `.ts-formulaire` (styles/composants.css).
 *
 * Une barre de recherche — un seul champ sans aide, suivi de son bouton — reste admise : le bouton
 * s'y aligne sur le bas du contrôle, et rien d'autre ne peut le déplacer.
 */
import { readFileSync, readdirSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';

const RACINE = 'src/app';
const REGLE = /([^{}]+)\{([^{}]*)\}/g;
const FIN = /align-items:\s*(?:flex-)?end\b/;
const CHAMP = /class="[^"]*(?<![\w-])(?:ts-champ|champ)(?=["\s])/g;
const AIDE = /ts-champ__aide|class="(?:precision|aide|erreur)\b|role="alert"/g;

/**
 * Exceptions nommées, chacune avec son motif.
 * @type {Record<string, string>}
 */
const EXCEPTIONS = {
  // Ligne répétée d'un tableau de prix : quatre contrôles sans aide propre et le bouton « Retirer » sur le même bord
  // bas; l'aide commune est hors de la liste. En faire un formulaire enverrait le bouton sous chaque ligne.
  'fonctionnalites/facturation-des-usagers/grille-de-prix.ts .ligne':
    'rangée de tableau éditable, contrôles sans aide propre',
  // Grille explicite à trois rangées (intitulé, contrôle, aide) par `display: contents` : l'aide occupe sa propre
  // rangée et ne décale aucun contrôle; le bouton reste volontairement sur la rangée des contrôles.
  'fonctionnalites/parametres/parametres.ts .parametre': 'rangées explicites intitulé / contrôle / aide',
};

function fichiers(depuis) {
  return readdirSync(depuis, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(depuis, entree.name);
    if (entree.isDirectory()) return fichiers(chemin);
    return entree.name.endsWith('.ts') && !entree.name.endsWith('.spec.ts') ? [chemin] : [];
  });
}

function classesAligneesEnBas(source) {
  const classes = new Set();
  for (const [, selecteurs, corps] of source.matchAll(REGLE)) {
    if (!FIN.test(corps)) continue;
    for (const selecteur of selecteurs.split(',')) {
      const nu = selecteur.trim().split('\n').pop().trim();
      const classe = /^\.([\w-]+)$/.exec(nu);
      if (classe) classes.add(classe[1]);
    }
  }
  return classes;
}

function contenuDe(source, ouverture) {
  const balise = ouverture[1];
  const debut = ouverture.index + ouverture[0].length;
  const fin = source.indexOf(`</${balise}>`, debut);
  return source.slice(debut, fin > 0 ? fin : debut + 3000);
}

const fautes = [];
for (const fichier of fichiers(RACINE)) {
  const source = readFileSync(fichier, 'utf8');
  // Les styles d'un composant vivent dans le fichier ou dans sa feuille `styleUrl` (panneau d'interprétation).
  const feuille = /styleUrls?:\s*\[?\s*'([^']+\.css)'/.exec(source);
  const styles = feuille ? source + readFileSync(join(dirname(fichier), feuille[1]), 'utf8') : source;
  const classes = classesAligneesEnBas(styles);
  if (classes.size === 0) continue;
  for (const ouverture of source.matchAll(/<(\w[\w-]*)\s[^>]*class="([^"]*)"/g)) {
    const classe = ouverture[2].split(/\s+/).find((nom) => classes.has(nom));
    if (!classe) continue;
    const contenu = contenuDe(source, ouverture);
    const champs = [...contenu.matchAll(CHAMP)].length;
    const aides = [...contenu.matchAll(AIDE)].length;
    if (champs >= 2 || (champs === 1 && aides >= 1)) {
      const cle = `${relative(RACINE, fichier)} .${classe}`;
      if (cle in EXCEPTIONS) continue;
      const ligne = source.slice(0, ouverture.index).split('\n').length;
      fautes.push(`${relative(RACINE, fichier)}:${ligne} — .${classe} : ${champs} champ(s), ${aides} aide(s) ou erreur(s)`);
    }
  }
}

if (fautes.length > 0) {
  console.error(`${fautes.length} formulaire(s) aligné(s) par le bas; rangez les champs par .ts-formulaire (ADR-0269) :`);
  [...new Set(fautes)].forEach((faute) => console.error(`  ${faute}`));
  process.exit(1);
}
console.log('Aucun formulaire aligné par le bas dans src/app.');

/**
 * Élagage des vidéos de la vitrine (US-628) : retirer d'une vidéo de cas les passages où rien ne se passe.
 *
 * Chaque essai de la campagne OVH ouvre une session, et parfois en change en cours de route (un autre profil
 * accepte l'orientation, par exemple). Pendant ces connexions, la caméra filme la page d'accueil publique, presque
 * blanche, et la narration se tait : des dizaines de secondes sans rien à voir ni à entendre. Une plage n'est
 * retirée que si les deux conditions tiennent à la fois — **image vide** (page blanche ou page d'accueil) **et**
 * **silence** — de sorte qu'aucune phrase de la narration ni aucun geste à l'écran n'est coupé, et que la voix
 * reste synchronisée avec ce qu'elle décrit.
 *
 * Ce module ne fait que décider; `outils/elaguer-videos-des-exigences.mjs` lit les vidéos et réencode.
 */

/** Plus court qu'une seconde et demie, un passage vide est une transition normale : on le laisse. */
export const DUREE_MINIMALE_D_UNE_COUPE = 1.5;

/** Ce qui reste de part et d'autre d'une coupe, pour que l'enchaînement ne paraisse pas sec. */
export const MARGE = 0.3;

/** Écart moyen de gris (0–255), par pixel, en deçà duquel une image est la page d'accueil de référence. */
export const ECART_MAXIMAL_A_LA_REFERENCE = 6;

/** Une page blanche : très claire et presque uniforme. */
export const LUMINANCE_MINIMALE_D_UNE_PAGE_BLANCHE = 245;
export const ECART_TYPE_MAXIMAL_D_UNE_PAGE_BLANCHE = 6;

/** Durées et instants arrondis au centième : ffmpeg n'en lit pas plus, et le manifeste non plus. */
const arrondir = (secondes) => Math.round(secondes * 100) / 100;

function estBlanche(image) {
  const moyenne = image.reduce((somme, gris) => somme + gris, 0) / image.length;
  if (moyenne <= LUMINANCE_MINIMALE_D_UNE_PAGE_BLANCHE) return false;
  const variance = image.reduce((somme, gris) => somme + (gris - moyenne) ** 2, 0) / image.length;
  return Math.sqrt(variance) < ECART_TYPE_MAXIMAL_D_UNE_PAGE_BLANCHE;
}

function ressembleALaReference(image, reference) {
  if (reference === null || reference.length !== image.length) return false;
  let ecart = 0;
  for (let rang = 0; rang < image.length; rang += 1) ecart += Math.abs(image[rang] - reference[rang]);
  return ecart / image.length < ECART_MAXIMAL_A_LA_REFERENCE;
}

/**
 * Pour chaque image (niveaux de gris, une valeur par pixel), dit si elle est vide : page blanche, ou page
 * d'accueil de référence. Sans référence, seules les pages blanches comptent.
 */
export function imagesVides(images, reference = null) {
  return images.map((image) => estBlanche(image) || ressembleALaReference(image, reference));
}

/**
 * Les silences signalés par le filtre `silencedetect` de ffmpeg. Un silence encore ouvert à la fin du fichier
 * n'a pas de ligne de fin : il court jusqu'au bout de la vidéo.
 */
export function lireLesSilences(journal, duree) {
  const debuts = [...journal.matchAll(/silence_start: (-?[\d.]+)/g)].map((trouve) => Math.max(0, Number(trouve[1])));
  const fins = [...journal.matchAll(/silence_end: ([\d.]+)/g)].map((trouve) => Number(trouve[1]));
  return debuts.map((debut, rang) => ({ debut, fin: fins[rang] ?? duree }));
}

/** Les plages consécutives d'images vides, comprises dans un silence, d'au moins `dureeMinimale` secondes. */
function plagesVidesDuSilence(silence, vides, cadence, dureeMinimale) {
  const plages = [];
  const dernier = Math.min(Math.floor(silence.fin * cadence), vides.length);
  let rang = Math.ceil(silence.debut * cadence);
  while (rang < dernier) {
    if (!vides[rang]) {
      rang += 1;
      continue;
    }
    const debut = rang;
    while (rang < dernier && vides[rang]) rang += 1;
    if ((rang - debut) / cadence >= dureeMinimale) plages.push({ debut: debut / cadence, fin: rang / cadence });
  }
  return plages;
}

/**
 * Les plages à retirer : vides et muettes à la fois, assez longues, rognées d'une marge de chaque côté.
 *
 * @param vides   un booléen par image, à la cadence `cadence` (images par seconde)
 * @param silences les silences de la bande son, en secondes
 */
export function plagesAElaguer({ vides, cadence, silences, dureeMinimale = DUREE_MINIMALE_D_UNE_COUPE, marge = MARGE }) {
  return silences
    .flatMap((silence) => plagesVidesDuSilence(silence, vides, cadence, dureeMinimale))
    .map((plage) => ({ debut: arrondir(plage.debut + marge), fin: arrondir(plage.fin - marge) }))
    .filter((plage) => plage.fin > plage.debut)
    .sort((une, autre) => une.debut - autre.debut);
}

/** Le complément des coupes sur `[0, duree]` : ce que la vidéo élaguée garde, dans l'ordre. */
export function plagesConservees(coupes, duree) {
  const gardees = [];
  let curseur = 0;
  for (const coupe of [...coupes].sort((une, autre) => une.debut - autre.debut)) {
    if (coupe.debut > curseur) gardees.push({ debut: curseur, fin: coupe.debut });
    curseur = Math.max(curseur, coupe.fin);
  }
  if (curseur < duree) gardees.push({ debut: curseur, fin: arrondir(duree) });
  return gardees;
}

/** Durée retirée par un ensemble de coupes. */
export function dureeRetiree(coupes) {
  return arrondir(coupes.reduce((somme, coupe) => somme + (coupe.fin - coupe.debut), 0));
}

/**
 * Le graphe de filtres ffmpeg qui ne garde que les plages conservées, image et son ensemble, puis renumérote les
 * horodatages : le son et l'image sont coupés aux mêmes instants, et restent donc synchronisés.
 */
export function filtreDeConservation(gardees) {
  if (gardees.length === 0) throw new Error('Aucune plage à conserver : la vidéo serait vide.');
  const condition = gardees.map((plage) => `between(t,${plage.debut},${plage.fin})`).join('+');
  return `[0:v]select='${condition}',setpts=N/FRAME_RATE/TB[v];[0:a]aselect='${condition}',asetpts=N/SR/TB[a]`;
}

/**
 * Les plages du film complet où un critère est démontré : chaque chapitre qui le cite, jusqu'au début du chapitre
 * suivant (ou la fin du film). Sert au critère qu'aucun cas de la campagne n'a filmé, mais que le film montre, ou dont
 * la preuve décisive est dans un acte du film (les systèmes externes simulés, par exemple) : `acte` restreint alors
 * aux chapitres de cet acte.
 */
export function chapitresDuCritere(film, critere, acte = null) {
  const chapitres = film.actes
    .flatMap((unActe) => unActe.chapitres.map((chapitre) => ({ ...chapitre, acte: unActe.titre })))
    .sort((un, autre) => un.debut - autre.debut);
  return chapitres
    .map((chapitre, rang) => ({ chapitre, fin: chapitres[rang + 1]?.debut ?? film.duree }))
    .filter(({ chapitre }) => (chapitre.criteres ?? []).includes(critere) && (acte === null || chapitre.acte === acte))
    .map(({ chapitre, fin }) => ({ id: chapitre.id, titre: chapitre.titre, description: chapitre.description,
      debut: chapitre.debut, fin }));
}

/** Les totaux de la vitrine, recomptés d'après les cas du manifeste. */
export function recompterLesTotaux(criteres, totaux) {
  const cas = criteres.flatMap((critere) => critere.cas);
  const compter = (resultat) => cas.filter((un) => un.resultat === resultat).length;
  const nonApplicables = compter('non-applicable');
  return {
    ...totaux,
    criteres: criteres.length,
    cas: cas.length,
    applicables: cas.length - nonApplicables,
    reussis: compter('reussi'),
    echoues: compter('echoue'),
    nonFilmes: compter('non-filme'),
    nonApplicables,
  };
}

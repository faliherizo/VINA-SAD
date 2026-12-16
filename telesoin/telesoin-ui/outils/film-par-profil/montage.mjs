/**
 * Décisions du montage du film par profil (US-628), sans effet de bord : où commence chaque diapositive dans sa
 * prise, quelle prise est retenue, dans quel ordre le film les enchaîne, et quand poser chaque phrase. Les commandes
 * (synthèse vocale, ffmpeg) vivent dans `assembler-film-par-profil.mjs`.
 */

export const CADENCE = 25;
/** Un carton-titre tient quatre secondes : au-dessous de trois, la couleur du repère n'est pas un carton. */
const IMAGES_MINIMALES_DU_CARTON = 3 * CADENCE;
const SILENCE_FINAL = 0.6;
/** Au-delà, c'est la tenue du tournage qu'il faut allonger, non la dernière image. */
const PROLONGATION_MAXIMALE = 2;
const FILTRES_DE_VITESSE = /setpts|atempo|asetrate|itsscale|framestep|minterpolate|rubberband|(^|[^a-z])select=/;

/**
 * Les cartons d'une prise, à partir de la couleur moyenne du coin de chaque image (trois octets : rouge, vert, bleu).
 * Rend l'instant, en secondes, de la première image de chaque carton.
 */
export function trouverLesCartons(octets) {
  const debuts = [];
  let depuis = -1;
  const images = Math.floor(octets.length / 3);
  for (let image = 0; image <= images; image += 1) {
    const repere = image < images && octets[image * 3] > 170 && octets[image * 3 + 1] < 110 && octets[image * 3 + 2] > 170;
    if (repere && depuis < 0) depuis = image;
    if (!repere && depuis >= 0) {
      if (image - depuis >= IMAGES_MINIMALES_DU_CARTON) debuts.push(depuis / CADENCE);
      depuis = -1;
    }
  }
  return debuts;
}

/**
 * Situe chaque diapositive du journal dans sa vidéo. Refuse une prise où l'image et l'horloge ne disent pas la même
 * chose : un écart entre deux cartons serait une vidéo accélérée, ou coupée.
 */
export function situerLesDiapositives(journal, cartons) {
  const montrees = journal.filter((une) => une.cartonA !== null);
  if (montrees.length !== cartons.length) {
    throw new Error(`${cartons.length} cartons dans l'image, ${montrees.length} au journal.`);
  }
  return montrees.map((une, rang) => {
    const ecoule = (une.cartonA - montrees[0].cartonA) / 1000;
    const filme = cartons[rang] - cartons[0];
    if (Math.abs(ecoule - filme) > Math.max(0.5, ecoule * 0.01)) {
      throw new Error(`${une.id} : ${filme.toFixed(1)} s dans l'image pour ${ecoule.toFixed(1)} s au tournage.`);
    }
    return { ...une, debut: cartons[rang] };
  });
}

/** La dernière prise réussie de chaque diapositive; `prises` de la plus ancienne à la plus récente. */
export function retenirLesPrises(prises) {
  const retenues = new Map();
  for (const prise of prises) {
    for (const une of prise.diapositives) {
      if (une.statut === 'reussie') retenues.set(une.id, { ...une, video: prise.video });
    }
  }
  return retenues;
}

/** L'ordre du film (README § 4) : les actes, chacun une partie d'un profil. */
export function ordonnerLesActes(scenarios) {
  const actes = scenarios.flatMap((scenario) => scenario.parties.map((partie) => {
    const numero = Number(/\bacte (\d+)/i.exec(partie.place)?.[1]);
    if (!numero) throw new Error(`${scenario.profil} : « ${partie.place} » ne dit pas son acte.`);
    const rang = (id) => scenario.diapositives.findIndex((une) => une.id === id);
    const diapositives = scenario.diapositives.slice(rang(partie.premiere), rang(partie.derniere) + 1);
    return { numero, profil: scenario.profil.replace(/\s+/g, '-'), diapositives };
  }));
  return actes.sort((un, autre) => un.numero - autre.numero);
}

/** Durée de la diapositive montée : jamais raccourcie; prolongée au plus de deux secondes pour finir la phrase. */
export function planifierLaDiapositive(une, dureesDesPhrases) {
  const filmee = une.dureeMs / 1000;
  const finDeLaVoix = Math.max(0, ...une.phrases.map((phrase, rang) => phrase.debutMs / 1000 + dureesDesPhrases[rang]));
  const prolongation = Math.max(0, finDeLaVoix + SILENCE_FINAL - filmee);
  if (prolongation > PROLONGATION_MAXIMALE) {
    throw new Error(`${une.id} : la voix dépasse l'image de ${prolongation.toFixed(1)} s.`);
  }
  return { filmee, prolongation, total: filmee + prolongation };
}

/** Aucun argument de ffmpeg ne change la vitesse de l'image ni de la voix. */
export function refuserUnChangementDeVitesse(argumentsDeLaCommande) {
  const fautif = argumentsDeLaCommande.find((argument) => FILTRES_DE_VITESSE.test(argument));
  if (fautif) throw new Error(`Le montage ne change jamais la vitesse : « ${fautif} ».`);
  return argumentsDeLaCommande;
}

export function formaterDuree(secondes) {
  const deux = (valeur) => String(valeur).padStart(2, '0');
  const entier = Math.round(secondes);
  const heures = Math.floor(entier / 3600);
  const minutes = Math.floor((entier % 3600) / 60);
  return `${heures > 0 ? `${heures} h ` : ''}${deux(minutes)} min ${deux(entier % 60)} s`;
}

/** Fond du carton-titre et côté du coin où se peint le repère (`moteur/calques.ts`), bavures de l'encodage comprises. */
const FOND_DU_CARTON = '0x0b2f4a';
const COIN_DU_REPERE = 40;

/**
 * Le repère de synchronisation ne sert qu'au montage : son magenta prend la couleur du carton, dans ce seul coin, et
 * toute autre couleur y reste telle quelle. Filtre complexe de ffmpeg, de `entree` à `sortie`.
 */
export function effacerLeRepere(entree, sortie) {
  const coin = `${COIN_DU_REPERE}:${COIN_DU_REPERE}`;
  return `[${entree}]split=3[image][coin][teinte];`
    + `[teinte]crop=${coin}:0:0,drawbox=c=${FOND_DU_CARTON}:t=fill[fond];`
    + `[coin]crop=${coin}:0:0,colorkey=0xff00ff:0.35:0[sansRepere];`
    + `[fond][sansRepere]overlay=format=auto[propre];[image][propre]overlay=0:0:format=auto[${sortie}]`;
}

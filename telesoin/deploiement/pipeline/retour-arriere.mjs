// Décision de retour arrière, commune aux deux cibles (ADR-0162).
//
// Le retour arrière ramène les IMAGES et la configuration précédentes, jamais la base ni le coffre de clés : les
// migrations sont compatibles sur deux versions (09_deploiement § 9.3), une image plus ancienne que la base démarre;
// la base ne revient en arrière que par la restauration manuelle du vidage pris avant la mise à jour (doc 01, § 14.1).

export const ACTIONS = Object.freeze({
  AUCUNE: 'aucune',
  RETOUR_ARRIERE: 'retour-arriere',
  DEJA_FAIT: 'deja-fait',
  IMPOSSIBLE: 'impossible',
});

export function motifsDEchec({ miseEnPlace, sante, verification }) {
  return [
    ...(miseEnPlace ? [] : ['la mise en place a échoué']),
    ...(miseEnPlace && !sante ? ['les services ne sont pas devenus sains'] : []),
    ...(verification ?? []),
  ];
}

// miseEnPlace : helm ou compose a abouti; sante : sondes vertes; verification : échecs de l'essai de fumée;
// precedentExiste : une version a déjà tourné sur ce palier; retourAutomatique : la mise en place a déjà rétabli la
// version précédente d'elle-même (helm --atomic).
export function deciderLeRetourArriere(constat) {
  const motifs = motifsDEchec(constat);
  if (motifs.length === 0) return Object.freeze({ action: ACTIONS.AUCUNE, motifs });
  if (!constat.precedentExiste) return Object.freeze({ action: ACTIONS.IMPOSSIBLE, motifs: [...motifs, 'premier déploiement du palier : aucune version précédente'] });
  if (!constat.miseEnPlace && constat.retourAutomatique) return Object.freeze({ action: ACTIONS.DEJA_FAIT, motifs });
  return Object.freeze({ action: ACTIONS.RETOUR_ARRIERE, motifs });
}

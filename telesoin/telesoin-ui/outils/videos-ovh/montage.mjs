/**
 * Décisions du montage des vidéos narrées de la campagne OVH (ADR-0201), sans effet de bord : quels cas sont
 * retenus, combien de temps dure chaque vidéo une fois narrée, à quel critère elle appartient, et ce que dit le
 * manifeste. Les commandes (synthèse vocale, ffmpeg) vivent dans `assembler-videos-ovh.mjs`.
 */

/** La voix commence un peu après la première image : le début d'un cas est souvent l'écran de connexion. */
export const DECALAGE_DE_LA_VOIX = 0.6;
/** Silence laissé après la dernière phrase, sur la dernière image figée si l'essai est plus court que la voix. */
export const SILENCE_FINAL = 0.8;

const IDENTIFIANT = /^OVH-(M|\d+\.\d+)-(\d+)$/;

/**
 * Les cas de l'application mobile et le critère qu'ils démontrent, tels que les range la table de la section M de
 * `e2e/ovh/campagne-ovh.md` : la vitrine les montre sous ce critère, pas dans une section à part.
 */
export const CRITERE_DES_CAS_MOBILES = Object.freeze({ 'OVH-M-1': '6.4', 'OVH-M-2': '7.1', 'OVH-M-3': '4.5' });

/**
 * « OVH-3.4-2 » → « 3.4 »; un cas mobile → son critère; « OVH-M-7 » inconnu → « M ». Un identifiant d'une autre
 * forme est une erreur de campagne.
 */
export function critereDuCas(id) {
  const trouve = IDENTIFIANT.exec(id);
  if (!trouve) throw new Error(`Identifiant de cas inattendu : ${id}`);
  return CRITERE_DES_CAS_MOBILES[id] ?? trouve[1];
}

/** Ordre de la campagne : sections numériques dans l'ordre naturel (1.2 avant 1.10), le mobile (M) en dernier. */
export function comparerLesIdentifiants(un, autre) {
  const rang = (id) => {
    const [, critere, numero] = IDENTIFIANT.exec(id) ?? [];
    if (critere === undefined) return [Infinity, 0, 0];
    if (critere === 'M') return [Number.MAX_SAFE_INTEGER, 0, Number(numero)];
    const [section, sous] = critere.split('.').map(Number);
    return [section, sous, Number(numero)];
  };
  const [a, b] = [rang(un), rang(autre)];
  return a[0] - b[0] || a[1] - b[1] || a[2] - b[2];
}

/** Seuls les cas réussis et filmés sont montés; les autres sont exclus avec leur raison, que la vitrine affiche. */
export function trierLesCas(resultats) {
  const retenus = [];
  const exclus = [];
  for (const cas of [...resultats].sort((un, autre) => comparerLesIdentifiants(un.id, autre.id))) {
    if (cas.statut !== 'passed') exclus.push({ id: cas.id, titre: cas.titre, raison: `essai en échec (${cas.statut})` });
    else if (!cas.video) exclus.push({ id: cas.id, titre: cas.titre, raison: 'aucune vidéo enregistrée' });
    else retenus.push(cas);
  }
  return { retenus, exclus };
}

/** Le texte lu : la narration du cas, ou à défaut son titre — une vidéo de la campagne n'est jamais muette. */
export function texteAParler(cas) {
  const narration = (cas.narration ?? '').trim();
  return narration || `${cas.id}. ${cas.titre}.`;
}

/**
 * Durée du montage : l'essai à vitesse réelle, prolongé sur sa dernière image si la voix dure plus longtemps.
 * Rien n'est accéléré ni coupé.
 */
export function dureeDuMontage(dureeVideo, dureeVoix) {
  if (!(dureeVideo > 0)) throw new Error('La vidéo de l’essai est vide.');
  const total = Math.max(dureeVideo, DECALAGE_DE_LA_VOIX + Math.max(0, dureeVoix) + SILENCE_FINAL);
  return { total: arrondir(total), prolongation: arrondir(total - dureeVideo) };
}

/**
 * Narration synchronisée : chaque phrase posée à son moment dans l'essai (`debutMs`, mesuré par la campagne depuis la
 * première image). La vidéo n'est ni accélérée ni coupée; elle n'est prolongée sur sa dernière image que si la
 * dernière phrase finit après elle.
 *
 * @param {readonly { debutMs: number, dureeMs: number }[]} etapes
 * @returns {{ total: number, prolongation: number, retardsMs: number[] }}
 */
export function planDeLaVoix(etapes, dureeVideo) {
  if (!(dureeVideo > 0)) throw new Error('La vidéo de l’essai est vide.');
  if (etapes.length === 0) throw new Error('Aucune phrase à poser.');
  const retardsMs = etapes.map((phrase) => Math.max(0, Math.round(phrase.debutMs)));
  const finDeLaVoix = Math.max(...etapes.map((phrase, rang) => retardsMs[rang] + phrase.dureeMs)) / 1000;
  const total = Math.max(dureeVideo, finDeLaVoix + SILENCE_FINAL);
  return { total: arrondir(total), prolongation: arrondir(total - dureeVideo), retardsMs };
}

/** La narration synchronisée d'un cas, s'il en a une : ses phrases, dans l'ordre où elles sont dites. */
export function estSynchronise(cas) {
  return Array.isArray(cas.etapes) && cas.etapes.length > 0;
}

/** Durée minimale du film de présentation, demandée le 2026-12-10 : 50 minutes. */
export const DUREE_MINIMALE_DU_FILM = 50 * 60;

/** Refuse un film plus court que le plancher : la démonstration doit couvrir assez de gestes pour le tenir. */
export function verifierLaDureeDuFilm(duree, minimum = DUREE_MINIMALE_DU_FILM) {
  if (duree < minimum) {
    throw new Error(`Film de ${formaterDuree(duree)} : la présentation dure au moins ${formaterDuree(minimum)}.`);
  }
}

/** « 3725 » → « 1 h 02 min 05 s »; sert au journal et au manifeste. */
export function formaterDuree(secondes) {
  const entier = Math.round(secondes);
  const heures = Math.floor(entier / 3600);
  const minutes = Math.floor((entier % 3600) / 60);
  const reste = entier % 60;
  const deux = (n) => String(n).padStart(2, '0');
  return heures > 0 ? `${heures} h ${deux(minutes)} min ${deux(reste)} s` : `${minutes} min ${deux(reste)} s`;
}

/** Les cas montés regroupés par critère, dans l'ordre de la campagne. */
export function regrouperParCritere(cas) {
  const groupes = new Map();
  for (const un of [...cas].sort((a, b) => comparerLesIdentifiants(a.id, b.id))) {
    const critere = critereDuCas(un.id);
    groupes.set(critere, [...(groupes.get(critere) ?? []), un]);
  }
  return [...groupes].map(([critere, membres]) => ({
    critere,
    cas: membres.map((membre) => membre.id),
    duree: arrondir(membres.reduce((somme, membre) => somme + membre.duree, 0)),
  }));
}

/** Ce que la vitrine lit : chaque cas monté avec sa description écrite, les critères, le film, et les exclus. */
export function etablirLeManifeste({ montes, exclus, base = '', genereLe }) {
  const fichier = (chemin) => `${base}${chemin}`;
  const criteres = regrouperParCritere(montes).map((groupe) => ({
    ...groupe,
    video: fichier(`criteres/${groupe.critere}.mp4`),
  }));
  const duree = arrondir(montes.reduce((somme, cas) => somme + cas.duree, 0));
  return {
    campagne: 'OVH',
    genereLe,
    voix: 'Amélie (français du Canada)',
    duree,
    dureeLisible: formaterDuree(duree),
    film: montes.length > 0 ? { video: fichier('film/film-complet.mp4'), vignette: fichier('film/film-complet.jpg') } : null,
    criteres,
    cas: montes.map((cas) => ({
      id: cas.id,
      critere: critereDuCas(cas.id),
      titre: cas.titre,
      description: texteAParler(cas),
      duree: cas.duree,
      video: fichier(`cas/${cas.id}.mp4`),
      vignette: fichier(`cas/${cas.id}.jpg`),
      fichierDEssai: cas.fichierDEssai,
    })),
    exclus,
  };
}

/**
 * Le manifeste de la vitrine (forme « version 1 » de `videos-des-exigences.ts`) tiré du montage OVH : tous les
 * critères du Devis, chacun avec ses cas narrés (description écrite comprise) ou sans vidéo. Un cas exclu du
 * montage y figure comme non filmé, avec sa raison : la vitrine n'en cache aucun.
 *
 * @param {ReturnType<typeof etablirLeManifeste>} montage
 * @param {readonly { id: string, titre: string, statut: string, section: number, titreDeLaSection: string }[]} criteres
 */
export function manifesteDeLaVitrine(montage, criteres, base = '') {
  const video = (chemin, vignette, duree) => ({ mp4: chemin, poster: vignette, duree });
  const parCritere = new Map(montage.criteres.map((groupe) => [groupe.critere, groupe]));
  const decrits = criteres.map((critere) => {
    const groupe = parCritere.get(critere.id);
    const montes = montage.cas.filter((un) => un.critere === critere.id).map((un) => ({
      id: un.id, titre: un.titre, resultat: 'reussi', description: un.description, video: video(un.video, un.vignette, un.duree),
    }));
    const exclus = montage.exclus.filter((un) => critereDuCas(un.id) === critere.id)
      .map((un) => ({ id: un.id, titre: un.titre, resultat: 'non-filme', motif: un.raison }));
    return {
      id: critere.id, titre: critere.titre, statut: critere.statut, section: critere.section,
      titreDeLaSection: critere.titreDeLaSection,
      video: groupe ? video(groupe.video, montes[0]?.video.poster ?? '', groupe.duree) : null,
      cas: [...montes, ...exclus].sort((un, autre) => comparerLesIdentifiants(un.id, autre.id)),
    };
  });
  const tous = decrits.flatMap((critere) => critere.cas);
  const reussis = tous.filter((un) => un.resultat === 'reussi').length;
  return {
    version: 1,
    genereLe: montage.genereLe,
    base,
    totaux: {
      criteres: criteres.length, cas: tous.length, applicables: tous.length, reussis, echoues: 0,
      nonFilmes: tous.length - reussis, nonApplicables: 0, dureeDuFilm: montage.duree,
    },
    film: montage.film ? video(montage.film.video, montage.film.vignette, montage.duree) : null,
    criteres: decrits,
  };
}

function arrondir(valeur) {
  return Math.round(valeur * 10) / 10;
}

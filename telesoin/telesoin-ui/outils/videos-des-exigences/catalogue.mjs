/**
 * Catalogue des cas filmés : ce que la vitrine montre, critère par critère (ADR-0147, US-546).
 *
 * Fonctions pures, sans ffmpeg ni disque : elles lisent les données de la campagne des exigences fonctionnelles —
 * trois fichiers JSON écrits à trois moments, donc à trois formes — et les ramènent à une seule, puis y joignent le
 * résultat de chaque cas tel que le rapporteur l'a noté. Le cas filmé, son titre et sa non-applicabilité viennent
 * des mêmes données que l'essai : la vitrine ne peut pas décrire un cas autrement qu'il n'a été joué.
 */

/** Un identifiant de critère « 7.12 » rangé après « 7.2 », non avant. */
export function comparerLesIdentifiants(un, autre) {
  return un.localeCompare(autre, 'fr', { numeric: true });
}

/** Sections 1 à 4 : les cas sont rangés sous leur critère, la non-applicabilité est un motif en texte. */
function lireLesSectionsUnAQuatre(donnees) {
  return donnees.criteres.map((critere) => ({
    id: critere.id,
    titre: critere.titre,
    statut: critere.statut,
    cas: critere.cas.map((cas) => ({
      id: cas.id,
      titre: cas.titre,
      compte: cas.compte ?? null,
      nonApplicable: cas.nonApplicable ?? null,
    })),
  }));
}

/** Sections 5 et suivantes : les cas sont à plat, rattachés par « critere ». */
function lireLesCasAPlat(donnees, motifDe) {
  return donnees.criteres.map((critere) => ({
    id: critere.id,
    titre: critere.titre,
    statut: critere.statut,
    cas: donnees.cas
      .filter((cas) => cas.critere === critere.id)
      .map((cas) => ({ id: cas.id, titre: cas.titre, compte: cas.compte ?? null, nonApplicable: motifDe(cas) })),
  }));
}

/** Motif de non-applicabilité des sections 5 et 6 : « applicable: false » et son motif. */
function motifDesSectionsCinqEtSix(cas) {
  return cas.applicable === false ? (cas.motifNonApplicable ?? '') : null;
}

/** Motif de non-applicabilité des sections 7 à 12 : un objet { motif, resteDansLaMatrice }. */
function motifDesSectionsSeptADouze(cas) {
  return cas.nonApplicable ? cas.nonApplicable.motif : null;
}

/**
 * Les critères des sections 1 à 12, avec leurs cas, sous une seule forme.
 *
 * @param {{ unAQuatre: object, cinqASix: object, septADouze: object }} donnees les trois fichiers de la campagne
 */
export function lireLesCriteres({ unAQuatre, cinqASix, septADouze }) {
  return [
    ...lireLesSectionsUnAQuatre(unAQuatre),
    ...lireLesCasAPlat(cinqASix, motifDesSectionsCinqEtSix),
    ...lireLesCasAPlat(septADouze, motifDesSectionsSeptADouze),
  ].sort((un, autre) => comparerLesIdentifiants(un.id, autre.id));
}

/**
 * Titres des sections 1 à 12, lus dans la matrice des exigences (« ### 7. Validation et suivi… »).
 *
 * @param {string} matrice le texte de la matrice
 */
export function lireLesSections(matrice) {
  const sections = new Map();
  for (const [, numero, titre] of matrice.matchAll(/^### (\d+)\. (.+)$/gm)) {
    const rang = Number(numero);
    if (rang >= 1 && rang <= 12 && !sections.has(rang)) {
      sections.set(rang, titre.trim());
    }
  }
  return sections;
}

/**
 * Ce que la vitrine dit d'un cas, d'après son résultat.
 *
 * Un cas en échec n'a pas de vidéo : montrer l'enregistrement d'un essai qui échoue serait présenter comme une
 * fonction ce qui n'en est pas une. Un cas applicable jamais joué est dit « non filmé », non passé sous silence.
 */
export function resultatDuCas(cas, resultat) {
  if (cas.nonApplicable !== null) {
    return 'non-applicable';
  }
  if (resultat === undefined) {
    return 'non-filme';
  }
  if (resultat.statut !== 'passed') {
    return 'echoue';
  }
  return resultat.video ? 'reussi' : 'non-filme';
}

/**
 * Le catalogue : critères rangés par section, chaque cas avec son résultat.
 *
 * @param {ReturnType<typeof lireLesCriteres>} criteres
 * @param {Map<number, string>} sections
 * @param {readonly { id: string, statut: string, video: string | null, dureeMs: number }[]} resultats
 */
export function etablirLeCatalogue(criteres, sections, resultats) {
  const parCas = new Map(resultats.map((resultat) => [resultat.id, resultat]));
  return criteres.map((critere) => ({
    ...critere,
    section: Number(critere.id.split('.')[0]),
    titreDeLaSection: sections.get(Number(critere.id.split('.')[0])) ?? '',
    cas: critere.cas
      .map((cas) => ({ ...cas, resultat: resultatDuCas(cas, parCas.get(cas.id)), source: parCas.get(cas.id) ?? null }))
      .sort((un, autre) => comparerLesIdentifiants(un.id, autre.id)),
  }));
}

/** Les cas d'un catalogue dont la vidéo est montrée. */
export function casFilmes(catalogue) {
  return catalogue.flatMap((critere) => critere.cas.filter((cas) => cas.resultat === 'reussi'));
}

/**
 * Totaux annoncés par la vitrine et par le rapport d'assemblage.
 *
 * @param {ReturnType<typeof etablirLeCatalogue>} catalogue
 */
export function compterLesCas(catalogue) {
  const tous = catalogue.flatMap((critere) => critere.cas);
  const compter = (resultat) => tous.filter((cas) => cas.resultat === resultat).length;
  return {
    criteres: catalogue.length,
    cas: tous.length,
    applicables: tous.length - compter('non-applicable'),
    reussis: compter('reussi'),
    echoues: compter('echoue'),
    nonFilmes: compter('non-filme'),
    nonApplicables: compter('non-applicable'),
  };
}

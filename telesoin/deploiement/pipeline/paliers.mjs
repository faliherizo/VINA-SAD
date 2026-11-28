// Paliers de livraison (ADR-0162) : dev (développement et essais unitaires), preprod, prod.
//
// Un palier dit d'où une version peut venir (référence git), ce qu'elle doit avoir franchi (palier inférieur), si une
// personne doit approuver le déploiement, et l'environnement que l'application doit déclarer une fois déployée
// (Devis 16.12, ADR-0086). Les deux orchestrateurs (GitHub Actions, Azure DevOps) lisent ces règles ici : aucune
// n'est recopiée dans leur YAML, d'où un comportement identique.

export class ErreurDePalier extends Error {}

export const CIBLES = Object.freeze(['azure', 'ovh']);

const BRANCHES_D_INTEGRATION = /^refs\/heads\/(develop|main)$/;
const BRANCHE_PRINCIPALE = /^refs\/heads\/main$/;
const ETIQUETTE_DE_VERSION = /^refs\/tags\/v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$/;

const DEFINITIONS = [
  {
    nom: 'dev', rang: 0, precedent: null, exigeApprobation: false, exigeEtiquetteSignee: false,
    environnement: 'developpement', referencesAdmises: [BRANCHES_D_INTEGRATION, ETIQUETTE_DE_VERSION],
    valeursHelm: ['values-dev.yaml'], projetOvh: 'telesoin-dev', racineOvh: 'telesoin-dev',
  },
  {
    nom: 'preprod', rang: 1, precedent: 'dev', exigeApprobation: true, exigeEtiquetteSignee: false,
    environnement: 'recette', referencesAdmises: [BRANCHE_PRINCIPALE, ETIQUETTE_DE_VERSION],
    valeursHelm: ['values-preprod.yaml'], projetOvh: 'telesoin-preprod', racineOvh: 'telesoin-preprod',
  },
  {
    // Sur OVH, « prod » est le serveur de démonstration existant (ADR-0133) : jamais de données réelles.
    nom: 'prod', rang: 2, precedent: 'preprod', exigeApprobation: true, exigeEtiquetteSignee: true,
    environnement: 'production', referencesAdmises: [ETIQUETTE_DE_VERSION],
    valeursHelm: ['values-production.yaml'], projetOvh: 'telesoin', racineOvh: 'telesoin',
  },
];

export class Palier {
  #definition;

  constructor(definition) {
    this.#definition = definition;
    Object.freeze(this);
  }

  static depuis(nom) {
    const definition = DEFINITIONS.find((d) => d.nom === nom);
    if (!definition) {
      throw new ErreurDePalier(`palier inconnu « ${nom ?? ''} » : paliers admis ${noms().join(', ')}`);
    }
    return new Palier(definition);
  }

  static tous() {
    return DEFINITIONS.map((d) => new Palier(d));
  }

  get nom() { return this.#definition.nom; }
  get rang() { return this.#definition.rang; }
  get exigeApprobation() { return this.#definition.exigeApprobation; }
  get exigeEtiquetteSignee() { return this.#definition.exigeEtiquetteSignee; }
  get environnement() { return this.#definition.environnement; }
  get valeursHelm() { return [...this.#definition.valeursHelm]; }
  get projetOvh() { return this.#definition.projetOvh; }
  get racineOvh() { return this.#definition.racineOvh; }

  get precedent() {
    return this.#definition.precedent ? Palier.depuis(this.#definition.precedent) : null;
  }

  admetLaReference(reference) {
    return this.#definition.referencesAdmises.some((motif) => motif.test(reference ?? ''));
  }

  estAuDessusDe(autre) {
    return this.rang > autre.rang;
  }
}

export function noms() {
  return DEFINITIONS.map((d) => d.nom);
}

export function verifierLaCible(cible) {
  if (!CIBLES.includes(cible)) {
    throw new ErreurDePalier(`cible inconnue « ${cible ?? ''} » : cibles admises ${CIBLES.join(', ')}`);
  }
  return cible;
}

// Version portée par les images et affichée par l'interface : celle de l'étiquette (v1.2.3 → 1.2.3), sinon la branche
// et l'empreinte courte du commit — jamais « latest », qui rendrait le retour arrière impossible (doc 01, § 15).
export function versionDeLaReference(reference, commit) {
  const etiquette = (reference ?? '').match(ETIQUETTE_DE_VERSION);
  if (etiquette) return `${etiquette[1]}.${etiquette[2]}.${etiquette[3]}`;
  const branche = (reference ?? '').match(/^refs\/heads\/([A-Za-z0-9._-]+)$/);
  if (!branche || !/^[0-9a-f]{7,40}$/.test(commit ?? '')) {
    throw new ErreurDePalier(`référence « ${reference ?? ''} » ou commit « ${commit ?? ''} » inexploitable`);
  }
  return `0.0.0-${branche[1].replace(/[^A-Za-z0-9-]/g, '-')}.${commit.slice(0, 12)}`;
}

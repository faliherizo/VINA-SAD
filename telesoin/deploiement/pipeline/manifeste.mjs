// Manifeste de livraison : la version et les images construites UNE fois, désignées par empreinte (ADR-0162).
//
// Une étiquette se déplace, une empreinte non : promouvoir « telesoin-api:1.2.3 » pourrait déployer en production
// autre chose que ce qui a été essayé en préproduction. Le manifeste refuse donc toute image sans empreinte.

export class ErreurDeManifeste extends Error {}

// Les quatre images de Télésoin : API, interface, base (PostgreSQL + outillage, migrations sur AKS), outillage des
// sauvegardes et des certificats (Compose sur OVH).
export const IMAGES_ATTENDUES = Object.freeze(['api', 'ui', 'base', 'outillage']);

const REFERENCE = /^((?:[a-z0-9.-]+(?::\d+)?)(?:\/[a-z0-9._-]+)*)\/([a-z0-9._-]+)@(sha256:[0-9a-f]{64})$/;
// Valeur d'étiquette Kubernetes (app.kubernetes.io/version) : 63 caractères au plus, sans « + ».
const VERSION = /^[0-9A-Za-z][0-9A-Za-z._-]{0,62}$/;

export class ImagePromue {
  constructor(nom, reference) {
    const decoupe = REFERENCE.exec(reference ?? '');
    if (!decoupe) {
      throw new ErreurDeManifeste(`image « ${nom} » : « ${reference ?? ''} » n'est pas <registre>/<dépôt>@sha256:<empreinte>`);
    }
    this.nom = nom;
    this.reference = reference;
    this.registre = decoupe[1];
    this.depot = decoupe[2];
    this.empreinte = decoupe[3];
    Object.freeze(this);
  }
}

export class ManifesteDeLivraison {
  constructor(version, images) {
    if (!VERSION.test(version ?? '')) throw new ErreurDeManifeste(`version invalide « ${version ?? ''} »`);
    const manquantes = IMAGES_ATTENDUES.filter((nom) => !images[nom]);
    if (manquantes.length) throw new ErreurDeManifeste(`images manquantes au manifeste : ${manquantes.join(', ')}`);
    this.version = version;
    this.images = IMAGES_ATTENDUES.map((nom) => new ImagePromue(nom, images[nom]));
    Object.freeze(this.images);
    Object.freeze(this);
  }

  static lire(texte) {
    let donnees;
    try {
      donnees = JSON.parse(texte);
    } catch {
      throw new ErreurDeManifeste('manifeste illisible : JSON attendu {"version": …, "images": {…}}');
    }
    return new ManifesteDeLivraison(donnees?.version, donnees?.images ?? {});
  }

  image(nom) {
    return this.images.find((i) => i.nom === nom);
  }

  // Un seul registre : le chart Helm n'en connaît qu'un (images.registre).
  registreUnique() {
    const registres = [...new Set(this.images.map((i) => i.registre))];
    if (registres.length !== 1) throw new ErreurDeManifeste(`images de plusieurs registres : ${registres.join(', ')}`);
    return registres[0];
  }

  enJson() {
    return `${JSON.stringify({ version: this.version, images: Object.fromEntries(this.images.map((i) => [i.nom, i.reference])) })}\n`;
  }
}

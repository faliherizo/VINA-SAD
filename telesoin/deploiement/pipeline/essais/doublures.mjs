// Doublures partagées par les essais de deploiement/pipeline (hors couverture : outillage d'essai, sans décision).
import { IMAGES_ATTENDUES, ManifesteDeLivraison } from '../manifeste.mjs';

export const EMPREINTE = `sha256:${'a'.repeat(64)}`;

export function images(registre = 'acrtelesoin.azurecr.io') {
  return Object.fromEntries(IMAGES_ATTENDUES.map((nom, i) => [nom, `${registre}/telesoin-${nom}@sha256:${String(i).repeat(64)}`]));
}

export function manifeste(version = '1.2.3', registre) {
  return new ManifesteDeLivraison(version, images(registre));
}

// Exécuteur de doublure : chaque appel est retenu; « repondre » choisit le résultat (défaut : réussite, sortie vide).
export class ExecuteurDeDoublure {
  constructor(repondre = () => ({})) {
    this.repondre = repondre;
    this.appels = [];
  }

  executer(argv, options = {}) {
    this.appels.push({ argv, ...options });
    return { code: 0, sortie: '', erreur: '', ...this.repondre(argv, options) };
  }

  lignes() {
    return this.appels.map((a) => a.argv.join(' '));
  }
}

// Enveloppe DSSE telle que « cosign verify-attestation » l'écrit, une par ligne.
export function enveloppe(predicat, empreintes, predicateType) {
  const enonce = { _type: 'https://in-toto.io/Statement/v1', predicateType, subject: empreintes.map((e) => ({ name: 'x', digest: { sha256: e.replace('sha256:', '') } })), predicate: predicat };
  return JSON.stringify({ payloadType: 'application/vnd.in-toto+json', payload: Buffer.from(JSON.stringify(enonce)).toString('base64'), signatures: [{ sig: 'x' }] });
}

// Réponse HTTP minimale (fetch).
export function reponse(status, texte = '') {
  return { status, text: async () => texte };
}

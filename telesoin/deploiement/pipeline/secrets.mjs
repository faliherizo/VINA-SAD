// Amorçage et rotation des secrets d'un palier au Key Vault (ADR-0162; noms : secrets.objetsKeyVault de values.yaml).
//
// Chaque secret produit ici est tiré au hasard par le poste qui exécute (CSPRNG), versé au Key Vault par l'entrée
// standard, et n'est jamais affiché. Un secret déjà présent n'est pas touché (amorçage rejouable), sauf rotation
// demandée nommément. Ne sont PAS produits ici, et le script le dit :
//   - le certificat et l'autorité des liens internes (certificats du Key Vault, ADR-0131) : émis par l'autorité de
//     l'exploitation;
//   - les mots de passe de la base ne se « tournent » pas d'ici : il faut aussi changer le rôle PostgreSQL
//     (ALTER ROLE), procédure de l'exploitation — la rotation les refuse.

import { randomBytes } from 'node:crypto';

export class ErreurDeSecret extends Error {}

const AU_HASARD = (aleatoire) => () => aleatoire(32).toString('hex');

export const SECRETS_PRODUITS = Object.freeze({
  'telesoin-bd-proprietaire-motdepasse': { rotation: false },
  'telesoin-bd-execution-motdepasse': { rotation: false },
  'telesoin-media-cle': { rotation: true, prefixe: 'telesoin-' },
  'telesoin-media-secret': { rotation: true },
  'telesoin-relais-secret': { rotation: true },
  'telesoin-courtier-motdepasse': { rotation: true },
  'telesoin-courtier-grappe-motdepasse': { rotation: true },
  'telesoin-supervision-jeton': { rotation: true },
  'telesoin-alertmanager-jeton': { rotation: true },
  // Clé des défis anti-robot de la demande d'accès au portail (US-650) : la même pour toutes les instances de l'API.
  'telesoin-demandes-d-acces-cle-du-defi': { rotation: true },
  // Base embarquée du géocodeur (ADR-0277) : fixé à l'import de l'extrait, comme ceux de la base de Télésoin.
  'telesoin-geocodeur-motdepasse': { rotation: false },
});

// Fournis par l'exploitation : les certificats internes, émis par son autorité, et la clé d'accès d'Azure Cache for
// Redis (grappe du serveur média, ADR-0210), émise par Azure — un mot de passe tiré ici ne lui serait pas reconnu.
export const SECRETS_FOURNIS = Object.freeze(['telesoin-autorite-interne', 'telesoin-certificat-interne', 'telesoin-media-redis-motdepasse']);

const NOM_DE_COFFRE = /^[A-Za-z][A-Za-z0-9-]{1,22}[A-Za-z0-9]$/;

export function verifierLeCoffre(nom) {
  if (!NOM_DE_COFFRE.test(nom ?? '')) throw new ErreurDeSecret(`nom de Key Vault invalide « ${nom ?? ''} » (3 à 24 caractères)`);
  return nom;
}

export function verifierLaRotation(noms) {
  const refuses = noms.filter((n) => !SECRETS_PRODUITS[n]?.rotation);
  if (refuses.length) {
    throw new ErreurDeSecret(`rotation refusée pour : ${refuses.join(', ')} (inconnus, ou mots de passe de la base : procédure de l'exploitation)`);
  }
  return noms;
}

export function etapesDesSecrets({ coffre, rotation = [] }, { aleatoire = randomBytes } = {}) {
  verifierLeCoffre(coffre);
  const aTourner = new Set(verifierLaRotation(rotation));
  return Object.entries(SECRETS_PRODUITS).map(([nom, { prefixe = '' }]) => ({
    titre: `${aTourner.has(nom) ? 'rotation' : 'amorçage'} du secret ${nom} (${coffre})`,
    lire: ['az', 'keyvault', 'secret', 'show', '--vault-name', coffre, '--name', nom, '--query', 'id', '-o', 'tsv'],
    creer: ['az', 'keyvault', 'secret', 'set', '--vault-name', coffre, '--name', nom, '--file', '/dev/stdin', '--encoding', 'utf-8', '--output', 'none'],
    entree: () => `${prefixe}${AU_HASARD(aleatoire)()}`,
    toujours: aTourner.has(nom),
  }));
}

export function rappelsApresLesSecrets({ rotation = [] }) {
  return [
    `À fournir (non produits ici) : ${SECRETS_FOURNIS.join(', ')} — certificats émis par l'autorité de l'exploitation, clé d'accès d'Azure Cache for Redis.`,
    'Le mot de passe du propriétaire du schéma est celui de l\'administrateur du Flexible Server : le créer avec lui.',
    ...(rotation.length ? ['Rotation : relire les secrets dans les pods — kubectl -n telesoin rollout restart deployment/api statefulset/courtier-temps-reel deployment/media'] : []),
  ];
}

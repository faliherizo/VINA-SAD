// Réglages du client de relevé des horaires (Devis 17.6, ADR-0231), lus de l'environnement et validés au départ :
// une erreur de réglage arrête le client tout de suite, plutôt qu'à 02 h 30 la nuit suivante.
import { readFileSync } from 'node:fs';

export class ErreurDeReglage extends Error {
  constructor(message) {
    super(message);
    this.name = 'ErreurDeReglage';
  }
}

const HEURE = /^([01]\d|2[0-3]):([0-5]\d)$/;

function exiger(env, nom) {
  const valeur = (env[nom] ?? '').trim();
  if (!valeur) throw new ErreurDeReglage(`${nom} est requis.`);
  return valeur;
}

function entier(env, nom, defaut, minimum, maximum) {
  const brut = (env[nom] ?? '').trim();
  if (!brut) return defaut;
  const valeur = Number(brut);
  if (!Number.isInteger(valeur) || valeur < minimum || valeur > maximum) {
    throw new ErreurDeReglage(`${nom} doit être un entier de ${minimum} à ${maximum} (reçu « ${brut} »).`);
  }
  return valeur;
}

function adresseHttps(env, nom, permettreHttp) {
  const valeur = exiger(env, nom).replace(/\/+$/, '');
  let url;
  try {
    url = new URL(valeur);
  } catch {
    throw new ErreurDeReglage(`${nom} n'est pas une adresse : « ${valeur} ».`);
  }
  if (url.protocol !== 'https:' && !(permettreHttp && url.protocol === 'http:')) {
    throw new ErreurDeReglage(`${nom} doit être en https (TELESOIN_RELEVE_PERMETTRE_HTTP=oui pour un essai local).`);
  }
  return valeur;
}

/* Le secret se lit d'un fichier monté (secret Docker ou Kubernetes) de préférence à une variable, que « docker
   inspect » montrerait. */
function secret(env, lire) {
  const fichier = (env.TELESOIN_RELEVE_CLIENT_SECRET_FICHIER ?? '').trim();
  if (fichier) {
    const valeur = lire(fichier).trim();
    if (!valeur) throw new ErreurDeReglage(`Le fichier ${fichier} ne contient aucun secret.`);
    return valeur;
  }
  return exiger(env, 'TELESOIN_RELEVE_CLIENT_SECRET');
}

function heure(env) {
  const brut = (env.TELESOIN_RELEVE_HEURE ?? '02:30').trim();
  const trouve = HEURE.exec(brut);
  if (!trouve) throw new ErreurDeReglage(`TELESOIN_RELEVE_HEURE doit être HH:MM (reçu « ${brut} »).`);
  return { heures: Number(trouve[1]), minutes: Number(trouve[2]) };
}

function fuseau(env) {
  const valeur = (env.TELESOIN_RELEVE_FUSEAU ?? 'America/Toronto').trim();
  try {
    new Intl.DateTimeFormat('fr-CA', { timeZone: valeur });
  } catch {
    throw new ErreurDeReglage(`TELESOIN_RELEVE_FUSEAU n'est pas un fuseau IANA : « ${valeur} ».`);
  }
  return valeur;
}

/** Lit et valide les réglages; `lire` est injecté pour les essais. */
export function lireLaConfiguration(env = process.env, lire = (chemin) => readFileSync(chemin, 'utf8')) {
  const permettreHttp = (env.TELESOIN_RELEVE_PERMETTRE_HTTP ?? '').trim() === 'oui';
  return Object.freeze({
    api: adresseHttps(env, 'TELESOIN_RELEVE_API', permettreHttp),
    jeton: adresseHttps(env, 'TELESOIN_RELEVE_JETON_URL', permettreHttp),
    client: exiger(env, 'TELESOIN_RELEVE_CLIENT_ID'),
    secret: secret(env, lire),
    scope: (env.TELESOIN_RELEVE_SCOPE ?? 'telesoin.horaires.relever').trim(),
    dossier: (env.TELESOIN_RELEVE_DOSSIER ?? '/releves').trim(),
    heure: heure(env),
    fuseau: fuseau(env),
    conservationJours: entier(env, 'TELESOIN_RELEVE_CONSERVATION_JOURS', 30, 1, 3650),
    taille: entier(env, 'TELESOIN_RELEVE_TAILLE', 1000, 1, 5000),
    joursAvant: entier(env, 'TELESOIN_RELEVE_JOURS_AVANT', null, 0, 92),
    joursApres: entier(env, 'TELESOIN_RELEVE_JOURS_APRES', null, 0, 92),
    essais: entier(env, 'TELESOIN_RELEVE_ESSAIS', 5, 1, 20),
    delaiInitialMs: entier(env, 'TELESOIN_RELEVE_DELAI_INITIAL_MS', 5000, 0, 600000),
    delaiDeReponseSecondes: entier(env, 'TELESOIN_RELEVE_DELAI_DE_REPONSE_SECONDES', 60, 1, 600),
  });
}

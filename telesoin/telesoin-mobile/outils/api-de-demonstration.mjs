#!/usr/bin/env node
/*
 * Doublure HTTP de l'API Télésoin pour la démonstration sur simulateur et émulateur (ADR-0132).
 *
 * Pourquoi une doublure plutôt que la pile : les parcours éprouvent l'application native (trousseau, coffre, réseau,
 * configuration gérée), non le serveur, déjà éprouvé sur PostgreSQL par ses propres essais. Les essais Playwright
 * du rendu web simulent l'API dans le navigateur (`page.route`); une application native n'a pas ce crochet, il lui
 * faut un vrai serveur HTTP. Celui-ci ne sert que les adresses que l'intervenant appelle, avec les formes des
 * contrats de `src/services/contrats.ts` et `src/intervenant/contrats.ts`.
 *
 * Commandes de pilotage, hors `/api` : `POST /__controle/hors-ligne` (`{"actif":true}` : chaque requête `/api` voit
 * sa connexion coupée, comme sans réseau), `GET /__controle/etat` (saisies reçues), `POST /__controle/reinitialiser`.
 *
 * Usage : node outils/api-de-demonstration.mjs [port] [fichier de données]. N'écoute que 127.0.0.1.
 */
import { createServer } from 'node:http';
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const ICI = dirname(fileURLToPath(import.meta.url));
const PORT = Number(process.argv[2] ?? 8089);
const DONNEES = JSON.parse(readFileSync(process.argv[3] ?? join(ICI, '..', '.maestro', 'donnees', 'demonstration.json'),
  'utf8'));
const TEMOIN = 'TELESOIN_SESSION=demonstration; Path=/; HttpOnly; SameSite=Strict';

/** Les dates du paquet suivent le jour de la démonstration : une route d'hier ne s'afficherait pas (« autre-jour »). */
function datesDuJour(valeur, maintenant) {
  // Le jour local de l'appareil, non celui de Greenwich : passé 19 h à Québec, ce n'est plus le même.
  const deuxChiffres = (nombre) => String(nombre).padStart(2, '0');
  const jour = `${maintenant.getFullYear()}-${deuxChiffres(maintenant.getMonth() + 1)}-${deuxChiffres(maintenant.getDate())}`;
  return JSON.parse(JSON.stringify(valeur)
    .replaceAll('"AUJOURDHUI"', JSON.stringify(jour))
    .replaceAll('"MAINTENANT"', JSON.stringify(maintenant.toISOString())));
}

function nouvelEtat() {
  return { horsLigne: false, sessionOuverte: false, saisies: [], requetes: [] };
}

let etat = nouvelEtat();

function repondre(reponse, statut, corps, entetes = {}) {
  const texte = corps === undefined ? '' : JSON.stringify(corps);
  reponse.writeHead(statut, { 'Content-Type': 'application/json; charset=utf-8', ...entetes });
  reponse.end(texte);
}

async function lireLeCorps(requete) {
  const morceaux = [];
  for await (const morceau of requete) {
    morceaux.push(morceau);
  }
  const texte = Buffer.concat(morceaux).toString('utf8');
  return texte ? JSON.parse(texte) : null;
}

/** Accuse chaque saisie une fois; une saisie déjà reçue (même identifiant client) est dite telle, sans doublon. */
function synchroniser(saisies) {
  return saisies.map((saisie) => {
    const dejaRecue = etat.saisies.some((connue) => connue.identifiantClient === saisie.identifiantClient);
    if (!dejaRecue) {
      etat.saisies.push({ ...saisie, recueA: new Date().toISOString() });
    }
    return { identifiantClient: saisie.identifiantClient, issue: 'APPLIQUEE', dejaRecue, motif: null, tache: null };
  });
}

const ROUTES = {
  'POST /api/session': async (requete, reponse) => {
    const corps = await lireLeCorps(requete);
    if (corps?.identifiant !== DONNEES.compte.identifiant || corps?.motDePasse !== DONNEES.compte.motDePasse) {
      return repondre(reponse, 401, { detail: 'Identifiants refusés' });
    }
    etat.sessionOuverte = true;
    return repondre(reponse, 200, DONNEES.session, { 'Set-Cookie': TEMOIN });
  },
  'GET /api/session': (_requete, reponse) => (etat.sessionOuverte
    ? repondre(reponse, 200, DONNEES.session)
    : repondre(reponse, 401, { detail: 'Aucune session' })),
  'DELETE /api/session': (_requete, reponse) => {
    etat.sessionOuverte = false;
    return repondre(reponse, 204);
  },
  'GET /api/navigation': (_requete, reponse) =>
    repondre(reponse, 200, DONNEES.navigation.map((chemin) => ({ chemin, module: 'demonstration' }))),
  'GET /api/navigation/modules': (_requete, reponse) => repondre(reponse, 200, DONNEES.modules),
  'GET /api/terrain/tournee': (_requete, reponse) => repondre(reponse, 200, datesDuJour(DONNEES.tournee, new Date())),
  'POST /api/terrain/synchronisations': async (requete, reponse) => {
    const corps = await lireLeCorps(requete);
    return repondre(reponse, 200, { resultats: synchroniser(corps?.saisies ?? []) });
  },
  'PUT /api/notifications/appareils': (_requete, reponse) => repondre(reponse, 204),
  'POST /__controle/hors-ligne': async (requete, reponse) => {
    etat.horsLigne = (await lireLeCorps(requete))?.actif === true;
    return repondre(reponse, 200, { horsLigne: etat.horsLigne });
  },
  'GET /__controle/etat': (_requete, reponse) => repondre(reponse, 200, etat),
  'POST /__controle/reinitialiser': (_requete, reponse) => {
    etat = nouvelEtat();
    return repondre(reponse, 200, etat);
  },
};

const serveur = createServer((requete, reponse) => {
  const chemin = new URL(requete.url, 'http://localhost').pathname;
  const cle = `${requete.method} ${chemin}`;
  if (chemin.startsWith('/api/')) {
    etat.requetes.push(cle);
    if (etat.horsLigne) {
      // Ni réponse ni statut : l'application voit l'échec de « fetch » d'un réseau absent, non un refus du serveur.
      requete.socket.destroy();
      return;
    }
  }
  console.log(new Date().toISOString(), cle);
  const route = ROUTES[cle];
  if (!route) {
    return repondre(reponse, 404, { detail: `Adresse absente de la doublure : ${cle}` });
  }
  Promise.resolve(route(requete, reponse)).catch((erreur) => repondre(reponse, 500, { detail: String(erreur) }));
});

serveur.listen(PORT, '127.0.0.1', () => console.log(`Doublure de l'API à l'écoute sur http://127.0.0.1:${PORT}`));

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
 * sa connexion coupée, comme sans réseau), `POST /__controle/navigation` (`{"onglets":[…]}` : les onglets que le
 * serveur ouvre, pour les parcours des écrans de l'intervenante, US-589 à US-593), `GET /__controle/etat` (saisies et
 * messages reçus), `POST /__controle/reinitialiser`.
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
  return { horsLigne: false, sessionOuverte: false, saisies: [], requetes: [], navigation: null, messages: [],
    transitions: [], consultees: [] };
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

/** Les tâches de l'équipe, l'échéance placée d'après le jour de la démonstration (décalage en jours, heure locale). */
function tachesDuJour(maintenant) {
  return DONNEES.equipe.taches.map(({ decalageEnJours, heure, ...tache }) => {
    const [heures, minutes] = heure.split(':').map(Number);
    const echeance = new Date(maintenant);
    echeance.setDate(echeance.getDate() + decalageEnJours);
    echeance.setHours(heures, minutes, 0, 0);
    // US-632 : « à voir » tant qu'elle ne l'a pas ouverte dans cette démonstration.
    return { ...tache, echeance: echeance.toISOString(), aVoir: !etat.consultees.includes(tache.identifiant) };
  });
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
    repondre(reponse, 200, (etat.navigation ?? DONNEES.navigation).map((chemin) => ({ chemin, module: 'demonstration' }))),
  'GET /api/navigation/modules': (_requete, reponse) => repondre(reponse, 200, DONNEES.modules),
  'GET /api/terrain/tournee': (_requete, reponse) => repondre(reponse, 200, datesDuJour(DONNEES.tournee, new Date())),
  'POST /api/terrain/synchronisations': async (requete, reponse) => {
    const corps = await lireLeCorps(requete);
    return repondre(reponse, 200, { resultats: synchroniser(corps?.saisies ?? []) });
  },
  'PUT /api/notifications/appareils': (_requete, reponse) => repondre(reponse, 204),
  'GET /api/taches/compteurs': (_requete, reponse) => {
    const taches = tachesDuJour(new Date());
    return repondre(reponse, 200, { ouvertes: taches.length, enRetard: taches.filter((t) => t.enRetard).length,
      faitesTrenteJours: 0, aVoir: taches.filter((t) => t.aVoir).length });
  },
  'GET /api/taches': (requete, reponse) => {
    const voulu = new URL(requete.url, 'http://localhost').searchParams.get('etat');
    return repondre(reponse, 200, { elements: tachesDuJour(new Date()).filter((t) => !voulu || t.etat === voulu), page: 0 });
  },
  'GET /api/signatures/a-traiter': (_requete, reponse) => repondre(reponse, 200, []),
  'GET /api/echanges': (_requete, reponse) => repondre(reponse, 200, { discussions: DONNEES.equipe.discussions,
    nonLus: DONNEES.equipe.discussions.reduce((somme, d) => somme + d.nonLus, 0), peutCreerUnGroupe: false }),
  'POST /__controle/navigation': async (requete, reponse) => {
    etat.navigation = (await lireLeCorps(requete))?.onglets ?? null;
    return repondre(reponse, 200, { navigation: etat.navigation });
  },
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

/**
 * `GET /api/echanges/fils/{fil}`, `POST …/lecture`, `POST …/messages` : le fil de l'équipe, et ce qu'on y écrit;
 * `POST /api/taches/{id}/transitions/{code}` : le changement d'état d'une tâche, gardé pour le contrôle (US-597);
 * `POST /api/taches/{id}/consultation` : la tâche ouverte, qui cesse d'être « à voir » (US-632).
 */
function routeAParametres(methode, chemin) {
  const consultation = chemin.match(/^\/api\/taches\/([^/]+)\/consultation$/);
  if (methode === 'POST' && consultation) {
    return (_requete, reponse) => {
      etat.consultees.push(decodeURIComponent(consultation[1]));
      return repondre(reponse, 204);
    };
  }
  const transition = chemin.match(/^\/api\/taches\/([^/]+)\/transitions\/([^/]+)$/);
  if (methode === 'POST' && transition) {
    return async (requete, reponse) => {
      const [, tache, code] = transition.map(decodeURIComponent);
      etat.transitions.push({ tache, code, ...(await lireLeCorps(requete)), recueA: new Date().toISOString() });
      return repondre(reponse, 200, {});
    };
  }
  const trouve = chemin.match(/^\/api\/echanges\/fils\/([^/]+)(\/lecture|\/messages)?$/);
  if (!trouve) {
    return undefined;
  }
  const fil = decodeURIComponent(trouve[1]);
  if (methode === 'GET' && !trouve[2]) {
    return (_requete, reponse) => (DONNEES.equipe.fils[fil]
      ? repondre(reponse, 200, DONNEES.equipe.fils[fil]) : repondre(reponse, 404, { detail: 'Fil introuvable' }));
  }
  if (methode === 'POST' && trouve[2] === '/lecture') {
    return (_requete, reponse) => repondre(reponse, 200, {});
  }
  if (methode === 'POST' && trouve[2] === '/messages') {
    return async (requete, reponse) => {
      etat.messages.push({ fil, ...(await lireLeCorps(requete)), recuA: new Date().toISOString() });
      return repondre(reponse, 201, {});
    };
  }
  return undefined;
}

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
  const route = ROUTES[cle] ?? routeAParametres(requete.method, chemin);
  if (!route) {
    return repondre(reponse, 404, { detail: `Adresse absente de la doublure : ${cle}` });
  }
  Promise.resolve(route(requete, reponse)).catch((erreur) => repondre(reponse, 500, { detail: String(erreur) }));
});

serveur.listen(PORT, '127.0.0.1', () => console.log(`Doublure de l'API à l'écoute sur http://127.0.0.1:${PORT}`));

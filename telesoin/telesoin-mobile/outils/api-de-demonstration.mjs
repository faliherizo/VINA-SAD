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
 * Critère 7.6 (US-626, ADR-0262) : la confirmation avec preuve (`GET`/`POST /api/services-rendus/occurrences/{id}`) et
 * la signature sur place, dont la session est servie par un **simulateur de VinaSign** (`GET /integre/{jeton}`) qui
 * avise l'application par le pont de la vue native, comme l'interface du signataire de VinaSign (branche
 * `correctifs-telesoin`). La confirmation nommant une enveloppe est refusée tant que le simulateur ne la dit pas
 * signée — la relecture que fait le vrai serveur chez VinaSign.
 *
 * US-644 (ADR-0265) : le portail de l'usager vu du personnel (`GET /api/registre-usagers/{u}/portail`) et l'invitation
 * remise en personne (`POST …/portail/invitations`, `POST …/invitations/reemission`). Le contrôle (`GET
 * /__controle/etat`) garde les canaux de chaque remise, jamais le code ni le jeton — comme le journal du serveur —;
 * à part, `secretsEmis` les retient pour le seul contrôle qui les cherche ensuite dans le stockage de l'appareil.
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
    transitions: [], consultees: [], enveloppes: {}, confirmations: [], serviceRendu: null, remises: [],
    invitationActive: {}, secretsEmis: [] };
}

let etat = nouvelEtat();

/** Le vrai serveur omet les champs vides (`default-property-inclusion: non_null`); la doublure fait de même. */
const sansChampVide = (_cle, valeur) => (valeur === null ? undefined : valeur);

function repondre(reponse, statut, corps, entetes = {}) {
  const texte = corps === undefined ? '' : JSON.stringify(corps, sansChampVide);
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

/** L'origine sous laquelle l'appareil joint la doublure (10.0.2.2 sur l'émulateur) : celle du simulateur de VinaSign. */
const origineDe = (requete) => `http://${requete.headers.host}`;

function occurrenceEnLigne(requete) {
  const occurrence = JSON.parse(JSON.stringify(DONNEES.confirmation.occurrence).replaceAll('"ORIGINE"',
    JSON.stringify(origineDe(requete))));
  return { ...occurrence, serviceRendu: etat.serviceRendu };
}

/** Sans l'enveloppe, la commande qu'on a fait signer : la confirmation doit être la même (empreinte du récapitulatif). */
function sansEnveloppe(commande) {
  return JSON.stringify({ ...commande, preuve: { signature: { ...commande?.preuve?.signature, enveloppe: null } } });
}

/** Confirme; une enveloppe nommée doit être signée chez le simulateur, pour la même commande. */
async function confirmer(requete, reponse) {
  const commande = await lireLeCorps(requete);
  const enveloppe = commande?.preuve?.signature?.enveloppe;
  const ouverte = enveloppe ? Object.values(etat.enveloppes).find((e) => e.enveloppe === enveloppe) : null;
  if (enveloppe && (ouverte?.statut !== 'SIGNEE' || ouverte.commande !== sansEnveloppe(commande))) {
    return repondre(reponse, 422, { detail: DONNEES.confirmation.refusPasSignee });
  }
  etat.confirmations.push({ ...commande, recueA: new Date().toISOString() });
  etat.serviceRendu = { version: etat.confirmations.length };
  return repondre(reponse, 200, occurrenceEnLigne(requete));
}

/** Ouvre une session du simulateur pour la confirmation telle qu'elle sera envoyée. */
async function ouvrirLaSession(requete, reponse) {
  const commande = await lireLeCorps(requete);
  const rang = Object.keys(etat.enveloppes).length + 1;
  const jeton = `jeton-${rang}-${Date.now()}`;
  etat.enveloppes[jeton] = { enveloppe: `env-${rang}`, statut: 'EN_COURS', commande: sansEnveloppe(commande),
    signataire: commande?.preuve?.signature?.signataire ?? '', vue: false };
  return repondre(reponse, 201, { enveloppe: `env-${rang}`, adresse: `${origineDe(requete)}/integre/${jeton}`,
    origine: origineDe(requete), expireLe: new Date(Date.now() + 5 * 60_000).toISOString() });
}

const echapper = (texte) => String(texte).replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);

/** L'interface du signataire, simulée : signer ou refuser, puis l'avis par le pont de la vue (ou l'iframe). */
function pageDuSignataire(jeton, session) {
  return `<!doctype html><html lang="fr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
<title>VinaSign — signature sur place (simulateur)</title>
<style>body{font:18px system-ui;margin:16px;color:#16242e}button{min-height:56px;width:100%;margin:8px 0;font:inherit;
border-radius:8px;border:2px solid #0d6270}#signer{background:#0d6270;color:#fff}#refuser{background:#fff;color:#0d6270}</style>
</head><body><main><h1>VinaSign (simulateur)</h1><p>${echapper(session.signataire)}, signez le récapitulatif scellé par son
empreinte.</p><button id="signer">Signer le récapitulatif</button><button id="refuser">Refuser de signer</button>
<p id="etat" role="status"></p></main><script>
function aviser(avis){var m={source:'vinasign',avis:avis};
if(window.ReactNativeWebView){window.ReactNativeWebView.postMessage(JSON.stringify(m));}
else if(window.parent!==window){window.parent.postMessage(m,'*');}}
function agir(geste,avis,texte){fetch('/__vinasign/${jeton}/'+geste,{method:'POST'}).then(function(){
document.getElementById('etat').textContent=texte;aviser(avis);});}
document.getElementById('signer').onclick=function(){agir('signer','signed','Signé.');};
document.getElementById('refuser').onclick=function(){agir('refuser','declined','Refusé.');};
aviser('ready');</script></body></html>`;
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
  return routeDeLaConfirmation(methode, chemin) ?? routeDuPortail(methode, chemin) ?? routeDeLEquipe(methode, chemin);
}

/** Un secret d'essai de la forme émise par le serveur : 8 caractères pour le code, 22 pour le jeton. */
function secret(longueur, alphabet) {
  return Array.from({ length: longueur }, () => alphabet[Math.floor(Math.random() * alphabet.length)]).join('');
}

/** US-644 : le portail de l'usager, et l'invitation remise en personne (lien et code par la même main). */
function routeDuPortail(methode, chemin) {
  const trouve = chemin.match(/^\/api\/registre-usagers\/([^/]+)\/portail(\/invitations(\/reemission)?)?$/);
  if (!trouve) {
    return undefined;
  }
  const usager = decodeURIComponent(trouve[1]);
  if (methode === 'GET' && !trouve[2]) {
    return (_requete, reponse) => repondre(reponse, 200, { compte: null, invitationsDeProches: [], prochesLies: [],
      invitationDeLUsager: etat.invitationActive[usager] ?? null });
  }
  if (methode !== 'POST' || !trouve[2]) {
    return undefined;
  }
  return async (requete, reponse) => {
    const corps = await lireLeCorps(requete);
    const reemission = Boolean(trouve[3]);
    if (!reemission && etat.invitationActive[usager]) {
      return repondre(reponse, 409, { detail: DONNEES.portail.refusInvitationActive });
    }
    const maintenant = Date.now();
    const invitation = { identifiant: `inv-${etat.remises.length + 1}`, nature: 'USAGER', etat: 'ACTIVE',
      emiseA: new Date(maintenant).toISOString(), echeance: new Date(maintenant + 7 * 86_400_000).toISOString(),
      emisePar: DONNEES.compte.identifiant, revoqueeA: null, nomDuProche: null };
    etat.invitationActive[usager] = invitation;
    // Comme le journal du serveur (INVITER_AU_PORTAIL) : les canaux, jamais le code ni le jeton.
    etat.remises.push({ usager, geste: reemission ? 'REEMETTRE_L_INVITATION' : 'INVITER_AU_PORTAIL',
      lien: corps?.canalDuLien, code: corps?.canalDuCode, langue: corps?.langue, recueA: invitation.emiseA });
    const code = secret(8, 'ABCDEFGHJKMNPQRSTUVWXYZ23456789');
    const jeton = secret(22, 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-');
    etat.secretsEmis.push({ code, jeton });
    return repondre(reponse, 201, { invitation, codeDeRemise: code, lienDActivation: `/activation#jeton=${jeton}`,
      remise: { lien: corps?.canalDuLien, code: corps?.canalDuCode } });
  };
}

/** Critère 7.6 (US-626) : occurrence, confirmation, session sur place et simulateur de VinaSign. */
function routeDeLaConfirmation(methode, chemin) {
  if (/^\/api\/services-rendus\/occurrences\/[^/]+$/.test(chemin)) {
    return methode === 'GET' ? (requete, reponse) => repondre(reponse, 200, occurrenceEnLigne(requete)) : confirmer;
  }
  if (methode === 'POST' && /^\/api\/services-rendus\/occurrences\/[^/]+\/signature-sur-place$/.test(chemin)) {
    return ouvrirLaSession;
  }
  const annulation = chemin.match(/^\/api\/services-rendus\/occurrences\/[^/]+\/signature-sur-place\/([^/]+)\/annulation$/);
  if (methode === 'POST' && annulation) {
    return (_requete, reponse) => {
      const ouverte = Object.values(etat.enveloppes).find((e) => e.enveloppe === decodeURIComponent(annulation[1]));
      if (ouverte && ouverte.statut !== 'SIGNEE') ouverte.statut = 'ANNULEE';
      return repondre(reponse, 204);
    };
  }
  const page = chemin.match(/^\/integre\/([A-Za-z0-9_-]+)$/);
  if (methode === 'GET' && page) {
    return (_requete, reponse) => {
      const session = etat.enveloppes[page[1]];
      // Adresse à usage unique, comme chez VinaSign.
      if (!session || session.vue) {
        reponse.writeHead(410, { 'Content-Type': 'text/plain; charset=utf-8' });
        return reponse.end('Session expirée ou déjà ouverte.');
      }
      session.vue = true;
      reponse.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
      return reponse.end(pageDuSignataire(page[1], session));
    };
  }
  const geste = chemin.match(/^\/__vinasign\/([A-Za-z0-9_-]+)\/(signer|refuser)$/);
  if (methode === 'POST' && geste && etat.enveloppes[geste[1]]?.statut === 'EN_COURS') {
    return (_requete, reponse) => {
      etat.enveloppes[geste[1]].statut = geste[2] === 'signer' ? 'SIGNEE' : 'REFUSEE';
      return repondre(reponse, 204);
    };
  }
  return undefined;
}

function routeDeLEquipe(methode, chemin) {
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

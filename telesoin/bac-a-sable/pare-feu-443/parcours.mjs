// ---------------------------------------------------------------------------
// Parcours du poste limité au 443 (Devis 23.5, 23.10 — ADR-0131), exécuté DANS le poste simulé.
//
//   node /poste/parcours.mjs            lit /poste/donnees.json, écrit le résultat en JSON sur la sortie
//
// Un vrai Chromium, qui vérifie les certificats contre l'autorité inscrite au magasin du poste, parcourt :
//   1. l'interface   — page servie par le nginx de l'interface, derrière le relais TLS;
//   2. l'API         — ouverture de session par mot de passe, puis lecture de la session (témoin compris);
//   3. le temps réel — WebSocket STOMP sur /ws/telesoin, abonnement au fil d'un usager, réception d'une diffusion;
//   4. la visio      — signalisation LiveKit sur /rtc (même origine, même 443), média par le relais TURN/TLS 443;
//   5. le pare-feu   — les autres ports (média direct, HTTP, TURN en clair) sont injoignables.
// ---------------------------------------------------------------------------
import { readFileSync } from 'node:fs';
import net from 'node:net';
import { chromium } from 'playwright-core';

const donnees = JSON.parse(readFileSync('/poste/donnees.json', 'utf8'));
const resultat = {};

/** Une connexion TCP qui aboutit (vrai) ou non (faux) dans le délai. */
function joignable(hote, port, delai = 3000) {
  return new Promise((resoudre) => {
    const prise = net.connect({ host: hote, port });
    const fin = (issue) => { prise.destroy(); resoudre(issue); };
    prise.setTimeout(delai, () => fin(false));
    prise.once('connect', () => fin(true));
    prise.once('error', () => fin(false));
  });
}

const navigateur = await chromium.launch({
  args: ['--use-fake-ui-for-media-stream', '--use-fake-device-for-media-stream'],
});
try {
  const page = await navigateur.newPage();
  const journal = [];
  page.on('console', (message) => journal.push(`${message.type()}: ${message.text()}`.slice(0, 300)));

  const reponse = await page.goto(`${donnees.origine}/`, { waitUntil: 'load', timeout: 120000 });
  resultat.interface = {
    statut: reponse.status(),
    titre: await page.title(),
    hsts: reponse.headers()['strict-transport-security'] ?? null,
  };

  resultat.api = await page.evaluate(async ({ identifiant, motDePasse }) => {
    const ouverture = await fetch('/api/session', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ identifiant, motDePasse }),
    });
    const lecture = await fetch('/api/session');
    return { ouverture: ouverture.status, lecture: lecture.status };
  }, donnees.compte);

  resultat.tempsReel = await page.evaluate(({ destination }) => new Promise((resoudre) => {
    const voie = new WebSocket(`${location.origin.replace('https:', 'wss:')}/ws/telesoin`);
    const trames = [];
    const delai = setTimeout(() => { voie.close(); resoudre({ etat: 'delai', trames }); }, 90000);
    const conclure = (issue) => { clearTimeout(delai); voie.close(); resoudre(issue); };
    voie.onopen = () => voie.send('CONNECT\naccept-version:1.2\nheart-beat:0,0\nhost:telesoin\n\n\0');
    voie.onmessage = (evenement) => {
      const trame = String(evenement.data);
      trames.push(trame.split('\n')[0]);
      if (trame.startsWith('CONNECTED')) {
        voie.send(`SUBSCRIBE\nid:fil\ndestination:${destination}\n\n\0`);
      } else if (trame.startsWith('MESSAGE')) {
        conclure({ etat: 'recu', corps: trame.substring(trame.indexOf('\n\n') + 2).replace('\0', '') });
      } else if (trame.startsWith('ERROR')) {
        conclure({ etat: 'erreur', trame });
      }
    };
    voie.onerror = () => conclure({ etat: 'echec', trames });
  }), { destination: donnees.destination });

  resultat.visio = await page.evaluate(async ({ adresse, jeton, relais }) => {
    // eslint-disable-next-line no-undef
    const salle = new LivekitClient.Room();
    const iceServers = relais.map((acces) => ({
      urls: acces.adresses, username: acces.utilisateur, credential: acces.motDePasse,
    }));
    try {
      await salle.connect(adresse, jeton, { rtcConfig: { iceServers }, peerConnectionTimeout: 90000 });
      await salle.localParticipant.setMicrophoneEnabled(true);
      const publication = [...salle.localParticipant.trackPublications.values()][0];
      const etat = { etat: salle.state, publie: Boolean(publication?.track), salle: salle.name };
      await salle.disconnect();
      return etat;
    } catch (erreur) {
      return { etat: 'echec', erreur: String(erreur) };
    }
  }, donnees.media);
  resultat.journal = journal.slice(-20);
} finally {
  await navigateur.close();
}

resultat.pareFeu = {};
for (const { nom, hote, port } of donnees.interdits) {
  resultat.pareFeu[nom] = await joignable(hote, port);
}
resultat.pareFeu.relais443 = await joignable(donnees.relais, 443);

process.stdout.write(`${JSON.stringify(resultat)}\n`);

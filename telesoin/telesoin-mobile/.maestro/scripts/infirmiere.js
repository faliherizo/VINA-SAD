// US-633 : l'infirmière, de l'autre côté du fil, jouée contre l'API réelle (pile locale ou démonstration).
//
// Maestro n'a pas de second appareil : le geste de l'infirmière passe par l'API, avec sa propre session — le témoin
// posé par POST /api/session et le jeton anti-rejeu rendu avec elle. GESTE : « ecrire » (TEXTE), « appeler »
// (NATURE, VIDEO), « raccrocher » (APPEL). Rend output.appel après « appeler ».
var racine = RACINE;
var session = http.post(racine + '/api/session', {
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ identifiant: INFIRMIERE, motDePasse: MOT_DE_PASSE_INFIRMIERE }),
});
if (session.ok === false || session.status >= 400) {
  throw new Error('Connexion de l’infirmière refusée : ' + session.status);
}
// Tous les témoins posés, et non le premier : la démonstration pose « XSRF-TOKEN » avant « JSESSIONID », et une
// requête sans la session reviendrait en 401, au corps vide. L'en-tête arrive en tableau ou en chaîne jointe par des
// virgules; une virgule suivie de « nom= » ouvre un nouveau témoin (une date d'expiration en porte aussi).
var poses = session.headers['set-cookie'] || session.headers['Set-Cookie'] || '';
var listeDesPoses = Array.isArray(poses) ? poses : String(poses).split(/,(?=\s*[A-Za-z0-9_.-]+=)/);
var temoin = listeDesPoses.map(function (pose) { return pose.split(';')[0].trim(); })
  .filter(function (paire) { return paire.length > 0; }).join('; ');
var jeton = json(session.body).jetonAntiRejeu;
var entetes = { 'Content-Type': 'application/json', Cookie: temoin, 'X-XSRF-TOKEN': jeton };

function poster(chemin, corps) {
  var reponse = http.post(racine + chemin, { headers: entetes, body: corps === undefined ? '' : JSON.stringify(corps) });
  if (reponse.status >= 400) {
    throw new Error(chemin + ' : ' + reponse.status + ' ' + reponse.body);
  }
  return reponse.body ? json(reponse.body) : null;
}

// NATURE : l'identifiant d'une valeur du référentiel « nature-d-appel », ou son code (US-634) — la pile locale tire
// ses identifiants au démarrage, la démonstration les fige.
function nature(valeur) {
  if (/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(valeur)) {
    return valeur;
  }
  var reponse = http.get(racine + '/api/referentiels/nature-d-appel', { headers: entetes });
  var trouvee = json(reponse.body).filter(function (v) { return v.code === valeur && v.active; })[0];
  if (!trouvee) {
    throw new Error('Nature d’appel introuvable : ' + valeur);
  }
  return trouvee.id;
}

if (GESTE === 'ecrire') {
  poster('/api/communication/usagers/' + USAGER + '/messages', { contenu: TEXTE });
} else if (GESTE === 'appeler') {
  output.appel = poster('/api/appels', { usager: USAGER, nature: nature(NATURE), avecVideo: VIDEO === 'oui' }).appel.identifiant;
} else if (GESTE === 'raccrocher') {
  poster('/api/appels/' + APPEL + '/fin');
} else {
  throw new Error('Geste inconnu : ' + GESTE);
}

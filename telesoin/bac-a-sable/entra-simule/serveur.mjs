// VINA Annuaire simulé — fournisseur OpenID Connect À LA FORME d'Entra ID v2.0 (US-629, ADR-0249).
//
// CE N'EST PAS MICROSOFT ENTRA ID. C'est un simulateur de VINA IT Solution, sans dépendance, qui reproduit ce que
// Télésoin attend d'un locataire Entra ID pour que les essais de bout en bout tournent sans locataire réel :
//   - chemins v2.0 par locataire : /{tid}/v2.0/.well-known/openid-configuration, /{tid}/oauth2/v2.0/authorize,
//     /{tid}/oauth2/v2.0/token, /{tid}/discovery/v2.0/keys; émetteur http://hôte:port/{tid}/v2.0;
//   - code d'autorisation avec PKCE S256 exigé, état et nonce exigés, adresse de retour exacte;
//   - authentification du client par secret (client_secret_post) OU par certificat (private_key_jwt, RFC 7523) :
//     signature RS256 vérifiée contre le certificat inscrit, empreinte x5t#S256 ou x5t, iss = sub = client_id,
//     aud = point de jeton, exp, jti à usage unique;
//   - jeton d'identité v2.0 : ver, iss, aud, sub (par application), oid, tid, preferred_username, name, nonce, iat,
//     nbf, exp, auth_time, amr, et groups si le client le demande (groupMembershipClaims).
// Scénario d'essai : un utilisateur marqué « autreLocataire » reçoit un jeton dont le tid n'est pas celui de
// l'émetteur — de quoi éprouver la vérification explicite du tid côté Télésoin.
//
// Démarrage : node serveur.mjs --port 8282 --config config.exemple.json
// Clé de signature : générée au démarrage, ou lue du fichier PEM désigné par ENTRA_SIMULE_CLE. Jamais versionnée.

import { createHash, createPrivateKey, createPublicKey, generateKeyPairSync, randomUUID, sign, verify, X509Certificate } from 'node:crypto';
import { readFileSync, existsSync } from 'node:fs';
import { createServer } from 'node:http';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const ASSERTION_JWT = 'urn:ietf:params:oauth:client-assertion-type:jwt-bearer';
const DUREE_DU_CODE_MS = 10 * 60 * 1000;
const DUREE_DU_JETON_S = 3600;
const TOLERANCE_S = 60;

const b64url = (tampon) => Buffer.from(tampon).toString('base64url');
const json64 = (objet) => b64url(JSON.stringify(objet));

const TEXTES = {
  fr: {
    titre: 'VINA Annuaire simulé — connexion',
    avertissement: 'Simulateur de VINA IT Solution, à la forme d’Entra ID v2.0. Ce n’est pas Microsoft Entra ID : aucun compte réel n’est utilisé.',
    choisir: 'Choisissez le compte fictif avec lequel vous connecter',
    application: 'Application qui demande la connexion :',
    locataire: 'Locataire simulé :',
    continuer: 'Continuer',
    erreur: 'Demande refusée',
    aucun: 'Ce locataire simulé n’a aucun compte.',
    requis: 'Choisissez un compte.',
  },
  en: {
    titre: 'VINA Simulated directory — sign in',
    avertissement: 'VINA IT Solution simulator, shaped like Entra ID v2.0. This is not Microsoft Entra ID: no real account is used.',
    choisir: 'Choose the fictitious account to sign in with',
    application: 'Application requesting sign-in:',
    locataire: 'Simulated tenant:',
    continuer: 'Continue',
    erreur: 'Request refused',
    aucun: 'This simulated tenant has no accounts.',
    requis: 'Choose an account.',
  },
};

function echapper(texte) {
  return String(texte).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
}

function langue(requete) {
  const acceptee = (requete.headers['accept-language'] ?? '').toLowerCase();
  return acceptee.startsWith('en') ? 'en' : 'fr';
}

/** Empreintes d'un certificat X.509 : x5t (SHA-1) et x5t#S256 (SHA-256), en base64url du DER. */
export function empreintes(certificatPem) {
  const der = new X509Certificate(certificatPem).raw;
  return { x5t: b64url(createHash('sha1').update(der).digest()), x5tS256: b64url(createHash('sha256').update(der).digest()) };
}

/** Lit la configuration des locataires; les chemins de certificats sont relatifs au fichier. */
export function lireLaConfiguration(chemin) {
  const configuration = JSON.parse(readFileSync(chemin, 'utf8'));
  return { ...configuration, dossier: dirname(resolve(chemin)) };
}

function chargerLesClients(locataire, dossier) {
  return (locataire.clients ?? []).map((client) => {
    if (!client.certificat) return { ...client };
    const chemin = resolve(dossier, client.certificat);
    if (!existsSync(chemin)) {
      // Certificat généré à l'essai (generer-certificat.mjs) : absent, le client n'accepte aucune assertion.
      return { ...client, certificatPem: null };
    }
    const pem = readFileSync(chemin, 'utf8');
    const debut = pem.indexOf('-----BEGIN CERTIFICATE-----');
    const certificatPem = debut < 0 ? null : pem.slice(debut);
    return { ...client, certificatPem, ...(certificatPem ? empreintes(certificatPem) : {}) };
  });
}

function cleDeSignature() {
  const chemin = process.env['ENTRA_SIMULE_CLE'];
  const privee = chemin ? createPrivateKey(readFileSync(chemin, 'utf8'))
    : generateKeyPairSync('rsa', { modulusLength: 2048 }).privateKey;
  const publique = createPublicKey(privee).export({ format: 'jwk' });
  const kid = b64url(createHash('sha256').update(JSON.stringify({ e: publique.e, kty: 'RSA', n: publique.n })).digest());
  return { privee, jwk: { kty: 'RSA', use: 'sig', alg: 'RS256', kid, n: publique.n, e: publique.e } };
}

function lireLeCorps(requete) {
  return new Promise((ok, echec) => {
    const morceaux = [];
    requete.on('data', (m) => morceaux.push(m));
    requete.on('end', () => ok(Buffer.concat(morceaux).toString('utf8')));
    requete.on('error', echec);
  });
}

function repondreJson(reponse, statut, corps) {
  reponse.writeHead(statut, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  reponse.end(JSON.stringify(corps));
}

function decoderJwt(jeton) {
  const parties = String(jeton ?? '').split('.');
  if (parties.length !== 3) return null;
  try {
    return {
      entete: JSON.parse(Buffer.from(parties[0], 'base64url').toString('utf8')),
      revendications: JSON.parse(Buffer.from(parties[1], 'base64url').toString('utf8')),
      signe: `${parties[0]}.${parties[1]}`,
      signature: Buffer.from(parties[2], 'base64url'),
    };
  } catch {
    return null;
  }
}

/**
 * Crée le serveur. `horloge` renvoie l'instant en millisecondes (injectée pour les essais).
 * @returns {import('node:http').Server}
 */
export function creerServeur({ configuration, horloge = () => Date.now(), adressePublique } = {}) {
  const cle = cleDeSignature();
  const locataires = new Map((configuration.locataires ?? []).map((l) => [l.tid, { ...l, clients: chargerLesClients(l, configuration.dossier ?? '.') }]));
  const codes = new Map();
  const jtiVus = new Map();
  const base = adressePublique;

  const serveur = createServer(async (requete, reponse) => {
    try {
      const url = new URL(requete.url, base ?? `http://${requete.headers.host}`);
      const origine = base ?? `http://${requete.headers.host}`;
      const morceaux = url.pathname.split('/').filter(Boolean);
      const locataire = locataires.get(morceaux[0]);
      if (!locataire) return repondreJson(reponse, 404, { error: 'invalid_tenant', error_description: 'Locataire simulé inconnu.' });
      const emetteur = `${origine}/${locataire.tid}/v2.0`;
      const chemin = `/${morceaux.slice(1).join('/')}`;
      if (chemin === '/v2.0/.well-known/openid-configuration' && requete.method === 'GET') {
        return repondreJson(reponse, 200, decouverte(origine, locataire.tid, emetteur));
      }
      if (chemin === '/discovery/v2.0/keys' && requete.method === 'GET') return repondreJson(reponse, 200, { keys: [cle.jwk] });
      if (chemin === '/oauth2/v2.0/authorize') return await autoriser(requete, reponse, url, locataire);
      if (chemin === '/oauth2/v2.0/token' && requete.method === 'POST') {
        return await echanger(requete, reponse, locataire, emetteur, `${origine}/${locataire.tid}/oauth2/v2.0/token`);
      }
      return repondreJson(reponse, 404, { error: 'not_found' });
    } catch (erreur) {
      return repondreJson(reponse, 500, { error: 'server_error', error_description: String(erreur?.message ?? erreur) });
    }
  });

  function decouverte(origine, tid, emetteur) {
    return {
      issuer: emetteur,
      authorization_endpoint: `${origine}/${tid}/oauth2/v2.0/authorize`,
      token_endpoint: `${origine}/${tid}/oauth2/v2.0/token`,
      jwks_uri: `${origine}/${tid}/discovery/v2.0/keys`,
      response_types_supported: ['code'],
      response_modes_supported: ['query'],
      scopes_supported: ['openid'],
      subject_types_supported: ['pairwise'],
      id_token_signing_alg_values_supported: ['RS256'],
      code_challenge_methods_supported: ['S256'],
      token_endpoint_auth_methods_supported: ['client_secret_post', 'private_key_jwt'],
      token_endpoint_auth_signing_alg_values_supported: ['RS256'],
      claims_supported: ['sub', 'iss', 'aud', 'exp', 'iat', 'nbf', 'auth_time', 'nonce', 'oid', 'tid', 'ver', 'preferred_username', 'name', 'amr', 'groups'],
      tenant_region_scope: 'NA',
      x_vina_simulateur: 'VINA Annuaire simulé — ce n’est pas Microsoft Entra ID',
    };
  }

  function pageDErreur(reponse, l, message, statut = 400) {
    const t = TEXTES[l];
    reponse.writeHead(statut, { 'Content-Type': 'text/html; charset=utf-8' });
    reponse.end(gabarit(l, t.erreur, `<p role="alert">${echapper(message)}</p>`));
  }

  async function autoriser(requete, reponse, url, locataire) {
    const l = langue(requete);
    const parametres = requete.method === 'POST' ? new URLSearchParams(await lireLeCorps(requete)) : url.searchParams;
    const client = locataire.clients.find((c) => c.client_id === parametres.get('client_id'));
    const retour = parametres.get('redirect_uri');
    if (!client) return pageDErreur(reponse, l, 'AADSTS700016 (simulé) : application inconnue de ce locataire.');
    if (!retour || !(client.redirect_uris ?? []).includes(retour)) {
      // Jamais de redirection vers une adresse non inscrite : ce serait offrir le code à un tiers.
      return pageDErreur(reponse, l, 'AADSTS50011 (simulé) : adresse de retour non inscrite pour cette application.');
    }
    const etat = parametres.get('state');
    const rediriger = (requeteDeRetour) => {
      const destination = new URL(retour);
      for (const [nom, valeur] of Object.entries(requeteDeRetour)) destination.searchParams.set(nom, valeur);
      if (etat) destination.searchParams.set('state', etat);
      reponse.writeHead(302, { Location: destination.toString() });
      reponse.end();
    };
    const portees = (parametres.get('scope') ?? '').split(' ');
    if (parametres.get('response_type') !== 'code' || !portees.includes('openid')) {
      return rediriger({ error: 'unsupported_response_type', error_description: 'code et openid exigés' });
    }
    if (parametres.get('code_challenge_method') !== 'S256' || !parametres.get('code_challenge')) {
      return rediriger({ error: 'invalid_request', error_description: 'PKCE S256 exigé' });
    }
    if (!etat || !parametres.get('nonce')) return rediriger({ error: 'invalid_request', error_description: 'state et nonce exigés' });

    if (requete.method === 'POST') {
      const utilisateur = (locataire.utilisateurs ?? []).find((u) => u.oid === parametres.get('compte'));
      if (!utilisateur) return afficherLeChoix(reponse, l, parametres, locataire, client, TEXTES[l].requis);
      if (utilisateur.desactive) return rediriger({ error: 'access_denied', error_description: 'compte désactivé' });
      const code = b64url(Buffer.from(randomUUID() + randomUUID()));
      codes.set(code, {
        client: client.client_id, retour, nonce: parametres.get('nonce'), defi: parametres.get('code_challenge'),
        utilisateur, authentifieA: Math.floor(horloge() / 1000), expireA: horloge() + DUREE_DU_CODE_MS,
      });
      return rediriger({ code });
    }
    // prompt=login : le simulateur ne tient aucune session, chaque passage est une authentification fraîche.
    return afficherLeChoix(reponse, l, parametres, locataire, client);
  }

  function afficherLeChoix(reponse, l, parametres, locataire, client, erreur) {
    const t = TEXTES[l];
    const caches = ['client_id', 'redirect_uri', 'response_type', 'scope', 'state', 'nonce', 'code_challenge', 'code_challenge_method', 'prompt', 'max_age']
      .filter((nom) => parametres.get(nom) !== null)
      .map((nom) => `<input type="hidden" name="${nom}" value="${echapper(parametres.get(nom))}">`).join('');
    const comptes = (locataire.utilisateurs ?? []).map((u, rang) => `
          <div class="choix">
            <input type="radio" id="compte-${rang}" name="compte" value="${echapper(u.oid)}"${rang === 0 ? ' required' : ''}${erreur && rang === 0 ? ' aria-describedby="erreur"' : ''}>
            <label for="compte-${rang}">${echapper(u.name)} (${echapper(u.preferred_username)})</label>
          </div>`).join('');
    const corps = `
      <p class="contexte">${t.application} <strong>${echapper(client.nom ?? client.client_id)}</strong><br>${t.locataire} <strong>${echapper(locataire.nom ?? locataire.tid)}</strong></p>
      ${erreur ? `<p id="erreur" role="alert" class="erreur">${echapper(erreur)}</p>` : ''}
      <form method="post">
        ${caches}
        <fieldset>
          <legend>${t.choisir}</legend>
          ${comptes || `<p>${t.aucun}</p>`}
        </fieldset>
        <button type="submit">${t.continuer}</button>
      </form>`;
    reponse.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' });
    reponse.end(gabarit(l, t.titre, corps));
  }

  function gabarit(l, titre, corps) {
    const t = TEXTES[l];
    // Contrastes calculés : #1b1f24 sur #ffffff = 16,1:1; #ffffff sur #0b4f8a = 8,6:1; bordures #5a6470 sur blanc = 6,0:1.
    return `<!doctype html>
<html lang="${l}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${echapper(titre)}</title>
  <style>
    *, *::before, *::after { box-sizing: border-box; }
    body { margin: 0; font-family: system-ui, sans-serif; color: #1b1f24; background: #ffffff; line-height: 1.5; }
    header { background: #0b4f8a; color: #ffffff; padding: 1rem; }
    header p { margin: 0; font-weight: 700; }
    main { max-width: 36rem; margin: 0 auto; padding: 1rem; }
    .avertissement { border: 2px solid #8a5a00; background: #fff8e6; padding: .75rem; margin: 1rem 0; }
    fieldset { border: 1px solid #5a6470; padding: .75rem; margin: 0 0 1rem; }
    legend { font-weight: 700; padding: 0 .25rem; }
    .choix { display: flex; align-items: center; gap: .75rem; min-height: 44px; }
    .choix input { width: 24px; height: 24px; margin: 0; flex: none; }
    .choix label { flex: 1; min-height: 44px; display: flex; align-items: center; overflow-wrap: anywhere; }
    button { min-height: 44px; min-width: 44px; padding: .5rem 1.5rem; font: inherit; font-weight: 700; color: #ffffff; background: #0b4f8a; border: 2px solid #0b4f8a; border-radius: 4px; cursor: pointer; }
    :focus-visible { outline: 3px solid #1b1f24; outline-offset: 2px; }
    .erreur { color: #9b1c1c; font-weight: 700; }
  </style>
</head>
<body>
  <header><p>VINA IT Solution — ${l === 'en' ? 'Simulated directory' : 'Annuaire simulé'}</p></header>
  <main>
    <h1>${echapper(titre)}</h1>
    <p class="avertissement">${t.avertissement}</p>
    ${corps}
  </main>
</body>
</html>`;
  }

  function verifierLAssertion(assertion, client, pointDeJeton) {
    if (!client.certificatPem) return 'aucun certificat inscrit pour ce client';
    const jwt = decoderJwt(assertion);
    if (!jwt) return 'assertion illisible';
    if (jwt.entete.alg !== 'RS256') return 'algorithme refusé';
    const empreinteOk = (jwt.entete['x5t#S256'] && jwt.entete['x5t#S256'] === client.x5tS256)
      || (jwt.entete.x5t && jwt.entete.x5t === client.x5t);
    if (!empreinteOk) return 'empreinte du certificat inconnue (AADSTS700027 simulé)';
    const cle = new X509Certificate(client.certificatPem).publicKey;
    if (!verify('RSA-SHA256', Buffer.from(jwt.signe), cle, jwt.signature)) return 'signature de l’assertion invalide';
    const r = jwt.revendications;
    if (r.iss !== client.client_id || r.sub !== client.client_id) return 'iss et sub doivent valoir client_id';
    const audiences = Array.isArray(r.aud) ? r.aud : [r.aud];
    if (!audiences.includes(pointDeJeton)) return 'audience de l’assertion erronée';
    const maintenant = Math.floor(horloge() / 1000);
    if (typeof r.exp !== 'number' || r.exp + TOLERANCE_S <= maintenant) return 'assertion expirée';
    if (typeof r.nbf === 'number' && r.nbf - TOLERANCE_S > maintenant) return 'assertion prématurée';
    if (!r.jti) return 'jti absent';
    for (const [jti, echeance] of jtiVus) if (echeance < maintenant) jtiVus.delete(jti);
    if (jtiVus.has(r.jti)) return 'assertion rejouée (jti déjà vu)';
    jtiVus.set(r.jti, r.exp + TOLERANCE_S);
    return null;
  }

  async function echanger(requete, reponse, locataire, emetteur, pointDeJeton) {
    const formulaire = new URLSearchParams(await lireLeCorps(requete));
    const refuser = (erreur, description, statut = 400) => repondreJson(reponse, statut, { error: erreur, error_description: description });
    if (formulaire.get('grant_type') !== 'authorization_code') return refuser('unsupported_grant_type', 'authorization_code seulement');
    const client = locataire.clients.find((c) => c.client_id === formulaire.get('client_id'));
    if (!client) return refuser('invalid_client', 'client inconnu', 401);
    if (formulaire.has('client_assertion') || formulaire.has('client_assertion_type')) {
      if (formulaire.get('client_assertion_type') !== ASSERTION_JWT) return refuser('invalid_client', 'type d’assertion refusé', 401);
      const motif = verifierLAssertion(formulaire.get('client_assertion'), client, pointDeJeton);
      if (motif) return refuser('invalid_client', motif, 401);
    } else if (!client.secret || formulaire.get('client_secret') !== client.secret) {
      return refuser('invalid_client', client.secret ? 'secret erroné' : 'ce client s’authentifie par certificat', 401);
    }
    const code = formulaire.get('code') ?? '';
    const autorisation = codes.get(code);
    codes.delete(code);
    if (!autorisation || autorisation.expireA < horloge() || autorisation.client !== client.client_id) {
      return refuser('invalid_grant', 'code inconnu, échu ou déjà utilisé');
    }
    if (autorisation.retour !== formulaire.get('redirect_uri')) return refuser('invalid_grant', 'adresse de retour discordante');
    const verificateur = formulaire.get('code_verifier');
    if (!verificateur || b64url(createHash('sha256').update(verificateur, 'ascii').digest()) !== autorisation.defi) {
      return refuser('invalid_grant', 'vérificateur PKCE erroné');
    }
    return repondreJson(reponse, 200, {
      token_type: 'Bearer', expires_in: DUREE_DU_JETON_S, scope: 'openid',
      access_token: b64url(Buffer.from(randomUUID())),
      id_token: jetonDIdentite(locataire, client, autorisation, emetteur),
    });
  }

  function jetonDIdentite(locataire, client, autorisation, emetteur) {
    const u = autorisation.utilisateur;
    const maintenant = Math.floor(horloge() / 1000);
    const revendications = {
      ver: '2.0', iss: emetteur, aud: client.client_id,
      // Sous Entra ID, sub est propre à l'application : la même personne a un autre sub dans une autre application.
      sub: b64url(createHash('sha256').update(`${u.oid}:${client.client_id}`).digest()),
      oid: u.oid,
      tid: u.autreLocataire ?? locataire.tid,
      preferred_username: u.preferred_username, name: u.name,
      nonce: autorisation.nonce, iat: maintenant, nbf: maintenant, exp: maintenant + DUREE_DU_JETON_S,
      auth_time: autorisation.authentifieA, amr: u.amr ?? ['pwd'],
    };
    if (client.groupMembershipClaims) revendications.groups = u.groups ?? [];
    const entete = { typ: 'JWT', alg: 'RS256', kid: cle.jwk.kid };
    const signe = `${json64(entete)}.${json64(revendications)}`;
    return `${signe}.${b64url(sign('RSA-SHA256', Buffer.from(signe), cle.privee))}`;
  }

  return serveur;
}

function argument(nom, defaut) {
  const rang = process.argv.indexOf(`--${nom}`);
  return rang < 0 ? defaut : process.argv[rang + 1];
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const port = Number(argument('port', process.env['PORT'] ?? '8282'));
  const configuration = lireLaConfiguration(argument('config', 'config.exemple.json'));
  const serveur = creerServeur({ configuration, adressePublique: process.env['ENTRA_SIMULE_ADRESSE'] });
  serveur.listen(port, () => {
    const adresse = process.env['ENTRA_SIMULE_ADRESSE'] ?? `http://localhost:${port}`;
    console.log(`VINA Annuaire simulé (forme Entra ID v2.0 — ce n'est pas Entra ID) : ${adresse}`);
    for (const l of configuration.locataires ?? []) console.log(`  émetteur ${adresse}/${l.tid}/v2.0 (${l.nom ?? l.tid})`);
  });
}

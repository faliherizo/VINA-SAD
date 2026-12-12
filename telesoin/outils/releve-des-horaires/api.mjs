// Appels à la plateforme : jeton OAuth2 « client credentials », puis pages du relevé, avec reprises.
// `fetch` et `attendre` sont injectés pour les essais; le jeton et le secret ne sont jamais journalisés.

export class ErreurDAppel extends Error {
  constructor(message, { statut = null, reprenable = false } = {}) {
    super(message);
    this.name = 'ErreurDAppel';
    this.statut = statut;
    this.reprenable = reprenable;
  }
}

const REPRENABLES = new Set([408, 425, 429, 500, 502, 503, 504]);

export const attendreVraiment = (ms) => new Promise((fin) => setTimeout(fin, ms));

/* Un appel HTTP borné dans le temps; une coupure réseau ou un délai dépassé se reprend, un refus (4xx) non. */
async function appeler(outils, adresse, options) {
  let reponse;
  try {
    reponse = await outils.fetch(adresse, { ...options, signal: AbortSignal.timeout(outils.delaiMs) });
  } catch (cause) {
    throw new ErreurDAppel(`${options.method ?? 'GET'} ${adresse} : ${cause.message}`, { reprenable: true });
  }
  if (!reponse.ok) {
    const detail = (await reponse.text()).slice(0, 300);
    throw new ErreurDAppel(`${options.method ?? 'GET'} ${adresse} : ${reponse.status} ${detail}`,
      { statut: reponse.status, reprenable: REPRENABLES.has(reponse.status) });
  }
  return reponse;
}

/** Reprend `operation` sur erreur reprenable, avec un délai qui double à chaque essai. */
export async function avecReprises(operation, { essais, delaiInitialMs, attendre, journal }) {
  for (let essai = 1; ; essai++) {
    try {
      return await operation(essai);
    } catch (erreur) {
      if (!erreur.reprenable || essai >= essais) throw erreur;
      const delai = delaiInitialMs * 2 ** (essai - 1);
      journal('avertissement', 'essai manqué, reprise', { essai, delaiMs: delai, cause: erreur.message });
      await attendre(delai);
    }
  }
}

/** Un client du relevé, qui garde son jeton jusqu'à 30 s avant son expiration. */
export function clientDuReleve(config, { fetch = globalThis.fetch, attendre = attendreVraiment, maintenant = Date.now,
  journal = () => {} } = {}) {
  const outils = { fetch, delaiMs: config.delaiDeReponseSecondes * 1000 };
  const reprises = { essais: config.essais, delaiInitialMs: config.delaiInitialMs, attendre, journal };
  let jeton = null;

  async function obtenirLeJeton() {
    if (jeton && jeton.expire > maintenant()) return jeton.valeur;
    const corps = new URLSearchParams({ grant_type: 'client_credentials', scope: config.scope });
    const reponse = await appeler(outils, config.jeton, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
        Authorization: `Basic ${Buffer.from(`${encodeURIComponent(config.client)}:${encodeURIComponent(config.secret)}`)
          .toString('base64')}`,
      },
      body: corps.toString(),
    });
    const lu = await reponse.json();
    if (!lu.access_token) throw new ErreurDAppel('Le serveur de jetons n\'a remis aucun jeton.');
    jeton = { valeur: lu.access_token, expire: maintenant() + (Number(lu.expires_in ?? 60) - 30) * 1000 };
    return jeton.valeur;
  }

  async function lire(chemin, parametres, accepte) {
    return avecReprises(async () => {
      const adresse = `${config.api}${chemin}?${new URLSearchParams(parametres)}`;
      return appeler(outils, adresse, {
        headers: { Authorization: `Bearer ${await obtenirLeJeton()}`, Accept: accepte },
      }).catch((erreur) => {
        // Un jeton révoqué ou expiré avant l'heure se renouvelle une fois; un secret refusé, lui, ne se reprend pas.
        if (erreur.statut === 401 && jeton) {
          jeton = null;
          erreur.reprenable = true;
        }
        throw erreur;
      });
    }, reprises);
  }

  return {
    async pageJson(parametres) {
      return (await lire('/releve/horaires', parametres, 'application/json')).json();
    },
    async pageCsv(parametres) {
      return (await lire('/releve/horaires.csv', parametres, 'text/csv')).text();
    },
  };
}

// Vérification après déploiement (essai de fumée), par l'adresse publique du palier, comme un navigateur.
//
//   1. /connexion rend 200 et l'application (élément <ts-racine>);
//   2. /assets/configuration.json annonce la version promue et l'environnement du palier — la preuve que c'est bien
//      la nouvelle interface qui répond, et non l'ancienne encore en cache derrière le relais;
//   3. /api/session répond sans erreur de serveur (< 500) : l'interface relaie bien vers une API en service.
//
// L'API n'expose /actuator qu'en interne : sa santé est lue par Kubernetes (sondes) ou Docker (healthcheck).

const ESSAIS_PAR_DEFAUT = 12;
const PAUSE_PAR_DEFAUT_MS = 10_000;

async function lire(obtenir, adresse) {
  try {
    const reponse = await obtenir(adresse, { redirect: 'manual', headers: { 'Cache-Control': 'no-cache' } });
    return { statut: reponse.status, texte: await reponse.text() };
  } catch (erreur) {
    return { statut: 0, texte: '', erreur: erreur.message };
  }
}

function lireConfiguration(texte) {
  try {
    return JSON.parse(texte);
  } catch {
    return {};
  }
}

async function controler(obtenir, racine, attendu) {
  const echecs = [];
  const connexion = await lire(obtenir, `${racine}/connexion`);
  if (connexion.statut !== 200 || !connexion.texte.includes('<ts-racine')) {
    echecs.push(`/connexion : statut ${connexion.statut}${connexion.erreur ? ` (${connexion.erreur})` : ''}, application absente`);
  }
  const configuration = lireConfiguration((await lire(obtenir, `${racine}/assets/configuration.json`)).texte);
  if (configuration.version !== attendu.version) {
    echecs.push(`version servie « ${configuration.version ?? 'aucune'} », attendue « ${attendu.version} »`);
  }
  if (configuration.environnement !== attendu.environnement) {
    echecs.push(`environnement servi « ${configuration.environnement ?? 'aucun'} », attendu « ${attendu.environnement} »`);
  }
  const session = await lire(obtenir, `${racine}/api/session`);
  if (session.statut === 0 || session.statut >= 500) echecs.push(`/api/session : statut ${session.statut}, API injoignable`);
  return echecs;
}

export function racinePublique(adresse) {
  const url = new URL(adresse ?? '');
  if (url.protocol !== 'https:' && url.hostname !== 'localhost') {
    throw new Error(`adresse publique « ${adresse} » : HTTPS exigé`);
  }
  return url.origin;
}

// Rejoue les contrôles tant qu'ils échouent, dans la limite des essais : un relais rechargé, un pod qui entre en
// rotation, prennent quelques secondes. Rend la liste des échecs du dernier essai (vide : réussite).
export async function verifierApresDeploiement({ adresse, version, environnement }, dependances = {}) {
  const { obtenir = fetch, attendre = (ms) => new Promise((r) => setTimeout(r, ms)) } = dependances;
  const { essais = ESSAIS_PAR_DEFAUT, pauseMs = PAUSE_PAR_DEFAUT_MS, journal = () => {} } = dependances;
  const racine = racinePublique(adresse);
  let echecs = [];
  for (let essai = 1; essai <= essais; essai += 1) {
    echecs = await controler(obtenir, racine, { version, environnement });
    if (echecs.length === 0) return [];
    journal(`essai ${essai}/${essais} : ${echecs.join('; ')}`);
    if (essai < essais) await attendre(pauseMs);
  }
  return echecs;
}

// Paramètres d'une livraison, calculés de la même façon pour GitHub Actions et Azure DevOps (ADR-0162).
//
//   poussée sur develop     → dev
//   poussée sur main        → dev, preprod
//   étiquette vX.Y.Z        → dev, preprod, prod
//   déclenchement manuel    → de « depuis » à « jusqu'à », chaque palier devant admettre la référence
//
// Un palier que la référence ne peut pas atteindre est refusé ICI, avant toute construction : sinon la personne
// appelée à approuver verrait une demande vouée au refus de la porte de promotion.

import { ErreurDePalier, Palier, verifierLaCible, versionDeLaReference } from './paliers.mjs';
import { ManifesteDeLivraison } from './manifeste.mjs';

const PAR_POUSSEE = [
  [/^refs\/heads\/develop$/, ['dev']],
  [/^refs\/heads\/main$/, ['dev', 'preprod']],
  [/^refs\/tags\/v\d+\.\d+\.\d+$/, ['dev', 'preprod', 'prod']],
];

function paliersManuels(reference, depuis, jusqua) {
  const premier = Palier.depuis(depuis || 'dev');
  const dernier = Palier.depuis(jusqua || premier.nom);
  if (premier.estAuDessusDe(dernier)) throw new ErreurDePalier(`« depuis » (${premier.nom}) est au-dessus de « jusqu'à » (${dernier.nom})`);
  const choisis = Palier.tous().filter((p) => p.rang >= premier.rang && p.rang <= dernier.rang);
  const refuses = choisis.filter((p) => !p.admetLaReference(reference));
  if (refuses.length) {
    throw new ErreurDePalier(`la référence « ${reference} » ne peut pas atteindre : ${refuses.map((p) => p.nom).join(', ')}`);
  }
  return choisis.map((p) => p.nom);
}

export function paliersDeLaLivraison({ evenement, reference, depuis, jusqua }) {
  if (evenement === 'manuel') return paliersManuels(reference, depuis, jusqua);
  if (evenement !== 'poussee') throw new ErreurDePalier(`événement inconnu « ${evenement ?? ''} » : poussee ou manuel`);
  const regle = PAR_POUSSEE.find(([motif]) => motif.test(reference ?? ''));
  if (!regle) throw new ErreurDePalier(`aucune livraison pour la référence « ${reference ?? ''} »`);
  return regle[1];
}

export function registreParDefaut(depot) {
  if (!/^[A-Za-z0-9-]+\/[A-Za-z0-9._-]+$/.test(depot ?? '')) throw new ErreurDePalier(`dépôt « ${depot ?? ''} » : <organisation>/<dépôt> attendu`);
  return `ghcr.io/${depot.toLowerCase()}`;
}

export function parametresDeLaLivraison(entree) {
  const manifeste = entree.manifeste ? ManifesteDeLivraison.lire(entree.manifeste) : null;
  const paliers = paliersDeLaLivraison(entree);
  return {
    version: manifeste ? manifeste.version : versionDeLaReference(entree.reference, entree.commit),
    // Démonstration sur OVH pour l'instant (hébergeur de production : Azure, à l'adjudication) : sans cible demandée ni
    // variable TELESOIN_CIBLE, la livraison va à OVH.
    cible: verifierLaCible(entree.cible || entree.cibleParDefaut || 'ovh'),
    registre: entree.registre || registreParDefaut(entree.depot),
    construire: String(!manifeste),
    ...Object.fromEntries(Palier.tous().map((p) => [p.nom, String(paliers.includes(p.nom))])),
  };
}

// Sorties au format de l'orchestrateur : fichier GITHUB_OUTPUT, ou commandes de journalisation d'Azure DevOps.
export function enSorties(parametres, format) {
  const paires = Object.entries(parametres);
  if (format === 'github') return paires.map(([cle, valeur]) => `${cle}=${valeur}`);
  if (format === 'azure-devops') return paires.map(([cle, valeur]) => `##vso[task.setvariable variable=${cle};isOutput=true]${valeur}`);
  throw new ErreurDePalier(`format de sortie inconnu « ${format ?? ''} » : github ou azure-devops`);
}

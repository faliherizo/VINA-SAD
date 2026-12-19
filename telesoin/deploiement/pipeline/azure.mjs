// Déploiement d'un palier sur AKS par le chart Helm (ADR-0136, ADR-0162).
//
// Une grappe AKS par palier (abonnements distincts, 09_deploiement § 9.1), espace de noms « telesoin » : les noms des
// objets et des certificats internes sont fixes. Valeurs : celles du palier (versionnées) puis celles de l'abonnement
// (identifiants, hors dépôt, fournies par l'environnement de l'orchestrateur). Les images sont fixées par EMPREINTE.

import { join } from 'node:path';
import { ACTIONS, deciderLeRetourArriere } from './retour-arriere.mjs';

export const VERSION_PUBLIEE = 'telesoin';
export const ESPACE_DE_NOMS = 'telesoin';
const NOM_AKS = /^[A-Za-z0-9_.-]{1,90}$/;

// Correspondance image du manifeste → entrée du chart (images.<entrée>).
const ENTREES_DU_CHART = { api: 'api', ui: 'ui', base: 'outillageBase' };

export function argumentsDesImages(manifeste) {
  const fixes = ['--set-string', `images.registre=${manifeste.registreUnique()}`, '--set-string', `version=${manifeste.version}`];
  return Object.entries(ENTREES_DU_CHART).reduce((args, [nom, entree]) => {
    const image = manifeste.image(nom);
    return [...args, '--set-string', `images.${entree}.depot=${image.depot}`, '--set-string', `images.${entree}.empreinte=${image.empreinte}`];
  }, fixes);
}

export function commandesDAcces({ groupe, nom }) {
  if (!NOM_AKS.test(groupe ?? '') || !NOM_AKS.test(nom ?? '')) {
    throw new Error('grappe AKS : TELESOIN_AKS_GROUPE et TELESOIN_AKS_NOM sont requis (noms Azure valides)');
  }
  return [
    ['az', 'aks', 'get-credentials', '--resource-group', groupe, '--name', nom, '--overwrite-existing'],
    // Grappe à comptes locaux désactivés (Entra ID seulement) : le jeton vient de la session « az » fédérée.
    ['kubelogin', 'convert-kubeconfig', '--login', 'azurecli'],
  ];
}

// Raccord avec l'infrastructure en code (deploiement/azure, ADR-0277) : « terraform output -json » du palier nomme la
// grappe par ses sorties TELESOIN_AKS_GROUPE et TELESOIN_AKS_NOM, que l'orchestrateur reprend tels quels.
export function variablesDeLaGrappe(sortiesTerraform) {
  const valeur = (nom) => sortiesTerraform?.[nom]?.value;
  const aks = { groupe: valeur('TELESOIN_AKS_GROUPE'), nom: valeur('TELESOIN_AKS_NOM') };
  commandesDAcces(aks);
  return { TELESOIN_AKS_GROUPE: aks.groupe, TELESOIN_AKS_NOM: aks.nom };
}

export function commandeHelm({ palier, manifeste, chart, valeursAbonnement }) {
  if (!valeursAbonnement) throw new Error('valeurs de l\'abonnement requises (TELESOIN_VALEURS_ABONNEMENT) : identifiants hors dépôt');
  return [
    'helm', 'upgrade', '--install', VERSION_PUBLIEE, chart, '--namespace', ESPACE_DE_NOMS,
    '--atomic', '--wait', '--timeout', '20m', '--history-max', '10',
    ...palier.valeursHelm.flatMap((fichier) => ['-f', join(chart, fichier)]),
    '-f', valeursAbonnement,
    ...argumentsDesImages(manifeste),
  ];
}

export const COMMANDE_D_ETAT = ['helm', 'status', VERSION_PUBLIEE, '--namespace', ESPACE_DE_NOMS];
export const COMMANDE_DE_RETOUR = ['helm', 'rollback', VERSION_PUBLIEE, '--namespace', ESPACE_DE_NOMS, '--wait', '--timeout', '20m'];

function executerOuEchouer(executeur, argv) {
  const { code, erreur } = executeur.executer(argv);
  if (code !== 0) throw new Error(`${argv.slice(0, 3).join(' ')} : échec (code ${code}) ${erreur.trim()}`);
}

// Rend { reussi, action, motifs } : réussi seulement si helm a abouti ET la vérification publique est passée.
export async function deployerSurAzure(demande, { executeur, verifier, journal = () => {} }) {
  commandesDAcces(demande.aks).forEach((argv) => executerOuEchouer(executeur, argv));
  const precedentExiste = executeur.executer(COMMANDE_D_ETAT).code === 0;
  journal(`helm upgrade --install (palier ${demande.palier.nom}, version ${demande.manifeste.version})`);
  const miseEnPlace = executeur.executer(commandeHelm(demande)).code === 0;
  const verification = miseEnPlace ? await verifier() : [];
  const decision = deciderLeRetourArriere({ miseEnPlace, sante: miseEnPlace, verification, precedentExiste, retourAutomatique: true });
  if (decision.action === ACTIONS.RETOUR_ARRIERE) {
    journal('vérification en échec : retour à la version précédente (helm rollback)');
    const retour = executeur.executer(COMMANDE_DE_RETOUR).code === 0;
    return { reussi: false, action: retour ? ACTIONS.RETOUR_ARRIERE : 'retour-arriere-en-echec', motifs: decision.motifs };
  }
  return { reussi: decision.action === ACTIONS.AUCUNE, action: decision.action, motifs: decision.motifs };
}

#!/usr/bin/env node
// Point d'entrée commun aux deux orchestrateurs (GitHub Actions, Azure DevOps) — ADR-0162, doc 05.
//
//   node deploiement/pipeline/livraison.mjs <commande> [options]
//
//   parametres               --evenement poussee|manuel --reference … --commit … --format github|azure-devops
//                            [--cible …] [--cible-par-defaut …] [--depuis …] [--jusqua …] [--manifeste <JSON>]
//                            [--registre …] [--depot <organisation>/<dépôt>]
//   version                  --reference <refs/…> --commit <sha>
//   verifier-palier          --palier dev|preprod|prod --cible azure|ovh
//   promouvoir               --palier … --reference … --manifeste <fichier> [--signataires <fichier>]
//   deployer                 --palier … --cible … --manifeste <fichier> --adresse <https://…>
//   attester                 --palier … --cible … --manifeste <fichier> [--execution <adresse de l'exécution>]
//   verifier-apres-deploiement --adresse … --version … --environnement …
//   configurer-entra         --configuration <fichier.json> [--simulation] [--rotation-oidc]
//   amorcer-les-secrets      --key-vault <nom> [--simulation] [--rotation <nom,nom>]
//   grappe-azure             --sorties <terraform output -json> --format github|azure-devops
//
// Les réglages propres à une cible viennent de l'environnement du palier (variables TELESOIN_*, doc 05 § 4) : ni
// secret ni identifiant dans les arguments, que les journaux de l'orchestrateur affichent.

import { readFileSync, writeFileSync, mkdtempSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve, dirname } from 'node:path';
import { parseArgs } from 'node:util';
import { fileURLToPath } from 'node:url';
import { Palier, verifierLaCible, versionDeLaReference } from './paliers.mjs';
import { ManifesteDeLivraison } from './manifeste.mjs';
import { ExecuteurDeProcessus, ExecuteurDeSimulation } from './executeur.mjs';
import {
  TYPE_DE_PREDICAT, commandeDeLectureDesAttestations, commandeDeVerificationDeLEtiquette, deciderLaPromotion,
  lireLesAttestations, nombreDeSignataires, predicatDePalier,
} from './promotion.mjs';
import { verifierApresDeploiement } from './verification.mjs';
import { deployerSurAzure, variablesDeLaGrappe } from './azure.mjs';
import { DeploiementOvh, argumentsSsh } from './ovh.mjs';
import { executerLesEtapes } from './etapes.mjs';
import { aReporter, planEntra } from './entra.mjs';
import { etapesDesSecrets, rappelsApresLesSecrets } from './secrets.mjs';
import { enSorties, parametresDeLaLivraison } from './parametres.mjs';

export class ErreurDUsage extends Error {}

const ICI = dirname(fileURLToPath(import.meta.url));
export const RACINE_TELESOIN = resolve(ICI, '../..');
export const CHART = join(RACINE_TELESOIN, 'deploiement/kubernetes/telesoin');
export const SIGNATAIRES_PAR_DEFAUT = join(ICI, 'signataires-autorises');
// Fichiers nécessaires sur l'hôte OVH : composition et ce qu'elle monte; jamais les sources ni un .env.
export const FICHIERS_DU_PAQUET_OVH = ['telesoin/docker-compose.yml', 'telesoin/deploiement', 'telesoin/outils', 'telesoin/media'];

const TEXTE = { type: 'string' };
const DRAPEAU = { type: 'boolean', default: false };

function options(argv, schema, requises) {
  let valeurs;
  try {
    ({ values: valeurs } = parseArgs({ args: argv, options: schema, strict: true, allowPositionals: false }));
  } catch (erreur) {
    throw new ErreurDUsage(erreur.message);
  }
  const manquantes = requises.filter((nom) => valeurs[nom] === undefined || valeurs[nom] === '');
  if (manquantes.length) throw new ErreurDUsage(`option(s) requise(s) : ${manquantes.map((n) => `--${n}`).join(', ')}`);
  return valeurs;
}

function variable(env, nom, defaut) {
  const valeur = env[nom] ?? defaut;
  if (valeur === undefined || valeur === '') throw new ErreurDUsage(`variable d'environnement requise : ${nom}`);
  return valeur;
}

function lireLeManifeste(d, fichier) {
  return ManifesteDeLivraison.lire(d.lireFichier(fichier));
}

// Vérification : la clé publique (fichier) si elle est donnée, sinon la clé de signature elle-même, sinon l'identité
// sans clé de l'orchestrateur (GitHub).
function verificationCosign(env) {
  return { cle: env.TELESOIN_COSIGN_CLE_PUBLIQUE || env.TELESOIN_COSIGN_CLE, identite: env.TELESOIN_COSIGN_IDENTITE, emetteur: env.TELESOIN_COSIGN_EMETTEUR };
}

function commandeParametres(argv, d) {
  const schema = Object.fromEntries(['evenement', 'reference', 'commit', 'format', 'cible', 'cible-par-defaut', 'depuis', 'jusqua', 'manifeste', 'registre', 'depot'].map((n) => [n, TEXTE]));
  const o = options(argv, schema, ['evenement', 'reference', 'commit', 'format']);
  const parametres = parametresDeLaLivraison({ ...o, cibleParDefaut: o['cible-par-defaut'] });
  enSorties(parametres, o.format).forEach((ligne) => d.sortie(ligne));
  return 0;
}

function commandeVersion(argv, d) {
  const o = options(argv, { reference: TEXTE, commit: TEXTE }, ['reference', 'commit']);
  d.sortie(versionDeLaReference(o.reference, o.commit));
  return 0;
}

function commandeVerifierPalier(argv, d) {
  const o = options(argv, { palier: TEXTE, cible: TEXTE }, ['palier', 'cible']);
  const palier = Palier.depuis(o.palier);
  verifierLaCible(o.cible);
  d.sortie(JSON.stringify({ palier: palier.nom, cible: o.cible, environnement: palier.environnement, exigeApprobation: palier.exigeApprobation }));
  return 0;
}

function etiquetteVerifiee(palier, reference, fichier, d) {
  if (!palier.exigeEtiquetteSignee) return false;
  if (nombreDeSignataires(d.lireFichier(fichier)) === 0) {
    d.erreur(`aucun signataire autorisé dans ${fichier} : la production ne peut pas être livrée`);
    return false;
  }
  const etiquette = reference.replace(/^refs\/tags\//, '');
  return d.executeur.executer(commandeDeVerificationDeLEtiquette(etiquette, fichier)).code === 0;
}

function attestationsDesImages(manifeste, d) {
  const verification = verificationCosign(d.env);
  return new Map(manifeste.images.map((image) => {
    const { code, sortie } = d.executeur.executer(commandeDeLectureDesAttestations(image, verification));
    return [image.nom, code === 0 ? lireLesAttestations(sortie) : []];
  }));
}

function commandePromouvoir(argv, d) {
  const o = options(argv, { palier: TEXTE, reference: TEXTE, manifeste: TEXTE, signataires: TEXTE }, ['palier', 'reference', 'manifeste']);
  const palier = Palier.depuis(o.palier);
  const manifeste = lireLeManifeste(d, o.manifeste);
  const decision = deciderLaPromotion({
    palier, reference: o.reference, manifeste,
    attestationsParImage: palier.precedent ? attestationsDesImages(manifeste, d) : new Map(),
    etiquetteVerifiee: etiquetteVerifiee(palier, o.reference, o.signataires ?? SIGNATAIRES_PAR_DEFAUT, d),
  });
  if (decision.admise) {
    d.sortie(`promotion admise : version ${manifeste.version} au palier ${palier.nom}`);
    return 0;
  }
  decision.motifs.forEach((motif) => d.erreur(`promotion refusée : ${motif}`));
  return 1;
}

// L'environnement que l'application doit déclarer est celui du palier. Seul le premier palier (dev, sans preuve exigée)
// peut en déclarer un autre (TELESOIN_ENVIRONNEMENT_SERVI) : la démonstration OVH sert « production » pour masquer le
// bandeau « données non réelles » (ADR-0194). Au-dessus, l'environnement servi reste une preuve de la cible.
export function environnementAttendu(palier, env) {
  const servi = env.TELESOIN_ENVIRONNEMENT_SERVI;
  if (!servi) return palier.environnement;
  if (palier.precedent) throw new ErreurDUsage(`TELESOIN_ENVIRONNEMENT_SERVI n'est admis qu'au palier dev, pas au palier ${palier.nom}`);
  return servi;
}

function verificateur(adresse, manifeste, palier, d) {
  const environnement = environnementAttendu(palier, d.env);
  return () => verifierApresDeploiement(
    { adresse, version: manifeste.version, environnement },
    { obtenir: d.obtenir, attendre: d.attendre, journal: d.erreur, ...d.reglagesDeVerification },
  );
}

function deployerAzure({ palier, manifeste, verifier }, d) {
  return deployerSurAzure({
    palier, manifeste, chart: CHART,
    valeursAbonnement: variable(d.env, 'TELESOIN_VALEURS_ABONNEMENT'),
    aks: { groupe: variable(d.env, 'TELESOIN_AKS_GROUPE'), nom: variable(d.env, 'TELESOIN_AKS_NOM') },
  }, { executeur: d.executeur, verifier, journal: d.erreur });
}

// Lancé depuis telesoin/, « git archive » écrit les chemins relatifs à ce dossier (« docker-compose.yml »,
// « deploiement/… »). L'hôte extrait avec --strip-components=1 (ovh.mjs) : sans dossier de tête, il retirait le premier
// niveau utile — docker-compose.yml disparaissait, deploiement/ et outils/ s'aplatissaient (livraison du 2026-12-07).
// Le préfixe donne à l'archive le dossier de tête qu'ôte l'extraction.
export const PREFIXE_DU_PAQUET_OVH = 'livraison/';

/** La commande qui produit le paquet de composition dans ce fichier (essayée telle quelle par livraison.test.mjs). */
export function commandeDuPaquetOvh(fichier, revision = 'HEAD') {
  return ['git', '-C', RACINE_TELESOIN, 'archive', '--format=tar.gz', `--prefix=${PREFIXE_DU_PAQUET_OVH}`, '-o', fichier,
    revision, '--', ...FICHIERS_DU_PAQUET_OVH.map((f) => `:(top)${f}`)];
}

function paquetOvh(d) {
  const fichier = join(d.dossierTemporaire(), 'paquet-ovh.tar.gz');
  const { code, erreur } = d.executeur.executer(commandeDuPaquetOvh(fichier));
  if (code !== 0) throw new Error(`paquet de composition : git archive en échec ${erreur.trim()}`);
  return d.lireOctets(fichier);
}

function registreOvh(manifeste, env) {
  if (!env.TELESOIN_REGISTRE_JETON) return null;
  return { adresse: manifeste.registreUnique().split('/')[0], utilisateur: variable(env, 'TELESOIN_REGISTRE_UTILISATEUR'), jeton: env.TELESOIN_REGISTRE_JETON };
}

function deployerOvh({ palier, manifeste, verifier }, d) {
  const env = d.env;
  const ssh = argumentsSsh({
    hote: variable(env, 'TELESOIN_OVH_HOTE'), utilisateur: variable(env, 'TELESOIN_OVH_UTILISATEUR'), port: env.TELESOIN_OVH_PORT ?? '22',
    cle: variable(env, 'TELESOIN_OVH_CLE'), empreintesConnues: variable(env, 'TELESOIN_OVH_KNOWN_HOSTS'),
  });
  const deploiement = new DeploiementOvh({
    distant: (commande, opts) => d.executeur.executer([...ssh, commande], opts), attendre: d.attendre, journal: d.erreur, ...d.reglagesOvh,
  });
  return deploiement.deployer({
    manifeste, horodatage: d.horodatage(), paquet: paquetOvh(d), registre: registreOvh(manifeste, env),
    hote: { racine: env.TELESOIN_OVH_RACINE ?? palier.racineOvh, projet: env.TELESOIN_OVH_PROJET ?? palier.projetOvh, nginx: env.TELESOIN_OVH_NGINX ?? 'vina_nginx' },
  }, verifier);
}

const DEPLOIEMENTS = { azure: deployerAzure, ovh: deployerOvh };

async function commandeDeployer(argv, d) {
  const o = options(argv, { palier: TEXTE, cible: TEXTE, manifeste: TEXTE, adresse: TEXTE }, ['palier', 'cible', 'manifeste', 'adresse']);
  const palier = Palier.depuis(o.palier);
  const manifeste = lireLeManifeste(d, o.manifeste);
  const verifier = verificateur(o.adresse, manifeste, palier, d);
  const resultat = await DEPLOIEMENTS[verifierLaCible(o.cible)]({ palier, manifeste, verifier }, d);
  if (resultat.reussi) {
    d.sortie(`déploiement réussi : version ${manifeste.version}, palier ${palier.nom}, cible ${o.cible}`);
    return 0;
  }
  resultat.motifs.forEach((motif) => d.erreur(`déploiement en échec : ${motif}`));
  d.erreur(`issue : ${resultat.action}`);
  return 1;
}

function commandeAttester(argv, d) {
  const o = options(argv, { palier: TEXTE, cible: TEXTE, manifeste: TEXTE, execution: TEXTE }, ['palier', 'cible', 'manifeste']);
  const palier = Palier.depuis(o.palier);
  const manifeste = lireLeManifeste(d, o.manifeste);
  const fichier = join(d.dossierTemporaire(), 'predicat.json');
  d.ecrireFichier(fichier, JSON.stringify(predicatDePalier({
    palier, version: manifeste.version, cible: verifierLaCible(o.cible), execution: o.execution ?? '', horodatage: d.maintenant(),
  })));
  const cle = d.env.TELESOIN_COSIGN_CLE ? ['--key', d.env.TELESOIN_COSIGN_CLE] : [];
  const echecs = manifeste.images.filter((image) => d.executeur.executer(
    ['cosign', 'attest', '--yes', ...cle, '--type', TYPE_DE_PREDICAT, '--predicate', fichier, image.reference],
  ).code !== 0);
  echecs.forEach((image) => d.erreur(`attestation du palier ${palier.nom} en échec pour ${image.nom}`));
  if (echecs.length === 0) d.sortie(`palier ${palier.nom} attesté pour ${manifeste.images.length} images`);
  return echecs.length === 0 ? 0 : 1;
}

async function commandeVerifierApresDeploiement(argv, d) {
  const o = options(argv, { adresse: TEXTE, version: TEXTE, environnement: TEXTE }, ['adresse', 'version', 'environnement']);
  const echecs = await verifierApresDeploiement(o, { obtenir: d.obtenir, attendre: d.attendre, journal: d.erreur, ...d.reglagesDeVerification });
  echecs.forEach((e) => d.erreur(`vérification en échec : ${e}`));
  if (echecs.length === 0) d.sortie(`vérification réussie : ${o.adresse}`);
  return echecs.length === 0 ? 0 : 1;
}

function executeurPour(simulation, d) {
  return simulation ? new ExecuteurDeSimulation({ ecrire: d.sortie }) : d.executeur;
}

function commandeConfigurerEntra(argv, d) {
  const o = options(argv, { configuration: TEXTE, simulation: DRAPEAU, 'rotation-oidc': DRAPEAU }, ['configuration']);
  const configuration = JSON.parse(d.lireFichier(o.configuration));
  const etapes = planEntra(configuration, { simulation: o.simulation, rotation: o['rotation-oidc'], horodatage: d.horodatage() });
  const valeurs = executerLesEtapes(etapes, { executeur: executeurPour(o.simulation, d), simulation: o.simulation, journal: d.erreur });
  aReporter(configuration, valeurs).forEach((ligne) => d.sortie(ligne));
  return 0;
}

function commandeAmorcerLesSecrets(argv, d) {
  const o = options(argv, { 'key-vault': TEXTE, simulation: DRAPEAU, rotation: TEXTE }, ['key-vault']);
  const rotation = (o.rotation ?? '').split(',').map((n) => n.trim()).filter(Boolean);
  const etapes = etapesDesSecrets({ coffre: o['key-vault'], rotation }, { aleatoire: d.aleatoire });
  executerLesEtapes(etapes, { executeur: executeurPour(o.simulation, d), simulation: o.simulation, journal: d.erreur });
  rappelsApresLesSecrets({ rotation }).forEach((ligne) => d.sortie(ligne));
  return 0;
}

// Les sorties Terraform du palier (deploiement/azure, ADR-0277) deviennent TELESOIN_AKS_GROUPE et TELESOIN_AKS_NOM.
function commandeGrappeAzure(argv, d) {
  const o = options(argv, { sorties: TEXTE, format: TEXTE }, ['sorties', 'format']);
  enSorties(variablesDeLaGrappe(JSON.parse(d.lireFichier(o.sorties))), o.format).forEach((ligne) => d.sortie(ligne));
  return 0;
}

// Registre des commandes : une commande nouvelle s'ajoute ici, sans toucher aux autres.
export const COMMANDES = Object.freeze({
  parametres: commandeParametres,
  version: commandeVersion,
  'verifier-palier': commandeVerifierPalier,
  promouvoir: commandePromouvoir,
  deployer: commandeDeployer,
  attester: commandeAttester,
  'verifier-apres-deploiement': commandeVerifierApresDeploiement,
  'configurer-entra': commandeConfigurerEntra,
  'amorcer-les-secrets': commandeAmorcerLesSecrets,
  'grappe-azure': commandeGrappeAzure,
});

export async function executerLaCommande([nom, ...argv], dependances) {
  const commande = COMMANDES[nom];
  if (!commande) throw new ErreurDUsage(`commande inconnue « ${nom ?? ''} » : ${Object.keys(COMMANDES).join(', ')}`);
  return commande(argv, dependances);
}

// Exclu de la couverture, comme le point d'entrée qui suit : adaptateurs du processus (fichiers, réseau, horloge),
// sans décision; chaque commande est essayée avec des doublures de ces mêmes dépendances.
/* node:coverage disable */
export function dependancesDuProcessus() {
  return {
    env: process.env,
    executeur: new ExecuteurDeProcessus(),
    lireFichier: (f) => readFileSync(f, 'utf8'),
    lireOctets: (f) => readFileSync(f),
    ecrireFichier: (f, contenu) => writeFileSync(f, contenu, { mode: 0o600 }),
    dossierTemporaire: () => mkdtempSync(join(process.env.RUNNER_TEMP ?? process.env.AGENT_TEMPDIRECTORY ?? tmpdir(), 'livraison-')),
    sortie: (ligne) => process.stdout.write(`${ligne}\n`),
    erreur: (ligne) => process.stderr.write(`${ligne}\n`),
    obtenir: fetch,
    attendre: (ms) => new Promise((r) => setTimeout(r, ms)),
    maintenant: () => new Date().toISOString(),
    horodatage: () => new Date().toISOString().replace(/\D/g, '').slice(0, 14),
    aleatoire: undefined,
  };
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  executerLaCommande(process.argv.slice(2), dependancesDuProcessus())
    .then((code) => process.exit(code))
    .catch((erreur) => {
      process.stderr.write(`${erreur.message}\n`);
      process.exit(erreur instanceof ErreurDUsage ? 2 : 1);
    });
}
/* node:coverage enable */

#!/usr/bin/env node
/**
 * Vérifie qu'aucune adresse de l'API n'est orpheline.
 *
 * Une adresse qu'aucune interface n'appelle est, au choix, du code mort ou une fonctionnalité
 * qu'on croit livrée et qui n'est atteignable par personne. Les deux se découvrent d'ordinaire en
 * production, par quelqu'un qui cherche un écran qui n'existe pas.
 *
 * Le contrôle est volontairement grossier — il lit les sources, pas le graphe d'appel — mais il
 * attrape exactement ce qu'on veut : une adresse ajoutée au serveur et jamais branchée. Un contrôle
 * fin serait plus juste et personne ne l'écrirait.
 *
 * Deux listes seulement sont admises en dérogation, et chacune porte sa raison. S'y ajoute une classe
 * d'adresses : l'API d'échange externe, appelée par les systèmes des partenaires et jamais par un écran.
 */

import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

const RACINE = new URL('../../', import.meta.url).pathname;
const CONTROLEURS = join(
  RACINE,
  'telesoin-api/telesoin-infrastructure/src/main/java/ca/vinaitsolution/telesoin/infrastructure/web',
);
const CONSOMMATEURS = [
  join(RACINE, 'telesoin-ui/src/app'),
  join(RACINE, 'telesoin-mobile/src'),
  // Le simulateur d'objets connectés et les essais de bout en bout appellent l'API directement :
  // une adresse qu'eux seuls exercent n'est pas orpheline, elle est technique.
  join(RACINE, 'telesoin-ui/e2e'),
  join(RACINE, 'simulateur-objets'),
];

/**
 * Adresses dont l'absence dans les interfaces est voulue.
 *
 * <p>Chacune est justifiée : sans justification, la dérogation devient un tapis sous lequel on
 * glisse les oublis, et la vérification ne sert plus à rien.
 */
const DEROGATIONS = new Map([
  ['GET /actuator/health', 'sonde de Docker, appelée par l’orchestrateur'],
  [
    'POST /api/supervision/alertmanager',
    'point d’entrée de système (ADR-0100) : le récepteur webhook d’Alertmanager, appelé par la supervision '
      + '(telesoin/outils/supervision/alertmanager.yml) sous son propre jeton porteur, jamais par un écran; '
      + 'éprouvé par SupervisionDeBoutEnBoutSurPostgresTest (Alertmanager réel en conteneur)',
  ],
  ['POST /api/ingestion/mesures', 'ingestion machine : passerelles et simulateur, jamais un écran'],
  [
    'POST /api/integrations/vinasign/evenements',
    'point d’entrée de système (ADR-0126) : les webhooks signés HMAC de VinaSign, émis par son serveur, jamais par '
      + 'un écran; éprouvé par EvenementsVinaSignControllerTest et SignaturesPersonnellesSurPostgresTest',
  ],
  [
    'POST /api/formulaires/{code}/usagers/{usager}',
    'saisie d’une fiche en une fois (DYN-07), conservée pour les clients d’API : depuis le lot A3 '
      + '(ADR-0032), l’écran passe par la saisie progressive et sa finalisation, qui revalident de même',
  ],
  [
    'GET /api/session/federation/retour',
    'atteinte par redirection du fournisseur d’identité, jamais appelée par un écran : c’est le '
      + 'navigateur que le fournisseur y envoie, et l’application n’en apprend l’issue qu’au '
      + 'retour sur /connexion',
  ],
  ['GET /api/analytique/odata',
      'flux OData v4 en lecture (critère 11.3, ADR-0098) : lu par l’outil de BI de l’établissement (Power BI, Excel) '
      + 'avec un compte de lecture PostgreSQL, jamais par un écran — l’écran « Lecture analytique » en remet '
      + 'l’adresse; éprouvé par ExploitationAutonomeSurPostgresTest et les scénarios BDD des points d’entrée'],
  ['GET /api/analytique/odata/$metadata',
      'flux OData v4 en lecture (critère 11.3, ADR-0098) : lu par l’outil de BI de l’établissement (Power BI, Excel) '
      + 'avec un compte de lecture PostgreSQL, jamais par un écran — l’écran « Lecture analytique » en remet '
      + 'l’adresse; éprouvé par ExploitationAutonomeSurPostgresTest et les scénarios BDD des points d’entrée'],
  ['GET /api/analytique/odata/{ensemble}',
      'flux OData v4 en lecture (critère 11.3, ADR-0098) : lu par l’outil de BI de l’établissement (Power BI, Excel) '
      + 'avec un compte de lecture PostgreSQL, jamais par un écran — l’écran « Lecture analytique » en remet '
      + 'l’adresse; éprouvé par ExploitationAutonomeSurPostgresTest et les scénarios BDD des points d’entrée'],
]);

/**
 * API d'échange externe (critères 8.4 et 19.2, ADR-0096) : les adresses sous ce préfixe versionné sont appelées
 * par les systèmes des partenaires, avec un jeton OAuth2 de l'émetteur, jamais par un écran — la chaîne de sécurité
 * qui les sert refuse d'ailleurs toute session. Elles ne sont pas orphelines : elles sont externes. Leur consommateur
 * est éprouvé par ApiExterneSurKeycloakTest et par les scénarios US-447; un test d'architecture exige un scope sur
 * chacune.
 */
const API_EXTERNE = /^\/api\/externe\/v\d+(\/|$)/;

function fichiers(racine, extensions) {
  const trouves = [];
  const parcourir = (chemin) => {
    let entrees;
    try {
      entrees = readdirSync(chemin);
    } catch {
      return; // Un dossier absent — le simulateur par exemple — n'est pas une erreur.
    }
    for (const entree of entrees) {
      if (entree === 'node_modules' || entree === 'target' || entree.startsWith('.')) {
        continue;
      }
      const complet = join(chemin, entree);
      if (statSync(complet).isDirectory()) {
        parcourir(complet);
      } else if (extensions.some((extension) => entree.endsWith(extension))) {
        trouves.push(complet);
      }
    }
  };
  parcourir(racine);
  return trouves;
}

/** Extrait les adresses déclarées par les contrôleurs Spring. */
function adressesDeclarees() {
  const adresses = [];
  for (const fichier of fichiers(CONTROLEURS, ['.java'])) {
    const source = readFileSync(fichier, 'utf8');
    const base = source.match(/@RequestMapping\("([^"]+)"\)/)?.[1] ?? '';
    const motif = /@(Get|Post|Put|Delete|Patch)Mapping(?:\(\s*(?:value\s*=\s*)?"([^"]*)"[^)]*\))?/g;
    let occurrence;
    while ((occurrence = motif.exec(source)) !== null) {
      const verbe = occurrence[1].toUpperCase();
      const chemin = `${base}${occurrence[2] ?? ''}`;
      adresses.push({ verbe, chemin, fichier: relative(RACINE, fichier) });
    }
  }
  return adresses;
}

/**
 * Découpe une adresse en ses morceaux littéraux.
 *
 * <p>Une interface n'écrit jamais l'adresse d'un trait : elle interpole un identifiant, et souvent
 * elle assemble le dernier segment ailleurs — « agir(identifiant, 'prise-en-charge') ». Chercher
 * l'adresse entière ne trouverait donc à peu près rien.
 *
 * <p>On cherche plutôt <strong>tous ses morceaux littéraux dans un même fichier</strong>. Le
 * contrôle reste grossier — deux morceaux peuvent se rencontrer par hasard — mais il attrape ce
 * qu'on veut : une adresse ajoutée au serveur qu'aucun fichier d'interface ne mentionne.
 */
function morceauxLitteraux(chemin) {
  return chemin
    .split(/\{[^}]+\}|\*/)
    .map((morceau) => morceau.replace(/^\/+|\/+$/g, ''))
    .filter((morceau) => morceau.length > 0);
}

/**
 * Retire les motifs d'adresses que les essais <strong>simulent</strong> : « page.route('…') ».
 *
 * <p>Simuler une adresse dit ce qu'un écran pourrait appeler, jamais qu'il l'appelle. Les compter
 * comme des appels rendait la vérification aveugle à toute adresse simulée par principe — c'est
 * ainsi que « POST /api/appels/{identifiant}/sans-reponse » n'a été appelée par aucune interface
 * sans que rien ne le signale, la simulation des appels la reprenant dans son motif.
 */
function sansSimulations(source) {
  return source.replace(/\.route\(\s*(['"`])(?:(?!\1)[^\\]|\\.)*\1/g, '.route(');
}

function sourcesConsommatrices() {
  const contenus = [];
  for (const racine of CONSOMMATEURS) {
    for (const fichier of fichiers(racine, ['.ts', '.tsx', '.html', '.py'])) {
      contenus.push(sansSimulations(readFileSync(fichier, 'utf8')));
    }
  }
  return contenus;
}

const adresses = adressesDeclarees();
const sources = sourcesConsommatrices();

const orphelines = adresses.filter(({ verbe, chemin }) => {
  if (DEROGATIONS.has(`${verbe} ${chemin}`) || API_EXTERNE.test(chemin)) {
    return false;
  }
  const morceaux = morceauxLitteraux(chemin);
  // Tous les morceaux dans un même fichier : « /api/alertes/ » et « prise-en-charge » peuvent
  // s'écrire à deux endroits du même service, mais pas dans deux fichiers sans rapport.
  return !sources.some((source) => morceaux.every((morceau) => source.includes(morceau)));
});

console.log(`${adresses.length} adresse(s) déclarée(s) par le serveur, dont `
  + `${adresses.filter(({ chemin }) => API_EXTERNE.test(chemin)).length} de l'API d'échange externe.`);
console.log(`${CONSOMMATEURS.length} arborescence(s) de consommateurs examinée(s).`);

if (orphelines.length > 0) {
  console.error(`\n${orphelines.length} adresse(s) qu'aucune interface n'appelle :\n`);
  for (const { verbe, chemin, fichier } of orphelines) {
    console.error(`  ${verbe.padEnd(6)} ${chemin}\n         déclarée dans ${fichier}`);
  }
  console.error(
    "\nSoit l'écran qui devait s'en servir n'existe pas, soit l'adresse est morte.\n" +
      'Dans les deux cas, mieux vaut le savoir ici.',
  );
  process.exit(1);
}

console.log('\nAucune adresse orpheline : toutes sont appelées par au moins une interface.');

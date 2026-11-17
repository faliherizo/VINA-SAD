/**
 * Capture les réponses réelles de l'API dans `e2e/donnees/captures`.
 *
 * Deux jeux de fichiers coexistent, et la distinction est délibérée :
 *
 *   * `e2e/donnees/*.json` — fixtures **curées**, servies aux scénarios. Elles portent de quoi
 *     éprouver le tri, le filtrage et les états limites : le jeu de démonstration réel n'a pas
 *     assez d'alertes pour cela, et écrire un scénario autour de deux lignes ne prouverait rien ;
 *   * `e2e/donnees/captures/*.json` — réponses **réelles** du serveur, servant de référence de
 *     contrat.
 *
 * Le risque connu des fixtures écrites à la main est la dérive : elles finissent par décrire une
 * API qui n'existe plus, et les scénarios passent contre une interface cassée. C'est
 * `contrat-des-fixtures.spec.ts` qui l'empêche, en comparant la forme des deux jeux.
 *
 * Usage : la pile doit tourner (docker compose up -d), puis
 *   node e2e/capturer-fixtures.mjs
 */
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const RACINE = join(dirname(fileURLToPath(import.meta.url)), 'donnees', 'captures');
const API = process.env.TELESOIN_API ?? 'http://localhost:4200';

const USAGER = '11111111-1111-4111-8111-111111111111';

const COMPTES = {
  intervenant: {
    'X-Telesoin-Utilisateur': 'inf.tremblay',
    'X-Telesoin-Etablissement': 'SQ-CN',
    'X-Telesoin-Roles': 'ROLE_TS_INTERVENANT,ROLE_TS_INSCRIPTION',
  },
  pilote: {
    'X-Telesoin-Utilisateur': 'dr.gagnon',
    'X-Telesoin-Etablissement': 'SQ-CN',
    'X-Telesoin-Roles': 'ROLE_TS_PILOTAGE,ROLE_TS_EXTRACTION',
  },
  parc: {
    'X-Telesoin-Utilisateur': 'magasin.capitale',
    'X-Telesoin-Etablissement': 'SQ-CN',
    'X-Telesoin-Roles': 'ROLE_TS_PARC',
  },
  usager: {
    'X-Telesoin-Utilisateur': USAGER,
    'X-Telesoin-Etablissement': 'SQ-CN',
    'X-Telesoin-Roles': 'ROLE_TS_USAGER',
  },
};

const CAPTURES = [
  ['file-alertes.json', 'intervenant', '/api/tableau-bord/alertes?page=0&taille=25'],
  ['cohorte.json', 'intervenant', '/api/tableau-bord/cohorte?page=0&taille=25'],
  ['volumetrie.json', 'intervenant', '/api/tableau-bord/volumetrie'],
  ['dossier-usager.json', 'intervenant', `/api/usagers/${USAGER}/dossier`],
  ['espace-usager.json', 'usager', `/api/espace-usager/${USAGER}`],
  ['rappels.json', 'intervenant', `/api/communication/usagers/${USAGER}/rappels`],
  ['messages.json', 'intervenant', `/api/communication/usagers/${USAGER}/messages?page=0&taille=25`],
  ['protocoles.json', 'pilote', '/api/protocoles?page=0&taille=25'],
  ['parc.json', 'parc', '/api/parc?page=0&taille=25'],
  ['parc-compteurs.json', 'parc', '/api/parc/compteurs'],
  ['utilisation.json', 'pilote', '/api/utilisation?jours=30'],
  ['dictionnaire.json', 'pilote', '/api/extraction/dictionnaire'],
];

let echecs = 0;

for (const [fichier, compte, chemin] of CAPTURES) {
  const reponse = await fetch(`${API}${chemin}`, { headers: COMPTES[compte] });
  if (!reponse.ok) {
    console.error(`✗ ${fichier} — ${reponse.status} sur ${chemin}`);
    echecs += 1;
    continue;
  }
  const charge = await reponse.json();
  writeFileSync(join(RACINE, fichier), `${JSON.stringify(charge, null, 2)}\n`, 'utf8');
  console.log(`✓ ${fichier}`);
}

if (echecs > 0) {
  console.error(`\n${echecs} capture(s) en échec : les fixtures correspondantes sont inchangées.`);
  process.exit(1);
}

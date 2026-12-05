#!/usr/bin/env node
// Porte de sécurité de la chaîne de livraison (Devis 13.11, 16.3, 16.4; ADR-0106).
//
// Lit les rapports bruts des outils (Trivy, npm audit, OWASP Dependency-Check, OWASP ZAP), les
// confronte au registre des exceptions et aux règles ZAP versionnés, puis décide : toute
// vulnérabilité bloquante qui n'est pas couverte par une exception en vigueur fait échouer la porte.
// Une analyse qui n'a pas pu s'exécuter la fait échouer aussi : ce qui n'est pas mesuré ne passe pas.
//
// Usage :
//   node evaluer.mjs <dossier des rapports> <exceptions.tsv> <zap-regles.tsv> <AAAA-MM-JJ> [<résumé.md>]
// Écrit dans le dossier des rapports : rapport.md, rapport.sarif, decision.json.

import { existsSync, readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

export class ErreurDeRegistre extends Error {}

export const SEVERITES = ['CRITIQUE', 'ELEVEE', 'MOYENNE', 'FAIBLE', 'INFO'];
const DEPUIS_TRIVY = { CRITICAL: 'CRITIQUE', HIGH: 'ELEVEE', MEDIUM: 'MOYENNE', LOW: 'FAIBLE', UNKNOWN: 'INFO' };
const DEPUIS_NPM = { critical: 'CRITIQUE', high: 'ELEVEE', moderate: 'MOYENNE', low: 'FAIBLE', info: 'INFO' };
const DEPUIS_ZAP = { 3: 'ELEVEE', 2: 'MOYENNE', 1: 'FAIBLE', 0: 'INFO' };
const DATE_ISO = /^\d{4}-\d{2}-\d{2}$/;

function constat(champs) {
  return Object.freeze({ correctif: '', titre: '', version: '', ...champs });
}

// Trivy : seules les vulnérabilités critiques ou élevées DONT UN CORRECTIF EXISTE bloquent — même
// seuil que « ignore-unfixed » de la CI. Une vulnérabilité sans correctif est signalée et suivie au
// registre des correctifs; bloquer dessus arrêterait toute livraison sans rien rendre corrigeable.
export function constatsTrivy(rapport, cible) {
  return (rapport.Results ?? []).flatMap((resultat) => (resultat.Vulnerabilities ?? []).map((v) => {
    const severite = DEPUIS_TRIVY[v.Severity] ?? 'INFO';
    const correctif = v.FixedVersion ?? '';
    return constat({
      outil: 'trivy', cible, identifiant: v.VulnerabilityID, composant: v.PkgName, version: v.InstalledVersion,
      correctif, severite, titre: v.Title ?? '', emplacement: resultat.Target,
      bloquant: Boolean(correctif) && ['CRITIQUE', 'ELEVEE'].includes(severite),
    });
  }));
}

function identifiantNpm(avis) {
  const suffixe = String(avis.url ?? '').split('/').pop();
  return suffixe || `npm-${avis.source}`;
}

// npm audit : un paquet porte ses avis dans « via »; une chaîne de caractères n'y est qu'un renvoi vers
// un autre paquet vulnérable, déjà compté pour lui-même.
export function constatsNpmAudit(rapport, cible) {
  if (rapport.error) throw new ErreurDeRegistre(`npm audit (${cible}) en échec : ${rapport.error.summary ?? rapport.error.code}`);
  return Object.values(rapport.vulnerabilities ?? {}).flatMap((paquet) => paquet.via
    .filter((avis) => typeof avis === 'object')
    .map((avis) => {
      const severite = DEPUIS_NPM[avis.severity] ?? 'INFO';
      return constat({
        outil: 'npm-audit', cible, identifiant: identifiantNpm(avis), composant: paquet.name, version: avis.range ?? '',
        correctif: correctifNpm(paquet.fixAvailable), severite, titre: avis.title ?? '', emplacement: 'package-lock.json',
        bloquant: ['CRITIQUE', 'ELEVEE'].includes(severite),
      });
    }));
}

function correctifNpm(correctif) {
  if (correctif === true) return 'npm audit fix';
  if (!correctif) return '';
  return `${correctif.name}@${correctif.version}${correctif.isSemVerMajor ? ' (majeure)' : ''}`;
}

function scoreCvss(vulnerabilite) {
  return vulnerabilite.cvssv3?.baseScore ?? vulnerabilite.cvssv4?.cvssData?.baseScore ?? vulnerabilite.cvssv2?.score ?? 0;
}

function severiteCvss(score) {
  if (score >= 9) return 'CRITIQUE';
  if (score >= 7) return 'ELEVEE';
  if (score >= 4) return 'MOYENNE';
  return score > 0 ? 'FAIBLE' : 'INFO';
}

// Dependency-Check : même seuil que « failBuildOnCVSS » documenté par la politique (CVSS ≥ 7).
export function constatsDependencyCheck(rapport) {
  return (rapport.dependencies ?? []).flatMap((dependance) => (dependance.vulnerabilities ?? []).map((v) => {
    const score = scoreCvss(v);
    return constat({
      outil: 'dependency-check', cible: 'telesoin-api', identifiant: v.name, composant: dependance.fileName,
      severite: severiteCvss(score), titre: `CVSS ${score}`, emplacement: dependance.filePath ?? dependance.fileName,
      bloquant: score >= 7,
    });
  }));
}

// ZAP : une alerte de risque moyen ou élevé bloque, sauf règle IGNORE justifiée; FAIL force le blocage.
export function constatsZap(rapport, cible, regles) {
  return (rapport.site ?? []).flatMap((site) => (site.alerts ?? []).map((alerte) => {
    const regle = regles.get(String(alerte.pluginid));
    const severite = DEPUIS_ZAP[alerte.riskcode] ?? 'INFO';
    const parDefaut = ['ELEVEE', 'MOYENNE'].includes(severite);
    return constat({
      outil: 'zap', cible, identifiant: `zap-${alerte.pluginid}`, composant: site['@name'],
      severite, titre: `${alerte.name ?? alerte.alert} (${alerte.count ?? alerte.instances?.length ?? 0} occurrence(s))`,
      emplacement: alerte.instances?.[0]?.uri ?? site['@name'],
      bloquant: regle?.action === 'FAIL' || (parDefaut && !['IGNORE', 'INFO'].includes(regle?.action)),
      ignore: regle?.action === 'IGNORE',
    });
  }));
}

function lignesUtiles(texte) {
  return texte.split('\n').map((ligne) => ligne.replace(/\r$/, '')).filter((ligne) => ligne.trim() && !ligne.startsWith('#'));
}

// Registre des exceptions : identifiant, composant, justification, entrée au registre des correctifs,
// date de revue. Une ligne incomplète est une erreur, jamais une exception silencieusement élargie.
export function lireExceptions(texte) {
  return lignesUtiles(texte).slice(1).map((ligne, rang) => {
    const [identifiant, composant, justification, registre, revue] = ligne.split('\t').map((c) => c?.trim());
    if (!identifiant || !composant || !justification || !registre || !DATE_ISO.test(revue ?? '')) {
      throw new ErreurDeRegistre(`exception n° ${rang + 1} incomplète : identifiant, composant, justification, registre et date de revue AAAA-MM-JJ sont exigés`);
    }
    return Object.freeze({ identifiant, composant, justification, registre, revue });
  });
}

// Règles ZAP au format de zap-baseline.py (-c) : « identifiant<TAB>IGNORE|INFO|WARN|FAIL<TAB>nom ».
// INFO rend l'alerte non bloquante sans la masquer. Chaque IGNORE ou INFO doit être précédé d'un commentaire
// de justification : sans lui, la règle est refusée. OUTOFSCOPE n'est pas admis : une exclusion d'adresse
// échapperait au registre.
export function lireReglesZap(texte) {
  const regles = new Map();
  let justifiee = false;
  for (const ligne of texte.split('\n').map((l) => l.replace(/\r$/, ''))) {
    if (ligne.startsWith('#')) { justifiee = ligne.slice(1).trim().length > 0; continue; }
    if (!ligne.trim()) { justifiee = false; continue; }
    const [identifiant, action, nom = ''] = ligne.split('\t').map((c) => c.trim());
    if (!['IGNORE', 'INFO', 'WARN', 'FAIL'].includes(action)) throw new ErreurDeRegistre(`règle ZAP ${identifiant} : action « ${action} » inconnue`);
    if (['IGNORE', 'INFO'].includes(action) && !justifiee) throw new ErreurDeRegistre(`règle ZAP ${identifiant} abaissée (${action}) sans justification`);
    regles.set(identifiant, Object.freeze({ action, nom }));
    justifiee = false;
  }
  return regles;
}

function couvre(exception, c) {
  if (exception.identifiant !== c.identifiant) return false;
  return exception.composant === '*' || exception.composant === c.composant || exception.composant === `${c.cible}:${c.composant}`;
}

// Décision : bloquant (non accepté ou exception échue), accepté (exception en vigueur), signalé.
export function decider(constats, exceptions, aujourdhui, etapes = []) {
  const utilisees = new Set();
  const classes = constats.map((c) => {
    const exception = exceptions.find((e) => couvre(e, c));
    if (exception) utilisees.add(exception);
    if (c.ignore) return { ...c, statut: 'ignore' };
    if (!c.bloquant) return { ...c, statut: 'signale', exception };
    if (exception && exception.revue >= aujourdhui) return { ...c, statut: 'accepte', exception };
    return { ...c, statut: 'bloquant', exception, echue: Boolean(exception) };
  });
  const etapesEnEchec = etapes.filter((e) => e.etat === 'echec');
  const bloquants = classes.filter((c) => c.statut === 'bloquant');
  return {
    date: aujourdhui, constats: classes, etapes, bloquants, etapesEnEchec,
    acceptes: classes.filter((c) => c.statut === 'accepte'),
    exceptionsInutilisees: exceptions.filter((e) => !utilisees.has(e)),
    reussite: bloquants.length === 0 && etapesEnEchec.length === 0,
  };
}

export function compter(constats) {
  const parCible = new Map();
  for (const c of constats) {
    const cle = `${c.outil} — ${c.cible}`;
    const ligne = parCible.get(cle) ?? Object.fromEntries([...SEVERITES, 'bloquant', 'accepte'].map((s) => [s, 0]));
    ligne[c.severite] += 1;
    if (c.statut === 'bloquant') ligne.bloquant += 1;
    if (c.statut === 'accepte') ligne.accepte += 1;
    parCible.set(cle, ligne);
  }
  return parCible;
}

function echapper(texte) {
  return String(texte ?? '').replaceAll('|', '\\|').replaceAll('\n', ' ');
}

function tableauDesConstats(constats) {
  if (constats.length === 0) return ['Aucun.'];
  return ['| Outil | Cible | Identifiant | Composant | Version | Sévérité | Correctif | Exception |', '|---|---|---|---|---|---|---|---|',
    ...constats.map((c) => `| ${c.outil} | ${c.cible} | ${c.identifiant} | ${echapper(c.composant)} | ${echapper(c.version)} | ${c.severite} | ${echapper(c.correctif)} | ${c.exception ? `${c.exception.registre}, revue ${c.exception.revue}${c.echue ? ' (échue)' : ''}` : '—'} |`)];
}

export function rendreMarkdown(decision, contexte = {}, { detail = true } = {}) {
  const lignes = [
    `# Analyse de sécurité outillée — ${decision.date}`, '',
    ...(detail ? [] : ['> Résumé produit par `telesoin/outils/securite/analyser.sh` (ADR-0106) : ne pas éditer à la main, relancer l\'analyse.', '']),
    `**Décision : ${decision.reussite ? 'RÉUSSITE' : 'ÉCHEC'}** — ${decision.bloquants.length} vulnérabilité(s) bloquante(s) non acceptée(s), ${decision.acceptes.length} acceptée(s) par exception, ${decision.etapesEnEchec.length} analyse(s) en échec.`, '',
    '## Outils et bases', '', '| Élément | Valeur |', '|---|---|',
    ...Object.entries(contexte.outils ?? {}).map(([cle, valeur]) => `| ${echapper(cle)} | ${echapper(valeur)} |`), '',
    '## Analyses exécutées', '', '| Analyse | État | Détail |', '|---|---|---|',
    ...decision.etapes.map((e) => `| ${e.nom} | ${e.etat} | ${echapper(e.detail ?? '')} |`), '',
    '## Décompte par outil et cible', '', `| Outil — cible | ${SEVERITES.join(' | ')} | Bloquantes | Acceptées |`, `|---|${SEVERITES.map(() => '---:').join('|')}|---:|---:|`,
    ...[...compter(decision.constats)].map(([cle, n]) => `| ${cle} | ${SEVERITES.map((s) => n[s]).join(' | ')} | ${n.bloquant} | ${n.accepte} |`), '',
    '## Bloquantes', '', ...tableauDesConstats(decision.bloquants), '',
    '## Acceptées par exception', '', ...tableauDesConstats(decision.acceptes), '',
  ];
  if (decision.exceptionsInutilisees.length) {
    lignes.push('## Exceptions sans objet (à retirer du registre)', '', ...decision.exceptionsInutilisees.map((e) => `- ${e.identifiant} (${e.composant}) — ${e.registre}`), '');
  }
  if (detail) lignes.push('## Signalées, non bloquantes', '', ...tableauDesConstats(decision.constats.filter((c) => c.statut === 'signale')), '');
  return `${lignes.join('\n')}\n`;
}

const NIVEAU_SARIF = { bloquant: 'error', accepte: 'note', signale: 'warning', ignore: 'none' };

// Code Scanning refuse un emplacement dont le schéma n'est ni « file » ni web : Trivy nomme une image
// « telesoin-api:analyse (alpine …) », lu comme le schéma « telesoin-api ». Le constat est alors rattaché au
// Dockerfile qui produit l'image, le seul fichier du dépôt où le corriger.
const SOURCES_DES_IMAGES = { 'image-api': 'telesoin/telesoin-api/Dockerfile', 'image-ui': 'telesoin/telesoin-ui/Dockerfile' };
// GitHub (code scanning) refuse un emplacement SARIF en « http(s) » : seul un fichier du dépôt est admis. Un constat ZAP
// se rattache au fichier qui décrit ce qui a été balayé; l'adresse reste dans le message (composant = site balayé).
const SOURCES_DES_BALAYAGES = { api: 'telesoin/performance/openapi/telesoin-openapi.json', base: 'telesoin/telesoin-ui/nginx.conf' };
const SOURCES_DES_DEPENDANCES = { 'telesoin-api': 'telesoin/telesoin-api/pom.xml' };
const SOURCE_PAR_DEFAUT = 'telesoin/outils/securite/analyser.sh';

export function emplacementSarif(constat) {
  const emplacement = constat.emplacement || constat.cible;
  if (/^https?:/i.test(emplacement)) return SOURCES_DES_BALAYAGES[constat.cible] ?? SOURCE_PAR_DEFAUT;
  // Un chemin absolu hors du dépôt (bibliothèque du dépôt Maven local, relevée par Dependency-Check) : le POM qui l'amène.
  if (emplacement.startsWith('/')) return SOURCES_DES_DEPENDANCES[constat.cible] ?? SOURCE_PAR_DEFAUT;
  if (!/^[a-z][a-z0-9+.-]*:/i.test(emplacement)) return emplacement;
  return SOURCES_DES_IMAGES[constat.cible] ?? constat.cible;
}

export function rendreSarif(decision) {
  const regles = [...new Map(decision.constats.map((c) => [c.identifiant, { id: c.identifiant, shortDescription: { text: c.titre || c.identifiant } }])).values()];
  return {
    version: '2.1.0',
    $schema: 'https://json.schemastore.org/sarif-2.1.0.json',
    runs: [{
      tool: { driver: { name: 'telesoin-porte-de-securite', informationUri: 'https://owasp.org/', rules: regles } },
      results: decision.constats.map((c) => ({
        ruleId: c.identifiant, level: NIVEAU_SARIF[c.statut],
        message: { text: `${c.outil} · ${c.cible} · ${c.composant} ${c.version} · ${c.severite} · ${c.statut}${c.correctif ? ` · correctif : ${c.correctif}` : ''}` },
        locations: [{ physicalLocation: { artifactLocation: { uri: emplacementSarif(c) } } }],
      })),
    }],
  };
}

const LECTEURS = [
  [/^trivy-(?!version\.json$)(.+)\.json$/, (json, cible) => constatsTrivy(json, cible)],
  [/^npm-audit-(.+)\.json$/, (json, cible) => constatsNpmAudit(json, cible)],
  [/^dependency-check-report\.json$/, (json) => constatsDependencyCheck(json)],
];

export function lireRapports(dossier, regles, { lire = readFileSync, lister = readdirSync } = {}) {
  return lister(dossier).sort().flatMap((fichier) => {
    const zap = fichier.match(/^zap-(.+)\.json$/);
    if (zap) return constatsZap(JSON.parse(lire(join(dossier, fichier), 'utf8')), zap[1], regles);
    for (const [motif, lecteur] of LECTEURS) {
      const trouve = fichier.match(motif);
      if (trouve) return lecteur(JSON.parse(lire(join(dossier, fichier), 'utf8')), trouve[1]);
    }
    return [];
  });
}

function lireSiPresent(chemin, { lire, existe }) {
  return existe(chemin) ? lire(chemin, 'utf8') : '';
}

// Contexte écrit par analyser.sh : état de chaque analyse (etapes.tsv), outils (outils.tsv), et les dates
// des bases de vulnérabilités que les outils déclarent eux-mêmes.
export function lireContexte(dossier, acces) {
  const tsv = (nom) => lireSiPresent(join(dossier, nom), acces).split('\n').filter(Boolean).map((l) => l.split('\t'));
  const outils = Object.fromEntries(tsv('outils.tsv').map(([cle, valeur]) => [cle, valeur ?? '']));
  const trivy = lireSiPresent(join(dossier, 'trivy-version.json'), acces);
  if (trivy) {
    const version = JSON.parse(trivy);
    outils['Trivy'] = version.Version;
    outils['Base Trivy (vulnérabilités), mise à jour'] = version.VulnerabilityDB?.UpdatedAt ?? 'inconnue';
    if (version.JavaDB) outils['Base Trivy (Java), mise à jour'] = version.JavaDB.UpdatedAt;
  }
  const dependencyCheck = lireSiPresent(join(dossier, 'dependency-check-report.json'), acces);
  if (dependencyCheck) {
    const { scanInfo = {} } = JSON.parse(dependencyCheck);
    outils['Dependency-Check (moteur)'] = scanInfo.engineVersion ?? 'inconnu';
    for (const source of scanInfo.dataSource ?? []) outils[`Dependency-Check : ${source.name}`] = source.timestamp;
  }
  const zap = lireSiPresent(join(dossier, 'zap-version.txt'), acces).trim();
  if (zap) outils['OWASP ZAP'] = zap;
  const etapes = tsv('etapes.tsv').map(([nom, etat, detail]) => ({ nom, etat, detail: detail ?? '' }));
  return { outils, etapes };
}

export function executer(argv, { lire = readFileSync, ecrire = writeFileSync, lister = readdirSync, existe = existsSync } = {}) {
  const [dossier, fichierExceptions, fichierRegles, aujourdhui, resume] = argv;
  if (!dossier || !fichierExceptions || !fichierRegles || !DATE_ISO.test(aujourdhui ?? '')) {
    throw new ErreurDeRegistre('usage : evaluer.mjs <rapports> <exceptions.tsv> <zap-regles.tsv> <AAAA-MM-JJ> [<résumé.md>]');
  }
  const regles = lireReglesZap(lire(fichierRegles, 'utf8'));
  const contexte = lireContexte(dossier, { lire, existe });
  const decision = decider(lireRapports(dossier, regles, { lire, lister }), lireExceptions(lire(fichierExceptions, 'utf8')), aujourdhui, contexte.etapes);
  ecrire(join(dossier, 'rapport.md'), rendreMarkdown(decision, contexte));
  ecrire(join(dossier, 'rapport.sarif'), `${JSON.stringify(rendreSarif(decision), null, 2)}\n`);
  ecrire(join(dossier, 'decision.json'), `${JSON.stringify({ reussite: decision.reussite, bloquants: decision.bloquants, acceptes: decision.acceptes }, null, 2)}\n`);
  if (resume) ecrire(resume, rendreMarkdown(decision, contexte, { detail: false }));
  return decision;
}

// Exclu de la couverture : point d'entrée en ligne de commande, sa logique est dans executer(), essayée.
/* node:coverage disable */
if (process.argv[1] === fileURLToPath(import.meta.url)) {
  try {
    const decision = executer(process.argv.slice(2));
    console.log(`Porte de sécurité : ${decision.reussite ? 'réussite' : 'ÉCHEC'} (${decision.bloquants.length} bloquante(s), ${decision.acceptes.length} acceptée(s), ${decision.etapesEnEchec.length} analyse(s) en échec)`);
    process.exit(decision.reussite ? 0 : 1);
  } catch (erreur) {
    console.error(erreur.message);
    process.exit(2);
  }
}
/* node:coverage enable */

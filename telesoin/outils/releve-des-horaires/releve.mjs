#!/usr/bin/env node
// Client de relevé quotidien des horaires (Devis 17.6, US-622, ADR-0231).
//
// Relève, par l'API externe et sous le scope telesoin.horaires.relever, les rendez-vous en vigueur et planifiés, et
// les range en JSON, CSV et HTML hors ligne dans un dossier que l'organisme contrôle. Sans étape manuelle :
//
//   node releve.mjs              tourne en continu, relève chaque jour à TELESOIN_RELEVE_HEURE (fuseau
//                                TELESOIN_RELEVE_FUSEAU), et rattrape dès qu'un relevé réussi date de plus de 24 h;
//   node releve.mjs --une-fois   relève une fois et rend 0 ou 1 (cron, planificateur de tâches Windows).
//
// Réglages : voir configuration.mjs et docs/…/05_gouvernance/26_releve_quotidien_des_horaires.md.
import { pathToFileURL } from 'node:url';
import { clientDuReleve } from './api.mjs';
import { lireLaConfiguration } from './configuration.mjs';
import { depotDesReleves } from './depot.mjs';
import { rendreLeHtml } from './html.mjs';

export const FORMAT = 'telesoin.releve-des-horaires';
const HEURE_MS = 3_600_000;
const REPRISE_APRES_ECHEC_MS = 15 * 60_000;

export class ErreurDeFormat extends Error {
  constructor(message) {
    super(message);
    this.name = 'ErreurDeFormat';
  }
}

/** La date et l'heure locales de `instant` dans `fuseau`. */
export function dansLeFuseau(instant, fuseau) {
  const parties = Object.fromEntries(new Intl.DateTimeFormat('en-CA', { timeZone: fuseau, year: 'numeric',
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
    .formatToParts(instant).map((p) => [p.type, p.value]));
  return { jour: `${parties.year}-${parties.month}-${parties.day}`, minutes: Number(parties.hour) * 60
    + Number(parties.minute) };
}

function decaler(jour, jours) {
  const date = new Date(`${jour}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + jours);
  return date.toISOString().slice(0, 10);
}

/** La fenêtre demandée : celle de la plateforme (veille à J+14) si aucun réglage ne la fixe. */
export function fenetreDemandee(config, instant) {
  if (config.joursAvant === null && config.joursApres === null) return {};
  const { jour } = dansLeFuseau(instant, config.fuseau);
  return { du: decaler(jour, -(config.joursAvant ?? 1)), au: decaler(jour, config.joursApres ?? 14) };
}

/**
 * Faut-il relever maintenant ? Oui à l'heure prévue si le jour n'a pas encore son relevé, et en tout temps si le
 * dernier succès date de 24 h ou plus (démarrage tardif, panne de la nuit); jamais moins de 15 min après un échec.
 */
export function doitRelever(etat, config, instant) {
  const maintenant = instant.getTime();
  if (etat.dernierEchec && maintenant - Date.parse(etat.dernierEchec) < REPRISE_APRES_ECHEC_MS
    && (!etat.dernierSucces || Date.parse(etat.dernierEchec) > Date.parse(etat.dernierSucces))) return false;
  if (!etat.dernierSucces || maintenant - Date.parse(etat.dernierSucces) >= 24 * HEURE_MS) return true;
  const ici = dansLeFuseau(instant, config.fuseau);
  const dernier = dansLeFuseau(new Date(etat.dernierSucces), config.fuseau);
  return dernier.jour < ici.jour && ici.minutes >= config.heure.heures * 60 + config.heure.minutes;
}

function verifierLeFormat(page) {
  if (page?.format !== FORMAT || !/^1\.\d+$/.test(String(page.version))) {
    throw new ErreurDeFormat(`Format inattendu : ${page?.format} ${page?.version} (attendu ${FORMAT} 1.x).`);
  }
}

async function toutesLesPages(client, parametres, taille) {
  const premiere = await client.pageJson({ ...parametres, page: 0, taille });
  verifierLeFormat(premiere);
  const vus = new Map(premiere.rendezVous.map((rv) => [rv.identifiant, rv]));
  for (let page = 1; page < premiere.page.pages; page++) {
    const suite = await client.pageJson({ ...parametres, page, taille });
    verifierLeFormat(suite);
    for (const rv of suite.rendezVous) vus.set(rv.identifiant, rv);
  }
  const rendezVous = [...vus.values()];
  return { ...premiere, page: { numero: 0, taille, elements: rendezVous.length, total: rendezVous.length, pages: 1,
    suivante: false }, rendezVous };
}

/* Les pages CSV mises bout à bout : la marque d'ordre et l'en-tête de colonnes ne restent qu'en tête. */
async function toutLeCsv(client, parametres, taille, pages) {
  let csv = await client.pageCsv({ ...parametres, page: 0, taille });
  for (let page = 1; page < pages; page++) {
    const suite = (await client.pageCsv({ ...parametres, page, taille })).replace(/^﻿/, '');
    csv += suite.slice(suite.indexOf('\r\n') + 2);
  }
  return csv;
}

/** Un relevé complet, déposé; rend son résumé. */
export async function relever(config, { client, depot, maintenant = () => new Date(), journal = () => {} }) {
  const parametres = fenetreDemandee(config, maintenant());
  const json = await toutesLesPages(client, parametres, config.taille);
  const pagesCsv = Math.max(1, Math.ceil(json.rendezVous.length / config.taille));
  const csv = await toutLeCsv(client, { du: json.fenetre.du, au: json.fenetre.au }, config.taille, pagesCsv);
  const resume = { etablissement: json.etablissement, fenetre: json.fenetre, rendezVous: json.rendezVous.length,
    produitLe: json.produitLe, format: `${json.format} ${json.version}` };
  const { dossier } = await depot.deposer({ json: `${JSON.stringify(json, null, 2)}\n`, csv, html: rendreLeHtml(json),
    resume });
  const retires = await depot.elaguer(config.conservationJours);
  await depot.succes(resume);
  journal('info', 'relevé déposé', { ...resume, dossier, retires: retires.length });
  return resume;
}

/** Un essai de relevé, qui consigne son échec plutôt que de le propager. */
export async function releverEtConsigner(config, dependances) {
  try {
    return { reussi: true, resume: await relever(config, dependances) };
  } catch (erreur) {
    await dependances.depot.echec(erreur.message);
    dependances.journal('erreur', 'relevé manqué', { cause: erreur.message });
    return { reussi: false };
  }
}

/** Une attente que l'arrêt du conteneur abrège, pour que « docker stop » ne tue pas le client. */
export function interruptible(signal) {
  return (ms) => new Promise((fin) => {
    const finir = () => {
      clearTimeout(minuterie);
      signal.removeEventListener('abort', finir);
      fin();
    };
    const minuterie = setTimeout(finir, ms);
    signal.addEventListener('abort', finir, { once: true });
  });
}

/** Tourne jusqu'à l'arrêt : un coup d'œil par minute, un relevé quand `doitRelever` le dit. */
export async function tourner(config, dependances, { signal, attendre = interruptible(signal), periodeMs = 60_000 }) {
  const maintenant = dependances.maintenant ?? (() => new Date());
  while (!signal.aborted) {
    if (doitRelever(await dependances.depot.lireLEtat(), config, maintenant())) {
      await releverEtConsigner(config, dependances);
    }
    await attendre(periodeMs);
  }
}

/** Une ligne JSON par événement, sur la sortie standard et au journal du dossier; jamais le jeton ni le secret. */
export function journalVers(depot, sortie = (ligne) => process.stdout.write(ligne), maintenant = () => new Date()) {
  return (niveau, message, details = {}) => {
    const entree = { instant: maintenant().toISOString(), niveau, message, ...details };
    sortie(`${JSON.stringify(entree)}\n`);
    depot.journaliser(entree);
  };
}

/** Point d'entrée; rend le code de sortie. */
export async function principal(argv, env, { fetch = globalThis.fetch, signal, sortie, attendre } = {}) {
  const config = lireLaConfiguration(env);
  const depot = depotDesReleves(config.dossier);
  await depot.preparer();
  const journal = journalVers(depot, sortie);
  const client = clientDuReleve(config, { fetch, journal, ...(attendre ? { attendre } : {}) });
  const dependances = { client, depot, journal };
  journal('info', 'client de relevé démarré', { api: config.api, client: config.client, dossier: config.dossier,
    heure: `${String(config.heure.heures).padStart(2, '0')}:${String(config.heure.minutes).padStart(2, '0')}`,
    fuseau: config.fuseau, conservationJours: config.conservationJours });
  if (argv.includes('--une-fois')) return (await releverEtConsigner(config, dependances)).reussi ? 0 : 1;
  await tourner(config, dependances, { signal, ...(attendre ? { attendre } : {}) });
  return 0;
}

/* Exécuté comme programme, et non importé par les essais. */
if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  const arret = new AbortController();
  for (const signal of ['SIGTERM', 'SIGINT']) process.on(signal, () => arret.abort());
  principal(process.argv.slice(2), process.env, { signal: arret.signal })
    .then((code) => process.exit(code))
    .catch((erreur) => {
      process.stderr.write(`${JSON.stringify({ instant: new Date().toISOString(), niveau: 'erreur',
        message: erreur.message })}\n`);
      process.exit(2);
    });
}

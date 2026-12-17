#!/usr/bin/env node
/**
 * US-610 : ce que la passe Maestro contre la démonstration OVH ne peut pas faire depuis l'écran du téléphone.
 *
 *   node outils/ovh/sur-ovh.mjs preparer               planifie les deux visites de l'essai, écrit l'état
 *   node outils/ovh/sur-ovh.mjs verifier <role>        vérifie au serveur ce que le parcours du rôle a écrit,
 *                                                      et les refus que le serveur doit opposer à ce rôle
 *   node outils/ovh/sur-ovh.mjs journal [rôle]         le journal d'utilisation porte les actes de la passe
 *   node outils/ovh/sur-ovh.mjs nettoyer               défait ce qui peut l'être (visite à venir, tâche)
 *   node outils/ovh/sur-ovh.mjs version                la version servie par la démonstration
 *
 * Rien n'est simulé : chaque appel part vers l'API publique de la démonstration (HTTPS), sous la session d'un compte
 * de démonstration. Aucune commande ne touche l'hôte. Chaque compte n'ouvre qu'une session par exécution (le serveur
 * borne les ouvertures : 10 par identifiant en 15 minutes) : elle est gardée dans le répertoire des résultats, hors
 * dépôt, et reprise d'une commande à l'autre.
 *
 * Données : .maestro/donnees/ovh.json. État de l'exécution : $OVH_SORTIES/etat.json (défaut .maestro/resultats/ovh).
 */
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const ICI = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const DONNEES = JSON.parse(readFileSync(join(ICI, '.maestro', 'donnees', 'ovh.json'), 'utf8'));
const RACINE = (process.env.OVH_BASE ?? DONNEES.racine).replace(/\/+$/, '');
const SORTIES = process.env.OVH_SORTIES ?? join(ICI, '.maestro', 'resultats', 'ovh');
const ETAT = join(SORTIES, 'etat.json');
const FUSEAU = 'America/Toronto';
const PAGES_DU_JOURNAL = 10;

mkdirSync(SORTIES, { recursive: true });

function lireLEtat() {
  return existsSync(ETAT) ? JSON.parse(readFileSync(ETAT, 'utf8')) : {};
}

function ecrireLEtat(etat) {
  writeFileSync(ETAT, `${JSON.stringify(etat, null, 2)}\n`);
}

/** Une session par compte et par exécution : témoin et jeton anti-rejeu, repris d'une commande à l'autre. */
async function session(role) {
  const fichier = join(SORTIES, `session-${role}.json`);
  if (existsSync(fichier)) return JSON.parse(readFileSync(fichier, 'utf8'));
  const { identifiant } = DONNEES.comptes[role];
  const reponse = await fetch(`${RACINE}/api/session`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ identifiant, motDePasse: DONNEES.motDePasse }),
  });
  if (!reponse.ok) throw new Error(`connexion de ${identifiant} refusée : ${reponse.status}`);
  const corps = await reponse.json();
  const ouverte = {
    temoin: reponse.headers.getSetCookie().map((temoin) => temoin.split(';')[0]).join('; '),
    jeton: corps.jetonAntiRejeu,
  };
  writeFileSync(fichier, JSON.stringify(ouverte), { mode: 0o600 });
  return ouverte;
}

/**
 * Une session gardée peut avoir expiré entre deux commandes (la passe dure plus d'une heure) : sur un 401, elle est
 * oubliée et rouverte une seule fois — une seule ouverture de plus, loin de la borne du serveur.
 */
async function appeler(role, methode, chemin, corps) {
  const reponse = await appelerSousSession(role, methode, chemin, corps);
  if (reponse.statut !== 401) return reponse;
  rmSync(join(SORTIES, `session-${role}.json`), { force: true });
  return appelerSousSession(role, methode, chemin, corps);
}

async function appelerSousSession(role, methode, chemin, corps) {
  const { temoin, jeton } = await session(role);
  const entetes = { Cookie: temoin, 'Content-Type': 'application/json' };
  if (methode !== 'GET') entetes['X-XSRF-TOKEN'] = jeton;
  const reponse = await fetch(`${RACINE}${chemin}`, {
    method: methode, headers: entetes, body: corps === undefined ? undefined : JSON.stringify(corps),
  });
  const texte = await reponse.text();
  let json = null;
  try {
    json = texte ? JSON.parse(texte) : null;
  } catch {
    json = null;
  }
  return { statut: reponse.status, json };
}

async function lire(role, chemin) {
  const { statut, json } = await appeler(role, 'GET', chemin);
  if (statut !== 200) throw new Error(`GET ${chemin} : ${statut}`);
  return json;
}

async function ecrire(role, chemin, corps) {
  const { statut, json } = await appeler(role, 'POST', chemin, corps);
  if (statut >= 300) throw new Error(`POST ${chemin} : ${statut} ${JSON.stringify(json)}`);
  return json;
}

const jourDeLEtablissement = (date) => new Intl.DateTimeFormat('en-CA', { timeZone: FUSEAU }).format(date);
const heureDeLEtablissement = (date) => new Intl.DateTimeFormat('en-CA', {
  timeZone: FUSEAU, hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
}).format(date);

/**
 * Une demi-heure commençant au quart d'heure, à l'heure de l'établissement, décalée de quelques heures de maintenant.
 * Au quart d'heure plutôt qu'à la demi-heure : une nuit de passes répétées prend sinon tous les débuts de la journée.
 */
function fenetre(maintenant, heures) {
  const debut = new Date(maintenant.getTime() + heures * 3_600_000);
  debut.setUTCMinutes(Math.floor(debut.getUTCMinutes() / 15) * 15, 0, 0);
  const fin = new Date(debut.getTime() + DONNEES.planification.dureeMinutes * 60_000);
  return { jour: jourDeLEtablissement(debut), debut: heureDeLEtablissement(debut), fin: heureDeLEtablissement(fin) };
}

/**
 * Les débuts (« 2026-12-10 14:30 ») de toutes les visites de la tournée de l'intervenante : une passe lancée moins
 * d'une demi-heure après la précédente tomberait sinon sur la visite que celle-ci a déjà rendue, et le parcours, qui
 * vise la visite par son heure, ouvrirait la mauvaise.
 */
async function creneauxOccupes() {
  const { visites } = await lire('intervenante', '/api/terrain/tournee');
  // Les visites annulées restent affichées dans la tournée, à leur heure : le parcours, qui vise une visite par son
  // heure, ouvrirait celle qu'une passe précédente a annulée en se nettoyant. Leur créneau est donc pris aussi.
  return new Set(visites.map((visite) => `${visite.jour} ${visite.debut}`));
}

/**
 * La première demi-heure libre parmi les décalages (en heures) essayés dans l'ordre. Une fenêtre doit tenir dans le
 * jour de la tournée (« jour ») : l'API refuse celle qui franchit minuit, et la tournée du jour ne montrerait pas une
 * visite de la veille.
 */
function fenetreLibre(maintenant, decalages, occupees, jour) {
  for (const heures of decalages) {
    const candidate = fenetre(maintenant, heures);
    const tientDansLeJour = candidate.jour === jour && candidate.fin > candidate.debut;
    if (tientDansLeJour && !occupees.has(`${candidate.jour} ${candidate.debut}`)) return candidate;
  }
  throw new Error('aucune demi-heure libre dans la tournée de l\'intervenante');
}

/** Les décalages à partir de « depuis », sur « nombre » pas de « pas » heures. */
const quartsDHeure = (depuis, pas, nombre) => Array.from({ length: nombre }, (_, rang) => depuis + rang * pas);

/**
 * La visite passée : d'abord en reculant depuis l'heure visée, puis, si les passes précédentes ont pris le début de
 * la journée, entre l'heure visée et une heure avant maintenant (la visite doit être finie pour se confirmer).
 */
function decalagesPasses(heuresAvant) {
  const enRemontant = quartsDHeure(-heuresAvant + 0.25, 0.25, Math.max(0, (heuresAvant - 1) * 4));
  return [...quartsDHeure(-heuresAvant, -0.25, 16), ...enRemontant];
}

async function valeur(type, code) {
  const valeurs = await lire('pilote', `/api/referentiels/${type}`);
  const trouvee = valeurs.find((choix) => choix.code === code);
  if (!trouvee) throw new Error(`référentiel ${type} : ${code} absent`);
  return trouvee.id;
}

async function planifier(execution, quand) {
  const p = DONNEES.planification;
  const planification = await ecrire('pilote', '/api/planification/interventions', {
    equipe: p.equipe, usager: DONNEES.comptes.usagere.dossier,
    service: await valeur('service-offert', p.service),
    mode: await valeur('mode-d-intervention', p.mode),
    priorite: await valeur('priorite-d-intervention', p.priorite),
    dureeMinutes: p.dureeMinutes, fenetreDebut: quand.debut, fenetreFin: quand.fin,
    premierJour: quand.jour, recurrence: null, competences: [], demande: null, plan: null,
    lieu: `${p.lieu} (${DONNEES.prefixe}${execution})`,
  });
  const occurrence = planification.occurrences[0].identifiant;
  await ecrire('pilote', `/api/planification/occurrences/${occurrence}/assignation`, {
    intervenants: [DONNEES.comptes.intervenante.identifiant], toutesLesOccurrencesAVenir: false,
    motifDAcceptation: p.motifDeNettoyage, derogation: false,
  });
  return { occurrence, ...quand };
}

async function preparer() {
  const execution = (process.env.OVH_EXECUTION ?? Date.now().toString(36)).toUpperCase();
  const maintenant = new Date();
  const p = DONNEES.planification;
  const occupees = await creneauxOccupes();
  const aujourdHui = jourDeLEtablissement(maintenant);
  const passee = await planifier(execution,
    fenetreLibre(maintenant, decalagesPasses(p.visitePasseeHeuresAvant), occupees, aujourdHui));
  const aVenir = await planifier(execution,
    fenetreLibre(maintenant, quartsDHeure(p.visiteAVenirHeuresApres, 0.25, 16), occupees, aujourdHui));
  const etat = { execution, debutDeLaPasse: maintenant.toISOString(), visites: { passee, aVenir } };
  ecrireLEtat(etat);
  // Les variables des parcours : le shell les lit telles quelles.
  console.log(`EXECUTION=${execution}`);
  console.log(`VISITE_PASSEE=${passee.debut}`);
  console.log(`VISITE_A_VENIR=${aVenir.debut}`);
}

/** Les contrôles d'un rôle : chacun est nommé, réussi ou échoué, et un échec n'arrête pas les suivants. */
async function controler(nom, verification) {
  try {
    await verification();
    console.log(`RÉUSSI  ${nom}`);
    return true;
  } catch (erreur) {
    console.log(`ÉCHOUÉ  ${nom} : ${erreur.message}`);
    return false;
  }
}

function exiger(condition, message) {
  if (!condition) throw new Error(message);
}

const texteDeLaPasse = (etat, suite) => `${DONNEES.prefixe}${etat.execution} ${suite}`;

/** Les refus que le serveur doit opposer à ce rôle : la portée, la permission, le consentement. */
function refus(role, liste) {
  const { dossier } = DONNEES.comptes.usagere;
  return liste.map(({ methode, chemin, statut }) => {
    const adresse = chemin.replace('{horsPortee}', DONNEES.dossierHorsPortee).replace('{dossier}', dossier);
    return [`${role} : ${methode} ${adresse} refusé (${statut})`, async () => {
      const reponse = await appeler(role, methode, adresse);
      exiger(reponse.statut === statut, `statut ${reponse.statut}`);
      exiger(typeof reponse.json?.detail === 'string' && reponse.json.detail.length > 0, 'refus sans motif');
    }];
  });
}

async function messagesDuDossier(role) {
  const { dossier } = DONNEES.comptes.usagere;
  return (await lire(role, `/api/communication/usagers/${dossier}/messages?page=0&taille=50`)).elements;
}

function controlesDeLIntervenante(etat) {
  const d = DONNEES.intervenante;
  return [
    ['OM-I-04 le service de la visite passée est réalisé au serveur', async () => {
      const occurrence = await lire('intervenante',
        `/api/services-rendus/occurrences/${etat.visites.passee.occurrence}`);
      const nature = occurrence.serviceRendu?.versions?.at(-1)?.nature;
      exiger(nature === 'REALISE', `nature ${nature ?? 'absente'}`);
    }],
    ['OM-I-05 la tâche ajoutée au téléphone existe, puis est annulée avec son motif', async () => {
      const page = await lire('intervenante', '/api/taches?etat=ANNULEE&taille=50');
      const tache = page.elements.find((t) => t.libelle === texteDeLaPasse(etat, d.tache));
      exiger(tache, 'tâche annulée introuvable');
      exiger(tache.assigneA === DONNEES.comptes.intervenante.identifiant, `assignée à ${tache.assigneA}`);
    }],
    ['OM-I-06 la réponse écrite au téléphone est dans la discussion, une seule fois', async () => {
      const discussions = await lire('intervenante', '/api/echanges');
      const discussion = discussions.discussions.find((x) => x.nom === d.discussion);
      exiger(discussion, 'discussion introuvable');
      const fil = await lire('intervenante', `/api/echanges/fils/${discussion.identifiant}`);
      const messages = (fil.messages ?? fil.elements ?? []).filter((m) =>
        (m.texte ?? '').startsWith(texteDeLaPasse(etat, d.reponse)));
      exiger(messages.length === 1, `${messages.length} réponse(s)`);
    }],
    ...refus('intervenante', d.refus),
  ];
}

function controlesDeLUsagere(etat) {
  const d = DONNEES.usagere;
  const { dossier } = DONNEES.comptes.usagere;
  return [
    ['OM-U-02 la visite à venir est dite à la personne (prochaines-visites, US-594)', async () => {
      const visites = await lire('usagere', `/api/espace-usager/${dossier}/prochaines-visites`);
      exiger(visites.some((v) => v.identifiant === etat.visites.aVenir.occurrence), 'visite absente');
    }],
    ['OM-U-03 la mesure saisie au téléphone est reçue', async () => {
      const espace = await lire('usagere', `/api/espace-usager/${dossier}`);
      const recue = espace.dernieresMesures.find((m) => m.libelle === d.mesure.libelle
        && Date.parse(m.priseA) >= Date.parse(etat.debutDeLaPasse));
      exiger(recue, 'aucune mesure reçue depuis le début de la passe');
    }],
    ['OM-U-04 le message de l\'usagère est au dossier, une seule fois, à son nom', async () => {
      const recus = (await messagesDuDossier('usagere')).filter((m) => m.contenu === texteDeLaPasse(etat, d.message));
      exiger(recus.length === 1, `${recus.length} message(s)`);
      exiger(recus[0].nomAuteur === DONNEES.comptes.usagere.nom, `auteur ${recus[0].nomAuteur}`);
    }],
    ...refus('usagere', d.refus),
  ];
}

function controlesDuProche(etat) {
  const d = DONNEES.proche;
  return [
    ['OM-P-03 le message du proche est au dossier de la personne accompagnée, à son nom', async () => {
      const recus = (await messagesDuDossier('proche')).filter((m) => m.contenu === texteDeLaPasse(etat, d.message));
      exiger(recus.length === 1, `${recus.length} message(s)`);
      exiger(recus[0].auteur === DONNEES.comptes.proche.identifiant, `auteur ${recus[0].auteur}`);
    }],
    ['OM-P-05 le proche ne compte qu\'une personne accessible : celle qui a consenti', async () => {
      const acces = await lire('proche', '/api/espace-usager/mes-acces');
      exiger(acces.length === 1 && acces[0].usager === DONNEES.comptes.usagere.dossier,
        `accès : ${acces.map((a) => a.usager).join(', ')}`);
    }],
    ...refus('proche', d.refus),
  ];
}

const CONTROLES = { intervenante: controlesDeLIntervenante, usagere: controlesDeLUsagere, proche: controlesDuProche };

async function verifier(role) {
  const etat = lireLEtat();
  exiger(etat.execution, 'aucune exécution préparée');
  const controles = CONTROLES[role]?.(etat);
  exiger(controles, `rôle inconnu : ${role}`);
  let reussis = 0;
  for (const [nom, verification] of controles) reussis += (await controler(nom, verification)) ? 1 : 0;
  return reussis === controles.length;
}

/** Le journal d'utilisation porte les actes de chacun des comptes joués (les trois par défaut) depuis le début de la passe. */
async function journal(roles = 'tous') {
  const etat = lireLEtat();
  const jour = jourDeLEtablissement(new Date());
  const depuis = [];
  // Le serveur plafonne une page à 200 entrées : la journée se lit page par page, dans une limite raisonnable.
  for (let numero = 0; numero < PAGES_DU_JOURNAL; numero += 1) {
    const page = await lire('journal', `/api/utilisation/journal?du=${jour}&au=${jour}&page=${numero}&taille=200`);
    depuis.push(...page.elements.filter((e) => Date.parse(e.survenuA) >= Date.parse(etat.debutDeLaPasse)));
    if ((numero + 1) * page.taillePage >= page.total) break;
  }
  let reussi = true;
  const joues = roles === 'tous' ? ['intervenante', 'usagere', 'proche'] : [roles];
  for (const role of joues) {
    const { identifiant, dossier } = DONNEES.comptes[role];
    reussi = await controler(`OM-J journal : actes de ${identifiant} consignés`, async () => {
      const actes = depuis.filter((e) => e.auteur === identifiant || (dossier && e.auteur === dossier));
      exiger(actes.length > 0, 'aucun acte');
      console.log(`        ${[...new Set(actes.map((e) => e.acte))].sort().join(', ')}`);
    }) && reussi;
  }
  return reussi;
}

async function nettoyer() {
  const etat = lireLEtat();
  if (!etat.execution) return true;
  const motif = DONNEES.planification.motifDeNettoyage;
  // Une visite rendue refuse l'annulation : elle reste à l'historique, comme toute visite rendue.
  for (const visite of Object.values(etat.visites ?? {})) {
    await appeler('pilote', 'POST', `/api/planification/occurrences/${visite.occurrence}/annulation`, { motif });
  }
  // La tâche d'essai que le parcours n'aurait pas annulée.
  const ouvertes = await lire('intervenante', '/api/taches?etat=A_FAIRE&taille=50');
  for (const tache of ouvertes.elements.filter((t) => t.libelle.startsWith(`${DONNEES.prefixe}${etat.execution}`))) {
    await appeler('intervenante', 'POST', `/api/taches/${tache.identifiant}/transitions/ANNULER`,
      { motif: DONNEES.intervenante.motifDAnnulation });
  }
  console.log(`nettoyé : ${etat.execution}`);
  return true;
}

const [commande, argument] = process.argv.slice(2);
const actions = {
  version: async () => {
    const { version } = await lire('intervenante', '/api/nouveautes');
    console.log(`${version.numero}, construite le ${version.construiteLe}`);
    return true;
  },
  preparer: async () => { await preparer(); return true; },
  verifier: () => verifier(argument),
  journal: () => journal(argument),
  nettoyer,
};
if (!actions[commande]) {
  console.error('usage : sur-ovh.mjs preparer | verifier <intervenante|usagere|proche> | journal [rôle] | nettoyer');
  process.exit(2);
}
process.exit((await actions[commande]()) ? 0 : 1);

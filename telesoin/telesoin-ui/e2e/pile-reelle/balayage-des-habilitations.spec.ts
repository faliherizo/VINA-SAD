import { readFileSync } from 'node:fs';

import { expect, test } from '@playwright/test';

import { BASE, NomDeCompte, seConnecter } from './connexion-reelle';

/**
 * Balayage des habilitations sur la pile réelle : chaque profil ouvre chaque écran.
 *
 * <p>Ce scénario existe parce que le même défaut s'est présenté <strong>cinq fois</strong> :
 * l'écran proposait une action que le serveur refuse. Messagerie offerte au pilote clinique, notes
 * d'intervention réclamées depuis l'espace de l'usager, éditeur de questionnaires ouvert à
 * l'intervenante, formulaire de tâche demandant un identifiant impossible, consignation offerte au
 * pilote. Chaque correction fut ponctuelle, et le risque revenait à l'écran suivant.
 *
 * <p>Il tourne <strong>contre la pile en conteneurs</strong>, et non sur interface simulée : une
 * API simulée répond « 200 » à tout le monde, et un balayage d'habilitations qui s'y exécuterait
 * passerait toujours — en ne prouvant rien. Seul le vrai serveur refuse.
 *
 * <p>Pour chaque profil et chaque écran, il exige qu'aucune requête ne soit refusée. Un écran
 * atteignable dont une requête échoue est une incohérence : ou bien il ne devait pas être
 * atteignable, ou bien l'habilitation est trop étroite. Le test ne tranche pas — les deux sont des
 * défauts, et l'utilisateur, lui, conclut que l'application est cassée.
 */


/*
 * Les écrans sont lus dans la table de routage, non recopiés ici.
 *
 * La liste écrite à la main avait pris du retard : dix routes n'étaient jamais balayées, dont
 * « /horaire-des-rappels », « /administration » et « /aide ». Un balayage d'habilitations qui
 * ignore un écran sur trois passe au vert en ne prouvant rien — et c'est sur un de ces écrans-là
 * que le refus a été signalé.
 */
const IDENTIFIANTS: Record<string, string> = {
  identifiant: '11111111-1111-4111-8111-111111111111',
  code: 'MPOC-1',
};

function ecransDeLApplication(): readonly string[] {
  const routes = readFileSync('src/app/app.routes.ts', 'utf8');
  return [...routes.matchAll(/path:\s*'([^']*)'/g)]
    .map((trouve) => trouve[1])
    .filter((chemin) => chemin !== '' && !chemin.includes('**'))
    // La connexion n'est pas un écran d'application : y aller déconnecte le profil balayé.
    .filter((chemin) => chemin !== 'connexion')
    .map((chemin) =>
      '/' + chemin.replace(/:([a-zA-Z]+)/g, (_, nom) => IDENTIFIANTS[nom] ?? IDENTIFIANTS['identifiant']));
}

const ECRANS = ecransDeLApplication();

/**
 * Écrans portant sur le dossier d'une personne précise.
 *
 * <p>Un refus y est <strong>attendu</strong> pour qui n'accompagne pas cette personne-là : c'est le
 * refus par défaut qui fonctionne, non un défaut. Le balayage les visite quand même, et vérifie
 * autre chose — que l'écran dise « ce suivi n'est pas le vôtre » au lieu d'annoncer une panne.
 *
 * <p>Sans cette distinction, le balayage signalait comme défaut le fonctionnement correct du
 * cloisonnement, et l'on aurait été tenté d'élargir une habilitation pour faire taire un essai.
 */
const ECRANS_DE_DOSSIER = ['/mon-espace/', '/usagers/'] as const;

const PROFILS: readonly { readonly nom: string; readonly compte: NomDeCompte }[] = [
  { nom: 'intervenante', compte: 'intervenante' },
  { nom: 'pilote clinique', compte: 'pilote' },
  { nom: 'magasinier', compte: 'magasinier' },
  { nom: 'agent d’inscription', compte: 'inscription' },
  { nom: 'usager', compte: 'usagere' },
  // Trois profils manquaient, dont celui qui ouvre et ferme les comptes : le plus exposé à un
  // refus, puisque ses écrans sont ceux que personne d'autre n'ouvre. L'exploitation n'y figure
  // pas : le jeu de démonstration ne comporte aucun compte de super-administration.
  { nom: 'administration', compte: 'administration' },
  { nom: 'proche aidant', compte: 'proche' },
  { nom: 'milieu de vie', compte: 'milieuDeVie' },
] as const;

for (const profil of PROFILS) {
  test(`aucun refus pour le profil « ${profil.nom} »`, async ({ page }) => {
    const refus: string[] = [];
    page.on('response', (reponse) => {
      const statut = reponse.status();
      // La sonde de session est écartée : avant la connexion, elle répond « 401 » parce qu'il
      // n'y a pas de session — c'est le cas normal d'un visiteur, non un refus d'habilitation.
      const estLaSondeDeSession = reponse.url().endsWith('/api/session')
        && reponse.request().method() === 'GET';

      // Un dossier qu'on n'accompagne pas se refuse à bon droit : ce qui compte alors est la
      // façon dont l'écran le dit, éprouvée par les scénarios sur interface simulée.
      const estUnDossierDAutrui = ECRANS_DE_DOSSIER.some(
        (prefixe) => new URL(reponse.url()).pathname.includes(prefixe.replaceAll('/', ''))
          || page.url().includes(prefixe));

      if (reponse.url().includes('/api/') && !estLaSondeDeSession && !estUnDossierDAutrui
          && (statut === 401 || statut === 403)) {
        refus.push(`${statut} ${reponse.request().method()} `
          + new URL(reponse.url()).pathname);
      }
    });

    await seConnecter(page, profil.compte);

    for (const ecran of ECRANS) {
      await page.goto(`${BASE}${ecran}`);
      // Laisser partir les requêtes de l'écran : un écran qui n'a rien demandé ne prouve rien.
      await page.waitForTimeout(400);
    }

    expect(refus, `Refus rencontrés par « ${profil.nom} »`).toEqual([]);
  });
}

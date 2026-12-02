import { Page, Route } from '@playwright/test';

import DONNEES from '../donnees/echanges.json' with { type: 'json' };
import { simulerLesEchanges } from './echanges-simules';

/**
 * Doublures propres aux cas du parcours de A à Z, sections 7 à 12
 * (`e2e/exigences/fonctionnelles/parcours-a-z-sections-07-a-12.md`), déclarées après la doublure générale et les
 * simulations nommées de la campagne 7-12 : Playwright retient l'interception la plus récente, et chacune rend la main
 * (`route.fallback()`) pour ce qu'elle ne simule pas.
 */

type Json = Record<string, unknown>;

/** Le compte de l'intervenante dans les données des échanges : c'est sous lui que l'écran lit. */
const MOI = DONNEES.comptes.intervenant;
const FIL_A_DEUX = DONNEES.discussions.discussions.find((discussion) => discussion.nature === 'A_DEUX')!;

/**
 * Échanges sécurisés (critère 10.1, US-581) : les gestes que la doublure de `echanges-simules.ts` ne sert pas — créer
 * un groupe, le quitter, archiver un fil à deux —, avec les règles du serveur qui se voient à l'écran : le nom du
 * groupe est exigé, son auteur en est le modérateur, une personne qui quitte un groupe ne le voit plus, un fil archivé
 * se relit sans s'écrire.
 */
async function simulerLesGroupesDEchange(page: Page): Promise<void> {
  await simulerLesEchanges(page);
  const crees = new Map<string, Json>();
  const quittes = new Set<string>();
  const archives = new Set<string>();
  const participant = (compte: string, nom: string, role: string) => ({ compte, nom, role, partenaire: null, actif: true });
  const filADeux = (): Json => ({
    identifiant: FIL_A_DEUX.identifiant, nature: 'A_DEUX', nom: FIL_A_DEUX.nom, archive: archives.has(FIL_A_DEUX.identifiant),
    moi: MOI.compte, participants: [participant(MOI.compte, MOI.nom, 'MEMBRE'), participant('inf.roy', 'Luc Roy', 'MEMBRE')],
    messages: [], appel: null, droits: { ecrire: !archives.has(FIL_A_DEUX.identifiant), gerer: false, appeler: true },
  });
  const discussions = () => {
    const semees = DONNEES.discussions.discussions
      .filter((discussion) => !quittes.has(discussion.identifiant))
      .map((discussion) => ({ ...discussion, archive: archives.has(discussion.identifiant) }));
    const nouvelles = [...crees.values()].map((fil) => ({ identifiant: fil['identifiant'], nature: 'TRANSVERSE',
      nom: fil['nom'], nonLus: 0, dernierMessageLe: null, dernierAuteur: null, apercu: null, archive: false,
      appelEnCours: false }));
    const toutes = [...semees, ...nouvelles];
    return { discussions: toutes, nonLus: toutes.reduce((somme, une) => somme + une.nonLus, 0),
      peutCreerUnGroupe: true, peutEcrireADeux: true };
  };
  const refus = (route: Route, statut: number, detail: string) =>
    route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });

  await page.route('**/api/echanges**', async (route) => {
    const requete = route.request();
    const chemin = decodeURIComponent(new URL(requete.url()).pathname.replace(/^.*\/api\/echanges/, ''));
    const methode = requete.method();
    if (chemin === '' && methode === 'GET') return route.fulfill({ json: discussions() });
    if (chemin === '/groupes' && methode === 'POST') {
      const { nom, membres } = requete.postDataJSON() as { nom: string; membres: string[] };
      if (!nom?.trim()) return refus(route, 422, 'Un groupe porte un nom.');
      const identifiant = `00000581-0000-4000-8000-0000000009${String(crees.size + 1).padStart(2, '0')}`;
      const invites = DONNEES.annuaire.collegues.filter((collegue) => membres.includes(collegue.compte));
      crees.set(identifiant, { identifiant, nature: 'TRANSVERSE', nom: nom.trim(), archive: false, moi: MOI.compte,
        participants: [participant(MOI.compte, MOI.nom, 'MODERATEUR'),
          ...invites.map((collegue) => participant(collegue.compte, collegue.nom, 'MEMBRE'))],
        messages: [], appel: null, droits: { ecrire: true, gerer: true, appeler: true } });
      return route.fulfill({ status: 201, json: { fil: identifiant, cree: true } });
    }
    const trouve = /^\/fils\/([^/]+)(\/.*)?$/.exec(chemin);
    if (!trouve) return route.fallback();
    const [, fil, suite = ''] = trouve;
    if (suite === `/participants/${MOI.compte}/retrait` && methode === 'POST') {
      quittes.add(fil);
      crees.delete(fil);
      return route.fulfill({ json: { fil, cree: false } });
    }
    if (suite === '/archivage' && methode === 'POST') {
      archives.add(fil);
      return route.fulfill({ json: { fil, cree: false } });
    }
    const propre = crees.get(fil) ?? (fil === FIL_A_DEUX.identifiant ? filADeux() : undefined);
    if (!propre) return route.fallback();
    if (suite === '' && methode === 'GET') return route.fulfill({ json: propre });
    if (suite === '/lecture') return route.fulfill({ json: { fil, cree: false } });
    return route.fallback();
  });
}

interface Equipe {
  readonly identifiant: string;
  readonly codePointDeService: string;
  readonly libelle: string;
  membres: string[];
  active: boolean;
}

/**
 * Équipes d'une unité (critère 12.1) : la doublure générale ne rend qu'une liste figée; celle-ci garde les équipes
 * constituées, les membres ajoutés ou retirés et la désactivation, avec les règles du serveur visibles à l'écran — une
 * équipe porte un nom et au moins un membre, un membre n'y entre pas deux fois, une équipe désactivée ne change plus.
 */
async function simulerLesEquipes(page: Page): Promise<void> {
  const equipes: Equipe[] = [
    { identifiant: 'e1', codePointDeService: 'PS-CHARLESBOURG', libelle: 'Équipe de télésuivi A',
      membres: ['inf.tremblay', 'dr.gagnon'], active: true },
    { identifiant: 'e2', codePointDeService: 'PS-CHARLESBOURG', libelle: 'Équipe de nuit (dissoute)', membres: [],
      active: false },
  ];
  const refus = (route: Route, detail: string) =>
    route.fulfill({ status: 422, contentType: 'application/problem+json', json: { status: 422, detail } });

  await page.route('**/api/organisation/equipes**', async (route) => {
    const requete = route.request();
    const [identifiant, geste, membre] = new URL(requete.url()).pathname.split('/equipes')[1].split('/').filter(Boolean)
      .map(decodeURIComponent);
    const methode = requete.method();
    if (!identifiant) {
      if (methode === 'GET') return route.fulfill({ json: equipes });
      const saisie = requete.postDataJSON() as { codePointDeService: string; libelle: string; membres: string[] };
      if (!saisie.libelle?.trim() || saisie.membres.length === 0) {
        return refus(route, 'Une équipe porte un nom et au moins un membre.');
      }
      equipes.push({ identifiant: `e${equipes.length + 1}`, codePointDeService: saisie.codePointDeService,
        libelle: saisie.libelle.trim(), membres: [...saisie.membres], active: true });
      return route.fulfill({ status: 201, json: equipes.at(-1) });
    }
    const equipe = equipes.find((connue) => connue.identifiant === identifiant);
    if (!equipe) return refus(route, `Équipe introuvable : ${identifiant}`);
    if (!equipe.active) return refus(route, 'Une équipe désactivée ne change plus.');
    if (geste === 'membres' && methode === 'POST') {
      const { membre: nouveau } = requete.postDataJSON() as { membre: string };
      if (equipe.membres.includes(nouveau)) return refus(route, `${nouveau} est déjà membre de l'équipe.`);
      equipe.membres.push(nouveau);
    } else if (geste === 'membres' && methode === 'DELETE') {
      equipe.membres = equipe.membres.filter((connu) => connu !== membre);
    } else if (geste === 'desactivation') {
      equipe.active = false;
    } else {
      return route.fallback();
    }
    return route.fulfill({ status: 204 });
  });
}

export const SIMULATIONS_DU_PARCOURS: Readonly<Record<string, (page: Page) => Promise<void>>> = {
  groupesDEchange: simulerLesGroupesDEchange,
  equipes: simulerLesEquipes,
};

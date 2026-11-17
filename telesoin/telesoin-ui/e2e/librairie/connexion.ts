import { Page } from '@playwright/test';

import comptes from '../donnees/comptes.json' with { type: 'json' };

/**
 * Bibliothèque de connexion des scénarios, indépendante de l'application.
 *
 * <p>Elle ne connaît de l'interface qu'une seule chose : la clé de session que le service
 * {@code Session} relit au démarrage. Tout le reste — écrans, routes, composants — lui est étranger.
 *
 * <p>C'est délibéré. L'authentification est le seul point de l'application appelé à changer
 * complètement (les en-têtes de développement cèderont la place à OpenID Connect au lot 7.2) ; en
 * l'isolant ici, ce basculement se traduira par la réécriture de ce seul fichier, sans toucher à un
 * seul scénario.
 */

const CLE_SESSION = 'telesoin.session';

/**
 * Identité que le scénario en cours a injectée.
 *
 * <p>Retenue ici pour que le double d'API puisse rendre la même session que le navigateur porte,
 * comme le ferait le vrai serveur. La lire dans la page au moment de la requête paraissait plus
 * direct ; c'était en fait fragile — la sonde de session part au rechargement, précisément quand
 * le contexte d'exécution de la page est détruit.
 *
 * <p>Propre au processus de travail : chaque ouvrier Playwright a le sien, et les scénarios s'y
 * succèdent l'un après l'autre.
 */
let identiteInjectee: Compte | null = null;

export function identiteDuScenario(): Compte | null {
  return identiteInjectee;
}

export type NomDeCompte = keyof typeof comptes;

export interface Compte {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly etablissement: string;
  readonly nomEtablissement: string;
  readonly roles: readonly string[];
}

export function compte(nom: NomDeCompte): Compte {
  return comptes[nom] as Compte;
}

/**
 * Ouvre une session avant le chargement de la page. L'injection a lieu au moment de l'initialisation
 * du document : l'application démarre donc déjà authentifiée, sans écran de connexion à traverser ni
 * attente à gérer dans les scénarios.
 */
export async function seConnecter(page: Page, nom: NomDeCompte): Promise<Compte> {
  const identite = compte(nom);
  identiteInjectee = identite;

  await page.addInitScript(
    ([cle, charge]) => {
      window.sessionStorage.setItem(cle as string, charge as string);
    },
    [CLE_SESSION, JSON.stringify(identite)] as const,
  );

  /*
   * La sonde de session est servie ici même, et non par le seul double d'API.
   *
   * L'application vérifie au démarrage que le serveur reconnaît la session, et déconnecte sinon —
   * c'est ce qui évite qu'un rechargement, après expiration, rouvre une application dont tous les
   * écrans répondront « Accès refusé ». Un scénario qui injecte une identité doit donc pouvoir la
   * faire confirmer.
   *
   * Beaucoup de scénarios déclarent leurs propres interceptions sans appeler « simulerLApi » :
   * sans cette route-ci, ils partaient à la connexion et vingt-trois d'entre eux échouaient sur des
   * écrans qui n'étaient pas en cause. Le double d'API, déclaré plus tard lorsqu'il l'est, reprend
   * la main — Playwright retient l'interception la plus récente.
   */
  await page.route('**/api/session', async (route) => {
    if (route.request().method() === 'DELETE') {
      await route.fulfill({ status: 401, json: { detail: 'Aucune session.' } });
      return;
    }
    await route.fulfill({ json: { ...identite, motDePasseAChanger: false } });
  });

  return identite;
}

/**
 * Se place dans la peau d'un visiteur non connecté.
 *
 * <p>Le contexte d'un scénario est neuf : aucune session n'y existe déjà, et cet appel ne fait donc
 * qu'écrire l'intention. Il est délibérément <strong>sans effet durable</strong> : injecter un
 * script d'initialisation qui efface la session à chaque chargement effacerait aussi celle que
 * l'écran de connexion vient d'ouvrir, et un scénario de rechargement échouerait alors sur son
 * propre outillage plutôt que sur l'application.
 */
export async function seDeconnecter(page: Page): Promise<void> {
  identiteInjectee = null;
  await page.evaluate((cle) => {
    window.sessionStorage.removeItem(cle as string);
  }, CLE_SESSION).catch(() => {
    // Avant toute navigation il n'y a pas de document : rien à effacer, et c'est le cas normal.
  });
}

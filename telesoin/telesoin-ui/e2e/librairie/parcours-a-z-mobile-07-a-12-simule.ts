import { Page } from '@playwright/test';

import { ACTIONS_MOBILES } from './tournee-mobile-simulee';

/**
 * Serveur simulé de l'application mobile pour les cas 📱 du parcours de A à Z, sections 7 à 12
 * (`e2e/exigences/fonctionnelles/parcours-a-z-sections-07-a-12.md`), côté usager : « Messages » (critère 10.1).
 *
 * <p>Il rend la session, les onglets, le fil du dossier et la liste de « Qui vous lit », et garde chaque message
 * envoyé : le fil relu le montre, et le cas constate ce qui est parti. Le côté intervenant (« Ma tournée ») reprend
 * `simulerLaTourneeMobile`.
 */

/** Les actions de l'interprète 📱 de ce parcours : celles de la tournée, le constat d'un message envoyé, un bouton inactif. */
export const ACTIONS_MOBILES_07_A_12: readonly string[] = [...ACTIONS_MOBILES, 'messageEnvoye', 'aucunMessage', 'inactif'];

export interface DonneesDeLaMessagerieMobile {
  readonly session: { readonly identifiant: string };
  readonly onglets: readonly string[];
  readonly messages: readonly Record<string, unknown>[];
  readonly correspondants: readonly Record<string, unknown>[];
  /** L'espace de l'usagère, que l'application lit à la connexion (tâches, questionnaires). */
  readonly espace: Record<string, unknown>;
}

export interface ServeurDeMessagerie {
  /** Le texte de chaque message reçu, dans l'ordre d'arrivée. */
  readonly envois: readonly string[];
}

const json = (corps: unknown, statut = 200) =>
  ({ status: statut, contentType: 'application/json', body: JSON.stringify(corps) });

export async function simulerLaMessagerieMobile(page: Page, donnees: DonneesDeLaMessagerieMobile): Promise<ServeurDeMessagerie> {
  const envois: string[] = [];
  const fil = [...donnees.messages];
  const usager = donnees.session.identifiant;
  await page.route('**/api/**', (route) => {
    const requete = route.request();
    const url = requete.url();
    if (url.includes('/api/navigation')) {
      return route.fulfill(json(donnees.onglets.map((chemin) => ({ chemin, module: 'simule' }))));
    }
    if (url.includes('/api/session')) return route.fulfill(json(donnees.session));
    if (url.includes(`/api/appels/usagers/${usager}/correspondants`)) return route.fulfill(json(donnees.correspondants));
    if (url.includes(`/api/communication/usagers/${usager}/messages`)) {
      if (requete.method() === 'POST') {
        const { contenu } = requete.postDataJSON() as { contenu: string };
        envois.push(contenu);
        fil.push({ identifiant: `m-envoi-${envois.length}`, auteur: usager, roleAuteur: 'ROLE_TS_USAGER',
          libelleRoleAuteur: 'Vous', contenu, envoyeA: '2026-11-28T10:00:00Z', lu: true });
        return route.fulfill(json({}, 201));
      }
      return route.fulfill(json({ elements: fil, page: 0, taille: 50, total: fil.length }));
    }
    if (new RegExp(`/api/espace-usager/${usager}$`).test(url)) return route.fulfill(json(donnees.espace));
    if (url.includes('/profils/moi')) return route.fulfill(json({}));
    if (url.includes('/mon-compte')) {
      return route.fulfill(json({ identifiant: usager, nomAffichage: 'Compte', etablissement: 'SQ-CN', estUnUsager: true,
        estUnProfessionnel: false, roles: [], equipes: [], accesAccordes: [] }));
    }
    if (url.includes('/questions-de-recuperation')) return route.fulfill(json({ definies: false, nombre: 0 }));
    return route.fulfill(json([]));
  });
  return { envois };
}

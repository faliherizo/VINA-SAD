import { expect, test } from '@playwright/test';

import { COMPTES, NomDeCompte, seConnecter } from './connexion-reelle';

/**
 * Aucun écran n'appelle ce que le serveur lui refusera.
 *
 * <p>Ce balayage vient d'une observation faite sur le film : en naviguant, des avis « Accès
 * refusé » surgissaient. Chacun est le même défaut, décliné — <strong>l'écran demande ce que la
 * porte de transport interdit</strong>. Trois formes possibles, et il faut les distinguer avant de
 * corriger :
 *
 * <ul>
 *   <li>la règle du domaine autorise, la porte HTTP est plus étroite qu'elle : c'est la porte qu'on
 *       élargit ;</li>
 *   <li>la règle du domaine interdit, et l'écran demande quand même : c'est l'écran qu'on corrige,
 *       jamais la règle ;</li>
 *   <li>l'écran demande une ressource accessoire dont il pourrait se passer pour ce profil.</li>
 * </ul>
 *
 * <p>Le balayage ne corrige rien : il <strong>nomme</strong>. Un refus qui apparaît ici est un
 * défaut à instruire, et le scénario échoue en énumérant l'appel fautif et le profil concerné.
 */

const BASE = 'http://localhost:4200';
const USAGERE = '11111111-1111-4111-8111-111111111111';

const PROFILS: readonly NomDeCompte[] = [
  'intervenante',
  'pilote',
  'magasinier',
  'inscription',
  'usagere',
  'proche',
  'administration',
];

/**
 * Écrans qu'un profil atteint autrement que par la barre de navigation.
 *
 * <p>Un dossier s'ouvre depuis une liste, un espace depuis un lien reçu : ces chemins-là existent
 * pour de vrai et méritent d'être parcourus, mais aucun menu ne les annonce.
 */
const CHEMINS_SUPPLEMENTAIRES: Partial<Record<NomDeCompte, readonly string[]>> = {
  intervenante: [`/usagers/${USAGERE}`, `/usagers/${USAGERE}/sante`],
  pilote: [`/usagers/${USAGERE}`, `/usagers/${USAGERE}/sante`],
  usagere: [`/mon-espace/${USAGERE}`],
  proche: [`/mon-espace/${USAGERE}`],
};

for (const profil of PROFILS) {
  test(`« ${COMPTES[profil]} » ne rencontre aucun refus en parcourant ses écrans`, async ({ page }) => {
    test.setTimeout(240_000);

    const refus: string[] = [];

    page.on('response', (reponse) => {
      const statut = reponse.status();
      /*
       * « GET /api/session » avant connexion répond 401, et c'est sa fonction : l'application
       * demande au démarrage s'il existe une session. Le compter parmi les refus ferait échouer
       * tous les profils pour la seule raison qu'ils se sont connectés.
       */
      const sondeDeSession = statut === 401 && reponse.url().endsWith('/api/session');
      if (!sondeDeSession && (statut === 401 || statut === 403) && reponse.url().includes('/api/')) {
        const adresse = reponse.url().replace(BASE, '').split('?')[0];
        refus.push(`${statut} ${reponse.request().method()} ${adresse}`);
      }
    });

    await seConnecter(page, profil);

    /*
     * Le parcours suit ce que la barre de navigation offre à ce profil, non la liste de tous les
     * écrans.
     *
     * C'est la différence entre les deux questions. « Un écran qu'on n'a pas le droit d'ouvrir
     * refuse-t-il ? » — oui, et c'est bien : la garde de route l'explique, et les scénarios
     * d'habilitation le vérifient déjà. « Un écran que l'application me propose me refuse-t-il
     * ensuite ? » — jamais, et c'est ce qui se vérifie ici. Le second seul correspond à ce qu'une
     * personne vit : elle clique ce qu'elle voit.
     */
    await page.goto(`${BASE}/accueil`);
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });

    const groupes = navigation.getByRole('button');
    for (let rang = 0; rang < (await groupes.count()); rang++) {
      await groupes.nth(rang).click({ timeout: 2000 }).catch(() => undefined);
    }

    const chemins = new Set<string>(CHEMINS_SUPPLEMENTAIRES[profil] ?? []);
    for (const href of await navigation.getByRole('link').evaluateAll((liens) =>
      liens.map((lien) => (lien as HTMLAnchorElement).getAttribute('href') ?? ''),
    )) {
      if (href.startsWith('/')) {
        chemins.add(href);
      }
    }
    // L'accueil et le compte sont offerts à tous, hors de la barre.
    chemins.add('/accueil');
    chemins.add('/mon-compte');
    chemins.add('/aide');

    expect(chemins.size, `« ${COMPTES[profil]} » n'a aucun écran à parcourir`).toBeGreaterThan(2);

    for (const chemin of chemins) {
      const avant = refus.length;
      await page.goto(`${BASE}${chemin}`);
      await page.waitForLoadState('networkidle', { timeout: 20_000 }).catch(() => undefined);

      for (let rang = avant; rang < refus.length; rang++) {
        refus[rang] = `${chemin.padEnd(34)} ${refus[rang]}`;
      }

      /*
       * Et l'avis affiché, qui est ce que la personne voit vraiment : un refus ne passe pas
       * toujours par un code 403. C'est la pile d'avis qui a rendu le défaut visible dans le film.
       */
      for (const texte of await page
        .locator('.message[data-ton="erreur"]')
        .allInnerTexts()
        .catch(() => [] as string[])) {
        refus.push(`${chemin.padEnd(34)} avis : ${texte.replace(/\s+/g, ' ').trim().slice(0, 80)}`);
      }
    }

    expect(
      refus,
      `« ${COMPTES[profil]} » se voit refuser des appels que ses écrans émettent pourtant`,
    ).toEqual([]);
  });
}

import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral, verifierLesCibles } from '../librairie/mise-en-page';

/**
 * Appel contextuel depuis le DCI (lot J4, critère 19.10, ADR-0066) : le DCI ouvre la plateforme sur l'usager par son
 * NAM; la personne, déjà en session (fédération), arrive à son dossier; un NAM inconnu est dit, sans débordement ni
 * violation d'accessibilité, aux quatre largeurs.
 */
const LARGEURS = [390, 768, 1280, 1680];

test.describe('Appel contextuel depuis le DCI (lot J4)', () => {
  test('le NAM conduit au dossier; un NAM inconnu est dit, avec le registre en recours', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/lancement-contextuel?nam=TREL48531216');
    await expect(page).toHaveURL(/\/usagers\/44444444-4444-4444-8444-444444444444\/apercu$/);

    await page.goto('/lancement-contextuel?nam=GAGP48531216');
    await expect(page.getByRole('alert')).toContainText('Aucun dossier de l’établissement ne porte ce NAM.');
    await expect(page.getByRole('link', { name: 'Chercher l’usager au registre' })).toBeVisible();
    await verifierLAccessibilite(page, 'Appel contextuel — NAM inconnu');
    for (const largeur of LARGEURS) {
      await page.setViewportSize({ width: largeur, height: 900 });
      await verifierAucunDebordement(page, `Appel contextuel — ${largeur}`);
      await verifierAucunRecouvrementGeneral(page, `Appel contextuel — ${largeur}`);
      await verifierLesCibles(page, `Appel contextuel — ${largeur}`, 24);
    }
  });
});

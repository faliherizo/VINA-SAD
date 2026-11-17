import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Quatre gestes que le serveur savait faire et qu'aucun écran n'offrait.
 *
 * <p>Chacun était joignable par le service de l'interface — la requête était écrite, testée, prête —
 * et n'avait pas de bouton. C'est l'angle mort le plus difficile à voir : rien n'échoue, rien
 * n'apparaît en erreur, et la vérification des adresses orphelines passait puisque le service
 * appelait bien l'adresse. Seul le manque à l'écran distinguait la fonction livrée de la fonction
 * utilisable.
 */
test.describe('Gestes rendus atteignables', () => {
  test('une alerte s’escalade, avec le motif qui dit pourquoi', async ({ page }) => {
    /*
     * Sans escalade, une intervenante devant une alerte qui dépasse son champ n'avait le choix
     * qu'entre la laisser ouverte — elle reste sur son tableau, invisible aux autres — et la
     * fermer, ce qui la déclare traitée. Ni l'un ni l'autre n'est vrai.
     */
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    await page.getByRole('button', { name: 'Escalader…' }).first().click();

    const motif = page.getByLabel("Pourquoi cette alerte demande quelqu'un d'autre").first();
    await expect(motif).toBeVisible();

    const bouton = page.getByRole('button', { name: "Escalader l'alerte" });
    await expect(bouton).toBeDisabled();

    await motif.fill('désaturation persistante malgré l’oxygène');
    await expect(bouton).toBeEnabled();
    await bouton.click();

    await expect(motif).toBeHidden();
  });

  test('un appareil en réserve s’attribue à un usager', async ({ page }) => {
    // Le parc savait activer, récupérer, désinfecter et remettre en réserve un appareil, mais pas
    // le confier à quelqu'un : les appareils entraient au parc pour n'en jamais sortir.
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/parc');

    const attribuer = page.getByRole('button', { name: 'Attribuer…' }).first();
    await expect(attribuer).toBeVisible();
    await attribuer.click();

    await expect(page.getByText("Confier l'appareil à")).toBeVisible();
    // Le bouton attend qu'un usager soit choisi : attribuer « à personne » créerait un appareil
    // sorti du stock et rattaché à rien, introuvable par les deux bouts.
    await expect(page.getByRole('button', { name: 'Attribuer', exact: true })).toBeDisabled();
  });

  test('un mot de passe se réinitialise sans fermer le compte', async ({ page }) => {
    /*
     * Sans ce geste, la seule issue à un mot de passe oublié était de fermer le compte et d'en
     * ouvrir un autre — ce qui change l'identifiant de la personne et rompt le fil de ses actions
     * au journal.
     */
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/administration');

    await page.getByRole('button', { name: 'Réinitialiser…' }).first().click();

    const champ = page.getByLabel('Mot de passe provisoire (12 caractères au moins)').first();
    await expect(champ).toBeVisible();
    await expect(page.getByText('devra le changer dès sa prochaine connexion')).toBeVisible();

    const bouton = page.getByRole('button', { name: 'Réinitialiser', exact: true });
    await expect(bouton).toBeDisabled();
    await champ.fill('Provisoire2026!');
    await expect(bouton).toBeEnabled();
  });

  test('une lecture assistée s’ouvre seule, par son adresse', async ({ page }) => {
    // Une notification annonce qu'une lecture attend une revue ; cliquer dessus doit mener à
    // celle-là, pas à la file où il faut ensuite la retrouver parmi les autres.
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/interpretations/33333333-3333-4333-8333-333333333333');

    await expect(page.getByRole('heading', { name: 'Lecture assistée' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Ce qui a été observé' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Revenir à la file' })).toBeVisible();

    await verifierLAccessibilite(page, 'Lecture assistée');
  });
});

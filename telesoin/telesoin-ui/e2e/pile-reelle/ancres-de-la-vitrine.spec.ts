import { expect, test } from '@playwright/test';

/**
 * Les ancres de la vitrine, sur la pile déployée.
 *
 * <p>Le défaut se voyait sur le site en marche, non dans la suite simulée : ouvrir
 * {@code /#demonstration} ne conduisait nulle part. La cause était une option de routeur absente
 * ({@code anchorScrolling}), donc invisible à toute relecture du gabarit — et le contrôle appartient
 * ici, sur la construction réellement servie, parce que c'est là qu'on partage l'adresse.
 */

const BASE = 'http://localhost:4200';

const ANCRES = ['produit', 'demonstration', 'pour-qui', 'confiance'] as const;

for (const ancre of ANCRES) {
  test(`« #${ancre} » conduit à sa section sur le site déployé`, async ({ page }) => {
    await page.goto(`${BASE}/#${ancre}`);

    const section = page.locator(`#${ancre}`);
    await expect(section).toBeInViewport({ timeout: 15_000 });

    // Et son titre reste lisible : arriver avec le premier mot caché sous la barre collante se
    // lit comme une arrivée au mauvais endroit, ce qui était précisément la plainte.
    const place = await section.evaluate((element) => {
      const entete = document.querySelector('.entete');
      return {
        haut: element.getBoundingClientRect().top,
        basDeLEntete: entete ? entete.getBoundingClientRect().bottom : 0,
      };
    });
    expect(place.haut, `#${ancre} passe sous l'en-tête`).toBeGreaterThanOrEqual(
      place.basDeLEntete - 1,
    );
  });
}

/*
 * La démonstration filmée des exigences (ADR-0147) : ou bien ses vidéos sont publiées avec l'interface, et le film
 * complet répond; ou bien elles ne le sont pas, et la page le dit. Jamais un lecteur qui pointe vers un fichier absent.
 */
test('la démonstration est servie, ou annoncée absente', async ({ page }) => {
  await page.goto(`${BASE}/`);
  const statut = await page.evaluate(async () => (await fetch('assets/videos-des-exigences/manifeste.json')).status);
  const section = page.locator('#demonstration');

  if (statut !== 200) {
    await expect(section.getByRole('status')).toContainText('Aucune vidéo');
    return;
  }
  const video = section.locator('video').first();
  await expect(video).toBeVisible({ timeout: 15_000 });
  await expect(video.locator('track')).toHaveCount(0);
  const film = await video.locator('source').first().getAttribute('src');
  expect(await page.evaluate(async (adresse) => (await fetch(adresse!, { method: 'HEAD' })).status, film)).toBe(200);
});

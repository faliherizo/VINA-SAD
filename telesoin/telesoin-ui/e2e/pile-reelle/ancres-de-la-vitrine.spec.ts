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

test('le film et son sous-titrage sont bien servis', async ({ page }) => {
  await page.goto(`${BASE}/`);

  const video = page.locator('video').first();
  await expect(video).toBeVisible();

  // La piste de sous-titres est déclarée active d'emblée (WCAG 1.2.2) : la déclarer ne suffit pas,
  // encore faut-il que le fichier réponde.
  const piste = video.locator('track[kind="captions"]');
  await expect(piste).toHaveAttribute('src', /demonstration\.vtt/);

  const reponses = await page.evaluate(async () => {
    const verifier = async (chemin: string) => (await fetch(chemin)).status;
    return {
      film: await verifier('assets/demonstration.mp4'),
      soustitres: await verifier('assets/demonstration.vtt'),
      chapitres: await verifier('assets/chapitres.json'),
    };
  });
  expect(reponses).toEqual({ film: 200, soustitres: 200, chapitres: 200 });

  // Les chapitres sont rendus, avec leur transcription : le film reste consultable sans le son.
  await expect(page.locator('.chapitres li').first()).toBeVisible({ timeout: 15_000 });
  await expect(page.locator('.chapitres__transcription').first()).toBeVisible();
});

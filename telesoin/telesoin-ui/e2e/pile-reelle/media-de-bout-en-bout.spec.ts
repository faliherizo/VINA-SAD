import { chromium, expect, test } from '@playwright/test';

import { BASE, seConnecter } from './connexion-reelle';

/**
 * Vérification du média sur la pile réelle : deux navigateurs dans le même appel.
 *
 * <p>Ce que les scénarios sur interface simulée ne peuvent pas voir. « Appel en cours » s'affiche
 * dès que la signalisation aboutit — c'est-à-dire avant qu'un seul paquet audio ait circulé. Un
 * appel dont la négociation ICE échoue passe donc ce test-là sans rien transmettre, et c'est
 * exactement le défaut qui s'est produit : le serveur annonçait son adresse interne de conteneur,
 * que le navigateur ne peut pas joindre.
 *
 * <p>La seule preuve qui compte est qu'un participant <strong>reçoive la piste de l'autre</strong>.
 */
test('le média circule réellement entre deux participants', async () => {
  const USAGER = '11111111-1111-4111-8111-111111111111';

  // Périphériques simulés : sans eux, le navigateur sans caméra ni micro ne publie aucune piste,
  // et l'absence de média ne prouverait rien sur le transport.
  const navigateur = await chromium.launch({
    channel: 'chrome',
    args: [
      '--use-fake-device-for-media-stream',
      '--use-fake-ui-for-media-stream',
      '--autoplay-policy=no-user-gesture-required',
    ],
  });

  try {
    const contexteInfirmiere = await navigateur.newContext();
    const pageInfirmiere = await contexteInfirmiere.newPage();
    await seConnecter(pageInfirmiere, 'intervenante');
    await pageInfirmiere.goto(`${BASE}/usagers/${USAGER}`);

    const contexteUsager = await navigateur.newContext();
    const pageUsager = await contexteUsager.newPage();
    await seConnecter(pageUsager, 'usagere');
    await pageUsager.goto(`${BASE}/mon-espace/${USAGER}`);

    // L'infirmière ouvre l'appel ; l'usager reçoit la sonnerie et répond.
    await pageInfirmiere.getByRole('button', { name: 'Appel vidéo' }).click();
    await expect(pageInfirmiere.getByRole('region', { name: 'Appel en cours' })).toBeVisible({
      timeout: 30_000,
    });

    await expect(pageUsager.getByRole('alertdialog')).toBeVisible({ timeout: 30_000 });
    await pageUsager.getByRole('button', { name: 'Répondre', exact: true }).click();
    await expect(pageUsager.getByRole('region', { name: 'Appel en cours' })).toBeVisible({
      timeout: 30_000,
    });

    // L'appelante doit voir que son correspondant a décroché : sans cela elle lit « Ouvert »
    // pendant que l'autre parle, et peut croire qu'il ne répond pas.
    await expect(pageInfirmiere.locator('.appel__etat')).toHaveText('En cours', {
      timeout: 30_000,
    });

    // La preuve : chacun reçoit une piste de l'autre. Un élément média rattaché à la scène
    // n'existe que si la négociation a abouti et si les paquets circulent.
    for (const [nom, page] of [
      ['infirmière', pageInfirmiere],
      ['usager', pageUsager],
    ] as const) {
      await expect
        .poll(
          () => page.locator('.appel__scene video, .appel__scene audio').count(),
          {
            timeout: 45_000,
            message: `aucune piste distante reçue côté ${nom} : la signalisation a abouti, le média non`,
          },
        )
        .toBeGreaterThan(0);
    }
  } finally {
    await navigateur.close();
  }
});

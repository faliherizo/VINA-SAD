import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { simulerLeTempsReel } from '../librairie/temps-reel-simule';

/**
 * Notification poussée au répartiteur (critère 6.7, ADR-0095; E-16) : une intervention reste impossible à planifier,
 * le serveur la pousse sur la file individuelle STOMP de la personne, et la cloche de la barre la compte sur
 * l'écran où elle se trouve (ADR-0268) — annoncée sans déplacer le focus, sans nom d'usager, avec un lien vers les
 * routes dans son panneau. Chaque état est contrôlé : axe-core sans violation, aucun débordement ni recouvrement,
 * aux quatre largeurs. La cloche elle-même est éprouvée à toutes les largeurs par `notifications-en-cloche.spec.ts`.
 */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
];

const FILE = '/user/queue/notifications';

const ANOMALIE = {
  identifiant: 'b2000000-0000-4000-8000-000000000001',
  sujet: 'INTERVENTION_A_PLANIFIER',
  titre: 'Une intervention reste à planifier',
  corps: "Ouvrez l'écran des routes pour voir les anomalies.",
  lien: '/routes',
  le: '2026-11-24T09:15:00',
};

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Notifications poussées (E-16)', () => {
  test('le répartiteur reçoit en direct l’intervention à planifier, l’ouvre puis la masque (6.7)', async ({ page }) => {
    test.slow();
    const courtier = await simulerLeTempsReel(page);
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/routes');
    await expect(page.getByRole('heading', { name: 'Routes de l\'équipe', level: 1 })).toBeVisible();
    await courtier.attendreLAbonnement(FILE);

    const zone = page.getByRole('region', { name: 'Notifications', exact: true });
    const cloche = page.locator('#bouton-notifications');
    await expect(zone).toHaveCount(0);
    await verifierLEtat(page, 'Notifications — aucune');

    await courtier.publier(FILE, ANOMALIE);
    await expect(cloche).toHaveAccessibleName('Notifications, 1 nouvelle');
    await cloche.click();
    await expect(zone).toContainText('Une intervention reste à planifier');
    await expect(zone).toContainText("Ouvrez l'écran des routes pour voir les anomalies.");
    await expect(zone).toContainText('24 novembre, 9 h 15');
    await expect(page.getByRole('status').filter({ hasText: 'Nouvelle notification' }))
      .toHaveText('Nouvelle notification : Une intervention reste à planifier. Ouvrez l\'écran des routes pour voir '
        + 'les anomalies.');
    await verifierLEtat(page, 'Notifications — intervention à planifier');

    // La même notification, reçue deux fois (reprise de la boîte d'envoi), ne s'affiche qu'une fois.
    await courtier.publier(FILE, ANOMALIE);
    await expect(zone.getByRole('listitem')).toHaveCount(1);
    await expect(page.locator('.cloche__pastille')).toHaveText('1');

    // Elle suit la personne d'un écran à l'autre, sans rechargement, et ramène aux routes.
    // Depuis US-573, l'accueil du pilotage est la rubrique « Coordination » du rail.
    await page.getByRole('navigation', { name: 'Navigation principale' })
      .getByRole('link', { name: 'Coordination', exact: true }).click();
    await expect(page).toHaveURL(/\/accueil$/);
    await cloche.click();
    await expect(zone).toContainText('Une intervention reste à planifier');
    await zone.getByRole('link', { name: 'Ouvrir : Une intervention reste à planifier' }).click();
    await expect(page).toHaveURL(/\/routes$/);

    await cloche.click();
    await zone.getByRole('button', { name: 'Masquer : Une intervention reste à planifier' }).click();
    await expect(zone).toContainText('Aucune notification');
    await expect(page.locator('.cloche__pastille')).toHaveCount(0);
    await verifierLEtat(page, 'Notifications — masquée');
  });
});

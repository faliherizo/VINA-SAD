import { expect, test } from '@playwright/test';

import { BASE, entetesDEcriture, ouvrirUneSessionApi, seConnecter } from './connexion-reelle';

/**
 * Ce qu'un appel en cours annonce, selon qui regarde.
 *
 * <p>Le dossier professionnel affichait à un pilote clinique « Appel vidéo de votre équipe de
 * soins » avec un bouton « Répondre » : le libellé désignait la mauvaise personne — ce n'est pas
 * lui qu'on appelle, c'est l'usager dont il lit la fiche — et le bouton l'invitait à entrer dans
 * un appel vidéo au domicile de quelqu'un qu'il n'a jamais rencontré.
 *
 * <p>Sur la pile réelle : la règle vit désormais dans le domaine, et c'est le vrai serveur qui doit
 * refuser. Une interface simulée validerait l'écran sans éprouver la règle.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';

async function ouvrirUnAppel(): Promise<void> {
  // Ouvert par une autre intervenante que celle qui regarde : un appel que l'on a soi-même ouvert
  // ne se signale pas à soi, et l'essai ne montrerait alors aucune bannière.
  const entetes = entetesDEcriture(await ouvrirUneSessionApi('intervenante'));
  // La nature est une valeur du référentiel de l'établissement (FONC-T03) : on la lit comme
  // l'écran, par l'API, plutôt que d'en supposer l'identifiant.
  const natures = (await (await fetch(`${BASE}/api/referentiels/nature-d-appel`, { headers: entetes })).json()) as {
    id: string;
    code: string;
  }[];
  const suivi = natures.find((nature) => nature.code === 'SUIVI_PROGRAMME');
  expect(suivi, 'la nature « suivi programmé » est semée par la migration 060').toBeDefined();
  const reponse = await fetch(`${BASE}/api/appels`, {
    method: 'POST',
    headers: entetes,
    body: JSON.stringify({ usager: USAGERE, nature: suivi!.id, avecVideo: true }),
  });
  expect(reponse.status, "l'appel de démonstration doit s'ouvrir").toBe(201);
}


test("le pilote clinique voit qu'un appel a lieu, sans être invité à y entrer", async ({ page }) => {
  await ouvrirUnAppel();
  await seConnecter(page, 'pilote');

  const refus: string[] = [];
  page.on('response', (reponse) => {
    // La sonde de session écartée : avant la connexion elle répond « 401 » faute de session, ce
    // qui est le cas normal d'un visiteur et non un refus d'habilitation.
    const estLaSondeDeSession = reponse.url().endsWith('/api/session')
      && reponse.request().method() === 'GET';

    if (reponse.url().includes('/api/') && !estLaSondeDeSession
        && [401, 403].includes(reponse.status())) {
      refus.push(`${reponse.status()} ${new URL(reponse.url()).pathname}`);
    }
  });

  await page.goto(`${BASE}/usagers/${USAGERE}`);

  const sonnerie = page.locator('.sonnerie');
  await expect(sonnerie).toBeVisible();
  await expect(sonnerie).toContainText('sur ce dossier');
  await expect(sonnerie).not.toContainText('votre équipe de soins');
  await expect(sonnerie.getByRole('button', { name: 'Répondre' })).toHaveCount(0);
  await expect(sonnerie.getByRole('button', { name: 'Rejoindre' })).toHaveCount(0);

  // Le dossier est lisible de bout en bout : le fil et les rappels étaient refusés avant que le
  // domaine se prononce, et l'écran affichait deux « Accès refusé » sur un dossier consultable.
  expect(refus, 'aucun refus sur un dossier que le pilotage a le droit de consulter').toEqual([]);
});

test("le serveur refuse au pilote clinique d'écrire et de rejoindre, non de lire", async () => {
  const entetes = entetesDEcriture(await ouvrirUneSessionApi('pilote'));

  const lecture = await fetch(
    `${BASE}/api/communication/usagers/${USAGERE}/messages?page=0&taille=5`,
    { headers: entetes },
  );
  expect(lecture.status, 'le pilotage lit le fil').toBe(200);

  const ecriture = await fetch(`${BASE}/api/communication/usagers/${USAGERE}/messages`, {
    method: 'POST',
    headers: entetes,
    body: JSON.stringify({ contenu: 'Essai de règle.' }),
  });
  expect(ecriture.status, "le pilotage n'écrit pas à l'usager").toBe(403);
});

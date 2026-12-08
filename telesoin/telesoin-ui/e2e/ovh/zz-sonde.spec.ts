import { test } from '@playwright/test';
import { writeFileSync } from 'node:fs';
import { seConnecter, suffixe } from './librairie/ovh';
const S = '/private/tmp/claude-501/s/728298064936/scratchpad/';
test('sonde intervenante', async ({ page }) => {
  await seConnecter(page, 'intervenante');
  await page.goto('/demandes');
  await page.getByRole('button', { name: 'Recevoir une demande' }).click();
  await page.getByLabel("Nom de l'usager").fill('Bou');
  await page.getByRole('button', { name: "Chercher l'usager" }).click();
  await page.getByLabel('Service demandé').selectOption({ label: 'Soins infirmiers' });
  await page.getByLabel('Provenance').selectOption({ label: 'Médecin' });
  await page.getByLabel('Priorité').selectOption({ label: 'Régulière' });
  await page.getByLabel('Équipe qui la prend').selectOption({ label: 'Soutien à domicile — secteur Nord' });
  await page.getByLabel('Objet de la demande').fill(suffixe('Sonde gestes'));
  const creation = page.waitForResponse((r) => r.request().method() === 'POST' && /\/api\/demandes$/.test(new URL(r.url()).pathname));
  await page.getByRole('button', { name: 'Enregistrer la demande' }).click();
  const reponse = await creation;
  writeFileSync(S + 'sonde_d_post.json', JSON.stringify({ status: reponse.status(), corps: await reponse.json().catch(() => null) }, null, 1).slice(0, 3000));
  const corps = await reponse.json();
  await page.goto(`/demandes/${corps.identifiant}`);
  await page.getByRole('button', { name: 'Autres gestes' }).click();
  await page.waitForTimeout(800);
  writeFileSync(S + 'sonde_d_autres.txt', await page.locator('main').ariaSnapshot());
  await page.getByRole('button', { name: 'Changer la priorité' }).click();
  await page.waitForTimeout(800);
  writeFileSync(S + 'sonde_d_prio.txt', await page.locator('main').ariaSnapshot());
});
test('sonde pilote', async ({ page }) => {
  await seConnecter(page, 'pilote');
  for (const [nom, chemin] of [['rapports', '/rapports'], ['continuite', '/continuite'], ['attente', '/demandes/listes-d-attente']]) {
    await page.goto(chemin);
    await page.waitForTimeout(2500);
    writeFileSync(S + `sonde_p_${nom}.txt`, `${page.url()}\n` + await page.locator('main').ariaSnapshot());
  }
});

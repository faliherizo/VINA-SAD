import { Page, expect } from '@playwright/test';

import { suffixe } from './ovh';

/** Ce qui décrit la demande d'un cas; l'objet reçoit le suffixe de l'exécution. */
export interface DemandeACreer {
  readonly usager: string;
  readonly service: string;
  readonly provenance: string;
  readonly equipe: string;
  readonly priorite: string;
  readonly objet: string;
  readonly elementsManquants?: string;
  /** Reçue ce nombre de jours plus tôt, à 9 h : les délais de la demande ont alors un sens. */
  readonly recueIlYADesJours?: number;
}

/**
 * Reçoit une demande par l'écran réel et rend son identifiant, lu dans la réponse de l'API : la file de la
 * démonstration grossit d'une exécution à l'autre, et seule la réponse désigne sans ambiguïté la demande du cas.
 */
export async function recevoirUneDemande(page: Page, demande: DemandeACreer): Promise<string> {
  await page.goto('/demandes', { waitUntil: 'domcontentloaded' });
  await page.getByRole('button', { name: 'Recevoir une demande' }).click();
  await page.getByLabel("Nom de l'usager").fill(demande.usager);
  await page.getByRole('button', { name: "Chercher l'usager" }).click();
  await expect(page.getByLabel('Usager', { exact: true })).not.toHaveValue('');
  await page.getByLabel('Service demandé').selectOption({ label: demande.service });
  await page.getByLabel('Provenance').selectOption({ label: demande.provenance });
  await page.getByLabel('Priorité', { exact: true }).selectOption({ label: demande.priorite });
  await page.getByLabel('Équipe qui la prend').selectOption({ label: demande.equipe });
  await page.getByLabel('Objet de la demande').fill(suffixe(demande.objet));
  if (demande.recueIlYADesJours !== undefined) {
    const jour = new Date(Date.now() - demande.recueIlYADesJours * 86_400_000);
    const date = `${jour.getFullYear()}-${String(jour.getMonth() + 1).padStart(2, '0')}-${String(jour.getDate()).padStart(2, '0')}`;
    await page.getByLabel('Reçue le (vide : maintenant)').fill(`${date}T09:00`);
  }
  if (demande.elementsManquants) {
    await page.getByLabel('Éléments manquants (facultatif)').fill(demande.elementsManquants);
  }
  const creation = page.waitForResponse(
    (reponse) => reponse.request().method() === 'POST' && new URL(reponse.url()).pathname === '/api/demandes',
  );
  await page.getByRole('button', { name: 'Enregistrer la demande' }).click();
  const reponse = await creation;
  expect(reponse.status(), 'la demande est reçue').toBe(201);
  const { identifiant } = (await reponse.json()) as { identifiant: string };
  return identifiant;
}

/** Ouvre la page d'une demande et attend sa barre de traitement. */
export async function ouvrirLaDemande(page: Page, identifiant: string): Promise<void> {
  await page.goto(`/demandes/${identifiant}`, { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { level: 1, name: /^Demande — / })).toBeVisible();
}

/** Un geste de « Autres gestes » (suspendre, fermer, refuser, rouvrir, reprendre…), dont le panneau s'ouvre. */
export async function autreGeste(page: Page, geste: string | RegExp): Promise<void> {
  const liste = page.getByRole('list', { name: 'Autres gestes' });
  if (!(await liste.isVisible())) {
    await page.getByRole('toolbar', { name: 'Traiter la demande' }).getByRole('button', { name: 'Autres gestes' }).click();
  }
  await liste.getByRole('button', { name: geste }).click();
}

export async function confirmer(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
}

/** Les messages s'empilent : on lit le dernier annoncé. */
export function messages(page: Page) {
  return page.getByRole('region', { name: 'Messages' });
}

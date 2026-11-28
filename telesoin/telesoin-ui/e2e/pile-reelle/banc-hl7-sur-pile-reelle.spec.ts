import { execFileSync } from 'node:child_process';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { BASE, seConnecter } from './connexion-reelle';
import donnees from './donnees/cartographie-et-banc-hl7.json' with { type: 'json' };

/**
 * Cas 🐳 EF-5.4-6 et EF-5.4-7 (cas-sections-05-a-06.md, « Cas sur la pile réelle ») : le banc VINA HL7 émet en MLLP
 * vers l'API réelle (flux « adt-banc », docker-compose.banc-hl7.yml), puis on lit l'effet à l'écran des changements
 * de situation. Le banc juge lui-même les accusés : son code de sortie 0 dit « conforme ».
 *
 * <p>Préalables : pile démarrée avec docker-compose.banc-hl7.yml, jeu de démonstration (Liquibase 203 : identifiant
 * source R-77-VBH, autorité ICLSC, à la fiche de Tremblay, Louise), banc construit. Sans `VINA_BANC_HL7_JAR`, la
 * suite se déclare sautée.
 */

const BANC = donnees.bancHl7;
const JAR = process.env['VINA_BANC_HL7_JAR'] ?? '';

test.describe.configure({ mode: 'serial' });
test.skip(JAR === '', 'banc VINA HL7 absent : VINA_BANC_HL7_JAR=<chemin du vina-banc-hl7.jar>');

/** Émet les scénarios du banc vers l'API; une sortie non nulle (accusé non conforme, absent) fait échouer l'essai. */
function emettre(scenarios: string): void {
  execFileSync('java', ['-jar', JAR, 'emettre', `--scenario=${scenarios}`, '--hote=localhost', '--port=2575',
    `--identifiant-patient=${BANC.identifiantPatient}`, '--tentatives=3'],
  { env: { ...process.env, VBH_JEU_DE_CODES: 'telesoin-essais' }, stdio: 'inherit', timeout: 120_000 });
}

async function ouvrirLesChangements(page: Page): Promise<void> {
  await seConnecter(page, 'pilote');
  await page.goto(`${BASE}/changements-de-situation`);
  await expect(page.getByRole('heading', { level: 1, name: 'Changements de situation' })).toBeVisible();
}

test('EF-5.4-6 — A01 puis A11 du banc : l’hospitalisation est annulée par la source, rien n’est repris d’office', async ({ page }) => {
  test.slow();
  emettre(BANC.admission.scenarios);
  await ouvrirLesChangements(page);
  const changement = page.getByRole('region', { name: BANC.admission.region }).first();
  await expect(changement).toContainText(BANC.annule);
  await expect(changement.getByRole('button', { name: 'Suspendre les services' })).toHaveCount(0);
  const prendreActe = changement.getByRole('button', { name: 'Prendre acte de l’annulation' });
  await expect(prendreActe).toBeDisabled();
  await verifierLAccessibilite(page, 'EF-5.4-6 — annulation reçue du banc');
  await changement.getByLabel('Ce que vous concluez de l’annulation').fill(BANC.motifDeLaPriseDActe);
  await prendreActe.click();
  await page.getByLabel('Afficher aussi les changements déjà décidés').check();
  await expect(page.getByText(BANC.priseEnActe).first()).toBeVisible();
  await verifierLAccessibilite(page, 'EF-5.4-6 — annulation prise en acte');
});

test('EF-5.4-7 — A03 puis A13 du banc : le retour à domicile est annulé par la source', async ({ page }) => {
  test.slow();
  emettre(BANC.sortie.scenarios);
  await ouvrirLesChangements(page);
  const changement = page.getByRole('region', { name: BANC.sortie.region }).first();
  await expect(changement).toContainText(BANC.annule);
  await expect(changement.getByRole('button', { name: 'Prendre acte de l’annulation' })).toBeDisabled();
  await verifierLAccessibilite(page, 'EF-5.4-7 — annulation de la sortie reçue du banc');
});

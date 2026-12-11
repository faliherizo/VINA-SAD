import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot D4 — critères 4.5 et 4.9 du Devis (ADR-0057) : la note d'intervention se rédige dans un brouillon
 * enregistré au serveur (automatiquement, à la sortie d'un champ, sur demande), se reprend plus tard, s'amorce
 * d'un gabarit ciblé par le contexte d'intervention, et s'inscrit par un geste explicite; quitter l'écran avec
 * une saisie non enregistrée ouvre un dialogue. Les gabarits se définissent et se ciblent avec les outils
 * cliniques.
 *
 * <p>Chaque état est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni recouvrement,
 * aux quatre largeurs de référence; cibles d'au moins 24 px au dossier (règle du dossier), 44 px ailleurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const DOSSIER = '/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires';

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 24): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

test.describe('Rédaction progressive d’une note (critères 4.5 et 4.9)', () => {
  test('brouillon enregistré, repris, avertissement de sortie, gabarit ciblé, inscription', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'intervenant', DOSSIER);
    const bloc = page.getByRole('region', { name: 'Interventions réalisées' });
    const texte = bloc.getByRole('textbox', { name: 'Ce qui a été fait' });
    const etat = bloc.locator('p.etat[role="status"]');
    await expect(texte).toBeVisible();

    // Brouillon enregistré automatiquement, après un silence de frappe.
    await texte.fill('Visite faite, plaie propre');
    await expect(etat).toContainText('Brouillon enregistré à');
    const mesBrouillons = bloc.getByRole('region', { name: 'Mes brouillons' });
    await expect(mesBrouillons).toContainText('Visite faite, plaie propre');
    await verifierLEtat(page, 'Dossier — brouillon de note enregistré');

    // Repris plus tard : après un rechargement, le brouillon est toujours là.
    await page.reload();
    await bloc.getByRole('button', { name: /Reprendre le brouillon « Visite faite, plaie propre »/ }).click();
    await expect(texte).toHaveValue('Visite faite, plaie propre');
    await expect(etat).toContainText('Brouillon repris');
    await verifierLEtat(page, 'Dossier — brouillon de note repris');

    // Une saisie non enregistrée : quitter l'écran demande ce qu'on veut en faire.
    await texte.fill('Visite faite, plaie propre; pansement refait');
    await page.evaluate(() => {
      window.history.pushState({}, '', '/accueil');
      window.dispatchEvent(new PopStateEvent('popstate'));
    });
    const sortie = page.getByRole('dialog', { name: 'Quitter sans perdre votre note ?' });
    await expect(sortie).toBeVisible();
    await verifierLEtat(page, 'Dossier — avertissement avant de quitter une note non enregistrée');
    await sortie.getByRole('button', { name: 'Rester sur la page' }).click();
    await expect(sortie).toBeHidden();
    await expect(texte).toHaveValue('Visite faite, plaie propre; pansement refait');

    // Un gabarit ciblé sur le contexte « à domicile » n'est proposé qu'une fois ce contexte déclaré.
    const gabarit = bloc.getByRole('combobox', { name: 'Gabarit' });
    await expect(gabarit.locator('option')).toHaveText(['Aucun : note libre', 'Appel de suivi']);
    await bloc.getByRole('combobox', { name: "Contexte d'intervention" }).selectOption('DOMICILE');
    await expect(gabarit.locator('option')).toHaveCount(3);
    await gabarit.selectOption({ label: 'Visite à domicile — constat et suite' });
    await bloc.getByRole('button', { name: 'Partir du gabarit' }).click();
    await expect(texte).toHaveValue(/^Constat :/);
    await expect(etat).toContainText('depuis le gabarit');

    // Inscription : un geste explicite, après quoi la page repart d'une note blanche.
    await texte.fill('Constat : plaie propre.\nInterventions : pansement.\nSuite à donner : revoir jeudi.');
    await bloc.getByRole('spinbutton', { name: 'Durée (min)' }).fill('25');
    // Critère 3.6 : la note se rattache, si on le précise, au service au titre duquel l'intervention est faite.
    const service = bloc.getByRole('combobox', { name: 'Service' });
    await expect(service.locator('option').first()).toHaveText('Non précisé');
    const enregistrement = page.waitForRequest((requete) => requete.method() === 'PUT'
      && requete.url().includes('/brouillons/') && (requete.postDataJSON() as { service: string | null }).service !== null);
    await service.selectOption({ label: 'Soins infirmiers' });
    await bloc.getByRole('button', { name: 'Inscrire la note' }).click();
    expect(((await enregistrement).postDataJSON() as { service: string }).service).toBeTruthy();
    await expect(etat).toContainText('Note inscrite au dossier.');
    await expect(texte).toHaveValue('');
    await verifierLEtat(page, 'Dossier — note inscrite');
  });
});

test.describe('Gabarits de notes (critères 4.9 et 4.10)', () => {
  test('liste, définit un gabarit ciblé et le retire', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote', '/questionnaires');
    const section = page.getByRole('region', { name: "Gabarits de notes d'intervention" });
    await expect(section).toContainText('Appel de suivi');
    await expect(section).toContainText("contextes d'intervention : DOMICILE");
    await verifierLEtat(page, 'Questionnaires — gabarits de notes');

    await section.getByRole('textbox', { name: 'Code du gabarit' }).fill('EVAL-RISQUE');
    await section.getByRole('textbox', { name: 'Libellé du gabarit' }).fill('Évaluation du risque de chute');
    await section.getByRole('textbox', { name: 'Texte de départ' }).fill('Chutes récentes :\nAménagements :');
    await section.getByRole('checkbox').first().check();
    await verifierLEtat(page, 'Questionnaires — gabarit de note en définition');
    await section.getByRole('button', { name: 'Publier le gabarit' }).click();
    await expect(section.getByRole('listitem').filter({ hasText: 'Évaluation du risque de chute' }))
      .toContainText('version 1');

    await section.getByRole('button', { name: 'Retirer le gabarit Évaluation du risque de chute' }).click();
    await section.getByRole('textbox', { name: 'Motif (obligatoire)' }).fill('Remplacé par la grille validée');
    await section.getByRole('button', { name: 'Confirmer le retrait' }).click();
    await expect(section.getByRole('listitem').filter({ hasText: 'Évaluation du risque de chute' }))
      .toContainText('version 1) — retiré');
  });
});

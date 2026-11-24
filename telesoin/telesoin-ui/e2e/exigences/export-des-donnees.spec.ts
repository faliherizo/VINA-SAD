import { readFile } from 'node:fs/promises';

import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import donnees from './donnees/export-des-donnees.json' with { type: 'json' };

/**
 * FONC-S03 (Contrat 10.09), FONC-S04 (10.23.03 d) vi)) et FONC-T07 — l'établissement emporte
 * toutes ses données, librement; le manifeste se lit à l'écran; les demandes de l'organisme sont
 * consignées avec leur délai, et la remise s'inscrit quand l'export y répond.
 *
 * <p>Devis 20.2, 22.1 (ADR-0083) : la clé publique du destinataire s'enregistre ici; l'archive est alors chiffrée
 * pour elle. Que GnuPG la déchiffre est prouvé par DechiffrementParGnuPgTest.
 *
 * <p>Que l'archive contienne toutes les tables de l'établissement et aucune ligne d'un autre, et que
 * ses empreintes soient exactes, est prouvé sur PostgreSQL (DonneesDeLEtablissementSurPostgresTest) :
 * ici, c'est ce que voit et peut faire l'administration.
 */
test.describe('FONC-S03 — export complet des données, manifeste et demandes de transmission', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
  });

  test('l’écran se trouve au menu de l’administration et présente l’export, les paquets et les demandes', async ({ page }) => {
    await page.goto('/donnees');

    await expect(page.getByRole('heading', { level: 1, name: "Données de l'établissement" })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Exporter les données' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Paquets produits' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Demandes de transmission' })).toBeVisible();
    await expect(page.getByText(donnees.paquets[0].empreinte)).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S03 — données de l’établissement');
  });

  test('le manifeste d’un paquet se déplie : chaque fichier, ses lignes et son empreinte', async ({ page }) => {
    await page.goto('/donnees');

    await page.getByText(/^Manifeste \(5 fichiers/).click();
    const manifeste = page.getByRole('table', { name: /Fichiers du paquet/ });
    for (const fichier of donnees.paquets[0].fichiers) {
      const ligne = manifeste.getByRole('row').filter({ hasText: fichier.nom });
      await expect(ligne).toContainText(String(fichier.lignes));
      await expect(ligne).toContainText(fichier.empreinte);
    }
    await verifierLAccessibilite(page, 'FONC-T07 — manifeste déplié');
  });

  test('FONC-S04 — le délai restant et le dépassement de chaque demande se voient', async ({ page }) => {
    await page.goto('/donnees');

    const demandes = page.getByRole('table', { name: "Demandes de transmission de l'organisme" });
    await expect(demandes.getByRole('row').filter({ hasText: donnees.demandes[0].objet }))
      .toContainText('En cours — 9 jour(s) restant(s)');
    await expect(demandes.getByRole('row').filter({ hasText: donnees.demandes[1].objet }))
      .toContainText('Délai dépassé de 3 jour(s)');
  });

  test('FONC-S04 — une demande se consigne avec son objet, sa réception et le délai de l’organisme', async ({ page }) => {
    await page.goto('/donnees');
    const { objet, recueLe, echeance } = donnees.nouvelleDemande;

    await page.getByLabel('Objet de la demande').fill(objet);
    await page.getByLabel('Reçue le').fill(recueLe);
    await page.getByLabel("Délai fixé par l'organisme").fill(echeance);
    const envoi = page.waitForRequest((r) => r.url().endsWith('/api/administration/donnees/demandes') && r.method() === 'POST');
    await page.getByRole('button', { name: 'Consigner la demande' }).click();

    expect((await envoi).postDataJSON()).toEqual({ objet, recueLe, echeance });
    await expect(page.getByRole('status').filter({ hasText: 'Demande consignée.' })).toBeAttached();
    await expect(page.getByRole('row').filter({ hasText: objet })).toContainText('En cours — 13 jour(s) restant(s)');
    await expect(page.getByLabel('Objet de la demande')).toHaveValue('');
    await verifierLAccessibilite(page, 'FONC-S04 — demande consignée');
  });

  test('l’export en réponse à une demande télécharge l’archive, en affiche l’empreinte et inscrit la remise', async ({ page }) => {
    await page.goto('/donnees');
    const demande = donnees.demandes[0];

    await page.getByLabel('En réponse à une demande (facultatif)').selectOption(demande.identifiant);
    const requete = page.waitForRequest((r) => r.url().includes('/api/administration/donnees/export'));
    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter toutes les données (ZIP)' }).click();

    expect(new URL((await requete).url()).searchParams.get('demande')).toBe(demande.identifiant);
    const fichier = await telechargement;
    expect(fichier.suggestedFilename()).toBe(donnees.export.fichier);
    const contenu = await readFile((await fichier.path())!);
    expect(contenu.subarray(0, 2).toString('latin1')).toBe('PK');
    await expect(page.getByRole('status').filter({ hasText: `Données exportées : ${donnees.export.fichier}.` }))
      .toContainText(donnees.export.paquet.empreinte);
    await expect(page.getByRole('row').filter({ hasText: demande.objet })).toContainText('Remise dans le délai');
    await expect(page.getByRole('row').filter({ hasText: demande.objet })).toContainText(donnees.export.paquet.empreinte);
    await expect(page.getByLabel('En réponse à une demande (facultatif)').locator('option'))
      .toHaveCount(donnees.demandes.length);
    await verifierLAccessibilite(page, 'FONC-S03 — export confirmé, remise inscrite');
  });

  test('Devis 20.2 — une clé trop faible est refusée sous le champ, qui le signale; la saisie reste', async ({ page }) => {
    await page.goto('/donnees');
    const { cleFaible, refus } = donnees.cleDuDestinataire;
    await expect(page.getByText("Aucune clé enregistrée : l'archive est exportée en clair.")).toBeVisible();

    const champ = page.getByLabel('Clé publique OpenPGP du destinataire');
    await champ.fill(cleFaible);
    await page.getByRole('button', { name: 'Enregistrer la clé' }).click();

    await expect(champ).toHaveAttribute('aria-invalid', 'true');
    await expect(page.locator('#cle-erreur')).toHaveText(refus);
    await expect(champ).toHaveAccessibleDescription(/il en faut au moins 3072/);
    await expect(champ).toHaveValue(cleFaible);
    await verifierLAccessibilite(page, 'Devis 20.2 — clé du destinataire refusée');
  });

  test('Devis 20.2 — la clé enregistrée chiffre l’export : fichier .zip.gpg, preuve du chiffrement au paquet', async ({ page }) => {
    await page.goto('/donnees');
    const { armure, vue, fichier, chiffrement } = donnees.cleDuDestinataire;
    const groupee = vue.empreinte.match(/.{4}/g)!.join(' ');

    const envoi = page.waitForRequest((r) => r.url().endsWith('/cle-du-destinataire') && r.method() === 'PUT');
    await page.getByLabel('Clé publique OpenPGP du destinataire').fill(armure);
    await page.getByRole('button', { name: 'Enregistrer la clé' }).click();
    expect((await envoi).postDataJSON()).toEqual({ armure });
    await expect(page.getByRole('status').filter({ hasText: `Clé enregistrée. Empreinte : ${groupee}.` })).toBeAttached();
    await expect(page.getByText(`${vue.algorithme}, ${vue.bits} bits`)).toBeVisible();
    await expect(page.getByLabel('Nouvelle clé publique (remplace la clé en vigueur)')).toHaveValue('');
    await expect(page.getByRole('button', { name: 'Remplacer la clé' })).toBeVisible();
    await verifierLAccessibilite(page, 'Devis 20.2 — clé du destinataire enregistrée');

    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter toutes les données (ZIP chiffré)' }).click();
    const recu = await telechargement;
    expect(recu.suggestedFilename()).toBe(fichier);
    expect((await readFile((await recu.path())!))[0]).toBe(0xc1);
    const preuve = page.getByRole('listitem').filter({ hasText: chiffrement.empreinte });
    await expect(preuve).toContainText('Chiffrée');
    await expect(preuve).toContainText(groupee);
    await verifierLAccessibilite(page, 'Devis 20.2 — export chiffré');
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`tient sans débordement ni recouvrement, manifeste déplié — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await page.goto('/donnees');
      await page.getByText(/^Manifeste \(5 fichiers/).click();
      await expect(page.getByRole('table', { name: /Fichiers du paquet/ })).toBeVisible();

      const ecran = `données de l'établissement à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});

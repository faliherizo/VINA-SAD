import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Écran des objets connectés — section 9 de l'avis.
 *
 * <p>Ce qui est éprouvé ici n'est pas le décodage — il l'est côté serveur, sur de vraies trames —
 * mais ce que l'écran <strong>dit et ne dit pas</strong> : la fiche complète exigée par l'avis, la
 * distinction entre appareils autonomes et appareils exigeant une passerelle, et l'honnêteté du
 * statut d'homologation.
 */

const APPAIRAGES = {
  elements: [
    {
      numeroDeSerie: 'OXY-1',
      codeModele: 'BLE-OXYMETRE-GENERIQUE',
      fabricant: 'Conforme au profil Bluetooth SIG',
      modele: 'Oxymètre Pulse Oximeter Profile 1.0',
      famille: 'Oxymètre de pouls',
      protocole: 'Bluetooth Low Energy — profils de santé GATT',
      format: 'Trame binaire GATT (IEEE-11073 SFLOAT/FLOAT)',
      usager: '11111111-1111-4111-8111-111111111111',
      appairePar: 'magasin.parc',
      appaireA: '2026-08-10T09:00:00Z',
      termineA: null,
      motifDeFin: null,
      actif: true,
    },
    {
      numeroDeSerie: 'MVT-9',
      codeModele: 'LORA-MOUVEMENT-LPP',
      fabricant: 'Capteur LoRaWAN conforme Cayenne LPP',
      modele: 'Capteur de mouvement à pile, classe A',
      famille: 'Capteur de mouvement',
      protocole: 'LoRaWAN — réseau longue portée basse consommation',
      format: 'Cayenne Low Power Payload',
      usager: '33333333-3333-4333-8333-333333333333',
      appairePar: 'magasin.parc',
      appaireA: '2026-07-01T09:00:00Z',
      termineA: '2026-08-01T09:00:00Z',
      motifDeFin: 'Récupération de fin de suivi',
      actif: false,
    },
  ],
  numeroPage: 0,
  taillePage: 25,
  total: 2,
};

test.describe('Objets connectés', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page, { appairages: APPAIRAGES });
    await page.goto('/objets-connectes');
  });

  test('présente le catalogue avec le protocole de chaque modèle', async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Objets connectés' })).toBeVisible();

    await expect(
      page.getByText('Bluetooth Low Energy — profils de santé GATT').first(),
    ).toBeVisible();
    await expect(page.getByText('MQTT sur LTE-M ou NB-IoT').first()).toBeVisible();
  });

  test('signale les appareils qui n’exigent rien du domicile', async ({ page }) => {
    // La question est posée explicitement par l'avis : que propose-t-on à l'usager sans téléphone
    // intelligent, sans tablette, sans Internet ni Wi-Fi ?
    await expect(page.getByText('Sans passerelle')).toBeVisible();
  });

  test('déplie la fiche complète exigée par la section 9', async ({ page }) => {
    const resume = page.getByRole('button', { name: /Oxymètre de pouls/ });
    await expect(resume).toHaveAttribute('aria-expanded', 'false');

    await resume.click();

    await expect(resume).toHaveAttribute('aria-expanded', 'true');
    for (const rubrique of [
      'Statut commercial',
      'Homologation Santé Canada',
      'Précision et fiabilité',
      'Mode de transmission',
      'Format de message',
      'Connectivité requise',
      'Fonctionnement hors connexion',
      'Autonomie énergétique',
      "Exigences d'appariement",
      'Désinfection et remise en circulation',
      'Cybersécurité',
      'Usager sans téléphone intelligent ni Internet',
    ]) {
      await expect(page.getByText(rubrique, { exact: true })).toBeVisible();
    }
  });

  test('n’affirme aucune homologation qui n’ait été vérifiée', async ({ page }) => {
    await expect(
      page.getByText(/statut d'homologation est déclaratif/),
      "un champ affirmant « homologué » dispenserait de poser la question au fabricant",
    ).toBeVisible();
  });

  test('dit ce que le pilulier détecte réellement, et ce qu’il ne détecte pas', async ({ page }) => {
    await page.getByRole('button', { name: /Pilulier intelligent/ }).click();

    await expect(
      page.getByText(/ouverture d’un compartiment, non l’ingestion/),
    ).toBeVisible();
  });

  test('liste les appareils connectés et distingue les appairages clos', async ({ page }) => {
    const lignes = page.locator('tbody tr');
    await expect(lignes).toHaveCount(2);

    await expect(lignes.filter({ hasText: 'OXY-1' })).toContainText('Connecté');
    await expect(lignes.filter({ hasText: 'MVT-9' })).toContainText('Clos');
    await expect(lignes.filter({ hasText: 'MVT-9' })).toContainText(
      'Récupération de fin de suivi',
    );
  });

  test('n’offre de clôture que sur un appairage actif', async ({ page }) => {
    await expect(page.getByRole('button', { name: /Clore.*OXY-1/ })).toBeVisible();
    await expect(page.getByRole('button', { name: /Clore.*MVT-9/ })).toHaveCount(0);
  });

  test('simule une trame et la montre telle qu’elle sera déposée', async ({ page }) => {
    await page.getByRole('textbox', { name: 'Numéro de série' }).fill('OXY-1');
    await page.getByRole('button', { name: 'Simuler une trame' }).click();

    await expect(page.getByText('0158006800EA0708120D1A27')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Déposer cette trame' })).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA, fiche dépliée comprise", async ({ page }) => {
    await verifierLAccessibilite(page, 'Objets connectés — catalogue');

    await page.getByRole('button', { name: /Oxymètre de pouls/ }).click();
    await verifierLAccessibilite(page, 'Objets connectés — fiche dépliée');
  });
});

test.describe("Entrée en parc — le modèle vient du catalogue", () => {
  /**
   * Le champ « Modèle » était une saisie libre.
   *
   * <p>« Balance Withings » écrit à la main ne dit rien au décodeur : l'appareil entrait en parc,
   * était attribué, installé — et sa première trame était refusée au domicile de l'usager, faute
   * d'un code que la plateforme reconnaisse. Rien, avant ce moment, ne signalait l'écart.
   *
   * <p>Le modèle se choisit donc dans le catalogue des objets connectés — ceux dont la plateforme
   * possède le décodeur, et dont le simulateur éprouve le protocole et le format réels.
   */
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/parc');
    await page.getByRole('button', { name: 'Entrer un appareil' }).click();
  });

  test('propose les modèles du catalogue, avec leur protocole et leur format', async ({ page }) => {
    const modele = page.getByLabel('Modèle', { exact: true });
    await expect(modele).toBeVisible();

    // Ce que la plateforme saura décoder, dit au moment où le choix se fait — non découvert chez
    // l'usager après l'installation.
    await modele.selectOption('BLE-OXYMETRE-GENERIQUE');
    await expect(page.getByText(/Bluetooth Low Energy/)).toBeVisible();
    await expect(page.getByText(/IEEE-11073/)).toBeVisible();
  });

  test('le modèle impose sa famille, qui ne se contredit plus à la main', async ({ page }) => {
    const famille = page.getByLabel('Famille', { exact: true });

    await page.getByLabel('Modèle', { exact: true }).selectOption('CELL-PILULIER-JSON');
    await expect(famille).toHaveValue('PILULIER');
    await expect(famille).toBeDisabled();

    await page.getByLabel('Modèle', { exact: true }).selectOption('BLE-OXYMETRE-GENERIQUE');
    await expect(famille).toHaveValue('OXYMETRE');
  });

  test('un appareil hors catalogue reste inventoriable, et l’écran le dit', async ({ page }) => {
    await page.getByLabel('Modèle', { exact: true }).selectOption('hors-catalogue');

    // Un parc contient aussi des objets que la plateforme ne décode pas : une tablette, un socle
    // de recharge. Les interdire aurait remplacé une imprécision par un manque.
    await expect(page.getByLabel('Famille', { exact: true })).toBeEnabled();
    await expect(page.getByLabel('Désignation du modèle')).toBeVisible();
    await expect(page.getByText(/ne saura pas décoder ses trames/)).toBeVisible();
  });

  test('rien ne s’enregistre tant qu’aucun modèle n’est choisi', async ({ page }) => {
    await expect(page.getByRole('button', { name: 'Enregistrer' })).toBeDisabled();

    await page.getByLabel('Modèle', { exact: true }).selectOption('BLE-OXYMETRE-GENERIQUE');
    await expect(page.getByRole('button', { name: 'Enregistrer' })).toBeEnabled();
  });

  test('envoie le code du catalogue, non le libellé commercial', async ({ page }) => {
    const envois: unknown[] = [];
    page.on('request', (requete) => {
      if (requete.url().endsWith('/api/parc') && requete.method() === 'POST') {
        envois.push(requete.postDataJSON());
      }
    });

    await page.getByLabel('Numéro de série').fill('OXY-ESSAI-01');
    await page.getByLabel('Modèle', { exact: true }).selectOption('BLE-OXYMETRE-GENERIQUE');
    await page.getByRole('button', { name: 'Enregistrer' }).click();

    // C'est ce code que l'appairage réclamera, et par lui que le décodeur retrouvera le protocole.
    await expect.poll(() => envois.length).toBeGreaterThan(0);
    expect(envois[0]).toEqual({
      numeroDeSerie: 'OXY-ESSAI-01',
      famille: 'OXYMETRE',
      modele: 'BLE-OXYMETRE-GENERIQUE',
    });
  });
});

test.describe("Connecter un appareil — l'usager se choisit", () => {
  /**
   * Le champ « Usager » demandait un identifiant de trente-six caractères.
   *
   * <p>Personne ne le tape sans se tromper : l'appairage échouait alors sur une adresse illisible
   * plutôt que sur une règle, et le message ne disait pas quel caractère corriger. Le même défaut
   * avait déjà été corrigé sur le formulaire de tâche ; il subsistait ici.
   */
  test("l'intervenante cherche un usager par son nom et l'apparie", async ({ page }) => {
    const envois: unknown[] = [];
    page.on('request', (requete) => {
      if (requete.url().includes('/api/objets-connectes/appairages') && requete.method() === 'POST') {
        envois.push(requete.postDataJSON());
      }
    });

    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/objets-connectes');

    await page.getByLabel('Numéro de série').fill('OXY-2026-014');

    // Le nom, non l'identifiant : la cohorte ne rendait que « 1111…1111 », et l'on n'y
    // reconnaissait personne — y compris dans le sélecteur censé éviter la saisie d'un identifiant.
    const recherche = page.getByRole('searchbox', { name: /Usager/ });
    await recherche.fill('Tremblay');
    await page.getByRole('button', { name: /Tremblay, Louise/ }).click();

    await expect(page.getByText('Tremblay, Louise')).toBeVisible();
    await page.getByRole('button', { name: 'Connecter' }).click();

    await expect.poll(() => envois.length).toBeGreaterThan(0);
    expect((envois[0] as { usager: string }).usager).toMatch(/^[0-9a-f-]{36}$/);
  });

  test('rien ne part tant qu’aucun usager n’est choisi', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/objets-connectes');

    await page.getByLabel('Numéro de série').fill('OXY-2026-015');
    await expect(page.getByRole('button', { name: 'Connecter' })).toBeDisabled();
  });

  test('le magasinier garde le champ d’identifiant, et l’écran dit pourquoi', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/objets-connectes');

    // Le magasinier apparie, mais ne parcourt pas la cohorte : savoir qui est suivi est une
    // information clinique, et l'ouvrir pour rendre un formulaire commode élargirait un accès pour
    // une raison d'écran.
    await expect(page.getByRole('searchbox', { name: /Usager/ })).toHaveCount(0);
    await expect(page.getByLabel("Identifiant de l'usager")).toBeVisible();
    await expect(page.getByText(/demande de livraison/)).toBeVisible();
  });
});

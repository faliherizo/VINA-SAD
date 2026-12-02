import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Espaces par profil et communication temps réel (sections 10.4, 10.5 et 10.6 de l'avis).
 *
 * <p>Ce qui est éprouvé ici est ce qu'aucun test serveur ne peut voir : où chaque profil atterrit,
 * et ce que l'écran lui dit. Un proche aidant projeté sur le tableau de bord d'une infirmière voit
 * une application vide — le serveur, lui, répond correctement à chaque requête.
 */

test.describe('Accueil par profil', () => {
  test('oriente le proche aidant vers les personnes qu’il accompagne', async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.goto('/accueil');

    await expect(page.getByRole('heading', { name: 'Bonjour' })).toBeVisible();
    // La carte de la page, non l'entrée du rail qui mène au même écran (US-568).
    await expect(
      page.getByRole('main').getByRole('link', { name: /Les personnes que j’accompagne/ }),
    ).toBeVisible();
  });

  test('ne montre au proche aidant aucun espace qu’il ne peut ouvrir', async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.goto('/accueil');

    // Afficher ce qu'on ne peut pas ouvrir, même grisé, enseigne à ignorer l'interface.
    await expect(page.getByRole('link', { name: /Pilotage clinique/ })).toHaveCount(0);
    await expect(page.getByRole('link', { name: /Extraction/ })).toHaveCount(0);
  });

  test('ne présente pas la navigation professionnelle au proche aidant', async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.goto('/accueil');

    /*
     * L'invariant est « aucun menu professionnel », non « aucun menu ».
     *
     * L'essai exigeait auparavant l'absence pure et simple de la barre — la règle d'alors, qui
     * masquait la navigation à quiconque n'était pas soignant. Elle enfermait : le proche aidant
     * parvenu sur un dossier n'avait plus même le lien « Accueil » pour en revenir. Ce qu'il ne
     * doit pas voir, ce sont les écrans qu'il ne peut pas ouvrir ; c'est cela qui est vérifié ici,
     * et cela seul.
     */
    const barre = page.getByRole('navigation', { name: 'Navigation principale' });
    await expect(barre).toBeVisible();
    // Depuis la refonte (US-568), le rail range les écrans en rubriques présentées comme des liens.
    await expect(barre.getByRole('link', { name: 'Accueil', exact: true })).toBeVisible();

    for (const professionnel of ['Demandes', 'Usagers', 'Agenda et tournées', 'Services rendus',
      'Partenaires', 'Indicateurs', 'Administration']) {
      await expect(barre.getByRole('link', { name: professionnel, exact: true })).toHaveCount(0);
    }
  });

  test('ouvre au magasinier ses écrans, qu’il devait joindre par l’adresse', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/accueil');

    await expect(page.getByRole('link', { name: /Parc d'appareils/ }).first()).toBeVisible();
    await expect(page.getByRole('link', { name: /Objets connectés/ }).first()).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.goto('/accueil');
    await expect(page.getByRole('heading', { name: 'Bonjour' })).toBeVisible();

    await verifierLAccessibilite(page, 'Accueil');
  });
});

test.describe("Espace du proche aidant", () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.goto('/mes-acces');
  });

  test('liste les personnes accompagnées et le lien qui l’autorise', async ({ page }) => {
    await expect(
      page.getByRole('heading', { name: "Les personnes que j'accompagne" }),
    ).toBeVisible();
    await expect(page.getByText(/Proche aidant · autorisé depuis/)).toBeVisible();
    await expect(page.getByText('Suivi en cours')).toBeVisible();
  });

  test('dit ce qui est autorisé et ce qui ne l’est pas', async ({ page }) => {
    // Découvrir un refus au moment d'envoyer une mesure, quand la personne a déjà fait l'effort
    // de la prendre, est la pire façon de l'apprendre.
    await expect(page.getByText('Transmettre une mesure à sa place')).toBeVisible();
    await expect(page.getByText('Être prévenu — non autorisé')).toBeVisible();
  });

  test('annonce que l’autorisation peut être retirée à tout moment', async ({ page }) => {
    await expect(page.getByText(/retirer à tout moment/)).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await expect(
      page.getByRole('heading', { name: "Les personnes que j'accompagne" }),
    ).toBeVisible();

    await verifierLAccessibilite(page, 'Espace du proche aidant');
  });
});

test.describe('Appel audio et vidéo', () => {
  const USAGER = '11111111-1111-4111-8111-111111111111';

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires');
  });

  test('offre l’appel audio et l’appel vidéo depuis le dossier', async ({ page }) => {
    const bloc = page.getByRole('region', { name: 'Appel', exact: true });

    await expect(bloc.getByRole('button', { name: 'Appel audio' })).toBeVisible();
    await expect(bloc.getByRole('button', { name: 'Appel vidéo' })).toBeVisible();
  });

  test('offre des cibles confortables sur les commandes d’appel', async ({ page }) => {
    const bouton = page.getByRole('button', { name: 'Appel vidéo' });
    const boite = await bouton.boundingBox();

    expect(boite?.height ?? 0).toBeGreaterThanOrEqual(44);
  });

  test('annonce que les messages ne quittent pas la plateforme', async ({ page }) => {
    await expect(
      page.getByText(/Aucun contenu clinique ne part par courriel ni par message texte/),
    ).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await expect(page.getByRole('region', { name: 'Appel', exact: true })).toBeVisible();

    await verifierLAccessibilite(page, 'Dossier — appel et messagerie');
  });

  test('tire la nature de l’appel du référentiel, et l’envoie par son identifiant (FONC-T03)', async ({ page }) => {
    const nature = page.getByLabel('Nature de l\'appel');
    // L'équipe se voit offrir toutes les natures actives; la première, « suivi programmé », est
    // celle que l'écran ouvrait d'office avant la migration.
    await expect(nature.locator('option')).toHaveText([
      'Suivi programmé',
      'Réponse à une alerte',
      'Demande de l\'usager',
      'Accompagnement ou enseignement',
    ]);

    await nature.selectOption({ label: 'Accompagnement ou enseignement' });
    const ouverture = page.waitForRequest(
      (requete) => requete.method() === 'POST' && new URL(requete.url()).pathname.endsWith('/api/appels'),
    );
    await page.getByRole('button', { name: 'Appel audio' }).click();

    expect((await ouverture).postDataJSON()).toEqual(
      expect.objectContaining({ nature: '0000000e-0000-4000-8000-000000000004', avecVideo: false }),
    );
  });
});

test.describe('Appel depuis l’espace de l’usager', () => {
  const USAGER = '11111111-1111-4111-8111-111111111111';

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto(`/mon-espace/${USAGER}`);
  });

  test('n’offre que les natures que l’établissement ouvre à l’usager', async ({ page }) => {
    // Lu sur l'attribut « réservée à l'équipe », jamais sur le code : le serveur refuserait un
    // suivi programmé ouvert par l'usager, l'écran ne le propose donc pas.
    await expect(page.getByLabel('Nature de l\'appel').locator('option')).toHaveText(['Demande de l\'usager']);
  });

  test("respecte l'accessibilité WCAG 2.2 AA", async ({ page }) => {
    await expect(page.getByLabel('Nature de l\'appel')).toBeVisible();

    await verifierLAccessibilite(page, 'Espace de l’usager — appel');
  });
});

test.describe('Qui est joignable, avant d’appeler', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires');
  });

  test('nomme chaque personne par son métier, non par son code de connexion', async ({ page }) => {
    const liste = page.getByRole('list', { name: 'Personnes joignables' });

    // Un usager n'appelle pas « un intervenant clinique » : il appelle son infirmière, ou son
    // médecin. Une liste d'identifiants conduit à appeler la mauvaise personne.
    await expect(liste.getByRole('strong').filter({ hasText: 'Julie Tremblay' })).toBeVisible();
    await expect(liste.getByText(/Infirmière ou infirmier · Équipe de soins/)).toBeVisible();
    await expect(liste.getByRole('strong').filter({ hasText: 'Docteur Gagnon' })).toBeVisible();
    await expect(liste.getByText(/Médecin · Équipe de soins/)).toBeVisible();
    await expect(liste.getByText('inf.tremblay')).toHaveCount(0);
  });

  test('dit la présence en toutes lettres, non par la seule couleur', async ({ page }) => {
    const liste = page.getByRole('list', { name: 'Personnes joignables' });

    // La couleur seule ne porte jamais une information (WCAG 1.4.1) : un daltonien lirait deux
    // points identiques.
    await expect(liste.getByText('connecté', { exact: true })).toBeVisible();
    await expect(liste.getByText('hors ligne', { exact: true }).first()).toBeVisible();
  });

  test('offre d’appeler et d’écrire à chacun', async ({ page }) => {
    const ligne = page.getByRole('listitem').filter({ hasText: 'Julie Tremblay' });

    await expect(ligne.getByRole('button', { name: /Appeler/ })).toBeVisible();
    await expect(ligne.getByRole('button', { name: /Écrire/ })).toBeVisible();
  });

  test('dit que rien n’est échangé en privé', async ({ page }) => {
    // Un échange privé entre l'usager et une seule infirmière soustrairait au reste de l'équipe
    // une information clinique : l'écran le dit plutôt que de le laisser deviner.
    await expect(page.getByText(/rien n'est échangé en privé/)).toBeVisible();
  });

  test('« Écrire » conduit à la zone de rédaction', async ({ page }) => {
    const ligne = page.getByRole('listitem').filter({ hasText: 'Julie Tremblay' });
    await ligne.getByRole('button', { name: /Écrire/ }).click();

    await expect(page.getByLabel('Nouveau message')).toBeFocused();
  });

  test('laisse appeler quelqu’un de hors ligne', async ({ page }) => {
    // L'appel sonne, et l'absence de réponse est consignée comme un appel manqué — signal utile.
    // Griser la personne priverait l'équipe de faire sonner un usager dont l'écran est en veille.
    await expect(page.getByRole('button', { name: 'Appel vidéo' })).toBeEnabled();
  });

  test('le dit quand personne n’est rattaché', async ({ page }) => {
    await simulerLApi(page, { correspondants: [] });
    await page.reload();

    await expect(page.getByText(/Personne n'est encore rattaché/)).toBeVisible();
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await expect(page.getByRole('list', { name: 'Personnes joignables' })).toBeVisible();

    await verifierLAccessibilite(page, 'Dossier — personnes joignables');
  });
});

test.describe('Ce que le pilote clinique peut, et ne peut pas', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires');
  });

  test('lit les échanges sans pouvoir y écrire', async ({ page }) => {
    // Le serveur refuse l'écriture à cette habilitation : offrir le bouton faisait rédiger un
    // message, puis découvrir « Accès refusé » à l'envoi — et apprenait à ignorer les erreurs.
    await expect(page.getByRole('region', { name: 'Messagerie' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Envoyer le message' })).toHaveCount(0);
    await expect(page.getByText(/non d'y écrire/)).toBeVisible();
  });

  test('ne se voit pas proposer d’appeler', async ({ page }) => {
    await expect(page.getByRole('button', { name: 'Appel vidéo' })).toHaveCount(0);
  });

  test('lit les interventions sans pouvoir en consigner', async ({ page }) => {
    const bloc = page.getByRole('region', { name: 'Interventions réalisées' });

    // Documenter un acte de soin est le fait de celui qui l'a posé : un pilote lit les notes pour
    // mesurer la charge de son service. Lui offrir le formulaire le faisait rédiger, puis lire
    // « Accès refusé » à l'enregistrement.
    await expect(bloc).toBeVisible();
    await expect(bloc.getByRole('button', { name: 'Consigner' })).toHaveCount(0);
    await expect(bloc.getByText(/non d'en consigner/)).toBeVisible();
  });

  test('ne propose pas de rectifier une note', async ({ page }) => {
    // Rectifier ajoute une note qui désigne la précédente : c'est un acte clinique de plus.
    await expect(page.getByRole('button', { name: /Rectifier/ })).toHaveCount(0);
  });

  test("respecte l'accessibilité WCAG 2.1 AA", async ({ page }) => {
    await expect(page.getByRole('region', { name: 'Messagerie' })).toBeVisible();

    await verifierLAccessibilite(page, 'Dossier — pilote clinique');
  });
});

test.describe("Ce que l'intervenante peut, et que le pilote ne peut pas", () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires');
  });

  test('consigne une intervention : brouillon enregistré, puis inscrit (Devis 4.5, ADR-0057)', async ({ page }) => {
    const ecritures: string[] = [];
    const inscriptions: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'PUT' && requete.url().includes('/brouillons/')) {
        ecritures.push(requete.postData() ?? '');
      }
      if (requete.method() === 'POST' && requete.url().endsWith('/inscription')) {
        inscriptions.push(requete.url());
      }
    });

    const bloc = page.getByRole('region', { name: 'Interventions réalisées' });
    await bloc.getByRole('combobox', { name: /^Nature/ }).selectOption({ index: 0 });
    await bloc.getByLabel('Ce qui a été fait').fill('Appel de suivi, tout va bien');
    await bloc.getByRole('button', { name: 'Inscrire la note' }).click();

    await expect.poll(() => inscriptions.length).toBeGreaterThan(0);
    // DYN-03 : la note référence la valeur du référentiel par son identifiant, jamais par un code.
    expect(JSON.parse(ecritures[ecritures.length - 1])).toMatchObject({
      type: '0000000a-0000-4000-8000-000000000001',
      texte: 'Appel de suivi, tout va bien',
    });
  });

  test('peut rectifier une note existante', async ({ page }) => {
    await expect(page.getByRole('button', { name: /Rectifier/ }).first()).toBeVisible();
  });

  test('rectifie une note avec un motif obligatoire, sans toucher à l’originale (Devis 4.6, 4.7)', async ({
    page,
  }) => {
    let corps: unknown = null;
    await page.route('**/api/interventions/*/rectification', async (route) => {
      corps = route.request().postDataJSON();
      await route.fulfill({ status: 201, json: { identifiant: 'n-2', message: 'Rectification consignée.' } });
    });
    const bloc = page.getByRole('region', { name: 'Interventions réalisées' });
    await bloc.getByRole('button', { name: /Rectifier/ }).first().click();

    const dialogue = page.getByRole('dialog', { name: 'Rectifier la note' });
    await expect(dialogue).toBeVisible();
    await expect(dialogue).toContainText('Appel de suivi hebdomadaire');
    const valider = dialogue.getByRole('button', { name: 'Rectifier', exact: true });
    const motif = dialogue.getByRole('textbox', { name: /Motif de la rectification \(obligatoire\)/ });
    await expect(motif).toHaveAttribute('required', '');

    await dialogue.getByRole('textbox', { name: 'Texte rectifié' }).fill('Appel de suivi : dyspnée signalée');
    await expect(valider).toBeDisabled();
    await verifierLAccessibilite(page, 'Dossier — rectification, motif manquant');

    await motif.fill('Symptôme omis à la saisie');
    await valider.click();

    await expect(dialogue).toBeHidden();
    expect(corps).toEqual({ resume: 'Appel de suivi : dyspnée signalée', motif: 'Symptôme omis à la saisie' });
  });

  test('une rectification dit son motif, ou qu’elle est antérieure à son exigence', async ({ page }) => {
    const NOTE = {
      identifiant: 'no000000-0000-4000-8000-000000000001',
      type: 'APPEL_TELEPHONIQUE',
      libelleType: 'Appel téléphonique',
      resume: 'Appel de suivi hebdomadaire',
      dureeMinutes: 12,
      alerteLiee: null,
      noteRectifiee: null,
      motifRectification: null,
      auteur: 'inf.tremblay',
      realiseeA: '2026-08-17T14:00:00Z',
      consigneeA: '2026-08-17T14:00:00Z',
      tardive: false,
      delaiDeConsignationMinutes: 0,
      motifDeCorrectionExige: true,
      addenda: [],
    };
    await simulerLApi(page, {
      notes: {
        elements: [
          { ...NOTE, identifiant: 'no-2', resume: 'Correction motivée', noteRectifiee: NOTE.identifiant,
            motifRectification: 'Symptôme omis à la saisie' },
          { ...NOTE, identifiant: 'no-3', resume: 'Correction ancienne', noteRectifiee: NOTE.identifiant },
          NOTE,
        ],
        numeroPage: 0,
        taillePage: 25,
        total: 3,
      },
    });
    await page.goto('/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires');

    const notes = page.getByRole('region', { name: 'Interventions réalisées' }).getByRole('listitem');
    await expect(notes.filter({ hasText: 'Correction motivée' })).toContainText('Motif : Symptôme omis à la saisie');
    await expect(notes.filter({ hasText: 'Correction ancienne' })).toContainText('Motif : non consigné (antérieur)');
    await expect(notes.filter({ hasText: 'Appel de suivi hebdomadaire' })).not.toContainText('Motif');
  });
});

test.describe('Quand la liaison média échoue', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires');
  });

  test('annule l’appel plutôt que de le laisser sonner dans le vide', async ({ page }) => {
    const fermetures: string[] = [];
    page.on('request', (requete) => {
      const chemin = new URL(requete.url()).pathname;
      if (requete.method() === 'POST' && /\/api\/appels\/[^/]+\/(annulation|sortie|fin)$/.test(chemin)) {
        fermetures.push(chemin.split('/').pop() ?? '');
      }
    });

    await page.getByRole('button', { name: 'Appel vidéo' }).click();

    // Sans cela, le serveur gardait un appel « ouvert » que personne ne rejoindrait : le
    // correspondant voyait une invitation sonner, puis un appel ni terminé ni manqué.
    await expect.poll(() => fermetures).toEqual(['annulation']);
  });

  test('dit ce qui a échoué, et non de vérifier son microphone', async ({ page }) => {
    await page.getByRole('button', { name: 'Appel vidéo' }).click();

    // Le serveur média est injoignable : envoyer l'usager régler son micro le met sur une fausse
    // piste, et un message unique pour toutes les causes revient à ne rien dire.
    await expect(page.getByText(/liaison avec le serveur d'appel/)).toBeVisible();
  });

  test('ne laisse pas croire que l’appel est en cours', async ({ page }) => {
    await page.getByRole('button', { name: 'Appel vidéo' }).click();
    await expect(page.getByText(/liaison avec le serveur d'appel/)).toBeVisible();

    await expect(page.getByRole('region', { name: 'Appel en cours' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Appel vidéo' })).toBeEnabled();
  });
});

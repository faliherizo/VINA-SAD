import { Page, expect, test } from '@playwright/test';

import { verifierAucunDebordement, verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';

/**
 * L'application de l'usager, couchée (Devis 23.6, WCAG 1.3.4, ADR-0085).
 *
 * <p>Elle était verrouillée en portrait. Elle accepte désormais les deux orientations, et ces essais
 * vérifient qu'en tournant l'appareil <strong>aucune fonction ne disparaît</strong> : les six
 * onglets restent présents, entiers dans la fenêtre et assez grands pour un doigt; chaque écran
 * s'ouvre, sans débordement ni chevauchement. Le portrait du téléphone sert de témoin.
 *
 * <p>Rendu web d'Expo, comme `mise-en-page-mobile.spec.ts` : la boîte de chaque élément y est
 * calculée par le même moteur de disposition (Yoga) que sur l'appareil. La démonstration sur
 * appareils réels reste à faire.
 */

const FORMATS = [
  { nom: 'téléphone portrait', largeur: 390, hauteur: 844, barre: 'bas' },
  { nom: 'téléphone paysage', largeur: 844, hauteur: 390, barre: 'cote' },
  { nom: 'petit téléphone paysage', largeur: 568, hauteur: 320, barre: 'cote' },
  { nom: 'tablette paysage', largeur: 1180, hauteur: 820, barre: 'bas' },
] as const;

/** Chaque onglet de l'usager, par le nom que le lecteur d'écran annonce, et le titre de son écran. */
const ONGLETS = [
  { nom: /Accueil/, titre: /Prochaine visite/ },
  { nom: /Mes mesures/, titre: /Bonjour/ },
  { nom: /Messages/, titre: /message/i },
  { nom: /Ma santé/, titre: /Ma santé/ },
  { nom: /Mes fiches et questionnaires/, titre: /Mes fiches et questionnaires/ },
  { nom: /Mon compte/, titre: /compte/i },
] as const;

const SESSION = {
  identifiant: '11111111-1111-4111-8111-111111111111',
  nomAffichage: 'Madame Tremblay',
  etablissement: 'SQ-CN',
  nomEtablissement: 'Capitale-Nationale',
  roles: ['ROLE_TS_USAGER'],
  motDePasseAChanger: false,
  jetonAntiRejeu: 'jeton-d-essai',
};

const SANTE = {
  problemes: [{ identifiant: 'p1', libelle: 'Insuffisance cardiaque', actif: true, constateA: '2026-03-02' }],
  allergies: {
    statut: { etat: 'CONNUES', libelle: 'Allergies connues', questionPosee: true },
    allergies: [
      { identifiant: 'a1', substance: 'Pénicilline', criticiteLibelle: 'Élevée', reaction: 'Urticaire', opposable: true, gravite: 4 },
    ],
  },
  medication: [{ identifiant: 'm1', denomination: 'Furosémide 40 mg', posologie: '1 fois par jour', voieLibelle: 'Orale', active: true }],
  consultations: [],
};

const DECISION = {
  sollicite: false,
  accorde: false,
  autoriseLeRedacteurDistant: false,
  redacteurConfigure: 'local',
  redacteurTransmetHorsDuParc: false,
  lectureActuellementPossible: false,
};

function reponsePour(url: string): unknown {
  if (url.includes('/api/navigation')) {
    return ['accueil', 'taches', 'questionnaires', 'messages', 'sante', 'fiches', 'compte']
      .map((chemin) => ({ chemin, module: 'simule' }));
  }
  if (url.includes('/prochaines-visites')) {
    return [{ identifiant: 'o-1', jour: '2026-11-24', vers: '09:00', dureeMinutes: 45, service: 'Soins infirmiers',
      mode: 'Visite à domicile', profession: 'Infirmière ou infirmier', deplacee: false, annulee: false }];
  }
  if (url.includes('/api/session')) return SESSION;
  if (url.includes('/messages')) return { elements: [], page: 0, taille: 50, total: 0 };
  if (url.includes('/rapport-de-sante')) return [];
  if (url.includes('/consentement-aide')) return DECISION;
  if (url.includes('/sante')) return SANTE;
  if (url.includes('/questions-de-recuperation')) return { definies: false, nombre: 0 };
  if (url.includes('/nouveautes')) return { version: { numero: '0.1.0', commit: 'abc1234', construiteLe: '2026-11-24T00:00:00Z' }, notes: [] };
  if (url.includes('/mon-compte')) {
    return {
      identifiant: 'louise.tremblay',
      nomAffichage: 'Madame Tremblay',
      etablissement: 'Capitale-Nationale',
      estUnUsager: true,
      estUnProfessionnel: false,
      roles: [{ code: 'ROLE_TS_USAGER', libelle: 'Usagère', portee: 'Votre propre dossier' }],
      equipes: [],
      accesAccordes: [],
    };
  }
  if (
    url.includes('/remises') || url.includes('/ouverts') || url.includes('mes-acces')
    || url.includes('/professions') || url.includes('/correspondants') || url.includes('/rappels')
  ) {
    return [];
  }
  if (url.includes('/profils/moi')) return {};
  return { usager: 'Tremblay, Louise', codeProtocole: 'MPOC', taches: [], dernieresMesures: [], toutEstFait: true, questionnaires: [] };
}

async function ouvrirLaSession(page: Page) {
  await page.route('**/api/**', async (route) => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify(reponsePour(route.request().url())),
    });
  });
  await page.goto('/');
  await page.getByLabel('Votre identifiant').fill('louise.tremblay');
  await page.getByLabel('Votre mot de passe').fill('Telesoin2026!');
  await page.getByRole('button', { name: 'Me connecter' }).click();
  await expect(page.getByRole('tablist')).toBeVisible({ timeout: 20_000 });
}

test.describe('Application mobile — orientation (23.6)', () => {
  for (const format of FORMATS) {
    test(`aucune fonction ne disparaît en « ${format.nom} » (${format.largeur} × ${format.hauteur})`, async ({ page }) => {
      await page.setViewportSize({ width: format.largeur, height: format.hauteur });
      await ouvrirLaSession(page);

      await expect(page.getByRole('tab')).toHaveCount(ONGLETS.length);

      // La barre suit l'orientation : en bas debout ou sur une tablette, à droite d'un téléphone couché.
      const barre = await page.getByRole('tablist').boundingBox();
      expect(barre, 'barre d’onglets').not.toBeNull();
      if (format.barre === 'cote') {
        expect(barre!.x, 'barre sur le côté droit').toBeGreaterThan(format.largeur / 2);
        expect(barre!.height, 'barre sur toute la hauteur').toBeGreaterThan(format.hauteur / 2);
      } else {
        expect(barre!.y + barre!.height, 'barre au bas').toBeGreaterThan(format.hauteur - 2);
        expect(barre!.width, 'barre sur toute la largeur').toBeGreaterThan(format.largeur / 2);
      }

      for (const onglet of ONGLETS) {
        const cible = page.getByRole('tab', { name: onglet.nom });
        await cible.scrollIntoViewIfNeeded();
        const boite = await cible.boundingBox();
        expect(boite, `${onglet.nom} présent`).not.toBeNull();
        // 44 px : l'application s'adresse d'abord à des personnes âgées.
        expect(boite!.width, `${onglet.nom} assez large`).toBeGreaterThanOrEqual(44);
        expect(boite!.height, `${onglet.nom} assez haut`).toBeGreaterThanOrEqual(44);
        expect(boite!.x + boite!.width, `${onglet.nom} dans la fenêtre`).toBeLessThanOrEqual(format.largeur + 1);

        await cible.click();
        await expect(page.getByRole('heading', { name: onglet.titre }).first()).toBeVisible({ timeout: 10_000 });

        const intitule = `Mobile — ${onglet.nom.source} — ${format.nom}`;
        await verifierAucunDebordement(page, intitule);
        await verifierAucunRecouvrementGeneral(page, intitule);
      }
    });
  }

  test('« Ma santé » se lit sur deux colonnes sur une tablette couchée, allergies en premier', async ({ page }) => {
    await page.setViewportSize({ width: 1180, height: 820 });
    await ouvrirLaSession(page);
    await page.getByRole('tab', { name: /Ma santé/ }).click();

    const allergies = await page.getByRole('heading', { name: 'Mes allergies' }).boundingBox();
    const problemes = await page.getByRole('heading', { name: 'Mes problèmes de santé suivis' }).boundingBox();
    expect(allergies && problemes, 'les deux sections').toBeTruthy();
    expect(Math.abs(allergies!.y - problemes!.y), 'côte à côte').toBeLessThanOrEqual(2);
    expect(allergies!.x, 'allergies à gauche').toBeLessThan(problemes!.x);
    await verifierAucunRecouvrementGeneral(page, 'Mobile — Ma santé — deux colonnes');
  });

  test('« Ma santé » reste sur une colonne sur un téléphone couché', async ({ page }) => {
    await page.setViewportSize({ width: 844, height: 390 });
    await ouvrirLaSession(page);
    await page.getByRole('tab', { name: /Ma santé/ }).click();

    const allergies = await page.getByRole('heading', { name: 'Mes allergies' }).boundingBox();
    const problemes = await page.getByRole('heading', { name: 'Mes problèmes de santé suivis' }).boundingBox();
    expect(problemes!.y, 'les problèmes sous les allergies').toBeGreaterThan(allergies!.y);
  });
});

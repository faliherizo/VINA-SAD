import { expect, Page, test } from '@playwright/test';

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
import gouvernance from './donnees/gouvernance-ia.json' with { type: 'json' };

const { scenario } = gouvernance;
const IA = 'Assistance par intelligence artificielle';

/**
 * FONC-S13 — gouvernance de l'IA (Contrat 10.26.02-04, ADR-0016).
 *
 * <p>Ce qui est éprouvé de bout en bout : l'exploitation inscrit l'autorisation écrite de l'organisme
 * avec ses rubriques a) à e), y consigne un retrait qui fait cesser l'usage, et ne peut activer l'IA
 * sans autorisation en vigueur; un établissement actif d'avant le registre est signalé, jamais présenté
 * comme autorisé; l'administration de l'établissement consulte le registre et les usages, sans action.
 * La garde elle-même (refus des cas d'utilisation) est éprouvée sur PostgreSQL
 * (GouvernanceIaSurPostgresTest).
 */
test.describe('FONC-S13 — gouvernance de l’IA', () => {
  async function ouvrirLePanneau(page: Page): Promise<void> {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    await page.getByRole('button', { name: `Modules — ${scenario.etablissement}` }).click();
    await expect(page.getByRole('heading', { name: 'Gouvernance de l\'IA (Contrat 10.26)' })).toBeVisible();
  }

  /** Saisit l'autorisation du scénario; « tiers » est remplaçable pour éprouver le refus du serveur. */
  async function saisir(page: Page, tiers: string = scenario.autorisation.tiers): Promise<void> {
    const { autorisation } = scenario;
    await page.getByRole('button', { name: 'Inscrire une autorisation' }).click();
    const dialogue = page.getByRole('dialog', { name: 'Inscrire une autorisation d\'utiliser l\'IA' });
    await dialogue.getByLabel('Référence de l\'écrit').fill(autorisation.reference);
    await dialogue.getByLabel('Date de l\'écrit').fill(autorisation.dateDeLEcrit);
    await dialogue.getByLabel('Valide à partir du').fill(autorisation.valideDu);
    await dialogue.getByLabel('a) Nature et finalités').fill(autorisation.natureEtFinalites);
    await dialogue.getByLabel('b) Types de données traitées').fill(autorisation.typesDeDonnees);
    await dialogue.getByLabel('Renseignements de santé').check();
    await dialogue.getByLabel('c) Mesures de sécurité').fill(autorisation.mesures);
    await dialogue.getByLabel('d) Fournisseurs').fill(tiers);
    await dialogue.getByLabel('e) Lieu d\'hébergement').fill(autorisation.lieuDeTraitement);
    await dialogue.getByRole('button', { name: 'Inscrire', exact: true }).click();
  }

  async function inscrire(page: Page): Promise<void> {
    await saisir(page);
    await expect(page.getByRole('dialog', { name: 'Inscrire une autorisation d\'utiliser l\'IA' })).toBeHidden();
  }

  test('continuité signalée, inscription, puis retrait : l’usage cesse et l’historique demeure', async ({ page }) => {
    // Parcours complet (inscription, retrait) avec un contrôle axe-core par état, sur un registre qui porte
    // désormais les fiches de chaque système (lot 15) : ≈ 55 s seul, au-delà de 60 s sous charge parallèle.
    test.slow();
    await ouvrirLePanneau(page);
    const panneau = page.locator('ts-autorisations-ia');
    await expect(panneau.getByText('Actif sans autorisation enregistrée.')).toBeVisible();
    await expect(panneau.getByText('Aucune autorisation inscrite.')).toBeVisible();
    // ADR-0020 : l'aide à l'interprétation par règles est décrite, et dite non-IA, plutôt que tue.
    // Les alertes de télésurveillance (lot 15) sont aussi des règles : la fiche visée est nommée.
    const interpretation = panneau.locator('li.usage').filter({
      has: page.getByRole('heading', { name: 'Aide à l\'interprétation clinique' }),
    });
    await expect(interpretation.getByText(/règles déterministes : pas un système d’IA au sens du contrat/)).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S13 — registre, actif sans autorisation enregistrée');

    // Des tiers « en blanc » passent le navigateur, pas le serveur : la rubrique en cause est nommée.
    await saisir(page, '   ');
    const dialogue = page.getByRole('dialog', { name: 'Inscrire une autorisation d\'utiliser l\'IA' });
    await verifierLAccessibilite(page, 'FONC-S13 — saisie d’une autorisation');
    await expect(page.getByText(/Rubrique manquante \(Contrat 10\.26\.02\) : d\) les tiers/)).toBeVisible();
    await expect(dialogue, 'la saisie reste ouverte après un refus').toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S13 — refus d’une rubrique manquante');
    await page.keyboard.press('Escape');

    await inscrire(page);
    await expect(page.getByText('Autorisation inscrite').first()).toBeVisible();
    await expect(panneau.getByText('IA autorisée.')).toBeVisible();
    await expect(panneau.getByText(scenario.autorisation.reference, { exact: true })).toBeVisible();

    // Retrait (10.26.03) : daté, sur l'écrit, et le module d'IA n'est plus offert.
    await panneau.getByRole('button', { name: `Restreindre ou retirer — ${scenario.autorisation.reference}` }).click();
    const decision = page.getByRole('dialog', { name: 'Restreindre ou retirer une autorisation' });
    await decision.getByLabel(/Retrait/).check();
    await decision.getByLabel('Référence de l\'écrit').fill(scenario.retrait.reference);
    await decision.getByLabel('Date de l\'écrit').fill(scenario.retrait.dateDeLEcrit);
    await decision.getByLabel('Motif communiqué par l’organisme').fill(scenario.retrait.motif);
    await verifierLAccessibilite(page, 'FONC-S13 — retrait d’une autorisation');
    await decision.getByRole('button', { name: 'Retirer l’autorisation' }).click();

    await expect(page.getByText('Autorisation retirée').first()).toBeVisible();
    await expect(panneau.getByText('Usage suspendu.')).toBeVisible();
    await expect(panneau.getByText('Retirée', { exact: true })).toBeVisible();
    await expect(panneau.getByText(scenario.retrait.motif)).toBeVisible();
    // La fiche du système porte aussi ce nom (lot 15) : le terme est lu dans l'autorisation retirée.
    await expect(panneau.locator('li.autorisation').getByText(scenario.autorisation.natureEtFinalites),
      'les termes accordés restent lisibles')
      .toBeVisible();
    const ligneIa = page.getByRole('list', { name: `Modules de ${scenario.etablissement}` })
      .getByRole('listitem').filter({ hasText: IA });
    await expect(ligneIa).toContainText('mais non offert : aucune autorisation d\'IA en vigueur');
    await verifierLAccessibilite(page, 'FONC-S13 — registre, usage suspendu');
  });

  test('activer l’IA est refusé sans autorisation en vigueur, accepté une fois inscrite', async ({ page }) => {
    await ouvrirLePanneau(page);
    await page.getByRole('button', { name: `Désactiver — ${IA}` }).click();
    await page.getByRole('dialog', { name: 'Désactiver un module' }).getByRole('button', { name: 'Désactiver', exact: true }).click();
    await expect(page.locator('ts-autorisations-ia').getByText('IA non autorisée.')).toBeVisible();

    await page.getByRole('button', { name: `Activer — ${IA}` }).click();
    await expect(page.getByText(scenario.refusActivation)).toBeVisible();
    await expect(page.getByRole('button', { name: `Activer — ${IA}` }), 'toujours inactif').toBeVisible();

    await inscrire(page);
    await page.getByRole('button', { name: `Activer — ${IA}` }).click();
    await expect(page.getByText(`« ${IA} » activé pour ${scenario.etablissement}.`)).toBeVisible();
    await expect(page.getByRole('button', { name: `Désactiver — ${IA}` })).toBeVisible();
  });

  test('l’administration consulte le registre et les usages, sans pouvoir rien y écrire', async ({ page }) => {
    const [autorisation] = gouvernance.etablissement.autorisations;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/parametres');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('button', { name: /Administration/ }).click();
    await navigation.getByRole('link', { name: /Gouvernance de l’IA/ }).click();
    await expect(page).toHaveURL(/\/gouvernance-ia$/);

    await expect(page.getByRole('heading', { name: 'Gouvernance de l\'IA', level: 1 })).toBeVisible();
    await expect(page.getByText('IA autorisée.')).toBeVisible();
    await expect(page.getByText(autorisation.reference, { exact: true })).toBeVisible();
    await expect(page.getByText(autorisation.conditionsEnVigueur.join(' · '))).toBeVisible();
    await expect(page.getByText(/Restriction\s+à partir du/)).toBeVisible();
    for (const usage of gouvernance.usages) {
      await expect(page.getByText(usage.finalite)).toBeVisible();
    }
    await expect(page.locator('section[aria-labelledby="titre-gouvernance"]').getByRole('button')).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-S13 — gouvernance de l’IA, établissement');
  });

  /*
   * Devis 20.3, 21.1-21.4 (ADR-0027) : la fiche de chaque système se lit, l'établissement retient le moteur
   * de l'aide à l'interprétation — motif exigé, choix daté et inscrit — et exporte l'inventaire.
   */
  async function ouvrirLaGouvernance(page: Page): Promise<void> {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/gouvernance-ia');
    await expect(page.getByRole('heading', { name: 'Moteurs retenus et inventaire', level: 2 })).toBeVisible();
  }

  test('fiches, puis choix du moteur : motif exigé, choix daté et inscrit au registre', async ({ page }) => {
    const { choixDeMoteur } = scenario;
    await ouvrirLaGouvernance(page);
    for (const usage of gouvernance.usages) {
      await expect(page.getByRole('heading', { name: usage.nom, level: 4 })).toBeVisible();
      await expect(page.getByText(usage.fiche.supervision)).toBeVisible();
    }
    await expect(page.getByText(/Fournisseur d'essai \(fictif\); Canada, Région d'essai \(fictive\)/)).toBeVisible();
    await expect(page.getByText('La plateforme n\'offre qu\'un moteur pour ce système : il n\'y a rien à choisir.'))
      .toHaveCount(3);
    await verifierLAccessibilite(page, 'Devis 21.2 — fiches et moteurs retenus');

    const formulaire = page.getByRole('form', { name: choixDeMoteur.nom });
    await formulaire.getByLabel('Moteur à retenir').selectOption(choixDeMoteur.moteur);
    await formulaire.getByLabel('Motif du choix').fill('   ');
    await formulaire.getByRole('button', { name: `Retenir ce moteur — ${choixDeMoteur.nom}` }).click();
    await expect(page.getByText(choixDeMoteur.motifManquant)).toBeVisible();
    await verifierLAccessibilite(page, 'Devis 20.3 — choix de moteur refusé, motif manquant');

    await formulaire.getByLabel('Motif du choix').fill(choixDeMoteur.motif);
    await formulaire.getByRole('button', { name: `Retenir ce moteur — ${choixDeMoteur.nom}` }).click();
    await expect(page.getByText('Moteur retenu', { exact: true }).first()).toBeVisible();
    await expect(page.getByText(`Moteur retenu aujourd'hui : ${choixDeMoteur.signature}.`)).toBeVisible();
    const historique = page.getByRole('list', { name: `Choix de moteur — ${choixDeMoteur.nom}` });
    await expect(historique).toContainText(choixDeMoteur.motif);
    await expect(historique).toContainText('retenu par administration');
    await verifierLAccessibilite(page, 'Devis 20.3 — moteur retenu et inscrit');
  });

  test('l’inventaire et les fiches s’exportent en fichier, et l’écran le dit', async ({ page }) => {
    await ouvrirLaGouvernance(page);
    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Exporter l\'inventaire et les fiches (JSON)' }).click();
    const fichier = await telechargement;
    expect(fichier.suggestedFilename()).toMatch(/^inventaire-ia-SQ-CN-\d{4}-\d{2}-\d{2}\.json$/);
    await expect(page.getByRole('status').filter({ hasText: 'Inventaire exporté' })).toBeVisible();
    await verifierLAccessibilite(page, 'Devis 21.1 — inventaire exporté');
  });

  /*
   * ADR-0020 : rédigée par un modèle, l'aide à l'interprétation suit l'autorisation de l'établissement.
   * Sans autorisation en vigueur, la demande quitte l'écran et la raison est dite; les lectures déjà
   * produites, elles, restent au dossier et à la file de revue (10.26.03 n'est pas rétroactif).
   */
  const MODELE_NON_AUTORISE = {
    usager: '11111111-1111-4111-8111-111111111111',
    sollicite: true,
    accorde: true,
    autoriseLeRedacteurDistant: true,
    decideA: '2026-07-20T12:00:00Z',
    recueilliPar: 'inf.tremblay',
    redacteurConfigure: 'Modèle d’essai (fournisseur ESSAI), consigne VINA TÉLÉSOIN v1',
    redacteurTransmetHorsDuParc: true,
    redacteurFondeSurUnModele: true,
    empechementDeLAutorisationIa: 'l’autorisation « ESSAI-2026-031 » a été retirée',
    lectureActuellementPossible: false,
  };

  test('un modèle sans autorisation : plus de demande, la raison dite, les lectures produites restent', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { consentementAide: MODELE_NON_AUTORISE });
    await page.goto('/usagers/11111111-1111-4111-8111-111111111111/sante');

    const panneau = page.getByRole('region', { name: 'Aide à l\'interprétation' });
    await expect(panneau.getByText(/Aucune nouvelle lecture ne peut être demandée/)).toBeVisible();
    await expect(panneau.getByText(/« ESSAI-2026-031 » a été retirée \(Contrat 10\.26\)/)).toBeVisible();
    await expect(panneau.getByText(/c'est l'établissement qui n'est\s+pas autorisé/)).toBeVisible();
    await expect(panneau.getByText(/modèle d'intelligence artificielle, soumis à l'autorisation/)).toBeVisible();
    await expect(panneau.getByRole('button', { name: /Demander une lecture/ })).toHaveCount(0);
    await expect(panneau.getByText(/Lecture produite par application de règles/), 'la lecture déjà produite reste')
      .toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S13 — aide à l’interprétation sans autorisation d’IA');

    await page.goto('/interpretations');
    await expect(page.getByRole('heading', { name: 'Lectures en attente de revue' })).toBeVisible();
    await expect(page.getByText(/Lecture produite par application de règles/), 'la revue humaine reste due')
      .toBeVisible();
  });

  test('l’usager ne peut plus demander de rapport, sans croire l’avoir refusé', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page, { consentementAide: MODELE_NON_AUTORISE });
    await page.goto('/mon-espace/11111111-1111-4111-8111-111111111111');

    await expect(page.getByText(/n'offre pas en ce moment les rapports rédigés par intelligence/)).toBeVisible();
    await expect(page.getByRole('button', { name: 'Demander un rapport de santé' })).toHaveCount(0);
    await expect(page.getByText(/Vous avez refusé/)).toHaveCount(0);
    await expect(page.getByText('Relu par inf.tremblay'), 'les rapports relus restent').toBeVisible();
    await verifierLAccessibilite(page, 'FONC-S13 — rapport de santé sans autorisation d’IA');
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`aide à l’interprétation non autorisée sans débordement ni recouvrement — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await seConnecter(page, 'intervenant');
      await simulerLApi(page, { consentementAide: MODELE_NON_AUTORISE });
      await page.goto('/usagers/11111111-1111-4111-8111-111111111111/sante');
      await expect(page.getByText(/Aucune nouvelle lecture ne peut être demandée/)).toBeVisible();

      const ecran = `aide à l’interprétation non autorisée à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }

  for (const compte of ['intervenant', 'usager'] as const) {
    test(`reste fermé à « ${compte} »`, async ({ page }) => {
      await seConnecter(page, compte);
      await simulerLApi(page);
      await page.goto('/gouvernance-ia');
      await expect(page).not.toHaveURL(/\/gouvernance-ia/);
    });
  }

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`registre sans débordement ni recouvrement — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/gouvernance-ia');
      await expect(page.getByText('IA autorisée.')).toBeVisible();

      const ecran = `gouvernance de l’IA à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});

import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/entra-id-ecrans.json' with { type: 'json' };
import donneesRoles from '../exigences/donnees/roles.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-629 (ADR-0249; devis 18.1, 18.8, 18.12) — les écrans de l'intégration Entra ID, sur l'API simulée : préremplissage
 * à partir du Tenant ID, authentification du client par certificat, essai de connexion réussi et échoué, avertissement
 * d'un certificat proche de l'échéance, correspondance des groupes vers un rôle, et propositions confirmées ou
 * refusées. Cas : `entra-id-ecrans.cas.md`; données : `e2e/donnees/entra-id-ecrans.json`.
 *
 * <p>Le parcours de connexion lui-même, contre le simulateur Entra (jetons v2.0), est éprouvé côté serveur; ces
 * scénarios établissent ce que voient l'exploitant et l'administration, contrôlés dans chaque état.
 */
const LARGEURS = [360, 390, 768, 1280, 1680] as const;

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

/** Écran du personnel : axe-core, puis aucun débordement ni recouvrement et des cibles de 24 px, à chaque largeur. */
async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const largeur of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: 900 });
    await verifierAucunDebordement(page, `${ecran} — ${largeur} px`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${largeur} px`);
    await verifierLesCibles(page, `${ecran} — ${largeur} px`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 900 });
}

test.describe('Entra ID — écrans du fournisseur et des groupes (US-629)', () => {
  test('EI-01 à EI-05 — préremplissage, certificat, essais échoué et réussi', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    await page.getByRole('button', { name: new RegExp(`^Identités — ${donnees.etablissement}`) }).click();
    const panneau = page.locator('#panneau-identites');
    await expect(panneau).toContainText('Aucun fournisseur');
    await expect(panneau.getByRole('button', { name: 'Essayer la connexion' })).toHaveCount(0);

    // EI-01 : un Tenant ID mal formé est refusé près du champ, avec un message qui dit quoi saisir.
    await panneau.getByLabel('Identifiant du locataire Entra ID (Tenant ID)').fill(donnees.locataireInvalide);
    await panneau.getByRole('button', { name: 'Préremplir', exact: true }).click();
    await expect(panneau.getByRole('alert').filter({ hasText: 'GUID' })).toBeVisible();
    await expect(panneau.getByLabel('Identifiant du locataire Entra ID (Tenant ID)')).toHaveAttribute('aria-invalid', 'true');
    await verifierLEtat(page, 'Identités — Tenant ID invalide');

    // EI-02 : un fournisseur déclaré par secret, avec un locataire attendu qui ne concorde pas avec l'émetteur.
    await panneau.getByLabel('Libellé du bouton de connexion').fill('Entra ID du CIUSSS');
    await panneau.getByLabel('Émetteur (issuer)').fill(`https://login.microsoftonline.com/${donnees.autreLocataire}/v2.0`);
    await panneau.getByLabel('Identifiant du client').fill(donnees.identifiantClient);
    await panneau.getByLabel('Référence du secret').fill('env:OIDC_SQ_CN');
    await panneau.getByLabel('Locataire attendu (tid)').fill(donnees.locataire);
    await panneau.getByRole('button', { name: 'Enregistrer le fournisseur' }).click();
    await expect(panneau).toContainText('fourni au serveur');
    await panneau.getByRole('button', { name: 'Essayer la connexion' }).click();
    const echec = panneau.locator('.essai');
    await expect(echec).toHaveAttribute('role', 'alert');
    await expect(echec).toContainText('Essai échoué');
    await expect(echec).toContainText('Échec — Le locataire déclaré concorde avec l’émetteur');
    await verifierLEtat(page, 'Identités — essai échoué (locataire)');

    // EI-03 : le préremplissage Entra ID construit l'émetteur v2.0 et choisit le certificat.
    await panneau.getByLabel('Identifiant du locataire Entra ID (Tenant ID)').fill(donnees.locataire);
    await panneau.getByRole('button', { name: 'Préremplir', exact: true }).click();
    await expect(panneau.getByLabel('Émetteur (issuer)')).toHaveValue(`https://login.microsoftonline.com/${donnees.locataire}/v2.0`);
    await expect(panneau.getByLabel('Certificat (private_key_jwt), recommandé')).toBeChecked();
    await expect(panneau.getByLabel('Libellé du bouton de connexion')).toHaveValue('Entra ID du CIUSSS');
    await panneau.getByLabel('Référence du certificat').fill(donnees.referenceDuCertificat);
    await panneau.getByLabel('Approbation de l\'organisme').fill(donnees.approbation);
    await panneau.getByLabel(/Lire les groupes du jeton/).check();
    await panneau.getByRole('button', { name: 'Enregistrer le fournisseur' }).click();

    // EI-04 : le certificat proche de l'échéance est annoncé, et l'essai le signale.
    await expect(panneau.getByRole('alert').filter({ hasText: 'À renouveler' })).toBeVisible();
    await panneau.getByRole('button', { name: 'Essayer la connexion' }).click();
    await expect(echec).toContainText('Échec — Certificat valable plus de 30 jours');
    await expect(echec).toContainText('Réussite — Le locataire déclaré concorde avec l’émetteur');
    await verifierLEtat(page, 'Identités — certificat à renouveler');

    // EI-05 : par secret partagé, le locataire concordant, l'essai réussit et s'annonce comme un statut.
    await panneau.getByLabel('Secret partagé (client_secret_post)').check();
    await panneau.getByLabel('Référence du secret').fill('env:OIDC_SQ_CN');
    await panneau.getByRole('button', { name: 'Enregistrer le fournisseur' }).click();
    await panneau.getByRole('button', { name: 'Essayer la connexion' }).click();
    const reussite = panneau.locator('.essai');
    await expect(reussite).toHaveAttribute('role', 'status');
    await expect(reussite).toContainText('Essai réussi');
    await expect(reussite).toContainText(`Clés de signature publiées (${donnees.clefsPubliees})`);
    await verifierLEtat(page, 'Identités — essai réussi');
  });

  test('EI-06 à EI-09 — correspondance d’un groupe vers un rôle, propositions confirmée et refusée', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    // Un rôle personnalisé, que seul un groupe peut proposer (les rôles de départ s'attribuent avec le compte).
    await page.route('**/api/administration/roles', async (route) => {
      await route.fulfill({ json: [...donneesRoles.roles, donnees.rolePersonnalise] });
    });
    await page.goto('/roles');
    const section = page.getByRole('region', { name: 'Groupes du fournisseur d’identités' });
    await expect(section).toBeVisible();
    await expect(section).toContainText('Aucune correspondance déclarée.');
    await expect(section.getByRole('cell', { name: 'inf.tremblay', exact: true })).toBeVisible();
    await verifierLEtat(page, 'Rôles — propositions en attente');

    // EI-06 : déclaration incomplète, refusée près du formulaire.
    await section.getByRole('button', { name: 'Déclarer la correspondance' }).click();
    await expect(section.getByRole('alert')).toContainText('Saisissez l’identifiant du groupe');
    await verifierLEtat(page, 'Rôles — correspondance incomplète');

    // EI-07 : le groupe propose le rôle personnalisé.
    await section.getByLabel('Groupe (identifiant d’objet)').fill(donnees.groupe.identifiant);
    await section.getByLabel('Nom du groupe').fill(donnees.groupe.libelle);
    await section.getByLabel('Rôle proposé').selectOption(donnees.rolePersonnalise.id);
    await section.getByRole('button', { name: 'Déclarer la correspondance' }).click();
    await expect(section.getByRole('cell', { name: donnees.groupe.libelle, exact: true })).toBeVisible();
    await verifierLEtat(page, 'Rôles — correspondance déclarée');

    // EI-08 : confirmer une proposition, puis refuser l'autre; chaque bouton nomme le compte et le rôle.
    const role = donnees.rolePersonnalise.libelle;
    await section.getByRole('button', { name: `Confirmer le rôle ${role} pour inf.tremblay` }).click();
    await expect(section.getByRole('cell', { name: 'inf.tremblay', exact: true })).toHaveCount(0);
    await section.getByRole('button', { name: `Refuser le rôle ${role} pour inf.cote` }).click();
    await expect(section).toContainText('Aucune proposition en attente.');

    // EI-09 : retirer la correspondance.
    await section.getByRole('button', { name: `Retirer la correspondance du groupe ${donnees.groupe.libelle} vers ${role}` }).click();
    await expect(section).toContainText('Aucune correspondance déclarée.');
    await verifierLEtat(page, 'Rôles — groupes vides');
  });

  test('EI-10 à EI-12 — liaison Entra ID préparée pour un compte : format refusé, identité déjà liée, attente, révocation', async ({
    page,
  }) => {
    const liaison = donnees.liaisonPreparee;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/administration');
    await page.getByRole('button', { name: `Liaison Entra ID — ${liaison.compte}` }).click();
    const dialogue = page.getByRole('dialog', { name: 'Préparer la liaison Entra ID' });
    await expect(dialogue).toBeVisible();
    const champ = dialogue.getByLabel('Identifiant d’objet (Object ID)');
    await expect(champ).toBeVisible();
    await expect(dialogue).toContainText('ID d’objet');
    await verifierLEtat(page, 'Comptes — préparation de la liaison Entra ID ouverte');

    // EI-10 : un identifiant qui n'est pas un GUID est refusé près du champ, qui garde le focus.
    await champ.fill(liaison.objetInvalide);
    await dialogue.getByRole('button', { name: 'Préparer la liaison' }).click();
    await expect(dialogue.getByRole('alert')).toContainText('doit être un GUID');
    await expect(champ).toHaveAttribute('aria-invalid', 'true');
    await expect(champ).toBeFocused();
    await verifierLEtat(page, 'Comptes — identifiant d’objet mal formé');

    // EI-11 : une identité qui ouvre déjà un autre compte est refusée par le serveur, motif affiché près du champ.
    await champ.fill(liaison.objetDejaLie);
    await dialogue.getByRole('button', { name: 'Préparer la liaison' }).click();
    await expect(dialogue.getByRole('alert')).toContainText('ouvre déjà un autre compte');
    await verifierLEtat(page, 'Comptes — identité déjà liée ailleurs');

    // EI-12 : préparée, la liaison attend avec son échéance; le compte est signalé; elle se révoque.
    await champ.fill(liaison.objet);
    await dialogue.getByRole('button', { name: 'Préparer la liaison' }).click();
    await expect(dialogue).toContainText('Liaison en attente de la première connexion');
    await expect(dialogue).toContainText(liaison.objet);
    await expect(dialogue).toContainText('Expire le');
    await verifierLEtat(page, 'Comptes — liaison Entra ID en attente');
    await dialogue.getByRole('button', { name: 'Révoquer la liaison préparée' }).click();
    await expect(dialogue.getByLabel('Identifiant d’objet (Object ID)')).toBeVisible();
    await dialogue.getByRole('button', { name: 'Fermer', exact: true }).click();
    await expect(dialogue).toBeHidden();
    await expect(page.getByRole('button', { name: `Liaison Entra ID — ${liaison.compte}` })).toBeFocused();
  });

  test('EI-12 (suite) — le compte dont la liaison attend est signalé dans la liste', async ({ page }) => {
    const liaison = donnees.liaisonPreparee;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.route('**/api/administration/comptes/liaisons-preparees', async (route) => {
      await route.fulfill({ json: [{ compte: liaison.compte, objet: liaison.objet, sujet: null,
        prepareePar: liaison.prepareePar, prepareeLe: liaison.prepareeLe, expireLe: liaison.expireLe }] });
    });
    await page.goto('/administration');
    await expect(page.getByRole('row', { name: new RegExp(liaison.compte) })).toContainText('Liaison Entra ID en attente');
    await verifierLEtat(page, 'Comptes — compte signalé, liaison en attente');
  });
});

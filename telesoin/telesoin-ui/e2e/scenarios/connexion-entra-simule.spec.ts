import { APIRequestContext, expect, Page, test } from '@playwright/test';

import donnees from '../donnees/connexion-entra-simule.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Connexion institutionnelle de bout en bout contre le VINA Annuaire simulé, à la forme d'Entra ID v2.0 (US-629,
 * ADR-0249) — CE N'EST PAS ENTRA ID. Client authentifié par certificat (private_key_jwt), tid vérifié, groupes lus avec
 * l'approbation de l'organisme et proposés en rôles à la première connexion. Cas : `connexion-entra-simule.cas.md`.
 *
 * <p>Ignoré par défaut : il exige le simulateur (`docker compose up -d annuaire-vina-entra`) et l'API sur le poste,
 * démarrée avec l'adresse de retour et `TELESOIN_OIDC_ENTRA_SIMULE_CERT`. `E2E_FEDERATION_ENTRA_SIMULE=1` l'active.
 */
const ACTIF = process.env['E2E_FEDERATION_ENTRA_SIMULE'] === '1';
const API = (process.env['E2E_API'] ?? 'http://localhost:8080').replace(/\/+$/, '');
const LARGEURS = [390, 768, 1280, 1680] as const;
const { etablissement } = donnees;
const EXPLOITATION = {
  'X-Telesoin-Utilisateur': 'exploitation',
  'X-Telesoin-Etablissement': etablissement.code,
  'X-Telesoin-Roles': 'ROLE_TS_SUPER_ADMIN',
};
const ADMINISTRATION = {
  'X-Telesoin-Utilisateur': donnees.administration.utilisateur,
  'X-Telesoin-Etablissement': donnees.administration.etablissement,
  'X-Telesoin-Roles': 'ROLE_TS_ADMINISTRATION',
};

interface VueRole {
  readonly id: string;
  readonly code: string;
}
interface VueCorrespondance {
  readonly id: string;
  readonly groupe: string;
}
interface VueProposition {
  readonly id: string;
  readonly compte: string;
  readonly role: string;
  readonly groupe: string;
}

test.describe('Connexion institutionnelle contre le VINA Annuaire simulé (forme Entra ID v2.0)', () => {
  test.skip(!ACTIF, 'E2E_FEDERATION_ENTRA_SIMULE=1, le simulateur et l’API sur le poste sont requis (voir le cas .md).');
  test.describe.configure({ mode: 'serial' });

  let correspondance: string | undefined;

  /** ES-01 : l'exploitation déclare le fournisseur, par certificat, locataire et groupes compris (ou le retire). */
  async function declarer(requete: APIRequestContext, active: boolean, cible = etablissement): Promise<void> {
    const reponse = await requete.put(`${API}/api/exploitation/etablissements/${cible.code}/federation`, {
      headers: EXPLOITATION,
      data: {
        libelle: cible.libelle,
        emetteur: `${donnees.fournisseur}/${donnees.locataire}/v2.0`,
        identifiantClient: etablissement.identifiantClient,
        referenceDuSecret: etablissement.referenceDuSecret,
        methodeDuClient: etablissement.methodeDuClient,
        locataire: donnees.locataire,
        lireLesGroupes: cible === etablissement,
        revendicationDIdentifiant: 'preferred_username',
        portees: [],
        approbationDesAttributs: etablissement.approbationDesAttributs,
        mfaExigeeDuFournisseur: false,
        active,
      },
    });
    expect(reponse.status(), await reponse.text()).toBe(200);
  }

  /** ES-03 : un rôle personnalisé, et la correspondance du groupe de l'annuaire vers lui. */
  async function correspondre(requete: APIRequestContext): Promise<void> {
    const roles: VueRole[] = await (await requete.get(`${API}/api/administration/roles`, { headers: ADMINISTRATION })).json();
    let role = roles.find((candidat) => candidat.code === donnees.role.code);
    if (!role) {
      const permissions: string[] = await (
        await requete.get(`${API}/api/administration/roles/permissions`, { headers: ADMINISTRATION })
      ).json();
      const creation = await requete.post(`${API}/api/administration/roles`, {
        headers: ADMINISTRATION,
        data: { code: donnees.role.code, libelle: donnees.role.libelle, permissions: permissions.slice(0, 1) },
      });
      expect(creation.status(), await creation.text()).toBe(201);
      role = (await creation.json()) as VueRole;
    }
    const existantes: VueCorrespondance[] = await (
      await requete.get(`${API}/api/administration/roles/groupes-du-fournisseur`, { headers: ADMINISTRATION })
    ).json();
    if (existantes.some((c) => c.groupe === donnees.groupe.id)) {
      return;
    }
    const reponse = await requete.post(`${API}/api/administration/roles/groupes-du-fournisseur`, {
      headers: ADMINISTRATION,
      data: { groupe: donnees.groupe.id, libelleDuGroupe: donnees.groupe.libelle, role: role.id },
    });
    expect(reponse.status(), await reponse.text()).toBe(201);
    correspondance = ((await reponse.json()) as VueCorrespondance).id;
  }

  test.beforeAll(async ({ playwright }) => {
    const requete = await playwright.request.newContext();
    await declarer(requete, true);
    await correspondre(requete);
    await requete.dispose();
  });

  test.afterAll(async ({ playwright }) => {
    const requete = await playwright.request.newContext();
    if (correspondance) {
      await requete.post(`${API}/api/administration/roles/groupes-du-fournisseur/${correspondance}/retrait`, {
        headers: ADMINISTRATION,
      });
    }
    await declarer(requete, false);
    await requete.dispose();
  });

  /** Ce que fait la personne : le bouton de son établissement, puis son compte sur la page du simulateur. */
  async function parLeSimulateur(page: Page, nom: string, utilisateur: string, verifier = false,
                                 libelle = etablissement.libelle): Promise<void> {
    await page.goto('/connexion');
    await page.getByRole('button', { name: `Se connecter avec ${libelle}` }).click();
    await page.waitForURL((adresse) => adresse.origin === donnees.fournisseur);
    // Le simulateur se dit simulateur : jamais présenté comme Entra ID.
    await expect(page.getByText('Ce n’est pas Microsoft Entra ID', { exact: false })).toBeVisible();
    if (verifier) {
      for (const largeur of LARGEURS) {
        await page.setViewportSize({ width: largeur, height: 900 });
        const ecran = `page du simulateur (${largeur} px)`;
        await verifierAucunDebordement(page, ecran);
        await verifierAucunRecouvrementGeneral(page, ecran);
        await verifierLesCibles(page, ecran, 44);
        await verifierLAccessibilite(page, ecran);
      }
      await page.setViewportSize({ width: 1280, height: 900 });
    }
    await page.getByLabel(`${nom} (${utilisateur})`).check();
    await page.getByRole('button', { name: 'Continuer' }).click();
  }

  test('ES-02 — l’essai de connexion de l’écran du fournisseur réussit : découverte, clefs, certificat, locataire', async ({
    request,
  }) => {
    const reponse = await request.get(`${API}/api/exploitation/etablissements/${etablissement.code}/federation/essai`, {
      headers: EXPLOITATION,
    });
    expect(reponse.status(), await reponse.text()).toBe(200);
    const essai = await reponse.json();
    expect(essai.etablissement).toBe(etablissement.code);
    expect(essai.verifications.filter((v: { reussie: boolean }) => !v.reussie)).toEqual([]);
    expect(essai.reussi).toBe(true);
  });

  test('ES-04 et ES-05 — connecté par certificat, rôles du compte Télésoin seulement; rôle proposé à confirmer', async ({
    page,
    request,
  }) => {
    const { rattache } = donnees;
    await parLeSimulateur(page, rattache.nom, rattache.utilisateur, true);
    await expect(page).toHaveURL(/\/(accueil|tableau-bord)/);

    const vue = await (await page.request.get('/api/session')).json();
    expect(vue.identifiant).toBe(rattache.utilisateur);
    expect(vue.etablissementFederation).toBe(etablissement.code);
    // Les groupes du jeton n'accordent rien par eux-mêmes : ils proposent, l'administration confirme.
    expect(vue.roles).toEqual(rattache.rolesAttendus);
    await verifierLAccessibilite(page, 'accueil après connexion par le simulateur');

    const propositions: VueProposition[] = await (
      await request.get(`${API}/api/administration/roles/propositions`, { headers: ADMINISTRATION })
    ).json();
    const proposee = propositions.find((p) => p.compte === rattache.utilisateur && p.groupe === donnees.groupe.id);
    test.skip(
      !proposee,
      'Aucune proposition en attente : la liaison de inf.tremblay date d’une exécution précédente (la proposition ne naît qu’à la première connexion).',
    );
    const refus = await request.post(`${API}/api/administration/roles/propositions/${proposee!.id}/refus`, {
      headers: ADMINISTRATION,
    });
    expect(refus.status(), await refus.text()).toBe(204);
  });

  test('ES-06 — un jeton dont le tid n’est pas celui du locataire déclaré est refusé', async ({ page }) => {
    const { autreLocataire } = donnees;
    await parLeSimulateur(page, autreLocataire.nom, autreLocataire.utilisateur);
    await expect(page).toHaveURL(/\/connexion\?federation=refus/);
    await expect(page.getByRole('alert')).toContainText('n’a pas abouti');
    expect((await page.request.get('/api/session')).status()).toBe(401);
    await verifierLAccessibilite(page, 'connexion refusée (autre locataire)');
  });

  test('ES-07 — une personne de l’annuaire sans compte Télésoin est refusée, et aucun compte n’est créé', async ({
    page,
  }) => {
    const { nonRattache } = donnees;
    await parLeSimulateur(page, nonRattache.nom, nonRattache.utilisateur);
    await expect(page).toHaveURL(/\/connexion\?federation=refus/);
    await expect(page.getByRole('alert')).toContainText('Réessayez');
    expect((await page.request.get('/api/session')).status()).toBe(401);
  });

  test.describe('ES-08 — une personne de deux établissements du même locataire (ADR-0261)', () => {
    const second = donnees.secondEtablissement;
    const cible = { ...etablissement, code: second.code, libelle: second.libelle };
    const ADMINISTRATION_AT = {
      'X-Telesoin-Utilisateur': second.administration,
      'X-Telesoin-Etablissement': second.code,
      'X-Telesoin-Roles': 'ROLE_TS_ADMINISTRATION',
    };

    /** SQ-AT déclare le même émetteur; son administration ouvre le compte de la personne et prépare sa liaison. */
    test.beforeAll(async ({ playwright }) => {
      const requete = await playwright.request.newContext();
      await declarer(requete, true, cible);
      const comptes: { identifiant: string }[] = await (
        await requete.get(`${API}/api/administration/comptes`, { headers: ADMINISTRATION_AT })
      ).json();
      if (!comptes.some((compte) => compte.identifiant === second.compte)) {
        const creation = await requete.post(`${API}/api/administration/comptes`, {
          headers: ADMINISTRATION_AT,
          data: { identifiant: second.compte, nomAffichage: second.nomAffichage, roles: second.roles,
            motDePasseInitial: second.motDePasseInitial },
        });
        expect(creation.status(), await creation.text()).toBe(201);
      }
      const adresse = `${API}/api/administration/comptes/${second.compte}`;
      const etat = await (await requete.get(`${adresse}/liaison-institutionnelle`, { headers: ADMINISTRATION_AT })).json();
      // Une exécution précédente a pu consommer la liaison : le compte est alors déjà lié, il n'y a rien à préparer.
      if (!etat.liee && !etat.preparee) {
        const preparation = await requete.post(`${adresse}/liaison-preparee`, {
          headers: ADMINISTRATION_AT,
          data: { objet: second.objet.toUpperCase(), sujet: null },
        });
        expect(preparation.status(), await preparation.text()).toBe(201);
      }
      await requete.dispose();
    });

    test.afterAll(async ({ playwright }) => {
      const requete = await playwright.request.newContext();
      await declarer(requete, false, cible);
      await requete.dispose();
    });

    test('liée à SQ-CN par son UPN, puis à SQ-AT par la liaison préparée sur son oid : un seul sujet, deux comptes', async ({
      page,
      request,
    }) => {
      const { rattache } = donnees;
      await parLeSimulateur(page, rattache.nom, rattache.utilisateur);
      await expect(page).toHaveURL(/\/(accueil|tableau-bord)/);
      const premiere = await (await page.request.get('/api/session')).json();
      expect(premiere.identifiant).toBe(rattache.utilisateur);
      expect(premiere.etablissementFederation).toBe(etablissement.code);

      await page.context().clearCookies();
      await parLeSimulateur(page, rattache.nom, rattache.utilisateur, false, second.libelle);
      await expect(page).toHaveURL(/\/(accueil|tableau-bord)/);
      const seconde = await (await page.request.get('/api/session')).json();
      expect(seconde.identifiant).toBe(second.compte);
      expect(seconde.etablissementFederation).toBe(second.code);
      expect(seconde.roles).toEqual(second.roles);
      await verifierLAccessibilite(page, 'accueil après connexion au second établissement');

      const etat = await (
        await request.get(`${API}/api/administration/comptes/${second.compte}/liaison-institutionnelle`, {
          headers: ADMINISTRATION_AT,
        })
      ).json();
      expect(etat.liee).toBe(true);
      expect(etat.preparee).toBeNull();
    });
  });
});

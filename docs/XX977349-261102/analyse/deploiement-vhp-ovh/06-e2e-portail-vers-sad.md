# 06 — Essai de bout en bout : portail VHP → module SAD (Télésoin)

C'est le critère d'acceptation d'US-639. On le joue après les vagues 1, 2 et 4, contre OVH (https), et filmé comme
les campagnes OVH de Télésoin.

- **Où** : `telesoin/telesoin-ui/e2e/vhp/portail-vers-sad.spec.ts`. Ce fichier est à écrire au moment de la vague 4 ;
  il ne l'est pas ici.
- **Outils** : `@playwright/test`, et les aides `@vhp/e2e` (`verifierAccessibilite`, `verifierMiseEnPage`,
  `LARGEURS`), ou leurs équivalents Télésoin s'il n'est pas possible d'importer le paquet.

## Données et secrets

Tout est lu dans l'environnement ; aucune valeur n'est versionnée.

| Variable | Source |
|---|---|
| `VHP_PORTAIL_URL` | `https://cisss-demo.demo.sante.vinaitsolution.com` |
| `VHP_UTILISATEUR`, `VHP_MOT_DE_PASSE`, `VHP_GRAINE_TOTP` | `~/vhp/keycloak/comptes-de-demonstration.env`, sur l'hôte, transmis à l'exécuteur e2e par le même canal que les comptes Télésoin (ADR-0235) |
| `TELESOIN_URL` | `https://telesoin.vinaitsolution.com` |

## Plan du spec

```ts
// Esquisse : noms et étapes, pas une implémentation.
test.describe('US-639 — du portail VHP au module SAD', () => {
  test('connexion au portail, tuile SAD, ouverture de Télésoin sans nouvelle saisie', async ({ page, request }) => {
    // 1. Départ de connexion par le BFF du portail
    await page.goto(`${VHP_PORTAIL_URL}/bff/connexion/demarrer/vhp`);
    await expect(page).toHaveURL(/id\.vinasign\.vinaitsolution\.com\/realms\/vhp\//);

    // 2. Keycloak, royaume vhp : identifiant, mot de passe, puis code TOTP calculé depuis la graine (otplib)
    //    → retour sur /bff/connexion/rappel, puis sur le portail.
    //    Contrôle : axe sans violation sur la page de connexion Keycloak (thème vhp ou keycloak.v2).

    // 3. Session établie : GET /bff/utilisateur → 200, tenant = cisss-demo
    // 4. Modules de la personne : GET /bff/api/v1/moi/modules → contient { code: 'SAD', url: '/sad/' }
    //    (une fois B-03 levé : la tuile SAD est visible dans <vhp-grille-modules> et accessible au clavier)

    // 5. Ouverture du module : page.goto(`${VHP_PORTAIL_URL}/sad/`)
    //    → 302 vers TELESOIN_URL (phase A), puis bouton « Se connecter avec VHP » (fournisseur de l'établissement)
    //    → Keycloak NE redemande PAS le mot de passe (session SSO du royaume vhp)
    //    → arrivée sur l'accueil Télésoin, établissement de démonstration, nom de la personne affiché.

    // 6. Accessibilité et mise en page sur l'accueil Télésoin : axe sans violation ; 360, 390, 768, 1280 et 1680 px ;
    //    aucun débordement, aucun chevauchement, cibles ≥ 44 px.
  });

  test('module SAD désactivé pour le tenant : Télésoin refuse, sans fuite', async ({ page }) => {
    // Préparation : activation SAD retirée par la console (superadmin, MFA), puis rétablie en fin d'essai.
    // Attendu : tuile absente de moi/modules ; accès direct par la fédération VHP → message d'accès refusé,
    // qui dit quoi faire (contacter l'administrateur du tenant), et aucun dossier lisible.
  });

  test('jeton sans MFA refusé (amr sans « mfa »)', async () => {
    // Ne se joue qu'avec un compte de démonstration dépourvu de facteur ; sans ce compte, l'essai est marqué ignoré
    // et signalé. Attendu : refus côté Télésoin (mfaExigeeDuFournisseur), message d'erreur explicite.
  });

  test('relais interne de plateforme-api fermé à l\'Internet', async ({ request }) => {
    // GET https://plateforme-api.demo.sante.vinaitsolution.com/api/v1/service/locataires/actifs → 403 (V-01).
  });
});
```

## Ce que l'essai prouve, et ce qu'il ne prouve pas

**Il prouve :**

- le royaume `vhp` et le MFA ;
- le BFF du portail (private_key_jwt, sessions Redis) ;
- plateforme-api (contexte, activations, manifeste SAD publié par Télésoin) ;
- la convention de tuile `/<module>/` ;
- le SSO entre le portail et Télésoin ;
- le refus par défaut quand le module est inactif.

**Il ne prouve pas :**

- l'interface du portail, tant que B-03 n'est pas levé ;
- les modules PCI, GePS et VinaMedic au-delà de leur redirection (B-08) ;
- les flux HL7 (vague 3d) ni les documents (vague 3c).

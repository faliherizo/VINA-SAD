# Cas e2e — connexion institutionnelle contre le VINA Annuaire simulé, à la forme d'Entra ID v2.0 (US-629, ADR-0249)

- **Spécification** : `e2e/scenarios/connexion-entra-simule.spec.ts` (projet `chrome`), **ignorée** sauf si
  `E2E_FEDERATION_ENTRA_SIMULE=1`.
- **Données** : `e2e/donnees/connexion-entra-simule.json` (valeurs fictives, non confidentielles).
- **Fournisseur** : `bac-a-sable/entra-simule` (service `annuaire-vina-entra` de `bac-a-sable/docker-compose.yml`) —
  **ce n'est pas Entra ID** : simulateur VINA qui reproduit les chemins v2.0, `private_key_jwt`, `tid`, `oid`, `groups`.
- **Essai Entra ID réel** : `connexion-entra-reelle.spec.ts`, ⛔ en attente du locataire de l'organisme.
- **Exigences** : devis 18.1, 18.2, 18.8, 18.12.
- **Normes** : SGQRI 008 3.0 / WCAG 2.2 AA (axe-core à chaque état), aucun recouvrement, cibles ≥ 44 px sur la page de
  connexion du simulateur, ≥ 24 px ailleurs.

## Pile à démarrer

```bash
cd telesoin/bac-a-sable && node entra-simule/generer-certificat.mjs && docker compose up -d annuaire-vina-entra  # :8282
cd telesoin/telesoin-api && mvn -o -q package -pl telesoin-bootstrap -am -DskipTests
TELESOIN_FEDERATION_RETOUR=http://localhost:4310/api/session/federation/retour \
TELESOIN_OIDC_ENTRA_SIMULE_CERT="$(cat ../bac-a-sable/entra-simule/certificats/client.pem)" \
  java -jar telesoin-bootstrap/target/telesoin-bootstrap-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev  # :8080
cd telesoin/telesoin-ui && E2E_FEDERATION_ENTRA_SIMULE=1 npx playwright test --project=chrome connexion-entra-simule
```

## Cas

| Cas | Étapes | Attendu |
|---|---|---|
| ES-01 | Préparation : l'exploitation déclare SQ-CN — émetteur `http://localhost:8282/<tid>/v2.0`, client `telesoin`, méthode `CERTIFICAT`, référence `env:TELESOIN_OIDC_ENTRA_SIMULE_CERT`, locataire `<tid>`, lecture des groupes avec référence d'approbation | 200 |
| ES-02 | `GET …/federation/essai` | 200; chaque vérification réussie (découverte, clefs publiées, locataire concordant, certificat fourni et non échu); `reussi` vrai |
| ES-03 | Préparation : l'administration de SQ-CN crée (au besoin) le rôle personnalisé `INF_GROUPE_ENTRA` et fait correspondre le groupe « SAD — Infirmières » à ce rôle | 201 |
| ES-04 | « Se connecter avec VINA Annuaire simulé — Capitale-Nationale »; la page du simulateur, à 390, 768, 1280, 1680 px; choisir « Julie Tremblay (inf.tremblay) », « Continuer » | Page qui se dit simulateur (« Ce n'est pas Microsoft Entra ID »); axe-core sans violation, aucun débordement ni recouvrement, cibles ≥ 44 px; retour connecté sur `/accueil`; `GET /api/session` : `inf.tremblay`, `etablissementFederation` = SQ-CN, rôles `["ROLE_TS_INTERVENANT"]` — **le groupe du jeton n'accorde aucun rôle** |
| ES-05 | `GET /api/administration/roles/propositions` (administration) | À la **première** connexion de ce sujet : une proposition du rôle `INF_GROUPE_ENTRA` pour `inf.tremblay`, venue du groupe; refusée ensuite pour laisser l'état propre (204). Si la liaison existait déjà (exécution précédente), aucune proposition : le cas est marqué ignoré — les rôles ne sont jamais recalculés à chaque connexion |
| ES-06 | Choisir « inf.ailleurs », dont le jeton porte un `tid` d'un autre locataire que l'émetteur | `/connexion?federation=refus`, alerte « n'a pas abouti »; `GET /api/session` 401; axe-core sans violation |
| ES-07 | Choisir « stagiaire » (dans l'annuaire, sans compte Télésoin) | `/connexion?federation=refus`, « Réessayez »; aucun compte créé |
| ES-08 | Préparation : l'exploitation déclare SQ-AT avec le **même émetteur** (libellé « VINA Annuaire simulé — Abitibi-Témiscamingue »); l'administration de SQ-AT ouvre au besoin le compte `inf.tremblay.at` et prépare sa liaison Entra ID sur l'`oid` de Julie Tremblay (`11111111-…`, saisi en majuscules). Se connecter avec SQ-CN comme « Julie Tremblay (inf.tremblay) »; effacer la session; se connecter avec SQ-AT comme la même personne | SQ-CN : `inf.tremblay` (liaison par l'UPN). SQ-AT : `inf.tremblay.at`, `etablissementFederation` = SQ-AT, rôles du compte SQ-AT seulement — **même sujet, deux comptes** (ADR-0261); axe-core sans violation; `GET …/liaison-institutionnelle` : `liee` vrai, plus aucune liaison préparée. Rejouable : un compte déjà lié n'est pas repréparé |

Après la suite : la correspondance créée est retirée et le fournisseur désactivé (SQ-CN, et SQ-AT pour ES-08).

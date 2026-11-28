# Cas e2e — connexion institutionnelle contre un fournisseur « à la forme d'Entra ID » (ADR-0025, ADR-0158)

- **Spécification** : `e2e/scenarios/connexion-federee-keycloak.spec.ts` (projet `chrome`), **ignorée** sauf si
  `E2E_FEDERATION_KEYCLOAK=1`.
- **Essai Entra ID réel** (facultatif) : `e2e/scenarios/connexion-entra-reelle.spec.ts`, ignoré sauf si les cinq
  variables `TELESOIN_ESSAI_ENTRA_TENANT`, `_CLIENT`, `_SECRET`, `_UTILISATEUR`, `_MOT_DE_PASSE` sont définies (aucune
  valeur dans le dépôt). Procédure : `docs/XX977349-261102/analyse/02_architecture/16_federation_oidc_entra_id.md` § 9.
- **Données** : `e2e/donnees/connexion-federee-keycloak.json` (valeurs du bac à sable, non confidentielles).
- **Fournisseur** : `bac-a-sable/docker-compose.yml`, service `entra-simule` (Keycloak 26.8.2, royaumes
  `bac-a-sable/keycloak-entra/*.json`) — **ce n'est pas Entra ID**; ce qui diffère est listé au § 8 du document.
- **Normes** : SGQRI 008 3.0 / WCAG 2.2 AA (axe-core à chaque état), aucun recouvrement, aucune cible sous 24 px.

## Pile à démarrer

```bash
cd telesoin/bac-a-sable && docker compose up -d entra-simule          # http://localhost:8181
cd telesoin/telesoin-api && export JAVA_HOME=$(/usr/libexec/java_home -v 21)
mvn -o -q package -pl telesoin-bootstrap -am -DskipTests
TELESOIN_FEDERATION_RETOUR=http://localhost:4310/api/session/federation/retour \
TELESOIN_OIDC_SQ_CN=bac-a-sable-secret-entra-sq-cn-non-confidentiel \
TELESOIN_OIDC_SQ_AT=bac-a-sable-secret-entra-sq-at-non-confidentiel \
  java -jar telesoin-bootstrap/target/telesoin-bootstrap-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev  # :8080
cd telesoin/telesoin-ui && E2E_FEDERATION_KEYCLOAK=1 npx playwright test --project=chrome connexion-federee-keycloak
```

L'API tourne sur le poste et non en conteneur : l'émetteur (`http://localhost:8181/realms/…`) doit être le même pour le
navigateur et pour l'API, qui vérifie l'égalité exacte entre l'émetteur configuré, celui de la découverte et l'`iss`
du jeton.

## Cas

| Cas | Étapes | Attendu |
|---|---|---|
| FK-01 | Préparation : l'exploitation déclare, pour SQ-CN et SQ-AT, l'émetteur de leur royaume, le client `telesoin`, la référence `env:TELESOIN_OIDC_*`, la revendication `preferred_username` | 200 pour chaque établissement; `/api/session/federation` offre les deux boutons |
| FK-02 | Écran de connexion avec les deux boutons, à 390, 768, 1280 et 1680 px | axe-core sans violation; aucun débordement, aucun recouvrement; cibles ≥ 24 px; « Connexion institutionnelle » au-dessus de « Compte local autorisé » |
| FK-03 | « Se connecter avec Entra ID simulé — Capitale-Nationale », puis `inf.tremblay` / mot de passe sur la page Keycloak | La barre d'adresse montre le fournisseur (`localhost:8181`), puis revient sur `/accueil` connecté |
| FK-04 | Après FK-03 : `GET /api/session`, puis « Mon compte » | Nom « Julie Tremblay, infirmière » (celui du compte Télésoin, non celui de Keycloak « Julie Tremblay »); rôles `["ROLE_TS_INTERVENANT"]` — le rôle d'application `Telesoin.Administration` du jeton est **ignoré**; `etablissementFederation` = `SQ-CN`; axe-core sans violation |
| FK-05 | « Se déconnecter » | Retour à `/connexion`; `GET /api/session` rend 401 |
| FK-06 | « Se connecter avec … Capitale-Nationale », `stagiaire.cn` (présent dans l'annuaire, sans compte Télésoin) | Retour sur `/connexion?federation=refus`, alerte « n'a pas abouti … Réessayez »; aucun compte créé; axe-core sans violation |
| FK-07 | « Se connecter avec … Abitibi-Témiscamingue », `inf.tremblay` du locataire de l'Abitibi (même UPN, autre personne) | Refusé : le compte `inf.tremblay` appartient à SQ-CN |
| FK-08 | Fin : l'exploitation désactive les deux fournisseurs | La démonstration retrouve son écran de connexion sans bouton |

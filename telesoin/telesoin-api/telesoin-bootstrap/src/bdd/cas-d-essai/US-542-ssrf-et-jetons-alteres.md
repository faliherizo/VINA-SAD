# Cas d'essai — US-542 : SSRF de la fédération et jetons OAuth altérés

- **Exigences** : Devis 16.2, 18.12, 19.2; OWASP API7:2023 (SSRF), API2:2023; ASVS V5.2.6, V3.5; plan
  [25_tests_d_intrusion.md](../../../../../../docs/XX977349-261102/analyse/05_gouvernance/25_tests_d_intrusion.md)
  § 4.5, 4.7; ADR-0145.
- **Objets essayés** : `GardeDesAdressesSortantes` (infrastructure), câblage `ConfigurationFederation`
  (`telesoin.federation.reseaux-internes-permis`), `DecodeurDesJetonsExternes`.
- **Fonctionnalité** : sans scénario Cucumber — `GardeDesAdressesSortantesTest`, `ConfigurationFederationTest` ›
  `emetteurInterneJamaisJoint`, `JetonsExternesAlteresTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Émetteur saisi `http://127.0.0.1:<port>` (admis par le domaine), réseaux internes non permis | Départ de connexion fédérée | Refus « fournisseur injoignable »; le service interne ne reçoit **aucune** requête | TI-SSRF-01 |
| CE-02 | Même émetteur, réseaux internes permis (essai) | Départ | Le service local est joint (témoin) | La garde est la cause du refus |
| CE-03 | Nom qui se résout en `169.254.169.254`, ou en une adresse publique **et** une privée | Vérifier | Refusé | TI-SSRF-01 (métadonnées du nuage, résolution mixte) |
| CE-04 | Adresses de bouclage, lien local, RFC 1918, RFC 6598, unique locale IPv6, multidiffusion | Classer | Non publiques; 8.8.8.8, 52.1.1.1, 2001:4860::8888 publiques | TI-SSRF-01 |
| CE-05 | Fournisseur qui redirige (302) vers un service interne | Lire la découverte | 302 rendu tel quel; la cible n'est pas jointe | TI-SSRF-02 |
| CE-06 | Jeton valide de l'émetteur configuré | Le présenter | Admis (témoin) | — |
| CE-07 | Même jeton en `alg: none` / `None` / `NONE` sans signature | Le présenter | Refusé | TI-AUTH-09 |
| CE-08 | Même charge signée HS256 | Le présenter | Refusé (confusion d'algorithme) | TI-AUTH-09 |
| CE-09 | Charge modifiée (client, portées) sous la signature d'origine; signature absente, tronquée ou d'une autre clé | Le présenter | Refusé | TI-AUTH-09 |
| CE-10 | Clé de l'attaquant dans l'en-tête (`jwk`) ou désignée par `jku` | Le présenter | Refusé | TI-AUTH-09 |

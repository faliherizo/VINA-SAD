# Cas d'essai — US-541 : matrice d'autorisation de tous les points d'entrée

- **Exigences** : Devis 16.2, 18.8, 18.9; OWASP WSTG (ATHZ), ASVS 4.0.3 V4, API Security Top 10 2023 API1, API3,
  API5; plan [25_tests_d_intrusion.md](../../../../../../docs/XX977349-261102/analyse/05_gouvernance/25_tests_d_intrusion.md)
  § 4.4; ADR-0145.
- **Objet essayé** : chaque opération OpenAPI, jouée par trois identités, sur les identifiants **réels** de
  l'établissement A recensés à la première passe.
- **Fonctionnalité** : sans scénario Cucumber — exécuté par `BalayageDesPointsDEntreeSurPostgresTest` ›
  `matriceDAutorisation` (rapport `target/intrusion/intrusion-matrice.md`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune session | Chaque opération hors liste publique (énumérée et justifiée dans l'essai) | 401, 403 ou 404; rien de A | TI-AC-01 : refus par défaut |
| CE-02 | Opération publique (connexion, fédération, OData, webhooks, libellés de connexion, accusé de fin de contrat) | Sans session | Aucun contenu marqué de A | TI-AC-01 |
| CE-03 | Compte de A sans habilitation métier (proche aidant sans lien) | Chaque opération hors liste ouverte à tout compte | Écriture : jamais 2xx; lecture : 401/403/404, ou 2xx sans aucune donnée de A (ni marqueur, ni identifiant) | TI-AC-02, TI-AC-07 |
| CE-04 | Compte tout-habilité de B | Chaque opération que A a réussie avec un identifiant réel, rejouée à l'identique | Écriture : jamais 2xx; lecture : aucune donnée de A | TI-AC-03 : BOLA/IDOR entre établissements |
| CE-05 | Témoin positif | Nombre d'opérations à identifiant réussies par A | Rapporté avec la matrice | La matrice éprouve des ressources réelles, pas des identifiants au hasard |

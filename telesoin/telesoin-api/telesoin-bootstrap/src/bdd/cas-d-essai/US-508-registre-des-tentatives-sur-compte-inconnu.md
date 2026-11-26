# Cas d'essai — US-508 : lecture du registre des tentatives sur compte inconnu (points d'entrée)

- **Exigences** : Devis 18.13 et 16.13 (journalisation des authentifications, actions de l'exploitation); suite
  d'US-474 (registre d'exploitation, Liquibase 155) — « le registre n'a pas encore d'écran de lecture ».
- **Décision** : ADR-0130. **Application démarrée, PostgreSQL réel** (profil `test-postgres`, MockMvc à travers les
  chaînes de sécurité).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/registre-des-tentatives-sur-compte-inconnu.feature`.
- **Autres preuves** : `TentativesSurCompteInconnuSurPostgresTest` › lectureJournalisee,
  `RegistreDesTentativesInconnuesSurPostgresTest` › lectureParPeriode, e2e `tentatives-sur-compte-inconnu.spec.ts`.

| Cas | Point d'entrée | Situation | Résultat attendu |
|---|---|---|---|
| CE-01 | `GET /api/exploitation/tentatives-sur-compte-inconnu` | Deux tentatives sur un même identifiant inconnu; l'exploitation lit les 30 derniers jours | 200; les tentatives y sont par leur empreinte (jamais l'identifiant), répétitions ≥ 2; la lecture est journalisée |
| CE-02 | idem | L'administration d'un établissement | 403, dès la chaîne de sécurité (`/api/exploitation/**` réservé à l'exploitation); rien du registre n'est rendu. Le refus au cas d'utilisation, lui, est journalisé (`TentativesSurCompteInconnuSurPostgresTest` › lectureJournalisee) |
| CE-03 | idem `?du=2026-11-20&au=2026-11-01` | Période inversée | 422 (règle métier rédigée) |
| CE-04 | idem `?du=2026-13-01` | Date malformée | 400 |

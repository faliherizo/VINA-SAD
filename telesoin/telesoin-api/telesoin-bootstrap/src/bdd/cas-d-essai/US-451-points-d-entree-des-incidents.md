# Cas d'essai — US-451 : points d'entrée du registre des incidents d'exploitation

- **Exigences** : Devis 13.8 (rapport opérationnel : incidents significatifs, délais de rétablissement), 14.4
  (surveillance proactive, registre des incidents).
- **Décision** : ADR-0100. **Application démarrée, PostgreSQL réel** (profil `test-postgres`, MockMvc à travers les
  chaînes de sécurité).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/incident/points-d-entree-des-incidents.feature`.
- **Autre preuve** : `SupervisionDeBoutEnBoutSurPostgresTest` — le même récepteur, appelé par un Alertmanager réel.

| Cas | Point d'entrée | Situation | Résultat attendu |
|---|---|---|---|
| CE-01 | `POST /api/supervision/alertmanager` | Notification v4 d'une alerte déclenchée, jeton d'Alertmanager | 200; 1 consignée; le registre en base compte le signal |
| CE-02 | idem | La même notification renvoyée | 200; 0 consignée, 1 déjà connue |
| CE-03 | idem | Une alerte d'état inconnu parmi deux | 200; 1 consignée, 1 écartée |
| CE-04 | idem | Sans jeton | 401 |
| CE-05 | idem | Avec le jeton du collecteur de métriques | 401 |
| CE-06 | idem | Notification d'un autre format (version 3) | 422 |
| CE-07 | `GET /api/exploitation/incidents?mois=AAAA-MM` | L'exploitation lit le mois de l'alerte | 200; l'incident y figure, gravité et source dites |
| CE-08 | idem | L'administration d'un établissement | 403 |
| CE-09 | idem | Mois malformé (`2026-13`) | 400 |

# Cas e2e — US-635 (d) : l'administration du tenant, toute l'administration et rien de clinique

- **Exigence** : correction signalée le 2026-12-12 (US-635 d); Devis 18.8 (moindre privilège, séparation des tâches);
  ADR-0240, ADR-0007, ADR-0082, ADR-0237.
- **Compte** : « administration » (`ROLE_TS_ADMINISTRATION`, rôle de départ « Administration de l'établissement »).
- **Données** : `e2e/donnees/administration-du-tenant.json`; écrans et navigation de `librairie/api-simulee.ts`
  (aucun point d'entrée nouveau). Le refus réel des lectures cliniques par le serveur est éprouvé par
  `AdministrationDuTenantHttpTest` (API), le classement des permissions par `AdministrationDuTenantTest`.
- **Contrôles à chaque écran** : aucun 401 ni 403 de l'API, aucune notification affichée, « Écran non accessible »
  absent; axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun recouvrement, cibles
  ≥ 24 px, aux largeurs 390 et 1280.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-635-01 | Compte « administration », `/rubriques/administration` | — | la page offre chacun des écrans de `ecransAttendus`, dont ceux refusés avant US-635 : organisation, horaire des rappels, formulaires, protocoles, types et gabarits de plan, suivi des interfaces |
| CE-635-02 | CE-635-01 | ouvrir chaque réglage offert, l'un après l'autre | l'écran s'ouvre à son adresse, un `h1`; aucune réponse 401 ou 403 de l'API, aucune notification d'erreur; contrôles d'accessibilité et de mise en page sans faute |
| CE-635-03 | Compte « administration » | taper l'adresse d'un écran clinique : tableau de bord, cohorte, registre des usagers, plans d'intervention, tâches, extraction | « Écran non accessible » avec sa raison; retour à l'accueil; l'écran clinique n'est jamais rendu |
| CE-635-04 | Compte « administration », `/interfaces` | — | le suivi des flux et la reprise sont offerts; « Lire le contenu » (le message nomme des usagers) ne l'est pas |

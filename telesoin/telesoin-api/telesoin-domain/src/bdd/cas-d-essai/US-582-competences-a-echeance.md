# Cas d'essai — US-582 : compétences à échéance (domaine)

- **Exigence** : Devis 5.3 — « … signale une assignation incompatible avec les qualifications, habilitations,
  permissions ou compétences configurées »; Devis 4.1 (profil de l'intervenant). Origine : réponses d'Urgences-santé
  (26-015-DO, addenda 8, M-04) — permis, RCR, PDSB et formations portent une échéance; échue, la compétence ne
  qualifie plus, selon une règle paramétrable; un relevé des échéances à venir sert la planification.
- **Objet essayé** : `CompetenceDIntervenant.estValideLe`, `ControleDeLAssignation.controler` (nature
  `COMPETENCE_ECHUE`), `EcheancesDesCompetences.releve` (ADR-0185).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/planification/competences-a-echeance.feature`.
- **Sémantique** : « valide jusqu'au » est une date **incluse**, lue au jour de l'occurrence (au calendrier de
  l'établissement), non au jour de l'assignation. Sans date, la compétence ne s'échoit pas.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-582-01 | Permis valide jusqu'au 2026-11-24, visite le 2026-11-24 | Contrôler l'assignation | Aucun conflit | La date de validité est incluse |
| CE-582-02 | Permis valide jusqu'au 2026-11-23, visite le 2026-11-24 | Contrôler selon la règle par défaut | Un conflit COMPETENCE_ECHUE, **avertissement**; aucun COMPETENCE_MANQUANTE | Échue, elle est signalée, non tenue pour absente |
| CE-582-03 | CE-582-02, règle « compétence échue : bloquer » | Contrôler | COMPETENCE_ECHUE en **blocage** (levable par dérogation, US-585) | La règle est paramétrable : signaler ou exiger une dérogation |
| CE-582-04 | Permis sans date de validité | Contrôler une visite en 2027 | Aucun conflit | Sans échéance, pas d'expiration |
| CE-582-05 | Une compétence échue le 2026-11-20, une qui échoit le 2026-12-10, une le 2027-03-01, une sans date; aujourd'hui 2026-11-23, horizon 30 jours | Relever les échéances | Deux lignes, par date : la première **échue** (−3 jours), la seconde **à échoir** (17 jours) | Relevé des échéances à venir, échues comprises |
| CE-582-06 | Une date de validité antérieure à la reconnaissance | Construire la compétence | Accepté (une compétence reconnue déjà échue se signale, elle ne se refuse pas) | Rien n'est imposé en silence |
| CE-582-07 | Horizon de 0 ou de plus de 365 jours | Relever | Refus nommé | L'horizon est borné |

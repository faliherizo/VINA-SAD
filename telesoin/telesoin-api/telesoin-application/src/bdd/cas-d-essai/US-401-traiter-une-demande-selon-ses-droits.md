# Cas d'essai — US-401 : traiter une demande de services selon ses droits (application)

- **Exigence** : Devis 2.1 et 2.2 — file de travail et traitement des demandes; sécurité : refus par
  défaut, portée d'équipe (FONC-T01).
- **Objet essayé** : `GererLesDemandes.recevoir`, `GererLesDemandes.transiter`, `ConsulterLesDemandes.consulter`
  (ADR-0029), sur des dépôts en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/demande/traiter-une-demande-selon-ses-droits.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'usagère Louise Tremblay est inscrite; l'équipe Nord existe | L'inscription reçoit une demande pour l'équipe Nord | Demande « Reçue », nature NOUVELLE, aucune transition offerte à l'inscription | L'inscription reçoit, elle ne traite pas |
| CE-02 | Demande reçue pour l'équipe Nord | L'intervenante « Prendre en charge » | Libellé d'état « Prise en charge » | Un geste du cycle est permis par la permission de la transition |
| CE-03 | Demande reçue pour l'équipe Nord | L'inscription « Prendre en charge » | Refus d'accès; la demande reste « Reçue » | Refus par défaut : sans la permission de la transition, rien ne bouge |
| CE-04 | Demande reçue pour l'équipe Nord | Une intervenante de l'équipe Sud, limitée à ses équipes, consulte la demande | « Introuvable » | La portée d'équipe cache la demande, sans en révéler l'existence |

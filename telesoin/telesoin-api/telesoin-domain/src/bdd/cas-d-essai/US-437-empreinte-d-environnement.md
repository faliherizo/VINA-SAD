# Cas d'essai — US-437 : l'empreinte d'environnement de la base

- **Exigence** : Devis 16.12 — les environnements de test et de formation n'utilisent que des données
  synthétiques, fictives ou anonymisées; la restauration d'une sauvegarde de production en test ou en formation
  est interdite techniquement.
- **Objets essayés** : `EmpreinteDEnvironnement`, `NatureDEnvironnement` (domaine); `VerifierLEnvironnementDeLaBase`
  (application) — ADR-0086.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/plateforme/empreinte-d-environnement.feature`.
- **Autres preuves** : `EmpreinteDEnvironnementTest`, `VerifierLEnvironnementDeLaBaseTest`,
  `GardeDeLEnvironnementTest`, `EmpreinteDEnvironnementSurPostgresTest` (démarrage refusé puis admis sur
  PostgreSQL), `DemarrageApplicationTest` (H2); procédure `05_gouvernance/19_environnements_de_test_et_de_formation.md`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Base de production | Une instance de test démarre | Refus : base de production hors de la production, la procédure d'anonymisation est citée | 16.12 : une sauvegarde de production restaurée en test est inutilisable |
| CE-02 | Base de production | Une instance de formation démarre | Refus : base de production hors de la production | 16.12 : idem en formation |
| CE-03 | Base de test | Une instance de production démarre | Refus : base hors production en production | Une production ne sert jamais une base fictive ni ses comptes de démonstration |
| CE-04 | Base de production | Une instance de production démarre | Admise | Fonctionnement normal |
| CE-05 | Base de formation | Une instance de test démarre | Admise | Seule la frontière de la production est gardée |
| CE-06 | Base anonymisée, ré-estampillée test par la procédure | Une instance de test démarre | Admise | La procédure rend la copie utilisable |
| CE-07 | Base sans empreinte (neuve, ou déployée avant la migration 126) | Une instance de formation démarre | Estampillée formation, admise | Une base existante n'est pas bloquée par le changement |
| CE-08 | Base dont l'empreinte a été effacée | Une instance de test démarre | Refus : empreinte disparue | Effacer la marque ne suffit pas à rendre une copie utilisable |
| CE-09 | — | Une instance déclare « prod » | Refus : nature inconnue, valeurs admises citées | Une faute de frappe n'est jamais devinée |

CE-07 et CE-08 tiennent à l'application et à l'adaptateur (lecture de la base, estampillage), que la fonctionnalité du
domaine n'atteint pas : ils sont prouvés par `VerifierLEnvironnementDeLaBaseTest` et
`EmpreinteDEnvironnementSurPostgresTest` (base en attente estampillée une seule fois; empreinte effacée refusée).

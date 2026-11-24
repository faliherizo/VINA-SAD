# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-432-pieces-partagees-avec-les-partenaires.md
Fonctionnalité: Les pièces jointes ouvertes aux partenaires (Devis 8.2 et 8.4, US-432)
  Rien n'est partagé par défaut : l'équipe ouvre une pièce précise au partenaire mandaté, qui la lit tant que le
  mandat est en cours et que l'usager admet le partage avec les partenaires; le partage se retire.

  Contexte:
    Étant donné une pièce ouverte au partenaire mandaté, sur un mandat en cours

  Scénario: CE-01 — le partenaire mandaté lit la pièce
    Alors le partenaire mandaté peut lire la pièce

  Scénario: CE-02 — sans le consentement de l'usager, la pièce ne se lit plus
    Quand l'usager n'admet plus le partage avec les partenaires
    Alors le partenaire mandaté ne peut plus lire la pièce

  Scénario: CE-03 — le mandat terminé, la pièce ne se lit plus
    Quand le mandat prend fin
    Alors le partenaire mandaté ne peut plus lire la pièce

  Scénario: CE-04 — un autre partenaire ne la lit pas
    Alors un autre partenaire ne peut pas lire la pièce

  Scénario: CE-05 — le partage retiré, la pièce ne se lit plus
    Quand l'équipe retire le partage pour le motif "Document périmé"
    Alors le partenaire mandaté ne peut plus lire la pièce

  Scénario: CE-06 — un partage ne se retire qu'une fois
    Quand l'équipe retire le partage pour le motif "Document périmé"
    Et l'équipe retire encore le partage
    Alors le second retrait est refusé

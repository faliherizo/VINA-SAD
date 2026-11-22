# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-notes-progressives-et-gabarits.md
Fonctionnalité: Rédiger une note progressivement, depuis un gabarit ciblé (Devis 4.5, 4.9; ADR-0057)
  Le brouillon s'enregistre au serveur, se reprend, ne se lit que par son auteur, puis s'inscrit en note sous
  les règles de la consignation. Les gabarits proposés suivent la règle d'applicabilité des formulaires.

  Contexte:
    Étant donné une infirmière et une travailleuse sociale qui rédigent au dossier de Rita

  Scénario: CE-01 — le brouillon s'enregistre et se reprend
    Quand l'infirmière ouvre un brouillon et y enregistre "Début de la note"
    Alors les brouillons de l'infirmière comptent 1 brouillon au texte "Début de la note"

  Scénario: CE-02 — le brouillon reste invisible des autres
    Étant donné l'infirmière ouvre un brouillon et y enregistre "Hypothèse de travail"
    Alors les brouillons de la travailleuse sociale comptent 0 brouillon
    Et le brouillon de l'infirmière est introuvable pour la travailleuse sociale

  Scénario: CE-03 — l'inscription produit la note
    Étant donné l'infirmière ouvre un brouillon complet "Appel de suivi : saturation stable."
    Quand l'infirmière inscrit son brouillon
    Alors le dossier de Rita compte 1 note au texte "Appel de suivi : saturation stable."
    Et les brouillons de l'infirmière comptent 0 brouillon

  Scénario: CE-04 — la suppression par l'auteur
    Étant donné l'infirmière ouvre un brouillon et y enregistre "À jeter"
    Quand l'infirmière supprime son brouillon
    Alors les brouillons de l'infirmière comptent 0 brouillon
    Et le dossier de Rita compte 0 note

  Scénario: CE-05 — une inscription refusée garde le brouillon
    Étant donné l'administration a réservé le type "APPEL_TELEPHONIQUE" au champ "INFIRMIERE"
    Et la travailleuse sociale ouvre un brouillon complet "Appel de coordination."
    Quand la travailleuse sociale inscrit son brouillon
    Alors l'inscription est refusée par le champ d'exercice
    Et les brouillons de la travailleuse sociale comptent 1 brouillon au texte "Appel de coordination."
    Et le dossier de Rita compte 0 note

  Scénario: CE-06 — les gabarits proposés à l'infirmière
    Étant donné les gabarits "LIBRE" universel, "INFIRMIERES" ciblé sur la profession "INFIRMIERE" et "RETIRE" retiré
    Quand l'infirmière, de profession "INFIRMIERE", demande les gabarits proposés
    Alors les gabarits proposés sont "INFIRMIERES, LIBRE"

  Scénario: CE-07 — les gabarits proposés à la travailleuse sociale
    Étant donné les gabarits "LIBRE" universel, "INFIRMIERES" ciblé sur la profession "INFIRMIERE" et "RETIRE" retiré
    Quand la travailleuse sociale, de profession "TRAVAILLEUR_SOCIAL", demande les gabarits proposés
    Alors les gabarits proposés sont "LIBRE"

  Scénario: CE-08 — le ciblage est revérifié à l'ouverture
    Étant donné les gabarits "LIBRE" universel, "INFIRMIERES" ciblé sur la profession "INFIRMIERE" et "RETIRE" retiré
    Quand la travailleuse sociale, de profession "TRAVAILLEUR_SOCIAL", ouvre un brouillon depuis "INFIRMIERES"
    Alors l'ouverture du brouillon est refusée : "profession"

  Scénario: CE-09 — le gabarit amorce le brouillon
    Étant donné les gabarits "LIBRE" universel, "INFIRMIERES" ciblé sur la profession "INFIRMIERE" et "RETIRE" retiré
    Quand l'infirmière, de profession "INFIRMIERE", ouvre un brouillon depuis "INFIRMIERES"
    Alors le brouillon ouvert porte le texte du gabarit

  Scénario: CE-10 — un code de ciblage inconnu est refusé
    Quand le pilotage définit un gabarit "X" ciblé sur la profession "INCONNUE"
    Alors la définition est refusée : "INCONNUE"

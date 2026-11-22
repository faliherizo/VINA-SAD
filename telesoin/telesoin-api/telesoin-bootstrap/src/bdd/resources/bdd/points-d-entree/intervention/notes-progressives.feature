# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-points-d-entree-des-notes-progressives.md
Fonctionnalité: Points d'entrée des brouillons de notes et des gabarits ciblés (Devis 4.5, 4.9; ADR-0057)
  Brouillon enregistré au serveur, repris, inscrit ou supprimé par son auteur; gabarits définis par le
  pilotage et proposés selon la situation — de bout en bout sur PostgreSQL.

  Contexte:
    Étant donné un établissement neuf avec une infirmière, une travailleuse sociale et un usager suivi

  Scénario: CE-01 — l'infirmière ouvre un brouillon
    Quand l'infirmière ouvre un brouillon de note
    Alors la rédaction répond 201
    Et le brouillon relu est "EN_COURS"

  Scénario: CE-02 — le brouillon s'enregistre
    Étant donné un brouillon ouvert par l'infirmière
    Quand l'infirmière enregistre le texte "Visite faite, à compléter"
    Alors la rédaction répond 200
    Et le brouillon relu porte le texte "Visite faite, à compléter"

  Scénario: CE-03 — le brouillon se reprend
    Étant donné un brouillon ouvert par l'infirmière
    Et l'infirmière enregistre le texte "À reprendre"
    Quand l'infirmière liste ses brouillons
    Alors la rédaction répond 200
    Et la liste compte 1 brouillon

  Scénario: CE-04 — le brouillon est invisible des autres
    Étant donné un brouillon ouvert par l'infirmière
    Quand la travailleuse sociale lit le brouillon
    Alors la rédaction répond 404

  Scénario: CE-05 — un texte trop long est refusé à la frontière
    Étant donné un brouillon ouvert par l'infirmière
    Quand l'infirmière enregistre un texte de 4001 caractères
    Alors la rédaction répond 400

  Scénario: CE-06 — un brouillon incomplet ne s'inscrit pas
    Étant donné un brouillon ouvert par l'infirmière
    Et l'infirmière enregistre le texte "Texte seul"
    Quand l'infirmière inscrit le brouillon
    Alors la rédaction répond 422
    Et la réponse nomme "le type de note"

  Scénario: CE-07 — le brouillon complet s'inscrit en note
    Étant donné un brouillon ouvert par l'infirmière
    Et l'infirmière complète le brouillon "Pansement refait" de type "APPEL_TELEPHONIQUE", 20 minutes
    Quand l'infirmière inscrit le brouillon
    Alors la rédaction répond 201
    Et la note "Pansement refait" figure au dossier
    Et l'infirmière n'a plus de brouillon

  Scénario: CE-08 — le brouillon se supprime
    Étant donné un brouillon ouvert par l'infirmière
    Quand l'infirmière supprime le brouillon
    Alors la rédaction répond 204
    Et l'infirmière n'a plus de brouillon

  Scénario: CE-09 — le pilotage ne rédige pas de note
    Quand le pilotage ouvre un brouillon de note
    Alors la rédaction répond 403

  Scénario: CE-10 — le pilotage définit un gabarit
    Quand le pilotage définit le gabarit "LIBRE" universel
    Alors la rédaction répond 200
    Et le gabarit relu est en version 1

  Scénario: CE-11 — une intervenante ne définit pas de gabarit
    Quand l'infirmière définit le gabarit "LIBRE"
    Alors la rédaction répond 403

  Scénario: CE-12 — un code de ciblage inconnu est refusé
    Quand le pilotage définit le gabarit "X" ciblé sur la profession "INCONNUE"
    Alors la rédaction répond 422

  Scénario: CE-13 — un gabarit sans libellé est refusé à la frontière
    Quand le pilotage définit le gabarit "X" sans libellé
    Alors la rédaction répond 400

  Scénario: CE-14 — les gabarits proposés suivent le contexte d'intervention
    Étant donné le gabarit "LIBRE" universel et le gabarit "DOMICILE" ciblé sur le contexte "DOMICILE"
    Quand l'infirmière demande les gabarits proposés
    Alors les gabarits proposés sont "LIBRE"
    Quand l'infirmière demande les gabarits proposés en contexte "DOMICILE"
    Alors les gabarits proposés sont "DOMICILE,LIBRE"

  Scénario: CE-15 — le gabarit amorce le brouillon
    Étant donné le gabarit "LIBRE" universel et le gabarit "DOMICILE" ciblé sur le contexte "DOMICILE"
    Quand l'infirmière ouvre un brouillon depuis "DOMICILE" en contexte "DOMICILE"
    Alors la rédaction répond 201
    Et le brouillon relu porte le texte "Constat :\nSuite :"

  Scénario: CE-16 — le pilotage relit les gabarits
    Étant donné le gabarit "LIBRE" universel et le gabarit "DOMICILE" ciblé sur le contexte "DOMICILE"
    Quand le pilotage liste les gabarits
    Alors la rédaction répond 200
    Et les gabarits listés comprennent "DOMICILE"

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-615-points-d-entree-du-cycle-des-gabarits-de-note.md
Fonctionnalité: Points d'entrée du cycle des gabarits de note (Devis 4.10; ADR-0219)
  Essai sans publication, publication, versions et retrait daté et motivé des gabarits de notes — de bout en
  bout sur PostgreSQL.

  Contexte:
    Étant donné un établissement neuf dont le pilotage administre les gabarits de notes d'une infirmière qui suit un usager

  Scénario: CE-01 — l'essai rend la version qui serait publiée, sans rien écrire
    Quand le pilotage essaie le gabarit "VISITE" ciblé sur le contexte "DOMICILE", en situation "DOMICILE"
    Alors le cycle répond 200
    Et l'essai rend la version 1, proposée, avec le texte du gabarit
    Et le pilotage ne lit aucun gabarit

  Scénario: CE-02 — un essai sans libellé est refusé à la frontière
    Quand le pilotage essaie le gabarit "VISITE" sans libellé
    Alors le cycle répond 400

  Scénario: CE-03 — une intervenante n'essaie pas de gabarit
    Quand l'infirmière essaie le gabarit "VISITE"
    Alors le cycle répond 403

  Scénario: CE-04 — une version retirée n'est plus proposée
    Étant donné le gabarit "VISITE" publié par le pilotage
    Quand le pilotage retire la version 1 de "VISITE", motif "Remplacé par le protocole 2026"
    Alors le cycle répond 201
    Et le retrait relu porte le motif "Remplacé par le protocole 2026"
    Et la liste du pilotage dit "VISITE" dans l'état "RETIREE", motif "Remplacé par le protocole 2026"
    Et l'infirmière ne se voit proposer aucun gabarit
    Et l'ouverture par l'infirmière d'un brouillon depuis "VISITE" répond 422

  Scénario: CE-05 — un retrait sans motif est refusé à la frontière
    Étant donné le gabarit "VISITE" publié par le pilotage
    Quand le pilotage retire la version 1 de "VISITE" sans motif
    Alors le cycle répond 400

  Scénario: CE-06 — un retrait ne se date pas dans le passé
    Étant donné le gabarit "VISITE" publié par le pilotage
    Quand le pilotage retire la version 1 de "VISITE" à compter d'hier, motif "Erreur"
    Alors le cycle répond 422
    Et la réponse du cycle nomme "passé"

  Scénario: CE-07 — un retrait ne se répète pas
    Étant donné le gabarit "VISITE" publié par le pilotage
    Et le pilotage retire la version 1 de "VISITE", motif "Texte à revoir"
    Quand le pilotage retire la version 1 de "VISITE", motif "Encore"
    Alors le cycle répond 422
    Et la réponse du cycle nomme "déjà retirée"

  Scénario: CE-08 — une intervenante ne retire pas de gabarit
    Étant donné le gabarit "VISITE" publié par le pilotage
    Quand l'infirmière retire la version 1 de "VISITE"
    Alors le cycle répond 403

  Scénario: CE-09 — seule une version publiée se retire
    Étant donné le gabarit "VISITE" publié par le pilotage
    Quand le pilotage retire la version 7 de "VISITE", motif "Erreur"
    Alors le cycle répond 404

  Scénario: CE-10 — republier rend le gabarit, l'historique reste
    Étant donné le gabarit "VISITE" publié par le pilotage
    Et le pilotage retire la version 1 de "VISITE", motif "Texte à revoir"
    Et le gabarit "VISITE" publié par le pilotage
    Quand le pilotage lit les versions de "VISITE"
    Alors le cycle répond 200
    Et les versions lues sont "2:PROPOSEE,1:RETIREE"
    Et l'infirmière se voit proposer "VISITE"

  Scénario: CE-11 — un brouillon commencé garde sa version et son texte
    Étant donné le gabarit "VISITE" publié par le pilotage
    Et l'infirmière a ouvert un brouillon depuis "VISITE"
    Et le pilotage retire la version 1 de "VISITE", motif "Texte à revoir"
    Quand l'infirmière relit son brouillon
    Alors le cycle répond 200
    Et le brouillon relu cite "VISITE" en version 1 avec le texte du gabarit

  Scénario: CE-12 — un autre établissement ne retire pas ce gabarit
    Étant donné le gabarit "VISITE" publié par le pilotage
    Quand le pilotage d'un autre établissement retire la version 1 de "VISITE"
    Alors le cycle répond 404

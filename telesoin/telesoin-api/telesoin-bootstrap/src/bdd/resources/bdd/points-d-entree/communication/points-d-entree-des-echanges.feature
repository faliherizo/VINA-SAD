# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-581-points-d-entree-des-echanges.md
@US-581
Fonctionnalité: Points d'entrée des échanges entre intervenants et avec les partenaires (Devis 10.1, 8.4, 8.6; addenda 1 Q35; US-581)
  Les intervenants échangent en groupe d'équipe, en groupe transverse et à deux, avec pièces, réactions et appels; un
  partenaire n'entre que dans le groupe où l'établissement l'invite. Dans la vraie base : refus par défaut, fil hors de
  portée introuvable, cloisonnement entre établissements, journal sans le texte.

  Contexte:
    Étant donné un établissement neuf où l'équipe « SAD Est » réunit Mme Gagnon et M. Roy, et où Julie et Paul sont rattachés à deux partenaires

  Scénario: CE-01 — le groupe de l'équipe, sans double saisie; refus par défaut
    Quand Mme Gagnon appelle les échanges en GET "/api/echanges"
    Alors les échanges répondent 200
    Et la réponse des échanges contient "SAD Est"
    Quand le parc appelle les échanges en GET "/api/echanges"
    Alors les échanges répondent 403

  Scénario: CE-02 — un responsable crée un groupe transverse
    Quand le pilotage appelle les échanges en POST "/api/echanges/groupes" avec "{\"nom\":\"Comité des plaies\",\"membres\":[\"{gagnon}\"]}"
    Alors les échanges répondent 201
    Quand Mme Gagnon appelle les échanges en POST "/api/echanges/groupes" avec "{\"nom\":\"Autre\",\"membres\":[]}"
    Alors les échanges répondent 403
    Quand le pilotage appelle les échanges en POST "/api/echanges/groupes" avec "{pas du json"
    Alors les échanges répondent 400

  Scénario: CE-03 — un fil où l'on ne participe pas est introuvable
    Étant donné le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre
    Quand Mme Tiers appelle les échanges en GET "/api/echanges/fils/{groupe}"
    Alors les échanges répondent 404
    Quand Mme Gagnon appelle les échanges en GET "/api/echanges/fils/{inconnu}"
    Alors les échanges répondent 404
    Quand l'intervenante d'un autre établissement appelle les échanges en GET "/api/echanges/fils/{groupe}"
    Alors les échanges répondent 404

  Scénario: CE-04 — écrire au fil
    Étant donné le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre
    Quand Mme Gagnon appelle les échanges en POST "/api/echanges/fils/{groupe}/messages" avec "{\"texte\":\"Pansement refait ce matin.\"}"
    Alors les échanges répondent 201
    Quand le pilotage appelle les échanges en GET "/api/echanges/fils/{groupe}"
    Alors les échanges répondent 200
    Et la réponse des échanges contient "Pansement refait ce matin."

  Scénario: CE-05 — une réponse privée ne se lit que de son destinataire
    Étant donné le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre
    Et Mme Tiers invitée au groupe par le pilotage
    Quand le pilotage appelle les échanges en POST "/api/echanges/fils/{groupe}/messages" avec "{\"texte\":\"Pour vous seule\",\"priveA\":\"{gagnon}\"}"
    Alors les échanges répondent 201
    Quand Mme Tiers appelle les échanges en GET "/api/echanges/fils/{groupe}"
    Alors les échanges répondent 200
    Et la réponse des échanges ne contient pas "Pour vous seule"
    Quand Mme Gagnon appelle les échanges en GET "/api/echanges/fils/{groupe}"
    Alors la réponse des échanges contient "Pour vous seule"

  Scénario: CE-06 — un partenaire est limité au groupe où l'établissement l'invite
    Étant donné le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre
    Et Julie invitée au groupe par le pilotage
    Quand Julie appelle les échanges en GET "/api/echanges"
    Alors les échanges répondent 200
    Et la réponse des échanges contient "Comité des plaies"
    Et la réponse des échanges ne contient pas "SAD Est"
    Quand Julie appelle les échanges en GET "/api/echanges/fils/{groupe}"
    Alors les échanges répondent 200
    Quand Julie appelle les échanges en GET "/api/echanges/fils/{equipe}"
    Alors les échanges répondent 404
    Quand Julie appelle les échanges en POST "/api/echanges/a-deux" avec "{\"compte\":\"{gagnon}\"}"
    Alors les échanges répondent 403
    Quand Paul appelle les échanges en GET "/api/echanges/fils/{groupe}"
    Alors les échanges répondent 404

  Scénario: CE-07 — une pièce se reconnaît à son contenu; hors du fil, on ne joint rien
    Étant donné le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre
    Quand Mme Gagnon joint au groupe le fichier "outil.exe" d'un exécutable
    Alors les échanges répondent 422
    Et la réponse des échanges contient "Format de fichier non reconnu"
    Quand Mme Tiers joint au groupe le fichier "plaie.pdf" d'un PDF
    Alors les échanges répondent 404
    Et aucune pièce d'échange n'est inscrite

  Scénario: CE-08 — seul l'auteur modifie; réactions fermées; un modérateur supprime, la place reste
    Étant donné le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre
    Et Mme Gagnon a écrit "Visite à 10 h" au groupe
    Quand le pilotage appelle les échanges en PUT "/api/echanges/fils/{groupe}/messages/{message}" avec "{\"texte\":\"Visite à midi\"}"
    Alors les échanges répondent 422
    Quand Mme Gagnon appelle les échanges en POST "/api/echanges/fils/{groupe}/messages/{message}/reactions" avec "{\"reaction\":\"merci\"}"
    Alors les échanges répondent 200
    Et la réponse des échanges contient "merci"
    Quand le pilotage appelle les échanges en POST "/api/echanges/fils/{groupe}/messages/{message}/suppression"
    Alors les échanges répondent 200
    Et la réponse des échanges contient "\"supprime\":true"

  Scénario: CE-09 — un seul fil à deux entre deux collègues
    Quand M. Roy appelle les échanges en POST "/api/echanges/a-deux" avec "{\"compte\":\"{gagnon}\"}"
    Alors les échanges répondent 201
    Quand M. Roy appelle les échanges en POST "/api/echanges/a-deux" avec "{\"compte\":\"{gagnon}\"}"
    Alors les échanges répondent 200
    Et le même fil à deux est rendu

  Scénario: CE-10 — un appel de fil sous un jeton court de sa salle
    Quand Mme Gagnon appelle les échanges en POST "/api/echanges/fils/{equipe}/appels" avec "{\"avecVideo\":true}"
    Alors les échanges répondent 201
    Et la réponse des échanges contient "echange-"
    Quand M. Roy appelle les échanges en GET "/api/echanges/appels/entrants"
    Alors les échanges répondent 200
    Et la réponse des échanges contient "\"entrant\":true"
    Quand M. Roy appelle les échanges en POST "/api/echanges/fils/{equipe}/appels/{appel}/entree"
    Alors les échanges répondent 200
    Et la réponse des échanges contient "EN_COURS"

  Scénario: CE-11 — chaque geste est journalisé, jamais le texte
    Étant donné le groupe « Comité des plaies » du pilotage, où Mme Gagnon est membre
    Et Mme Gagnon a écrit "Texte confidentiel" au groupe
    Alors le journal porte "ENVOYER_UN_ECHANGE" par Mme Gagnon, précisé par le fil, sans "Texte confidentiel"

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-424-points-d-entree-des-partenaires.md
Fonctionnalité: Points d'entrée des partenaires, du portail et des mandats (Devis 2.4, 8.1 à 8.6, US-424)
  L'API tient le répertoire, ouvre au partenaire ce qui lui est confié et rien d'autre, et laisse l'équipe
  suivre ses mandats, dans la vraie base : refus par défaut, cloisonnement entre établissements et entre
  partenaires.

  Contexte:
    Étant donné un établissement neuf où la demande de Louise est orientée vers l'EÉSAD de la Côte, où Julie est rattachée

  Scénario: CE-01 — GET /api/partenaires
    Quand le pilotage appelle les partenaires en GET "/api/partenaires"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "EÉSAD de la Côte"
    Quand Julie appelle les partenaires en GET "/api/partenaires"
    Alors les partenaires répondent 403

  Scénario: CE-02 — POST /api/partenaires
    Quand le pilotage appelle les partenaires en POST "/api/partenaires" avec "{\"nom\":\"Résidence du Phare\",\"type\":\"{type}\",\"telephone\":\"418-555-0110\",\"territoires\":[\"GASPE\"],\"services\":[\"{service}\"],\"responsables\":[{\"nom\":\"Anne Roy\",\"courriel\":\"anne@phare.ca\"}]}"
    Alors les partenaires répondent 201
    Quand le pilotage appelle les partenaires en POST "/api/partenaires" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand l'intervenante appelle les partenaires en POST "/api/partenaires" avec "{\"nom\":\"X\"}"
    Alors les partenaires répondent 403
    Quand le pilotage appelle les partenaires en POST "/api/partenaires" avec "{\"nom\":\"X\",\"type\":\"{type}\",\"telephone\":\"418\",\"territoires\":[],\"services\":[\"{service}\"],\"responsables\":[{\"nom\":\"A\",\"telephone\":\"418\"}]}"
    Alors les partenaires répondent 422

  Scénario: CE-03 — GET /api/partenaires/{partenaire}
    Quand l'intervenante appelle les partenaires en GET "/api/partenaires/{partenaire}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "C-2027-01"
    Quand l'intervenante appelle les partenaires en GET "/api/partenaires/pas-un-identifiant"
    Alors les partenaires répondent 404
    Quand le pilotage d'un autre établissement appelle les partenaires en GET "/api/partenaires/{partenaire}"
    Alors les partenaires répondent 404

  Scénario: CE-04 — POST /api/partenaires/{partenaire}/versions
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/versions" avec "{\"nom\":\"EÉSAD de la Côte\",\"type\":\"{type}\",\"telephone\":\"418-555-0101\",\"territoires\":[\"GASPE\"],\"services\":[\"{service}\"],\"responsables\":[{\"nom\":\"Julie Cyr\",\"telephone\":\"418-555-0102\"}],\"statut\":\"SUSPENDU\",\"motif\":\"Vérification annuelle\"}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Vérification annuelle"
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/versions" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand l'intervenante appelle les partenaires en POST "/api/partenaires/{partenaire}/versions" avec "{}"
    Alors les partenaires répondent 403
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{inconnu}/versions" avec "{}"
    Alors les partenaires répondent 404
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/versions" avec "{\"nom\":\"EÉSAD de la Côte\",\"type\":\"{type}\",\"telephone\":\"418\",\"territoires\":[\"GASPE\"],\"services\":[\"{service}\"],\"responsables\":[{\"nom\":\"J\",\"telephone\":\"418\"}],\"statut\":\"SUSPENDU\"}"
    Alors les partenaires répondent 422

  Scénario: CE-05 — POST /api/partenaires/{partenaire}/ententes
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/ententes" avec "{\"reference\":\"C-2028-01\",\"services\":[\"{service}\"],\"debut\":\"2028-01-01\",\"fin\":\"2028-12-31\"}"
    Alors les partenaires répondent 201
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/ententes" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand l'intervenante appelle les partenaires en POST "/api/partenaires/{partenaire}/ententes" avec "{}"
    Alors les partenaires répondent 403
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{inconnu}/ententes" avec "{}"
    Alors les partenaires répondent 404
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/ententes" avec "{\"reference\":\"C-X\",\"services\":[],\"debut\":\"2028-01-01\"}"
    Alors les partenaires répondent 422

  Scénario: CE-06 — POST /api/partenaires/{partenaire}/comptes
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes" avec "{\"compte\":\"{lea}\"}"
    Alors les partenaires répondent 201
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes" avec "{\"compte\":\"{lea}\"}"
    Alors les partenaires répondent 403
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes" avec "{\"compte\":\"compte.inconnu\"}"
    Alors les partenaires répondent 404
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes" avec "{\"compte\":\"{sans-role}\"}"
    Alors les partenaires répondent 422

  Scénario: CE-07 — POST /api/partenaires/{partenaire}/comptes/{rattachement}/retrait
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes/{rattachement}/retrait" avec "{\"motif\":\"Départ\"}"
    Alors les partenaires répondent 200
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes/{rattachement}/retrait" avec "{\"motif\":\"Encore\"}"
    Alors les partenaires répondent 422
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes/{rattachement}/retrait" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes/{rattachement}/retrait" avec "{\"motif\":\"x\"}"
    Alors les partenaires répondent 403
    Quand l'administration appelle les partenaires en POST "/api/partenaires/{partenaire}/comptes/{inconnu}/retrait" avec "{\"motif\":\"x\"}"
    Alors les partenaires répondent 404

  Scénario: CE-08 — POST /api/demandes/{demande}/orientations, vers un partenaire
    Quand l'intervenante appelle les partenaires en POST "/api/demandes/{demande}/orientations" avec "{\"partenaire\":\"{inconnu}\",\"motif\":\"Aide au bain\"}"
    Alors les partenaires répondent 404
    Quand l'intervenante appelle les partenaires en POST "/api/demandes/{demande}/orientations" avec "{\"partenaire\":\"{partenaire}\",\"motif\":\"Encore\"}"
    Alors les partenaires répondent 422
    Quand l'inscription appelle les partenaires en POST "/api/demandes/{demande}/orientations" avec "{\"partenaire\":\"{partenaire}\",\"motif\":\"x\"}"
    Alors les partenaires répondent 403
    Quand l'intervenante appelle les partenaires en POST "/api/demandes/{demande}/orientations" avec "{pas du json"
    Alors les partenaires répondent 400

  Scénario: CE-09 — GET /api/portail-partenaire
    Quand Julie appelle les partenaires en GET "/api/portail-partenaire"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "NOUVELLE_DEMANDE"
    Quand l'intervenante appelle les partenaires en GET "/api/portail-partenaire"
    Alors les partenaires répondent 403
    Quand Léa appelle les partenaires en GET "/api/portail-partenaire"
    Alors les partenaires répondent 403

  Scénario: CE-10 — POST /api/portail-partenaire/orientations/{orientation}/commentaires
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/commentaires" avec "{\"texte\":\"Nous commençons lundi.\"}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Nous commençons lundi."
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/commentaires" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand l'intervenante appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/commentaires" avec "{\"texte\":\"x\"}"
    Alors les partenaires répondent 403
    Quand Paul appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/commentaires" avec "{\"texte\":\"x\"}"
    Alors les partenaires répondent 404
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/commentaires" avec "{\"texte\":\" \"}"
    Alors les partenaires répondent 422

  Scénario: CE-11 — POST /api/portail-partenaire/orientations/{orientation}/reponse
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/reponse" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand l'intervenante appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/reponse" avec "{\"statut\":\"ACCEPTEE\"}"
    Alors les partenaires répondent 403
    Quand Paul appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/reponse" avec "{\"statut\":\"ACCEPTEE\"}"
    Alors les partenaires répondent 404
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/reponse" avec "{\"statut\":\"RETIREE\"}"
    Alors les partenaires répondent 422
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/reponse" avec "{\"statut\":\"ACCEPTEE\"}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "ACCEPTEE"

  Scénario: CE-12 — POST /api/portail-partenaire/mandats/{mandat}/messages
    Étant donné Julie a accepté l'orientation
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/messages" avec "{\"texte\":\"Première visite faite.\"}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Première visite faite."
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/messages" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand l'intervenante appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/messages" avec "{\"texte\":\"x\"}"
    Alors les partenaires répondent 403
    Quand Paul appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/messages" avec "{\"texte\":\"x\"}"
    Alors les partenaires répondent 404
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/messages" avec "{\"texte\":\"\"}"
    Alors les partenaires répondent 422

  Scénario: CE-13 — POST /api/portail-partenaire/mandats/{mandat}/signalements
    Étant donné Julie a accepté l'orientation
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/signalements" avec "{\"nature\":\"{ecart}\",\"description\":\"Usager absent au domicile\"}"
    Alors les partenaires répondent 201
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/signalements" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand l'intervenante appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/signalements" avec "{\"nature\":\"{ecart}\",\"description\":\"x\"}"
    Alors les partenaires répondent 403
    Quand Paul appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/signalements" avec "{\"nature\":\"{ecart}\",\"description\":\"x\"}"
    Alors les partenaires répondent 404
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/signalements" avec "{\"nature\":\"{ecart}\",\"description\":\" \"}"
    Alors les partenaires répondent 422

  Scénario: CE-14 — GET /api/mandats-partenaires
    Étant donné Julie a accepté l'orientation
    Et Julie a écrit et signalé un écart sur le mandat
    Quand l'intervenante appelle les partenaires en GET "/api/mandats-partenaires"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Usager absent au domicile"
    Quand Julie appelle les partenaires en GET "/api/mandats-partenaires"
    Alors les partenaires répondent 403

  Scénario: CE-15 — POST /api/mandats-partenaires/{mandat}/messages
    Étant donné Julie a accepté l'orientation
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/messages" avec "{\"texte\":\"Pouvez-vous passer jeudi?\"}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "ETABLISSEMENT"
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/messages" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand Julie appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/messages" avec "{\"texte\":\"x\"}"
    Alors les partenaires répondent 403
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{inconnu}/messages" avec "{\"texte\":\"x\"}"
    Alors les partenaires répondent 404
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/messages" avec "{\"texte\":\" \"}"
    Alors les partenaires répondent 422

  Scénario: CE-16 — POST /api/mandats-partenaires/signalements/{signalement}/prise-en-charge
    Étant donné Julie a accepté l'orientation
    Et Julie a écrit et signalé un écart sur le mandat
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/signalements/{signalement}/prise-en-charge" avec "{\"suite\":\"Appel à la fille\"}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Appel à la fille"
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/signalements/{signalement}/prise-en-charge" avec "{\"suite\":\"Encore\"}"
    Alors les partenaires répondent 422
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/signalements/{signalement}/prise-en-charge" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand Julie appelle les partenaires en POST "/api/mandats-partenaires/signalements/{signalement}/prise-en-charge" avec "{\"suite\":\"x\"}"
    Alors les partenaires répondent 403
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/signalements/{inconnu}/prise-en-charge" avec "{\"suite\":\"x\"}"
    Alors les partenaires répondent 404

  Scénario: CE-17 — le partenaire voit et confirme la visite de son mandat
    Étant donné un mandat confié hier à l'EÉSAD de la Côte sur la demande de Louise
    Et une visite d'il y a deux heures planifiée sur la demande de Louise
    Quand Julie appelle les partenaires en GET "/api/services-rendus/partenaire/occurrences"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "{occurrence}"
    Quand l'intervenante appelle les partenaires en GET "/api/services-rendus/partenaire/occurrences"
    Alors les partenaires répondent 403
    Quand Paul appelle les partenaires en GET "/api/services-rendus/occurrences/{occurrence}"
    Alors les partenaires répondent 404
    Quand Julie appelle les partenaires en POST "/api/services-rendus/occurrences/{occurrence}" avec "{\"mode\":\"PAR_LE_PARTENAIRE\",\"statut\":\"{realise}\",\"debut\":\"{debut}\",\"fin\":\"{fin}\"}"
    Alors les partenaires répondent 201
    Et la réponse des partenaires contient "PAR_LE_PARTENAIRE"

  Scénario: CE-18 — POST /api/mandats-partenaires/{mandat}/fin
    Étant donné Julie a accepté l'orientation
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/fin" avec "{\"motif\":\"Service terminé\"}"
    Alors les partenaires répondent 200
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/fin" avec "{\"motif\":\"Encore\"}"
    Alors les partenaires répondent 422
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/fin" avec "{pas du json"
    Alors les partenaires répondent 400
    Quand Julie appelle les partenaires en POST "/api/mandats-partenaires/{mandat}/fin" avec "{\"motif\":\"x\"}"
    Alors les partenaires répondent 403
    Quand l'intervenante appelle les partenaires en POST "/api/mandats-partenaires/{inconnu}/fin" avec "{\"motif\":\"x\"}"
    Alors les partenaires répondent 404
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/messages" avec "{\"texte\":\"x\"}"
    Alors les partenaires répondent 422

  Scénario: CE-19 — GET /api/administration/regles-des-types-de-partenaires
    Quand l'administration appelle les partenaires en GET "/api/administration/regles-des-types-de-partenaires"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "CONFIRMATION_DES_SERVICES"
    Et la réponse des partenaires contient "Règles ouvertes d'essai"
    Quand le pilotage appelle les partenaires en GET "/api/administration/regles-des-types-de-partenaires"
    Alors les partenaires répondent 403
    Quand Julie appelle les partenaires en GET "/api/administration/regles-des-types-de-partenaires"
    Alors les partenaires répondent 403

  Scénario: CE-20 — GET /api/administration/regles-des-types-de-partenaires/{type}/versions
    Quand l'administration appelle les partenaires en GET "/api/administration/regles-des-types-de-partenaires/{type}/versions"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Règles ouvertes d'essai"
    Quand le pilotage appelle les partenaires en GET "/api/administration/regles-des-types-de-partenaires/{type}/versions"
    Alors les partenaires répondent 403
    Quand l'administration appelle les partenaires en GET "/api/administration/regles-des-types-de-partenaires/{inconnu}/versions"
    Alors les partenaires répondent 404

  Scénario: CE-21 — POST /api/administration/regles-des-types-de-partenaires/{type}/versions
    Étant donné Julie a accepté l'orientation
    Quand l'administration appelle les partenaires en POST "/api/administration/regles-des-types-de-partenaires/{type}/versions" avec "{\"fonctions\":[\"ORIENTATIONS\"],\"secondFacteur\":\"APPLICATION_D_AUTHENTIFICATION\",\"plages\":[{\"jours\":[\"MONDAY\",\"TUESDAY\",\"WEDNESDAY\",\"THURSDAY\",\"FRIDAY\",\"SATURDAY\",\"SUNDAY\"],\"debut\":\"00:00\",\"fin\":\"23:59\"}],\"approbationDesServicesDeclares\":true,\"motif\":\"Orientations seulement\"}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Orientations seulement"
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/mandats/{mandat}/messages" avec "{\"texte\":\"Première visite faite.\"}"
    Alors les partenaires répondent 403
    Et la réponse des partenaires contient "MESSAGES"
    Quand l'administration appelle les partenaires en POST "/api/administration/regles-des-types-de-partenaires/{type}/versions" avec "{\"fonctions\":[],\"approbationDesServicesDeclares\":true,\"motif\":\"x\"}"
    Alors les partenaires répondent 400
    Quand le pilotage appelle les partenaires en POST "/api/administration/regles-des-types-de-partenaires/{type}/versions" avec "{\"secondFacteur\":\"APPLICATION_D_AUTHENTIFICATION\",\"approbationDesServicesDeclares\":true,\"motif\":\"x\"}"
    Alors les partenaires répondent 403
    Quand l'administration appelle les partenaires en POST "/api/administration/regles-des-types-de-partenaires/{inconnu}/versions" avec "{\"secondFacteur\":\"APPLICATION_D_AUTHENTIFICATION\",\"approbationDesServicesDeclares\":true,\"motif\":\"x\"}"
    Alors les partenaires répondent 404
    Quand l'administration appelle les partenaires en POST "/api/administration/regles-des-types-de-partenaires/{type}/versions" avec "{\"fonctions\":[\"TOUT\"],\"secondFacteur\":\"APPLICATION_D_AUTHENTIFICATION\",\"approbationDesServicesDeclares\":true,\"motif\":\"x\"}"
    Alors les partenaires répondent 422

  Scénario: CE-22 — GET /api/mandats-partenaires/demandes/{demande}/historique (US-599, addenda 2 Q21)
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/commentaires" avec "{\"texte\":\"Quels jours?\"}"
    Alors les partenaires répondent 200
    Quand Julie appelle les partenaires en POST "/api/portail-partenaire/orientations/{orientation}/reponse" avec "{\"statut\":\"ACCEPTEE\"}"
    Alors les partenaires répondent 200
    Quand l'intervenante appelle les partenaires en GET "/api/mandats-partenaires/demandes/{demande}/historique"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "ORIENTATION_PROPOSEE"
    Et la réponse des partenaires contient "Quels jours?"
    Et la réponse des partenaires contient "ORIENTATION_ACCEPTEE"
    Et la réponse des partenaires contient "EÉSAD de la Côte"
    Quand Julie appelle les partenaires en GET "/api/mandats-partenaires/demandes/{demande}/historique"
    Alors les partenaires répondent 403
    Quand l'intervenante appelle les partenaires en GET "/api/mandats-partenaires/demandes/{inconnu}/historique"
    Alors les partenaires répondent 404
    Quand l'intervenante appelle les partenaires en GET "/api/mandats-partenaires/demandes/pas-un-identifiant/historique"
    Alors les partenaires répondent 404

  Scénario: CE-23 — GET /api/portail-partenaire/orientations/{orientation}/historique (US-599, addenda 2 Q21)
    Quand Julie appelle les partenaires en GET "/api/portail-partenaire/orientations/{orientation}/historique"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "ORIENTATION_PROPOSEE"
    Quand l'intervenante appelle les partenaires en GET "/api/portail-partenaire/orientations/{orientation}/historique"
    Alors les partenaires répondent 403
    Quand Paul appelle les partenaires en GET "/api/portail-partenaire/orientations/{orientation}/historique"
    Alors les partenaires répondent 404
    Quand Julie appelle les partenaires en GET "/api/portail-partenaire/orientations/{inconnu}/historique"
    Alors les partenaires répondent 404

  Scénario: CE-24 — plusieurs responsables d'un partenaire (US-620, critère 8.1)
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/versions" avec "{\"nom\":\"EÉSAD de la Côte\",\"type\":\"{type}\",\"telephone\":\"418-555-0101\",\"territoires\":[\"GASPE\"],\"services\":[\"{service}\"],\"responsables\":[{\"nom\":\"Julie Cyr\",\"fonction\":\"Directrice\",\"telephone\":\"418-555-0102\"},{\"nom\":\"Marc Roy\",\"fonction\":\"Coordonnateur\",\"courriel\":\"marc@cote.ca\"},{\"nom\":\"Lise Poirier\",\"telephone\":\"418-555-0103\"}]}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Coordonnateur"
    Quand l'intervenante appelle les partenaires en GET "/api/partenaires/{partenaire}"
    Alors les partenaires répondent 200
    Et la réponse des partenaires contient "Julie Cyr"
    Et la réponse des partenaires contient "marc@cote.ca"
    Et la réponse des partenaires contient "Lise Poirier"
    Quand le pilotage appelle les partenaires en POST "/api/partenaires/{partenaire}/versions" avec "{\"nom\":\"EÉSAD de la Côte\",\"type\":\"{type}\",\"telephone\":\"418-555-0101\",\"territoires\":[\"GASPE\"],\"services\":[\"{service}\"],\"responsables\":[{\"nom\":\"R1\",\"telephone\":\"418-555-0101\"},{\"nom\":\"R2\",\"telephone\":\"418-555-0102\"},{\"nom\":\"R3\",\"telephone\":\"418-555-0103\"},{\"nom\":\"R4\",\"telephone\":\"418-555-0104\"},{\"nom\":\"R5\",\"telephone\":\"418-555-0105\"},{\"nom\":\"R6\",\"telephone\":\"418-555-0106\"},{\"nom\":\"R7\",\"telephone\":\"418-555-0107\"},{\"nom\":\"R8\",\"telephone\":\"418-555-0108\"},{\"nom\":\"R9\",\"telephone\":\"418-555-0109\"},{\"nom\":\"R10\",\"telephone\":\"418-555-0110\"},{\"nom\":\"R11\",\"telephone\":\"418-555-0111\"}]}"
    Alors les partenaires répondent 422

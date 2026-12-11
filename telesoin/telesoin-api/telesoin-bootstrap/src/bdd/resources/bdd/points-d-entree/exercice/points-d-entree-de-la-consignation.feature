# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-points-d-entree-de-la-consignation.md
Fonctionnalité: Points d'entrée de la consignation par champ d'exercice (Devis 4.1, 4.6, 4.7, ADR-0039)
  Règles par type de note et par formulaire, champs d'exercice des comptes, addenda, notes tardives et
  corrections de fiches, de bout en bout sur PostgreSQL.

  Contexte:
    Étant donné un établissement neuf avec une infirmière et une travailleuse sociale de leur champ d'exercice

  Scénario: CE-01 — l'administration réserve la visite à domicile aux infirmières
    Quand l'administration réserve le type "VISITE_A_DOMICILE" au champ "INFIRMIERE", motif facultatif
    Alors la consignation répond 200
    Et la règle relue nomme le champ "INFIRMIERE"

  Scénario: CE-02 — une nature inconnue est refusée à la frontière
    Quand l'administration définit une règle de nature "INCONNUE"
    Alors la consignation répond 400

  Scénario: CE-03 — une intervenante ne définit pas de règle
    Quand l'infirmière définit une règle pour le type "VISITE_A_DOMICILE"
    Alors la consignation répond 403

  Scénario: CE-04 — un champ inconnu est introuvable
    Quand l'administration réserve le type "VISITE_A_DOMICILE" à un champ inconnu
    Alors la consignation répond 404

  Scénario: CE-05 — l'administration relit les règles
    Étant donné le type "VISITE_A_DOMICILE" réservé au champ "INFIRMIERE"
    Quand l'administration lit les règles de consignation
    Alors la consignation répond 200
    Et une règle de nature "TYPE_DE_NOTE" y figure

  Scénario: CE-06 — une intervenante ne lit pas les règles
    Quand l'infirmière lit les règles de consignation
    Alors la consignation répond 403

  Scénario: CE-07 — l'administration attribue un champ de plus
    Quand l'administration attribue le champ "INFIRMIERE" à la travailleuse sociale
    Alors la consignation répond 200
    Et le compte détient les champs "INFIRMIERE,TRAVAILLEUR_SOCIAL"

  Scénario: CE-08 — un champ mal formé est refusé à la frontière
    Quand l'administration attribue un champ mal formé à la travailleuse sociale
    Alors la consignation répond 400

  Scénario: CE-09 — une intervenante n'attribue aucun champ
    Quand l'infirmière attribue le champ "INFIRMIERE" à la travailleuse sociale
    Alors la consignation répond 403

  Scénario: CE-10 — un compte inconnu est introuvable à l'attribution
    Quand l'administration attribue le champ "INFIRMIERE" à un compte inconnu
    Alors la consignation répond 404

  Scénario: CE-11 — l'administration retire un champ
    Quand l'administration retire le champ "INFIRMIERE" à l'infirmière
    Alors la consignation répond 200
    Et le compte ne détient aucun champ

  Scénario: CE-12 — une intervenante ne retire aucun champ
    Quand l'infirmière retire le champ "INFIRMIERE" à l'infirmière
    Alors la consignation répond 403

  Scénario: CE-13 — un compte inconnu est introuvable au retrait
    Quand l'administration retire le champ "INFIRMIERE" à un compte inconnu
    Alors la consignation répond 404

  Scénario: CE-14 — l'administration lit les champs d'un compte
    Quand l'administration lit les champs de l'infirmière
    Alors la consignation répond 200
    Et le compte détient les champs "INFIRMIERE"

  Scénario: CE-15 — une intervenante ne lit pas les champs d'un compte
    Quand l'infirmière lit les champs de l'infirmière
    Alors la consignation répond 403

  Scénario: CE-16 — les champs d'un compte inconnu sont introuvables
    Quand l'administration lit les champs d'un compte inconnu
    Alors la consignation répond 404

  Scénario: CE-17 — la travailleuse sociale ne se voit pas proposer la visite réservée
    Étant donné le type "VISITE_A_DOMICILE" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale demande ses types de note permis
    Alors la consignation répond 200
    Et le type "APPEL_TELEPHONIQUE" est proposé, non le type "VISITE_A_DOMICILE"

  Scénario: CE-18 — un usager ne demande pas de types permis
    Quand un usager demande ses types de note permis
    Alors la consignation répond 403

  Scénario: CE-19 — l'infirmière consigne une visite réservée à son champ
    Étant donné le type "VISITE_A_DOMICILE" réservé au champ "INFIRMIERE"
    Et un usager suivi dans l'établissement
    Quand l'infirmière consigne une note de type "VISITE_A_DOMICILE"
    Alors la consignation répond 201

  Scénario: CE-20 — la travailleuse sociale ne consigne pas la visite réservée
    Étant donné le type "VISITE_A_DOMICILE" réservé au champ "INFIRMIERE"
    Et un usager suivi dans l'établissement
    Quand la travailleuse sociale consigne une note de type "VISITE_A_DOMICILE"
    Alors la consignation répond 403

  Scénario: CE-21 — un addenda se lit avec la note, sans la rectifier
    Étant donné un usager suivi dans l'établissement
    Et une note de type "APPEL_TELEPHONIQUE" consignée par l'infirmière
    Quand l'infirmière ajoute l'addenda "Résultat de laboratoire reçu : normal."
    Alors la consignation répond 201
    Et la note relue porte l'addenda "Résultat de laboratoire reçu : normal.", sans être rectifiée

  Scénario: CE-22 — un addenda vide est refusé à la frontière
    Étant donné un usager suivi dans l'établissement
    Et une note de type "APPEL_TELEPHONIQUE" consignée par l'infirmière
    Quand l'infirmière ajoute l'addenda ""
    Alors la consignation répond 400

  Scénario: CE-23 — un usager n'ajoute pas d'addenda
    Étant donné un usager suivi dans l'établissement
    Et une note de type "APPEL_TELEPHONIQUE" consignée par l'infirmière
    Quand un usager ajoute un addenda à la note
    Alors la consignation répond 403

  Scénario: CE-24 — l'addenda d'une note inconnue est introuvable
    Quand l'infirmière ajoute un addenda à une note inconnue
    Alors la consignation répond 404

  Scénario: CE-25 — une rectification sans motif quand la règle le rend facultatif
    Étant donné le motif rendu facultatif pour le type "APPEL_TELEPHONIQUE"
    Et un usager suivi dans l'établissement
    Et une note de type "APPEL_TELEPHONIQUE" consignée par l'infirmière
    Quand l'infirmière rectifie la note sans motif
    Alors la consignation répond 201

  Scénario: CE-26 — sans règle, une rectification sans motif est refusée
    Étant donné un usager suivi dans l'établissement
    Et une note de type "APPEL_TELEPHONIQUE" consignée par l'infirmière
    Quand l'infirmière rectifie la note sans motif
    Alors la consignation répond 422

  Scénario: CE-27 — une note consignée trois jours après l'intervention est signalée tardive
    Étant donné un usager suivi dans l'établissement
    Et une note de type "APPEL_TELEPHONIQUE" réalisée il y a 3 jours, consignée par l'infirmière
    Quand l'infirmière lit les notes de l'usager
    Alors la consignation répond 200
    Et la note lue est tardive, motif de correction exigé

  Scénario: CE-28 — une fiche se corrige par une fiche nouvelle, liée et motivée
    Étant donné une fiche du formulaire "EVAL-D2" remplie par l'infirmière
    Quand l'infirmière corrige la fiche avec le motif "Modalité mal saisie"
    Alors la consignation répond 201
    Et la fiche d'origine est corrigée par la nouvelle, qui porte le motif "Modalité mal saisie"

  Scénario: CE-29 — une correction sans motif est refusée par défaut
    Étant donné une fiche du formulaire "EVAL-D2" remplie par l'infirmière
    Quand l'infirmière corrige la fiche sans motif
    Alors la consignation répond 422

  Scénario: CE-30 — une correction sans réponses est refusée à la frontière
    Étant donné une fiche du formulaire "EVAL-D2" remplie par l'infirmière
    Quand l'infirmière envoie une correction sans réponses
    Alors la consignation répond 400

  Scénario: CE-31 — la travailleuse sociale ne corrige pas une fiche d'un formulaire réservé
    Étant donné une fiche du formulaire "EVAL-D2" remplie par l'infirmière
    Et le formulaire "EVAL-D2" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale corrige la fiche avec le motif "Erreur"
    Alors la consignation répond 403

  Scénario: CE-32 — la correction d'une fiche inconnue est introuvable
    Étant donné un usager suivi dans l'établissement
    Quand l'infirmière corrige une fiche inconnue
    Alors la consignation répond 404

  Scénario: CE-33 — un formulaire réservé n'est offert qu'à son champ
    Étant donné le formulaire "EVAL-D2" publié pour l'intervenant
    Et le formulaire "EVAL-D2" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale demande les formulaires offerts
    Alors la consignation répond 200
    Et le formulaire "EVAL-D2" n'est pas offert
    Quand l'infirmière demande les formulaires offerts
    Alors le formulaire "EVAL-D2" est offert

  Scénario: CE-34 — la travailleuse sociale ne remplit pas un formulaire réservé
    Étant donné le formulaire "EVAL-D2" publié pour l'intervenant
    Et le formulaire "EVAL-D2" réservé au champ "INFIRMIERE"
    Et un usager suivi dans l'établissement
    Quand la travailleuse sociale remplit le formulaire "EVAL-D2"
    Alors la consignation répond 403

  # Lot D3 (Devis 4.1 et 4.9, ADR-0056) : plans et mesures sous les mêmes règles, catalogue vérifié, ciblage des
  # types de plan.

  Scénario: CE-35 — l'administration lit ce qu'une règle peut désigner, plans et paramètres compris
    Étant donné le formulaire "EVAL-D2" publié pour l'intervenant
    Quand l'administration lit les références consignables
    Alors la consignation répond 200
    Et les références couvrent les natures "TYPE_DE_NOTE,FICHE_DE_FORMULAIRE,TYPE_DE_PLAN,PARAMETRE_DE_MESURE"

  Scénario: CE-36 — une intervenante ne lit pas les références consignables
    Quand l'infirmière lit les références consignables
    Alors la consignation répond 403

  Scénario: CE-37 — un code de formulaire absent du catalogue est refusé en clair
    Quand l'administration réserve le formulaire "INEXISTANT" au champ "INFIRMIERE"
    Alors la consignation répond 422
    Et le refus dit "n'existe pas au catalogue"

  Scénario: CE-38 — un type de plan réservé ne s'ouvre que par son champ
    Étant donné le type de plan "PTI" réservé au champ "INFIRMIERE"
    Et un usager suivi dans l'établissement
    Quand la travailleuse sociale ouvre un plan de type "PTI"
    Alors la consignation répond 403
    Et le refus dit "rédiger ce type de plan d'intervention"
    Quand l'infirmière ouvre un plan de type "PTI"
    Alors la consignation répond 201

  Scénario: CE-39 — les types de plan proposés disent pourquoi un type ne l'est pas
    Étant donné le type de plan "PTI" réservé au champ "INFIRMIERE"
    Et un usager suivi dans l'établissement
    Quand la travailleuse sociale demande les types de plan proposés
    Alors la consignation répond 200
    Et le type de plan "PTI" n'est pas proposé, pour le motif "réservé par l'établissement à d'autres champs d'exercice"

  Scénario: CE-40 — un usager ne demande pas les types de plan proposés
    Étant donné un usager suivi dans l'établissement
    Quand un usager demande les types de plan proposés
    Alors la consignation répond 403

  Scénario: CE-41 — un paramètre réservé ne se saisit que par son champ
    Étant donné le paramètre "GLYCEMIE" réservé au champ "INFIRMIERE"
    Et un usager suivi dans l'établissement
    Quand la travailleuse sociale saisit une glycémie pour l'usager
    Alors la consignation répond 403
    Et le refus dit "saisir ce paramètre pour un usager"
    Quand l'infirmière saisit une glycémie pour l'usager
    Alors la consignation répond 201

  Scénario: CE-42 — le pilotage cible un type de plan, qui n'est plus proposé hors de sa profession
    Étant donné un usager suivi dans l'établissement
    Quand le pilotage cible le type de plan "PI" sur la profession "INFIRMIERE"
    Alors la consignation répond 200
    Quand le pilotage lit les ciblages des types de plan
    Alors la consignation répond 200
    Et le ciblage du type de plan "PI" nomme la profession "INFIRMIERE"
    Quand la travailleuse sociale demande les types de plan proposés
    Alors le type de plan "PI" n'est pas proposé, pour le motif "profession hors de : INFIRMIERE"
    Quand la travailleuse sociale ouvre un plan de type "PI"
    Alors la consignation répond 422

  Scénario: CE-43 — un code de ciblage inconnu est refusé
    Quand le pilotage cible le type de plan "PI" sur la profession "PLOMBIER"
    Alors la consignation répond 422

  Scénario: CE-44 — une intervenante ne cible ni ne lit les ciblages
    Quand l'infirmière cible le type de plan "PI" sur la profession "INFIRMIERE"
    Alors la consignation répond 403
    Quand l'infirmière lit les ciblages des types de plan
    Alors la consignation répond 403

  Scénario: CE-45 — la fiche d'une version retirée se relit sur sa version et se corrige encore (US-620, critère 4.6)
    Étant donné une fiche du formulaire "EVAL-D2" remplie par l'infirmière
    Et la version 1 du formulaire "EVAL-D2" retirée par le pilotage
    Quand l'infirmière demande la version de la fiche
    Alors la consignation répond 200
    Et la version lue est la version 1 du formulaire "EVAL-D2", avec la question "MODALITE"
    Quand l'infirmière corrige la fiche avec le motif "Modalité mal saisie"
    Alors la consignation répond 201
    Et la fiche d'origine est corrigée par la nouvelle, qui porte le motif "Modalité mal saisie"

  Scénario: CE-46 — la version d'une fiche : refus par défaut, fiche inconnue, champ réservé
    Étant donné une fiche du formulaire "EVAL-D2" remplie par l'infirmière
    Quand un usager demande la version de la fiche
    Alors la consignation répond 403
    Quand l'infirmière demande la version d'une fiche inconnue
    Alors la consignation répond 404
    Quand l'infirmière demande la version d'une fiche illisible
    Alors la consignation répond 400
    Étant donné le formulaire "EVAL-D2" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale demande la version de la fiche
    Alors la consignation répond 403

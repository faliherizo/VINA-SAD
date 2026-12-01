# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-561-points-d-entree-de-la-medication-en-sad.md
@US-561
Fonctionnalité: Points d'entrée de la médication en SAD (US-561, addenda 1 Q40)
  Les administrations consignées et le suivi infirmier de la médication, de bout en bout sur PostgreSQL : droits,
  champ d'exercice, cloisonnement, suites versées au volet allergique et aux tâches, circuit pharmaceutique exclu.

  Contexte:
    Étant donné un établissement neuf où Rita prend du Metoprolol par voie orale

  Scénario: CE-01 — l'intervenante lit la médication en SAD
    Quand l'intervenante lit la médication en SAD de Rita
    Alors la médication en SAD répond 200
    Et la réponse de la médication en SAD contient "Metoprolol 50 mg"
    Et la réponse de la médication en SAD contient "Refus de la personne"

  Scénario: CE-02 — une prise prévue est à faire
    Quand l'intervenante prévoit une prise de Metoprolol à 8 h
    Alors la médication en SAD répond 201
    Et la réponse de la médication en SAD contient "A_FAIRE"

  Scénario: CE-03 — une prise donnée documente la prise prévue
    Étant donné une prise de Metoprolol prévue à 8 h pour Rita
    Quand l'intervenante consigne la prise de 8 h donnée
    Alors la médication en SAD répond 201
    Et la réponse de la médication en SAD contient "REALISEE"

  Scénario: CE-04 — une prise non donnée sans motif est refusée en clair
    Quand l'intervenante consigne une prise non donnée sans motif
    Alors la médication en SAD répond 422
    Et la réponse de la médication en SAD contient "Une prise non donnée dit pourquoi; elle n'a pas d'heure d'administration."

  Scénario: CE-05 — le pilotage ne consigne pas d'administration
    Quand le pilotage consigne une prise de Metoprolol donnée
    Alors la médication en SAD répond 403

  Scénario: CE-06 — l'acte délégué hors du champ d'exercice est refusé au serveur
    Étant donné la voie orale réservée par l'administration au champ "INFIRMIERE"
    Quand l'intervenante consigne une prise de Metoprolol donnée
    Alors la médication en SAD répond 403
    Et la réponse de la médication en SAD contient "ne vous permet pas de administrer un médicament par cette voie"

  Scénario: CE-07 — une réaction est versée au volet allergique et une tâche assure la suite
    Quand l'intervenante consigne une réaction "Urticaire" au Metoprolol, versée au volet, avec une suite
    Alors la médication en SAD répond 201
    Et le volet allergique de Rita porte "Metoprolol"
    Et une tâche d'origine "MEDICATION" est ouverte pour Rita

  Scénario: CE-08 — un écart d'adhésion sans intervention est refusé
    Quand l'intervenante consigne l'adhésion "REFUS" sans intervention
    Alors la médication en SAD répond 422
    Et la réponse de la médication en SAD contient "appellent une intervention : dites ce qui a été fait."

  Scénario: CE-09 — un autre établissement ne lit rien
    Quand l'intervenante d'un autre établissement lit la médication en SAD de Rita
    Alors la médication en SAD répond 200
    Et la réponse de la médication en SAD ne contient pas "Metoprolol"
    Et la réponse de la médication en SAD ne porte aucune administration ni aucun suivi

  Scénario: CE-10 — le circuit pharmaceutique est hors périmètre
    Quand l'intervenante consigne une prise donnée en y joignant une validation, une préparation et une distribution
    Alors la médication en SAD répond 201
    Et la réponse de la médication en SAD ne contient pas "pharmac"
    Et la réponse de la médication en SAD ne contient pas "distribution"
    Quand l'intervenante demande une validation pharmaceutique
    Alors la médication en SAD est refusée

  Scénario: CE-11 — la lecture est journalisée
    Quand l'intervenante lit la médication en SAD de Rita
    Alors le journal porte "CONSULTER_LE_SUIVI_DE_LA_MEDICATION" pour Rita

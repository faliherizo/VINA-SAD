# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-461-veille-de-l-agenda-et-recus-de-livraison.md
Fonctionnalité: Veiller sur l'agenda entre deux plans, et relire les reçus de la passerelle mobile (US-461, critères 6.5 et 6.7)
  Un traitement planifié relève les interventions à venir non assignées ou en chevauchement, et les pousse une seule
  fois aux responsables de l'équipe. Les reçus de la passerelle mobile se relisent après l'acceptation : chaque issue
  s'ajoute au journal des livraisons, et l'appareil disparu perd son jeton.

  Contexte:
    Étant donné l'équipe SAD où "inf.b" planifie et "inf.a" intervient, avec une veille de 7 jours

  Scénario: CE-01 — une intervention de demain sans intervenant est signalée à la responsable
    Étant donné une visite demain à 10 h sans intervenant
    Quand la veille passe
    Alors "inf.b" a reçu 1 notification « Une intervention reste à planifier »
    Et "inf.a" n'a reçu aucune notification

  Scénario: CE-02 — une anomalie ne s'annonce qu'une fois
    Étant donné une visite demain à 10 h sans intervenant
    Quand la veille passe
    Et la veille passe
    Alors "inf.b" a reçu 1 notification « Une intervention reste à planifier »

  Scénario: CE-03 — un chevauchement est signalé
    Étant donné une visite demain à 14 h confiée à "inf.a"
    Et une visite demain à 14 h confiée à "inf.a"
    Quand la veille passe
    Alors "inf.b" a reçu 1 notification « Une intervention reste à planifier »

  Scénario: CE-04 — une anomalie résolue ne repousse rien
    Étant donné une visite demain à 10 h sans intervenant
    Et la veille est passée
    Quand la visite est confiée à "inf.a"
    Et la veille passe
    Alors "inf.b" a reçu 1 notification « Une intervention reste à planifier »

  Scénario: US-479 CE-01 — résolue puis revenue à l'identique, l'anomalie est de nouveau poussée
    Étant donné une visite demain à 10 h sans intervenant
    Et la veille est passée
    Quand la visite est confiée à "inf.a"
    Et la veille passe
    Et l'intervenant est retiré de la visite
    Et la veille passe
    Alors "inf.b" a reçu 2 notification « Une intervention reste à planifier »

  Scénario: US-479 CE-02 — revenue, elle ne se répète pas tant qu'elle dure
    Étant donné une visite demain à 10 h sans intervenant
    Et la veille est passée
    Quand la visite est confiée à "inf.a"
    Et la veille passe
    Et l'intervenant est retiré de la visite
    Et la veille passe
    Et la veille passe
    Et la veille passe
    Alors "inf.b" a reçu 2 notification « Une intervention reste à planifier »

  Scénario: US-479 CE-03 — signalée par le plan du jour, résolue puis revenue, elle est poussée par la veille
    Étant donné une visite demain à 10 h sans intervenant
    Et le dernier plan de routes de demain n'a pas pu la placer
    Et la veille est passée
    Quand la visite est confiée à "inf.a"
    Et la veille passe
    Et l'intervenant est retiré de la visite
    Et la veille passe
    Alors "inf.b" a reçu 1 notification « Une intervention reste à planifier »

  Scénario: CE-05 — hors de l'horizon, rien
    Étant donné une visite dans 10 jours à 10 h sans intervenant
    Quand la veille passe
    Alors "inf.b" n'a reçu aucune notification

  Scénario: CE-11 — la fréquence de la veille est celle de l'établissement
    Étant donné une visite demain à 10 h sans intervenant
    Et l'établissement veille toutes les heures
    Quand la veille bat 15 minutes après l'heure
    Alors "inf.b" n'a reçu aucune notification
    Quand la veille bat 60 minutes après l'heure
    Alors "inf.b" a reçu 1 notification « Une intervention reste à planifier »

  Scénario: CE-06 — une intervention laissée par le plan du jour a déjà été signalée
    Étant donné une visite demain à 10 h sans intervenant
    Et le dernier plan de routes de demain n'a pas pu la placer
    Quand la veille passe
    Alors "inf.b" n'a reçu aucune notification

  Scénario: CE-07 — un reçu remis est consigné, le jeton reste
    Étant donné un envoi mobile accepté il y a 20 minutes pour l'appareil "ExponentPushToken[iphone]"
    Quand la passerelle rend le reçu "remis"
    Alors le journal des livraisons consigne "RECU_REMIS"
    Et l'appareil "ExponentPushToken[iphone]" est toujours enregistré

  Scénario: CE-08 — un appareil désinstallé perd son jeton
    Étant donné un envoi mobile accepté il y a 20 minutes pour l'appareil "ExponentPushToken[iphone]"
    Quand la passerelle rend le reçu "DeviceNotRegistered"
    Alors le journal des livraisons consigne "RECU_APPAREIL_PERIME"
    Et l'appareil "ExponentPushToken[iphone]" n'est plus enregistré

  Scénario: CE-09 — un reçu jamais rendu finit indisponible
    Étant donné un envoi mobile accepté il y a 60 minutes pour l'appareil "ExponentPushToken[iphone]"
    Quand la passerelle ne rend pas le reçu
    Alors le journal des livraisons ne consigne rien
    Quand un jour a passé et la passerelle ne rend toujours pas le reçu
    Alors le journal des livraisons consigne "RECU_INDISPONIBLE"

  Scénario: CE-10 — une passerelle injoignable ne consigne rien
    Étant donné un envoi mobile accepté il y a 20 minutes pour l'appareil "ExponentPushToken[iphone]"
    Quand la passerelle est injoignable
    Alors le journal des livraisons ne consigne rien
    Et le reçu reste à relire

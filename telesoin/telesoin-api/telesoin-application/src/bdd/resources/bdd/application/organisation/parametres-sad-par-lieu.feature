# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-613-parametres-sad-par-territoire-et-unite.md
Fonctionnalité: Les paramètres SAD réglables par territoire et par unité (US-613, critère 1.3)
  Cinq paramètres du soutien à domicile se règlent désormais par lieu, avec repli sur la valeur de l'établissement :
  la gravité des conflits de planification et la tolérance d'écart de route, lues à l'unité de l'équipe; le seuil de
  note tardive et les délais cibles de prise en charge, lus au territoire de résidence de l'usager; la durée hors
  ligne du paquet de tournée, lue au port d'attache de l'intervenante. Territoire GASPE (unités CLSC-PAB et CLSC-GAS),
  territoire BAS; équipe « Nuit » à CLSC-PAB, équipe « Jour » à CLSC-GAS; inf.a part de CLSC-PAB, inf.b n'a pas de
  port d'attache; U1 réside en GASPE, U2 en BAS, U3 n'est rattaché à aucun territoire.

  Scénario: CE-01 — la gravité d'un conflit se lit à l'unité de l'équipe de l'occurrence
    Étant donné que le paramètre "conflitChevauchement" du module "planification" vaut "AVERTISSEMENT" pour l'établissement
    Et que le paramètre "conflitChevauchement" du module "planification" vaut "BLOCAGE" pour l'unité "CLSC-PAB"
    Alors un chevauchement dans l'équipe "Nuit" est un "BLOCAGE"
    Et un chevauchement dans l'équipe "Jour" est un "AVERTISSEMENT"

  Scénario: CE-02 — la tolérance d'écart de route : unité, puis territoire, puis établissement
    Étant donné que le paramètre "routeToleranceDEcartMinutes" du module "planification" vaut "15" pour l'établissement
    Et que le paramètre "routeToleranceDEcartMinutes" du module "planification" vaut "30" pour le territoire "GASPE"
    Et que le paramètre "routeToleranceDEcartMinutes" du module "planification" vaut "5" pour l'unité "CLSC-GAS"
    Alors la route de l'équipe "Nuit" tolère 30 minutes d'écart
    Et la route de l'équipe "Jour" tolère 5 minutes d'écart

  Scénario: CE-03 — le seuil de note tardive se lit au territoire de résidence de l'usager
    Étant donné que le paramètre "noteTardiveApresMinutes" du module "dossier-sante" vaut "1440" pour l'établissement
    Et que le paramètre "noteTardiveApresMinutes" du module "dossier-sante" vaut "240" pour le territoire "GASPE"
    Alors une note de "U1" est tardive après 240 minutes
    Et une note de "U2" est tardive après 1440 minutes
    Et une note de "U3" est tardive après 1440 minutes

  Scénario: CE-04 — les délais cibles se lisent au territoire de l'usager, d'un coup pour une page d'alertes
    Étant donné que le paramètre "delaiPriseEnChargeCritiqueMinutes" du module "telesurveillance" vaut "30" pour le territoire "GASPE"
    Quand on lit d'un coup les délais de prise en charge de "U1" et "U2"
    Alors une alerte "CRITIQUE" de "U1" est à prendre en charge en 30 minutes
    Et une alerte "CRITIQUE" de "U2" est à prendre en charge en 60 minutes
    Et une alerte "URGENTE" de "U1" est à prendre en charge en 240 minutes

  Scénario: CE-05 — la durée hors ligne se lit au port d'attache de l'intervenante
    Étant donné que le paramètre "tourneeConservationHeures" du module "terrain" vaut "24" pour l'établissement
    Et que le paramètre "tourneeConservationHeures" du module "terrain" vaut "8" pour l'unité "CLSC-PAB"
    Alors le paquet de tournée de "inf.a" se garde 8 heures hors ligne
    Et le paquet de tournée de "inf.b" se garde 24 heures hors ligne

  Scénario: CE-06 — revenir à la valeur héritée rend la main au niveau suivant
    Étant donné que le paramètre "noteTardiveApresMinutes" du module "dossier-sante" vaut "240" pour le territoire "GASPE"
    Et que le paramètre "noteTardiveApresMinutes" du module "dossier-sante" vaut "120" pour l'unité "CLSC-PAB"
    Et que le paramètre "noteTardiveApresMinutes" du module "dossier-sante" revient à la valeur héritée pour l'unité "CLSC-PAB"
    Alors une note de "U1" est tardive après 240 minutes

  Scénario: CE-07 — l'écran « Paramètres par territoire » expose les cinq paramètres, nommés
    Quand l'administration ouvre les paramètres par territoire
    Alors le module "planification" y offre "conflitChevauchement", nommé par son libellé, au choix "AVERTISSEMENT" ou "BLOCAGE"
    Et le module "planification" y offre "routeToleranceDEcartMinutes"
    Et le module "dossier-sante" y offre "noteTardiveApresMinutes"
    Et le module "telesurveillance" y offre "delaiPriseEnChargeCritiqueMinutes"
    Et le module "terrain" y offre "tourneeConservationHeures"
    Mais le module "terrain" n'y offre pas "tourneeJoursSuivants"

  Scénario: CE-08 — un paramètre qui vaut pour tout l'établissement ne se règle pas par lieu
    Quand l'administration fixe "tourneeJoursSuivants" du module "terrain" à "2" pour le territoire "GASPE"
    Alors le réglage local est refusé : "vaut pour tout l'établissement"

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-585-derogation-au-remplacement-et-au-transfert.md
Fonctionnalité: Dérogation aux conflits bloquants au remplacement et au transfert (Devis 2.7, 5.3, 5.5, 5.12, US-585)
  Comme à l'assignation, un conflit bloquant ne se lève au remplacement ou au transfert d'une charge que par une
  dérogation demandée en toutes lettres, par une personne qui en a la permission, avec un motif; le conflit levé
  garde sa gravité sur le participant consigné.

  Contexte:
    Étant donné une visite chez Louise mardi à 9 h assignée à inf.a, dans l'équipe SAD
    Et une consigne de sécurité qui exige deux intervenants chez Louise

  Scénario: CE-585-10 — un remplacement bloqué s'offre à la dérogation, jamais implicite
    Quand le pilotage remplace inf.a par inf.b avec un motif, sans demander la dérogation
    Alors le geste est bloqué, et la dérogation est offerte
    Et la visite est portée par "inf.a"

  Scénario: CE-585-11 — une dérogation au remplacement sans motif ne lève rien
    Quand le pilotage remplace inf.a par inf.b en demandant la dérogation sans motif
    Alors le geste est bloqué, et la dérogation est offerte
    Et la visite est portée par "inf.a"

  Scénario: CE-585-12 — le remplacement par dérogation se consigne avec la gravité du conflit
    Quand le pilotage remplace inf.a par inf.b en demandant la dérogation avec un motif
    Alors la visite est portée par "inf.b"
    Et inf.b est consignée sur la visite par dérogation, avec le motif et le conflit "DEUX_INTERVENANTS_REQUIS" en gravité BLOCAGE

  Scénario: CE-585-13 — sans la permission de déroger, le remplacement bloqué tient
    Quand un pilotage sans permission de déroger remplace inf.a par inf.b en demandant la dérogation avec un motif
    Alors le geste est bloqué, sans dérogation possible
    Et la visite est portée par "inf.a"

  Scénario: CE-585-14 — sans dérogation, l'occurrence bloquée reste en place au transfert; l'aperçu offre la dérogation
    Quand le pilotage demande l'aperçu du transfert en bloc d'inf.a à inf.b dès mardi
    Alors l'aperçu compte 0 élément transférable et 1 laissé en place
    Et l'aperçu offre la dérogation

  Scénario: CE-585-15 — l'aperçu par dérogation fait passer l'occurrence bloquée, sans rien écrire
    Quand le pilotage demande l'aperçu du transfert en bloc d'inf.a à inf.b dès mardi, par dérogation
    Alors l'aperçu compte 1 élément transférable et 0 laissé en place
    Et la visite est portée par "inf.a"

  Scénario: CE-585-16 — un transfert par dérogation sans motif ne lève rien
    Quand le pilotage transfère en bloc la charge d'inf.a à inf.b dès mardi par dérogation, sans motif
    Alors le geste est bloqué, et la dérogation est offerte
    Et la visite est portée par "inf.a"

  Scénario: CE-585-17 — le transfert par dérogation se consigne avec la gravité du conflit
    Quand le pilotage transfère en bloc la charge d'inf.a à inf.b dès mardi par dérogation, avec un motif
    Alors le rapport du transfert compte 1 élément transféré
    Et inf.b est consignée sur la visite par dérogation, avec le motif et le conflit "DEUX_INTERVENANTS_REQUIS" en gravité BLOCAGE

  Scénario: CE-585-18 — sans la permission de déroger, l'aperçu n'offre rien
    Quand un pilotage sans permission de déroger demande l'aperçu du transfert en bloc d'inf.a à inf.b dès mardi
    Alors l'aperçu n'offre pas la dérogation

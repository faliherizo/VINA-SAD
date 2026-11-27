# language: fr
Fonctionnalité: Les plans antérieurs au tracé reçoivent le leur, par une reprise idempotente et journalisée (US-539, critères 6.3, 6.6)
  Les routes planifiées avant le tracé (ADR-0104) sont reliées en segments droits. La reprise des tracés leur calcule,
  par lots bornés, le chemin qu'elles suivent sur le réseau routier : seule la géométrie s'ajoute, la version planifiée
  ne change pas, et l'écran dit quand le tracé a été reconstitué.

  Contexte:
    Étant donné que inf.a part du CLSC de Rimouski mardi, avec une visite au 12, rue des Érables
    Et que le plan de mardi a été établi avant le tracé des routes

  Scénario: CE-01 — la route reçoit son tracé, la version planifiée ne change pas
    Quand l'exploitation reprend les tracés manquants
    Alors le bilan de la reprise est "TERMINEE" avec 1 tracé(s) reconstitué(s)
    Et le plan de mardi montre le tracé de inf.a, reconstitué à l'instant de la reprise
    Et la version 1 du plan est restée telle qu'elle a été planifiée

  Scénario: CE-02 — une seconde reprise ne refait rien
    Étant donné que l'exploitation a repris les tracés manquants
    Quand l'exploitation reprend les tracés manquants
    Alors le bilan de la reprise est "TERMINEE" avec 0 tracé(s) reconstitué(s)
    Et le moteur d'itinéraires n'a tracé qu'une route

  Scénario: CE-03 — sans service d'itinéraires, la reprise ne fait rien et le dit
    Quand l'exploitation reprend les tracés manquants sans service d'itinéraires configuré
    Alors le bilan de la reprise est "MOTEUR_ABSENT" avec 0 tracé(s) reconstitué(s)
    Et aucun tracé n'est consigné
    Et le passage est journalisé

  Scénario: CE-04 — par lots bornés, la reprise reprend où elle s'est arrêtée
    Étant donné qu'un second plan de mardi a été établi avant le tracé des routes
    Quand l'exploitation reprend les tracés manquants par lots de 1
    Alors le bilan de la reprise est "A_POURSUIVRE" avec 1 tracé(s) reconstitué(s)
    Quand l'exploitation reprend les tracés manquants par lots de 1
    Alors le bilan de la reprise est "A_POURSUIVRE" avec 1 tracé(s) reconstitué(s)
    Quand l'exploitation reprend les tracés manquants par lots de 1
    Alors le bilan de la reprise est "TERMINEE" avec 0 tracé(s) reconstitué(s)

  Scénario: CE-05 — un service qui ne répond pas arrête le passage; le suivant reprend
    Quand l'exploitation reprend les tracés manquants alors que le service d'itinéraires ne répond pas
    Alors le bilan de la reprise est "MOTEUR_EN_DEFAUT" avec 0 tracé(s) reconstitué(s)
    Et aucun tracé n'est consigné
    Quand l'exploitation reprend les tracés manquants
    Alors le bilan de la reprise est "TERMINEE" avec 1 tracé(s) reconstitué(s)

  Scénario: CE-06 — sans la permission de reprise, refus
    Quand le pilotage, sans la permission de reprise, tente de reprendre les tracés
    Alors la reprise est refusée
    Et aucun tracé n'est consigné

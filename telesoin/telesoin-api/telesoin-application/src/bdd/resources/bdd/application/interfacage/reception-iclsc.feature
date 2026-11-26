# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-467-recevoir-d-i-clsc.md
Fonctionnalité: Réception depuis I-CLSC (Devis 19.8 et 3.1, US-467)
  I-CLSC dépose des lots TSI1; chaque fait est rapproché de l'usager par son identifiant I-CLSC, consigné au journal
  d'interface et proposé à l'équipe, qui l'accepte ou l'écarte. I-CLSC reste le système source.

  Contexte:
    Étant donné Louise porte à sa fiche l'identifiant I-CLSC "ICLSC-77"

  Scénario: CE-01 — un lot reçu propose ses faits à l'équipe
    Étant donné I-CLSC dépose le lot "L-1" : "DEMANDE" et "ASSIGNATION" pour "ICLSC-77"
    Quand la réception d'I-CLSC passe
    Alors le lot "L-1" est "TRAITE"
    Et 2 faits reçus d'I-CLSC attendent la décision de l'équipe
    Et le fichier du lot "L-1" est classé

  Scénario: CE-02 — le même lot redéposé est un doublon
    Étant donné I-CLSC dépose le lot "L-1" : "DEMANDE" et "ASSIGNATION" pour "ICLSC-77"
    Et la réception d'I-CLSC passe
    Et I-CLSC dépose le lot "L-1" : "DEMANDE" et "ASSIGNATION" pour "ICLSC-77"
    Quand la réception d'I-CLSC passe
    Alors le lot "L-1" compte 1 doublon
    Et 2 faits reçus d'I-CLSC attendent la décision de l'équipe

  Scénario: CE-03 — un fait sans usager se reprend une fois l'identifiant porté
    Étant donné I-CLSC dépose le lot "L-2" : "STATUT" et "EPISODE" pour "ICLSC-99"
    Quand la réception d'I-CLSC passe
    Alors le lot "L-2" est "EN_ERREUR"
    Et 0 fait reçu d'I-CLSC attend la décision de l'équipe
    Quand Paul porte l'identifiant I-CLSC "ICLSC-99" et le pilote reprend le lot "L-2"
    Alors le lot "L-2" est "TRAITE"
    Et 2 faits reçus d'I-CLSC attendent la décision de l'équipe

  Scénario: CE-04 — un lot altéré est rejeté entier
    Étant donné I-CLSC dépose le lot altéré "L-3"
    Quand la réception d'I-CLSC passe
    Alors le lot "L-3" est "REJETE"
    Et 0 fait reçu d'I-CLSC attend la décision de l'équipe

  Scénario: CE-05 — un identifiant I-CLSC accepté est porté à la fiche
    Étant donné I-CLSC dépose l'identifiant "ICLSC-55" pour le NAM de Paul
    Et la réception d'I-CLSC passe
    Quand le pilote accepte le fait reçu
    Alors la fiche de Paul porte l'identifiant I-CLSC "ICLSC-55"

  Scénario: CE-06 — écarter exige un motif
    Étant donné I-CLSC dépose le lot "L-1" : "DEMANDE" et "ASSIGNATION" pour "ICLSC-77"
    Et la réception d'I-CLSC passe
    Quand le pilote écarte le premier fait reçu sans motif
    Alors côté I-CLSC, le geste est refusé par la règle "exige un motif"

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-434-separation-des-taches.md
Fonctionnalité: La séparation des tâches entre permissions, et la matrice des rôles (Devis 18.8, US-434)
  L'établissement déclare les paires de permissions qu'une même personne ne peut détenir ensemble. Aucun rôle composé,
  et aucun cumul des rôles d'une personne, ne peut les réunir. La matrice des rôles se relit en entier.

  Contexte:
    Étant donné un établissement dont l'intervenante propose les épurations par son rôle de départ

  Scénario: CE-01 — sans règle, tout se compose
    Quand l'administration compose le rôle "TOUT" avec "conservation.epurations.proposer" et "conservation.epurations.approuver"
    Alors la composition est acceptée

  Scénario: CE-02 — un rôle ne réunit pas une paire séparée
    Étant donné que "conservation.epurations.proposer" et "conservation.epurations.approuver" sont déclarées incompatibles
    Quand l'administration compose le rôle "TOUT" avec "conservation.epurations.proposer" et "conservation.epurations.approuver"
    Alors la séparation des tâches refuse parce que "« conservation.epurations.approuver » et « conservation.epurations.proposer »"

  Scénario: CE-03 — le cumul des rôles d'une personne non plus
    Étant donné que "conservation.epurations.proposer" et "conservation.epurations.approuver" sont déclarées incompatibles
    Quand l'administration attribue à l'intervenante un rôle qui approuve les épurations
    Alors la séparation des tâches refuse parce que "le compte « inf.liaison »"

  Scénario: CE-04 — un rôle désactivé compte dans le cumul
    Étant donné que "conservation.epurations.proposer" et "conservation.epurations.approuver" sont déclarées incompatibles
    Et un technicien détient un rôle désactivé qui approuve les épurations
    Quand l'administration attribue au technicien un rôle qui propose les épurations
    Alors la séparation des tâches refuse parce que "le compte « tech.parc »"

  Scénario: CE-05 — une seule règle par paire
    Étant donné que "conservation.epurations.proposer" et "conservation.epurations.approuver" sont déclarées incompatibles
    Quand l'administration déclare incompatibles "conservation.epurations.approuver" et "conservation.epurations.proposer"
    Alors la séparation des tâches refuse parce que "déjà déclarées incompatibles"

  Scénario: CE-06 — pas de règle déjà violée
    Étant donné un rôle "TOUT" qui réunit "conservation.epurations.proposer" et "conservation.epurations.approuver"
    Quand l'administration déclare incompatibles "conservation.epurations.proposer" et "conservation.epurations.approuver"
    Alors la séparation des tâches refuse parce que "Le rôle « Rôle TOUT » réunit déjà"

  Scénario: CE-07 — la matrice des rôles
    Étant donné que "conservation.epurations.proposer" et "conservation.epurations.approuver" sont déclarées incompatibles
    Et un rôle "APPROUVE" qui réunit "conservation.epurations.approuver" et "conservation.calendrier.consulter"
    Quand l'administration exporte la matrice des rôles
    Alors la ligne de "conservation.epurations.approuver" porte "X" sous "APPROUVE" et cite "conservation.epurations.proposer"

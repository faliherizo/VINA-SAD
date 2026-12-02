# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-208-publier-un-cycle-de-vie.md
Fonctionnalité: Publier une version d'un cycle de vie (US-208, DYN-08, Devis 12.2)
  L'administration compose le cycle de vie des tâches et le publie en version immuable. La publication refuse ce qui
  bloquerait une tâche en production — un état inatteignable, un état sans sortie, une sortie d'un état terminal —, et
  une version publiée décide seule des gestes offerts.

  Contexte:
    Étant donné le cycle des tâches par défaut en composition

  Scénario: CE-01 — le cycle par défaut se publie
    Quand on le publie en version 2
    Alors la version 2 est publiée par "admin.capitale"
    Et son état initial est "À faire"

  Scénario: CE-02 — un état que rien n'atteint est refusé
    Étant donné l'état "A_VALIDER" libellé "À valider" de nature "EN_COURS" ajouté
    Quand on le publie en version 2
    Alors la publication du cycle est refusée : "« À valider » est inatteignable depuis l'état initial."

  Scénario: CE-03 — un état sans sortie est refusé
    Étant donné l'état "A_VALIDER" libellé "À valider" de nature "EN_COURS" ajouté
    Et la transition "FAIRE_VALIDER" de "A_FAIRE" vers "A_VALIDER" sous "prise-en-charge.taches.gerer"
    Quand on le publie en version 2
    Alors la publication du cycle est refusée : "« À valider » ne clôt pas le cycle mais n'a aucune sortie."

  Scénario: CE-04 — la nouvelle pratique s'ajoute par version
    Étant donné l'état "A_VALIDER" libellé "À valider" de nature "EN_COURS" ajouté
    Et la transition "FAIRE_VALIDER" de "A_FAIRE" vers "A_VALIDER" sous "prise-en-charge.taches.gerer"
    Et la transition "SOUMETTRE" de "A_VALIDER" vers "FAITE" sous "prise-en-charge.taches.gerer"
    Quand on le publie en version 2
    Alors la version 2 est publiée par "admin.capitale"
    Et depuis "A_VALIDER", les transitions offertes sont "SOUMETTRE"

  Scénario: CE-05 — un état terminal le reste
    Étant donné la transition "ROUVRIR" de "FAITE" vers "EN_COURS" sous "prise-en-charge.taches.gerer"
    Quand on le publie en version 2
    Alors la publication du cycle est refusée : "« Faite » clôt le cycle : aucune transition n'en part."

  Scénario: CE-06 — une transition s'exerce sous une permission réelle
    Étant donné la transition "REPRENDRE" de "EN_COURS" vers "A_FAIRE" sous "inconnue.permission"
    Quand on le publie en version 2
    Alors la publication du cycle est refusée : "La permission « inconnue.permission » n'est déclarée par aucun module."

  Scénario: CE-07 — le code lit la nature initiale
    Étant donné l'état initial "EN_COURS"
    Quand on le publie en version 2
    Alors la publication du cycle est refusée : "L'état initial est de nature « A_FAIRE »."

  Scénario: CE-08 — un code désigne un seul état
    Étant donné l'état "EN_COURS" libellé "En cours, encore" de nature "EN_COURS" ajouté
    Quand on le publie en version 2
    Alors la publication du cycle est refusée : "Deux états portent le code « EN_COURS »."

  Scénario: CE-09 — une version publiée décide des gestes offerts
    Quand on le publie en version 2
    Et on demande "ANNULER" depuis "FAITE"
    Alors le geste du cycle est refusé : "« ANNULER » n'est pas possible depuis « Faite »."

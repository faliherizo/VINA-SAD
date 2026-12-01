# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-556-circuit-de-signatures.md
Fonctionnalité: Circuit de signatures par groupes ordonnés (addenda 1 Q18 et Q25, ADR-0173)
  Après la signature de l'auteur, le document parcourt les étapes de son circuit dans l'ordre; chaque étape attend
  le nombre de signatures de son groupe, de personnes distinctes; un refus interrompt le circuit.

  Contexte:
    Étant donné un PSI signé par "inf.tremblay" dont le circuit exige 2 cosignatures de "SUPERVISION" puis l'équipe

  Scénario: CE-01 — une étape attend toutes ses signatures
    Quand "sup.roy" cosigne le PSI
    Alors l'étape 1 du PSI a reçu 1 signature sur 2
    Et rien n'est ouvert à "chef.cote" sur le PSI

  Scénario: CE-02 — une personne ne compte qu'une fois
    Étant donné "sup.roy" a cosigné le PSI
    Quand "sup.roy" cosigne le PSI
    Alors le geste sur le PSI est en conflit

  Scénario: CE-03 — l'équipe approuve après la supervision
    Étant donné "sup.roy" a cosigné le PSI
    Et "sup.leblanc" a cosigné le PSI
    Quand "chef.cote" approuve le PSI
    Alors le PSI est "SIGNE" et ses actes sont aux rangs "0, 1, 1, 2"

  Scénario: CE-04 — l'étape suivante attend la précédente
    Quand "chef.cote" approuve le PSI
    Alors le geste sur le PSI est refusé par la clé "refus.domaine.signature.circuit.etape-precedente"

  Scénario: CE-05 — un refus interrompt le circuit
    Étant donné "sup.roy" a cosigné le PSI
    Et "sup.leblanc" a cosigné le PSI
    Quand "chef.cote" refuse d'approuver le PSI au motif "Retour"
    Alors le PSI est "REFUSE" et aucune étape n'y est ouverte

  Scénario: CE-06 — la règle d'avant la matrice est un circuit équivalent
    Quand on lit la règle d'avant la matrice : cosignature par "SUPERVISION", approbation par "PILOTAGE"
    Alors son circuit est "1:COSIGNATURE:SUPERVISION:1, 2:APPROBATION:PILOTAGE:1"

  Scénario: CE-07 — la règle générale vaut tant que la règle propre n'est pas en vigueur
    Étant donné une règle générale en vigueur aujourd'hui et une règle propre au PSI en vigueur dans 10 jours
    Alors la règle applicable aujourd'hui est "générale"
    Et la règle applicable dans 10 jours est "propre"

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-556-circuit-de-signatures.md
Fonctionnalité: Circuit de signatures par groupes ordonnés, selon le type de plan (addenda 1 Q18 et Q25, ADR-0173)
  La matrice de l'établissement confie chaque type de plan à un circuit de N étapes ordonnées, chacune à un groupe
  (rôle ou équipe) avec le nombre de signatures qu'elle attend.

  Contexte:
    Étant donné une version de PTI rédigée par "inf.tremblay", deux superviseurs et une équipe de soins

  Scénario: CE-01 — la règle propre au type de plan s'applique
    Étant donné la matrice confie le "PTI" à 2 cosignatures de "SUPERVISION" puis à l'approbation de l'équipe
    Quand "inf.tremblay" lit le circuit du plan
    Alors le plan est à l'état "A_SIGNER" et ses étapes sont "A_VENIR, A_VENIR"

  Scénario: CE-02 — une étape attend toutes ses signatures, de personnes distinctes
    Étant donné la matrice confie le "PTI" à 2 cosignatures de "SUPERVISION" puis à l'approbation de l'équipe
    Et "inf.tremblay" a signé le plan du circuit
    Quand "sup.roy" cosigne le plan du circuit
    Alors le plan est à l'état "EN_ATTENTE_DE_COSIGNATURE" et ses étapes sont "OUVERTE, A_VENIR"
    Et "sup.roy" ne se voit offrir aucune action sur le plan du circuit
    Et "sup.leblanc" se voit offrir "COSIGNER" sur le plan du circuit

  Scénario: CE-03 — l'étape de l'équipe s'ouvre ensuite
    Étant donné la matrice confie le "PTI" à 2 cosignatures de "SUPERVISION" puis à l'approbation de l'équipe
    Et "inf.tremblay" a signé le plan du circuit
    Et "sup.roy" a cosigné le plan du circuit
    Et "sup.leblanc" a cosigné le plan du circuit
    Alors la file de "chef.cote" montre le plan à l'étape 2 du circuit
    Quand "chef.cote" approuve le plan du circuit
    Alors le plan est à l'état "SIGNE" et ses étapes sont "FAITE, FAITE"

  Scénario: CE-04 — hors du groupe de l'étape, l'acte est refusé
    Étant donné la matrice confie le "PTI" à 2 cosignatures de "SUPERVISION" puis à l'approbation de l'équipe
    Et "inf.tremblay" a signé le plan du circuit
    Et "sup.roy" a cosigné le plan du circuit
    Et "sup.leblanc" a cosigné le plan du circuit
    Quand "inf.dube" approuve le plan du circuit
    Alors l'acte du circuit est refusé pour accès

  Scénario: CE-05 — un refus interrompt le circuit
    Étant donné la matrice confie le "PTI" à 2 cosignatures de "SUPERVISION" puis à l'approbation de l'équipe
    Et "inf.tremblay" a signé le plan du circuit
    Quand "sup.roy" refuse de cosigner le plan du circuit
    Alors le plan est à l'état "REFUSE" et ses étapes sont "INTERROMPUE, INTERROMPUE"

  Scénario: CE-06 — une nouvelle version remet le circuit à zéro
    Étant donné la matrice confie le "PTI" à 2 cosignatures de "SUPERVISION" puis à l'approbation de l'équipe
    Et "inf.tremblay" a signé le plan du circuit
    Et "sup.roy" a cosigné le plan du circuit
    Quand le plan est révisé
    Alors "sup.leblanc" ne se voit offrir aucune action sur le plan du circuit
    Et la version 2 signée par "inf.tremblay" attend la cosignature de "sup.roy" depuis l'étape 1

  Scénario: CE-07 — sans règle propre en vigueur, la règle générale s'applique
    Étant donné la matrice confie le "PSI" à 2 cosignatures de "SUPERVISION" puis à l'approbation de l'équipe
    Et la règle générale exige la cosignature par "SUPERVISION"
    Quand "inf.tremblay" signe le plan du circuit
    Alors le circuit du plan compte 1 étape confiée à "SUPERVISION"

  Scénario: CE-08 — une étape ne nomme qu'un groupe actif
    Quand l'administratrice confie le "PTI" au rôle désactivé "ANCIEN"
    Alors la publication est refusée sous la clé "refus.application.signature.circuit.groupe-inactif"

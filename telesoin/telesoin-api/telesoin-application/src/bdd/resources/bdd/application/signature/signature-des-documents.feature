# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US408-signature-des-documents.md
Fonctionnalité: Signature des documents cliniques — cas d'utilisation (Devis 4.8, ADR-0041)
  Signer, cosigner, approuver et refuser selon la règle configurée, le rôle et la portée; la file de ce
  qui reste à décider; la configuration des règles.

  Contexte:
    Étant donné un établissement où "inf.tremblay" a rédigé une version de plan

  Scénario: CE-01 — seul l'auteur se voit offrir la signature
    Quand "inf.tremblay" lit l'état du plan
    Alors l'état est "NON_SIGNE" et les actions offertes sont "SIGNER"
    Et "chef.cote" ne se voit offrir aucune action

  Scénario: CE-02 — signature consignée au fuseau de l'établissement
    Quand "inf.tremblay" signe le plan
    Alors l'état est "SIGNE"
    Et la signature consigne "Julie Tremblay", le rôle "INTERVENANT" et l'heure locale "2026-11-19 10:00"

  Scénario: CE-03 — un document signé ne se signe pas deux fois
    Étant donné "inf.tremblay" a signé le plan
    Quand "inf.tremblay" signe le plan
    Alors le geste est en conflit

  Scénario: CE-04 — la file respecte le rôle exigé
    Étant donné une règle exige la cosignature par "SUPERVISION" et l'approbation par "PILOTAGE"
    Et "inf.tremblay" a signé le plan
    Alors la file de "sup.roy" montre le plan "à cosigner"
    Et la file de "chef.cote" est vide

  Scénario: CE-05 — approbation par le rôle exigé, file vidée
    Étant donné une règle exige la cosignature par "SUPERVISION" et l'approbation par "PILOTAGE"
    Et "inf.tremblay" a signé le plan
    Et "sup.roy" a cosigné le plan
    Alors la file de "chef.cote" montre le plan "à approuver"
    Quand "chef.cote" approuve le plan
    Alors l'état est "SIGNE"
    Et la file de "chef.cote" est vide

  Scénario: CE-06 — refus motivé lisible
    Étant donné une règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le plan
    Quand "sup.roy" refuse la cosignature du plan au motif "Objectif imprécis"
    Alors l'état est "REFUSE"
    Et le motif lu au document est "Objectif imprécis"

  Scénario: CE-07 — les rôles se relisent à chaque acte
    Étant donné une règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le plan
    Et le rôle "SUPERVISION" est retiré à "sup.roy"
    Quand "sup.roy" cosigne le plan
    Alors le geste est refusé pour accès
    Et la file de "sup.roy" est vide

  Scénario: CE-08 — permission de consulter les signatures exigée
    Quand "ins.lavoie" lit l'état du plan
    Alors le geste est refusé pour accès

  Scénario: CE-09 — une réponse de l'usager n'est pas un document signable
    Quand "inf.tremblay" lit l'état de la réponse de l'usager
    Alors le geste est introuvable

  Scénario: CE-10 — une règle n'exige qu'un rôle actif
    Quand l'administratrice publie une règle pour "version-de-plan" exigeant la cosignature par "ANCIEN"
    Alors le geste est refusé par une règle contenant "n'est pas un rôle actif"

  Scénario: CE-11 — un type sans source n'existe pas
    Quand l'administratrice publie une règle pour "note" exigeant la cosignature par "PILOTAGE"
    Alors le geste est introuvable

  Scénario: CE-12 — configurer les règles est réservé à l'administration
    Quand "inf.tremblay" lit les règles de signature
    Alors le geste est refusé pour accès

  Scénario: CE-13 — une note d'intervention se signe
    Quand "inf.tremblay" signe sa note d'intervention
    Alors l'état est "SIGNE"

  Scénario: CE-14 — un addenda se signe à part, sans changer la note
    Quand "inf.tremblay" signe l'addenda de sa note
    Alors l'état est "SIGNE"
    Et sa note d'intervention reste "NON_SIGNE"

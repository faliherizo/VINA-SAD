# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US408-signature-des-documents.md
Fonctionnalité: Signature, cosignature et approbation des documents cliniques (Devis 4.8, ADR-0041)
  L'auteur signe son document, ce qui en fige le contenu par son empreinte; selon la règle en vigueur
  ce jour-là, une autre personne du rôle exigé cosigne, puis approuve; un refus se motive et clôt le
  circuit.

  Contexte:
    Étant donné une version de plan rédigée par "inf.tremblay"

  Scénario: CE-01 — la signature fige le contenu par son empreinte
    Quand "inf.tremblay" signe le document
    Alors le document est "SIGNE"
    Et l'empreinte conservée est celle du contenu signé
    Et la signature consigne "Julie Tremblay", la qualité "INTERVENANT", la profession "Infirmière" et l'instant

  Scénario: CE-02 — seul l'auteur signe son document
    Quand "sup.roy" signe le document
    Alors l'acte est refusé pour accès

  Scénario: CE-03 — la règle du jour est figée à la signature
    Étant donné la règle exige la cosignature par "SUPERVISION"
    Quand "inf.tremblay" signe le document
    Alors le document est "EN_ATTENTE_DE_COSIGNATURE"
    Et l'étape "COSIGNATURE" est ouverte à "sup.roy"
    Et aucune étape n'est ouverte à "chef.cote"

  Scénario: CE-04 — cosignature par une autre personne du rôle exigé
    Étant donné la règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le document
    Quand "sup.roy" cosigne le document
    Alors le document est "SIGNE"
    Et le dernier acte est fait au titre de "SUPERVISION"

  Scénario: CE-05 — le rôle exigé décide
    Étant donné la règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le document
    Quand "chef.cote" cosigne le document
    Alors l'acte est refusé pour accès

  Scénario: CE-06 — l'auteur ne cosigne pas son propre document
    Étant donné la règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le document
    Quand "inf.tremblay" cosigne le document
    Alors l'acte est refusé pour accès

  Scénario: CE-07 — l'approbation attend la cosignature
    Étant donné la règle exige la cosignature par "SUPERVISION" et l'approbation par "PILOTAGE"
    Et "inf.tremblay" a signé le document
    Quand "chef.cote" approuve le document
    Alors l'acte est refusé par une règle contenant "attend d'abord sa cosignature"

  Scénario: CE-08 — circuit complet dans l'ordre
    Étant donné la règle exige la cosignature par "SUPERVISION" et l'approbation par "PILOTAGE"
    Et "inf.tremblay" a signé le document
    Et "sup.roy" a cosigné le document
    Quand "chef.cote" approuve le document
    Alors le document est "SIGNE"

  Scénario: CE-09 — un refus se motive
    Étant donné la règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le document
    Quand "sup.roy" refuse la cosignature au motif ""
    Alors l'acte est refusé par une règle contenant "se motive"

  Scénario: CE-10 — un refus clôt le circuit
    Étant donné la règle exige la cosignature par "SUPERVISION" et l'approbation par "PILOTAGE"
    Et "inf.tremblay" a signé le document
    Quand "sup.roy" refuse la cosignature au motif "Objectif imprécis"
    Alors le document est "REFUSE"
    Et "chef.cote" ne peut plus approuver : conflit

  Scénario: CE-11 — une étape décidée ne se redécide pas
    Étant donné la règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le document
    Et "sup.roy" a cosigné le document
    Quand "sup.autre" cosigne le document
    Alors l'acte est en conflit

  Scénario: CE-12 — une décision porte sur le contenu signé
    Étant donné la règle exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé le document
    Quand "sup.roy" cosigne un contenu modifié
    Alors l'acte est en conflit

  Scénario: CE-13 — configuration versionnée et datée
    Étant donné une version 1 de la règle en vigueur le "2026-11-19" sans cosignature
    Et une version 2 de la règle en vigueur le "2026-11-25" avec cosignature par "SUPERVISION"
    Alors la règle en vigueur le "2026-11-20" est la version 1
    Et la règle en vigueur le "2026-11-25" est la version 2

  Scénario: CE-14 — une règle ne s'applique pas rétroactivement
    Quand on publie aujourd'hui "2026-11-19" une règle en vigueur le "2026-11-18"
    Alors la publication est refusée par une règle contenant "rétroactivement"

  Scénario: CE-15 — cosignature et approbation suivent la signature de l'auteur
    Quand on exige une cosignature par "SUPERVISION" sans exiger la signature
    Alors la publication est refusée par une règle contenant "exigez d'abord la signature"

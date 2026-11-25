# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US408-points-d-entree-des-signatures.md
Fonctionnalité: Points d'entrée de la signature des documents cliniques (Devis 4.8, ADR-0041)
  Un scénario par réponse attendue de chaque adresse : succès, 400, 403, 404 et 409.

  Contexte:
    Étant donné un établissement neuf où "inf.bdd" a rédigé une version de plan pour un usager

  Scénario: CE-01 — lecture de l'état
    Quand "inf.bdd" lit l'état de signature du plan
    Alors la réponse est 200
    Et l'état lu est "NON_SIGNE" avec l'action "SIGNER"

  Scénario: CE-02 — usager mal formé
    Quand "inf.bdd" lit l'état de signature d'un usager mal formé
    Alors la réponse est 400

  Scénario: CE-03 — lecture sans permission
    Quand l'inscription lit l'état de signature du plan
    Alors la réponse est 403

  Scénario: CE-04 — lecture depuis un autre établissement
    Quand une intervenante d'un autre établissement lit l'état de signature du plan
    Alors la réponse est 404

  Scénario: CE-05 — signature consignée et journalisée
    Quand "inf.bdd" signe le plan
    Alors la réponse est 200
    Et l'état lu est "SIGNE"
    Et l'empreinte lue compte 64 caractères
    Et le journal compte l'acte "SIGNER_UN_DOCUMENT" pour l'usager

  Scénario: CE-06 — signer sans la permission
    Quand le pilotage signe le plan
    Alors la réponse est 403

  Scénario: CE-07 — signer un type inconnu
    Quand "inf.bdd" signe un document de type "note"
    Alors la réponse est 404

  Scénario: CE-08 — un document signé ne se signe pas deux fois
    Étant donné "inf.bdd" a signé le plan
    Quand "inf.bdd" signe le plan
    Alors la réponse est 409

  Scénario: CE-09 — cosignature par le rôle exigé
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand le pilotage cosigne le plan
    Alors la réponse est 200
    Et l'état lu est "SIGNE"

  Scénario: CE-10 — le rôle exigé décide
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand "inf.autre" cosigne le plan
    Alors la réponse est 403

  Scénario: CE-11 — cosigner une version inexistante
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Quand le pilotage cosigne une version inexistante
    Alors la réponse est 404

  Scénario: CE-12 — rien ne s'ajoute avant la signature
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Quand le pilotage cosigne le plan
    Alors la réponse est 409

  Scénario: CE-13 — approbation par le rôle exigé
    Étant donné une règle exige l'approbation par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand le pilotage approuve le plan
    Alors la réponse est 200
    Et l'état lu est "SIGNE"

  Scénario: CE-14 — approuver sans la permission
    Étant donné une règle exige l'approbation par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand l'inscription approuve le plan
    Alors la réponse est 403

  Scénario: CE-15 — approuver depuis un autre établissement
    Étant donné une règle exige l'approbation par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand le pilotage d'un autre établissement approuve le plan
    Alors la réponse est 404

  Scénario: CE-16 — une étape décidée ne se redécide pas
    Étant donné une règle exige l'approbation par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Et le pilotage a approuvé le plan
    Quand le pilotage approuve le plan
    Alors la réponse est 409

  Scénario: CE-17 — refus motivé
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand le pilotage refuse la cosignature au motif "Objectif imprécis"
    Alors la réponse est 200
    Et l'état lu est "REFUSE"

  Scénario: CE-18 — un refus se motive
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand le pilotage refuse la cosignature au motif ""
    Alors la réponse est 400

  Scénario: CE-19 — refuser sans la permission
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand l'inscription refuse la cosignature au motif "Non"
    Alors la réponse est 403

  Scénario: CE-20 — refuser un type inconnu
    Quand le pilotage refuse la cosignature d'un document de type "note"
    Alors la réponse est 404

  Scénario: CE-21 — un refus clôt le circuit
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Et le pilotage a refusé la cosignature au motif "Objectif imprécis"
    Quand le pilotage refuse la cosignature au motif "Encore"
    Alors la réponse est 409

  Scénario: CE-22 — file à cosigner
    Étant donné une règle exige la cosignature par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand le pilotage lit sa file de signatures
    Alors la réponse est 200
    Et la file montre le plan à l'étape "COSIGNATURE"

  Scénario: CE-23 — file sans permission
    Quand l'inscription lit sa file de signatures
    Alors la réponse est 403

  Scénario: CE-24 — l'administration lit les règles
    Quand l'administration lit les règles de signature
    Alors la réponse est 200
    Et les règles lues comptent 4 types et le rôle "PILOTAGE"

  Scénario: CE-25 — lire les règles sans permission
    Quand "inf.bdd" lit les règles de signature
    Alors la réponse est 403

  Scénario: CE-26 — publier une règle
    Quand l'administration publie une règle pour "version-de-plan" au motif "Supervision des stages"
    Alors la réponse est 201
    Et la règle en vigueur pour "version-de-plan" est la version 1

  Scénario: CE-27 — publier sans motif
    Quand l'administration publie une règle pour "version-de-plan" au motif ""
    Alors la réponse est 400

  Scénario: CE-28 — publier sans permission
    Quand "inf.bdd" publie une règle pour "version-de-plan"
    Alors la réponse est 403

  Scénario: CE-29 — publier pour un type inconnu
    Quand l'administration publie une règle pour "note" au motif "Essai"
    Alors la réponse est 404

  Scénario: CE-30 — vérification d'un plan signé, journalisée (US-444, ADR-0093)
    Étant donné "inf.bdd" a signé le plan
    Quand "inf.bdd" vérifie la signature du plan
    Alors la réponse est 200
    Et la vérification dit le contenu intact avec 1 sceau "interne" valide
    Et le journal compte l'acte "VERIFIER_UNE_SIGNATURE" pour l'usager

  Scénario: CE-31 — rien à vérifier avant la signature
    Quand "inf.bdd" vérifie la signature du plan
    Alors la réponse est 409

  Scénario: CE-32 — vérifier sans permission
    Étant donné "inf.bdd" a signé le plan
    Quand l'inscription vérifie la signature du plan
    Alors la réponse est 403

  Scénario: CE-33 — vérifier depuis un autre établissement
    Étant donné "inf.bdd" a signé le plan
    Quand une intervenante d'un autre établissement vérifie la signature du plan
    Alors la réponse est 404

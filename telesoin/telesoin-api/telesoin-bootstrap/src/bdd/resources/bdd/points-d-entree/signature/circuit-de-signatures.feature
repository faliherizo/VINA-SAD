# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-556-points-d-entree-du-circuit-de-signatures.md
Fonctionnalité: Points d'entrée du circuit de signatures par groupes ordonnés (addenda 1 Q18 et Q25, ADR-0173)
  La matrice de l'établissement, par type de plan, et le circuit qu'une version de plan parcourt : un scénario par
  réponse attendue — succès, 400, 403, 404, 409 et 422.

  Contexte:
    Étant donné un établissement neuf où "inf.bdd" a rédigé une version de plan pour un usager

  Scénario: CE-01 — un circuit publié pour le type de plan
    Quand l'administration publie pour le type de plan du plan un circuit de 2 cosignatures par "PILOTAGE"
    Alors la réponse est 201
    Et la case du type de plan du plan a un circuit en vigueur de 1 étape

  Scénario: CE-02 — une étape attend toutes ses signatures
    Étant donné le circuit du type de plan du plan exige 2 cosignatures par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Quand "pil.a" du pilotage cosigne le plan
    Alors la réponse est 200
    Et l'état lu est "EN_ATTENTE_DE_COSIGNATURE"
    Et l'étape 1 du circuit a reçu 1 signature sur 2, à l'état "OUVERTE"

  Scénario: CE-03 — le circuit se complète
    Étant donné le circuit du type de plan du plan exige 2 cosignatures par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Et "pil.a" du pilotage a cosigné le plan
    Quand "pil.b" du pilotage cosigne le plan
    Alors la réponse est 200
    Et l'état lu est "SIGNE"
    Et l'étape 1 du circuit a reçu 2 signature sur 2, à l'état "FAITE"

  Scénario: CE-04 — une même personne ne compte qu'une fois
    Étant donné le circuit du type de plan du plan exige 2 cosignatures par "PILOTAGE"
    Et "inf.bdd" a signé le plan
    Et "pil.a" du pilotage a cosigné le plan
    Quand "pil.a" du pilotage cosigne le plan
    Alors la réponse est 409

  Scénario: CE-05 — une étape attend au moins une signature
    Quand l'administration publie un circuit dont l'étape attend 0 signatures
    Alors la réponse est 400

  Scénario: CE-06 — une étape est confiée à un rôle ou à une équipe
    Quand l'administration publie un circuit confié au groupe "PERSONNE"
    Alors la réponse est 400

  Scénario: CE-07 — la case nommée est un type de plan actif de l'établissement
    Quand l'administration publie un circuit pour un type de plan inconnu
    Alors la réponse est 422

  Scénario: CE-08 — configurer la matrice exige sa permission
    Quand "inf.bdd" publie un circuit pour le type de plan du plan
    Alors la réponse est 403

  Scénario: CE-09 — un type de document inconnu n'a pas de case
    Quand l'administration publie un circuit pour le type de document "inconnu"
    Alors la réponse est 404

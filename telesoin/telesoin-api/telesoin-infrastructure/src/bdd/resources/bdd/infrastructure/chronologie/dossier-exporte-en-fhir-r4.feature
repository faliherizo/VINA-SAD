# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-439-dossier-exporte-en-fhir-r4.md
Fonctionnalité: Le dossier exporté en FHIR R4, sans code inventé (Devis 3.8 et 22.2, US-439)
  Le dossier d'un usager s'exporte aussi en un Bundle FHIR R4 de type document : chaque ressource ne porte que ce
  que le dossier contient, les codes de Télésoin sont locaux à l'établissement, les exclusions sont dites.

  Contexte:
    Étant donné un dossier exporté avec un problème de santé, une allergie, un médicament et une note
    Et les fiches de formulaire exclues de ce dossier pour "DROIT_MANQUANT"
    Quand le dossier est produit en FHIR R4

  Scénario: CE-01 — un Bundle document valide
    Alors le Bundle est de type "document" et commence par une "Composition"
    Et le Bundle tient les règles minimales de FHIR R4

  Scénario: CE-02 — la santé en ressources propres, en texte libre
    Alors la ressource "Condition" porte le texte "Maladie pulmonaire obstructive chronique" sans code
    Et la ressource "AllergyIntolerance" porte le texte "Pénicilline" sans code
    Et la ressource "MedicationStatement" porte le texte "Début — Furosémide" sans code
    Et la ressource "MedicationStatement" a le statut "unknown"

  Scénario: CE-03 — un code local, sous le système de l'établissement
    Alors la note est un "DocumentReference" de type codé sous "urn:telesoin:etablissement:SQ-CN:rubrique-du-dossier"

  Scénario: CE-04 — les exclusions sont dites
    Alors la section "FICHE_DE_FORMULAIRE" n'a aucune entrée et dit "DROIT_MANQUANT"
    Et la section "PIECES_JOINTES" n'a aucune entrée et dit "NON_TENUE"

  Scénario: CE-05 — aucune terminologie prétendue
    Alors aucun codage ne se réclame de "http://snomed.info/sct" ni de "http://loinc.org"

  Scénario: CE-06 — un nom de fichier sans nom, une empreinte vérifiable
    Alors le fichier se nomme d'après l'identifiant au registre et le jour "2026-11-20", en ".fhir.json"
    Et l'empreinte du fichier est celle de ses octets

  Scénario: CE-07 — des identifiants stables
    Quand le dossier est produit une seconde fois en FHIR R4
    Alors les deux fichiers ont les mêmes octets

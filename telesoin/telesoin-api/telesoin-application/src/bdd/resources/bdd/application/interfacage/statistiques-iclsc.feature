# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-554-statistiques-iclsc-en-hl7.md (CE-01 à CE-04)
Fonctionnalité: Statistiques à I-CLSC en HL7 v2.x vers Mirth, repli par fichier (addenda 1 Q6 Q7, US-554)
  Chaque intervention SAD d'un intervenant assigné, et chaque correction approuvée, part en message HL7 v2.x par MLLP
  vers l'engin d'intégration Mirth; si l'engin ne répond pas, par fichier de lot HL7. Rien ne se perd.

  Contexte:
    Étant donné Louise, qui porte l'identifiant I-CLSC "ICLSC-77"
    Et une intervention directe réalisée de Louise par "inf.roy", et sa correction approuvée

  Scénario: CE-01 — chaque statistique part en HL7 par MLLP, une seule fois
    Quand la transmission à I-CLSC passe
    Alors l'engin a reçu 2 messages "DFT^P03^DFT_P03" en version "2.5" sous "ICLSC-77"
    Et les transactions sont "CG" puis "AJ"
    Et les messages sont "TRAITE" au journal d'interface
    Et un second passage n'envoie rien
    Et aucun fichier n'est déposé

  Scénario: CE-02 — l'engin muet, les messages partent par fichier de lot HL7
    Étant donné l'engin d'intégration muet
    Quand la transmission à I-CLSC passe
    Alors l'engin n'a reçu aucun message
    Et un fichier de lot HL7 déposé porte 2 messages
    Et les messages sont "TRAITE" au journal d'interface

  Scénario: CE-03 — l'engin et le serveur de fichiers muets, rien ne se perd
    Étant donné l'engin d'intégration muet
    Et le serveur de fichiers injoignable
    Quand la transmission à I-CLSC passe
    Alors les messages sont "EN_ERREUR" au journal d'interface
    Quand l'engin revient et la transmission à I-CLSC passe
    Alors les messages sont "TRAITE" au journal d'interface
    Et l'engin a reçu 2 messages "DFT^P03^DFT_P03" en version "2.5" sous "ICLSC-77"
    Et aucun fichier n'est déposé

  Scénario: CE-04 — un refus de l'engin n'est pas une indisponibilité
    Étant donné l'engin d'intégration qui refuse en "AE"
    Quand la transmission à I-CLSC passe
    Alors les messages sont "EN_ERREUR" au journal d'interface
    Et aucun fichier n'est déposé

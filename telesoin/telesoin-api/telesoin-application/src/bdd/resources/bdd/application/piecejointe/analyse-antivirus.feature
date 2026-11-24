# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-445-analyse-antivirus-des-fichiers-recus.md
Fonctionnalité: Analyse antivirus des fichiers reçus (Devis 3.7, 8.4, US-445, ADR-0094)
  Tout fichier joint au dossier passe l'antivirus à sa réception : une menace est refusée et la tentative journalisée;
  un fichier que l'antivirus n'a pas pu analyser entre en le signalant, ou est refusé, selon la règle de la plateforme.

  Contexte:
    Étant donné le dossier de Robert

  Scénario: CE-01 — un PDF sain entre au dossier avec son verdict
    Étant donné l'antivirus disponible et la règle "ACCEPTER_EN_LE_SIGNALANT"
    Quand l'intervenante joint au dossier de Robert un PDF sain
    Alors la pièce de Robert est listée avec le verdict "SAIN"

  Scénario: CE-02 — un PDF infecté est refusé et n'atteint pas l'entrepôt
    Étant donné l'antivirus disponible et la règle "ACCEPTER_EN_LE_SIGNALANT"
    Quand l'intervenante joint au dossier de Robert un PDF infecté
    Alors le fichier est refusé par l'antivirus : "menace"
    Et rien n'atteint l'entrepôt ni le dossier de Robert

  Scénario: CE-03 — antivirus indisponible, la pièce entre en le signalant
    Étant donné l'antivirus indisponible et la règle "ACCEPTER_EN_LE_SIGNALANT"
    Quand l'intervenante joint au dossier de Robert un PDF sain
    Alors la pièce de Robert est listée avec le verdict "NON_ANALYSE"
    Et la raison du verdict est "Service antivirus indisponible (simulé)."

  Scénario: CE-04 — antivirus indisponible, la règle refuse la pièce
    Étant donné l'antivirus indisponible et la règle "REFUSER"
    Quand l'intervenante joint au dossier de Robert un PDF sain
    Alors le fichier est refusé par l'antivirus : "n'a pas pu analyser"
    Et rien n'atteint l'entrepôt ni le dossier de Robert

  Scénario: CE-05 — une menace est refusée quelle que soit la règle
    Étant donné l'antivirus disponible et la règle "REFUSER"
    Quand l'intervenante joint au dossier de Robert un PDF infecté
    Alors le fichier est refusé par l'antivirus : "menace"

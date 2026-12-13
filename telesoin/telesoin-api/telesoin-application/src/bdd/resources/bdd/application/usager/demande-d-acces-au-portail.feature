# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-650-demande-d-acces-au-portail.md
Fonctionnalité: Demande d'accès au portail par l'usager (US-650, ADR-0244)
  L'usager demande lui-même l'accès au portail. Seule une concordance unique — identité et courriel de la fiche —
  l'accorde d'office : le lien seul part au courriel de la fiche, et l'activation impose le second facteur. Toute
  autre demande attend une intervenante.

  Scénario: CE-01 — concordance unique : le lien de la demande part au courriel de la fiche
    Étant donné une fiche "Rita" "Tremblay" qui porte le courriel "rita@exemple.invalid"
    Quand "RITA" "TREMBLAY" demande l'accès avec le courriel "Rita@Exemple.invalid"
    Et l'examen des demandes passe
    Alors l'accord « portail » de "Rita" est consigné par le système
    Et un seul courriel part, à "rita@exemple.invalid", et ne porte que le lien de la demande
    Et la demande est "ACCEPTEE"

  Scénario: CE-02 — courriel différent : la demande attend
    Étant donné une fiche "Rita" "Tremblay" qui porte le courriel "rita@exemple.invalid"
    Quand "Rita" "Tremblay" demande l'accès avec le courriel "autre@exemple.invalid"
    Et l'examen des demandes passe
    Alors aucun courriel ne part
    Et la demande est "EN_ATTENTE"

  Scénario: CE-03 — homonymes : jamais de choix automatique
    Étant donné une fiche "Paul" "Gagnon" qui porte le courriel "paul@exemple.invalid"
    Et une fiche "Paul" "Gagnon" qui porte le courriel "paul@exemple.invalid"
    Quand "Paul" "Gagnon" demande l'accès avec le courriel "paul@exemple.invalid"
    Et l'examen des demandes passe
    Alors aucun courriel ne part
    Et la demande est "EN_ATTENTE"

  Scénario: CE-04 — aucune fiche : la demande attend
    Quand "Ana" "Inconnue" demande l'accès avec le courriel "ana@exemple.invalid"
    Et l'examen des demandes passe
    Alors aucun courriel ne part
    Et la demande est "EN_ATTENTE"

  Scénario: CE-05 — le lien de la demande s'active sans code, second facteur imposé
    Étant donné une fiche "Rita" "Tremblay" qui porte le courriel "rita@exemple.invalid"
    Quand "Rita" "Tremblay" demande l'accès avec le courriel "rita@exemple.invalid"
    Et l'examen des demandes passe
    Et l'usager active le lien reçu sans code, avec sa date de naissance
    Alors le compte est ouvert avec le second facteur imposé

  Scénario: CE-06 — l'intervenante rapproche la demande de la fiche
    Étant donné une fiche "Rita" "Tremblay" qui porte le courriel "rita@exemple.invalid"
    Quand "Rita" "Tremblay" demande l'accès avec le courriel "autre@exemple.invalid"
    Et l'examen des demandes passe
    Et l'intervenante accepte la demande pour la fiche de "Rita"
    Alors un seul courriel part, à "rita@exemple.invalid", et ne porte que le lien de la demande
    Et la file de l'intervenante est vide

  Scénario: CE-07 — le rejet exige un motif
    Quand "Marc" "Roy" demande l'accès avec le courriel "marc@exemple.invalid"
    Et l'intervenante rejette la demande avec le motif ""
    Alors le geste est refusé : "motif"
    Quand l'intervenante rejette la demande avec le motif "Aucun dossier à ce nom."
    Alors la demande est "REJETEE"
    Et la file de l'intervenante est vide

  Scénario: CE-08 — refus par défaut
    Quand "Marc" "Roy" demande l'accès avec le courriel "marc@exemple.invalid"
    Et une personne du pilotage consulte la file
    Alors le geste est refusé : "permission"

  Scénario: CE-09 — épuration au bout du délai de l'établissement
    Quand "Marc" "Roy" demande l'accès avec le courriel "marc@exemple.invalid"
    Et 30 jours passent
    Et l'examen des demandes passe
    Alors la demande est épurée

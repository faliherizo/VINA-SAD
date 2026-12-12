# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-622-releve-des-horaires.md
Fonctionnalité: Relever les horaires en vigueur et planifiés (Devis 17.6, addenda no 3; US-622, ADR-0231)
  Un système de l'organisme, autorisé par l'établissement, relève chaque jour les rendez-vous de l'établissement :
  affectations, dates, heures, adresse des usagers et tâches associées, pour les conserver chez l'organisme.

  Contexte:
    Étant donné aujourd'hui vendredi 11 décembre 2026 à 10 h, à Québec, pour le relevé
    Et Louise, qui reçoit ses services au "12, rue des Érables", avec la tâche ouverte "Renouveler l'ordonnance"

  Scénario: CE-01 — le relevé dit la visite, son heure, son intervenante, l'adresse et la tâche
    Étant donné une visite de Louise le "2026-12-12" à "09:00" assignée à "inf.a" nommée "Julie Tremblay"
    Quand le client autorisé relève les horaires
    Alors le relevé compte 1 rendez-vous
    Et le rendez-vous relevé 1 est le "2026-12-12" de "09:00" à "09:45", statut "PREVU"
    Et le rendez-vous relevé 1 est affecté à "inf.a" nommée "Julie Tremblay"
    Et le rendez-vous relevé 1 a pour adresse "12, rue des Érables, Québec (QC), G1R 2B5"
    Et le rendez-vous relevé 1 a pour tâche "Renouveler l'ordonnance"

  Scénario: CE-02 — par défaut, la veille et les quatorze jours qui suivent
    Quand le client autorisé relève les horaires
    Alors le relevé couvre du "2026-12-10" au "2026-12-25"

  Scénario: CE-03 — une visite annulée reste au relevé, avec son statut
    Étant donné une visite annulée de Louise le "2026-12-14" à "13:00"
    Quand le client autorisé relève les horaires
    Alors le rendez-vous relevé 1 est le "2026-12-14" de "13:00" à "13:45", statut "ANNULE"

  Scénario: CE-04 — la visite d'un autre établissement n'est jamais relevée
    Étant donné une visite de Louise le "2026-12-12" à "09:00" assignée à "inf.a" nommée "Julie Tremblay"
    Et une visite d'un autre établissement le "2026-12-12" à "10:00"
    Quand le client autorisé relève les horaires
    Alors le relevé compte 1 rendez-vous

  Scénario: CE-05 — le relevé se lit par pages, sans recouvrement
    Étant donné une visite de Louise le "2026-12-12" à "09:00" assignée à "inf.a" nommée "Julie Tremblay"
    Et une visite de Louise le "2026-12-13" à "09:00" assignée à "inf.a" nommée "Julie Tremblay"
    Et une visite de Louise le "2026-12-14" à "09:00" assignée à "inf.a" nommée "Julie Tremblay"
    Quand le client autorisé relève la page 1 par pages de 2
    Alors le relevé compte 2 rendez-vous
    Et une page suivante reste à relever
    Quand le client autorisé relève la page 2 par pages de 2
    Alors le relevé compte 1 rendez-vous
    Et aucune page ne reste à relever

  Scénario: CE-06 — une autorisation d'un autre établissement est refusée
    Quand un client autorisé par un autre établissement relève les horaires
    Alors le relevé est refusé faute d'accès

  Scénario: CE-07 — une fenêtre de plus de 93 jours est refusée
    Quand le client autorisé relève du "2026-01-01" au "2026-12-31"
    Alors le relevé est refusé : "93 jours"

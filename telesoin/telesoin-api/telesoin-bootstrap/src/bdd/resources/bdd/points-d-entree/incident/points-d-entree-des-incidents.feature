# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-451-points-d-entree-des-incidents.md
Fonctionnalité: Points d'entrée du registre des incidents d'exploitation (Devis 13.8, 14.4; ADR-0100; US-451)
  Alertmanager notifie le récepteur sous son jeton; l'exploitation lit les incidents du mois.
  Application démarrée, PostgreSQL réel.

  Contexte:
    Étant donné une alerte "P1" propre au scénario, déclenchée le "2026-10-15T12:00:00Z"

  # POST /api/supervision/alertmanager
  Scénario: CE-01 — une alerte déclenchée est consignée
    Quand Alertmanager notifie l'alerte avec son jeton
    Alors la supervision reçoit la réponse 200
    Et la réception compte 1 consignée, 0 déjà connue et 0 écartée
    Et le registre en base compte 1 signal de l'alerte

  Scénario: CE-02 — une notification répétée est reconnue
    Étant donné Alertmanager a notifié l'alerte avec son jeton
    Quand Alertmanager notifie l'alerte avec son jeton
    Alors la supervision reçoit la réponse 200
    Et la réception compte 0 consignée, 1 déjà connue et 0 écartée
    Et le registre en base compte 1 signal de l'alerte

  Scénario: CE-03 — une alerte d'état inconnu est écartée, les autres consignées
    Quand Alertmanager notifie l'alerte et une alerte d'état "silenced" avec son jeton
    Alors la supervision reçoit la réponse 200
    Et la réception compte 1 consignée, 0 déjà connue et 1 écartée

  Scénario: CE-04 — sans jeton, refus
    Quand l'alerte est notifiée sans jeton
    Alors la supervision reçoit la réponse 401
    Et le registre en base compte 0 signal de l'alerte

  Scénario: CE-05 — le jeton du collecteur de métriques n'ouvre pas le récepteur
    Quand l'alerte est notifiée avec le jeton du collecteur de métriques
    Alors la supervision reçoit la réponse 401

  Scénario: CE-06 — un autre format de notification est refusé
    Quand Alertmanager notifie l'alerte au format "3" avec son jeton
    Alors la supervision reçoit la réponse 422

  # GET /api/exploitation/incidents
  Scénario: CE-07 — l'exploitation lit les incidents du mois
    Étant donné Alertmanager a notifié l'alerte avec son jeton
    Quand l'exploitation lit les incidents de "2026-10"
    Alors la supervision reçoit la réponse 200
    Et le rapport contient l'alerte en cours, de gravité "P1"
    Et le rapport dit sa source "Alertmanager"

  Scénario: CE-08 — l'administration d'un établissement ne lit pas le rapport d'exploitation
    Quand l'administration d'un établissement lit les incidents de "2026-10"
    Alors la supervision reçoit la réponse 403

  Scénario: CE-09 — un mois malformé est refusé
    Quand l'exploitation lit les incidents de "2026-13"
    Alors la supervision reçoit la réponse 400

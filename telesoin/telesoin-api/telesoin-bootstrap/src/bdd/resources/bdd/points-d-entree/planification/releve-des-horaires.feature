# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-622-releve-des-horaires.md
@US-622
Fonctionnalité: Relevé quotidien des horaires par l'API externe (Devis 17.6, US-622)
  Le système de l'organisme relève, par l'API externe et sous le seul scope telesoin.horaires.relever, les rendez-vous
  en vigueur et planifiés de son établissement : affectations, dates, heures, adresse de l'usager et tâches associées,
  en JSON ou en CSV, dans un format publié. Refus par défaut, cloisonnement par établissement, chaque relevé journalisé.

  Contexte:
    Étant donné un établissement neuf où demain Louise reçoit à 09:00 une visite assignée à Julie Tremblay
    Et un autre établissement où une visite est aussi planifiée demain

  Scénario: CE-01 — le scope du relevé s'offre à l'écran d'administration
    Quand l'administration consulte le catalogue des clients externes
    Alors le relevé répond 200
    Et le relevé contient "telesoin.horaires.relever"

  Scénario: CE-02 et CE-03 — le relevé JSON porte tout ce que 17.6 exige, et rien d'un autre établissement
    Étant donné le client du relevé enregistré avec les scopes "telesoin.horaires.relever"
    Quand le système de l'organisme relève les horaires en JSON avec un jeton au scope "telesoin.horaires.relever"
    Alors le relevé répond 200
    Et le relevé est au format "telesoin.releve-des-horaires" en version "1.0"
    Et le relevé porte la visite de Louise à 09:00 avec Julie Tremblay, au 12, rue des Érables, et sa seule tâche ouverte
    Et le relevé ne porte aucune visite de l'autre établissement

  Scénario: CE-04 — la variante CSV se lit sans la solution
    Étant donné le client du relevé enregistré avec les scopes "telesoin.horaires.relever"
    Quand le système de l'organisme relève les horaires en CSV avec un jeton au scope "telesoin.horaires.relever"
    Alors le relevé répond 200
    Et le relevé est un CSV dont une ligne porte "12, rue des Érables"
    Et l'en-tête "X-Releve-Total" du relevé vaut "1"

  Scénario: CE-05 — le format est publié en JSON Schema
    Étant donné le client du relevé enregistré avec les scopes "telesoin.horaires.relever"
    Quand le système de l'organisme lit le schéma du relevé avec un jeton au scope "telesoin.horaires.relever"
    Alors le relevé répond 200
    Et le relevé contient "https://json-schema.org/draft/2020-12/schema"

  Scénario: CE-06 — sans le scope accordé, le relevé est refusé
    Étant donné le client du relevé enregistré avec les scopes "telesoin.demandes.lire"
    Quand le système de l'organisme relève les horaires en JSON avec un jeton au scope "telesoin.demandes.lire"
    Alors le relevé répond 403
    Et le relevé dit que le scope est insuffisant

  Scénario: CE-07 — le jeton doit demander le scope du relevé
    Étant donné le client du relevé enregistré avec les scopes "telesoin.horaires.relever telesoin.demandes.lire"
    Quand le système de l'organisme relève les horaires en JSON avec un jeton au scope "telesoin.demandes.lire"
    Alors le relevé répond 403

  Scénario: CE-08 — sans jeton, le relevé exige l'authentification
    Étant donné le client du relevé enregistré avec les scopes "telesoin.horaires.relever"
    Quand le système de l'organisme relève les horaires sans jeton
    Alors le relevé répond 401
    Et le relevé demande un jeton porteur

  Scénario: CE-09 — la fenêtre du relevé est bornée
    Étant donné le client du relevé enregistré avec les scopes "telesoin.horaires.relever"
    Quand le système de l'organisme relève les horaires du "2026-01-01" au "2026-12-31" avec un jeton au scope "telesoin.horaires.relever"
    Alors le relevé répond 422

  Scénario: CE-10 — chaque relevé est journalisé
    Étant donné le client du relevé enregistré avec les scopes "telesoin.horaires.relever"
    Quand le système de l'organisme relève les horaires en JSON avec un jeton au scope "telesoin.horaires.relever"
    Alors le journal de l'établissement consigne le relevé du client, sa fenêtre et son volume

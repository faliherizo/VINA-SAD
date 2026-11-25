# language: fr
Fonctionnalité: Le tracé des routes est conservé avec le plan, et la tournée l'emporte pour la carte (US-456, critères 6.3, 6.4, 6.6)
  Le moteur d'itinéraires trace chaque route — départ, visites dans l'ordre, retour — et le tracé se garde avec la
  version du plan : la carte dessine le chemin planifié. La tournée de l'intervenante emporte le trajet du jour,
  réduit aux visites qu'elle emporte déjà.

  Scénario: CE-01 — la route optimisée porte son tracé, gardé avec la version
    Étant donné que inf.a part du CLSC de Rimouski mardi, avec une visite au 12, rue des Érables
    Quand le pilotage trace les routes de mardi
    Alors le tracé de la route de inf.a passe par "CLSC", "12, rue des Érables", "CLSC"
    Et ce tracé est gardé avec la version 1 du plan

  Scénario: CE-02 — la relecture rend le tracé gardé, sans redemander le moteur
    Étant donné que inf.a part du CLSC de Rimouski mardi, avec une visite au 12, rue des Érables
    Et que le pilotage a tracé les routes de mardi
    Quand le pilotage relit les routes tracées de mardi
    Alors le tracé de la route de inf.a passe par "CLSC", "12, rue des Érables", "CLSC"
    Et le moteur d'itinéraires n'a tracé qu'une route

  Scénario: CE-03 — une route modifiée est retracée dans son nouvel ordre
    Étant donné que inf.a part du CLSC de Rimouski mardi, avec une visite au 12, rue des Érables
    Et une seconde visite mardi au 150, avenue Rouleau
    Et que le pilotage a tracé les routes de mardi
    Quand le répartiteur met la visite de l'avenue Rouleau en premier dans la route de inf.a
    Alors le tracé de la route de inf.a passe par "CLSC", "150, avenue Rouleau", "12, rue des Érables", "CLSC"
    Et ce tracé est gardé avec la version 2 du plan

  Scénario: CE-04 — la tournée emporte la route du jour, visites numérotées et tracé
    Étant donné que la route du jour de l'intervenante passe chez Louise puis à la réunion d'équipe, tracé compris
    Quand l'intervenante télécharge sa tournée et sa route du jour
    Alors la carte de la tournée numérote "Louise" 1 et "réunion" 2
    Et la tournée emporte le tracé

  Scénario: CE-05 — une visite annulée quitte la carte, et le tracé qui y menait aussi
    Étant donné que la route du jour de l'intervenante passe chez Louise puis à la réunion d'équipe, tracé compris
    Et que la route passe aussi chez Paul, dont la visite est annulée
    Quand l'intervenante télécharge sa tournée et sa route du jour
    Alors la carte de la tournée numérote "Louise" 1 et "réunion" 2
    Et la carte de la tournée ne montre pas "Paul"
    Et la tournée n'emporte pas le tracé

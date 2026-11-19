# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI16-lignes-json-du-paquet-de-donnees.md
Fonctionnalité: Lignes JSON Lines du paquet de données (Devis 22.2, ADR-0038)
  À côté du CSV, chaque table est restituée en JSON Lines : un objet par enregistrement et par ligne,
  dont les nombres, booléens et absences gardent leur type, et dont les dates suivent l'ISO 8601.

  Scénario: CE-01 — un objet par ligne, clés dans l'ordre des colonnes, types préservés
    Étant donné l'enregistrement lu en base :
      | colonne | type    | valeur   |
      | nom     | texte   | Tremblay |
      | actif   | booléen | vrai     |
      | rang    | entier  | 3        |
    Quand l'enregistrement est rédigé en JSON Lines
    Alors la ligne JSON écrite est {"nom":"Tremblay","actif":true,"rang":3}

  Scénario: CE-02 — absence et chaîne vide restent distinctes
    Étant donné l'enregistrement lu en base :
      | colonne     | type   | valeur |
      | note        | absent |        |
      | commentaire | texte  |        |
    Quand l'enregistrement est rédigé en JSON Lines
    Alors la ligne JSON écrite est {"note":null,"commentaire":""}

  Scénario: CE-03 — un décimal reste un nombre, sans exposant
    Étant donné l'enregistrement lu en base :
      | colonne | type    | valeur |
      | montant | décimal | 1E+3   |
    Quand l'enregistrement est rédigé en JSON Lines
    Alors la ligne JSON écrite est {"montant":1000}

  Scénario: CE-04 — dates et horodatages en ISO 8601, temps universel sans fuseau
    Étant donné l'enregistrement lu en base :
      | colonne   | type       | valeur              |
      | naissance | date       | 1950-01-02          |
      | recu_a    | horodatage | 2026-11-17T15:00:01 |
    Quand l'enregistrement est rédigé en JSON Lines
    Alors la ligne JSON écrite est {"naissance":"1950-01-02","recu_a":"2026-11-17T15:00:01"}

  Scénario: CE-05 — un binaire s'écrit en Base64
    Étant donné l'enregistrement lu en base :
      | colonne | type   | valeur   |
      | photo   | octets | 01 02 03 |
    Quand l'enregistrement est rédigé en JSON Lines
    Alors la ligne JSON écrite est {"photo":"AQID"}

  Scénario: CE-06 — un saut de ligne est échappé, l'enregistrement reste une ligne
    Étant donné un texte de deux lignes dans la colonne "texte"
    Quand l'enregistrement est rédigé en JSON Lines
    Alors la ligne JSON écrite est {"texte":"ligne 1\nligne 2"}
    Et la ligne JSON ne contient qu'un saut de ligne, le dernier

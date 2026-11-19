# language: fr
# Cas d'essai : src/bdd/cas-d-essai/FONC-T07-lignes-csv-du-paquet-de-donnees.md
Fonctionnalité: Lignes CSV du paquet de données (Contrat 10.06, FONC-T07)
  Le paquet sert à reprendre les données dans une autre solution : chaque valeur y est restituée
  telle quelle, selon la RFC 4180, et une valeur absente ne se confond pas avec une chaîne vide.

  Plan du scénario: <cas> — <regle>
    Étant donné une ligne de valeurs <valeurs>
    Quand la ligne est rédigée pour le paquet
    Alors la ligne écrite est <attendue> suivie d'une fin de ligne CRLF

    Exemples:
      | cas   | regle                                         | valeurs                     | attendue                   |
      | CE-01 | virgule entre les champs                      | ["Tremblay", "Louise"]      | Tremblay,Louise            |
      | CE-02 | un champ avec virgule est encadré             | ["Tremblay, Louise"]        | "Tremblay, Louise"         |
      | CE-03 | les guillemets sont doublés                   | ["dit \"oui\""]             | "dit ""oui"""              |
      | CE-04 | absence et chaîne vide restent distinctes     | [null, ""]                  | ,""                        |
      | CE-05 | aucune formule n'est neutralisée              | ["=SOMME(A1:A2)"]           | =SOMME(A1:A2)              |

  Scénario: CE-06 — un saut de ligne dans une valeur n'ouvre pas une nouvelle ligne
    Étant donné une ligne de valeurs ["ligne 1\nligne 2"]
    Quand la ligne est rédigée pour le paquet
    Alors la ligne écrite encadre le champ et conserve le saut de ligne

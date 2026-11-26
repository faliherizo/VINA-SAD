# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-501-import-des-dossiers-de-demarrage.md
Fonctionnalité: L'importation initiale des dossiers de démarrage (Devis 19.13, US-501)
  L'administration importe les usagers et le suivi qui fait leur dossier de départ, d'un fichier au format de
  Télésoin : chaque ligne est contrôlée et rapprochée du registre; la simulation n'écrit rien, l'exécution écrit en
  une transaction, et rejouer le même fichier ne crée rien de plus (ADR-0128).

  Contexte:
    Étant donné le protocole "INSUF-CARD" publié en version 2
    Et l'équipe active "Soutien à domicile"
    Et le fichier de démarrage suivant :
      | nam          | nom      | prenom | date_de_naissance | protocole  | version_protocole | equipe             |
      | TREL48031212 | Tremblay | Louise | 1948-03-12        | INSUF-CARD | 2                 | Soutien à domicile |
      | GAGR52110518 | Gagnon   | Robert | 1952-11-05        |            |                   |                    |
      | LAVJ50010111 | Lavoie   | Jean   | 1950-01-01        | POST-OP    | 1                 | Soutien à domicile |

  Scénario: CE-01 — la simulation contrôle et rapproche sans rien écrire
    Quand l'administration simule le fichier
    Alors le rapport compte 2 nouvelles fiches, 0 retrouvées, 0 à trancher, 1 refusées et 1 suivis ouverts
    Et la ligne 4 du fichier est refusée parce que "n'est pas publié en version 1"
    Et le registre compte 0 fiches et 0 suivis
    Et aucun rapport n'est conservé

  Scénario: CE-02 — l'exécution écrit les fiches, les suivis et le rapport
    Quand l'administration exécute le fichier
    Alors le rapport compte 2 nouvelles fiches, 0 retrouvées, 0 à trancher, 1 refusées et 1 suivis ouverts
    Et le registre compte 2 fiches et 1 suivis
    Et 1 rapport est conservé

  Scénario: CE-03 — rejouer le même fichier ne crée rien de plus
    Étant donné que l'administration a exécuté le fichier
    Quand l'administration exécute le fichier
    Alors le rapport compte 0 nouvelles fiches, 2 retrouvées, 0 à trancher, 1 refusées et 0 suivis ouverts
    Et la ligne 2 a un suivi déjà ouvert
    Et le registre compte 2 fiches et 1 suivis

  Scénario: CE-04 — une fiche divergente n'est jamais écrasée
    Étant donné la fiche "TREL48031212" au nom de "Tremblay-Côté" au registre
    Quand l'administration exécute le fichier
    Alors la ligne 2 est à trancher, l'écart portant sur "nom"
    Et la fiche "TREL48031212" porte toujours le nom "Tremblay-Côté"
    Et le registre compte 2 fiches et 0 suivis

  Scénario: CE-05 — contrôles de qualité ligne par ligne
    Étant donné le fichier de démarrage suivant :
      | nam            | nom      | prenom | date_de_naissance | protocole | version_protocole | equipe |
      | TREL48031212   | Tremblay | Louise | 1948-03-12        |           |                   |        |
      | trel 4803 1212 | Tremblay | Louise | 1948-03-12        |           |                   |        |
      | GAGR52110518   | Gagnon   | Robert | 05/11/1952        |           |                   |        |
    Quand l'administration simule le fichier
    Alors la ligne 3 du fichier est refusée parce que "figure déjà à la ligne 2 du fichier"
    Et la ligne 4 du fichier est refusée parce que "Date de naissance illisible : « 05/11/1952 »"
    Et le rapport compte 1 nouvelles fiches, 0 retrouvées, 0 à trancher, 2 refusées et 0 suivis ouverts

  Scénario: CE-06 — permission propre, refus par défaut
    Quand une personne de l'inscription simule le fichier
    Alors l'import lui est refusé
    Et le registre compte 0 fiches et 0 suivis

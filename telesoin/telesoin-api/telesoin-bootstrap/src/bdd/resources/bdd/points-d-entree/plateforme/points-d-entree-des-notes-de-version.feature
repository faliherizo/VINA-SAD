# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI16-points-d-entree-des-notes-de-version.md
Fonctionnalité: Points d'entrée des notes de version (Devis 15.3, ADR-0038)
  L'exploitation rédige la note d'une mise à jour et la publie avant sa date d'effet; publiée, elle
  paraît dans les nouveautés de toute personne connectée. Rien de cela n'est ouvert aux établissements.

  Contexte:
    Étant donné un établissement neuf pour les notes de version

  Scénario: CE-01 — l'exploitation rédige un brouillon
    Quand l'exploitation rédige une note de version qui prend effet dans 7 jours
    Alors l'adresse répond 201
    Et la note rendue est "BROUILLON" avec 2 éléments

  Scénario: CE-02 — une note sans titre est invalide
    Quand l'exploitation rédige une note de version sans titre
    Alors l'adresse répond 400

  Scénario: CE-03 — l'administration d'un établissement ne rédige pas de note de version
    Quand l'administration de l'établissement rédige une note de version
    Alors l'adresse répond 403

  Scénario: CE-04 — la note paraît avant la date d'effet
    Quand l'exploitation rédige une note de version qui paraît le jour de son effet
    Alors l'adresse répond 422

  Scénario: CE-05 — l'exploitation liste les notes, brouillons compris
    Étant donné un brouillon de note de version rédigé par l'exploitation
    Quand l'exploitation liste les notes de version
    Alors l'adresse répond 200
    Et la liste des notes de version contient le brouillon

  Scénario: CE-06 — une intervenante ne liste pas les notes de version
    Quand une intervenante liste les notes de version
    Alors l'adresse répond 403

  Scénario: CE-07 — un brouillon se modifie
    Étant donné un brouillon de note de version rédigé par l'exploitation
    Quand l'exploitation retitre la note "Mise à jour de décembre"
    Alors l'adresse répond 200
    Et la note rendue a pour titre "Mise à jour de décembre"

  Scénario: CE-08 — une note inconnue ne se modifie pas
    Quand l'exploitation retitre une note inconnue
    Alors l'adresse répond 404

  Scénario: CE-09 — une modification sans liste d'éléments est invalide
    Étant donné un brouillon de note de version rédigé par l'exploitation
    Quand l'exploitation modifie la note sans liste d'éléments
    Alors l'adresse répond 400

  Scénario: CE-10 — l'administration d'un établissement ne modifie pas une note de version
    Étant donné un brouillon de note de version rédigé par l'exploitation
    Quand l'administration de l'établissement retitre la note
    Alors l'adresse répond 403

  Scénario: CE-11 — publiée avant son effet, la note paraît, à venir, dans les nouveautés d'un usager
    Étant donné un brouillon de note de version rédigé par l'exploitation
    Quand l'exploitation publie la note de version
    Alors l'adresse répond 200
    Et la note rendue est "PUBLIEE" avec 2 éléments
    Et un usager lit la note dans ses nouveautés, à venir, avec ses 2 éléments

  Scénario: CE-12 — une note inconnue ne se publie pas
    Quand l'exploitation publie une note de version inconnue
    Alors l'adresse répond 404

  Scénario: CE-13 — l'administration d'un établissement ne publie pas une note de version
    Étant donné un brouillon de note de version rédigé par l'exploitation
    Quand l'administration de l'établissement publie la note de version
    Alors l'adresse répond 403

  Scénario: CE-14 — une note publiée ne se republie pas
    Étant donné une note de version publiée par l'exploitation
    Quand l'exploitation publie la note de version
    Alors l'adresse répond 422

  Scénario: CE-15 — une note publiée ne se modifie pas
    Étant donné une note de version publiée par l'exploitation
    Quand l'exploitation retitre la note "Réécrite après coup"
    Alors l'adresse répond 422

  Scénario: CE-16 — un brouillon ne paraît pas dans les nouveautés
    Étant donné un brouillon de note de version rédigé par l'exploitation
    Quand un usager lit ses nouveautés
    Alors l'adresse répond 200
    Et le brouillon n'est pas dans les nouveautés

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI16-publier-une-note-de-version-avant-la-mise-a-jour.md
Fonctionnalité: Publier une note de version avant la mise à jour (Devis 15.3, ADR-0038)
  L'exploitation rédige la note d'une mise à jour et la publie avant sa date d'effet; publiée et
  parue, elle se lit dans les nouveautés de toute personne connectée.

  Contexte:
    Étant donné le calendrier de la plateforme au "2026-11-25"
    Et la note de version "2.4.0" rédigée par l'exploitation, parue le "2026-11-25" et en vigueur le "2026-12-08"

  Scénario: CE-01 — publiée avant sa date d'effet, la note paraît à venir dans les nouveautés
    Quand l'exploitation publie la note "2.4.0"
    Alors les nouveautés montrent la note "2.4.0", à venir

  Scénario: CE-02 — un brouillon ne paraît pas dans les nouveautés
    Alors les nouveautés ne montrent aucune note de version

  Scénario: CE-03 — l'administration d'un établissement ne publie pas une note de version
    Quand l'administration d'un établissement publie la note "2.4.0"
    Alors la publication est refusée faute de droit
    Et les nouveautés ne montrent aucune note de version

  Scénario: CE-04 — une version n'a qu'une note
    Quand l'exploitation rédige une seconde note "2.4.0"
    Alors la rédaction de la note est refusée

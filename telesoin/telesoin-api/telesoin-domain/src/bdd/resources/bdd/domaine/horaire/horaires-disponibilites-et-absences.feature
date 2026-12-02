# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-425-horaires-disponibilites-et-absences.md
Fonctionnalité: Horaires, disponibilités et absences des intervenants (Devis 5.1, ADR-0033)
  La disponibilité effective d'un intervenant se calcule au fuseau de l'établissement : quarts de l'horaire
  type en vigueur ce jour-là, ou exception du jour, pauses retirées, puis absences actives retirées.

  Scénario: CE-01 — la pause se retire du quart
    Étant donné l'horaire type de "inf.a" à compter du "2026-01-05" : lundi de "08:00" à "16:00", pause de "12:00" à "12:30"
    Quand la disponibilité de "inf.a" est calculée du "2026-11-23" au "2026-11-23"
    Alors 450 minutes sont prévues
    Et 450 minutes sont disponibles

  Scénario: CE-02 — une absence partielle ne retire que sa durée
    Étant donné l'horaire type de "inf.a" à compter du "2026-01-05" : lundi de "08:00" à "16:00", pause de "12:00" à "12:30"
    Et une absence de "inf.a" du "2026-11-23T13:00" au "2026-11-23T15:00"
    Quand la disponibilité de "inf.a" est calculée du "2026-11-23" au "2026-11-23"
    Alors 450 minutes sont prévues
    Et 330 minutes sont disponibles
    Et 1 absence touche la période

  Scénario: CE-03 — une absence annulée ne compte plus
    Étant donné l'horaire type de "inf.a" à compter du "2026-01-05" : lundi de "08:00" à "16:00", pause de "12:00" à "12:30"
    Et une absence de "inf.a" du "2026-11-23T00:00" au "2026-11-24T00:00", annulée pour "Déclarée par erreur"
    Quand la disponibilité de "inf.a" est calculée du "2026-11-23" au "2026-11-23"
    Alors 450 minutes sont disponibles
    Et 0 absence touche la période

  Scénario: CE-04 — l'exception du jour l'emporte sur l'horaire type
    Étant donné l'horaire type de "inf.a" à compter du "2026-01-05" : lundi de "08:00" à "16:00", pause de "12:00" à "12:30"
    Et une exception « jour non travaillé » pour "inf.a" le "2026-11-23", motif "Échange de quart"
    Quand la disponibilité de "inf.a" est calculée du "2026-11-23" au "2026-11-23"
    Alors 0 minutes sont prévues

  Scénario: CE-05 — le quart de nuit de la veille déborde sur le jour
    Étant donné l'horaire type de "inf.a" à compter du "2026-01-05" : dimanche de "22:00" à "06:00"
    Quand la disponibilité de "inf.a" est calculée du "2026-11-23" au "2026-11-23"
    Alors 360 minutes sont prévues

  Scénario: CE-06 — un horaire qui change s'applique jour par jour
    Étant donné l'horaire type de "inf.a" à compter du "2026-01-05" : du lundi au vendredi de "08:00" à "16:00"
    Et la version 2 de l'horaire de "inf.a" à compter du "2026-11-30" : du lundi au vendredi de "08:00" à "12:00"
    Quand la disponibilité de "inf.a" est calculée du "2026-11-23" au "2026-12-04"
    Alors 3600 minutes sont prévues

  Scénario: CE-07 — un horaire ne s'applique pas rétroactivement
    Quand "pilote" établit le "2026-11-24" une version de l'horaire de "inf.a" à compter du "2026-11-01"
    Alors le geste sur l'horaire est refusé : "ne s'applique pas rétroactivement"

  Scénario: CE-08 — deux quarts d'une même version ne se chevauchent pas
    Quand "pilote" établit le "2026-11-24" une version de l'horaire de "inf.a" à compter du "2026-11-30", le lundi de "08:00" à "12:00" et de "11:00" à "15:00"
    Alors le geste sur l'horaire est refusé : "Deux quarts se chevauchent"

  Scénario: CE-09 — la période de disponibilité est ordonnée
    Étant donné l'horaire type de "inf.a" à compter du "2026-01-05" : lundi de "08:00" à "16:00", pause de "12:00" à "12:30"
    Quand la disponibilité de "inf.a" est calculée du "2026-11-24" au "2026-11-23"
    Alors le geste sur l'horaire est refusé : "La période de disponibilité va d'un jour au même jour ou à un jour suivant."

  Scénario: CE-10 — une annulation ne se réécrit pas
    Étant donné une absence de "inf.a" du "2026-11-23T00:00" au "2026-11-24T00:00", annulée pour "Déclarée par erreur"
    Quand l'absence est annulée de nouveau pour "Autre motif"
    Alors le geste sur l'horaire est refusé : "Cette absence est déjà annulée."

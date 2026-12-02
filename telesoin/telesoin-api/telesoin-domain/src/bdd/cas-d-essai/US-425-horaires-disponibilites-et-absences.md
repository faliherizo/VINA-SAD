# Cas d'essai — US-425 (lot E1) : horaires, disponibilités et absences des intervenants (domaine)

- **Exigence** : Devis 5.1 — « La SOLUTION gère les horaires, disponibilités, absences, pauses, quarts de travail,
  secteurs et ports d'attache des intervenants. »
- **Objet essayé** : `HoraireType`, `Absence`, `ExceptionDHoraire`, `CalculDeDisponibilite` (ADR-0033). Instants
  fixes, fuseau de l'établissement `America/Toronto`; le domaine ne lit aucune horloge.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/horaire/horaires-disponibilites-et-absences.feature`.
- **Origine** : inventaire « BDD manquants » de `telesoin-ui/e2e/exigences/fonctionnelles/parcours-a-z-sections-01-a-06.md`
  (aucun cas d'essai ne citait 5.1); l'écran est éprouvé par EF-5.1-1 à 4 et AZ-5.1-1.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Horaire type : lundi 08:00–16:00, pause 12:00–12:30 | Calculer la disponibilité du lundi 2026-11-23 | 7 h 30 prévues, 7 h 30 disponibles | La pause se retire du quart |
| CE-02 | Même horaire; absence de 13:00 à 15:00 le lundi | Calculer | 7 h 30 prévues, 5 h 30 disponibles; une absence sur la période | Une absence partielle ne retire que sa durée |
| CE-03 | Même horaire; absence d'une journée, annulée avec motif | Calculer | 7 h 30 disponibles; aucune absence sur la période | Une absence annulée ne compte plus |
| CE-04 | Même horaire; exception « jour non travaillé » le lundi | Calculer | 0 h prévue | L'exception du jour l'emporte sur l'horaire type |
| CE-05 | Horaire type : quart de nuit le dimanche 22:00–06:00 | Calculer le lundi | 6 h prévues le lundi | La veille est lue : le quart de nuit déborde sur le jour |
| CE-06 | Une version de l'horaire qui entre en vigueur le lundi 2026-11-30 | Calculer la semaine du 2026-11-23 au 2026-12-04 | La nouvelle version s'applique à compter du 30 seulement | L'horaire qui change s'applique jour par jour |
| CE-07 | Aujourd'hui le 2026-11-24 | Établir une version à compter du 2026-11-01 | Refusée : « ne s'applique pas rétroactivement » | Pas d'horaire rétroactif |
| CE-08 | — | Établir une version dont deux quarts du lundi se chevauchent | Refusée : « Deux quarts se chevauchent » | Les quarts d'une version sont disjoints |
| CE-09 | — | Calculer du 2026-11-24 au 2026-11-23 | Refusée : « La période de disponibilité va d'un jour au même jour ou à un jour suivant. » | Période ordonnée |
| CE-10 | Absence déjà annulée | L'annuler une seconde fois | Refusée : « Cette absence est déjà annulée. » | Une annulation ne se réécrit pas |

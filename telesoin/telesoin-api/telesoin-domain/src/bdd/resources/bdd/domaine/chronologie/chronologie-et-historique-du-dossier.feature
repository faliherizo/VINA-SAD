# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-417-chronologie-et-historique-du-dossier.md
Fonctionnalité: Chronologie unifiée et historique du dossier (Devis 3.4, 3.6, US-417)
  La chronologie réunit ce que chaque rubrique rend, ordonné par date d'effet, filtrable et paginé;
  l'historique réunit les modifications, ordonnées par date de consignation.

  Scénario: CE-01 — la date d'effet la plus récente d'abord
    Étant donné une note du "2026-11-03" consignée le "2026-11-03"
    Et une fiche du "2026-11-05" consignée le "2026-11-05"
    Et une version de plan du "2026-11-04" consignée le "2026-11-04"
    Quand la chronologie est lue
    Alors elle rend dans l'ordre "fiche, plan, note"

  Scénario: CE-02 — une note tardive se range au jour de l'intervention
    Étant donné une note du "2026-11-03" consignée le "2026-11-09"
    Et une fiche du "2026-11-05" consignée le "2026-11-05"
    Quand la chronologie est lue
    Alors elle rend dans l'ordre "fiche, note"
    Et la note garde sa consignation du "2026-11-09"

  Scénario: CE-03 — à date d'effet égale, la consignation la plus récente d'abord
    Étant donné une note du "2026-11-05" consignée le "2026-11-06"
    Et une fiche du "2026-11-05" consignée le "2026-11-07"
    Quand la chronologie est lue
    Alors elle rend dans l'ordre "fiche, note"

  Scénario: CE-04 — un élément rendu deux fois ne compte qu'une fois
    Étant donné une note du "2026-11-03" consignée le "2026-11-03"
    Et la même note rendue une seconde fois
    Quand la chronologie est lue
    Alors elle compte 1 élément

  Scénario: CE-05 — filtre par rubrique
    Étant donné une note du "2026-11-03" consignée le "2026-11-03"
    Et une fiche du "2026-11-05" consignée le "2026-11-05"
    Et une version de plan du "2026-11-04" consignée le "2026-11-04"
    Quand la chronologie est filtrée sur les rubriques "NOTE_D_INTERVENTION, PLAN_D_INTERVENTION"
    Alors elle rend dans l'ordre "plan, note"

  Scénario: CE-06 — période : début compris, fin exclue
    Étant donné une note du "2026-11-02" consignée le "2026-11-02"
    Et une fiche du "2026-11-03" consignée le "2026-11-03"
    Et une version de plan du "2026-11-05" consignée le "2026-11-05"
    Quand la chronologie est filtrée du "2026-11-03" avant le "2026-11-05"
    Alors elle rend dans l'ordre "fiche"

  Scénario: CE-07 — une période inversée est refusée
    Quand une période du "2026-11-05" avant le "2026-11-03" est construite
    Alors le geste sur le dossier est refusé avec le message "commencer avant de finir"

  Scénario: CE-08 — filtre par auteur, sans égard à la casse ni aux espaces
    Étant donné une note du "2026-11-03" consignée le "2026-11-03" par "INF-001"
    Et une fiche du "2026-11-05" consignée le "2026-11-05" par "TS-002"
    Quand la chronologie est filtrée sur l'auteur "  inf-001 "
    Alors elle rend dans l'ordre "note"

  Scénario: CE-09 — filtre par équipe; un élément sans équipe n'est pas retenu
    Étant donné une demande du "2026-11-03" de l'équipe "A"
    Et une demande du "2026-11-04" de l'équipe "B"
    Et une note du "2026-11-05" consignée le "2026-11-05"
    Quand la chronologie est filtrée sur l'équipe "A"
    Alors elle rend dans l'ordre "demande"
    Et elle compte 1 élément

  Scénario: CE-10 — texte cherché sans égard à la casse ni aux accents, compléments compris
    Étant donné une fiche "Évaluation du risque de chute" du "2026-11-05"
    Et une note du "2026-11-03" complétée de l'addenda "Nouvelle CHUTE signalée par la fille"
    Quand la chronologie est cherchée pour "evaluation"
    Alors elle rend dans l'ordre "fiche"
    Quand la chronologie est cherchée pour "chute"
    Alors elle rend dans l'ordre "fiche, note"

  Scénario: CE-11 — un texte cherché trop long est refusé
    Quand un texte cherché de 201 caractères est construit
    Alors le geste sur le dossier est refusé avec le message "200 caractères"

  Scénario: CE-12 — pagination et total des retenus
    Étant donné 5 notes du "2026-11-01" au "2026-11-05"
    Quand la page 2 de taille 2 est lue
    Alors elle rend 2 éléments sur un total de 5
    Quand la page 4 de taille 2 est lue
    Alors elle rend 0 éléments sur un total de 5

  Scénario: CE-13 — filtres cumulés
    Étant donné une note du "2026-11-03" consignée le "2026-11-03" par "INF-001"
    Et une fiche du "2026-11-04" consignée le "2026-11-04" par "INF-001"
    Et une note du "2026-11-10" consignée le "2026-11-10" par "INF-001"
    Et une note du "2026-11-04" consignée le "2026-11-04" par "TS-002"
    Quand la chronologie est filtrée sur les notes de "INF-001" contenant "visite" du "2026-11-01" avant le "2026-11-08"
    Alors elle rend dans l'ordre "note"
    Et elle compte 1 élément

  Scénario: CE-14 — un élément est une valeur immuable
    Étant donné une note du "2026-11-03" consignée le "2026-11-03"
    Quand la note est signalée tardive, liée à "note-0" et complétée d'un addenda
    Alors la note annotée porte le signalement "Note tardive", le lien "note-0" et 1 complément
    Et la note d'origine n'a ni signalement ni complément

  Scénario: CE-15 — invariants d'un élément
    Quand un élément sans titre est construit
    Alors le geste sur le dossier est refusé avec le message "porte un titre"
    Quand un élément sans date d'effet est construit
    Alors le geste sur le dossier est refusé avec le message "date d'effet"
    Quand un élément sans rubrique est construit
    Alors le geste sur le dossier est refusé avec le message "nomme sa rubrique"

  Scénario: CE-16 — l'historique : la consignation la plus récente d'abord
    Étant donné une modification de la fiche de l'usager le "2026-11-02" par "INS-003"
    Et une modification d'un plan le "2026-11-04" par "INF-001"
    Et une modification d'une note le "2026-11-03" par "INF-001"
    Quand l'historique est lu
    Alors il rend dans l'ordre "plan, note, fiche de l'usager"

  Scénario: CE-17 — filtres de l'historique
    Étant donné une modification de la fiche de l'usager le "2026-11-02" par "INS-003"
    Et une modification d'un plan le "2026-11-04" par "INF-001"
    Quand l'historique est filtré sur la fiche de l'usager et l'auteur "ins-003"
    Alors il rend dans l'ordre "fiche de l'usager"

  Scénario: CE-18 — une modification est imputable
    Quand une modification sans auteur est construite
    Alors le geste sur le dossier est refusé avec le message "imputable à son auteur"

  Scénario: CE-19 — filtre par service; un élément sans service n'est pas retenu
    Étant donné une demande du "2026-11-03" pour le service "Soins infirmiers"
    Et une demande du "2026-11-04" pour le service "Aide à domicile"
    Et une note du "2026-11-05" consignée le "2026-11-05"
    Quand la chronologie est filtrée sur le service "Soins infirmiers"
    Alors elle rend dans l'ordre "demande"
    Et elle compte 1 élément

  Scénario: CE-20 — filtre par acte réalisé, cumulé au service
    Étant donné un service rendu du "2026-11-03" en "Soins infirmiers" avec les tâches "Bain, Pansement"
    Et un service rendu du "2026-11-04" en "Soins infirmiers" avec les tâches "Pansement"
    Quand la chronologie est filtrée sur l'acte "Bain"
    Alors elle rend les services rendus du "2026-11-03"
    Quand la chronologie est filtrée sur le service "Soins infirmiers" et l'acte "Pansement"
    Alors elle rend les services rendus du "2026-11-04, 2026-11-03"

  Scénario: CE-21 — une modification ne porte ni service ni acte
    Étant donné une modification d'une note le "2026-11-03" par "INF-001"
    Quand l'historique est filtré sur le service "Soins infirmiers"
    Alors il ne rend aucune modification

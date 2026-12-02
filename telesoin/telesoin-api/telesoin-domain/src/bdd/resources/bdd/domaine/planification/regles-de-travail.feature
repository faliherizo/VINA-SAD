# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-583-regles-de-travail.md
Fonctionnalité: Règles de travail paramétrables (Devis 5.1, 5.3, US-583)
  Repos minimal entre deux journées, heures maximales par jour et par semaine : un écart à l'une de ces règles est un
  conflit d'horaire comme les autres, qui dit la règle et de combien elle est dépassée.

  Scénario: CE-583-01 — sans règle, rien n'est contrôlé
    Étant donné aucune règle de travail
    Et 13 heures déjà prévues le "2026-11-24" à partir de 06:00
    Quand une visite de 60 minutes le "2026-11-24" à 20:00 est contrôlée
    Alors aucun conflit n'est relevé

  Scénario: CE-583-02 — heures maximales par jour
    Étant donné des règles de travail de 0 heures de repos, 8 heures par jour et 0 heures par semaine
    Et 450 minutes déjà prévues le "2026-11-24" à partir de 08:00
    Quand une visite de 60 minutes le "2026-11-24" à 16:00 est contrôlée
    Alors un seul conflit REGLE_DE_TRAVAIL de gravité AVERTISSEMENT est relevé
    Et l'écart est "HEURES_PAR_JOUR" de 510 minutes pour une limite de 480 minutes

  Scénario: CE-583-03 — heures maximales par semaine
    Étant donné des règles de travail de 0 heures de repos, 0 heures par jour et 40 heures par semaine
    Et 585 minutes déjà prévues chaque jour du "2026-11-23" au "2026-11-26" à partir de 07:00
    Quand une visite de 120 minutes le "2026-11-27" à 09:00 est contrôlée
    Alors l'écart est "HEURES_PAR_SEMAINE" de 2460 minutes pour une limite de 2400 minutes

  Scénario: CE-583-04 — repos minimal après la veille
    Étant donné des règles de travail de 12 heures de repos, 0 heures par jour et 0 heures par semaine
    Et 120 minutes déjà prévues le "2026-11-23" à partir de 20:00
    Quand une visite de 60 minutes le "2026-11-24" à 07:00 est contrôlée
    Alors l'écart est "REPOS_MINIMAL" de 540 minutes pour une limite de 720 minutes

  Scénario: CE-583-05 — repos minimal avant le lendemain
    Étant donné des règles de travail de 12 heures de repos, 0 heures par jour et 0 heures par semaine
    Et 60 minutes déjà prévues le "2026-11-25" à partir de 06:00
    Quand une visite de 60 minutes le "2026-11-24" à 20:00 est contrôlée
    Alors l'écart est "REPOS_MINIMAL" de 540 minutes pour une limite de 720 minutes

  Scénario: CE-583-06 — l'établissement peut bloquer
    Étant donné des règles de travail de 0 heures de repos, 8 heures par jour et 0 heures par semaine
    Et 450 minutes déjà prévues le "2026-11-24" à partir de 08:00
    Quand une visite de 60 minutes le "2026-11-24" à 16:00 est contrôlée selon une règle où la règle de travail bloque
    Alors un seul conflit REGLE_DE_TRAVAIL de gravité BLOCAGE est relevé

  Scénario: CE-583-07 — une règle négative est refusée
    Quand des règles de travail de -1 heures de repos sont construites
    Alors elle est refusée avec le message "durée positive"

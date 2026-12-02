# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-584-seuil-de-duree-par-type-d-absence.md
Fonctionnalité: Seuil de durée par type d'absence (Devis 2.7, 5.5, 5.12, US-584)
  Au-delà du seuil de son type, une absence appelle le transfert temporaire de la charge pour sa période; en deçà,
  la réaffectation occurrence par occurrence; le jour en cours reste toujours traité à l'occurrence. Un transfert
  temporaire ne vise que la période de l'absence et se rend ensuite à l'intervenant de retour.

  Contexte:
    Étant donné un type d'absence dont le seuil est de 5 jours

  Scénario: CE-01 — une absence au seuil se réaffecte à l'occurrence
    Quand la continuité propose pour une absence du "2026-11-24" au "2026-11-28"
    Alors la voie proposée est "REAFFECTATION_A_L_OCCURRENCE"
    Et les jours à l'occurrence vont du "2026-11-24" au "2026-11-28"
    Et aucun transfert n'est proposé

  Scénario: CE-02 — une absence au-delà du seuil appelle le transfert temporaire
    Quand la continuité propose pour une absence du "2026-11-24" au "2026-12-04"
    Alors la voie proposée est "TRANSFERT_TEMPORAIRE"
    Et le transfert proposé va du "2026-11-24" au "2026-12-04"
    Et aucun jour n'est à l'occurrence

  Scénario: CE-03 — le jour en cours reste à l'occurrence
    Quand la continuité propose pour une absence du "2026-11-20" au "2026-12-04"
    Alors la voie proposée est "TRANSFERT_TEMPORAIRE"
    Et les jours à l'occurrence vont du "2026-11-23" au "2026-11-23"
    Et le transfert proposé va du "2026-11-24" au "2026-12-04"

  Scénario: CE-04 — une longue absence qui finit aujourd'hui
    Quand la continuité propose pour une absence du "2026-11-10" au "2026-11-23"
    Alors la voie proposée est "REAFFECTATION_A_L_OCCURRENCE"
    Et les jours à l'occurrence vont du "2026-11-23" au "2026-11-23"

  Scénario: CE-05 — une absence terminée ne se propose plus
    Quand la continuité propose pour une absence du "2026-11-10" au "2026-11-22"
    Alors la proposition est refusée avec "terminée"

  Scénario: CE-06 — un seuil hors bornes
    Quand le seuil d'un type est lu à "0"
    Alors la proposition est refusée avec "de 1 à 365 jours"

  Scénario: CE-07 — un type sans attribut de seuil
    Quand le seuil d'un type sans attribut est lu
    Alors le seuil lu est de 5 jours

  Scénario: CE-08 — le transfert temporaire ne vise que la période de l'absence
    Étant donné un transfert temporaire de "inf.a" à "inf.b" du "2026-11-24" au "2026-11-28"
    Alors l'occurrence de "inf.a" du "2026-11-28" est visée par le transfert
    Et l'occurrence de "inf.a" du "2026-11-29" n'est pas visée par le transfert

  Scénario: CE-09 — un transfert temporaire finit au plus tôt à sa date d'effet
    Quand un transfert temporaire de "inf.a" à "inf.b" va du "2026-11-26" au "2026-11-25"
    Alors la proposition est refusée avec "au plus tôt"

  Scénario: CE-10 — le retour ne rend que ce qui est passé
    Étant donné un transfert temporaire de "inf.a" à "inf.b" du "2026-11-24" au "2026-11-28"
    Quand le transfert est exécuté avec une tâche passée, une tâche laissée en place et une visite passée
    Alors seule la tâche passée est à rendre
    Et le retour va de "inf.b" à "inf.a", sans terme

  Scénario: CE-11 — seul un transfert temporaire se rend
    Étant donné un transfert sans terme de "inf.a" à "inf.b" à compter du "2026-11-24"
    Quand le transfert est exécuté avec une tâche passée, une tâche laissée en place et une visite passée
    Et le transfert est rendu
    Alors la proposition est refusée avec "temporaire"

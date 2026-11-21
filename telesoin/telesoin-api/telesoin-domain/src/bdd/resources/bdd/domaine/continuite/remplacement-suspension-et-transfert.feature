# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-420-remplacement-suspension-et-transfert.md
Fonctionnalité: Remplacement, suspension et transfert de charge (Devis 2.7, 5.5, 5.11, 5.12, US-420)
  Un intervenant se remplace sur une occurrence sans effacer son assignation; une suspension tient en
  attente les occurrences à venir de l'usager et sa reprise les rend; un transfert vise ce que l'intervenant
  porte à compter de sa date d'effet, et son rapport dit ce qui est passé et ce qui est resté.

  Scénario: CE-01 — inf.a remplacée par inf.b, motif gardé
    Étant donné une occurrence du "2026-11-24" assignée à "inf.a"
    Quand "inf.a" y est remplacée par "inf.b" pour absence
    Alors l'occurrence compte pour seul participant "inf.b"
    Et le retrait de "inf.a" garde son motif

  Scénario: CE-02 — une intervenante retirée ne revient pas
    Étant donné une occurrence du "2026-11-24" assignée à "inf.a"
    Et "inf.a" y est remplacée par "inf.b" pour absence
    Quand "inf.a" est réassignée à l'occurrence
    Alors le geste de continuité est refusé avec "retiré"

  Scénario: CE-03 — une occurrence suspendue ne change pas d'intervenant
    Étant donné une occurrence du "2026-11-24" assignée à "inf.a"
    Et l'occurrence est suspendue
    Quand "inf.a" y est remplacée par "inf.b" pour absence
    Alors le geste de continuité est refusé avec "suspendue"

  Scénario: CE-04 — la suspension vise les occurrences à venir de son usager
    Étant donné une suspension des services de l'usager à compter du "2026-11-24"
    Alors l'occurrence de l'usager du "2026-11-24" est visée
    Et l'occurrence d'un autre usager du "2026-11-24" n'est pas visée

  Scénario: CE-05 — la reprise rend les occurrences à compter de son jour
    Étant donné une suspension des services de l'usager à compter du "2026-11-24"
    Quand les services reprennent le "2026-11-26"
    Alors l'occurrence suspendue du "2026-11-26" est rendue
    Et l'occurrence suspendue du "2026-11-24" n'est pas rendue

  Scénario: CE-06 — une suspension ne commence pas dans le passé
    Quand une suspension des services commence le "2026-11-22"
    Alors le geste de continuité est refusé avec "passé"

  Scénario: CE-07 — le transfert vise ce qui suit sa date d'effet
    Étant donné un transfert en bloc de "inf.a" à "inf.b" à compter du "2026-11-25"
    Alors l'occurrence de "inf.a" du "2026-11-25" est transférée
    Et l'occurrence de "inf.a" du "2026-11-24" n'est pas transférée

  Scénario: CE-08 — un transfert où rien ne passe est refusé
    Étant donné un transfert en bloc de "inf.a" à "inf.b" à compter du "2026-11-25"
    Quand le transfert est inscrit avec une tâche laissée en place
    Alors le geste de continuité est refusé avec "Rien à transférer"

  Scénario: CE-09 — le rapport compte ce qui passe et ce qui reste
    Étant donné un transfert en bloc de "inf.a" à "inf.b" à compter du "2026-11-25"
    Quand le transfert est inscrit avec une tâche transférée et une tâche laissée en place
    Alors le rapport compte 1 élément transféré et 1 laissé en place

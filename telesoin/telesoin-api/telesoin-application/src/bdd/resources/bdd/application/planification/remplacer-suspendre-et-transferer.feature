# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-420-remplacer-suspendre-et-transferer.md
Fonctionnalité: Remplacer, suspendre et transférer selon ses droits (Devis 2.7, 5.5, 5.11, 5.12, US-420)
  Le pilotage remplace une intervenante absente parmi les remplaçants proposés, suspend et reprend les
  services d'un usager, et transfère une charge après en avoir vu l'aperçu; chaque geste est tracé.

  Contexte:
    Étant donné une visite chez Louise mardi à 9 h assignée à inf.a, dans l'équipe SAD

  Scénario: CE-01 — les remplaçants proposés passent les contrôles
    Étant donné inf.a absente mardi
    Quand le pilotage demande les remplaçants d'inf.a pour la visite
    Alors inf.b est proposée avec l'avertissement "INDISPONIBILITE"

  Scénario: CE-02 — un remplacement avec avertissement attend un motif
    Quand le pilotage remplace inf.a par inf.b sans motif d'acceptation
    Alors le remplacement attend un motif pour "INDISPONIBILITE"

  Scénario: CE-03 — le remplacement est tracé
    Quand le pilotage remplace inf.a par inf.b avec un motif d'acceptation
    Alors la visite est portée par "inf.b"
    Et le remplacement nomme "inf.a", le motif "Absence de l'intervenant" et l'auteur "pilote"

  Scénario: CE-04 — une intervenante ne remplace pas
    Quand une intervenante remplace inf.a par inf.b avec un motif d'acceptation
    Alors le remplacement est refusé faute de droit

  Scénario: CE-05 — la suspension tient la visite en attente
    Quand le pilotage suspend les services de Louise dès mardi pour hospitalisation
    Alors la visite est "SUSPENDUE"
    Et la suspension liste 1 intervention touchée

  Scénario: CE-06 — la reprise rend la visite
    Étant donné les services de Louise suspendus dès mardi pour hospitalisation
    Quand le pilotage reprend les services de Louise mardi
    Alors la visite est "PREVUE"

  Scénario: CE-07 — l'aperçu ne change rien
    Quand le pilotage demande l'aperçu du transfert en bloc d'inf.a à inf.b dès mardi
    Alors l'aperçu compte 1 élément transférable et 0 laissé en place
    Et la visite est portée par "inf.a"

  Scénario: CE-08 — le transfert en bloc s'exécute et laisse son rapport
    Quand le pilotage transfère en bloc la charge d'inf.a à inf.b dès mardi avec un motif d'acceptation
    Alors le rapport du transfert compte 1 élément transféré
    Et la visite est portée par "inf.b"

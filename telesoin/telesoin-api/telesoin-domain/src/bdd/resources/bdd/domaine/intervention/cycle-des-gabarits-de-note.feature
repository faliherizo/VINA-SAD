# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-615-cycle-des-gabarits-de-note.md
Fonctionnalité: Gabarits de note au cycle des formulaires (Devis 4.10; ADR-0219)
  Une version de gabarit publiée se retire par un retrait daté et motivé, jamais dans le passé; le retrait
  n'agit qu'à sa date et pour son établissement, et ne change rien aux brouillons déjà partis de la version.

  Contexte:
    Étant donné le gabarit "VISITE-SAD" en version 1, ciblé sur la profession "INFIRMIERE" et le contexte "DOMICILE"

  Scénario: CE-01 — un retrait effectif soustrait la version
    Quand la version publiée est retirée à 10:00, effective aussitôt, motif "Remplacé par le protocole 2026"
    Alors à 10:00 la version n'est pas proposée, motif "gabarit retiré"
    Et à 10:00 l'état de la version est "RETIREE"
    Et le retrait porte le motif "Remplacé par le protocole 2026", l'auteur "pilote" et l'instant 10:00

  Scénario: CE-02 — un retrait daté à l'avenir n'agit qu'à sa date
    Quand la version publiée est retirée à 10:00, effective le lendemain à 08:00, motif "Fin du programme"
    Alors à 10:00 la version est proposée
    Et à 10:00 l'état de la version est "RETRAIT_PREVU"
    Et le lendemain à 08:00 la version n'est pas proposée, motif "gabarit retiré"
    Et le lendemain à 08:00 l'état de la version est "RETIREE"

  Scénario: CE-03 — un retrait ne se date pas dans le passé
    Quand la version publiée est retirée à 10:00, effective à 09:00, motif "Erreur"
    Alors le retrait est refusé : "passé"

  Scénario: CE-04 — un retrait dit pourquoi
    Quand la version publiée est retirée à 10:00, effective aussitôt, sans motif
    Alors le retrait est refusé : "motif"

  Scénario: CE-05 — republier rend le gabarit sans faire revivre la version retirée
    Étant donné la version publiée est retirée à 10:00, effective aussitôt, motif "Texte à revoir"
    Quand la version 2 est publiée à 10:30
    Alors à 11:00 la version 2 est proposée, état "PROPOSEE"
    Et à 11:00 la version 1 est dans l'état "RETIREE"

  Scénario: CE-06 — un brouillon garde la version dont il est parti
    Étant donné la version 2 est publiée à 10:30
    Quand un brouillon est ouvert depuis la version 2
    Et la version 2 est retirée à 11:00, effective aussitôt, motif "Texte à revoir"
    Alors le brouillon cite le gabarit "VISITE-SAD" en version 2
    Et le brouillon garde le texte de la version 2

  Scénario: CE-07 — un retrait ne vaut que pour son établissement
    Quand un autre établissement consigne le retrait de "VISITE-SAD" version 1 à 10:00
    Alors à 10:00 la version est proposée
    Et aucun retrait n'est retenu pour la version

  Plan du scénario: CE-08 — la version citée est une version réelle
    Quand on cite le gabarit "<code>" en version <version>
    Alors la citation est refusée

    Exemples:
      | code       | version |
      | VISITE-SAD | 0       |
      |            | 1       |

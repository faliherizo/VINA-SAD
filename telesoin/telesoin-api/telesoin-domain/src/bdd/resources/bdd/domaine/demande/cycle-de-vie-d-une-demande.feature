# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-401-cycle-de-vie-d-une-demande.md
Fonctionnalité: Cycle de vie d'une demande de services (Devis 2.2, US-401)
  Une demande suit le cycle de vie que l'établissement a publié. Les gestes qui la suspendent,
  la refusent, la ferment, l'annulent ou la rouvrent sont motivés, pour que l'équipe sache pourquoi.

  Contexte:
    Étant donné une demande de services reçue selon le cycle par défaut

  Scénario: CE-01 — une demande reçue entre par l'état initial du cycle
    Alors la demande est à l'état "RECUE" de nature "NOUVELLE"
    Et son historique compte 1 événement

  Scénario: CE-02 — prendre en charge ne demande pas de motif
    Quand l'intervenant emprunte la transition "PRENDRE_EN_CHARGE" sans motif
    Alors la demande est à l'état "EN_TRAITEMENT" de nature "EN_COURS"

  Scénario: CE-03 — fermer sans motif est refusé et ne change rien
    Étant donné que la demande a été prise en charge
    Quand l'intervenant emprunte la transition "FERMER" sans motif
    Alors le geste est refusé avec un message contenant "exige un motif"
    Et la demande est à l'état "EN_TRAITEMENT" de nature "EN_COURS"

  Scénario: CE-04 — une demande fermée se rouvre, motif à l'appui
    Étant donné que la demande a été prise en charge
    Quand l'intervenant emprunte la transition "FERMER" avec le motif "Objectifs atteints"
    Et l'intervenant emprunte la transition "ROUVRIR" avec le motif "Nouvelle plaie signalée par la fille"
    Alors la demande est à l'état "EN_TRAITEMENT" de nature "EN_COURS"

  Scénario: CE-05 — rouvrir sans motif est refusé
    Étant donné que la demande a été prise en charge
    Et que la demande a été fermée avec le motif "Objectifs atteints"
    Quand l'intervenant emprunte la transition "ROUVRIR" sans motif
    Alors le geste est refusé avec un message contenant "exige un motif"
    Et la demande est à l'état "FERMEE" de nature "FERMEE"

  Scénario: CE-06 — l'annulation clôt le cycle
    Quand l'intervenant emprunte la transition "ANNULER" avec le motif "Saisie en double"
    Et l'intervenant emprunte la transition "PRENDRE_EN_CHARGE" sans motif
    Alors le geste est refusé avec un message contenant "n'est pas possible"
    Et la demande est à l'état "ANNULEE" de nature "ANNULEE"

  Scénario: CE-07 — seules les transitions offertes depuis l'état courant existent
    Quand l'intervenant emprunte la transition "FERMER" avec le motif "Objectifs atteints"
    Alors le geste est refusé avec un message contenant "n'est pas possible depuis « Reçue »"

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-401-traiter-une-demande-selon-ses-droits.md
Fonctionnalité: Traiter une demande de services selon ses droits (Devis 2.1, 2.2, US-401)
  L'inscription reçoit les demandes; l'équipe qui les porte les traite. Ce que l'on ne peut pas
  traiter est refusé, et ce qui sort de sa portée d'équipe n'existe pas pour soi.

  Contexte:
    Étant donné l'usagère "Louise Tremblay" inscrite à l'établissement
    Et une demande reçue par l'inscription pour l'équipe "Nord"

  Scénario: CE-01 — l'inscription reçoit, elle ne traite pas
    Alors la demande est « Reçue » de nature "NOUVELLE"
    Et l'inscription ne se voit offrir aucune transition

  Scénario: CE-02 — l'intervenante prend la demande en charge
    Quand l'intervenante emprunte la transition "PRENDRE_EN_CHARGE"
    Alors la demande est « Prise en charge » de nature "EN_COURS"

  Scénario: CE-03 — sans la permission de la transition, rien ne bouge
    Quand l'inscription emprunte la transition "PRENDRE_EN_CHARGE"
    Alors l'accès est refusé
    Et la demande est « Reçue » de nature "NOUVELLE"

  Scénario: CE-04 — hors de sa portée d'équipe, la demande est introuvable
    Quand une intervenante de l'équipe "Sud", limitée à ses équipes, consulte la demande
    Alors la demande est introuvable

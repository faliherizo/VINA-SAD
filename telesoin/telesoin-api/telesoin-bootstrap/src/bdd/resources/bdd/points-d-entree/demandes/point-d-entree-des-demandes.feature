# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-401-point-d-entree-des-demandes.md
Fonctionnalité: Point d'entrée des demandes de services (Devis 2.1, 2.2, US-401)
  L'API reçoit, file et fait avancer les demandes dans la vraie base, sous les mêmes règles
  d'accès que l'écran : refus par défaut et cloisonnement entre établissements.

  Contexte:
    Étant donné un établissement neuf avec l'usagère "Louise Tremblay" et l'équipe "Nord"

  Scénario: CE-01 — l'inscription reçoit une demande
    Quand l'inscription reçoit une demande pour l'équipe "Nord"
    Alors la réponse a le statut 201
    Et la demande est à l'état « Reçue »

  Scénario: CE-02 — la file de l'intervenante compte la demande reçue
    Étant donné une demande reçue pour l'équipe "Nord"
    Quand l'intervenante consulte la file de travail
    Alors la réponse a le statut 200
    Et la file compte 1 demande

  Scénario: CE-03 — l'intervenante prend la demande en charge
    Étant donné une demande reçue pour l'équipe "Nord"
    Quand l'intervenante emprunte la transition "PRENDRE_EN_CHARGE"
    Alors la réponse a le statut 200
    Et la demande est à l'état « Prise en charge »

  Scénario: CE-04 — l'inscription ne peut pas traiter la demande
    Étant donné une demande reçue pour l'équipe "Nord"
    Quand l'inscription emprunte la transition "PRENDRE_EN_CHARGE"
    Alors la réponse a le statut 403

  Scénario: CE-05 — un autre établissement ne voit pas la demande
    Étant donné une demande reçue pour l'équipe "Nord"
    Quand une intervenante d'un autre établissement consulte la demande
    Alors la réponse a le statut 404

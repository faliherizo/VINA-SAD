# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-629-liaison-preparee-par-l-administration.md
Fonctionnalité: Liaison institutionnelle préparée par l'administration (Devis 18.1, 18.8, 18.12; ADR-0261; US-629)
  Une personne qui travaille dans deux établissements du même locataire Entra ID garde un seul sujet. Son UPN désigne
  son premier compte; l'administration du second établissement prépare la liaison de l'autre par l'identifiant
  d'objet Entra ID, que la première connexion confirme.

  Contexte:
    Étant donné l'établissement d'Abitibi qui a déclaré le locataire Entra ID de Santé Québec

  Scénario: CE-01 — une identité, un second compte
    Quand l'administration prépare l'identifiant d'objet "11111111-1111-4111-8111-111111111111" pour "inf.tremblay.at"
    Et la personne d'identifiant d'objet "11111111-1111-4111-8111-111111111111" se connecte
    Alors le compte désigné est "inf.tremblay.at"
    Et aucune liaison préparée n'attend

  Scénario: CE-02 — un identifiant d'objet est un GUID
    Quand l'administration prépare l'identifiant d'objet "julie@sante.quebec" pour "inf.tremblay.at"
    Alors la préparation est refusée

  Scénario: CE-03 — jamais par-dessus une liaison
    Étant donné "inf.tremblay.at" déjà lié à une identité du fournisseur
    Quand l'administration prépare l'identifiant d'objet "11111111-1111-4111-8111-111111111111" pour "inf.tremblay.at"
    Alors la préparation est refusée

  Scénario: CE-04 — une personne, un compte attendu
    Quand l'administration prépare l'identifiant d'objet "11111111-1111-4111-8111-111111111111" pour "inf.cote.at"
    Et l'administration prépare l'identifiant d'objet "11111111-1111-4111-8111-111111111111" pour "inf.tremblay.at"
    Alors la préparation est refusée

  Scénario: CE-05 — cloisonnement
    Quand l'administration prépare l'identifiant d'objet "11111111-1111-4111-8111-111111111111" pour "inf.tremblay"
    Alors le compte est introuvable

  Scénario: CE-06 — elle expire
    Quand l'administration prépare l'identifiant d'objet "11111111-1111-4111-8111-111111111111" pour "inf.tremblay.at"
    Et 31 jours passent sans que la personne se connecte
    Et la personne d'identifiant d'objet "11111111-1111-4111-8111-111111111111" se connecte
    Alors aucun compte n'est désigné

  Scénario: CE-07 — révocable
    Quand l'administration prépare l'identifiant d'objet "11111111-1111-4111-8111-111111111111" pour "inf.tremblay.at"
    Et l'administration révoque la liaison préparée de "inf.tremblay.at"
    Et la personne d'identifiant d'objet "11111111-1111-4111-8111-111111111111" se connecte
    Alors aucun compte n'est désigné

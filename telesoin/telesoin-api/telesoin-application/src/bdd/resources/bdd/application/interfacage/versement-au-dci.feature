# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-409-recevoir-les-changements-de-situation.md (CE-10, CE-11)
Fonctionnalité: Versement des notes au DCI (Devis 19.10, 19.5, 19.6, US-409)
  Chaque note d'intervention consignée est versée une fois au DCI en message MDM; seul l'accusé AA la dit versée.

  Contexte:
    Étant donné une note d'intervention consignée pour Louise

  Scénario: CE-10 — la note part une fois, et le DCI l'accepte
    Quand le versement au DCI passe, le DCI acceptant
    Alors un message "MDM^T02" porte la note sous le NAM de Louise
    Et le versement est "TRAITE" au journal d'interface
    Et un second versement n'émet rien

  Scénario: CE-11 — un refus du DCI se reprend sans perte
    Quand le versement au DCI passe, le DCI refusant pour "Usager inconnu au DCI"
    Alors le versement est "EN_ERREUR" au journal d'interface, avec "Usager inconnu au DCI"
    Quand le versement au DCI passe, le DCI acceptant
    Alors le versement est "TRAITE" au journal d'interface

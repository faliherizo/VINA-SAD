# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-522-periode-de-depot-des-temoins-du-journal.md
Fonctionnalité: La période de dépôt des témoins du journal se règle de 5 à 60 minutes (US-522, Devis 16.14, ADR-0135)

  Scénario: CE-01 — sans réglage, un quart d'heure
    Quand la période de dépôt des témoins n'est pas réglée
    Alors les témoins sont déposés toutes les 15 minutes

  Plan du Scénario: CE-02 — les bornes sont admises
    Quand la période de dépôt des témoins est réglée à <minutes> minutes
    Alors les témoins sont déposés toutes les <minutes> minutes

    Exemples:
      | minutes |
      | 5       |
      | 60      |

  Plan du Scénario: CE-03 — hors bornes, le réglage est refusé
    Quand la période de dépôt des témoins est réglée à <minutes> minutes
    Alors le réglage est refusé : "se règle de 5 à 60 minutes"

    Exemples:
      | minutes |
      | 2       |
      | 120     |

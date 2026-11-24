# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-431-disponibilites-des-partenaires.md
Fonctionnalité: Les disponibilités déclarées par les partenaires (Devis 8.4, US-431)
  Un partenaire déclare combien de nouvelles prises en charge il peut accepter sur une période; la plus récente
  déclaration qui couvre un jour fait foi pour ce jour.

  Scénario: CE-01 — la disponibilité déclarée se lit
    Étant donné une disponibilité de 4 places du "2026-11-01" au "2026-11-30"
    Alors le "2026-11-10", la disponibilité est de 4 places

  Scénario: CE-02 — la plus récente qui couvre le jour fait foi
    Étant donné une disponibilité de 4 places du "2026-11-01" au "2026-11-30"
    Et plus tard une disponibilité de 0 places du "2026-11-09" au "2026-11-15"
    Alors le "2026-11-10", la disponibilité est de 0 places

  Scénario: CE-03 — hors de la semaine, la déclaration plus ancienne vaut encore
    Étant donné une disponibilité de 4 places du "2026-11-01" au "2026-11-30"
    Et plus tard une disponibilité de 0 places du "2026-11-09" au "2026-11-15"
    Alors le "2026-11-20", la disponibilité est de 4 places

  Scénario: CE-04 — rien n'est supposé hors des périodes déclarées
    Étant donné une disponibilité de 4 places du "2026-11-01" au "2026-11-30"
    Alors le "2026-12-01", aucune disponibilité ne fait foi

  Scénario: CE-05 — une période à l'envers est refusée
    Quand une disponibilité de 2 places du "2026-11-30" au "2026-11-01" est déclarée
    Alors la déclaration est refusée

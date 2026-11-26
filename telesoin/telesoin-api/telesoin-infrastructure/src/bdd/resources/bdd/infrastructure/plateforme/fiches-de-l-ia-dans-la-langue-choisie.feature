# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-488-gouvernance-de-l-ia-dans-la-langue-choisie.md
Fonctionnalité: Fiches des systèmes d'IA dans la langue choisie (Devis 1.2, US-488)
  Une autre langue ne répond que pour ce qui y est rédigé : ce qui ne l'est pas reste en français, et l'écran
  l'annonce (ADR-0122).

  Scénario: CE-01 — une rubrique rédigée en anglais
    Quand on lit "ia.systeme.guide.nom" en "en"
    Alors on lit "Application guide"

  Scénario: CE-02 — une rubrique rédigée en français seulement
    Quand on lit "module.plateforme.libelle" en "en"
    Alors rien n'est rédigé dans cette langue

  Scénario: CE-03 — le français reste la référence
    Quand on lit "ia.systeme.guide.nom" en "fr"
    Alors on lit "Guide de l'application"

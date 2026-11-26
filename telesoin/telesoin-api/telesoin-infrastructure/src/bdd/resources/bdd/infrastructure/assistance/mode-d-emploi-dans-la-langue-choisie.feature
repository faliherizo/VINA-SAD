# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-487-mode-d-emploi-en-anglais.md
Fonctionnalité: Mode d'emploi dans la langue choisie (Devis 1.2, US-487)
  Le mode d'emploi se lit dans la langue de l'interface, avec les mêmes sections et les mêmes écrans; une page non
  traduite reste en français et le dit (ADR-0122).

  Scénario: CE-01 — la section d'un écran, en anglais
    Étant donné le mode d'emploi livré
    Quand on le lit en "en"
    Alors la section de l'écran "/tableau-bord" s'intitule "Population dashboard"
    Et chaque section se déclare en "en"

  Scénario: CE-02 — mêmes écrans dans chaque langue
    Étant donné le mode d'emploi livré
    Quand on le lit en "en"
    Alors ses rattachements sont ceux du français, dans le même ordre

  Scénario: CE-03 — une langue non livrée se lit en français
    Étant donné le mode d'emploi livré
    Quand on le lit en "de"
    Alors la section de l'écran "/tableau-bord" s'intitule "Tableau de bord populationnel"
    Et chaque section se déclare en "fr"

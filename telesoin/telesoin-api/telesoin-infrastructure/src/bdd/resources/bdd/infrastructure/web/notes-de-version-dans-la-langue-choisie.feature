# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-489-notes-de-version-en-anglais.md
Fonctionnalité: Notes de version dans la langue choisie (Devis 1.2, US-489)
  Une note se lit en anglais si l'exploitation l'a rédigée entière en anglais; sinon en français, et elle le dit.

  Scénario: CE-01 — une note rédigée entière en anglais
    Étant donné une note titrée "Version de décembre" en français et "December release" en anglais
    Et un élément "Export JSON Lines" traduit par "JSON Lines export"
    Quand on la lit en "en"
    Alors elle s'intitule "December release" et dit "JSON Lines export"
    Et elle se déclare en "en"

  Scénario: CE-02 — un élément sans version anglaise : la note reste en français
    Étant donné une note titrée "Version de décembre" en français et "December release" en anglais
    Et un élément "Export JSON Lines" sans version anglaise
    Quand on la lit en "en"
    Alors elle s'intitule "Version de décembre" et dit "Export JSON Lines"
    Et elle se déclare en "fr"

  Scénario: CE-03 — en français, le français
    Étant donné une note titrée "Version de décembre" en français et "December release" en anglais
    Et un élément "Export JSON Lines" traduit par "JSON Lines export"
    Quand on la lit en "fr"
    Alors elle s'intitule "Version de décembre" et dit "Export JSON Lines"
    Et elle se déclare en "fr"

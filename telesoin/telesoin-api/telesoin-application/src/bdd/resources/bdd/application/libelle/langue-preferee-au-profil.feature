# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-483-langue-preferee-au-profil.md
Fonctionnalité: La langue de l'interface retenue au profil de la personne (Devis 1.2, US-483)
  La langue choisie suit la personne d'un poste à l'autre; elle prime sur celle du navigateur, et le
  français vaut à défaut de l'une et de l'autre (ADR-0120).

  Scénario: CE-01 — sans préférence, le navigateur décide
    Étant donné la personne "inf.tremblay" sans préférence de langue
    Alors elle n'a aucune préférence de langue
    Et la langue effective de "inf.tremblay" pour un navigateur "en-US" est "en"
    Et la langue effective de "inf.tremblay" pour un navigateur "" est "fr"

  Scénario: CE-02 — la préférence est retenue au profil
    Étant donné la personne "inf.tremblay" sans préférence de langue
    Quand "inf.tremblay" choisit la langue "en"
    Alors la préférence de langue de "inf.tremblay" est "en"

  Scénario: CE-03 — la préférence prime sur le navigateur
    Étant donné la personne "inf.tremblay" qui préfère "en"
    Alors la langue effective de "inf.tremblay" pour un navigateur "fr-CA" est "en"

  Scénario: CE-04 — seules les langues livrées se choisissent
    Étant donné la personne "inf.tremblay" sans préférence de langue
    Quand "inf.tremblay" choisit la langue "de"
    Alors le choix est refusé parce que "n'est pas offerte"
    Et elle n'a aucune préférence de langue

  Scénario: CE-05 — la préférence est celle de la personne seule
    Étant donné la personne "inf.tremblay" qui préfère "en"
    Alors la langue effective de "dr.gagnon" pour un navigateur "fr-CA" est "fr"

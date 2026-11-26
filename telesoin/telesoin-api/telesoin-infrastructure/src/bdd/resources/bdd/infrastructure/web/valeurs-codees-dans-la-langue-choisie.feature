# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-491-valeurs-codees-dans-la-langue-choisie.md
Fonctionnalité: Valeurs codées exposées dans la langue choisie (Devis 1.2, US-491)
  Les libellés des valeurs codées que le serveur expose — protocoles, formats, familles d'appareils, paramètres,
  modes de collecte, types de question — suivent la langue de la requête, le français à défaut (ADR-0123).

  Scénario: CE-01 — une famille d'appareils, en anglais
    Étant donné une requête en "en"
    Quand on lit le libellé de la famille d'appareils "BALANCE"
    Alors le libellé lu est "Scale"

  Scénario: CE-02 — la même, en français
    Étant donné une requête en "fr-CA"
    Quand on lit le libellé de la famille d'appareils "BALANCE"
    Alors le libellé lu est "Balance"

  Scénario: CE-03 — une valeur que le fichier ne traduit pas
    Étant donné une requête en "en"
    Quand on lit le libellé d'une valeur hors fichier, rédigé "Valeur du domaine"
    Alors le libellé lu est "Valeur du domaine"

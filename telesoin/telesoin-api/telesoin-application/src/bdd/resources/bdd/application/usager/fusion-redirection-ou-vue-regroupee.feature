# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-637-fusion-redirection-ou-vue-regroupee.md
Fonctionnalité: Dossier fusionné : redirection ou vue regroupée, au choix de l'établissement (US-637, ADR-0243)
  Après une fusion logique, l'établissement choisit par paramètre de mener du dossier versé au dossier conservé, ou de
  montrer au dossier conservé le contenu des dossiers versés, chaque élément étiqueté de sa source. La redirection est
  le défaut; les droits ne changent pas.

  Scénario: CE-01 — rien de fixé : le dossier versé mène au dossier conservé
    Étant donné le dossier B versé dans le dossier A
    Quand l'inscription ouvre le dossier fusionné "B"
    Alors la présentation des dossiers fusionnés est "redirection"
    Et le dossier ouvert mène au dossier conservé "A"

  Scénario: CE-02 — rien de fixé : la vue regroupée est refusée
    Étant donné le dossier B versé dans le dossier A
    Quand le pilotage demande la vue regroupée du dossier "A"
    Alors la fusion est refusée : "n'a pas retenu la vue regroupée"

  Scénario: CE-03 — vue regroupée : le contenu du dossier versé, étiqueté de sa source
    Étant donné l'établissement qui retient la présentation "vue-regroupee"
    Et le dossier B versé dans le dossier A
    Et le dossier B qui porte l'identifiant I-CLSC "ICLSC-778" et une note
    Quand le pilotage demande la vue regroupée du dossier "B"
    Alors la vue regroupée montre 1 élément du dossier "B", en lecture seule
    Et chaque élément du dossier "B" est étiqueté "I-CLSC" "ICLSC-778"

  Scénario: CE-04 — sans droit à la chronologie, pas de vue regroupée
    Étant donné l'établissement qui retient la présentation "vue-regroupee"
    Et le dossier B versé dans le dossier A
    Quand l'inscription demande la vue regroupée du dossier "A"
    Alors la fusion est refusée faute de droit

  Scénario: CE-05 — un dossier conservé illisible n'est ni nommé ni ouvert
    Étant donné le dossier B versé dans un dossier que la personne ne peut pas lire
    Quand l'inscription ouvre le dossier fusionné "B"
    Alors la fusion est refusée : "que vous ne pouvez pas consulter"

  Scénario: CE-06 — une fusion annulée rend les dossiers distincts
    Étant donné le dossier B versé dans le dossier A
    Et la fusion de B dans A annulée
    Quand l'inscription ouvre le dossier fusionné "B"
    Alors le dossier ouvert n'est versé dans aucun dossier

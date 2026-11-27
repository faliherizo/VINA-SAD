# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-538-preremplissage-hors-ligne.md
Fonctionnalité: Formulaire prérempli d'une donnée du dossier, rempli hors ligne (US-538; Devis 6.8)
  Le paquet de tournée emporte, pour chaque formulaire emporté, les seules valeurs du dossier que ses questions
  déclarent, lues sous les droits de l'intervenante et datées de leur lecture. Au rejeu, le serveur relit la valeur
  courante : si celle que la saisie a reprise a changé depuis, la saisie entre en conflit et se conserve.

  Contexte:
    Étant donné le formulaire d'identité dont le nom et le téléphone se préremplissent de la fiche de Jeanne

  Scénario: CE-01 — le formulaire prérempli se remplit hors ligne
    Alors le formulaire d'identité se remplit hors ligne sans exiger de langage

  Scénario: CE-02 — le paquet emporte la seule valeur déclarée, datée de sa lecture
    Quand un appareil télécharge la tournée de Jeanne
    Alors le dossier de Jeanne emporte la seule valeur "Lavoie, Jeanne" pour la question "NOM" du formulaire d'identité
    Et cette valeur est datée de l'instant du téléchargement

  Scénario: CE-03 — reprise et inchangée au dossier, la saisie est versée
    Quand l'intervenante synchronise le nom "Lavoie, Jeanne" repris de la valeur emportée "Lavoie, Jeanne"
    Alors la saisie d'identité est "APPLIQUEE"
    Et la fiche d'identité porte le nom "Lavoie, Jeanne"

  Scénario: CE-04 — changée au dossier depuis, la saisie entre en conflit sans se perdre
    Étant donné que la fiche de Jeanne a été renommée "Lavoie-Roy" depuis le téléchargement
    Quand l'intervenante synchronise le nom "Lavoie, Jeanne" repris de la valeur emportée "Lavoie, Jeanne"
    Alors la saisie d'identité est "EN_CONFLIT"
    Et le motif du conflit cite la valeur courante "Lavoie-Roy, Jeanne"
    Et aucune fiche d'identité n'est versée
    Et une réconciliation de la saisie d'identité est ouverte

  Scénario: CE-05 — une réponse modifiée par l'intervenante est la sienne
    Étant donné que la fiche de Jeanne a été renommée "Lavoie-Roy" depuis le téléchargement
    Quand l'intervenante synchronise le nom "Lavoie-Roy, Jeanne" repris de la valeur emportée "Lavoie, Jeanne"
    Alors la saisie d'identité est "APPLIQUEE"
    Et la fiche d'identité porte le nom "Lavoie-Roy, Jeanne"

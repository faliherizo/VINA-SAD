# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-532-formulaire-a-calculs-hors-ligne.md
Fonctionnalité: Formulaires à calculs, sections répétées et validations croisées remplis hors ligne (US-532; Devis 6.8)
  L'appareil évalue le langage d'expressions des formulaires, dans la version que porte le paquet de tournée, et le
  serveur revalide tout au retour du réseau : un calcul qui diffère, ou une validation fausse, entre en conflit et se
  conserve. Un appareil qui ne connaît pas la version exigée ne remplit pas le formulaire hors ligne.

  Contexte:
    Étant donné le formulaire de plaies à section répétée, calcul, condition et validation croisée, et un formulaire prérempli du dossier

  Scénario: CE-01 — le formulaire à calculs s'emporte, le prérempli aussi depuis US-538
    Alors le formulaire "PLAIES" se remplit hors ligne et exige le langage 1
    Et le formulaire "NOM" se remplit hors ligne et exige le langage 0

  Scénario: CE-02 — un appareil trop ancien reçoit le formulaire nommé, sans le remplir
    Quand un appareil qui évalue le langage 1 télécharge la tournée de Jeanne
    Alors le formulaire "PLAIES" est remplissable avec 4 questions, 1 section et 1 validation
    Quand un appareil qui n'annonce aucun langage télécharge la tournée de Jeanne
    Alors le formulaire "PLAIES" est nommé, non remplissable, et exige le langage 1

  Scénario: CE-03 — rempli hors ligne, le formulaire est versé avec son total recalculé
    Quand l'intervenante synchronise les plaies "12" et "4", profonde à la première ligne, avec le total annoncé "16"
    Alors la saisie des plaies est "APPLIQUEE"
    Et la fiche des plaies porte le total "16" et la surface "4" en deuxième ligne

  Scénario: CE-04 — un total qui diffère du serveur entre en conflit
    Quand l'intervenante synchronise les plaies "12" et "4", profonde à la première ligne, avec le total annoncé "99"
    Alors la saisie des plaies est "EN_CONFLIT"
    Et aucune fiche des plaies n'est versée
    Et une réconciliation des plaies est ouverte

  Scénario: CE-05 — une validation croisée fausse entre en conflit
    Quand l'intervenante synchronise les plaies "25" et "10", profonde à la première ligne, avec le total annoncé "35"
    Alors la saisie des plaies est "EN_CONFLIT"
    Et aucune fiche des plaies n'est versée

  Scénario: CE-06 — l'âge se calcule au jour de la saisie, au calendrier de l'établissement
    Quand l'intervenante synchronise l'âge "26" calculé pour une naissance le "2000-03-01", saisi à "2027-03-01T04:30:00Z"
    Alors la saisie des plaies est "APPLIQUEE"
    Et la fiche de l'âge porte "26"

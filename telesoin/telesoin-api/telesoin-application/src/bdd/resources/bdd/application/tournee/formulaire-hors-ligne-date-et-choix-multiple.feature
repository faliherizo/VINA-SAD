# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-504-formulaire-hors-ligne-date-et-choix-multiple.md
Fonctionnalité: Dates et choix multiples remplis hors ligne pendant la visite (US-504; Devis 6.8)
  L'intervenante remplit sans réseau un formulaire qui demande une date et plusieurs choix. Le serveur revalide tout au
  retour du réseau : une date qui n'existe pas, ou un choix qui n'est pas offert, entre en conflit et se conserve.

  Contexte:
    Étant donné le formulaire "VISITE" à date et choix multiple et le formulaire "IMC" à valeur calculée

  Scénario: CE-01 — la date et le choix multiple s'emportent; le calcul aussi, depuis ADR-0140 (US-532)
    Alors le formulaire "VISITE" se remplit hors ligne
    Et le formulaire "IMC" se remplit hors ligne

  Scénario: CE-02 — rempli hors ligne, le formulaire est versé avec ses réponses
    Quand l'intervenante synchronise "VISITE" rempli hors ligne avec la date "2027-02-28" et les aides "CANNE,MARCHETTE"
    Alors la saisie du formulaire est "APPLIQUEE"
    Et la fiche porte la date "2027-02-28" et les aides "CANNE,MARCHETTE"

  Scénario: CE-03 — une date inexistante entre en conflit au serveur
    Quand l'intervenante synchronise "VISITE" rempli hors ligne avec la date "2027-02-30" et les aides "CANNE"
    Alors la saisie du formulaire est "EN_CONFLIT"
    Et aucune fiche n'est versée
    Et une réconciliation du formulaire est ouverte

  Scénario: CE-04 — un choix non offert entre en conflit au serveur
    Quand l'intervenante synchronise "VISITE" rempli hors ligne avec la date "2027-02-28" et les aides "CANNE,FAUTEUIL"
    Alors la saisie du formulaire est "EN_CONFLIT"
    Et aucune fiche n'est versée

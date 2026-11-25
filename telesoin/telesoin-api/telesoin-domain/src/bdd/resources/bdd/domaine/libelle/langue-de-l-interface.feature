# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-460-langue-de-l-interface-et-listes-administrees.md
Fonctionnalité: L'interface servie en anglais, et les dernières listes codées administrées (Devis 1.2, US-460)
  L'interface se lit en français ou en anglais; une clé que l'anglais ne traduit pas s'affiche en français.
  Le libellé d'un rôle de départ et le délai de prise en charge de chaque niveau d'alerte relèvent de
  l'établissement; les valeurs que le code d'autorisation ou de priorisation désigne restent codées (ADR-0108).

  Scénario: CE-01 — les libellés anglais sont servis
    Étant donné des libellés livrés dont "ecran.accueil.titre" vaut "Bonjour" en "fr" et "Hello" en "en"
    Alors le libellé "ecran.accueil.titre" se lit "Hello" en "en"

  Scénario: CE-02 — une clé non traduite se lit en français
    Étant donné des libellés livrés dont "ecran.accueil.titre" vaut "Bonjour" en "fr" seulement
    Alors le libellé "ecran.accueil.titre" se lit "Bonjour" en "en"

  Scénario: CE-03 — une surcharge anglaise d'une clé non traduite
    Étant donné des libellés livrés dont "ecran.accueil.titre" vaut "Bonjour" en "fr" seulement
    Quand l'établissement renomme "ecran.accueil.titre" en "en" par "Welcome"
    Alors le libellé "ecran.accueil.titre" se lit "Welcome" en "en"
    Et le libellé "ecran.accueil.titre" se lit "Bonjour" en "fr"

  Scénario: CE-04 — l'anglais ne déclare que des clés du français
    Quand des libellés livrés déclarent "ecran.inconnu.titre" en "en" seulement
    Alors les libellés livrés sont refusés parce que "une clé que le français ne déclare pas"

  Scénario: CE-05 — renommer un rôle de départ
    Étant donné le rôle de départ "Intervenant" de l'établissement
    Quand l'administration le renomme "Soins à domicile" sans toucher ses permissions
    Alors le rôle de départ s'appelle "Soins à domicile", avec les permissions et le rôle codé du modèle

  Scénario: CE-06 — renommer n'ouvre pas les permissions d'un rôle de départ
    Étant donné le rôle de départ "Intervenant" de l'établissement
    Quand l'administration le renomme "Soins" en lui retirant une permission
    Alors le rôle est refusé parce que "ses permissions restent celles du modèle"

  Scénario: CE-07 — le délai de prise en charge fixé par l'établissement
    Étant donné une alerte "URGENTE" générée il y a 180 minutes
    Quand l'établissement fixe à 120 minutes le délai de prise en charge de ce niveau
    Alors l'escalade est requise

  Scénario: CE-08 — le délai livré par défaut
    Étant donné une alerte "URGENTE" générée il y a 180 minutes
    Alors l'escalade n'est pas requise selon le délai livré du niveau

  Scénario: CE-09 — une traduction garde chaque paramètre du français
    Étant donné des libellés livrés dont "ecran.agenda.jour" vaut "{{jour}} — {{nombre}} intervention(s)" en "fr" seulement
    Quand sa traduction "ecran.agenda.jour" est livrée en "en" par "{{jour}}"
    Alors les libellés livrés sont refusés parce que "n'a pas les paramètres du français"

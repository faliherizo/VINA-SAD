# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-notes-progressives-et-gabarits.md
Fonctionnalité: Brouillon de note d'intervention et gabarits ciblés (Devis 4.5, 4.9; ADR-0057)
  Une note se rédige progressivement : le brouillon s'enregistre sans rien exiger, n'appartient qu'à son
  auteur, puis s'inscrit en note par un geste explicite ou se supprime. Les gabarits de notes se ciblent
  par les mêmes dimensions que les formulaires.

  Scénario: CE-01 — un brouillon s'enregistre incomplet
    Étant donné un brouillon de note ouvert à 14:00 par "inf.a"
    Quand "inf.a" enregistre le texte "Usager vu, à compléter"
    Alors le brouillon est "EN_COURS" avec le texte "Usager vu, à compléter"

  Scénario: CE-02 — le brouillon n'appartient qu'à son auteur
    Étant donné un brouillon de note ouvert à 14:00 par "inf.a"
    Quand "inf.b" enregistre le texte "Autre texte"
    Alors l'accès au brouillon est refusé
    Quand "inf.b" supprime le brouillon
    Alors l'accès au brouillon est refusé

  Scénario: CE-03 — l'inscription nomme ce qui manque, sans rien perdre
    Étant donné un brouillon de note ouvert à 14:00 par "inf.a"
    Et "inf.a" enregistre le texte "Usager vu"
    Quand "inf.a" demande l'inscription du brouillon
    Alors le geste sur le brouillon est refusé : "le type de note, la durée"
    Et le brouillon est "EN_COURS" avec le texte "Usager vu"

  Scénario: CE-04 — le brouillon complet s'inscrit en note, réalisée à son ouverture
    Étant donné un brouillon de note ouvert à 14:00 par "inf.a"
    Et "inf.a" complète le brouillon : texte "Pansement refait", 25 minutes
    Quand "inf.a" inscrit le brouillon à 16:00
    Alors le brouillon est "INSCRIT" avec le texte ""
    Et la note inscrite porte le texte "Pansement refait", réalisée à 14:00, consignée à 16:00

  Scénario: CE-05 — une note inscrite ne se modifie plus
    Étant donné un brouillon de note ouvert à 14:00 par "inf.a"
    Et "inf.a" complète le brouillon : texte "Pansement refait", 25 minutes
    Et "inf.a" inscrit le brouillon à 16:00
    Quand "inf.a" enregistre le texte "Correction"
    Alors le geste sur le brouillon est refusé : "déjà inscrit"

  Scénario: CE-06 — la suppression par l'auteur est sans retour
    Étant donné un brouillon de note ouvert à 14:00 par "inf.a"
    Et "inf.a" enregistre le texte "Brouillon inutile"
    Quand "inf.a" supprime le brouillon
    Alors le brouillon est "SUPPRIME" avec le texte ""
    Quand "inf.a" demande l'inscription du brouillon
    Alors le geste sur le brouillon est refusé : "supprimé"

  Scénario: CE-07 — le gabarit est proposé selon son ciblage
    Étant donné un gabarit "VISITE-SAD" ciblé sur la profession "INFIRMIERE" et le contexte "DOMICILE"
    Alors le gabarit est proposé à la profession "INFIRMIERE" dans le contexte "DOMICILE"
    Et le gabarit n'est pas proposé à la profession "TRAVAIL_SOCIAL" dans le contexte "DOMICILE", motif "profession"
    Et le gabarit n'est pas proposé dans une situation inconnue

  Scénario: CE-08 — un gabarit se retire par une version inactive
    Étant donné un gabarit "VISITE-SAD" ciblé sur la profession "INFIRMIERE" et le contexte "DOMICILE"
    Quand le gabarit est redéfini inactif
    Alors la version 2 n'est pas proposée à la profession "INFIRMIERE" dans le contexte "DOMICILE", motif "gabarit retiré"
    Et la version 1 reste active

  Scénario: CE-09 — le gabarit amorce le brouillon
    Étant donné un gabarit "VISITE-SAD" ciblé sur la profession "INFIRMIERE" et le contexte "DOMICILE"
    Quand un brouillon est ouvert depuis le gabarit
    Alors le brouillon part du type et du texte du gabarit, sans durée

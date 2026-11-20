# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-consignation-par-champ-d-exercice.md
Fonctionnalité: Consigner selon son champ d'exercice, compléter, signaler le retard et motiver les corrections (Devis 4.1, 4.6, 4.7, ADR-0039)
  L'administration réserve des types de note et des formulaires à des champs d'exercice et décide si leur
  correction exige un motif; le serveur le vérifie à chaque consignation, quel que soit l'écran.

  Contexte:
    Étant donné une infirmière et une travailleuse sociale à qui l'administration a attribué leur champ d'exercice

  Scénario: CE-01 — l'infirmière consigne un type réservé à son champ
    Étant donné l'administration a réservé le type de note "ENSEIGNEMENT" au champ "INFIRMIERE"
    Quand l'infirmière consigne une note de type "ENSEIGNEMENT"
    Alors la note est consignée

  Scénario: CE-02 — la travailleuse sociale ne consigne pas un type réservé à un autre champ
    Étant donné l'administration a réservé le type de note "ENSEIGNEMENT" au champ "INFIRMIERE"
    Quand la travailleuse sociale consigne une note de type "ENSEIGNEMENT"
    Alors la consignation est refusée pour son champ d'exercice
    Et aucune note n'est écrite

  Scénario: CE-03 — l'écran ne propose que les types permis
    Étant donné l'administration a réservé le type de note "ENSEIGNEMENT" au champ "INFIRMIERE"
    Quand la travailleuse sociale demande les types de note permis
    Alors seuls les types "APPEL_TELEPHONIQUE" lui sont proposés

  Scénario: CE-04 — une rectification sans motif, quand la règle du type le rend facultatif
    Étant donné l'administration a rendu le motif facultatif pour le type de note "APPEL_TELEPHONIQUE"
    Et l'infirmière a consigné une note de type "APPEL_TELEPHONIQUE"
    Quand l'infirmière rectifie cette note sans motif
    Alors la rectification est consignée sans motif

  Scénario: CE-05 — sans règle, la rectification exige un motif
    Étant donné l'infirmière a consigné une note de type "APPEL_TELEPHONIQUE"
    Quand l'infirmière rectifie cette note sans motif
    Alors la rectification est refusée faute de motif

  Scénario: CE-06 — un addenda se lit avec la note, qui n'est pas rectifiée
    Étant donné l'infirmière a consigné une note de type "APPEL_TELEPHONIQUE"
    Quand l'infirmière y ajoute l'addenda "Résultat de laboratoire reçu : normal."
    Alors la note relue porte l'addenda "Résultat de laboratoire reçu : normal." de "inf.essai"
    Et la note relue n'est pas rectifiée

  Scénario: CE-07 — une note consignée deux jours après l'intervention est signalée tardive
    Étant donné l'infirmière a consigné une note réalisée il y a 2 jours
    Alors la note relue est tardive, consignée 2880 minutes après l'intervention

  Scénario: CE-08 — un champ d'exercice inconnu ne se réserve pas
    Quand l'administration réserve le type de note "ENSEIGNEMENT" à un champ inconnu
    Alors la définition est refusée : valeur introuvable

  Scénario: CE-09 — seule l'administration définit les règles
    Quand l'infirmière tente de réserver le type de note "ENSEIGNEMENT"
    Alors la définition est refusée faute de droit

  Scénario: CE-10 — une fiche se corrige par une fiche nouvelle, liée et motivée
    Étant donné l'infirmière a rempli la grille de risque de chute
    Quand l'infirmière corrige la fiche avec le motif "Chute rapportée par la fille"
    Alors l'originale est marquée corrigée par la nouvelle fiche
    Et la nouvelle fiche corrige l'originale, avec le motif "Chute rapportée par la fille"

  Scénario: CE-11 — un formulaire réservé n'est ni offert ni rempli hors de son champ
    Étant donné l'administration a réservé le formulaire "GRILLE-CHUTE" au champ "INFIRMIERE"
    Quand la travailleuse sociale demande les formulaires offerts
    Alors aucun formulaire ne lui est offert
    Et la travailleuse sociale ne peut pas remplir la grille de risque de chute

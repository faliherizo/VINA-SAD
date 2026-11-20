# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-consignation-par-champ-d-exercice.md
Fonctionnalité: Consignation par champ d'exercice, addenda, notes tardives et corrections motivées (Devis 4.1, 4.6, 4.7, ADR-0039)
  Chaque catégorie d'intervenants documente ce qui relève de son champ d'exercice, vérifié par la règle
  du type d'information; une note se complète par un addenda, se signale tardive au-delà d'un seuil, et
  toute correction porte son auteur, son instant et, si la règle l'exige, son motif.

  Scénario: CE-01 — sans règle définie, la consignation reste ouverte et le motif exigé
    Étant donné aucune règle définie pour le type de note
    Quand un compte sans champ d'exercice veut consigner ce type
    Alors la consignation lui est ouverte
    Et le motif de correction est exigé

  Plan du scénario: CE-02 à CE-04 — une règle réservée au champ « infirmière »
    Étant donné une règle qui réserve le type de note au champ "INFIRMIERE"
    Quand un compte des champs "<champs>" veut consigner ce type
    Alors la consignation lui est <decision>

    Exemples:
      | champs         | decision |
      | INFIRMIERE     | ouverte  |
      | TRAVAIL_SOCIAL | refusée  |
      |                | refusée  |

  Scénario: CE-05 — les champs d'un compte se rejouent depuis son registre
    Étant donné l'attribution du champ "INFIRMIERE"
    Et l'attribution du champ "TRAVAIL_SOCIAL"
    Et le retrait du champ "INFIRMIERE"
    Quand les mouvements du compte sont rejoués
    Alors le compte détient le seul champ "TRAVAIL_SOCIAL"

  Scénario: CE-06 — motif exigé : refusé vide, retenu sans espaces superflus
    Étant donné une règle dont le motif de correction est exigé
    Quand une correction est motivée par ""
    Alors la correction est refusée
    Quand une correction est motivée par "  Erreur de saisie "
    Alors le motif retenu est "Erreur de saisie"

  Scénario: CE-07 — motif facultatif : absent ou retenu
    Étant donné une règle dont le motif de correction est facultatif
    Quand une correction est motivée par ""
    Alors aucun motif n'est retenu
    Quand une correction est motivée par "Précision"
    Alors le motif retenu est "Précision"

  Scénario: CE-08 — un motif tient en 512 caractères
    Étant donné une règle dont le motif de correction est facultatif
    Quand une correction est motivée par 513 caractères
    Alors la correction est refusée

  Plan du scénario: CE-09 — note tardive au-delà du seuil de 24 heures
    Étant donné une note réalisée le "2026-11-17T08:00:00Z" et consignée <heures> heures plus tard
    Alors la note est <etat> au seuil de 24 heures

    Exemples:
      | heures | etat         |
      | 3      | non tardive  |
      | 24     | non tardive  |
      | 26     | tardive      |

  Scénario: CE-10 — une rectification n'est jamais tardive
    Étant donné une note réalisée le "2026-11-17T08:00:00Z" et consignée 26 heures plus tard
    Quand la note est rectifiée avec le motif "Erreur de saisie"
    Alors la rectification est non tardive au seuil de 24 heures

  Scénario: CE-11 — un addenda se rattache à la note sans la rectifier
    Étant donné une note réalisée le "2026-11-17T08:00:00Z" et consignée 1 heures plus tard
    Quand "inf.lavoie" y ajoute l'addenda "Résultat de laboratoire reçu : normal."
    Alors l'addenda est rattaché à la note, au même usager et au même établissement
    Et la note reste non rectifiée et inchangée

  Scénario: CE-12 — un addenda vide ou antérieur à la note est refusé
    Étant donné une note réalisée le "2026-11-17T08:00:00Z" et consignée 1 heures plus tard
    Quand "inf.lavoie" y ajoute l'addenda ""
    Alors l'ajout est refusé
    Quand "inf.lavoie" y ajoute un addenda daté d'avant la note
    Alors l'ajout est refusé

  Scénario: CE-13 — la règle, non le code, décide du motif d'une rectification
    Étant donné une note réalisée le "2026-11-17T08:00:00Z" et consignée 1 heures plus tard
    Et une règle dont le motif de correction est facultatif
    Quand la note est rectifiée sans motif
    Alors la rectification désigne la note d'origine, sans motif

  Scénario: CE-14 — une fiche se corrige par une nouvelle fiche liée
    Étant donné une fiche "GRILLE" version 2 remplie avec le risque "FAIBLE"
    Quand elle est corrigée par une fiche "GRILLE" version 2 au risque "ELEVE", motivée par "Score mal saisi"
    Alors la correction lie l'originale à la corrective, avec le motif "Score mal saisi"

  Plan du scénario: CE-15 — une correction qui ne corrige rien est refusée
    Étant donné une fiche "GRILLE" version 2 remplie avec le risque "FAIBLE"
    Quand elle est corrigée par une fiche "<code>" version <version> au risque "<risque>", motivée par "Erreur"
    Alors la correction de la fiche est refusée

    Exemples:
      | code   | version | risque |
      | GRILLE | 2       | FAIBLE |
      | AUTRE  | 2       | ELEVE  |
      | GRILLE | 3       | ELEVE  |

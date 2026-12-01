# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-558-milieu-de-vie-au-dossier.md
Fonctionnalité: Milieu de vie au dossier, historisé (US-558, addenda 1 Q15)
  Le dossier dit où vit l'usager et depuis quand; chaque milieu vaut jusqu'à la veille du suivant, et la
  planification y lit l'adresse d'une intervention au jour où elle a lieu.

  Scénario: CE-01 — un établissement nouveau reçoit les milieux de vie de départ
    Quand on sème les milieux de vie d'un établissement nouveau
    Alors ses milieux de vie sont, dans l'ordre, "DOMICILE, RPA, RI, RTF, CHSLD, AUTRE"

  Scénario: CE-02 — un déménagement en RPA ferme la période à domicile la veille
    Étant donné un usager déclaré "DOMICILE" au "12, rue des Érables, Gaspé" depuis le "2026-01-05"
    Et déclaré "RPA" au "300, boulevard de Gaspé, Gaspé" depuis le "2026-11-02"
    Alors le "2026-11-01", il vit en "DOMICILE" au "12, rue des Érables, Gaspé"
    Et le "2026-11-02", il vit en "RPA" au "300, boulevard de Gaspé, Gaspé"
    Et la période en "DOMICILE" finit le "2026-11-01"

  Scénario: CE-03 — une correction du même jour remplace la déclaration sans l'effacer
    Étant donné un usager déclaré "RPA" au "300, boulevard de Gaspé, Gaspé" depuis le "2026-11-02"
    Et déclaré "RI" au "8, rue du Quai, Gaspé" depuis le "2026-11-02"
    Alors le "2026-11-02", il vit en "RI" au "8, rue du Quai, Gaspé"
    Et l'historique compte 2 déclarations, dont "RPA" remplacée

  Scénario: CE-04 — avant la première déclaration, aucun milieu n'est inventé
    Étant donné un usager déclaré "DOMICILE" au "12, rue des Érables, Gaspé" depuis le "2026-01-05"
    Alors le "2025-12-31", aucun milieu de vie n'est connu

  Scénario: CE-05 — une admission annoncée vaut à son jour
    Étant donné un usager déclaré "DOMICILE" au "12, rue des Érables, Gaspé" depuis le "2026-01-05"
    Et déclaré "RI" au "8, rue du Quai, Gaspé" depuis le "2026-12-15"
    Alors le "2026-12-14", il vit en "DOMICILE" au "12, rue des Érables, Gaspé"
    Et le "2026-12-15", il vit en "RI" au "8, rue du Quai, Gaspé"

  Scénario: CE-06 — un milieu sans adresse est refusé
    Quand on déclare un milieu "DOMICILE" sans adresse
    Alors la déclaration est refusée : "Un milieu de vie a une adresse : celle où l'on intervient."

  Scénario: CE-07 — un milieu sans type est refusé
    Quand on déclare un milieu sans type au "12, rue des Érables, Gaspé"
    Alors la déclaration est refusée : "Un milieu de vie précise son type : domicile, RPA, RI, RTF…"

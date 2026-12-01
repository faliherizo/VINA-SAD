# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-564-programmes-services-du-cadre-normatif.md
Fonctionnalité: Programmes-services du cadre normatif et prestataires de l'aide (US-564, addenda 1 Q12 et Q37)
  Les programmes-services du cadre normatif I-CLSC du SAD, DP et DI-TSA séparés, et les prestataires de l'aide
  sont les valeurs de départ; elles rejoignent l'établissement semé par une version précédente sans rien lui retirer.

  Scénario: CE-01 — un établissement nouveau reçoit les sept programmes-services
    Quand on sème les programmes d'un établissement nouveau
    Alors ses programmes sont, dans l'ordre, "SAPA, DP, DI_TSA, SANTE_PHYSIQUE, SOINS_PALLIATIFS, SANTE_MENTALE, SERVICES_GENERAUX"

  Scénario: CE-02 — l'établissement semé avant garde DP-DI-TSA et reçoit ce qui manque
    Étant donné un établissement dont les programmes sont "SAPA, DP_DI_TSA, SANTE_PHYSIQUE"
    Quand on complète sa semence
    Alors ses programmes sont, dans l'ordre, "SAPA, DP_DI_TSA, SANTE_PHYSIQUE, DP, DI_TSA, SOINS_PALLIATIFS, SANTE_MENTALE, SERVICES_GENERAUX"
    Et le programme "DP_DI_TSA" est actif

  Scénario: CE-03 — compléter de nouveau n'ajoute rien
    Étant donné un établissement dont les programmes sont "SAPA, DP_DI_TSA, SANTE_PHYSIQUE"
    Quand on complète sa semence
    Et on complète sa semence
    Alors il a 8 programmes
    Et rien ne lui manque

  Scénario: CE-04 — un programme désactivé n'est pas recréé
    Étant donné un établissement nouveau dont le programme "SANTE_MENTALE" est désactivé
    Quand on complète sa semence
    Alors il a 7 programmes
    Et le programme "SANTE_MENTALE" est inactif

  Scénario: CE-05 — l'aide interne et l'allocation directe comptent parmi les prestataires
    Quand on sème les types de prestataires d'un établissement nouveau
    Alors ses types de prestataires sont, dans l'ordre, "EESAD, RPA, RI, RTF, ASSS, AAD, AUTRE_FOURNISSEUR"

# language: fr
# US-623 — cas d'essai : src/bdd/cas-d-essai/US-623-mode-de-realisation-dans-les-statistiques-iclsc.md (CE-01 à CE-04)
Fonctionnalité: Mode de réalisation transmis à I-CLSC et lu par l'analytique (Devis 2.6, 11.x; addenda 3 Q19; US-623)
  La statistique d'une intervention dit comment elle a eu lieu, par le code du cadre normatif que porte la valeur du
  référentiel; la vue analytique des services rendus le dit aussi.

  Contexte:
    Étant donné un établissement neuf où Louise porte l'identifiant I-CLSC "ICLSC-77"

  Scénario: CE-01 — le code externe du mode est transmis
    Étant donné le mode de réalisation "VISIOCONFERENCE" "En visioconférence" de code externe "ICLSC-TELE-VIDEO"
    Et une intervention réalisée pour Louise par "inf.roy" en mode "VISIOCONFERENCE"
    Alors la statistique en attente porte le mode de réalisation "ICLSC-TELE-VIDEO"

  Scénario: CE-02 — sans code externe, le code de la valeur
    Étant donné le mode de réalisation "TELEPHONE" "Par téléphone" sans code externe
    Et une intervention réalisée pour Louise par "inf.roy" en mode "TELEPHONE"
    Alors la statistique en attente porte le mode de réalisation "TELEPHONE"

  Scénario: CE-03 — sans mode dit, la statistique le dit non précisé
    Étant donné une intervention directe réalisée pour Louise par l'intervenant assigné "inf.roy"
    Alors la statistique en attente porte le mode de réalisation "NON_PRECISE"

  Scénario: CE-04 — la vue analytique des services rendus dit le mode
    Étant donné le mode de réalisation "VISIOCONFERENCE" "En visioconférence" de code externe "ICLSC-TELE-VIDEO"
    Et une intervention réalisée pour Louise par "inf.roy" en mode "VISIOCONFERENCE"
    Alors la vue analytique des services rendus dit le mode de réalisation "En visioconférence"

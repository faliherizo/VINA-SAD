# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-454-sel-de-pseudonymisation-au-coffre.md
Fonctionnalité: Sel de pseudonymisation au coffre (Devis 16.10, 18.11, ADR-0101)
  Le sel des extractions est propre à chaque établissement, enveloppé par sa clé maîtresse au coffre, versionné;
  chaque étape s'inscrit au registre des clés.

  Contexte:
    Étant donné un établissement sans sel de pseudonymisation

  Scénario: SP-01 — le sel naît à la première extraction, au coffre
    Quand une extraction lit le sel de l'établissement
    Alors le sel est en version 1
    Et le registre des clés porte "Générée, Sel de pseudonymisation généré"
    Et seule l'enveloppe du sel est conservée

  Scénario: SP-02 — deux extractions successives se recoupent
    Quand une extraction pseudonymise Rita
    Et une autre extraction pseudonymise Rita
    Alors les deux pseudonymes de Rita sont égaux

  Scénario: SP-03 — un renouvellement ne défait pas les pseudonymes remis
    Étant donné une extraction a pseudonymisé Rita
    Quand l'exploitation renouvelle le sel pour le motif "Nouvelle phase"
    Alors le sel est en version 2
    Et le nouveau pseudonyme de Rita diffère du pseudonyme remis
    Et le pseudonyme remis se recalcule sous la version 1
    Et le registre des clés se termine par "Sel de pseudonymisation renouvelé"

  Scénario: SP-04 — seule l'exploitation renouvelle le sel
    Étant donné une extraction a pseudonymisé Rita
    Quand le pilotage renouvelle le sel pour le motif "Essai"
    Alors le renouvellement est refusé

  Scénario: SP-05 — la clé détruite, le sel est illisible
    Étant donné une extraction a pseudonymisé Rita
    Quand la destruction de fin de contrat efface la clé
    Et une extraction lit le sel de l'établissement
    Alors l'extraction est refusée : clé détruite

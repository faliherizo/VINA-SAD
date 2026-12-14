# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-646-representation-inaptitude-et-mineur.md
Fonctionnalité: Représentation, inaptitude et mineur (US-646, ADR-0263)
  Le représentant de l'usager inapte ou mineur est désigné avec sa qualité, sa pièce et son échéance de revue; sa
  désignation accorde un consentement de représentation. L'inaptitude et le seuil d'âge ferment le compte propre de
  l'usager; le traitement quotidien avise l'équipe.

  Scénario: CE-01 — le tuteur désigné par son compte reçoit un consentement de représentation
    Étant donné Rita, majeure, à la fiche
    Quand l'infirmière désigne "marc.boucher" comme "TUTEUR", jugement à l'appui
    Alors "marc.boucher" représente Rita, revue dans 12 mois
    Et Marc peut saisir une mesure au dossier de Rita

  Scénario: CE-02 — la qualité qui exige une pièce refuse la désignation sans pièce
    Étant donné Rita, majeure, à la fiche
    Quand l'infirmière désigne "marc.boucher" comme "MANDATAIRE", sans pièce
    Alors le refus de la représentation est "PieceJustificativeExigee"
    Et Rita n'a aucun représentant

  Scénario: CE-03 — le représentant invité est lié à l'activation de son compte
    Étant donné Rita, majeure, à la fiche
    Quand l'infirmière invite "Paul Roy" comme "MANDATAIRE", jugement à l'appui
    Alors la représentation de Rita attend l'activation
    Quand Paul active son invitation
    Alors la représentation de Rita est en vigueur, liée au compte ouvert

  Scénario: CE-04 — l'inaptitude consignée suspend le compte et ferme l'invitation de l'usager
    Étant donné Rita, majeure, à la fiche
    Et le compte de Rita au portail
    Quand l'infirmière consigne l'inaptitude de Rita
    Alors le compte de Rita est suspendu pour inaptitude
    Quand l'infirmière tente d'inviter Rita au portail
    Alors le refus de la représentation est "UsagerInapte"

  Scénario: CE-05 — l'inaptitude levée rouvre le compte
    Étant donné Rita, majeure, à la fiche
    Et le compte de Rita au portail
    Et l'inaptitude de Rita consignée
    Quand l'infirmière lève l'inaptitude de Rita
    Alors le compte de Rita est de nouveau actif

  Scénario: CE-06 — l'enfant sous le seuil d'âge n'est pas invité; son parent le représente
    Étant donné Léo, qui a 10 ans
    Quand l'infirmière invite Léo au portail
    Alors le refus de la représentation est "UsagerSousLeSeuilDAge"
    Quand l'infirmière désigne "marc.boucher" comme "AUTORITE_PARENTALE" de Léo
    Alors Marc peut saisir une mesure au dossier de Léo

  Scénario: CE-07 — le seuil d'âge est celui de l'établissement
    Étant donné Léo, qui a 13 ans
    Et le seuil d'âge de l'établissement fixé à 12 ans
    Quand l'infirmière invite Léo au portail
    Alors l'invitation de Léo est émise

  Scénario: CE-08 — à l'anniversaire, l'équipe est avisée et l'accès du parent maintenu
    Étant donné Léo, qui aura 14 ans dans 3 jours
    Et "marc.boucher" désigné comme "AUTORITE_PARENTALE" de Léo
    Quand 3 jours passent et le traitement des représentations passe
    Alors l'équipe est avisée "SEUIL_D_AGE_ATTEINT"
    Et Marc peut saisir une mesure au dossier de Léo

  Scénario: CE-09 — la revue échue met fin à la représentation
    Étant donné Rita, majeure, à la fiche
    Et "marc.boucher" désigné comme "TUTEUR" de Rita
    Quand 366 jours passent et le traitement des représentations passe
    Alors la représentation de Rita a pris fin pour "ECHEANCE_DE_REVUE_DEPASSEE"
    Et l'équipe est avisée "REPRESENTATION_ECHUE"
    Et Marc ne peut plus saisir de mesure au dossier de Rita

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-559-heures-autorisees-ces-aad-au-dossier.md
Fonctionnalité: Heures autorisées CES/AAD au dossier, sans import des heures effectuées (US-559, addenda 1 Q27, Q37)
  Le dossier porte les heures autorisées en allocation directe, par période et pour un service; une décision nouvelle
  remplace l'ancienne sans la réécrire. Les heures effectuées restent au Centre de traitement du CES/AAD.

  Scénario: CE-01 — une autorisation vaut du premier au dernier jour de sa période
    Étant donné 12 heures par "SEMAINE" autorisées du "2026-01-05" au "2026-06-30"
    Alors le "2026-01-04", l'autorisation de 12 heures est "A_VENIR"
    Et le "2026-01-05", l'autorisation de 12 heures est "EN_VIGUEUR"
    Et le "2026-06-30", l'autorisation de 12 heures est "EN_VIGUEUR"
    Et le "2026-07-01", l'autorisation de 12 heures est "ECHUE"

  Scénario: CE-02 — une décision nouvelle remplace l'ancienne sans la réécrire
    Étant donné 12 heures par "SEMAINE" autorisées depuis le "2026-01-05"
    Et 15 heures par "SEMAINE" autorisées depuis le "2026-03-01" en remplacement des 12 heures
    Alors le "2026-03-02", seules 15 heures par "SEMAINE" sont autorisées
    Et l'historique des heures compte 2 autorisations, dont celle de 12 heures remplacée

  Scénario: CE-03 — une autorisation déjà remplacée ne se remplace plus
    Étant donné 12 heures par "SEMAINE" autorisées depuis le "2026-01-05"
    Et 15 heures par "SEMAINE" autorisées depuis le "2026-03-01" en remplacement des 12 heures
    Quand on remplace de nouveau les 12 heures
    Alors l'autorisation d'heures est refusée : "Cette autorisation est déjà remplacée : remplacez la plus récente."

  Scénario: CE-04 — on n'autorise pas plus d'heures que la période n'en compte
    Quand on autorise "169" heures par "SEMAINE"
    Alors l'autorisation d'heures est refusée : "On n'autorise pas plus d'heures que la période n'en compte."

  Scénario: CE-05 — un nombre d'heures nul est refusé
    Quand on autorise "0" heures par "MOIS"
    Alors l'autorisation d'heures est refusée : "Le nombre d'heures autorisées est positif, au centième d'heure au plus."

  Scénario: CE-06 — une période à rebours est refusée
    Quand on autorise des heures du "2026-06-30" au "2026-01-05"
    Alors l'autorisation d'heures est refusée : "La fin de l'autorisation ne précède pas son début."

  Scénario: CE-07 — aucune heure effectuée n'est au dossier
    Alors aucun champ d'une autorisation d'heures ne porte d'heures effectuées

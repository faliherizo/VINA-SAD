# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-452-points-d-entree-de-la-consignation-du-dossier-de-sante.md
Fonctionnalité: Volets du dossier de santé sous les règles de consignation (Devis 4.1, US-452)
  Problèmes, allergies, médication et consultations se règlent par champ d'exercice; chaque écriture est
  vérifiée au serveur, de bout en bout sur PostgreSQL.

  Contexte:
    Étant donné un établissement neuf avec une infirmière et une travailleuse sociale de leur champ d'exercice
    Et un usager suivi dans l'établissement

  Scénario: CE-45 — sans règle, les quatre volets sont permis
    Quand la travailleuse sociale demande ses volets permis
    Alors la consignation répond 200
    Et les volets permis sont "problemes,allergies,medication,consultations"

  Scénario: CE-46 — un volet réservé refuse la création hors de son champ
    Étant donné le volet "PROBLEME_DE_SANTE" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale consigne un problème de santé à l'usager
    Alors la consignation répond 403
    Et le refus dit "tenir la liste des problèmes de santé"
    Quand l'infirmière consigne un problème de santé à l'usager
    Alors la consignation répond 201

  Scénario: CE-47 — un volet réservé refuse la résolution et le retrait hors de son champ
    Étant donné le volet "PROBLEME_DE_SANTE" réservé au champ "INFIRMIERE"
    Et un problème de santé consigné par l'infirmière à l'usager
    Quand la travailleuse sociale résout ce problème de santé
    Alors la consignation répond 403
    Quand la travailleuse sociale retire ce problème de santé
    Alors la consignation répond 403

  Scénario: CE-48 — le volet allergique réservé
    Étant donné le volet "ALLERGIE" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale déclare aucune allergie connue à l'usager
    Alors la consignation répond 403
    Et le refus dit "tenir le volet allergique"

  Scénario: CE-49 — la médication et les consultations réservées
    Étant donné le volet "MEDICATION" réservé au champ "INFIRMIERE"
    Et le volet "CONSULTATION" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale consigne un médicament à l'usager
    Alors la consignation répond 403
    Et le refus dit "tenir le profil médicamenteux"
    Quand la travailleuse sociale consigne une consultation à l'usager
    Alors la consignation répond 403
    Et le refus dit "consigner les consultations"

  Scénario: CE-50 — l'écran ne propose que les volets permis
    Étant donné le volet "PROBLEME_DE_SANTE" réservé au champ "INFIRMIERE"
    Quand la travailleuse sociale demande ses volets permis
    Alors les volets permis sont "allergies,medication,consultations"
    Quand l'infirmière demande ses volets permis
    Alors les volets permis sont "problemes,allergies,medication,consultations"

  Scénario: CE-51 — un volet se règle comme un tout
    Quand l'administration règle le volet "ALLERGIE" avec la référence "PENICILLINE"
    Alors la consignation répond 422
    Et le refus dit "le volet entier"

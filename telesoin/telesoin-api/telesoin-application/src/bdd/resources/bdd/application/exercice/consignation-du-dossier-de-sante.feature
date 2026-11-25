# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-452-consignation-du-dossier-de-sante.md
Fonctionnalité: Volets du dossier de santé sous les règles de consignation (Devis 4.1, US-452)
  L'administration règle chaque volet du dossier de santé — problèmes, allergies, médication, consultations —
  comme les notes, les formulaires, les plans et les mesures. Le serveur le vérifie à chaque écriture et dit en
  clair ce qu'il refuse; l'écran ne propose que les volets permis.

  Contexte:
    Étant donné un dossier de santé dont l'infirmière et la travailleuse sociale ont leur champ d'exercice reconnu

  Scénario: CS-01 — sans règle, la travailleuse sociale tient chaque volet comme avant
    Quand la travailleuse sociale consigne un problème, une allergie, un médicament et une consultation
    Alors rien n'est refusé
    Et la travailleuse sociale peut écrire les volets "problemes,allergies,medication,consultations"

  Scénario: CS-02 — un volet réservé refuse la création, la résolution et le retrait hors de son champ
    Étant donné un problème de santé consigné par l'infirmière
    Et l'administration a réservé le volet "PROBLEME_DE_SANTE" au champ "INFIRMIERE"
    Quand la travailleuse sociale consigne un problème de santé
    Alors l'écriture est refusée avec le geste "tenir la liste des problèmes de santé"
    Quand la travailleuse sociale résout ce problème
    Alors l'écriture est refusée avec le geste "tenir la liste des problèmes de santé"
    Quand la travailleuse sociale retire ce problème
    Alors l'écriture est refusée avec le geste "tenir la liste des problèmes de santé"

  Scénario: CS-03 — le champ autorisé écrit le volet réservé
    Étant donné un problème de santé consigné par l'infirmière
    Et l'administration a réservé le volet "PROBLEME_DE_SANTE" au champ "INFIRMIERE"
    Quand l'infirmière résout ce problème
    Alors rien n'est refusé
    Et le dossier ne compte aucun problème actif

  Scénario: CS-04 — le volet allergique réservé
    Étant donné l'administration a réservé le volet "ALLERGIE" au champ "INFIRMIERE"
    Quand la travailleuse sociale déclare aucune allergie connue
    Alors l'écriture est refusée avec le geste "tenir le volet allergique"

  Scénario: CS-05 — un traitement ne s'arrête que par le champ autorisé
    Étant donné un médicament consigné par l'infirmière
    Et l'administration a réservé le volet "MEDICATION" au champ "INFIRMIERE"
    Quand la travailleuse sociale arrête ce médicament
    Alors l'écriture est refusée avec le geste "tenir le profil médicamenteux"
    Et le médicament reste actif

  Scénario: CS-06 — une consultation ne se conclut que par le champ autorisé
    Étant donné une consultation ouverte par l'infirmière
    Et l'administration a réservé le volet "CONSULTATION" au champ "INFIRMIERE"
    Quand la travailleuse sociale conclut cette consultation
    Alors l'écriture est refusée avec le geste "consigner les consultations"

  Scénario: CS-07 — chacune ne voit proposer que ses volets permis
    Étant donné l'administration a réservé le volet "PROBLEME_DE_SANTE" au champ "INFIRMIERE"
    Et l'administration a réservé le volet "CONSULTATION" au champ "TRAVAILLEUR_SOCIAL"
    Alors la travailleuse sociale peut écrire les volets "allergies,medication,consultations"
    Et l'infirmière peut écrire les volets "problemes,allergies,medication"

  Scénario: CS-08 — un volet se règle comme un tout
    Quand l'administration règle le volet "ALLERGIE" avec la référence "PENICILLINE"
    Alors la règle du volet est refusée : "le volet entier"

# language: fr
# US-475 — cas d'essai : src/bdd/cas-d-essai/US-475-anonymisation-outillee.md (CE-04, CE-05)
Fonctionnalité: L'anonymisation refuse une liste de champs fautive sans rien écrire (Devis 16.12; US-475)

  Scénario: CE-04 — une colonne absente de la base fait tout échouer
    Étant donné la liste livrée des champs identifiants, augmentée de "usager colonne_inexistante texte"
    Quand l'anonymisation est lancée sur la base nommée
    Alors elle échoue en disant "absente de la base"
    Et aucun usager n'a été anonymisé

  Scénario: CE-05 — un traitement inconnu est refusé
    Étant donné la liste livrée des champs identifiants, augmentée de "usager nom inventer"
    Quand l'anonymisation est lancée sur la base nommée
    Alors elle échoue en disant "Traitement inconnu"
    Et aucun usager n'a été anonymisé

# Cas d'essai — US-402 (lot B1) : critères de recherche d'un usager (domaine)

- **Exigence** : Devis 3.3 — « La SOLUTION permet la recherche par nom, prénom, date de naissance, NAM, numéro de
  dossier, adresse et identifiant source. »
- **Objet essayé** : `CriteresDeRecherche` (ADR-0026) — critères distincts qui se cumulent.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/usager/criteres-de-recherche-d-un-usager.feature`.
- **Origine** : inventaire « BDD manquants » de `telesoin-ui/e2e/exigences/fonctionnelles/parcours-a-z-sections-01-a-06.md`
  (aucun cas d'essai ne citait 3.3); l'écran est éprouvé par EF-3.3-1 à 4 et AZ-3.3-1 à 3.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun critère | Former la recherche | Refusée : « Précisez au moins un critère de recherche. » | Une recherche sans critère rendrait tout le registre |
| CE-02 | Nom et adresse faits d'espaces | Former la recherche | Refusée, même motif | Un critère blanc n'est pas un critère |
| CE-03 | NAM « bous 7306-2012 » | Former la recherche | NAM cherché « BOUS73062012 » | Le NAM se recopie d'une carte : espaces et tirets retirés, majuscules |
| CE-04 | Numéro de dossier « d-2026-0173 » | Former la recherche | « D-2026-0173 » | Le numéro de dossier se cherche exactement, en majuscules |
| CE-05 | Nom « Boucher », prénom « SOPHIE », adresse « 12, Rue de la Mer » | Former la recherche | « boucher », « sophie », « 12, rue de la mer » | Nom, prénom et adresse se cherchent sans égard à la casse |
| CE-06 | Identifiant source « ICLSC-0173 » | Former la recherche | « ICLSC-0173 », tel quel | L'identifiant source se cherche exactement |
| CE-07 | Date de naissance seule, 1973-06-20 | Former la recherche | Acceptée; les autres critères sont absents | Un seul critère suffit, quel qu'il soit |
| CE-08 | NAM de 21 caractères | Former la recherche | Refusée : « Le NAM cherché tient en 20 caractères. » | Longueur bornée |

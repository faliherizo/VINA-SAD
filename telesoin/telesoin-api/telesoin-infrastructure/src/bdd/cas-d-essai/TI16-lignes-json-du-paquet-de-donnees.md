# Cas d'essai — Lot TI 16 : lignes JSON Lines du paquet de données (infrastructure)

- **Exigence** : Devis 22.2 — « Les données, métadonnées, documents, configurations et autres actifs
  devant être restitués doivent être fournis dans des formats documentés et exploitables et
  couramment utilisés dans l'industrie. »
- **Objet essayé** : `RedactionJsonLignes` (paquet `infrastructure.donnees`), qui écrit chaque
  enregistrement des fichiers `donnees-jsonl/<table>.jsonl` de l'export complet (ADR-0038).
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/donnees/lignes-json-du-paquet-de-donnees.feature`.

| Cas | Colonnes et valeurs lues en base | Ligne attendue | Règle vérifiée |
|---|---|---|---|
| CE-01 | `nom` = `Tremblay`, `actif` = vrai, `rang` = 3 | `{"nom":"Tremblay","actif":true,"rang":3}` + LF | Un objet par ligne, clés dans l'ordre des colonnes, types préservés |
| CE-02 | `note` absente, `commentaire` = chaîne vide | `{"note":null,"commentaire":""}` + LF | Absence (`null`) et chaîne vide restent distinctes |
| CE-03 | `montant` = décimal 1E+3 | `{"montant":1000}` + LF | Un décimal reste un nombre, sans exposant |
| CE-04 | `naissance` = date 1950-01-02, `recu_a` = horodatage 2026-11-17 15:00:01 | `{"naissance":"1950-01-02","recu_a":"2026-11-17T15:00:01"}` + LF | Dates et horodatages en ISO 8601, UTC sans fuseau |
| CE-05 | `photo` = octets 01 02 03 | `{"photo":"AQID"}` + LF | Binaire en Base64 |
| CE-06 | `texte` = `ligne 1` + saut de ligne + `ligne 2` | `{"texte":"ligne 1\nligne 2"}` + LF | Un saut de ligne est échappé : un enregistrement reste une ligne |

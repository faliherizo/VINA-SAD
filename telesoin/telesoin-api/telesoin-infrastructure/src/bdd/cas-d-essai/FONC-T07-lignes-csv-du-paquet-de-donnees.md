# Cas d'essai — FONC-T07 / Devis 22.x : lignes CSV du paquet de données (infrastructure)

- **Exigence** : Contrat 10.06 et 10.09 (remise des données dans un format réutilisable), FONC-T07
  (manifeste et empreintes); Devis, section 22 (réversibilité).
- **Objet essayé** : `RedactionCsv` (paquet `infrastructure.donnees`), qui écrit chaque ligne des fichiers
  CSV de l'export complet et du paquet de fin de contrat.
- **Fonctionnalité** : `src/bdd/resources/bdd/infrastructure/donnees/lignes-csv-du-paquet-de-donnees.feature`.

| Cas | Valeurs de la ligne | Ligne attendue | Règle vérifiée |
|---|---|---|---|
| CE-01 | `Tremblay`, `Louise` | `Tremblay,Louise` + CRLF | RFC 4180 : virgule, fin de ligne CRLF |
| CE-02 | `Tremblay, Louise` | `"Tremblay, Louise"` | Un champ qui contient une virgule est encadré |
| CE-03 | `dit "oui"` | `"dit ""oui"""` | Les guillemets sont doublés |
| CE-04 | valeur absente, chaîne vide | `,""` | Absence et chaîne vide restent distinctes au réimport |
| CE-05 | `=SOMME(A1:A2)` | `=SOMME(A1:A2)` | Fidélité : aucune neutralisation de formule dans le paquet (contrairement à l'export du journal) |
| CE-06 | `ligne 1` + saut de ligne + `ligne 2` | champ encadré, saut conservé | Un saut de ligne dans une valeur n'ouvre pas une nouvelle ligne |

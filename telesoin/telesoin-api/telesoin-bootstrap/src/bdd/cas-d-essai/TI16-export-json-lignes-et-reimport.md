# Cas d'essai — Lot TI 16 : export JSON Lines et essai de réimport (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 22.2 — « Les données, métadonnées, documents, configurations et autres actifs
  devant être restitués doivent être fournis dans des formats documentés et exploitables et
  couramment utilisés dans l'industrie. » Preuves attendues : exemple d'export, dictionnaire de données.
- **Objet essayé** : `GET /api/administration/donnees/export` modifiée — l'archive porte désormais,
  pour chaque table, `donnees-jsonl/<table>.jsonl` à côté de `donnees/<table>.csv`, référencé au
  manifeste et au dictionnaire (format `telesoin-paquet-de-donnees/2`, ADR-0038); `ReimportDuPaquet`
  (essai) recharge les fichiers JSON Lines dans un schéma vierge de la même base et les rapproche.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/donnees/export-json-lignes-et-reimport.feature`.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement neuf avec un usager | `GET /export` par l'administration | 200; chaque table a son fichier JSON Lines, au manifeste avec son empreinte, et au dictionnaire | Format documenté et référencé |
| CE-02 | Établissement neuf avec un usager | `GET /export`, puis réimport des JSON Lines | Chaque table rechargée concorde avec la base : lignes et empreinte du contenu | Réversibilité vérifiée par réimport |
| CE-03 | Établissement neuf | `GET /export` par une intervenante | 403 | Refus par défaut |

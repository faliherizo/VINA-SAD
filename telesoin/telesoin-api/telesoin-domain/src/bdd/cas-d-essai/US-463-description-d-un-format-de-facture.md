# Cas d'essai — US-463 : lecture d'une facture selon un format décrit (domaine)

- **Exigences** : Devis 9.1. **Objets essayés** : `DescriptionDeFormat`, `LectureDeFacture`, `RegistreDesFormats`
  (ADR-0110). **Preuves** : `LectureDeFactureTest`, `DescriptionDeFormatTest`, `RegistreDesFormatsTest`.

| Cas | Donnée | Résultat attendu |
|---|---|---|
| CE-01 | Fichier TFP1 | Lu comme avant (ADR-0067) |
| CE-02 | Colonnes par nom dans un autre ordre, colonnes de trop, guillemets | Lues par leur nom |
| CE-03 | Colonnes par position, sans en-tête, lignes à ignorer en tête et en pied, préfixe de commentaire | Seules les lignes de service sont lues |
| CE-04 | Windows-1252, octets hors de l'encodage | Décodé; octets invalides refusés, jamais remplacés |
| CE-05 | Dates JJ/MM/AAAA, AAAAMMJJ, JJ-MM-AA; 30 février | Lues; date impossible refusée |
| CE-06 | « 1 234,56 $ », cents, minutes, quarts d'heure, codes d'unité | Convertis sans être devinés |
| CE-07 | Code de service traduit, code inconnu de la table, code de prestataire d'un autre | Traduit; gardé tel quel; ligne refusée |
| CE-08 | Formule, caractère de contrôle, `1E999999`, ligne de 5 000 caractères, 2 Mio + 1 octet, 10 001 lignes | Refusés, sans recopier la donnée au message |
| CE-09 | Champ obligatoire sans colonne, nom de colonne sans en-tête, position hors borne, format de date libre, milliers = décimales | Description refusée |
| CE-10 | Activation sans essai, essai en échec, déjà en vigueur; retour sans rien à rétablir | Refusés |

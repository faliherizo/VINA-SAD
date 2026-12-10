# Cas d'essai — US-413 (lot K1) : dictionnaire des interventions et des services (domaine)

- **Exigence** : Devis 11.4 — « La SOLUTION permet la gestion d'un dictionnaire configurable des interventions et
  services pouvant être harmonisé avec les nomenclatures applicables de l'ÉTABLISSEMENT. »
- **Objet essayé** : `EntreeDuDictionnaire`, `Correspondance`, `PeriodeDeValidite` (ADR-0034) — la fiche qui complète
  une valeur de référentiel : définition, unité, durée normée, validité, correspondances datées.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/dictionnaire/dictionnaire-des-interventions.feature`.
- **Origine** : inventaire « BDD manquants » de
  `telesoin-ui/e2e/exigences/fonctionnelles/parcours-a-z-sections-07-a-12.md` (aucun cas d'essai ne citait 11.4);
  l'écran est éprouvé par EF-11.4-1 à 4.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | « Soins infirmiers », service offert, sans fiche | Le documenter d'une définition faite d'espaces | Refusé : « Une fiche du dictionnaire porte une définition. » | Une fiche sans définition ne dirait rien au rapport |
| CE-02 | idem | Le documenter : « Soins infirmiers à domicile », durée normée 45 min, valide depuis le 2026-01-01 | Fiche créée, définition rognée, durée 45, aucune correspondance | La fiche complète la valeur sans la dupliquer |
| CE-03 | idem | Durée normée de 0, puis de 1441 minutes | Refusé : « Une durée normée va de 1 à 1440 minutes. » | Une durée normée tient dans une journée |
| CE-04 | Une valeur du référentiel « programme » | La documenter | Refusé : le dictionnaire documente « type-d-intervention » et « service-offert » | Seuls les référentiels lus par les rapports d'activité |
| CE-05 | Fiche documentée | Ajouter la correspondance I-CLSC « SI-01 » depuis le 2026-01-01 | Une correspondance, en vigueur le 2026-06-01 | Harmonisation avec la nomenclature de l'établissement |
| CE-06 | « SI-01 » en vigueur | Ajouter « SI-02 » dans la même nomenclature depuis le 2026-07-01 | Refusé : « La nomenclature a déjà le code « SI-01 » sur cette période : fermez-le avant d'en ajouter un autre. » | Un seul code par nomenclature à un moment donné |
| CE-07 | « SI-01 » en vigueur | Ajouter le code « 1234 » d'une autre nomenclature, même période | Deux correspondances en vigueur | Plusieurs nomenclatures coexistent |
| CE-08 | « SI-01 » en vigueur | Fermer « SI-01 » le 2026-07-01, puis ajouter « SI-02 » depuis cette date | « SI-01 » en vigueur le 2026-06-30, « SI-02 » le 2026-07-01 | Une correspondance se ferme, elle ne s'efface pas |
| CE-09 | « SI-01 » fermée le 2026-07-01 | La fermer de nouveau le 2026-08-01 | Refusé : « Cette période est déjà close le 2026-07-01. » | Une fermeture ne se repousse pas |
| CE-10 | Fiche documentée, « SI-01 » en vigueur | Redéfinir : « Soins infirmiers à domicile et en clinique » | Nouvelle définition; « SI-01 » toujours là | Redéfinir ne touche pas les correspondances |
| CE-11 (US-608) | « SI-0I », saisi par erreur, depuis le 2026-07-01 | Le retirer le 2026-07-01, puis ajouter « SI-01 » depuis cette date | « SI-01 » seul en vigueur le 2026-07-01; « SI-0I » reste à la fiche, retiré | Un code saisi par erreur se retire le jour même, sans attendre le lendemain d'une fermeture (ADR-0211) |
| CE-12 (US-608) | « SI-01 » en vigueur depuis le 2026-01-01 | Le retirer le 2026-07-01 | Refusé : « Le code « SI-01 » vaut depuis le 2026-01-01 : fermez-le plutôt, il a pu être transmis. » | Ce qui a déjà valu un jour passé se ferme, ne se retire pas |

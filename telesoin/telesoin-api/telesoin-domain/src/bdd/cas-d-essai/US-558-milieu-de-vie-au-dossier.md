# Cas d'essai — US-558 : milieu de vie au dossier, historisé (domaine)

- **Exigence** : Devis 3.2 (« la fiche regroupe […] coordonnées »), 5.2 (« le lieu » d'une intervention planifiée) et
  8.3 (RPA, RI, RTF parmi les prestataires), précisés par l'addenda 1 — Q15 : « Le **milieu de vie** est idéalement
  indiqué au dossier et **considéré dans la planification, notamment comme lieu d'intervention**. »
- **Objet essayé** : `ReferentielsDeLaFiche.milieuDeVie()`, `MilieuDeVie`, `HistoriqueDesMilieuxDeVie` (ADR-0172).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/usager/milieu-de-vie-au-dossier.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement nouveau | Semer les milieux de vie | Domicile, RPA, RI, RTF, CHSLD, autre — dans cet ordre | Valeurs de départ (liste de l'établissement) |
| CE-02 | À domicile depuis le 2026-01-05, en RPA depuis le 2026-11-02 | Lire le milieu le 2026-11-01, puis le 2026-11-02 | Domicile, puis la RPA; la période à domicile finit le 2026-11-01 | Historisé : depuis quand, jusqu'à la veille du suivant |
| CE-03 | En RPA depuis le 2026-11-02, puis, déclarée plus tard, en RI depuis le même jour | Lire le milieu le 2026-11-02 | La RI; la RPA reste à l'historique, remplacée | Une correction du même jour remplace sans effacer |
| CE-04 | À domicile depuis le 2026-01-05 | Lire le milieu le 2025-12-31 | Aucun milieu | Rien n'est inventé avant la première déclaration |
| CE-05 | À domicile depuis le 2026-01-05; admission en RI annoncée pour le 2026-12-15 | Lire le milieu le 2026-12-14, puis le 2026-12-15 | Domicile, puis la RI | Un changement annoncé vaut à son jour |
| CE-06 | — | Déclarer un milieu sans adresse | **Refus** : « Un milieu de vie a une adresse : celle où l'on intervient. » | L'adresse est celle où l'on intervient |
| CE-07 | — | Déclarer un milieu sans type | **Refus** : « Un milieu de vie précise son type : domicile, RPA, RI, RTF… » | Le type vient de la liste |

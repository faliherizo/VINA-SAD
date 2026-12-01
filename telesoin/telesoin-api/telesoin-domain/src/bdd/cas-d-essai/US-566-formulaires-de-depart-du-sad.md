# Cas d'essai — US-566 : formulaires de départ « Risques à domicile » et « Équipements remis » (domaine)

- **Exigence** : Devis 3.5 et 4.9, précisés par l'addenda 1 — Q26 : la sécurité des intervenants (risques, visite à
  deux, animaux, consignes d'accès) se documente au formulaire **« Risques à domicile »**; Q29 : équipements, aides
  techniques et fournitures remis **consignables**, sans module de gestion ou d'inventaire.
- **Objet essayé** : `SerieDeQuestions.RISQUES_A_DOMICILE` et `EQUIPEMENTS_REMIS` (ADR-0180), insérées dans un
  `BrouillonQuestionnaire`, puis publiées (`VersionQuestionnaire`).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/questionnaire/formulaires-de-depart-du-sad.feature`.

| Cas | Situation de départ | Action | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | un brouillon vide | insérer « Risques à domicile » | la date, les risques présents, la visite à deux, les animaux, l'accès, les précautions | Q26 reproduit |
| CE-02 | un brouillon vide | insérer « Équipements remis » | la nature, ce qui est remis, la quantité, la date, la modalité, le retour, les consignes | Q29 consignable |
| CE-03 | « Risques à domicile » inséré, destiné à l'usager | publier | refus : « destinez-le à l'intervenant » | Le mobile de l'usager ne rend ni date ni choix multiple |
| CE-04 | « Équipements remis » inséré, destiné à l'intervenant | publier | version 1, destinée à l'intervenant | Le formulaire se publie pour l'intervenante |

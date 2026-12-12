# Cas d'essai — US-623 : mode de réalisation transmis à I-CLSC et lu par l'analytique (PostgreSQL réel)

- **Exigences** : Devis 2.6 et 11.x, précisés par l'addenda no 3, Q19 : les statistiques distinguent le **mode de
  réalisation** de chaque intervention **selon le cadre normatif** (p. ex. présentiel ou visioconférence). Addenda 3,
  Q9 et Q10 : les nomenclatures provinciales (cadre normatif I-CLSC) sont respectées; les codes sont fournis à
  l'implantation.
- **Objets essayés** : `SourcesICLSCJdbc` (ADR-0170, ADR-0233), adaptateur du port `SourcesICLSC`, et la vue
  `analytique.services_rendus` (Liquibase 340) lue par `LecteurAnalytique` — celui des extractions, du constructeur
  de rapports, des tableaux de bord et du flux OData —, sur la vraie base PostgreSQL du conteneur partagé.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/interfacage/mode-de-realisation-iclsc.feature`.
- **Données** : un établissement neuf par scénario; Louise porte l'identifiant I-CLSC « ICLSC-77 »; l'intervenant
  assigné est « inf.roy ». Le mode « VISIOCONFERENCE » (« En visioconférence ») porte le code externe d'essai
  « ICLSC-TELE-VIDEO » — un code inventé pour l'essai, **pas** un code officiel : la nomenclature réelle du cadre
  normatif est saisie par l'établissement à l'implantation. Le mode « TELEPHONE » n'a pas de code externe.
- **Valeur par défaut** : une version sans mode est « non précisée » — la statistique porte `NON_PRECISE`, la vue un
  mode vide.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une intervention réalisée par « inf.roy » en visioconférence, mode à code externe | Lecture des statistiques en attente | Une statistique dont le mode est « ICLSC-TELE-VIDEO » | Q19 : le code du cadre normatif, porté par la valeur |
| CE-02 | Une intervention réalisée par téléphone, mode sans code externe | Lecture | Une statistique dont le mode est « TELEPHONE » | À défaut de code externe, le code de la valeur |
| CE-03 | Une intervention réalisée sans mode dit | Lecture | Une statistique dont le mode est « NON_PRECISE » | Valeur par défaut, rien d'inventé pour le passé |
| CE-04 | Une intervention réalisée en visioconférence | Lecture de la vue analytique des services rendus par l'application | Une ligne dont le mode de réalisation est « En visioconférence » | 11.x : extractions et tableaux de bord |

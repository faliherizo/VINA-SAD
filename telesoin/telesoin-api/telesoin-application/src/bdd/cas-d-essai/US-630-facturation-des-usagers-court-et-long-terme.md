# Cas d'essai — US-630 : facturation des usagers court terme et long terme (application)

- **Exigence** : bordereau de prix de l'addenda no 3, items 11 (usager en long terme) et 12 (usager en court terme);
  règle de décompte de `entra-id.md`, partie B (B.2 et B.4); minimisation (loi 5).
- **Objets essayés** : `FacturationParLExploitation`, `FacturationDeLEtablissement`, `EtablirLesReleves`,
  `DecompteDesUsagers`, `CalculDuReleve`, `ReleveClos`, `Avoir`, sur les doubles en mémoire
  (`FacturationDesUsagersEnMemoire`, `ContratsEnMemoire`, `DepotsEnMemoire.Etablissements`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/facturationusagers/facturation-des-usagers.feature`.
- **Monde** : l'établissement « SQ-CN », sous contrat du 1er janvier 2027 au 31 décembre 2029; grille au modèle par
  usager, an 1 : long terme 120 $ par an (volume 10), court terme 60 $ par an (volume 5). Les montants se lisent en
  texte décimal exact.
- **Principe** : un usager est facturable s'il a au moins un jour de suivi actif dans le mois. Il compte une fois,
  en long terme s'il a eu les deux types. Un court terme qui dépasse trois mois passe au long terme le mois suivant.
  Le montant d'un type vaut `coût annuel × facturables ÷ 12`, arrondi au cent. Un mois échu se clôt une fois, figé
  par son empreinte. Il se corrige par avoir, sans dépasser son montant. L'exploitation ne voit que des totaux;
  l'établissement voit son détail sous pseudonyme.
- **Bout en bout** :
  - ports sur PostgreSQL et SQL Server (`FacturationDesUsagersJpaSurPostgresTest`,
    `FacturationDesUsagersJpaSurSqlServerTest`);
  - voie HTTP sur PostgreSQL (`FacturationDesUsagersSurPostgresTest`);
  - règle d'architecture (`FacturationDesUsagersArchitectureTest`);
  - écrans par Karma et e2e (`facturation-des-usagers.spec.ts`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un usager suivi depuis janvier, sans type déclaré | L'exploitation lit le relevé de mars | 1 facturable au long terme, 10.00 $; aucun au court terme; total 10.00 $ | Sans déclaration, long terme; montant = 120 ÷ 12 |
| CE-02 | Un usager clos en court terme le 10 mars, puis repris en long terme le 15 | L'exploitation lit le relevé de mars | 1 facturable au long terme, aucun au court terme | Une fois par mois, au long terme s'il a eu les deux |
| CE-03 | Un court terme ouvert le 5 janvier, toujours ouvert | L'exploitation lit avril, puis mai | Avril : court terme; mai : long terme, compté parmi les « passés au long terme » | Plus de trois mois : long terme le mois suivant |
| CE-04 | Un suivi suspendu du 28 février au 1er avril | L'exploitation lit le relevé de mars | Aucun facturable | Au moins un jour actif dans le mois |
| CE-05 | Nous sommes le 31 mars | L'exploitation clôt mars | Refus : mois non écoulé | Un mois ne se clôt qu'échu, au calendrier de l'établissement |
| CE-06 | Nous sommes le 2 avril | L'exploitation clôt mars, puis le clôt encore | Mars clos, empreinte de 64 chiffres, vérifiée; la seconde clôture est refusée | Clôture unique, figée par empreinte |
| CE-07 | Mars clos à 10.00 $ | L'exploitation émet un avoir de 2.50 $, puis un de 8.00 $ | Net 7.50 $; le second est refusé, le relevé reste à 10.00 $ | Avoirs en ajout seul, jamais au-delà du montant |
| CE-08 | Mars calculé | L'exploitation demande le détail | Accès refusé | L'exploitation ne voit que des totaux |
| CE-09 | Mars calculé | L'administration de SQ-CN lit le détail | Une ligne, pseudonyme de 16 chiffres, sans l'identifiant de l'usager | Détail pseudonymisé pour l'établissement |
| CE-10 | Mars calculé | Une intervenante de SQ-CN lit le détail | Accès refusé | Permission de l'administration, refus par défaut |

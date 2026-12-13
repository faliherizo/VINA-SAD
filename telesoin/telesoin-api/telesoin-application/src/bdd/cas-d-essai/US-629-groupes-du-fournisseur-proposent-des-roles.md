# Cas d'essai — US-629 : les groupes du fournisseur d'identités proposent des rôles (application)

- **Exigence** : Devis 18.8 (rôles attribués par l'administration de l'établissement), 18.1 et 18.12 (fédération
  Microsoft Entra ID), ADR-0249, étude [`entra-id.md`](../../../../../../docs/XX977349-261102/analyse/entra-id.md)
  partie A.
- **Objets essayés** : `ProposerDesRolesParGroupes.constater`, `GererLesCorrespondancesDeGroupes.declarer`,
  `DeciderDesRolesProposes.confirmer` / `refuser`, sur doubles en mémoire (`GroupesDuFournisseurEnMemoire`,
  `RolesEnMemoire`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/identite/groupes-du-fournisseur.feature`.
- **Principe** : un groupe Entra ID ne donne **jamais** un rôle. Si l'établissement lit les groupes (avec
  l'approbation de l'organisme), les groupes du jeton de la **première** connexion proposent les rôles que
  l'administration a mis en correspondance; l'administration confirme ou refuse chaque proposition, avec les mêmes
  garde-fous qu'une attribution manuelle (pas à soi-même, pas de cumul incompatible, pas de rôle de départ).
- **Bout en bout** : la lecture de `tid`, `oid` et `groups` dans un jeton signé, par `FederationEntraTest` contre le
  simulateur à la forme d'Entra ID; la seule première connexion, par `SeConnecterParFederationTest` (ADR-0249); les
  écrans, par `e2e/scenarios/entra-id-ecrans.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le groupe « Infirmières SAD » correspond au rôle « SAD » | « inf.tremblay » se connecte pour la première fois, membre de ce groupe et d'un groupe sans correspondance | Une seule proposition, « SAD » pour « inf.tremblay »; aucun rôle attribué | Un groupe propose, il n'attribue pas |
| CE-02 | Même correspondance; une proposition « SAD » attend déjà pour « inf.tremblay » | Le même constat est refait | Toujours une seule proposition | Pas de doublon |
| CE-03 | Une proposition « SAD » attend pour « inf.tremblay » | L'administration la confirme | « inf.tremblay » détient « SAD »; plus rien n'attend | La confirmation attribue, signée |
| CE-04 | Même situation | L'administration la refuse | « inf.tremblay » ne détient aucun rôle personnalisé; plus rien n'attend | Le refus n'attribue rien |
| CE-05 | Une proposition « SAD » attend pour « adm.roy », qui administre | « adm.roy » la confirme | Refus « rôle invalide »; la proposition attend toujours | Jamais à soi-même |
| CE-06 | Aucun | L'administration fait correspondre un groupe au rôle de départ « Intervenant » | Refus « rôle invalide » | Seuls les rôles personnalisés se proposent |

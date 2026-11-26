# Cas d'essai — US-517 : témoins du journal sur Azure Blob immuable (ADR-0134)

- **Exigence** : Devis 16.14 — journaux protégés contre l'altération, conservés au moins 12 mois.
- **Objet essayé** : port `CoffreDesAncrages`, adaptateurs `CoffreDesAncragesAzureBlob` et `CoffreDesAncragesS3`,
  garde `ImmuabiliteVerrouilleeAzure`, choix par `ConfigurationDesAncrages`.
- **Aucun scénario Cucumber nouveau** : aucun comportement visible ne change (l'écran du journal et
  `GET /api/utilisation/journal/ancrages` sont ceux d'US-471); les cas sont des essais JUnit contre de vrais stockages.

| Cas | Situation de départ | Geste | Résultat attendu | Essai |
|---|---|---|---|---|
| CE-01 | Coffre neuf (mémoire, MinIO COMPLIANCE, Azurite) | Relire un établissement neuf | Configuré, aucun témoin | `ContratDuCoffreDesAncrages` › configureEtVide (×3) |
| CE-02 | Idem | Déposer deux fois le même témoin | Relu une seule fois | › depotIdempotent (×3) |
| CE-03 | Idem | Déposer TETE 1, TETE 2, EPURATION 1 | Les trois relus | › naturesEtRangs (×3) |
| CE-04 | Établissements « X » et « X0 » | Déposer un témoin chacun | Chacun ne relit que le sien | › cloisonnement (×3) |
| CE-05 | Azurite (aucune immuabilité) | Garde de production, puis dépôt | Refus nommant l'immuabilité au niveau de la version; rien déposé | `CoffreDesAncragesAzureBlobSurAzuriteTest` › gardeDeProduction |
| CE-06 | Objet présent sous le nom d'un témoin, autre contenu | Déposer le témoin | Refus « autre contenu »; l'objet n'est pas réécrit | › jamaisDEcrasement |
| CE-07 | Conteneur absent; service fermé | Garde, relecture | Refus « statut 404 »; « ne répond pas » | › injoignable |
| CE-08 | Service à immuabilité verrouillée (simulé) | Déposer | `PUT` conditionnel `If-None-Match: *`, relecture `HEAD`, admis | `CoffreDesAncragesAzureBlobDialogueTest` › depotVerrouille |
| CE-09 | Politique relue `unlocked`, ou `locked` de 5 jours | Déposer | Refus « rétention verrouillée » | › depotNonVerrouille |
| CE-10 | Dépôt refusé 403 | Déposer | Refus nommant le statut; aucune relecture | › depotRefuse |
| CE-11 | Propriétés de conteneur et de témoin | Garde | Admis seulement si version immuable, `Locked`, échéance ≥ création + 366 j | `ImmuabiliteVerrouilleeAzureTest` |
| CE-12 | Configuration `azure-blob` | Démarrer sur un conteneur non immuable, ou injoignable, ou en `http` | Démarrage refusé; type inconnu refusé | `ConfigurationDesAncragesTest` |

Non éprouvable sans compte Azure (⛔, ADR-0134) : refus réel de la suppression, versions retenues, en-têtes de
politique renvoyés pour une politique héritée du conteneur.

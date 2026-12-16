# Cas d'essai — US-653 : horodaté, ou simplement signé, document par document (application)

- **Exigence** : critères 4.8 et 7.6, Devis 20.2 — demande du 2026-12-15 : intégrer le SAD à VinaSign et à VinaSign
  Time, et décider pour chaque document signé s'il lui faut un horodatage ou une simple signature à la main (ADR-0273).
- **Objets essayés** : `FournisseursDeSignatureElectronique.sceller`, `ExigencesDHorodatageParParametre`,
  `DocumentAHorodater`, sur doubles en mémoire; le fournisseur tiers d'essai tient le rôle de VinaSign Time.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/signature/horodatage-des-documents.feature`.
- **Ailleurs** : le jeton RFC 3161 lui-même, contre le simulateur et contre le vrai VinaSign en conteneurs
  (`HorodatageVinaSignTimeSimuleTest`, `HorodatageVinaSignTimeContratTest`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'autorité répond; rien n'est fixé | L'usager signe la confirmation d'un service | Signé, sans horodatage | Signature à la main : elle suffit |
| CE-02 | L'autorité répond; rien n'est fixé | On signe une version de plan | Signé et horodaté | Recommandation de l'analyse |
| CE-03 | L'autorité est en panne; rien n'est fixé | On signe une version de plan | Signé, sans horodatage | Facultatif : le soin n'attend pas, le sceau dit vrai |
| CE-04 | L'établissement exige l'horodatage des notes | On signe une note | Signé et horodaté | Réglage par l'établissement |
| CE-05 | Exigé, et l'autorité est en panne | On signe une note | Refus « ne répond pas »; rien n'est signé | Obligatoire veut dire obligatoire |
| CE-06 | Exigé, et aucune autorité n'est configurée | On signe une note | Refus qui nomme le paramètre; rien n'est signé | Le refus dit quoi corriger |
| CE-07 | L'établissement renonce à l'horodatage du plan | On signe une version de plan | Signé, sans horodatage | Réglage dans les deux sens |

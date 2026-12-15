# Cas d'essai — US-639 : Télésoin comme module SAD de la plateforme VHP (application)

- **Exigences** : US-639, vague 4, écarts G-1 à G-3 (ADR-0241, ADR-0271); sécurité : refus par défaut; Devis 13.9
  (isolation entre locataires : le contrôle d'un établissement ne touche pas les autres).
- **Objet essayé** : `GardeDuModuleVhp.exigerOuvert`, `PublierLeManifesteVhp.executer`, sur la plateforme VHP en
  mémoire (`PlateformeVhpEnMemoire`), qui tient le même contrat que l'adaptateur HTTP.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/plateforme/module-sad-de-la-plateforme-vhp.feature`.
- **Autres preuves** : `ContratDeLEtatDesModulesVhp` et `ContratDeLaPublicationDuManifesteVhp` (adaptateur et
  doublure), `FiltreDuModuleVhpTest`, `ConfigurationPlateformeVhpTest`, et `ModuleVhpHttpTest` (application démarrée :
  toutes les adresses de l'API).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | SQ-CN rattaché à un tenant, module SAD actif | Une intervenante de SQ-CN se sert de Télésoin | Admise | Le module actif ouvre l'accès |
| CE-02 | SQ-CN rattaché, module SAD inactif | La même | Refusée : s'adresser à son administration | Seul un module actif ouvre |
| CE-03 | SQ-CN rattaché, module actif, VHP en panne | La même | Refusée : réessayer | Refus par défaut : une panne n'ouvre rien |
| CE-04 | SQ-AT non rattaché, VHP en panne | Une intervenante de SQ-AT | Admise, sans interroger VHP | L'établissement non rattaché n'est pas touché |
| CE-05 | SQ-CN rattaché, VHP en panne | Le compte d'exploitation, hébergé à SQ-CN | Admis | Une panne n'enferme pas l'exploitation dehors |
| CE-06 | VHP non branchée | Une intervenante de SQ-CN | Admise | Sans plateforme, rien ne change |
| CE-07 | VHP en panne, puis rétablie | Télésoin publie son manifeste, deux fois | Échec, puis enregistré | Un échec se reprend |
| CE-08 | Le catalogue VHP porte le manifeste 2.0.0 | Télésoin 1.0.0 publie le sien | Ignoré; le catalogue garde 2.0.0 | Une version antérieure n'écrase rien |

# Cas d'essai — US-636 : la signature au choix, interne ou VinaSign, par paramètre de l'établissement (application)

- **Exigence** : Devis 20.2 et 22.1, critères 4.8 et 7.6 — décision du 2026-12-12 : VinaSign est en production; les deux
  voies sont livrées et l'établissement bascule de l'une à l'autre **par paramètre, sans code** (ADR-0242).
- **Objets essayés** : `VoiesDeSignatureParParametre` (lecture du paramètre en vigueur au calendrier de
  l'établissement), `ChoixDuFournisseurParParametre` (sceau des actes et du manifeste d'export, par
  `ScellementDesArchivesParLeFournisseur`), `ValeursOffertesDesVoiesDeSignature` et `GererLesParametres` (l'écran des
  paramètres ne propose et n'accepte que les voies offertes), sur doubles en mémoire; le fournisseur tiers d'essai
  (`tiers-essai`) tient le rôle de VinaSign.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/signature/signature-au-choix.feature`.
- **Ordre de résolution** : le paramètre en vigueur, puis la propriété de l'établissement, puis la propriété globale,
  puis la signature interne. « plateforme », la valeur par défaut, s'en remet à la configuration.
- **Principe** : aucune bascule silencieuse — une voie en vigueur que la plateforme n'offre plus est refusée, et rien
  n'est scellé par une autre voie.
- **Bout en bout** : la lecture du paramètre sur PostgreSQL et SQL Server (`SignatureAuChoixSurPostgresTest`,
  `SignatureAuChoixSurSqlServerTest`); l'écran par Karma (`parametres.spec.ts`) et e2e (exigence 20.2, cas
  `US-636-signature-au-choix`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le fournisseur tiers est configuré; rien n'est fixé | L'établissement exporte un dossier | Le manifeste est scellé par « interne » | « plateforme » par défaut : la configuration décide |
| CE-02 | Le fournisseur tiers est configuré | L'administration retient le fournisseur tiers, puis l'établissement exporte | Le manifeste est scellé par « tiers-essai » | Bascule par paramètre, sans code |
| CE-03 | Le fournisseur tiers a été retenu | L'administration revient à « interne », puis l'établissement exporte | Le manifeste est scellé par « interne » | Bascule dans les deux sens |
| CE-04 | Aucun fournisseur tiers n'est configuré | L'administration consulte ses paramètres | Seules « plateforme » et « interne » sont proposées | Seules les voies offertes sont proposées |
| CE-05 | Aucun fournisseur tiers n'est configuré | L'administration fixe le fournisseur tiers | Refus « n'est pas offert sur cette plateforme »; rien n'est inscrit à l'historique | Refus à la saisie |
| CE-06 | Le fournisseur tiers a été retenu, puis retiré de la configuration | L'établissement exporte un dossier | Refus « n'est pas configurée sur cette plateforme »; aucun manifeste n'est scellé | Aucune bascule silencieuse |

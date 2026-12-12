# Cas d'essai — US-623 : mode de réalisation de la confirmation mobile

- **Exigence** : addenda 3, Q19 — critères 2.6 et 11.x. Le mode de réalisation d'une intervention (référentiel
  administrable `mode-de-realisation`, codes du cadre normatif I-CLSC portés par le code externe) se saisit aussi
  sur l'application mobile, hors ligne compris.
- **Objets essayés** : `construireConfirmation` (`saisie.ts`); `recapitulatif`, `commandeEnLigne` (`preuves.ts`);
  `libelles.modeDeRealisation`, `libelles.modeNonPrecise`.
- **Serveur** : le paquet emporte les modes actifs (`ListesDeSaisie.modes`); la synchronisation et la
  réconciliation les rejouent (`SaisieDeConfirmation`, `SaisieRejouable`); application BDD
  `synchronisation-des-saisies.feature` CE-09.
- **Preuves** : `saisie.test.ts`, `preuves.test.ts`.

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Service rendu, mode choisi dans la liste emportée | Le mode part avec la confirmation |
| CE-02 | Service rendu, aucun mode choisi | `modeDeRealisation` à `null` : « non précisé » au serveur |
| CE-03 | Mode hors de la liste, ou paquet d'un serveur antérieur sans liste de modes | Refus en clair (« Choisissez le mode de réalisation dans la liste… »), rien n'est mis en file |
| CE-04 | Service non réalisé avec un mode choisi | Le mode ne part pas (comme à l'écran web) |
| CE-05 | Récapitulatif avant signature | « Mode de réalisation : » suivi du libellé; aucune ligne si non précisé |
| CE-06 | Confirmation en ligne avec preuve | La commande porte le mode du constat, `null` s'il est absent |
| CE-07 | Libellés de l'écran | « Mode de réalisation » et l'option « Non précisé » |

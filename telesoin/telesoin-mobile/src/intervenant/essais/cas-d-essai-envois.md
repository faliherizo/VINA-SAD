# Cas d'essai — témoin et écran des envois de l'intervenante (US-593, première partie)

- **Exigences** : Devis 6.8 (hors ligne sécurisé), 6.9 (envoi au retour du réseau, conflits), 16.11 (effacement à
  l'échéance).
- **Décision** : ADR-0193; maquette M10 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`);
  réconciliation des saisies en conflit : ADR-0084.
- **Objets essayés** : `src/intervenant/envois.ts`, `src/intervenant/libelles-des-envois.ts`,
  `FileDeSaisies.consignerLaDecision` (unitaires, `envois.test.ts`, CE-01 à CE-08); témoin
  `src/composants/TemoinDesEnvois.tsx` et écran `src/ecrans/EnvoisEtHorsLigne.tsx` par leur rendu web
  (`telesoin-ui/e2e/mobile-natif/envois-et-hors-ligne.spec.ts`, EN-01 à EN-07, données
  `donnees/envois-et-hors-ligne.json`).
- **Écarts avec la maquette** : le témoin est une ligne au-dessus de chaque écran de l'intervenante, plutôt qu'un
  élément de l'en-tête de M01 seulement; la décision d'un conflit exige la permission `terrain.saisies.reconcilier`
  — sans elle, l'écran dit que le bureau tranchera. La visite en écran poussé (M04 à M06) fait l'objet de la seconde
  partie de US-593.

## Unitaires (CE)

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Traces de tous états | L'état sépare l'attente, les conflits et les refus |
| CE-02 | Témoin | « tout est envoyé » (calme); « hors ligne, rien en attente »; « 1 saisie en attente », « hors ligne · 2 saisies en attente » (attente); un conflit passe en tête (décision) |
| CE-03 | Pour qui et quand | Personne et heure de la visite d'après le paquet; l'heure seule sans dossier; rien sans paquet ou visite disparue |
| CE-04 | Garder la mienne | Appliquée sous la version lue, puis consignée « envoyée » |
| CE-05 | Écarter | Motif rogné transmis, puis consignée « refusée » avec « Écartée : motif »; motif vide ou trop long refusé |
| CE-06 | Échecs | 409 → relire; 401/403 → le bureau tranche; autre → refusée; sans réseau → hors ligne; rien n'est consigné |
| CE-07 | File de saisies | La décision ne touche que la trace en conflit |
| CE-08 | Libellés | Témoin, comptes, conflit, effacement |

## Rendu (EN) — téléphone 390 × 844, axe-core, mise en page et cibles de 44 px dans chaque état

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| EN-01 | Rien en attente | Toucher le témoin « tout est envoyé », puis « Retour » | En ligne écrit; rien en attente, aucun conflit; ce que garde l'appareil et la date d'effacement; retour à la journée |
| EN-02 | Synchronisation coupée | Mettre une confirmation en file; témoin « 1 saisie en attente »; « Réessayer maintenant » réseau revenu | La saisie, pour Tremblay, Louise et l'heure de sa visite; puis « Synchronisation terminée : 1 envoyée… », rien en attente |
| EN-03 | Le serveur répond « en conflit » (tâche t-1) | Témoin « 1 à trancher »; « Voir le conflit »; « Garder la mienne » | Les deux versions côte à côte; `…/t-1/application` avec `{versionLue: 3}`; « Décision consignée. »; aucun conflit |
| EN-04 | Conflit | « Écarter ma saisie » sans motif, puis avec | Correction écrite, rien d'envoyé; puis `…/t-1/ecart` avec le motif; la saisie passe aux refusées avec « Écartée : … » |
| EN-05 | La décision répond 409 | « Garder la mienne » | « …relisez le conflit avant de décider »; toujours à trancher |
| EN-06 | Réseau coupé | Toucher le témoin « hors ligne, rien en attente » | « Hors ligne : la tournée reste lisible… » |
| EN-07 | Téléphone couché (844 × 390) | Ouvrir un conflit | Lisible, sans débordement ni recouvrement |

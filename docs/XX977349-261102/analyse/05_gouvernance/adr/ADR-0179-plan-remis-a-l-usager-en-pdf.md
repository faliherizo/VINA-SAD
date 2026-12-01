# ADR-0179 — Plan remis à l'usager, en PDF/A-2b, dans la version et la langue choisies

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 4.2, précisé par l'addenda 1 (Q19); story US-563
- **S'appuie sur** : ADR-0030 (plans d'intervention en versions), ADR-0099 (PDF/A-2b par OpenPDF, vérifié par
  veraPDF), ADR-0087 et ADR-0122 (langues livrées par fichiers de ressources), ADR-0092 (lecture seule des dossiers
  archivés)

## Contexte et problème

L'addenda 1 (Q19) répond : « Plan remis à l'usager en **format électronique ou imprimable**. Un espace usager n'est pas
exigé. » Le plan se lisait à l'écran de l'intervenante seulement; rien ne permettait de le remettre à l'usager.

## Options envisagées

1. **Vue imprimable dans le navigateur** (feuille de style d'impression de l'écran des plans). Écartée : l'écran porte
   la chronologie, la comparaison, la signature et les formulaires; ce qu'on imprime dépend du navigateur et de l'état
   de l'écran, et rien ne s'envoie par voie électronique sans passer par une impression en PDF faite à la main.
2. **Remise par l'espace usager.** Écartée : Q19 dit qu'il n'est pas exigé, et le module est hors du périmètre SAD
   (ADR-0166).
3. **Un PDF/A-2b produit par le serveur** (retenue) : un seul document, qui se lit à l'écran, s'envoie et s'imprime tel
   quel, écrit par `DocumentPdfA` comme le document lisible du dossier (ADR-0099), donc durable et vérifiable par
   veraPDF.

## Décision

1. `GET /api/plans-d-intervention/usagers/{usager}/{plan}/remise?version=&langue=` (`PlanRemisController`) rend le PDF
   en pièce jointe, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`, sous le nom
   `plan-d-intervention-v<numéro>.pdf` — le nom de l'usager n'y figure pas.
2. **Version** : celle qu'on désigne, sinon celle en vigueur ce jour-là au calendrier de l'établissement, sinon la plus
   récente (`PlanDIntervention.versionARemettre`). Le document dit la situation de cette version : une version
   **remplacée** ou **à venir** l'écrit en toutes lettres, pour qu'elle ne passe pas pour le plan en cours. À l'écran,
   on remet la version affichée.
3. **Langue** : le document se rédige dans une langue du catalogue (ADR-0087) dont les libellés
   `document.plan-remis.*` sont livrés (`i18n/libelles*.properties`) — aujourd'hui le français et l'anglais; les
   dates suivent la langue. Une autre langue est refusée (`refus.application.plan.langue-de-remise`). Les textes saisis
   par les intervenants (problématiques, objectifs, moyens, résultats) sont remis **tels qu'ils ont été écrits** : on
   ne les traduit pas.
4. **Droits** : qui peut lire le plan (`dossier-sante.plans.consulter`, portée d'équipe) peut le remettre; la remise ne
   montre rien que la lecture ne montre déjà. L'acte `EXPORTER_LE_PLAN_REMIS_A_L_USAGER` est journalisé, l'usager
   nommé. Son verbe d'extraction le range parmi les lectures : un plan se remet encore d'un dossier archivé (ADR-0092).
5. **Contenu** : le destinataire (nom, date de naissance), l'établissement, le type du plan dans la langue de la remise,
   son titre, la version, sa date d'entrée en vigueur et sa raison, puis chaque élément — problématique, objectif,
   moyens, responsables, échéance, résultats attendu et atteint, état, motif de cessation —, l'instant de la remise au
   fuseau de l'établissement et le compte qui l'a produite.

## Conséquences

- Aucune table ni migration : la remise est un acte journalisé, non une donnée du dossier.
- Une langue s'ajoute au document par un fichier de libellés, sans code.
- Les rubriques en registre d'un plan suivi selon un gabarit (ADR-0142) ne figurent pas encore au document remis; il
  porte les éléments du plan. À compléter si l'organisme remet des plans normés à l'usager.
- La signature électronique de la version (ADR-0173) n'est pas reproduite sur le document : le document dit la version
  et sa situation, l'état de son circuit se lit au dossier.
- La transmission elle-même (courriel sécurisé, remise en main propre) reste hors de la solution : le PDF est remis au
  navigateur de l'intervenante.

## Preuves

- Domaine : `PlanDInterventionTest.versionARemettre`; BDD `version-du-plan-remise-a-l-usager.feature` (CE-01 à CE-05).
- Application : `RemettreLePlanALUsagerTest` (version en vigueur, désignée, à venir; langue; refus par défaut,
  cloisonnement).
- Infrastructure : `PlanRemisEnPdfTest` (contenu en français et en anglais, repli, langues offertes),
  `PlanRemisEnPdfAVeraPdfTest` (veraPDF, PDF/A-2b, zéro non-conformité).
- Points d'entrée sur PostgreSQL : `plan-remis-a-l-usager.feature` (CE-01 à CE-07, journal compris).
- Interface : `remise-du-plan.spec.ts`, `service-plan-remis.spec.ts`; e2e EF-4.2-8 (axe-core, aucun recouvrement).

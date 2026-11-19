# ADR-0026 — Fiche usager SAD : complément de l'identité, historique champ par champ en ajout seul, consignes de sécurité retirées sans suppression

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **3.2**, **3.3**, **3.4**, **3.5** (lot B1); fondations de 3.1 (identifiants sources), 6.x (adresses géocodables, lot H) et 5.x (consignes lues par l'agenda, lot E)
- **Questions liées** : QR-27 (conformité au dépôt ou à l'implantation), QR-06 (accès par territoire)

## Contexte et problème

Le Devis exige une fiche usager qui « regroupe les identifiants, coordonnées, personnes-ressources,
préférences, langue, allergies, diagnostics » (3.2), une recherche « par nom, prénom, date de naissance,
NAM, numéro de dossier, adresse et identifiant source » (3.3), « l'historique des modifications au
dossier, incluant l'auteur, la date et l'heure » (3.4), et la mise en évidence des « consignes ou
interventions requises pour une prestation sécuritaire » (3.5).

L'existant : `Usager` (registre, Liquibase 017) porte NAM, nom, prénom, naissance, téléphone, courriel
et la source de la fiche; il se réécrit sans historique (seul `modifiee_a` reste). Allergies et
problèmes de santé vivent au dossier de santé (ADR-0018, ajout seul). La recherche du registre est un
terme unique sur nom, prénom ou NAM. Aucune adresse, langue, personne-ressource, identifiant source ni
consigne de sécurité.

## Facteurs de décision

- Ne pas déstabiliser `Usager` ni `DepotUsagers` (une quarantaine d'appelants, risque élevé à l'analyse
  d'impact) : le rapprochement par NAM et le cycle d'inscription restent tels quels.
- Tout dynamique : listes métier en référentiels administrables (ADR-0004/0006), aucune valeur
  inventée; une valeur désactivée reste lisible là où elle est retenue (règle de l'ADR-0024).
- Historique en ajout seul, imposé par la base (ADR-0018), cohérent avec le journal (ADR-0013) qui dit
  « qui a agi » mais pas « quelle valeur avant/après ».
- Données de l'usager : export complet et destruction ciblée sans classement particulier (colonnes
  `etablissement` et `usager_id`).
- Pas de connecteur IPM/I-CLSC ni de géocodage dans ce lot : préparer les données, ne rien simuler.

## Options envisagées

### A. Où porter le contenu SAD de la fiche

1. **Agrégat distinct `FicheUsager` (tables `fiche_usager*`), complément de l'identité du registre,
   versionné** (retenue).
2. Élargir `Usager` (colonnes et collections nouvelles sur la table `usager`).
3. Tout en formulaire dynamique (ADR-0010) rempli au dossier.

### B. Historique des modifications

1. **Une version par modification, une ligne par champ changé, valeurs avant/après en clair, en ajout
   seul imposé par déclencheur** (retenue).
2. Instantanés complets de la fiche à chaque version (comparaison calculée à la lecture).
3. S'en remettre au journal d'utilisation (ADR-0013) enrichi du contenu.

### C. Consignes de sécurité

1. **Objet propre `ConsigneDeSecurite` (catégorie en référentiel, texte, période de validité, auteur),
   retiré avec motif, jamais supprimé; lecture en lot des consignes en vigueur** (retenue).
2. Une catégorie « consigne » parmi les notes d'intervention.
3. Un champ texte « avertissements » sur la fiche.

### D. Recherche multicritère

1. **Critères distincts (nom, prénom, naissance, NAM, numéro de dossier, adresse, identifiant source)
   cumulés, requête composée de fragments SQL constants, paramètres liés, index dédiés** (retenue).
2. Un terme unique cherché dans tous les champs.
3. Un moteur plein texte (pg_trgm, index externe).

## Décision

**A1.** `FicheUsager` (domaine `usager`) : `version` (verrou optimiste) et `ContenuDeLaFiche` —
numéro de dossier (unique dans l'établissement), langue (référentiel `langue`), préférences,
`AdresseDeLUsager` (champs structurés : numéro et rue, complément, municipalité, province, code postal
canadien normalisé, indications d'accès, type en référentiel `type-d-adresse`, marque **lieu de
prestation**, une seule par fiche), `PersonneRessource` (nom, lien et rôle en référentiels
`lien-avec-l-usager` et `role-de-personne-ressource`, au moins un téléphone ou un courriel, **sans
compte**), `IdentifiantSource` (système en référentiel `systeme-source` + valeur, unique par système
dans l'établissement). Le lieu de prestation est une marque et non une valeur de liste : la
planification et les routes la liront, un libellé renommé ne doit pas la faire disparaître. Aucune
coordonnée géographique n'est calculée ni stockée (lot H). Allergies et diagnostics ne sont pas
dupliqués : la fiche synthèse les lit au dossier de santé, sous sa propre permission.

**B1.** `fiche_usager_version` (auteur, instant, rang unique par usager) et `fiche_usager_changement`
(champ, avant, après en clair — libellés de référentiel tels qu'affichés à ce moment). Les modifications
de l'**identité du registre** (saisie, rapatriement, import qui réécrivent nom, NAM, naissance,
coordonnées) y entrent aussi (`GererLesUsagers`). Déclencheurs PostgreSQL : ni mise à jour, ni
suppression, ni troncature, sauf destruction sur instruction (mêmes fonctions que 062/067). Une
révision sans changement n'écrit rien.

**C1.** `consigne_securite` : la seule mise à jour admise par la base est l'inscription unique du
retrait (auteur, instant, motif), sans toucher au contenu. La lecture
`GererLesConsignesDeSecurite.enVigueurPour(contexte, usagers)` → `DepotConsignesDeSecurite.enVigueurPour`
rend en **une** interrogation les consignes en vigueur au jour du calendrier de l'établissement : c'est
le point d'entrée que l'agenda, la route et l'application mobile consommeront. Catégories semées :
risque au domicile, consigne de déplacement, intervention à deux (celles que relève l'analyse du
critère 3.5); la règle de planification « intervention à deux » reste au lot E.

**D1.** `GET /api/registre-usagers/recherche` (même permission que le registre). Nom, prénom et adresse
(rue ou municipalité) par préfixe sans égard à la casse, jokers échappés; code postal par préfixe sans
espace; NAM, numéro de dossier et identifiant source exacts. Index : `usager(etablissement,
date_naissance)`; sur PostgreSQL, `lower(nom|prenom|adresse_civique|municipalite) text_pattern_ops`;
index ordinaires sur H2.

**Accès** (module `usager`, refus par défaut) : `usager.fiches.consulter` (intervenant, inscription,
pilotage), `usager.fiches.modifier` (intervenant, inscription), `usager.consignes.consulter`
(intervenant, inscription, pilotage), `usager.consignes.gerer` (intervenant, pilotage). Actes
journalisés : `CONSULTER_LA_FICHE_USAGER` (fiche et historique), `MODIFIER_LA_FICHE_USAGER`,
`CONSIGNER_UNE_CONSIGNE_DE_SECURITE`, `RETIRER_UNE_CONSIGNE_DE_SECURITE`, l'usager nommé.

## Conséquences

- Positives : 3.2 à 3.5 démontrables (écrans `/usagers/:id/fiche`, `/usagers/:id/fiche/historique`,
  recherche détaillée du registre, bandeau sur la fiche, le dossier de télésuivi et le dossier de santé).
  Six référentiels nouveaux s'administrent à l'écran Référentiels. Export et destruction couvrent les
  sept tables (Liquibase 073), éprouvés sur PostgreSQL.
- Négatives : la fiche s'enregistre entière (listes remplacées en bloc, suppression écrite admise et
  motivée dans `AucuneSuppressionPhysiqueArchitectureTest`; l'état précédent reste en clair à
  l'historique). L'historique de l'identité s'écrit après le registre, dans une seconde transaction :
  un échec entre les deux laisserait une identité réécrite sans version (journalisé tout de même); jamais
  l'inverse. Les rattachements territoire/programmes (ADR-0024) ne sont pas encore historisés. Recherche
  par préfixe, sans tolérance aux fautes ni aux accents (pg_trgm/unaccent à évaluer si l'organisme le
  demande). Le code postal n'admet que la forme canadienne.
- Option A2 écartée : alourdir `Usager` et `DepotUsagers` (impact élevé) et mêler l'identité
  rapprochée du dossier clinique à des données que seul le SAD tient.
- Option A3 écartée : un formulaire ne porte ni unicité (numéro de dossier, identifiant source), ni
  index de recherche, ni marque « lieu de prestation » lisible par les routes.
- Option B2 écartée : les instantanés obligent à recalculer les différences à chaque lecture et à
  relire les libellés du jour — l'historique dirait ce qui n'a jamais été affiché.
- Option B3 écartée : le journal est scellé par chaînage et ne porte que l'acte; y verser le contenu
  y ferait entrer des renseignements personnels que la destruction ciblée ne peut retirer.
- Option C2 écartée : une note se rectifie mais ne s'échoit pas; la période de validité et la lecture
  « en vigueur » en lot sont propres à la consigne. Option C3 écartée : ni catégorie, ni période, ni
  auteur, ni retrait motivé.
- Option D2 écartée : « 1952 » serait une année et un numéro civique à la fois. Option D3 écartée pour
  ce lot : dépendance d'extension non requise par le Devis, à reconsidérer sur volumétrie réelle.

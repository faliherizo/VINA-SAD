# ADR-0015 — Destruction par effacement cryptographique + NIST 800-88

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-305, US-304

## Contexte et problème

Contrat 10.23.06 b) et annexe 10.23.06 A : destruction irréversible selon **NIST 800-88**, portée
exhaustive (journaux, métadonnées, copies, répliques, sauvegardes, caches, préproduction, conteneurs,
billetterie, clés et secrets), journaux d'effacement conservés **3 ans** et remis en **10 jours
ouvrables**, attestation (annexe C) dans les **60 jours**. Écart **G-43** : `telesoin` ne fait que
suspendre (« Suspendre, non supprimer », `domain/tenant/Etablissement.java`). Dans une base partagée
(ADR-0001), on ne peut pas détruire physiquement les supports d'un seul tenant.

## Facteurs de décision

- Irréversibilité démontrable, y compris dans les sauvegardes déjà écrites.
- Destruction d'un tenant sans toucher les autres.
- Traçabilité de chaque opération.
- Destruction partielle en cours de contrat (10.23.06 a).

## Options envisagées

1. **Clé de chiffrement par tenant (enveloppe KMS au Canada) + suppression logique des lignes + destruction de la clé (effacement cryptographique, NIST 800-88 « Purge »)** (retenue).
2. Suppression des lignes puis attente de l'expiration des sauvegardes.
3. Base par tenant détruite physiquement.
4. Restauration de chaque sauvegarde pour en retirer le tenant.

## Décision

Option 1. Les colonnes sensibles et pièces jointes sont chiffrées avec la clé du tenant; les sauvegardes
contiennent donc des données illisibles une fois la clé détruite. Processus piloté (workflow
`etat-tenant` → `en clôture`) : export validé (ADR-0014) → suppression des lignes, objets, caches,
index, environnements de préproduction → destruction des clés et secrets → vérification
automatisée → journal d'effacement (`JOURNAL_EFFACEMENT`) → attestation signée.

Option 2 écartée : les sauvegardes conservent des données lisibles au-delà de 60 jours.

## Conséquences

**Positives** : destruction par tenant prouvable; s'applique aux sauvegardes.
**Négatives** : chiffrement applicatif des colonnes (recherche limitée sur champs chiffrés); gestion de
clés critique (perte de clé = perte de données) → séquestre et rotation.

## Conformité

- Test : après destruction, la restauration d'une sauvegarde antérieure ne permet pas de lire les données du tenant.
- Test : la liste de contrôle de l'annexe A est entièrement cochée par le traitement (rapport généré).
- Test : journaux d'effacement conservés 3 ans (paramètre borné).

## Mise en œuvre — élément 13 (FONC-S06, FONC-S07), 2026-11-17

Livré une **première étape** de l'option 1, sans le chiffrement par établissement : la décision
reste « Proposé » pour sa part cryptographique.

- **Instruction consignée** (`instruction_destruction`, Liquibase 051) par l'exploitation : qui l'a
  donnée pour l'organisme, sa date, la portée (un usager en cours de contrat, 10.23.06 a; tout
  l'établissement **clôturé** au terme du contrat, 10.23.06 b), l'échéance (délai de l'organisme, ou
  fin du contrat + 60 jours, 10.23.06 b) iv)). Ajout seul; une seule fin de contrat par établissement.
- **Effacement** (`EffaceurDeDonneesJdbc`) : suppression logique (`DELETE` SQL) en une transaction,
  table par table dans l'ordre des clés étrangères, avec nombre de lignes, SHA-256 du contenu effacé et
  recomptage nul avant validation. Fin de contrat : exactement le périmètre de l'export (ADR-0014),
  secrets d'authentification compris. Usager : tables portant `usager_id`, dossier, compte et
  dépendances. Seule suppression SQL admise par `AucuneSuppressionPhysiqueArchitectureTest`.
- **Tables en ajout seul** : le journal (041) et le registre de sécurité (046) cèdent **uniquement**
  à une destruction de fin de contrat en cours (paramètre de transaction vérifié par la base contre
  une instruction ETABLISSEMENT non exécutée d'un établissement CLOTURE). Pour un usager, ils sont
  conservés (chaîne d'empreintes, obligations de conservation réservées par 10.23.06 a), motif inscrit.
- **Journal d'effacement** (`journal_effacement`, `journal_effacement_table`) : en ajout seul,
  conservé au moins 3 ans (date inscrite), jamais atteint par une destruction.
- **Attestation** (annexe C) ou compte rendu, en PDF, rédigée depuis le seul journal : coche
  « autre mode », **ne coche pas** l'effacement physique par réécriture, énumère ce qui n'est pas
  couvert; les champs du signataire restent à remplir.

**Non livré** : chiffrement des colonnes par clé d'établissement et destruction de la clé
(effacement cryptographique); effacement des sauvegardes, WAL et répliques; réécriture NIST 800-88
des supports; journaux d'infrastructure, caches hors base, préproduction; invalidation des sessions
HTTP ouvertes d'un compte détruit (livrée le 2026-11-18, ci-dessous); transmission du journal en 10
jours ouvrables (le journal est consultable et téléchargeable, sans circuit de demande dédié).

## Mise en œuvre — sessions ouvertes des comptes détruits (FONC-S06, FONC-S07), 2026-11-18

Constat : la session HTTP (conteneur de servlets, en mémoire, sans Spring Session) garde l'identité
déposée à l'ouverture (`EtablirLaSessionHttp`) et ne relisait jamais le compte. Un usager détruit sur
instruction, ou le personnel d'un établissement détruit au terme du contrat, continuait d'agir jusqu'à
l'expiration de la session.

Décision : **chaque requête d'une session relit son compte** plutôt que de tenir un registre des
sessions à invalider.

- Port de lecture `ComptesEnVigueur` (application), adaptateur `ComptesEnVigueurJdbc` : le compte
  existe-t-il encore sous cette identité métier dans cet établissement ? Index
  `idx_compte_identite_metier` (Liquibase 069).
- `FiltreSessionEnVigueur`, placé juste après le chargement du contexte de sécurité : seule
  l'identité *déposée dans la session* est contrôlée; compte disparu → session invalidée, 401, aucun
  contrôleur atteint.
- La destruction pose la question de l'existence, dans sa transaction, après l'effacement : l'UUID de
  l'usager (portée USAGER) ou tout compte de l'établissement (portée ETABLISSEMENT). S'il en reste un,
  rien n'est inscrit (`EffacementIncomplet`). *Complément ADR-0022 (2026-11-18)* : la question des
  sessions est devenue plus stricte (compte actif, établissement actif); la destruction passe donc par
  un port distinct, `ComptesSubsistants`, qui ne demande que l'existence — un établissement en clôture
  n'a plus aucun compte « en vigueur », et la question des sessions conclurait à tort à l'effacement.
  Rien ne subsiste → aucune session ne peut agir : l'inscription `REFUSEES` reste exacte. Sinon le journal inscrit `sessions = REFUSEES`
  (`journal_effacement.sessions`, 069); les journaux antérieurs reçoivent `NON_TRAITEES`, et leur
  attestation continue de dire que les sessions n'ont **pas** été fermées.
- Attestation et compte rendu : ligne « Sessions ouvertes par les comptes effacés » reprise du
  journal; « Effacement cryptographique (ADR-0015) : NON effectué »; connexions temps réel et jetons
  média déjà émis déclarés non révoqués.

Options écartées : registre en mémoire des sessions par compte (`SessionRegistry`) — propre à
l'instance qui détruit, il laisse ouvertes les sessions tenues par les autres instances; Spring
Session en base — invalidation explicite possible, mais nouveau stockage de sessions, migration du
témoin et du renouvellement contre la fixation, pour un gain nul tant que le compte est relu; table de
révocation — redondante, le compte effacé suffit à refuser.

Conséquences : une lecture indexée par requête authentifiée par session. Les comptes des proches et du
milieu de vie ne sont pas visés par une destruction ciblée : ils demeurent, et perdent l'accès à
l'usager avec ses données. **Hors de ce traitement** : les jetons LiveKit déjà émis (5 minutes). Les
connexions STOMP sont désormais authentifiées par la session HTTP et relisent le compte à chaque
connexion, abonnement et envoi (ADR-0022); depuis le complément de l'ADR-0022, chaque diffusion
revalide aussi le droit de son destinataire et ferme la connexion d'un compte qui n'existe plus — la
réception sur un abonnement accordé avant la destruction ne se poursuit plus.

Conformité : `FiltreSessionEnVigueurTest`; `DestructionApplicationTest` (compte subsistant → rien
d'inscrit); `DestructionSurPostgresTest` — sur PostgreSQL, une session ouverte par la vraie porte
(`POST /api/session`) est refusée après la destruction, celle d'un autre usager, d'un intervenant, ou
de la même identité dans un autre établissement ne l'est pas; au terme du contrat, toutes les sessions
de l'établissement le sont, pas celles du voisin.

## Évaluation de l'effacement cryptographique, 2026-11-18 — non réalisé dans ce lot

L'option 1 reste la cible; elle n'est **pas** réalisée, et l'attestation déclare « NON effectué ». Elle
ne tient pas dans un lot pour les raisons suivantes, qui sont autant de décisions à prendre :

1. **Périmètre** : plus de 60 tables sont effacées au terme du contrat. Chiffrer « les colonnes
   sensibles » suppose d'abord un inventaire colonne par colonne (identité de l'usager, NAM, réponses,
   mesures, synthèses, messages, notes, pièces et photos `bytea`), validé par le responsable PRP de
   l'organisme : une colonne oubliée reste lisible dans les sauvegardes, et l'effacement cryptographique
   n'est alors plus démontrable.
2. **Recherche et tri** : la recherche par NAM et par nom, les tris par nom, les filtres SQL sur des
   valeurs cliniques (règles d'alerte, cohortes, indicateurs) cessent de fonctionner sur un champ
   chiffré. Il faut un index aveugle (HMAC par établissement) pour l'égalité, et renoncer au tri et aux
   recherches partielles côté base — ou les déplacer dans l'application.
3. **Clés** : une clé de données par établissement, enveloppée par une clé maîtresse dans un KMS
   hébergé au Canada (choix du fournisseur KMS, séquestre, rotation, double contrôle pour la
   destruction); la perte de la clé maîtresse est la perte de toutes les données. Aucune infrastructure
   KMS n'existe aujourd'hui dans le dépôt.
4. **Reprise des données existantes** : il faut réécrire chaque ligne en clair en ligne chiffrée. Or
   les tables en ajout seul (journal 041, registre de sécurité 046, cycles de vie 048, historique
   clinique 062, historique des tâches 067) refusent toute mise à jour par déclencheur : la reprise
   exige une levée encadrée de ces verrous, analogue à celle de la destruction — et, si des colonnes
   du journal (041) sont retenues, le recalcul de sa chaîne d'empreintes, qui scelle le contenu en clair.
5. **Sauvegardes antérieures** : les sauvegardes écrites avant la reprise contiennent les données en
   clair; l'effacement cryptographique ne les couvre qu'après expiration de la rétention de ces
   sauvegardes. La politique de rétention est une décision d'exploitation.
6. **Performance** : chiffrement et déchiffrement AES-GCM par champ à chaque lecture et écriture JPA
   et JDBC (convertisseurs JPA, adaptateurs JDBC, export ADR-0014, effaceur et son empreinte SHA-256
   calculée sur le contenu). À mesurer sur les écrans de liste (file de revue, cohortes).

Plan proposé : (a) inventaire des colonnes et décision PRP; (b) choix du KMS et procédure de
séquestre/destruction de clé (ADR à part); (c) port `CoffreDeCles` (application) et adaptateur KMS,
plus un adaptateur local pour les essais, couverts par une même suite de contrat; (d) chiffrement
enveloppe AES-256-GCM par établissement dans des convertisseurs JPA et les adaptateurs JDBC, avec
index aveugles; (e) reprise par lots sous levée encadrée des verrous en ajout seul, réversible
jusqu'à validation; (f) à la destruction de fin de contrat, destruction de la clé dans le KMS
consignée au journal d'effacement (nouvelle valeur, attestation alors « effectué » pour cette ligne);
(g) essai de conformité : restaurer une sauvegarde antérieure à la destruction et constater
l'illisibilité.

## Liens

ADR-0001, ADR-0014 · US-305.

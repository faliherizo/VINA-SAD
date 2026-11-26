# Soutien, incidents, maintien en condition opérationnelle et préavis

> Livrable documentaire du Devis, critères **14.1, 14.2, 14.3, 14.5, 14.6, 14.8**; rappel de ce qui
> existe pour la continuité et la sauvegarde (section 17, dont les critères dépendent de l'hébergeur).
> Révision 2026-11-24 (billetterie, ADR-0105). Le critère **14.4** (supervision, registre d'incidents d'exploitation) relève
> du lot TI 13, en intégration, et n'est pas traité ici. Les délais repris sont **ceux du Devis et du
> Contrat** : aucun autre délai n'est inscrit. Outils, numéros, noms et coordonnées sont « à fixer »
> (§ 7). Ce document décrit un processus **proposé**; aucun service de soutien n'est en activité.

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 14.1 Soutien aux utilisateurs | § 1 | **Billetterie du soutien** (ADR-0105) : écran « Demandes de soutien », numéro de référence, suivi jusqu'à la fermeture, prise en charge en 2 heures ouvrables calculée; aide contextuelle et mode d'emploi par écran (`application/assistance/GuideDeLApplication`, `docs/documentation-utilisateur/guide-du-formateur.md`); accès de soutien encadré avec référence de billet (ADR-0037) |
| 14.2 Soutien technique, priorités et délais | § 1, § 2 | Contrat 10.19.01 à 10.19.05; billetterie (ADR-0105) : priorités P1-P4, délais réglés (`telesoin.billetterie`), écran « Billetterie du soutien », alertes P1/P2 ouvrant une demande; `02_architecture/08_disponibilite_continuite_slo.md` § 8.1 (SLA relevés), SLO-8 |
| 14.3 Escalade | § 3 | `08` § 8.4 (étapes de relève et responsables) |
| 14.5 Incidents de sécurité et de confidentialité | § 4 | `domain/securite` (`EvenementDeSecurite`, `RubriquesDuSignalement`, `RapportPostEvenement`, `RegleDeDetection`), `application/securite` (`DetecterLesEvenementsDeSecurite`, `QualifierLesDetections`, `TenirLeRegistreDeSecurite`); e2e `exigences/evenements-de-securite.spec.ts`; Contrat 10.23.05 |
| 14.6 Maintien en condition opérationnelle | § 5 | [03](03_gestion_des_vulnerabilites_et_correctifs.md), [04](04_registre_des_correctifs.md), [05](05_processus_de_changement.md), [02](02_nomenclature_logicielle_sbom.md); Liquibase; `docs/deploiement/01-ovh-vps.md` §§ 14-16 |
| 14.8 Préavis des travaux planifiés | § 6 | Exigence du Devis; `08` § 8.5 (préavis de 10 jours, **remplacé** par le § 6) |

---

## 1. Service de soutien (14.1, 14.2)

| Élément | Exigence reprise | Mise en œuvre proposée | État |
|---|---|---|---|
| Langue | Français (14.1; Contrat 10.03) | Personnel francophone; documentation et aide de l'application en français | Aide en français dans le dépôt |
| Heures — soutien aux utilisateurs | 8 h à 17 h, heure du Québec, jours ouvrables (14.1) | Heures reprises telles quelles | Engagement à signer — [dossier](24_dossier_a_signer.md), S-06 |
| Heures — soutien technique | Heures de soutien technique du Contrat; niveaux 1 et 2 en dehors des heures (Contrat 10.19.02) | Astreinte pour les niveaux 1 et 2 | Organisation de l'astreinte *à fixer* (Q-14.2) |
| Téléphone | Ligne sans frais (14.1, 14.2) | — | **Numéro à fixer** (Q-14.1) |
| Moyen électronique | Au moins un (14.1, 14.2) | Billetterie de Télésoin (écran « Demandes de soutien ») et adresse de courriel du soutien | **Billetterie réalisée** (ADR-0105); adresse de courriel à fixer (Q-14.1); un ITSM de l'organisme se brancherait derrière les mêmes ports |
| Prise en charge (utilisateurs) | ≤ 2 heures ouvrables (14.1) | Accusé avec numéro de référence dès la création du billet | Échéance calculée en heures ouvrables et signalée dépassée (ADR-0105); engagement à signer |
| Numéro de référence et suivi du statut | Exigé (14.1, 14.2) | Billet numéroté, statut consultable par l'organisme jusqu'à la fermeture | **Réalisé** : `SOU-AAAA-NNNNNN`, historique en ajout seul, réouverture et fermeture (ADR-0105) |
| Accès de l'équipe de soutien aux données | — | Demande d'accès de soutien motivée, portant la **référence du billet**, approuvée par l'établissement, bornée dans le temps et journalisée (ADR-0037, écrans `/soutien` et `/exploitation/soutien`) | **Réalisé** |

### Priorités et délais (Contrat 10.19.01 et 10.19.03)

| Niveau | Définition (résumé du Contrat 10.19.01) | Délai de réponse | Délai de résolution |
|---|---|---|---|
| 1 | Solution inopérante, ou intégrité des données compromise | 30 min pendant les heures de soutien; 3 h en dehors | 3 h |
| 2 | Fonction ou module essentiel inopérant (inconvénient majeur), ou sauvegarde et récupération touchées | 30 min pendant les heures de soutien; 3 h en dehors | 3 h |
| 3 | Fonction non essentielle inopérante ou non conforme, contournement acceptable | 12 h (heures de soutien) | 12 h |
| 4 | Autre problème ou demande d'information | 48 h (heures de soutien) | 48 h |

Le niveau est attribué par le service de soutien; l'organisme peut le contester auprès du directeur du
service de soutien technique (Contrat 10.19.01). La « résolution » est une correction appliquée ou un
contournement acceptable appliqué (10.19.05). Seuls les niveaux 1 et 2 sont des urgences hors heures
(10.19.02).

### Cycle d'une demande

1. **Réception** (téléphone ou moyen électronique) → billet numéroté, référence remise au demandeur.
2. **Qualification** : niveau de priorité, catégorie (utilisation, anomalie, incident, sécurité). Une
   question d'utilisation est d'abord éclairée par le mode d'emploi de l'écran (le guide du formateur
   en donne la section).
3. **Diagnostic** : si l'équipe doit voir ce que voit l'établissement, elle demande un **accès de
   soutien** portant la référence du billet (ADR-0037); sans approbation, elle ne voit rien.
4. **Résolution** : contournement ou correctif selon le processus de changement
   ([05](05_processus_de_changement.md), chemin accéléré pour un niveau 1 ou 2).
5. **Fermeture** avec l'accord du demandeur; le billet garde l'historique.
6. **Analyse de cause** pour tout niveau 1 ou 2 (14.4, lot TI 13).

Mesure du respect des délais : SLO-8 (`08` § 8.2) — demandes de niveau 1 et 2 dont la réponse
respecte le délai, cible 100 %. Elle se lit au rapport mensuel (« Délais du soutien », ADR-0105).

### Billetterie du soutien (ADR-0105)

| Étape du cycle | Dans Télésoin |
|---|---|
| Réception | Écran « Demandes de soutien » (`/demandes-de-soutien`) : catégorie, objet, description, gravité perçue; **numéro `SOU-AAAA-NNNNNN`** remis aussitôt. Une alerte P1/P2 d'Alertmanager ouvre elle-même une demande (catégorie « incident ») |
| Qualification | Écran « Billetterie du soutien » (`/exploitation/billetterie`) : priorité P1-P4 (Contrat 10.19.01), modifiable |
| Prise en charge | « Prendre en charge » : retour d'appel qui arrête le délai de réponse (10.19.04) |
| Communication | Commentaires publics (lus par le demandeur) et notes internes (soutien seulement) |
| Résolution | Correction ou contournement appliqué (10.19.05), qui arrête le délai de résolution |
| Fermeture | Par le demandeur (son accord) ou par le soutien; réouverture par le demandeur, motivée |

Délais réglés (`telesoin.billetterie`, `application.yml`), comptés en **heures de soutien** : 8 h à 17 h, du lundi
au vendredi, hors jours fériés du Québec (réglage, à prolonger chaque année). Ce sont les heures du Devis 14.1,
retenues pour le soutien technique tant que Q-14.2 n'est pas tranchée.

| Délai | Cible réglée | Source |
|---|---|---|
| Prise en charge de toute demande | 2 h ouvrables | Devis 14.1 |
| Réponse P1, P2 | 30 min si reçue pendant les heures de soutien, 3 h sinon | Contrat 10.19.03 |
| Réponse P3, P4 | 12 h, 48 h ouvrables | Contrat 10.19.03 |
| Résolution P1, P2 (depuis la prise en charge) | 3 h d'horloge | Contrat 10.19.03, 10.19.05 |
| Résolution P3, P4 (depuis la prise en charge) | 12 h, 48 h ouvrables | Contrat 10.19.03, 10.19.05 |
| Réouverture | **Non fixé** : une demande se rouvre tant qu'elle n'est pas fermée | — |

Une échéance dépassée est dite en toutes lettres dans la file et au rapport; une cible non fixée n'est pas calculée.

Les incidents **détectés par la supervision** n'attendent pas qu'on les signale : chaque alerte
d'Alertmanager (gravité P1 à P4 de la règle) entre d'elle-même au **registre des incidents** de la
plateforme, en ajout seul, avec son déclenchement et son rétablissement; l'écran « Incidents
d'exploitation » en donne la rubrique « incidents significatifs » du rapport mensuel et les délais de
rétablissement P1/P2 (ADR-0100). Le registre ne remplace pas la billetterie : il n'attribue pas de
numéro de référence à l'organisme et ne suit pas la prise en charge : c'est la billetterie qui le fait, une alerte
P1 ou P2 y ouvrant d'elle-même une demande, dont la résolution de l'alerte est notée (ADR-0105).

---

## 2. Rôles du service

| Fonction | Responsabilité |
|---|---|
| Agent de soutien (niveau 1) | Réception, qualification, réponse aux questions d'utilisation |
| Analyste de soutien technique (niveau 2) | Diagnostic, accès de soutien, contournement |
| Équipe produit (niveau 3) | Correctif, note de version |
| Exploitation (astreinte) | Incidents d'infrastructure, rétablissement, relève (`08` § 8.4) |
| Responsable de la sécurité (RSI-F) | Incidents de sécurité et de confidentialité (§ 4) |
| Gestionnaire de service | Communication avec l'organisme, rapports, contestation des priorités |
| Directeur du service de soutien technique | Contestation du niveau de priorité (Contrat 10.19.01) |

Les personnes, effectifs et coordonnées sont à fixer (Q-14.3).

---

## 3. Matrice d'escalade (14.3)

Fonctions seulement : la matrice nominative (noms, téléphones, adresses) est à remplir avant le dépôt
(Q-14.3). Le délai de déclenchement de chaque palier est **exprimé par rapport aux délais du
Contrat**, sans délai nouveau.

| Palier | Déclencheur | Fonction sollicitée (SOUMISSIONNAIRE) | Interlocuteur de l'organisme |
|---|---|---|---|
| 1 | Toute demande de niveau 1 ou 2 | Analyste de soutien technique et exploitation d'astreinte | Demandeur, pilote de la solution |
| 2 | Délai de réponse du Contrat menacé ou dépassé; perte de données suspectée | Gestionnaire de service et responsable de l'exploitation | Pilote de la solution, responsable TI de l'établissement |
| 3 | Délai de résolution du Contrat menacé; relève régionale envisagée (`08` § 8.4) | Direction des opérations du SOUMISSIONNAIRE | Direction TI de l'organisme |
| 4 | Événement de sécurité touchant des renseignements personnels ou de santé | RSI-F, en parallèle des paliers 1 à 3 | Signalement immédiat à l'organisme (§ 4); l'organisme désigne son interlocuteur |
| 5 | Interruption menaçant de durer (Contrat 13.02 d) : interruption des opérations du fournisseur de cinq jours consécutifs) | Dirigeant du SOUMISSIONNAIRE | Représentant de l'organisme au Contrat |

---

## 4. Incidents de sécurité et de confidentialité (14.5)

### 4.1 Ce que la plateforme fait déjà

| Étape (Contrat 10.23.05) | Mécanisme réalisé | Preuve |
|---|---|---|
| Détecter (a) | Détection sous seuils paramétrés sur des traces existantes : accès refusés répétés, verrouillage de compte, trames d'un appareil inconnu (`RegleDeDetection`) | `DetecterLesEvenementsDeSecurite`, `SeuilsDeDetection` |
| Qualifier | Une personne ouvre un événement à partir d'une détection, ou l'écarte avec un motif (`DecisionDeQualification`) | `QualifierLesDetections` |
| Consigner (a i-iii) | Registre en ajout seul : mesures prises, comptes rendus, preuves conservées | `TenirLeRegistreDeSecurite` (`consignerUneMesure`, `rendreCompte`, `consignerUnePreuve`) |
| Signaler (b) | Signalement aux six rubriques du Contrat (renseignements visés, circonstances et cause, date ou période, prise de connaissance, personnes concernées, mesures); délai depuis l'ouverture mesuré; étape « à signaler » visible tant qu'il n'est pas fait (`EtapeDeLEvenement`) | `RubriquesDuSignalement`, `signaler`, `completer` |
| Rapport post-événement (c) | Rapport produit et figé | `RapportPostEvenement`, `rapporter` |
| Écrans | Établissement : `/evenements-de-securite`; exploitation : `/exploitation/evenements-de-securite` | Guide du formateur |

**Ce que la plateforme ne fait pas** : elle n'**envoie** pas le signalement (le contenu est
consigné, sa transmission est humaine — journal de réalisation, item 14).

### 4.2 Processus proposé

1. **Toute personne** (soutien, exploitation, équipe produit, tiers) qui soupçonne un événement le
   transmet au point de contact de sécurité (§ 4.3).
2. Le RSI-F (ou son suppléant) ouvre l'événement au registre de l'établissement visé et le qualifie.
3. **Signalement immédiat à l'organisme** (Contrat 10.23.05 b), avec les rubriques connues, puis
   compléments au fur et à mesure, par le canal sécurisé convenu (Q-14.5b).
4. Mesures de confinement et d'atténuation, consignées; preuves préservées.
5. Comptes rendus à l'organisme sur l'application et l'efficacité des mesures (10.23.05 a ii).
6. Rapport post-événement, puis actions correctives suivies (changement, correctif, règle de
   détection).
7. Avis aux personnes concernées et à la Commission d'accès à l'information : **décision de
   l'organisme**, responsable des renseignements; le SOUMISSIONNAIRE lui fournit les éléments du
   registre.

### 4.3 Points de contact

| Point de contact | Disponibilité | Coordonnées |
|---|---|---|
| Sécurité du SOUMISSIONNAIRE | 24/7 (exigence 14.5) | *à fixer* (Q-14.5a) |
| Suppléant | 24/7 | *à fixer* |
| Destinataire chez l'organisme | Selon l'organisme | *à fixer par l'organisme* (Q-14.5b) |

---

## 5. Maintien en condition opérationnelle (14.6)

| Rubrique (14.6) | Mécanisme | Preuve ou état |
|---|---|---|
| Mises à jour majeures et mineures | Processus de changement : classes, portes automatisées, note de version publiée avant la date d'effet, acceptation des changements majeurs | [05](05_processus_de_changement.md); ADR-0038 |
| Correctifs fonctionnels et de sécurité | Chemin standard ou accéléré | [05](05_processus_de_changement.md) § 4 |
| Maintien des versions supportées | Veille des éditeurs, inventaire et préavis | [10](10_gouvernance_raci_tiers_et_composantes.md) § 5; Dependabot |
| Maintenance des bases de données | Migrations Liquibase versionnées, appliquées au démarrage, vérifiées par somme de contrôle; `ddl-auto: validate` | `db.changelog-master.yaml`, `application.yml` |
| Maintenance des interfaces fournies | Essais de contrat par adaptateur (assistant, guide, fédération) | `ContratDAssistantTest`, `ContratDuGuideTest`; interfaces HL7 à venir |
| Renouvellement des composantes d'infrastructure | Réalisé par Microsoft (Azure, ADR-0133) sous la responsabilité du SOUMISSIONNAIRE | Partage décrit ([`02_architecture/15`](../02_architecture/15_hebergement_de_production_azure.md) § 6); confirmation par les conditions de l'abonnement ⛔ |
| Gestion de la capacité | Plan et essai JMeter; seuils SLO en CSV | `10_sla_sli_slo_essais_de_charge.md`, `telesoin/performance/` — aucun essai sur l'hébergement cible |
| Sauvegardes et restaurations | § 5.1 | Cible Azure (`15` § 5), mécanisme éprouvé en bac à sable (ADR-0107); aucun essai sur Azure |
| Correction des vulnérabilités | Politique, délais, mesure compensatoire, registre | [03](03_gestion_des_vulnerabilites_et_correctifs.md), [04](04_registre_des_correctifs.md) |

**Engagement (à signer — [dossier](24_dossier_a_signer.md), S-07)** : ces activités sont fournies sans frais additionnels autres que ceux
indiqués au bordereau de prix (14.6).

### 5.1 Continuité et sauvegarde — ce qui existe

| Sujet | Dans le dépôt | Reste (hébergeur) |
|---|---|---|
| Sauvegarde | Script de vidage quotidien vérifié (décompression complète, taille minimale) et chiffré AES-256 si une clé est fournie, rétention 30 jours; restauration documentée (`docs/deploiement/01-ovh-vps.md` §§ 14, 14.1) — **pour une pile sur un serveur unique** | Sauvegardes automatiques, chiffrées, isolées et immuables au Canada; RPO de 1 h exigé (17.2) : non tenu par un vidage quotidien |
| Restauration éprouvée | Aucun résultat consigné | Essais documentés à fréquence convenue (17.4) |
| Retour arrière d'une version | Vidage avant mise à jour, étiquettes d'image (`01-ovh-vps.md` § 15) | — |
| Relève | Cible proposée deux régions (`08` §§ 8.3-8.4) | RTO 4 h (17.3), disponibilité 99,9 % (17.1) |
| Surveillance | Sondes Actuator; script de santé (`01-ovh-vps.md` § 16) | Lot TI 13 |

Les critères 17.1 à 17.5 restent 🏗️ : ils dépendent de l'hébergement réel.

---

## 6. Politique de préavis des travaux planifiés (14.8)

| Travail planifié touchant | Préavis à l'organisme | Source |
|---|---|---|
| L'environnement de Test/Formation | **Au moins 20 jours ouvrables** | Devis 14.8 |
| Les environnements de Production | **Au moins 30 jours ouvrables** | Devis 14.8 |

- Le préavis indique la date, la durée prévue, les services touchés, l'effet attendu sur les
  utilisateurs et le plan de retour en arrière ([05](05_processus_de_changement.md) § 3).
- Un déploiement applicatif sans interruption est annoncé par la note de version publiée avant la
  date d'effet (ADR-0038).
- Cette politique **remplace le préavis de 10 jours ouvrables** du document
  `02_architecture/08_disponibilite_continuite_slo.md` § 8.5, à corriger en conséquence (Q-14.8).
- Deux points restent à trancher par l'organisme : l'articulation avec le préavis de 7 jours civils
  de 17.1 et le cas des correctifs de sécurité urgents (question existante **QR-32**).

---

## 7. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-14.1 | Ligne sans frais, adresse et portail de soutien; outil de billetterie de l'organisme, s'il en impose un (sinon, la billetterie de Télésoin, ADR-0105) | Soumissionnaire |
| Q-14.2 | Heures de soutien technique applicables au Contrat et organisation de l'astreinte des niveaux 1 et 2 | Organisme (heures), soumissionnaire (astreinte) |
| Q-14.3 | Matrice d'escalade nominative : noms, suppléants, coordonnées, du côté du soumissionnaire et de l'organisme | Soumissionnaire et organisme |
| Q-14.5a | Point de contact de sécurité 24/7 et son suppléant | Soumissionnaire |
| Q-14.5b | Destinataire et canal sécurisé du signalement chez l'organisme; modalités de notification convenues | Organisme |
| Q-14.8 | Corriger `08` § 8.5 (préavis 10 jours → 20/30 jours ouvrables); articulation avec 17.1 et les correctifs urgents (QR-32) | Soumissionnaire, organisme |

# Réponses de l'organisme — Addenda no 3 (11 décembre 2026)

> Sources : [`addenda/ADD 3.md`](../../addenda/ADD%203.md), converti de `ADD 3.pdf`, et
> [`addenda/Devis, conformité et bordereau de prix ADD3.md`](../../addenda/Devis,%20conformit%C3%A9%20et%20bordereau%20de%20prix%20ADD3.md),
> converti du classeur ADD3. **Le PDF et le classeur font foi.** L'addenda répond à 27 questions et **modifie le
> devis** : un critère est ajouté (17.6), quatre sont réécrits (14.8, 17.1, 19.9, 19.10), et la preuve de 22.3 change.
> Il **prévaut sur les documents d'appel d'offres** en cas de contradiction.
>
> ⚠️ **Date et classeur remplacés par l'[addenda no 4](reponses_addenda_4.md)** : dépôt le **21 décembre 2026 à 14 h**,
> dans le classeur **ADD4**.
>
> À la date de cet addenda, le dépôt restait fixé au 16 décembre 2026 à 14 h, avec ouverture publique au 287, rue Pierre-Saindon, Rimouski.
> Une plainte sur l'addenda se dépose au plus tard le **14 décembre 2026**.
>
> **Provenance.** Les questions **Q9 à Q24 sont les seize de notre lettre du 7 décembre**
> ([`questions_sans_reponse_apres_addenda_2.md`](questions_sans_reponse_apres_addenda_2.md)), dans le même ordre :
> Q9 = notre 1 (QM-13) … Q24 = notre 16. **Toutes ont reçu une réponse.** Les autres viennent d'autres
> soumissionnaires.

**Légende de l'effet.** ✅ confirme la solution telle qu'elle est · 📄 documentation ou soumission seulement ·
🛠️ écart à combler par une story · ⚠️ risque pour la soumission · ➖ retire du périmètre.

## 1. Amendements au devis (classeur ADD3)

Seule la grille **Conformité TI** change; la grille fonctionnelle et les bordereaux sont inchangés (comparaison du
classeur ADD1 et du classeur ADD3, cellule par cellule).

| Critère | Avant (ADD1) | Après (ADD3) | Effet |
|---|---|---|---|
| **17.6** (ajouté) | — | Relevé **automatique, au moins une fois par 24 h**, de tous les horaires de rendez-vous en vigueur et planifiés (affectations, dates, heures, **adresse des clients**, tâches), par API, logiciel client chez l'organisme ou mécanisme équivalent; format **structuré, documenté, exploitable sans la solution**; stockage dans un environnement **contrôlé par l'organisme**, **sans intervention manuelle**; documentation et composants fournis **sans frais** pendant le contrat. Preuve : documentation. | 🛠️ **Absent.** Aucun relevé des horaires : les clients externes OAuth n'ont que les portées d'échange avec les partenaires. **US-622.** |
| **17.1** | Disponibilité **99,9 %** par mois, 24/7. | Disponibilité **99 %** par mois, 24/7. | 📄 Exigence allégée (≈ 7 h 18 admises par mois au lieu de ≈ 44 min). L'architecture visée la dépasse; réécrire l'engagement à 99 %. |
| **14.8** | Préavis de 20 jours ouvrables (Test/Formation) et 30 (Production). | Préavis d'**au moins 5 jours** avant une mise à jour touchant la production. | 📄 Allégé. Réécrire la politique (`08 §8.5`) à 5 jours. Q26 : les appels de service et demandes de l'organisme en sont exclus, sauf situation critique ou incident de sécurité. |
| **19.9** | Index patient maître **et** index locaux : rechercher, créer ou rapprocher; A28, A31, A04, A08, A24, A40, A47, A37. | Index maître **ou** index locaux : **rechercher**; recevoir modifications démographiques, créations, fusions et annulations; **A01, A02, A03, A04, A08, A21, A22, A24, A28, A31, A37, A40, A47**. | ✅ Tous traités (2026-12-11) : A01, A02, A03, A04, A08, A21, A22, A24, A28, A31, A37, A40, A47, et les annulations A11, A12, A13, A52, A53. **US-621**, ADR-0232. |
| **19.10** | DCI/DPE : échanger les données cliniques autorisées **et** appel contextuel sans nouvelle authentification. | DCI/DPE : échanger les données cliniques autorisées. | ✅ ➖ Appel contextuel retiré (Q5). DPE visé : **Purkinje**, pour les deux lots. |
| **22.3** | Preuve : « Plan · Tarification au bordereau de prix ». | Même texte, marqué ADD3. | 📄 Q2 : aucune ligne distincte; frais **inclus au prix de la solution**. |

## 2. Ce qui change la soumission

| ADD3 | Réponse (résumé fidèle) | Nos questions | Effet |
|---|---|---|---|
| Q4 | Un engagement avec échéancier **ne remplace pas** la preuve de conformité. Au dépôt : démonstrations, références documentaires ou preuves techniques. Pour les interfaces propres à l'environnement de l'établissement : preuves documentaires et techniques **avec un plan de réalisation détaillé**. Tout doit être opérationnel au **31 mars 2027**. | — | ⚠️ Chaque critère déclaré « Oui » doit avoir sa preuve au dépôt. Les 🟡 restants doivent être démontrables sur l'environnement de démonstration OVH, ou documentés avec un plan. |
| Q11, Q12 | Le fonctionnement d'une interface peut être démontré **de manière simulée**. | 3, 4 (QR-24, QR-27) | ✅ **Lève le principal frein de 2.6, 3.1, 5.4, 8.4, 11.3** : le banc VINA HL7 et les doubles éprouvés suffisent pour la preuve. 3.1, 5.4 et 19.10 passent ✅. |
| Q25 | Démonstration dans **notre propre environnement d'essai**, messages simulés; **aucun message de test fourni**; profil **HL7 v2.5**. | 4 (QR-24) | ✅ La solution émet déjà en v2.5 (MSH-12). |
| Q8, Q22 | Les démonstrations ont lieu **avant l'adjudication**, **à distance**, sur un environnement fonctionnel **fourni par le soumissionnaire**; modalités à la convocation. | 14 | ✅ L'environnement de démonstration OVH (https://telesoin.vinaitsolution.com) et les vidéos des e2e en tiennent lieu. Le garder disponible et stable dès le dépôt. |
| Q20 | Au dépôt et à la démonstration, l'application mobile n'a **pas** à être publiée : une version de démonstration ou une simulation suffit. Distribution en production fixée à l'implantation. | 12 | ✅ Build de démonstration et vidéos Maestro. |
| Q3 | Solution non certifiée **TGV** admissible au dépôt avec l'annexe 7.00 (mesures et échéancier), mais la certification est **obligatoire à l'adjudication** et maintenue tout le contrat. | QR-28 | ⚠️ Confirme l'addenda no 2 (Q19). L'annexe 7.00 doit décrire une démarche crédible et rapide. |
| Q16 | Les comptes des partenaires externes **ne comptent pas** dans les licences. Espace collaboratif **sans frais de licence supplémentaires**. Comptes **gérés dans la solution**, hors service institutionnel d'identité; **authentification multifacteur obligatoire**. | 8 (QR-33) | ✅ Comptes de partenaires gérés dans la solution (`CompteDePartenaire`). ✅ Second facteur **imposé à tout compte de partenaire** depuis **US-624** (ADR-0234) : plus de réglage par type pour l'écarter, enrôlement guidé et incontournable à la première connexion; 8.3 rétabli ✅. 📄 Prix : comptes partenaires hors licences. |
| Q17 | L'authentification forte suffit pour signer. Si un service de signature avec certificat ou tiers est requis, il est **inclus dans le prix des licences**. | 9 | ✅ 📄 VinaSign (notre produit) inclus aux licences, sans ligne distincte. |
| Q18 | Messagerie et partage documentaire avec les partenaires **inclus** au prix des licences; tout frais d'accès des partenaires est à leur charge. Pour les services tiers facturés à l'usage, **préciser les volumes inclus et les tarifs de dépassement**. | 10 | 📄 Prix : joindre une note des volumes inclus (SMS, notifications mobiles, cartographie et calcul de trajets, visioconférence) et des tarifs de dépassement. |
| Q23 | La reprise des dossiers actifs fait partie de l'**implantation** : son coût est inclus au montant soumis pour l'implantation. | 15 | 📄 Prix : intégrer la reprise (≈ 6 000 dossiers Gaspésie, ≈ 6 600 Bas-Saint-Laurent, addenda no 2 Q3) aux heures d'implantation (item 1). |
| Q2 | Aucune ligne au bordereau pour 22.3 : frais inclus au prix de la solution. | — | 📄 |
| Q26, Q27 | 14.8 n'inclut pas les appels de service ni les demandes de l'organisme, sauf situation critique ou incident de sécurité. Les modifications demandées sont approuvées au préalable et inscrites au calendrier de mise à jour. Les conditions générales du fournisseur ne sont **pas** reprises : 17.1 et 14.8 sont réécrits (voir § 1). | — | 📄 Politique de changement (`05_processus_de_changement.md`) et engagement de disponibilité à réécrire. |
| Q7 | Couverture **24/7 par sous-traitance** d'infogérance acceptée. Un Événement de Sécurité se signale **immédiatement** (Contrat 10.23.05). | — | 📄 Plan de soutien (`12_soutien_incidents_et_mco.md`) : nommer le sous-traitant 24/7 et le signalement immédiat. |
| Q6 | L'autorisation écrite préalable (Contrat 10.26.01) ne vise **pas** les outils d'aide au développement du fournisseur **sans accès aux données** de l'établissement. | — | ✅ Nos outils d'aide au développement n'ont accès à aucune donnée de l'établissement; aucune autorisation requise. Le dire dans la déclaration de l'IA (`15_declaration_de_l_intelligence_artificielle.md`). |
| Q24 | Pas de date : l'adjudication suit l'analyse d'admissibilité et de conformité. | 16 | ➖ |

## 3. Précisions de portée sur les critères

| ADD3 | Critère | Réponse (résumé fidèle) | Nos questions | Effet |
|---|---|---|---|---|
| Q1 | 4.2 | Les gabarits PI, PII, PTI et PSI seront **fournis au fournisseur retenu à l'implantation**; la solution doit permettre leur configuration. | — | ✅ Plans configurables par type (ADR-0030, ADR-0056); gabarits saisis à l'implantation. |
| Q5 | 19.10 | DPE **Purkinje** pour les deux lots; appel contextuel **non requis**. | — | ✅ ➖ |
| Q9 | 1.3, 12.1, 19.8 | Codes d'installation, de RLS et de territoire de CLSC **fournis après l'adjudication**, à l'implantation. | 1 (QM-13) | ✅ Référentiels administrés par l'établissement; codes externes portés par les valeurs. |
| Q10 | 1.2 | Les **nomenclatures provinciales**, notamment celles du **cadre normatif I-CLSC**, doivent être respectées. Rôles, motifs, types de services et paramètres : **propres à chaque établissement**. Référentiels précisés à l'implantation. | 2 (QM-32) | ✅ Confirme l'addenda no 1 (Q39) : aucun paramétrage commun entre établissements. Les valeurs I-CLSC portent leur code externe. |
| Q13 | 1.3, 2.1, 5.10, 18.8 | L'accès respecte les rôles et droits autorisés; le territoire **peut** entrer dans les règles d'accès, **sans limiter systématiquement** les intervenants à leur RLS. | 5 (QR-06) | ✅ Portée par territoire réglable, éteinte par défaut (US-600, ADR-0197) : exactement ce qui est demandé. |
| Q14 | 6.6 | La position de l'intervenant **pendant ses déplacements n'est pas exigée**. Conserver la séquence réelle des visites, les heures de début et de fin et les motifs d'écart à la route planifiée. | 6 | ✅ La route exécutée conserve l'ordre, les heures et les motifs. La seule position relevée l'est **une fois**, à la confirmation sur place (mécanisme de 7.6, ADR-0103, activable par l'établissement), jamais en continu. |
| Q15 | 3.8 | Export complet **en PDF**, notamment pour les archives; données structurées et pièces jointes récupérables. | 7 (QR-33) | ✅ Export du dossier en PDF (`DossierEnPdf`), JSON, FHIR R4 et paquet ZIP avec les pièces jointes (ADR-0089). PDF/A et FHIR non exigés. |
| Q19 | 2.6, 11.x | La solution distingue le **mode de réalisation** de chaque intervention **selon le cadre normatif** (p. ex. présentiel ou visioconférence) pour que les **statistiques** reflètent la réalité. Outil de visioconférence intégré **non exigé**. | 11 | 🛠️ Le fait I-CLSC ne porte que « directe » ou « indirecte ». **US-623** : mode de réalisation consigné au service rendu, codé selon la nomenclature I-CLSC, transmis et visible aux rapports. 2.6 reste 🟡. |
| Q21 | 6.8, 23.2, 23.6, 23.7, 23.8 | Téléphones **et** tablettes, **Android et iOS**, **y compris les appareils personnels** des intervenants. Gestion par **Microsoft Intune**; distribution par **Managed Google Play** et **Apple Business Manager**. | 13 | ✅ Lève le ⛔ « MDM retenu » de 23.8; la configuration gérée Intune existe (US-514). 🛠️ ⚠️ Sur un **appareil personnel**, Intune protège l'application par ses **politiques de protection d'application** (sans inscription de l'appareil), qui exigent l'**Intune App SDK** dans l'application : **US-625**. Démonstration sur tablettes réelles à prévoir (23.6). |

## 4. Nos seize questions du 7 décembre

| # | Sujet | ADD3 | Réponse en une ligne |
|---|---|---|---|
| 1 | Codes externes des établissements | Q9 | Fournis après l'adjudication. |
| 2 | Gabarits provinciaux de rôles et de listes | Q10 | Nomenclatures I-CLSC à respecter; le reste propre à chaque établissement. |
| 3 | Critères dépendant des systèmes de l'établissement | Q11 | Démonstration simulée recevable. |
| 4 | Spécifications I-CLSC et environnement Mirth | Q12, Q25 | Démonstration simulée; aucun message fourni; HL7 v2.5. |
| 5 | Accès selon le territoire | Q13 | Possible, non systématique. |
| 6 | Route exécutée | Q14 | Pas de position en déplacement; séquence, heures, motifs. |
| 7 | Format d'archivage | Q15 | PDF, plus données structurées et pièces jointes. |
| 8 | Comptes des partenaires | Q16 | Hors licences, gérés dans la solution, MFA obligatoire. |
| 9 | Signature avec certificat | Q17 | Authentification forte acceptée; service tiers inclus aux licences. |
| 10 | Services tiers à l'usage | Q18 | Préciser volumes inclus et tarifs de dépassement. |
| 11 | Téléconsultation | Q19 | Pas d'outil intégré exigé; distinguer le mode dans les statistiques. |
| 12 | Distribution de l'application mobile | Q20 | Version de démonstration suffit; distribution fixée à l'implantation. |
| 13 | Appareils des intervenants | Q21 | Android et iOS, téléphones et tablettes, appareils personnels; Intune. |
| 14 | Forme des preuves de démonstration | Q22 | Démonstration à distance avant l'adjudication, sur notre environnement. |
| 15 | Reprise des données au bordereau | Q23 | Incluse au montant d'implantation. |
| 16 | Date d'adjudication | Q24 | Non fixée. |

## 5. Stories à ouvrir

| Story | Écart | Critère | ADD3 | Proposition |
|---|---|---|---|---|
| **US-621** | Messages ADT A02, A21, A22 | 19.9 | devis ADD3 | A02 (transfert) : mise à jour de l'unité ou du lieu de séjour, incidence sur la prestation comme une admission (5.4). A21 (départ en congé temporaire) et A22 (retour de congé) : situation « en congé temporaire » ouverte puis fermée, services suspendus puis repris selon la règle de 5.4 (ADR-0157); annulations A52/A53 si le profil v2.5 les porte. BDD et essais contre le banc VINA HL7. |
| **US-622** | Relevé quotidien des horaires | 17.6 | amendement | Portée OAuth `telesoin.horaires.relever` et point d'entrée de relevé (fenêtre en vigueur et planifiée : affectations, dates, heures, adresse de l'usager, tâches), cloisonné par établissement et journalisé. Format JSON documenté (schéma publié) et CSV lisible sans la solution. **Client de relevé** fourni (conteneur ou tâche planifiée) qui écrit chaque jour dans un dossier que l'organisme contrôle, sans intervention. Documentation d'installation et de maintien. **✅ Fait le 2026-12-11** ([ADR-0231](../05_gouvernance/adr/ADR-0231-releve-quotidien-des-horaires.md), guide [26](../05_gouvernance/26_releve_quotidien_des_horaires.md)) : `GET /api/externe/v1/releve/horaires` (JSON 1.0, schéma publié, CSV), client `telesoin/outils/releve-des-horaires/` (conteneur, rattrapage à 24 h, JSON + CSV + HTML hors ligne, historique, supervision); 17.6 passe ✅. |
| **US-623** | Mode de réalisation des interventions | 2.6, 11.x | Q19 | Référentiel « mode de réalisation » (présentiel à domicile, visioconférence, téléphone…, codes du cadre normatif I-CLSC portés par les valeurs), consigné au service rendu (web et mobile, hors ligne compris), transmis dans le fait I-CLSC et disponible aux extractions et tableaux de bord. |
| **US-624** | Second facteur obligatoire des partenaires | 8.2, 8.3 | Q16 | Tout compte de partenaire exige un second facteur à la connexion; le réglage par type ne peut plus l'écarter. Enrôlement guidé à la première connexion. |
| **US-625** | Protection d'application Intune sur appareil personnel | 23.7, 23.8 | Q21 | Intégrer l'Intune App SDK (iOS et Android) à l'application mobile : politiques de protection d'application sans inscription de l'appareil (chiffrement, copier-coller, effacement sélectif). Essai réel dépendant du locataire Intune de l'organisme ⛔; le reste se réalise et se documente. |

## 6. Préparation du dépôt (21 décembre 2026, 14 h — addenda no 4)

**Documents à mettre à jour avant le dépôt**

| Document | Changement | Source |
|---|---|---|
| Grille de conformité (classeur ADD4) | Remplir le **classeur ADD4**, pas l'ADD1 ni l'ADD3 : il porte 17.6, les libellés modifiés et le total corrigé du lot 1 ([addenda no 4](reponses_addenda_4.md)). Pour chaque « Oui », la preuve au dépôt (Q4). | § 1 |
| [`10_exigences_du_devis.md`](../01_analyse/10_exigences_du_devis.md) | Fait le 2026-12-11 : 14.8, 17.1, 17.6, 19.9, 19.10, 22.3, 2.6, 3.1, 5.4, 8.3. | § 1, § 3 |
| [`05_processus_de_changement.md`](../05_gouvernance/05_processus_de_changement.md) et `08 §8.5` | Préavis de 5 jours avant une mise à jour de production; exclusions de Q26. | 14.8 |
| Engagement de disponibilité ([`24_dossier_a_signer.md`](../05_gouvernance/24_dossier_a_signer.md)) | 99 % par mois, 24/7. | 17.1 |
| [`12_soutien_incidents_et_mco.md`](../05_gouvernance/12_soutien_incidents_et_mco.md) | Couverture 24/7 sous-traitée nommée; signalement **immédiat** des Événements de Sécurité. | Q7 |
| [`15_declaration_de_l_intelligence_artificielle.md`](../05_gouvernance/15_declaration_de_l_intelligence_artificielle.md) | Outils d'aide au développement hors du champ de 10.26.01 (aucune donnée de l'établissement). | Q6 |
| [`11_plan_d_implantation_et_de_migration.md`](../05_gouvernance/11_plan_d_implantation_et_de_migration.md) | Reprise des dossiers actifs dans l'implantation; gabarits PI/PII/PTI/PSI, codes et référentiels reçus à l'implantation; Purkinje; Intune, Managed Google Play, Apple Business Manager. | Q1, Q5, Q9, Q10, Q21, Q23 |
| Annexe 7.00 | Démarche et échéancier de certification **TGV**, obtenue au plus tard à l'adjudication. | Q3 |
| Note de prix (bordereaux lots 1 et 2) | Licences : comptes partenaires exclus; signature, messagerie et partage avec les partenaires inclus; relevé 17.6 sans frais; 22.3 inclus. Item 1 : reprise des données comprise. **Volumes inclus et tarifs de dépassement** des services à l'usage (SMS, notifications, cartographie, visioconférence le cas échéant). | Q2, Q16, Q17, Q18, Q23, 17.6 |

**Démonstrations (avant l'adjudication, à distance, sur notre environnement)**

- Garder l'environnement OVH stable et disponible dès le dépôt; aucune campagne de mise à jour pendant la période
  de convocation sans préavis interne.
- Démonstrations simulées des interfaces : I-CLSC (2.6, 19.8), index patient (3.1, 19.9), situations ADT (5.4),
  DPE (19.10) au moyen du banc VINA HL7, profil v2.5.
- Application mobile : build de démonstration sur téléphone **et tablette**, Android et iOS (Q20, Q21).
- Vidéos des e2e filmés comme preuves jointes au dépôt.

**Calendrier interne**

| Date | Étape |
|---|---|
| 12 décembre | Stories US-621 à US-624 lancées (US-625 : réalisation et documentation, essai réel à l'implantation). |
| 14 décembre | Date limite de plainte sur l'addenda no 3 (aucune plainte envisagée). |
| 18 décembre | Grille ADD4 remplie, preuves jointes, note de prix, documents mis à jour; relecture. |
| 19 décembre | Date limite de plainte sur l'addenda no 4. |
| 21 décembre, 14 h | Dépôt. |

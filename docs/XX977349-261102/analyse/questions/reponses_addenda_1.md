# Réponses de l'organisme — Addenda no 1 (30 novembre 2026)

> Source : [`addenda/ADD 1.md`](../../addenda/ADD%201.md), converti de `ADD 1.pdf`, qui fait foi.
> L'addenda répond à 40 questions et modifie la Régie, le Contrat et le Bordereau du lot 2. Un
> second addenda répondra aux questions restées sans réponse. **Le dépôt reste fixé au
> 16 décembre 2026 à 14 h**; une plainte sur l'addenda se dépose au plus tard le **1er décembre 2026**.
>
> Les questions 1 à 39 sont les nôtres : 4 tirées de [questions_essentielles_reformulees.md](questions_essentielles_reformulees.md)
> (§ 5) et 35 de [questions_metier_complementaires.md](questions_metier_complementaires.md) (QM-xx).
> La question 40 vient d'un autre soumissionnaire. L'effet sur la solution est analysé dans
> [11_analyse_addenda_1.md](../01_analyse/11_analyse_addenda_1.md).

**Légende de l'effet.** ✅ confirme la solution telle qu'elle est · 📄 documentation ou soumission
seulement · 🛠️ écart à combler par une story · ➖ retire du périmètre.

## Volet contractuel

| ADD1 | Notre question | Réponse (résumé fidèle) | Effet |
|---|---|---|---|
| Q1 | Reformulée § 5-2 | Chaque lot est distinct : on peut soumissionner pour un seul lot, l'autre ou les deux. | 📄 |
| Q2 | Reformulée § 5-3 | Clause 10.26.01 corrigée : le FOURNISSEUR qui veut utiliser des systèmes, outils ou services d'IA, y compris infonuagiques intégrant de telles fonctions, doit obtenir l'**autorisation écrite** de l'organisme **avant** leur utilisation. | ✅ 📄 (hypothèse H-08 levée) |
| Q3 | QM-30 | Aucun ajout d'établissement en cours de contrat. Clause 16.00 remplacée : le Contrat s'applique **exclusivement** à l'organisme, au fournisseur et au lot adjugé. | 📄 ➖ |
| Q4 | QM-34 | Le retrait de fonctionnalité visé par 13.03 d) est une perte **non demandée** par l'organisme. Une désactivation demandée par l'établissement n'en est pas une. | ✅ |

## Critères technologiques

| ADD1 | Notre question | Réponse (résumé fidèle) | Effet |
|---|---|---|---|
| Q5 | Reformulée § 5-4 | Sans certification TGV au dépôt : remplir l'**annexe 7.00** du Formulaire de soumission avec mesures, échéancier et date prévue. Certification exigée pendant tout le contrat, renouvellements compris; **preuve à remettre au début du contrat**. | 📄 |
| Q6 | QM-11 (variante) | Interopérabilité avec **I-CLSC** pour les données statistiques. Mode privilégié : **transmission directe vers l'engin d'intégration Mirth Connect**; à défaut, **transmission par fichier**. Messages directs au standard **HL7 v2.x**. | ✅ US-554 (ADR-0170) : MLLP vers l'engin Mirth, repli par fichier de lot HL7; profil HL7 d'hypothèse réglable (⛔ profil réel d'I-CLSC et point MLLP de l'organisme, QR-24) |
| Q7 | QM-11 | Même réponse que Q6; les messages échangés sont conformes à **HL7 v2.x**. | ✅ US-554 (ADR-0170) : HL7 v2.5 par défaut (DFT^P03 d'hypothèse), version et type réglables |
| Q8 | QM-16 | Une signature avec **certificat n'est pas exigée** systématiquement. Une **authentification forte suffit** si elle assure l'identification du signataire, l'intégrité du contenu signé, l'horodatage et la traçabilité au journal d'audit. | ✅ (point ambigu 4.8 levé) |
| Q9 | QM-24 | **Lot 1 Gaspésie** : IPO et ses 9 IPL (4 hôpitaux, 4 CLSC, 1 CR); fusions faites dans les IPL par Clinibase et I-CLSC. **Lot 2 Bas-Saint-Laurent** : IPMR; fusions dans les IPL (Medipatient ou index local), l'IPMR traitant des exceptions. Dans les deux cas, messages **HL7 par le Mirth régional**, portant **tous les identifiants** de tous les index (IPO et IPL). | ✅ 📄 (PID-3 multiple déjà lu) |
| Q10 | QM-35 | Le **courriel institutionnel** est privilégié pour sa fiabilité. | ✅ 📄 |
| Q11 | QM-38 | La fédération avec le service institutionnel d'identité est exigée (18.1, 18.12), mais **pas dès la création du tenant** : moment et modalités fixés à l'implantation. | ✅ |

## Critères cliniques

| ADD1 | Notre question | Réponse (résumé fidèle) | Effet |
|---|---|---|---|
| Q12 | QM-01 | Clientèles et programmes-services du **cadre normatif I-CLSC du SAD** : SAPA, DP, DI-TSA, santé physique, soins palliatifs, santé mentale, services généraux. Plus les **services d'aide** dispensés à l'interne (**ASSS**) ou par des prestataires externes (**AAD**, anciennement CES; **EÉSAD**; **RPA**; autres fournisseurs autorisés). | ✅ US-564 (ADR-0169) |
| Q13 | QM-05 | L'**OEMC** et le calcul des **profils ISO-SMAF** restent saisis dans le **RSIPA**. La solution doit **récupérer les informations pertinentes du RSIPA à partir d'un fichier CSV**, pour éviter la double saisie. | ✅ US-557 (ADR-0177) : écran « Évaluations du RSIPA » (`/imports-rsipa`) — un export CSV du RSIPA s'essaie à blanc (chaque ligne : à verser, déjà versée, ambiguë ou rejetée, avec son motif), les lignes ambiguës se tranchent parmi leurs candidats, puis le versement porte au dossier, en ajout seul, le jour de l'OEMC, le profil ISO-SMAF, le score SMAF et les précisions exportées, **sans rien recalculer**, avec leur provenance (RSIPA, fichier, ligne, version du format, auteur, instant); appariement par NAM ou identifiant RSIPA, jamais par le nom; ré-import sans effet. Format paramétrable par l'établissement (encodage, séparateur, jours, colonnes), gabarit d'hypothèse livré ⛔ à confirmer sur un export réel du RSIPA. Carte « Évaluations du RSIPA » de la fiche; le profil, le score et le jour préremplissent les formulaires (sources `RSIPA.*`). |
| Q14 | QM-28 | La **télésurveillance et les objets connectés ne font pas partie du périmètre actuel**. | ➖ US-565 |
| Q15 | QM-02 | Oui, les usagers en RI-RTF ou en RPA sont suivis par la solution. Le **milieu de vie** est idéalement indiqué au dossier et **considéré dans la planification, notamment comme lieu d'intervention**. Le personnel du milieu, autorisé comme partenaire, a un accès sécurisé limité au nécessaire. | ✅ US-558 (ADR-0172) : milieu de vie au dossier (liste de l'établissement : domicile, RPA, RI, RTF, CHSLD, autre), déclaré depuis un jour et historisé, relié à une ressource du répertoire des partenaires; la planification en tire le lieu d'intervention par défaut, modifiable. L'accès du personnel du milieu reste celui des mandats et des règles par type (ADR-0047, ADR-0141). |
| Q16 | QM-03 | Les soins palliatifs et de fin de vie à domicile sont dans la portée. Priorisation, délais et garde relèvent de l'organisation de chaque établissement et doivent pouvoir être **soutenus par le paramétrage**. | ✅ |
| Q17 | QM-04 | Orientations provinciales (MSSS), application précisée par chaque établissement. La solution permet de **paramétrer niveaux de priorité et délais cibles**. | ✅ |
| Q18 | QM-06, QM-07 | Le Devis distingue notamment **PI, PSI et PTI**. **Approbation configurable selon le type de plan**. Pas de fréquence de révision fixe : mise à jour et suivi selon les échéanciers cliniques, avec historique. Le **PSI peut inclure des partenaires externes**, documentés au plan et, au besoin, dotés d'un **accès sécurisé en lecture seule**, limité selon leur rôle et les règles de l'établissement. | ✅ US-556 (ADR-0173 : approbation configurable par type de plan — matrice par type de plan, règle générale à défaut); ✅ US-562 (ADR-0178 : partenaires externes du répertoire nommés au plan d'un type intersectoriel, avec leur rôle; accès sécurisé en lecture seule par le portail partenaire existant, borné par une date de fin, limité aux éléments qui les concernent sauf si les règles de leur type montrent le plan complet; chaque lecture consignée et visible à l'établissement) |
| Q19 | QM-08 | Plan remis à l'usager en **format électronique ou imprimable**. Un espace usager n'est pas exigé. | ✅ US-563 (ADR-0179 : PDF/A-2b remis depuis l'écran des plans, sans espace usager) |
| Q20 | QM-09 | Un **intervenant pivot** est identifié pour chaque usager du SAD; continuité assurée lors d'une absence, d'un remplacement ou d'un changement d'intervenant. | ✅ |
| Q21 | QM-10 | Consentement, aptitude et représentant légal : consignables, **sans champs dédiés exigés** (aujourd'hui dans les notes au dossier). | ✅ |
| Q22 | QM-12 | Le périmètre statistique vise les **activités SAD**; les autres programmes CLSC sont hors périmètre, sauf s'ils sont associés à une prestation SAD. | ✅ US-554 (ADR-0170) : la prestation (service offert) porte l'appartenance au SAD, attribut `prestationSad` réglable, vrai par défaut |
| Q23 | QM-14 | La création d'une demande **ne génère pas de statistique**. Seules les **interventions directes ou indirectes** des intervenants assignés au dossier en produisent. | ✅ US-554 (ADR-0170) : seules les versions de service rendu réalisées par un intervenant assigné (et leurs corrections approuvées) produisent une statistique; les événements de demande n'en produisent plus |
| Q24 | QM-15 | Oui : une note clinique doit pouvoir être **documentée et signée hors ligne**, puis synchronisée au retour du réseau, avec identification du signataire, intégrité et traçabilité. | ✅ US-555 (ADR-0171) |
| Q25 | QM-17 | Une **matrice** pourra être fournie par l'établissement pour les documents à signatures multiples : **groupes requis** et **ordre des signatures par groupe**. | ✅ US-556 (ADR-0173, Liquibase 212 : matrice de l'établissement — N étapes ordonnées, chacune confiée à un rôle ou une équipe avec son nombre de signatures; administrée à l'écran « Règles de signature », versionnée et journalisée) |
| Q26 | QM-18 | Les renseignements sur la sécurité des intervenants (risques, visite à deux, animaux, consignes d'accès) sont aujourd'hui documentés dans le formulaire **« Risques à domicile »** au dossier. | ✅ US-566 (ADR-0180 : série de départ « Risques à domicile ») |
| Q27 | QM-20 | **CES/AAD** : les **heures autorisées** sont représentées dans la solution; les heures réellement effectuées restent au Centre de traitement du CES/AAD, ni importées ni versées à I-CLSC. **EÉSAD** et autres prestataires : accès partenaire sécurisé pour **confirmer les services dispensés et signaler les écarts**. Aucun import d'heures obligatoire. | ✅ US-559 (ADR-0174) : carte « Heures autorisées en allocation directe (CES/AAD) » de la fiche — heures par semaine ou par mois, service visé, validité, décision, remplacées sans réécriture; aucune heure effectuée au modèle, à l'API ni à la base, et aucune transmission à I-CLSC (`HeuresAutoriseesHorsICLSCArchitectureTest`, `HeuresAutoriseesSurPostgresTest`). EÉSAD : portail et confirmation (ADR-0047). |
| Q28 | QM-21 | Le **répit** est géré au dossier de l'usager. Un **dossier distinct** peut être ouvert pour la personne proche aidante lorsqu'un service lui est directement destiné. | ✅ |
| Q29 | QM-22 | Équipements, aides techniques et fournitures remis : **consignables**, sans module de gestion ou d'inventaire (aujourd'hui dans le module de prêt d'équipement d'I-CLSC). | ✅ US-566 (ADR-0180 : série de départ « Équipements remis », sans inventaire) |
| Q30 | QM-23 | La référence électronique hôpital → CLSC existe (DSIE). La solution **n'a pas à la recevoir automatiquement**. | ✅ ➖ |
| Q31 | QM-25 | La médication est **saisie directement** dans la solution; aucune alimentation par le DSQ ou une pharmacie communautaire. | ✅ ➖ — confirmé par US-561 (ADR-0176) : administrations et suivi saisis au dossier, rien d'importé |
| Q32 | QM-26 | Horaires **gérés dans la solution** (horaires, disponibilités, absences, pauses, quarts); aucun import RH. | ✅ |
| Q33 | QM-27 | Indicateurs MSSS : Répertoire des indicateurs de gestion. Les indicateurs du SAD s'alimentent surtout d'**I-CLSC**, à qui la solution transmet les données requises. Suivi des **cibles de Santé Québec** applicables au SAD : **délais d'attente** et **nombre d'usagers en attente d'un premier service**. Aucun entrepôt de données distinct exigé. | ✅ US-560 (ADR-0175) : à l'écran `/rapports`, « Usagers en attente d'un premier service » (usagers distincts, demandes, inscrites en liste) et « Durée de l'attente d'un premier service » (en cours et écoulée : moyenne, médiane, 90e percentile, tranches), par établissement, programme-service, service (liste) et priorité, filtrables, exportables, détaillés par usager; comparés aux cibles que l'établissement déclare (versions en ajout seul, aucune livrée), écart et statut en toutes lettres; suivi à une date. Attente = réception → première intervention ou clôture sans service : **à valider par l'organisme**. Aucun entrepôt : relu des demandes, comme le rapport des délais (2.3). |
| Q34 | QM-33 | Chaque établissement désigne ses pilotes, copilotes ou administrateurs fonctionnels. Le fournisseur prévoit la **formation et le transfert de connaissances** pour une administration autonome. | 📄 |
| Q35 | QM-36 | La messagerie avec l'usager ou le proche **n'est pas exigée**. Les communications sécurisées entre intervenants, et entre intervenants et partenaires, doivent être soutenues. **Teams n'est pas imposé**. | ✅ US-581 (ADR-0182, Liquibase 224), réalisé, à vérifier à la passe finale : écran « Échanges entre intervenants » (`/echanges`) — groupes d'équipe et transverses, fil à deux unique, réponses privées, pièces analysées, réactions, appels de groupe et à deux par le relais média; un partenaire n'entre que dans le groupe où l'établissement l'invite; journal sans le texte. Corrigé le 2026-12-01 : ✅ à tort, aucun fil entre intervenants n'existait |
| Q36 | QM-37 | Journaux **accessibles aux personnes autorisées et exportables** par l'établissement; aucun compte permanent en lecture pour l'auditeur. | ✅ |
| Q37 | QM-19 | Oui, les services offerts par les partenaires incluent le **CES** et les **EÉSAD**. | ✅ US-559 (ADR-0174) : le CES (AAD, type de prestataire depuis ADR-0169) porte ses heures autorisées au dossier; l'EÉSAD confirme ses services au portail (ADR-0047). |
| Q38 | QM-29 | **Aucun transfert** de dossier entre les établissements des lots 1 et 2; aucun échange entre leurs environnements. | ➖ |
| Q39 | QM-31 | **Aucun paramétrage commun** : chaque établissement a le sien. | ✅ ➖ |

## Question d'un autre soumissionnaire

| ADD1 | Question | Réponse (résumé fidèle) | Effet |
|---|---|---|---|
| Q40 | Adhésion aux traitements, circuit du médicament | Le **circuit pharmaceutique complet est exclu** (validation, préparation, distribution). Sont **inclus** : la documentation des soins et des **actes délégués liés à l'administration** des médicaments, et le **suivi infirmier de la médication** (adhésion à la prise, effets secondaires, réactions ou allergies observées, interventions et suivis qui en découlent). | ✅ US-561 (ADR-0176) : administration consignée — prévue, donnée (dose, voie, heure, intervenant), non donnée (motif) — sous la règle de l'**acte délégué par voie** que l'établissement fixe (champ d'exercice, refus 403); **suivi infirmier** — adhésion (liste de l'établissement, écart → intervention exigée), effets, réaction **versée au volet allergique** sans écraser une allergie connue, **tâche** de suivi; en ajout seul, corrections par addendum, lectures journalisées. Circuit pharmaceutique : aucun objet, colonne ni adresse — essais à l'appui. ⚠️ Liste des actes délégués et des catégories qui les reçoivent : à valider par l'organisme (D-02), rien n'est semé. |

## Nos questions restées sans réponse

Ne sont couvertes ni par l'addenda no 1 ni par l'addenda no 2 (4 décembre 2026, voir
[reponses_addenda_2.md](reponses_addenda_2.md)) :
QM-13 (codes externes MSSS, RLS, territoires CLSC) et QM-32 (gabarits provinciaux de rôles et de listes),
reprises pour envoi dans [questions_sans_reponse_apres_addenda_2.md](questions_sans_reponse_apres_addenda_2.md).
Les questions issues de la réalisation (QR-01 à QR-33) n'ont pas été transmises; plusieurs sont
désormais tranchées (voir l'analyse, § 4).

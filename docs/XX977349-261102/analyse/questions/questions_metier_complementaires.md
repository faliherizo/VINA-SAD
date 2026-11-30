# Questions métier complémentaires — AO XX977349-261102

> **2026-11-30 — Addenda no 1 :** l'organisme a répondu à la plupart de ces questions. Les réponses et leur effet sont dans [reponses_addenda_1.md](reponses_addenda_1.md).

> **2026-11-17 — ne plus transmettre tel quel.** Ces 38 questions sont triées dans
> [questions_metier_essentielles.md](questions_metier_essentielles.md) : quatre à envoyer si le
> Devis est muet, les autres à vérifier dans le Devis ou à traiter en atelier après l'adjudication.

> Créé le 2026-11-16. Complète [questions.md](questions.md) avec les questions **métier** qui n'y
> figuraient pas : celles soulevées par l'analyse des stories ([fiches](../03_roadmap_stories/stories/))
> et celles propres au soutien à domicile (SAD) au Québec. Les questions déjà présentes dans
> `questions.md` ne sont pas répétées.
>
> Colonnes : **Impact** = ce que la réponse change dans la solution · **Story** = fiche concernée ·
> **Prio** = P0 avant le dépôt, P1 avant la conception détaillée, P2 avant la story.
> Les questions P0 à transmettre par écrit doivent partir **avant le 9 décembre 2026**
> (Régie 1.04.01); les autres alimentent les ateliers après l'adjudication.

## 1. Programmes, clientèles et cadre de référence

| # | Question | Impact | Story | Prio |
|---|---|---|---|---|
| QM-01 | Quels programmes-services sont couverts : SAPA, DP-DI-TSA, santé physique (soins post-hospitaliers, soins palliatifs à domicile), santé mentale? | Programmes = référentiel; chacun peut avoir ses formulaires, délais et indicateurs | US-401, US-202 | P0 |
| QM-02 | Les usagers vivant en RI-RTF ou en RPA sont-ils suivis par la même solution? Avec quelles particularités (milieu de vie, personnel du milieu)? | Référentiel « milieu de vie », accès du personnel du milieu | US-402 | P1 |
| QM-03 | Les soins palliatifs et de fin de vie à domicile ont-ils un parcours distinct (garde 24/7, délais d'intervention)? | Workflow et priorités propres | US-401, US-208 | P1 |
| QM-04 | Les niveaux de priorité et les délais cibles d'accès sont-ils fixés par le MSSS (cadre de référence SAD) ou par chaque établissement? | Référentiel provincial commun ou propre au tenant | US-401 | P1 |

## 2. Évaluation et planification clinique

| # | Question | Impact | Story | Prio |
|---|---|---|---|---|
| QM-05 | L'OEMC et l'outil ISO-SMAF (profils Iso-SMAF) sont-ils exigés? La licence et l'algorithme de calcul des profils sont-ils fournis par le MSSS? Faut-il s'intégrer au **RSIPA** plutôt que les reproduire? | Développement d'un outil d'évaluation ou simple interface | US-403 | P0 |
| QM-06 | Le Devis distingue-t-il PI, PII et PSI? Qui les approuve, et à quelle fréquence sont-ils révisés? | Gabarits de formulaires, workflow d'approbation, minuteries de révision | US-404 | P1 |
| QM-07 | Le PSI implique-t-il des partenaires externes (organismes communautaires, EÉSAD, pharmacie) : comptes invités dans la solution ou simple mention? | Accès externes, consentement, licences | US-404 | P1 |
| QM-08 | Sous quelle forme le plan est-il remis à l'usager (PDF signé, copie papier, espace usager)? | Production de documents, signature de l'usager | US-404 | P2 |
| QM-09 | La fonction d'**intervenant pivot** est-elle formalisée (une personne par usager, remplacement en absence)? | Attribut d'affectation, règles de remplacement | US-401, US-405 | P1 |
| QM-10 | Le consentement aux soins, l'aptitude et le représentant légal (mandat de protection, tutelle) doivent-ils être documentés dans la solution? | Données de l'usager, droits d'accès du représentant | US-402 | P1 |

## 3. Visites, notes et statistiques

| # | Question | Impact | Story | Prio |
|---|---|---|---|---|
| QM-11 | La saisie des statistiques d'intervention doit-elle alimenter **I-CLSC**? Quelle version de format, transmission directe ou fichier remis à l'archiviste? | Module `sad-statistiques`, codes externes des référentiels | US-409 | P0 |
| QM-12 | Les statistiques des intervenants hors SAD (autres programmes CLSC) sont-elles dans le périmètre? | Portée du module statistique | US-409 | P1 |
| QM-13 | Quels codes externes (installations MSSS, RLS, territoires CLSC) chaque établissement doit-il porter? | Attributs des référentiels d'organisation | US-206 | P1 |
| QM-14 | Une demande reçue doit-elle être déclarée au système statistique dès sa réception? | Événement à transmettre | US-401 | P2 |
| QM-15 | Une note signée hors ligne (au domicile, sans réseau) est-elle recevable juridiquement pour l'établissement? | Moment et preuve de la signature | US-407 | P1 |
| QM-16 | La signature électronique doit-elle être « avancée » (certificat) ou une authentification forte suffit-elle? | Choix technique de signature | US-408 | P1 |
| QM-17 | L'établissement fournit-il la matrice de cosignature par ordre professionnel (OIIQ, OIIAQ, OEQ…)? | Attributs `requiert_cosignature` / `peut_cosigner` des professions | US-408 | P1 |
| QM-18 | Comment documenter la sécurité des intervenants (domicile à risque, visite à deux, animaux, consignes d'accès)? | Champs du dossier, alertes à la planification | US-402, US-405 | P2 |

## 4. Services d'aide, proches aidants, équipements

| # | Question | Impact | Story | Prio |
|---|---|---|---|---|
| QM-19 | Le chèque emploi-service (CES) et les ententes avec les EÉSAD sont-ils dans le périmètre? | Module `sad-services` | US-410 | P0 |
| QM-20 | Depuis quel système importer les heures réalisées (centre de traitement du CES, prestataires)? | Interface d'import | US-410 | P2 |
| QM-21 | Les services aux proches aidants (répit, soutien, évaluation du proche) sont-ils gérés dans le dossier de l'usager? | Données et droits du proche | US-402, US-410 | P1 |
| QM-22 | Le prêt d'équipements et d'aides techniques (lits, aides à la mobilité) et les fournitures (pansements) doivent-ils être suivis? | Référentiels d'équipements, inventaire | US-410 | P2 |

## 5. Interopérabilité métier

| # | Question | Impact | Story | Prio |
|---|---|---|---|---|
| QM-23 | Une référence électronique hôpital → CLSC existe-t-elle déjà? Faut-il la recevoir automatiquement? | Interface entrante des demandes | US-401 | P1 |
| QM-24 | Quel est l'index patient de référence? Interface synchrone ou import? Les fusions de dossiers doivent-elles remonter au système maître? | Identification de l'usager, doublons | US-402 | P1 |
| QM-25 | La médication doit-elle provenir du DSQ ou de la pharmacie communautaire, ou être saisie? | Module dossier de santé, interfaces | US-402 | P1 |
| QM-26 | Les horaires de travail viennent-ils du logiciel RH de l'établissement? | Disponibilités à la planification | US-405 | P1 |
| QM-27 | Quels indicateurs MSSS sont obligatoires, avec quelles définitions officielles? Faut-il alimenter un entrepôt de l'établissement (format, fréquence)? | Module `tableaux-bord` | US-413 | P1 |
| QM-28 | La télésurveillance (objets connectés) fait-elle partie du périmètre de cet appel d'offres, ou relève-t-elle d'un autre projet? | Activation du module `telesurveillance` existant, prix | — | P0 |

## 6. Organisation entre établissements

| # | Question | Impact | Story | Prio |
|---|---|---|---|---|
| QM-29 | Un transfert d'usager entre les deux établissements (lots 1 et 2) est-il attendu? Il exigerait un échange explicite et consenti entre deux tenants. | Échange inter-tenant | US-411 | P1 |
| QM-30 | Un établissement membre ajouté en cours de contrat (Contrat 16.00) partage-t-il le contrat de son lot ou en reçoit-il un nouveau? | Modèle tenant / contrat | US-101 | P1 |
| QM-31 | Les deux établissements veulent-ils partager un modèle de paramétrage commun (« Est-du-Québec ») ou chacun le sien? | Modèles de paramétrage | US-106 | P1 |
| QM-32 | Des gabarits provinciaux de rôles ou de listes de valeurs existent-ils, dont la mise à jour devrait être centralisée? | Référentiels plateforme vs tenant | US-202, US-204 | P1 |
| QM-33 | Qui, dans chaque établissement, administrera listes, rôles, formulaires et cycles de vie? Une formation d'administrateur fonctionnel est-elle à prévoir? | Rôles d'administration, formation, prix | US-202, US-309 | P1 |
| QM-34 | La désactivation d'un module demandée par l'établissement en cours de contrat doit-elle être tracée comme demande formelle (pour ne pas constituer un retrait de fonctionnalité, Contrat 13.03 d)? | Procédure d'activation des modules | US-104 | P2 |

## 7. Communication et accès

| # | Question | Impact | Story | Prio |
|---|---|---|---|---|
| QM-35 | Quels canaux de notification l'organisme autorise-t-il (courriel institutionnel, SMS, application)? Contrat 10.23.03 d) iii) limite aux produits autorisés. | Gabarits et canaux de notification | US-209 | P1 |
| QM-36 | La messagerie avec l'usager et le proche est-elle requise en SAD, ou seulement entre intervenants? Un outil institutionnel (Teams) est-il imposé? | Portée du module `communication` | US-412 | P1 |
| QM-37 | L'auditeur de l'organisme veut-il un accès direct aux journaux (compte en lecture) ou des exports sur demande? | Mode d'accès aux journaux (Contrat 10.12.02) | US-301 | P2 |
| QM-38 | L'établissement veut-il fédérer l'identité (fournisseur d'identité du réseau) dès l'ouverture du tenant? | Invitation vs liaison de compte fédéré | US-102 | P1 |

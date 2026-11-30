# ADD 1

> Texte extrait de `ADD 1.pdf` (11 pages) pour la recherche.
> Le PDF fait foi : tableaux et mise en page ne sont pas restitués fidèlement.

## Page 1

Direction de la Logistique




 Addenda no 1

La date de limite de dépôt pour formuler une plainte concernant cet addenda est le 01/12/2026
(Au plus tard la date limite pour déposer une plainte auprès de l’organisme public)
 287, Rue Pierre-Saindon 3e étage
Rimouski  (Québec)  G5L 8V5
Téléphone : 418 724-6978 poste 557







NO APPEL D’OFFRES :  XX977349-261102
PROJET:   INFORMATISATION DES SOINS À DOMICILE
DATE :   30 NOVEMBRE 2026
RÉFÉRENCE SEAO : 20183815
OBJET:   QUESTIONS/RÉPONSES ET AMENDEMENTS


Cet addenda fait partie du présent appel d’offres et le modifie de la façon suivante :

Questions et réponses

Volet contractuel
Question 1  Un soumissionnaire peut-il déposer une offre pour un seul des deux lots?

Réponse 1  Oui. Chaque lot constitue un lot distinct. Le soumissionnaire peut présenter une soumission
pour l’un ou l’autre des lots, ou pour les deux, sans obligation de soumissionner sur
l’ensemble des lots.

Question 2  La clause 10.26.01 du Contrat (« Autorisation préalable requise ») reproduit le texte de la
clause 10.27 sur la certification TGV. Quel est le texte prévu de la clause 10.26.01?

Réponse 2 La clause a été modifiée comme suit  : Le FOURNISSEUR qui souhaite utiliser des
systèmes, outils ou services d'intelligence artificielle (IA), incluant les solutions
infonuagiques intégrant de telles fonctionnalités, doit obtenir l’autorisation écrite de
l'ORGANISME PUBLIC avant leur utilisation.

Question 3 Un établissement membre ajouté en cours de contrat (Contrat 16.00) partage-t-il le contrat
de son lot ou en reçoit-il un nouveau?

Réponse 3 Cet appel d'offres ne prévoit pas l'ajout d'établissements en cours de contrat. La clause 16.00
du contrat est modifiée comme suit: Le présent Contrat s’applique exclusivement à
l’ORGANISME PUBLIC identifié, au FOURNISSEUR et au lot pour lequel il a été adjugé.

Question 4 La désactivation d'un module demandée par l'établissement en cours de contrat doit-elle être
tracée comme demande formelle (pour ne pas constituer un retrait de fonctionnalité, Contrat
13.03 d)?

## Page 2

2

Réponse 4 La clause 13.03d fait référence à une perte de fonctionnalité qui n'a pas été demandée par
l'organisme public.

Critères technologiques


Question 5 Pour une solution non certifiée TGV au moment du dépôt (Régie 1.06.21), existe -t-il un
délai maximal d'obtention de la certification après l'adjudication?

Réponse 5 Le SOUMISSIONNAIRE dont la Solution n’est pas certifiée au moment du dépôt de sa
Soumission doit compléter l’annexe 7.00 « Certification des produits et services
technologiques » du Formulaire de Soumission et y préciser les mesures ainsi que
l’échéancier qu’il entend mettre en œuvre afin d’obtenir la certification requise, incluant la
date prévue de son obtention.
La Solution doit avoir obtenu la certification requise pour toute la durée du contrat,
conformément aux critè res applicables incluant, le cas échéant, toute période de
renouvellement ou année optionnelle exercée par l’ORGANISME PUBLIC.
La preuve de l’obtention de cette certification doit être transmise à l’ORGANISME
PUBLIC au début du contrat.

Question 6 La solution doit-elle alimenter le système I-CLSC? Si oui, par transmission directe ou par
fichier, et selon quelle version du format?

Réponse 6 La Solution doit assurer l’interopérabilité avec I -CLSC pour la transmission des données
statistiques. Le mode de transmission privilégié est une transmission directe  vers l’engin
d’intégration (Mirth Connect); lorsque celle-ci ne peut être réalisée, une transmission par
fichier doit être possible. Les messages échangés par transmission directe doivent être
conformes au standard HL7 v2.x.

Question 7 La saisie des statistiques d'intervention doit -elle alimenter I -CLSC? Quelle version de
format, transmission directe ou fichier remis à l'archiviste?

Réponse 7 La Solution doit assurer l’interopérabilité avec I -CLSC pour la transmission des données
statistiques. Le mode de transmission privilégié est une transmission directe  vers l’engin
d’intégration (Mirth Connect); lorsque celle-ci ne peut être réalisée, une transmission par
fichier doit être possible. Les messages échangés doivent être conformes au standard HL7
v2.x.

Question 8 La signature électronique doit-elle être « avancée » (certificat) ou une authentification forte
suffit-elle?

Réponse 8 Une signature électronique avec certificat n’est pas exigée systématiquement. Une
authentification forte  est suffisante, à condition d’assurer l’identification du signataire,
l’intégrité du contenu signé, l’horodatage et la traçabilité dans les journaux d’audit.

## Page 3

3

Question 9 Quel est l'index patient de référence? Interface synchrone ou import? Les fusions de dossiers
doivent-elles remonter au système maître?

Réponse 9 Lot 1- Gaspésie : IPO avec ses IPL (9 = 4 hôpitaux, 4 CLSC, 1 CR), les IPL autant dans les
hôpitaux que les CLSC. Les fusions sont réalisées dans les IPL via Clinibase et I-CLSC qui
eux contiennent les index patients locaux. Les messages HL7 sont envoyés via notre engin
régional Mirth. Les messages contiennent tous le IPO et les IPL selon la norme standard
HL7.

Lot 2 -Bas-St-Laurent : ce sera l'IPMR. Les fusions sont réalisées dans les IPL via
medipatient ou l'index patient Local. L'IPMR traite certains cas d'exceptions. Ceci étant dit,
tous les messages seront envoyés via notre MIRTH, et ils contiennent tous les identifiants
de tous les index, tel que prévu dans la norme HL7.

Question 10 Quels canaux de notification l'organisme autorise -t-il (courriel institutionnel, SMS,
application)? Contrat 10.23.03 d) iii) limite aux produits autorisés.

Réponse 10 Le courriel institutionnel serait privilégié pour sa fiabilité.

Question 11  L'établissement veut-il fédérer l'identité (fournisseur d'identité du réseau) dès l'ouverture du
tenant?

Réponse 11 La solution doit permettre la fédération de l’identité avec le service institutionnel de gestion
des identités de l’ORGANISME PUBLIC, conformément aux exigences 18.1 et 18.12.
Toutefois, l’exigence ne prévoit pas que cette fédération soit obligatoirement mise en place
dès la création initiale du tenant. Les modalités et le moment de sa configuration seront
déterminés dans le cadre des activités d’implantation.

Critères cliniques

Question 12 Quels programmes -services la solution doit -elle couvrir (SAPA, DP -DI-TSA, santé
physique, soins palliatifs à domicile)? Les services d'aide (chèque emploi-service, ententes
avec les EÉSAD) en font-ils partie?

Réponse 12 La solution doit couvrir les clientèles et programmes-services visés par le cadre normatif (I-
CLSC) du soutien à domicile, notamment SAPA, DP, DI -TSA, santé physique, soins
palliatifs, santé mentale et services généraux, ainsi que les services d’aide dispe nsés à
l’interne (ASSS) ou par des prestataires externes (AAD anciennement appelé CES, EÉSAD,
RPA ou autres fournisseurs autorisés).

Question 13 L'évaluation OEMC et les profils ISO -SMAF doivent-ils être réalisés dans la solution, ou
celle-ci doit-elle s'interfacer avec le RSIPA?

## Page 4

4

Réponse 13 L'OEMC et le calcul des profils ISO -SMAF demeurent saisie dans RSIPA, la nouvelle
solution SAD doit plutôt permettre de récupérer des informations pertinentes de RSIPA
provenant d'un fichier csv afin d'éviter la double saisie.

Question 14 La télésurveillance à domicile par objets connectés fait-elle partie du périmètre?

Réponse 14 La télésurveillance et les objets connectés ne font pas partie du périmètre actuel de la
solution.

Question 15 Les usagers vivant en RI-RTF ou en RPA sont-ils suivis par la même solution? Avec quelles
particularités (milieu de vie, personnel du milieu)?

Réponse 15 Oui. Les usagers bénéficiant des soins et services offerts par le SAD, peu importe le milieu
de vie, pourront être suivis via la solution. Le milieu de vie est indiqué idéalement au dossier
et considéré dans la planification des interventions, notamment comme lieu d’intervention.
Le personnel du milieu, lorsqu’il est autorisé comme partenaire, bénéficie d’un accès
sécurisé limité aux renseignements nécessaires à son mandat.

Question 16 Les soins palliatifs et de fin de vie à domicile ont-ils un parcours distinct (garde 24/7, délais
d'intervention)?

Réponse 16 Oui, les  soins palliatifs et de fin de vie à domicile sont inclus dans la portée. Les
particularités telles que la priorisation, les délais d’intervention et les modalités de garde
relèvent de l’organisation clinique de chaque établissement et doivent pouvoir être
soutenues par le paramétrage de la solution.

Question 17 Les niveaux de priorité et les délais cibles d'accès sont -ils fixés par le MSSS (cadre de
référence SAD) ou par chaque établissement?

Réponse 17 Les orientations sont définies au niveau provincial (MSSS), tandis que leur application
opérationnelle peut être précisée par chaque établissement. La solution doit permettre de
paramétrer les niveaux de priorité et les délais cibles selon les règles applicables.

Question 18 Le Devis distingue -t-il PI, PII et PSI? Qui les approuve, et à quelle fréquence sont -ils
révisés? Y-a-t-il des partenaires externes?

Réponse 18 Le devis distingue les différents plans requis au SAD, notamment le PI, PSI et PTI. Les
modalités d’approbation doivent pouvoir être configurées selon le type de plan. Le devis ne
prescrit pas de fréquence fixe de révision; la solution doit plutôt permettre leur mise à jour
et leur suivi selon les échéanciers cliniques établis, tout en conservant l’historique des
modifications. Le PSI peut inclure des partenaires externes. Leur participation peut être
documentée au plan et, lorsque nécessaire, un accès sécu risé en lecture seule et limité à la
solution peut leur être accordé selon leur rôle et les règles de l’établissement.

Question 19 Sous quelle forme le plan est-il remis à l'usager (PDF signé, copie papier, espace usager)?

## Page 5

5


Réponse 19 Le plan doit pouvoir être remis à l’usager en format électronique ou imprimable.
L’utilisation d’un espace usager n’est pas actuellement exigée au devis.

Question 20 La fonction d'intervenant pivot est-elle formalisée (une personne par usager, remplacement
en absence)?

Réponse 20 Oui. Un intervenant pivot est identifié pour chaque usager du SAD. La solution doit
permettre d’identifier ce rôle et d’assurer la continuité du suivi lors d’une absence, d’un
remplacement ou d’un changement d’intervenant.

Question 21 Le consentement aux soins, l'aptitude et le représentant légal (mandat de protection, tutelle)
doivent-ils être documentés dans la solution?

Réponse 21 La solution doit permettre de consigner les informations pertinentes relatives au
consentement aux soins, à l’aptitude et, lorsque applicable, au représentant légal. Il n’est
toutefois pas requis que ces informations fassent l’objet de champs spécifiquement dédiés,
celles-ci étant actuellement documentées dans les notes au dossier de l’usager.

Question 22 Les statistiques des intervenants hors SAD (autres programmes CLSC) sont -elles dans le
périmètre?

Réponse 22 Non. Le périmètre statistique vise les activités SAD. Les activités relevant d’autres
programmes CLSC demeurent hors périmètre, sauf lorsqu’elles sont associées à une
prestation SAD.

Question 23 Une demande reçue doit-elle être déclarée au système statistique dès sa réception?

Réponse 23 La création d’une demande dans I -CLSC ou dans la solution ne génère pas, en soi, de
statistique. Seules les interventions directes ou indirectes réalisées par les intervenants
assignés au dossier donnent lieu à la production de statistiques.

Question 24 Une note signée hors ligne (au domicile, sans réseau) est-elle recevable juridiquement pour
l'établissement?

Réponse 24 Oui, sous réserve du respect des exigences légales et organisationnelles applicables. Une
note clinique doit pouvoir être documentée et signée en mode hors ligne, puis synchronisée
au retour de la connectivité. La solution doit assurer l’identification du signataire, l’intégrité
du contenu et la traçabilité.

Question 25 L'établissement fournit-il la matrice de cosignature par ordre professionnel (OIIQ, OIIAQ,
OEQ…)?

## Page 6

6

Réponse 25 Suite à l'identification des documents qui nécessiteront multiples signatures, une matrice
pourra être fournie par l'établissement afin d'identifier les groupes requis pour les signatures
et l'ordonnancement des signatures selon les groupes le cas échéant.

Question 26 Comment documenter la sécurité des intervenants (domicile à risque, visite à deux,
animaux, consignes d'accès)?

Réponse 26  La solution doit permettre de consigner les informations pertinentes relatives à la sécurité
des intervenants. Les informations visant à assurer la sécurité des intervenants lors des
visites à domicile, notamment la présence de risques particuliers, la néc essité d’effectuer
une visite à deux, la présence d’animaux ou toute consigne particulière d’accès, sont
actuellement documentées dans le formulaire « Risques à domicile » au dossier de l’usager.

Question 27 Depuis quel système importer les heures réalisées (centre de traitement du CES,
prestataires)?

Réponse 27 Pour le CES/AAD, les heures autorisées doivent être représentées dans la solution. Les
heures réellement effectuées demeurent gérées par le Centre de traitement du CES/AAD et
ne doivent pas être importées dans la solution, ni basculées dans I-CLSC. Pour l'EÉSAD et
les autres prestataires autorisés, la solution prévoit un accès partenaire sécurisé permettant
notamment de confirmer les services réellement dispensés et de signaler les écarts. Le devis
ne prévoit pas actuellement d’import obligatoire des heures  à partir du système propre à
chaque prestataire.

Question 28 Les services aux proches aidants (répit, soutien, évaluation du proche) sont -ils gérés dans
le dossier de l'usager?

Réponse 28 Le répit est géré dans le dossier de l'usager mais un dossier distinct peut toutefois être ouvert
pour la personne proche aidante lorsqu’un service lui est directement destiné.

Question 29 Le prêt d'équipements et d'aides techniques (lits, aides à la mobilité) et les fournitures
(pansements) doivent-ils être suivis?

Réponse 29 La solution doit permettre de consigner les informations pertinentes relatives aux
équipements, aux aides techniques et aux fournitures remis à l’usager. Il n’est toutefois pas
requis de disposer d’un module distinct de gestion ou d’inventaire à cette fin,  ces
informations étant actuellement documentées dans le module prêt d'équipement de I-CLSC.

Question 30 Une référence électronique hôpital → CLSC existe -t-elle déjà? Faut -il la recevoir
automatiquement?

Réponse 30   Oui. Une référence électronique hôpital → CLSC existe notamment par DSIE repère. Il n'est
pas prévu que la solution reçoive automatiquement la référence.

Question 31 La médication doit-elle provenir du DSQ ou de la pharmacie communautaire, ou être saisie?

## Page 7

7


Réponse 31 Les informations relatives à la médication sont saisies directement dans la solution. Aucune
alimentation à partir du DSQ ou d’une pharmacie communautaire n’est prévue.
Question 32 Les horaires de travail viennent-ils du logiciel RH de l'établissement?

Réponse 32 Le devis ne prévoit pas que les horaires de travail proviennent du système RH de
l’établissement. La solution doit permettre de gérer les horaires, disponibilités, absences,
pauses et quarts de travail des intervenants.

Question 33 Quels indicateurs MSSS sont obligatoires, avec quelles définitions officielles? Faut -il
alimenter un entrepôt de l'établissement (format, fréquence)?

Réponse 33 Les indicateurs MSSS et leurs définitions officielles sont disponibles dans le Répertoire des
indicateurs de gestion du MSSS:
https://msss.gouv.qc.ca/repertoires/ig-r/recherche/?txt=&msss_valpub=
Les indicateurs applicables au SAD sont notamment alimentés à partir des données d’I -
CLSC. La solution devra donc permettre de transmettre à I-CLSC les données requises pour
assurer leur production conformément aux règles en vigueur. Elle devra également
permettre le suivi des cibles de Santé Québec applicables au SAD, notamment les délais
d’attente et le nombre d’usagers en attente d’un premier service. Aucun entrepôt de données
distinct de l’établissement n’est requis, sauf exigence spécifiquement mention née dans
l’appel d’offres.

Question 34 Qui, dans chaque établissement, administrera listes, rôles, formulaires et cycles de vie? Une
formation d'administrateur fonctionnel est-elle à prévoir?

Réponse 34 Chaque établissement désignera ses pilotes/co -pilote ou administrateurs fonctionnels
autorisés pour assurer la gestion des paramètres locaux, notamment les listes de valeurs,
rôles et accès, formulaires et autres configurations relevant de sa responsabilit é. Le
fournisseur doit prévoir la formation et le transfert de connaissances nécessaires afin que
ces personnes puissent administrer de façon autonome les éléments configurables de la
solution, dans les limites des droits qui leur sont accordés.

Question 35 La messagerie avec l'usager et le proche est -elle requise en SAD, ou seulement entre
intervenants? Un outil institutionnel (Teams) est-il imposé?

Réponse 35 La messagerie avec l’usager ou le proche n’est pas explicitement requise au devis. Les
communications sécurisées nécessaires entre intervenants et entre intervenants et
partenaires doivent être soutenues. Microsoft Teams n’est pas imposé comme outil de
communication clinique.

Question 36 L'auditeur de l'organisme veut -il un accès direct aux journaux (compte en lecture) ou des
exports sur demande?
Réponse 36 Le devis exige que les journaux soient accessibles aux personnes autorisées et exportables
par l’établissement; il n’impose pas de compte permanent en lecture seule pour l’auditeur.

## Page 8

8


Question 37 Le chèque emploi-service (CES) et les ententes avec les EÉSAD sont-ils dans le périmètre?

Réponse 37 Oui, les services qui sont offerts aux usagers par nos partenaires incluent les CES et EESAD

Question 38 Un transfert d'usager entre les deux établissements (lots 1 et 2) est -il attendu? Il exigerait
un échange explicite et consenti entre deux tenants.

Réponse 38 Non. Le transfert d’un dossier d’usager entre les deux établissements visés par les lots 1 et
2 ne fait pas partie de la portée du présent appel d’offres. Par conséquent, aucun mécanisme
d’échange ou de transfert de données entre les environnements respect ifs des deux
établissements n’est requis à cet effet.

Question 39 Les deux établissements veulent-ils partager un modèle de paramétrage commun (Est -du-
Québec) ou chacun le sien?

Réponse 39 Non. Il n’est pas prévu que les deux établissements partagent un modèle de paramétrage
commun. Chaque établissement doit pouvoir disposer de son propre paramétrage, adapté à
ses besoins, à son organisation et à ses pratiques respectives.

Question 40 Est-ce que l’adhésion aux traitements de médicaments ou le circuit du médicament en
général est intégré dans cet appel d’offre?

Réponse 40 Le circuit complet du médicament n’est pas inclus dans la portée de l’appel d’offres,
notamment les activités de pharmacie telles que la validation pharmaceutique, la préparation
et la distribution des médicaments. Toutefois, les activités cliniques liées à la médication
qui sont réalisées dans le cadre du soutien à domicile sont incluses. Cela comprend
notamment la documentation des soins et des actes délégués liés à l’administration de
médicaments, ainsi que le suivi infirmier de la médication, par exemple l’adhésion à la prise,
les effets secondaires, les réactions ou allergies observées et les interventions ou suivis qui
en découlent. La solution doit donc permettre de documenter et de soutenir les activités liées
à la médication relevant du SAD, sans po ur autant couvrir un circuit pharmaceutique
complet du médicament.

Amendements


1. Modifications à la Régie
1.1 Préambule
Le préambule de la Régie est remplacé dans son intégralité par :

Santé Québec Bas-Saint-Laurent agit en qualité de mandataire des Établissements Participants dans le cadre
du présent Appel d’Offres regroupé se rapportant à l'acquisition d'une Licence d'Utilisation d'une Solution
d'informatisation des soins à domicile.

Afin de se conformer aux exigences de la Loi sur les contrats des organismes publics en matière
d’approvisionnement, l’ORGANISME PUBLIC doit procéder par la voie d'un appel d'offres conforme à la

## Page 9

9

procédure établie par le Règlement sur les contrats des organismes publics en matière de technologies de
l'information;
Chaque lot fait l’objet d’une adjudication distincte; le Contrat découlant du lot 1 est conclu entre le
FOURNISSEUR et Santé Québec Gaspésie et le Contrat découlant du lot 2 est conclu entre le
FOURNISSEUR et Santé Québec Bas-Saint-Laurent.

1.2 Clause 0.01.12 « Établissement Participant »
La clause 0.01.12 est remplacée dans son intégralité par la suivante :
0.01.12 Établissement Participant
désigne chacun des établissements dont le nom figure à l’Annexe A des présentes;

1.3 Clause 0.01.17 « ORGANISME PUBLIC »
La clause 0.01.17 est remplacée dans son intégralité par la suivante :
0.01.17 ORGANISME PUBLIC
désigne, Santé Québec Bas-Saint-Laurent, agissant en qualité de mandataire des Établissements Participants
pour la conduite du présent Appel d’Offres.
désigne, à l’égard de chacun des Contrats découlant de l’Appel d’Offres, exclusivement l’Établissement
Participant signataire de ce Contrat.

1.4 Clause 1.14.02 a) « Attribution »
La clause 1.14.02 a) est remplacée dans son intégralité par la suivante :
1.14.02 a) Attribution
Sous réserve de la clause 1.14.01, l’adjudication est effectuée distinctement pour chacun des lots au
SOUMISSIONNAIRE ayant présenté, pour le lot concerné, le prix le plus bas parmi les Soumissions
conformes, conformément aux Documents d’Appel d’Offres.
Le lot 1 et le lot 2 peuvent être adjugés au même SOUMISSIONNAIRE ou à des SOUMISSIONNAIRES
différents.

1.5 Clause 1.14.03 « Égalité »
La clause 1.14.03 est remplacée dans son intégralité par la suivante :
1.14.03 « Égalité »
Lorsque, pour un même lot, deux (2) ou plusieurs SOUMISSIONNAIRES ont présenté des Soumissions
conformes comportant le même prix le plus bas, l’adjudication de ce lot est déterminée par tirage au sort entre
ces SOUMISSIONNAIRES.

1.6 Clause 1.14.04 « Avis d’Adjudication »
La clause 1.14.04 est remplacée dans son intégralité par la suivante :
1.14.04 Avis d’Adjudication
L’ORGANISME PUBLIC transmet un Avis d’Adjudication identifiant distinctement, pour chacun des lots
adjugés :
a. le lot concerné;
b. le FOURNISSEUR;
c. l’Établissement Participant qui sera partie au Contrat.
Chaque Contrat entre en vigueur conformément aux modalités qui y sont prévues.

1.7 Clause 1.14.05
La clause 1.14.05 est remplacée dans son intégralité par la suivante :
1.14.05 Adjudication par lot
Chaque lot fait l’objet d’une adjudication distincte et indépendante. L’obtention d’un lot ne confère aucun
droit à l’obtention de l’autre lot.
Chaque lot adjugé donne lieu à un Contrat distinct avec l’Établissement Participant concerné.

## Page 10

10

1.8. Remplacement de l’ANNEXE A – Liste des Établissements Participants
L’annexe A – Liste des Établissements Participants, incluant le texte introductif figurant entre parenthèse
sous son titre, est remplacée dans son intégralité par la suivante :
ANNEXE A – LISTE DES ÉTABLISSEMENTS PARTICIPANTS
Lot  Établissement Participant
Lot 1  Santé Québec Gaspésie
Lot 2  Santé Québec Bas-Saint-Laurent

2. Bordereau de Prix

L’onglet Bordereau de Prix Lot 2 est corrigé pour une durée de contrat de 4 ans fermes et une année d’option.
Les SOUMISSIONNAIRES doivent utiliser le bordereau corrigé aux fins de la préparation et du dépôt de
leur soumission.

3. Modifications au Contrat

3.1. Clause 0.01.11 « Établissement Participant »
La clause 0.01.11 est remplacée dans son intégralité par la suivante :
0.01.11 Établissement Participant
désigne chacun des établissements dont le nom figure à l’Annexe A des présentes;

3.2. Clause 0.01.17 « ORGANISME PUBLIC »
La clause 0.01.17 est remplacée dans son intégralité par la suivante :
0.01.17 ORGANISME PUBLIC
désigne, à l’égard de chacun des Contrats découlant de l’Appel d’Offres, exclusivement l’Établissement
Participant qui est signataire de ce Contrat.

3.3. Suppression de la section 8.01 « Gestion du regroupement » incluant les clauses 8.01.01 « Obligation
des Établissements Participants » et 8.01.02 « Interdiction »
La section 8.01 « Gestion du regroupement » incluant les clauses 8.01.01 « Obligation des Établissements
Participants » et 8.01.02 « Interdiction » du Contrat sont supprimées dans leur intégralité.
En conséquence, les dispositions de ces clauses relatives à la gestion d’un regroupement d’établissements
ainsi qu’à la possibilité pour un autre établissement ou organisme d’adhérer ultérieurement au Contrat sont
sans effet.
Pour plus de certitude, chaque Contrat découlant du présent Appel d’Offres lie exclusivement le
FOURNISSEUR du lot concerné et l’Établissement Participant correspondant à ce lot. Aucun autre
établissement ou organisme ne peut adhérer ultérieurement à ce Contrat ni devenir partie à celui-ci.
Toute référence aux clauses 8.01.01 ou 8.01.02 ailleurs dans le Contrat ou ses annexes est réputée supprimée
ou, lorsque nécessaire, adaptée conformément au présent Addenda.

3.4 Durée et renouvellement – Clauses 15.01 et 15.02
Les clauses 15.01 et 15.02 sont remplacées dans leur intégralité par les suivantes :
15.01 Durée du contrat
Pour chacun des lots, chaque Contrat conclu par un Établissement Participant est d’une durée initiale de quatre
(4) ans.
15.02 Renouvellement
Pour chacun des lots, chaque Contrat conclu par un Établissement Participant peut faire l’objet d’une (1)
option de renouvellement d’une durée d’un (1) an.

3.5. Clause 16.00 « PORTÉE »
La clause 16.00 est remplacée dans son intégralité par la suivante :

## Page 11

11

16.00 PORTÉE
Le présent Contrat s’applique exclusivement à l’ORGANISME PUBLIC identifié, au FOURNISSEUR et au
lot pour lequel il a été adjugé.

3.6. Remplacement de l’ANNEXE A – Liste des Établissements Participants
L’annexe A – Liste des Établissements Participants, incluant le texte introductif figurant entre parenthèse
sous son titre, est remplacée dans son intégralité par la suivante :

ANNEXE A – LISTE DES ÉTABLISSEMENTS PARTICIPANTS
Lot  Établissement Participant
Lot 1  Santé Québec Gaspésie
Lot 2  Santé Québec Bas-Saint-Laurent

4. INTÉGRATION ET PRÉSÉANCE DE L’ADDENDA
Le présent Addenda fait partie intégrante des Documents d’Appel d’Offres.
En cas de contradiction ou d’incompatibilité entre le présent Addenda et les Documents d’Appel d’Offres,
les dispositions du présent Addenda prévalent.
Toutes les clauses, conditions et exigences des Documents d’Appel d’Offres qui ne sont pas expressément
modifiées par le présent Addenda demeurent inchangées et pleinement applicables.

Un autre addenda répondra aux questions qui n’ont pas été répondu dans cet addenda.


La date de réception des soumissions demeure le 16 décembre 2026 à 14h00.

Les soumissions seront ouvertes publiquement, en présence d’un témoin au  287, Pierre-Saindon 3e étage, le
16 décembre 2026  à 14H00

Toute autre information demeure inchangée

SANTÉ QUÉBEC BAS-SAINT-LAURENT

Par: Barbara Pronovost
 Agente d’approvisionnement


Pièce(s) jointe(s) : contrat
 régie

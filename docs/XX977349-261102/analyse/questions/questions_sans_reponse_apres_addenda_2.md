# Appel d'offres XX977349-261102 — Dernières précisions avant le dépôt

**Projet :** Informatisation des soins à domicile · **Référence SEAO :** 20183815\
**Destinataire :** Direction de la logistique, Santé Québec Bas-Saint-Laurent, agente d'approvisionnement\
**Date :** 7 décembre 2026

> **Réponses reçues (addenda no 3, 11 décembre 2026).** Les seize questions sont répondues, dans l'ordre, par les
> questions Q9 à Q24 de l'addenda; analyse : [`reponses_addenda_3.md`](reponses_addenda_3.md).

Bonjour,

Merci pour les addenda no 1 (30 novembre 2026) et no 2 (4 décembre 2026). Il nous reste seize précisions
à obtenir avant le dépôt. Les deux premières reprennent des questions de notre envoi précédent, restées
sans réponse. Les six suivantes portent sur des critères de la grille fonctionnelle dont le texte admet
deux lectures. Les huit dernières touchent le prix, la forme des preuves et la distribution de
l'application mobile. Pour chacune, nous citons la clause qui la fonde et ce que la réponse change à notre
soumission.

## Questions de notre envoi précédent

### 1. Codes externes portés par chaque établissement

**Question.** Quels codes externes chaque établissement doit-il porter dans la solution pour ses
installations et son organisation territoriale? Par exemple : codes d'installation du MSSS, codes de
réseau local de services (RLS), codes de territoire de CLSC. Existe-t-il une liste de référence à
utiliser, et laquelle?

**Clauses.** Devis, critères 1.3 (paramètres distincts selon les territoires ou unités administratives),
12.1 (intégration progressive des territoires) et 19.8 (interface avec I-CLSC).

**Effet sur la soumission.** Ces codes conditionnent la correspondance avec I-CLSC et la reprise des
dossiers actifs (addenda no 2, réponse 3). Selon la réponse, nous livrons le référentiel prérempli ou
nous prévoyons sa saisie par l'établissement dans le plan d'implantation.

### 2. Gabarits provinciaux de rôles et de listes de valeurs

**Question.** Existe-t-il des gabarits provinciaux de rôles ou de listes de valeurs que chaque
établissement doit reprendre? Par exemple : professions, programmes-services, motifs, types
d'intervention. Si oui, leur mise à jour doit-elle être centralisée, ou chaque établissement les
administre-t-il seul?

**Clauses.** Devis, critère 1.2 (libellés, listes de valeurs, règles et paramètres configurables sans
développement du fournisseur). Addenda no 1, réponse 39 (aucun paramétrage commun entre les
établissements).

**Effet sur la soumission.** La réponse fixe la charge de paramétrage initial et de mise à jour de ces
listes, prévue au plan d'implantation et au bordereau.

## Précisions sur la grille fonctionnelle

### 3. Critères qui dépendent des systèmes de l'établissement

**Question.** Certains critères ne peuvent être démontrés qu'avec les systèmes de l'établissement : I-CLSC
et l'engin d'intégration Mirth Connect (2.6, 3.1, 5.4), le service institutionnel d'identité (8.4), l'outil
de rapports de l'établissement (11.3). Pour ces critères, un « oui » accompagné d'un engagement
d'intégration documenté, démontré pendant l'implantation et avant le 31 mars 2027, est-il recevable au
dépôt?

**Clauses.** Devis, onglet « Instructions » (critères obligatoires, rejet automatique); critère 2.6
(« démonstration ou engagement d'intégration documenté »); Régie 1.13.03 b) et c).

**Effet sur la soumission.** La réponse décide si nous pouvons déclarer ces critères conformes au dépôt.
Sans elle, une soumission par ailleurs complète risque le rejet sur un critère qui ne dépend pas de nous.

### 4. Spécifications d'I-CLSC et environnement d'essai

**Question.** Les spécifications des messages attendus par I-CLSC (profil HL7 v2.x : types de messages,
segments, nomenclatures) et un accès à un environnement d'essai de l'engin Mirth Connect seront-ils
fournis au fournisseur retenu? Si oui, à quel moment de l'implantation?

**Clauses.** Devis, critères 2.6, 3.1, 5.4, 19.8 à 19.10. Addenda no 1, réponses 6, 7 et 9.

**Effet sur la soumission.** La transmission à I-CLSC ne peut être éprouvée qu'avec ces éléments. Leur
date de mise à disposition fixe le jalon d'intégration de notre échéancier, qui doit aboutir au
31 mars 2027 (addenda no 2, réponse 17).

### 5. Accès au dossier selon le territoire

**Question.** L'accès d'un intervenant au dossier d'un usager doit-il être limité à son territoire (par
exemple son RLS), en plus de son équipe? Ou le territoire sert-il seulement au paramétrage, à la
planification et aux rapports?

**Clauses.** Devis, critères 1.3, 2.1, 5.10 et 18.8 (moindre privilège); Contrat 10.23.03.

**Effet sur la soumission.** Une limitation par territoire est une règle d'accès à ajouter à celle de
l'équipe, et à démontrer par profils.

### 6. Route exécutée

**Question.** Pour conserver la « route exécutée », la solution doit-elle recueillir la position de
l'appareil de l'intervenant pendant ses déplacements? Ou suffit-il de conserver l'ordre et les heures
réelles des visites (arrivée, départ), avec les motifs des écarts au plan?

**Clauses.** Devis, critère 6.6; Contrat 10.23.03 a) (ne recueillir que le nécessaire).

**Effet sur la soumission.** Recueillir la position est une collecte de renseignements personnels sur les
intervenants : elle demande un consentement, une évaluation des facteurs relatifs à la vie privée et une
fonction du téléphone. Nous ne la prévoirons que si elle est exigée.

### 7. Format d'archivage d'un dossier exporté

**Question.** Pour l'export complet d'un dossier, quels formats sont attendus? Un document PDF/A
(préciser la partie, par exemple PDF/A-2b) accompagné des données structurées suffit-il? Ou un format
clinique normalisé (HL7 FHIR ou CDA) est-il exigé?

**Clauses.** Devis, critère 3.8.

**Effet sur la soumission.** Un format clinique normalisé implique un profil et des terminologies à
respecter, donc un développement et des essais supplémentaires.

### 8. Comptes des partenaires externes

**Question.** Les comptes des partenaires externes (par exemple les EÉSAD ou le personnel d'une RPA)
comptent-ils dans les licences du bordereau? Leur authentification passe-t-elle par le service
institutionnel d'identité, ou par des comptes gérés dans la solution?

**Clauses.** Devis, critères 8.2 et 8.3; bordereau de prix; addenda no 2, réponse 14.

**Effet sur la soumission.** La réponse fixe le nombre de licences à chiffrer et le mode
d'authentification des partenaires.

## Prix, preuves et distribution de l'application mobile

### 9. Signature électronique avec certificat

**Question.** L'addenda no 1 (réponse 8) admet l'authentification forte pour signer. Certains documents
exigent-ils néanmoins une signature avec certificat ou par un service de signature tiers? Par exemple :
documents signés par l'usager ou son représentant, consentements, documents échangés avec les partenaires.
Si oui, ce service peut-il être chiffré à part, ou son coût doit-il être compris dans le prix des licences?

**Clauses.** Devis, critères 4.8 et 7.6; bordereau (« Tous les frais doivent être inclus »); Régie 1.12.04
(soumission conditionnelle ou restrictive).

**Effet sur la soumission.** Un service de signature avec certificat se paie le plus souvent à la
signature. Le compris au prix des licences ou le chiffrer à part change le prix soumis. Une offre à part
non prévue au bordereau risquerait de rendre la soumission conditionnelle.

### 10. Services tiers facturés à l'usage

**Question.** Les services facturés à l'usage par des tiers doivent-ils être compris dans le prix unitaire
des licences, quel que soit le volume? Par exemple : messages texte (SMS) aux usagers, visioconférence,
service cartographique et calcul des trajets, notifications mobiles.

**Clauses.** Bordereau de prix (notes : « Tous les frais doivent être inclus », quantités indicatives);
Devis, critères 5.8, 6.1 à 6.3, 10.1.

**Effet sur la soumission.** Ces coûts varient avec l'usage, que l'établissement peut augmenter à sa
discrétion. Les comprendre au prix fixe impose une marge de risque dans le prix.

### 11. Téléconsultation

**Question.** Pour les téléconsultations que la solution doit planifier et suivre, la solution doit-elle
fournir elle-même l'outil de visioconférence? Ou la téléconsultation se tient-elle avec l'outil déjà en
place dans l'établissement, la solution la planifiant et en conservant le suivi?

**Clauses.** Devis, critère 5.8; addenda no 1, réponse 35 (Teams n'est pas imposé).

**Effet sur la soumission.** Fournir la visioconférence ajoute un service hébergé au Canada, son
exploitation et son coût à l'usage.

### 12. Distribution de l'application mobile

**Question.** Au dépôt et lors d'une démonstration, l'application mobile doit-elle être publiée dans
l'App Store et Google Play? Ou une version d'essai installée sur nos appareils, ou une vidéo, suffit-elle?
En production, l'application est-elle distribuée par les magasins publics, ou de façon privée par l'outil
de gestion des appareils mobiles de l'établissement (lequel)? Sous quel compte de développeur :
celui du fournisseur ou celui de l'établissement?

**Clauses.** Devis, critères 23.7 (« mécanismes officiels de distribution ») et 23.8 (gestion des
appareils mobiles); Régie 1.13.03 c).

**Effet sur la soumission.** Une publication dans les magasins publics passe par l'examen d'Apple et de
Google, dont les délais ne dépendent pas de nous. La distribution privée suppose l'accès à l'outil de
gestion de l'établissement. Le choix fixe le calendrier et le plan de déploiement.

### 13. Appareils des intervenants

**Question.** Les intervenants utiliseront-ils des appareils fournis et gérés par l'établissement? Sous
iOS, Android, ou les deux? Téléphones, tablettes, ou les deux?

**Clauses.** Devis, critères 6.8, 23.2, 23.6, 23.7 et 23.8.

**Effet sur la soumission.** Chaque plateforme ajoutée doit être construite, essayée et maintenue. Le
nombre de plateformes et de formats d'écran fixe l'effort de qualification compris dans le maintien.

### 14. Forme des preuves de conformité au dépôt

**Question.** Pour les critères dont la preuve attendue est une « démonstration », que faut-il joindre au
dépôt : une vidéo enregistrée, des captures d'écran commentées, une description? Une vidéo est-elle
recevable, et sous quelle forme (durée, format, support)? Si une démonstration est convoquée
(Régie 1.13.03 c)), se fait-elle en personne à Rimouski ou à distance, et sur quelles données?

**Clauses.** Devis, onglet « Instructions » (oui ou non et preuve par critère); grille, colonne « Preuves
attendues »; Régie 1.13.03 b) et c).

**Effet sur la soumission.** Plus de quatre-vingts des 181 critères attendent une démonstration. La forme admise décide de
la préparation du dossier de preuves, et de la recevabilité d'une preuve qui ne serait pas la bonne.

### 15. Reprise des données dans le prix

**Question.** Le bordereau ne prévoit pas de ligne pour la reprise des dossiers actifs, que le fournisseur
réalise (addenda no 2, réponse 3). Son coût doit-il figurer dans les heures du gestionnaire de projet
(item 1), dans le prix annuel des licences, ou ailleurs?

**Clauses.** Bordereau de prix, items 1 à 4; addenda no 2, réponses 3 et 18.

**Effet sur la soumission.** La réponse décide où ce coût apparaît. Elle rend les prix des soumissionnaires
comparables sur une même base.

### 16. Date d'adjudication prévue

**Question.** À quelle date l'adjudication et le début du contrat sont-ils prévus pour chacun des lots?

**Clauses.** Régie 1.06.15 (validité de 45 jours), 1.14; addenda no 2, réponses 2, 17 et 19 (certification
TGV exigée à l'adjudication; mise en production complète au plus tard le 31 mars 2027).

**Effet sur la soumission.** La certification TGV doit être obtenue avant l'adjudication. Entre
l'adjudication et le 31 mars 2027 se tiennent la mise en place, la reprise des données, l'intégration à
I-CLSC et la formation. Leur durée fixe la taille de l'équipe à engager, donc le prix.

---

Nous restons à votre disposition pour toute précision.

Cordialement,

# Appel d'offres XX977349-261102 — Dernières précisions avant le dépôt

**Projet :** Informatisation des soins à domicile · **Référence SEAO :** 20183815\
**Destinataire :** Direction de la logistique, Santé Québec Bas-Saint-Laurent, agente d'approvisionnement\
**Date :** 7 décembre 2026

Bonjour,

Merci pour les addenda no 1 (30 novembre 2026) et no 2 (4 décembre 2026). Il nous reste huit précisions
à obtenir pour déclarer notre conformité à la grille fonctionnelle. Les deux premières reprennent des
questions de notre envoi précédent, restées sans réponse. Les six suivantes portent sur des critères dont
le texte admet deux lectures. Pour chacune, nous citons la clause qui la fonde et ce que la réponse change
à notre soumission.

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

---

Nous restons à votre disposition pour toute précision.

Cordialement,

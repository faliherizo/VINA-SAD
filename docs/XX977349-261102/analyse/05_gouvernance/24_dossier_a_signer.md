# Dossier prêt à signer — engagements du soumissionnaire (AO XX977349)

> Préparé le 2026-11-26 (US-516). **Aucun engagement de ce dossier n'est signé.** Les blocs de signature sont laissés
> vides : nom, titre, date et signature sont remplis à la main par une personne habilitée à engager le
> SOUMISSIONNAIRE. Aucun nom de signataire n'est proposé ici.
>
> Les critères concernés restent 🟡 « à signer » dans la matrice
> ([10_exigences_du_devis.md](../01_analyse/10_exigences_du_devis.md)) jusqu'au **retour des pages signées**; la
> matrice est alors mise à jour critère par critère, avec la référence de l'exemplaire signé.

## Mode d'emploi

1. **Avant de signer**, lever les préalables de la colonne « Préalable » du tableau : certains engagements renvoient à
   un point encore à fixer (liste juridique, numéro sans frais, durée de verrou). Signer avant les lever engagerait sur
   un texte incomplet.
2. Imprimer ce document (une page par engagement : des sauts de page sont placés entre les sections). Le texte de
   chaque engagement est **repris mot pour mot** du livrable source quand il existe; sinon il est **rédigé à partir du
   texte du Devis** et le dit. Ne pas modifier un texte à la main : toute correction passe par le livrable source,
   puis par une nouvelle impression.
3. Parapher chaque page; remplir et signer chaque bloc.
4. Remettre l'exemplaire signé à l'équipe; il est numérisé et sa référence est inscrite dans la matrice.

## Table des engagements

| # | Critère(s) | Engagement | Livrable source | Moment | Préalable avant signature |
|---|---|---|---|---|---|
| S-01 | 13.1 | Déclaration de conformité réglementaire | [10 § 1.1](10_gouvernance_raci_tiers_et_composantes.md#11-texte-de-la-déclaration-à-signer) | Dépôt | Validation juridique de la liste des références (Q-13.1) |
| S-02 | 13.2 | Exploitation technique complète | [10 § 2](10_gouvernance_raci_tiers_et_composantes.md#2-matrice-des-responsabilités-dexploitation-132-133) | Dépôt | — |
| S-03 | 13.3 | Matrice des responsabilités (14 domaines) | [10 § 2](10_gouvernance_raci_tiers_et_composantes.md#2-matrice-des-responsabilités-dexploitation-132-133); [02_architecture/15 § 6](../02_architecture/15_hebergement_de_production_azure.md#6-responsabilités-partagées-par-domaine-133) | Dépôt | — |
| S-04 | 13.6 | Guichet unique, responsabilité envers l'organisme malgré les tiers | [10 § 3](10_gouvernance_raci_tiers_et_composantes.md#3-liste-des-tiers-et-guichet-unique-136) | Dépôt | — |
| S-05 | 13.10 | Préavis d'un an de tout abandon de soutien | [10 § 5](10_gouvernance_raci_tiers_et_composantes.md#5-composantes-soutien-de-leur-mainteneur-et-préavis-1310) | Dépôt | — |
| S-06 | 14.1 | Heures de soutien et délai de prise en charge | [12 § 1](12_soutien_incidents_et_mco.md#1-service-de-soutien-141-142) | Dépôt | Numéro sans frais et adresse de soutien (Q-14.1) |
| S-07 | 14.6 | Maintien en condition opérationnelle sans frais additionnels | [12 § 5](12_soutien_incidents_et_mco.md#5-maintien-en-condition-opérationnelle-146) | Dépôt | — |
| S-08 | 15.2 | Formation et documentation lors des évolutions majeures | [14 § 3](14_formation_et_transfert_de_connaissances.md#3-évolutions-de-la-solution-152) | Dépôt | — |
| S-09 | 15.6 | Plan de formation remis avant les activités | [14 § 2.4](14_formation_et_transfert_de_connaissances.md#24-engagement-à-signer) | Dépôt | — |
| S-10 | 16.2 | Acceptation des essais d'intrusion de l'organisme (**option**) | [13 § 4](13_acces_privilegies_comptes_et_avis_de_vulnerabilite.md#4-attestations-161-et-162) | Dépôt | Choisir l'option : essai par un tiers **ou** acceptation (Q-16.2) — ne signer que si l'acceptation est retenue |
| S-11 | 17.2 | Objectif de perte de données (RPO) de 1 h | [08 § 8.3](../02_architecture/08_disponibilite_continuite_slo.md#83-rto-et-rpo); [15 § 5](../02_architecture/15_hebergement_de_production_azure.md#5-continuité--rpo-rto-et-mécanismes-172-à-175) | Dépôt | — |
| S-12 | 17.3 | Délai de rétablissement (RTO) de 4 h | [08 §§ 8.3-8.4](../02_architecture/08_disponibilite_continuite_slo.md#84-plan-de-continuité-et-de-relève) | Dépôt | — |
| S-13 | 17.4 | Politique de sauvegarde et de restauration | [08 §§ 8.3-8.4](../02_architecture/08_disponibilite_continuite_slo.md#83-rto-et-rpo); [15 § 5](../02_architecture/15_hebergement_de_production_azure.md#5-continuité--rpo-rto-et-mécanismes-172-à-175); [`docs/deploiement/02-sauvegardes-immuables-et-tls.md`](../../../deploiement/02-sauvegardes-immuables-et-tls.md) | Dépôt | Durée de verrou alignée sur la conservation de l'organisme (à fixer avec lui) |
| S-14 | 19.1 | Maintien des API et mécanismes d'interaction | [10 § 6](10_gouvernance_raci_tiers_et_composantes.md#6-interfaces-entrantes-et-sortantes-1911) | Dépôt | — |
| S-15 | 20.1 | Propriété des données, aucune utilisation secondaire | [16 § 1](16_proprietes_souverainete_et_reversibilite.md#1-propriété-et-absence-dutilisation-secondaire-201) | Dépôt | — |
| S-16 | 21.3 | Aucun entraînement de modèle sur les données de l'organisme | [15 § 3](15_declaration_de_l_intelligence_artificielle.md#3-aucun-entraînement-architecture-des-flux-213) | Dépôt | — |
| S-17 | 18.11 | Inventaire des comptes et des secrets changés avant la mise en service | [13 § 2.3](13_acces_privilegies_comptes_et_avis_de_vulnerabilite.md#23-procédure-avant-la-mise-en-service-par-environnement) | **Avant la mise en service** (pas au dépôt) | L'inventaire réel de l'abonnement Azure doit exister |

**Hors de ce dossier** — ce ne sont pas des signatures du soumissionnaire, ou elles viennent plus tard :

- Engagements de **Microsoft**, sous-traitant d'hébergement (ADR-0133) : conditions des produits et addenda sur la
  protection des données (résidence, confidentialité, suppression en fin de contrat, 22.4), attestations SOC 2 et ISO.
  Pièces de Microsoft, à joindre avec l'abonnement ⛔.
- **Attestation de destruction** (22.4) : produite par la plateforme en fin de contrat (`AttestationEnPdf`), signée à
  ce moment-là.
- **Annexe 10.13.02** du Contrat (liste des sous-contractants) : dans les 15 jours de l'avis d'adjudication.
- Certification TGV (16.1) : délivrée par le Bureau de certification, non signée par le soumissionnaire.

<div style="page-break-after: always"></div>

## S-01 — Déclaration de conformité réglementaire (13.1)

*Texte repris de [10 § 1.1](10_gouvernance_raci_tiers_et_composantes.md). La liste des références (10 § 1.2) est
jointe à la déclaration.*

> Le SOUMISSIONNAIRE déclare que la SOLUTION et les services offerts dans le cadre du CONTRAT sont
> conçus, exploités et maintenus de manière à respecter, pendant toute la durée du CONTRAT, les lois,
> règlements, politiques, directives, orientations et standards applicables à l'ORGANISME PUBLIC en
> matière de ressources informationnelles, de cybersécurité, de protection des renseignements
> personnels, de gestion des données et de prestation de services infonuagiques, notamment ceux qui
> sont énumérés au tableau 1.2, et s'engage à tenir cette liste à jour selon le mécanisme de veille
> décrit au § 1.3.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-02 — Exploitation technique complète (13.2)

*Texte rédigé pour ce dossier à partir du Devis 13.2 et de [10 § 2](10_gouvernance_raci_tiers_et_composantes.md).*

> Le SOUMISSIONNAIRE assure, pendant toute la durée du CONTRAT, l'exploitation technique complète de la SOLUTION et
> des composantes technologiques relevant de son périmètre, y compris celles qu'il confie à son sous-traitant
> d'hébergement. Il assume la responsabilité des activités nécessaires à leur fonctionnement et à leur maintien en
> condition opérationnelle, selon la matrice des responsabilités du § 2 du document de gouvernance, sur laquelle il
> est responsable (A) de chaque domaine.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-03 — Matrice des responsabilités (13.3)

*Texte rédigé pour ce dossier. La matrice signée est celle de [10 § 2](10_gouvernance_raci_tiers_et_composantes.md),
complétée par le partage des responsabilités avec l'hébergeur ([02_architecture/15 § 6](../02_architecture/15_hebergement_de_production_azure.md)),
imprimés et joints à cette page.*

> Le SOUMISSIONNAIRE approuve la matrice des responsabilités jointe, couvrant l'application, les systèmes
> d'exploitation, les bases de données, les intergiciels, l'infrastructure, le stockage, les interfaces, la
> surveillance, les incidents, les sauvegardes et restaurations, les correctifs, les mises à niveau, la capacité ainsi
> que la continuité et la reprise. L'hébergeur y désigné est Microsoft Azure, régions Canada Central et Canada East,
> sous-traitant du SOUMISSIONNAIRE; le recours à ce tiers ne modifie pas la responsabilité du SOUMISSIONNAIRE envers
> l'ORGANISME PUBLIC.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-04 — Guichet unique (13.6)

*Texte repris de [10 § 3](10_gouvernance_raci_tiers_et_composantes.md).*

> Le SOUMISSIONNAIRE reçoit, qualifie et suit jusqu'à leur fermeture toutes les demandes et tous les incidents de
> l'organisme, y compris lorsque la cause relève d'un tiers du tableau ci-dessus; il coordonne lui-même le tiers et
> rend compte à l'organisme.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-05 — Préavis d'un an de tout abandon de soutien (13.10)

*Texte repris de [10 § 5](10_gouvernance_raci_tiers_et_composantes.md).*

> Tout abandon de soutien affectant la solution est annoncé à l'organisme au moins un an à l'avance (exigence 13.10),
> avec un plan de transition comprenant la version cible, les essais de non-régression, l'échéancier et la note de
> version (ADR-0038).

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-06 — Heures de soutien et délai de prise en charge (14.1)

*Texte rédigé pour ce dossier à partir du Devis 14.1 et de [12 § 1](12_soutien_incidents_et_mco.md). Le numéro sans
frais et l'adresse de soutien (Q-14.1) sont inscrits ci-dessous avant la signature.*

> Le SOUMISSIONNAIRE offre un service de soutien aux utilisateurs en français de 8 h à 17 h, heure du Québec, les
> jours ouvrables, accessible par une ligne téléphonique sans frais et par au moins un moyen électronique. Toute
> demande de soutien est prise en charge dans un délai maximal de deux (2) heures ouvrables; l'ORGANISME PUBLIC peut
> la consigner, obtenir un numéro de référence et en suivre le statut jusqu'à sa fermeture.
>
> Ligne sans frais : ______________________ · Moyen électronique : ______________________

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-07 — Maintien en condition opérationnelle sans frais additionnels (14.6)

*Texte repris de [12 § 5](12_soutien_incidents_et_mco.md); « ces activités » désigne les neuf rubriques du tableau
de cette section, joint à la page.*

> Ces activités sont fournies sans frais additionnels autres que ceux indiqués au bordereau de prix (14.6).

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-08 — Formation et documentation lors des évolutions majeures (15.2)

*Texte rédigé pour ce dossier à partir du Devis 15.2 et de [14 § 3](14_formation_et_transfert_de_connaissances.md).*

> Lorsqu'une mise à jour majeure ou une évolution de la SOLUTION modifie substantiellement les processus de travail,
> le SOUMISSIONNAIRE fournit, sans frais additionnels lorsque prévu au CONTRAT, les activités de formation ou
> d'accompagnement nécessaires ainsi que la documentation mise à jour destinée aux utilisateurs concernés, selon le
> processus décrit à la section 3 du plan de formation.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-09 — Plan de formation remis avant les activités (15.6)

*Texte repris de [14 § 2.4](14_formation_et_transfert_de_connaissances.md).*

> Le SOUMISSIONNAIRE remet, avant le début des activités de formation, le plan détaillé précisant pour chaque
> clientèle : contenus, prérequis, durée, mode de prestation, matériel fourni et calendrier (15.6). La durée et le
> calendrier de chaque session sont à fixer avec l'organisme.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-10 — Acceptation des essais d'intrusion de l'organisme (16.2) — option

*Texte rédigé pour ce dossier à partir du Devis 16.2. **À signer seulement si** le SOUMISSIONNAIRE retient
l'acceptation des essais de l'organisme plutôt que la remise d'un rapport d'essai de moins d'un an réalisé par un
organisme qualifié (Q-16.2).*

> Le SOUMISSIONNAIRE accepte que l'ORGANISME PUBLIC ou son mandataire réalise des tests de pénétration autorisés sur
> la SOLUTION, selon des modalités convenues au préalable (périmètre, période, environnement), et s'engage à appliquer
> les correctifs découlant de ces tests, selon les délais de sa politique de gestion des vulnérabilités.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-11 — Objectif de perte de données (RPO) de 1 h (17.2)

*Texte rédigé pour ce dossier à partir du Devis 17.2. Mécanismes : [08 § 8.3](../02_architecture/08_disponibilite_continuite_slo.md),
[15 § 5](../02_architecture/15_hebergement_de_production_azure.md).*

> Le SOUMISSIONNAIRE s'engage à ce que la SOLUTION respecte un objectif cible de perte de données (RPO) d'au plus une
> (1) heure, y compris en cas de compromission, et à mettre en œuvre et maintenir les mécanismes nécessaires au
> respect de cet objectif pendant toute la durée du CONTRAT.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-12 — Délai de rétablissement (RTO) de 4 h (17.3)

*Texte rédigé pour ce dossier à partir du Devis 17.3. Plan de relève : [08 § 8.4](../02_architecture/08_disponibilite_continuite_slo.md).*

> Le SOUMISSIONNAIRE s'engage à ce que la SOLUTION permette le rétablissement du service dans un délai cible (RTO)
> d'au plus quatre (4) heures, et à exercer le plan de relève selon le calendrier décrit (restauration trimestrielle,
> relève régionale annuelle), avec résultat consigné et transmis à l'ORGANISME PUBLIC sur demande.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-13 — Politique de sauvegarde et de restauration (17.4)

*Texte rédigé pour ce dossier à partir du Devis 17.4. La politique signée est formée des documents liés au tableau
(08 §§ 8.3-8.4, 15 § 5, procédure de sauvegarde), imprimés et joints. La durée du verrou est inscrite ci-dessous
après accord avec l'organisme.*

> Le SOUMISSIONNAIRE assure les sauvegardes et restaurations relevant de son périmètre. Les sauvegardes sont
> automatiques, chiffrées, isolées dans un stockage immuable distinct, conservées au Canada, réalisées sans impact
> indu sur le service; les procédures de restauration font l'objet d'essais documentés au moins trimestriels.
>
> Durée du verrou des sauvegardes immuables : ______________________ jours

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-14 — Maintien des API et mécanismes d'interaction (19.1)

*Texte rédigé pour ce dossier à partir du Devis 19.1. Inventaire des interfaces : [10 § 6](10_gouvernance_raci_tiers_et_composantes.md).*

> Le SOUMISSIONNAIRE maintient, pendant toute la durée du CONTRAT, les API et mécanismes nécessaires aux interactions
> avec les systèmes internes et partenaires autorisés de l'ORGANISME PUBLIC; tout retrait ou changement incompatible
> suit le processus de changement majeur et le préavis prévus au CONTRAT.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-15 — Propriété des données, aucune utilisation secondaire (20.1)

*Texte repris de [16 § 1](16_proprietes_souverainete_et_reversibilite.md).*

> L'organisme public demeure propriétaire de ses données, documents, configurations et métadonnées (Contrat 10.09).
> Le SOUMISSIONNAIRE n'en fait aucune utilisation secondaire, analytique ou d'intelligence artificielle sans
> autorisation écrite de l'organisme.

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-16 — Aucun entraînement de modèle (21.3)

*Texte repris de [15 § 3](15_declaration_de_l_intelligence_artificielle.md).*

> Les données, documents, requêtes et résultats de l'organisme ne sont pas utilisés pour entraîner, réentraîner ou
> améliorer un modèle destiné à d'autres clients ou à un usage général sans autorisation écrite préalable de
> l'organisme. Avant qu'un moteur distant soit offert, le SOUMISSIONNAIRE verse au dossier la clause contractuelle
> « sans entraînement » du fournisseur (Q-21.3).

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

<div style="page-break-after: always"></div>

## S-17 — Inventaire des comptes et des secrets changés avant la mise en service (18.11)

*Texte rédigé pour ce dossier à partir du Devis 18.11 et de [13 § 2.3](13_acces_privilegies_comptes_et_avis_de_vulnerabilite.md).
**Ne pas signer au dépôt** : l'inventaire réel (comptes et secrets de l'abonnement Azure de production) est joint à
cette page avant la mise en service.*

> Le SOUMISSIONNAIRE atteste que tous les mots de passe et secrets non gérés par le service institutionnel de gestion
> des identités, énumérés à l'inventaire joint, ont été générés ou changés avant la mise en service de l'environnement
> ci-dessous, et qu'aucune valeur par défaut ou de démonstration ne subsiste.
>
> Environnement : ______________________ · Date de mise en service : ______________________

| Pour le SOUMISSIONNAIRE | |
|---|---|
| Nom | |
| Titre | |
| Date | |
| Signature | |

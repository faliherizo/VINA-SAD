# Document 1 — Présentation du fournisseur

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond à la section 18.1 de l'avis.*

---

## 1.1 Identification

| Renseignement | Réponse |
|---|---|
| Raison sociale | VINA IT Solutions inc. |
| Numéro d'entreprise du Québec (NEQ) | 1181093866 |
| Compte TPS/TVH | 78841 1635 RT0001 |
| Adresse | 4028, rue de l'Étape, Québec (Québec) G1P 4H4 |
| Site web | https://vinaitsolution.com · https://telesoin.vinaitsolution.com |
| Personne responsable du dossier | Faliherizo RANDRIAMIRINDRA |
| Courriel | faliherizo@vinaitsolution.com |
| Établissement au Canada | Oui — Québec (Québec) |
| Langue de service | Français (langue de travail et de service) et anglais |

## 1.2 Profil de l'organisation

> ⚠️ **Deux renseignements restent à compléter** avant transmission : l'ancienneté et l'effectif.
> Ils ne figurent dans aucune pièce du dossier, et un chiffre avancé au jugé dans une réponse à un
> appel d'intérêt engage l'entreprise — la case vide se corrige, la donnée fausse se découvre.


| Renseignement | Réponse |
|---|---|
| Nombre d'années d'activité | **À COMPLÉTER PAR LE FOURNISSEUR** |
| Nombre d'employés | **À COMPLÉTER PAR LE FOURNISSEUR** |
| Présence au Québec | Siège social et équipe au Québec ; l'ensemble des travaux de conception, de développement et de soutien est réalisé au Québec |
| Présence au Canada | Québec ; capacité de service pancanadienne |
| Principaux marchés | Secteur public québécois (santé, services sociaux, fiscalité, éducation), entreprises privées |

> Nous répondons ici en toute transparence : Vina IT Solution est une organisation de taille modeste,
> spécialisée en conception et en développement d'applications d'affaires pour le secteur public
> québécois. Notre valeur pour ce projet tient à la profondeur de notre expérience du réseau de la
> santé et de ses exigences (interopérabilité, sécurité, protection des renseignements, accessibilité,
> français), et non à un volume d'implantations en télésurveillance à domicile — que nous n'avons pas.
> Nous décrivons au document 8 les conséquences de ce constat et la façon dont nous proposons d'y
> répondre.

## 1.3 Expérience dans le secteur de la santé

| Mandat | Nature | Pertinence pour le présent avis |
|---|---|---|
| **Santé Québec** — Guichet d'accès à la première ligne (GAP) et architecture santé.quebec | Conception et intégration de services numériques du réseau de la santé, dans le cadre architectural de santé.quebec | Connaissance directe de l'architecture applicative, des services numériques et des normes de Santé Québec ; compréhension du cadre d'accès aux services de première ligne |
| **INSPQ** — SI-PMI / PANORAMA (Institut national de santé publique du Québec) — architecte organique et responsable technique | Gestion des usagers et des vaccinations ; interopérabilité **HL7 FHIR** ; déduplication d'identités ; synchronisation d'usagers externes par bus de messages et ETL ; authentification OAuth 2.0 / OpenID Connect | Expérience réelle et vérifiable de l'interopérabilité clinique et de la gestion d'identités usagers à l'échelle populationnelle, dans un organisme du réseau québécois |
| **Ministère de la Cybersécurité et du Numérique** — Service d'authentification gouvernemental (SAG) | Architecture OIDC à cookie HttpOnly (patron BFF), OAuth 2.0 / JWT, chaîne DevSecOps (SAST, SCA, DAST) | Correspond au mode d'authentification et aux normes de sécurité applicables aux solutions du réseau |
| **Système d'information des centres de télésanté (SIGCT)** — Info-Santé / Info-Social 811 | Plateforme clinique multi-modules du réseau : dossier usager, fiches d'appel, demandes de service, alertes usager, journalisation, pilotage des tables de référence, gestion des rôles | Socle technique et fonctionnel directement réutilisable pour la télésurveillance : gestion d'usagers, alertes, traçabilité, multi-établissements, français, accessibilité |
| **Desjardins** — protection des renseignements personnels | Masquage des données sensibles, chiffrement des flux, gestion de l'identité | Appuie la conformité à la Loi 25 |

Les personnes-ressources de ces mandats peuvent être fournies sur demande, dont un contact du réseau de
la santé québécois.

## 1.4 Expérience en télésurveillance et en soutien à domicile

Réponse directe : **nous n'exploitons pas aujourd'hui de solution de télésurveillance à domicile en
production auprès d'une cohorte d'usagers.** Nous ne présentons donc pas de référence de ce type, et
c'est la limite que nous vous demandons de peser en premier.

**Ce que nous avons en revanche, et qui n'était pas le cas au moment où ce dossier a été amorcé : la
plateforme est construite.** VINA TÉLÉSOIN existe, s'exécute et se démontre — 1 930 essais automatisés
côté serveur, 96,4 % des lignes couvertes sur un rapport agrégé, 553 scénarios de bout en bout,
accessibilité WCAG 2.2 AA vérifiée sans violation. Le détail figure au document 2, section 2.8. Ces
chiffres établissent que le logiciel fait ce que nous avons écrit qu'il devait faire ; ils
n'établissent rien sur son usage par une personne âgée à son domicile, et nous ne le prétendons pas.

Ce que nous apportons par ailleurs, et qui constitue l'essentiel de la difficulté d'un tel projet :

- une plateforme clinique multi-établissements éprouvée dans le réseau (SIGCT), avec gestion des
  usagers, des alertes, des rôles, de la journalisation et des tables de pilotage ;
- une maîtrise démontrée de l'**interopérabilité clinique** (FHIR R4, HL7 v2, rapprochement d'identité
  par NAM) — le point où échouent le plus souvent les solutions de télésurveillance importées ;
- une maîtrise des exigences québécoises de sécurité, de protection des renseignements et
  d'accessibilité, avec un hébergement souverain au Québec ;
- une pratique d'ingénierie orientée traçabilité et données probantes, qui correspond à la nature
  évaluative de votre projet pilote.

## 1.5 Expérience en déploiement multisite et en région éloignée

- **Multisite** : les plateformes du réseau auxquelles nous avons contribué sont, par construction,
  multi-établissements et multi-territoires, avec cloisonnement des données et des droits par
  établissement. Le service Info-Santé / Info-Social 811 est déployé à l'échelle du Québec, incluant
  l'ensemble des régions.
- **Région éloignée** : nous n'avons pas d'expérience propre de **logistique physique** en région
  éloignée. C'est une capacité que nous adressons par partenariat (document 3) et par la conception de
  la solution elle-même (modes dégradés, transmission différée, voies de rechange sans Internet —
  document 2, section 6).

## 1.6 Références et réalisations

| Client / organisme | Nature | Accès |
|---|---|---|
| Vina IT Solution — solution du domaine de la santé (gestion de transport des usagers) | Application en production, démonstration vidéo | https://telesoin.vinaitsolution.com/ |
| Santé Québec | Guichet d'accès à la première ligne, architecture santé.quebec | interne (référence sur demande) |
| INSPQ | Gestion des usagers et des vaccinations, interopérabilité FHIR | interne (référence sur demande) |
| Ministère de la Cybersécurité et du Numérique | Service d'authentification gouvernemental | interne (référence sur demande) |
| Revenu Québec | Application interne — registre des événements | interne |
| Secteur scolaire | Plateforme de gestion et de suivi du transport scolaire | https://transport.vinaitsolution.com/accueil |
| Plateformes d'affaires exploitées par Vina IT Solution | Rédaction contractuelle, facturation | https://contrat.vinaitsolution.com/ · https://facture.vinaitsolution.com/ |

Aucune de ces références n'est un projet de télésurveillance à domicile. Nous les présentons pour ce
qu'elles démontrent : notre capacité à concevoir, livrer, sécuriser et exploiter des applications du
réseau de la santé et du secteur public québécois.

## 1.7 Partenaires et sous-traitants

| Volet | Assumé par | Statut |
|---|---|---|
| Plateforme logicielle, configuration, extraction des données | Vina IT Solution — **directement** | Confirmé |
| Hébergement infonuagique souverain au Québec | Fournisseur infonuagique certifié (ISO 27001 / SOC 2), sous notre responsabilité contractuelle | [fournisseur à confirmer] |
| Objets connectés homologués et fiches techniques | Partenaire matériel | **En cours de confirmation** — voir document 3 |
| Connectivité cellulaire et passerelles préconfigurées | Partenaire matériel / opérateur | **En cours de confirmation** |
| Logistique terrain : livraison, installation à domicile, récupération, désinfection, remise en circulation | Partenaire logistique et/ou ressources de l'établissement | **En cours de confirmation** — modèle de responsabilités au document 3 |
| Formation et soutien fonctionnel en français | Vina IT Solution — **directement** | Confirmé |
| Soutien technique niveaux 1 à 3 | Vina IT Solution — **directement** | Confirmé |

Nous nous engageons à ne recourir à aucun sous-traitant ayant accès aux renseignements de santé sans
déclaration préalable et approbation de l'Établissement (voir document 6).

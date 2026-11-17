# Analyse de l'appel d'intérêt 20260459AI

**Solution de soins virtuels et de télésurveillance en soutien à domicile**
Santé Québec Nord-de-l'Île-de-Montréal — Universitaire · Échéance : **31 août 2026, 16 h 00**

Document de travail interne. Source : [appel-interet-20260459AI.md](appel-interet-20260459AI.md).

---

## 1. Nature de la démarche — ce qu'il faut comprendre avant de répondre

| Ce que c'est | Ce que ce n'est pas |
|---|---|
| Une **demande d'information** (RFI) exploratoire, destinée à cartographier le marché et à **préparer un futur appel d'offres public** | Un appel d'offres, une demande de soumission, une qualification de fournisseurs |
| Une occasion d'**influencer les exigences** du futur AO en documentant ce qui est faisable, coûteux ou risqué | Un processus créant un avantage ou un droit pour les répondants |
| Une porte d'entrée vers une **rencontre ou une démonstration** (§23) — c'est le vrai gain à court terme | Un engagement contractuel de l'Établissement |

**Conséquence stratégique.** L'objectif de notre réponse n'est pas de « gagner » un contrat, c'est de :

1. être identifié comme fournisseur crédible et rappelé pour une démonstration (§23) ;
2. faire inscrire dans le futur AO des exigences que nous savons satisfaire (interopérabilité FHIR,
   hébergement souverain au Québec, traçabilité fine, français, accessibilité) ;
3. signaler honnêtement les zones où nous devons nous appuyer sur un partenaire (parc d'objets
   connectés homologués, logistique terrain en région éloignée), et amorcer ce partenariat maintenant.

**Contrainte structurante** : *aucun prix ne doit être divulgué* (§1 et §20), alors même que l'avis
demande de comprendre les modèles de tarification et les inducteurs de coûts (§6, §11, §12, question 16).
Il faut donc décrire le **modèle commercial et les inducteurs de coûts sans aucun montant** — c'est la
principale différence avec le dossier de réponse précédent (avis 26-6908-ADI-TIA), qui comportait un
document financier chiffré.

## 2. Exigences de forme (§20 et §21) — non négociables

| ID | Exigence | Impact sur le dossier |
|---|---|---|
| RE-01 | Rédigée **en français** | Tous les livrables |
| RE-02 | Transmise en **format PDF** | Générer les PDF ; le DOCX reste un format de travail interne |
| RE-03 | **Suivre l'ordre des sections de l'avis** | Le plan du dossier reprend la numérotation §18.1 à §18.7, puis §19 |
| RE-04 | **Utiliser les titres et numéros de questions** | Les 20 questions du §19 sont reprises telles quelles, numérotées |
| RE-05 | Joindre brochures et **fiches techniques** | Fiches des objets connectés — dépend du partenaire matériel |
| RE-06 | **Distinguer disponible / futur** | Marquage explicite : ● Disponible · ◐ Configurable · ○ À développer |
| RE-07 | **Distinguer services directs / sous-traités** | Tableau RACI fournisseur / partenaire / établissement |
| RE-08 | Identifier des **références de projets comparables** | Section références, en toute transparence |
| RE-09 | Identifier les renseignements **confidentiels** | Mention en page de garde de chaque document |
| RE-10 | Transmission par courriel avant le **2026-08-31, 16 h 00** | Un seul courriel, objet normalisé |

## 3. Le besoin en une phrase

Une **plateforme SaaS de télésurveillance à domicile**, multi-établissements, en français, capable de
collecter les mesures d'objets connectés hétérogènes chez ~400 usagers répartis sur deux territoires
(un urbain/semi-urbain, un vaste et mal connecté), de générer et de tracer des alertes cliniques, de
soutenir des protocoles et questionnaires configurables sans programmation, et de **produire les
données probantes** permettant d'évaluer le projet pendant 12 à 14 mois — accompagnée de toute la
**logistique matérielle** (livraison, installation, soutien, récupération, désinfection, réattribution).

Le projet est autant un **projet d'évaluation** qu'un projet de soins : la qualité de la traçabilité et
de l'extraction de données (§16, §17) pèse aussi lourd que les fonctionnalités cliniques.

## 4. Exigences fonctionnelles

### 4.1 Gestion des usagers et du suivi (§8, §10.1)

| ID | Exigence | Source |
|---|---|---|
| EF-01 | Inscription, activation, suspension et fermeture du suivi d'un usager | §8 |
| EF-02 | Gestion de plusieurs établissements, territoires, équipes et points de service | §8 |
| EF-03 | Profils de suivi individualisés | §8 |
| EF-04 | Gestion des épisodes de suivi et consultation de l'historique | §10.1 |
| EF-05 | Gestion de plusieurs programmes ou clientèles en parallèle | §10.1 |
| EF-06 | Recherche et filtrage des usagers | §10.1 |
| EF-07 | Gestion des équipes responsables et attribution des usagers | §10.1 |
| EF-08 | Tableau de bord **populationnel** (vue cohorte, priorisation par risque) | §10.1 |
| EF-09 | Tableau de bord **individuel** (mesures, tendances longitudinales) | §8, §10.1 |
| EF-10 | Documentation des actions cliniques et gestion des tâches | §8, §10.1 |
| EF-11 | Production de rapports | §8 |
| EF-12 | États de suivi distincts : actif, terminé, retrait volontaire, retrait clinique, hospitalisation, changement de milieu, adhésion, problème technologique, connectivité, perte/bris, décès | §17.4 |

### 4.2 Collecte des mesures (§8, §9)

| ID | Exigence | Source |
|---|---|---|
| EF-13 | Collecte **automatisée** depuis les objets connectés | §8 |
| EF-14 | Saisie **manuelle** des mesures (usager, proche, intervenant) | §8 |
| EF-15 | Transmission sécurisée des mesures | §8 |
| EF-16 | Fonctionnement temporaire **hors connexion**, mise en mémoire et retransmission | §9 |
| EF-17 | Association fiable de la mesure au **bon usager** et au bon appareil | §16 |
| EF-18 | Intégration d'appareils de **plusieurs fabricants** | §9 |

### 4.3 Alertes (§10.2)

| ID | Exigence | Source |
|---|---|---|
| AL-01 | Plusieurs niveaux d'alerte | §10.2 |
| AL-02 | Seuils personnalisables **par usager**, avec historique des modifications | §10.2 |
| AL-03 | Règles combinant mesures physiologiques **et** réponses aux questionnaires | §10.2 |
| AL-04 | Attribution d'une alerte à un intervenant ou à une équipe | §10.2 |
| AL-05 | Horodatage : génération, consultation, prise en charge, fermeture | §10.2, §17.1 |
| AL-06 | Documentation de l'action réalisée et de la disposition | §10.2, §17.1 |
| AL-07 | Classification **faux positif documenté** | §10.2, §17.1 |
| AL-08 | Escalade selon des règles préétablies | §10.2 |
| AL-09 | Extraction complète des données d'alerte | §10.2, §17.1 |

> **Point d'attention.** AL-02 + AL-07 + §19 Q15 (« les données historiques demeurent-elles accessibles
> après une modification des paramètres ? ») imposent un **modèle de données versionné et immuable** :
> une alerte doit conserver le seuil qui s'appliquait *au moment de sa génération*. C'est un choix
> d'architecture, pas une option de configuration — voir [architecture-solution.md](architecture-solution.md).

### 4.4 Protocoles, questionnaires, rappels (§10.3)

| ID | Exigence | Source |
|---|---|---|
| PR-01 | Création et modification de protocoles **sans programmation** par un utilisateur autorisé | §10.3 |
| PR-02 | Configuration des fréquences de mesure | §10.3 |
| PR-03 | Création et adaptation de questionnaires | §10.3 |
| PR-04 | Utilisation de questionnaires validés, selon les droits (licences tierces) | §10.3 |
| PR-05 | Règles conditionnelles et adaptation du parcours selon réponses et mesures | §10.3 |
| PR-06 | Programmation de rappels | §10.3 |
| PR-07 | Transmission de contenu éducatif | §8, §10.3 |
| PR-08 | **Versionnage** des protocoles avec historique | §10.3 |

### 4.5 Expérience usager, proches aidants, RI et RPA (§10.4, §10.5)

| ID | Exigence | Source |
|---|---|---|
| EX-01 | Interface **en français** pour intervenants, usagers et proches | §8, §10.4 |
| EX-02 | Utilisation simple, instructions claires, faible littératie numérique | §10.4 |
| EX-03 | Adaptation aux limitations physiques, sensorielles ou cognitives (accessibilité) | §10.4 |
| EX-04 | Utilisable sur différents appareils | §10.4 |
| EX-05 | **Solution de rechange** si l'usager n'a ni appareil mobile ni Internet | §6, §9, §10.4 |
| EX-06 | Accès contrôlé pour un proche aidant, avec gestion du consentement | §10.5 |
| EX-07 | Accès adapté au personnel de RI et de RPA | §10.5 |
| EX-08 | Rôles distincts : professionnel / proche / personnel du milieu de vie, avec traçabilité par catégorie | §10.5 |

> **Point d'attention.** EX-05 est un **critère discriminant** du projet : l'Abitibi-Témiscamingue
> présente des « conditions variables d'accès à Internet et aux réseaux cellulaires » (§4). Une réponse
> qui suppose un téléphone intelligent et une connexion Wi-Fi chez l'usager est disqualifiée de fait.
> La réponse doit décrire une **chaîne dégradée complète** : passerelle cellulaire fournie → mémoire
> tampon locale → transmission différée → relais téléphonique (RVI/appel) → saisie par un tiers (proche,
> personnel de RI/RPA, intervenant en visite).

### 4.6 Communication (§10.6)

| ID | Exigence | Source |
|---|---|---|
| CO-01 | Messagerie sécurisée | §10.6 |
| CO-02 | Appels audio et vidéo | §10.6 |
| CO-03 | Interface conversationnelle automatisée | §9, §10.6 |
| CO-04 | Notifications applicatives, SMS, courriels, appels téléphoniques automatisés | §10.6 |
| CO-05 | Gestion du consentement, confidentialité, **journalisation** des communications | §10.6 |

## 5. Objets connectés et logistique (§9, §11)

### 5.1 Documentation exigée par appareil (§9)

Fabricant · modèle · statut commercial · **homologation Santé Canada** (le cas échéant) · paramètres
recueillis · précision et fiabilité · modalités et fréquence de collecte · mode de transmission ·
connectivité requise · compatibilité plateforme · fonctionnement hors connexion · mémoire et
retransmission · autonomie · appariement · accessoires et consommables · installation · entretien ·
désinfection et remise en circulation · délai de remplacement · durée de vie utile · mises à jour du
micrologiciel · cybersécurité · options sans téléphone/tablette/Internet/Wi-Fi.

Appareils visés : thermomètre, balance, oxymètre de pouls, glucomètre, pilulier intelligent, détecteur
de chute, capteur de mouvement, interface conversationnelle (liste non limitative).

### 5.2 Capacités logistiques interrogées (§9, §11)

| ID | Capacité | Réponse attendue |
|---|---|---|
| LO-01 | Fabrication propre ou partenaire, substituabilité des appareils | Déclaratif |
| LO-02 | Gestion complète de l'**inventaire** | Oui / non / partenaire |
| LO-03 | Appareils **préconfigurés prêts à l'emploi** | Oui / non |
| LO-04 | Fourniture de la **connectivité cellulaire** | Oui / non |
| LO-05 | Livraison, installation, récupération, désinfection, réattribution | Oui / non / partenaire |
| LO-06 | **Réserve** d'équipements et nombre recommandé | Quantifié |
| LO-07 | Gestion des bris, pertes et défectuosités | Procédure |
| LO-08 | Mécanismes de fin d'utilisation : fin de facturation par usager, récupération, désinfection, remise en circulation | Procédure |
| LO-09 | Relève en cas de panne de courant ou de réseau | Si requis |

> **Point d'attention.** C'est le bloc le plus exigeant pour un éditeur logiciel. Il est explicitement
> permis de confier des éléments « à des sous-traitants, à des partenaires ou aux établissements
> participants » (§11) — à condition de le **déclarer clairement** (RE-07). Répondre de façon crédible
> suppose d'avoir identifié un partenaire matériel et logistique avant l'envoi.

## 6. Volumétrie et durée (§12)

| ID | Exigence | Cible indiquée |
|---|---|---|
| VO-01 | Cohorte totale | ~400 usagers, répartis sur 2 établissements |
| VO-02 | Durée d'utilisation clinique et d'évaluation | 12 à 14 mois après implantation |
| VO-03 | Implantation progressive, cohorte ajustable en cours de projet | Oui |
| VO-04 | Nombre minimal et maximal d'usagers soutenus | À préciser par le fournisseur |
| VO-05 | Capacité maximale d'usagers **actifs simultanément** | À préciser |
| VO-06 | Délais de montée en charge | À préciser |
| VO-07 | Transfert d'un équipement d'un usager à un autre | À préciser |
| VO-08 | Compteurs **temps réel** : usagers uniques recrutés, actifs simultanés, licences d'intervenants, appareils actifs / de réserve / réattribués | Exigence produit ferme |

> VO-08 est une **exigence fonctionnelle déguisée** en section volumétrie : elle impose un tableau de
> bord de gestion de parc et de cohorte, en temps réel. À traiter comme une fonctionnalité, pas comme
> une donnée contractuelle.

## 7. Implantation, formation et soutien (§13, §14)

- **Implantation** : phases, délai attribution → démarrage, délai → premiers usagers, délai → pleine
  capacité, ressources fournisseur et établissement, configuration, validation, essais techniques et
  cliniques, critères de préparation au démarrage (*go/no-go*), soutien à la mise en service, plans de
  risques, de communication, de formation, de continuité, et **plan de retrait / récupération en fin de
  projet**.
- **Déploiement** : capacité simultanée ou successive sur les deux établissements ; prise en compte des
  distances, des régions éloignées, de la connectivité, de l'installation à domicile, des milieux de vie
  collectifs, des limitations fonctionnelles et des proches aidants.
- **Formation** : 8 publics distincts (pilotes, super utilisateurs, professionnels, personnel
  administratif, personnel technique, usagers, proches aidants, personnel RI/RPA) ; formats, durées,
  français, matériel, environnement de formation, formation lors des mises à jour, formation de
  formateurs.
- **Soutien** : heures de service, canaux, délais de réponse et de résolution, hors heures normales,
  **localisation des équipes**, soutien à distance et intervention sur place.

## 8. Sécurité et protection des renseignements (§15)

Bloc classique, mais avec des marqueurs propres au réseau québécois :

| ID | Exigence | Commentaire |
|---|---|---|
| SE-01 | Architecture et **lieu d'hébergement** des données | Hébergement au Québec attendu de facto |
| SE-02 | Lieux de consultation, de traitement et de sauvegarde ; fournisseurs infonuagiques ; sous-traitants ayant accès | Transparence complète exigée |
| SE-03 | Chiffrement en transit et au repos | TLS 1.2+ / AES-256 |
| SE-04 | Gestion des identités, **MFA**, rôles et droits | RBAC + MFA |
| SE-05 | Journalisation des accès et des activités | Recoupe §17.3 |
| SE-06 | Détection des incidents, gestion des vulnérabilités, essais de sécurité | Programme documenté |
| SE-07 | Sauvegardes, continuité, relève | RTO / RPO à énoncer |
| SE-08 | Incidents de confidentialité et **délais de notification** | Loi 25 |
| SE-09 | Récupération des données, **réversibilité**, conservation et destruction sécurisée | Formats ouverts |
| SE-10 | **Séparation logique** des données par établissement | Recoupe §19 Q13 — cloisonnement multi-établissements |
| SE-11 | Certifications : **ISO 27001, SOC 2** ou équivalent | Point faible probable — à traiter honnêtement |
| SE-12 | Participation aux évaluations de sécurité et de conformité préalables | EFVP, homologation |

## 9. Interopérabilité et données (§16)

| ID | Exigence |
|---|---|
| IN-01 | Normes d'interopérabilité supportées (FHIR, HL7 v2, autres) |
| IN-02 | Interfaces existantes et **API documentée** |
| IN-03 | Intégrations déjà réalisées dans le secteur de la santé |
| IN-04 | Formats d'import et d'export ; export **PDF** ; export de **données structurées** |
| IN-05 | Intégration de données démographiques (identité usager) |
| IN-06 | Intégration de données provenant de différents objets |
| IN-07 | Délais et coûts approximatifs d'une intégration (**sans montant** — décrire les inducteurs) |
| IN-08 | Fonctionnement **sans intégration** au dossier clinique |
| IN-09 | Mécanismes d'association des données au bon usager |
| IN-10 | **Dictionnaire de données** disponible |
| IN-11 | Restrictions d'utilisation ou d'extraction des données |
| IN-12 | Extraction en **CSV, XLSX, JSON** ou par API documentée |

> IN-08 est important : le projet est un pilote, l'intégration au DCI n'est pas un prérequis. La réponse
> doit affirmer un **fonctionnement autonome dès le jour 1**, l'intégration venant en option.

## 10. Traçabilité attendue (§17) — le cœur de l'évaluation

L'avis énumère champ par champ ce qui doit être conservé et extractible. C'est en pratique une
**spécification de modèle de données**. Trois registres :

1. **Alertes** (14 champs) — de la génération à la fermeture, seuil applicable inclus, faux positif,
   escalade.
2. **Mesures et transmissions** (12 états) — distinguer *mesure non prise* / *mesure prise mais non
   transmise* / *transmission partielle* / *transmission échouée* / *reprise ultérieure*.
3. **Utilisation de la plateforme** — connexions, fréquence, usagers consultés, alertes traitées, tâches,
   interventions, protocoles configurés, durée d'activité. Le fournisseur doit **définir « utilisateur
   actif »**.

> **Point d'attention.** La distinction « mesure non prise » vs « mesure non transmise » (§17.2 et
> §19 Q5) n'est possible que si la plateforme matérialise un **calendrier de mesures attendues** (une
> occurrence planifiée par protocole, avec fenêtre) et non seulement un flux de mesures reçues. C'est
> une décision d'architecture à prendre dès la conception.

## 11. Les 20 questions particulières (§19) — carte de réponse

| # | Question | Nature | Difficulté pour nous |
|---|---|---|---|
| 1 | Objets connectés fournis immédiatement | Matériel | Élevée — dépend du partenaire |
| 2 | Tablette / téléphone / passerelle préconfigurée | Matériel | Élevée — partenaire |
| 3 | Connectivité cellulaire | Matériel | Élevée — partenaire / opérateur |
| 4 | Conservation locale jusqu'au rétablissement | Logiciel + matériel | Moyenne |
| 5 | Distinguer mesure non prise / non transmise | Logiciel | Faible — par conception |
| 6 | Service à domicile complet (livraison → désinfection) | Logistique | Élevée — partenaire |
| 7 | Taux de transmissions complètes par type d'objet | Logiciel | Faible |
| 8 | Documenter l'utilisation active par les intervenants | Logiciel | Faible |
| 9 | Définition d'un intervenant actif | Méthode | Faible |
| 10 | Usagers ayant maintenu ou interrompu le suivi | Logiciel | Faible |
| 11 | Motifs d'interruption | Logiciel | Faible |
| 12 | Barrières de connectivité / infrastructure numérique | Logiciel | Faible |
| 13 | Multi-établissements avec séparation des données | Architecture | Faible |
| 14 | Formats d'extraction | Logiciel | Faible |
| 15 | Historique conservé après modification des paramètres | Architecture | Faible — modèle immuable |
| 16 | Modèle commercial recommandé pour 12–14 mois | Commercial | Moyenne — **sans prix** |
| 17 | Responsabilités logistiques assumées | Logistique | Élevée |
| 18 | Éléments du besoin **non couverts** | Honnêteté | Moyenne — à assumer |
| 19 | Adaptations nécessaires | Plan | Moyenne |
| 20 | Modifications recommandées au projet | Valeur ajoutée | **Opportunité** |

> Les questions 18 et 20 sont celles où l'on se distingue. Un répondant qui admet ses écarts et propose
> des ajustements concrets au projet (phasage, cohorte, connectivité, critères d'inclusion) est plus
> utile à l'Établissement — dont l'objectif déclaré est de *préciser ses besoins* — qu'un répondant qui
> coche tout.

## 12. Analyse d'écart — notre position

| Domaine | Position | Écart | Traitement dans la réponse |
|---|---|---|---|
| Plateforme clinique web multi-établissements, rôles, journalisation, tables de pilotage | **Actif réutilisable** : socle Angular/SIGCT (voir [architecture-solution.md](architecture-solution.md)) | Le domaine télésurveillance reste à construire | Présenter le socle comme accélérateur, la solution comme **développée sur mesure** |
| Interopérabilité FHIR R4 / HL7 v2, identité par NAM | Expérience réelle et vérifiable | — | Point fort à mettre en avant |
| Hébergement souverain au Québec, sécurité MCN/COCD, Loi 25, OIDC/SAG | Expérience réelle | Pas de certification ISO 27001 / SOC 2 propre | **Le dire**, et proposer un hébergeur certifié + engagement d'audit |
| Français, accessibilité (SGQRI 008 3.0 / WCAG 2.2) | Maîtrisé | — | Point fort |
| Objets connectés homologués Santé Canada | **Aucun parc propre** | Écart majeur | Partenariat matériel déclaré ; fiches techniques du partenaire |
| Logistique terrain (livraison, installation, récupération, désinfection) en Abitibi-Témiscamingue | Aucune capacité propre | Écart majeur | Partenaire logistique et/ou ressources de l'établissement ; modèle RACI explicite |
| Références en télésurveillance à domicile avec cohorte comparable | Aucune | Écart | Transparence ; références adjacentes (santé publique, réseau, transport sanitaire) |
| Nombre d'implantations et d'usagers actuellement soutenus (§18.2) | Faible | Écart | Répondre factuellement plutôt qu'esquiver |

**Conclusion.** Une réponse **honnête et technique** est notre meilleur positionnement : forte sur la
plateforme, l'interopérabilité, la traçabilité, la sécurité et l'accessibilité ; explicite sur le besoin
d'un partenaire matériel et logistique. C'est exactement ce que l'avis dit vouloir recueillir (§11,
§18.7, Q18).

## 13. Ce qu'il faut produire — plan du dossier de réponse

Le plan suit l'ordre de l'avis (RE-03) :

| Pièce | Couvre |
|---|---|
| `00-lettre-accompagnement` | Courriel de manifestation d'intérêt |
| `01-presentation-fournisseur` | §18.1 |
| `02-presentation-solution` | §18.2, §8, §10 (fonctionnalités, maturité, feuille de route) |
| `03-objets-connectes` | §9, §18.3 |
| `04-modele-prestation-volumetrie` | §11, §12 — **sans aucun prix** |
| `05-implantation-formation-soutien` | §13, §14, §18.4 |
| `06-securite-renseignements` | §15, §18.5 |
| `07-interoperabilite-donnees-tracabilite` | §16, §17, §18.6 |
| `08-conditions-reussite-limites` | §18.7 |
| `09-reponses-questions-particulieres` | §19 — les 20 questions, numérotées |
| `README` | Sommaire du dossier, ce qui est transmis, ce qui reste interne |

Livrables associés hors dossier de réponse (usage interne et préparation de l'AO) :
[architecture-solution.md](architecture-solution.md) et [roadmap-implantation.md](roadmap-implantation.md).

## 14. Points à trancher avant l'envoi

1. **Partenaire matériel et logistique** — identifier et confirmer (au minimum une lettre d'intention),
   sans quoi les sections §9, §18.3 et les questions 1, 2, 3, 6 et 17 restent déclaratives.
2. **Fiches techniques** (RE-05) — à obtenir du partenaire ; à défaut, décrire les critères de sélection
   des appareils plutôt que d'en nommer sans preuve.
3. **Hébergeur infonuagique** et certifications invocables (ISO 27001 / SOC 2 de l'hébergeur, à défaut
   des nôtres) — nommer précisément.
4. **Signataire et coordonnées** de la lettre, personne responsable du dossier (§18.1).
5. **Chiffres d'entreprise** : années d'activité, nombre d'employés, implantations, usagers soutenus
   (§18.1, §18.2) — à renseigner exactement, sans arrondi flatteur.
6. **Marquage de confidentialité** (RE-09) — décider quelles sections sont marquées confidentielles en
   sachant que la Loi sur l'accès prime.
7. **Questions de clarification** à l'Établissement (§22) — notamment : intégration au DCI attendue ou
   non pour le pilote ; qui assume l'installation à domicile ; existe-t-il une exigence d'homologation
   de sécurité préalable au pilote.

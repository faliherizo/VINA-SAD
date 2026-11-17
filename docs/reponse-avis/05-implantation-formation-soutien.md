# Document 5 — Implantation, formation et soutien

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond aux sections 13, 14 et 18.4 de l'avis.*

---

## 5.1 Approche d'implantation

### Phases

| Phase | Contenu | Durée indicative |
|---|---|---|
| **0 — Démarrage** | Lancement, gouvernance, comité de projet conjoint, plan détaillé, confirmation du partenaire matériel et logistique, questions de sécurité et de protection des renseignements | 2 à 4 semaines après l'attribution |
| **1 — Cadrage clinique** | Ateliers avec les équipes des deux établissements : clientèles retenues, protocoles, paramètres, fréquences, seuils de référence, questionnaires, règles d'alerte, trajectoires d'escalade, définition des données d'évaluation avec l'équipe de coordination | 4 à 6 semaines, en parallèle du développement |
| **2 — Intégration et durcissement** | Adaptateurs des appareils retenus, fédération OpenID Connect et authentification multifacteur, environnements (production, formation, essais), durcissement, évaluation de sécurité et EFVP. **La plateforme elle-même est construite** : cette phase ne développe plus le cœur clinique | 2 à 3 mois |
| **3 — Configuration et validation** | Configuration des protocoles, des rôles, des équipes, des points de service ; validation clinique par les pilotes ; recette par l'Établissement | 4 à 6 semaines, chevauchant la phase 2 |
| **4 — Essais** | Essais techniques (bout en bout par famille d'appareils), **essais terrain de connectivité** en Abitibi-Témiscamingue, essais cliniques à blanc avec un petit nombre d'usagers volontaires | 4 à 6 semaines |
| **5 — Mise en service** | Décision de démarrage (*go/no-go*) sur critères objectifs, formation, inscription des premiers usagers, accompagnement rapproché | 2 à 4 semaines |
| **6 — Montée en charge** | Vagues successives d'inscription jusqu'à la cohorte cible, ajustement des protocoles et des seuils sur données réelles | 3 à 5 mois |
| **7 — Exploitation et évaluation** | Utilisation clinique et production des données d'évaluation | 12 à 14 mois |
| **8 — Clôture** | Extraction finale, restitution des données, récupération et désinfection du parc, bilan, destruction sécurisée attestée | 6 à 8 semaines |

### Délais

| Question de l'avis | Réponse |
|---|---|
| Délai entre l'attribution et le **démarrage de l'implantation** | **2 à 4 semaines** — le temps de constituer l'équipe et de tenir le comité de lancement |
| Délai avant l'**inscription des premiers usagers** | **4 à 6 mois** après l'attribution. Notre première réponse annonçait 7 à 9 mois, correspondant à la construction de la solution ; celle-ci est faite. Ce qui détermine désormais le délai n'est plus le développement, mais l'**intégration du matériel retenu**, la **configuration clinique avec vos équipes** et l'**homologation de sécurité** — les deux dernières dépendant autant de vos disponibilités que des nôtres |
| Délai pour atteindre la **pleine capacité** | **3 à 5 mois** après les premiers usagers, par vagues. Le facteur limitant n'est pas la plateforme mais l'approvisionnement du matériel et la capacité de recrutement des équipes cliniques |

> **Ce qui commande maintenant le calendrier n'est plus notre développement.** Le chemin critique le
> plus probable est désormais l'**homologation de sécurité et l'EFVP**, puis la disponibilité de vos
> pilotes cliniques pour les ateliers de configuration. Nous le signalons parce que c'est une charge
> qui pèse sur l'Établissement autant que sur nous, et qu'elle se planifie mal à la dernière minute.
>
> **Nous ne prétendons pas pour autant être le fournisseur le plus rapide.** Un produit déjà déployé
> auprès de cohortes réelles conserve un avantage que nous n'avons pas : l'expérience de terrain.
> Notre proposition prend son sens si vous privilégiez une solution ajustée à votre protocole
> d'évaluation, souveraine, et dont les données vous appartiennent sans restriction.

### Déploiement dans les deux établissements

Nous pouvons desservir **les deux établissements simultanément** : la plateforme est
multi-établissements par conception, avec des données, des rôles, des protocoles et des rapports
cloisonnés. Nous recommandons néanmoins un déploiement **légèrement décalé** :

1. démarrer en **Capitale-Nationale** — territoire plus dense, connectivité plus homogène, logistique
   plus simple — afin de stabiliser les protocoles et les procédures ;
2. démarrer en **Abitibi-Témiscamingue** 4 à 6 semaines plus tard, en ayant profité des enseignements
   du premier site, et après les essais terrain de connectivité.

Ce décalage n'est pas une limite de capacité : c'est une recommandation de maîtrise des risques.

### Prise en compte des contextes territoriaux

| Contrainte | Traitement |
|---|---|
| **Distances importantes** | Réserve d'équipements positionnée localement plutôt que centralisée ; regroupement des tournées ; préconfiguration complète pour éviter tout second déplacement |
| **Régions éloignées** | Installation par les ressources de proximité de l'établissement en variante (document 3) ; procédures d'installation simplifiées, sans compétence technique requise |
| **Connectivité variable** | Essais terrain préalables ; passerelles cellulaires ; mémoire tampon et retransmission ; voies de rechange complètes (document 2, section 6) ; documentation systématique des barrières de connectivité comme donnée d'évaluation |
| **Installation à domicile** | Appareils appariés d'avance ; aucune saisie technique par l'usager ; guide illustré en français, gros caractères |
| **Milieux de vie collectifs (RI, RPA)** | Vue par milieu de vie, listes de travail pour le personnel, saisie assistée, appareils partagés entre résidents avec traçabilité de l'usager mesuré |
| **Limitations fonctionnelles** | Accessibilité WCAG 2.2 AA ; appareils sélectionnés pour la simplicité de préhension et de lecture ; saisie par un tiers autorisé |
| **Proches aidants** | Accès contrôlé, rappels, soutien à la prise de mesure, consentement tracé |

### Ressources

| Rôle | Fournisseur | Établissements |
|---|---|---|
| Direction de projet | ● | ● (contrepartie par établissement) |
| Architecte de solution | ● | |
| Équipe de développement | ● | |
| Analyste fonctionnel / configuration | ● | |
| Spécialiste sécurité et protection des renseignements | ● | ● (responsable de la protection des renseignements) |
| Formateur | ● | ● (super utilisateurs) |
| **Pilote clinique de la solution** | | ● (rôle clé, 1 par établissement) |
| Champions cliniques et recrutement des usagers | | ● |
| Équipe d'évaluation du projet | ○ (fourniture des données) | ● (coordination par SQ NÎM-U) |
| Logistique terrain | Partenaire | ○ selon la variante retenue |

Nous attirons l'attention sur le **pilote clinique** : c'est la ressource dont l'absence fait échouer
la majorité des projets de télésurveillance. Elle doit être nommée et libérée, pas ajoutée à une charge
existante.

### Critères de préparation au démarrage (*go/no-go*)

Nous proposons de conditionner la mise en service à des critères objectifs et vérifiables :

- protocoles configurés, validés cliniquement et signés par le pilote de chaque établissement ;
- essais bout en bout réussis pour chaque famille d'appareils, y compris la retransmission après
  coupure ;
- essais terrain de connectivité réalisés sur un échantillon représentatif de domiciles en
  Abitibi-Témiscamingue ;
- rôles, équipes et droits configurés, et intervenants formés ;
- trajectoire d'escalade clinique documentée et validée, incluant la conduite hors plage de service ;
- parc initial livré, appareils préconfigurés, réserve constituée ;
- extraction des données d'évaluation testée et validée par l'équipe d'évaluation ;
- évaluation de sécurité et EFVP complétées, mesures correctrices appliquées ;
- procédure de repli documentée en cas de défaillance de la plateforme.

### Plans exigés (§13)

| Plan | Contenu |
|---|---|
| **Gestion des risques** | Registre tenu conjointement, révisé à chaque comité de projet ; risques principaux au document 8 |
| **Communication** | Vers les intervenants, les usagers, les proches, les milieux de vie et les partenaires ; messages types en français fournis |
| **Formation** | Voir 5.2 |
| **Continuité** | Procédure de repli si la plateforme est indisponible : les mesures sont conservées par les appareils et retransmises ; les alertes critiques basculent sur une procédure manuelle définie avec l'Établissement |
| **Retrait et récupération en fin de projet** | Arrêt progressif des protocoles, communication aux usagers, récupération du parc, extraction finale, restitution, destruction sécurisée attestée |

## 5.2 Formation (§14)

| Public | Format | Durée indicative | Contenu |
|---|---|---|---|
| **Pilotes de la solution** | Atelier en présentiel ou à distance, sur environnement de formation | 2 jours | Configuration des protocoles, questionnaires, seuils, règles d'alerte, rôles, rapports, gestion du parc |
| **Super utilisateurs** | Atelier | 1 jour | Usage avancé, accompagnement des pairs, résolution de premier niveau |
| **Professionnels de la santé et des services sociaux** | Séance courte + accompagnement au poste | 2 à 3 h | Tableaux de bord, traitement des alertes, documentation, communication avec l'usager |
| **Personnel administratif** | Séance | 1 à 2 h | Inscription, gestion des épisodes, suivi du parc |
| **Personnel technique** | Séance | Demi-journée | Architecture, intégrations, journaux, procédures d'incident |
| **Usagers** | Démonstration à l'installation + guide illustré + capsule vidéo | 30 à 45 min à domicile | Prise de mesure, rappels, questionnaires, quoi faire en cas de problème |
| **Proches aidants** | Guide + séance à distance sur demande | 45 min | Accès, soutien à la prise de mesure, limites de leur rôle |
| **Personnel de RI et de RPA** | Séance sur site | 1 à 2 h | Saisie assistée, listes de travail, rôles et responsabilités |

- **Langue** : toutes les formations et tout le matériel sont **en français**.
- **Matériel remis** : guides d'utilisation par rôle, aide-mémoire d'une page, capsules vidéo courtes,
  guide illustré pour l'usager en gros caractères, documentation de configuration pour les pilotes.
- **Environnement de formation** : environnement dédié, distinct de la production, avec des données
  fictives, disponible pendant toute la durée du projet.
- **Mises à jour** : note de version en français à chaque livraison, capsule courte pour tout
  changement affectant l'utilisateur, séance de rappel lorsque le changement est significatif.
- **Formation de formateurs** : les pilotes et les super utilisateurs sont formés pour former à leur
  tour, avec le matériel source et le droit de l'adapter. C'est le modèle que nous recommandons pour
  couvrir deux territoires étendus.

## 5.3 Soutien (§14)

| Élément | Engagement proposé |
|---|---|
| **Canaux** | Téléphone, courriel, portail de billets, et pour les usagers une ligne dédiée en français |
| **Langue** | Français, par une équipe **située au Québec** |
| **Heures de service** | Soutien fonctionnel et technique en heures ouvrables étendues, du lundi au vendredi ; couverture des fins de semaine et des soirées à définir selon vos plages de suivi clinique. Nous n'annoncerons pas une couverture 24/7 que notre taille ne nous permet pas de tenir |
| **Hors heures** | Astreinte pour les incidents majeurs affectant la disponibilité de la plateforme ou la remontée des alertes |
| **Niveaux** | Niveau 1 (usage, usagers, appareils) · niveau 2 (fonctionnel, configuration) · niveau 3 (applicatif, correction) |
| **Délais de réponse visés** | Incident critique (plateforme indisponible ou alertes non générées) : prise en charge en 1 h, contournement visé en 4 h. Incident majeur : 4 h / jour ouvrable suivant. Demande courante : 1 jour ouvrable |
| **Soutien à distance** | Oui — prise en charge à distance, accompagnement des intervenants et des usagers |
| **Intervention sur place** | Pour la plateforme : à la demande, sur les sites de l'Établissement. Pour le matériel au domicile de l'usager : par le partenaire logistique ou les ressources de proximité (document 3) |
| **Soutien aux usagers** | Ligne dédiée en français, avec procédure d'escalade vers l'intervenant responsable lorsque la demande est de nature clinique — la plateforme ne se substitue jamais au jugement clinique |
| **Maintenance et mises à jour** | Correctifs de sécurité en continu, mises à jour fonctionnelles planifiées hors des heures de suivi clinique, avec préavis et note de version en français |

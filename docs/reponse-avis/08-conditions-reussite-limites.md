# Document 8 — Conditions de réussite, limites et risques

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond à la section 18.7 de l'avis.*

---

## 8.1 Principales conditions de réussite

Par ordre d'importance, telles que nous les observons dans les projets de cette nature :

1. **Un pilote clinique nommé et libéré par établissement.** C'est la condition première. Une personne
   qui connaît la clientèle, qui a l'autorité de trancher sur les protocoles et les seuils, et dont le
   temps est réellement dégagé. Un projet de télésurveillance sans pilote clinique dédié produit des
   protocoles théoriques et des alertes ignorées.
2. **Une trajectoire clinique définie *avant* la première alerte.** Qui reçoit l'alerte, dans quel
   délai, que fait-il, vers qui escalade-t-il, et que se passe-t-il en dehors des plages de service. Ce
   n'est pas une question technique : c'est une question d'organisation des soins, et elle doit être
   tranchée par l'Établissement.
3. **Des seuils calibrés et révisés en cours de projet.** Des seuils trop sensibles génèrent une fatigue
   d'alerte qui fait échouer le projet en quelques semaines. Nous recommandons une révision formelle des
   seuils à 4, 8 et 12 semaines, sur la base du taux de faux positifs mesuré par règle.
4. **Des critères d'inclusion réalistes.** Un usager doit pouvoir prendre ses mesures, seul ou avec
   aide. Recruter des usagers pour lesquels aucune voie de collecte n'est viable produit des données
   manquantes et non un résultat d'évaluation.
5. **Un plan logistique arrêté tôt**, notamment pour l'Abitibi-Témiscamingue : qui se déplace, à quelle
   fréquence, avec quelle réserve locale.
6. **Un protocole d'évaluation défini avant la mise en service**, pour que les données extraites soient
   exactement celles qui seront analysées — plutôt que de les reconstituer après coup.
7. **Une communication claire aux usagers** sur ce que la solution est et n'est pas : un suivi à
   distance, pas une surveillance d'urgence.
8. **La disponibilité des équipes de sécurité et de protection des renseignements** de l'Établissement
   pour mener l'EFVP et l'évaluation de sécurité sans devenir le chemin critique du projet.

## 8.2 Principaux risques et mesures d'atténuation

| Risque | Probabilité | Effet | Atténuation |
|---|---|---|---|
| **Recrutement plus lent que prévu** | Élevée | Cohorte insuffisante pour conclure | Démarrer sur 2 clientèles bien ciblées ; élargir progressivement ; modèle commercial au nombre d'usagers actifs réels (document 4) |
| **Fatigue d'alerte** | Élevée | Abandon par les intervenants | Seuils prudents au démarrage, mesure du taux de faux positifs par règle, révisions planifiées |
| **Non-adhésion des usagers** | Élevée | Données manquantes | Simplicité extrême de l'interface, rappels, implication des proches, suivi de l'adhésion comme indicateur en soi |
| **Connectivité insuffisante en Abitibi-Témiscamingue** | Élevée | Mesures perdues ou tardives | Essais terrain **avant** le démarrage, passerelles cellulaires, mémoire tampon, voies de rechange complètes, documentation systématique des barrières |
| **Délais logistiques en région éloignée** | Élevée | Usagers en attente d'équipement | Réserve locale majorée, préconfiguration complète, variante d'installation par les ressources de proximité |
| **Notre délai avant les premiers usagers (4 à 6 mois)** | Certaine | Démarrage plus tardif qu'avec un produit déjà déployé | La construction du cœur clinique est faite ; ce qui reste est l'intégration matérielle, la configuration clinique, l'homologation et les essais terrain. Jalons vérifiables au document 5 |
| **Absence d'usage clinique réel de la plateforme** | Certaine | Des défauts qu'aucun essai automatisé ne révèle apparaîtront en clientèle | C'est le risque résiduel principal, et il ne se traite pas par plus d'essais : démarrage progressif sur un site, cohorte initiale volontairement petite, accompagnement rapproché, capacité de correction rapide |
| **L'homologation de sécurité et l'EFVP deviennent le chemin critique** | Moyenne à élevée | Plateforme prête, mise en service retardée | Ces travaux démarrent en phase 0 et non à la veille du démarrage. C'est désormais le risque de calendrier le plus probable, puisque le développement n'en est plus un |
| **Dépendance à un partenaire matériel non encore confirmé** | Moyenne | Périmètre matériel incertain | Conception indépendante du fabricant ; plusieurs partenaires possibles ; confirmation avant tout appel d'offres |
| **Charge de l'EFVP et de l'homologation** | Moyenne | Retard de mise en service | Démarrage de ces travaux dès la phase 0, pas à la veille du démarrage |
| **Rotation du personnel clinique** | Moyenne | Perte de compétence | Modèle de formation de formateurs, matériel réutilisable, super utilisateurs par équipe |
| **Attentes divergentes entre les deux établissements** | Moyenne | Configurations incompatibles | Protocoles communs par défaut, variantes locales explicites et documentées |
| **Incident de sécurité ou de confidentialité** | Faible | Élevé | Mesures du document 6, notification sous 24 h, essais de sécurité préalables |

## 8.3 Limites fonctionnelles — ce que la solution ne fait pas

Réponse à votre **question 18** (*quels éléments du besoin ne sont pas actuellement couverts ?*),
énoncée sans détour :

| Élément | Situation |
|---|---|
| **Produit de télésurveillance déployé auprès d'usagers** | **Non — et c'est notre limite principale.** La plateforme est construite, vérifiée et démontrable (document 2, section 2.8), mais elle n'a jamais servi un usager réel. Aucune cohorte, aucun établissement en exploitation. Ce qu'aucune suite d'essais ne peut prouver, c'est qu'une personne âgée saura s'en servir chez elle |
| **Protocoles cliniques préconfigurés** par clientèle | Non. Ils sont à définir avec vos équipes ; nous fournissons l'outil et l'accompagnement |
| **Questionnaires validés sous licence** | Non détenus. Intégrables si l'Établissement détient les droits |
| **Fabrication d'objets connectés** | Non. Par partenariat déclaré |
| **Réseau de service logistique à domicile** | Non. Par partenariat ou par les ressources de l'Établissement |
| **Certification ISO 27001 / SOC 2 propre** | Non détenue. Celles de l'hébergeur sont invocables (document 6) |
| **Références en télésurveillance à domicile** | Aucune. Références adjacentes au document 1 |
| **Surveillance continue 24/7 avec centre de réponse** | Non offert. La plateforme génère et priorise les alertes ; leur traitement relève des équipes de l'Établissement, selon ses plages de service |
| **Interface conversationnelle** | **Livrée**, avec **choix du fournisseur d'IA par configuration** — y compris un modèle hébergé par l'Établissement, sans transmission externe. Réserve que nous formulons nous-mêmes : l'invite qui gouverne un moteur *distant* n'a pas été relue par un clinicien, et nous recommandons que cette relecture conditionne son activation. L'assistant **local**, déterministe, est celui que nous proposons pour le démarrage (document 2, section 2.7) |
| **Passerelle SMS et appels téléphoniques automatisés** | Non livrés. Dépendent d'un fournisseur tiers. La passerelle courriel, elle, est livrée et désactivée par défaut |
| **Publication FHIR R4 et flux HL7 v2** | Non livrés. La lecture FHIR d'une identité l'est. Voir document 7, section 7.1 |
| **Authentification multifacteur** | **Livrée et éprouvée** — code temporel RFC 6238, sans réseau, sur le web et sur l'application mobile ; chacun inscrit le sien, l'administration ne peut que le retirer, et ce retrait est journalisé (document 6, section 6.3) |
| **Questions de récupération** | **Livrées**, et délibérément faibles : elles gagent une demande que l'administration achève, elles ne déverrouillent rien (document 6, section 6.3) |
| **Fédération OpenID Connect** | **Adaptateur livré, non vérifié.** Désactivé par défaut ; jamais éprouvé contre un fournisseur réel, et il lui manque la validation de signature du jeton. **Le raccordement demeure une condition préalable à la mise en service clinique** (document 6, section 6.3) |
| **Protocoles cliniques préconfigurés** | Non — inchangé. L'éditeur est livré ; le contenu clinique vous appartient |
| **Détection d'urgence vitale** | Hors périmètre. La solution ne remplace pas le 911 ni un service de téléassistance d'urgence. Ce point doit figurer dans l'information aux usagers |
| **Aide à la décision par intelligence artificielle** | Hors périmètre du pilote |

## 8.4 Limites cliniques

- La télésurveillance **ne remplace pas l'évaluation clinique** : les mesures autodéclarées ou prises
  hors supervision comportent une incertitude que le protocole doit reconnaître.
- La qualité de la mesure dépend de la technique de l'usager (position pour la tension, jeûne pour la
  glycémie, port correct de l'oxymètre). La formation à domicile est déterminante ; l'écart persistera
  malgré tout.
- La détection de chute comporte des **faux négatifs** (chute lente, appareil non porté) et des faux
  positifs. Elle ne peut être présentée comme une garantie de sécurité.
- L'oxymétrie de pouls présente des écarts documentés dans la littérature selon la pigmentation
  cutanée ; les seuils doivent en tenir compte.
- Les seuils individuels supposent une **connaissance de la valeur habituelle** de l'usager, qui
  n'existe qu'après quelques semaines de suivi. Les premières semaines sont donc plus bruyantes en
  alertes — il faut le prévoir plutôt que le subir.

## 8.5 Enjeux spécifiques signalés par l'avis

### Région éloignée (Abitibi-Témiscamingue)

Le facteur limitant n'est ni le logiciel ni la clinique : c'est le **délai de déplacement**. Chaque
installation, remplacement ou récupération est une opération de terrain sur un vaste territoire.
Recommandations : réserve d'équipements positionnée localement ; installation confiée aux ressources de
proximité de l'établissement plutôt qu'à un fournisseur externe ; appareils à transmission cellulaire
directe privilégiés ; essais de couverture cellulaire **par domicile** avant l'attribution ;
acceptation explicite qu'un sous-ensemble d'usagers sera suivi en mode carnet ou par relais
téléphonique, ce qui est un résultat d'évaluation en soi et non un échec.

### Ressources intermédiaires et résidences privées pour aînés

Le personnel de ces milieux n'est ni employé de l'Établissement ni professionnel de la santé. Enjeux :
définition juridique de leur rôle et de leur responsabilité ; rotation élevée du personnel, donc
formation continue plutôt que ponctuelle ; appareils partagés entre résidents, avec risque
d'attribution erronée d'une mesure — d'où la nécessité d'une confirmation de l'identité du résident à
chaque saisie ; exigences de désinfection entre résidents ; consentement du résident distinct de
l'accord du milieu de vie.

### Personnes présentant une déficience physique

Enjeux : préhension et manipulation des appareils (balance à monter, brassard à poser, glucomètre à
piquer) ; lisibilité des affichages ; nécessité fréquente d'un tiers pour la prise de mesure, ce qui
déplace la question du consentement et de la traçabilité ; accessibilité de l'interface (WCAG 2.2 AA,
navigation clavier, lecteur d'écran, taille de police ajustable). Nous recommandons une **évaluation de
la faisabilité de la prise de mesure** au moment de l'inclusion, documentée comme critère.

## 8.6 Responsabilités devant demeurer à l'Établissement

| Responsabilité | Justification |
|---|---|
| Décision clinique, jugement professionnel, traitement des alertes | Relève de l'exercice professionnel |
| Contenu clinique des protocoles, seuils de référence, questionnaires | Responsabilité clinique et scientifique |
| Recrutement, critères d'inclusion et d'exclusion, consentement des usagers | Relation avec l'usager |
| Trajectoire d'escalade et conduite hors plage de service | Organisation des soins |
| Gestion du cycle de vie des comptes des intervenants | Gestion des accès de l'employeur |
| Détermination des durées de conservation | Responsable de la protection des renseignements |
| Conception et conduite de l'évaluation du projet | Coordination par SQ Nord-de-l'Île-de-Montréal — Universitaire |
| Communication institutionnelle aux usagers et aux milieux de vie | Lien de confiance avec la population desservie |

## 8.7 Recommandations au projet (question 20)

Nos recommandations pour améliorer la faisabilité, formulées dans l'esprit exploratoire de votre avis :

1. **Ajouter le tensiomètre à la liste des objets envisagés.** Il est absent de votre section 9 alors
   qu'il est central aux protocoles d'insuffisance cardiaque et d'hypertension. C'est, à notre avis,
   l'omission la plus notable de la liste préliminaire.
2. **Réduire le nombre de clientèles de départ.** Démarrer avec deux clientèles bien caractérisées
   (par exemple MPOC et insuffisance cardiaque) plutôt que huit. Le nombre de protocoles distincts est
   un multiplicateur de complexité de configuration, de formation et d'analyse, sans gain de puissance
   d'évaluation.
3. **Distinguer explicitement deux cohortes territoriales dans le protocole d'évaluation.** Les
   conditions de l'Abitibi-Témiscamingue et de la Capitale-Nationale sont si différentes qu'une
   moyenne combinée masquerait l'essentiel. Le contraste est la véritable valeur de votre montage à
   deux sites.
4. **Faire des essais de connectivité une phase à part entière, préalable au recrutement**, en
   Abitibi-Témiscamingue. Le résultat de ces essais devrait conditionner les critères d'inclusion.
5. **Définir « intervenant actif » et le jeu de données d'évaluation avant la mise en service**, et non
   après. Nous proposons une définition au document 7, section 7.5.3.
6. **Traiter l'aide automatisée comme un volet à évaluer, non comme un acquis.** Elle est désormais
   livrée, ce qui ne la rend pas mûre pour autant : c'est la fonction dont l'usage réel auprès d'une
   clientèle âgée nous est le moins connu. Nous recommandons de démarrer sur l'assistant **local**,
   dont les réponses sont déterministes et ne quittent pas l'établissement, de mesurer ce qu'elle
   évite réellement d'appels à l'équipe, et de conditionner toute activation d'un assistant distant à
   une relecture clinique de son invite.
7. **Prévoir explicitement la conduite hors plage de service.** Un usager dont l'alerte est générée le
   vendredi soir doit savoir ce qui se passe. C'est un enjeu de sécurité et de responsabilité, pas de
   configuration.
8. **Envisager un démarrage progressif plutôt qu'un déploiement synchrone** des deux sites (document 5).
9. **Confier la logistique de proximité aux ressources de l'établissement** en Abitibi-Témiscamingue,
   la plateforme fournissant les listes de travail et le suivi des états. Cette variante réduit
   fortement les délais et les coûts de déplacement.
10. **Séparer contractuellement le pilote de tout engagement ultérieur** : pas de reconduction
    automatique, pas d'engagement de volume, pas de rétention de données. Cela élargit l'éventail des
    fournisseurs capables de répondre et protège la liberté de décision à l'issue de l'évaluation.

## 8.8 Adaptations nécessaires (question 19)

| Adaptation | Ampleur | Moment |
|---|---|---|
| ~~Construction du domaine télésurveillance~~ | — | **Faite** — c'était l'adaptation majeure de notre première réponse |
| Adaptateurs pour chaque famille d'objets connectés retenue | Moyenne, proportionnelle au nombre de familles | Avant la mise en service |
| ~~Authentification multifacteur~~ | — | **Faite** — web et mobile, éprouvée par des essais automatisés |
| Raccordement de la fédération OpenID Connect à votre fournisseur | Faible à moyenne | Avant la mise en service — condition préalable ; l'adaptateur est écrit, l'épreuve contre un fournisseur réel reste à faire |
| Configuration des protocoles cliniques avec vos équipes | Moyenne | Cadrage et validation |
| Essais terrain de connectivité en Abitibi-Témiscamingue | Moyenne | Avant le recrutement |
| Jeux de données et rapports d'évaluation selon votre protocole | Faible | Cadrage — les neuf jeux et les quatre formats sont livrés, l'ajustement reste |
| ~~Accessibilité renforcée~~ | — | **Faite** — WCAG 2.2 AA et SGQRI 008 3.0 vérifiés automatiquement, zéro violation |
| ~~Rôles et vues propres aux RI et RPA~~ | — | **Faits** |
| Regroupement explicite en « programmes » | Faible | Seulement si votre découpage l'exige |
| Passerelle SMS, appels téléphoniques automatisés | Faible chacune, dépendante d'un tiers | En cours de pilote |
| Intégration bidirectionnelle au dossier clinique (FHIR, HL7 v2) | Moyenne | Optionnelle, après le pilote si retenue |

Les lignes barrées figuraient dans notre première réponse et n'ont plus lieu d'être. Nous les laissons
visibles plutôt que de les effacer : l'écart entre les deux versions est en soi une information sur ce
qui a été fait.

# Document 9 — Réponses aux questions particulières

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond à la section 19 de l'avis. Les questions sont reprises dans leur numérotation et leur libellé
d'origine.*

---

### 1. Quels objets connectés pouvez-vous fournir immédiatement ?

**Aucun en propre.** Vina IT Solution ne fabrique ni ne distribue d'appareils médicaux. Les objets
connectés sont fournis par un **partenaire matériel déclaré**, en cours de confirmation à la date de
la présente réponse.

Ce que nous fournissons immédiatement, c'est la **capacité d'intégration**, et elle n'est plus une
intention : la plateforme décode aujourd'hui **sept protocoles de transmission et cinq formats de
trame**, tient une fiche pour dix modèles d'appareils, archive les trames reçues pour diagnostic, et
comporte un **simulateur d'objets connectés** qui émet de véritables trames dans ces formats. Un
adaptateur par famille d'appareils s'ajoute sans que le choix du matériel n'affecte le cœur clinique,
les protocoles, les seuils ou l'historique.

Réserve à énoncer clairement : **aucun appareil médical réel n'a encore été branché.** Ce qui est
éprouvé l'est contre un simulateur. L'écriture de l'adaptateur du matériel effectivement retenu reste
à faire, et c'est l'un des travaux qui déterminent le délai avant les premiers usagers (document 5).

Les familles d'appareils visées, avec nos critères de sélection (homologation Santé Canada,
disponibilité commerciale au Canada, mémoire tampon, transmission cellulaire ou par passerelle,
désinfection compatible avec les protocoles de prévention des infections) sont détaillées au
**document 3**. Les fiches techniques seront transmises dès la confirmation du partenaire. Nous
préférons cette réserve à une liste invérifiable.

### 2. Pouvez-vous fournir une tablette, un téléphone ou une passerelle préconfigurée ?

**Oui, par partenariat.** La configuration que nous recommandons pour ce projet est la **passerelle
cellulaire préconfigurée**, et non la tablette : elle ne demande à l'usager aucune manipulation, aucun
appairage, aucun mot de passe, aucun réseau Wi-Fi. L'usager prend sa mesure, la passerelle fait le
reste.

Une tablette n'est proposée que lorsque le protocole exige des questionnaires ou du contenu éducatif à
l'écran ; elle est alors livrée verrouillée en mode application unique, avec la seule application de la
solution, une interface en français à gros caractères, et une connectivité cellulaire intégrée.

L'usager qui possède déjà un téléphone intelligent peut utiliser l'application mobile — mais la
solution **ne présume jamais** qu'il en possède un.

### 3. Pouvez-vous fournir la connectivité cellulaire ?

**Oui, par partenariat** avec un opérateur, incluse au forfait par usager, sans démarche ni frais pour
l'usager et sans utilisation de sa connexion Internet personnelle.

Réserve importante et vérifiable : aucune connectivité cellulaire ne couvre l'intégralité du territoire
de l'Abitibi-Témiscamingue. Nous recommandons donc un **essai de couverture au domicile** avant
l'attribution des appareils, et des voies de rechange documentées pour les domiciles non couverts
(document 2, section 6). Prétendre une couverture universelle serait inexact.

### 4. Les données sont-elles conservées localement jusqu'au rétablissement de la connexion ?

**Oui, à trois niveaux :**

1. **Dans l'appareil** — la plupart des appareils retenus conservent en mémoire les mesures non
   transmises et les émettent à la reconnexion.
2. **Dans la passerelle** — mémoire tampon chiffrée, avec retransmission automatique et effacement
   après confirmation de réception. La passerelle est alimentée sur batterie de secours, ce qui couvre
   également les pannes de courant.
3. **Dans l'application mobile ou la tablette** — les saisies effectuées hors connexion sont
   conservées localement, chiffrées, et transmises au rétablissement.

Dans tous les cas, la plateforme conserve **deux horodatages distincts** : l'heure réelle de la prise
de mesure et l'heure de réception. Le délai de retransmission devient lui-même une donnée d'évaluation
de la connectivité du territoire (question 12).

### 5. Comment distinguez-vous une mesure non prise d'une mesure non transmise ?

Par la matérialisation d'une **mesure attendue** avant que la mesure ne survienne. Le protocole génère
une occurrence planifiée (paramètre, date, heure, fenêtre de tolérance) pour chaque mesure prescrite.

- L'occurrence échue sans aucune donnée → **mesure non prise**.
- L'occurrence bascule rétroactivement en **mesure prise mais non transmise** dès qu'une donnée portant
  un horodatage à l'intérieur de la fenêtre parvient plus tard (retransmission différée), ou qu'un
  compteur d'appareil, une saisie a posteriori ou un contact avec l'usager l'établit.
- La correction rétroactive est elle-même horodatée et tracée.

Sans ce calendrier d'attendus, une plateforme ne voit que les mesures reçues et ne peut pas faire cette
distinction. C'est une décision d'architecture, prise dès la conception. Voir document 7, section 7.5.2.

**Conséquence pour votre évaluation** : vous pouvez distinguer un problème d'**adhésion** (l'usager ne
prend pas sa mesure) d'un problème de **connectivité ou de matériel** (la mesure est prise mais
n'arrive pas). Ce sont deux constats opposés qui appellent deux décisions opposées.

### 6. Pouvez-vous assurer un service à domicile de l'usager, si requis (incluant la livraison, l'installation, le remplacement, la récupération et la désinfection des équipements) ?

**Pas directement.** Vina IT Solution n'exploite pas de réseau de service à domicile. Deux voies sont
possibles, et nous recommandons la seconde pour le territoire éloigné :

1. **Par partenaire logistique déclaré** — livraison, installation, démonstration, remplacement,
   récupération, désinfection et remise en circulation, sous notre responsabilité contractuelle.
2. **Par les ressources de proximité de l'établissement** — auxiliaires de santé et de services
   sociaux, magasin, transport interne — la plateforme fournissant les listes de travail, les bons de
   livraison et de récupération, le suivi des états et les compteurs de parc. En
   Abitibi-Témiscamingue, cette variante réduit fortement les délais, puisque les déplacements sont
   déjà planifiés.

Dans les deux cas, **la plateforme pilote la logistique** : elle sait quel appareil est chez quel
usager, depuis quand, dans quel état, et ce qui doit être récupéré. Voir document 3, sections 3.4 et
3.5.

### 7. Peut-elle produire le taux de transmissions complètes pour chaque type d'objet ?

**Oui.** Rapport des mesures reçues aux mesures attendues, calculé **par famille d'appareils**, et
décomposable par établissement, territoire, protocole, clientèle, usager et période.

La décomposition par cause est également fournie : transmission complète · transmission partielle ·
transmission tardive (avec le délai) · transmission échouée · mesure non prise. C'est cette
décomposition, plus qu'un taux global, qui permet de distinguer un appareil peu fiable d'un territoire
mal couvert ou d'une clientèle peu adhérente.

### 8. Peut-elle documenter l'utilisation active de la plateforme par les intervenants ?

**Oui.** Sont journalisés : connexions (date, heure, rôle, établissement), fréquence d'utilisation,
usagers consultés, alertes consultées et traitées, tâches réalisées, interventions documentées,
protocoles et questionnaires configurés, durée des sessions.

Indicateurs dérivés fournis : intervenants distincts actifs par semaine et par mois, actions par
intervenant et par type, délai moyen de prise en charge des alertes par intervenant et par équipe,
concentration de la charge de travail. Voir document 7, section 7.5.3.

### 9. Comment définissez-vous un intervenant actif ?

Nous proposons la définition suivante, à convenir avec l'équipe d'évaluation **avant** le démarrage :

> Un **intervenant actif** est un utilisateur qui, au cours d'une **période de référence de 7 jours
> glissants**, a réalisé au moins **une action clinique traçable** : consultation d'un dossier
> d'usager suivi, consultation ou traitement d'une alerte, documentation d'une intervention, envoi
> d'un message à un usager, ou modification d'un protocole ou d'un seuil.

Une ouverture de session sans action ne compte pas : elle mesure la présence, pas l'usage clinique.

La définition est **paramétrable** — période de référence, ensemble d'actions retenues — et les
indicateurs sont recalculés rétroactivement sur les mêmes données brutes si l'équipe d'évaluation
retient un autre seuil. Nous fournissons également, en complément, la distribution du nombre d'actions
par intervenant, qui révèle si l'usage est réparti dans l'équipe ou concentré sur quelques personnes —
information souvent plus utile qu'un décompte d'utilisateurs actifs.

### 10. Peut-elle identifier les usagers ayant maintenu ou interrompu leur suivi ?

**Oui.** Chaque épisode de suivi porte un état explicite, horodaté et attribué, avec l'ensemble des
transitions conservées : suivi actif, suivi terminé comme prévu, suspension temporaire, réactivation,
et les différents motifs d'interruption. La durée effective du suivi, la date et la cause de la sortie
sont extractibles pour chaque usager.

### 11. Peut-elle documenter les motifs d'interruption ?

**Oui**, avec des motifs codifiés reprenant exactement la liste de votre section 17.4 : retrait
volontaire · retrait pour motif clinique · hospitalisation · changement de milieu de vie · problème
d'adhésion · problème technologique · problème de connectivité · perte ou bris de l'équipement ·
décès · fin prévue du suivi.

Chaque motif est accompagné de la date, de l'auteur de la saisie et d'une note libre. La liste des
motifs est configurable si l'équipe d'évaluation souhaite affiner la classification en cours de projet ;
les motifs déjà saisis demeurent inchangés.

### 12. Peut-elle documenter les barrières de connectivité ou d'infrastructure numérique ?

**Oui**, par trois sources convergentes :

1. **Profil déclaré à l'inscription** — appareil mobile possédé, Internet au domicile, qualité du
   signal cellulaire mesurée sur place, littératie numérique, présence d'un proche aidant.
2. **Données observées** — délais de retransmission, épisodes hors connexion et leur durée, taux de
   transmission par domicile, mode de collecte réellement utilisé (automatique, saisie tiers, relais
   téléphonique, carnet).
3. **Motifs d'interruption** codifiés « problème de connectivité » ou « problème technologique ».

Ces données permettent de corréler les résultats cliniques avec les conditions d'infrastructure du
territoire — l'un des objectifs déclarés de votre projet. Voir document 7, section 7.5.4.

### 13. Peut-elle soutenir plusieurs établissements tout en séparant leurs données ?

**Oui, par conception.** Le cloisonnement est appliqué au niveau du domaine et de la persistance, non
par un filtrage d'affichage :

- chaque donnée porte son établissement d'appartenance, non modifiable ;
- toute lecture est portée par un contexte d'autorisation vérifié ; une requête sans contexte
  d'établissement est rejetée ;
- protocoles, questionnaires, tables de référence, rôles, équipes et rapports sont propres à chaque
  établissement, avec partage explicite possible si l'Établissement coordonnateur le décide ;
- **des tests d'architecture automatisés** vérifient à chaque livraison qu'aucun chemin d'accès ne
  contourne l'isolement ;
- seules les extractions destinées à l'équipe de coordination de l'évaluation peuvent, sur autorisation
  explicite, agréger les données des deux établissements.

Voir document 6, section 6.4.

### 14. Quels formats d'extraction sont disponibles ?

| Usage | Formats | État |
|---|---|---|
| Données structurées pour l'évaluation | **CSV, XLSX, JSON** | ● **Livrés** — écrits en flux, ce qui permet d'extraire une longue période sans charger le jeu en mémoire |
| Documents lisibles | **PDF** | ● **Livré** — avec un plafond de lignes explicite au-delà duquel le document renvoie vers le format tabulaire plutôt que de produire un pavé illisible |
| Accès programmatique | **API REST décrite en OpenAPI 3** (173 adresses), authentifiée, filtrable par période et par établissement | ● **Livré** |
| Interopérabilité clinique | **HL7 FHIR R4**, HL7 v2 | ○ **Non livrée** en publication. Seule la *lecture* d'une identité depuis un dossier clinique FHIR l'est. Voir document 7, section 7.1 |
| Extraction récurrente | Dépôt automatique (quotidien, hebdomadaire, mensuel) dans un espace désigné par l'Établissement | ○ **Non livré.** L'extraction est déclenchée par un utilisateur habilité ou par appel programmatique. Le dépôt planifié est un ajout court, que nous proposons de cadrer avec l'équipe d'évaluation |

Neuf jeux de données sont livrés — usagers, mesures attendues, mesures, alertes, interventions,
utilisation, parc, connectivité, consentements — chacun accompagné de son **dictionnaire de données**,
et la pseudonymisation est appliquée par défaut.

**Aucune restriction, aucun quota, aucun frais d'extraction, aucune rétention en fin de contrat.**

Nous corrigeons ici une affirmation d'une version antérieure de cette réponse, qui présentait FHIR R4
parmi les formats d'exportation disponibles. Il ne l'est pas. Nous préférons signaler l'écart que le
laisser découvrir.

### 15. Les données historiques demeurent-elles accessibles après une modification des paramètres ?

**Oui — c'est une propriété d'architecture, pas une option.**

- Les **seuils** sont versionnés : chaque version est datée, attribuée à son auteur et conservée. Une
  alerte conserve de façon immuable le seuil qui s'appliquait au moment de sa génération.
- Les **protocoles** sont versionnés : un usager demeure rattaché à la version en vigueur à son
  inscription ; sa migration vers une nouvelle version est un acte explicite et tracé.
- Les **questionnaires** sont versionnés : une réponse reste liée à la version du questionnaire
  effectivement présentée à l'usager.
- Les **faits cliniques** — mesures, alertes, interventions — sont conservés en écriture seule. Une
  correction crée un nouvel événement de correction ; elle n'écrase jamais l'original.
- Les **appariements appareil ↔ usager** sont historisés : une réattribution ne modifie pas le
  rattachement des mesures antérieures.

Autrement dit, aucune modification de paramétrage effectuée en cours de projet ne peut altérer
rétroactivement les données déjà collectées. C'est une condition de validité de votre évaluation.

### 16. Quel modèle commercial recommandez-vous pour une utilisation clinique de 12 à 14 mois ?

Conformément à votre avis, **aucun prix n'est indiqué ici.** Nous recommandons une structure en quatre
volets :

1. **Forfait de mise en place**, payé par jalons de livraison vérifiables — construction,
   configuration, adaptateurs d'appareils, environnements, essais, mise en service, formation initiale.
2. **Abonnement mensuel par usager actif**, regroupant licence, hébergement, matériel attribué,
   connectivité, soutien à l'usager et logistique. **Le décompte démarre à l'activation du suivi et
   s'arrête à sa clôture, au jour près.**
3. **Licences d'intervenants**, nominatives ou concurrentes au choix de l'Établissement, ajustables en
   cours de projet ; gratuité pour les usagers, les proches aidants et le personnel de RI ou de RPA.
4. **Services professionnels à la demande**, facturés à l'usage réel.

**Matériel en location pour la durée du suivi**, jamais en acquisition : l'Établissement ne conserve
aucun actif en fin de projet.

Ce que nous recommandons d'éviter dans un pilote : engagement de volume minimal ; durée ferme
excédant la durée du pilote ; reconduction automatique ; facturation à la mesure transmise — qui
pénalise mécaniquement les territoires mal connectés, donc l'Abitibi-Témiscamingue ; toute clause de
propriété du fournisseur sur les données.

Les **inducteurs de coûts** sont détaillés au document 4, section 4.3.

### 17. Quelles responsabilités logistiques pouvez-vous assumer ?

| Responsabilité | Assumée |
|---|---|
| Gestion **logique** de l'inventaire : états du parc, attributions, réattributions, compteurs temps réel, listes de travail, bons de livraison et de récupération | **Directement par Vina IT Solution** |
| Détection des appareils inactifs ou en défaut, déclenchement des remplacements | **Directement** |
| Traçabilité complète du cycle attribution → récupération → désinfection → remise en circulation | **Directement** |
| Fourniture, préconfiguration et approvisionnement des appareils | Partenaire matériel |
| Connectivité cellulaire | Partenaire / opérateur |
| Livraison, installation à domicile, récupération physique, désinfection | Partenaire logistique **ou** ressources de proximité de l'établissement |
| Réserve d'équipements et gestion physique du stock | Partenaire matériel |

En résumé : **nous assumons le pilotage et la traçabilité de la logistique, pas les déplacements.**
Voir document 3, section 3.4.

### 18. Quels éléments du besoin ne sont pas actuellement couverts par votre solution ?

Réponse détaillée au **document 8, section 8.3**. En résumé, ne sont pas couverts aujourd'hui :

**Ce qui tient à l'absence d'usage réel — notre limite principale :**

- un produit de télésurveillance **déployé auprès d'usagers**. La plateforme est construite, vérifiée
  et démontrable (document 2, section 2.8), mais **elle n'a jamais servi un usager réel** ;
- des **références** en télésurveillance à domicile.

**Ce qui dépend d'un tiers ou d'une décision qui ne nous appartient pas :**

- la **fabrication** d'objets connectés et la **logistique terrain** — assurées par partenariat ;
- l'**adaptateur** des appareils effectivement retenus, le partenaire n'étant pas confirmé ;
- la **passerelle SMS** et les **appels téléphoniques automatisés** ;
- la **fédération OpenID Connect** et l'**authentification multifacteur**, qui supposent le
  fournisseur d'identité de l'Établissement. Nous les tenons pour une **condition préalable à la mise
  en service clinique** ;
- des **questionnaires validés** sous licence — décision contractuelle avant décision technique ;
- une **certification ISO 27001 ou SOC 2** propre à notre entreprise.

**Ce que nous avons délibérément choisi de ne pas faire pour le pilote :**

- la **publication FHIR R4** et les **flux HL7 v2** : ils supposent un partenaire d'intégration et un
  profil convenu. La lecture FHIR d'une identité, elle, est livrée ;
- des **protocoles cliniques préconfigurés** : ils doivent être définis par vos équipes.

**Ce qui est hors périmètre par nature :**

- un **centre de réponse 24/7** aux alertes ;
- toute fonction de **détection d'urgence vitale** — la solution ne remplace pas le 911.

L'**interface conversationnelle**, annoncée en feuille de route dans notre première réponse, est
désormais **livrée** — avec la réserve clinique que nous formulons nous-mêmes au document 8.

Nous avons choisi de répondre à cette question de façon complète. Dans une démarche dont l'objectif
déclaré est de préciser vos besoins et de préparer un appel d'offres, une liste d'écarts documentée
nous paraît plus utile qu'une réponse universellement affirmative.

### 19. Quelles adaptations seraient nécessaires ?

Détail au **document 8, section 8.8**. La liste s'est raccourcie depuis notre première réponse : la
construction du domaine de télésurveillance, l'accessibilité renforcée, ainsi que les rôles et vues
propres aux RI et aux RPA sont **faits**.

Restent : les **adaptateurs** des familles d'objets connectés retenues ; la **fédération OpenID
Connect** et l'authentification multifacteur ; la **configuration des protocoles cliniques** avec vos
équipes ; les **essais terrain de connectivité** en Abitibi-Témiscamingue ; l'ajustement des jeux de
données à votre protocole d'évaluation. L'intégration bidirectionnelle au dossier clinique informatisé
demeure optionnelle et n'est pas requise pour le pilote.

### 20. Quelles modifications recommanderiez-vous au projet afin d'en améliorer la faisabilité ?

Dix recommandations sont formulées au **document 8, section 8.7**. Les cinq plus déterminantes :

1. **Ajouter le tensiomètre** à la liste des objets envisagés — son absence est l'omission la plus
   notable de la liste préliminaire pour les protocoles cardiaques.
2. **Réduire le nombre de clientèles de départ** à deux bien caractérisées, quitte à élargir ensuite.
   Le nombre de protocoles distincts est un multiplicateur de complexité sans gain d'évaluation.
3. **Analyser les deux territoires séparément** dans le protocole d'évaluation : le contraste entre
   l'Abitibi-Témiscamingue et la Capitale-Nationale est la véritable valeur de votre montage à deux
   sites ; une moyenne combinée le masquerait.
4. **Faire des essais de connectivité une phase préalable au recrutement** en Abitibi-Témiscamingue, et
   conditionner les critères d'inclusion à leur résultat.
5. **Définir « intervenant actif » et le jeu de données d'évaluation avant la mise en service**, pour
   que les données extraites soient exactement celles qui seront analysées.

Nous ajoutons une recommandation de nature contractuelle : **séparer le pilote de tout engagement
ultérieur** — sans reconduction automatique, sans volume minimal, sans rétention de données. Cela
élargit l'éventail des fournisseurs capables de répondre et préserve entièrement votre liberté de
décision à l'issue de l'évaluation.

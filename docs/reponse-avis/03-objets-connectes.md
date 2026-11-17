# Document 3 — Objets connectés et logistique

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond aux sections 9 et 18.3 de l'avis.*

---

## 3.1 Déclaration préalable

Vina IT Solution **ne fabrique pas d'appareils médicaux** et **n'exploite pas de réseau de service à
domicile**. Nous fournissons directement la plateforme, son hébergement, les adaptateurs
d'intégration des appareils, la formation et le soutien fonctionnel. La fourniture des objets
connectés, de la connectivité cellulaire et de la logistique terrain est assurée **par partenariat
déclaré**, conformément à la section 11 de votre avis qui permet expressément ce mode de prestation.

En conséquence, nous répondons ici en deux temps :

1. **Ce que la plateforme sait faire** avec les objets connectés — vérifiable, indépendant du choix du
   partenaire ;
2. **Les critères de sélection des appareils** que nous appliquons, et le modèle de responsabilités
   logistiques proposé.

Nous ne nommons pas de modèles d'appareils pour lesquels nous ne pouvons pas produire aujourd'hui la
fiche technique et le statut d'homologation. Les fiches techniques exigées à votre section 20 seront
transmises dès la confirmation du partenaire, et en tout état de cause avant tout appel d'offres. Nous
préférons cette réserve à une liste séduisante mais invérifiable.

## 3.2 Capacités de la plateforme à l'égard des objets connectés

| Capacité | Réponse |
|---|---|
| Intégrer des appareils de **plusieurs fabricants** | **Oui, par conception, et la chaîne est livrée.** Sept protocoles de transmission et cinq formats de trame sont décodés, dix modèles d'appareils sont fichés, les trames reçues sont archivées pour diagnostic, et un **simulateur d'objets connectés** émet de véritables trames dans ces formats. Chaque famille s'intègre par un adaptateur distinct ; le cœur clinique ne connaît que des mesures normalisées (paramètre, valeur, unité, horodatage, appareil source, mode de collecte). **Réserve : aucun appareil médical réel n'a encore été branché** — ce qui est éprouvé l'est contre le simulateur |
| Substituer un appareil par un équivalent | **Oui.** Un changement d'appareil ne change ni le protocole, ni les seuils, ni l'historique : la mesure reste comparable, la traçabilité conserve l'appareil réellement utilisé |
| Recevoir des mesures par plusieurs modes de transmission | Bluetooth vers passerelle ou téléphone, cellulaire direct, Wi-Fi, interface fournisseur (API du fabricant), saisie manuelle |
| Associer une mesure au **bon usager** | Appariement appareil ↔ usager enregistré à l'attribution, avec numéro de série ; toute mesure d'un appareil non apparié est mise en quarantaine et signalée plutôt que rattachée par défaut |
| Détecter une **mesure attendue non reçue** | Oui — la plateforme matérialise un calendrier de mesures attendues issu du protocole (voir document 7) |
| Conserver les mesures hors connexion et les retransmettre | Oui, côté appareil ou passerelle selon le matériel retenu ; la plateforme conserve **l'heure réelle de la mesure** distincte de l'heure de réception |
| Documenter le **mode de collecte** de chaque mesure | Automatique · saisie usager · saisie proche · saisie personnel RI/RPA · saisie intervenant · relais téléphonique · carnet |
| Gérer l'inventaire logique du parc | Oui — appareils actifs, de réserve, réattribués, en réparation, perdus, retirés (voir 3.5) |

## 3.3 Objets connectés envisagés et critères de sélection

Pour chacun des objets de votre section 9, voici le paramètre attendu, le mode de transmission visé et
notre exigence de sélection.

| Objet | Paramètres recueillis | Transmission visée | Exigences de sélection |
|---|---|---|---|
| Thermomètre | Température corporelle | Bluetooth → passerelle | Homologué Santé Canada (instrument médical), lecture sans contact ou auriculaire, usage simple |
| Balance | Poids, variation de poids | Bluetooth → passerelle | Homologué, plateau large et antidérapant, portée adaptée y compris bariatrique |
| Oxymètre de pouls | SpO₂, fréquence cardiaque | Bluetooth → passerelle | Homologué, précision documentée, validation sur peaux foncées documentée par le fabricant |
| Glucomètre | Glycémie capillaire | Bluetooth → passerelle | Homologué, bandelettes disponibles au Québec, gestion des consommables |
| Pilulier intelligent | Ouverture de compartiment, prise ou omission, rappel sonore | Cellulaire direct ou Bluetooth | Autonomie élevée, rappel sonore et lumineux, capacité hebdomadaire minimale |
| Détecteur de chute | Détection de chute, appel d'aide, port ou non-port | Cellulaire direct | Autonomie ≥ 30 jours, résistance à l'eau, bouton d'appel, port au poignet ou en pendentif |
| Capteur de mouvement | Présence, activité, absence de mouvement prolongée, cycle jour/nuit | Passerelle | Sans caméra ni microphone — exigence de vie privée non négociable ; installation sans travaux |
| Passerelle cellulaire | Concentration et retransmission des mesures | Cellulaire (LTE-M / 4G) | Préconfigurée, sans intervention de l'usager, mémoire tampon, autonomie sur batterie en cas de panne de courant |
| Tension artérielle *(ajout proposé)* | Systolique, diastolique, pouls | Bluetooth → passerelle | Homologué ; **indispensable** aux protocoles d'insuffisance cardiaque et d'hypertension, absent de votre liste préliminaire |
| Interface conversationnelle | Collecte guidée, rappels | Logicielle | Traitement en français, aucune donnée de voix conservée hors Québec — voir document 8 |

**Exigences transverses appliquées à tout appareil retenu** : homologation ou autorisation Santé
Canada lorsque le statut d'instrument médical s'applique ; disponibilité commerciale confirmée au
Canada ; mémoire tampon et retransmission ; mise à jour du micrologiciel signée et vérifiée ;
appariement sans saisie technique par l'usager ; procédure de désinfection compatible avec les
protocoles de prévention des infections de l'Établissement ; interface d'accès aux données documentée
et non exclusive à un service infonuagique hors Québec.

**Documentation par appareil** — les 24 renseignements exigés à votre section 9 (fabricant, modèle,
statut commercial, statut d'homologation, paramètres, précision, fréquence, transmission,
connectivité, compatibilité, hors connexion, mémoire et retransmission, autonomie, appariement,
accessoires et consommables, installation, entretien, désinfection, délai de remplacement, durée de vie,
micrologiciel, cybersécurité, options sans téléphone ni Internet) seront fournis sous forme de fiche
normalisée, une par appareil, dès la confirmation du partenaire.

## 3.4 Modèle de responsabilités logistiques

Modèle proposé, à ajuster avec l'Établissement. **V** = Vina IT Solution · **P** = partenaire matériel
et logistique · **É** = établissement participant.

| Activité | V | P | É |
|---|:-:|:-:|:-:|
| Fourniture et préconfiguration des appareils | | ● | |
| Fourniture de la connectivité cellulaire et des passerelles | | ● | |
| Appariement logique appareil ↔ usager dans la plateforme | ● | | ○ |
| Livraison au domicile de l'usager | | ● | |
| Installation et démonstration à l'usager | | ● | ○ |
| Soutien technique de premier niveau à l'usager (appareils) | | ● | |
| Soutien fonctionnel de la plateforme (intervenants et usagers) | ● | | |
| Remplacement en cas de bris ou de défectuosité | | ● | |
| Récupération en fin de suivi | | ● | ○ |
| Désinfection et remise en circulation | | ● | |
| Gestion physique de l'inventaire et de la réserve | | ● | |
| Gestion logique de l'inventaire (états, réattribution, compteurs temps réel) | ● | | |
| Recrutement, consentement et décision clinique | | | ● |
| Configuration des protocoles et des seuils | ● | | ● |
| Traitement des alertes et intervention clinique | | | ● |

● responsable · ○ contribue

**Ce que nous pouvons assumer directement, sans partenaire** : la plateforme, l'hébergement, les
adaptateurs d'appareils, la gestion logique de l'inventaire, la configuration, la formation, le soutien
fonctionnel, l'extraction des données.

**Ce qui exige un partenaire ou l'établissement** : tout ce qui touche le matériel physique et le
déplacement au domicile de l'usager.

Une variante est possible et mérite d'être considérée par l'Établissement : **confier la logistique
terrain aux ressources de proximité de l'établissement participant** (auxiliaires de santé et de
services sociaux, magasin, transport interne), la plateforme fournissant les listes de travail, les
bons de livraison et de récupération et le suivi des états. Cette variante réduit fortement les délais
en Abitibi-Témiscamingue, où un fournisseur externe doit couvrir de très grandes distances.

## 3.5 Gestion de l'inventaire, bris, pertes et fin d'utilisation

**États du parc suivis par la plateforme** : en stock (réserve) · attribué · actif · inactif (mesure
absente au-delà d'un seuil) · en défaut technique · en réparation · perdu · en récupération · en
désinfection · remis en circulation · retiré définitivement.

| Situation | Traitement |
|---|---|
| **Bris ou défectuosité** | Signalement par l'usager, l'intervenant ou détection automatique (absence de transmission). Envoi d'un appareil de remplacement depuis la réserve, réappariement dans la plateforme, continuité de l'épisode de suivi sans perte d'historique |
| **Perte** | Désappariement, marquage de l'état, journalisation du motif ; l'événement est comptabilisé comme donnée d'évaluation (barrière technologique) |
| **Réserve** | Recommandation : **de l'ordre de 10 à 15 % du parc actif** par famille d'appareils, davantage pour les appareils à consommables et pour le territoire éloigné, où le délai de remplacement est le facteur limitant |
| **Fin d'utilisation** | Séquence tracée : clôture de l'épisode → fin du décompte de facturation par usager → ordre de récupération → récupération → désinfection → contrôle de fonctionnement → retour en réserve ou retrait. Chaque étape est horodatée |
| **Transfert d'un usager à un autre** | Pris en charge : désappariement, désinfection, réappariement. L'historique reste rattaché à l'usager qui a produit la mesure, jamais transféré |
| **Fin de projet** | Plan de retrait complet : arrêt des protocoles, récupération de l'ensemble du parc, effacement sécurisé des données résidentes sur les appareils et les passerelles, attestation de destruction |

## 3.6 Contrat technique de raccordement d'un appareil

Cette section répond à la question que se pose un fabricant ou un intégrateur : **par où une mesure
entre-t-elle ?** Elle est documentée dans le produit lui-même, à l'écran « Connecter un appareil »,
dont les tables de référence sont **engendrées depuis le code** — une documentation recopiée
devient fausse à la première évolution, et une documentation d'intégration fausse fait perdre des
heures à qui la croit avant de soupçonner le document.

### Deux chemins d'entrée, et une distinction qui protège le dossier

| Adresse | Qui l'appelle | Qui désigne la personne mesurée |
|---|---|---|
| `POST /api/objets-connectes/trames` | Appareil, passerelle, relais du fabricant | **L'appairage**, à partir du numéro de série |
| `POST /api/ingestion/mesures` | Système déjà autorisé (application de l'usager, saisie assistée en RI-RPA, relais téléphonique, report de carnet) | **L'appelant**, qui en porte la responsabilité |

> **Pourquoi la distinction.** Un appareil qui pourrait nommer la personne mesurée permettrait, en
> changeant un identifiant dans une trame, d'écrire une saturation au dossier de quelqu'un d'autre.
> Le numéro de série ne vaut que ce que l'appairage en dit — et l'appairage est un geste tracé, posé
> par une personne habilitée.

### Transport et protocoles

**HTTPS, port 443** — aucun autre port n'est ouvert vers la plateforme : ni MQTT direct, ni port
propriétaire. Une passerelle ou un relais de fabricant traduit son protocole radio en cet appel.

| Protocole radio | Passerelle requise |
|---|---|
| Bluetooth Low Energy (profils de santé GATT) | Oui |
| LoRaWAN | Oui |
| Zigbee | Oui |
| MQTT sur LTE-M ou NB-IoT | Non (cellulaire direct) |
| Rappel HTTPS du fabricant | Non |
| Relais humain ou vocal | Non |

### Formats décodés

`GATT_BINAIRE` (IEEE-11073 SFLOAT/FLOAT) · `CAYENNE_LPP` · `ZCL_IAS_ZONE` (Zigbee) ·
`JSON_TELESOIN` · `JSON_FABRICANT` (avec table de correspondance).

La charge utile binaire est transmise en **hexadécimal**, non en base64 : elle se relit octet par
octet lorsqu'on cherche pourquoi une trame n'a pas été décodée, ce que le base64 interdit.

### Configuration réseau d'une passerelle

Les capteurs Bluetooth, Zigbee et LoRaWAN ne joignent jamais la plateforme : ils parlent à une
**passerelle**, et c'est elle qui se configure. Un appareil cellulaire ou un relais de fabricant se
configure directement.

| Paramètre | Valeur | Raison |
|---|---|---|
| Adresse de dépôt | `https://<nom-du-serveur>/api/objets-connectes/trames` | Le certificat est délivré **au nom** : une adresse IP fait échouer la validation TLS, et elle change à chaque redéploiement |
| Port | 443 (HTTPS) | Aucun autre port n'est ouvert vers la plateforme |
| Sortie réseau | 443/TCP sortant | **Aucune entrée n'est requise** : la passerelle appelle, elle n'est jamais appelée — donc ni redirection de port, ni adresse IP publique, ni règle entrante au pare-feu de la résidence |
| Résolution de noms | DNS de la résidence, ou public | Sans elle, le nom du serveur ne mène nulle part |
| Horloge | Synchronisée (NTP) | Voir ci-dessous |
| Mandataire | Selon l'établissement | En résidence ou en CHSLD, la sortie passe souvent par un mandataire : il doit laisser passer le nom sans interception TLS |

> **Adresse fixe sur le réseau local** : jamais nécessaire pour joindre la plateforme. Elle ne se
> justifie qu'à l'intérieur du domicile — réserver l'adresse au routeur évite qu'un technicien la
> cherche à chaque intervention. Ce choix appartient au réseau hôte.

> ⚠️ **L'horloge est le paramètre le plus souvent négligé, et le plus coûteux.** Une mesure porte
> son heure de prise, et la plateforme **refuse** une heure située dans le futur : une passerelle
> dont l'horloge avance voit ses mesures rejetées, sans que rien à l'écran n'explique pourquoi. Une
> horloge en retard les inscrit au mauvais moment — et les seuils sont évalués sur ces heures-là.

**Vérification depuis la passerelle**, en une commande :

```bash
curl -sS -o /dev/null -w '%{http_code}\n' \
  https://<nom-du-serveur>/api/objets-connectes/trames \
  -X POST -H 'Content-Type: application/json' -d '[]'
```

Une réponse **`401`** est un bon signe : le nom se résout, le certificat est accepté, le serveur
répond — il ne manque que l'authentification. C'est ce qui distingue un défaut de réseau d'un
identifiant refusé, et cela s'établit avant de quitter les lieux.

### Codification et horodatage

Chaque paramètre porte son **code LOINC** — SpO₂ `59408-5`, poids `29463-7`, glycémie `2339-0`,
température `8310-5`, tension systolique `8480-6` — c'est lui qui fait foi hors de la plateforme.

L'**heure de prise** gouverne le rapprochement et l'évaluation des seuils, jamais l'heure de
réception : une passerelle qui revient en ligne après trois jours de coupure retransmet son tampon,
et ses mesures s'inscrivent aux heures où elles ont réellement été prises.

### Description de l'interface

L'interface de programmation est décrite en **OpenAPI 3**, engendrée depuis les contrôleurs — elle
ne peut donc pas dériver du code. Elle est **authentifiée et réservée aux habilitations
d'intégration** : elle cartographie des adresses qui manipulent des renseignements de santé, et la
publier n'aiderait aucun intégrateur légitime — ceux-ci ont un compte — tout en facilitant le
travail de qui cherche une prise. Ce qu'un fabricant doit connaître sans compte est précisément ce
que décrit la présente section.

---

## 3.7 Compatibilité avec les appareils de tiers

La plateforme accepte trois voies d'intégration, ce qui permet à l'Établissement de ne pas être captif
d'un fournisseur matériel :

1. **Adaptateur direct** — l'appareil ou la passerelle transmet vers notre interface d'ingestion selon
   un contrat documenté ;
2. **Adaptateur d'interface fabricant** — nous consommons l'interface de programmation du fabricant
   lorsqu'elle existe et que les données demeurent accessibles sans restriction contractuelle ;
3. **Import structuré** — reprise de mesures en CSV, XLSX ou JSON pour les appareils sans interface.

Un appareil déjà détenu par l'usager ou par l'Établissement peut être intégré par l'une de ces voies,
sous réserve d'une vérification de la fiabilité de la mesure et de la traçabilité de son origine.

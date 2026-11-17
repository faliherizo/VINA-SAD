# Objets connectés — protocoles, formats et intégration

Réponse à la [section 9 de l'avis](appel-interet-20260459AI.md) : objets et technologies envisagés,
et ce que la plateforme sait réellement en faire.

**Date** : 18 août 2026 · **Vérifié par** : 69 tests de domaine sur trames réelles, 13 scénarios HTTP
sur la pile en conteneurs, 9 scénarios de bout en bout sur navigateur.

---

## 1. Ce qui a été construit

La plateforme sait **déclarer un modèle d'appareil, son protocole et son format de message**, puis
décoder ce qu'il transmet. Quatre décodeurs couvrent les formats publics du marché ; un simulateur
produit de vraies trames pour chacun.

| Ce que l'avis demande | Ce qui existe |
|---|---|
| Connecter ses objets à l'application | Appairage d'un appareil au dossier d'un usager, avec clôture motivée |
| Définir le protocole de communication | Sept protocoles déclarables, chacun sachant s'il exige une passerelle au domicile |
| Définir le format de message | Cinq formats, chacun avec son décodeur et ses tests |
| Fiche par appareil (23 rubriques) | Déclarée à côté du décodeur, exposée à l'écran, engendrée — non recopiée |
| Intégrer plusieurs fabricants | Le format `JSON_FABRICANT` accepte la table de correspondance d'un fabricant qui ne réécrira pas son micrologiciel |

---

## 2. Protocoles et formats retenus

Les formats retenus sont **publics et vérifiables**. C'est ce qui rend l'intégration éprouvable : les
trames décodées suivent des spécifications publiées, non une documentation sous entente de
confidentialité.

| Protocole | Format | Spécification | Appareils |
|---|---|---|---|
| Bluetooth Low Energy | Trame binaire GATT | Profils de santé du Bluetooth SIG | Thermomètre, balance, oxymètre, glucomètre, tensiomètre |
| ISO/IEEE 11073 | Trame binaire GATT | Spécialisations 10404, 10408, 10415, 10417 | Appareils homologués en milieu clinique |
| LoRaWAN | Cayenne Low Power Payload | myDevices / IPSO Alliance | Capteur de mouvement |
| Zigbee | Grappe IAS Zone 0x0500 | Zigbee Cluster Library | Détecteur de chute, capteur d'ouverture |
| MQTT sur LTE-M ou NB-IoT | JSON du fabricant | Propre au fabricant | Pilulier intelligent |
| Rappel HTTPS | JSON normalisé | Propre à la plateforme | Pendentif d'appel avec détection de chute |
| Relais humain ou vocal | JSON normalisé | — | Interface conversationnelle, relais téléphonique |

### 2.1 Services et caractéristiques Bluetooth utilisés

| Service | UUID | Caractéristique décodée | UUID |
|---|---|---|---|
| Health Thermometer | `0x1809` | Temperature Measurement | `0x2A1C` |
| Weight Scale | `0x181D` | Weight Measurement | `0x2A9D` |
| Pulse Oximeter | `0x1822` | PLX Spot-Check Measurement | `0x2A5E` |
| Glucose | `0x1808` | Glucose Measurement | `0x2A18` |
| Blood Pressure | `0x1810` | Blood Pressure Measurement | `0x2A35` |

Les valeurs sont en **IEEE-11073 SFLOAT** (16 bits) ou **FLOAT** (32 bits) : un exposant décimal
signé et une mantisse signée, non un flottant IEEE-754. Les confondre produit des mesures
plausibles et fausses.

### 2.2 Types Cayenne LPP décodés

| Type | Octet | Taille | Résolution | Usage |
|---|---|---|---|---|
| Digital Input | `0x00` | 1 | — | Détection de mouvement |
| Presence | `0x66` | 1 | — | Détection de mouvement |
| Temperature | `0x67` | 2 | 0,1 °C signé | Ambiance |
| Accelerometer | `0x71` | 6 | 0,001 g par axe | Détection de chute, par la norme du vecteur |

Les types mesurés mais sans usage clinique — humidité, pression, position — sont **sautés, non
refusés** : un capteur qui joint sa tension de batterie ne doit pas faire perdre la détection de
mouvement transmise dans la même trame.

---

## 3. Trois décisions qui portent le reste

### AD-27 — le protocole et le format sont deux choses distinctes

Le protocole dit *comment la trame arrive*, le format *comment elle se lit*. Les deux sont
indépendants : une trame GATT peut être relayée par MQTT, un capteur LoRaWAN peut émettre du JSON.
Les confondre — un seul champ « type d'appareil » — obligerait à réécrire un décodeur chaque fois
qu'un fabricant change de transport sans changer ses données.

### AD-28 — l'usager est déduit de l'appairage, jamais fourni par l'appareil

Une trame ne porte que le numéro de série de l'appareil. C'est l'appairage qui dit à qui elle
appartient. Un appareil qui connaîtrait son porteur serait un appareil dont la perte divulgue une
identité ; un point d'entrée qui accepterait l'usager de l'appelant serait un point d'entrée dont la
compromission permet d'écrire au dossier de n'importe qui.

Deux règles en découlent :

- **un seul appairage actif par appareil**, garanti par un index unique partiel en base et non par le
  seul code — deux trames simultanées pourraient sinon créer deux appairages concurrents ;
- **l'appairage se clôt, il ne se supprime pas**. Les mesures reçues pendant sa validité restent
  attribuables, ce qu'une suppression rendrait impossible à reconstituer.

### AD-29 — la trame brute est conservée, décodée ou non

L'archivage précède le décodage et survit à son échec. C'est ce qui permet, des mois plus tard, de
rejouer une trame après correction d'un défaut de décodeur : sans elle, une erreur est définitive et
les mesures fausses qu'elle a produites restent au dossier sans moyen de les rétablir. L'archivage
consigne aussi le **sort** de la trame — décodée, refusée, appareil inconnu —, ce qui répond à la
question la plus fréquente de l'exploitation : pourquoi les mesures de cet usager n'arrivent-elles
pas ?

---

## 4. Le simulateur, et pourquoi il encode réellement

Le simulateur n'est pas un double de test. Il **encode** une valeur dans le format déclaré par le
modèle — un SFLOAT IEEE-11073 pour un oxymètre Bluetooth, un triplet Cayenne LPP pour un capteur
LoRaWAN — et la trame produite traverse ensuite le décodeur de production, sans chemin réservé.

Cet aller-retour est ce qui donne sa valeur à l'exercice. Un jeu de trames écrites à la main
n'éprouve que le décodeur, et énonce donc deux fois la même compréhension du format — juste ou
fausse. Encoder puis décoder éprouve la **symétrie** des deux sens, et c'est là que se logent les
erreurs d'exposant, d'ordre des octets et de résolution : celles qui ne se signalent pas.

Il sert trois usages au-delà des tests :

- **essais avant réception du matériel** — l'intégration ne dépend pas du calendrier de livraison ;
- **démonstration à l'Établissement** sans appareil physique ;
- **diagnostic d'un domicile silencieux**, où l'on ignore si le défaut vient de l'appareil, du réseau
  ou de la plateforme. Le simulateur montre la trame attendue, ce qui tranche sans déplacer personne.

---

## 5. L'usager sans téléphone intelligent ni Internet

L'avis pose explicitement la question. Trois modèles du catalogue y répondent sans rien exiger du
domicile :

| Modèle | Pourquoi il convient |
|---|---|
| Pilulier cellulaire | LTE-M ou NB-IoT, carte SIM intégrée |
| Pendentif d'appel avec détection de chute | LTE-M avec repli 2G, carte SIM intégrée |
| Relais vocal | Ligne téléphonique ordinaire, fixe ou mobile |

Les appareils Bluetooth, LoRaWAN et Zigbee exigent une passerelle. C'est une **donnée logistique, pas
une exclusion** : l'établissement livre alors une passerelle cellulaire avec l'appareil. L'écran
distingue les deux cas d'un coup d'œil, et le catalogue se filtre sur ce critère.

---

## 6. Ce que ce travail n'affirme pas

**L'homologation.** Le statut auprès de Santé Canada est porté comme « à confirmer auprès du
fabricant » partout où il n'a pas été vérifié pièce en main. Un champ affirmant « homologué » sans
référence vérifiable serait pire qu'un champ vide : il dispenserait de poser la question avant un
déploiement clinique. Les tests vérifient d'ailleurs qu'aucun modèle du catalogue ne l'affirme.

**Les caractéristiques annoncées.** Précision, autonomie et durée de vie sont celles déclarées par
les fabricants, non des mesures indépendantes.

**Les modèles nommés.** Le catalogue décrit des appareils *conformes aux profils publics*, non des
références commerciales précises. Le choix des références relève de l'appel d'offres qui suivra
l'avis d'intérêt ; ce qui est démontré ici, c'est que la plateforme décode les formats que ces
appareils émettent.

**Ce qui n'est pas fait** : la pile Bluetooth elle-même. La plateforme décode la trame que lui
remet une passerelle ou un téléphone ; elle ne parle pas directement à l'appareil. C'est le partage
habituel, et c'est ce qui permet d'accepter des appareils de plusieurs fabricants sans dépendre
d'aucun.

---

## 7. Vérification

| Ce qui est éprouvé | Comment |
|---|---|
| Décodage de chaque format | 44 cas sur trames hexadécimales écrites à la main, calcul en commentaire |
| Symétrie encodage ↔ décodage | 25 cas d'aller-retour, sur les 10 modèles du catalogue |
| Appairage et fiche | 25 cas d'invariantes de domaine |
| Chaîne complète par HTTP | 13 scénarios sur la pile réelle : catalogue, appairage, simulation, dépôt, archivage, clôture |
| Écran | 9 scénarios de bout en bout, dont l'accessibilité WCAG 2.1 AA fiche dépliée |

Vérification sur la pile réelle, base neuve :

```
Catalogue          10 modèles, 3 autonomes sans passerelle
Appairage          201
Simulation 88 %    0158006800EA0708120D1A27
Dépôt              2 mesures · 1 alerte · SATURATION_OXYGENE, FREQUENCE_CARDIAQUE
Capteur LoRaWAN    1 mesure · ACTIVITE
Pilulier           PRISE_MEDICAMENT
Archivage          trame conservée, résultat DECODEE
```

La désaturation simulée à 88 % a bien traversé le moteur de règles et produit une alerte : la chaîne
va de l'octet reçu à l'alerte affichée, sans raccourci.

---

## Sources

- [Bluetooth SIG — UUID de services assignés](https://bitbucket.org/bluetooth-SIG/public/raw/main/assigned_numbers/uuids/service_uuids.yaml)
- [Bluetooth SIG — UUID de caractéristiques assignées](https://bitbucket.org/bluetooth-SIG/public/raw/main/assigned_numbers/uuids/characteristic_uuids.yaml)
- [Bluetooth SIG — Glucose Service v1.0.1](https://www.bluetooth.com/wp-content/uploads/Files/Specification/HTML/GLS_v1.0.1/out/en/index-en.html)
- [Bluetooth SIG — Generic Health Sensor Design Guide](https://www.bluetooth.com/wp-content/uploads/2024/03/GenericHealthSensorGuide_INFO_v2-1.pdf)
- [ISO/IEEE 11073-10404 — Pulse oximeter](https://www.iso.org/standard/84775.html)
- [IEEE 11073-10417 — Glucose meter](https://standards.ieee.org/standard/11073-10417-2011.html)
- [myDevices — Cayenne Low Power Payload](https://github.com/myDevicesIoT/cayenne-docs/blob/master/docs/LORA.md)
- [The Things Stack — CayenneLPP](https://www.thethingsindustries.com/docs/integrations/payload-formatters/cayenne/)
- [NXP — IAS Zone cluster](https://mcuxpresso.nxp.com/mcuxsdk/25.09.00/html/middleware/wireless/zigbee/Docs/JNUG3132/IAS_Zone_cluster/topics/ias_zone_cluster.html)
- [SmartThings — IASZone cluster](https://developer.smartthings.com/docs/edge-device-drivers/zigbee/generated/clusters/IASZone.html)

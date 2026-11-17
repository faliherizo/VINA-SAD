# Simulateur d'objets connectés — VINA TÉLÉSOIN

Application autonome qui **imite des appareils réels** et envoie leurs trames à la plateforme, comme
le ferait une passerelle au domicile d'un usager.

Elle est délibérément **séparée du serveur** : rien n'est partagé, ni code ni bibliothèque. Les
octets sont produits en Python à partir des spécifications publiques, et décodés en Java par la
plateforme. C'est ce qui donne sa valeur à ce qu'elle éprouve — un encodeur écrit à côté de son
décodeur partagerait ses erreurs, et une trame malformée des deux côtés paraîtrait correcte.

Aucune dépendance : bibliothèque standard de Python 3.11 ou plus.

## Ce qu'elle sert à faire

1. **Valider le connecteur.** Un appareil réel serait-il compris ? Appairage, décodage, mesure
   enregistrée, alerte déclenchée — la chaîne entière, depuis l'extérieur du serveur.
2. **Faire vivre une démonstration** sans matériel, en produisant un flux continu de mesures.
3. **Rejouer un scénario clinique.** Une dégradation progressive montre *à quel moment* la
   plateforme s'en aperçoit — ce qu'un jeu de données figé ne montre jamais.

## Appareils simulés

| Nom | Modèle du catalogue | Protocole | Ce qu'il transmet |
|---|---|---|---|
| `oxymetre` | `BLE-OXYMETRE-GENERIQUE` | GATT `0x2A5E`, SFLOAT | Saturation, fréquence cardiaque |
| `balance` | `BLE-BALANCE-GENERIQUE` | GATT `0x2A9D`, pas de 5 g | Poids |
| `thermometre` | `BLE-THERMO-GENERIQUE` | GATT `0x2A1C`, FLOAT 32 bits | Température |
| `tensiometre` | `BLE-TENSIOMETRE-GENERIQUE` | GATT `0x2A35` | Tensions systolique et diastolique |
| `glucometre` | `BLE-GLUCOMETRE-GENERIQUE` | GATT `0x2A18`, mol/L | Glycémie |
| `mouvement` | `LORA-MOUVEMENT-LPP` | Cayenne LPP | Présence, température ambiante |
| `chute` | `ZIGBEE-CHUTE-IAS` | Zigbee IAS Zone `0x0500` | Chute, pile faible |
| `pilulier` | `CELL-PILULIER-JSON` | JSON du fabricant | Ouverture d'un compartiment |
| `bouton` | `CELL-CHUTE-WEBHOOK` | JSON de la plateforme | Appui, battement de vie |

Les valeurs binaires sont produites aux formats réels — IEEE-11073 pour Bluetooth, entiers signés de
poids fort en premier pour Cayenne LPP, état sur seize bits pour IAS Zone. Le glucomètre transmet
volontairement sa concentration en mol/L : c'est le piège classique de ce profil, et si la conversion
du serveur était fausse, la glycémie serait mille fois trop basse et aucune alerte ne partirait.

## Emploi

La pile doit tourner (`docker compose up -d` dans `telesoin/`).

```bash
cd telesoin/simulateur-objets

# Un appareil, une trame
./simulateur.py --appareil oxymetre --usager 11111111-1111-4111-8111-111111111111 --une-fois

# Tout le parc, en continu, toutes les dix secondes
./simulateur.py --tout --usager 11111111-1111-4111-8111-111111111111 --periode 10

# Dégradation progressive : la saturation baisse jusqu'à déclencher les alertes
./simulateur.py --appareil oxymetre --appareil balance \
    --usager 11111111-1111-4111-8111-111111111111 \
    --scenario degradation --cycles 8 --periode 1 --graine 7
```

Les appareils sont **appairés au démarrage**, sauf avec `--sans-appairage`. Leur numéro de série
dépend du type d'appareil, jamais de sa position dans la liste : l'appairage d'une exécution vaut
donc pour les suivantes.

`--graine` rend une exécution reproductible à l'identique — indispensable pour rejouer un scénario
qui a produit un résultat surprenant.

Le programme **sort en erreur si une trame est refusée**, de sorte qu'une intégration continue s'en
aperçoive au lieu de conclure au succès sur un flux entièrement rejeté.

## Ce qu'il a trouvé

Dès sa première exécution, trois écarts entre ce qu'un appareil réel envoie et ce que la plateforme
acceptait :

| Constat | Cause | Suite donnée |
|---|---|---|
| Le capteur de mouvement était refusé | Sa trame porte la température ambiante à côté de la présence ; le modèle ne déclare que l'activité, et la trame entière était rejetée | La plateforme **ignore les paramètres supplémentaires** et ne refuse que si aucun n'est déclaré — un micrologiciel qui ajoute une voie ne fait plus taire l'appareil |
| Le détecteur de chute était refusé | Sans champ `typeZone`, le décodeur supposait « mouvement » : l'alarme d'une chute devenait une activité que le modèle ne recueille pas | Le type de zone se **déduit du modèle** quand le capteur ne le déclare pas |
| Le pilulier était refusé | Le simulateur employait le vocabulaire de la plateforme sur un modèle en JSON *du fabricant* | Corrigé dans le simulateur : c'est le vocabulaire du fabricant qui s'applique, et « compartiment ouvert » n'est pas « médicament pris » |
| Le pilulier était refusé une fois sur dix | Quand le compartiment n'était pas ouvert, le simulateur envoyait tout de même une trame, réduite à son horodatage — la plateforme n'y trouvait aucun champ connu et la refusait | **Corrigé dans le simulateur** : un appareil événementiel se tait quand rien ne se produit. C'est l'absence de trame qui porte l'information, et l'échéance attendue du protocole qui la relève. Le refus était juste ; c'est la trame qui ne l'était pas |

Les deux premiers sont des corrections de la plateforme, éprouvées par quatre cas de domaine.

## Le lien avec l'écran du parc

Le champ « Modèle » de l'entrée en parc était une saisie libre. « Balance Withings » écrit à la
main ne dit rien au décodeur : l'appareil entrait en parc, était attribué, installé — et sa première
trame était refusée au domicile de l'usager, faute d'un code que la plateforme reconnaisse.

Le modèle se choisit désormais **dans le catalogue**, c'est-à-dire parmi ceux dont la plateforme
possède le décodeur. C'est ce simulateur qui établit que la liste dit vrai :

```bash
./simulateur.py --tout --usager 11111111-1111-4111-8111-111111111111 --une-fois
```

Le programme sort en erreur si une seule trame est refusée. Neuf des dix modèles du catalogue y sont
simulés ; le dixième, `RELAIS-VOCAL`, est un relais humain — il n'a pas de matériel à imiter.

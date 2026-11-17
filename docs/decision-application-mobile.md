# Faut-il une application mobile ? — décision

**Décision : oui, une application mobile native est nécessaire — pour l'usager uniquement, jamais
pour l'intervenant.**

Contexte : appel d'intérêt [20260459AI](appel-interet-20260459AI.md), architecture de solution
[AD-04](architecture-solution.md) et lot 5 de la [feuille de route](roadmap-implantation.md).

---

## 1. La question posée correctement

L'interface web de l'espace usager, déjà livrée, est adaptative et éprouvée à la taille d'un
téléphone. La question n'est donc pas « peut-on afficher l'espace usager sur un téléphone ? » — la
réponse est oui depuis le premier jour — mais : **qu'est-ce qu'une page web ne peut pas faire, et
que l'avis exige ?**

Une application native ne se justifie que par ce qu'elle seule permet.

## 2. Ce que le web ne peut pas faire, et que l'avis exige

| Exigence de l'avis | Le web adaptatif | Application native | Verdict |
|---|---|---|---|
| **§9 — Appariement Bluetooth** avec thermomètre, balance, oxymètre, glucomètre | Web Bluetooth n'existe pas sur iOS Safari, et exige un geste utilisateur par connexion sur Android | Accès complet au Bluetooth à basse consommation, en arrière-plan | **Décisif** |
| **§9 — Fonctionnement hors connexion, mise en mémoire et retransmission** | Un cache de service peut stocker, mais l'onglet fermé ne retransmet pas | File locale persistante, retransmission en arrière-plan au retour du réseau | **Décisif** |
| **§10.4 — Rappels de prise de mesure** | Notifications web absentes d'iOS hors application installée, et peu fiables | Notifications locales et distantes, avec heure garantie | **Décisif** |
| **§10.4 — Utilisation par une personne à faible littératie numérique** | Suppose d'ouvrir un navigateur, de retrouver une adresse, de rester connecté | Une icône sur l'écran d'accueil, une session qui persiste | Important |
| §10.6 — Messagerie, appels audio et vidéo | Possible en web | Meilleure qualité et arrière-plan | Secondaire |
| §10.1 à §10.3 — Tableau de bord, alertes, protocoles | Le web convient parfaitement | Aucun gain | **Sans objet** |

**Trois exigences décisives, toutes du côté de l'usager.** Aucune du côté de l'intervenant : celui-ci
travaille sur poste ou tablette, en établissement, connecté. Une application native pour les
intervenants serait un second produit à construire, à faire homologuer et à maintenir, sans aucune
capacité que le web ne fournisse déjà.

## 3. Ce qui est retenu

| Public | Support | Motif |
|---|---|---|
| **Usager** | Application native **React Native** (Android et iOS) | Bluetooth, hors connexion, rappels |
| **Proche aidant** | La même application, avec un profil distinct | Mêmes besoins, portée réduite au consentement |
| **Personnel de RI et de RPA** | Web adaptatif | Poste partagé, plusieurs résidents, pas d'appairage personnel |
| **Intervenant, pilote, magasinier** | Web adaptatif | Aucun besoin natif |

**Pourquoi React Native** plutôt que deux applications natives : un seul code pour les deux
plateformes, une équipe qui n'a pas à se dédoubler, et un accès complet au Bluetooth et aux
notifications par les modules natifs. Pour une cohorte de 400 usagers sur un pilote de 12 à 14 mois,
maintenir deux bases de code Swift et Kotlin ne se justifie pas.

## 4. Ce que l'application ne fait pas

Énoncé d'emblée, pour que le périmètre ne dérive pas :

- **aucune donnée clinique interprétée** — ni seuil, ni alerte, ni tendance. L'usager voit ce qu'il
  doit faire et ce qu'il a transmis, rien de plus, exactement comme dans l'espace web ;
- **aucun stockage durable de renseignements de santé sur l'appareil** — seule la file d'envoi en
  attente est conservée, chiffrée, et purgée dès l'accusé de réception ;
- **aucune authentification propre** — elle s'appuiera sur le même fournisseur d'identité que le web
  (lot 7.2), sans mot de passe local ;
- **elle n'est pas indispensable au démarrage du pilote.** Un usager sans téléphone compatible reste
  suivi par les voies de rechange (passerelle cellulaire, saisie par un tiers, relais téléphonique,
  carnet). C'est une condition posée dès le document 2 de la réponse à l'avis, et l'application ne la
  remet pas en cause.

## 5. Ce qui est livré maintenant

Le squelette de l'application se trouve dans [`telesoin/telesoin-mobile/`](../telesoin/telesoin-mobile/) :
navigation, écran des tâches du jour, saisie d'une mesure, file d'envoi hors connexion et service
d'API partagé avec le web. Les modules natifs — Bluetooth et notifications — relèvent du lot 5 de la
feuille de route et supposent le choix du partenaire matériel, puisqu'ils dépendent des protocoles
propres à chaque appareil.

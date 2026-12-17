# VINA TÉLÉSOIN — application du domicile (Android et iOS)

Application native destinée à l'usager suivi, à son proche aidant et au personnel d'un milieu de
vie. Elle ne s'adresse pas aux intervenants : la cohorte, les alertes et la documentation clinique
vivent sur le web, où l'écran et le clavier s'y prêtent.

## Pourquoi une application native plutôt que le site

Une seule raison, et elle suffit : **la mesure prise hors réseau**. Sur les territoires visés par
l'avis, l'absence de couverture au domicile est la situation ordinaire, pas l'exception. Une saisie
est donc mise en file sur l'appareil *avant* toute tentative d'envoi, et repart au retour du réseau
**en conservant son heure réelle de prise** — sans quoi une mesure prise le mardi et transmise le
jeudi compterait pour le jeudi, et l'occurrence du mardi resterait « non prise » à tort.

Rien d'autre n'est conservé sur l'appareil : ni historique, ni seuil, ni alerte. La file est purgée
dès l'accusé de réception du serveur.

## Les six écrans

| Onglet | Ce qu'il fait |
|---|---|
| **Mes mesures** | Les relevés attendus aujourd'hui, un à la fois ; les rappels de l'équipe en tête ; saisie hors réseau annoncée en clair |
| **Questions** | Les questionnaires à remplir, avec leur parcours adaptatif |
| **Messages** | Le fil partagé avec l'équipe de soins — jamais une conversation privée — et qui le lira |
| **Ma santé** | Problèmes, allergies et médication tels que l'équipe les a consignés |
| **Mes fiches** | Les fiches d'enseignement remises, avec accusé de lecture |
| **Mon compte** | Qui je suis, ma photo et mon métier, ce que je peux faire, **qui d'autre voit mes données** — et le retrait de cet accès ; mes questions de récupération et le changement de mot de passe |

## Connexion

Un identifiant et un mot de passe, vérifiés par le serveur. La session vit dans un témoin
`HttpOnly` que le code de l'application ne peut pas lire ; rien de secret ne dort sur l'appareil, et
la personne ne ressaisit pas son mot de passe chaque matin.

Le mot de passe remis par l'établissement doit être changé à la première ouverture, et l'écran barre
l'application tant que ce n'est pas fait : jusque-là, celui qui a créé le compte peut agir au nom de
son titulaire, et le journal l'imputerait à celui-ci.

**Second facteur.** Lorsqu'un compte en a inscrit un — depuis l'interface web —, la connexion se
fait en deux temps ici aussi : le mot de passe, puis le code de l'application d'authentification.
La seconde étape *remplace* la première à l'écran, elle ne s'y ajoute pas : laisser le mot de passe
affiché inviterait à le ressaisir devant un formulaire qui ne l'attend plus. La voie du code de
secours est offerte sur le même écran, non cachée dans une aide — c'est au moment où le téléphone
d'authentification manque qu'on en a besoin, et c'est précisément le moment où l'on n'a pas la
patience de chercher.

Cet écran manquait, et le manque était total : un compte qui inscrivait un second facteur sur le web
ne pouvait plus ouvrir de session sur son téléphone du tout — le mot de passe était accepté, la
réponse ne contenait rien, et l'application entrait dans une coquille où chaque écran était refusé.

**Questions de récupération.** Rédigées dans *Mon compte*. L'écran dit **avant** la saisie ce
qu'elles ne font pas : y répondre ne rouvre pas le compte, c'est l'établissement qui le fait après
avoir reconnu la personne. Le dire après serait un regret — on prendrait ces questions pour un
second mot de passe, et l'on y mettrait moins de soin.

**Le jeton anti-rejeu voyage dans le corps de la réponse de session**, non seulement dans un témoin.
Un navigateur lit ce témoin et le renvoie de lui-même ; une application native ne le peut pas — son
bocal à témoins appartient à la pile réseau du système. Sans ce champ, toute écriture depuis le
téléphone serait refusée par un « 403 » impossible à distinguer d'un refus d'habilitation, et
l'application ne servirait qu'à lire.

## Dépendances

Le socle suit le SDK Expo 57 (React Native 0.86, React 19). Une seule dérogation est posée dans
`package.json`, et elle mérite sa raison : `xcode@3` amène `uuid@7`, visé par un avis de sécurité
portant sur les formes `v3`, `v5` et `v6` lorsqu'un tampon leur est fourni. `xcode` n'appelle que
`v4`, et cet outillage sert à engendrer les projets natifs, jamais à l'application livrée — le
chemin vulnérable n'est donc pas emprunté. La dérogation vers `uuid@11` le corrige tout de même :
un avis qu'on choisit d'ignorer revient chaque semaine et finit par masquer le suivant. L'appel dont
`xcode` se sert a été vérifié sur la version imposée.

**Les deux orientations** (Devis 23.6, WCAG 1.3.4, ADR-0085). Une tablette posée sur un support ne
se tourne pas : l'application ne l'exige plus. La disposition est recalculée à chaque rendu
(`src/mise-en-page/disposition.ts`) : sur un téléphone couché, la barre d'onglets passe sur le côté
droit, et défile si six onglets n'y tiennent pas; sur une tablette couchée, « Ma santé » se lit sur
deux colonnes. Aucun onglet ni aucun écran ne disparaît en tournant l'appareil (`npm test`).

La barre d'onglets est en bas : c'est là que le pouce arrive sans déplacer la main. Toutes les
cibles font au moins 56 points, au-delà du minimum de la WCAG 2.2, parce que l'application s'adresse
d'abord à des personnes âgées.

## Ce que l'espace privé permet vraiment

« Mon compte » n'est pas une page de réglages. C'est l'endroit où l'usager lit **qui a accès à son
dossier** et **retire cet accès**, avec un motif qui reste consigné. Les accès déjà retirés y
figurent, marqués comme tels : les masquer donnerait à croire qu'ils n'ont jamais existé, alors que
c'est précisément ce que l'usager vient vérifier quand il doute.

## Connexion

Un choix de profil, sans mot de passe — et l'écran le dit. Afficher un champ qui accepte n'importe
quoi ressemblerait à une protection sans en être une. La fédération d'identité (OpenID Connect)
remplacera cet écran et les en-têtes `X-Telesoin-*` au lot 7.2 ; le jeton ira alors dans le trousseau
du système, jamais dans le stockage ordinaire.

Un accompagnant choisit ensuite **qui** il accompagne, et cette liste vient du serveur
(`/api/espace-usager/mes-acces`). C'est le consentement, non le rôle, qui ouvre un dossier : un
membre du personnel d'une résidence sans consentement ne voit rien, et l'application le lui dit à la
porte plutôt que derrière cinq onglets vides.

## Appels

L'application **sonne et décroche** (US-634, ADR-0251). La salle d'appel embarque le SDK LiveKit natif
(`@livekit/react-native`, plugins Expo `@livekit/react-native-expo-plugin` et `@config-plugins/react-native-webrtc`) :
elle exige une construction de développement ou de production (`expo prebuild`), non Expo Go — sans le module, la
sonnerie renvoie au poste plutôt que d'ouvrir une salle muette.

Avant la première demande de caméra et de micro, l'écran dit pourquoi, et que refuser la caméra laisse l'appel en
audio; le réseau qui tombe s'annonce (« Réseau perdu : reconnexion… ») et se reprend. La décision vit dans
`src/local/deroulement-de-l-appel.ts`, éprouvée sous Node.

**Sonnerie application fermée.** À l'ouverture de session, le téléphone s'inscrit
(`PUT /api/appels/appareils-de-sonnerie`) : jeton PushKit (VoIP) sur iOS, présenté par CallKit grâce au module local
`modules/sonnerie-voip`; jeton FCM sur Android, avis haute priorité sur le canal « appels ». La poussée ne porte rien
de clinique — l'identifiant opaque de l'appel, le geste, la vidéo, l'échéance — et fait relire l'appel sous la session.
Le jeton est retiré à la déconnexion. Exigent des comptes de l'organisme : ⛔ clé APNs VoIP (Apple Developer) et
⛔ projet Firebase (`google-services.json`); sans eux, l'appel sonne application ouverte, par la voie individuelle
(ADR-0238) et le relevé de trente secondes.

**Voie individuelle en binaire.** Sur l'application installée, React Native coupe une chaîne au premier octet nul : les
trames STOMP partent donc en binaire (`codageDesTrames`), sans quoi la voie s'ouvrait sans jamais rien recevoir.

## Emploi

```bash
npm install
npm run verifier     # types, et aucune fonction de service orpheline
npm test             # essais de la tournée hors ligne et leur couverture
npm start            # Expo ; « a » pour Android, « i » pour iOS
```

**L'adresse du serveur vient de l'environnement de construction**, non du code : la variable
`EXPO_PUBLIC_RACINE_API`, lue par `src/services/serveur.ts`. Elle valait auparavant
`http://localhost:8080` en dur, et le paquet de production l'emportait tel quel — l'application
livrée cherchait un serveur sur le téléphone de l'usager. Le défaut ne se voyait ni à la
compilation, ni sur le poste du développeur, où `localhost` est précisément le bon serveur.

À défaut de variable, `http://localhost:8080` reste le repli, pour qu'un poste de développement
fonctionne sans réglage. Il ne peut pas atteindre la production par accident : sur les deux
systèmes, une adresse en clair est refusée hors développement. L'adresse se change aussi à l'écran
de connexion, sous « Adresse du serveur » — sur un appareil réel, indiquer l'adresse de la machine
hôte sur le réseau local, « localhost » y désignant le téléphone lui-même.

### Carte de la tournée (ADR-0104)

L'onglet « Tournée » montre la route du jour sur le fond de carte **hébergé avec la plateforme** (archive PMTiles,
ADR-0097), lu par MapLibre React Native : ni tuile, ni police, ni icône d'un service tiers. L'adresse de l'archive
vient de `EXPO_PUBLIC_FOND_DE_CARTE` (chemin sur le serveur de l'API, ou adresse absolue; vide : pas de carte).
MapLibre est un module natif : la carte s'affiche dans une **construction de développement ou d'essai** (EAS,
`expo prebuild`), pas dans Expo Go, qui le dit et garde la liste. Hors ligne, la carte se retire; la liste chiffrée
demeure.

### Vérification de la mise en page

Elle vit dans `telesoin-ui`, contre le rendu web d'Expo :

```bash
npm --prefix ../telesoin-ui run e2e:mobile-natif
```

Quatre-vingts scénarios environ : confirmation avec preuve (7.6), orientation, écran de connexion, barre d'onglets, étape du second facteur et *Mon compte*,
à cinq largeurs de téléphone et de tablette. Le rendu web n'est pas le rendu natif, mais la
**boîte** de chaque élément est calculée par le même moteur de disposition (Yoga) : ce qui se croise
là se croise sur l'appareil.

## Application de l'intervenant (lot F, ADR-0050)

La même application ouvre, à un compte qui porte `ROLE_TS_INTERVENANT`, deux onglets seulement :
**Ma tournée** et **Mon compte** (l'onglet `tournee` est ouvert par le serveur à la permission
`terrain.tournee.consulter`). Le code de la tournée vit sous `src/intervenant/`, sans React Native ni
Expo, à l'exception de `appareil.ts` qui l'assemble; l'écran est `src/ecrans/MaTournee.tsx`.

**Ce que fait l'écran.** L'horaire du jour (et des jours suivants que l'établissement a réglés), la fiche
de chaque visite — consignes de sécurité en tête et encadrées, adresse du lieu de prestation, plan en
vigueur résumé —, la saisie hors ligne de la confirmation du service et de la note d'intervention, l'état
de chaque saisie en toutes lettres (en attente d'envoi, envoyée, en conflit avec une tâche de
réconciliation ouverte, refusée), un bouton « Synchroniser maintenant ». La synchronisation part aussi à
l'ouverture de l'écran et toutes les trente secondes tant qu'il est ouvert. La route (cartographie)
relève du lot H et n'est pas ici.

**Ce qui est stocké, où, et combien.**

| Emplacement | Contenu | Plafond | Protection | Effacement |
|---|---|---|---|---|
| AsyncStorage, `telesoin.tournee.paquet` | Paquet de tournée : visites, nom de l'usager, adresse, consignes, plans résumés — ni NAM, ni date de naissance, ni dossier | Celui du serveur (une journée, deux de plus au plus) | AES-GCM 256, IV aléatoire de 12 octets par écriture | À `expireA` (24 h par défaut, 72 h au plus, réglé par l'établissement), à la première lecture, réseau ou non; à la déconnexion |
| AsyncStorage, `telesoin.tournee.file` | Saisies en attente; puis une trace sans contenu (nature, occurrence, état, motif) | 500 saisies en attente (au-delà, l'appareil refuse d'en prendre); 200 traces; envoi par lots de 100 | Idem | Chaque saisie dès l'accusé du serveur (appliquée, en conflit — le serveur la garde alors —, refusée); tout à la déconnexion |
| Trousseau du système (Keychain / Keystore), `telesoin.tournee.cle` | La clé de chiffrement, tirée au premier usage | 32 octets | Celle du système | À la déconnexion : une copie du stockage ne se relit plus |

La file n'expire pas avec le paquet : une saisie non transmise n'est jamais perdue en silence. La
déconnexion tente un dernier envoi avant d'effacer.

**Refus par défaut.** Le coffre n'écrit sur l'appareil que s'il a **à la fois** un trousseau sécurisé et
un chiffrement. Aujourd'hui, il n'a ni l'un ni l'autre sur un téléphone, et l'écran le dit : la tournée et
les saisies restent en mémoire, le temps que l'application reste ouverte.

- `expo-secure-store` **n'est pas installé** (pas de réseau lors du lot F; l'archive 57.0.4 est dans le
  cache npm). À installer par `npx expo install expo-secure-store`, puis l'adaptateur tient en une
  déclaration, déjà écrite en commentaire dans `src/intervenant/appareil.ts`.
- Hermes n'offre pas WebCrypto (`crypto.subtle`). `expo-crypto` ne chiffre pas (il hache et tire de
  l'aléa); il faut un module qui expose `subtle` — `react-native-quick-crypto`, par exemple — ou un
  chiffrement natif équivalent. À décider et à installer.

**Listes de saisie.** Le paquet transporte les statuts de réalisation, les motifs de non-réalisation et
les types de note que la personne peut consigner; l'écran les propose en boutons radio (cibles de
56 points, état choisi annoncé et écrit). La période n'est demandée que pour un service réalisé en tout
ou en partie; un statut autre que « réalisé » exige un motif, et un motif marqué comme tel, sa précision
(`src/intervenant/saisie.ts`). Le serveur rejoue chaque saisie avec ses propres règles et reste juge. Un
paquet sans ces listes — serveur plus ancien — bloque la saisie et le dit : l'appareil n'invente aucun code.

**Formulaires hors ligne (ADR-0118, ADR-0129, ADR-0140).** Les formulaires de l'usager visité s'emportent et se
remplissent sans réseau, dates (« AAAA-MM-JJ », jour existant) et choix multiples (cases à cocher, réponse « A,B »)
compris, et — depuis ADR-0140 — calculs (affichés en direct), sections répétées (lignes ajoutées et retirées),
conditions et validations croisées. L'appareil évalue le langage d'expressions des formulaires
(`src/intervenant/langage/`, analyseur propre, sans `eval`), traduction de l'évaluateur du serveur, tenue identique
par les vecteurs de conformité communs `../langage-d-expressions/vecteurs-de-conformite.json` que rejoue
`langage-d-expressions.test.ts`. L'appareil annonce sa version du langage au téléchargement; un formulaire qui en
exige une plus récente est nommé « mettez l'application à jour ». `aujourdhui()` est lu au fuseau de l'établissement
que porte le paquet. Le serveur revalide tout au rejeu; un calcul qui y diffère passe en conflit, conservé. Seul un
formulaire prérempli d'une donnée du dossier reste « à remplir en ligne ».

**Configuration gérée par MDM (ADR-0129).** `src/geree/configuration-geree.ts` lit, derrière le port
`SourceDeConfigurationGeree`, les clés `racineApi`, `etablissement` et `ordreDEffacement` poussées par la console :
iOS AppConfig (`com.apple.configuration.managed`, lu par `Settings` de React Native), Android Managed Configurations
(module Expo local `modules/configuration-geree`, restrictions déclarées par `plugins/configuration-geree.js`). La
valeur gérée prime; une valeur invalide est écartée et dite; un ordre d'effacement nouveau efface tournée, saisies,
mesures, clés et session une fois. Capacités et exemples AppConfig / Intune : `17_architecture_client.md` § 4.1.

**Ce qui reste externe.** Le MDM retenu par l'organisme, l'Intune App SDK et les App Protection Policies, et la
démonstration sur appareil inscrit (question 23.8); la **durée maximale** de conservation hors ligne (question 6.8)
— 24 h par défaut et 72 h au plus en attendant.

**Essais.** `npm test` compile `src/intervenant` (hors `appareil.ts`) vers `.essais/` et lance
`node --test` : file d'envoi, chiffrement avec doublure du trousseau et inspection automatisée du
stockage (aucun texte en clair), expiration, effacement à la déconnexion et après accusé, synchronisation
en « mode avion », 409, lots de cent, règles de saisie (statut non réalisé et son motif, précision exigée,
paquet sans listes). Seuils : 96 % de lignes par fichier
(`outils/verifier-couverture-par-fichier.mjs`), 90 % de branches au total. L'essai utilise `tsc` et les
types de Node du projet (`npm install` d'abord).

---

## Publication sur les magasins

### Ce qui est prêt

| | État |
|---|---|
| Icône, icône adaptative, écran d'attente | **Produits** par `node outils/produire-les-icones.mjs`, à partir d'une source unique versionnée avec le script |
| Identifiants de paquet | `ca.vinaitsolution.telesoin`, identique sur les deux systèmes |
| Version | `1.0.0`, `versionCode` 1, `buildNumber` 1 |
| Manifeste de confidentialité iOS | Déclaré : `UserDefaults` (CA92.1) et horodatage de fichier (C617.1) — ce sont les seules interfaces à raison d'usage que l'application touche |
| Chiffrement | `ITSAppUsesNonExemptEncryption: false` — l'application n'utilise que TLS, exempté |
| Recettes de construction | `eas.json` : `developpement`, `essai`, `production` |

### Permissions — ce qui a été **retiré**

Le manifeste déclarait le Bluetooth (`NSBluetoothAlwaysUsageDescription`, `BLUETOOTH_CONNECT`,
`BLUETOOTH_SCAN`), le mode d'arrière-plan `bluetooth-central` et les notifications
(`POST_NOTIFICATIONS`). **Aucun code de l'application ne s'en sert** : les objets connectés
transmettent par leur propre passerelle, et la veille des appels est un sondage.

Ce n'est pas une coquetterie. Apple rejette explicitement un paquet qui déclare `bluetooth-central`
sans code CoreBluetooth, et les deux magasins refusent les permissions inutilisées. Surtout, une
application qui demande le Bluetooth sans rien en faire demande à une personne âgée une autorisation
qu'elle n'a aucun moyen d'évaluer. Elles seront redéclarées le jour où l'appairage existera —
avec le code qui les justifie.

`blockedPermissions` interdit en outre la localisation en arrière-plan, le micro et la caméra : une
dépendance transitive les ajoute parfois d'elle-même au manifeste fusionné, et une permission apparue sans
que personne ne l'ait demandée est exactement ce qu'on ne veut pas découvrir en revue de magasin. La
localisation **pendant l'utilisation** est déclarée depuis l'ADR-0103, avec le code qui la justifie : la
confirmation géolocalisée d'une visite, si l'établissement l'active, relève la position une seule fois, à la
demande de l'intervenant; seuls le constat et la distance arrondie à 50 m ou plus sont conservés par le serveur.

La photo de « Mon compte » se choisit dans le **sélecteur du système** (`PickVisualMedia` sur Android, PHPicker sur
iOS), qui ne remet que la photo choisie : aucune permission n'est demandée. `blockedPermissions` retire donc aussi
`READ_MEDIA_IMAGES` — que Google Play refuse pour un choix ponctuel —, l'ancien stockage
(`READ_`/`WRITE_EXTERNAL_STORAGE`) et la superposition (`SYSTEM_ALERT_WINDOW`), que le gabarit de `expo prebuild`
ajoute. `src/local/essais/permissions.test.ts` garde ces listes; `.maestro/08-photo-sans-permission.yaml` le vérifie
sur l'émulateur.

### Construire et déposer

```bash
npm install -g eas-cli
eas login
eas init                      # renseigne extra.eas.projectId dans app.json

# Essai interne — APK Android installable, paquet iOS pour TestFlight
eas build --profile essai --platform all

# Production — bundle Android (AAB) et archive iOS
eas build --profile production --platform all
eas submit --profile production --platform android   # dépôt en brouillon, piste interne
eas submit --profile production --platform ios
```

`autoIncrement` est actif sur le profil de production : les numéros de construction avancent seuls,
et deux dépôts ne peuvent pas porter le même — c'est le refus le plus fréquent, et le plus bête.

### Ce qu'il reste à faire, et qui ne dépend pas du code

Ces points supposent des comptes et des décisions d'entreprise ; ils sont listés pour qu'ils ne
soient pas découverts la veille du dépôt.

1. **Comptes de développeur** : Apple Developer Program (99 $ US/an) et Google Play Console
   (25 $ US une fois), au nom de l'organisation, non d'une personne.
2. **`eas init`** pour obtenir l'identifiant de projet — `app.json` porte aujourd'hui une valeur à
   renseigner, et la construction échouera tant qu'elle y sera.
3. **Adresse de production** dans `eas.json` : `https://telesoin.vinaitsolution.ca` est une valeur
   d'exemple, à remplacer par l'adresse réelle du serveur de l'établissement.
4. **Politique de confidentialité publiée** à une adresse stable : les deux magasins l'exigent, et
   Apple refuse le dépôt sans elle. Le contenu existe déjà dans le dossier de santé du projet.
5. **Fiche de confidentialité** (App Privacy d'Apple, Data safety de Google) : déclarer que
   l'application transmet des données de santé, qu'elles sont chiffrées en transit, et qu'elles ne
   servent ni au suivi publicitaire ni au profilage.
6. **Captures d'écran** aux formats exigés, et un compte de démonstration pour la revue — Apple
   refuse une application qu'elle ne peut pas ouvrir.
7. **Signature Android** : laisser EAS gérer la clé, ou déposer une clé existante. Une clé perdue ne
   se remplace pas : l'application doit alors être republiée sous un autre identifiant.

## APK de livraison, construit sur ce poste

`outils/construire-apk.sh livraison <fichier.apk>` régénère le projet natif depuis `app.json`, construit, signe, puis
relit l'APK obtenu : adresse du serveur, permissions exigées et bloquées, sauvegarde Android interdite, ni débogage ni
trafic en clair. La clé reste hors du dépôt (`~/cles-de-livraison/telesoin-android.p12`, mot de passe au trousseau
macOS, service `telesoin-cle-android`) : sans elle, une mise à jour ne s'installe plus par-dessus la version en place.

## Démonstration sur simulateur et émulateur (ADR-0132)

`outils/demontrer-sur-appareils.sh [ios|android|tous]` produit les projets natifs (`expo prebuild`; `android/` et
`ios/` ne sont pas versionnés), démarre la doublure de l'API (`outils/api-de-demonstration.mjs`, port 8089) — et Metro pour iOS seulement : sur
Android le code JavaScript est embarqué dans l'APK, pour que le mode avion ne coupe pas l'application de son code —,
démarre l'appareil, installe la construction de développement et joue les parcours **Maestro** de `.maestro/`
(cas d'essai `.maestro/cas-d-essai/US-513` à `US-515`, données `.maestro/donnees/demonstration.json`). Entre les
parcours, le script coupe le réseau (mode avion de l'émulateur; sur le simulateur iOS, qui n'en a pas, la doublure
ferme ses connexions), injecte la configuration gérée à la place d'une console MDM, copie le stockage de
l'application pour y chercher du texte de santé en clair, interroge la doublure sur la saisie reçue, et lit la
hiérarchie d'accessibilité (`outils/verifier-hierarchie-maestro.mjs` : nom accessible, cible ≥ 44 points). Captures,
journaux et bilan : `.maestro/resultats/<horodatage>/` (hors dépôt).

Prérequis : SDK Android et une image d'émulateur `google_apis` (root, pour écrire les restrictions d'application);
Maestro; pour iOS, **Xcode 26 ou plus** — Expo 57 apporte des paquets Swift en `swift-tools-version: 6.2`, qu'Xcode
16 refuse (« package 'apple' is using Swift tools version 6.2.0 but the installed version is 6.0.0 »). Xcode 26
exige lui-même macOS 15 ou plus : sur un Mac en macOS 14 (Xcode 16.2 au plus), la passe iOS ne se construit pas.

### Contre la vraie API de la démonstration OVH (US-610)

La doublure ne prouve que le contrat supposé. `outils/ovh/rejouer-sur-ovh.sh [intervenante|usagere|proche|tous]` rejoue
la même construction Android sur l'émulateur, mais contre `https://telesoin.vinaitsolution.com` — adresse saisie à
l'écran de connexion, sous « Adresse du serveur » —, avec les comptes fictifs publiés de la démonstration
(`inf.tremblay`, `louise.tremblay`, `proche.demonstration`). Parcours `.maestro/ovh/`, cas d'essai
`.maestro/cas-d-essai/US-610-application-mobile-contre-l-api-ovh.md`, données `.maestro/donnees/ovh.json`.

Ce que l'écran ne peut pas faire passe par `outils/ovh/sur-ovh.mjs`, qui n'appelle que l'API publique (jamais l'hôte) :
planifier par le compte du pilote deux visites de l'usagère assignées à l'intervenante (l'une passée, à confirmer;
l'autre à venir, pour l'accueil); vérifier au serveur ce que chaque parcours a écrit; éprouver, sous la session de
chaque rôle, les refus de portée, de permission et de consentement; lire le journal d'utilisation; puis annuler la
visite à venir et la tâche d'essai. Tout ce que la passe écrit porte le préfixe `OVH-MOBILE-<exécution>`; un service
confirmé et un message envoyé restent au dossier, comme tout acte clinique. Chaque compte n'ouvre qu'une session par
outil et par parcours (le serveur borne les ouvertures à 10 par identifiant en 15 minutes). Bilan, captures,
hiérarchies : `.maestro/resultats/ovh/<horodatage>/` (hors dépôt).

Tant que l'API servie ne porte pas le nom de la personne accompagnée (`nomUsager` de `mes-acces`, US-610),
le proche lit « Personne suivie (nom non communiqué) » : `OVH_PERSONNE='Personne suivie .nom non communiqué.'`
joue alors le reste de son parcours, et OM-P-01 reste à rejouer après le déploiement.

## Maquettes et traçabilité des écrans (ADR-0149)

Chaque écran, par profil, avec ses états (chargement, vide, hors ligne, erreur, conflit), son schéma et les essais qui
le prouvent : [`maquettes_mobile.md`](../../docs/XX977349-261102/analyse/04_maquettes/maquettes_mobile.md) (index et
écrans communs), puis usager, proche aidant, intervenant et validation. Les écarts restants y sont nommés.

Le proche aidant change de personne accompagnée depuis « Mon compte », sans se déconnecter (US-553). La logique
nouvelle des écrans vit sous `src/local/` (`valeur-de-mesure.ts`, `accompagnement.ts`) pour être éprouvée par
`npm test`.

## Ce qui n'est pas encore là

- **Essais unitaires partiels.** Seule la tournée hors ligne de l'intervenant (`src/intervenant`) a ses
  essais (`npm test`, 96 % de lignes par fichier). Les écrans de l'usager, la file des mesures et les
  services restent éprouvés de bout en bout seulement, par `e2e:mobile-natif`; la
  tournée n'y est ouverte que pour la confirmation avec preuve (critère 7.6, cas dans
  `src/ecrans/essais/cas-d-essai-confirmer-avec-preuve.md`), et **aucun essai n'a été fait sur appareil physique**. C'est l'écart le plus visible avec le reste de la plateforme, et
  il est annoncé ici plutôt que dissimulé.
- **Appairage Bluetooth des appareils.** Ni le code, ni les autorisations : celles-ci ont été
  retirées du manifeste, parce qu'une permission déclarée sans usage est refusée par les magasins et
  incompréhensible pour la personne à qui on la demande. Les objets connectés transmettent
  aujourd'hui par leur propre passerelle.
- **Notification poussée**, remplacée par un sondage (ci-dessus).
- **Connexion fédérée.** Elle existe côté serveur et sur l'interface web (AD-65), non ici : le
  retour d'un fournisseur d'identité suppose un lien profond, et l'adaptateur lui-même n'a jamais
  été éprouvé contre un fournisseur réel. L'ajouter au téléphone avant de l'avoir éprouvé sur le web
  multiplierait ce qui n'est pas vérifié.

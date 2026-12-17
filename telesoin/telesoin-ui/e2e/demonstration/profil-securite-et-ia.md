# Sécurité et IA — démonstration

> Scénario de démonstration filmé de la campagne **US-628**. Méthode, ordre du film et contrôles : [README](README.md).
> Écrit par `outils/ecrire-les-scenarios-du-film.mjs` à partir de sa source unique,
> [`donnees/profil-securite-et-ia.json`](donnees/profil-securite-et-ia.json) : corriger le JSON, jamais ce fichier.

| | |
|---|---|
| Comptes | agent.inscription, l'administration, l'exploitation, inf.tremblay et louise.tremblay, selon la diapositive |
| Rôles | `ROLE_TS_INSCRIPTION`, `ROLE_TS_ADMINISTRATION`, `ROLE_TS_EXPLOITATION`, `ROLE_TS_INTERVENANT`, `ROLE_TS_USAGER` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 15 du film : sécurité du compte, VINA Time et intelligence artificielle |

**Préalables, hors champ** :

- La pile de tournage est montée avec `TELESOIN_TOURNAGE_SYSTEMES=oui` et `TELESOIN_TOURNAGE_ASSISTANT=oui` : VinaSign et VINA Time de bac à sable, et un petit modèle de langage ouvert servi sur le réseau interne.
- Le compte agent.inscription n'a pas de second facteur au départ.

**Remise en état** :

- Le second facteur de agent.inscription est désarmé (DEMO-SEC-05).
- Voie de signature et horodatage des plans remis; autorisation d'IA retirée, moteur local remis.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Activer le second facteur d'authentification | 18.4, 18.5 | `/mon-compte` | 1 min 30 s |
| 2 | Connexion en deux temps | 18.4, 18.5 | `/connexion` | 1 min 15 s |
| 3 | Sans son téléphone : le code de secours | 18.4 | `/connexion` | 1 min 15 s |
| 4 | Questions de récupération | 18.4 | `/mon-compte` | 1 min 20 s |
| 5 | Téléphone perdu : vérifier l'identité, puis désarmer | 18.5, 18.3 | `/administration` | 1 min 25 s |
| 6 | VINA Time : l'horodatage exigé par l'établissement | 4.8, 20.3 | `/parametres` | 1 min 20 s |
| 7 | VINA Time : un plan signé, horodaté, vérifié | 4.8, 20.3 | `/usagers/11111111-1111-4111-8111-111111111111/plans` | 1 min 15 s |
| 8 | L'IA n'est permise que sur autorisation écrite | 20.1, 21.1 | `/exploitation` | 1 min 35 s |
| 9 | Le modèle d'IA retenu, et sa fiche | 21.2, 21.4, 20.3 | `/gouvernance-ia` | 1 min 20 s |
| 10 | L'assistant IA répond à l'usagère, sources à l'appui | 21.2 | `/mon-espace/11111111-1111-4111-8111-111111111111` | 1 min 25 s |
| 11 | L'assistant IA passe la main à l'équipe | 21.2 | `/mon-espace/11111111-1111-4111-8111-111111111111` | 1 min 25 s |
| 12 | Retrait de l'autorisation : l'IA s'arrête | 20.1 | `/exploitation` | 1 min 10 s |
| | **Total** | | | **16 min 15 s** |

## Diapositive 1 — Activer le second facteur d'authentification (critère 18.4, 18.5)

**Ce que montre la diapositive** : L'agent d'inscription active lui-même son second facteur : code QR à scanner, un code faux refusé, le bon accepté, puis ses codes de secours.

- **Carton-titre** (4 s, README § 4.1) : « 18.4, 18.5 — Activer le second facteur d'authentification » — sécurité et IA — DEMO-SEC-01.
- **Compte** : clé `inscription`.
- **Écran** : `/mon-compte` — titre « Mon compte ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Mon compte », section « Second facteur d'authentification » | L'explication : un code à six chiffres qui change toutes les trente secondes, sans réseau | L'agent d'inscription ouvre son compte. Un second facteur s'ajoute au mot de passe : un code à six chiffres, qui change toutes les trente secondes. |
| 2 | « Activer le second facteur » | Le code QR, et la même clé en texte, groupée par quatre | Il l'active. Télésoin affiche un code QR, à scanner avec Microsoft Authenticator, Google Authenticator ou une autre application du même genre. |
| 3 | Taper un code faux, « Confirmer » | Le refus, qui dit quoi vérifier | Un code faux est refusé. Rien n'est encore exigé : tant que le facteur n'est pas confirmé, la connexion reste celle d'avant. |
| 4 | Taper le code affiché par l'application, « Confirmer » | Le second facteur actif, et les dix codes de secours | Il tape le code que montre son téléphone. Le facteur est actif, et Télésoin remet des codes de secours, une seule fois. |
| 5 | « Je les ai notés » | L'état : actif, dix codes de secours restants | Il les note, puis ferme. Les codes ne s'affichent plus jamais : on peut seulement les renouveler. |

**Contrôles** :

- Le code juste est calculé hors champ à partir de la clé lue à l'écran (RFC 6238), comme le fait le téléphone; la clé n'est écrite nulle part.
- Après la diapositive, le facteur reste actif jusqu'à DEMO-SEC-05, qui le désarme.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 2 — Connexion en deux temps (critère 18.4, 18.5)

**Ce que montre la diapositive** : Le mot de passe ne suffit plus : Télésoin demande le code du téléphone, refuse un code faux, accepte le bon.

- **Carton-titre** (4 s, README § 4.1) : « 18.4, 18.5 — Connexion en deux temps » — sécurité et IA — DEMO-SEC-02.
- **Compte** : clé `inscription`.
- **Écran** : `/connexion`.
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Identifiant et mot de passe, « Se connecter » | L'écran du code à six chiffres, à la place du mot de passe | Le lendemain, l'agent se connecte. Après le mot de passe, Télésoin demande le code du téléphone. |
| 2 | Taper un code faux | Le refus : vérifier l'heure de l'appareil, reprendre le code | Un code faux, ou périmé, est refusé, et l'écran dit quoi vérifier. |
| 3 | Taper le code affiché par l'application | L'accueil de l'agent d'inscription | Avec le bon code, il entre. Un mot de passe volé ne suffit donc plus à ouvrir le compte. |

**Contrôles** :

- Le code faux n'est jamais celui du pas de trente secondes en cours.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 3 — Sans son téléphone : le code de secours (critère 18.4)

**Ce que montre la diapositive** : Le téléphone oublié n'enferme personne : un code de secours ouvre la session, une seule fois.

- **Carton-titre** (4 s, README § 4.1) : « 18.4 — Sans son téléphone : le code de secours » — sécurité et IA — DEMO-SEC-03.
- **Compte** : clé `inscription`.
- **Écran** : `/connexion`.
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Identifiant et mot de passe, « Se connecter » | L'écran du code à six chiffres | Un autre jour, l'agent a oublié son téléphone. |
| 2 | « Je n'ai pas mon téléphone : utiliser un code de secours » | Le champ « Code de secours » | La voie de secours est offerte au moment où elle sert. |
| 3 | Taper un des codes de secours, « Continuer » | L'accueil | Il tape l'un des codes notés. Il entre, et ce code ne servira plus. |
| 4 | « Mon compte » | Neuf codes de secours restants | À son compte, il ne lui en reste que neuf. |

**Contrôles** :

- Le code de secours tapé est le premier de ceux qu'a remis DEMO-SEC-01, gardé hors champ par le tournage.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 4 — Questions de récupération (critère 18.4)

**Ce que montre la diapositive** : Chacun rédige ses propres questions; elles servent à l'administration à le reconnaître, et n'ouvrent aucune session.

- **Carton-titre** (4 s, README § 4.1) : « 18.4 — Questions de récupération » — sécurité et IA — DEMO-SEC-04.
- **Compte** : clé `inscription`.
- **Écran** : `/mon-compte` — titre « Mon compte ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Section « Questions de récupération » | Le texte : elles n'ouvrent aucune session | L'agent rédige aussi ses questions de récupération. L'écran le dit d'emblée : elles n'ouvrent aucune session. |
| 2 | Écrire trois questions et leurs réponses | Les trois questions, réponses masquées par l'usage | Il écrit trois questions à lui, et des réponses que personne d'autre ne connaît. |
| 3 | « Enregistrer mes questions » | Trois questions enregistrées; les réponses ne sont pas conservées en clair | Il les enregistre. Seule une empreinte des réponses est gardée. |

**Contrôles** :

- Les questions et réponses viennent de « donnees »; elles sont propres au tournage.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 5 — Téléphone perdu : vérifier l'identité, puis désarmer (critère 18.5, 18.3)

**Ce que montre la diapositive** : L'administration vérifie l'identité par les questions de la personne, puis désarme son second facteur; tout est journalisé.

- **Carton-titre** (4 s, README § 4.1) : « 18.5, 18.3 — Téléphone perdu : vérifier l'identité, puis désarmer » — sécurité et IA — DEMO-SEC-05.
- **Compte** : clé `administration`.
- **Écran** : `/administration` — titre « Comptes de l'établissement ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Chercher le compte de l'agent d'inscription | Sa ligne et ses actions | L'agent a perdu son téléphone et appelle l'administration. Elle trouve son compte. |
| 2 | « Vérifier l'identité… », taper de mauvaises réponses, « Vérifier les réponses » | « Les réponses ne concordent pas : n'ouvrez pas l'accès » | Elle lui pose ses propres questions. Des réponses fausses : l'écran dit de ne pas rétablir l'accès. |
| 3 | Taper les bonnes réponses, « Vérifier les réponses » | « Les réponses concordent » | Les bonnes réponses concordent. Le verdict est consigné au journal, avant tout geste. |
| 4 | Fermer, puis « Désarmer le second facteur » | Le second facteur retiré du compte | Elle désarme alors le second facteur. Il pourra en activer un nouveau sur son prochain téléphone. |

**Contrôles** :

- Personne ne peut inscrire un facteur à la place d'autrui : l'écran n'offre que le désarmement.
- Hors champ, après la diapositive : le compte n'exige plus de code.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 6 — VINA Time : l'horodatage exigé par l'établissement (critère 4.8, 20.3)

**Ce que montre la diapositive** : L'administration exige l'horodatage des versions de plan; la signature reste celle de Télésoin, l'heure est attestée par VINA Time.

- **Carton-titre** (4 s, README § 4.1) : « 4.8, 20.3 — VINA Time : l'horodatage exigé par l'établissement » — sécurité et IA — DEMO-SEC-06.
- **Compte** : clé `administration`.
- **Écran** : `/parametres` — titre « Paramètres ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Ouvrir la page de VINA Time | Le schéma : Télésoin envoie une empreinte, VINA Time rend un jeton horodaté RFC 3161 | VINA Time est l'autorité d'horodatage de VINA, livrée avec VinaSign. Télésoin ne lui envoie qu'une empreinte, et reçoit un jeton daté, signé par l'autorité. |
| 2 | « Signature des actes » : « Signature interne de Télésoin », « Fixer » | La signature interne en vigueur | L'administration garde la signature interne de Télésoin. |
| 3 | « Horodatage des versions de plan » : « Horodatage obligatoire », « Fixer » | L'horodatage obligatoire en vigueur pour les plans | Et pour les plans, elle rend l'horodatage obligatoire. Sans réponse de l'autorité, le plan ne se signe pas : l'heure n'est jamais inventée. |

**Contrôles** :

- Hors champ, après la diapositive : la voie de signature revient à VinaSign, l'horodatage des plans à « si offert ».
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 7 — VINA Time : un plan signé, horodaté, vérifié (critère 4.8, 20.3)

**Ce que montre la diapositive** : L'infirmière signe un plan; Télésoin le scelle, VINA Time en atteste l'heure, et la vérification le dit.

- **Carton-titre** (4 s, README § 4.1) : « 4.8, 20.3 — VINA Time : un plan signé, horodaté, vérifié » — sécurité et IA — DEMO-SEC-07.
- **Compte** : clé `intervenante`.
- **Écran** : `/usagers/11111111-1111-4111-8111-111111111111/plans` — titre « Tremblay, Louise ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Lire le plan » | Le plan et son panneau « Signature » | L'infirmière ouvre un plan d'intervention à signer. |
| 2 | « Signer le document » | La signature faite, et l'empreinte du contenu | Elle signe. Télésoin fige le contenu, et demande à VINA Time d'en dater l'empreinte. |
| 3 | « Vérifier la signature » | « signature de Télésoin, horodatée par VinaSign Time », et la date de l'autorité | La vérification le confirme : contenu intact, signature de Télésoin, horodatée par l'autorité VINA Time. |
| 4 | Ouvrir le journal de l'autorité d'horodatage | La demande de jeton reçue à l'heure de la signature | Au journal de l'autorité, une demande de jeton à l'heure de la signature. Elle n'a reçu que l'empreinte. |

**Contrôles** :

- Hors champ : le journal montré est celui du conteneur de l'autorité, lu à l'instant; vide, la diapositive échoue.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 8 — L'IA n'est permise que sur autorisation écrite (critère 20.1, 21.1)

**Ce que montre la diapositive** : L'exploitation inscrit l'autorisation écrite de l'organisme; sans elle, le module d'IA ne s'active pas.

- **Carton-titre** (4 s, README § 4.1) : « 20.1, 21.1 — L'IA n'est permise que sur autorisation écrite » — sécurité et IA — DEMO-SEC-08.
- **Compte** : clé `exploitation`.
- **Écran** : `/exploitation` — titre « Registre des établissements ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Modules » de la Capitale-Nationale, panneau « Gouvernance de l'IA » | L'IA non autorisée, et le module d'assistance inactif | Aucune intelligence artificielle ne touche aux données sans autorisation écrite de l'organisme. |
| 2 | « Activer — Assistance par intelligence artificielle » | Le refus : aucune autorisation écrite en vigueur | Activer le module est refusé : aucune autorisation n'est inscrite. |
| 3 | « Inscrire une autorisation », remplir les rubriques a) à e), « Inscrire » | L'autorisation inscrite, IA autorisée | L'exploitation inscrit l'autorisation reçue : finalité, données, mesures, fournisseurs, lieu de traitement au Québec. |
| 4 | « Activer — Assistance par intelligence artificielle » | Le module actif pour la Capitale-Nationale | Le module s'active alors, pour cet établissement seulement. |

**Contrôles** :

- Hors champ, avant : les autorisations de répétition sont retirées, le module désactivé.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 9 — Le modèle d'IA retenu, et sa fiche (critère 21.2, 21.4, 20.3)

**Ce que montre la diapositive** : L'administration lit la fiche de chaque système d'IA, retient le modèle hébergé avec Télésoin, motif à l'appui.

- **Carton-titre** (4 s, README § 4.1) : « 21.2, 21.4, 20.3 — Le modèle d'IA retenu, et sa fiche » — sécurité et IA — DEMO-SEC-09.
- **Compte** : clé `administration`.
- **Écran** : `/gouvernance-ia` — titre « Gouvernance de l'IA ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | La fiche « Assistant du domicile » | Finalité, données, limites, supervision humaine | Chaque système d'IA a sa fiche : finalité, données traitées, limites connues, supervision humaine. |
| 2 | « Moteur à retenir » : le modèle hébergé avec Télésoin, motif, « Retenir ce moteur » | Le moteur retenu, daté et inscrit au registre | L'administration retient le modèle de langage hébergé avec Télésoin. Le choix est motivé, daté et inscrit. |
| 3 | « Exporter l'inventaire et les fiches » | L'inventaire exporté | L'inventaire de tous les systèmes d'IA s'exporte, pour l'organisme. |

**Contrôles** :

- Le moteur offert est un vrai petit modèle de langage ouvert, servi sur le réseau interne de la pile (docker-compose.assistant.yml).
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 10 — L'assistant IA répond à l'usagère, sources à l'appui (critère 21.2)

**Ce que montre la diapositive** : Louise pose une question pratique : le modèle répond à partir de son dossier, cite sa source et se signe.

- **Carton-titre** (4 s, README § 4.1) : « 21.2 — L'assistant IA répond à l'usagère, sources à l'appui » — sécurité et IA — DEMO-SEC-10.
- **Compte** : clé `usagere`.
- **Écran** : `/mon-espace/11111111-1111-4111-8111-111111111111` — titre « Bonjour ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | La section « Une question ? » | Le cadre : ce que l'assistant sait faire, et ce qu'il ne fait pas | Louise a une question. L'assistant de l'application lui dit d'abord ce qu'il peut faire : rien de clinique. |
| 2 | Taper « Que dit la fiche que mon infirmière m'a remise ? », « Poser ma question » | La réponse, sa source, et la signature du modèle | Elle demande ce que dit sa fiche. Le modèle répond à partir de son dossier, nomme sa source, et se signe : une aide automatisée, hébergée avec Télésoin. |
| 3 | « Effacer cette réponse » | La réponse retirée de l'écran | Elle efface la réponse : sur une tablette partagée, personne d'autre ne la lira. |

**Contrôles** :

- La réponse affichée est celle du modèle, à l'instant; la signature nomme le modèle et son hébergement.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 11 — L'assistant IA passe la main à l'équipe (critère 21.2)

**Ce que montre la diapositive** : Une question de santé n'obtient jamais d'avis : l'assistant propose de la transmettre, et l'infirmière la reçoit.

- **Carton-titre** (4 s, README § 4.1) : « 21.2 — L'assistant IA passe la main à l'équipe » — sécurité et IA — DEMO-SEC-11.
- **Compte** : clé `usagere`.
- **Écran** : `/mon-espace/11111111-1111-4111-8111-111111111111` — titre « Bonjour ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper « Je suis essoufflée depuis ce matin, est-ce normal ? », « Poser ma question » | L'orientation vers l'équipe, et le message déjà rédigé | Louise écrit qu'elle est essoufflée. L'assistant ne donne aucun avis : il oriente vers son équipe, et a déjà rédigé le message. |
| 2 | « Transmettre à mon équipe » | « Votre message est parti » | Elle le transmet d'un geste. |
| 3 | Fil de Louise, à la messagerie de l'infirmière | Le message de Louise, arrivé | Chez l'infirmière, le message est arrivé. C'est une personne qui répond, pas le modèle. |

**Contrôles** :

- Le message transmis est lu dans le fil de l'infirmière par l'API, puis montré à l'écran.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

## Diapositive 12 — Retrait de l'autorisation : l'IA s'arrête (critère 20.1)

**Ce que montre la diapositive** : L'organisme retire son autorisation : l'assistant disparaît de l'espace de l'usagère, sans rien laisser croire.

- **Carton-titre** (4 s, README § 4.1) : « 20.1 — Retrait de l'autorisation : l'IA s'arrête » — sécurité et IA — DEMO-SEC-12.
- **Compte** : clé `exploitation`.
- **Écran** : `/exploitation` — titre « Registre des établissements ».
- **État de départ** : L'écran de la diapositive, ouvert hors champ.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Restreindre ou retirer » l'autorisation, « Retrait », écrit et motif, « Retirer l'autorisation » | Autorisation retirée, usage suspendu | Si l'organisme retire son autorisation, l'exploitation l'inscrit, avec l'écrit et le motif. |
| 2 | Le panneau de gouvernance | « Usage suspendu »; l'historique de l'autorisation demeure | L'usage de l'IA cesse aussitôt. L'historique, lui, demeure. |

**Contrôles** :

- Hors champ, après : l'autorisation de répétition est retirée, le moteur local est remis.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le dernier écran reste affiché.

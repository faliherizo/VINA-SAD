# ADR-0021 — Un appel sans réponse est constaté par le serveur, non par un navigateur

- **Statut** : Proposé
- **Date** : 2026-11-18
- **Exigences** : FONC-S12 (inventaire des fonctions offertes), section 10.4 de l'avis (appels audio
  et vidéo), règle « aucune adresse sans interface »

## Contexte et problème

Un appel qui sonne plus de `SessionAppel.DELAI_DE_REPONSE` (deux minutes) sans que personne ne le
rejoigne doit passer à l'état `MANQUE` : c'est le signal d'un usager devenu injoignable, et c'est ce
que comptent les compteurs du pilotage (`manques`).

Deux chemins y menaient :

1. l'adresse `POST /api/appels/{identifiant}/sans-reponse`, qu'un client devait appeler à
   l'expiration de sa sonnerie ;
2. le balayage `PasserUnAppel.cloreLesAppelsSansReponse`, appelé chaque minute par
   `OrdonnanceurEcheances`.

Aucune interface — ni le web, ni le mobile — n'appelait l'adresse : seuls la simulation d'API des
essais de bout en bout et l'inventaire la mentionnaient. La vérification `verifier-adresses` ne
l'avait pas signalée, parce qu'elle comptait la simulation d'une adresse (`page.route(...)`) comme
un appel.

## Facteurs de décision

- Un appel sans réponse doit être constaté **même si personne n'a d'écran ouvert** : l'appelant a pu
  fermer son onglet, perdre le réseau, ou mettre son téléphone en veille.
- Une seule source pour l'état `MANQUE`, pour que le compteur du pilotage ne dépende pas du client
  qui a passé l'appel.
- Aucune adresse sans interface (règle de l'utilisateur, `npm run verifier-adresses`).

## Options envisagées

1. **Le balayage du serveur est la seule voie; l'adresse est retirée** (retenue).
2. Brancher l'adresse sur l'appelant web et mobile à l'expiration de la sonnerie, en gardant le
   balayage en filet.
3. Garder l'adresse en dérogation de `verifier-adresses`.

## Décision

Option 1.

- `POST /api/appels/{identifiant}/sans-reponse` et `PasserUnAppel.marquerManque` sont retirés;
  `SessionAppel.marquerManque` reste, appelé par le balayage.
- `fonctions-offertes.txt` consigne le retrait (`retrait … | décision : ADR-0021`).
- Les essais HTTP vérifient le balayage tel que l'ordonnanceur l'appelle : un appel qui sonne encore
  reste rejoignable, un appel ouvert au-delà du délai est marqué `MANQUE`.
- `verifier-adresses` ne compte plus une adresse simulée comme une adresse appelée.

## Conséquences

- Positives : l'état `MANQUE` ne dépend plus d'un navigateur resté ouvert; une seule voie à tester;
  une adresse de moins à protéger.
- Négatives : le constat arrive au plus une minute après l'expiration (période de l'ordonnanceur,
  `telesoin.ordonnanceur.appels-ms`), et non à la seconde. Les écrans le masquent déjà : la liste des
  appels rejoignables filtre ceux dont le délai est écoulé (`SessionAppel.estRejoignableA`).
- Option 2 écartée : deux voies pour le même constat, dont l'une dépend d'un client qui peut
  disparaître au moment exact où elle devrait servir; le balayage resterait de toute façon
  indispensable.
- Option 3 écartée : une dérogation sans interface à venir n'est qu'un oubli consigné.

# Refonte SAD mobile — écrans de l'intervenante (M01 à M10)

> Révision 2026-12-07. Suite de [`00_refonte_sad_mobile.md`](00_refonte_sad_mobile.md) (principes, système visuel,
> règles communes § 5). Chaque écran donne : son rôle, ses zones numérotées (① ② … du schéma), ses états, les
> exigences du Devis servies et les points d'entrée appelés. Les points d'entrée existent tous dans l'API
> (vérifié le 2026-12-07 contre les contrôleurs); aucun n'est à créer pour l'intervenante.
>
> Données des schémas : fictives, celles de la démonstration (Louise Tremblay, Isabelle Roy, secteur Nord).

Règles propres à l'intervenante, en plus des règles communes :

- **Cibles de 48 points** au moins, cases à cocher comprises (zone touchable pleine largeur, 44 px d'écart entre
  deux cases : une main gantée ne coche pas la voisine).
- **Témoin des envois** en haut à droite de chaque écran, toujours visible et toujours écrit : « Envois ✓ »,
  « 2 en attente », « Hors ligne · 2 en attente », « À trancher (1) ». Il ouvre M10.
- **Hors ligne d'abord** : M01 à M07 se lisent et se saisissent sans réseau, depuis le paquet chiffré de la tournée
  (16.11); M08 et M09 affichent « À jour à 08 h 12 » et restent lisibles.

---

## M01 — Ma journée

![M01](svg/M01-ma-journee.svg)

Écran d'ouverture de l'intervenante. Il répond, dans l'ordre, à : *est-ce que mes envois sont passés ?*, *où je
vais maintenant ?*, *qu'est-ce qui m'attend aujourd'hui ?*, *qu'est-ce qui a changé depuis ce matin ?*

| Zone | Contenu | Règle |
|---|---|---|
| ① | Titre, date, nom et profession; témoin des envois | Le témoin est un bouton (nom accessible « État des envois : tout est envoyé ») qui ouvre M10 |
| ② | **Prochaine visite** : heure, personne, âge, adresse, temps de route, consigne de sécurité, « Ouvrir la visite » (M04) et « Itinéraire » (application de navigation du système) | La consigne (3.5) est reprise ici pour être lue **avant** de partir; le liseré de vigilance est doublé du mot « Consigne » |
| ③ | Quatre compteurs : visites (faites), tâches dues (en retard), documents à signer, messages non lus | Chaque compteur est un bouton vers M02, M08, M07, M09; le compteur seul n'est jamais l'unique indice d'un retard (« 1 en retard » écrit) |
| ④ | **Changements depuis 7 h** : visite ajoutée, déplacée, retirée, avec le motif; « Voir la tournée mise à jour » | Annonce polie (`accessibilityLiveRegion="polite"`) à l'arrivée d'un changement (6.5) |

**États** : chargement (squelette des cartes, pas de libellé « Chargement » répété); journée sans visite (« Aucune
visite planifiée aujourd'hui. Les changements apparaîtront ici. »); hors ligne (cartes ② et ④ depuis le paquet,
compteurs ③ « à jour à … »); paquet absent et hors ligne (« La tournée n'a pas pu être chargée. Elle le sera dès le
retour du réseau. »).

**Exigences** : 6.4 (horaire et renseignements transmis), 6.5 (réaffectation rapide visible), 6.9 (état de la
synchronisation), 5.6 (tâches), 4.8 (à signer), 10.1 (messages).
**Points d'entrée** : `GET /api/terrain/tournee`, `GET /api/taches/compteurs`, `GET /api/signatures/a-traiter`,
`GET /api/echanges`.

---

## M02 — Ma tournée (liste)

![M02](svg/M02-ma-tournee.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Bascule **Liste / Carte** (boutons à état `aria-pressed`) | La liste est la vue par défaut et la seule hors réseau |
| ② | Visites dans l'ordre de la route : rang, heure, personne, service et durée, temps de déplacement depuis l'arrêt précédent, **état écrit** (Faite, À faire, Ajoutée, Déplacée, Annulée) | Une carte = une cible qui ouvre M04; liseré vert doublé du mot « Faite » |
| ③ | **Écart de route** : si l'intervenante ouvre la visite 3 avant la 2, un bandeau demande le motif; « Indiquer le motif de l'écart » ouvre une liste de motifs configurés | Le motif est enregistré avec la route exécutée (6.6), il n'empêche pas de travailler |

Sous-titre : nombre de visites, distance totale, heure de la dernière mise à jour du paquet.

**États** : tournée vide, hors ligne (« Hors réseau, la liste reste lisible »), visite annulée en cours de journée
(carte grisée **et** pastille « Annulée », motif sous le nom).
**Exigences** : 6.3, 6.4, 6.6, 6.8. **Points d'entrée** : `GET /api/terrain/tournee`,
`POST /api/terrain/synchronisations` (route exécutée et motif d'écart).

---

## M03 — Carte de la route

![M03](svg/M03-carte-de-la-route.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Carte : arrêts numérotés dans l'ordre (le chiffre est écrit dans la pastille), tracé, position « Vous » relevée une fois à l'ouverture | Tuiles servies par l'établissement (PMTiles, E-11); aucune position suivie en continu (ADR-0103) |
| ② | Fiche de l'arrêt touché : heure, personne, temps et distance; « Ouvrir la visite », « Itinéraire » | Chaque arrêt est aussi atteignable par la liste : la carte n'est jamais le seul chemin (alternative textuelle) |

**États** : hors réseau ou tuiles absentes (la carte disparaît, message « Carte indisponible hors réseau — la liste
reste à jour » et bascule sur Liste); position refusée (pas de point « Vous », aucun rappel insistant).
**Exigences** : 6.3, 6.8.

---

## M04 — Visite

![M04](svg/M04-visite.svg)

Écran poussé par-dessus la tournée (retour nommé « ‹ Ma tournée »). Il suit l'ordre réel d'une visite.

| Zone | Contenu | Règle |
|---|---|---|
| ① | **Consignes et allergies** en tête, avant tout geste : consigne de sécurité (vigilance), allergie (critique) | 3.5 : mises en évidence, toujours écrites, annoncées en premier par le lecteur d'écran |
| ② | « Je suis arrivée » : relève l'heure d'arrivée (début du service, 7.1); une fois touché, devient « Arrivée à 08 h 58 » | Heure corrigeable dans M06 |
| ③ | **À faire pendant la visite** : interventions prévues au plan, à cocher au fil de la visite | Cases de 48 points espacées de 44 px; cochées, elles alimentent les tâches réalisées de M06 |
| ④ | Plan en vigueur (objectif, date) et dernière note, avec « Plan complet » et « Toutes les notes » | Lecture seule (3.6, 4.2); les notes s'affichent en ordre chronologique inverse |
| ⑤ | Gestes de la visite : « Documenter » (M05), « Joindre une photo » (sélecteur du système, sans permission), « Confirmer le service rendu » (M06) | Un seul geste principal : la confirmation |

**États** : visite déjà confirmée (zones ② et ⑤ remplacées par « Service confirmé à 09 h 41 — Ajouter un addenda »);
fiche absente du paquet (message, et rien d'inventé); hors ligne (tout est lisible, les gestes s'enregistrent sur
l'appareil).
**Exigences** : 3.2, 3.5, 3.6, 4.2, 6.4, 7.1. **Point d'entrée** : paquet de `GET /api/terrain/tournee`.

---

## M05 — Documenter

![M05](svg/M05-documenter.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Trois modes : **Note**, **Formulaires (n)**, **Addenda** | L'addenda (4.6) s'ajoute à une note déjà envoyée sans la remplacer |
| ② | Gabarit choisi selon la profession (4.9), observation en texte libre; **brouillon chiffré** sur l'appareil, heure de la dernière sauvegarde | 4.5 : saisie progressive, rien ne se perd si l'application est fermée |
| ③ | Formulaire configuré (échelle de Braden) **prérempli** depuis l'évaluation précédente : champs remplis sur total, score calculé; « Revoir et confirmer » | 4.3, 4.4 : rien n'est enregistré sans relecture |
| ④ | « Enregistrer la note » : part à l'envoi suivant; hors réseau, attend sur l'appareil | 6.9; « Consigné par Isabelle Roy, 09 h 21 » apparaît après l'envoi (4.7) |

**États** : champ obligatoire vide (message sous le champ qui dit quoi saisir, focus déplacé dessus); gabarit retiré
entre-temps par l'administration (le brouillon reste, avec l'avis « Ce gabarit a été remplacé : vos réponses sont
gardées »).
**Exigences** : 4.1, 4.3, 4.4, 4.5, 4.6, 4.7, 4.9, 3.7. **Points d'entrée** : `POST /api/terrain/synchronisations`;
photo par le sélecteur du système (aucune permission, reste-à-faire § 4.1).

---

## M06 — Confirmer le service

![M06](svg/M06-confirmer-le-service.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Service, lieu, **début, fin, durée** relevés; « Corriger les heures » | 7.1; une correction garde l'heure relevée et la corrigée (4.7) |
| ② | **Le service a été** : Rendu, Partiellement rendu, Non rendu, Refusé, Reporté | 7.2; boutons à état exclusifs (rôle `radio`). « Annulé » n'est pas offert sur le terrain : l'annulation vient de la planification et apparaît en M02 |
| ③ | **Motif** exigé dès que le service n'est pas entièrement rendu, liste configurée | 7.3; le bouton « Confirmer » reste actif et, touché sans motif, déplace le focus sur le champ avec le message « Choisissez le motif » |
| ④ | **Preuve de la visite** offerte selon l'établissement : signature de l'usager, position relevée une fois (± 50 m) | 7.6; seul le constat est conservé (la position n'est pas gardée), mention écrite |
| — | « Faire signer l'usager » (secondaire), « Confirmer le service » (principal) | La signature s'ouvre en plein écran, en paysage permis |

**États** : confirmation envoyée, en attente, ou à trancher (le bureau a modifié la visite entre-temps : renvoi à
M10); usager absent (motif « Usager absent » prérempli si choisi depuis M04).
**Exigences** : 7.1, 7.2, 7.3, 7.6. **Point d'entrée** : `POST /api/terrain/synchronisations` (constat et preuve).

---

## M07 — Documents à signer

![M07](svg/M07-documents-a-signer.svg)

Atteint depuis le compteur « À signer » de M01. Aujourd'hui sur le web seulement.

| Zone | Contenu | Règle |
|---|---|---|
| ① | Liste : document, personne, auteur, **échéance écrite**; « Lire et signer » ou « Lire et cosigner » selon le rôle | 4.8 : le geste offert dépend du rôle et du type de document, tel que le serveur le dit (`regles`) |
| ② | Signature : le document se lit en entier avant le geste; « Je confirme être l'autrice de cette note »; « Signer » ou « Refuser… » (motif exigé) | La signature date et scelle (empreinte vérifiable, VinaSign); chaque acte redemande le mot de passe et exige le réseau (preuve d'identité consommée par l'acte, ADR-0041) — la note de visite, elle, se signe hors ligne (ADR-0171) |

**États** : rien à signer (« Aucun document en attente de votre signature »); document modifié depuis l'ouverture
(signature refusée par le serveur, message « Le document a changé : relisez-le »); refus (motif affiché à l'auteur).
**Exigences** : 4.8, 4.2 (PTI cosigné). **Points d'entrée** : `GET /api/signatures/a-traiter`,
`POST /api/signatures/usagers/{usager}/documents/{type}/{document}/signature`, `…/cosignature`, `…/refus`.

---

## M08 — Mes tâches

![M08](svg/M08-mes-taches.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Filtres **À faire (n)** / **Faites**; « + Ajouter » une tâche ponctuelle (5.7 : intitulé, personne, échéance) | Le compteur entre parenthèses est lu avec le libellé |
| ② | Tâches groupées **En retard** puis **Aujourd'hui** : intitulé, personne, échéance; « Changer l'état » | Le groupe « En retard » est écrit, et son liseré n'est qu'un renfort |
| ③ | Changement d'état : Réalisée, Partielle, Reportée, Refusée; « Enregistrer l'état » | 5.6; motif demandé pour Partielle, Reportée, Refusée |

**États** : aucune tâche; hors ligne (liste lisible « À jour à 08 h 12 », changements d'état mis en attente).
**Exigences** : 5.6, 5.7. **Points d'entrée** : `GET /api/taches`, `GET /api/taches/compteurs`, `POST /api/taches`,
`POST /api/taches/{identifiant}/transitions/{transition}`.

---

## M09 — Messages de l'équipe

![M09](svg/M09-messages-de-l-equipe.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Rappel « Échanges réservés aux personnes autorisées » | 10.1 : seuls les membres du fil lisent; aucun aperçu du contenu sur l'écran verrouillé (notification sans contenu) |
| ② | Fils : équipe du secteur, puis un fil par dossier; dernier message, heure, **« Non lu »** écrit | Non lus en tête |
| ③ | Fil ouvert : auteur, heure, message; réponse; « Envoyer » | Hors ligne, la réponse attend et le témoin l'indique |

**Exigences** : 10.1, 6.5 (un changement de tournée annoncé par l'équipe). **Points d'entrée** : `GET /api/echanges`
et les fils de `/api/echanges`.

---

## M10 — Envois et hors ligne

![M10](svg/M10-envois-et-hors-ligne.svg)

Ouvert par le témoin des envois, depuis tout écran.

| Zone | Contenu | Règle |
|---|---|---|
| ① | État du réseau en toutes lettres : « Hors ligne : la tournée reste lisible » | Annonce polie au changement |
| ② | **En attente sur l'appareil (n)** : quoi, pour qui, quand; « Réessayer maintenant » | 6.9 : l'envoi repart de lui-même au retour du réseau; le bouton n'est qu'un raccourci |
| ③ | **À trancher (n)** : le bureau a modifié la même donnée pendant la saisie; les deux versions sont gardées; « Voir », « Garder la mienne » | Rien n'est écrasé sans décision (réconciliation) |
| ④ | **Ce que garde l'appareil** : tournée et brouillons chiffrés, clé dans le trousseau du système, date d'effacement | 16.11 : effacement à l'échéance, réseau ou non |

**Exigences** : 6.8, 6.9, 16.11. **Points d'entrée** : `POST /api/terrain/synchronisations`,
`/api/terrain/reconciliations`.

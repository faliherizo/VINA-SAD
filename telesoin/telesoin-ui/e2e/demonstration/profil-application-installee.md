# Application installee — démonstration

> Scénario de démonstration filmé de la campagne **US-628**. Méthode, ordre du film et contrôles : [README](README.md).
> Écrit par `outils/ecrire-les-scenarios-du-film.mjs` à partir de sa source unique,
> [`donnees/profil-application-installee.json`](donnees/profil-application-installee.json) : corriger le JSON, jamais ce fichier.

| | |
|---|---|
| Comptes | inf.tremblay, puis louise.tremblay et proche.demonstration |
| Rôles | `ROLE_TS_INTERVENANT`, `ROLE_TS_USAGER`, `ROLE_TS_PROCHE_AIDANT` |
| Surface | Application Android installée (APK), téléphone simulé AVD TelesoinDemo, Android 14, écran enregistré par screenrecord à vitesse réelle |
| Place dans le film | Acte 14 du film : l'application mobile installée, du soin à la maison |

**Préalables, hors champ** :

- Pile locale de tournage démarrée; l'APK construit avec `EXPO_PUBLIC_RACINE_API=http://localhost:14400` est installé, et `adb reverse` relie le téléphone à la pile (`us-628/moteur/appareil.ts`).
- Deux visites du jour déjà passées chez Sophie Boucher, confiées à `inf.tremblay` (API, hors champ).

**Remise en état** :

- Le réseau du téléphone est rétabli après chaque diapositive.
- Les données restent sur la pile de tournage; rien n'est écrit sur le serveur OVH.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Horaire, route et renseignements transmis à l'intervenant | 6.4, 1.1 | `appareil : Ma journée` | 0 min 50 s |
| 2 | Saisie progressive et brouillons | 4.5 | `appareil : Visite` | 0 min 50 s |
| 3 | Plusieurs mécanismes de confirmation selon le profil | 7.6, 7.1 | `appareil : Confirmer avec une preuve` | 0 min 50 s |
| 4 | Mode hors ligne sécurisé | 6.8 | `appareil : Ma tournée` | 0 min 50 s |
| 5 | Synchronisation automatique au retour du réseau | 6.9 | `appareil : Ma tournée` | 0 min 50 s |
| 6 | Tâche ponctuelle avec échéance et réalisation | 5.7 | `appareil : Mes tâches` | 0 min 50 s |
| 7 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `appareil : Messages de l'équipe` | 0 min 50 s |
| 8 | Solution et documentation en français | 1.1 | `appareil : Accueil` | 0 min 50 s |
| 9 | Communications protégées, limitées aux destinataires autorisés | 10.1, 3.2 | `appareil : Messages` | 0 min 50 s |
| 10 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `appareil : Mon compte` | 0 min 50 s |
| 11 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `appareil : appel entrant, puis salle d'appel` | 1 min 00 s |
| 12 | Communications protégées, limitées aux destinataires autorisés | 10.1 | `appareil : Qui accompagnez-vous ?` | 0 min 50 s |
| | **Total** | | | **10 min 10 s** |

## Diapositive 1 — Horaire, route et renseignements transmis à l'intervenant (critère 6.4, 1.1)

**Ce que montre la diapositive** : L'application installée sur un téléphone Android : la journée, la tournée, la fiche de la visite.

- **Carton-titre** (4 s, README § 4.1) : « 6.4, 1.1 — Horaire, route et renseignements transmis à l'intervenant » — application installee — DEMO-APP-01.
- **Compte** : clé `intervenante`.
- **Écran** : `appareil : Ma journée` — titre « Ma journée ».
- **État de départ** : Application installée, jamais ouverte.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter avec `inf.tremblay` | « Ma journée » | Voici l'application installée sur un téléphone Android. Julie Tremblay se connecte, et sa journée s'affiche. |
| 2 | Onglet « Ma tournée », puis descendre jusqu'aux visites | Les visites du jour, heure par heure | Sa tournée du jour est téléchargée, puis gardée chiffrée sur l'appareil. |
| 3 | Ouvrir la visite, descendre de l'adresse au plan | Adresse, consignes de sécurité, plan en vigueur | La fiche de la visite donne l'adresse, les consignes de sécurité et le plan d'intervention. |

**Contrôles** :

- La visite préparée hors champ est celle qui s'ouvre.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : La fiche reste ouverte.

## Diapositive 2 — Saisie progressive et brouillons (critère 4.5)

**Ce que montre la diapositive** : Une note commencée survit à la fermeture complète de l'application.

- **Carton-titre** (4 s, README § 4.1) : « 4.5 — Saisie progressive et brouillons » — application installee — DEMO-APP-02.
- **Compte** : clé `intervenante`.
- **Écran** : `appareil : Visite` — titre « Visite ».
- **État de départ** : Fiche de la visite.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Écrire dans « Texte de la note » | Le texte saisi | Elle commence sa note d'intervention. |
| 2 | Fermer l'application pour de bon, puis la rouvrir | L'application redémarre | Puis elle ferme l'application, comme si le téléphone s'éteignait, et la rouvre. |
| 3 | Rouvrir la même visite, descendre à la note | Le texte commencé, intact | Le texte commencé est toujours là : il était gardé, chiffré, sur l'appareil. |

**Contrôles** :

- Le texte repris égale le texte saisi.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : La visite reste ouverte.

## Diapositive 3 — Plusieurs mécanismes de confirmation selon le profil (critère 7.6, 7.1)

**Ce que montre la diapositive** : L'usagère signe du doigt sur le téléphone de l'infirmière.

- **Carton-titre** (4 s, README § 4.1) : « 7.6, 7.1 — Plusieurs mécanismes de confirmation selon le profil » — application installee — DEMO-APP-03.
- **Compte** : clé `intervenante`.
- **Écran** : `appareil : Confirmer avec une preuve` — titre « Confirmer avec une preuve ».
- **État de départ** : Fiche de la visite.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Réalisé », puis « Confirmer en ligne avec une preuve » | Les mécanismes offerts à son profil | Le service est rendu. Elle le confirme avec une preuve, choisie selon son profil. |
| 2 | « Signature de l'usager », nom de qui signe, tracé au doigt | Le récapitulatif, puis « Signature tracée. » | L'usagère lit le récapitulatif, puis signe du doigt, directement sur le téléphone. |
| 3 | « Confirmer maintenant » | « Service confirmé, avec sa preuve. » | Le service est confirmé, avec sa preuve. |

**Contrôles** :

- Le serveur tient un service rendu « Réalisé » pour cette visite.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : La fiche reste ouverte.

## Diapositive 4 — Mode hors ligne sécurisé (critère 6.8)

**Ce que montre la diapositive** : Mode avion : la tournée se lit, la confirmation se garde sur l'appareil.

- **Carton-titre** (4 s, README § 4.1) : « 6.8 — Mode hors ligne sécurisé » — application installee — DEMO-APP-04.
- **Compte** : clé `intervenante`.
- **Écran** : `appareil : Ma tournée` — titre « Ma tournée ».
- **État de départ** : Ma tournée, en ligne.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Le téléphone passe en mode avion | « État des envois : hors ligne » | Le téléphone passe en mode avion : plus aucun réseau. L'application le dit. |
| 2 | Ouvrir la seconde visite | La fiche, lue sur l'appareil | La fiche de la visite s'ouvre quand même, depuis l'appareil. |
| 3 | « Réalisé », « Mettre la confirmation en file » | « 1 saisie attend sur l'appareil » | Elle confirme le service. La saisie attend sur l'appareil, chiffrée. |

**Contrôles** :

- Le serveur n'a rien reçu pendant la coupure.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le téléphone reste en mode avion.

## Diapositive 5 — Synchronisation automatique au retour du réseau (critère 6.9)

**Ce que montre la diapositive** : Le réseau revient : la saisie part sans un geste.

- **Carton-titre** (4 s, README § 4.1) : « 6.9 — Synchronisation automatique au retour du réseau » — application installee — DEMO-APP-05.
- **Compte** : clé `intervenante`.
- **Écran** : `appareil : Ma tournée` — titre « Ma tournée ».
- **État de départ** : Une confirmation en attente, mode avion.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « État des envois » | La saisie en attente | L'état des envois montre la confirmation en attente. |
| 2 | Quitter l'écran; le mode avion se désactive; ne rien toucher | La saisie part seule | Le réseau revient. Sans aucun geste, la confirmation part d'elle-même. |
| 3 | Rouvrir l'état des envois | « Rien n'attend sur l'appareil. » | Plus rien n'attend sur l'appareil. |

**Contrôles** :

- Le serveur a reçu la confirmation, une fois.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Retour à l'application en ligne.

## Diapositive 6 — Tâche ponctuelle avec échéance et réalisation (critère 5.7)

**Ce que montre la diapositive** : Ajouter une tâche depuis le téléphone, puis changer son état.

- **Carton-titre** (4 s, README § 4.1) : « 5.7 — Tâche ponctuelle avec échéance et réalisation » — application installee — DEMO-APP-06.
- **Compte** : clé `intervenante`.
- **Écran** : `appareil : Mes tâches` — titre « Mes tâches ».
- **État de départ** : Ma tournée.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Mes tâches » | Ses tâches ouvertes | Ses tâches l'attendent dans leur onglet. |
| 2 | « Ajouter une tâche » : pour qui, quoi, échéance | « Tâche ajoutée. » | Elle en ajoute une pour Sophie Boucher : rappeler la pharmacie, avec une échéance. |
| 3 | « Changer l'état », « Annuler », motif, « Enregistrer l'état » | « État enregistré. » | La pharmacie a déjà répondu. Elle annule la tâche, et le motif est exigé. |

**Contrôles** :

- La tâche n'est plus ouverte après le geste.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Mes tâches reste ouvert.

## Diapositive 7 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : L'infirmière répond au pilote clinique depuis le téléphone.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — application installee — DEMO-APP-07.
- **Compte** : clé `intervenante`.
- **Écran** : `appareil : Messages de l'équipe` — titre « Messages de l'équipe ».
- **État de départ** : Mes tâches.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Messages de l'équipe », ouvrir la discussion avec le pilote | Les messages échangés | Les messages de son équipe restent dans l'application, jamais dans un texto. |
| 2 | Écrire une réponse, « Envoyer » | La réponse dans le fil | Elle répond au docteur Gagnon. Le message part aussitôt. |

**Contrôles** :

- La réponse est au fil.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : L'infirmière rend le téléphone.

## Diapositive 8 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : La même application, sur le téléphone de l'usagère : son accueil, une mesure transmise.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — application installee — DEMO-APP-08.
- **Compte** : clé `usagere`.
- **Écran** : `appareil : Accueil` — titre « Accueil ».
- **État de départ** : Application déconnectée.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter avec `louise.tremblay` | « Prochaine visite », « À faire aujourd'hui » | La même application sert aussi à l'usagère. Louise Tremblay voit sa prochaine visite et ce qu'on attend d'elle. |
| 2 | Onglet « Mes mesures », « Saisir ma mesure », 96, « Envoyer » | « Merci, votre mesure est transmise. » | Elle saisit sa saturation en oxygène et l'envoie à son équipe. |

**Contrôles** :


- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : L'application reste ouverte.

## Diapositive 9 — Communications protégées, limitées aux destinataires autorisés (critère 10.1, 3.2)

**Ce que montre la diapositive** : L'usagère écrit à son équipe et lit sa santé.

- **Carton-titre** (4 s, README § 4.1) : « 10.1, 3.2 — Communications protégées, limitées aux destinataires autorisés » — application installee — DEMO-APP-09.
- **Compte** : clé `usagere`.
- **Écran** : `appareil : Messages` — titre « Messages ».
- **État de départ** : Mes mesures.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Messages », écrire, « Envoyer » | Le message dans le fil | Elle écrit à son équipe de soins. |
| 2 | Onglet « Ma santé », descendre | Ce que l'équipe partage de son dossier | Et elle lit ce que l'équipe partage de son dossier de santé. |

**Contrôles** :


- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Ma santé reste ouverte.

## Diapositive 10 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : L'usagère voit qui consulte son dossier, et tient ses consentements.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — application installee — DEMO-APP-10.
- **Compte** : clé `usagere`.
- **Écran** : `appareil : Mon compte` — titre « Mon compte ».
- **État de départ** : Ma santé.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Onglet « Mon compte », descendre à « Qui a accès à mes données » | Le proche aidant autorisé | Dans son compte, elle voit qui a accès à ses données : son proche aidant, parce qu'elle l'a autorisé. |
| 2 | « Mes consentements » | Chaque consentement, séparément | Chaque consentement se donne ou se retire séparément, de sa main. |

**Contrôles** :


- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : L'usagère se déconnecte.

## Diapositive 11 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Son infirmière l'appelle en vidéo : la personne répond sur son téléphone, se voit et la voit, puis raccroche.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — application installee — DEMO-APP-12.
- **Compte** : clé `usagere`.
- **Écran** : `appareil : appel entrant, puis salle d'appel` — titre « Votre équipe vous appelle en vidéo ».
- **État de départ** : Application ouverte au nom de l'usagère; son infirmière, sur l'ordinateur, ouvre le dossier.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | L'infirmière lance « Appel vidéo » depuis le dossier (hors champ, sur l'ordinateur) | « Votre équipe vous appelle en vidéo », « Répondre » et « Refuser l'appel » | Son infirmière l'appelle en vidéo depuis son dossier. Le téléphone sonne, et dit qui appelle et pour quoi. |
| 2 | « Répondre » | La salle d'appel : « Appel en cours », l'image de l'infirmière | Elle répond. L'appel passe par le serveur média de l'établissement, chiffré, et n'est pas enregistré. |
| 3 | « Raccrocher » | L'espace de la personne, l'appel terminé | Elle raccroche quand elle le veut : l'appel prend fin des deux côtés, et le dossier en garde la trace. |

**Contrôles** :

- Au serveur : un appel vidéo ouvert par l'infirmière, terminé, la personne parmi ses participants.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Son proche aidant se connecte à son tour (diapositive suivante).

## Diapositive 12 — Communications protégées, limitées aux destinataires autorisés (critère 10.1)

**Ce que montre la diapositive** : Le proche ne voit que la personne qui l'a autorisé.

- **Carton-titre** (4 s, README § 4.1) : « 10.1 — Communications protégées, limitées aux destinataires autorisés » — application installee — DEMO-APP-11.
- **Compte** : clé `proche`.
- **Écran** : `appareil : Qui accompagnez-vous ?` — titre « Qui accompagnez-vous ? ».
- **État de départ** : Application déconnectée.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter avec `proche.demonstration` | « Qui accompagnez-vous ? », Louise Tremblay seulement | Son proche aidant se connecte à son tour. L'application ne lui propose que la personne qui l'a autorisé. |
| 2 | « Continuer avec Tremblay, Louise » | L'espace de la personne accompagnée | Il suit sa prochaine visite et les mesures attendues, dans les limites de ce consentement. |

**Contrôles** :


- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Fin du film.

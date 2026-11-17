# Décisions d'architecture — dossier de santé

Format [MADR](https://adr.github.io/madr/). Les décisions AD-01 à AD-29 figurent dans
[l'architecture de la plateforme](../architecture-solution.md) ; AD-30 concerne l'aide à
l'interprétation. Ce document couvre **AD-31 à AD-46**.

---

## AD-31 — Le dossier de santé est un contexte métier du service existant, non un nouveau service

**Statut** : accepté · **Date** : 2026-08-19

### Contexte

Le dossier de santé introduit sept tables, une trentaine d'invariants et un écran. La tentation
naturelle, dans un paysage où le socle SIGCT est découpé en applications séparées (`usager`,
`infosante`, `infosocial`, `rx`, `lamaa`), est de reproduire ce découpage et d'en faire un service.

### Options envisagées

1. **Nouveau service `telesoin-sante`**, base propre, API propre.
2. **Nouveau module Maven** dans le même dépôt, base partagée.
3. **Nouveau contexte métier** (`domain.sante`) dans les modules existants.

### Décision

**Option 3.** Le dossier de santé devient un contexte métier dans `telesoin-domain`,
`telesoin-application` et `telesoin-infrastructure`, sans nouveau module ni nouveau déploiement.

### Justification

La cohorte cible est d'environ **400 usagers** (AD sur la volumétrie). Un service séparé ajouterait
un déploiement, une authentification inter-services, une transaction distribuée pour figer le
contexte d'une consultation (règle C4), et une source d'incohérence entre deux bases — pour un débit
qu'une seule base absorbe sans effort.

Le découpage du socle SIGCT en applications séparées reflète une **histoire organisationnelle**
(Info-Santé, Info-Social et le registre des usagers sont administrés par des équipes différentes),
non une contrainte technique. Le reproduire ici importerait le coût sans la raison.

### Conséquences

- **Positives** : une transaction, une base, un déploiement ; la règle C4 tient sans mécanisme distribué.
- **Négatives** : `telesoin-domain` grossit. Contrepartie : la règle de dépendance entre contextes est
  vérifiée par un test d'architecture, et non par la séparation physique.
- **Réversible** : si le dossier de santé devait un jour servir d'autres produits, le port de lecture
  `LectureDuDossierDeSante` est déjà la couture par laquelle l'extraire.

---

## AD-32 — Les objets structurés remplacent les champs de texte libre du socle

**Statut** : accepté · **Date** : 2026-08-19

### Contexte

`InformationsGeneralesDTO` du socle `usager-ng-core` range **diagnostic, allergie, précaution,
conduite, profil, milieu de vie et commentaire dans sept champs de texte libre**. Ce modèle est en
production et fonctionne : les intervenants le remplissent.

### Décision

Le dossier de santé remplace ces champs par des **objets datés, typés et imputables** :
`ProblemeDeSante`, `AllergieOuIntolerance`, `LigneDeMedication`. Le texte libre demeure, comme
*précision* attachée à chaque objet.

### Justification

Le texte libre est commode à la saisie et **inexploitable ensuite**. Trois questions que le modèle du
socle ne peut pas trancher :

- « Combien de personnes de la cohorte ont une insuffisance cardiaque ? » — nécessiterait de lire
  400 champs de texte.
- « Depuis quand ce problème est-il actif ? » — la date n'existe pas.
- « Cette allergie a-t-elle été relue depuis 2019 ? » — l'auteur et la date n'existent pas.

Ce ne sont pas des besoins d'analyse théoriques : ce sont ceux de la section 17 de l'avis
(traçabilité et évaluation) et de l'aide à l'interprétation.

### Conséquences

- **Positives** : cohortes filtrables, historique daté, aide à l'interprétation contextualisée.
- **Négatives** : la saisie est plus longue qu'un champ de texte. Atténuation : le codage reste
  **facultatif** (AD-33), et seuls le libellé, la date et la criticité sont exigés.
- **Migration** : aucune. VINA TÉLÉSOIN ne reprend pas les données du socle ; le dossier se constitue
  au fil des consultations.

---

## AD-33 — Le codage clinique est facultatif mais conservé

**Statut** : accepté · **Date** : 2026-08-19

### Contexte

CIM-10 et SNOMED CT sont les terminologies de référence. Aucun serveur de terminologie n'est
disponible dans le périmètre du projet, et aucune des deux n'est requise par l'avis.

### Options envisagées

1. **Codage obligatoire** avec une liste embarquée.
2. **Aucun codage** : libellé libre seulement.
3. **Codage facultatif**, avec `systeme_de_codage` + `code` conservés quand ils sont fournis.

### Décision

**Option 3.**

### Justification

L'option 1 ferait saisir un code approximatif — un « code le plus proche » est pire qu'aucun code,
parce qu'il a l'apparence de la précision. L'option 2 interdirait toute analyse de cohorte et tout
rapprochement futur avec le dossier clinique de l'Établissement.

L'option 3 conserve l'information quand elle existe, sans en fabriquer quand elle n'existe pas. La
règle de doublon (P6) ne s'applique **que sur le code** : deux libellés libres identiques ne sont pas
une identité, et refuser sur le texte produirait des faux refus.

### Conséquences

- Le jour où un serveur de terminologie existe, il se branche sans changer le modèle.
- Les rapports de cohorte par problème ne portent que sur la part codée, et **le disent** — un
  dénominateur muet serait un chiffre faux affiché avec assurance.

---

## AD-34 — La consultation fige le contexte clinique qu'elle a constaté

**Statut** : accepté · **Date** : 2026-08-19

### Contexte

Une consultation s'appuie sur les problèmes actifs, la médication et les allergies **tels qu'ils
étaient connus au moment où elle a eu lieu**. Ces trois listes changent ensuite.

C'est exactement le problème que le socle Info-Santé résout en recopiant `ConsultationAntecedentDTO`
et `ConsultationMedicationDTO` dans la fiche d'appel, plutôt qu'en pointant vers le dossier courant.

### Options envisagées

1. **Référence vers le dossier courant** : la consultation lit les problèmes actifs à l'affichage.
2. **Copie figée** au moment de la clôture de la consultation.
3. **Reconstitution par événements** : rejouer l'historique jusqu'à la date de la consultation.

### Décision

**Option 2**, appliquée **à la clôture** de la consultation, dans `sante_consultation_contexte`.

### Justification

L'option 1 réécrit l'histoire : résoudre un problème aujourd'hui ferait disparaître de la consultation
de mars le problème sur lequel la décision reposait. C'est le défaut qu'AD-03 écarte partout ailleurs
dans la plateforme.

L'option 3 est correcte et coûteuse : elle suppose un journal d'événements complet sur chaque agrégat,
pour un besoin de lecture qui n'a lieu qu'à l'affichage d'une consultation. La copie est ici la forme
la plus simple qui soit juste.

La copie est faite **à la clôture** et non à l'ouverture : entre les deux, l'intervenante consigne
souvent un problème ou un médicament qu'elle vient d'apprendre, et le figer trop tôt manquerait
précisément ce que la consultation a découvert.

### Conséquences

- **Positives** : une consultation demeure lisible telle qu'elle a été conclue, indéfiniment.
- **Négatives** : duplication assumée. Elle est **explicitement** documentée dans le schéma, comme
  celle des seuils dans `alerte`.
- Une consultation **en cours** n'a pas de contexte figé : l'écran affiche alors le dossier courant,
  et le dit.

---

## AD-35 — Le répertoire des produits est importé, jamais interrogé en direct

**Statut** : accepté · **Date** : 2026-08-19

### Contexte

Le socle `rx-ng-core` expose une autocomplétion de médicaments alimentée par un traitement de
fichiers ZIP (`TraitementRx`, `FichierRx`, `ErreurRx`) — la liste des médicaments de la RAMQ.

### Décision

Le répertoire est **importé dans une table locale** (`sante_produit`), rafraîchi périodiquement hors
ligne. Aucun appel synchrone vers un service tiers pendant la saisie.

### Justification

Une autocomplétion qui dépend d'un service tiers rend la saisie impossible pendant une panne de ce
tiers — au moment précis où une infirmière consigne un traitement. Le décalage de quelques semaines
sur les nouveaux produits est un coût acceptable ; l'indisponibilité de la saisie ne l'est pas.

La règle M1 complète la décision : la ligne de médication **conserve la dénomination saisie** en plus
du code du produit. Un produit absent du répertoire — nouveau, magistral, importé — se saisit donc
librement, et le dossier ne perd rien.

### Conséquences

- Table `sante_produit` **non cloisonnée par établissement** : c'est un référentiel public, identique
  pour tous les locataires. C'est la seule table du dossier de santé dans ce cas, et l'exception est
  nommée dans le schéma.
- Pas de clé étrangère de `sante_medication` vers `sante_produit` : un produit retiré du répertoire ne
  doit pas rendre un dossier illisible.

---

## AD-36 — Le dossier de santé n'est jamais atteint que par un port de lecture

**Statut** : accepté · **Date** : 2026-08-19

### Contexte

Deux contextes ont besoin du dossier de santé : la **chronologie** et l'**aide à l'interprétation**
(AD-30). D'autres suivront — tableau de bord, édition des seuils, rapports.

### Décision

Un port unique, `LectureDuDossierDeSante`, rendant un DTO figé (`ResumeSante`). Aucun autre contexte
n'importe `ProblemeDeSante`, `AllergieOuIntolerance`, `Consultation` ni `LigneDeMedication`. La règle
est **vérifiée par un test d'architecture**, non par la revue.

### Justification

C'est la règle générale du référentiel d'ingénierie (« un module n'accède jamais aux entités d'un
autre module »), et elle est ici particulièrement exposée : le dossier de santé est le contexte que
tout le monde voudra lire. Sans couture explicite, le premier besoin d'un champ supplémentaire ferait
circuler les agrégats partout, et le contexte cesserait d'en être un en trois itérations.

Un test d'architecture plutôt qu'une consigne : une consigne se contourne en toute bonne foi un
vendredi après-midi ; une construction qui échoue, non.

### Conséquences

- Ajouter un champ au résumé est un geste **délibéré** : il faut modifier le port, donc y penser.
- Le port est aussi la couture par laquelle extraire un jour le contexte en service séparé, si la
  volumétrie l'exigeait (voir AD-31).

---

## AD-37 — La messagerie est un lieu à part, et l'avis d'arrivée est relevé, non poussé

**Statut** : accepté · **Date** : 2026-08-20

### Contexte

La correspondance et l'appel vidéo n'existaient qu'à l'intérieur d'un dossier : pour lire un
message, il fallait déjà savoir de qui il venait, et ouvrir sa fiche. Deux conséquences observées :

- une intervenante suivant une trentaine de personnes n'avait aucun moyen de savoir *où* un message
  attendait, sinon d'ouvrir les dossiers l'un après l'autre ;
- rien, depuis aucun écran, n'annonçait qu'un message était arrivé. Une réponse d'usager pouvait
  attendre le lendemain sans que personne n'ait rien fait de fautif.

### Décision

1. **Un écran dédié** (`/messagerie`), qui rassemble tous les fils d'un même intervenant, classés par
   dernier message, ceux qui portent du non-lu d'abord. L'appel s'y compose aussi : écrire et
   appeler sont deux façons de joindre la même personne.
2. **Un indicateur permanent** dans l'en-tête, visible depuis n'importe quel écran.
3. **Un avis cliquable** à l'arrivée d'un message, qui conduit au fil — il ne se contente pas
   d'annoncer.
4. Le compte est **relevé toutes les minutes**, et non poussé par la voie temps réel.

Le filtrage par rôle vit dans le cas d'utilisation, jamais dans la requête SQL.

### Justification

Le point 4 est le seul qui surprenne : la plateforme a déjà une voie temps réel, et la réflexe
serait de s'en servir. Elle ne convient pas ici. Cette voie **s'abonne au fil d'un usager** — celui
dont l'écran est ouvert. Or l'avis doit précisément fonctionner quand *aucun* dossier n'est ouvert :
c'est tout son objet. S'y adosser aurait donné un avis qui n'apparaît qu'à qui regardait déjà.

S'ajoute le mode dégradé : un mandataire d'établissement qui refuse la montée en WebSocket coupe la
voie temps réel, et l'avis avec elle. Un relevé d'une requête par minute par intervenant — de l'ordre
de quelques requêtes par seconde pour tout le parc — ne tombe jamais.

Le premier relevé n'annonce rien, délibérément : afficher « 4 nouveaux messages » à chaque connexion,
pour des messages de la semaine dernière, ferait passer l'avis pour du bruit dès le deuxième jour, et
il cesserait d'être lu. On n'annonce que ce qui vient d'arriver.

Le filtrage en SQL aurait été plus rapide, et aurait dispersé la règle d'accès dans des requêtes que
personne ne relit. Une habilitation qui vit dans une clause `where` est une habilitation qu'on
oublie de reproduire à la requête suivante.

### Options écartées

- **Pousser l'avis par la voie temps réel** — écartée : ne fonctionne pas hors d'un dossier ouvert,
  et tombe avec le mandataire. Reste utilisée pour le fil lui-même, où elle est à sa place.
- **Notifications du navigateur** — écartées : demandent une permission qu'une personne âgée refuse
  ou n'accorde qu'une fois, et sortent de la page, donc du contrôle d'accès de la plateforme.
- **Un service de messagerie séparé** — écartée : « à part » est une décision d'*interface*, pas de
  déploiement. Un service distinct ajouterait une frontière réseau entre le message et le dossier
  dont il relève, pour un besoin qui est de navigation.

### Conséquences

- Le fil demeure accessible depuis le dossier : l'écran dédié s'ajoute, il ne remplace pas.
- Le relevé est aussi rafraîchi à la demande, à l'ouverture d'un fil — attendre la minute suivante
  y laisserait une pastille déjà traitée. L'envoi, lui, n'en appelle pas : ses propres messages ne
  comptent jamais dans son propre non-lu, donc rien n'a changé pour l'expéditeur.
- L'avis est un lien, non un bouton : il se copie, s'ouvre dans un autre onglet, et se lit au
  clavier comme n'importe quel lien.

---

## AD-38 — La géométrie des écrans est vérifiée en continu, aux largeurs intermédiaires comprises

**Statut** : accepté · **Date** : 2026-08-20

### Contexte

Les contrôles de mise en page existaient déjà, et ils passaient. L'utilisateur voyait pourtant les
menus se croiser et des éléments se recouvrir. Trois causes, toutes dans la vérification :

1. **Quatre largeurs seulement** (390, 768, 1280, 1680). Le défaut principal vivait *entre* elles :
   de 360 à 720 px, un panneau de menu déroulant sortait de la fenêtre et décalait la page entière
   de jusqu'à 159 px, ce qui faisait se rejoindre la barre de navigation et le bloc de droite.
2. **Seuls des conteneurs déclarés** étaient examinés, écran par écran. La barre de navigation et le
   bloc de l'utilisateur n'appartenaient à aucun d'eux : rien ne vérifiait qu'ils ne se croisaient
   pas.
3. **L'état replié uniquement.** Un menu fermé ne peut rien recouvrir — c'est précisément pourquoi
   il ne prouve rien.

### Décision

1. **Huit largeurs**, de 320 à 1680 px, intermédiaires comprises.
2. Un contrôle **de page entière** : aucun élément ne recouvre son frère, à aucune largeur.
3. Le même contrôle, **menus déployés**.
4. L'en-tête passe **à deux étages** — identité et commandes en haut, navigation en dessous — pour
   que la collision gauche/droite devienne structurellement impossible plutôt que repoussée.
5. Le menu déroulant devient un **accordéon dans le flux** sous 48 rem : un panneau flottant ne peut
   plus sortir d'une fenêtre qu'il ne survole plus.
6. L'**application mobile** est vérifiée par son rendu web (Expo), avec les mêmes contrôles.

### Justification

Le point 4 mérite l'explication. On pouvait faire tenir la barre sur une ligne en rognant les
espacements : cela aurait marché jusqu'au prochain libellé un peu long, au prochain menu ajouté, ou
à la première traduction. Deux étages rendent la classe entière de défauts impossible, au prix d'une
trentaine de pixels de hauteur. On préfère une contrainte qui tient à un réglage qui passe.

Le point 6 demande trois dépendances de développement (`react-native-web`, `react-dom`,
`@expo/metro-runtime`). Le rendu web n'est pas le rendu natif — une ombre, une police peuvent
différer — mais la **boîte** de chaque élément est calculée par le même moteur de disposition
(Yoga) : ce qui se croise sur le rendu web se croise sur l'appareil. C'est cela qu'on cherche, et
c'est ce qu'aucun contrôle ne voyait jusqu'ici.

### Ce que la comparaison ne doit pas faire

Le détecteur compare les **boîtes de ligne**, non la boîte englobante. Pour un élément en ligne
réparti sur plusieurs lignes, celle-ci rend l'union des lignes, laquelle recouvre nécessairement le
mot qui suit sur la dernière : la première version criait au chevauchement à chaque retour à la
ligne. Un détecteur qui hurle en permanence n'est plus lu.

Deux exclusions, limitativement énumérées : l'**intérieur d'un SVG** (les barres d'un histogramme se
touchent par construction) et les **couches flottantes** en position fixe — la pile d'avis recouvre
la page, c'est sa raison d'être ; ce qu'il faut d'elle est vérifié ailleurs, et c'est autre chose
(qu'elle s'efface, et qu'elle ne capte pas les clics de ce qu'elle survole).

### Conséquences

- Le balayage passe de 4 à 8 largeurs, dans deux états : la suite s'allonge d'environ une minute.
- Un écran ajouté hérite des contrôles par simple inscription dans la liste.
- L'application mobile a désormais une vérification automatisée, là où seul le compilateur passait.

---

## AD-39 — La navigation par ancre est une fonction du produit, donc vérifiée comme telle

**Statut** : accepté · **Date** : 2026-08-20

### Contexte

Ouvrir `/#demonstration` ne conduisait nulle part. Trois causes empilées, dont aucune ne se voyait à
la relecture d'un gabarit :

1. **`anchorScrolling` n'était pas activé.** `withInMemoryScrolling` ne portait que
   `scrollPositionRestoration: 'top'` : chaque lien à fragment remontait donc au sommet. À
   l'ouverture directe, le navigateur cherche la cible avant qu'Angular n'ait rendu la page, ne la
   trouve pas, et le routeur achève de remonter.
2. **Le décalage de l'en-tête ne pouvait pas venir du CSS.** `scroll-margin-top` est respecté par
   `scrollIntoView` ; or le routeur défile avec `window.scrollTo`, qui l'ignore. La section était
   atteinte, son titre caché sous la barre collante — ce qui se lit comme une arrivée au mauvais
   endroit.
3. **La page grandissait après le défilement.** Les quatre-vingt-cinq chapitres du film sont lus à
   l'exécution et s'insèrent au-dessus de « Pour qui » et « Confiance » : le routeur visait juste,
   puis la cible descendait de cinq mille pixels.

S'y ajoutait un défaut de structure : **deux `<main id="contenu">`**, celui de la coquille et celui
de la vitrine imbriqué dedans. Deux `main` par document sont invalides, et l'identifiant en double
rendait le lien d'évitement — première tabulation de chaque page, exigée par la WCAG — ambigu.

### Décision

1. `anchorScrolling: 'enabled'`.
2. Le décalage est posé sur le `ViewportScroller` et **mesuré sur l'en-tête réel**, non écrit en
   dur : celui de la vitrine et celui de l'application diffèrent, et tous deux s'enroulent quand la
   fenêtre se rétrécit.
3. La vitrine **rejoue l'ancre** une fois les chapitres rendus.
4. La vitrine ne rend plus de `main` : la coquille en fournit un.
5. La place du film est réservée par un `aspect-ratio`, pour que son arrivée ne déplace rien.
6. Ces comportements sont vérifiés **sur la pile déployée**, non seulement en simulé.

### Justification

Le point 6 est le seul qui demande explication. Le défaut vivait dans une option de configuration
absente : aucun gabarit ne le montrait, aucune revue ne pouvait l'attraper, et la suite simulée
l'aurait laissé passer si elle n'avait pas ouvert de vraie page. C'est aussi l'adresse que l'on
partage par courriel — elle mérite d'être éprouvée là où on la partage.

Le point 3 n'est pas le plus élégant : réserver la place vaudrait mieux que redéfiler. Mais le
nombre de chapitres n'est connu qu'après lecture du fichier ; on ne réserve pas une hauteur qu'on
ignore. Redéfiler quand la page a fini de grandir est la réponse honnête, et elle est commentée
comme telle à l'endroit où elle est écrite.

### Conséquences

- Tout lien à fragment ajouté par la suite fonctionne, y compris à l'ouverture directe.
- Le lien d'évitement conduit au contenu **et lui donne le focus** : sans quoi la tabulation
  suivante repart de l'en-tête qu'on venait d'éviter.
- « Ouvrir le dossier pour relire » dépose l'infirmière sur l'aide à l'interprétation, non en haut
  d'un dossier qu'elle devrait parcourir.

---

## AD-40 — Aucun écran offert à un profil ne lui refuse ensuite l'accès

**Statut** : accepté · **Date** : 2026-08-20

### Contexte

En regardant le film, des avis « Accès refusé » surgissaient au fil de la navigation. C'est le
défaut qui s'est déjà répété quatre fois sous des formes différentes : **l'écran demande ce que la
porte de transport interdit**. L'utilisateur, lui, n'en conclut pas qu'il n'a pas ce droit — il en
conclut que l'application est cassée.

Un balayage de tous les écrans par tous les profils en a nommé deux, sur la pile déployée :

| Écran | Appel refusé | Côté fautif |
|---|---|---|
| Les personnes que j'accompagne | `GET /api/espace-usager/mes-acces` | l'**écran** : sa route n'exigeait qu'une session, alors que le domaine réserve la liste au proche aidant et au milieu de vie |
| Espace de l'usagère, vu par un proche | `GET /api/espace-usager/{id}/consentement-aide` | l'**écran** : il réclamait le consentement pour tout le monde, alors que consentir à une relecture automatisée est une décision personnelle |

Dans les deux cas la règle du domaine était juste. C'est la demande qui ne l'était pas — et c'est
toujours dans ce sens qu'il faut corriger : on n'élargit pas une règle pour faire taire un avis.

### Décision

1. La route `/mes-acces` exige `ROLE_TS_PROCHE` ou `ROLE_TS_MILIEU_VIE`.
2. « Ma santé » ne demande le consentement que si le lecteur **est** la personne concernée.
3. Un **balayage permanent** parcourt, pour chacun des sept profils, tous les écrans que sa barre de
   navigation lui offre, et échoue si un seul appel revient en 401/403 ou si un avis d'erreur
   s'affiche.

### Ce que le balayage vérifie, et ce qu'il ne vérifie pas

La distinction a demandé une correction : la première version parcourait **tous** les écrans pour
tous les profils, et signalait le message de la garde de route — « votre habilitation ne permet pas
d'ouvrir cet écran ». Ce message est le bon comportement, pas un défaut.

Deux questions différentes, donc, et deux contrôles :

- « un écran qu'on n'a pas le droit d'ouvrir refuse-t-il ? » — oui, et les scénarios
  d'habilitation le vérifient, adresse directe comprise ;
- « un écran que l'application me propose me refuse-t-il ensuite ? » — **jamais**, et c'est l'objet
  de ce balayage.

Seule la seconde correspond à ce qu'une personne vit : elle clique ce qu'elle voit. Le parcours est
donc **dérivé de la barre de navigation** de chaque profil, non d'une liste écrite à la main — une
liste se périme au premier écran ajouté, la barre non.

### Conséquences

- Un écran ajouté sans sa garde de route fait échouer le balayage au profil suivant.
- Les avis affichés sont inspectés autant que les codes HTTP : un refus ne passe pas toujours par
  un 403, et c'est l'avis que la personne voit.
- Le balayage vit sur la pile déployée : la porte de transport et la règle du domaine n'existent
  ensemble que là.

---

## AD-41 — Une lecture est écrite deux fois : pour l'équipe, et pour la personne concernée

**Statut** : accepté · **Date** : 2026-08-20

### Contexte

L'espace de l'usager repose sur une règle simple : **ni alerte, ni seuil, ni courbe**. Rien qui
puisse inquiéter quand personne n'est là pour l'expliquer. Le rapport de santé la violait — il
affichait le résumé rédigé pour l'équipe :

> Sur 14 jours, 132 donnée(s) lue(s) — hors seuil : Saturation en oxygène, 12 alerte(s) du
> protocole.

et, sous lui, les observations, qui citent les valeurs et le seuil appliqué : « 88 %, 89 %, 88 % les
13, 14 et 15 novembre ». Ce vocabulaire est juste entre soignants. Lu seule, chez soi, il alarme sans
rien expliquer — dans le seul écran conçu pour ne jamais le faire.

Le défaut était **connu et documenté** dans le film depuis plusieurs itérations, sous la forme d'une
exception nommée dans l'assertion : « la garantie porte sur tout le reste de l'espace ». Une garantie
assortie d'une exception n'en est pas une.

### Options écartées

- **Filtrer le texte destiné aux professionnels** (retirer les mots interdits, masquer les
  chiffres) — écartée : on obtiendrait une phrase mutilée dont personne n'a vérifié qu'elle reste
  vraie, et le filtre échouerait au premier synonyme.
- **Ne rien montrer à l'usager** — écartée : le rapport a été demandé par lui, et le lui refuser
  après l'avoir annoncé serait pire que la version imparfaite.
- **Réutiliser le commentaire du relecteur** — écartée : il est écrit pour des collègues, et il est
  facultatif.

### Décision

La rédaction porte **deux résumés**, et le second est obligatoire :

- `resume` — pour l'infirmière, le médecin, le pilote. Vocabulaire clinique attendu.
- `resumePourLUsager` — pour la personne suivie. 400 caractères au plus, vouvoiement, ni « seuil »,
  ni « alerte », ni « protocole », ni valeur chiffrée, ni nom de paramètre.

L'agrégat **refuse** une lecture dépourvue du second : *une lecture qu'on ne sait pas expliquer à la
personne qu'elle concerne n'est pas finie*. Les deux rédacteurs s'y conforment — le jeu de règles
local compose sa version, et le modèle distant reçoit la consigne d'écrire les deux.

L'extrait rendu à l'usager perd en outre les **observations** : elles existent pour qu'une personne
soignante puisse contredire la machine, ce qui n'est pas le travail de l'usagère.

### Justification

Obligatoire plutôt que facultatif, et c'est le cœur de la décision. Un champ facultatif aurait
demandé un repli — le résumé professionnel, faute de mieux — c'est-à-dire exactement le défaut qu'on
corrige, devenu silencieux. Exiger les deux rend l'état fautif **irreprésentable** au lieu de le
rendre discret.

Le rédacteur local reste **délibérément vague sur la cause** : il applique trois règles déclarées, il
ne diagnostique pas. Lui faire dire « votre souffle s'est dégradé » serait lui prêter une compétence
qu'il n'a pas.

### Conséquences

- Changeset 027 : la colonne est ajoutée, puis rendue obligatoire. Les lectures antérieures reçoivent
  un texte neutre et vrai — personne ne les a écrites pour l'usager, et le prétendre serait pire que
  de l'admettre.
- L'assertion du film perd son exception : l'espace de l'usagère est vérifié **sans réserve** contre
  « alerte », « seuil » et « protocole », rapport compris.
- Le type `ObservationLue` disparaît de l'application mobile, qui le déclarait sans l'utiliser.

---

## AD-42 — Un jeton de conception invoqué sans être défini fait échouer la construction

**Statut** : accepté · **Date** : 2026-08-20

### Contexte

L'écran « Lectures à relire » paraissait cassé : aucune marge, le libellé collé au bord de la carte,
les boutons contre le texte, la date rognée au bord droit. Rien de tout cela n'était une erreur de
mise en page. Sa feuille de style invoquait `var(--ts-espace-m)`, `var(--ts-espace-s)`,
`var(--ts-espace-xs)` — **des jetons qui n'existent pas**. L'échelle d'espacement est numérotée
(`--ts-espace-1` à `--ts-espace-7`) ; un `xs/s/m/l` s'était installé en parallèle, probablement par
analogie avec `--ts-rayon-s/m/l`, qui, lui, existe.

Une déclaration CSS dont la variable est introuvable est **ignorée en silence**. Aucune erreur à la
compilation, aucune à l'exécution : l'écran perd simplement son espacement.

Le décompte final : **144 invocations mortes dans 16 fichiers**, sept noms distincts. Une bonne
moitié des écrans du produit en portait au moins une.

### Pourquoi les vérifications existantes ne l'ont pas vu

C'est le point qui compte. Le balayage de mise en page couvre cet écran, à huit largeurs, dans deux
états, et il **passait** — légitimement : un écran sans marge tient dans sa fenêtre, ne déborde pas,
et ne recouvre rien. Il est compact, pas cassé au sens où le balayage l'entend.

Aucune vérification de géométrie ne peut détecter une marge *absente* : il faudrait connaître la
marge attendue. Le défaut ne se voit qu'à sa cause — un nom de variable qui ne correspond à rien.

### Décision

1. Les usages sont ramenés à **une seule échelle** : espacement numéroté, rayon nommé. Pas d'alias
   de compatibilité — deux vocabulaires pour la même chose est ce qui a produit le défaut.
2. `npm run verifier-jetons` compare les jetons **invoqués** aux jetons **définis** dans
   `src/styles`, et échoue en nommant chaque orphelin et les fichiers concernés.

### Conséquences

- Un jeton mal orthographié fait désormais échouer la construction, là où il ne produisait qu'un
  écran fade.
- Ajouter un jeton suppose de le déclarer dans `src/styles/jetons.css` : c'est le seul endroit où
  l'échelle se décide, et cela reste vrai.
- Le contrôle est trivial — une expression régulière et deux ensembles. Sa valeur ne tient pas à sa
  finesse, mais au fait qu'il regarde là où aucun autre ne regardait.

---

## AD-43 — La description OpenAPI est engendrée, et elle n'est pas publique

**Statut** : accepté · **Date** : 2026-08-21

### Contexte

Aucune description d'interface n'existait. Un fabricant d'appareils ou un intégrateur devait
demander par courriel par où passe une mesure — et la réponse dépendait de qui répondait.

### Décision

1. Description **OpenAPI 3 engendrée depuis les contrôleurs** (springdoc), servie sous
   `/api/openapi`, avec l'explorateur Swagger sous `/swagger-ui.html`.
2. **Authentifiée**, et réservée aux habilitations d'intégration — `ROLE_TS_PILOTAGE` et
   `ROLE_TS_PARC`.
3. Ce qu'un fabricant sans compte doit connaître vit ailleurs : l'écran « Connecter un appareil »
   et le mode d'emploi, qui ne décrivent que les deux adresses d'ingestion.

### Justification

**Engendrée, jamais écrite.** Une description tenue à la main dérive du code dès la première
signature modifiée. Et une description fausse est pire qu'absente : elle est crue, et l'intégrateur
perd des heures avant de soupçonner le document plutôt que son propre appel.

**Non publique**, et c'est le point qui mérite discussion. Publier la carte complète — 128 adresses,
leurs paramètres, leurs formes de réponse — n'aide aucun intégrateur légitime : ceux-ci ont un
compte. Elle aide en revanche qui cherche une prise sur un système qui manipule des renseignements
de santé. Le compromis retenu donne à chacun ce dont il a besoin : la carte complète à qui intègre,
les deux portes d'entrée à qui fabrique.

### Conséquences

- Une adresse ajoutée est décrite sans geste supplémentaire.
- L'explorateur permet d'essayer un appel depuis la session ouverte, ce qui vaut mieux qu'un exemple
  `curl` qu'il faut adapter.
- Le document de réponse à l'avis (§7) passe de « prévue » à « réalisée » sur ce point.

---

## AD-44 — Le contrat de raccordement d'un appareil est publié, et ses tables sont engendrées

**Statut** : accepté · **Date** : 2026-08-21

### Contexte

L'écran des objets connectés dit comment **installer** un appareil précis chez quelqu'un. Rien ne
disait par où sa mesure **parvient au serveur** : protocole, port, format, qui désigne la personne
mesurée. Ce savoir vivait dans la tête de qui avait écrit l'ingestion.

Deux personnes en souffraient : le magasinier qui cherche pourquoi rien n'arrive et n'a aucun
chemin à remonter, et le fabricant qui veut brancher un modèle non catalogué.

### Décision

1. Un écran **« Connecter un appareil »** (`/integration`), atteignable depuis le parc, les objets
   connectés et le mode d'emploi.
2. Ses **tables de référence** — protocoles, formats, familles, paramètres, modes de collecte —
   viennent de `GET /api/objets-connectes/contrat-d-integration`, **engendré depuis les
   énumérations du domaine**.
3. Les **faits durables** sont aussi dans le mode d'emploi, sous forme de guide : une seule porte
   (HTTPS 443), deux chemins d'entrée, qui désigne la personne mesurée, l'heure qui fait foi,
   l'hexadécimal, les codes LOINC.

### Justification

La séparation entre les deux points n'est pas cosmétique. Ce qui **change** — la liste des
protocoles reconnus, des formats décodés, des paramètres mesurables — est lu depuis le serveur : le
recopier produirait une seconde version qui deviendrait fausse à la première évolution. Ce qui **ne
change pas** — la raison pour laquelle un appareil ne nomme jamais la personne mesurée — est écrit
dans le guide, où il se lit.

Le fait central mérite d'être redit : un appareil qui pourrait désigner la personne permettrait, en
changeant un identifiant dans une trame, d'écrire une saturation au dossier de quelqu'un d'autre.
Le numéro de série ne vaut que ce que l'appairage en dit.

### Conséquences

- Un protocole ou un format ajouté au domaine apparaît dans la documentation sans geste
  supplémentaire.
- La section 3.6 de la réponse à l'avis reprend ce contrat : l'évaluateur y trouve la réponse
  technique sans avoir à la demander.
- Le guide du magasinier gagne une étape : « quand rien n'arrive, remonter le chemin de la mesure ».

---

## AD-45 — Un banc d'essai qui décode sans écrire

**Statut** : accepté · **Date** : 2026-08-21

### Contexte

Le dépôt d'une trame **exige un appairage actif** : l'usager en est déduit, jamais fourni par
l'appareil (AD-44). C'est la règle qui protège le dossier, et elle est bonne.

Elle rendait pourtant impossible ce qu'un magasinier doit faire **avant** d'installer quoi que ce
soit : vérifier qu'un appareil parle une langue que la plateforme comprend. La seule façon de
s'en assurer était d'apparier l'appareil à une **personne réelle** et d'attendre — c'est-à-dire
d'essayer sur le dossier de quelqu'un. Un modèle incompatible se découvrait au domicile, après le
déplacement.

### Décision

`POST /api/objets-connectes/banc-essai` décode une charge et rend ce qu'il en a compris :
paramètres, valeurs, unités, codes LOINC. Il **ne consulte aucun appairage, ne touche à aucun
dossier et n'enregistre aucune mesure**.

L'écran « Console d'essai » l'enchaîne en trois temps : choisir le modèle, éprouver une trame
(simulée ou relevée sur le terrain), puis — **et seulement si la mesure ressort juste** — entrer
l'appareil au parc, où il devient disponible pour un appairage.

### Justification

La question posée au banc est une question de **décodage**, pas de dossier. C'est pourquoi elle peut
se poser sans appairage : y répondre ne révèle rien sur personne et n'écrit nulle part. La règle
d'AD-44 n'est pas assouplie — elle n'est simplement pas concernée.

Le banc fait passer la charge par le **décodeur de production**, sans chemin réservé. Un décodeur
d'essai distinct aurait pu réussir là où celui de production échoue : le banc serait alors devenu
une machine à rassurer, ce qui est pire que pas de banc du tout.

La mise en service est **fermée tant que rien n'a été éprouvé**, et c'est délibéré : entrer à
l'inventaire un appareil dont on n'a pas vu la mesure ressortir revient à le tenir pour bon sans
l'avoir vérifié — et le défaut se découvrirait au domicile de quelqu'un.

### Conséquences

- Une charge illisible rend `decodee: false` et **son motif**, non une erreur de serveur : la
  question a été traitée, sa réponse est « non ». Un `500` ferait croire à une panne de la
  plateforme là où c'est la charge qui est en cause.
- Un modèle absent du catalogue est refusé (`422`) : c'est lui qui choisit le décodeur.
- Les métadonnées de transport voyagent avec la charge — une trame GATT doit déclarer sa
  caractéristique, la même suite d'octets se lisant autrement selon celle-ci.

---

## AD-46 — Trois étages d'habilitation, et un registre des locataires

**Statut** : accepté · **Date** : 2026-08-21

### Contexte

Le cloisonnement par établissement existait et fonctionnait : chaque table porte la colonne
`etablissement`, chaque contexte d'autorisation la transporte, chaque cas d'utilisation la reçoit.
Trois manques subsistaient pourtant.

1. **Le locataire n'existait nulle part comme objet.** Le code d'établissement était un
   discriminant recopié dans chaque ligne — jamais une entité. On ne pouvait ni savoir quels
   locataires existent, ni en inscrire un sans migration, ni en suspendre un.
2. **L'administration d'établissement n'avait aucune porte HTTP.** Le cas d'utilisation était
   complet et éprouvé ; aucun contrôleur ne l'exposait. Les comptes se créaient par migration.
3. **Un chemin d'élévation était ouvert.** `creer` acceptait n'importe quel rôle. Le jour où un rôle
   traversant les établissements existerait, une administration locale aurait pu se l'accorder.

### Décision

| Étage | Rôle | Ce qu'il peut | Ce qu'il ne peut pas |
|---|---|---|---|
| Exploitant | `ROLE_TS_SUPER_ADMIN` | Inscrire, suspendre, réactiver, renommer un établissement | **Aucune donnée de santé, dans aucun locataire.** N'administre pas les comptes d'un établissement |
| Administration | `ROLE_TS_ADMINISTRATION` | Ouvrir, fermer, réinitialiser les comptes de **son** établissement ; parc et objets connectés | Le registre des locataires. Accorder le rôle d'exploitant |
| Les autres | rôles cliniques et du domicile | Ce que leur habilitation permet | Ni registre, ni administration des comptes |

Le registre vit sous `/api/exploitation`, non `/api/administration` : la distinction se lit à
l'adresse. Confondre les deux dans un même préfixe confierait la même porte à deux métiers dont
l'un ne doit jamais franchir la cloison que l'autre habite.

### Pourquoi l'exploitant n'a besoin d'aucune exception

C'est le point de conception qui compte. On aurait pu lui accorder un droit de lecture universel
« pour le support », puis l'encadrer. On ne l'a pas fait : il ne porte **aucun rôle clinique**, et
les cas d'utilisation cliniques en exigent un. Un porteur de ce rôle qui appellerait un dossier est
refusé par la même règle que n'importe qui d'autre — **il n'y a rien à contourner, parce qu'il n'y a
rien à lui accorder**. La garantie ne tient pas à une vigilance, elle tient à une absence.

De même, `GererLesEtablissements` est le seul cas d'utilisation qui ne filtre pas par locataire — et
il est délibérément pauvre : il inscrit et suspend, il ne lit ni dossier, ni mesure, ni message. On
peut le laisser franchir la cloison précisément parce qu'il n'y a rien à voir de l'autre côté qui le
concerne.

### Ce qu'une administration peut encore accorder

Les rôles cliniques, et c'est voulu : ouvrir le compte d'une infirmière est son métier. Le lui
interdire obligerait à faire créer les comptes de soignants par une soignante. La protection est
ailleurs — une administration ne **porte** aucun rôle clinique, et ne peut donc rien lire de ce
qu'elle ouvre.

### Conséquences

- Changeset 028 : table `etablissement` — la seule du schéma sans colonne `etablissement`, puisqu'elle
  est le registre des cloisons. Les locataires déjà présents y sont inscrits, déduits de la table des
  comptes : un registre qui ignore les locataires existants les rendrait invisibles à l'exploitant.
- Suspendre n'efface rien : les dossiers restent soumis à des délais de conservation, et supprimer la
  ligne les rendrait orphelins sans les effacer eux.
- Le code d'établissement est **définitif**, et contraint dès la frontière (`[A-Z0-9-]{3,32}`) : il
  est recopié partout, et un code portant une espace se retrouverait dans quatre cents dossiers avant
  qu'on ne s'en aperçoive.
- Le cloisonnement est désormais **prouvé** et non plus seulement implémenté : douze essais HTTP font
  parler deux locataires et vérifient qu'aucun ne voit l'autre — avec, en regard de chaque refus, la
  vérification que la même lecture réussit chez soi. Sans ce pendant, un « 404 » universel passerait
  pour un cloisonnement réussi.
- La réponse attendue à une lecture inter-locataire est **404, jamais 403** : « interdit »
  confirmerait l'existence du dossier, et l'on apprendrait par balayage qui est suivi ailleurs.

---

## AD-47 — Une porte de mutation sur le domaine, et l'aveu de ce qu'elle ne couvre pas

**Statut** : accepté · **Date** : 2026-08-21

### Contexte

Le standard interne exige un indice de survie des mutants (MSI) d'au moins 80 % globalement et 90 %
sur le domaine. Aucun outil de mutation n'était installé : la seule métrique de qualité des tests
était la couverture de lignes, qui ne dit pas si un test *aurait protesté*. Une suite sans assertion
affiche la même couverture qu'une suite qui vérifie tout.

### Décision

PIT est ajouté au profil Maven `mutation` (`mvn -P mutation verify`), pas au profil par défaut : il
recompile et rejoue la suite pour chaque mutant, ce qui n'a pas sa place dans le cycle de
construction courant.

**Le seuil bloquant vit sur le domaine, à 90 %.** C'est là que la mesure a un sens : logique pure,
sans entrée-sortie, où un mutant survivant désigne une invariante clinique que rien ne vérifie.

Deux ajustements techniques ont été nécessaires et sont consignés dans le POM parent, parce qu'ils
ne se redécouvrent pas :

- l'agent JaCoCo hérité de `argLine` tue la JVM que PIT lance pour chaque mutant
  (`UNKNOWN_ERROR`) — les deux instrumentations ne cohabitent pas, et `argLine` est neutralisé ;
- `junit-platform-launcher` doit être déclaré **avant** `pitest-junit5-plugin` et à la version du
  moteur employé par la suite, sinon la découverte des tests échoue avant le premier mutant.

### Ce que la porte ne mesure pas, et pourquoi on ne le corrige pas

PIT est cloisonné par module : il n'exécute que les tests du module qu'il analyse.

Sur `telesoin-application`, 525 mutants ne sont pas tués — mais **409 d'entre eux sont
`NO_COVERAGE`**, non parce que ces cas d'utilisation ne sont pas vérifiés, mais parce qu'ils le sont
depuis `telesoin-bootstrap`, à travers HTTP. La couverture de lignes agrégée de cette couche est de
96,5 %. Porter son seuil de mutation à 80 % obligerait à réécrire en tests unitaires ce que les
tests d'intégration vérifient déjà — précisément la redondance que le standard proscrit lorsqu'il
impose une mesure agrégée « jamais module par module ».

Le seuil applicatif est donc fixé au niveau mesuré (44 %) et documenté pour ce qu'il est : un
**garde-fou de non-régression sur les tests du module**, et non le MSI de la couche. Annoncer le
chiffre réel vaut mieux que l'atteindre artificiellement.

### Conséquences

- `mvn -P mutation verify` échoue si le MSI du domaine passe sous 90 %.
- Le rattrapage nécessaire pour y parvenir (82 % → 90 %) a produit des tests d'invariantes sur
  `Appareil`, `BrouillonQuestionnaire`, `BrouillonProtocole`, `Alerte`, `Usager`,
  `VersionQuestionnaire`, `SimulationRegles` et les catalogues — et, du même coup, a fait passer la
  couverture de branches agrégée de 83,4 % à 85,6 %, au-dessus de la cible de 85 %. Ce n'est pas une
  coïncidence : ce sont les mêmes tests qui tuent un mutant et qui couvrent une branche, puisqu'une
  branche parcourue sans assertion ne tue rien.
- Les cliquets JaCoCo sont relevés en conséquence : lignes 94,7 %, branches 85,5 %.

---

## AD-48 — La porte de couverture de l'interface porte sur sa logique, pas sur ses écrans

**Statut** : accepté · **Date** : 2026-08-21

### Contexte

Le standard fixe un plancher de 85 % sur la couche interface. L'application Angular ne comportait
**aucun test unitaire** : 44 suites Playwright, et rien d'instrumenté. Le plancher n'était donc ni
atteint ni même mesuré — situation plus mauvaise qu'un chiffre insuffisant, puisque rien ne le
signalait.

### Décision

Une porte unitaire est établie, et son périmètre est déclaré.

**Elle porte sur `src/app/noyau`** — habilitations, gardes de navigation, file de messages,
intercepteurs. C'est la logique d'interface sans rendu propre, et c'est là qu'un défaut échappe à un
test de bout en bout : un rôle mal évalué produit un écran qui *paraît* correct, dont le refus
n'apparaît qu'à l'enregistrement — l'utilisateur en conclut à une panne, non à un droit manquant.

**Elle ne porte pas sur les écrans**, vérifiés par les suites Playwright : rendu, navigation,
accessibilité axe-core dans chaque état, absence de chevauchement aux quatre largeurs de référence,
contraste calculé. Les instrumenter ici les vérifierait deux fois, et moins bien — un test unitaire
de composant ne voit ni un contraste insuffisant, ni un bouton recouvert.

Le contrôle vit dans `outils/verifier-couverture-ui.mjs` plutôt que dans `karma.conf.js` : une
configuration Karma fournie **remplace** celle du constructeur Angular au lieu de la compléter, et
faisait perdre l'enregistrement de Jasmine. Le fichier `karma.conf.js` conservé ne fait qu'ajouter
le rapport `lcov`, en redéclarant `frameworks` et `plugins` à l'identique pour cette raison.

### Conséquences

- `npm run test:couverture` échoue si lignes, branches ou fonctions du noyau passent sous 85 %.
- État à la date de la décision : 21 tests unitaires, 100 % sur les quatre compteurs du périmètre.
- Le plancher de 85 % **sur l'ensemble de l'interface n'est pas atteint** et n'est pas revendiqué :
  ce qui est garanti est le périmètre ci-dessus plus la vérification de bout en bout des écrans.
  Étendre la porte suppose d'instrumenter les composants, ce qui reste ouvert.

---

## AD-49 — Le domaine à 100 % de branches, et les deux exceptions qui restent

**Statut** : accepté · **Date** : 2026-08-22

### Contexte

Le standard exige 100 % des lignes et des branches sur le domaine. Il en était à 96,7 % de lignes
et 86,9 % de branches. L'écart n'était pas réparti au hasard : il tenait presque entièrement à des
gardes de la forme `x == null || x.isBlank()` dont **une seule moitié** était éprouvée.

C'est presque toujours la seconde qui survient en production — un formulaire envoie une chaîne vide
là où le code attendait une absence, un tableur exporte une cellule blanche plutôt que manquante.
Une garde à moitié testée est donc une garde dont on ignore si elle tient.

### Décision

Le domaine est porté à **100,00 % de branches** et 99,90 % de lignes. La porte vit sur le rapport
**agrégé**, paquet par paquet, et non sur le module isolé : une partie des classes de domaine n'est
exercée que par les tests des couches voisines, et les mesurer module par module sous-estimerait
leur couverture — ce qui pousserait à écrire des tests redondants pour satisfaire un chiffre faux.

Deux blocs de rattrapage restent hors d'atteinte, et **deux seulement**. Ils sont énumérés dans
`telesoin-couverture/pom.xml`, à l'endroit où la porte est déclarée :

1. `Pseudonyme.de` — `catch NoSuchAlgorithmException`. SHA-256 est exigé de toute plateforme Java
   conforme ; l'exception est déclarée par `MessageDigest.getInstance` et ne peut être ni levée ni
   retirée.
2. `LectureDeFichierDUsagers.lireLigne` — `catch RuntimeException`. Filet délibéré : sur deux cents
   lignes, une anomalie imprévue doit refuser sa ligne, non l'import entier. Aucune entrée actuelle
   ne l'atteint — toutes les erreurs connues lèvent `RegleMetierViolee` — et c'est précisément ce
   qui le justifie : il couvre ce que les constructeurs appelés lèveront demain.

### Ce que la démarche a trouvé

Chercher les branches non parcourues a mis au jour trois défauts que la couverture seule n'aurait
pas signalés :

- **`LectureDeFichierDUsagers` ne nommait jamais une date impossible.** Le code rattrapait
  `DateTimeParseException` ; or « 32/13/1948 » passe l'expression régulière et échoue dans
  `LocalDate.of`, qui lève la classe **parente** `DateTimeException`. Le message conçu pour citer la
  valeur fautive n'apparaissait donc jamais dans le cas le plus courant, et la personne recevait
  « Ligne illisible » sans savoir quelle cellule corriger. Corrigé.
- **`Page.nombreDePages` testait `taillePage == 0`**, que le constructeur rend impossible : une
  branche que rien ne peut atteindre. Retirée.
- **`LectureDeFichierDUsagers.date` contrôlait une chaîne blanche** que son unique appelant ne
  produit jamais. Retirée.

### Conséquences

- La construction échoue si une seule branche de domaine cesse d'être parcourue.
- Le MSI du domaine est monté à **94 %** dans le même mouvement, et la couverture de branches
  agrégée de 83,4 % à **93,9 %**.

---

## AD-50 — Le MSI applicatif mesuré là où il peut l'être, et non là où il est commode

**Statut** : accepté · **Date** : 2026-08-22

### Contexte

AD-47 avait constaté un MSI applicatif de 44 % et l'avait documenté comme non corrigeable : PIT est
cloisonné par module et ne voit pas les tests de `telesoin-bootstrap`, qui vérifient ces cas
d'utilisation à travers HTTP.

Le constat était juste, la conclusion prématurée. Faire voir ces tests à PIT a été essayé et ne
fonctionne pas — son moteur n'instrumente pas un contexte Spring sans greffon commercial, et le
minion meurt à la découverte des tests. Mais il restait une autre voie : **éprouver ces cas
d'utilisation dans leur propre module**, contre des dépôts en mémoire.

### Décision

Le seuil est porté à **80 %**, atteint. Quinze cas d'utilisation qui n'avaient aucun test dans ce
module en ont désormais, et onze dépôts en mémoire ont été écrits pour les servir.

Ce ne sont pas des doublons des tests HTTP. Ceux-ci vérifient le transport et le câblage ; ceux-là
vérifient les décisions — qui a le droit de faire quoi, ce qui est refusé, et ce qui est réellement
enregistré. Ils tournent sans base ni conteneur, ce que l'architecture hexagonale doit précisément
rendre possible.

### Deux enseignements, consignés parce qu'ils ne se redécouvrent pas

- **Un double qui rend la référence stockée ne prouve rien sur l'enregistrement.** L'agrégat mute en
  place, et un cas d'utilisation qui oublie d'appeler `enregistrer` passe le test — le défaut
  n'apparaît qu'avec une vraie base, au premier redémarrage, sur une attribution disparue. Les
  doubles copient donc l'agrégat **à l'écriture et à la lecture**.
- **Une garde de cloisonnement placée après un dépôt qui filtre déjà n'est éprouvée par aucun test
  ordinaire.** Elle paraît redondante, et c'est pourquoi elle ne l'est pas : une clause `WHERE`
  oubliée, une jointure élargie, une migration qui déplace un filtre — il suffit d'une fois.
  `DefenseEnProfondeurTest` substitue des dépôts qui **fuient délibérément** et vérifie que le refus
  tient quand même. C'est la seule manière de savoir si la seconde barrière tient, plutôt que de
  l'espérer.

### Conséquences

- `mvn -P mutation verify` échoue si le MSI applicatif passe sous 80 % ou celui du domaine sous 90 %.
- La couverture de lignes applicative est passée de 96,5 % à **98,8 %**, ses branches de 82,4 % à
  **87,5 %** — effet de bord des mêmes tests.
- Deux réglages de la suite de bout en bout ont été corrigés au passage : le délai d'assertion
  Playwright (cinq secondes ne suffisaient pas au premier écran d'une exécution, d'où des échecs
  intermittents) et la sérialisation du projet `pile-reelle` (ses scénarios partagent des comptes
  réels, et le verrouillage après cinq échecs faisait cascader une défaillance transitoire sur les
  exécutants voisins).

---

## AD-51 — L'horaire des rappels appartient à l'établissement, pas au code

**Statut** : accepté · **Date** : 2026-08-24

### Contexte

La section 10.3 de l'avis demande de pouvoir **programmer des rappels**. Ils l'étaient — dérivés des
occurrences attendues (AD-17), donc toujours cohérents avec le protocole — mais rien n'était
réglable. Une seule constante décidait de tout : `Duration.ofHours(12)`, enfouie dans `Rappel`.

Le défaut qu'elle produisait ne se voit pas dans un test : un usager dont la mesure est attendue à
sept heures voyait son rappel dès dix-neuf heures la veille, et, s'il ouvrait l'application la nuit,
à trois heures du matin. Pour une personne âgée, c'est la manière la plus sûre de lui faire
désinstaller l'application — le service perdait ainsi l'adhésion qu'il cherchait à soutenir, et rien
ne permettait de le corriger sans recompiler.

### Décision

Trois réglages, et trois seulement, chacun corrigeant une manière précise de perdre l'adhésion :

- **Les heures de silence** — hors de la plage, rien n'est présenté, même si l'échéance est proche.
- **Le délai d'avance** — trop tôt, le rappel est oublié ; trop tard, il ne laisse pas le temps de
  s'installer et de mesurer. Le bon délai dépend de la clientèle.
- **Le délai de grâce** — passé l'échéance, le rappel cesse d'annoncer et se met à constater. Le
  garder trop longtemps le transforme en reproche sur une mesure qu'on ne peut plus prendre.

Le réglage appartient à l'**établissement**, non au protocole : c'est une décision d'organisation du
service — les heures où quelqu'un peut répondre — et non une décision clinique. Deux protocoles du
même CIUSSS partagent donc le même silence nocturne.

Le **fuseau est porté explicitement**. Sans lui, « ne rien envoyer avant huit heures » se lirait en
temps universel et réveillerait les usagers à trois heures du matin, heure de l'Est : le réglage
produirait exactement le défaut qu'il existe pour empêcher.

L'absence de réglage vaut **le défaut**, jamais « pas de rappels » : un établissement qui n'a rien
fixé doit tout de même en recevoir, sinon la mise en service commence par un silence que personne
n'explique. L'écran distingue les deux — « personne n'a rien décidé » appelle une décision,
« quelqu'un a décidé exactement cela » non.

### Conséquences

- La lecture est plus large que l'écriture : le pilotage règle, mais l'intervenante et l'agent
  d'inscription lisent. C'est l'un d'eux qui constate le premier qu'un usager ne reçoit rien, et son
  premier réflexe est de vérifier l'horaire avant de signaler une panne.
- Les tests d'intégration des rappels s'exécutaient sur l'horloge réelle et passaient ou échouaient
  selon l'heure de la construction. Ils posent désormais un horaire permissif : ce qu'ils vérifient
  est le contenu du rappel, non l'horaire, lequel est éprouvé dans le domaine.
- **L'orientation de la journée n'est pas contrainte en base**, et c'est délibéré : H2, qui sert la
  suite de tests en mode PostgreSQL, refuse cette comparaison inter-colonnes sur des `TIME` même
  pour des valeurs ordonnées — « 00:01 < 23:59 » y viole la contrainte, alors que la même
  instruction passe hors du contexte Hibernate. Une porte qui refuse des données valides vaut moins
  que pas de porte ; l'invariante est portée par `ReglageDesRappels` et éprouvée par son test.

---

## AD-52 — La provenance d'un questionnaire, et le droit de s'en servir

**Statut** : accepté · **Date** : 2026-08-24

### Contexte

La section 10.3 demande d'« utiliser des questionnaires validés lorsque les droits le permettent ».
L'exigence était portée ❌ depuis la première vérification, sans distinction — ce qui masquait le
fait qu'elle recouvre **deux obstacles de nature différente** :

- Les instruments normalisés — ceux dont la validité psychométrique est établie et publiée — sont
  presque tous sous licence et ne peuvent être **distribués** avec le produit. Cet obstacle ne se
  lève pas par du code, et ne se lèvera pas.
- Rien, dans le système, ne disait d'où venait un questionnaire ni si l'établissement avait le droit
  de s'en servir. Celui-là se lève.

Les confondre revenait à ne traiter ni l'un ni l'autre.

### Décision

La provenance est modélisée, et elle **engage la publication**.

Trois régimes, et la distinction qui porte tout : **ne pas savoir n'est pas savoir que c'est libre**.
`A_ETABLIR` existe précisément pour empêcher de traiter l'ignorance comme une autorisation. Seul
`SOUS_LICENCE` engage : un régime à établir n'empêche pas de publier un questionnaire qu'on a
soi-même rédigé — bloquer là arrêterait la mise en service de presque tous les questionnaires, au
début, pour un motif qui n'en est pas un.

Le droit d'usage est **imputé** : qui l'a confirmé, et quand. Un drapeau « autorisé » ne dit rien à
un vérificateur, et personne ne se souvient six mois plus tard sur quelle base la case a été cochée.
Le retrait existe aussi : une licence expire, et sans lui un instrument resterait publiable des
années après la fin du droit sans que rien ne le signale.

La provenance appartient au **questionnaire**, non à chacune de ses versions : la licence d'un
instrument ne change pas d'une révision à l'autre, et la rattacher à la version obligerait à la
ressaisir — donc, tôt ou tard, à la ressaisir mal.

### Où la règle s'applique

À la **publication**, non à la rédaction. On prépare un instrument pendant que la licence s'obtient ;
on ne le présente pas à un usager avant. Le bloc de saisie vit dans l'éditeur, à côté du bouton de
publication, et non dans un écran d'administration que personne n'ouvre.

### Conséquences

- Un instrument sous licence sans droit acquis ne se publie pas, et le refus nomme le détenteur
  auprès de qui le droit s'obtient.
- Redéclarer la source d'un instrument dont le droit est acquis ne le perd pas : corriger une
  coquille dans un nom ne doit pas retirer silencieusement une autorisation ni obliger à refaire la
  vérification.
- L'intervenante lit les provenances sans pouvoir les modifier : c'est elle qui présente
  l'instrument, et savoir s'il s'agit d'une échelle validée ou d'un questionnaire maison change la
  façon d'en lire les réponses.
- Ce qui reste hors de portée est nommé pour ce qu'il est : les instruments eux-mêmes ne sont pas
  fournis, et ne le seront pas. Ce qui est livré est le cadre qui permet à un établissement
  d'apporter les siens sans exposer personne.

---

## AD-53 — Quatre formats d'extraction, parce qu'un seul est le mauvais une fois sur deux

**Statut** : accepté · **Date** : 2026-08-24

### Contexte

La section 16 demande des formats « courants et exploitables, notamment CSV, XLSX, JSON ». Deux
étaient livrés ; le XLSX et le PDF étaient portés ❌ depuis la première vérification.

L'argument implicite pour n'en offrir que deux — « le CSV contient les mêmes données » — est vrai et
hors sujet. Un format d'extraction ne se choisit pas par son contenu mais par ce qu'on en fait, et
les usages ne se recouvrent pas.

### Décision

Quatre formats, chacun pour un usage que les autres servent mal :

| Format | Ce qu'il sert | Ce que les autres font mal |
|---|---|---|
| CSV | Se recharger dans n'importe quel outil | — |
| JSON | Se consommer par programme | Le CSV oblige à deviner séparateur, encodage et guillemets |
| XLSX | S'ouvrir dans un tableur | Le CSV y transforme un numéro de série en notation scientifique et une date ISO en date locale |
| PDF | Se déposer à un dossier, s'annexer à un rapport | Aucun autre ne garde sa mise en page hors de son logiciel |

**Le classeur est écrit en flux**, comme le CSV : `SXSSFWorkbook` ne garde qu'une fenêtre de deux
cents lignes en mémoire et purge le reste sur disque, fichiers temporaires compressés puis supprimés
— ils portent des données d'usagers, et les laisser derrière soi les exposerait bien après la fin de
la requête. Le reste de POI construirait le classeur entier avant de l'envoyer : une extraction de
quatorze mois ferait attendre l'analyste devant un écran vide, quand le serveur ne céderait pas
d'abord.

**Tout y est écrit en texte, délibérément.** Laisser le tableur deviner les types est précisément ce
qui corrompt le CSV ; reproduire ce comportement dans le format censé le corriger n'aurait aucun
sens.

**Le PDF est borné à deux mille lignes.** Au-delà, la pièce cesse d'être lisible et devient un
fichier que personne n'ouvre. Le refus renvoie explicitement au CSV, qui n'a pas cette borne :
nommer le bon outil vaut mieux que produire mille pages illisibles.

### Conséquences

- Les quatre points d'entrée passent par la même habilitation d'extraction : un format ne contourne
  pas un droit, et le test le vérifie pour chacun.
- Le format se choisit à l'écran, à côté du bouton. L'analyste veut du CSV, la coordonnatrice qui
  annexe la pièce veut du PDF, et celle qui l'ouvre dans un tableur veut un classeur : imposer l'un
  des trois oblige les deux autres à contourner l'outil.
- Deux dépendances entrent dans l'infrastructure — POI et OpenPDF. Elles n'atteignent ni le domaine
  ni la couche application, où aucune règle ne connaît de format de fichier.

---

## AD-54 — Le décompte des licences est un fait, pas une clause contractuelle

**Statut** : accepté · **Date** : 2026-08-24

### Contexte

La section 12 exige six compteurs en temps réel. Cinq étaient livrés. Le sixième — « le nombre de
licences d'intervenants » — était porté ❌ depuis la première vérification, au motif qu'il « dépend
du modèle contractuel retenu, que l'avis n'arrête pas ».

Le motif était faux, et il tenait à une confusion. Le **prix** d'une licence dépend en effet du
contrat. Le **nombre** d'accès professionnels ouverts, lui, n'en dépend pas : il est déjà écrit dans
le registre des comptes, et un établissement qui pose la question ne demande pas un tarif — il
demande combien de personnes peuvent se connecter chez lui, et combien le font vraiment.

### Décision

Un point d'entrée, `/api/utilisation/licences`, et **quatre chiffres plutôt qu'un** :

| Chiffre | Ce qu'il dit | Pourquoi il ne suffit pas seul |
|---|---|---|
| Postes **ouverts** | Ce qui serait facturé | Ne dit pas si quelqu'un s'en sert |
| Postes **occupés** | Titulaires connectés dans la fenêtre | Ne dit pas ce qui dort |
| Postes **inutilisés** | Ce qui pourrait être rendu | Le seul qui appelle une décision |
| Postes **suspendus** | Comptes désactivés | Comptés à part : facturés sans pouvoir servir |

**Les postes suspendus ne sont pas comptés parmi les ouverts.** Les fondre aurait rendu invisible
exactement l'écart qu'une évaluation de quatorze mois est censée révéler — une licence qu'on paie
pour un compte fermé.

**L'occupation se mesure à la dernière connexion, non à l'activité clinique.** Compter les auteurs
d'actes cliniques aurait été plus flatteur et faux : la gestionnaire de parc et l'administratrice
des comptes occupent une licence sans jamais poser d'acte clinique.

**Trente jours, et non les sept de l'écran d'utilisation.** Un intervenant en congé ou en rotation
de garde ne se connecte pas chaque semaine ; sur sept jours, son poste serait porté libre alors
qu'il l'occupe, et l'écran annoncerait des licences à rendre qui ne le sont pas. La fenêtre du
décompte est donc indépendante du sélecteur de période, ce que l'écran dit explicitement.

**Ce qu'est une licence est une décision métier**, et vit donc sur `Role`
(`consommeUneLicenceDIntervenant()`), non dans une requête. Trois catégories n'en consomment pas,
pour trois raisons différentes : l'**usager** — lui facturer l'accès à son propre dossier serait lui
faire payer d'être suivi ; le **proche aidant** — son accès vient de l'usager, pas de
l'établissement ; le **super-administrateur** — il appartient à l'exploitant, et ne voit aucune
donnée de santé.

### Conséquences

- **Cas d'utilisation distinct de la volumétrie clinique**, et non un compteur de plus dans le même
  tableau : la volumétrie est ouverte aux intervenants, le nombre de postes ouverts est une donnée
  de gestion. Les fondre aurait élargi l'accès de l'une à l'autre par simple effet de bord.
- L'**administration des comptes** y a accès — elle ouvre et ferme les accès, donc elle en répond —
  sans que cela lui ouvre les indicateurs d'activité clinique qui vivent sous la même racine. Le
  matcher du décompte précède donc le matcher général, et un test HTTP vérifie les deux issues.
- La réponse passe par une **vue de transport** plutôt que par le type du domaine. Les deux valeurs
  qui comptent le plus — les postes inutilisés et la règle appliquée — sont *calculées*, et un
  sérialiseur ne rend que les composantes d'un enregistrement : elles disparaissaient de la réponse
  sans erreur ni avertissement. C'est aussi ce qui garde le domaine ignorant de Jackson.
- La règle voyage avec le chiffre. « Douze licences » ne dit rien tant qu'on ignore si l'usager en
  occupe une.

---

## AD-55 — Une classe inconnue est un style muet, pas une erreur

**Statut** : accepté · **Date** : 2026-08-24

### Contexte

L'écran « Horaire des rappels » portait `ts-champ__saisie` sur ses cinq champs. Cette classe n'a
jamais existé — celle du système de conception est `ts-champ__controle`. Le formulaire paraissait
correct : ses contrôles n'avaient ni fond, ni bordure, ni hauteur minimale, mais un `input` sans
style reste un `input`.

Le défaut n'a été révélé que par un `select` mesuré à **22 px**, sous le minimum de 24 px du critère
2.5.8 de la WCAG 2.2 — et il ne l'a été que par accident : sans `min-height`, la hauteur du contrôle
dépendait des métriques de la police, donc du moment où celle-ci finissait de charger. Le même
scénario avait passé deux exécutions plus tôt.

C'est le point qui compte. **Une cible de 24 px doit être une règle écrite, jamais un accident de
rendu.** Un contrôle qui atteint 24 px parce que sa police est arrivée à temps n'est pas conforme :
il est chanceux.

### Décision

`outils/verifier-classes.mjs`, pendant exact de `verifier-jetons` : toute classe `ts-…` employée
dans un attribut `class` doit être définie quelque part — feuille globale ou styles du composant qui
l'emploie.

Le contrôle a trouvé quatre autres classes mortes du même genre, dont trois antérieures à ce
changement : `ts-avis`, `ts-avis--information`, `ts-avis--avertissement`, `ts-bouton--efface` et
`ts-bouton--grand`. Deux écrans affichaient donc un « avis » que rien ne distinguait du texte
courant. Elles sont désormais définies plutôt que retirées : les éléments qui les portaient avaient
bien besoin de ce qu'elles promettaient.

### Conséquences

- Trois contrôles de même nature veillent maintenant sur trois façons d'écrire du code qui ne fait
  rien sans le dire : un **jeton** invoqué et jamais défini, une **classe** employée et jamais
  définie, une **adresse d'API** servie et jamais appelée. Aucune des trois ne lève d'erreur à la
  compilation ni à l'exécution.
- Les styles de composant comptent comme définitions. Exiger que tout remonte dans le système de
  conception aurait fait grossir celui-ci pour satisfaire un outil, ce qui est le contraire du but.
- Seuls les attributs `class` sont inspectés. Une chaîne quelconque contenant `ts-` n'est pas une
  classe, et la compter ferait crier l'outil sur des noms de routes ou de jetons.

---

## AD-56 — L'assistant conversationnel est un guide, pas un soignant

**Statut** : accepté · **Date** : 2026-08-24

### Contexte

La section 10.6 demande une « interface conversationnelle assistée ». Elle était portée ❌ depuis la
première vérification, et c'était le bon réflexe : un modèle de langage qui répond à des questions de
santé, à une personne âgée seule chez elle, sans qu'aucun soignant ne relise, est une mauvaise idée
correctement identifiée.

La question n'était donc pas « peut-on le faire » mais « **existe-t-il une forme de cette fonction
qui n'ait pas ce défaut** ».

### Décision

Oui, à condition de renoncer à ce qu'on attend spontanément d'un assistant. Celui-ci **ne donne aucun
avis clinique**. Il explique à une personne ce qu'elle a déjà dans son dossier : ce qu'on attend
d'elle, ce que disait la fiche qu'on lui a remise, comment se servir de l'application. Tout ce qui
touche son état va à l'équipe.

Ce qui rend la chose défendable n'est pas la prudence du texte engendré — un modèle sait toujours
écrire une phrase rassurante — mais **ce qu'il lui est impossible de rendre** :

| Garde | Ce qu'elle empêche |
|---|---|
| Deux issues typées : répondre en citant sa source, ou orienter en disant pourquoi | La troisième forme — « voici ce que je crois » — n'a aucun endroit où se mettre |
| Réponse sans source refusée **à la construction** | Un modèle qui répondrait de mémoire répondrait avec ce qu'il a lu sur *d'autres* personnes |
| Périmètre assemblé par le cas d'utilisation, jamais par l'adaptateur | L'adaptateur ne connaît aucun dépôt : il ne peut pas chercher ce qu'on ne lui donne pas |
| Ni valeurs de mesure, ni alertes, ni problèmes transmis | La question est « qu'attend-on de moi », non « comment vais-je ». Donner les valeurs l'inviterait à les commenter |
| Sortie contrainte par schéma | La phrase de conseil glissée en fin de réponse n'a pas de champ où loger |

**Deux consentements, non un.** Le titre d'accès décide qui peut lire ce dossier ; le consentement à
l'aide automatisée décide si un traitement automatisé peut s'y appliquer. Un proche dûment consenti
n'ouvre pas pour autant le droit d'y faire passer un modèle — c'est l'usager qui en décide.

**L'assistant local est le défaut**, et ne transmet rien hors du parc. Le distant s'active par
configuration et **échoue au démarrage sans clef** : un repli silencieux afficherait des réponses
signées « assistant local » là où l'établissement croit avoir activé un modèle. Chacun **déclare
lui-même** ce qu'il fait sortir, et le consentement s'évalue contre cette déclaration — ajouter un
jour un assistant hébergé chez un tiers ne peut donc pas contourner un refus déjà exprimé.

**Configuré séparément du rédacteur clinique**, délibérément : les deux n'ont ni le même lecteur ni
le même risque. Un établissement peut vouloir un modèle distant pour l'aide à l'interprétation — que
des soignants relisent — et rien d'autre que le local pour l'assistant, qui parle directement à
l'usagère.

**Le tri de l'assistant local est volontairement trop large.** Orienter vers l'équipe une question
qu'on aurait pu traiter coûte une attente ; répondre soi-même à une question clinique coûte
potentiellement beaucoup plus. Il ignore aussi les accents : une personne âgée au clavier d'un
téléphone écrit « essoufflee », et c'est de ce détail que dépend l'arrivée du symptôme à l'équipe.

### Conséquences

- **Aucune conversation n'est conservée.** Un fil gardé deviendrait un second dossier, hors du
  dossier, que personne ne relirait et que rien n'obligerait à respecter les règles du premier. Ce
  qui mérite d'être gardé part à l'équipe par la messagerie, où c'est daté, imputé et lu.
- **L'orientation rédige déjà le message.** Faire retaper sa question à quelqu'un est le moment
  précis où il renonce — et une question sur un essoufflement qui ne part jamais est exactement
  celle qu'il fallait recevoir.
- **L'assistant vit dans la messagerie, non dans un onglet à lui.** Ce n'était pas le plan : un
  septième onglet réduisait chacun à quarante-deux points et coupait « Mesures », « Questions » et
  « Messages ». L'essai de mise en page l'a refusé, et le résultat est meilleur — la porte de sortie
  de l'assistant mène de toute façon à ce fil.
- **Il est fermé à l'équipe soignante.** Une intervenante a le dossier lui-même et l'aide à
  l'interprétation ; lui ouvrir l'assistant l'inviterait à lui poser des questions cliniques,
  précisément ce qu'il refuse de traiter.

---

## AD-57 — Une fonction que nul écran n'atteint n'est pas livrée

**Statut** : accepté · **Date** : 2026-08-25

### Contexte

Trois vérifications veillaient déjà sur du code qui ne fait rien sans le dire : un jeton invoqué et
jamais défini, une classe employée et jamais définie, une adresse d'API servie et jamais appelée
(AD-55). Toutes trois ont passé au vert pendant que plusieurs fonctions livrées demeuraient
introuvables. C'est l'utilisateur qui l'a signalé — « je ne les vois pas » — et il avait raison sur
les trois plans à la fois.

Le diagnostic tient en trois défauts distincts, qu'aucune porte ne pouvait voir :

1. **`verifier-adresses` mesure le mauvais lien.** Il exige qu'un *service* appelle chaque adresse.
   Un service peut appeler une adresse sans qu'aucun *écran* n'appelle ce service : la fonction est
   alors branchée de bout en bout, typée, couverte — et invisible.
2. **Le plan de navigation ne comportait aucune entrée pour l'usagère, son proche ni son milieu de
   vie.** Leurs écrans n'étaient atteignables qu'au bout d'un lien de l'accueil, et l'adresse de
   l'espace — `/mon-espace/{UUID}` — ne s'écrit pas de mémoire.
3. **La barre de navigation était masquée à quiconque n'était pas soignant.** Ce raccourci se
   défendait tant que le plan ne contenait rien pour ces personnes ; il enfermait déjà, puisqu'une
   usagère arrivée sur son espace n'avait pas même le lien « Accueil » pour en repartir.

Un ordonnanceur relevé au même moment illustre la même cécité sous une autre forme : un bean Spring
câblé, testé, jamais `@Scheduled`. Il compile, ne casse rien, et ne s'exécute jamais.

### Décision

**Le critère de livraison est l'accessibilité depuis un écran, non l'existence du code.** Trois
mesures, dont deux automatisées :

- `telesoin-ui/outils/verifier-methodes-orphelines.mjs` — toute méthode publique d'un service doit
  être appelée hors de son propre fichier et hors des essais.
- `telesoin-mobile/outils/verifier-fonctions-orphelines.mjs` — toute fonction de `services/api.ts`
  doit être atteignable depuis un écran, **de proche en proche** : un service intermédiaire compte
  comme appelant seulement s'il est lui-même atteint. Se contenter de « quelqu'un l'appelle »
  laisserait passer deux services qui s'appellent l'un l'autre sans que rien ne les atteigne.
- La barre s'affiche désormais dès que `groupesVisibles()` n'est pas vide. Cette condition se
  maintient seule : un groupe ajouté pour un rôle fait apparaître la barre pour ce rôle, sans qu'il
  faille penser à modifier une liste de rôles ailleurs.

S'y ajoute une adresse sans paramètre — `/mon-suivi` — qui résout l'identifiant depuis la session.
Elle se met en signet, se dicte au téléphone, et peut figurer au menu, ce qu'une adresse portant un
UUID ne peut pas.

### Conséquences

- Les deux vérificateurs ont trouvé quatre fonctions mortes à leur première exécution
  (`possedeTous`, `configurationCourante`, `usagerCourant`, et l'`oublier()` de l'assistant, à qui
  il manquait en réalité son bouton — la réponse restait à l'écran, ce qui est un défaut de
  confidentialité en milieu de vie où la tablette passe d'une chambre à l'autre).
- Le libellé d'un groupe ne peut plus servir d'identifiant HTML tel quel : « Mon suivi » produisait
  `id="menu-Mon suivi"`, et surtout un `aria-labelledby` rompu — cet attribut se lit comme une
  *liste* d'identifiants séparés par des espaces. Le menu perdait son nom accessible sans que rien
  ne le signale à l'œil. L'identifiant est désormais fabriqué par translittération.
- Un essai qui exigeait l'absence totale de barre pour le proche aidant a été réécrit sur
  l'invariant réel : aucune **entrée professionnelle**, ce qui n'est pas la même chose qu'aucun
  menu. Un essai qui encode l'implantation plutôt que la règle interdit de corriger l'implantation.
- Ces contrôles disent qu'une fonction est atteignable, non qu'elle est trouvable. Une entrée de
  menu mal nommée passera. C'est une limite assumée : l'automatisation ferme ici l'écart entre
  « écrit » et « atteignable », et laisse à la revue l'écart entre « atteignable » et « évident ».

---

## AD-58 — Le fournisseur d'IA est une ligne de configuration, pas une dépendance

**Statut** : accepté · **Date** : 2026-08-25

### Contexte

L'aide automatisée du domicile (AD-56) disposait de deux implantations : un assistant **local**
déterministe, choisi par défaut, et un assistant **distant** reposant sur la trousse Anthropic. La
question posée — « pourquoi ne pas intégrer une IA comme Alloma, OpenAI ? » — a mis en évidence que
ce second choix, quoique fonctionnel, était le mauvais objet : ce n'était pas *un modèle* qui
manquait, c'était **le droit de choisir lequel**.

Trois raisons rendent ce droit non négociable dans le contexte de l'avis :

1. **Souveraineté.** Un organisme public québécois doit pouvoir décider où partent les
   renseignements de santé — ou décider qu'ils ne partent nulle part. Une plateforme liée à un
   fournisseur unique lui retire cette décision.
2. **Durée.** Le pilote court sur douze à quatorze mois. Le paysage des modèles se recompose plus
   vite que cela ; s'engager sur un fournisseur pour la durée du projet serait un pari inutile.
3. **Auditabilité.** Chaque trousse de fournisseur ajoutée est une dépendance de plus à auditer,
   pour un protocole que l'on sait par ailleurs écrire en une centaine de lignes.

### Décision

**Un troisième moteur, `ouvert`, parlant le protocole ouvert de conversation**, écrit sur
`RestClient` et Jackson — aucune trousse de fournisseur, aucune dépendance ajoutée. Une seule
adresse de configuration le fait pointer vers OpenAI, Azure OpenAI en région canadienne, Mistral, un
fournisseur souverain québécois, ou **un modèle installé sur les serveurs de l'établissement**
(vLLM, Ollama, llama.cpp).

Quatre garde-fous accompagnent cette ouverture, et ce sont eux qui la rendent défendable :

- **La consigne est extraite dans `ConsigneDAssistance`**, partagée par tous les moteurs. Le motif
  n'est pas la factorisation : deux consignes finiraient par diverger, et un établissement qui
  change de fournisseur obtiendrait un assistant qui ne se comporte plus pareil sans que personne
  ne l'ait décidé. La sûreté de cette fonction tient à ce texte, au schéma qui contraint la sortie,
  et à un domaine qui refuse une réponse sans source — jamais au fournisseur.
- **L'adresse n'a aucune valeur par défaut.** Une valeur par défaut pointant vers un fournisseur
  commercial ferait sortir des renseignements de santé du Québec sur une ligne omise.
- **`hors-du-parc` est déclaratif et vaut vrai par défaut.** Aucune adresse ne dit de façon fiable
  si la machine qui répond appartient au parc — un nom privé ou un relais interne ne prouvent rien.
  Se tromper ici ne produirait pas d'erreur visible : cela ferait répondre l'assistant à une
  personne qui a refusé que ses données sortent. Dans le doute, on suppose qu'elles sortent.
- **Un moteur inconnu retombe sur `local`.** Une faute de frappe fait obtenir moins, jamais plus.

### Conséquences

- **L'auto-hébergement devient la configuration la plus intéressante du dispositif**, et non un
  repli. Un établissement qui installe un modèle sur ses propres serveurs obtient la qualité d'un
  modèle de langage *et* la propriété de ne rien transmettre — cas qu'aucune trousse de fournisseur
  commercial ne sait servir. C'est aussi la seule configuration où une personne ayant refusé toute
  transmission externe peut malgré tout se servir de l'assistant.
- **Le schéma JSON est écrit à la main**, le protocole l'exigeant tel quel, alors que
  l'enregistrement Java est ce que Jackson relit. Rien n'oblige les deux à concorder, et un champ
  ajouté d'un seul côté ne produirait aucune erreur — le modèle cesserait simplement de le remplir,
  ce qui ne se verrait qu'en clientèle. Un essai compare donc le schéma à l'enregistrement par
  réflexion.
- **`strict: true` et `additionalProperties: false` ne sont pas décoratifs** : sans eux, la plupart
  des fournisseurs cessent de garantir la structure et rendent du texte libre — c'est-à-dire
  exactement ce que cette fonction s'interdit.
- **Température nulle.** Une aide qui reformule un dossier n'a rien à gagner à varier : deux
  personnes posant la même question obtiennent la même réponse, ce qu'une équipe de soins peut
  vérifier.
- La signature affichée sous chaque réponse nomme le modèle **et** le fournisseur. Une personne doit
  pouvoir savoir qui lui a répondu ; « aide automatisée » ne suffit pas.
- **Ce que cette décision ne règle pas** : la relecture clinique de la consigne, toujours en
  suspens, et qui conditionne toute activation d'un moteur distant. Ouvrir le choix du fournisseur
  ne rend pas l'invite plus sûre — cela rend seulement le choix réversible.

---

## AD-59 — Le dialogue modal pour le professionnel, le panneau en place pour l'usagère

**Statut** : accepté · **Date** : 2026-08-25

### Contexte

L'application ne comportait **aucun** élément `<dialog>`. Treize formulaires se dépliaient dans la
page, répartis sur sept écrans. Trois défauts en découlaient, dont deux invisibles :

1. **La liste se dérobe.** Un panneau qui se déplie pousse ce qui suit vers le bas. Sur une file de
   trente alertes, l'intervenante perd sa place ; le formulaire peut même s'ouvrir hors de l'écran.
   Le parc en portait l'aveu dans un commentaire : le numéro de série y était **rappelé dans le
   formulaire** parce que la ligne d'origine avait défilé hors de vue. Le rappel soignait le
   symptôme.
2. **Quatre comportements manquaient**, et aucun outil ne les signalait : le focus n'était pas
   enfermé, `Échap` ne refermait rien, le reste de la page restait atteignable à la tabulation, et
   le focus ne revenait pas au bouton d'origine. `axe-core` constate ce qui est présent, jamais ce
   qui aurait dû l'être — c'est la limite structurelle d'un vérificateur automatique.
3. **Deux panneaux voisins avaient dû être rendus mutuellement exclusifs à la main**, faute de
   place. Une coordination écrite à la main est une place manquante déguisée en logique.

### Décision

Un composant `ts-dialogue` bâti sur l'élément **natif** — le navigateur fournit lui-même les quatre
comportements manquants — appliqué aux **écrans professionnels seulement**.

**L'espace de l'usagère garde ses panneaux en place, délibérément.** Pour une personne âgée peu à
l'aise avec le numérique, une boîte qui recouvre l'écran se lit comme une panne, et la refermer
suppose de repérer une croix. Le motif juste dépend de qui regarde, non de la cohérence des
composants ; généraliser au nom de l'uniformité aurait dégradé l'écran de la population la plus
vulnérable.

Ce que le dialogue vise est relu dans la liste à chaque rendu, non recopié à l'ouverture : les
listes se rafraîchissent, et un instantané montrerait un état périmé. Si l'élément disparaît —
quelqu'un d'autre s'en est chargé — le dialogue se vide au lieu de proposer une action sans objet.

### Conséquences

- **Le vérificateur de chevauchement a dû être étendu, sinon la migration l'aurait vidé de sa
  substance.** Il écartait tout ce qui descend d'un élément `fixed` — juste pour la pile d'avis, qui
  recouvre la page à dessein, et faux pour l'intérieur de cette couche, que rien ne vérifiait.
  L'écart était sans conséquence tant que les couches flottantes ne portaient que des avis d'une
  ligne ; il en aurait eu treize le jour où les formulaires y ont déménagé. La distinction se fait
  désormais au bon endroit : la couche est écartée de la comparaison avec la page, ses enfants se
  comparent entre eux.
- **Deux défauts d'essai ont été trouvés en écrivant les scénarios du dialogue**, et tous deux se
  lisaient comme des succès. L'un cherchait un bouton sous un nom qu'il ne porte pas — « n'est pas
  visible » est vrai de ce qui n'existe pas. L'autre exigeait que le focus soit à *chaque instant*
  sur un élément du dialogue, alors que le navigateur repasse par `body` en bouclant : il
  échouait sur un comportement correct. Un contrôle d'existence garde désormais le premier.
- Le bouton de fermeture s'appelle **« Fermer »**, non « Fermer <titre> ». Reprendre le titre
  paraissait plus descriptif ; cela créait deux commandes dont le nom accessible contient la même
  phrase, que l'on entend au lecteur d'écran comme deux variantes de la même action.
- La cible de fermeture est portée à **44 px** : c'est la seule issue à la souris, elle ne se rate
  pas.
- `position: fixed` est **déclaré** plutôt que laissé à la feuille de style du navigateur — non par
  souci visuel, mais parce qu'une porte de qualité s'en sert pour reconnaître une couche flottante.
- **Ce que cette décision ne règle pas** : la confirmation avant action reste ce qu'elle était. Le
  dialogue rend le geste plus sûr, non réversible ; l'annulation après coup, qui protège
  réellement là où une confirmation s'apprend en trois jours, demeure à faire.

---

## AD-60 — La file d'alertes se charge au défilement, sans perdre ceux qui ne défilent pas

**Statut** : accepté · **Date** : 2026-08-25 · **Amende** : AD-38 (chargement progressif par bouton)

### Contexte

Le pied de liste ne chargeait la tranche suivante que sur commande explicite. La décision d'alors
était motivée, et ses motifs demeurent vrais : un défilement infini prive de repère — on ne sait
jamais où l'on en est ni quand on a tout vu — et rend le pied de page inatteignable au clavier.

Elle ignorait cependant le geste le plus courant sur une file de triage. Une intervenante qui
descend sa liste d'alertes ne veut pas s'arrêter toutes les vingt-cinq lignes pour appuyer sur un
bouton : elle veut descendre.

### Décision

**Les deux mécanismes, et non l'un à la place de l'autre.** Une sentinelle placée en fin de liste
demande la tranche suivante dès qu'elle approche de l'écran ; le bouton et le compteur demeurent.

Ce n'est pas une redondance : ce sont trois cas que la sentinelle ne couvre pas.

- Une personne qui navigue au clavier **ne fait pas défiler, elle tabule**. Le défilement infini
  est l'un des rares motifs d'interface qui *retire* une fonction à qui n'emploie pas la souris.
- Le compteur « 10 sur 412 » dit où l'on en est. Une liste qui s'allonge seule ne le dit jamais.
- Une sentinelle ne se déclenche pas quand la fenêtre est trop haute pour que la liste défile —
  cas d'un grand écran, où le bouton devient le seul recours.

La file d'alertes reçoit par ailleurs **sa propre taille de tranche, dix**, au lieu des vingt-cinq
communes. Une liste que l'on parcourt et une file que l'on traite n'appellent pas la même quantité :
ce qui compte ici est que la plus prioritaire soit sous les yeux. La constante partagée n'est pas
touchée — six autres écrans en dépendent.

### Conséquences

- **Un défaut d'accessibilité réel a été trouvé en écrivant l'essai au clavier**, et il n'existait
  qu'à cause de la combinaison des deux mécanismes : atteindre le bouton à la tabulation le fait
  défiler dans l'écran, la sentinelle voisine déclenche alors le chargement, et le bouton devenant
  `disabled` **perdait le focus** — retiré des doigts de la personne au moment où elle allait
  appuyer. Le bouton reste désormais actif, avec `aria-busy` ; la commande était déjà gardée en
  amont, un second appel pendant que la requête est en vol ne fait rien.
- **Deux essais que j'avais écrits mesuraient autre chose que ce qu'ils annonçaient.** L'un tenait
  pour un défaut le rechargement après un nouveau retour au bas — qui est un déclenchement
  légitime ; l'invariant juste est plus étroit : *aucune page n'est demandée deux fois*. L'autre
  défilait avant que la première tranche ne soit rendue, et mesurait sa propre précipitation.
- La sentinelle est un point d'un pixel, non un élément retiré du rendu : sans position, un
  observateur d'intersection ne le verrait jamais entrer dans l'écran. Elle porte `aria-hidden` —
  ce qu'elle déclenche est déjà atteignable par le bouton voisin.
- La tranche est demandée **300 px avant** que la sentinelle n'atteigne l'écran. Attendre qu'elle y
  soit ferait voir le pied de liste vide le temps de la requête, puis sauter : on lit cela comme un
  à-coup, non comme un chargement.
- Le changement porte sur le composant partagé : **huit écrans en héritent** — file d'alertes,
  cohorte, tâches, parc, registre, protocoles, questionnaires et objets connectés. C'était le but,
  mais cela veut dire qu'une régression ici se voit partout. Seule la file d'alertes reçoit la
  tranche de dix ; les sept autres gardent les vingt-cinq communes, leur usage étant de parcourir,
  non de traiter.

---

## AD-61 — Une couverture élevée sur un échantillon minuscule est une porte qui ne garde rien

**Statut** : accepté · **Date** : 2026-08-25

### Contexte

La porte de couverture de l'interface annonçait **« 94,4 % — plancher respecté »** à chaque
construction. Le taux était exact. Il portait sur **sept fichiers sur les quarante-six** que compte
la logique sans rendu — 107 lignes sur plusieurs milliers.

L'énoncé n'était donc pas faux ; il était trompeur, ce qui est pire, parce qu'il ne se corrige pas
tout seul. Personne ne relit une porte qui passe au vert.

Le motif d'exclusion des **composants** demeure valable, et il est réaffirmé : leur rendu, leur
navigation, leur accessibilité et leur mise en page sont éprouvés par les suites Playwright, dans
chaque état et à quatre largeurs. Les instrumenter deux fois les vérifierait moins bien. Ce qui ne
tenait pas était d'exclure les **services** au même titre : leurs chemins d'erreur ne sont parcourus
par un scénario de bout en bout que par accident.

### Décision

Un **second seuil** dans la même porte : la part de la logique sans rendu qui doit être instrumentée.
Sans lui, le premier ne veut rien dire.

Le dénominateur est établi par balayage — tout fichier `.ts` de `src/app` qui ne contient pas
`@Component` — et non par une liste écrite à la main, qui aurait pris du retard comme le reste. Le
seuil est un **cliquet** : écrire un essai pour un service qui n'en avait pas le fait monter ; en
supprimer un fait échouer la construction.

### Conséquences

- **Deux défauts réels ont été trouvés en écrivant les six premiers fichiers d'essais**, tous deux
  invisibles à l'œil :
  - l'ancienneté affichait **« il y a 60 min »** au lieu de « il y a 1 h », et « il y a 24 h » au
    lieu de « il y a 1 j ». Le seuil testait la valeur brute quand l'affichage arrondissait. Cette
    mention figure sur chaque ligne de la file d'alertes et sert au triage ;
  - `nam.ts` affirmait en commentaire être « vérifié par les mêmes cas que la version Java du
    serveur ». Aucun essai ne l'établissait : la phrase décrivait une intention. Les cas du domaine
    y sont désormais rejoués, de sorte que les deux implantations se contredisent bruyamment si
    l'une dérive.
- La mesure porte maintenant sur **276 lignes au lieu de 107**, et le taux reste au-dessus du
  plancher — ce qui n'allait pas de soi et rend le chiffre enfin lisible.
- **Ce que cette décision ne règle pas** : trente-trois fichiers de logique restent sans essai, dont
  des services de plusieurs centaines de lignes. Le cliquet dit seulement qu'on ne reculera pas.

---

## AD-62 — Le contrat d'un port s'écrit une fois et se rejoue contre chaque implantation

**Statut** : accepté · **Date** : 2026-08-25

### Contexte

Aucun essai de contrat n'existait, alors que la règle d'ingénierie du projet en exige par port. Le
manque était le plus coûteux sur `AssistantConversationnel` : ce qui tient cette fonction loin du
conseil clinique n'est pas sa signature — c'est un comportement. Orienter vers l'équipe plutôt que
répondre de travers ; ne jamais répondre sans source ; faire passer le tri clinique avant tout autre
sujet reconnu. Rien dans le compilateur n'empêche une implantation de faire autrement, et c'est
exactement ce qu'un adaptateur ajouté sous la pression d'une démonstration ferait volontiers.

### Décision

Les règles sont écrites une fois et rejouées contre chaque implantation, **et l'énumération des
implantations est elle-même vérifiée** : un balayage du paquet compare les classes réellement
présentes à celles soumises au contrat. Toute implantation absente des deux listes fait échouer la
construction.

Deux adaptateurs en sont explicitement écartés, avec leur motif : les assistants distants appelleraient
un fournisseur, donc feraient dépendre la construction d'un réseau et d'une clef. Leurs garde-fous
sont ailleurs — la sortie contrainte par schéma, et surtout la conversion vers le domaine, commune
aux deux, qui **refuse** une réponse non conforme au lieu de la corriger.

### Conséquences

- **Le garde-fou a été éprouvé en le faisant échouer**, par ajout temporaire d'une implantation
  factice. Un essai de complétude qu'on n'a jamais vu refuser quoi que ce soit ne prouve rien.
- **Une phrase de commentaire a failli devenir fausse au moment même où je l'écrivais** : elle
  affirmait que l'énumération était vérifiée alors que le contrôle n'existait pas encore. C'est le
  défaut que ce même travail venait de trouver dans `nam.ts`, à deux heures d'intervalle. La leçon
  n'est pas de mieux relire : c'est qu'une affirmation de commentaire doit être exécutable, sans
  quoi elle vieillit sans prévenir.
- Le premier essai écrit mesurait l'invariant du **domaine** — la question vide y est refusée à la
  construction — en croyant mesurer la robustesse de l'adaptateur. Il échouait sur un comportement
  correct.
- **Ce que ce contrat n'éprouve pas** : la *qualité* des réponses d'un modèle de langage. Elle
  dépend du modèle, elle varie, et aucun essai automatisé ne la fixe. Ces règles bornent ce qu'une
  réponse peut être, non ce qu'elle vaut. **La relecture clinique de la consigne demeure nécessaire
  et n'est pas faite** ; elle conditionne l'activation de tout moteur distant.

---

## AD-63 — Un guide qui explique l'outil, distinct de l'assistant qui lit un dossier

**Statut** : accepté · **Date** : 2026-08-25

### Contexte

L'assistant conversationnel (AD-56) est **fermé à l'équipe soignante**, et pour une bonne raison :
il répond depuis un dossier, et une intervenante qui a une question sur un dossier a le dossier
lui-même. Lui ouvrir l'assistant l'inviterait à lui poser des questions cliniques — précisément ce
que l'assistant refuse de traiter.

Il en résultait un manque que personne n'avait nommé : **il n'existait aucune aide automatisée pour
se servir de l'application**. « Comment escalader une alerte ? » n'est pas une question clinique, et
ne trouvait pourtant aucune réponse ailleurs que dans un mode d'emploi de huit guides, que personne
n'ouvre pour le lire en entier.

Un second manque, plus discret, se serait révélé au premier guide venu : le mode d'emploi vivait
**dans le composant qui l'affiche**. Tant que seul l'écran le lisait, cela tenait. Un guide
automatisé ayant sa propre copie aurait fini par affirmer des choses que l'aide ne dit plus, et rien
n'aurait signalé la divergence.

### Décision

Un **second port**, `GuideDeLApplication`, et non une extension du premier. Les deux n'ont ni le
même lecteur, ni la même matière, ni le même risque ; les réunir aurait fait circuler du dossier là
où il n'a rien à faire, pour économiser une abstraction.

Ce qui rend ce guide ouvrable à tous n'est pas une permission accordée, mais une **impossibilité
structurelle** : `QuestionDUsage` n'a aucun champ où loger un dossier. Un guide qui ne peut pas
recevoir de renseignement de santé ne peut pas en divulguer, et cela ne dépend d'aucune vigilance à
l'exécution. Un essai le vérifie par réflexion — ajouter un champ « usager » fait échouer la
construction.

Trois issues, dont une qui n'existe pas dans l'assistant du domicile : **refuser une question de
soin**. Un professionnel qui a ce guide sous la main lui en posera tôt ou tard une — c'est naturel.
Y répondre depuis un mode d'emploi serait un avis clinique fondé sur rien.

Le corpus devient une **ressource du serveur**, lue à la fois par l'écran d'aide et par le guide.
Il a été extrait mécaniquement du composant, non transcrit : une transcription de trois cents lignes
de prose introduit des écarts qu'aucun essai ne rattrape.

### Conséquences

- **Le mode d'emploi affiché n'est pas filtré ; celui que le guide peut citer l'est.** L'écran
  montre les guides des autres métiers à dessein — savoir ce que le magasinier a déjà fait explique
  pourquoi un appareil n'est pas encore apparié. Le guide, lui, ne cite que ce que la personne peut
  ouvrir : l'envoyer vers un écran qu'elle n'a pas la ferait conclure à une panne, puisque l'aide
  affirme qu'il existe. **Deux versions de l'essai d'intégration ont confondu les deux** avant que
  la distinction ne soit écrite.
- **Poser une question au guide n'est pas un acte clinique**, contrairement à poser une question à
  l'assistant. La distinction décide si la personne compte parmi les « intervenants actifs » de la
  section 17.3 : compter une équipe en formation comme une équipe au travail fausserait
  l'indicateur que le projet cherche à mesurer.
- **Le risque résiduel est la question elle-même** : rien n'empêche d'y taper un nom, et elle peut
  partir chez un fournisseur si l'établissement a configuré un moteur distant. Trois garde-fous, dont
  aucun ne suffit seul — la consigne l'interdit et interdit de le répéter, l'écran le dit **avant**
  la saisie, et le moteur local reste le défaut. Le dire après serait un regret.
- La porte de couverture a **refusé ce travail deux fois** : d'abord parce que le domaine exige
  100 %, puis parce que le cliquet agrégé refusait l'infrastructure non éprouvée. C'est le
  comportement voulu, et c'est la première fois qu'elle mord sur du code que je venais d'écrire.
- **Ce que ce guide ne fait pas** : il ne remplace pas la formation, et il ne sait rien de ce qui
  n'est pas dans le mode d'emploi. Sa qualité est celle du corpus — un mode d'emploi qui vieillit
  produira un guide qui vieillit, à la différence près que le second, lui, sera cru.

---

## AD-64 — Le second facteur et les questions de récupération : un facteur, et un gage qui n'en est pas un

**Statut** : accepté · **Date** : 2026-08-25

### Contexte

L'authentification reposait sur un mot de passe seul. Pour un outil qui ouvre des dossiers de santé,
c'est en dessous de ce que l'on attend : un mot de passe se devine, se réutilise, et se retrouve
dans les fuites d'un autre service. Deux mécanismes manquaient, et il aurait été facile de les
traiter comme deux variantes d'une même chose — ils n'en sont pas.

### Décision

**Le second facteur est un facteur.** Code temporel RFC 6238, secret tiré côté serveur, jamais
activé sans preuve — la personne doit d'abord fournir un code juste, faute de quoi une inscription
ratée l'enfermerait hors de son compte. Un code ne sert qu'une fois : le pas accepté est retenu,
donc un code lu par-dessus l'épaule ne se rejoue pas. Tolérance d'un pas, pas davantage : c'est
l'écart d'horloge d'un téléphone ordinaire, et chaque pas supplémentaire élargit d'autant la fenêtre
de qui essaie. Chacun inscrit **le sien** ; une administration ne peut que **le retirer**, et ce
geste est journalisé, parce qu'il ramène volontairement un compte au mot de passe seul.

**Les questions de récupération ne sont pas un facteur, et ne doivent jamais le devenir.** Une
connaissance partagée se devine — un proche aidant ou un collègue de longue date répondrait souvent
juste. Elles ne servent donc qu'à **gager une demande que l'administration achève** : répondre juste
ne déverrouille rien, cela atteste seulement, auprès de la personne qui traitera la demande, que le
demandeur savait ce qu'il prétendait savoir. Les questions sont **écrites par l'intéressé** — une
liste imposée conduit à « nom de jeune fille de votre mère », dont la réponse figure dans un acte
d'état civil. Les réponses sont **empreintes**, comme un mot de passe. **Toutes** doivent concorder,
et **toutes les comparaisons sont exécutées** même après un premier écart : s'arrêter à la première
ferait varier le temps de réponse selon le nombre de bonnes réponses, et permettrait de les trouver
une à une.

**Aucune adresse publique** pour les questions. Une page qui présenterait les questions d'un compte
à qui saisit un identifiant dirait à n'importe qui si ce compte existe, et montrerait au passage ce
que la personne a rédigé.

### Conséquences

- **La seconde étape est dispensée d'anti-rejeu et d'authentification.** L'exiger reviendrait à
  demander d'avoir fini de se connecter pour pouvoir finir de se connecter. Le refus vient du
  contrôleur — qui exige une connexion en attente dans la session — et du cas d'utilisation, jamais
  d'un filtre qui ne sait rien de l'un ni de l'autre.
- **La première étape ne rend rien** quand un facteur est actif : ni nom, ni rôles, ni
  établissement. Les rendre « en attendant » suffirait à contourner le facteur, puisqu'un appelant
  qui ignore la seconde étape disposerait déjà de ce qu'il cherchait. La connexion n'est pas non
  plus constatée au journal : la dater à la première étape aurait masqué une campagne de mots de
  passe devinés qui s'arrête faute de second facteur.
- **Pas de code graphique.** Le secret s'affiche en clair, groupé par quatre. Un code que nous ne
  saurions pas relire serait invérifiable — nous ne pourrions pas éprouver qu'il porte le bon
  secret.
- **Écarté** : les questions comme moyen de réinitialisation autonome. C'est ce que font beaucoup de
  services, et c'est ce que les organismes de normalisation ont cessé d'admettre pour les accès de
  niveau élevé.
- **Un essai a failli passer à vide deux fois** : il réutilisait un code déjà consommé par la
  confirmation. La règle de non-rejeu fonctionnait ; c'est l'essai qui la prenait pour une panne.

---

## AD-65 — Fédération d'identité : un adaptateur livré, et une réserve écrite dans le code

**Statut** : accepté, avec réserve · **Date** : 2026-08-27

### Contexte

Les établissements demandent la connexion par leur fournisseur d'identité — Entra ID, ou le Service
d'authentification gouvernemental. La demande est légitime : une personne de moins à gérer un mot de
passe de plus, et une désactivation qui prend effet à un seul endroit.

Elle pose pourtant une question que l'on tranche rarement explicitement : **jusqu'où fait-on
confiance à ce que le fournisseur affirme ?**

### Décision

**Un port dans le domaine, une implantation par défaut qui ne fédère rien.** Sans configuration,
l'écran de connexion n'affiche aucun bouton et la connexion se fait par mot de passe et second
facteur. Une valeur de repli qui pointerait vers un fournisseur ferait dépendre l'ouverture de
session d'un service que personne n'a choisi. Une configuration incomplète **fait échouer le
démarrage** plutôt que de retomber en silence sur le mot de passe.

**Le fournisseur atteste d'un identifiant, et de rien d'autre.**

- **Aucun compte n'est créé à la volée.** Provisionner paraîtrait commode et serait grave :
  quiconque figure dans l'annuaire — un stagiaire, un sous-traitant, un compte de service —
  entrerait dans un outil qui ouvre des dossiers de santé, sans que personne ne l'y ait admis.
- **Les rôles ne viennent jamais du jeton.** Ils viennent du compte. Un groupe renommé dans
  l'annuaire ne doit ni ouvrir ni fermer de dossiers ici.
- **Le second facteur local reste exigé s'il est actif.** Le fournisseur a peut-être demandé un
  second facteur de son côté ; nous n'en avons aucune preuve exploitable, et une preuve que l'on ne
  vérifie pas ne vaut rien. Lever le facteur offrirait un contournement : il suffirait de passer par
  cette porte.
- **Un compte désactivé le reste, quelle que soit la porte.** Sinon la fédération deviendrait le
  moyen de contourner une désactivation — le geste même par lequel une administration retire un
  accès.

**L'état lie le retour à la demande.** Il est tiré côté serveur, retenu dans la session, et
**consommé** au retour, qu'il concorde ou non : un état qui resterait valable autoriserait à rejouer
le même retour — depuis l'historique du navigateur, où l'adresse figure en clair, ou depuis les
journaux de tout intermédiaire.

### Réserve — ce qui n'est pas vérifié

**Cet adaptateur n'a jamais été éprouvé contre un fournisseur réel.** Il compile, il est couvert par
des essais de forme et par des scénarios de bout en bout où le fournisseur est simulé. Ni la
découverte, ni la propagation de déconnexion, ni le comportement d'un vrai jeton ne peuvent l'être
sans Entra ID ou le Service d'authentification gouvernemental.

**Il lui manque la validation cryptographique de la signature du jeton d'identité.** En l'état, il
se fie au canal : le jeton est obtenu par un échange direct de serveur à serveur sur TLS, ce qui
écarte l'attaquant du navigateur mais non un fournisseur compromis ni un intermédiaire de confiance
mal placé. **C'est écrit dans le code de la classe, pas seulement ici** — l'endroit où un lecteur
pressé le trouvera.

Cette réserve est la décision : livrer un adaptateur prêt à brancher, et refuser de le déclarer
vérifié. Le déclarer conforme aurait été une affirmation invérifiable, et c'est exactement le genre
d'affirmation qui ne se découvre qu'après la mise en service.

### Conséquences

- **Le raccordement d'un fournisseur réel reste un travail à faire**, et il comprend la validation
  de signature contre les clefs publiques du fournisseur. Tant qu'il n'est pas fait, la fédération
  ne doit pas être activée sur un environnement portant des dossiers réels.
- **L'adresse de retour est câblée sans condition**, y compris sans fédération configurée : le
  contrôle des adresses orphelines a ainsi une vérité stable à comparer. Un essai vérifie qu'elle
  n'ouvre rien dans cet état — c'est le contrôle le plus important de la série, puisque cette adresse
  existe sur toutes les installations.
- **Le renouvellement de session et le dépôt de l'identité sont partagés** entre les deux portes.
  Deux copies auraient fini par diverger sur le renouvellement — la protection contre la fixation de
  session, celle qui ne se voit jamais tant qu'elle manque.

---

## AD-66 — L'application mobile prête pour les magasins : ce qu'on ajoute, et ce qu'on retire

**Statut** : accepté · **Date** : 2026-08-27

### Contexte

L'application du domicile fonctionnait, et n'était pas publiable. Trois défauts, dont aucun ne se
voyait à la compilation ni sur le poste d'un développeur.

1. **Le second facteur n'existait pas côté téléphone.** Une personne qui l'inscrivait depuis
   l'interface web ne pouvait plus ouvrir de session sur son appareil **du tout** : le mot de passe
   était accepté, la réponse du serveur ne contenait rien, et l'application entrait dans une
   coquille où chaque écran était refusé. Le défaut est né du jour où le second facteur a été livré
   côté serveur sans son pendant mobile.
2. **L'adresse du serveur était écrite en dur** : `http://localhost:8080`. Le paquet de production
   l'emportait tel quel — l'application livrée aurait cherché un serveur sur le téléphone de
   l'usager. Invisible sur le poste du développeur, où `localhost` est précisément le bon serveur.
3. **Le manifeste déclarait des permissions que rien n'utilise** : Bluetooth, mode d'arrière-plan
   `bluetooth-central`, notifications. Aucune ligne de code ne les touche.

### Décision

**Le second facteur est porté sur le téléphone**, avec la même forme que sur le web : la seconde
étape *remplace* la première à l'écran, la voie du code de secours est offerte au même endroit, et
le pavé numérique bascule en clavier complet pour un code de secours — qui porte des lettres.

**L'adresse du serveur vient de l'environnement de construction** (`EXPO_PUBLIC_RACINE_API`), avec
`localhost` comme repli pour qu'un poste de développement fonctionne sans réglage. Le repli ne peut
pas atteindre la production par accident : sur les deux systèmes, une adresse en clair est refusée
hors développement.

**Les permissions inutilisées sont retirées**, et c'est la décision la moins évidente des trois.
Elles auraient pu rester « en prévision » de l'appairage Bluetooth. Trois raisons de ne pas :
Apple rejette explicitement un paquet déclarant `bluetooth-central` sans code CoreBluetooth ; les
deux magasins refusent les permissions inutilisées ; et surtout, une application qui demande le
Bluetooth sans rien en faire demande à une personne âgée une autorisation qu'elle n'a aucun moyen
d'évaluer. Elles seront redéclarées avec le code qui les justifie.

`blockedPermissions` interdit en outre la localisation, le micro et la caméra : une dépendance
transitive les ajoute parfois d'elle-même au manifeste fusionné, et une permission apparue sans que
personne ne l'ait demandée est exactement ce qu'on ne veut pas découvrir en revue de magasin.

**Les icônes sont produites par un script versionné**, non déposées à la main. Une icône dans un
dossier sans script associé se retrouve, six mois plus tard, sans personne pour dire comment la
refaire à une autre taille — et l'on finit par en agrandir une petite, ce que les magasins refusent.

### Conséquences

- **Les questions de récupération sont ajoutées à *Mon compte***. C'est la personne âgée qui en a le
  plus besoin, et l'écran dit **avant** la saisie ce qu'elles ne font pas : y répondre ne rouvre pas
  le compte. Le dire après serait un regret — on les prendrait pour un second mot de passe, et l'on
  y mettrait moins de soin.
- **La connexion fédérée n'est pas portée sur le téléphone.** Elle suppose un lien profond, et
  l'adaptateur lui-même n'a jamais été éprouvé contre un fournisseur réel (AD-65). L'ajouter ici
  avant de l'avoir éprouvé sur le web multiplierait ce qui n'est pas vérifié.
- **Vingt-huit scénarios de mise en page** couvrent désormais la connexion, la barre d'onglets,
  l'étape du second facteur et *Mon compte*, à cinq largeurs. Il n'y a toujours **aucun essai
  unitaire** côté mobile : c'est l'écart le plus visible avec le reste de la plateforme, et il est
  annoncé plutôt que dissimulé.
- **Ce qui reste ne dépend pas du code** : comptes de développeur, `eas init`, adresse de production
  réelle, politique de confidentialité publiée, fiches de confidentialité des deux magasins,
  captures d'écran et compte de démonstration pour la revue. La liste est dans le README du module,
  pour qu'elle ne soit pas découverte la veille du dépôt.

---

## AD-67 — Une date de formulaire n'est pas un instant, et « midi » se trompe un matin sur deux

**Statut** : accepté · **Date** : 2026-08-27

### Contexte

Le dossier de santé convertissait une date saisie (« AAAA-MM-JJ ») en instant à **midi UTC**. Le
raisonnement était juste : minuit produirait la veille pour tout fuseau à l'ouest de Greenwich —
c'est-à-dire pour le Québec, tous les jours de l'année — et midi laisse douze heures de marge de
chaque côté.

Il manquait un cas. Midi UTC, c'est **huit heures du matin au Québec**. Pour la date du jour, toute
saisie faite avant huit heures désignait donc un instant **à venir**, et le serveur la refusait à
juste titre : « la date de constatation ne peut pas être dans le futur ». L'écran affichait « Une
erreur est survenue » sans dire quoi corriger — et il n'y avait effectivement rien à corriger dans
la saisie.

C'est l'heure de la relève de nuit et du début du quart du matin. Le défaut disparaissait de
lui-même à huit heures, ce qui explique qu'il ait survécu : personne ne le reproduisait
l'après-midi, et il ne s'est manifesté que parce qu'un scénario de démonstration s'est exécuté un
matin.

### Décision

Le plus petit des deux : **midi, ou maintenant**. Une constatation faite à six heures est datée de
six heures — ce qui est d'ailleurs plus juste que midi.

La fonction est **sortie du composant** vers `partage/dates.ts`, et **l'instant de référence est un
paramètre**. Ce n'est pas de la cosmétique : privée dans un composant, elle était inéprouvable ; et
une horloge lue à l'intérieur aurait rendu ses essais concluants l'après-midi et muets le matin,
c'est-à-dire exactement aveugles au défaut qu'ils doivent attraper. C'est la règle générale du
projet — horloge, aléa et UUID injectés — appliquée à l'endroit précis où son absence a coûté.

### Conséquences

- **Cinq essais unitaires** couvrent la règle, dont celui qui aurait attrapé le défaut : à dix
  heures UTC, la date du jour ne doit pas rendre midi.
- **Une date future est ramenée à l'instant présent** plutôt que transmise telle quelle. L'autre
  option — laisser le serveur trancher — produisait précisément le message inutile ci-dessus pour
  quelqu'un qui a mal tapé l'année.
- **La démonstration filmée a servi de vérification**, et c'est la seconde fois. Un scénario qui
  s'exécute contre le produit complet trouve ce qu'aucun essai unitaire ne cherchait, parce qu'il
  s'exécute à une heure réelle plutôt qu'à une heure choisie.
- **Le segment du dossier de santé est devenu rejouable.** Il échouait à la deuxième exécution sur
  une base qu'il avait lui-même remplie : le domaine refuse deux fois le même problème actif sous le
  même code — « le consigner deux fois ferait compter cette personne deux fois dans une cohorte ».
  La règle est juste ; c'est le scénario qui était fautif. Il résout désormais la ligne existante
  avant de la reconsigner, et vérifie la présence d'une ligne **active** — se contenter du libellé
  aurait laissé l'essai passer alors que rien n'avait été consigné.

---

## AD-68 — Une bibliothèque qui s'assigne à l'instance rend le code qui l'appelle inéprouvable

**Statut** : accepté · **Date** : 2026-09-01

### Contexte

`ServiceAppels` construisait sa salle média lui-même : `new Room({ adaptiveStream: true, dynacast:
true })`. Une ligne, un constructeur — rien qui attire l'œil dans une revue.

Elle rendait pourtant le service entier inéprouvable, et pas pour la raison qu'on suppose. La
bibliothèque du serveur média **assigne ses méthodes à l'instance** plutôt qu'au prototype :
`spyOn(Room.prototype, 'connect')` échoue avec « connect() method does not exist », et aucun double
ne peut se substituer à un objet déjà construit. Le procédé habituel — remplacer une méthode de
prototype avant que le code n'instancie — ne s'applique tout simplement pas.

Les décisions concernées ne sont pas secondaires. Ce sont celles qui distinguent un appel réussi
d'un appel raté :

- une caméra absente ne doit pas emporter l'appel audio — un ordinateur de bureau sans webcam est
  le cas ordinaire, et l'échec laissait la personne sans aucun moyen de parler à son équipe ;
- une entrée en salle ratée doit **refermer** l'appel côté serveur, sinon le correspondant voit une
  invitation sonner dans le vide puis un appel ni terminé ni manqué ;
- celui qui rejoint **sort**, celui qui a ouvert **annule** — deux issues différentes, et les
  confondre donne à un appel qui n'a jamais eu lieu une durée nulle indiscernable d'une
  conversation très brève ;
- quatre causes d'échec appellent quatre gestes différents ; un message unique envoie vérifier un
  microphone alors que le serveur média est injoignable.

Aucune n'était vérifiable autrement qu'avec deux vrais navigateurs et un serveur média — c'est-à-dire
par le seul scénario `media-de-bout-en-bout`, qui coûte plusieurs minutes et ne s'exécute pas à
chaque modification. En pratique, ces règles n'étaient donc **jamais** vérifiées pendant qu'on les
écrivait.

### Décision

Introduire `FABRIQUE_DE_SALLE`, jeton d'injection dont la valeur par défaut est exactement ce que
le service faisait auparavant. **Le comportement en production ne change pas.** Ce qui change est
qu'il existe désormais un endroit où la remplacer.

Le double d'essai n'imite pas la bibliothèque : il porte les **trois gestes dont le service tire une
décision** — se connecter, publier le micro, publier la caméra — plus la table des écouteurs, qui
permet de déclencher l'arrivée et le départ d'une piste. Reproduire davantage donnerait l'illusion
d'éprouver le serveur média ; c'est le scénario sur pile réelle qui s'en charge, et lui seul peut le
faire.

La valeur par défaut est elle-même éprouvée — un essai vérifie qu'elle construit bien une salle.
Sans cela, la seule ligne qui parle réellement au serveur média resterait le point non couvert d'un
fichier écrit pour rendre le reste couvrable.

### Conséquences

**Vingt-cinq essais** portent désormais sur ce service, là où il n'y en avait aucun. La couverture
de l'interface passe de 92,4 % à 94,1 % de lignes et de 90,5 % à 92,4 % de fonctions ; la part de
fichiers de logique instrumentés passe de 32 % à 35,3 %, et le cliquet suit.

**La porte a refusé ce changement deux fois**, et les deux refus étaient justes. Au premier, le
dénominateur avait grandi — `fabrique-de-salle.ts` est un fichier de logique de plus — sans que le
numérateur suive. Au second, les fonctions tombaient à 84,85 % : les écouteurs d'événements étaient
*enregistrés* par les essais et jamais *déclenchés*. C'est précisément le genre d'essai qui verdit
un rapport sans rien détecter, et la porte l'a vu.

**Ce que cette décision ne prétend pas.** Elle n'éprouve pas la traversée réseau, ni la négociation
ICE, ni le repli TCP — rien de ce qui a occupé le déploiement. « Appel en cours » s'affiche dès que
la signalisation aboutit, c'est-à-dire avant qu'un seul paquet média ait circulé, et seul un
scénario à deux navigateurs vérifiant qu'une piste est **reçue** peut l'établir. Les essais ajoutés
ici couvrent ce que le service décide ; ils ne couvrent pas ce que le réseau fait.

**Règle générale.** Une dépendance qui ne se laisse pas substituer après construction doit être
injectée, non instanciée. La difficulté à écrire un essai est ici le symptôme utile : elle
signalait une dépendance codée en dur au cœur d'un service, ce que la règle de dépendance du projet
interdit par ailleurs.

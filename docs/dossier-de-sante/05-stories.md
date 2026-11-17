# Dossier de santé — récits utilisateur

Chaque récit porte ses **critères d'acceptation exécutables** : ce sont eux qui deviennent des essais,
et un critère qu'aucun essai ne peut vérifier est réécrit jusqu'à ce qu'il le puisse.

Les contraintes transverses — accessibilité SGQRI 008 3.0 / WCAG 2.2 AA sans violation, absence de
superposition aux quatre largeurs de référence, cloisonnement par établissement — **s'appliquent à
tous les récits** et ne sont pas répétées dans chacun.

---

## Lot L1 — Problèmes de santé et allergies

### R-01 · Consigner un problème de santé

> **En tant qu'**infirmière du télésuivi
> **je veux** consigner un problème de santé au dossier d'une usagère
> **afin que** l'équipe sache de quoi elle souffre sans avoir à le lui redemander.

**Critères d'acceptation**

1. Le libellé, la date de constatation et l'auteur sont obligatoires ; l'auteur est celui de la
   session, jamais un champ du formulaire.
2. Le codage (système + code) est facultatif ; s'il est fourni, les deux le sont ensemble.
3. Une date de constatation postérieure à maintenant est refusée, avec un message qui dit quoi
   corriger.
4. Un second problème **actif portant le même code** est refusé ; deux problèmes de même libellé sans
   code sont acceptés.
5. Le problème apparaît immédiatement dans le volet « Problèmes », en tête, marqué *actif*.
6. Le pilotage clinique ne voit pas le bouton de saisie et l'adresse directe lui est refusée.

### R-02 · Résoudre un problème, corriger une erreur

> **En tant qu'**infirmière
> **je veux** marquer un problème comme résolu, ou signaler que je l'ai consigné par erreur
> **afin que** la liste reflète la situation sans jamais perdre ce qui a été écrit.

1. Résoudre exige une date de résolution ; une date antérieure à la constatation est refusée.
2. Un problème résolu quitte la liste active et rejoint la section repliée « Résolus », avec ses deux dates.
3. Marquer erroné exige un motif ; le problème demeure visible, barré, avec son motif et son auteur.
4. Aucune suppression n'existe — ni à l'écran, ni dans l'API.

### R-03 · Consigner une allergie et sa criticité

> **En tant qu'**infirmière
> **je veux** consigner une allergie avec sa criticité et la réaction observée
> **afin que** personne n'administre à cette personne ce qui pourrait la tuer.

1. Substance, catégorie et criticité sont obligatoires.
2. Une criticité **potentiellement fatale** sans description de la réaction est refusée.
3. La criticité est affichée par un **libellé** ; la couleur ne la porte jamais seule.
4. Les allergies sont triées par criticité décroissante, la plus grave en premier.
5. Le contraste du libellé est ≥ 4,5:1 sur sa pastille, thème clair **et** thème sombre.

### R-04 · Distinguer « aucune allergie connue » de « non documenté »

> **En tant qu'**infirmière
> **je veux** pouvoir déclarer qu'il n'y a aucune allergie connue
> **afin que** mes collègues ne perdent pas de temps à redemander ce qui a déjà été demandé.

1. Trois états sont possibles : *non documenté*, *aucune allergie connue*, *documenté*.
2. Un dossier neuf est *non documenté* et l'affiche explicitement — pas une liste vide muette.
3. Déclarer « aucune allergie connue » consigne un auteur et une date.
4. Consigner une allergie fait passer l'état à *documenté* sans geste supplémentaire.

---

## Lot L2 — Médication

### R-05 · Consigner un médicament

> **En tant qu'**infirmière
> **je veux** consigner ce que prend l'usagère, avec la posologie et l'origine de l'information
> **afin de** savoir ce qui est prescrit et ce qui est seulement déclaré.

1. L'autocomplétion propose les produits du répertoire à partir de trois caractères.
2. Un produit absent du répertoire se saisit librement ; la dénomination saisie est conservée.
3. La source est obligatoire : *prescription*, *déclaration de l'usager* ou *relevé de pharmacie*.
4. Le prescripteur est exigé lorsque la source est *prescription*, et refusé autrement.
5. Une seconde ligne **active** pour le même produit est refusée, avec le message nommant la ligne
   existante.
6. L'autocomplétion est utilisable **entièrement au clavier** ; les résultats sont annoncés par une
   région *live*.

### R-06 · Refuser un médicament auquel la personne est allergique

> **En tant qu'**infirmière
> **je veux** être arrêtée si je consigne un produit auquel l'usagère est allergique
> **afin de** ne pas transcrire une erreur qui viendrait d'ailleurs.

1. Le rapprochement se fait sur la substance des allergies de catégorie *médicament*.
2. Le refus nomme l'allergie en cause et sa criticité.
3. Une **dérogation motivée** permet de passer outre ; le motif est obligatoire et conservé sur la ligne.
4. Une ligne dérogée est signalée comme telle dans le volet et dans la chronologie.

### R-07 · Arrêter un traitement

> **En tant qu'**infirmière
> **je veux** arrêter une ligne de médication en disant pourquoi
> **afin qu'**on puisse relier un arrêt à ce qui a suivi.

1. L'arrêt exige une date de fin et un motif.
2. Une date de fin antérieure au début est refusée.
3. La ligne rejoint la section repliée « Arrêtés », avec son motif.
4. Une ligne arrêtée ne se réactive pas ; reprendre le traitement crée une nouvelle ligne.

---

## Lot L3 — Consultations

### R-08 · Consigner une consultation

> **En tant qu'**infirmière
> **je veux** consigner une consultation avec son motif et les signes vitaux relevés
> **afin que** la liste des consultations raconte le suivi et non seulement les appels.

1. Type, motif, date de réalisation et auteur sont obligatoires.
2. Une date future est refusée ; une date antérieure de plus de 90 jours à la saisie est refusée.
3. La température porte **valeur, unité et voie** ; l'enregistrer sans voie est refusé.
4. Le référentiel appliqué, s'il y en a un, est consigné **avec sa version**.
5. Une consultation non close apparaît comme *en cours*, visiblement distincte des consultations closes.

### R-09 · Clore une consultation et figer son contexte

> **En tant qu'**infirmière
> **je veux** conclure une consultation
> **afin qu'**on sache, six mois plus tard, ce qui était su au moment de la décision.

1. Clore exige un constat, un niveau d'urgence retenu et une suite décidée.
2. À la clôture, les problèmes actifs et la médication active sont **copiés** dans la consultation.
3. Résoudre un problème ensuite ne modifie pas la consultation close.
4. Une consultation close ne se modifie plus ; l'API refuse toute écriture.

### R-10 · Rectifier une consultation

> **En tant qu'**infirmière
> **je veux** corriger une consultation close
> **afin de** rectifier une erreur sans effacer ce que j'avais écrit.

1. La rectification crée une **nouvelle** consultation qui désigne celle qu'elle corrige.
2. La consultation rectifiée reste visible, marquée comme telle, avec un lien vers sa rectification.
3. Une consultation ne peut être rectifiée qu'une fois ; rectifier la rectification est le chemin normal.

---

## Lot L4 — Chronologie

### R-11 · Lire l'histoire du dossier dans l'ordre

> **En tant que** médecin qui prend le dossier en cours de route
> **je veux** une seule liste datée de tout ce qui est arrivé
> **afin de** comprendre la situation sans ouvrir cinq écrans.

1. La chronologie rassemble problèmes, allergies, consultations, médication, mesures, alertes et
   synthèses d'aide à l'interprétation.
2. L'ordre est celui de la **survenue clinique**, non de la saisie.
3. Chaque entrée porte son auteur, sa date clinique **et** sa date de saisie quand elles diffèrent.
4. Les filtres par type se cumulent et se lèvent ; l'état filtré est annoncé aux technologies d'assistance.
5. Aucune donnée n'apparaît dans la chronologie qui n'apparaisse pas dans son volet d'origine.

---

## Lot L5 — Aide à l'interprétation contextualisée

### R-12 · Lire les données à la lumière du dossier

> **En tant qu'**infirmière
> **je veux** que l'aide à l'interprétation connaisse les problèmes et les médicaments de la personne
> **afin que** sa lecture ne soit pas celle d'un dossier anonyme.

1. Les problèmes actifs, les allergies et la médication active entrent dans les données transmises.
2. Le texte transmis ne contient **toujours** aucun nom, aucun NAM, aucune date de naissance,
   aucun identifiant technique — vérifié sur le résumé complet, dossier de santé compris.
3. Un dossier de santé vide ne bloque pas la lecture : elle se produit avec ce qui existe.
4. La synthèse cite le dossier dans ses appuis lorsqu'elle s'en sert.

---

## Lot L6 — Espace de l'usager

### R-13 · Voir sa propre santé

> **En tant qu'**usagère suivie
> **je veux** consulter mes problèmes, mes allergies et mes médicaments sur mon téléphone
> **afin de** pouvoir les montrer à l'urgence sans chercher mes papiers.

1. L'écran est en **lecture seule** ; aucune saisie n'est offerte, aucune adresse d'écriture ne répond.
2. Les allergies apparaissent en premier, avec leur criticité en toutes lettres.
3. Les cibles interactives font au moins 44 px.
4. Un proche aidant **consenti à la consultation** voit la même chose ; sans consentement, il ne voit rien.
5. L'écran fonctionne hors ligne sur la dernière version reçue, et **dit** qu'il est hors ligne.

---

## Lot L8 — Messagerie à part, et avis d'arrivée

### R-15 · Savoir qu'on m'a écrit, depuis n'importe quel écran

> **En tant que** personne inscrite à la plateforme — soignante, usagère ou proche aidant
> **je veux** être avertie qu'un message m'attend, et y aller d'un geste
> **afin de** ne pas laisser une réponse dormir parce que je n'ai pas pensé à ouvrir le bon dossier.

1. Un **indicateur permanent** dans l'en-tête porte le compte de messages non lus, **écrit** et non
   seulement coloré, et il est annoncé aux technologies d'assistance dès qu'il change.
2. À l'arrivée d'un message, un **avis** paraît sur l'écran courant, quel qu'il soit. Il porte un
   **lien** qui conduit au fil — non un simple libellé.
3. Le **premier relevé n'annonce rien** : seuls les messages arrivés depuis le relevé précédent sont
   annoncés.
4. L'avis s'efface de lui-même ; il ne recouvre jamais une commande de la page.
5. Sur l'application mobile, l'onglet *Messages* est pastillé et une bannière tactile — au moins
   44 px — conduit au fil.

### R-16 · Voir tous mes fils au même endroit

> **En tant qu'**infirmière suivant une trentaine de personnes
> **je veux** un écran qui rassemble mes conversations
> **afin de** voir ce qui attend sans ouvrir trente dossiers.

1. Les fils sont classés par **dernier message**, ceux qui portent du non-lu d'abord.
2. Chaque fil porte le **nom** de la personne, jamais son identifiant technique, et un aperçu du
   dernier message coupé **sur un mot entier**.
3. L'appel se compose depuis ce même écran.
4. Le filtrage par titre est fait dans le cas d'utilisation : l'usagère ne voit que son fil, le
   proche aidant ceux que le consentement lui ouvre, l'équipe ceux de son établissement.
5. Le magasinier, l'administration des comptes et l'extraction **n'ont pas** de messagerie : la
   navigation ne l'offre pas, et l'adresse directe ne l'ouvre pas.
6. Zéro violation axe-core, liste affichée comme fil ouvert.

---

## Lot L7 — Vérification

### R-14 · Ne jamais voir le dossier d'un autre établissement

> **En tant que** responsable de la protection des renseignements
> **je veux** que le cloisonnement soit vérifié par la construction
> **afin de** ne pas dépendre d'une relecture.

1. Chaque nouvelle adresse figure dans le balayage inter-locataires : lecture croisée, écriture
   croisée, lecture par identifiant connu.
2. Une lecture croisée rend **404**, jamais 403 — l'existence d'un dossier chez le voisin n'est pas
   une information à divulguer.
3. Chaque nouvel écran figure dans le balayage des habilitations des cinq profils.
4. La construction échoue si la couverture agrégée descend sous 90 % de lignes.

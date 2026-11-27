# Le film de démonstration, commenté et sous-titré

> **Depuis ADR-0147 (2026-11-27), ce film n'est plus celui de la vitrine.** La vitrine montre les vidéos muettes des
> exigences fonctionnelles, enregistrées par leur campagne d'essais à vitesse réelle, sans texte dans l'image
> (`telesoin-ui/e2e/videos-des-exigences/README.md`). Le film commenté reste un support de présentation sur la pile :
> son ralenti (`slowMo`) est retiré, et son montage écrit dans `e2e/resultats/film-commente/`, hors du dépôt.

**VINA TÉLÉSOIN** · complément à la [feuille de route](04-roadmap.md)

---

## Ce que le film est, et ce qu'il n'est pas

Ce n'est pas une capture d'écran animée. **Le film est la sortie vidéo des essais de bout en bout
exécutés sur la pile complète** — le vrai serveur, la vraie base, le vrai serveur média. Chaque geste
qu'on y voit est réellement accompli, et chaque écran affiché est vérifié :

- si une saisie est refusée, le segment échoue et le film n'est pas produit ;
- si un écran apparaît pour un profil qui n'y a pas droit, le segment échoue ;
- si le média ne circule pas réellement entre deux navigateurs, le segment échoue.

Un film de démonstration qui continuerait de passer alors que le produit a régressé ne démontrerait
rien du tout. Celui-ci ne le peut pas.

---

## Les huit segments

| # | Segment | Ce qu'il démontre |
|---|---|---|
| 1 | Profils | Ce que chacun des huit profils peut ouvrir — et ce qu'il ne peut pas |
| 2 | Inscription | Trois voies vers une fiche : saisie, dossier clinique, import de fichier |
| 3 | Configuration | Protocoles, questionnaires, rapports, extraction pseudonymisée |
| 4 | Objets connectés | Mise en service d'un appareil, trame réelle du simulateur, alerte qui naît seule |
| 5 | Suivi clinique | File d'alertes, dossier, intervention documentée, fiche remise |
| 6 | Espace de l'usager | Mesure transmise, questionnaire, fiche lue, accès retiré |
| 7 | Communication | Message, **avis d'arrivée qui conduit au fil**, messagerie à part, appel vidéo réel entre deux navigateurs, aucun enregistrement |
| 8 | **Dossier de santé** | Fiche maladie, allergie qui arrête un médicament, consultation qui fige son contexte, aide à l'interprétation relue |

Chaque segment est un fichier d'essai. Il s'enregistre seul, se rejoue seul quand il échoue, et se
remplace sans retourner le reste.

---

## Le commentaire parlé

Chaque étape porte, dans le code du segment, la phrase que la voix prononcera :

```ts
await etape(page, 'Refusé — l’allergie arrête la saisie',
  "La saisie est refusée, et le message nomme l'allergie en cause et sa criticité. Le refus "
  + "vient du serveur, pas de l'écran : un appel direct à l'interface de programmation serait "
  + "arrêté de la même façon.");
```

Trois conséquences de ce choix :

1. **Le commentaire ne peut pas mentir sur ce qui est montré**, puisqu'il vit à côté du geste qu'il
   décrit. Un texte tenu dans un document séparé aurait dérivé au troisième remaniement.
2. **La pause de l'étape est calculée à partir de la longueur du commentaire**, pas fixée à la main :
   une phrase ne peut pas être coupée par l'étape suivante.
3. **La voix est fabriquée au montage, pas pendant l'essai.** La synthèse est lente ; la faire
   tourner au milieu d'un scénario allongerait chaque segment sans rien démontrer.

La voix est celle de la synthèse du système, **en français du Québec**. Ce n'est pas une coquetterie :
le film s'adresse à un établissement québécois, et une voix française de France s'entend comme un
produit importé. Aucun service tiers n'est appelé — aucune phrase du commentaire ne quitte la
machine qui monte le film.

---

## Le sous-titrage, qui n'est pas une option

Dès qu'un film porte de la parole, le **critère 1.2.2 de la WCAG** exige qu'elle soit sous-titrée.
Ajouter une voix sans sous-titres aurait rendu la démonstration **moins accessible qu'elle ne l'était
muette** — exactement l'inverse de ce que le commentaire cherchait à apporter.

Le montage produit donc trois choses au lieu d'une :

| Fichier | Rôle |
|---|---|
| `demonstration.mp4` | Le film, commentaire compris |
| `demonstration.vtt` | Le sous-titrage, aux temps réels des clips prononcés |
| `chapitres.json` | Les chapitres **et la transcription complète** de chaque commentaire |

Le sous-titrage est déclaré `default` : il s'affiche sans qu'on ait à le chercher dans un menu. Et la
transcription figure en toutes lettres sous chaque chapitre de la page du produit — une personne
sourde, une personne qui regarde sans le son dans un bureau partagé, et un moteur de recherche y
trouvent la même chose, ce que le sous-titrage seul ne donne qu'en cours de lecture.

Les temps des sous-titres viennent des **clips réellement prononcés**, mesurés au montage, non d'une
estimation : un sous-titre qui anticipe d'une seconde se remarque autant qu'une faute de frappe.

---

## Fabriquer le film

```bash
docker compose up -d          # la pile complète : serveur, base, serveur média
npm run demonstration:film    # enregistre les huit segments, puis monte et commente
```

> **Les huit segments s'enregistrent en une seule passe.** Playwright vide son répertoire de
> sortie au démarrage de chaque exécution : relancer un segment isolé efface les sept autres, et le
> montage assemble alors un film amputé sans rien signaler. Un segment qui échoue se corrige, puis
> **tout** se réenregistre. C'est aussi pourquoi il vaut mieux ne rien lancer d'autre pendant
> l'enregistrement — la suite simulée occupe le port du serveur de développement, et l'une des deux
> exécutions s'arrêtera sur ce conflit.

Le montage **refuse de produire un film amputé**. Si un segment est commenté dans le journal mais
que sa vidéo manque, il s'arrête en nommant le segment, au lieu d'assembler les sept autres et
d'annoncer une réussite. Le défaut s'est produit : une vidéo de segment absente avait donné un film
de soixante-dix-sept chapitres au lieu de quatre-vingt-quatre, plus court de près de deux minutes,
et rien ne le disait — un film incomplet ne se distingue d'un film complet que si l'on compte les
chapitres, ce que personne ne fait.

Le montage signale ce qu'il ne peut pas corriger seul :

- un commentaire plus long que l'intervalle disponible **déborde sur l'étape suivante** — le
  message dit lequel, et la réponse est d'allonger la pause dans le segment, jamais de raccourcir
  le texte ;
- si la synthèse vocale est indisponible, **le film est produit muet** plutôt que pas du tout, et
  le montage le dit.

La voix se change par `TELESOIN_VOIX` si la machine de montage n'a pas la voix québécoise installée.

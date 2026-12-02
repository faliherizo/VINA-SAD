# ADR-0186 — Seuil de durée par type d'absence : la continuité propose le transfert temporaire ou la réaffectation

- **Statut** : Accepté (2026-12-02); **réalisé** par US-584 (2026-12-02), à vérifier à la passe finale.
- **Date** : 2026-12-02
- **Exigences** : Devis 2.7 (continuité lors d'une absence, sans perte des tâches en cours), 5.5 (réassigner une
  intervention avec traçabilité), 5.11 (interventions touchées, historique), 5.12 (transfert en bloc d'une charge de
  cas sans perte des tâches, rendez-vous, plans et suivis); DYN-03 (paramétrage sans développement)
- **S'appuie sur** : ADR-0033 (horaires et absences, référentiel `type-d-absence`), ADR-0044 (continuité :
  remplacements, suspensions, transferts de charge), ADR-0058 (plans et suivis dans un transfert), ADR-0004
  (attributs sémantiques des référentiels)
- **Intention reprise** : réponses d'Urgences-santé à l'appel d'offres 26-015-DO, addenda 7 **Q7** et addenda 8
  **M-12** (« absences de moyen ou long terme → remplacement long terme, sauf période en cours; seuil par code
  d'absence »), et leur réalisation dans VINA Urgences-Santé (`~/project/urgences-sante`, story AD-02 :
  `AbsencesEffectifs.estLongTerme`, `seuilJoursLongTerme` par code, période en cours exclue). La règle de décision est
  reprise; le modèle (quarts, places, remplacement long terme) est transposé à celui du SAD (charge de cas,
  interventions, transfert et réaffectation).

## Contexte et problème

La continuité (ADR-0044) offre deux gestes devant une absence : **remplacer** l'intervenant intervention par
intervention (5.5), ou **transférer** toute sa charge (5.12) — sans terme. Rien ne dit lequel convient : pour une
journée de maladie, transférer toute une charge de cas — tâches, demandes, plans, suivis — pour la rendre le
lendemain est disproportionné; pour trois semaines de vacances, réaffecter chaque visite une à une occupe le pilotage
tous les jours et ne garantit rien des tâches et des suivis. Un organisme de santé québécois (Urgences-santé, Q7) a
demandé qu'un **seuil configurable par type d'absence** décide du processus, la période en cours restant traitée au
cas par cas. Le transfert existant, sans terme, ne convient pas non plus à une absence : il faut un transfert
**temporaire**, borné à la période, que l'on rend au retour.

## Options envisagées

1. **Seuil unique de l'établissement** (paramètre du module). Écartée : Q7 et M-12 le veulent **par type**; des
   vacances et une maladie n'appellent pas la même décision.
2. **Paramètre daté par type, dans une table propre.** Écartée : le type d'absence est déjà une liste administrée de
   l'établissement (référentiel), dont le schéma d'attributs est déclaré par le code (ADR-0004); une seconde table
   dupliquerait la liste et son administration.
3. **Attribut du référentiel `type-d-absence`** (retenue) : `seuilDeTransfertJours`, entier de 1 à 365, cinq jours par
   défaut, réglé à l'écran Référentiels sans livraison — le même mécanisme que le rang de gravité d'une allergie ou le
   caractère direct d'un mode d'intervention.
4. **Agir automatiquement** au-delà du seuil (transférer à la déclaration). Écartée : la réponse Q7 parle de
   processus, non d'automatisme; qui reçoit la charge est une décision clinique. La plateforme **propose**, le
   pilotage confirme.

## Décision

1. **Le seuil** est l'attribut `seuilDeTransfertJours` du type d'absence (`ChampDeConfiguration.entier`, 1 à 365,
   défaut 5); Liquibase 230 le pose sur les valeurs déjà semées. Une valeur qui ne le porte pas vaut le défaut
   (`SeuilDeTransfertTemporaire.selon`).
2. **La proposition** (`PropositionDeContinuite.pour`, domaine pur) : la durée de l'absence, premier et dernier jour
   compris au calendrier de l'établissement, **au-delà** du seuil → **transfert temporaire** de la charge pour la
   période; **jusqu'au** seuil → **réaffectation à l'occurrence**. Le **jour en cours** reste toujours à l'occurrence
   (la « période en cours » de M-12 : ses visites sont en route ou attendues dans l'heure); une absence terminée ne
   se propose plus. La durée se juge sur toute l'absence, jours passés compris.
3. **Lecture** : `GET /api/planification/intervenants/{intervenant}/propositions-de-continuite` — les absences actives
   en cours ou à venir d'ici un trimestre, chacune avec sa voie; journalisée (`PROPOSER_LA_CONTINUITE`), réservée à la
   permission de la continuité (`planification.continuite.gerer`, portée d'équipe), sans rien écrire.
4. **Transfert temporaire** : le transfert (ADR-0044) reçoit un dernier jour facultatif (`jusquAu`); il ne déplace que
   les occurrences jusqu'à ce jour, et le reste de la charge (tâches, demandes, plans, suivis) comme un transfert en
   bloc. **Retour** : `POST /api/planification/transferts/{transfert}/retour` (`RENDRE_UNE_CHARGE`) est un transfert
   inverse, à compter d'aujourd'hui, restreint aux éléments **d'un autre module** que le transfert temporaire a fait
   passer et que l'intervenant qui les a reçus porte encore — ni sa propre charge, ni ce qui a été fait entre-temps.
   Les occurrences de la période restent à qui les a reçues : un intervenant retiré d'une occurrence n'y revient pas
   (US-420), et celles d'après la période ne lui ont jamais été retirées. Un transfert temporaire se rend **une fois**
   (contrainte unique `retour_de`, refus « déjà rendu »).
5. **Écran** : à `/continuite`, l'intervenant choisi (ou nommé par `?intervenant=`, lien « Remplacer … » du panneau
   des absences) montre ses absences et la voie proposée; « Préparer le transfert temporaire » remplit le formulaire
   (qui part, à compter du, jusqu'au) et met le focus sur qui reçoit; « Lister les interventions » affiche celles de
   la période à réaffecter. La liste des transferts dit « temporaire », « rendu », « retour », et offre « Rendre la
   charge » dans le flux.

## Conséquences

- 2.7, 5.5 et 5.12 se renforcent : le processus suit la durée de l'absence et son type, réglable par l'établissement;
  rien n'est fait sans confirmation, et chaque geste garde sa trace (transfert, retour, remplacement).
- Le seuil n'est pas daté : une modification vaut pour les propositions suivantes, jamais pour un transfert fait.
  Les propositions ne sont pas conservées : elles se recalculent à la lecture, qui est journalisée.
- Un retour anticipé ne ramène pas les visites restantes de la période à l'intervenant de retour (règle « un retiré
  ne revient pas »); le pilotage les confie à un tiers au besoin. Écart assumé, dit dans l'aide.
- La « période en cours » est le jour civil : le SAD ne publie pas de périodes d'horaire comme Urgences-santé. Une
  période plus large (semaine publiée) demanderait un attribut de plus; non demandé par le Devis.

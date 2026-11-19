# ADR-0029 — Demandes de services : cycle de vie configurable, historique en ajout seul, orientation interne, listes d'attente par service

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **2.1**, **2.2**, **2.3**, **2.4** (côté interne), **2.5** (lot C1); fondations de 2.6 (événements de demande) et 8.x (destinataire partenaire)
- **Questions liées** : QR-27 (conformité au dépôt ou à l'implantation), QR-06 (accès par territoire)

## Contexte et problème

Le Devis exige une file de travail filtrable des demandes « nouvelles, urgentes, incomplètes, assignées,
en attente et échues » (2.1); de « prioriser, assigner, réassigner, suspendre, refuser, fermer et
rouvrir une demande avec motif et traçabilité » (2.2); de « calculer les délais entre la réception,
l'assignation, la première intervention et la prise en charge » (2.3); d'« orienter une demande vers
une équipe ou un partenaire autorisé et suivre son acceptation, son refus, ses commentaires et son
statut » (2.4); de gérer « les listes d'attente par service avec la date d'inscription, la priorité,
les changements de priorité, les délais et l'historique » (2.5).

L'existant : aucun objet « demande ». Réutilisable : le moteur de cycles de vie versionnés (ADR-0011,
DYN-08) appliqué aux seules tâches (`CycleDeVieDesTaches`, Liquibase 048, 067, 070, ADR-0023); la
portée d'équipe (ADR-0007, `PorteeDesEquipes`); les référentiels à attributs (ADR-0004/0006); la
structure SAD du lot A1 (territoires, programmes, services offerts, ADR-0024); le registre des usagers;
le portefeuille de rapports (`PortefeuilleRapport`, `TypeRapport`, AD-26).

## Facteurs de décision

- **Tout dynamique** : états, priorités et provenances administrables sans livraison; aucune liste
  métier nouvelle en dur (`ListesMetierArchitectureTest`, plafond inchangé).
- Traçabilité : chaque geste imputé, horodaté, motivé quand il écarte ou interrompt; historique en
  ajout seul imposé par la base, comme 062, 067 et 073.
- Portée d'équipe sur toute lecture et tout geste; refus par défaut.
- Délais calculables sans magasin d'agrégats parallèle (AD-26) : un rapport relit les faits.
- Partenaires externes hors lot : prévoir le destinataire sans le construire.
- Ne pas modifier le moteur de cycles de vie, éprouvé et partagé.

## Options envisagées

### A. États de la demande

1. **Brancher le moteur de cycles de vie versionnés sur un nouvel objet `demande`, natures lues par le
   code, cycle par défaut publié en version 1** (retenue).
2. Une énumération d'états et des transitions codées.
3. Étendre le moteur d'une notion d'« état terminal réouvrable ».

### B. Jalons du critère 2.3

1. **Lignes d'historique typées (réception, assignation, transition, première intervention…) portant
   l'instant du fait et celui de l'inscription; les jalons sont le premier de chaque nature** (retenue).
2. Colonnes de jalons sur la demande, mises à jour à chaque geste.
3. Tables d'agrégats de délais tenues à jour.

### C. Orientation (2.4)

1. **Objet `OrientationDeDemande` à destinataire scellé (une équipe aujourd'hui), une seule réponse
   (acceptée, refusée, retirée), commentaires en ajout seul; l'acceptation confie la demande** (retenue).
2. Un simple changement d'équipe de la demande, motivé.
3. Construire dès maintenant le destinataire partenaire.

### D. Listes d'attente (2.5)

1. **Inscription d'une demande sur la liste de son service; priorité courante sur l'inscription,
   historique des priorités en ajout seul; la liste est la requête des inscriptions actives rangées par
   rang de priorité puis ancienneté** (retenue).
2. Une liste tenue à la main, avec des positions numérotées.
3. Une simple catégorie « en liste d'attente » de la file.

## Décision

**A1.** Module `demandes` (requiert `usager`, donc `organisation`), contexte `demande`. `CycleDeVieDesDemandes`
déclare l'objet `demande` au moteur (`ConfigurationCyclesDeVie`) avec six natures : `NOUVELLE`
(initiale), `EN_COURS`, `EN_ATTENTE`, `FERMEE`, `REFUSEE`, `ANNULEE`. Cycle par défaut : Reçue →
Prendre en charge → Prise en charge; Suspendre, Reprendre, Refuser, Fermer, Rouvrir, Annuler, toutes
réservées à la permission `demandes.demandes.traiter`. La demande **retient la version** de son cycle
(FONC-T05); l'établissement compose le sien à l'écran Cycles de vie. Le moteur interdit toute sortie
d'un état terminal : fermer et refuser doivent pouvoir se rouvrir (2.2), leurs natures sont donc
**closes pour la file sans être terminales pour le moteur**; seule `ANNULEE` (saisie en double ou par
erreur) clôt le cycle. Le motif est exigé quand la transition le demande, **et toujours** pour
suspendre, fermer, refuser, annuler et rouvrir — quelle que soit la configuration. La permission de la
transition est vérifiée par le cas d'utilisation (`GererLesDemandes.transiter`), dans la portée
d'équipe. Priorité (`priorite-de-demande`, attributs `rang` et `urgente`) et provenance
(`provenance-de-demande`) sont des référentiels; semences génériques : trois priorités (urgente,
prioritaire, régulière), six provenances (usager ou proche, médecin, centre hospitalier, autre service,
partenaire du réseau, autre).

La demande (`demande_service`) est rattachée à l'usager du registre, au service offert (référentiel du
lot A1), au programme et au territoire (facultatifs; le territoire est repris du rattachement de
l'usager à défaut), à la provenance, à l'**équipe qui la porte** (obligatoire, bornant la portée) et à
un intervenant facultatif, membre de cette équipe. Les catégories de la file (`CategorieDeFile`) sont des
règles calculées (`DemandeDeService.relevDe`), traduites en clauses constantes par le dépôt : nouvelles
(nature `NOUVELLE`), urgentes (attribut de la priorité), incomplètes (éléments manquants notés),
assignées, en attente (nature `EN_ATTENTE`), échues (échéance passée); file paginée, ordonnée en base
par rang de priorité, échéance, réception; un compteur par catégorie dans la même portée.

**B1.** `demande_evenement` : une ligne par geste — `RECEPTION`, `TRANSITION`, `ASSIGNATION`,
`PRIORISATION`, `ECHEANCE`, `COMPLETUDE`, `PREMIERE_INTERVENTION`, `ORIENTATION` —, avec l'état et sa
nature après la ligne, la transition, la valeur avant et après, le motif, l'auteur, `survenue_a`
(l'instant du fait : la réception datée du jour où la demande est parvenue) et `consigne_a` (l'instant
de l'inscription). Jalons (`JalonsDeLaDemande`) : réception, **première** assignation à un intervenant,
**première** intervention déclarée, **première** arrivée dans un état de nature `EN_COURS` (prise en
charge). **La première intervention se déclare à la main** (`POST /api/demandes/{id}/premiere-intervention`,
une fois, entre la réception et maintenant) **tant qu'aucune intervention planifiée ne se rattache à une
demande** : le lien viendra avec l'agenda (lot E) ou les services rendus (lot G), qui pourront alors
inscrire la même ligne. Rapport `delais_des_demandes` (`TypeRapport.DELAIS_DES_DEMANDES`) : pour les
demandes reçues sur la période (et le territoire du portefeuille, s'il en nomme un), par service et par
territoire, trois intervalles depuis la réception, chacun sur les seules demandes qui ont atteint le
jalon — nombre, moyenne, médiane, 75e et 90e percentiles en heures (`StatistiquesDeDelais`, percentiles
interpolés comme `percentile_cont`).

**C1.** `demande_orientation` (destinataire typé `EQUIPE`, colonne `destinataire_equipe`; contrainte
qui n'admet aujourd'hui que ce type) et `demande_orientation_commentaire`. L'équipe qui porte la demande
l'oriente avec un motif; l'équipe destinataire accepte, ou refuse avec motif; l'émettrice peut la retirer
avec motif tant qu'aucune réponse n'est venue. Une seule réponse, inscrite sous condition (`statut =
'PROPOSEE'`) et protégée par déclencheur. L'acceptation confie la demande à l'équipe destinataire,
sans intervenant, et l'historique de la demande le consigne (`ORIENTATION`). Le partenaire autorisé
s'ajoutera comme une autre forme de `Destinataire` (interface scellée), une colonne et une valeur de
contrainte de plus, sans toucher au suivi.

**D1.** `liste_attente_inscription` (demande, service, équipe, priorité courante, date et auteur
d'inscription, sortie unique motivée) et `liste_attente_priorite` (première ligne : la priorité
d'inscription; chaque changement suivant motivé; ajout seul imposé par déclencheur). Une demande ouverte
n'a qu'une inscription active à la fois; sortie de la liste, elle peut y revenir. Délai d'attente :
de l'inscription à la sortie, ou à maintenant.

**Accès** (module `demandes`, refus par défaut, portée d'équipe sur toute lecture et tout geste) :
`demandes.demandes.consulter` et `demandes.demandes.recevoir` (intervenant, pilotage, inscription),
`demandes.demandes.traiter` (intervenant, pilotage; aussi permission par défaut des transitions),
`demandes.orientations.gerer` (intervenant, pilotage), `demandes.listes-d-attente.consulter`
(intervenant, pilotage, inscription), `demandes.listes-d-attente.gerer` (intervenant, pilotage). Une
demande hors portée est « introuvable », non « refusée ». Actes journalisés : réception, consultation,
transition, assignation, priorité et échéance, complétude, première intervention, orientation, réponse,
commentaire, inscription, changement de priorité, sortie — aucun ne fait de son auteur un « intervenant
actif » (travail de coordination). Écrans : `/demandes`, `/demandes/:id`, `/listes-d-attente`.

## Conséquences

- Positives : 2.1, 2.2, 2.3 et 2.5 démontrables; 2.4 démontrable côté interne. Le cycle des demandes
  s'administre à l'écran Cycles de vie comme celui des tâches; priorités et provenances à l'écran
  Référentiels. Export et destruction (ciblée comprise) couvrent les six tables (Liquibase 076),
  éprouvés sur PostgreSQL. Les lignes d'historique sont les événements qu'un adaptateur I-CLSC (2.6)
  pourra transmettre.
- Négatives : la première intervention est déclarative (honnête, mais saisie de plus) jusqu'au lot E/G.
  Les états « fermée » et « refusée » ne sont pas terminaux au sens du moteur : un établissement qui
  composerait un cycle sans « Rouvrir » perdrait la réouverture, ce que l'écran des cycles ne signale
  pas. La file ne filtre pas par territoire (la portée reste l'équipe, QR-06). Les acceptations
  d'orientation n'ont pas de délai suivi. Le statut d'orientation est une énumération : une réponse
  nouvelle (« acceptée sous condition ») demanderait une livraison. L'écriture de la demande et de son
  historique n'est pas atomique avec celle d'une orientation acceptée (réponse inscrite d'abord, sous
  condition; la demande ensuite).
- Option A2 écartée : contredit le mandat « tout dynamique » et ajoute une liste en dur.
- Option A3 écartée : modifier le moteur partagé (tâches, modèles de paramétrage) pour un besoin que
  des natures non terminales couvrent.
- Option B2 écartée : une colonne de jalon s'écrase à la réouverture ou à la réassignation, et ne dit ni
  qui ni pourquoi. Option B3 écartée : magasin parallèle qui contredirait la relecture des faits (AD-26).
- Option C2 écartée : ne suit ni acceptation, ni refus, ni commentaires (2.4). Option C3 écartée :
  hors lot; comptes, provisionnement et mandat des partenaires ne sont pas décidés (8.2, 8.3).
- Option D2 écartée : des positions saisies se contredisent dès deux inscriptions concurrentes. Option
  D3 écartée : ni date d'inscription propre, ni historique des priorités, ni liste par service.

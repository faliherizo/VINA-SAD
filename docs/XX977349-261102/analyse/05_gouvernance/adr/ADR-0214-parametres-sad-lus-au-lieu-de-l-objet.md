# ADR-0214 — Paramètres SAD lus au lieu de l'objet qu'ils règlent

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-613 (paramètres SAD réglables par territoire et unité), écart de la revue finale, critère 1.3
- **S'appuie sur** : ADR-0024 (structure organisationnelle et paramètres par lieu), ADR-0005 (catalogue de modules
  auto-déclaré), ADR-0050 (paquet de tournée), ADR-0108 (libellés par clé)
- **Migration** : aucune — le stockage `parametre_localise` (Liquibase 071) est inchangé

## Contexte et problème

ADR-0024 a posé le mécanisme : un module déclare ses paramètres « localisables »
(`DescripteurDeModule.localisables(...)`), l'administration les surcharge par territoire ou par unité
(`/parametres-locaux`, `PUT /api/organisation/parametres-locaux/{module}/{cle}`), et `ParametresLocaux` résout
unité → territoire → établissement → défaut. Quatre paramètres l'étaient. Les paramètres propres au soutien à
domicile restaient lus à l'échelle de l'établissement seul, alors que le devis (1.3) demande des paramètres distincts
selon les territoires ou unités :

| Paramètre | Module | Lecteur |
|---|---|---|
| délais cibles de prise en charge (`delaiPriseEnCharge<Niveau>Minutes`) | telesurveillance | file des alertes |
| tolérance d'écart de route (`toleranceEcartRouteMinutes`) | planification | route exécutée |
| sévérité de chaque nature de conflit (`severiteConflit<Nature>`) | planification | contrôle des assignations |
| seuil de note tardive (`seuilNoteTardiveHeures`) | dossier-sante | notes au dossier, documentation |
| durée hors ligne du paquet de tournée (`tourneeConservationHeures`) | terrain | téléchargement de la tournée |

Deux questions : comment rendre ces paramètres localisables sans toucher au mécanisme pour chacun, et à quel lieu
chaque lecteur résout sa valeur.

## Options considérées

### Q1. Extension

1. **Une table de correspondance paramètre → lieu dans `ParametresLocaux`** : un `switch` par paramètre. Chaque
   nouveau paramètre modifie le domaine (contraire à l'ouverture-fermeture).
2. **Inscription par le module, lecture par un port « en vigueur au lieu »** : chaque module inscrit ses paramètres
   par `.localisables(...)` dans son descripteur; chaque lecteur reçoit un port étroit qui prend le contexte et
   l'objet réglé (`RegleDesConflitsEnVigueur`, `ToleranceDEcartDeRoute`, `ReglesDeLaTourneeEnVigueur`,
   `SeuilDeNoteTardive.seuil(contexte, usager)`, `DelaisDePriseEnCharge.parUsager(...)`).

### Q2. Lieu de résolution

A. **Le lieu de la personne connectée** : simple, mais faux — une coordonnatrice qui contrôle l'équipe d'une autre
   unité appliquerait ses propres règles.
B. **Le lieu de l'objet réglé** : l'équipe (son point de service, donc son unité et son territoire), l'intervenante
   (son port d'attache), l'usager (son territoire de rattachement).

## Décision

**Q1 : option 2.** Les modules inscrivent leurs paramètres (`ConfigurationModules` : planification, terrain,
telesurveillance, dossier-sante). Un service d'application unique, `A/usager/ParametresAuLieu`, trouve le lieu d'un
objet et lit la configuration en vigueur à ce lieu par `ParametresDesLieux.enVigueur(etablissement, module, lieu)`.
Les lecteurs existants gardent leur lecture à l'établissement (`partout(...)`) pour les montages qui n'ont pas de
lieu; la production branche `desLieux(parametresAuLieu)`.

**Q2 : option B.**

| Objet | Lieu | Lecteur |
|---|---|---|
| équipe | unité du point de service de l'équipe, puis son territoire | sévérité des conflits (par occurrence placée), tolérance de route (par plan de l'équipe) |
| intervenante | unité de son port d'attache | durée hors ligne du paquet de tournée |
| usager | territoire de rattachement | seuil de note tardive, délais de prise en charge (lus par page d'alertes, une seule lecture des rattachements) |

Un objet sans lieu connu (équipe sans point de service, intervenante sans port d'attache, usager non rattaché) lit
la valeur de l'établissement.

L'écran `/parametres-locaux` nomme désormais chaque paramètre par son libellé traduit (`parametre.<cle>.libelle`,
`GererLesParametresLocaux.nommePar`) et propose une liste fermée pour un paramètre à choix (sévérité : avertissement
ou blocage). L'OpenAPI décrit les opérations et leurs refus (403, 404, 422).

## Conséquences

- Cinq paramètres de plus se règlent par territoire et par unité, sans migration ni changement du domaine.
- Un nouveau paramètre localisable s'ajoute par une inscription dans son module et, si son lecteur n'a pas encore de
  lieu, par une méthode `desLieux(...)` — rien d'autre ne change.
- Les méthodes de `ParametresAuLieu` qui prennent un contexte sont exemptées, motif à l'appui, des essais
  d'architecture de journalisation des lectures et de lecture seule des archives : elles ne lisent qu'un rattachement
  et une configuration, jamais le dossier.
- **Limite connue** : l'usager n'a qu'un territoire. Une surcharge **par unité** d'un paramètre lu à l'usager (seuil
  de note tardive, délais de prise en charge) est acceptée par l'écran mais ne s'applique pas; seule la surcharge par
  territoire compte. Rattacher l'usager à une unité relèverait d'une autre décision.
- La portabilité multi-SGBD (ADR-0213) n'est pas touchée : aucune requête nouvelle.

## Preuves

Essais unitaires `ParametresAuLieuTest`, `LecteursDesParametresParLieuTest`, `GererLesParametresLocauxTest`;
BDD US-613 CE-01 à CE-08 (`parametres-sad-par-lieu.feature`); intégration PostgreSQL
`SocleOrganisationnelSurPostgresTest.parametresSadParLieu` (libellés et choix servis, surcharge par territoire et par
unité, choix invalide refusé, durée hors ligne de 8 h au port d'attache surchargé contre 24 h ailleurs);
`ConfigurationModulesTest.localisables`; Karma `parametres-locaux.spec.ts`.

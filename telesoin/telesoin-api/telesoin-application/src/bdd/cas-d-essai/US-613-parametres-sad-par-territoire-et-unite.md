# Cas d'essai — US-613 : les paramètres SAD réglables par territoire et par unité (application)

- **Exigence** : Devis 1.3 — « La SOLUTION permet la configuration de paramètres distincts selon les territoires ou
  unités administratives autorisées. » Revue finale du 2026-12-10, critère 1.3 : seuls quatre paramètres se
  réglaient par lieu (charge de cas cible, trois règles de travail). ADR-0214, après ADR-0024 (unité → territoire →
  établissement → défaut).
- **Objets essayés** : `ParametresAuLieu` (où se lit un paramètre : l'équipe → son unité, l'intervenant → son port
  d'attache, l'usager → son territoire de résidence); les lecteurs par lieu des cinq paramètres :
  `RegleDesConflitsDeLEtablissement.desLieux` (gravité des conflits, au lieu de l'équipe de l'occurrence),
  `SuivreLaRouteExecutee.toleranceDesLieux` (tolérance d'écart de route, au lieu de l'équipe du plan),
  `SeuilDeNoteTardive.desLieux` (seuil de note tardive, au territoire de l'usager),
  `DelaisDePriseEnCharge.desLieux` (délais cibles de prise en charge, au territoire de l'usager),
  `ReglesDeLaTourneeDeLEtablissement.desLieux` (durée hors ligne du paquet de tournée, au port d'attache de
  l'intervenante); `GererLesParametresLocaux` (l'écran « Paramètres par territoire »).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/organisation/parametres-sad-par-lieu.feature`.
- **Doubles** : `SocleOrganisationnelEnMemoire` (ports d'attache, surcharges, rattachements), `DepotsEnMemoire
  .Organisation`, `ParametresDEssai`; le dépôt des surcharges est rejoué sur PostgreSQL par
  `SocleOrganisationnelSurPostgresTest`.
- **Structure de l'essai** : territoire GASPE (unités CLSC-PAB et CLSC-GAS) et territoire BAS (sans surcharge);
  l'équipe « Nuit » relève de CLSC-PAB, l'équipe « Jour » de CLSC-GAS; inf.a a CLSC-PAB pour port d'attache, inf.b
  n'en a pas; l'usager U1 réside en GASPE, l'usager U2 en BAS, l'usager U3 n'est rattaché à aucun territoire.
- **Autres preuves** : `ParametresAuLieuTest`, `ParametresDesLieuxTest`, `LecteursDesParametresParLieuTest`,
  `ConfigurationModulesTest` › localisables, `GererLesParametresLocauxTest` › libellés, Karma
  `parametres-locaux.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement : chevauchement en avertissement; CLSC-PAB le règle en blocage | La planification contrôle une occurrence de l'équipe « Nuit », puis de l'équipe « Jour » | « Nuit » : blocage; « Jour » : avertissement (valeur de l'établissement) | 1.3 : la gravité d'un conflit se lit à l'unité de l'équipe de l'occurrence |
| CE-02 | Établissement : tolérance d'écart de route 15 min; territoire GASPE : 30 min; CLSC-GAS : 5 min | On lit la tolérance de la route de « Nuit » puis de « Jour » | « Nuit » : 30 min (territoire, l'unité n'ayant rien fixé); « Jour » : 5 min (unité) | ADR-0024 : unité, puis territoire, puis établissement |
| CE-03 | Établissement : note tardive après 1 440 min; GASPE : 240 min | On lit le seuil pour U1, U2, U3 | U1 : 240 min; U2 et U3 : 1 440 min | Le seuil de note tardive se lit au territoire de résidence de l'usager; sans territoire, l'établissement |
| CE-04 | Défaut : alerte critique à prendre en charge en 60 min; GASPE : 30 min | On lit les délais de U1 et U2, d'un coup | U1 : critique 30 min; U2 : critique 60 min (défaut du module); les autres niveaux gardent leur défaut | Les délais cibles se lisent au territoire de l'usager, en une seule lecture pour une page d'alertes |
| CE-05 | Établissement : conservation du paquet 24 h; CLSC-PAB : 8 h | inf.a puis inf.b téléchargent leur tournée | inf.a : 8 h; inf.b (sans port d'attache) : 24 h | La durée hors ligne se lit au port d'attache de l'intervenante |
| CE-06 | CLSC-PAB a fixé la note tardive à 120 min à partir d'aujourd'hui, puis revient à la valeur héritée | On lit le seuil de U1 | 240 min (valeur de GASPE) | Revenir à la valeur héritée rend la main au niveau suivant (ADR-0024) — et une unité ne surcharge pas un paramètre lu au territoire de l'usager |
| CE-07 | Rien n'est fixé | L'administration ouvre « Paramètres par territoire » | Les cinq paramètres y figurent, chacun nommé par son libellé, avec ses choix pour la gravité d'un conflit | 1.3 : l'écran existant expose les nouveaux paramètres sans changement de forme |
| CE-08 | Rien n'est fixé | L'administration fixe « jours suivants de la tournée » pour GASPE | Refus « vaut pour tout l'établissement » | Seuls les paramètres déclarés localisables se règlent par lieu |

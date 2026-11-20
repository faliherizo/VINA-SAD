# Cas d'essai — US-421 (lot D2) : consignation par champ d'exercice, addenda, notes tardives, corrections motivées (application)

- **Exigences** : Devis 4.1 (documenter selon son rôle et son champ d'exercice), 4.6 (notes tardives,
  addendas et corrections sans masquer l'original), 4.7 (correction associée à son auteur, sa date, son
  heure et, lorsque requis, son motif).
- **Objet essayé** : `AdministrerLaConsignation`, `DocumenterUneIntervention` (`consigner`, `typesPermis`,
  `rectifier`, `completer`, `notesDe`), `RemplirUnFormulaire` (`offerts`, `remplir`, `corriger`,
  `fiches`) sur doubles en mémoire (ADR-0039).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/exercice/consignation-par-champ-d-exercice.feature`.

Usager « Rita » suivi (épisode ouvert); types de note semés « APPEL_TELEPHONIQUE » et
« ENSEIGNEMENT »; champs d'exercice « INFIRMIERE » et « TRAVAILLEUR_SOCIAL » du référentiel
« profession »; seuil de note tardive de 24 h; horloge fixée au 2026-11-19 12:00 UTC.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'administration réserve « ENSEIGNEMENT » au champ « INFIRMIERE » | L'infirmière (champ attribué) consigne un enseignement | Note consignée | 4.1 : champ autorisé |
| CE-02 | Même règle | La travailleuse sociale consigne un enseignement | Accès refusé; aucune note écrite | 4.1 : vérification au serveur |
| CE-03 | Même règle | La travailleuse sociale demande les types permis | « APPEL_TELEPHONIQUE » seulement | L'écran ne propose que les types permis |
| CE-04 | L'administration rend le motif facultatif pour « APPEL_TELEPHONIQUE » | L'infirmière rectifie un appel sans motif | Rectification consignée, sans motif | 4.7 : règle « motif requis » par type |
| CE-05 | Aucune règle pour « APPEL_TELEPHONIQUE » | L'infirmière rectifie un appel sans motif | Refus : motif obligatoire | Défaut prudent : motif exigé |
| CE-06 | Un appel consigné | L'infirmière y ajoute un addenda | Les notes relues montrent l'appel, non rectifié, avec son addenda (texte, auteur, instant) | 4.6 : addenda distinct, l'original reste |
| CE-07 | Un appel réalisé deux jours avant sa consignation | Relire les notes | La note est signalée tardive (délai 2880 min) | 4.6 : note tardive signalée |
| CE-08 | — | L'administration réserve un type à un champ qui n'existe pas | Refus : valeur introuvable | Champ = valeur du référentiel |
| CE-09 | — | Une intervenante tente de définir une règle | Accès refusé | Permission `identite.exercice.administrer` |
| CE-10 | Fiche « GRILLE-CHUTE » remplie par l'infirmière, motif exigé par défaut | Elle la corrige avec un motif | Deux fiches relues : l'originale, marquée corrigée par la nouvelle; la nouvelle, liée à l'originale, avec motif | 4.6 : correction de fiche par ajout; 4.7 |
| CE-11 | « GRILLE-CHUTE » réservée au champ « INFIRMIERE » | La travailleuse sociale demande les formulaires offerts, puis remplit la grille | La grille n'est pas offerte; remplir est refusé | 4.1 pour les formulaires cliniques |

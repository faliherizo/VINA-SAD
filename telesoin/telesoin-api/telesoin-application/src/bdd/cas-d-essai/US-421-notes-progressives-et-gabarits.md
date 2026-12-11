# Cas d'essai — US-421 (lot D4) : rédiger une note progressivement, depuis un gabarit ciblé (application)

- **Exigences** : Devis 4.5 (saisie progressive avec brouillon, reprise ultérieure, prévention de la perte) et
  4.9 (gabarits de notes configurables selon la profession, le rôle, le service, le programme, le territoire et
  le contexte d'intervention).
- **Objet essayé** : `RedigerUneNote` (gabaritsProposes, ouvrir, mesBrouillons, reprendre, enregistrer,
  supprimer, inscrire), `DefinirLesGabaritsDeNotes` (definir) (ADR-0057; la liste et le retrait daté : US-615).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/intervention/notes-progressives-et-gabarits.feature`.

Banc `ConsignationDEssai` : doubles en mémoire, horloge fixe, une infirmière (« inf.essai ») et une
travailleuse sociale (« ts.essai ») de l'établissement, l'usagère Rita avec un suivi ouvert.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun brouillon | L'infirmière ouvre un brouillon et y enregistre un texte | Il figure à « mes brouillons » avec ce texte | Brouillon enregistré au serveur, repris plus tard |
| CE-02 | Brouillon de l'infirmière | La travailleuse sociale liste ses brouillons, puis tente de le reprendre | Liste vide; introuvable | Jamais visible des autres |
| CE-03 | Brouillon complet de l'infirmière | Elle l'inscrit | Une note au dossier, du texte du brouillon; plus de brouillon en cours | Inscription explicite en note définitive |
| CE-04 | Brouillon de l'infirmière | Elle le supprime | Plus de brouillon en cours; aucune note | Suppression par son auteur |
| CE-05 | Brouillon complet de la travailleuse sociale, type réservé au champ « infirmière » | Elle l'inscrit | Refus d'accès; le brouillon reste en cours, aucune note | Les règles de consignation s'appliquent à l'inscription; rien n'est perdu |
| CE-06 | Gabarits « LIBRE » (universel), « INFIRMIERES » (profession infirmière) et « RETIRE » (inactif) | L'infirmière, profession déclarée infirmière, demande les gabarits proposés | « LIBRE » et « INFIRMIERES » | Ciblage par l'applicabilité; retrait par version inactive |
| CE-07 | Mêmes gabarits | La travailleuse sociale demande les gabarits proposés | « LIBRE » seulement | Ciblage par profession |
| CE-08 | Gabarit « INFIRMIERES » | La travailleuse sociale ouvre un brouillon depuis ce gabarit | Refus nommant la profession | Le serveur revérifie le ciblage à l'ouverture |
| CE-09 | Gabarit « INFIRMIERES » | L'infirmière ouvre un brouillon depuis ce gabarit | Brouillon amorcé du texte du gabarit | Le gabarit amorce le brouillon |
| CE-10 | — | Le pilotage définit un gabarit ciblé sur une profession inconnue | Refus nommant le code inconnu | Codes de ciblage vérifiés contre l'établissement |

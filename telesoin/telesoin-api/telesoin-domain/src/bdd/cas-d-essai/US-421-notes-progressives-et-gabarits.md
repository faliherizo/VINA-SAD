# Cas d'essai — US-421 (lot D4) : brouillon de note d'intervention et gabarits de notes ciblés (domaine)

- **Exigences** :
  - Devis 4.5 — « La SOLUTION permet une saisie progressive avec brouillon, reprise ultérieure et
    prévention de la perte de données. »
  - Devis 4.9 — « La SOLUTION offre des formulaires, gabarits de notes, évaluations, plans et outils
    configurables selon la profession, le rôle, le service, le programme, le territoire et le contexte
    d'intervention. »
- **Objet essayé** : `BrouillonDeNote` (ouvrir, enregistrer, aInscrire, marquerInscrit, supprimer),
  `GabaritDeNote` (definir, estProposeA, motifsDeNonProposition, amorce) (ADR-0057).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/intervention/notes-progressives-et-gabarits.feature`.

Les instants sont fixes : le domaine ne lit aucune horloge. Les codes de profession et de contexte sont des
codes d'essai, non des semences.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Brouillon ouvert par « inf.a » | « inf.a » enregistre un texte partiel, sans type ni durée | Enregistré, toujours en cours | Un brouillon n'exige rien (4.5) |
| CE-02 | Brouillon ouvert par « inf.a » | « inf.b » enregistre, puis supprime | Accès refusé, deux fois | Le brouillon n'appartient qu'à son auteur |
| CE-03 | Brouillon avec un texte seul | « inf.a » demande l'inscription | Refus nommant « le type de note » et « la durée »; toujours en cours | L'inscription exige une note complète, sans rien perdre |
| CE-04 | Brouillon complet ouvert à 14:00 | « inf.a » l'inscrit à 16:00 | Statut inscrit, note rattachée, texte effacé du brouillon; réalisation à 14:00 | Inscription explicite; l'instant de réalisation est l'ouverture |
| CE-05 | Brouillon inscrit | « inf.a » enregistre de nouveau | Refus « déjà inscrit » | Une note inscrite ne se modifie plus (AD-24) |
| CE-06 | Brouillon ouvert par « inf.a » | « inf.a » le supprime, puis demande l'inscription | Statut supprimé, texte effacé; refus « supprimé » | Suppression par l'auteur, sans retour |
| CE-07 | Gabarit ciblé sur la profession « INFIRMIERE » et le contexte « DOMICILE » | Situation : infirmière à domicile; travailleuse sociale à domicile; situation inconnue | Proposé; non proposé (motif « profession »); non proposé | Ciblage par les dimensions de l'applicabilité (4.9) |
| CE-08 | Gabarit version 1 actif | Le redéfinir inactif | Version 2, non proposée, motif « gabarit retiré »; version 1 inchangée | Configuration versionnée en ajout seul, retrait par version |
| CE-09 | Gabarit avec type et texte | Amorcer un brouillon | Le brouillon part du type et du texte, sans durée | Le gabarit amorce, l'intervenante complète |

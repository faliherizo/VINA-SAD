# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-557-evaluations-du-rsipa-lues-d-un-fichier-csv.md
Fonctionnalité: Évaluations du RSIPA (ISO-SMAF, OEMC) lues d'un fichier CSV, avec leur provenance (US-557, addenda 1 Q13)
  L'OEMC et le profil ISO-SMAF restent saisis et calculés au RSIPA. Un fichier exporté se lit selon le format de
  l'établissement; chaque ligne est appariée à l'usager par son NAM ou son identifiant source, jamais par son nom;
  ce qui est ambigu attend une décision humaine; rien n'est recalculé.

  Contexte:
    Étant donné les usagers RSIPA Louise Tremblay "TREL48031201" "R-1001" et Marc Gagnon "GAGM52061505" "R-1002"

  Scénario: CE-01 — une ligne aux identifiants concordants est à verser, telle que le RSIPA l'a calculée
    Quand on essaie le fichier RSIPA dont la ligne est "TREL48031201;R-1001;Tremblay;2026-11-03;7;-38,5;Réévaluation;E-77;Aide au bain"
    Alors la ligne RSIPA 2 est "A_VERSER" pour "Louise"
    Et l'évaluation RSIPA de la ligne 2 porte le profil 7, le score "-38.5" et le jour "2026-11-03"

  Scénario: CE-02 — une évaluation déjà versée ne l'est pas deux fois
    Étant donné l'évaluation RSIPA "TREL48031201;R-1001;Tremblay;2026-11-03;7;-38,5;Réévaluation;E-77;Aide au bain" déjà versée
    Quand on essaie le fichier RSIPA dont la ligne est "TREL48031201;R-1001;Tremblay;2026-11-03;7;-38,5;Réévaluation;E-77;Aide au bain"
    Alors la ligne RSIPA 2 est "DEJA_VERSEE"

  Scénario: CE-03 — NAM et identifiant désignent deux usagers : la ligne attend une décision
    Quand on essaie le fichier RSIPA dont la ligne est "TREL48031201;R-1002;;2026-11-03;7;;;;"
    Alors la ligne RSIPA 2 est "AMBIGUE" pour le motif "IDENTIFIANTS_DISCORDANTS", entre "Louise, Marc"

  Scénario: CE-04 — un autre nom que celui de la fiche rend la ligne ambiguë
    Quand on essaie le fichier RSIPA dont la ligne est "TREL48031201;;Gagnon;2026-11-03;7;;;;"
    Alors la ligne RSIPA 2 est "AMBIGUE" pour le motif "NOM_DISCORDANT", entre "Louise"

  Scénario: CE-05 — le nom seul n'apparie jamais
    Quand on essaie le fichier RSIPA dont la ligne est ";;Tremblay;2026-11-03;7;;;;"
    Alors la ligne RSIPA 2 est "REJETEE" pour le motif "IDENTIFIANT_ABSENT"

  Scénario: CE-06 — un profil ISO-SMAF hors de 1 à 14 est rejeté
    Quand on essaie le fichier RSIPA dont la ligne est "TREL48031201;;;2026-11-03;15;;;;"
    Alors la ligne RSIPA 2 est "REJETEE" pour le motif "PROFIL_INVALIDE"

  Scénario: CE-07 — une cellule qui porterait une formule de tableur est rejetée
    Quand on essaie le fichier RSIPA dont la ligne est "TREL48031201;;;2026-11-03;7;;=HYPERLINK(1);;"
    Alors la ligne RSIPA 2 est "REJETEE" pour le motif "FORMULE_DE_TABLEUR"

  Scénario: CE-08 — la ligne sûre et la ligne tranchée sont versées
    Quand on verse le fichier RSIPA aux lignes "TREL48031201;R-1001;;2026-11-03;7;;;;" et "TREL48031201;R-1002;;2026-10-01;9;;;;", la ligne 3 tranchée pour "Marc"
    Alors 2 évaluations RSIPA sont versées : la ligne 2 à "Louise" et la ligne 3 à "Marc"

  Scénario: CE-09 — une décision hors des candidats est refusée
    Quand on verse le fichier RSIPA dont la ligne est "GAGM52061505;R-1001;;2026-11-03;7;;;;", tranchée pour un inconnu
    Alors l'import RSIPA est refusé : "Pour la ligne 2, choisissez l'usager parmi ceux que ses identifiants désignent."

  Scénario: CE-10 — le fichier dont l'en-tête n'est pas celui du format est refusé
    Quand on essaie avec le gabarit un fichier RSIPA d'en-tête "NAM;DATE;PROFIL"
    Alors l'import RSIPA est refusé : "L'en-tête du fichier n'a pas les colonnes que le format nomme : NO_USAGER_RSIPA, NOM, DATE_EVALUATION, PROFIL_ISO_SMAF, SCORE_SMAF, TYPE_EVALUATION, NO_EVALUATION, SOMMAIRE_OEMC."

  Scénario: CE-11 — un format sans identifiant fiable est refusé
    Quand on décrit un format RSIPA qui ne nomme que le nom, le jour et le profil
    Alors l'import RSIPA est refusé : "Le format nomme la colonne du NAM ou celle de l'identifiant source : un usager ne s'apparie jamais par son nom."

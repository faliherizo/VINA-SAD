# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-469-grilles-tarifaires-importees.md
Fonctionnalité: Grilles tarifaires importées (Devis 9.1, US-469)
  Le pilotage importe en CSV la grille tarifaire d'un prestataire, l'essaie à blanc, puis la met en vigueur avec un
  motif; chaque mise en vigueur est une version datée, dont les tarifs l'emportent sur les plus anciens.

  Contexte:
    Étant donné l'EÉSAD et son entente "E-2027" qui couvre "AIDE"

  Scénario: CE-01 — l'essai à blanc lit sans rien inscrire
    Quand le pilote essaie la grille "E-2027;AIDE;HEURE;45,00;2027-01-01;" et "E-2027;AIDE;VISITE;30;2027-01-01;2027-12-31"
    Alors 2 lignes sont acceptées et aucune refusée
    Et l'EÉSAD a 0 tarif

  Scénario: CE-02 — chaque ligne fautive est refusée avec sa raison
    Quand le pilote essaie la grille "E-9;AIDE;HEURE;45;2027-01-01;" et "E-2027;AIDE;JOUR;45;2027-01-01;"
    Alors la ligne 2 est refusée parce que "Entente « E-9 » inconnue"
    Et la ligne 3 est refusée parce que "HEURE ou VISITE"
    Et mettre cette grille en vigueur est refusé parce que "lignes refusées"

  Scénario: CE-03 — la mise en vigueur inscrit une version datée
    Quand le pilote met en vigueur la grille "E-2027;AIDE;HEURE;45;2027-01-01;" et "E-2027;AIDE;VISITE;30;2027-01-01;" avec le motif "Grille 2027"
    Alors la version 1 inscrit 2 tarifs
    Et l'EÉSAD a 2 tarifs

  Scénario: CE-04 — la version la plus récente l'emporte sur les jours qu'elle couvre
    Étant donné le pilote met en vigueur la grille "E-2027;AIDE;HEURE;45;2027-01-01;" et "E-2027;AIDE;VISITE;30;2027-01-01;" avec le motif "Grille 2027"
    Quand le pilote met en vigueur la grille "E-2027;AIDE;HEURE;50;2027-03-01;" et "E-2027;AIDE;VISITE;32;2027-03-01;" avec le motif "Indexation de mars"
    Alors la version 2 inscrit 2 tarifs
    Et une heure d'aide du "2027-03-15" attend 5000 cents
    Et une heure d'aide du "2027-02-15" attend 4500 cents

  Scénario: CE-05 — la mise en vigueur exige un motif
    Quand le pilote met en vigueur la grille "E-2027;AIDE;HEURE;45;2027-01-01;" et "E-2027;AIDE;VISITE;30;2027-01-01;" avec le motif " "
    Alors côté grille, le geste est refusé parce que "exige un motif"

  Scénario: CE-06 — un intervenant n'importe rien
    Quand un intervenant essaie une grille
    Alors côté grille, le geste est refusé parce que "ermission"

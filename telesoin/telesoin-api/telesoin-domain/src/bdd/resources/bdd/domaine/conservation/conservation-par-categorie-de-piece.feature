# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-528-conservation-par-categorie-de-piece.md
Fonctionnalité: La conservation par catégorie de pièce jointe l'emporte sur celle du dossier (Devis 3.7, US-528, ADR-0138)
  Une catégorie de conservation qui désigne une catégorie documentaire fixe la conservation de ses pièces : tant
  qu'une pièce est conservée par sa catégorie, le dossier qui la porte n'est pas détruit avec elle.

  Contexte:
    Étant donné un dossier conservé 24 mois après l'inscription, inscrit en 2015, où nous sommes le "2026-11-19"

  Scénario: CE-01 — défaut : sans règle par catégorie, les pièces suivent le dossier
    Étant donné une photo "PHOTO_CLINIQUE" déposée le "2026-10-01" à son dossier
    Quand on repère les dossiers échus
    Alors le dossier est proposé à la destruction

  Scénario: CE-02 — une pièce conservée par sa catégorie retient le dossier
    Étant donné la catégorie des photos "PHOTO_CLINIQUE" conservée 120 mois après le dépôt
    Et une photo "PHOTO_CLINIQUE" déposée le "2022-03-01" à son dossier
    Quand on repère les dossiers échus
    Alors le dossier n'est pas proposé
    Et une raison dit "la règle de la catégorie l'emporte sur celle du dossier"

  Scénario: CE-03 — une pièce échue à sa catégorie ne retient rien
    Étant donné la catégorie des photos "PHOTO_CLINIQUE" conservée 12 mois après le dépôt
    Et une photo "PHOTO_CLINIQUE" déposée le "2024-01-01" à son dossier
    Quand on repère les dossiers échus
    Alors le dossier est proposé à la destruction
    Et ses pièces de la catégorie sont proposées seules

  Scénario: CE-04 — une conservation permanente de la catégorie retient toujours
    Étant donné la catégorie des photos "PHOTO_CLINIQUE" en conservation permanente
    Et une photo "PHOTO_CLINIQUE" déposée le "2015-02-01" à son dossier
    Quand on repère les dossiers échus
    Alors le dossier n'est pas proposé

  Scénario: CE-05 — une règle à fixer ne retient rien
    Étant donné la catégorie des photos "PHOTO_CLINIQUE" à fixer
    Et une photo "PHOTO_CLINIQUE" déposée le "2026-10-01" à son dossier
    Quand on repère les dossiers échus
    Alors le dossier est proposé à la destruction

  Scénario: CE-06 — le gel de la catégorie des pièces est respecté
    Étant donné la catégorie des photos "PHOTO_CLINIQUE" à fixer
    Et un gel posé sur la catégorie des photos
    Et une photo "PHOTO_CLINIQUE" déposée le "2015-02-01" à son dossier
    Quand on repère les dossiers échus
    Alors le dossier n'est pas proposé

  Scénario: CE-07 — l'archivage, qui conserve les pièces, n'est pas retenu
    Étant donné que le dossier s'archive à l'échéance
    Et la catégorie des photos "PHOTO_CLINIQUE" en conservation permanente
    Et une photo "PHOTO_CLINIQUE" déposée le "2026-10-01" à son dossier
    Quand on repère les dossiers échus
    Alors le dossier est proposé à l'archivage

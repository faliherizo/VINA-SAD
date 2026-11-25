# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-450-document-du-dossier-en-pdf-a.md
Fonctionnalité: Document lisible du dossier en PDF/A-2b (Devis 3.8, 16.19, 22.2; US-450)
  Le document lisible de l'archive du dossier est un PDF/A-2b : il se déclare comme tel, ses métadonnées
  concordent, ses couleurs et ses polices ne dépendent d'aucun poste. La conformité à la norme entière est
  établie par veraPDF (DossierEnPdfAVeraPdfTest, CE-06).

  Contexte:
    Étant donné un dossier exporté le "2026-11-20T09:30:00" à "America/Toronto" par "pilote.essai"
    Quand le document lisible de son archive est lu

  Scénario: CE-01 — le document se déclare PDF/A-2b
    Alors les métadonnées XMP déclarent la partie "2" et le niveau "B"

  Scénario: CE-02 — métadonnées concordantes, datées de l'export
    Alors le dictionnaire d'information et le XMP disent le même titre, le même auteur "pilote.essai" et le même producteur
    Et la date de création est "2026-11-20T09:30:00-05:00" dans le XMP et commence par "D:20261120093000-05'00" au dictionnaire

  Scénario: CE-03 — couleurs indépendantes du périphérique
    Alors l'unique intention de sortie est "GTS_PDFA1" de profil "sRGB IEC61966-2.1"

  Scénario: CE-04 — polices incorporées en entier
    Alors chaque police est incorporée en entier, sans préfixe de sous-ensemble

  Scénario: CE-05 — le document dit son profil et ce qui reste à confirmer
    Alors le texte du document contient "PDF/A-2b (ISO 19005-2:2011, niveau B)" et "Non confirmé par l'établissement"

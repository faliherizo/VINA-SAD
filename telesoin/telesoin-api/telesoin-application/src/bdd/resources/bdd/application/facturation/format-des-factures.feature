# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-463-format-des-factures-configurable.md
Fonctionnalité: Format d'import des factures configuré par l'établissement (Devis 9.1, US-463)
  Le format d'un prestataire est un choix de configuration : décrit, essayé à blanc, puis mis en vigueur.

  Contexte:
    Étant donné une EÉSAD prête à facturer, 1 h 30 d'aide réalisée le "2027-03-02" à 35 dollars l'heure

  Scénario: CE-01 — sans configuration, TFP1 fait foi
    Quand le prestataire est facturé par le fichier "nam;date;service;quantite;montant\nTREL48531216;2027-03-02;AIDE;1,5;52,50"
    Alors la facture se lit au format "TFP1" et toutes ses lignes concordent

  Scénario: CE-02 — une version jamais essayée ne s'active pas
    Étant donné la version 1 du format « Minutes » pour l'EÉSAD
    Quand le pilote active la version 1
    Alors côté format, le geste est refusé par la règle "essai à blanc"

  Scénario: CE-03 — un essai en échec dit la ligne et n'ouvre pas l'activation
    Étant donné la version 1 du format « Minutes » pour l'EÉSAD
    Quand le pilote essaie la version 1 sur "TREL48531216|30/02/2027|A1|90|5250|E-77"
    Alors l'essai signale "Ligne 1 : date illisible"
    Quand le pilote active la version 1
    Alors côté format, le geste est refusé par la règle "essai à blanc"
    Et aucune facture n'a été créée

  Scénario: CE-04 — le format essayé puis activé lit la facture du prestataire
    Étant donné la version 1 du format « Minutes » pour l'EÉSAD, essayée et en vigueur
    Quand le prestataire est facturé par le fichier "TREL48531216|02/03/2027|A1|90|5250|E-77"
    Alors la facture se lit au format "Minutes" et toutes ses lignes concordent

  Scénario: CE-05 — revenir au format hérité garde l'historique
    Étant donné la version 1 du format « Minutes » pour l'EÉSAD, essayée et en vigueur
    Quand le pilote revient au format hérité pour l'EÉSAD
    Et le prestataire est facturé par le fichier "nam;date;service;quantite;montant\nTREL48531216;2027-03-02;AIDE;1,5;52,50"
    Alors la facture se lit au format "TFP1" et toutes ses lignes concordent
    Et l'historique des formats compte 2 mises en vigueur

  Scénario: CE-06 — une formule de tableur est refusée
    Étant donné la version 1 du format « Minutes » pour l'EÉSAD, essayée et en vigueur
    Quand le prestataire est facturé par le fichier "TREL48531216|02/03/2027|=CMD()|90|5250|E-77"
    Alors côté format, le geste est refusé par la règle "Ligne 1"
    Et aucune facture n'a été créée

  Scénario: CE-07 — un fichier démesuré est refusé
    Étant donné la version 1 du format « Minutes » pour l'EÉSAD, essayée et en vigueur
    Quand le prestataire est facturé par un fichier de plus de 2 Mio
    Alors côté format, le geste est refusé par la règle "2 Mio"

  Scénario: CE-08 — refus par défaut
    Quand une intervenante décrit un format
    Alors côté format, l'accès est refusé

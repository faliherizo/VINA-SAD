# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-443-archivage-semi-actif.md
Fonctionnalité: L'archivage du dossier à l'échéance, conservation semi-active (Devis 16.19, US-443, ADR-0092)
  Une version du calendrier peut dire « archiver » : le dossier échu, approuvé par une autre personne, est scellé
  dans un paquet d'archive, marqué archivé et mis en lecture seule; son paquet se relit, et le rapport le nomme.

  Contexte:
    Étant donné la règle du dossier à 24 mois après l'inscription, puis archiver
    Et un usager à archiver inscrit le "2020-01-01"

  Scénario: CE-01 — l'échu est proposé à l'archivage
    Quand "admin.a" propose l'épuration des dossiers échus
    Alors la proposition contient 1 dossier à archiver

  Scénario: CE-02 — une autre personne approuve : le dossier est archivé, non détruit
    Étant donné que "admin.a" a proposé l'épuration des dossiers échus
    Quand "admin.b" approuve l'archivage
    Alors le rapport dit "Archivé", nomme l'usager et l'empreinte du paquet
    Et le dossier de l'usager existe encore, sans aucune destruction

  Scénario: CE-03 — une clé du destinataire chiffre le paquet
    Étant donné une clé du destinataire enregistrée
    Et que "admin.a" a proposé l'épuration des dossiers échus
    Quand "admin.b" approuve l'archivage
    Alors le paquet d'archive est chiffré et nommé ".gpg"

  Scénario: CE-04 — le gel retient l'archivage
    Étant donné que "admin.a" a proposé l'épuration des dossiers échus
    Et que "admin.a" a gelé l'usager à archiver
    Quand "admin.b" approuve l'archivage
    Alors l'élément est "Épargné" et aucun paquet n'est scellé

  Scénario: CE-05 — celle qui propose n'approuve pas
    Étant donné que "admin.a" a proposé l'épuration des dossiers échus
    Quand "admin.a" approuve l'archivage
    Alors l'archivage est refusé faute de droit et aucun paquet n'est scellé

  Scénario: CE-06 — une écriture au dossier archivé est refusée
    Étant donné que le dossier de l'usager est archivé
    Quand on dépose une pièce jointe à son dossier
    Alors l'écriture est refusée parce que "en lecture seule"

  Scénario: CE-07 — la lecture du dossier archivé reste permise
    Étant donné que le dossier de l'usager est archivé
    Quand on consulte son dossier
    Alors la lecture est permise

  Scénario: CE-08 — le paquet archivé se relit
    Étant donné que le dossier de l'usager est archivé
    Quand "admin.a" relit le paquet d'archive de l'usager
    Alors le paquet est remis, son empreinte vérifiée

  Scénario: CE-09 — un dossier ne s'archive qu'une fois
    Étant donné que le dossier de l'usager est archivé
    Quand "admin.a" propose l'épuration des dossiers échus
    Alors rien n'est proposé, parce que "déjà archivé"

  Scénario: CE-10 — seul le dossier s'archive
    Quand on consigne une règle du journal qui dirait « archiver »
    Alors la règle est refusée parce que "Seul le dossier d'un usager s'archive"

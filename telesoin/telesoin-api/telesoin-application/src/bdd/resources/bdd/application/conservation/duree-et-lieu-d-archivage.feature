# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-529-duree-et-lieu-d-archivage.md
Fonctionnalité: La durée et le lieu d'archivage, réglés par l'établissement (Devis 3.8, US-529, ADR-0138)
  L'archivage d'un dossier prend sa durée de conservation et son lieu dans les réglages de l'établissement; il les
  inscrit à l'archive et au manifeste du paquet, et il est refusé tant qu'ils ne sont pas déclarés.

  Contexte:
    Étant donné un usager inscrit le "2020-01-01" dont le dossier se conserve 24 mois

  Scénario: CE-01 — défaut : sans durée ni lieu, une règle « archiver » est refusée
    Étant donné des réglages d'archivage non déclarés
    Quand on consigne la règle du dossier « archiver »
    Alors la règle « archiver » est refusée parce que "réglages d'archivage de l'établissement sont incomplets"
    Et le refus nomme "la durée de conservation de l'archive" et "le lieu d'archivage"

  Scénario: CE-02 — des réglages retirés avant l'approbation : échec au rapport, aucun paquet
    Étant donné des réglages d'archivage de 120 mois, remis hors plateforme à "BAnQ — versement"
    Et la règle du dossier « archiver » consignée et proposée par "admin.a"
    Et des réglages d'archivage non déclarés
    Quand "admin.b" approuve l'épuration
    Alors l'élément est "Échec" et le rapport dit "réglages d'archivage de l'établissement sont incomplets"
    Et aucun paquet n'est scellé et le dossier demeure

  Scénario: CE-03 — l'archive porte sa durée et son lieu, au registre comme au manifeste
    Étant donné des réglages d'archivage de 120 mois, remis hors plateforme à "BAnQ — versement"
    Et la règle du dossier « archiver » consignée et proposée par "admin.a"
    Quand "admin.b" approuve l'épuration
    Alors le dossier est archivé jusqu'au jour de l'archivage plus 120 mois, remis à "BAnQ — versement"
    Et le paquet inscrit 120 mois et le lieu "REMISE_HORS_PLATEFORME"
    Et la liste des archives montre "Remise hors de la plateforme"

  Scénario: CE-04 — une archive permanente n'a pas d'échéance
    Étant donné des réglages d'archivage permanents, à l'entrepôt de la plateforme
    Et la règle du dossier « archiver » consignée et proposée par "admin.a"
    Quand "admin.b" approuve l'épuration
    Alors l'archive est "Archive en conservation permanente", sans échéance

  Scénario: CE-05 — un entrepôt dédié non branché n'est pas prétendu
    Étant donné des réglages d'archivage de 120 mois vers l'entrepôt dédié "archives-immuables"
    Quand on consigne la règle du dossier « archiver »
    Alors la règle « archiver » est refusée parce que "n'est pas branché à cette installation"

  Scénario: CE-06 — le calendrier montre les réglages et ce qui manque
    Étant donné des réglages d'archivage non déclarés
    Quand on consulte le calendrier de conservation
    Alors les réglages d'archivage sont incomplets, au lieu "Non déclaré"

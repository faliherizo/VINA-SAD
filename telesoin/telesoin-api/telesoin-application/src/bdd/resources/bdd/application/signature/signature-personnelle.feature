# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-496-signature-personnelle-du-professionnel.md
Fonctionnalité: Signature personnelle du professionnel chez le fournisseur de signature (Devis 4.8, ADR-0126)
  Quand l'établissement l'exige, chaque acte accordé se signe en personne dans la session du fournisseur : Télésoin
  n'envoie que l'empreinte et l'identité qu'il atteste, relit l'état chez le fournisseur, puis consigne l'acte, son
  sceau horodaté et la preuve d'un seul tenant.

  Contexte:
    Étant donné un établissement qui exige la signature personnelle, où "inf.tremblay" a rempli une fiche de plaie

  Scénario: CE-01 — seuls l'empreinte, le niveau et l'identité attestée partent
    Quand "inf.tremblay" ouvre sa signature personnelle de la fiche
    Alors la session s'ouvre sur l'origine du fournisseur
    Et le fournisseur a reçu l'empreinte de la fiche, le niveau "renforce" et les méthodes "otp pwd"

  Scénario: CE-02 — signée chez le fournisseur, l'acte se consigne avec sa preuve
    Étant donné "inf.tremblay" a ouvert sa signature personnelle de la fiche
    Et le signataire signe chez le fournisseur
    Quand "inf.tremblay" conclut sa signature personnelle
    Alors la fiche est "SIGNE"
    Et la vérification montre 1 sceau horodaté valide avec sa preuve personnelle au niveau "renforce"

  Scénario: CE-03 — rien n'est consigné tant que le fournisseur ne dit pas « signée »
    Étant donné "inf.tremblay" a ouvert sa signature personnelle de la fiche
    Quand "inf.tremblay" conclut sa signature personnelle
    Alors la conclusion est refusée
    Et la fiche est "NON_SIGNE"

  Scénario: CE-04 — un refus chez le fournisseur clôt la signature sans acte
    Étant donné "inf.tremblay" a ouvert sa signature personnelle de la fiche
    Et le signataire refuse chez le fournisseur
    Quand "inf.tremblay" conclut sa signature personnelle
    Alors la conclusion est refusée
    Et la signature personnelle est "REFUSEE"

  Scénario: CE-05 — un événement livré deux fois n'est traité qu'une fois
    Étant donné "inf.tremblay" a ouvert sa signature personnelle de la fiche
    Quand le fournisseur annonce deux fois l'expiration de l'enveloppe
    Alors la signature personnelle est "EXPIREE"
    Et un seul événement est consigné

  Scénario: CE-06 — l'acte direct ne contourne pas l'exigence
    Quand "inf.tremblay" signe directement la fiche
    Alors la conclusion est refusée
    Et la fiche est "NON_SIGNE"

  Scénario: CE-07 — sans exigence, la signature personnelle n'est pas offerte
    Étant donné l'établissement n'exige plus la signature personnelle
    Quand "inf.tremblay" ouvre sa signature personnelle de la fiche
    Alors l'ouverture est refusée

  Scénario: CE-08 — cosignature en personne par le rôle exigé
    Étant donné la règle de la fiche exige la cosignature par "SUPERVISION"
    Et "inf.tremblay" a signé la fiche en personne
    Quand "sup.roy" cosigne la fiche en personne
    Alors la fiche est "SIGNE"
    Et 2 preuves personnelles sont conservées

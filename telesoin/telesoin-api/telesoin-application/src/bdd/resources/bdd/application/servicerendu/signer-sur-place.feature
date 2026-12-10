# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-606-signature-de-l-usager-sur-place.md
Fonctionnalité: Faire signer l'usager sur place dans une session intégrée du fournisseur (Devis 7.6, ADR-0209)
  L'usager, ou son représentant légal, n'a pas de compte : il signe sur l'appareil de l'intervenante présente, dans
  une session du fournisseur de signature retenu par l'établissement. Seule l'empreinte du récapitulatif part chez
  le fournisseur; la confirmation relit l'enveloppe signée et conserve son sceau avec la preuve.

  Contexte:
    Étant donné la visite d'hier chez Louise Tremblay, à faire signer sur place

  Scénario: CE-01 — offerte là où l'établissement l'a retenue
    Étant donné l'établissement a retenu la signature sur place
    Quand "inf.a" consulte la visite à signer sur place
    Alors la signature sur place est offerte par "vinasign"

  Scénario: CE-02 — seule l'empreinte du récapitulatif part chez le fournisseur
    Étant donné l'établissement a retenu la signature sur place
    Quand "inf.a" ouvre la session sur place pour "Louise Tremblay" en qualité "USAGER"
    Alors une enveloppe est ouverte chez le fournisseur
    Et le fournisseur n'a reçu qu'une empreinte, le nom "Louise Tremblay" et l'intervenante "inf.a"

  Scénario: CE-03 — le représentant légal nomme qui il représente
    Étant donné l'établissement a retenu la signature sur place
    Quand "inf.a" ouvre la session sur place pour "Marc Tremblay" en qualité "REPRESENTANT"
    Alors le fournisseur sait que la personne représentée est "Tremblay, Louise"

  Scénario: CE-04 — signée dans la session, la confirmation conserve l'enveloppe et le sceau
    Étant donné l'établissement a retenu la signature sur place
    Et "inf.a" a ouvert la session sur place pour "Louise Tremblay" en qualité "USAGER"
    Et la personne a signé dans la session
    Quand "inf.a" confirme pour "Louise Tremblay" avec l'enveloppe
    Alors la visite signée sur place est confirmée
    Et la preuve nomme l'enveloppe, sans tracé, scellée par "vinasign" sur l'empreinte du récapitulatif

  Scénario: CE-05 — pas encore signée : rien n'est confirmé
    Étant donné l'établissement a retenu la signature sur place
    Et "inf.a" a ouvert la session sur place pour "Louise Tremblay" en qualité "USAGER"
    Quand "inf.a" confirme pour "Louise Tremblay" avec l'enveloppe
    Alors la confirmation sur place est refusée
    Et la visite à signer sur place n'a pas de service rendu

  Scénario: CE-06 — l'enveloppe ne vaut que pour ce qui a été signé
    Étant donné l'établissement a retenu la signature sur place
    Et "inf.a" a ouvert la session sur place pour "Louise Tremblay" en qualité "USAGER"
    Et la personne a signé dans la session
    Quand "inf.a" confirme pour "Louis Tremblay" avec l'enveloppe
    Alors la confirmation sur place est refusée parce qu'elle "ne relie pas"
    Et la visite à signer sur place n'a pas de service rendu

  Scénario: CE-07 — la fenêtre refermée abandonne l'enveloppe
    Étant donné l'établissement a retenu la signature sur place
    Et "inf.a" a ouvert la session sur place pour "Louise Tremblay" en qualité "USAGER"
    Quand "inf.a" abandonne la session sur place
    Alors l'enveloppe est annulée chez le fournisseur

  Scénario: CE-08 — non retenue : ni offerte, ni ouverte
    Quand "inf.a" consulte la visite à signer sur place
    Alors la signature sur place n'est pas offerte
    Quand "inf.a" ouvre la session sur place pour "Louise Tremblay" en qualité "USAGER"
    Alors l'ouverture sur place est refusée parce qu'elle "n'est pas offerte"

  Scénario: CE-09 — seule l'intervenante assignée ouvre la session
    Étant donné l'établissement a retenu la signature sur place
    Quand "pilote" ouvre la session sur place pour "Louise Tremblay" en qualité "USAGER"
    Alors l'accès à la signature sur place est refusé
    Et rien n'est envoyé au fournisseur

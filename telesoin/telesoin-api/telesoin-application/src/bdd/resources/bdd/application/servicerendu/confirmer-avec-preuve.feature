# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-455-confirmer-un-service-avec-preuve.md
Fonctionnalité: Confirmer un service par signature de l'usager, géolocalisation ou appel (Devis 7.6, ADR-0103)
  Les trois mécanismes candidats de la question 7.6 sont des stratégies au registre des mécanismes de confirmation.
  L'établissement active chacun par un paramètre, le profil le permet par une permission; chacun produit sa preuve,
  conservée avec la confirmation et montrée là où on la consulte.

  Contexte:
    Étant donné la visite d'hier chez Louise Tremblay au "12 rue des Érables", assignée à "inf.a"

  Scénario: CE-01 — les mécanismes à preuve sont désactivés par défaut
    Quand "inf.a" consulte la visite
    Alors les mécanismes offerts sont "PAR_L_INTERVENANT"

  Scénario: CE-02 — activés par l'établissement, permis selon le profil
    Étant donné l'établissement active "signatureDeLUsager, geolocalisationDeLIntervenant, appelDeConfirmation"
    Quand "inf.a" consulte la visite
    Alors les mécanismes offerts sont "PAR_L_INTERVENANT, SIGNATURE_DE_L_USAGER, GEOLOCALISATION"
    Quand "pilote" consulte la visite
    Alors les mécanismes offerts sont "SAISIE_ADMINISTRATIVE, APPEL_DE_CONFIRMATION"

  Scénario: CE-03 — l'usager signe d'un tracé, le récapitulatif est scellé
    Étant donné l'établissement active "signatureDeLUsager"
    Quand "inf.a" fait signer "Louise Tremblay" en qualité "USAGER" d'un tracé
    Alors la visite est confirmée par "SIGNATURE_DE_L_USAGER"
    Et le récapitulatif signé cite "Usager : Tremblay, Louise" et "tracé manuscrit, empreinte SHA-256"
    Et le sceau du fournisseur est intègre et seule son empreinte a été transmise

  Scénario: CE-04 — qui ne peut tracer tape son nom
    Étant donné l'établissement active "signatureDeLUsager"
    Quand "inf.a" fait signer "Marc Tremblay" en qualité "REPRESENTANT" par son nom tapé
    Alors la visite est confirmée par "SIGNATURE_DE_L_USAGER"
    Et la preuve n'a pas de tracé et le récapitulatif finit par "nom tapé par le signataire"

  Scénario: CE-05 — aucune confirmation sans sa preuve
    Étant donné l'établissement active "signatureDeLUsager"
    Et le fournisseur de signature ne répond plus
    Quand "inf.a" fait signer "Louise Tremblay" en qualité "USAGER" d'un tracé
    Alors le sceau de la signature de l'usager est indisponible
    Et la visite n'a pas de service rendu

  Scénario: CE-06 — sur place, dans la zone, sans coordonnées conservées
    Étant donné l'établissement active "geolocalisationDeLIntervenant"
    Quand "inf.a" confirme à 120 m du lieu
    Alors le constat de position est "DANS_LA_ZONE" à 100 m pour une tolérance de 250 m
    Et la preuve ne contient aucune coordonnée

  Scénario: CE-07 — la tolérance est celle de l'établissement
    Étant donné l'établissement active "geolocalisationDeLIntervenant"
    Et la tolérance de géolocalisation est de 50 m
    Quand "inf.a" confirme à 120 m du lieu
    Alors le constat de position est "HORS_DE_LA_ZONE" à 100 m pour une tolérance de 50 m

  Scénario: CE-13 — l'arrondi de la distance est celui de l'établissement
    Étant donné l'établissement active "geolocalisationDeLIntervenant"
    Et l'arrondi de la distance est de 200 m
    Quand "inf.a" confirme à 120 m du lieu
    Alors le constat de position est "DANS_LA_ZONE" à 200 m pour une tolérance de 250 m

  Scénario: CE-08 — la permission refusée se consigne
    Étant donné l'établissement active "geolocalisationDeLIntervenant"
    Quand "inf.a" confirme sans position, l'appareil disant "PERMISSION_REFUSEE"
    Alors la visite est confirmée par "GEOLOCALISATION"
    Et le constat de position est "PERMISSION_REFUSEE", sans distance

  Scénario: CE-09 — l'équipe consigne l'appel de confirmation
    Étant donné l'établissement active "appelDeConfirmation"
    Quand "pilote" consigne un appel d'hier à "16:30", joint, avec "Louise", issue "Visite faite"
    Alors la visite est confirmée par "APPEL_DE_CONFIRMATION"
    Et l'appel consigné par "pilote" est joint, avec "Louise", issue "Visite faite"

  Scénario: CE-10 — pas d'appel à venir
    Étant donné l'établissement active "appelDeConfirmation"
    Quand "pilote" consigne un appel de demain à "09:00", non joint, issue "Boîte vocale"
    Alors la confirmation est refusée : "avant d'être consigné"

  Scénario: CE-11 — une correction se propose par un mécanisme sans preuve
    Étant donné l'établissement active "signatureDeLUsager"
    Et "inf.a" a fait signer "Louise Tremblay" en qualité "USAGER" d'un tracé
    Quand "inf.a" propose une correction par signature de l'usager
    Alors la confirmation est refusée : "pas sa correction"

  Scénario: CE-12 — la permission propre au mécanisme
    Étant donné l'établissement active "signatureDeLUsager"
    Et "inf.a" n'a pas la permission de recueillir la signature
    Quand "inf.a" fait signer "Louise Tremblay" en qualité "USAGER" d'un tracé
    Alors le mécanisme lui est refusé

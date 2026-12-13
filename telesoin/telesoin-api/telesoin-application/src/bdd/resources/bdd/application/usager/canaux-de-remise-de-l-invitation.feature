# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-644-canaux-de-remise-de-l-invitation.md
Fonctionnalité: Canaux de remise de l'invitation au portail (US-644, ADR-0244)
  Le lien d'activation et le code de remise voyagent par deux canaux distincts dès que le lien part à distance; le
  code ne part jamais par courriel; la remise à distance ne part qu'aux coordonnées de la fiche, et le journal retient
  les canaux, jamais les secrets.

  Rita a accordé la finalité « portail » à chaque scénario; sa fiche porte les coordonnées que le scénario lui donne.

  Scénario: CE-01 — lien par courriel, code remis en personne
    Étant donné la fiche de Rita qui porte le courriel "rita.tremblay@exemple.invalid"
    Quand l'infirmière remet l'invitation de Rita : lien par "COURRIEL", code par "EN_PERSONNE"
    Alors un courriel part à "rita.tremblay@exemple.invalid" et ne porte que le lien
    Et seul le code est montré à l'infirmière
    Et le journal retient "remise : lien COURRIEL, code EN_PERSONNE"

  Scénario: CE-02 — lien par courriel, code par texto
    Étant donné la fiche de Rita qui porte le courriel "rita.tremblay@exemple.invalid"
    Et la fiche de Rita qui porte le téléphone "418 555-0142"
    Quand l'infirmière remet l'invitation de Rita : lien par "COURRIEL", code par "TEXTO"
    Alors un texto part au "418 555-0142" et ne porte que le code
    Et un courriel part à "rita.tremblay@exemple.invalid" et ne porte que le lien
    Et rien n'est montré à l'infirmière

  Scénario: CE-03 — le code ne part jamais par courriel
    Étant donné la fiche de Rita qui porte le courriel "rita.tremblay@exemple.invalid"
    Quand l'infirmière remet l'invitation de Rita : lien par "COURRIEL", code par "COURRIEL"
    Alors la remise est refusée : "ne part jamais par courriel"

  Scénario: CE-04 — sans courriel à la fiche, pas de courriel
    Quand l'infirmière remet l'invitation de Rita : lien par "COURRIEL", code par "EN_PERSONNE"
    Alors la remise est refusée : "aucun courriel"
    Et aucune invitation de Rita n'est émise

  Scénario: CE-05 — sans fournisseur de textos, pas de texto
    Étant donné la fiche de Rita qui porte le téléphone "418 555-0142"
    Et aucun fournisseur de textos
    Quand l'infirmière remet l'invitation de Rita : lien par "TEXTO", code par "LETTRE"
    Alors la remise est refusée : "texto n'est pas configuré"
    Et aucune invitation de Rita n'est émise

  Scénario: CE-06 — un courriel en échec ne laisse aucune invitation active
    Étant donné la fiche de Rita qui porte le courriel "rita.tremblay@exemple.invalid"
    Et le relais de courriel en panne
    Quand l'infirmière remet l'invitation de Rita : lien par "COURRIEL", code par "LETTRE"
    Alors la remise est refusée : "n'a pas pu partir"
    Et aucune invitation de Rita n'est émise
    Quand le relais de courriel revient
    Et l'infirmière remet l'invitation de Rita : lien par "COURRIEL", code par "LETTRE"
    Alors un courriel part à "rita.tremblay@exemple.invalid" et ne porte que le lien

  Scénario: CE-07 — la lettre et l'écran remettent le code et le lien en main propre
    Quand l'infirmière remet l'invitation de Rita : lien par "LETTRE", code par "LETTRE"
    Alors le code et le lien sont montrés une seule fois à l'infirmière
    Et rien ne part à distance

  Scénario: CE-08 — l'invitation d'un proche se remet en main propre
    Quand l'infirmière invite le proche "Hélène Côté" : lien par "COURRIEL", code par "LETTRE"
    Alors la remise est refusée : "en main propre"
    Quand l'infirmière invite le proche "Hélène Côté" : lien par "LETTRE", code par "LETTRE"
    Alors le code et le lien sont montrés une seule fois à l'infirmière

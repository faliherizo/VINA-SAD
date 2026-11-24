# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-433-services-declares-par-les-partenaires.md
Fonctionnalité: Les services rendus hors plan, déclarés par les partenaires (Devis 8.5, US-433)
  Le partenaire déclare sur son mandat en cours un service que l'établissement n'avait pas planifié; l'équipe qui
  suit le mandat le reconnaît ou le conteste, motivé, une seule fois.

  Contexte:
    Étant donné un mandat en cours confié le "2026-11-16", et nous sommes le "2026-11-23"

  Scénario: CE-01 — un service rendu se déclare
    Quand le partenaire déclare un service de 45 minutes rendu le "2026-11-22"
    Alors le service est à décider

  Scénario: CE-02 — pas à l'avance
    Quand le partenaire déclare un service de 45 minutes rendu le "2026-11-24"
    Alors la déclaration est refusée parce que "pas à l'avance"

  Scénario: CE-03 — pas avant que le mandat soit confié
    Quand le partenaire déclare un service de 45 minutes rendu le "2026-11-15"
    Alors la déclaration est refusée parce que "après que le mandat a été confié"

  Scénario: CE-04 — l'équipe reconnaît le service
    Quand le partenaire déclare un service de 45 minutes rendu le "2026-11-22"
    Et l'équipe reconnaît le service
    Alors le service est reconnu

  Scénario: CE-05 — une contestation est motivée
    Quand le partenaire déclare un service de 45 minutes rendu le "2026-11-22"
    Et l'équipe conteste le service sans motif
    Alors la décision est refusée parce que "exige un motif"

  Scénario: CE-06 — une seule décision
    Quand le partenaire déclare un service de 45 minutes rendu le "2026-11-22"
    Et l'équipe reconnaît le service
    Et l'équipe conteste le service pour le motif "Aucune visite"
    Alors la décision est refusée parce que "déjà été reconnu ou contesté"

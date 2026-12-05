# language: fr
# US-588 — cas d'essai : telesoin-bootstrap/src/bdd/cas-d-essai/US-588-jours-feries-du-contrat.md
Fonctionnalité: L'exploitation tient les jours fériés du contrat (Devis 14.1, 14.8; US-588, ADR-0192)

  Scénario: CE-01 — l'exploitation inscrit un jour férié à venir, et l'inscription est journalisée
    Quand l'exploitation inscrit un jour férié lointain "Lendemain de Noël", en anglais "Boxing Day"
    Alors la réponse des jours fériés est 201
    Et la liste des jours fériés porte ce jour, retirable, avec son libellé anglais
    Et l'acte "INSCRIRE_UN_JOUR_FERIE" est journalisé pour les jours fériés

  Scénario: CE-02 — un jour férié inscrit recule aussitôt le préavis des travaux, sans redémarrage
    Étant donné des travaux de production annoncés aujourd'hui pour dans trois jours, refusés avec un premier début admis
    Quand l'exploitation inscrit comme jour férié le prochain jour ouvrable
    Et la même annonce de travaux est refusée de nouveau
    Alors le premier début admis a reculé

  Scénario: CE-03 — l'exploitation retire un jour férié à venir; un jour absent est introuvable
    Étant donné un jour férié lointain inscrit par l'exploitation
    Quand l'exploitation retire ce jour férié
    Alors la réponse des jours fériés est 204
    Et l'acte "RETIRER_UN_JOUR_FERIE" est journalisé pour les jours fériés
    Quand l'exploitation retire ce jour férié
    Alors la réponse des jours fériés est 404

  Scénario: CE-04 — un jour n'est férié qu'une fois
    Étant donné un jour férié lointain inscrit par l'exploitation
    Quand l'exploitation inscrit de nouveau ce jour férié
    Alors la réponse des jours fériés est 422

  Scénario: CE-05 — un jour passé ne s'inscrit ni ne se retire
    Quand l'exploitation inscrit le jour férié "2026-01-01"
    Alors la réponse des jours fériés est 422
    Quand l'exploitation retire le jour férié "2026-01-01"
    Alors la réponse des jours fériés est 422
    Et le jour férié "2026-01-01" reste inscrit

  Scénario: CE-06 — une saisie sans libellé est refusée à la frontière
    Quand l'exploitation inscrit un jour férié lointain sans libellé
    Alors la réponse des jours fériés est 400

  Scénario: CE-07 — refus par défaut à l'administration d'un établissement
    Quand l'administration d'un établissement lit les jours fériés
    Alors la réponse des jours fériés est 403
    Quand l'administration d'un établissement inscrit un jour férié lointain
    Alors la réponse des jours fériés est 403
    Et ce jour n'est pas inscrit

  Scénario: CE-08 — la liste de départ porte les jours fériés du Québec
    Quand l'exploitation lit les jours fériés
    Alors la réponse des jours fériés est 200
    Et la liste porte le "2027-06-24", "Fête nationale du Québec", en anglais "Quebec National Holiday"
    Et la liste dit jusqu'à quand elle porte

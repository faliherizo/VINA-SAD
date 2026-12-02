# language: fr
# US-587 — cas d'essai : telesoin-bootstrap/src/bdd/cas-d-essai/US-587-vue-d-ensemble-des-etablissements.md
Fonctionnalité: L'exploitation voit d'un coup d'œil chaque établissement de la plateforme (Devis 13.8, 13.2; US-587)

  Scénario: CE-01 — état, licences contre le plafond, administrateurs et dernier incident; la consultation est journalisée
    Étant donné un établissement suivi par l'exploitation, plafonné à 2 licences avec alerte à 50 %
    Et son administratrice est ouverte
    Et une intervenante de cet établissement signale un incident de service
    Quand l'exploitation lit la vue d'ensemble pour cet établissement
    Alors la réponse de la vue d'ensemble est 200
    Et sa ligne dit l'état "ACTIF", 1 licence utilisée sur 2, en alerte
    Et sa ligne compte 1 administrateur actif et un dernier incident "INCIDENT" non résolu
    Et la consultation de la vue d'ensemble est journalisée

  Scénario: CE-02 — un établissement en préparation, filtré par son état
    Étant donné un établissement suivi par l'exploitation, inscrit en préparation
    Quand l'exploitation lit la vue d'ensemble pour cet établissement à l'état "EN_PREPARATION"
    Alors la réponse de la vue d'ensemble est 200
    Et seule sa ligne est retenue, sans plafond, sans administrateur actif ni incident

  Scénario: CE-03 — l'export CSV porte les mêmes filtres
    Étant donné un établissement suivi par l'exploitation, plafonné à 2 licences avec alerte à 50 %
    Quand l'exploitation exporte la vue d'ensemble pour cet établissement
    Alors la réponse de la vue d'ensemble est 200
    Et l'export est un CSV dont l'en-tête commence par "code,nom,etat" et qui compte sa ligne

  Scénario: CE-04 — refus par défaut à l'administration d'un établissement
    Quand l'administration d'un établissement lit la vue d'ensemble
    Alors la réponse de la vue d'ensemble est 403

  Scénario: CE-05 — un état hors du cycle de vie est refusé
    Quand l'exploitation lit la vue d'ensemble à l'état "INCONNU"
    Alors la réponse de la vue d'ensemble est 400

  Scénario: CE-06 — une recherche de plus de 100 caractères est refusée, comme règle métier
    Quand l'exploitation cherche dans la vue d'ensemble un texte de 101 caractères
    Alors la réponse de la vue d'ensemble est 422

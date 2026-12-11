# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-617-avis-au-partenaire-des-modifications.md
Fonctionnalité: Avis au partenaire des modifications (Devis 8.6, US-617)
  Le portail avise le partenaire de chaque geste de l'établissement sur ce qui lui est confié — priorité ou échéance
  de la demande, pièce partagée ou retirée, décision sur un dépôt ou un service déclaré, plan partagé modifié — et
  de rien qui concerne un autre partenaire.

  Scénario: CE-01 — un refus de dépôt passe avant une pièce partagée
    Étant donné le fil d'avis de l'EÉSAD
    Et une modification "PIECE_PARTAGEE" de l'EÉSAD il y a 1 heures
    Et une modification "DEPOT_REFUSE" de l'EÉSAD il y a 2 heures
    Quand les modifications sont composées
    Alors les modifications avisées sont, dans l'ordre, "DEPOT_REFUSE" puis "PIECE_PARTAGEE"

  Scénario: CE-02 — une modification sortie de la fenêtre de rappel ne s'avise plus
    Étant donné le fil d'avis de l'EÉSAD
    Et une modification "PLAN_PARTAGE_MODIFIE" de l'EÉSAD il y a 744 heures
    Quand les modifications sont composées
    Alors aucune modification n'est avisée

  Scénario: CE-03 — une modification d'un autre partenaire est refusée
    Étant donné le fil d'avis de l'EÉSAD
    Quand une modification "SERVICE_DECLARE_CONTESTE" de la RPA y est ajoutée
    Alors le fil refuse la modification d'un autre partenaire
    Et aucune modification n'est avisée

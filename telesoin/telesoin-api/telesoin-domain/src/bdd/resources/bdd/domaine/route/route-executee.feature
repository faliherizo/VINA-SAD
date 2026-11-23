# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-426-route-executee-et-motifs-d-ecart.md
Fonctionnalité: Comparer la route exécutée à la route planifiée (Devis 6.6, US-426)
  Chaque étape de la route se compare à la visite réellement faite — le début et la fin du service rendu confirmé :
  l'écart à l'arrivée prévue, au regard de la tolérance de l'établissement, et le rang réel parmi les visites faites.

  Contexte:
    Étant donné une tolérance d'écart de 15 minutes

  Scénario: CE-01 — une arrivée dans la tolérance est à l'heure
    Étant donné une route qui prévoit une visite à "09:00"
    Et la visite 1 faite à "09:10"
    Quand la route exécutée est comparée au plan
    Alors l'étape 1 est "À l'heure" avec un écart de 10 minutes
    Et l'étape 1 n'est pas à justifier

  Scénario: CE-02 — un retard hors tolérance est à justifier
    Étant donné une route qui prévoit une visite à "09:00"
    Et la visite 1 faite à "09:40"
    Quand la route exécutée est comparée au plan
    Alors l'étape 1 est "Arrivée en retard" avec un écart de 40 minutes
    Et l'étape 1 est à justifier

  Scénario: CE-03 — une avance hors tolérance est à justifier
    Étant donné une route qui prévoit une visite à "10:00"
    Et la visite 1 faite à "09:30"
    Quand la route exécutée est comparée au plan
    Alors l'étape 1 est "Arrivée en avance" avec un écart de -30 minutes
    Et l'étape 1 est à justifier

  Scénario: CE-04 — des visites faites dans l'ordre inverse sont hors séquence
    Étant donné une route qui prévoit une visite à "09:00" puis une autre à "10:00"
    Et la visite 1 faite à "10:05"
    Et la visite 2 faite à "09:00"
    Quand la route exécutée est comparée au plan
    Alors l'étape 1 a été faite au rang 2, hors séquence
    Et l'étape 2 a été faite au rang 1, hors séquence

  Scénario: CE-05 — une visite sans service rendu confirmé n'est pas constatée
    Étant donné une route qui prévoit une visite à "09:00"
    Quand la route exécutée est comparée au plan
    Alors l'étape 1 est "Non constatée : aucun service rendu confirmé" avec un écart de 0 minutes
    Et l'étape 1 est à justifier

  Scénario: CE-06 — un écart se motive par une valeur du référentiel
    Quand un écart est justifié sans motif
    Alors la justification est refusée

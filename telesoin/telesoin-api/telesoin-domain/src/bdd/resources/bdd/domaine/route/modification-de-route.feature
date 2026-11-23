# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-429-modifier-une-route-a-la-main.md
Fonctionnalité: Modifier une route à la main (Devis 6.2, US-429)
  Le répartiteur change l'ordre d'une route ou y amène une visite d'une autre route; les heures se recalculent sur la
  matrice des déplacements (dix minutes entre deux lieux, visites de trente minutes, quarts dès 08:00).

  Contexte:
    Étant donné inf.a, qui tient le permis de conduire, et inf.b, sans permis, de 08:00 à 16:00
    Et la visite "A" sans contrainte, la visite "B" dès "09:00", la visite "C" sans contrainte, la visite "D" avant "08:20" et la visite "P" qui exige le permis
    Et un plan où inf.a fait "A, B" et inf.b fait "C"

  Scénario: CE-01 — l'ordre change et les heures suivent
    Quand le répartiteur met la route de "inf.a" dans l'ordre "B, A"
    Alors la route de "inf.a" fait "B, A", avec "B" à "09:00" et "A" à "09:40"

  Scénario: CE-02 — une visite change de route sans se perdre
    Quand le répartiteur met la route de "inf.a" dans l'ordre "A, B, C"
    Alors la route de "inf.a" fait "A, B, C"
    Et inf.b n'a plus de route

  Scénario: CE-03 — une visite ne quitte une route qu'en entrant dans une autre
    Quand le répartiteur met la route de "inf.a" dans l'ordre "B"
    Alors la modification est refusée : "qu'en entrant dans une autre"

  Scénario: CE-04 — la fenêtre reste respectée
    Quand le répartiteur met la route de "inf.a" dans l'ordre "A, B, D"
    Alors la modification est refusée : "après sa fenêtre"

  Scénario: CE-05 — les compétences restent exigées
    Quand le répartiteur met la route de "inf.b" dans l'ordre "C, P"
    Alors la modification est refusée : "compétences"

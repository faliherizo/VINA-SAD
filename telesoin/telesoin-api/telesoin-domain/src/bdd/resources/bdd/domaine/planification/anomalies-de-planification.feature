# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-428-anomalies-de-planification.md
Fonctionnalité: Signaler aux responsables les anomalies de planification (Devis 6.7, US-428)
  Une intervention prévue que personne ne tient, et deux interventions prévues d'un même intervenant qui se
  chevauchent, sont signalées; une intervention annulée ne l'est pas.

  Scénario: CE-01 — une intervention prévue sans intervenant est signalée
    Étant donné une intervention prévue de "09:00" à "10:00" sans intervenant
    Quand les anomalies sont relevées
    Alors l'anomalie relevée est "Intervention prévue que personne ne tient"

  Scénario: CE-02 — un chevauchement d'un même intervenant est signalé
    Étant donné une intervention prévue de "09:00" à "10:00" tenue par "inf.a"
    Et une intervention prévue de "09:30" à "10:30" tenue par "inf.a"
    Quand les anomalies sont relevées
    Alors l'anomalie relevée est "Deux interventions prévues du même intervenant se chevauchent"
    Et elle nomme "inf.a" et la première intervention

  Scénario: CE-03 — des interventions qui se suivent ne sont pas signalées
    Étant donné une intervention prévue de "09:00" à "10:00" tenue par "inf.a"
    Et une intervention prévue de "10:00" à "11:00" tenue par "inf.a"
    Quand les anomalies sont relevées
    Alors aucune anomalie n'est relevée

  Scénario: CE-04 — une intervention annulée n'est pas signalée
    Étant donné une intervention annulée de "09:00" à "10:00" sans intervenant
    Quand les anomalies sont relevées
    Alors aucune anomalie n'est relevée

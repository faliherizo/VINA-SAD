# language: fr
Fonctionnalité: Les consignes de sécurité en vigueur accompagnent chaque étape de la route (US-425, critère 3.5)
  Chaque étape d'une route porte les consignes de sécurité en vigueur de l'usager visité, lues par le port des
  consignes de la fiche, au jour du calendrier de l'établissement : l'intervenant les voit avant de partir.

  Contexte:
    Étant donné l'équipe SAD de Rimouski, où inf.a travaille mardi de 8 h à 16 h
    Et une visite chez Louise mardi, au 12, rue des Érables

  Scénario: CE-01 — la consigne en vigueur suit la visite sur la route
    Étant donné que la fiche de Louise porte la consigne "Risque au domicile" : "Chien à attacher"
    Quand le pilotage optimise les routes de mardi
    Alors l'étape chez Louise signale la consigne "Risque au domicile" : "Chien à attacher"

  Scénario: CE-02 — une consigne retirée n'est plus signalée
    Étant donné que la fiche de Louise porte la consigne "Risque au domicile" : "Chien à attacher"
    Mais que cette consigne a été retirée
    Quand le pilotage optimise les routes de mardi
    Alors l'étape chez Louise ne signale aucune consigne

  Scénario: CE-03 — une consigne future n'est pas encore en vigueur
    Étant donné que la fiche de Louise porte une consigne "Risque au domicile" : "Escalier glissant" qui commence la semaine prochaine
    Quand le pilotage optimise les routes de mardi
    Alors l'étape chez Louise ne signale aucune consigne

  Scénario: CE-04 — la relecture du plan relit les consignes
    Étant donné que la fiche de Louise porte la consigne "Risque au domicile" : "Chien à attacher"
    Et que le pilotage a optimisé les routes de mardi
    Quand le pilotage relit le plan de mardi
    Alors l'étape chez Louise signale la consigne "Risque au domicile" : "Chien à attacher"

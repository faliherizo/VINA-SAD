# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-446-notifications-poussees.md
Fonctionnalité: Pousser les notifications de la planification (Devis 6.5 et 6.7, US-446)
  Une notification se dépose dans la boîte d'envoi avec le changement qui la fait naître, puis le relais la livre
  par son canal : livrée, reprise à délai croissant tant que l'échec est temporaire, ou abandonnée. Son texte est
  celui de son sujet, sans renseignement de santé.

  Contexte:
    Étant donné une reprise après 30 secondes, plafonnée à 2 minutes, en 4 tentatives au plus

  Scénario: CE-01 — la tournée changée s'annonce sans rien dire de l'usager
    Quand la notification « tournée modifiée » est composée pour "inf.a"
    Alors son titre est "Votre tournée a changé"
    Et son corps est "Ouvrez Télésoin pour voir vos interventions à jour."
    Et elle ouvre l'écran "/agenda"
    Et elle ne contient aucun chiffre

  Scénario: CE-02 — une livraison acceptée clôt l'envoi et se journalise
    Étant donné une notification déposée dans la boîte d'envoi
    Quand le canal répond "livrée"
    Alors l'envoi est "LIVREE"
    Et le journal des livraisons compte 1 tentative

  Scénario: CE-03 — une passerelle saturée est reprise à délai croissant
    Étant donné une notification déposée dans la boîte d'envoi
    Quand le canal répond "échec temporaire" 3 fois
    Alors les reprises ont été prévues après 30, 60 et 120 secondes
    Et l'envoi est "EN_ATTENTE"

  Scénario: CE-04 — les tentatives épuisées abandonnent l'envoi
    Étant donné une notification déposée dans la boîte d'envoi
    Quand le canal répond "échec temporaire" 4 fois
    Alors l'envoi est "ABANDONNEE"
    Et le journal des livraisons compte 4 tentatives

  Scénario: CE-05 — un appareil inconnu de la passerelle n'est pas repris
    Étant donné une notification déposée dans la boîte d'envoi
    Quand le canal répond "échec définitif"
    Alors l'envoi est "ABANDONNEE"
    Et le journal des livraisons compte 1 tentative

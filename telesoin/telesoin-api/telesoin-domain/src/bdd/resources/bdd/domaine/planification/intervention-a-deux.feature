# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-402-intervention-a-deux.md
Fonctionnalité: Consigne de sécurité qui exige deux intervenants (Devis 3.5, US-402, ADR-0055)
  Quand une consigne de sécurité en vigueur de l'usager exige deux intervenants, une occurrence qui n'aurait
  qu'un seul participant lève un conflit, bloquant ou averti selon la règle de l'établissement.

  Scénario: CE-01 — seule chez un usager dont la consigne exige deux intervenants : bloqué par défaut
    Étant donné une intervenante disponible, compétente, autorisée et libre
    Mais son usager a la consigne "Intervention à deux : chien agressif", d'une catégorie qui exige deux intervenants
    Quand l'assignation est contrôlée selon la règle par défaut
    Alors un seul conflit DEUX_INTERVENANTS_REQUIS de gravité BLOCAGE est relevé
    Et le conflit dit la consigne "Intervention à deux : chien agressif"

  Scénario: CE-02 — à deux, la consigne est satisfaite
    Étant donné une intervenante disponible, compétente, autorisée et libre
    Mais son usager a la consigne "Intervention à deux : chien agressif", d'une catégorie qui exige deux intervenants
    Et une autre intervenante est assignée avec elle
    Quand l'assignation est contrôlée selon la règle par défaut
    Alors aucun conflit n'est relevé

  Scénario: CE-03 — la règle de l'établissement n'en fait qu'un avertissement
    Étant donné une intervenante disponible, compétente, autorisée et libre
    Mais son usager a la consigne "Intervention à deux : chien agressif", d'une catégorie qui exige deux intervenants
    Quand l'assignation est contrôlée selon une règle où la consigne à deux avertit
    Alors un seul conflit DEUX_INTERVENANTS_REQUIS de gravité AVERTISSEMENT est relevé

  Scénario: CE-04 — sans consigne qui l'exige, seule suffit
    Étant donné une intervenante disponible, compétente, autorisée et libre
    Quand l'assignation est contrôlée selon la règle par défaut
    Alors aucun conflit n'est relevé

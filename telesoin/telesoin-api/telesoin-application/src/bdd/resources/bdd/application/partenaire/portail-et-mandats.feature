# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-424-partenaires-portail-et-mandats.md
Fonctionnalité: Répertoire, portail du partenaire et suivi des mandats (Devis 2.4, 8.1 à 8.6, US-424)
  Le pilotage tient le répertoire; l'administration rattache les comptes; le partenaire accepte ou refuse ce
  qu'on lui oriente et ne voit que ce qui lui est confié; l'équipe qui a orienté suit le mandat.

  Scénario: CE-01 — le pilotage inscrit un partenaire au répertoire
    Quand le pilotage inscrit le partenaire "EÉSAD de la Côte"
    Alors le répertoire liste "EÉSAD de la Côte", actif

  Scénario: CE-02 — l'intervenante ne tient pas le répertoire
    Quand l'intervenante inscrit le partenaire "EÉSAD de la Côte"
    Alors côté partenaires, le geste est refusé faute de droit

  Scénario: CE-03 — seul un compte au rôle partenaire se rattache
    Étant donné l'EÉSAD de la Côte au répertoire, avec une entente sur l'aide à domicile
    Quand l'administration lui rattache le compte d'une intervenante
    Alors côté partenaires, le geste est refusé par la règle "ne porte pas le rôle partenaire"

  Scénario: CE-04 — accepter une orientation confie un mandat; la demande reste à l'équipe
    Étant donné l'EÉSAD de la Côte au répertoire, avec une entente sur l'aide à domicile
    Et Julie rattachée à l'EÉSAD de la Côte
    Et une demande de Louise orientée vers l'EÉSAD de la Côte
    Quand Julie accepte l'orientation
    Alors un mandat est en cours pour l'EÉSAD de la Côte
    Et la demande reste à l'équipe Nord

  Scénario: CE-05 — sans entente sur le service, on n'accepte pas
    Étant donné l'EÉSAD de la Côte au répertoire, sans entente
    Et Julie rattachée à l'EÉSAD de la Côte
    Et une demande de Louise orientée vers l'EÉSAD de la Côte
    Quand Julie accepte l'orientation
    Alors côté partenaires, le geste est refusé par la règle "Aucune entente en vigueur"

  Scénario: CE-06 — un partenaire ne voit pas ce qui est orienté vers un autre
    Étant donné l'EÉSAD de la Côte au répertoire, avec une entente sur l'aide à domicile
    Et Julie rattachée à l'EÉSAD de la Côte
    Et une demande de Louise orientée vers un autre partenaire
    Quand Julie accepte l'orientation
    Alors côté partenaires, le geste est introuvable

  Scénario: CE-07 — sans consentement au partage, le portail retient le nom de l'usager
    Étant donné l'EÉSAD de la Côte au répertoire, avec une entente sur l'aide à domicile
    Et Julie rattachée à l'EÉSAD de la Côte
    Et une demande de Marc orientée vers l'EÉSAD de la Côte
    Quand Julie ouvre son portail
    Alors la demande orientée y paraît sans le nom de l'usager

  Scénario: CE-08 — un écart signalé puis pris en charge avise le partenaire
    Étant donné un mandat en cours de l'EÉSAD de la Côte sur la demande de Louise
    Quand Julie signale un écart "Usager absent au domicile"
    Et l'équipe Nord prend le signalement en charge avec la suite "Appel à la fille"
    Alors le portail de Julie l'avise "SIGNALEMENT_PRIS_EN_CHARGE"

  Scénario: CE-09 — l'équipe Sud ne voit pas les mandats de l'équipe Nord
    Étant donné un mandat en cours de l'EÉSAD de la Côte sur la demande de Louise
    Quand l'infirmière Côté, de l'équipe Sud, lit les mandats
    Alors elle n'en voit aucun

  Scénario: CE-10 — on n'écrit plus sur un mandat terminé
    Étant donné un mandat en cours de l'EÉSAD de la Côte sur la demande de Louise
    Et l'équipe Nord met fin au mandat
    Quand Julie écrit "Visite faite" sur le mandat
    Alors côté partenaires, le geste est refusé par la règle "a pris fin"

  Scénario: CE-11 — une demande orientée invite le partenaire par courriel, une seule fois
    Étant donné l'EÉSAD de la Côte au répertoire, avec une entente sur l'aide à domicile
    Et Julie rattachée à l'EÉSAD de la Côte
    Et une demande de Louise orientée vers l'EÉSAD de la Côte
    Quand le traitement des invitations au portail passe deux fois
    Alors l'EÉSAD de la Côte reçoit une seule invitation, au texte neutre, qui signale la nouvelle demande

  Scénario: CE-12 — sans compte de portail, aucune invitation
    Étant donné l'EÉSAD de la Côte au répertoire, avec une entente sur l'aide à domicile
    Et une demande de Louise orientée vers l'EÉSAD de la Côte
    Quand le traitement des invitations au portail passe deux fois
    Alors aucune invitation au portail ne part

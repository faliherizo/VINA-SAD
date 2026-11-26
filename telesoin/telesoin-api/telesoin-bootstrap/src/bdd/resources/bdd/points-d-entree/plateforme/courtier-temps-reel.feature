# language: fr
# US-510 — cas d'essai : src/bdd/cas-d-essai/US-510-temps-reel-sur-plusieurs-instances.md (CE-07, CE-08)
Fonctionnalité: Le courtier des diffusions temps réel est une donnée de configuration

  Scénario: CE-07 — sans hôte de courtier, le courtier en mémoire d'une instance seule
    Étant donné aucun hôte de courtier temps réel configuré
    Quand la voie temps réel choisit son courtier
    Alors le courtier retenu est "en mémoire"

  Scénario: CE-08 — avec un hôte de courtier, le relais vers le courtier externe partagé
    Étant donné l'hôte de courtier temps réel "courtier-temps-reel" avec l'autorité des liens internes
    Quand la voie temps réel choisit son courtier
    Alors le courtier retenu est "relais externe"

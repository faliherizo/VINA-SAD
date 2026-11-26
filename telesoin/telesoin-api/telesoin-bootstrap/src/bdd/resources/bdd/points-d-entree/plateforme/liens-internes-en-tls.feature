# language: fr
# US-511 — cas d'essai : src/bdd/cas-d-essai/US-511-liens-internes-en-tls.md (CE-06 à CE-08)
Fonctionnalité: En production, l'antivirus et le courtier temps réel ne se joignent qu'en TLS vérifié

  Scénario: CE-06 — un antivirus joint en clair fait refuser le démarrage
    Étant donné l'antivirus désigné par l'hôte "clamav" sans autorité des liens internes
    Et aucun courtier temps réel externe
    Quand l'application démarre en exigeant TLS vers les liens internes
    Alors le démarrage est refusé en nommant "antivirus (clamd)"

  Scénario: CE-07 — un courtier temps réel joint en clair fait refuser le démarrage
    Étant donné l'antivirus désigné par l'hôte "clamav" avec l'autorité des liens internes
    Et le courtier temps réel externe "courtier-temps-reel" sans autorité des liens internes
    Quand l'application démarre en exigeant TLS vers les liens internes
    Alors le démarrage est refusé en nommant "courtier temps réel"

  Scénario: CE-08 — des liens chiffrés laissent démarrer
    Étant donné l'antivirus désigné par l'hôte "clamav" avec l'autorité des liens internes
    Et le courtier temps réel externe "courtier-temps-reel" avec l'autorité des liens internes
    Quand l'application démarre en exigeant TLS vers les liens internes
    Alors le démarrage est admis

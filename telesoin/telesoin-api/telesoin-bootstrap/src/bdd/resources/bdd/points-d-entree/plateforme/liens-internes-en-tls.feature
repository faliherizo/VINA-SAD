# language: fr
# US-511 — cas d'essai : src/bdd/cas-d-essai/US-511-liens-internes-en-tls.md (CE-06 à CE-08)
# US-656 — cas d'essai : src/bdd/cas-d-essai/US-656-moteurs-des-routes-en-tls.md (CE-01 et CE-02)
Fonctionnalité: En production, l'antivirus, le courtier temps réel et les moteurs des routes ne se joignent qu'en TLS vérifié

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

  Scénario: US-656 CE-01 — un moteur des routes joint en clair fait refuser le démarrage
    Étant donné l'antivirus désigné par l'hôte "clamav" avec l'autorité des liens internes
    Et aucun courtier temps réel externe
    Et les moteurs des routes joints à "https://geocodeur:8443", "http://itineraires:5000" et "https://optimiseur:8443"
    Quand l'application démarre en exigeant TLS vers les liens internes
    Alors le démarrage est refusé en nommant "moteurs des routes (cartographie)"

  Scénario: US-656 CE-02 — des moteurs des routes joints en TLS laissent démarrer
    Étant donné l'antivirus désigné par l'hôte "clamav" avec l'autorité des liens internes
    Et aucun courtier temps réel externe
    Et les moteurs des routes joints à "https://geocodeur:8443", "https://itineraires:8443" et "https://optimiseur:8443"
    Quand l'application démarre en exigeant TLS vers les liens internes
    Alors le démarrage est admis

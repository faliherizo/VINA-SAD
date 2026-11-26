# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-521-echanges-d-interface-au-journal-d-utilisation.md (CE-01, CE-02)
Fonctionnalité: Les échanges d'interface figurent aussi au journal d'utilisation, si l'établissement le règle (US-521, Devis 16.13)

  Scénario: CE-01 — par défaut, un message reçu figure aux deux journaux, par ses références
    Étant donné l'établissement garde le réglage par défaut des échanges d'interface
    Quand un message HL7 "MSG-0001" du système "SIC" est reçu et traité
    Alors le journal d'interface compte 1 message
    Et le journal d'utilisation compte 1 échange d'interface citant "MSG-0001", sans usager ni contenu

  Scénario: CE-02 — éteint, il ne figure qu'au journal d'interface
    Étant donné l'établissement a éteint le versement des échanges d'interface au journal d'utilisation
    Quand un message HL7 "MSG-0002" du système "SIC" est reçu et traité
    Alors le journal d'interface compte 1 message
    Et le journal d'utilisation compte 0 échange d'interface citant "MSG-0002", sans usager ni contenu

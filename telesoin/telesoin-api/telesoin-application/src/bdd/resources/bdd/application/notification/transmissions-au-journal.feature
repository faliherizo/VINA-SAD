# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-474-transmissions-et-comptes-inconnus-au-journal.md (CE-01, CE-02)
Fonctionnalité: Transmissions de l'ordonnanceur au journal d'utilisation (Devis 16.13; US-474)

  Scénario: CE-01 — un avis livré est une transmission au journal d'utilisation
    Étant donné un avis à remettre dans l'application à "inf.a"
    Quand le relais livre ce qui est dû
    Alors le journal d'utilisation compte 1 transmission de l'ordonnanceur par le canal "APPLICATION"

  Scénario: CE-02 — un avis que le canal refuse n'est pas une transmission
    Étant donné un avis à remettre sur mobile à "inf.a", canal absent de l'environnement
    Quand le relais livre ce qui est dû
    Alors le journal d'utilisation compte 0 transmission de l'ordonnanceur par le canal "MOBILE"

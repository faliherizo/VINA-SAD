# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-519-service-declare-reconnu-devenu-service-rendu.md (CE-01 à CE-03)
Fonctionnalité: Un service déclaré reconnu devient le service rendu de son occurrence (US-519, critère 8.5, ADR-0135)

  Contexte:
    Étant donné un mandat confié pour Louise et un service de 45 minutes déclaré hier par le partenaire

  Scénario: CE-01 — l'occurrence du jour reçoit son service rendu, journalisé
    Étant donné une occurrence planifiée hier à 9 h pour Louise sur la demande du mandat
    Quand l'équipe rattache le service reconnu
    Alors l'occurrence a un service rendu réalisé de 45 minutes, saisi par "pilote"
    Et le journal compte 1 rattachement de service déclaré pour Louise

  Scénario: CE-02 — redemandé, le rattachement ne crée pas un second service rendu
    Étant donné une occurrence planifiée hier à 9 h pour Louise sur la demande du mandat
    Quand l'équipe rattache le service reconnu
    Et l'équipe rattache le service reconnu
    Alors le journal compte 1 rattachement de service déclaré pour Louise

  Scénario: CE-03 — sans occurrence ce jour-là, le service reste une déclaration
    Quand l'équipe rattache le service reconnu
    Alors aucun service rendu n'est créé

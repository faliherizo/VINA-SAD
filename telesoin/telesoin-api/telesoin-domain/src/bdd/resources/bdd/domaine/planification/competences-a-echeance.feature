# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-582-competences-a-echeance.md
Fonctionnalité: Compétences à échéance (Devis 5.3, 4.1, US-582)
  Une compétence reconnue porte une date de validité facultative, incluse, lue au jour de l'occurrence; échue, elle
  ne qualifie plus et le conflit se signale ou bloque selon la règle de l'établissement. Le relevé des échéances dit
  ce qui échoit dans l'horizon choisi, échu compris.

  Scénario: CE-582-01 — valide jusqu'au jour même de la visite
    Étant donné une intervenante dont le permis est valide jusqu'au "2026-11-24"
    Quand l'assignation à une visite du "2026-11-24" est contrôlée selon la règle par défaut
    Alors aucun conflit n'est relevé

  Scénario: CE-582-02 — échue la veille : signalée, non tenue pour absente
    Étant donné une intervenante dont le permis est valide jusqu'au "2026-11-23"
    Quand l'assignation à une visite du "2026-11-24" est contrôlée selon la règle par défaut
    Alors un seul conflit COMPETENCE_ECHUE de gravité AVERTISSEMENT est relevé

  Scénario: CE-582-03 — la règle de l'établissement exige une dérogation
    Étant donné une intervenante dont le permis est valide jusqu'au "2026-11-23"
    Quand l'assignation à une visite du "2026-11-24" est contrôlée selon une règle où la compétence échue bloque
    Alors un seul conflit COMPETENCE_ECHUE de gravité BLOCAGE est relevé

  Scénario: CE-582-04 — sans date, la compétence ne s'échoit pas
    Étant donné une intervenante dont le permis n'a pas de date de validité
    Quand l'assignation à une visite du "2027-06-01" est contrôlée selon la règle par défaut
    Alors aucun conflit n'est relevé

  Scénario: CE-582-05 — le relevé des échéances à venir, échues comprises
    Étant donné des compétences valides jusqu'au "2026-11-20", au "2026-12-10", au "2027-03-01" et une sans date
    Quand les échéances sont relevées le "2026-11-23" sur 30 jours
    Alors le relevé compte 2 lignes
    Et la ligne 1 est "ECHUE" à -3 jours
    Et la ligne 2 est "A_ECHOIR" à 17 jours

  Scénario: CE-582-06 — une compétence reconnue déjà échue est acceptée
    Quand une compétence valide jusqu'au "2026-01-01" est reconnue le "2026-11-23"
    Alors elle n'est pas valide le "2026-11-23"

  Plan du scénario: CE-582-07 — l'horizon du relevé est borné
    Quand les échéances sont relevées le "2026-11-23" sur <jours> jours
    Alors le relevé est refusé avec le message "entre 1 et 365 jours"

    Exemples:
      | jours |
      | 0     |
      | 366   |

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-405-recurrence-et-conflits-d-assignation.md
Fonctionnalité: Récurrence bornée et conflits d'assignation (Devis 5.2, 5.3, US-405)
  Une intervention récurrente se matérialise en occurrences au fuseau de l'établissement, dans un
  horizon borné; chaque assignation passe des contrôles qui avertissent ou bloquent selon la règle.

  Scénario: CE-01 — une série hebdomadaire bornée par un nombre
    Étant donné une visite de 45 minutes entre 09:00 et 11:00 à compter du "2026-11-24"
    Et une récurrence chaque semaine le mardi et le vendredi pour 4 occurrences
    Quand les occurrences sont matérialisées au fuseau "America/Toronto"
    Alors les occurrences tombent les "2026-11-24, 2026-11-27, 2026-12-01, 2026-12-04" à 09:00

  Scénario: CE-02 — une récurrence sans borne est refusée
    Quand une récurrence quotidienne sans fin est construite
    Alors elle est refusée avec le message "bornée par une date de fin ou par un nombre"

  Scénario: CE-03 — une récurrence de plus d'un an est refusée
    Étant donné une visite de 45 minutes entre 09:00 et 11:00 à compter du "2026-11-24"
    Et une récurrence quotidienne jusqu'à 400 jours plus tard
    Quand les occurrences sont matérialisées au fuseau "America/Toronto"
    Alors elle est refusée avec le message "d'un an au plus"

  Scénario: CE-04 — une assignation compatible
    Étant donné une intervenante disponible, compétente, autorisée et libre
    Quand l'assignation est contrôlée selon la règle par défaut
    Alors aucun conflit n'est relevé

  Plan du scénario: CE-05 à CE-08 — chaque conflit avec sa gravité par défaut
    Étant donné une intervenante disponible, compétente, autorisée et libre
    Mais <situation>
    Quand l'assignation est contrôlée selon la règle par défaut
    Alors un seul conflit <nature> de gravité <gravite> est relevé

    Exemples:
      | situation                                        | nature               | gravite       |
      | elle est déjà assignée à une visite qui chevauche | CHEVAUCHEMENT        | AVERTISSEMENT |
      | la visite tombe hors de ses heures disponibles    | INDISPONIBILITE      | AVERTISSEMENT |
      | il lui manque une compétence requise              | COMPETENCE_MANQUANTE | BLOCAGE       |
      | ses rôles connus ne lui permettent pas la visite  | PERMISSION_MANQUANTE | AVERTISSEMENT |

  Scénario: CE-09 — la règle de l'établissement rend le chevauchement bloquant
    Étant donné une intervenante disponible, compétente, autorisée et libre
    Mais elle est déjà assignée à une visite qui chevauche
    Quand l'assignation est contrôlée selon une règle où le chevauchement bloque
    Alors un seul conflit CHEVAUCHEMENT de gravité BLOCAGE est relevé

  Scénario: CE-10 — un avertissement sans motif attend
    Étant donné un avertissement de chevauchement
    Quand la décision est prise sans motif
    Alors l'assignation attend un motif, sans être bloquée

  Scénario: CE-11 — un avertissement accepté avec son motif
    Étant donné un avertissement de chevauchement
    Quand la décision est prise avec le motif "Seule disponible"
    Alors l'avertissement est rendu pour être consigné

  Scénario: CE-12 — un blocage ne s'accepte pas
    Étant donné un blocage pour compétence manquante
    Quand la décision est prise avec le motif "Urgence"
    Alors l'assignation est bloquée

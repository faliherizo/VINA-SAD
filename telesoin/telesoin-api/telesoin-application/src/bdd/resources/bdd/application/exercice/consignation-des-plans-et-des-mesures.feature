# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-421-consignation-des-plans-et-des-mesures.md
Fonctionnalité: Plans et mesures sous les règles de consignation, types de plan ciblés (Devis 4.1, 4.9, ADR-0056)
  L'administration règle les types de plan et les paramètres mesurés comme les types de note et les
  formulaires; le pilotage cible les types de plan comme les formulaires. Le serveur le vérifie à chaque
  rédaction et à chaque saisie, et dit en clair ce qu'il refuse.

  Contexte:
    Étant donné un établissement dont l'infirmière et la travailleuse sociale ont leur champ d'exercice reconnu

  Scénario: CP-01 — sans règle, la travailleuse sociale ouvre un PTI comme avant
    Quand la travailleuse sociale ouvre un plan de type "PTI"
    Alors le plan est ouvert

  Scénario: CP-02 — un type de plan réservé ne s'ouvre pas hors de son champ
    Étant donné l'administration a réservé le type de plan "PTI" au champ "INFIRMIERE"
    Quand la travailleuse sociale ouvre un plan de type "PTI"
    Alors la rédaction est refusée avec le geste "rédiger ce type de plan d'intervention"
    Et aucun plan n'est ouvert

  Scénario: CP-03 — un type de plan réservé ne se révise que par son champ
    Étant donné la travailleuse sociale a ouvert un plan de type "PTI"
    Et l'administration a réservé le type de plan "PTI" au champ "INFIRMIERE"
    Quand la travailleuse sociale révise ce plan
    Alors la rédaction est refusée avec le geste "rédiger ce type de plan d'intervention"
    Quand l'infirmière révise ce plan
    Alors le plan compte 2 versions

  Scénario: CP-04 — l'écran dit pourquoi un type n'est pas proposé
    Étant donné l'administration a réservé le type de plan "PTI" au champ "INFIRMIERE"
    Quand la travailleuse sociale demande les types de plan proposés
    Alors le type "PTI" ne lui est pas proposé, pour le motif "réservé par l'établissement à d'autres champs d'exercice"

  Scénario: CP-05 — un paramètre réservé ne se saisit que par son champ
    Étant donné l'administration a réservé le paramètre "GLYCEMIE" au champ "INFIRMIERE"
    Quand la travailleuse sociale saisit une glycémie pour l'usagère
    Alors la rédaction est refusée avec le geste "saisir ce paramètre pour un usager"
    Et aucune mesure n'est enregistrée
    Quand l'infirmière saisit une glycémie pour l'usagère
    Alors 1 mesure est enregistrée

  Scénario: CP-06 — un code de formulaire inconnu ne se règle pas
    Quand l'administration réserve le formulaire "GRILLE-CHUT" au champ "INFIRMIERE"
    Alors la règle est refusée : "n'existe pas au catalogue"

  Scénario: CP-07 — un type de plan ciblé n'est ni proposé ni ouvert hors de sa profession
    Étant donné le pilotage a ciblé le type de plan "PI" sur la profession "INFIRMIERE"
    Et la personne qui rédige a la profession "TRAVAILLEUR_SOCIAL"
    Quand la travailleuse sociale demande les types de plan proposés
    Alors le type "PI" ne lui est pas proposé, pour le motif "profession hors de : INFIRMIERE"
    Quand la travailleuse sociale ouvre un plan de type "PI"
    Alors l'ouverture est refusée : "n'est pas proposé dans cette situation"

  Scénario: CP-08 — un code de ciblage inconnu est refusé
    Quand le pilotage cible le type de plan "PTI" sur la profession "PLOMBIER"
    Alors le ciblage est refusé : "PLOMBIER"

# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-630-facturation-des-usagers-court-et-long-terme.md
Fonctionnalité: Facturation des usagers court terme et long terme (US-630, ADR-0250)
  Un usager est facturable s'il a au moins un jour de suivi actif dans le mois, une seule fois, au long terme s'il a
  eu les deux types. Un mois échu se clôt une fois, figé par son empreinte, et se corrige par avoir. L'exploitation ne
  voit que des totaux; l'établissement voit son détail sous pseudonyme.

  Contexte:
    Étant donné l'établissement "SQ-CN" sous contrat de 2027 à 2029, au modèle par usager
    Et la grille de l'an 1 : long terme "120" $, court terme "60 $"

  Scénario: CE-01 — sans type déclaré, l'usager est facturé au long terme
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05"
    Quand l'exploitation lit le relevé de "2027-03"
    Alors le relevé compte 1 facturable au long terme pour "10.00 $"
    Et le relevé compte 0 facturable au court terme
    Et le montant total du relevé est "10.00 $"

  Scénario: CE-02 — court et long terme le même mois : une seule fois, au long terme
    Étant donné un suivi de l'usager 1 ouvert le "2027-02-20" et clos le "2027-03-10", déclaré au court terme
    Et un suivi de l'usager 1 ouvert le "2027-03-15"
    Quand l'exploitation lit le relevé de "2027-03"
    Alors le relevé compte 1 facturable au long terme pour "10.00 $"
    Et le relevé compte 0 facturable au court terme

  Scénario: CE-03 — un court terme de plus de trois mois passe au long terme le mois suivant
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05", déclaré au court terme
    Quand l'exploitation lit le relevé de "2027-04"
    Alors le relevé compte 1 facturable au court terme
    Quand l'exploitation lit le relevé de "2027-05"
    Alors le relevé compte 1 facturable au long terme pour "10.00 $"
    Et le relevé compte 1 usager passé au long terme

  Scénario: CE-04 — un mois entièrement suspendu n'est pas facturé
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05", suspendu du "2027-02-28" au "2027-04-01"
    Quand l'exploitation lit le relevé de "2027-03"
    Alors le relevé compte 0 facturable au long terme
    Et le relevé compte 0 facturable au court terme

  Scénario: CE-05 — un mois non écoulé ne se clôt pas
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05"
    Et nous sommes le "2027-03-31T15:00:00Z"
    Quand l'exploitation clôt "2027-03"
    Alors la facturation refuse le geste : "n'est pas écoulé"

  Scénario: CE-06 — la clôture fige le mois, une seule fois
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05"
    Et nous sommes le "2027-04-02T15:00:00Z"
    Quand l'exploitation clôt "2027-03"
    Alors le relevé de "2027-03" est clos, son empreinte vérifiée
    Quand l'exploitation clôt "2027-03"
    Alors la facturation refuse le geste : "déjà clos"

  Scénario: CE-07 — un avoir corrige le mois clos, sans dépasser son montant
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05"
    Et nous sommes le "2027-04-02T15:00:00Z"
    Et l'exploitation a clos "2027-03"
    Quand l'exploitation émet sur "2027-03" un avoir de "2.50" $ pour "Usager hospitalisé"
    Alors le montant net de "2027-03" est "7.50 $"
    Quand l'exploitation émet sur "2027-03" un avoir de "8.00" $ pour "Trop"
    Alors la facturation refuse le geste : "dépasseraient son montant"
    Et le montant total du relevé est "10.00 $"

  Scénario: CE-08 — l'exploitation ne reçoit jamais le détail
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05"
    Quand l'exploitation demande le détail de "2027-03"
    Alors la facturation refuse le geste : "ne voit que les totaux"

  Scénario: CE-09 — l'administration de l'établissement lit son détail sous pseudonyme
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05"
    Quand l'administration de "SQ-CN" lit le détail de "2027-03"
    Alors le détail compte 1 ligne au long terme, sous un pseudonyme de 16 chiffres, sans l'identifiant de l'usager 1

  Scénario: CE-10 — une intervenante ne lit pas la facturation
    Étant donné un suivi de l'usager 1 ouvert le "2027-01-05"
    Quand une intervenante de "SQ-CN" lit le détail de "2027-03"
    Alors la facturation refuse le geste : "Permission requise absente"

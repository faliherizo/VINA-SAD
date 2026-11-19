# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI9-epurer-selon-le-calendrier.md
Fonctionnalité: Épurer selon le calendrier de conservation (Devis 16.19, ADR-0036)
  L'épuration repère l'échu, le propose, et ne détruit qu'à l'approbation d'une autre personne de
  l'administration, par le moteur de destruction, avec un rapport d'exécution conservé.

  Scénario: CE-01 — rien d'échu, rien à proposer
    Étant donné un usager inscrit le "2020-01-01" dans l'établissement
    Quand "admin.a" propose une épuration
    Alors la demande est refusée avec le message "Rien n'est échu"

  Scénario: CE-02 — l'échu est proposé
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Quand "admin.a" propose une épuration
    Alors une proposition attend une décision avec 1 élément

  Scénario: CE-03 — celle qui propose n'approuve pas
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Et "admin.a" a proposé une épuration
    Quand "admin.a" approuve la proposition
    Alors le geste est refusé faute de droit
    Et l'usager existe encore

  Scénario: CE-04 — une autre personne approuve, le moteur détruit, le rapport reste
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Et "admin.a" a proposé une épuration
    Quand "admin.b" approuve la proposition
    Alors le rapport compte 1 détruit et 0 épargné
    Et l'usager n'existe plus
    Et une instruction de destruction est inscrite au registre

  Scénario: CE-05 — un gel posé depuis la proposition épargne l'usager
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Et "admin.a" a proposé une épuration
    Et "admin.a" a gelé l'usager
    Quand "admin.b" approuve la proposition
    Alors le rapport compte 0 détruit et 1 épargné
    Et l'usager existe encore

  Scénario: CE-06 — un refus motivé ne détruit rien
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Et "admin.a" a proposé une épuration
    Quand "admin.b" refuse la proposition pour le motif "Vérifier le calendrier"
    Alors la proposition est refusée
    Et l'usager existe encore

  Scénario: CE-07 — sans la permission d'approuver
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Et "admin.a" a proposé une épuration
    Quand une intervenante approuve la proposition
    Alors le geste est refusé faute de droit

  Scénario: CE-08 — une seule proposition en attente
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Et "admin.a" a proposé une épuration
    Quand "admin.b" propose une épuration
    Alors la demande est refusée avec le message "attend déjà"

  Scénario: CE-09 — l'ordonnanceur propose, sans détruire
    Étant donné la règle du dossier de l'établissement à 24 mois après l'inscription
    Et un usager inscrit le "2020-01-01" dans l'établissement
    Quand l'ordonnanceur passe
    Alors une proposition attend une décision avec 1 élément
    Et l'usager existe encore

  Scénario: CE-10 — un gel se lève avec motif et autorité
    Étant donné un usager inscrit le "2020-01-01" dans l'établissement
    Et "admin.a" a gelé l'usager
    Quand "admin.b" lève le gel sans nommer d'autorité
    Alors la demande est refusée avec le message "autorité"

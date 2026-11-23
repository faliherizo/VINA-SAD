# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-409-recevoir-les-changements-de-situation.md
Fonctionnalité: Changements de situation reçus par HL7 v2 (Devis 5.4, 19.4 à 19.6, US-409)
  Un système source autorisé envoie des messages ADT; le moteur d'interface les consigne, déjoue les doublons et
  accuse; une hospitalisation devient une alerte à l'équipe, qui suspend les services ou écarte l'alerte.

  Contexte:
    Étant donné le flux "adt-chu" qui autorise "DCI_CHU"
    Et Louise, qui porte l'identifiant source "R-77"

  Scénario: CE-01 — une hospitalisation reçue devient une alerte à l'équipe
    Quand "DCI_CHU" envoie l'admission "M-1" du patient "R-77"
    Alors l'accusé est "AA"
    Et un changement "Hospitalisation" de Louise attend la décision de l'équipe

  Scénario: CE-02 — le même message réémis est un doublon, sans second changement
    Étant donné "DCI_CHU" a envoyé l'admission "M-1" du patient "R-77"
    Quand "DCI_CHU" envoie l'admission "M-1" du patient "R-77"
    Alors l'accusé est "AA"
    Et le message "M-1" compte 1 doublon
    Et 1 changement de situation attend la décision de l'équipe

  Scénario: CE-03 — un patient que personne ne porte laisse le message en erreur
    Quand "DCI_CHU" envoie l'admission "M-2" du patient "R-99"
    Alors l'accusé est "AE" avec l'erreur "204" au segment "PID"
    Et le message "M-2" est "EN_ERREUR"
    Et aucun changement de situation n'attend de décision

  Scénario: CE-04 — le message en erreur se reprend une fois l'identifiant porté
    Étant donné "DCI_CHU" a envoyé l'admission "M-2" du patient "R-99"
    Et Paul, qui porte l'identifiant source "R-99"
    Quand le pilote reprend le message "M-2"
    Alors le message "M-2" est "TRAITE"
    Et un changement "Hospitalisation" de Paul attend la décision de l'équipe

  Scénario: CE-05 — une source non autorisée est rejetée, et le rejet consigné
    Quand "AUTRE" envoie l'admission "M-3" du patient "R-77"
    Alors l'accusé est "AR" et dit "non autorisée"
    Et le message "M-3" est "REJETE"
    Et aucun changement de situation n'attend de décision

  Scénario: CE-06 — le pilote suspend les services à la suite d'une hospitalisation
    Étant donné "DCI_CHU" a envoyé l'admission "M-1" du patient "R-77"
    Quand le pilote suspend les services du changement de Louise
    Alors le changement de Louise est décidé "SUSPENDU" et nomme la suspension

  Scénario: CE-07 — une alerte ne s'écarte pas sans motif
    Étant donné "DCI_CHU" a envoyé l'admission "M-1" du patient "R-77"
    Quand le pilote écarte le changement de Louise sans motif
    Alors côté situations, le geste est refusé par la règle "exige un motif"

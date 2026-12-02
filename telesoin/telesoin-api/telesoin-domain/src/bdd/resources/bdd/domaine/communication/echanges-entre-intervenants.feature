# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-581-echanges-entre-intervenants.md
@US-581
Fonctionnalité: Échanges sécurisés entre intervenants et avec les partenaires (US-581, addenda 1 Q35)
  Les intervenants échangent en groupe d'équipe, en groupe transverse et à deux; un partenaire n'entre que dans un
  groupe transverse où l'établissement l'invite. Chacun ne lit que ce qui lui est destiné, pendant qu'il participe.

  Contexte:
    Étant donné le comité d'échanges « Plaies complexes » modéré par Mme Gagnon, où M. Roy entre à 10 minutes

  Scénario: CE-01 — on ne lit que ce qui a été écrit pendant qu'on participait
    Étant donné Mme Gagnon écrit "Avant l'arrivée" dans le comité à 5 minutes
    Et Mme Gagnon écrit "Après l'arrivée" dans le comité à 20 minutes
    Alors M. Roy lit dans le comité "Après l'arrivée" seulement

  Scénario: CE-02 — une réponse privée n'est lue que de son destinataire et de son auteur
    Étant donné Mme Tiers entre au comité à 15 minutes
    Quand Mme Gagnon répond en privé à M. Roy "Pour vous seul" à 20 minutes
    Alors M. Roy lit dans le comité "Pour vous seul" seulement
    Et Mme Tiers ne lit rien dans le comité

  Scénario: CE-03 — l'adresse se juge avant l'envoi
    Quand M. Roy répond en privé à Mme Tiers "Hors du fil" à 20 minutes
    Alors l'échange est refusé : "Une réponse privée s'adresse à une personne qui participe au fil."

  Scénario: CE-04 — l'auteur modifie, les versions restent
    Étant donné M. Roy écrit "Visite à 10 h" dans le comité à 20 minutes
    Quand M. Roy corrige son message en "Visite à 11 h" à 25 minutes
    Alors le message en vigueur dit "Visite à 11 h", et ses versions sont "Visite à 10 h|Visite à 11 h"

  Scénario: CE-05 — seul l'auteur modifie
    Étant donné M. Roy écrit "Visite à 10 h" dans le comité à 20 minutes
    Quand Mme Gagnon corrige le message en "Visite à midi" à 25 minutes
    Alors l'échange est refusé : "Seul l'auteur modifie son message."

  Scénario: CE-06 — un modérateur supprime, la place reste
    Étant donné M. Roy écrit "Erreur de fil" dans le comité à 20 minutes
    Quand Mme Gagnon supprime le message à 25 minutes
    Alors le message est supprimé par "inf.gagnon", sa place gardée
    Et Mme Gagnon a 0 message non lu dans le comité

  Scénario: CE-07 — l'auteur voit qui a reçu et qui a lu
    Étant donné Mme Tiers entre au comité à 15 minutes
    Et Mme Gagnon écrit "Rencontre à 14 h" dans le comité à 20 minutes
    Quand M. Roy a reçu le message et Mme Tiers l'a lu
    Alors l'acheminement compte 2 destinataires, 2 reçus et 1 lu

  Scénario: CE-08 — les réactions forment un ensemble fermé
    Quand on réagit "coeur"
    Alors l'échange est refusé : "Réaction inconnue : choisissez parmi pouce, fait, merci, regarde."

  Scénario: CE-09 — seul un modérateur tient la liste
    Quand M. Roy invite Mme Tiers au comité à 20 minutes
    Alors l'échange est refusé : "Seul un modérateur du groupe en tient la liste."

  Scénario: CE-10 — un partenaire participe, il ne modère pas
    Quand Mme Gagnon invite le partenaire « eesad.julie » comme modérateur à 20 minutes
    Alors l'échange est refusé : "Un partenaire participe à un groupe, il ne le modère pas."

  Scénario: CE-11 — le dernier modérateur ne part pas
    Quand Mme Gagnon quitte le comité à 20 minutes
    Alors l'échange est refusé : "Le dernier modérateur ne quitte pas le groupe : nommez-en un autre d'abord."

  Scénario: CE-12 — un seul fil à deux actif; archivé, il ne se rouvre pas
    Étant donné un fil à deux entre M. Roy et Mme Gagnon
    Alors le fil à deux entre Mme Gagnon et M. Roy est celui-là
    Quand Mme Gagnon archive le fil à deux à 30 minutes
    Alors aucun fil à deux actif ne relie M. Roy et Mme Gagnon

  Scénario: CE-13 — le dernier qui part termine l'appel
    Étant donné Mme Gagnon lance un appel du comité à 20 minutes
    Quand M. Roy rejoint l'appel à 21 minutes
    Et Mme Gagnon quitte l'appel à 31 minutes
    Et M. Roy quitte l'appel à 31 minutes
    Alors l'appel est "TERMINE", 600 secondes parlées

  Scénario: CE-14 — une sonnerie sans réponse expire
    Étant donné Mme Gagnon lance un appel du comité à 20 minutes
    Quand on constate l'appel à 22 minutes
    Alors l'appel est "MANQUE", 0 secondes parlées

  Scénario: CE-15 — le groupe d'une équipe suit ses membres
    Quand le groupe de l'équipe « SAD Est » se compose de "inf.roy|inf.gagnon"
    Alors M. Roy et Mme Gagnon participent au groupe d'équipe

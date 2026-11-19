# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI12-points-d-entree-du-soutien.md
Fonctionnalité: Points d'entrée de l'accès de soutien (Devis 16.7, ADR-0037)
  Le soutien de la plateforme demande et lit sous un accès en cours; l'administration de
  l'établissement voit, décide et consulte les actes. Application démarrée, PostgreSQL réel.

  Contexte:
    Étant donné un établissement neuf pour le soutien

  # POST /api/exploitation/etablissements/{code}/soutien
  Scénario: CE-01 — le soutien demande un accès
    Quand le soutien demande 4 heures de "CONFIGURATION" à l'établissement
    Alors le soutien reçoit la réponse 201
    Et l'accès est « En attente »
    Et le journal de l'établissement compte l'acte "DEMANDER_UN_ACCES_DE_SOUTIEN" par la plateforme

  Scénario: CE-02 — une demande sans motif est refusée à la frontière
    Quand le soutien demande un accès sans motif
    Alors le soutien reçoit la réponse 400

  Scénario: CE-03 — l'administration de l'établissement ne demande pas
    Quand l'administration de l'établissement demande un accès de soutien chez elle
    Alors le soutien reçoit la réponse 403

  Scénario: CE-04 — un établissement inconnu est introuvable
    Quand le soutien demande un accès à un établissement inconnu
    Alors le soutien reçoit la réponse 404

  Scénario: CE-05 — la durée dépasse le plafond de l'établissement
    Quand le soutien demande 9 heures de "CONFIGURATION" à l'établissement
    Alors le soutien reçoit la réponse 422

  # GET /api/exploitation/soutien
  Scénario: CE-06 — le soutien suit ses demandes
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand le soutien liste les accès de soutien
    Alors le soutien reçoit la réponse 200
    Et la liste contient l'accès

  Scénario: CE-07 — l'administration d'un établissement ne lit pas le registre de l'exploitation
    Quand l'administration de l'établissement liste les accès de l'exploitation
    Alors le soutien reçoit la réponse 403

  # GET /api/administration/soutien/acces
  Scénario: CE-08 — l'établissement voit la demande
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand l'administration de l'établissement liste ses accès de soutien
    Alors le soutien reçoit la réponse 200
    Et la liste contient l'accès « En attente »

  Scénario: CE-09 — une intervenante ne voit pas les accès
    Quand une intervenante liste les accès de soutien
    Alors le soutien reçoit la réponse 403

  # POST /api/administration/soutien/acces/{acces}/approbation
  Scénario: CE-10 — l'établissement approuve
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand l'administration de l'établissement approuve l'accès pour 2 heures
    Alors le soutien reçoit la réponse 200
    Et l'accès est « En cours » avec une échéance

  Scénario: CE-11 — approuver pour 0 heure est refusé à la frontière
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand l'administration de l'établissement approuve l'accès pour 0 heures
    Alors le soutien reçoit la réponse 400

  Scénario: CE-12 — une intervenante n'approuve pas
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand une intervenante approuve l'accès de soutien
    Alors le soutien reçoit la réponse 403

  Scénario: CE-13 — l'administration d'un autre établissement n'approuve pas
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand l'administration d'un autre établissement approuve l'accès
    Alors le soutien reçoit la réponse 404

  Scénario: CE-14 — une demande refusée ne s'approuve plus
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Et l'administration de l'établissement a refusé l'accès
    Quand l'administration de l'établissement approuve l'accès pour 2 heures
    Alors le soutien reçoit la réponse 422

  # POST /api/administration/soutien/acces/{acces}/refus
  Scénario: CE-15 — l'établissement refuse avec un motif
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand l'administration de l'établissement refuse l'accès au motif "Aucun billet ouvert chez nous"
    Alors le soutien reçoit la réponse 200
    Et l'accès est « Refusé »

  Scénario: CE-16 — un refus sans motif est refusé à la frontière
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand l'administration de l'établissement refuse l'accès au motif ""
    Alors le soutien reçoit la réponse 400

  Scénario: CE-17 — une intervenante ne refuse pas
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand une intervenante refuse l'accès de soutien
    Alors le soutien reçoit la réponse 403

  Scénario: CE-18 — l'administration d'un autre établissement ne refuse pas
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand l'administration d'un autre établissement refuse l'accès
    Alors le soutien reçoit la réponse 404

  # POST /api/administration/soutien/acces/{acces}/revocation
  Scénario: CE-19 — l'établissement révoque un accès en cours
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand l'administration de l'établissement révoque l'accès au motif "Intervention close"
    Alors le soutien reçoit la réponse 200
    Et l'accès est « Révoqué »

  Scénario: CE-20 — une révocation sans motif est refusée à la frontière
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand l'administration de l'établissement révoque l'accès au motif ""
    Alors le soutien reçoit la réponse 400

  Scénario: CE-21 — une intervenante ne révoque pas
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand une intervenante révoque l'accès de soutien
    Alors le soutien reçoit la réponse 403

  Scénario: CE-22 — l'administration d'un autre établissement ne révoque pas
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand l'administration d'un autre établissement révoque l'accès
    Alors le soutien reçoit la réponse 404

  # GET /api/exploitation/etablissements/{code}/soutien/{acces}/configuration
  Scénario: CE-23 — le soutien lit la configuration sous un accès en cours
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand le soutien lit la configuration sous l'accès
    Alors le soutien reçoit la réponse 200
    Et la configuration lue comprend le module "plateforme"
    Et l'accès compte 1 acte au registre
    Et le journal de l'établissement compte l'acte "LIRE_LA_CONFIGURATION_SOUS_SOUTIEN" par la plateforme

  Scénario: CE-24 — rien n'est lisible avant l'approbation
    Étant donné le soutien a demandé 4 heures de "CONFIGURATION"
    Quand le soutien lit la configuration sous l'accès
    Alors le soutien reçoit la réponse 403
    Et l'accès compte 0 acte au registre

  Scénario: CE-25 — un accès échu est refusé à la requête
    Étant donné un accès de soutien approuvé il y a 10 heures pour 2 heures
    Quand le soutien lit la configuration sous l'accès
    Alors le soutien reçoit la réponse 403

  Scénario: CE-26 — un accès inconnu est introuvable
    Quand le soutien lit la configuration sous un accès inconnu
    Alors le soutien reçoit la réponse 404

  Scénario: CE-27 — un identifiant d'accès mal formé est refusé à la frontière
    Quand le soutien lit la configuration sous l'accès "pas-un-identifiant"
    Alors le soutien reçoit la réponse 400

  # GET /api/exploitation/etablissements/{code}/soutien/{acces}/journal
  Scénario: CE-28 — le soutien lit le journal sans l'usager concerné
    Étant donné un accès de soutien en cours de portée "JOURNAL"
    Quand le soutien lit le journal sous l'accès
    Alors le soutien reçoit la réponse 200
    Et aucune entrée lue ne nomme d'usager

  Scénario: CE-29 — une date mal formée est refusée à la frontière
    Étant donné un accès de soutien en cours de portée "JOURNAL"
    Quand le soutien lit le journal sous l'accès depuis le "pas-une-date"
    Alors le soutien reçoit la réponse 400

  Scénario: CE-30 — l'accès ne couvre pas le journal
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand le soutien lit le journal sous l'accès
    Alors le soutien reçoit la réponse 403

  Scénario: CE-31 — l'accès ne vaut pas pour un autre établissement
    Étant donné un accès de soutien en cours de portée "JOURNAL"
    Quand le soutien lit le journal d'un autre établissement sous l'accès
    Alors le soutien reçoit la réponse 404

  # GET /api/administration/soutien/acces/{acces}/actes
  Scénario: CE-32 — l'établissement voit les actes faits
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Et le soutien a lu la configuration sous l'accès
    Quand l'administration de l'établissement consulte les actes de l'accès
    Alors le soutien reçoit la réponse 200
    Et la réponse compte 1 acte de portée "CONFIGURATION"

  Scénario: CE-33 — une intervenante ne voit pas les actes
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand une intervenante consulte les actes de l'accès
    Alors le soutien reçoit la réponse 403

  Scénario: CE-34 — l'administration d'un autre établissement ne voit pas les actes
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand l'administration d'un autre établissement consulte les actes de l'accès
    Alors le soutien reçoit la réponse 404

  # GET /api/administration/soutien/acces/en-cours
  Scénario: CE-35 — la bannière de l'établissement lit les accès en cours
    Étant donné un accès de soutien en cours de portée "CONFIGURATION"
    Quand l'administration de l'établissement lit les accès en cours
    Alors le soutien reçoit la réponse 200
    Et la réponse compte 1 accès en cours

  Scénario: CE-36 — une intervenante ne lit pas les accès en cours
    Quand une intervenante lit les accès de soutien en cours
    Alors le soutien reçoit la réponse 403

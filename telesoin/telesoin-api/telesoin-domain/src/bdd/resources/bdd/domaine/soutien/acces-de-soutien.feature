# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI12-acces-de-soutien.md
Fonctionnalité: Accès de soutien encadré (Devis 16.7, ADR-0037)
  Le soutien de la plateforme demande un accès motivé, borné et limité à une portée; l'établissement
  l'autorise, le refuse ou le révoque; l'accès s'éteint de lui-même et se vérifie à chaque usage.

  Contexte:
    Étant donné un établissement dont le plafond d'accès de soutien est de 8 heures

  Scénario: CE-01 — une demande n'ouvre rien
    Quand "soutien.a" demande 4 heures pour la portée "CONFIGURATION" à "2026-11-19T15:00:00Z"
    Alors l'accès est "EN_ATTENTE" à "2026-11-19T15:30:00Z"

  Scénario: CE-02 — la durée demandée ne dépasse pas le plafond
    Quand "soutien.a" demande 12 heures pour la portée "CONFIGURATION" à "2026-11-19T15:00:00Z"
    Alors la demande est refusée par une règle contenant "plafond"

  Plan du scénario: CE-03 — une demande se motive, cite son billet et nomme sa portée
    Quand "soutien.a" demande un accès au motif "<motif>", billet "<billet>", portée "<portee>"
    Alors la demande est refusée par une règle contenant "<raison>"

    Exemples:
      | motif              | billet  | portee        | raison           |
      |                    | BIL-101 | CONFIGURATION | se motive        |
      | Diagnostic d'envoi |         | CONFIGURATION | cite son billet  |
      | Diagnostic d'envoi | BIL-101 |               | au moins une     |

  Scénario: CE-04 — le demandeur n'approuve pas sa propre demande
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T15:00:00Z"
    Quand "soutien.a" approuve l'accès à "2026-11-19T15:10:00Z"
    Alors la décision est refusée pour accès

  Scénario: CE-05 — l'accès court de l'approbation, pour la durée accordée
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Quand "admin.b" approuve l'accès à "2026-11-19T10:00:00Z"
    Alors l'accès est "EN_COURS" à "2026-11-19T13:59:00Z"
    Et l'accès prend fin à "2026-11-19T14:00:00Z"

  Scénario: CE-06 — l'établissement accorde moins que demandé
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Quand "admin.b" approuve l'accès pour 2 heures à "2026-11-19T10:00:00Z"
    Alors l'accès prend fin à "2026-11-19T12:00:00Z"

  Scénario: CE-07 — on n'accorde pas plus que demandé
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Quand "admin.b" approuve l'accès pour 6 heures à "2026-11-19T10:00:00Z"
    Alors la décision est refusée par une règle contenant "de 1 à 4 h"

  Scénario: CE-08 — l'accès expire de lui-même
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Et "admin.b" a approuvé l'accès à "2026-11-19T10:00:00Z"
    Alors l'accès est "EXPIRE" à "2026-11-19T14:00:00Z"

  Scénario: CE-09 — l'établissement révoque un accès en cours
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Et "admin.b" a approuvé l'accès à "2026-11-19T10:00:00Z"
    Quand "admin.b" révoque l'accès au motif "Intervention terminée" à "2026-11-19T11:00:00Z"
    Alors l'accès est "REVOQUE" à "2026-11-19T11:00:00Z"
    Et l'accès prend fin à "2026-11-19T11:00:00Z"

  Scénario: CE-10 — le refus clôt la demande
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Quand "admin.b" refuse l'accès au motif "Pas de billet ouvert chez nous" à "2026-11-19T10:00:00Z"
    Alors l'accès est "REFUSE" à "2026-11-19T10:30:00Z"
    Et "soutien.a" ne peut pas lire "CONFIGURATION" à "2026-11-19T10:30:00Z"

  Scénario: CE-11 — une demande ne se décide qu'une fois
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Et "admin.b" a refusé l'accès à "2026-11-19T10:00:00Z"
    Quand "admin.c" approuve l'accès à "2026-11-19T10:05:00Z"
    Alors la décision est refusée par une règle contenant "déjà décidée"

  Scénario: CE-12 — l'usage d'un accès en cours produit un acte rattaché
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Et "admin.b" a approuvé l'accès à "2026-11-19T10:00:00Z"
    Quand "soutien.a" lit "CONFIGURATION" à "2026-11-19T10:30:00Z"
    Alors un acte du soutien est rattaché à l'accès, portée "CONFIGURATION"

  Scénario: CE-13 — l'accès se limite à sa portée
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Et "admin.b" a approuvé l'accès à "2026-11-19T10:00:00Z"
    Alors "soutien.a" ne peut pas lire "JOURNAL" à "2026-11-19T10:30:00Z"

  Scénario: CE-14 — l'accès est personnel au demandeur
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Et "admin.b" a approuvé l'accès à "2026-11-19T10:00:00Z"
    Alors "soutien.z" ne peut pas lire "CONFIGURATION" à "2026-11-19T10:30:00Z"

  Scénario: CE-15 — après l'échéance, plus rien n'est permis
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Et "admin.b" a approuvé l'accès à "2026-11-19T10:00:00Z"
    Alors "soutien.a" ne peut pas lire "CONFIGURATION" à "2026-11-19T14:00:00Z"

  Scénario: CE-16 — l'échéance se lit au calendrier de l'établissement
    Étant donné "soutien.a" a demandé 2 heures pour la portée "CONFIGURATION" à "2026-11-19T14:00:00Z"
    Et "admin.b" a approuvé l'accès à "2026-11-19T15:00:00Z"
    Alors l'échéance au fuseau "America/Toronto" est "2026-11-19T12:00"

  Scénario: CE-17 — on ne révoque qu'un accès en cours
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Quand "admin.b" révoque l'accès au motif "Par prudence" à "2026-11-19T10:00:00Z"
    Alors la décision est refusée par une règle contenant "Seul un accès en cours"

  Scénario: CE-18 — un refus se motive
    Étant donné "soutien.a" a demandé 4 heures pour la portée "CONFIGURATION" à "2026-11-19T09:00:00Z"
    Quand "admin.b" refuse l'accès au motif "" à "2026-11-19T10:00:00Z"
    Alors la décision est refusée par une règle contenant "se motive"

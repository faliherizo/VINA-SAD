# language: fr
# Cas d'essai : src/bdd/cas-d-essai/TI12-acces-de-soutien.md
Fonctionnalité: Accès de soutien encadré — demande, décision et usage (Devis 16.7, ADR-0037)
  Le soutien de la plateforme demande; l'établissement visé décide et voit ce qui est fait; chaque
  lecture sous l'accès est vérifiée à la requête, rattachée à l'accès et journalisée.

  Scénario: CE-01 — la demande vient du soutien de la plateforme
    Quand le soutien "soutien.a" demande 4 heures de "CONFIGURATION" pour l'établissement "SQ-CN"
    Alors l'accès demandé est « En attente » pour l'établissement "SQ-CN"

  Scénario: CE-02 — seule l'exploitation demande
    Quand l'administration de l'établissement demande un accès de soutien
    Alors la demande est refusée faute de droit

  Scénario: CE-03 — on ne demande que pour un établissement inscrit
    Quand le soutien "soutien.a" demande 4 heures de "CONFIGURATION" pour l'établissement "99"
    Alors la demande est introuvable pour le soutien

  Scénario: CE-04 — le plafond est celui de l'établissement visé
    Étant donné l'établissement "SQ-CN" a fixé son plafond d'accès de soutien à 2 heures
    Quand le soutien "soutien.a" demande 4 heures de "CONFIGURATION" pour l'établissement "SQ-CN"
    Alors la demande est refusée par la règle « plafond »

  Scénario: CE-05 — l'établissement autorise
    Étant donné le soutien "soutien.a" a demandé 4 heures de "CONFIGURATION" pour l'établissement "SQ-CN"
    Quand l'administration "admin.b" de l'établissement "SQ-CN" approuve l'accès
    Alors l'accès demandé est « En cours » avec une échéance au fuseau "America/Toronto"

  Scénario: CE-06 — une administration ne décide que pour son établissement
    Étant donné le soutien "soutien.a" a demandé 4 heures de "CONFIGURATION" pour l'établissement "SQ-AT"
    Quand l'administration "admin.b" de l'établissement "SQ-CN" approuve l'accès
    Alors la demande est introuvable pour le soutien

  Scénario: CE-07 — la décision exige sa permission
    Étant donné le soutien "soutien.a" a demandé 4 heures de "CONFIGURATION" pour l'établissement "SQ-CN"
    Quand une intervenante de l'établissement approuve l'accès
    Alors la demande est refusée faute de droit

  Scénario: CE-08 — la lecture permise est rattachée à l'accès
    Étant donné un accès de soutien en cours pour "soutien.a", portée "CONFIGURATION", à l'établissement "SQ-CN"
    Quand le soutien "soutien.a" lit la configuration de l'établissement "SQ-CN"
    Alors les paramètres de la plateforme sont rendus
    Et 1 acte du soutien est rattaché à l'accès

  Scénario: CE-09 — refus par défaut tant que rien n'est approuvé
    Étant donné le soutien "soutien.a" a demandé 4 heures de "CONFIGURATION" pour l'établissement "SQ-CN"
    Quand le soutien "soutien.a" lit la configuration de l'établissement "SQ-CN"
    Alors la demande est refusée faute de droit
    Et 0 acte du soutien est rattaché à l'accès

  Scénario: CE-10 — le soutien voit les actes, non les usagers
    Étant donné un accès de soutien en cours pour "soutien.a", portée "JOURNAL", à l'établissement "SQ-CN"
    Et une consultation de dossier inscrite au journal de l'établissement "SQ-CN"
    Quand le soutien "soutien.a" lit le journal de l'établissement "SQ-CN"
    Alors le journal lu compte 1 entrée sans usager
    Et 1 acte du soutien est rattaché à l'accès

  Scénario: CE-11 — l'autorisation se vérifie à chaque requête
    Étant donné un accès de soutien en cours pour "soutien.a", portée "CONFIGURATION", à l'établissement "SQ-CN"
    Quand 5 heures passent
    Et le soutien "soutien.a" lit la configuration de l'établissement "SQ-CN"
    Alors la demande est refusée faute de droit

  Scénario: CE-12 — la révocation prend effet à la requête suivante
    Étant donné un accès de soutien en cours pour "soutien.a", portée "CONFIGURATION", à l'établissement "SQ-CN"
    Quand l'administration "admin.b" de l'établissement "SQ-CN" révoque l'accès au motif "Intervention close"
    Et le soutien "soutien.a" lit la configuration de l'établissement "SQ-CN"
    Alors la demande est refusée faute de droit

  Scénario: CE-13 — l'accès vaut pour son seul établissement
    Étant donné un accès de soutien en cours pour "soutien.a", portée "CONFIGURATION", à l'établissement "SQ-CN"
    Quand le soutien "soutien.a" lit la configuration de l'établissement "SQ-AT"
    Alors la demande est introuvable pour le soutien

  Scénario: CE-14 — l'établissement voit ce qui a été fait
    Étant donné un accès de soutien en cours pour "soutien.a", portée "CONFIGURATION", à l'établissement "SQ-CN"
    Et le soutien "soutien.a" a lu deux fois la configuration de l'établissement "SQ-CN"
    Quand l'administration "admin.b" de l'établissement "SQ-CN" consulte les actes de l'accès
    Alors elle voit 2 actes de portée "CONFIGURATION"

  Scénario: CE-15 — l'établissement est averti des accès en cours
    Étant donné un accès de soutien en cours pour "soutien.a", portée "CONFIGURATION", à l'établissement "SQ-CN"
    Et le soutien "soutien.b" a demandé 2 heures de "JOURNAL" pour l'établissement "SQ-CN"
    Quand l'administration "admin.b" de l'établissement "SQ-CN" consulte les accès en cours
    Alors elle voit 1 accès en cours, avec son échéance

  Scénario: CE-16 — le soutien suit ses demandes
    Étant donné le soutien "soutien.a" a demandé 4 heures de "CONFIGURATION" pour l'établissement "SQ-CN"
    Et le soutien "soutien.a" a demandé 2 heures de "JOURNAL" pour l'établissement "SQ-AT"
    Quand le soutien liste ses accès
    Alors il voit 2 accès « En attente »

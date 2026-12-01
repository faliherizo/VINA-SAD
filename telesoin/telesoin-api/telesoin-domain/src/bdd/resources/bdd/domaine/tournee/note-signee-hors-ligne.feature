# language: fr
# Cas d'essai : src/bdd/cas-d-essai/US-555-note-signee-hors-ligne.md
Fonctionnalité: La note signée hors ligne, vérifiée à la réception (addenda 1 Q24, Devis 4.8, 6.8, 6.9, US-555)
  L'intervenante signe sa note sur l'appareil, sans réseau : son compte, l'heure de l'appareil et l'empreinte du
  contenu sont figés. Au retour du réseau, le serveur ne reçoit la note que si celle qui la transmet l'a signée, à un
  instant plausible, sur le contenu reçu; il garde l'heure de l'appareil à côté de la sienne.

  Contexte:
    Étant donné l'intervention de Louise le 20 novembre 2026 à 14 h UTC, documentée par inf.tremblay

  Scénario: CE-01 — la note intacte est reçue, et son attestation garde les deux instants
    Étant donné la note signée sur l'appareil à "2026-11-20T14:05:00Z"
    Quand "inf.tremblay" la transmet à "2026-11-21T08:00:00Z"
    Alors la note est reçue
    Et l'attestation dit signée à "2026-11-20T14:05:00Z" selon l'appareil et reçue à "2026-11-21T08:00:00Z"

  Scénario: CE-02 — un texte modifié après la signature est refusé
    Étant donné la note signée sur l'appareil à "2026-11-20T14:05:00Z"
    Et le texte de la note modifié ensuite en "Bain donné, plaie au talon."
    Quand "inf.tremblay" la transmet à "2026-11-21T08:00:00Z"
    Alors la note est refusée parce que "modifiée après sa signature"

  Scénario: CE-03 — seule la signataire transmet sa note
    Étant donné la note signée sur l'appareil à "2026-11-20T14:05:00Z"
    Quand "inf.gagnon" la transmet à "2026-11-21T08:00:00Z"
    Alors la note est refusée parce que "seule cette personne peut la transmettre"

  Scénario: CE-04 — une horloge d'appareil en avance date la signature dans l'avenir
    Étant donné la note signée sur l'appareil à "2026-11-20T14:20:00Z"
    Quand "inf.tremblay" la transmet à "2026-11-20T14:10:00Z"
    Alors la note est refusée parce que "datée dans l'avenir"

  Scénario: CE-05 — une horloge d'appareil en retard signe avant l'intervention
    Étant donné la note signée sur l'appareil à "2026-11-20T13:50:00Z"
    Quand "inf.tremblay" la transmet à "2026-11-21T08:00:00Z"
    Alors la note est refusée parce que "signée avant l'intervention"

  Scénario: CE-06 — session échue puis rouverte : la note attend le réseau et reste celle de sa signataire
    Étant donné la note signée sur l'appareil à "2026-11-20T14:05:00Z"
    Quand "inf.tremblay" la transmet à "2026-11-22T14:05:00Z"
    Alors la note est reçue
    Et le délai de transmission est de 48 heures

  Scénario: CE-07 — une empreinte tronquée est refusée
    Étant donné la note signée sur l'appareil à "2026-11-20T14:05:00Z" avec une empreinte tronquée
    Quand "inf.tremblay" la transmet à "2026-11-21T08:00:00Z"
    Alors la note est refusée parce que "64 chiffres hexadécimaux"

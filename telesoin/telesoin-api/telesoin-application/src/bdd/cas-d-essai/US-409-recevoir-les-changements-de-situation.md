# Cas d'essai — US-409 : recevoir les changements de situation par HL7 v2 (application)

- **Exigences** : Devis 5.4 — « recevoir ou identifier, lorsque l'interface est disponible, à partir des systèmes
  sources autorisés, les changements de situation […] via une alerte »; 19.4 — identification de la source (MSH-3),
  statut de transmission, traitement des erreurs; 19.5 — rejets, reprises et doublons sans perte, idempotent;
  19.6 — ACK/NACK avec description détaillée.
- **Objets essayés** : `MoteurHl7`, `SignalerLesChangementsDeSituation`, `GererLesChangementsDeSituation` (ADR-0063),
  sur doubles en mémoire (journal d'interface, changements, usagers).
- **Fonctionnalités** : `src/bdd/resources/bdd/application/interfacage/changements-de-situation.feature` (CE-01 à CE-07),
  `transmission-iclsc.feature` (CE-08, CE-09; ADR-0064), `versement-au-dci.feature` (CE-10, CE-11; ADR-0066).
- **Données** : le flux « adt-chu » autorise l'application émettrice « DCI_CHU »; Louise porte l'identifiant source
  « R-77 » du système « ICLSC ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le flux « adt-chu » et Louise | DCI_CHU envoie l'admission (ADT^A01, patient hospitalisé) de R-77 | Accusé AA; un changement « Hospitalisation » de Louise attend la décision de l'équipe | 5.4 : reçu, rapproché, alerte; 19.6 : ACK |
| CE-02 | L'admission de CE-01 reçue | DCI_CHU réémet le même message | Même accusé AA; le message compte un doublon; un seul changement | 19.5 : idempotent, doublon sans retraitement |
| CE-03 | Le flux « adt-chu » | DCI_CHU envoie l'admission de R-99, que personne ne porte | Accusé AE, erreur 204, segment PID; le message est en erreur; aucun changement | 19.4 et 19.6 : statut et erreur détaillée |
| CE-04 | Le message de CE-03 en erreur | Paul porte désormais R-99; le pilote reprend le message | Le message est traité; un changement de Paul attend la décision | 19.5 : reprise sans perte |
| CE-05 | Le flux « adt-chu » | « AUTRE » envoie une admission | Accusé AR « non autorisée »; le message est consigné, rejeté; aucun changement | 19.4 : source identifiée et contrôlée |
| CE-06 | Le changement de CE-01 | Le pilote suspend les services de Louise à compter de demain | Le changement est décidé « SUSPENDU » et nomme la suspension | 5.4 → 5.11 : suspension proposée, décidée par l'équipe |
| CE-07 | Le changement de CE-01 | Le pilote l'écarte sans motif | Refus « exige un motif » | Une alerte ne s'écarte pas sans raison |
| CE-08 | Une ouverture et une intervention de Louise, qui porte l'identifiant I-CLSC « ICLSC-77 » | Passage de la transmission à I-CLSC | Un lot TSI1 déposé porte les 2 faits sous « ICLSC-77 »; il est consigné traité; un second passage ne dépose rien | 2.6 : transmis une fois; 19.3 : dépôt de fichier |
| CE-09 | Une ouverture de Louise; le serveur de dépôt injoignable | Deux passages, le serveur revenu au second | Le lot reste en erreur, conservé; le second passage le redépose à l'identique | 19.5 : reprise sans perte; 19.6 : pas de perte silencieuse |
| CE-10 | Une note d'intervention consignée pour Louise | Passage du versement au DCI, qui accuse AA | Un message MDM^T02 porte la note sous le NAM de Louise; il est « TRAITE »; un second passage n'émet rien | 19.10 : données cliniques versées au DCI |
| CE-11 | Une note consignée; le DCI refuse (AE) | Deux passages, le DCI acceptant au second | La note reste en erreur avec l'explication du DCI, puis est réémise et « TRAITE » | 19.5 et 19.6 : refus détaillé, reprise sans perte |


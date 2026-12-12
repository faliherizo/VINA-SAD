# Cas d'essai — US-621 : transfert (A02), congé temporaire (A21, A22) et leurs annulations (application)

- **Exigences** : Devis 19.9, réécrit par l'addenda no 3 — l'index maître **ou** les index locaux; liste des messages
  A01, A02, A03, A04, A08, A21, A22, A24, A28, A31, A37, A40, A47. Devis 5.4 — les changements de situation qui ont une
  incidence sur les services SAD deviennent une alerte à l'équipe.
- **Objets essayés** : `MoteurHl7`, `SignalerLesChangementsDeSituation`, `GererLesChangementsDeSituation`,
  `ReglesDesSituations` (ADR-0063, ADR-0232), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/interfacage/transfert-et-conge-temporaire.feature`.
- **Données** : le flux « adt-chu » autorise « DCI_CHU »; Louise porte « R-77 » du système « ICLSC ». Codes par
  défaut : PV1-2 = I (hospitalisé), PV1-18 = CHSLD (hébergement), PV1-19 = séjour.
- **Règle de sûreté** : rien n'est suspendu ni repris d'office; chaque situation est une alerte que l'équipe décide.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'admission du séjour « V-1 » signalée (A01) | DCI_CHU envoie le transfert ADT^A02 du séjour « V-1 » vers une autre unité de soins | AA; le message est traité « sans nouvelle incidence »; une seule alerte « Hospitalisation » | Un transfert d'unité ne double pas l'alerte |
| CE-02 | L'admission du séjour « V-1 » signalée | DCI_CHU envoie le transfert du séjour « V-1 » vers une unité d'hébergement (PV1-18 = CHSLD) | AA; une alerte « Admission en hébergement » s'ajoute | A02 se lit comme une admission (5.4) |
| CE-03 | Aucune admission signalée | DCI_CHU envoie le transfert d'un patient hospitalisé du séjour « V-2 » | AA; une alerte « Hospitalisation » attend la décision | Une admission manquée n'efface pas l'incidence |
| CE-04 | Le transfert en hébergement de CE-02 signalé | DCI_CHU envoie l'annulation ADT^A12 du séjour « V-1 » | AA; l'alerte « Admission en hébergement » est dite annulée et reste à traiter | A12 : annulation de transfert |
| CE-05 | Rien de signalé | DCI_CHU envoie le départ en congé temporaire ADT^A21 | AA; une alerte « Départ en congé temporaire » attend la décision; le pilote peut suspendre les services | A21 : congé ouvert, suspension proposée |
| CE-06 | Le congé de CE-05 signalé | DCI_CHU envoie le retour de congé ADT^A22 | AA; une alerte « Retour de congé temporaire » attend la décision, sans suspension proposée | A22 : congé fermé, reprise proposée |
| CE-07 | Le congé signalé | DCI_CHU envoie l'annulation ADT^A52 | AA; le départ en congé est dit annulé et reste à traiter | A52 : annulation du départ en congé |
| CE-08 | Aucun retour de congé signalé | DCI_CHU envoie l'annulation ADT^A53 | AE (204, PV1), message en erreur, à reprendre | Désordre d'arrivée sans perte |
| CE-09 | Le flux « adt-chu » | DCI_CHU envoie une préadmission ADT^A05, que le critère 19.9 ne nomme pas | AR (200) « non pris en charge » | Un événement non lu est refusé, jamais ignoré en silence |

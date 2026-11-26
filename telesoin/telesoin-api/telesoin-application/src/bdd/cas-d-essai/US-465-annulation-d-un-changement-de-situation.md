# Cas d'essai — US-465 : annulation d'un changement de situation par la source (application)

- **Exigences** : Devis 5.4 — changements de situation reçus des systèmes sources; annulation d'une admission (ADT^A11)
  et d'une sortie (ADT^A13).
- **Objets essayés** : `MoteurHl7`, `SignalerLesChangementsDeSituation`, `GererLesChangementsDeSituation` (ADR-0063,
  complété), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/interfacage/annulation-de-situation.feature`.
- **Données** : le flux « adt-chu » autorise « DCI_CHU »; Louise porte « R-77 » du système « ICLSC ».
- **Règle de sûreté** : une annulation ne lève aucune suspension et ne reprend aucun service d'office; elle reste à
  traiter tant que l'équipe n'en a pas pris acte, avec un motif.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'admission du séjour « V-1 » signalée, non décidée | DCI_CHU envoie l'annulation ADT^A11 du séjour « V-1 » | AA; le changement est dit annulé par DCI_CHU et reste à traiter; suspendre est refusé | Annulation tracée, jamais silencieuse |
| CE-02 | L'admission signalée et les services suspendus par le pilote | DCI_CHU envoie l'annulation ADT^A11 | La décision « SUSPENDU » demeure; aucune suspension n'est levée; le changement revient à traiter | Aucun rétablissement silencieux |
| CE-03 | Le changement annulé de CE-01 | Le pilote prend acte sans motif, puis avec un motif | Refus « exige un motif »; puis le changement n'est plus à traiter | Prise en acte motivée |
| CE-04 | Le retour à domicile signalé (ADT^A03) et écarté | DCI_CHU envoie l'annulation ADT^A13 | Le retour est dit annulé et revient à traiter | A13 : annulation de sortie |
| CE-05 | Aucune admission signalée | DCI_CHU envoie l'annulation ADT^A11 d'un patient hospitalisé, puis d'une visite externe | AE (204), à reprendre; puis AA sans incidence | Désordre d'arrivée sans perte |
| CE-06 | L'admission du séjour « V-1 » signalée | DCI_CHU envoie l'annulation ADT^A11 du séjour « V-2 » | AE; le changement n'est pas annulé | Le bon séjour, jamais un autre |

Scénario e2e (écran « Changements de situation », données `telesoin-ui/e2e/donnees/changement-annule.json`) :
hospitalisation suspendue puis annulée par la source — les services restent dits suspendus, « Suspendre les services »
n'est plus offert, « Prendre acte de l'annulation » reste inactif sans motif, puis l'alerte quitte la liste à décider;
axe-core et mise en page aux quatre largeurs (`e2e/scenarios/interfaces.spec.ts`).

# Cas d'essai — US-463 : format d'import des factures configuré par l'établissement (application)

- **Exigences** : Devis 9.1 — rapprocher le facturé de l'autorisé et du réalisé « lorsque les données de réalisation et
  de facturation sont disponibles » : quel que soit le format dans lequel elles le deviennent, sans développement.
- **Objets essayés** : `GererLesFormatsDeFacture` et `RapprocherLesFactures` (ADR-0110), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/facturation/format-des-factures.feature`.
- **Données** : l'EÉSAD, son entente et son tarif de 35 $ l'heure; 1 h 30 d'aide réalisée chez Louise le 2 mars 2027.
  Le format « Minutes » : sans en-tête, séparateur « | », date JJ/MM/AAAA, quantité en minutes, montant en cents,
  « A1 » pour le service AIDE, « E-77 » pour l'EÉSAD.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun format configuré | Le pilote importe une facture TFP1 | Elle est rapprochée; format « TFP1 » | TFP1 reste le format livré par défaut |
| CE-02 | Version 1 du format « Minutes » enregistrée, non essayée | Le pilote l'active | Refus « essai à blanc » | Aucune activation sans essai réussi |
| CE-03 | Version 1 enregistrée | Essai sur un fichier dont une ligne a une date illisible, puis activation | L'essai dit la ligne fautive; activation refusée | Un essai en échec n'ouvre pas l'activation; aucune facture créée |
| CE-04 | Version 1 essayée avec succès | Le pilote l'active pour l'EÉSAD puis importe un fichier au format « Minutes » | 1,5 h pour 52,50 $ concorde; la facture porte la version lue | Format choisi par configuration seule |
| CE-05 | Version 1 en vigueur pour l'EÉSAD | Le pilote revient au format hérité puis importe une facture TFP1 | Elle se lit; l'historique garde l'activation et le retour | Historique en ajout seul |
| CE-06 | Version 1 en vigueur | Import d'une ligne dont le service est « =CMD() » | Refus nommant la ligne, rien n'est enregistré | Injection de formule neutralisée |
| CE-07 | Version 1 en vigueur | Import d'un fichier de plus de 2 Mio | Refus « 2 Mio » | Taille bornée |
| CE-08 | — | Une intervenante enregistre une version | Accès refusé | Refus par défaut |

# Cas d'essai — US-554 : statistiques à I-CLSC en HL7 v2.x vers Mirth, repli par fichier (application)

- **Exigences** : Devis 2.6 et 19.8, précisés par l'addenda 1 — Q6 et Q7 : « mode privilégié : transmission directe
  vers l'engin d'intégration Mirth Connect; à défaut, transmission par fichier; messages directs au standard
  HL7 v2.x »; 19.5 — reprise sans perte; 19.6 — accusés.
- **Objet essayé** : `TransmettreAICLSC` (ADR-0170), sur doubles en mémoire (statistiques en attente, journal
  d'interface, engin Mirth simulé qui accuse AA, AE ou se tait, serveur de fichiers).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/interfacage/statistiques-iclsc.feature`.
- **Hors de ce fichier** : le périmètre des statistiques (Q22, Q23) se lit dans la base; ses cas sont ceux de
  `telesoin-bootstrap/src/bdd/cas-d-essai/US-554-perimetre-des-statistiques-iclsc.md`, sur PostgreSQL réel.
- **Données** : Louise porte l'identifiant I-CLSC « ICLSC-77 »; une intervention directe réalisée par l'intervenant
  assigné « inf.roy », et sa correction approuvée. Le format des messages est l'**hypothèse** du gabarit par défaut
  (DFT^P03, version 2.5) : le profil d'I-CLSC n'est pas public.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'intervention et sa correction de Louise; l'engin répond | Passage de la transmission | Deux messages HL7 v2.5 reçus par l'engin, sous « ICLSC-77 » : CG pour l'intervention, AJ pour la correction; tous deux traités au journal; un second passage n'envoie rien; aucun fichier | Q6, Q7 : HL7 v2.x direct par MLLP; 2.6 : une seule fois |
| CE-02 | Les mêmes; l'engin se tait | Passage de la transmission | Aucun message reçu par l'engin; un fichier de lot HL7 (FHS … BTS 2, FTS) déposé porte les deux messages; tous deux traités « remis par fichier » | Q6 : à défaut, par fichier |
| CE-03 | L'intervention; l'engin et le serveur de fichiers muets | Deux passages, l'engin revenu au second | Le message reste en erreur, conservé; le second passage le remet par MLLP, à l'identique | 19.5 : reprise sans perte |
| CE-04 | L'intervention; l'engin refuse (AE) | Passage de la transmission | Le message est en erreur avec l'explication de l'engin; aucun fichier (un refus n'est pas une indisponibilité) | 19.6 : accusé lu; le repli ne masque pas un refus |

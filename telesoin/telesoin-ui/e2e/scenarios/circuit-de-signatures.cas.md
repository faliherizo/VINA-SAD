# Cas e2e — circuit de signatures par groupes ordonnés, selon le type de plan (US-556, addenda 1 Q18 et Q25, ADR-0173)

Scénarios de `scenarios/circuit-de-signatures.spec.ts`; données dans `donnees/circuit-de-signatures.json` (types de plan,
équipe, PSI en cours de circuit, valeurs et attendus de chaque cas). L'API est simulée par
`librairie/signatures-simulees.ts`, qui applique les règles du domaine : étapes ordonnées, chacune confiée à un rôle ou
à une équipe avec le nombre de signatures qu'elle attend; une même personne ne compte qu'une fois; une version
remplacée interrompt son circuit. Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA),
aucun débordement ni recouvrement, cibles ≥ 44 px (24 px quand la notification de succès est affichée), aux quatre
largeurs (390, 768, 1280, 1680 px).

| Cas | Compte | Situation | Geste | Attendu |
|---|---|---|---|---|
| CE-C1 | pilote | PSI v1 signé par l'autrice, circuit « 2 cosignatures du pilotage, puis approbation par l'équipe de soins »; une cosignature donnée par Lise Lavoie | Ouvrir la file, puis le document | File : « Cosignature attendue (étape 1 du circuit) »; panneau : étape 1 à 1 sur 2, ouverte; étape 2 à venir; l'acte de Lise Lavoie porte « (étape 1 du circuit) »; bouton « Cosigner » |
| CE-C2 | pilote | Idem | « Cosigner », confirmer son identité | « Signé — approbation attendue »; étape 1 faite (2 sur 2); étape 2 ouverte; aucun bouton « Approuver » : le pilote est de l'équipe, mais a déjà signé ce document |
| CE-C3 | pilote | PSI v1 ouvert depuis la file; l'autrice révise le plan (version 2) | Fermer puis rouvrir le document | « Version remplacée par une plus récente : son circuit est interrompu »; étape 1 interrompue (1 sur 2); aucune action; la file relue ne le propose plus |
| CE-C4 | administration | Matrice : PTI, PI, PSI actifs; « Plan de soins (retiré) » inactif | Ouvrir « Règles de signature » | Règle générale et une case par type de plan; « Aucune règle propre : la règle générale s'applique. »; le type inactif dit « (type inactif) » |
| CE-C5 | administration | Idem | Type « Version de plan », règle visée PSI; ajouter deux étapes; publier sans groupe à l'étape 2, puis corriger | Annonce « Étape 2 ajoutée. »; refus « Choisissez le rôle ou l'équipe de l'étape 2. »; après publication, la case PSI dit « circuit : 1. Cosignature — Pilotage clinique ×2; 2. Approbation — Équipe de soins à domicile ×1 » |
| CE-C6 | administration | Formulaire à deux étapes | « Descendre l'étape 1 », « Retirer l'étape 2 » (clavier ou pointeur) | Annonces « Étape déplacée au rang 2. » puis « Étape 2 retirée. »; il reste une étape |

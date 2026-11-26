# Cas e2e — signature personnelle du professionnel dans VinaSign (critère 4.8, US-496, ADR-0126)

Scénarios de `scenarios/signature-personnelle-vinasign.spec.ts`; données dans `donnees/signature-personnelle-vinasign.json`.
L'API de Télésoin est simulée, et l'interface du signataire de VinaSign aussi : une page servie sur l'origine
configurée (`https://signer.vinasign.essai`) qui émet les avis `postMessage` du contrat VS-055 (`ready`, `signed`,
`declined`) à la page parente. Chaque état est éprouvé : axe-core sans violation (dans la page de Télésoin; le contenu
de l'iframe relève de VinaSign), aucun débordement ni recouvrement, cibles ≥ 44 px (24 px pour la notification), aux
quatre largeurs.

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Établissement qui exige la signature personnelle; version de plan à signer | Ouvrir le panneau | « exige la signature personnelle dans VinaSign (niveau renforce) »; bouton « Signer le document » |
| CE-E2 | Idem | « Signer le document », confirmer son identité | Dialogue « Signer avec VinaSign » ouvert, iframe titrée « Signature du document dans VinaSign » sur l'origine configurée; l'ouverture a été demandée pour l'étape `SIGNATURE` |
| CE-E3 | Dialogue ouvert | Le signataire signe dans l'iframe (avis `signed`) | Conclusion demandée au serveur; dialogue fermé; panneau « Signé — cosignature attendue »; notification « Document signé » |
| CE-E4 | Dialogue ouvert | Le signataire refuse (avis `declined`) | Message « Vous avez refusé de signer dans VinaSign »; à la fermeture, annulation demandée; aucun acte |
| CE-E5 | Dialogue ouvert | Une page d'une autre origine poste `signed` | Ignoré : aucune conclusion demandée |
| CE-E6 | Document signé en personne | « Vérifier la signature » | « signé en personne dans VinaSign … (enveloppe …, niveau renforce, authentification otp + pwd …) » |

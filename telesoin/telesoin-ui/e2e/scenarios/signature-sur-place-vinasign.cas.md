# Cas e2e — signature de l'usager sur place dans VinaSign (critère 7.6, US-606, ADR-0209)

Scénarios de `scenarios/signature-sur-place-vinasign.spec.ts`; données dans `donnees/signature-sur-place-vinasign.json`.
L'API de Télésoin est simulée (`librairie/services-rendus-simules.ts`, établissement qui a retenu VinaSign pour signer
sur place), et l'interface du signataire de VinaSign aussi : une page servie sur l'origine configurée
(`https://signer.vinasign.essai`) qui émet les avis `postMessage` du contrat VS-055 (`ready`, `signed`, `declined`) à la
page parente. Chaque état est éprouvé : axe-core sans violation (dans la page de Télésoin; le contenu de l'iframe relève
de VinaSign), aucun débordement ni recouvrement, cibles ≥ 44 px — l'écran est tendu à l'usager —, aux largeurs
360 (Samsung S21), 390, 768, 1280 et 1680 px.

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Visite à confirmer; signature de l'usager activée; VinaSign retenu pour signer sur place | Choisir « Signature de l'usager » | Troisième façon de signer : « Signer sur place dans une session VinaSign » |
| CE-E2 | CE-E1, façon « sur place » et « Son représentant » choisis | — | Avis : VinaSign reçoit le nom et l'empreinte, jamais le texte; « Le représentant légal signe au nom de l'usager, Boucher, Sophie. »; aucune zone de tracé |
| CE-E3 | CE-E1, façon « sur place », nom « Sophie Boucher » | « Confirmer le service » | Ouverture demandée au serveur avec la confirmation (signature sans tracé ni enveloppe); dialogue « Signature sur place avec VinaSign » : « Remettez l'appareil à Sophie Boucher », iframe titrée « Signature sur place dans VinaSign » sur l'origine configurée |
| CE-E4 | Dialogue ouvert | La personne signe dans l'iframe (avis `signed`) | Dialogue fermé; confirmation envoyée avec l'enveloppe; à la version : « Signée par Sophie Boucher (l'usager), sur place dans VinaSign. » et « Signé sur place dans une session VinaSign (enveloppe …) »; aucune annulation |
| CE-E5 | Dialogue ouvert | La personne refuse (avis `declined`), puis on ferme | « La personne a refusé de signer : rien n'est confirmé. »; à la fermeture, annulation demandée pour l'enveloppe; « Signature sur place abandonnée »; aucune confirmation |
| CE-E6 | Dialogue ouvert | Une page d'une autre origine poste `signed` | Ignoré : dialogue toujours ouvert, aucune confirmation |
| CE-E7 | Établissement qui n'a pas retenu la signature sur place | Choisir « Signature de l'usager » | Deux façons seulement : tracer ou taper son nom |

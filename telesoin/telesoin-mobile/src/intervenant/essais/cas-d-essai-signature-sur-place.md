# Cas d'essai — signature de l'usager sur place dans VinaSign, depuis l'application (US-626)

- **Exigences** : Devis 7.6; Loi 25 (minimisation de ce qui part chez le fournisseur).
- **Décisions** : ADR-0209 (contrat serveur), ADR-0262 (vue web native, pont des avis, pavé tactile), ADR-0118
  (confirmation hors ligne, inchangée).
- **Objets essayés** : `src/intervenant/signature-sur-place.ts` (unitaires, `signature-sur-place.test.ts`); écrans
  `src/ecrans/ConfirmerAvecPreuve.tsx`, `FenetreDeSignatureSurPlace.tsx`, `SessionVinaSign.tsx` (vue native, Maestro
  `18-preuve-session-vinasign.yaml`) et `SessionVinaSign.web.tsx` (iframe, Playwright
  `telesoin-ui/e2e/mobile-natif/signature-sur-place-mobile.spec.ts`).

| Cas | Situation | Résultat attendu |
|---|---|---|
| SP-01 | Adresse rendue par le serveur | Affichée seulement si session intégrée (`/integre/{jeton}`) de l'origine offerte, en https; http seulement sur `localhost`, `127.0.0.1`, `10.0.2.2`; sinon `AdresseDeSessionRefusee` |
| SP-02 | Navigation dans la vue | Jamais hors de l'origine de VinaSign (ni autre hôte, ni http, ni `about:`) |
| SP-03 | Message reçu de la vue | Seul `{ source: 'vinasign', avis }` d'un avis connu est lu, en texte JSON ou en objet |
| SP-04 | Avis | `ready` → session; `signed` → signée; `declined` → refusée; `error` → erreur; `closed` → fermée; chaque état fini a son annonce |
| SP-05 | Ouverture | La commande part telle qu'elle sera confirmée : mode signature, constat, signataire rogné, qualité, sans tracé ni enveloppe |
| SP-06 | Ouverture refusée | Sans nom : rien n'est ouvert; refus du serveur rendu en clair; adresse étrangère : refusée |
| SP-07 | Confirmation | La même commande, l'enveloppe nommée; le refus du serveur (pas signée chez VinaSign) se lit; sans preuve de signature, commande inchangée |
| SP-08 | Abandon | L'enveloppe est annulée; un échec d'annulation ne bloque pas |
| SP-09 | Hors ligne | La façon « sur place » n'est pas offerte; si elle arrive à la file, elle est refusée et rien n'entre en file |

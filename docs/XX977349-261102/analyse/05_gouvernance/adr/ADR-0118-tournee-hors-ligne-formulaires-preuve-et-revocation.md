# ADR-0118 — Tournée hors ligne : mesures chiffrées, formulaires, preuve en file, plans lisibles et effacement sur révocation

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **6.8**, **16.11**, **23.9** (US-476), **7.6** (US-477), **4.2** (US-478)
- **S'appuie sur** : ADR-0050 (tournée hors ligne), ADR-0078 (coffre chiffré), ADR-0084 (réconciliation), ADR-0103
  (preuves de confirmation)
- **Migration** : Liquibase 159 (nature `FORMULAIRE` au journal des opérations de terrain)

## Contexte et problème

Quatre écarts restaient à l'application mobile : la file des mesures de l'usager s'écrivait **en clair** dans
`AsyncStorage`; les formulaires de l'intervenant (lot A3) ne s'emportaient pas; la confirmation avec preuve exigeait le
réseau à l'instant même; les plans ne se lisaient qu'en une phrase par plan. Le relevé a aussi trouvé trois défauts :
une mesure était **abandonnée après 50 échecs de réseau** (25 minutes hors réseau au rythme de la veille), **retirée**
de la file sur un 401 (session échue), et l'application **fermait la session** si elle démarrait sans réseau — la
tournée hors ligne devenait inaccessible précisément hors ligne. Enfin, rien n'effaçait l'appareil quand le serveur
retirait l'accès.

## Options considérées

1. **Un coffre par usage (tournée, mesures), chacun avec sa clé; le serveur dit « révocation » par le code déjà en
   usage (`X-Telesoin-Session`) et l'appareil efface tout à la première réponse qui le porte** (retenue).
2. Effacer à tout 401 : écartée — une session simplement échue effacerait des saisies faites hors réseau que la
   personne croit transmises.
3. Effacement par MDM seulement : externe (23.8), non disponible; la révocation applicative couvre le cas sans MDM.
4. Preuve hors ligne interdite (ADR-0103) : écartée sur demande — la preuve recueillie hors ligne se scelle au retour
   du réseau, et le récapitulatif signé est celui que le serveur recalcule; la date du sceau dit la réception.

## Décision

- **Mesures** : `FileDesMesures` au coffre `mesures` (AES-GCM, clé au trousseau); l'ancienne file en clair y est versée
  puis effacée; un réseau absent, un 401, un 408 ou un 429 gardent la mesure sans compter; seuls 403 et 5xx comptent;
  4xx définitifs retirent; 404/410 oublient le dossier. Opérations sérialisées.
- **Session** : `etatDeLaSessionCourante` distingue ouverte, échue, révoquée, inconnue (réseau absent) : inconnue,
  l'application s'ouvre hors ligne. `FiltreSessionEnVigueur` répond 401 avec le code `revocation` (compte retiré ou
  détruit, établissement suspendu). Toute réponse passe par `VeilleDeRevocation`; à la première révocation, coffres,
  clés et session locale s'effacent (`effacerLAppareil`). Le coffre de la tournée appartient à une personne : une autre
  qui se connecte le trouve vide. L'interface web, au même code, renvoie à la connexion.
- **Formulaires** : le paquet emporte, par usager visité, les formulaires applicables (`SaisirUnFormulaire.applicables`)
  sous la forme que l'appareil sait rendre — un formulaire enrichi ou à types non rendus est nommé « à remplir en
  ligne », sans questions. Saisie de nature `FORMULAIRE`, rejouée par `RemplirUnFormulaire` avec la version **en
  vigueur à l'instant de la saisie**; si ce n'est plus la version emportée, conflit conservé et tâche de
  réconciliation.
- **Preuve en file** : chaque visite emporte les mécanismes offerts à la personne. Serveur injoignable ou en panne
  (5xx), « Mettre en file avec sa preuve » garde la confirmation et sa signature ou sa position au coffre; au rejeu,
  le mécanisme se déduit de la preuve et les services rendus scellent ou comparent comme en ligne. Idempotence par
  l'identifiant client; conflit conservé — la signature entière, **jamais les coordonnées** (seulement « relevée » ou la
  raison). « Réessayer » relit les mécanismes. Un refus du serveur (4xx) ne se met jamais en file.
- **Plans** : `plansALire` — chaque plan en vigueur, élément actif par élément actif (problématique, objectif, moyens,
  échéance, résultat attendu); la phrase résumée reste pour un appareil antérieur.

## Conséquences

- Positives : plus rien en clair sur l'appareil; une mesure ou une saisie ne se perd plus par absence de réseau; un
  accès retiré efface l'appareil à sa prochaine requête; formulaires et preuve se font hors ligne.
- Négatives : un appareil qui ne contacte plus jamais le serveur n'apprend pas la révocation (reste l'échéance du
  paquet, et le MDM, externe); les saisies d'un compte révoqué non transmises sont perdues — c'est voulu; le sceau d'une
  signature hors ligne porte l'heure de réception, non celle de la signature (la saisie, elle, garde son heure);
  aucune démonstration sur appareil réel.

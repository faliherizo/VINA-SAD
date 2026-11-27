# ADR-0152 — Constats du banc HL7 : TLS mutuel MLLP, accusés bornés et amélioré, déséchappement en un passage

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Exigences** : Devis **19.3** à **19.6** (moteur d'interface HL7 v2, accusés), **19.9** (index patient), **19.10**
  (versement au DCI), **13.7** (chiffrement des échanges)
- **Origine** : constats 1 à 9 du banc HL7 `vina-banc-hl7` (`docs/constats-telesoin.md`, preuve d'acceptation VBH-012),
  relevés à la lecture du code au commit `e6e9fc6c`
- **Précise** : ADR-0063 (moteur et accusés), ADR-0065 (index patient), ADR-0066 (versement au DCI), ADR-0111
  (interrogation de l'index)

## Contexte et problème

Le banc HL7 a rejoué ses 26 scénarios ADT et ses réglages d'accusé contre la logique de Télésoin. Neuf constats en
sortent; sept appellent une correction (numéros du banc) :

1. `Delimiteurs.dechapper` remplaçait les séquences l'une après l'autre : le texte littéral `\F\`, émis échappé
   `\E\F\E\`, était relu `\E|E\`. Une note ou un nom reçu d'un émetteur conforme était altéré.
2. L'écoute MLLP chiffrée ne chargeait que le certificat du serveur : aucun magasin de confiance, aucun certificat
   client exigé; les émetteurs vers le DCI et l'index patient s'en remettaient à la confiance de la JVM, sans certificat
   client propre au flux. La restriction d'un flux ne tenait qu'à MSH-3, déclaratif.
3. Le délai d'accusé du DCI était fixé à 30 s dans le code.
4. L'accusé reçu était lu sans borne : un destinataire défaillant faisait charger n'importe quelle taille en mémoire, et
   un accusé de 2 Mo commençant par `MSA|AA` disait la note versée.
5. Le MDM n'avait pas de PV1, que la structure `MDM_T02` de HL7 v2.5 exige (MSH, EVN, PID, PV1, TXA, OBX) : un DCI
   strict refuserait chaque note.
6. Les accusés du mode amélioré (CA, CE, CR) étaient lus « illisibles », donc comme un rejet.
8. Le rejet d'un en-tête refusé (version antérieure à 2.3, champ requis absent) laissait MSA-2 vide, même quand MSH-10
   se lisait : l'émetteur qui corrèle par MSA-2 ne rattachait pas le rejet à son message.

Les constats 7 (événements d'identité sur un flux `situations`) et 9 (code 102 pour un message trop volumineux) du banc
sont conformes à la conception; ils sont documentés dans la fiche des interfaces
(`10_gouvernance_raci_tiers_et_composantes.md` § 6), sans changement de code.

## Facteurs de décision

- Ce qui n'est pas accepté explicitement ne l'est pas : un accusé démesuré ou illisible n'est jamais un succès.
- Un mode de sécurité demandé mais incomplet refuse le démarrage : une écoute qu'on croit restreinte ne s'ouvre pas à
  tous (comme `GardeDuTransportVersLaBase`).
- Aucune installation existante ne change de comportement sans réglage : les défauts reproduisent l'existant (30 s,
  pas de mode mutuel, confiance de la JVM).
- Le domaine reste sans dépendance; le chiffrement est un adaptateur d'infrastructure.

## Options considérées

### Déséchappement (constat 1)

1. **Un seul passage de gauche à droite, séquence par séquence** (retenue) : un caractère rendu n'est jamais relu;
   c'est ce que fait `vina-hl7`. Un caractère d'échappement qui n'ouvre pas de séquence connue (`\H\`, `\X0D\`, ou
   sans fermeture) est gardé, et la lecture reprend juste après lui.
2. Remplacer `\E\` en premier : déplace le défaut (`\E\E\` mal relu) au lieu de le supprimer. Écartée.

### TLS mutuel (constat 2)

1. **Magasins PKCS #12 déclarés en propriétés, mode mutuel explicite, refus de démarrer s'il est incomplet**
   (retenue) — `ChiffrementMllp` (infrastructure) : à l'écoute, le certificat du serveur
   (`telesoin.interfaces.hl7.tls.magasin`), la confiance qui nomme les clients admis (`…hl7.tls.confiance`) et
   `…hl7.tls.mutuel`, qui rend chaque socket d'écoute exigeante (`setNeedClientAuth`); à l'émission, par destination
   (`telesoin.interfaces.dci.*`, `telesoin.interfaces.index-patient.*`) : `certificat` présenté, `confiance` qui
   authentifie le destinataire, `mutuel` qui exige les deux et implique le TLS. Sans magasin déclaré, la confiance de
   la JVM s'applique comme avant.
2. Mode mutuel par défaut dès qu'un magasin de clés est déclaré : casserait les installations dont les émetteurs
   n'ont pas encore de certificat client. Écartée pour l'instant; à reconsidérer une fois les flux de l'organisme
   connus (QR-24).
3. Un magasin de confiance par flux d'écoute : plus fin, mais tous les flux partagent aujourd'hui une même fabrique de
   sockets; une seule confiance, qui nomme tous les systèmes sources admis, suffit au premier déploiement. La
   restriction par flux reste assurée par MSH-3 et le port. Écartée pour l'instant.
4. Terminer le TLS en amont (répartiteur, maillage de services) : déplace la confiance hors de l'application et ne
   couvre pas l'émission. Écartée.

### Accusés (constats 3, 4, 6, 8)

- **Délai** : propriété `telesoin.interfaces.dci.delai-secondes` (30 s par défaut), comme celle de l'index patient.
- **Borne** : `accuse-taille-maximale` par destination, 1 Mio par défaut (un ACK chargé d'un ERR tient en quelques
  centaines d'octets). Au-delà, la lecture s'arrête et l'envoi échoue (`IllegalStateException`) : la note reste en
  erreur et sera réémise. Option écartée : tronquer et lire le début — un accusé démesuré pourrait alors passer pour AA.
- **Mode amélioré** : CA se lit AA (le destinataire a pris le message en charge : il ne faut pas le réémettre), CE se
  lit AE, CR se lit AR, avec l'explication de ERR-8 ou MSA-3. Options écartées : refuser le mode amélioré à la
  configuration (ADR-0063, décision 2) — un DCI qui l'emploie verrait toutes les notes refusées sans pouvoir rien y
  faire; ajouter CA, CE, CR à `CodeDAccuse` — l'énumération est aussi le code des accusés que Télésoin émet et une
  colonne du journal d'interface, qui n'ont pas à changer.
- **MSA-2** : `MessageHl7.identifiantDeControle()` lit MSH-10 sans valider le reste de l'en-tête; le moteur le reprend
  en MSA-2 du rejet, échappé. Absent, vide ou de plus de 199 caractères : MSA-2 reste vide.

### PV1 (constat 5)

1. **PV1 minimal `PV1|1|O`** (retenue) : une intervention à domicile est une prestation externe (table 0004 = O),
   sans séjour hospitalier à désigner; le segment satisfait la structure sans rien affirmer de plus.
2. Reprendre la visite du DCI si elle est connue : Télésoin ne la connaît pas; à faire si l'organisme l'exige (QR-24).

## Décision

Les options retenues ci-dessus.

- **Domaine** : `Delimiteurs.dechapper` (un passage), `AccuseHl7.lire` (CA/CE/CR), `AccuseHl7.accuser(recu, controle,
  …)`, `MessageHl7.identifiantDeControle`, `DocumentMdm` (PV1).
- **Application** : `MoteurHl7` reprend MSH-10 en MSA-2 de tout accusé, en-tête refusé compris.
- **Infrastructure** : `ChiffrementMllp` (écoute et émission, TLS 1.3, mutuel au besoin), `EmetteurMllp.Destination`
  (`accuseMaximal`).
- **Bootstrap** : `ConfigurationDesInterfaces` lit les réglages (`chiffrementDeLEcoute`, `chiffrementVers`,
  `emetteurMllp`); `application.yml` les déclare avec leurs variables d'environnement.

### Preuves

- `MessageHl7Test.dechappementEnUnPassage` (`\E\F\E\` → `\F\`, aller-retour de chaque séquence),
  `identifiantDeControle`, `rejetDEnTeteCorrele`; `VersementAuDciTest.accusesDuModeAmeliore`, `visiteMinimale`;
  `MoteurHl7Test.rejets` (MSA-2 = MSH-10 sur version 2.2).
- `ChiffrementMllpTest` sur de vraies prises, magasins générés par keytool : client reconnu servi, client inconnu ou
  sans certificat refusé, serveur inconnu refusé par l'émetteur, mode mutuel incomplet refusé.
- `EmetteurMllpTest.accuseDemesure` (borne exacte acceptée, un octet de plus = échec);
  `OrdonnanceurDuVersementAuDciTest` et `ConfigurationDesInterfacesTest` (réglages lus, délai par défaut 30 s, refus de
  démarrer).

## Conséquences

- Positives : les constats 1 à 6 et 8 du banc sont corrigés; un flux peut n'admettre que des pairs authentifiés; un DCI
  en mode amélioré ou strict sur MDM_T02 est servi.
- Négatives : un réglage de plus par destination (cinq propriétés de magasins); le nom d'hôte du destinataire n'est
  pas vérifié contre son certificat (comme avant) — la confiance déclarée doit donc ne contenir que le certificat ou
  l'autorité du destinataire.
- Neutres : CA vaut acceptation de prise en charge, non d'application; si le DCI envoie ensuite un accusé
  d'application (MSH-16), Télésoin ne l'attend pas (MLLP sans canal de retour).
- Hors portée : les constats 7 et 9 du banc (documentés), la rotation des magasins à chaud (redémarrage requis).

## Décisions à faire valider

1. Mode mutuel exigé sur chaque flux en production, et quelle autorité délivre les certificats des systèmes sources
   (QR-24).
2. Le DCI de l'organisme exige-t-il une visite réelle en PV1 plutôt que la prestation externe minimale (E-04)?
3. Mode d'accusé du DCI : original ou amélioré (MSH-15/16).

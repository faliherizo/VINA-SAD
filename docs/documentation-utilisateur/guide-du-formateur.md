# Guide du formateur — VINA TÉLÉSOIN

> **Fichier produit, ne pas modifier à la main.** Il est tiré du mode d'emploi livré avec l'application (`telesoin/telesoin-api/telesoin-infrastructure/src/main/resources/aide/modules/`, un fichier par module) et du plan de navigation (`ConfigurationNavigation`). L'essai `GuideDuFormateurTest` échoue dès qu'il ne leur correspond plus ; sa documentation donne la commande qui le régénère.

## À qui s'adresse ce guide

Au technicien de l'organisme public qui assure le soutien des utilisateurs et les forme à l'utilisation de la Solution (Contrat, 0.01.08 a). Il reprend, écran par écran et module par module, le mode d'emploi que chaque utilisateur consulte dans l'application (0.01.08 b), avec en plus les rôles qui ouvrent chaque écran. Il est rédigé en français (Contrat, 10.03).

## Ce que l'utilisateur trouve dans l'application

- **Web** : le bouton « Mode d'emploi » de l'en-tête ouvre l'écran d'aide sur la section de l'écran où l'on se trouve. L'écran d'aide présente aussi le guide de son métier, les parcours des autres métiers et les questions courantes.
- **Mobile** : l'onglet « Compte » donne accès au mode d'emploi de l'application.
- **Ce qui est montré** : seules les sections des modules activés pour l'établissement, et celles des écrans que la personne peut ouvrir. Un établissement qui n'a pas activé un module ne voit ni ses écrans ni leur documentation ; une formation se prépare donc avec la liste des modules activés de l'établissement, que l'exploitation de la plateforme tient au registre des établissements.
- **Mise à jour** : le mode d'emploi est livré avec chaque version de l'application ; ce guide est régénéré dans le même changement.

## Comment lire la suite

Une partie par module. Pour chaque **écran** : où il se trouve, les rôles qui l'ouvrent, puis ce qu'on y fait, les règles à connaître et les difficultés courantes. Les **parcours** décrivent l'enchaînement des écrans pour un métier ; les rubriques **Dépannage** répondent aux questions les plus fréquentes.

## Espace usager (module `espace-usager`)

### Écran « Mon suivi » — web, `/mon-suivi`

- **Ouvert à** : Personne suivie
- **À quoi sert l'écran** — Ce que vous avez à faire aujourd'hui — mesures et questionnaires —, ce que vous avez déjà transmis, et vos échanges avec votre équipe de soins.
- **Transmettre une mesure** — « Saisir ma mesure », inscrivez la valeur, puis « Envoyer » ; « Annuler » referme. « Envoyer » reste inactif tant que la valeur n'est pas supérieure à zéro. Le point ou la virgule servent pour les décimales.
- **Répondre aux questions** — « Répondre aux questions », puis « Envoyer mes réponses ». Les questions facultatives sont marquées « (facultatif) ».
- **En cas de difficulté** — « Cette mesure était attendue » : vous pouvez la prendre maintenant. Si votre suivi ne s'affiche pas, « Réessayer ». « Aucun suivi rattaché à votre compte » : votre équipe de soins peut vérifier votre inscription.
- **En cas d'urgence** — Composez le 911 : l'application ne remplace pas un appel à votre équipe de soins.

### Écran « Les personnes que j'accompagne » — web, `/mes-acces`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant
- **À quoi sert l'écran** — Chaque personne qui vous a autorisé, et ce qu'elle vous permet de voir et de faire. Ce qui n'est pas autorisé est affiché aussi, par exemple « Transmettre une mesure — non autorisé ».
- **Ouvrir un suivi** — « Ouvrir son suivi » mène à l'espace de la personne, tant que son suivi est en cours. Un suivi terminé reste consultable pour ce qui a été transmis, mais il n'y a plus rien à faire.
- **Règle** — La personne peut retirer un accès à tout moment, et le changement s'applique aussitôt.
- **En cas de difficulté** — « Aucun accès pour l'instant » : personne ne vous a encore autorisé. C'est l'équipe clinique qui recueille cette autorisation.

### Parcours : Transmettre ses mesures

- **Pour** : Personne suivie
- **Faire ce qui est demandé aujourd'hui** — Votre espace montre une chose à la fois. Si un appareil transmet seul, vous n'avez rien à saisir.
- **Répondre aux questions** — Quelques questions, parfois une de plus selon vos réponses. Vous pouvez revenir en arrière avant d’envoyer.
- **Écrire à votre équipe** — Vos messages restent dans l'application et sont partagés avec votre équipe de soins. En cas d'urgence, composez le 911 : la messagerie ne remplace pas un appel.
- **Décider qui voit votre suivi** — Écran Mon compte. Vous y voyez qui a accès à votre dossier, et vous pouvez retirer cet accès vous-même. Le retrait prend effet immédiatement.

### Parcours : Accompagner une personne

- **Pour** : Proche aidant, personnel de milieu de vie
- **Voir qui vous a autorisé** — Écran Les personnes que j'accompagne. C'est la personne suivie qui ouvre cet accès, depuis son propre compte — personne ne peut le faire à sa place.
- **Dans la limite de ce qui est consenti** — Consulter ses mesures, en saisir pour elle, recevoir ses alertes : chacune de ces portées est accordée séparément, et peut être retirée séparément.

## Communication : messages et appels (module `communication`)

### Écran « Messagerie et appels » — web, `/messagerie`

- **Ouvert à** : Intervenant clinique, Pilotage clinique, Personnel de milieu de vie, Proche aidant, Personne suivie
- **À quoi sert l'écran** — Les conversations à gauche, le fil choisi à droite : messages écrits et appels audio ou vidéo.
- **Dans la page Messages** — Cet écran est une vue de la page « Messages », ouverte par l'entrée de la barre supérieure : les liens au-dessus du titre mènent aux autres vues (échanges, messagerie, avis), chacune avec son nombre de non-lus.
- **Écrire** — Choisissez une conversation, rédigez, puis « Envoyer le message ». « Marquer comme lu » signale que le fil a été lu ; « Actualiser » recharge la liste.
- **Règles** — Rien ne part par courriel : un renseignement de santé ne quitte pas la plateforme. Un message envoyé ne peut être ni modifié ni supprimé — il fait partie du dossier.
- **En cas de difficulté** — « Aucune conversation pour l'instant » : un fil apparaît dès qu'un message est échangé. Si la liaison instantanée ne s'établit pas, votre réseau la bloque peut-être. Certaines habilitations permettent de lire les échanges, non d'y écrire.

### Écran « Échanges entre intervenants » — web, `/echanges`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Les discussions à gauche — groupes de vos équipes, groupes transverses, échanges à deux —, le fil choisi à droite. Sous 1024 px, un volet à la fois : « Retour aux discussions » ramène à la liste.
- **Dans la page Messages** — Cet écran est une vue de la page « Messages », ouverte par l'entrée de la barre supérieure : les liens au-dessus du titre mènent aux autres vues (échanges, messagerie, avis), chacune avec son nombre de non-lus.
- **Écrire et répondre** — Rédigez dans « Message », joignez au besoin une pièce (PDF, PNG, JPEG ou texte, 10 Mio et 5 pièces au plus), puis « Envoyer ». « Répondre » cite le message; « Répondre en privé » ne sera lu que de son auteur. Votre message se « Modifier » (les versions restent) ou se « Supprimer » (sa place reste, « supprimé par … »).
- **Réagir et suivre** — Quatre réactions : « Bien reçu », « Fait », « Merci », « Je regarde »; la vôtre est marquée « enfoncée ». Sous vos messages, « Envoyé à …, reçu par …, lu par … » dit où ils en sont.
- **Groupes et fils à deux** — Le groupe de votre équipe suit l'organisation : aucune saisie. Le pilotage crée un groupe transverse (« Nouveau groupe ») et le modère : « Gérer le groupe » pour inviter un collègue ou, comme membre, le compte d'un partenaire actif, nommer un modérateur, retirer, archiver. « Écrire à un collègue » ouvre votre fil à deux, toujours le même.
- **Appeler** — « Appeler (voix) » ou « Appeler (vidéo) » fait sonner les autres personnes du fil; « Rejoindre l'appel », « Laisser sonner », « Quitter l'appel ». Le dernier qui part termine l'appel; personne ne répond en deux minutes : il est manqué. Rien n'est enregistré.
- **Règles** — Un fil où vous ne participez pas est introuvable. Rien ne part par courriel ni par texto; chaque geste est consigné au journal, jamais le texte. Une pièce passe l'antivirus avant d'être gardée, chiffrée, et n'est pas versée au dossier : la verser reste un geste du dossier.

### Écran « Messages : avis à traiter » — web, `/messages`

- **Ouvert à** : Toute personne connectée, selon ses droits : intervenante, pilote clinique, personne de l'inscription, partenaire
- **À quoi sert la page** — L'entrée « Messages » de la barre supérieure mène ici, sur tout écran. Elle réunit trois vues, chacune à son adresse et offerte selon vos droits : « Échanges entre intervenants », « Messagerie avec les usagers » et « Avis ». Chaque vue écrit son nombre de non-lus ou d'avis à traiter; « Messages » dans la barre compte les non-lus des deux conversations et mène à la vue où ils attendent.
- **Les avis** — Chaque avis dit sa nature, « Action requise » ou « Information », sa date et son objet, et porte son geste : « Trancher » un changement de situation, « Décider » d'une correction de service rendu, « J'en prends connaissance » d'une affectation changée, « Ouvrir les tâches » en retard, « Ouvrir dans le portail » un avis partenaire, « Ouvrir » une notification. Ce qui demande un geste vient d'abord.
- **Règles** — Courriel et texto n'envoient qu'une invitation neutre, sans renseignement clinique : tout se lit ici. Un avis n'est lu que si son écran vous est ouvert; les corrections, seulement si vous pouvez les trancher.
- **En cas de difficulté** — « Rien à traiter. » : aucun avis ne vous attend. « Certains avis n'ont pu être lus » nomme les sources en panne; « Relire les avis » les relit, les autres restent affichés.

### Écran « Messages de l'équipe » — mobile, onglet `messages-equipe`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Les fils d'échanges dont vous êtes membre : le groupe de votre équipe, les groupes transverses, les fils à deux. Seuls les membres d'un fil le lisent. Les fils qui ont des messages non lus viennent en tête, avec « Non lu » écrit.
- **Lire et répondre** — Touchez un fil pour lire ses messages : il est alors marqué lu. Écrivez votre réponse, puis « Envoyer ». Un fil que vous pouvez seulement lire le dit.
- **Sans réseau** — La réponse écrite sans réseau attend sur l'appareil, chiffrée, et l'écran indique combien de réponses attendent. Elles partent dans l'ordre à la prochaine ouverture des messages avec du réseau. La liste des fils, elle, exige le réseau.

### Écran « Messages » — mobile, onglet `messages`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant, Personne suivie
- **Écrire à son équipe** — Champ « Écrire à mon équipe », puis « Envoyer ». « Marquer comme lu » signale que vous avez lu.
- **Une question ?** — « Une question ? Demander à l'aide automatisée » ouvre l'aide automatisée, si vous l'avez autorisée dans l'onglet Santé.
- **Règles** — Vos messages sont partagés avec votre équipe de soins ; un message envoyé ne peut être ni modifié ni supprimé. En cas d'urgence, composez le 911 : la messagerie ne remplace pas un appel.
- **Sans réseau** — Vos anciens messages restent lisibles ; un nouveau message ne partira qu'au retour de la connexion.

### Dépannage : Les appels sont-ils enregistrés ?

Jamais. Ce n'est pas un réglage qu'on pourrait activer : le jeton d'accès au serveur média n'accorde pas cette autorisation, et aucun composant d'enregistrement n'est déployé.

### Dépannage : Un partenaire peut-il lire nos échanges d'équipe ?

Non. Un compte rattaché à un partenaire actif n'entre que dans un groupe transverse où un modérateur l'invite, comme membre; il ne voit ni les groupes d'équipe, ni les fils à deux, ni l'annuaire. Si son rattachement est retiré, il perd l'accès à sa lecture suivante.

## Télésurveillance : mesures, protocoles et alertes (module `telesurveillance`)

### Écran « Tableau de bord populationnel » — web, `/tableau-bord`

- **Ouvert à** : Intervenant clinique, Pilotage clinique
- **À quoi sert l'écran** — Les alertes ouvertes de l'établissement, les plus prioritaires d'abord, avec quatre indicateurs : alertes ouvertes, urgentes ou critiques, délai dépassé, alerte la plus ancienne. Le délai de prise en charge de chaque niveau est un paramètre de l'établissement (« delaiPriseEnCharge…Minutes » du module de télésurveillance); par défaut, 48 heures pour une information, 24 pour une vigilance, 4 pour une urgente, 1 pour une critique.
- **Trier la file** — Filtres par niveau : « Toutes », « Critiques », « Urgentes », « Vigilance », « Information ». « Actualiser » recharge la file.
- **Traiter une alerte** — Le motif de l'alerte ouvre le dossier de la personne. « Prendre en charge » (intervenante) ; « Escalader… » demande pourquoi l'alerte appelle quelqu'un d'autre, en cinq caractères au moins ; « Fermer… » demande la disposition à documenter, par exemple « Faux positif documenté » ou « Aucune action requise ».
- **En cas de difficulté** — « Aucune alerte à traiter » : aucun filtre ne correspond, ou la file de l'établissement est vide.

### Écran « Cohorte suivie » — web, `/cohorte`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Les usagers de l'établissement, quel que soit l'état de leur suivi.
- **Chercher** — Filtres « Suivis en cours », « Actifs », « Suspendus », « Tous », et recherche par usager ou protocole. « Ouvrir » mène au dossier de télésuivi.
- **Au dossier de télésuivi** — Jours de suivi, taux de transmission, version des seuils, alertes récentes et tendances. « Ouvrir le dossier de santé » ; « Suspendre le suivi » demande un motif ; « Clore le suivi » demande un motif de clôture choisi dans une liste.
- **À surveiller** — La personne la plus préoccupante est parfois celle qui ne déclenche rien — précisément parce qu'elle ne transmet plus.

### Écran « Protocoles de télésuivi » — web, `/protocoles`

- **Ouvert à** : Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Paramètres surveillés, fréquences et règles d'alerte. Le brouillon se modifie librement ; la publication engage les prochains suivis.
- **Rédiger** — « Nouveau protocole » (code et intitulé), puis « Créer le brouillon ». Ajoutez les paramètres (fréquence, tolérance, seuils) et les règles d'alerte ; « Enregistrer le brouillon ».
- **Publier** — « Simuler sur N jours » rejoue le brouillon sur l'historique réel ; « Publier » reste fermé tant que le brouillon n'a pas été simulé. Un suivi ouvert conserve la version sous laquelle il a commencé : publier ne rattrape jamais un usager en cours de route.
- **En cas de difficulté** — Un protocole sans paramètre ne collecte rien ; sans règle, il collecte sans jamais rien signaler. Le code doit rester court et stable : il figurera dans les dossiers.

### Écran « Accueil » — mobile, onglet `accueil`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant, Personne suivie
- **À quoi sert l'onglet** — L'écran d'ouverture : votre prochaine visite, ce que l'équipe attend de vous aujourd'hui, et vos messages non lus.
- **La prochaine visite** — Le jour, l'heure approximative (« vers 9 h » : la tournée peut avancer ou reculer un peu), le métier de l'intervenante, le service et la durée. « Intervenante à confirmer » : personne n'est encore assigné. Une visite annulée est écrite en toutes lettres; « L'heure a changé » signale un déplacement. « Toutes mes visites » déplie les suivantes.
- **Aujourd'hui et les messages** — « Envoyer une mesure » ouvre l'onglet Mesures; « Lire et répondre » ouvre vos messages.
- **En cas de difficulté** — Sans réseau, les visites ne se lisent pas : elles reviennent au retour du réseau. L'application ne sert pas aux urgences : composez le 911; pour un conseil santé, Info-Santé 811.

### Écran « Mes mesures » — mobile, onglet `taches`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant, Personne suivie
- **À quoi sert l'onglet** — Les mesures attendues aujourd'hui, et ce que vous avez déjà transmis. Les rappels s'affichent en premier.
- **Saisir une mesure** — « Saisir ma mesure », inscrivez la valeur, puis « Envoyer ». « Annuler » referme sans rien envoyer. « Cette mesure était attendue » : vous pouvez la prendre maintenant.
- **Sans réseau** — Vous pouvez tout de même inscrire vos mesures : elles sont enregistrées sur l'appareil et partiront dès que le réseau reviendra. Le nombre de mesures en attente est affiché.
- **En cas d'urgence** — Composez le 911 : l'application ne remplace pas un appel à votre équipe de soins.

### Écran « Lectures en attente de revue » — web, `/interpretations`

- **Ouvert à** : Intervenant clinique, Pilotage clinique
- **À quoi sert l'écran** — Les lectures produites par l'aide à l'interprétation, en attente de revue. Tant qu'une lecture n'est pas relue, elle ne fonde aucune décision et n'ouvre aucune tâche.
- **Relire** — « Ouvrir le dossier pour relire » mène au dossier de santé de la personne. « Valider sans commentaire » (intervenante) retire la lecture de la file. Au dossier : « Valider », « Corriger » ou « Écarter » — ces deux derniers demandent un motif —, ou « Retenir et ouvrir une tâche ».
- **Règle** — Le pilotage clinique lit la file, mais ne statue pas.
- **En cas de difficulté** — « Aucune lecture en attente » : tout a été relu. « Lecture introuvable » : elle n'existe pas, ou elle appartient au dossier d'un autre établissement.

### Écran « Horaire des rappels » — web, `/horaire-des-rappels`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Fixer quand les rappels peuvent être présentés aux personnes suivies, et avec quelle avance. Ce réglage s'applique à tous les protocoles de l'établissement.
- **Régler** — Début et fin de la journée, fuseau, avance et délai de grâce — en minutes, de 1 à 1440 —, puis « Enregistrer l'horaire ». Le fuseau est facultatif : « Celui de l'établissement » suit le fuseau fixé dans les paramètres (module plateforme); un fuseau choisi s'impose aux seuls rappels. Les autres champs sont obligatoires.
- **Règle** — Hors de cette plage, aucun rappel n'est présenté, même si l'échéance est proche.
- **Tant que rien n'est fixé** — L'écran l'indique et présente les valeurs appliquées par défaut, de 8 h à 20 h.

### Parcours : Suivre sa cohorte au quotidien

- **Pour** : Intervenante, intervenant
- **Commencer par le tableau de bord** — La file d'alertes, la plus prioritaire d'abord. Chaque alerte affiche la valeur qui l'a déclenchée et le seuil qui s'appliquait ce jour-là.
- **Regarder aussi qui ne dit rien** — Écran Cohorte. La personne la plus préoccupante est parfois celle qui ne déclenche rien — précisément parce qu’elle ne transmet plus.
- **Ouvrir le dossier, documenter sur place** — Mesures, tendance, seuils appliqués, appareils connectés. L'intervention se rédige au bas du dossier, dans un brouillon enregistré automatiquement (et à la sortie de chaque champ, ou par « Enregistrer le brouillon ») : vous seul le voyez, il se reprend plus tard depuis « Mes brouillons », et il n'entre au dossier qu'au clic sur « Inscrire la note ». Un gabarit, proposé selon votre profession, votre rôle, votre service, l'usager et le contexte d'intervention déclaré, amorce le texte (« Partir du gabarit »). « Service », facultatif, rattache la note au service offert au titre duquel l'intervention a été faite : c'est lui que le filtre « service » de la chronologie du dossier retient. Quitter le dossier avec une saisie non enregistrée ouvre un dialogue : enregistrer et quitter, quitter sans enregistrer, ou rester. Une fois inscrite, une note ne s'efface pas : « Rectifier » ajoute une nouvelle note qui désigne la précédente, laquelle reste lisible et inchangée. Le motif de la rectification est obligatoire, sauf si l'établissement l'a rendu facultatif pour ce type de note, et s'affiche sous la note rectificative ; une rectification antérieure à cette exigence indique « Motif : non consigné (antérieur) ». « Ajouter un addenda » complète une note sans la corriger : l'addenda s'affiche sous elle, avec son auteur, sa date et son heure. « Signature », sous une note ou sous un addenda, ouvre son panneau de signature : signer, cosigner ou approuver selon la règle de l'établissement pour les notes d'intervention et pour leurs addenda; un addenda se signe à part, sans changer la note. « Nature » ne propose que les types de note que votre champ d'exercice permet. Une note consignée longtemps après l'intervention porte la mention « Note tardive », avec le délai écoulé (seuil : paramètre « noteTardiveApresMinutes » du dossier de santé).
- **Appeler, écrire, enseigner** — Message, appel audio ou vidéo, remise d'une fiche d'enseignement — tout depuis le dossier. Aucun appel n'est enregistré, jamais. Écrire, appeler, saisir une mesure ou demander une lecture sont des actes de soin : ils s'offrent selon les permissions de votre rôle et, si votre rôle est limité à vos équipes, pour leurs usagers seulement.

### Parcours : Régler les protocoles et les questionnaires

- **Pour** : Pilote clinique
- **Rédiger un protocole** — Paramètres suivis, fréquence attendue, seuils de référence, règles d’alerte. Une version publiée ne se modifie plus : on en publie une nouvelle, et les suivis en cours gardent la leur.
- **Composer un questionnaire** — Les questions de relance ne se posent que si la réponse les appelle. Le serveur recalcule le même parcours à la soumission et refuse toute réponse à une question qu'il n'a pas posée.
- **Publier du contenu éducatif** — Une fiche remise reste dans la version où elle a été remise : une correction ultérieure ne change pas ce que la personne a déclaré avoir lu.
- **Lire ce que la plateforme sert à faire** — Écrans Rapports, Utilisation et Extraction. Les jeux d'évaluation sont pseudonymisés : aucun nom d'usager n'en sort.

### Dépannage : Une mesure a été prise sans réseau. Est-elle perdue ?

Non. L'application du domicile la garde sur l'appareil et la transmet au retour du réseau, en conservant son heure réelle de prise — une mesure du mardi reste une mesure du mardi.

## Usagers, comptes et consentements (module `usager`)

### Écran « Usagers » — web, `/registre-usagers`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Rechercher une personne suivie, en inscrire une, ou en importer plusieurs — depuis le dossier clinique ou depuis un fichier. Quatre onglets : « Registre », « Dossier clinique », « Index patient », « Fichier ».
- **Inscrire une personne** — « Nouvelle fiche » : numéro d'assurance maladie, nom de famille, prénom, date de naissance ; téléphone et courriel sont facultatifs. Puis « Créer la fiche ». Le numéro est contrôlé à la saisie : quatre lettres puis huit chiffres, et sa clé de contrôle.
- **Rapatrier du dossier clinique** — « Chercher », puis « Examiner » ou « Comparer » : les écarts avec la fiche locale sont montrés champ par champ. « Rapatrier et écraser les écarts » remplace la valeur locale ; « Renoncer » abandonne.
- **Interroger l'index patient** — Onglet « Index patient » : numéro d'assurance maladie, ou nom et prénom, puis « Interroger l'index ». L'index propose, vous choisissez : « Inscrire » crée la fiche, « Rattacher à la fiche » porte l'identifiant de l'index à une fiche identique. Une fiche qui diffère n'est pas écrasée : les écarts sont montrés. Si l'index ne répond pas, inscrivez la personne à la main.
- **Importer un fichier** — Fichier .csv, .txt ou .tsv. Le numéro d'assurance maladie sert de clé : relancer le même fichier ne crée pas de doublon. Le compte rendu énumère chaque ligne refusée avec son motif.
- **Recherche détaillée** — « Recherche détaillée » : nom, prénom, date de naissance, numéro d'assurance maladie, numéro de dossier, adresse (début de la rue, municipalité ou code postal) et identifiant source (I-CLSC, index patient maître), chacun dans son champ. Les critères donnés se cumulent; au moins un est requis. Chaque personne trouvée mène à sa fiche.
- **L'espace de l'usager** — Le nom d'une personne au registre ouvre son espace, à l'adresse « /usagers/{identifiant} ». En tête, le bandeau « Identité et consignes » : nom, âge, numéro d'assurance maladie masqué (les quatre derniers caractères seulement), milieu de vie en vigueur, consignes de sécurité en vigueur et allergie la plus grave — chacune n'apparaît qu'avec le droit de la lire. « Nouvelle note » mène à l'onglet « Notes et formulaires »; « Planifier » ouvre l'agenda. Dessous, les onglets, chacun à sa propre adresse (« /usagers/{identifiant}/fiche », « …/sante »…) pour le lien direct et le retour arrière : Aperçu, Fiche, Chronologie, Santé, Plans, Notes et formulaires, Services, Documents, Partenaires, Historique. Un onglet que votre rôle ne permet pas n'est pas affiché. Sur un téléphone, les onglets deviennent la liste « Section du dossier » (choisissez, puis « Afficher la section »), et en faisant défiler, le bandeau se réduit à une ligne « nom · nombre de consignes » qui y ramène.
- **L'aperçu** — L'onglet « Aperçu », ouvert en premier, résume en quatre cartes ce qui s'en vient et ce qui est ouvert : « Prochaines interventions » (celles de l'usager à votre agenda, sur sept jours), « Plans en vigueur », « Tâches ouvertes » (« En retard » écrit) et « Dernières notes » (les trois éléments les plus récents de la chronologie). Chaque carte mène à l'écran qui détaille; une carte que votre rôle ne permet pas n'est pas affichée, et une carte qui ne peut être lue le dit à sa place. Les onglets « Services » et « Partenaires » mènent, pour l'instant, aux écrans de l'équipe où ces informations se lisent.
- **Ouvrir la fiche de l'usager** — L'onglet « Fiche » de l'espace montre la fiche synthèse : identité et coordonnées, numéro de dossier, langue, préférences, adresses (dont le lieu de prestation), personnes-ressources, identifiants sources, milieu de vie, heures autorisées, évaluations du RSIPA et consignes de sécurité. Le numéro d'assurance maladie y est masqué (« TREL •••• 1216 ») : « Afficher le NAM » le montre en entier, et ce geste est inscrit au journal des accès à votre nom — le numéro lui-même n'y est jamais recopié; « Masquer le NAM » le masque de nouveau. Les allergies et problèmes de santé ne sont plus répétés dans la fiche : l'allergie la plus grave est au bandeau, le détail à l'onglet « Santé ». L'export du dossier est à l'onglet « Documents ».
- **Modifier la fiche** — « Modifier la fiche » ouvre le formulaire à la place de la fiche. Une seule adresse est le lieu de prestation; une personne-ressource a un lien, un rôle et au moins un téléphone ou un courriel. Dès trois lettres de son nom, les proches qui ont déjà un compte sont proposés : en choisir un reprend son nom exact et, si son identifiant est une adresse, remplit le courriel encore vide; le code postal a la forme A1A 1A1. « Enregistrer la fiche » : si quelqu'un l'a modifiée entre-temps, l'enregistrement est refusé — rechargez la page pour repartir de sa version. L'identité (nom, NAM, naissance) se corrige au registre.
- **Historique de la fiche** — « Historique de la fiche » : chaque modification, la plus récente d'abord, avec son auteur, sa date et son heure, et chaque champ avant et après — identité comprise. L'historique ne se corrige pas.
- **Chronologie du dossier** — Onglet « Chronologie » de l'espace de l'usager : tout ce qui est arrivé à la personne, la date d'effet la plus récente d'abord — notes d'intervention (avec leurs addenda et rectifications, la note tardive signalée), fiches de formulaire et leurs corrections, versions des plans, demandes de services et leurs pas, interventions planifiées (annulées comprises), services rendus (avec les tâches réalisées), consentements, et le dossier de santé. Seules paraissent les rubriques que votre rôle permet de lire. « Filtres (n actifs) » — ouverts d'emblée sur un écran large, repliés sur tablette et téléphone : texte cherché dans le titre, le détail et les compléments, période (du… au…, jours compris), service et acte réalisé; « Plus de filtres » ajoute rubriques, auteur et équipe. Seuls les services et actes présents au dossier sont proposés; une note d'intervention est retenue par le filtre « service » quand le service a été précisé à sa rédaction; « Appliquer les filtres » relit la première page et annonce le nombre d'éléments affichés. Si aucun élément ne répond aux filtres, l'écran le dit et propose « Effacer les filtres ». « Détails » déplie un élément : sa consignation, ses compléments, ses signalements.
- **Historique du dossier** — Onglet « Historique » de l'espace de l'usager : qui a modifié quoi et quand, toutes rubriques confondues — versions de la fiche champ par champ, rectifications et addenda des notes, corrections de fiches, versions des plans, pas des demandes, déclarations de consentement, planification et annulation des interventions. Il se lit dans les historiques que chaque rubrique conserve en ajout seul : rien ne s'y modifie.
- **Pièces jointes au dossier** — Dans l'onglet « Documents » de l'espace de l'usager — leur seule place —, la section « Pièces jointes » liste les documents, photos et médias joints. Pour en joindre un : choisissez la catégorie, donnez un titre, choisissez le fichier (PDF, JPEG, PNG, MP3 ou MP4 selon la catégorie, 8 Mo au plus), puis « Joindre au dossier ». Le format est vérifié au contenu : un fichier renommé est refusé. Le contenu est chiffré par la clé de l'établissement. « Télécharger » enregistre la pièce sans l'afficher en ligne. « Retirer » demande un motif : la pièce reste listée, retirée, et ne se télécharge plus; elle est conservée et détruite avec le dossier. Les catégories, leurs formats et leurs tailles se règlent à l'écran Référentiels (« Catégories de pièces jointes au dossier »).
- **Exporter le dossier** — Dans l'onglet « Documents » de l'espace de l'usager, carte « Export du dossier » (son contenu y est décrit avant le geste), choisissez le format de l'export, puis « Exporter le dossier ». L'export est complet : chaque rubrique que vous avez le droit de lire, entière, et les pièces jointes versées au dossier si vous avez le droit de les consulter. Le format « Archive ZIP » télécharge « dossier.pdf », document lisible et imprimable au format PDF/A-2b; un fichier JSON par rubrique dans « rubriques »; chaque pièce jointe dans « pieces-jointes », telle qu'elle a été déposée; et « manifeste.json », qui donne l'auteur, la date, l'établissement, l'empreinte SHA-256 de chaque fichier, les rubriques incluses et celles exclues avec leur raison (module non offert, rubrique que vous n'avez pas le droit de lire). Une pièce retirée du dossier est décrite, avec le motif du retrait, mais son contenu n'est pas livré. Le format « FHIR R4 » télécharge un seul fichier JSON, un Bundle FHIR R4 de type document : problèmes de santé, allergies et médication en ressources FHIR, les autres rubriques et chaque pièce jointe en documents, les rubriques exclues avec leur raison; les libellés y restent en texte libre et les codes sont propres à l'établissement, sans code SNOMED CT ni LOINC. L'écran affiche le nom du fichier et son empreinte : notez-la pour vérifier plus tard le fichier reçu. Le bouton n'apparaît qu'avec la permission d'exporter, confiée par défaut au pilotage clinique; chaque export est inscrit au journal, avec son format et le nombre de pièces jointes livrées. Le format d'archivage de l'établissement (PDF/A, FHIR, CDA) n'est pas encore confirmé.
- **L'onglet Santé** — Onglet « Santé » de l'espace de l'usager (adresse « …/sante ») : en tête, les liens « Volets du dossier de santé » — Problèmes, Allergies, Profil médicamenteux, Consultations, Chronologie et mesures, Médication en SAD, Aide à l'interprétation — mènent chacun au titre de sa section et y placent le focus. Les volets se suivent sur la même page, l'un sous l'autre; chacun dit son nombre de lignes (actives pour les problèmes et la médication). « Consigner un problème », « Consigner une allergie », « Consigner un médicament », « Consigner une consultation » ne sont offerts que pour les volets que votre champ d'exercice permet d'écrire; la lecture reste entière. Les pièces jointes sont à l'onglet « Documents ».
- **Notes et formulaires** — Onglet « Notes et formulaires » de l'espace de l'usager (« Nouvelle note » du bandeau y mène; l'ancienne adresse « …/formulaires » aussi) : les deux façons d'écrire au dossier. D'abord la note d'intervention : « Contexte d'intervention », gabarit, nature (seuls les types que votre champ d'exercice permet), service, durée et « Ce qui a été fait »; le brouillon s'enregistre de lui-même et se reprend depuis « Mes brouillons »; « Inscrire la note » la verse au dossier. Une note inscrite ne se modifie pas : « Ajouter un addenda » la complète, « Rectifier » en écrit une nouvelle qui la désigne, et le panneau « Signature » la signe. Ensuite les « Formulaires cliniques ». La prise en charge et les échanges suivent, en attendant leur propre onglet. Tout se relit ensuite dans l'onglet « Chronologie ».
- **L'onglet Plans** — Onglet « Plans » de l'espace de l'usager (adresse « …/plans »; la carte « Plans en vigueur » de l'aperçu y mène, et un lien vers un plan depuis une demande de services y ouvre ce plan) : en tête, les liens « Sections de l'onglet Plans » — Plans de l'usager, Plan affiché, Circuit de signatures, Remise à l'usager, Chronologie des versions, Partenaires au plan — mènent chacun au titre de sa section et y placent le focus; seules les sections affichées ont leur lien. Chaque plan de la liste dit sa version en vigueur et où en est la signature de sa dernière version, en mots : « Étape 2 sur 3 : cosignature, attendue de « … » (0 sur 1) », « Signé, circuit complet » ou l'état de signature. « Lire le plan » l'affiche dessous, marqué comme plan courant. Sous la version affichée, le panneau « Signature » montre le circuit étape par étape et les gestes ouverts à votre rôle, puis « Remettre le plan à l'usager » produit son PDF. Un PSI montre ses partenaires externes, qui le lisent en lecture seule. Le ciblage des types de plan et les gabarits ne sont pas ici : ils restent à l'écran « Plans d'intervention ».
- **Remplir un formulaire clinique** — Dans l'espace de l'usager, onglet « Notes et formulaires », section « Formulaires cliniques » : choisissez le « Contexte d'intervention » — la liste ne propose que les formulaires qui s'appliquent —, le formulaire, puis « Ouvrir la saisie ». Les réponses tirées du dossier sont déjà remplies, avec leur provenance. Le brouillon s'enregistre de lui-même quelques secondes après chaque modification; « Saisies en cours » permet de le reprendre plus tard. « Finaliser la fiche » l'enregistre au dossier après vérification; « Abandonner la saisie » le referme sans rien enregistrer. Une fiche remplie ne se modifie pas : « Corriger cette fiche » ouvre le même formulaire prérempli, avec un « Motif de la correction » (obligatoire sauf si l'établissement l'a rendu facultatif pour ce formulaire); « Enregistrer la correction » ajoute une fiche nouvelle, liée à l'originale, qui reste lisible avec la mention « Corrigée par une fiche plus récente ». Seuls les formulaires que votre champ d'exercice permet sont proposés.
- **Milieu de vie** — La carte « Milieu de vie » de la fiche dit où vit l'usager — domicile, RPA, RI, RTF, CHSLD ou autre milieu de la liste de l'établissement —, à quelle adresse on intervient et depuis quand, avec l'historique des déclarations. « Déclarer un milieu de vie » : le type, la ressource du répertoire des partenaires qui l'héberge s'il y a lieu, l'adresse où l'on intervient (proposée d'après la ressource, ou le lieu de prestation pour un domicile), une précision facultative (chambre, résidence hors répertoire) et le jour depuis lequel l'usager y vit. Rien ne se réécrit : le milieu précédent vaut jusqu'à la veille; une déclaration du même jour remplace la précédente, qui reste à l'historique; un jour à venir annonce un changement. La planification en tire le lieu proposé des interventions de l'usager. Le milieu se déclare par qui modifie la fiche, et se lit par qui la consulte.
- **Heures autorisées en allocation directe (CES/AAD)** — La carte « Heures autorisées en allocation directe (CES/AAD) » de la fiche porte les heures que la décision d'allocation directe (AAD, anciennement chèque emploi-service) autorise à l'usager : tant d'heures par semaine ou par mois, pour un service de la liste de l'établissement, pendant une période de validité, avec les besoins visés et la décision (jour et référence). « Inscrire des heures autorisées » ajoute une autorisation; plusieurs peuvent valoir ensemble, une par service. « Remplacer » reprend une autorisation pour une décision nouvelle : l'ancienne reste à l'historique, marquée remplacée, et ne vaut plus; rien ne se réécrit. Seules les heures autorisées sont au dossier : les heures réellement effectuées restent au Centre de traitement du CES/AAD, elles ne sont ni importées ni versées à I-CLSC. Les heures s'inscrivent par qui modifie la fiche, et se lisent par qui la consulte.
- **Médication en SAD : administrations et suivi infirmier** — La carte « Médication en SAD » de l'onglet « Santé » documente l'administration des médicaments du profil — acte délégué — et le suivi infirmier de la médication. « Consigner une administration » : le médicament du profil, l'issue — prise prévue (heure et dose), donnée (heure, dose, voie) ou non donnée (motif) —; la voie est celle du médicament, modifiable. Une prise prévue se « Documente » une seule fois, donnée ou non donnée. Une administration erronée se « Corrige » par addendum motivé : elle reste lisible, marquée corrigée. Si l'établissement a réservé l'administration par une voie à certains champs d'exercice (écran « Règles de consignation »), une prise donnée ou non donnée par cette voie est refusée hors de ces champs. « Consigner un suivi » : l'heure, l'adhésion observée à la prise (liste de l'établissement), les effets secondaires, la réaction ou l'allergie observée et l'intervention qui en découle — exigée pour un écart, un effet ou une réaction. La réaction peut être versée au volet allergique (substance, catégorie, criticité) : une allergie déjà connue de la même substance est reprise telle quelle, jamais écrasée. Une tâche de suivi peut être ouverte, avec ce qu'il faut faire et l'échéance. La validation, la préparation et la distribution pharmaceutiques ne sont pas tenues dans Télésoin. La carte se lit par le personnel qui consulte le dossier de santé; elle se consigne par l'intervenant qui consigne au dossier.
- **Évaluations du RSIPA** — La carte « Évaluations du RSIPA » de la fiche porte les évaluations versées depuis un export du RSIPA (écran « Évaluations du RSIPA ») : jour de l'évaluation OEMC, profil ISO-SMAF, score SMAF, nature, numéro et sommaire, tels que le RSIPA les a calculés, la plus récente d'abord. Chacune dit sa provenance : RSIPA, fichier, ligne, version du format, qui l'a importée et quand. La carte se lit par qui consulte la fiche; rien ne s'y saisit : l'OEMC reste au RSIPA.
- **Consignes de sécurité** — « Ajouter une consigne » : catégorie, texte, date de début et, si on la connaît, date de fin. Une consigne en vigueur s'affiche en bandeau « Attention » en tête de la fiche, du dossier de télésuivi et du dossier de santé. Une consigne dont la catégorie exige deux intervenants (« Intervention à deux » par défaut) empêche aussi d'assigner un intervenant seul à ses interventions planifiées, tant qu'elle n'est pas retirée. Elle ne se supprime pas : « Retirer », avec un motif; elle reste lisible parmi les consignes de l'usager.
- **Règle** — L'inscription et l'import sont réservés aux agents d'inscription ; les autres métiers consultent le registre et y recherchent une personne. La fiche se lit par ceux qui consultent le registre; elle se modifie par l'inscription et l'intervenante; les consignes de sécurité se donnent et se retirent par l'intervenante et le pilotage clinique.

### Écran « Rattachements » — web, `/rattachements`

- **Ouvert à** : Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Rattacher chaque usager à son territoire de résidence et à ses programmes (programmes-services du cadre normatif : SAPA, DP, DI-TSA, santé physique, soins palliatifs, santé mentale, services généraux), chaque intervenant à son port d'attache, et voir la charge de cas qui en découle par territoire.
- **Rattacher un usager** — Section « Usagers » : recherchez la personne, « Modifier », choisissez son territoire et cochez ses programmes, puis « Enregistrer ». Un usager peut rester sans territoire : on ne lui en invente pas.
- **Fixer un port d'attache** — Section « Intervenants » : « Modifier », choisissez l'unité d'attache de l'intervenant, ou « Aucun ». Ses équipes se règlent à l'écran Organisation.
- **Lire la charge des territoires** — Section « Charge des territoires » : usagers rattachés, intervenants attachés et capacité, unité par unité, selon la charge de cas cible qui y vaut (et sa provenance). Une cible à zéro signifie qu'aucune cible n'est fixée : fixez-la à l'écran Paramètres, ou par lieu à l'écran Paramètres par territoire.
- **En cas de difficulté** — « … est désactivé » : un territoire, une unité ou un programme désactivé ne se choisit plus; ce qui le porte déjà le garde. Le rattachement n'ouvre ni ne ferme l'accès au dossier.

### Écran « Consentements par finalité » — web, `/consentements`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Consigner ce que l'usager accepte ou refuse pour chaque finalité — communications, portail, recherche, objets connectés, partage avec les partenaires du réseau — avec la preuve : qui l'a recueilli, quand, par quel moyen et sur quelle version du texte d'information. L'historique de chaque finalité se lit sous elle, de la plus récente déclaration à la plus ancienne.
- **Consigner un accord ou un refus** — Recherchez l'usager, « Voir ses consentements », puis « Consigner » sous la finalité. Choisissez « Accord » ou « Refus », le moyen de recueil, et indiquez la référence de la version du texte présenté (par exemple le numéro et la version du formulaire). Le motif est facultatif. L'instant et votre identité sont ajoutés par la plateforme.
- **Révoquer** — Un accord en vigueur ne se refuse pas : il se révoque. « Consigner », puis « Révocation » et le moyen par lequel l'usager l'a demandé. La révocation est datée; l'accord qu'elle retire reste à l'historique, et les traitements concernés cessent dès le traitement suivant.
- **Lire l'effet** — Chaque finalité dit le traitement qu'elle encadre et s'il agit aujourd'hui. « Consentement exigé » : rien n'agit tant qu'un accord n'est pas consigné. Sinon, le traitement agit tant que l'usager ne s'y est pas opposé. Les finalités, leur traitement et cette règle se règlent à l'écran Référentiels (« finalite-de-consentement »).
- **En cas de difficulté** — « … est désactivée » : une finalité ou un moyen retiré de la liste ne se choisit plus pour un accord ou un refus; une révocation reste toujours possible. Un appairage d'appareil, un rappel ou l'accès d'un milieu de vie refusé « faute de consentement » nomme la finalité en cause : consignez la déclaration de l'usager ici, s'il y a lieu.

### Écran « Doublons d'usagers » — web, `/doublons-d-usagers`

- **Ouvert à** : Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Décider des dossiers qui pourraient être la même personne : l'index patient maître les signale (fusion A40, lien A24), ou un rapprochement trouve un NAM déjà porté par un autre dossier. Rien ne se fusionne d'office.
- **Fusionner ou écarter** — Comparez les deux dossiers (nom, NAM, date de naissance), écrivez le motif, puis « Fusionner » — le dossier versé rejoint le dossier conservé — ou « Écarter : deux personnes ». La fusion n'efface ni ne déplace aucune donnée.
- **Annuler une fusion** — « Afficher aussi les doublons déjà décidés », puis, sur une fusion, écrivez le motif et « Annuler la fusion » : les deux dossiers redeviennent distincts. Une déliaison reçue de l'index (A37) fait de même. Chaque décision reste à l'historique du doublon.

### Écran « Demandes d'accès au portail » — web, `/demandes-d-acces-au-portail`

- **Ouvert à** : Intervenant clinique, Inscription au suivi
- **À quoi sert l'écran** — Traiter les demandes d'accès au portail que les usagers ont faites eux-mêmes, au formulaire public « Demander l'accès au portail ». Une demande dont le nom, la date de naissance et le courriel concordent avec une seule fiche est acceptée d'office; les autres attendent ici. La file ne montre que ce que la personne a saisi, et une demande non traitée en est retirée à l'échéance fixée par l'établissement (30 jours par défaut).
- **Rapprocher et accepter** — Vérifiez d'abord l'identité de la personne (par exemple en la rappelant au numéro de sa fiche). « Rapprocher et accepter », cherchez sa fiche dès trois lettres, puis « Accepter et inviter » : l'accord de l'usager à la finalité « portail » est consigné, et le lien d'activation part au courriel inscrit à la fiche, jamais à celui saisi. Aucun code de remise : l'activation impose le second facteur.
- **Rejeter** — « Rejeter », écrivez le motif, puis « Rejeter la demande ». Rien n'est envoyé au demandeur. Chaque lecture de la file, acceptation et rejet est consigné au journal.
- **En cas de difficulté** — Une fiche sans courriel : vérifiez l'adresse auprès de la personne, inscrivez-la à sa fiche, puis acceptez de nouveau. Un compte déjà ouvert ou une invitation encore active se gèrent à la fiche, dans la section du portail de l'usager.

### Écran « Évaluations du RSIPA » — web, `/imports-rsipa`

- **Ouvert à** : Inscription au suivi
- **À quoi sert l'écran** — Verser aux dossiers les évaluations faites au RSIPA, sans les ressaisir : l'OEMC et le calcul du profil ISO-SMAF restent au RSIPA (addenda 1, Q13). Exportez-en un fichier CSV, choisissez-le ici; la solution en lit, pour chaque usager, le jour de l'évaluation OEMC, le profil ISO-SMAF (1 à 14) et, s'ils sont exportés, le score SMAF, la nature et le numéro de l'évaluation et son sommaire. Rien n'est recalculé.
- **Essayer d'abord** — « Essayer à blanc » lit le fichier sans rien verser et dit, ligne par ligne : à verser (et à qui), déjà versée, ambiguë ou rejetée, avec le motif. Un usager se reconnaît à son NAM ou à son identifiant RSIPA, jamais à son nom; le NAM lu n'est pas affiché. Une ligne fautive n'empêche pas les autres; un fichier qui ne suit pas le format est refusé en entier, en disant pourquoi. Au plus 2 Mio et 5 000 évaluations par fichier.
- **Trancher les lignes ambiguës** — Une ligne est ambiguë quand son NAM et son identifiant désignent deux usagers, que l'un d'eux ne désigne personne, ou que le nom du fichier n'est pas celui de la fiche. Choisissez l'usager parmi les candidats, ou laissez « Ne pas verser » : rien n'est deviné.
- **Verser** — « Verser aux dossiers » relit le même fichier et verse les lignes à verser et les lignes tranchées, en ajout seul, avec leur provenance : RSIPA, nom du fichier, ligne, version du format, qui l'a importé et quand. Verser de nouveau le même fichier ne verse rien de plus. Les évaluations versées se lisent à la fiche de l'usager, carte « Évaluations du RSIPA », et préremplissent les formulaires qui les nomment.
- **Le format du fichier** — Le format réel de l'export du RSIPA n'étant pas public, un gabarit d'hypothèse est livré (UTF-8, point-virgule, jours AAAA-MM-JJ, colonnes NAM, NO_USAGER_RSIPA, NOM, DATE_EVALUATION, PROFIL_ISO_SMAF, SCORE_SMAF, TYPE_EVALUATION, NO_EVALUATION, SOMMAIRE_OEMC) : à confirmer avec l'organisme. « Décrire le format » enregistre une version nouvelle — encodage, séparateur, écriture des jours, système de l'identifiant, en-tête de chaque colonne et motif —; la plus récente lit les fichiers suivants, et les précédentes restent lisibles.
- **Règle** — L'import et le format sont réservés à la permission « usager.rsipa.importer », donnée par défaut à l'inscription; chaque essai, versement et lecture est journalisé. Les évaluations versées se lisent par qui consulte la fiche.

### Écran « Ouverture du dossier depuis le DCI » — web, `/lancement-contextuel`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Le dossier clinique informatisé (DCI) ouvre la plateforme sur l'usager qu'il affiche, désigné par son NAM. Si vous êtes déjà en session — la même identité que celle du DCI —, vous arrivez directement au dossier, sans vous reconnecter.
- **Si le dossier ne s'ouvre pas** — L'écran dit pourquoi : aucun dossier de l'établissement ne porte ce NAM, ou vos droits ne permettent pas de l'ouvrir. Le lien « Chercher l'usager au registre » mène au registre. L'ouverture est journalisée comme une consultation du registre.

### Parcours : Inscrire une personne au suivi

- **Pour** : Agent d'inscription
- **Créer sa fiche** — Écran Usagers. Trois voies au choix : à la main, en rapatriant son identité du dossier clinique, ou en important un fichier. Le numéro d'assurance maladie sert de clé — relancer le même fichier ne crée pas de doublon.
- **Arbitrer les écarts avant de rapatrier** — Si la fiche existe déjà, les différences avec le dossier clinique sont montrées champ par champ. Votre équipe a pu corriger un téléphone que le dossier n'a pas encore : rapatrier l'écraserait.
- **Ouvrir son épisode de suivi** — Écran Cohorte. Choisissez le protocole : c'est lui qui décide des paramètres suivis, de leur fréquence et des seuils qui déclencheront une alerte.
- **Recueillir les consentements** — Un proche aidant ne voit rien tant que la personne ne l'y a pas autorisé. Elle peut retirer cet accès elle-même, à tout moment, depuis son espace.

## Dossier de santé, interventions et aide à l'interprétation (module `dossier-sante`)

### Écran « Plans d'intervention » — web, `/plans-d-intervention`

- **Ouvert à** : Intervenant clinique, Pilotage clinique
- **À quoi sert l'écran** — Produire et suivre les plans d'un usager — PTI, plan de soins, PI, PII, PSI ou autre type que l'établissement a ajouté — et lire leur évolution : chaque problématique avec son objectif, ses moyens, ses responsables, son échéance, le résultat attendu et le résultat atteint, et son état (actif, atteint ou cessé).
- **Ouvrir un plan** — Dans l'espace de l'usager, onglet « Plans » (à l'écran « Plans d'intervention », recherchez d'abord l'usager, puis « Voir ses plans »), choisissez « Ouvrir un plan ». Déclarez au besoin le contexte d'intervention, puis choisissez le type : seuls les types que votre champ d'exercice permet (règles de consignation) et que l'établissement a ciblés sur votre situation sont proposés; les autres sont nommés sous le titre, avec la raison. Donnez un titre et la date d'entrée en vigueur, puis décrivez au moins un élément. Une problématique peut être liée à un problème de la liste des problèmes du dossier. Les responsables se choisissent parmi les intervenants et les équipes de l'établissement; un PSI peut aussi nommer un partenaire (organisme, ressource) en texte libre.
- **Réviser** — « Réviser le plan » reprend la version la plus récente dans un formulaire. Modifiez ce qui change, ajoutez des éléments, et indiquez le motif de la révision et sa date d'entrée en vigueur. Un élément ne se retire pas : passez-le à « Cessé » avec son motif, ou à « Atteint » avec le résultat atteint. Chaque révision ajoute une version; aucune n'est jamais réécrite.
- **Lire l'évolution** — La chronologie liste les versions, de la plus récente à la plus ancienne, avec leur date d'entrée en vigueur, leur auteur, leur situation (en vigueur, à venir, remplacée) et ce qu'elles ont changé. « Comparer » deux versions dit, élément par élément, ce qui a été ajouté, modifié, atteint ou cessé, et chaque champ avant et après. « En vigueur » ne veut pas dire signé : la signature n'est pas offerte.
- **Signer une version** — Sous la version affichée, le panneau « Signature » dit où en est sa signature. L'autrice ou l'auteur de la version la signe : la boîte « Confirmez votre identité » s'ouvre à chaque signature, puis la version est figée par son empreinte. Si la règle de l'établissement l'exige, une autre personne du rôle désigné la cosigne, puis l'approuve; elle peut aussi refuser en donnant un motif. Une version signée ne se modifie plus : on la corrige en révisant le plan.
- **Remettre le plan à l'usager** — Sous la version affichée, « Remettre le plan à l'usager » produit son PDF : choisissez la langue du document (français ou anglais), puis « Produire le PDF à remettre ». Le navigateur enregistre « plan-d-intervention-v<numéro>.pdf » : ouvrez-le pour l'imprimer, ou transmettez-le à l'usager par un moyen sécurisé. Le document dit à qui il est remis, la version, sa situation ce jour-là — une version remplacée ou à venir le dit en toutes lettres —, chaque problématique avec son objectif, ses moyens, ses responsables, son échéance et son état. Les textes saisis sont remis tels qu'ils ont été écrits; la langue choisie ne traduit que ce qui les entoure. Chaque remise est journalisée, l'usager nommé (addenda 1, réponse 19).
- **En cas de difficulté** — « Une autre version a été enregistrée » : quelqu'un a révisé le plan pendant votre saisie; rouvrez-le avant de recommencer. « … n'engage pas de partenaire » : seul un type intersectoriel (PSI) admet un partenaire. « … est interdisciplinaire » : chaque élément actif d'un PII ou d'un PSI nomme un responsable. Les types et leurs attributs se règlent à l'écran Référentiels (« type-de-plan »).
- **Cibler les types de plan** — Le pilotage clinique ouvre « Administration », famille « Outils cliniques », « Types et gabarits de plan » (adresse « /parametrage/types-de-plan »; le lien « Configurer les types et les gabarits de plan », au bas de l'écran des plans, y mène). Sous « Ciblage des types de plan », chaque type actif se lit avec son ciblage (« Proposé à tous » ou les valeurs nommées). Choisissez un type : son ciblage actuel se coche; cochez les professions, rôles, services, programmes, territoires et contextes d'intervention auxquels il est proposé — aucune case cochée dans une dimension : elle ne restreint rien —, puis « Enregistrer le ciblage ». C'est une règle de pertinence : qui peut rédiger un type relève des règles de consignation. Un code inconnu est refusé, la raison s'affiche sous le formulaire.
- **Plans normés (gabarits)** — Un type peut suivre un gabarit (PTI, PII, PSI…) : son nom s'affiche sous le type choisi. Ses rubriques s'ouvrent dans le formulaire : les éléments sous les noms du gabarit, s'il en prévoit, et ses registres — constats de l'évaluation, directives infirmières, révisions… « Ajouter une inscription » ouvre une ligne datée du jour : donnez vos initiales et remplissez les champs; le numéro est attribué à l'enregistrement. À la révision, les inscriptions précédentes se relisent; celles qui sont ouvertes se closent par une date et des initiales (« Résolu / satisfait », « Cessée »). Une inscription ne se retire ni ne se réécrit : pour la changer, clôturez-la et inscrivez-en une nouvelle. Un plan garde le gabarit avec lequel il a été ouvert.
- **Importer et activer un gabarit** — Le pilotage clinique trouve, à la page « Types et gabarits de plan » de l'administration, sous le ciblage, « Gabarits de plan ». Choisissez un fichier de gabarit (JSON) — les gabarits de départ du PTI de l'OIIQ et des PII et PSI ministériels sont fournis avec la solution, à confirmer par votre organisme : l'aperçu montre ses rubriques, ses champs, leurs obligations et la version qu'il remplacerait, sans rien enregistrer. « Importer cette version » l'ajoute à la liste; une version importée ne change plus. Puis, sous « Gabarit suivi par chaque type », choisissez le type et la version, et « Enregistrer » : les plans ouverts ensuite la suivront. « Forme libre » rend le type à son formulaire habituel. Rien n'est imposé : sans gabarit activé, un type reste en forme libre.
- **Partenaires externes du plan (PSI)** — Un plan d'un type intersectoriel — le PSI, ou tout type que l'établissement règle ainsi — montre, sous le plan, la carte « Partenaires externes du plan ». « Nommer un partenaire » : un partenaire actif du répertoire, son rôle au plan et, au besoin, la personne-ressource — un compte rattaché au partenaire, à qui seul l'accès s'ouvrira. Nommer documente le plan; rien n'est ouvert au partenaire. « Ouvrir en lecture seule » : ce qu'il lit — les éléments dont il est responsable, ou le plan complet si les règles de son type le permettent — et le dernier jour de l'accès, au plus un an après; un seul accès en vigueur à la fois. Il lit alors la version en vigueur depuis son portail, sans pouvoir rien y écrire, tant que l'usager admet le partage avec les partenaires. « Retirer l'accès » ou « Retirer du plan », avec un motif : rien ne s'efface, le retrait s'ajoute, et retirer le partenaire retire aussi son accès. « Lectures au portail » liste chaque lecture du plan par un partenaire : quand, qui, quelle version. La carte se lit par qui consulte les plans; on y nomme et on y ouvre l'accès quand on rédige les plans.

### Écran « Ma santé » — mobile, onglet `sante`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant, Personne suivie
- **À quoi sert l'onglet** — Vos allergies, vos problèmes de santé suivis, vos médicaments et vos dernières consultations.
- **Rapport de santé** — « Demander un rapport de santé ». Votre équipe de soins le relit avant qu'il ne s'affiche ici.
- **Aide automatisée** — « J'accepte qu'une aide automatisée relise mon dossier », puis, si vous le souhaitez, que vos données sans nom ni numéro d'assurance maladie soient relues hors de votre établissement. C'est vous qui décidez, et vous pouvez changer d'avis quand vous voulez.
- **Sans réseau** — Vos informations de santé ne sont pas accessibles hors connexion ; elles réapparaissent dès que la connexion est rétablie.

### Écran « Documents à cosigner ou à approuver » — web, `/signatures`

- **Ouvert à** : Intervenant clinique, Pilotage clinique
- **À quoi sert l'écran** — La liste des documents cliniques signés par leur auteur dont l'étape suivante vous revient : la cosignature ou l'approbation que la règle de l'établissement réserve à un rôle que vous tenez. Seuls les usagers de votre portée d'équipe y figurent; les plus anciennes signatures d'abord.
- **Décider** — « Ouvrir » affiche le document et son panneau « Signature ». « Cosigner » ou « Approuver » demande de confirmer votre identité, à chaque acte. « Refuser » demande un motif; un refus clôt le circuit : l'auteur corrige alors son document par ajout.
- **Règle** — Vous ne cosignez ni n'approuvez votre propre document. C'est le rôle exigé par la règle, tenu au moment de l'acte, qui décide; la profession déclarée au profil est consignée avec l'acte mais ne donne aucun droit.
- **En cas de difficulté** — « Rien à cosigner ni à approuver » : aucun document n'attend un rôle que vous tenez. « Document dans un autre état » : quelqu'un a décidé entre-temps; relisez le document.

### Écran « Règles de signature » — web, `/signatures/regles`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Tenir la matrice des signatures de l'établissement : pour chaque type de document — et, pour une version de plan, pour chaque type de plan (PI, PSI, PTI…) —, si la signature de l'auteur est requise, puis le circuit : des étapes dans l'ordre, chacune une cosignature ou une approbation confiée à un rôle ou à une équipe, avec le nombre de signatures qu'elle attend. Sans règle propre à son type de plan, une version de plan suit la règle générale.
- **Publier une règle** — Choisissez le type et la règle visée (générale ou un type de plan), la date d'entrée en vigueur, cochez « Signature de l'auteur requise », ajoutez les étapes dans l'ordre (nature, rôle ou équipe, nombre de signatures; « Monter », « Descendre », « Retirer » au besoin), écrivez le motif, puis « Publier la version ». La boîte « Confirmez votre identité » peut s'ouvrir.
- **Règle** — Une règle ne se modifie pas : chaque publication ajoute une version datée, qui ne s'applique jamais avant aujourd'hui. Un document signé garde le circuit qui était en vigueur le jour de sa signature. Une étape ne s'ouvre que lorsque la précédente a toutes ses signatures, et une même personne ne signe qu'une fois par circuit. Un refus, ou une nouvelle version du plan, remet le circuit à zéro sur la version suivante.
- **En cas de difficulté** — « n'est pas un rôle actif ni une équipe active » : le rôle ou l'équipe a été désactivé; choisissez-en un autre. Une étape exige que la signature de l'auteur soit requise; un circuit compte au plus 10 étapes, et une étape de 1 à 10 signatures.

### Écran « Types et gabarits de plan » — web, `/parametrage/types-de-plan`

- **Ouvert à** : Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Régler, pour l'établissement, à qui chaque type de plan (PTI, PI, PII, PSI…) est proposé, et le gabarit qui le structure. L'écran se trouve dans « Administration », famille « Outils cliniques ». Il ne montre aucun plan d'usager : la configuration des plans n'ouvre pas leur consultation.
- **Cibler un type** — Sous « Ciblage des types de plan », choisissez un type, cochez les professions, rôles, services, programmes, territoires et contextes d'intervention auxquels il est proposé — aucune case cochée dans une dimension : elle ne restreint rien —, puis « Enregistrer le ciblage ».
- **Gabarits** — Sous « Gabarits de plan », choisissez un fichier de gabarit (JSON) : l'aperçu montre ses rubriques sans rien enregistrer; « Importer cette version » l'ajoute. Sous « Gabarit suivi par chaque type », choisissez le type et la version, puis « Enregistrer ». « Forme libre » rend le type à son formulaire habituel.
- **En cas de difficulté** — « La configuration des types de plan est réservée au pilotage clinique et à l'administration de l'établissement. » : votre rôle n'a pas la permission de configurer les plans; adressez-vous à la personne qui gère les accès. Un code inconnu est refusé, la raison s'affiche sous le formulaire.

## Prise en charge : équipe responsable, tâches et import de démarrage (module `prise-en-charge`)

### Écran « Tâches de suivi » — web, `/taches`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique, Gestion du parc
- **À quoi sert l'écran** — Ce qui reste à faire pour la cohorte, du plus urgent au moins pressant.
- **Ouvrir une tâche** — « Ouvrir une tâche » : l'usager, ce qu'il y a à faire et l'échéance, puis « Ouvrir la tâche ». La tâche revient à l'équipe responsable de l'épisode de cet usager.
- **Faire avancer** — Les actions de la ligne sont celles du cycle de vie de votre établissement, et seulement celles que vous avez la permission d'emprunter (par défaut « Démarrer », « Terminer », « Annuler… »). Une action marquée « … » demande d'abord un motif. « Réassigner… » confie la tâche à une autre personne, avec un motif : obligatoire par défaut, facultatif si votre établissement l'a réglé ainsi (paramètre « tacheMotifDeReassignationExige »). La réassignation est inscrite à l'historique de la tâche.
- **Documenter la réalisation** — « Terminer… » ouvre, au-dessus de la liste, « Documenter la réalisation » : le constat (obligatoire, 2000 caractères au plus), la durée réelle en minutes (facultative, de 1 à 1440) et la date et l'heure de la réalisation, à l'heure de votre établissement — l'instant présent par défaut, jamais dans le futur. « Terminer et consigner » achève la tâche ; la note est inscrite à l'historique avec votre nom et ne se modifie plus. Ce qui empêche l'envoi est dit en toutes lettres sous les champs, que vous n'avez pas à ressaisir.
- **Consulter l'historique** — « Historique » sur la ligne d'une tâche : l'ouverture puis chaque action, dans l'ordre — l'état de départ et d'arrivée, qui l'a faite, quand, et le motif saisi. Une « Réassignation » dit à qui la tâche était confiée et à qui elle l'est désormais (« l’équipe » si elle revient à l'équipe seule), qui l'a décidée, quand et pourquoi. L'action qui a achevé la tâche porte sa « Réalisation » : la date et l'heure, la durée réelle si elle a été notée, et le constat. Rien ne s'y efface ni ne s'y corrige. Une tâche ouverte avant la conservation de l'historique n'en montre que le début, et l'écran le signale.
- **Réconcilier une saisie de terrain** — Une tâche « Saisie hors ligne à réconcilier » naît quand une saisie faite sans réseau n'a pas pu s'appliquer au retour du réseau. « Réconcilier la saisie » ouvre côte à côte ce que l'intervenant a saisi et ce que le serveur sait de la visite. « Appliquer la saisie » la verse au dossier sous la version du service affichée : si quelqu'un l'a changée entre-temps, rien n'est appliqué et l'écran se relit. « Écarter la saisie » demande un motif, que l'intervenant pourra lire. La décision ne se prend qu'une fois, reste consignée et achève la tâche ; la saisie elle-même n'est jamais effacée.
- **En cas de difficulté** — « Aucune tâche » : rien ne correspond aux critères. Le filtre d'état est sur « À faire » par défaut ; « Toutes » et « En retard seulement » élargissent ou restreignent la liste.

### Écran « Mes tâches » — mobile, onglet `taches-intervenante`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique, Gestion du parc
- **À quoi sert l'écran** — Vos tâches ouvertes à votre nom, sur le téléphone : en retard d'abord, puis celles du jour, puis les suivantes, chacune par échéance. « En retard » est le jugement du serveur, non celui de l'horloge du téléphone.
- **Changer l'état d'une tâche** — Touchez « Changer l'état » sous la tâche : les états proposés sont ceux que le cycle de vie de l'établissement permet pour cette tâche. Un motif est demandé quand l'état l'exige; une tâche achevée demande ce qui a été fait et, si vous la notez, sa durée en minutes. Puis « Enregistrer l'état ». Un refus du serveur dit pourquoi, et votre saisie reste à l'écran.
- **Ajouter une tâche ponctuelle** — « Ajouter une tâche » : choisissez la personne parmi celles de votre tournée, décrivez ce qu'il faut faire, puis l'échéance (AAAA-MM-JJ, à 17 h ce jour-là). La tâche est à votre nom. Pour une personne hors de votre tournée, ajoutez-la depuis le poste.
- **Sans réseau** — La liste exige le serveur : sans réseau, l'écran dit qu'elle n'a pas pu être lue et offre de réessayer. Votre tournée, elle, reste lisible hors ligne.

### Écran « Import des dossiers de démarrage » — web, `/import-de-demarrage`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Reprendre, au démarrage, les usagers et le suivi qui fait leur dossier de départ — protocole publié, version et équipe responsable — à partir d'un fichier au format de Télésoin. Le format est celui de Télésoin, non celui d'un système source : chaque extraction se ramène à ces colonnes. Les consentements et les adresses ne sont pas repris : un consentement se recueille auprès de la personne, et les adresses se saisissent à la fiche, avec leurs référentiels.
- **Préparer le fichier** — « Télécharger le gabarit » donne l'en-tête et une ligne d'exemple. Requis : nam, nom, prenom, date_de_naissance (AAAA-MM-JJ). Facultatifs : telephone, courriel. Pour ouvrir un suivi : protocole, version_protocole et equipe (identifiant de l'équipe responsable), les trois ensemble. Une colonne inconnue fait refuser le fichier entier : rien n'est ignoré en silence.
- **Simuler, puis exécuter** — « Simuler » contrôle chaque ligne et la rapproche du registre sans rien écrire. « Exécuter l'import » n'est offert qu'après la simulation du même fichier; il crée les fiches nouvelles et ouvre les suivis en une seule transaction, puis conserve son rapport. Rejouer le même fichier ne crée rien de plus : chaque personne est retrouvée par son NAM, et un suivi identique déjà ouvert n'est pas rouvert.
- **Lire le rapport** — Les comptes disent combien de fiches sont nouvelles, retrouvées, à trancher ou refusées, et combien de suivis sont ouverts. « Lignes à revoir » donne, par numéro de ligne du fichier, la raison d'un refus (champ requis vide, NAM invalide ou en double, date illisible, protocole non publié, équipe inconnue) ou d'un arbitrage. Une ligne « À trancher » n'a rien écrit : la fiche du registre diffère du fichier (les champs qui diffèrent sont nommés), ou un autre suivi est ouvert. « Ouvrir la fiche » mène à la fiche pour trancher; puis rejouez le fichier.
- **Retrouver un import** — « Imports exécutés » liste les imports de l'établissement, les plus récents d'abord; « Consulter » rouvre le rapport, « CSV » le télécharge. Une simulation ne laisse aucun rapport. Chaque simulation, exécution et consultation est inscrite au journal.

## Demandes de services, orientations et listes d'attente (module `demandes`)

### Écran « Demandes de services » — web, `/demandes`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — La page réunit trois vues, chacune à son adresse : « File de travail », « Listes d'attente » et « Orientations à traiter ». La file montre les demandes adressées au soutien à domicile — nouvelles, urgentes, incomplètes, assignées, en attente et échues —, avec un compteur par catégorie, filtrables par service et par territoire. « Urgente », « échue » et « Incomplète » sont écrits dans la rangée. Vous n'y voyez que les demandes de vos équipes quand votre rôle est limité à vos équipes.
- **Recevoir une demande** — « Recevoir une demande » ouvre le formulaire sous l'en-tête. Cherchez d'abord l'usager au registre par son nom; s'il n'y est pas, le lien « Rechercher ou inscrire un usager au registre » mène à la recherche détaillée. Choisissez ensuite le service demandé, la provenance, la priorité et l'équipe qui la prend. Le programme, le territoire (dans la liste de l'établissement), l'échéance et les éléments manquants sont facultatifs; sans territoire, celui de l'usager est repris. Datez la réception du jour où la demande est parvenue.
- **Traiter une demande** — Ouvrez une demande par le nom de l'usager. La barre « Traiter la demande » propose « Prendre en charge », « Assigner », « Changer la priorité », « Orienter » et « Inscrire en liste d'attente »; « Autres gestes » déplie les autres transitions (suspendre, refuser, fermer, rouvrir, annuler), l'échéance, les éléments manquants et la première intervention. Le geste s'ouvre dans la page, à côté de la demande; « Annuler » le referme. Les gestes offerts sont ceux du cycle de vie de votre établissement; l'étiquette du motif dit s'il est obligatoire.
- **Assigner, prioriser, compléter** — Confiez la demande à un membre de son équipe, ou rendez-la à l'équipe. Une réassignation, un changement de priorité ou d'échéance exige un motif. Notez ce qui manque pour la traiter : elle paraît alors parmi les incomplètes jusqu'à ce que vous leviez la note.
- **Délais** — La demande affiche ses jalons : réception, première assignation, première intervention et prise en charge, et le délai écoulé depuis la réception. Déclarez la date de la première intervention auprès de l'usager. Le rapport « Délais des demandes de services » en fait la moyenne, la médiane et les percentiles par service et par territoire.
- **Orienter vers une autre équipe** — « Orienter » propose la demande à une autre équipe, avec la raison. L'équipe destinataire la voit à la vue « Orientations à traiter » de la page Demandes, peut commenter, puis accepte — la demande lui est alors confiée — ou refuse avec un motif. Tant qu'aucune réponse n'est venue, votre équipe peut retirer l'orientation.
- **Historique** — Tout geste laisse une ligne : qui, quand, ce qui a changé et pourquoi. La demande montre les trois dernières lignes; « Voir tout l'historique » déplie le reste. L'historique ne se modifie ni ne s'efface.
- **Échanges avec les partenaires** — Une demande orientée vers un partenaire montre, sous « Orientations », la carte « Échanges avec les partenaires » : chaque échange, dans les deux sens et dans l'ordre — orientation et réponse, commentaires, messages, signalements et leur prise en charge, pièces partagées ou déposées, fin du mandat —, avec qui (la personne et son organisation), quand et quoi. Vous y voyez les orientations que suivent vos équipes. Si l'usager n'admet pas le partage avec les partenaires, chaque échange reste daté et imputé, son contenu caché.
- **En cas de difficulté** — « … exige un motif » : écrivez la raison du geste. « n'est pas membre de l'équipe » : seule une personne de l'équipe qui porte la demande peut la recevoir. « Demande introuvable » : elle relève d'une équipe dont vous n'êtes pas membre.

### Écran « Listes d'attente par service » — web, `/listes-d-attente`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — La liste d'attente d'un service : les demandes inscrites, rangées par priorité puis par date d'inscription, avec le nombre de jours d'attente de chacune.
- **Inscrire une demande** — Depuis une demande, « Inscrire en liste d'attente » la place sur la liste de son service, à sa priorité du moment. Une demande n'est inscrite qu'une fois à la fois.
- **Changer une priorité** — « Changer la priorité » exige un motif. Chaque changement est conservé : « Historique » montre la priorité d'origine et chaque changement, avec son auteur, sa date et son motif.
- **Sortir de la liste** — « Sortir de la liste » quand la personne est prise en charge, refuse le service ou déménage, avec le motif. L'inscription reste lisible dans l'historique de la demande.
- **En cas de difficulté** — Liste vide : vérifiez le service choisi; vous ne voyez que les inscriptions de vos équipes quand votre rôle est limité à vos équipes.

### Parcours : Recevoir et orienter une demande de services

- **Pour** : Agent d'inscription, intervenante
- **Recevoir** — Écran Demandes, « Recevoir une demande » : l'usager, le service, la provenance, la priorité et l'équipe. Notez ce qui manque, s'il manque quelque chose.
- **Prendre en charge ou orienter** — L'intervenante de l'équipe prend la demande en charge, ou l'oriente vers l'équipe du secteur de l'usager, qui l'accepte ou la refuse avec un motif.
- **Faute de place, inscrire en liste d'attente** — Inscrivez la demande sur la liste de son service; ajustez sa priorité avec un motif à mesure que la situation évolue, et sortez-la de la liste à la prise en charge.

## Horaires, disponibilités et absences des intervenants (module `horaires`)

### Écran « Mon horaire et mes absences » — web, `/mon-horaire`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique
- **À quoi sert l'écran** — Votre semaine, jour par jour : vos heures disponibles, vos absences, et le statut de chaque jour écrit en toutes lettres (« Disponible », « Disponible en partie », « Absent », « Aucun quart prévu »). Les heures sont celles du fuseau de votre établissement.
- **Horaires, charges et continuité** — Cet écran fait partie de la page « Horaires, charges et continuité » : trois onglets — « Horaires et disponibilités », « Charges », « Continuité » — et, sous l'onglet courant, ses vues (« Semaine de l’équipe », « Horaires des intervenants », « Mon horaire »; « Charge de travail », « Charges de cas »; « Remplacer, suspendre, transférer », « Changements de situation »). Seules les vues qui vous sont offertes paraissent, et chaque vue garde son adresse. À côté des horaires et des charges, le panneau « Absences et continuité » donne les absences de la semaine d'une équipe, chacune avec « Remplacer … », puis « Transférer une charge », « Suspendre des services » et le nombre de changements de situation à décider.
- **Changer de semaine** — « Semaine précédente » et « Semaine suivante » parcourent les semaines; « Cette semaine » y revient. Le total d'heures prévues et disponibles de la semaine est affiché sous les boutons.
- **Déclarer une absence** — « Déclarer une absence » : choisissez le type, puis le premier et le dernier jour. « Journées entières » est cochée d'office; décochez-la pour indiquer une heure de début et une heure de fin (la fin n'est pas comprise). Ajoutez une précision si vous le souhaitez. Une absence de quelques heures ne retire que ces heures de votre journée. Une absence se déclare aussi après coup.
- **Annuler une absence** — « Annuler » sous une absence, avec le motif. L'absence annulée reste visible, barrée de la mention « Annulée », avec son motif.
- **Votre horaire type** — La version en vigueur de votre horaire type — quarts par jour, pauses, secteurs desservis — et celles à venir. C'est la personne qui gère les horaires de votre équipe qui les fixe.
- **En cas de difficulté** — « Une absence déclarée couvre déjà une partie de cette période » : annulez l'absence existante ou choisissez d'autres heures. « Une période finit après son début » : la fin doit suivre le début.

### Écran « Disponibilités de l'équipe » — web, `/disponibilites-de-l-equipe`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — La semaine d'une équipe, du lundi au dimanche : pour chaque jour, chaque membre, son statut écrit en toutes lettres, ses heures disponibles et ses absences avec leur type. Une liste par jour, lisible sur un téléphone.
- **Horaires, charges et continuité** — Cet écran fait partie de la page « Horaires, charges et continuité » : trois onglets — « Horaires et disponibilités », « Charges », « Continuité » — et, sous l'onglet courant, ses vues (« Semaine de l’équipe », « Horaires des intervenants », « Mon horaire »; « Charge de travail », « Charges de cas »; « Remplacer, suspendre, transférer », « Changements de situation »). Seules les vues qui vous sont offertes paraissent, et chaque vue garde son adresse. À côté des horaires et des charges, le panneau « Absences et continuité » donne les absences de la semaine d'une équipe, chacune avec « Remplacer … », puis « Transférer une charge », « Suspendre des services » et le nombre de changements de situation à décider.
- **Choisir l'équipe et la semaine** — Choisissez l'équipe, puis parcourez les semaines. Vous ne voyez que vos équipes quand votre rôle est limité à vos équipes.
- **Lire un jour** — L'en-tête de chaque jour donne le nombre de membres disponibles. « Disponible en partie » signale une absence de quelques heures dans un quart; les heures qui restent sont listées.

### Écran « Gestion des horaires » — web, `/horaires`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Fixer l'horaire type d'un intervenant, prévoir une exception ponctuelle, déclarer ou annuler ses absences, et voir sa semaine. Choisissez d'abord l'intervenant : son port d'attache et ses équipes s'affichent.
- **Horaires, charges et continuité** — Cet écran fait partie de la page « Horaires, charges et continuité » : trois onglets — « Horaires et disponibilités », « Charges », « Continuité » — et, sous l'onglet courant, ses vues (« Semaine de l’équipe », « Horaires des intervenants », « Mon horaire »; « Charge de travail », « Charges de cas »; « Remplacer, suspendre, transférer », « Changements de situation »). Seules les vues qui vous sont offertes paraissent, et chaque vue garde son adresse. À côté des horaires et des charges, le panneau « Absences et continuité » donne les absences de la semaine d'une équipe, chacune avec « Remplacer … », puis « Transférer une charge », « Suspendre des services » et le nombre de changements de situation à décider.
- **Fixer l'horaire type** — « Nouvelle version de l'horaire » : la date d'effet (aujourd'hui ou plus tard, jamais dans le passé), puis un quart par jour travaillé — début, fin et, au besoin, une pause. Une fin plus tôt que le début termine le quart le lendemain (quart de nuit). Cochez les secteurs desservis : ce sont les territoires de l'établissement. L'ancienne version vaut jusqu'à la veille de la date d'effet et reste lisible.
- **Prévoir une exception** — « Prévoir une exception » remplace, pour un jour, les quarts qui y commencent : « Jour non travaillé » est cochée d'office; décochez-la pour indiquer d'autres heures. Le motif est obligatoire. Une seule exception active par jour : annulez-la pour en prévoir une autre.
- **Absences** — Déclarez une absence pour l'intervenant, avec son type; annulez-la avec un motif. Les types d'absence se règlent à l'écran Référentiels.
- **En cas de difficulté** — « Un horaire ne s'applique pas rétroactivement » : choisissez une date d'effet d'aujourd'hui ou plus tard. « Deux quarts se chevauchent » : un quart de nuit déborde sur le lendemain; décalez le quart suivant. « Cet intervenant n'est membre d'aucune de vos équipes » : votre rôle limite la gestion à vos équipes.

### Parcours : Tenir l'horaire et les absences d'une équipe

- **Pour** : Pilote clinique
- **Fixer les horaires types** — Écran Gestion des horaires : pour chaque intervenant, une version de l'horaire à compter de sa date d'effet, avec ses quarts, ses pauses et ses secteurs.
- **Ajuster ponctuellement** — Un échange de quart ou une journée de formation : « Prévoir une exception » pour ce jour, avec le motif. Une absence : déclarez-la avec son type.
- **Lire la semaine de l'équipe** — Écran Disponibilités de l'équipe : qui est disponible chaque jour, et à quelles heures.

## Planification des interventions et agenda (module `planification`)

### Écran « Agenda et planification des interventions » — web, `/agenda`

- **Ouvert à** : Intervenant clinique, Pilotage clinique
- **À quoi sert l'écran** — Un seul agenda pour toutes les activités : visites à domicile, appels, téléconsultations, rencontres interprofessionnelles, interventions conjointes et activités de coordination. Chaque intervention affiche son mode, son heure, l'usager, le service, la priorité, le lieu, ses participants et son statut écrit en toutes lettres (« Prévue », « Déplacée », « Annulée »). Les heures sont celles du fuseau de votre établissement.
- **Changements à mes interventions** — Quand un plan de routes vous confie une intervention ou vous en retire une, un avis s'affiche en haut de votre agenda : la nature du changement, l'heure de l'intervention, le motif, qui l'a décidé et quand. « J'en prends connaissance » le marque lu; il reste lisible trente jours. Vous ne voyez que vos propres avis.
- **Choisir ce que l'on regarde** — « Affichage » : les boutons « Jour » et « Semaine » (le bouton enfoncé est l'affichage en cours). Puis « Agenda de » : « Moi », un intervenant ou une équipe (ces deux derniers sont réservés au pilotage, dans la portée de vos équipes). « Précédent », « Aujourd'hui » et « Suivant » parcourent les jours ou les semaines. L'agenda se lit en colonnes : une par jour, ou, dans la vue Jour d'une équipe, la colonne « À assigner » (bordure tiretée) puis une colonne par intervenant, avec son nombre d'interventions et ses heures prévues. Chaque intervention est un bouton qui dit l'heure, l'usager (ou « Sans usager »), le service, le mode, la priorité et, s'il y a lieu, son état : « Non assignée », « Annulée », « Déplacée », « Avertissement accepté », « Consigne de sécurité ». Au clavier, Tab passe d'une intervention à l'autre, colonne par colonne.
- **Consignes de sécurité** — Quand l'usager d'une intervention a des consignes de sécurité en vigueur aujourd'hui (risque au domicile, consigne de déplacement, intervention à deux), l'intervention les rappelle sous le titre « Consignes de sécurité en vigueur », avec leur catégorie et leur texte, encadrées et précédées du mot « Attention ». Elles se consignent et se retirent depuis la fiche de l'usager; seules les personnes qui peuvent lire les consignes les voient. Une consigne dont la catégorie exige deux intervenants (« Intervention à deux » par défaut) est aussi contrôlée à l'assignation : voir « Conflits : avertissement ou blocage ».
- **Planifier une intervention** — « Planifier une intervention », en haut de la page, insère le formulaire sous le bouton, en trois groupes — Quoi, Pour qui et où, Quand : l'équipe qui en répond, l'usager (facultatif pour une rencontre ou une coordination), le mode, le service, la priorité, le lieu, la durée en minutes et la fenêtre horaire où elle doit avoir lieu. Dès qu'on choisit l'usager, le lieu est proposé d'après son milieu de vie au premier jour (l'adresse déclarée à sa fiche); remplacez-le au besoin — un rendez-vous au point de service, un appel. Cochez les compétences requises. Pour une intervention récurrente, choisissez « Chaque jour » ou « Chaque semaine » (avec ses jours), l'intervalle, puis la date de fin ou le nombre d'occurrences : une série ne dépasse pas un an. Chaque occurrence est prévue au début de la fenêtre.
- **Ouvrir une intervention et assigner** — Choisissez une intervention dans l'agenda : son détail s'ouvre dans le panneau « Occurrence choisie » (à côté de l'agenda sur grand écran, dessous ailleurs; jamais par-dessus), et le curseur s'y place. « Fermer » vous ramène à l'intervention d'où vous veniez. L'adresse de la page nomme l'occurrence ouverte : vous pouvez la garder ou la transmettre. « Assigner » : cochez un ou plusieurs intervenants (plusieurs pour une intervention conjointe), et au besoin « Cette occurrence et les suivantes de la série ». Avant d'assigner, la plateforme contrôle le chevauchement avec une autre intervention, la disponibilité (horaire, pause, absence), les compétences requises, la permission de réaliser l'intervention et, chez un usager dont une consigne de sécurité exige deux intervenants, qu'aucun n'y aille seul.
- **Conflits : avertissement ou blocage** — Les conflits s'affichent en toutes lettres. Un avertissement s'accepte en écrivant le motif, puis « Accepter et assigner » : le motif est conservé avec l'assignation. Un conflit bloquant empêche l'assignation : reconnaissez d'abord la compétence manquante, ou choisissez quelqu'un d'autre. « Une consigne de sécurité exige deux intervenants » nomme la consigne en cause : cochez deux intervenants dans la même assignation, ou ajoutez le second à une intervention qui en a déjà un. Ce conflit bloque par défaut; ce qui avertit et ce qui bloque se règle dans les paramètres du module « Planification ».
- **Déroger à un conflit bloquant** — Si votre rôle porte la permission « Déroger à un conflit d'assignation » (planification.conflits.deroger, donnée par défaut au pilotage clinique), un conflit bloquant ne ferme pas la porte : sous la liste des conflits, l'écran dit que vous pouvez déroger, et propose le champ « Motif de la dérogation » et le bouton « Déroger et assigner » (ou « Déroger et déplacer »). Le bouton « Assigner » ne déroge jamais : la dérogation est un geste à part. Sans motif, rien ne part et l'écran le dit. La dérogation est consignée sur l'assignation — on lit ensuite « assigné malgré : Bloquant — … — motif : … » dans l'intervention — et l'entrée de journal de l'acte nomme, à votre nom et à l'heure dite, les conflits levés; un refus y est nommé aussi. Sans la permission, le blocage tient.
- **Déplacer ou annuler une occurrence** — « Déplacer » donne un nouveau début à une seule occurrence; ses participants sont recontrôlés. « Annuler » demande un motif; l'occurrence annulée reste visible à l'agenda. Les autres occurrences de la série ne changent pas.
- **Anomalies de planification à régler** — Sous l'agenda d'une équipe, « Anomalies de planification » liste, sur les sept jours à venir, les interventions sans intervenant, celles qu'aucune route n'a pu placer et les chevauchements d'un même intervenant, chacune avec sa raison en mots et son moment. « Régler » ouvre l'intervention dans le panneau, sur sa journée, pour l'assigner, la déplacer ou l'annuler; la liste se relit après chaque geste. Le bouton « Régler » du tableau de coordination, à l'accueil, ouvre l'agenda de la même façon. Une occurrence introuvable, ou hors de votre portée, est signalée et l'agenda s'ouvre sur votre semaine.
- **Compétences d'un intervenant** — En consultant l'agenda d'un intervenant, la section « Compétences reconnues » permet au pilotage de reconnaître ou de retirer une compétence. Le champ « Valide jusqu'au (facultatif) » donne le dernier jour de validité d'un permis, d'une RCR, d'un PDSB ou d'une formation; laissez-le vide si la compétence ne s'échoit pas. Chaque ligne le dit en mots : « sans échéance », « valide jusqu'au … », ou « échue : valide jusqu'au … seulement ». Reconnaître de nouveau une compétence déjà reconnue la renouvelle avec la nouvelle date. La liste des compétences, des modes et des priorités se règle à l'écran Référentiels.
- **Compétence échue et relevé des échéances** — Une compétence se juge au jour de l'intervention, non au jour où l'on assigne : si elle est échue ce jour-là, l'assignation affiche « Compétence échue au jour de l'intervention » et le nom de la compétence. Par défaut, c'est un avertissement à accepter avec un motif; l'établissement peut la rendre bloquante (paramètre « conflitCompetenceEchue » du module « Planification »), et seule une dérogation motivée la lève alors. Sous l'agenda d'une équipe, la carte « Échéances des compétences » donne, pour les intervenants de votre portée, ce qui échoit dans l'horizon choisi (30 à 365 jours; par défaut celui de l'établissement, paramètre « echeancesDesCompetencesJours », deux mois à défaut), compétences déjà échues comprises, de la plus ancienne à la plus lointaine; l'état est écrit en toutes lettres. « Exporter les échéances en CSV » télécharge le même relevé pour le tableur.
- **Règles de travail : repos et heures maximales** — Si l'établissement a fixé des règles de travail — repos minimal entre deux journées, heures maximales par jour, heures maximales par semaine (paramètres « regleReposMinimalHeures », « regleHeuresMaximalesParJour » et « regleHeuresMaximalesParSemaine » du module « Planification », que l’écran « Paramètres par territoire » peut fixer autrement pour un territoire ou une unité dont la convention diffère) —, l'assignation les vérifie pour chaque intervenant, avec ses autres interventions de la semaine et celles qu'on lui assigne dans le même geste. Un écart s'affiche comme les autres conflits, sous « Règle de travail franchie », et dit la règle et de combien : par exemple « 9 h 30 prévues le 2026-11-24, maximum 8 h par jour : dépassement de 1 h 30 » ou « repos de 9 h entre deux journées, minimum 12 h : il manque 3 h ». Par défaut, c'est un avertissement à accepter avec un motif; l'établissement peut le rendre bloquant (paramètre « conflitRegleDeTravail »), et seule une dérogation motivée le lève alors. Zéro veut dire « pas de règle ».
- **En cas de difficulté** — « La durée de l'intervention dépasse sa fenêtre horaire » : élargissez la fenêtre ou raccourcissez la durée. « Une intervention se planifie à compter d'aujourd'hui » : choisissez un premier jour à venir. « Cet intervenant n'est membre d'aucune de vos équipes » : votre rôle limite la planification à vos équipes.
- **Relier un appel au service rendu** — Pour un appel ou une téléconsultation planifiés, ouvrez « Service rendu » : les appels tenus avec l'usager ce jour-là y sont proposés. « Relier » rattache l'appel à l'intervention; « Reprendre ces heures » copie le début, la fin et la durée de la conversation dans le constat, que vous confirmez ensuite. Les consultations consignées au dossier de santé de l'usager ce jour-là, une fois closes, y sont proposées aussi : « Relier » les rattache à l'intervention.

### Écran « Continuité des suivis » — web, `/continuite`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Assurer la continuité des suivis quand un intervenant s'absente ou part, ou quand un usager ne peut pas recevoir ses services. Trois gestes : remplacer un intervenant sur ses interventions à venir, suspendre puis reprendre les services d'un usager, transférer une charge à un autre intervenant. Chaque geste demande un motif et reste à l'historique; rien ne s'efface.
- **Horaires, charges et continuité** — Cet écran fait partie de la page « Horaires, charges et continuité » : trois onglets — « Horaires et disponibilités », « Charges », « Continuité » — et, sous l'onglet courant, ses vues (« Semaine de l’équipe », « Horaires des intervenants », « Mon horaire »; « Charge de travail », « Charges de cas »; « Remplacer, suspendre, transférer », « Changements de situation »). Seules les vues qui vous sont offertes paraissent, et chaque vue garde son adresse. À côté des horaires et des charges, le panneau « Absences et continuité » donne les absences de la semaine d'une équipe, chacune avec « Remplacer … », puis « Transférer une charge », « Suspendre des services » et le nombre de changements de situation à décider.
- **Remplacer un intervenant** — Choisissez l'intervenant à remplacer et, au besoin, une période, puis « Afficher ses interventions ». Les interventions où il est indisponible (absence, horaire, pause) sont signalées. « Remplaçants » sous une intervention liste les intervenants de vos équipes avec les conflits que la plateforme relève pour chacun (chevauchement, disponibilité, compétences, permission), s'il travaille sur le même territoire que l'intervention et, lorsque l'information est disponible, son temps de trajet estimé jusqu'au lieu de l'intervention; les remplaçants du même territoire et les plus proches viennent en premier. Choisissez un remplaçant proposable et un motif, cochez au besoin « Cette occurrence et les suivantes de la série », puis « Remplacer ».
- **Avertissements et blocages** — Un avertissement s'accepte en écrivant le motif d'acceptation, conservé avec le remplacement. Un conflit bloquant écarte le remplaçant : la liste « Remplaçant » le range à part, sous « Bloqués — par dérogation seulement ». Choisissez quelqu'un d'autre, réglez d'abord la cause (par exemple reconnaître la compétence manquante), ou, si votre rôle porte la permission « Déroger à un conflit d'assignation », dérogez : après le refus, le champ devient « Motif de la dérogation » et le bouton « Déroger et remplacer » paraît; sans motif, rien ne part. Le remplaçant est consigné « assigné malgré : Bloquant — … — motif : … », à votre nom, et le journal nomme les conflits levés. Remplacer l'intervenant seul chez un usager dont une consigne exige deux intervenants le laisserait seul : assignez d'abord un second intervenant, ou dérogez si la situation l'exige. Un transfert de charge laisse en place, pour la même raison, les interventions de ces usagers où l'intervenant qui part est seul, sauf dérogation. Ce qui avertit et ce qui bloque se règle dans les paramètres du module « Planification ».
- **Suspendre et reprendre les services** — Cherchez l'usager par son nom, puis « Choisir ». Donnez le motif (hospitalisation, absence…), le premier jour et, si vous le connaissez, le dernier, puis « Suspendre les services » : ses interventions de la période sont tenues en attente. Pour reprendre, donnez le jour de la reprise et une note au besoin, puis « Reprendre les services » : les interventions encore à venir sont rendues.
- **Transférer une charge** — Choisissez l'intervenant qui part, celui qui reçoit, la date d'effet et le motif. Si un usager est choisi plus haut, cochez « Seulement le suivi de … » pour ne transférer que ce suivi; sinon, toute la charge part en bloc. « Voir l'aperçu » montre ce qui passera (interventions planifiées, tâches, demandes de services, plans d'intervention dont un élément actif est confié à l'intervenant qui part et, pour le suivi d'un usager, son épisode de suivi) et ce qui restera en place, avec la raison; rien n'est encore écrit. Un plan reçoit une nouvelle version qui nomme l'intervenant qui reçoit; l'épisode passe à l'équipe de celui-ci s'il n'en est pas déjà membre. Si une intervention reste en place pour un conflit bloquant et que votre rôle permet de déroger, l'aperçu offre la case « Déroger aux conflits bloquants » : cochée, l'aperçu est refait et ces interventions passent elles aussi, avec leurs conflits; le champ devient « Motif de la dérogation », obligatoire. Écrivez le motif d'acceptation s'il y a des avertissements, puis « Transférer ». Au retour d'un transfert temporaire, un blocage se lève de même par « Déroger et rendre ».
- **Absences et continuité proposée** — Après « Afficher ses interventions », les absences en cours ou à venir de l'intervenant s'affichent, chacune avec sa durée et le seuil de son type. Au-delà du seuil, la plateforme propose le transfert temporaire de sa charge pour la période de l'absence : « Préparer le transfert temporaire … » remplit l'intervenant qui part, la date d'effet et « Jusqu'au »; choisissez qui reçoit et le motif, puis voyez l'aperçu. Jusqu'au seuil, elle propose la réaffectation intervention par intervention : « Lister les interventions … » affiche celles de la période. La journée en cours reste toujours traitée intervention par intervention. Une proposition ne fait rien : c'est vous qui confirmez. Le seuil se règle par type d'absence à l'écran Référentiels (« Types d'absence », attribut « seuilDeTransfertJours », cinq jours par défaut).
- **Rendre un transfert temporaire** — Un transfert avec « Jusqu'au » ne déplace que les interventions de cette période. Au retour de l'intervenant, « Rendre la charge de … à … », dans la liste des transferts, ouvre le retour : choisissez le motif, puis « Rendre ». Les tâches, demandes, plans et suivis que le transfert avait fait passer, et que l'intervenant qui les a reçus porte encore, reviennent; les interventions de la période restent à qui les a reçues. Un transfert temporaire se rend une fois; la liste dit « rendu ».
- **En cas de difficulté** — « Vous n'avez pas la permission de faire ce geste » : la continuité est réservée au pilotage. Une période de plus d'un trimestre est refusée : resserrez-la. Une reprise ne peut pas précéder le début de la suspension. Les motifs se règlent à l'écran Référentiels (« Motifs de remplacement et de transfert », « Motifs de suspension des services »).

### Écran « Routes de l'équipe » — web, `/routes`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Produire et lire les routes d'une équipe pour un jour : la séquence des visites de chaque intervenant, l'heure d'arrivée et de départ prévues, le trajet et la distance depuis l'étape précédente, dans une liste ordonnée, puis sur une carte. Les interventions qu'aucune route n'a pu accueillir sont listées avec leur raison.
- **Lire la liste, puis la carte** — La liste ordonnée des visites vient d'abord et dit tout ce que montre la carte : une section par route, titrée « Route de … — n visite(s), km, trajet », qui se replie et se déplie; pour chaque visite, le rang, le lieu, l'arrivée, le départ, le trajet et la distance depuis l'étape précédente, « Verrouillée chez … » le cas échéant, et les gestes « Monter », « Descendre », « Déplacer vers… »; la ligne « Retour au point de départ » clôt la route. Suivent les interventions non affectées, les anomalies, puis la carte, qui n'est jamais nécessaire : chaque route s'y distingue par son trait (plein, tireté, pointillé…), dit en mots dans la légende. Sur un téléphone, la carte attend « Afficher la carte »; « Masquer la carte » la retire à toute largeur.
- **Plan ou route exécutée** — Une fois le plan lu, « Plan » et « Route exécutée » basculent l'affichage : le plan et ses gestes (application aux assignations, liste, carte), ou la comparaison du plan au réalisé.
- **Consignes de sécurité** — Sous le lieu d'une visite, un encadré « Attention — consignes de sécurité en vigueur » rappelle la catégorie et le texte de chaque consigne de l'usager visité (chien à attacher, intervention à deux…). Seules les consignes en vigueur ce jour-là s'affichent, et seulement si vous avez le droit de les lire; une consigne se modifie ou se retire depuis la fiche de l'usager.
- **Anomalies de planification** — « Relever les anomalies » liste, pour l'équipe choisie et les sept prochains jours, les interventions prévues que personne ne tient, celles que le dernier plan de routes du jour n'a pas pu placer (avec sa raison), et les interventions d'un même intervenant qui se chevauchent (avec l'heure de l'autre intervention). Assignez, déplacez ou réaffectez depuis l'agenda, puis relevez de nouveau.
- **Optimiser** — Choisissez l'équipe et le jour, puis « Optimiser les routes ». L'optimisation tient compte des fenêtres horaires, des durées, des compétences requises, de la priorité, du quart de chaque intervenant (absences retirées) et de son point de départ (le point de service de son port d'attache, à défaut celui de l'équipe). Seules des coordonnées et des durées quittent la plateforme : ni nom ni dossier.
- **Verrouiller et relancer** — Dans la colonne « Verrou », choisissez l'intervenant chez qui une visite doit rester, puis « Relancer l'optimisation » : la nouvelle version respecte le verrou. « Aucun verrou » libère la visite.
- **Modifier une route à la main** — Dans la colonne « Modifier », « Monter » et « Descendre » changent l'ordre des visites d'une route; « Déplacer vers » amène la visite au bout de la route d'un autre intervenant. Les heures se recalculent et une nouvelle version « Modification à la main » s'ajoute, avec le motif de réaffectation s'il est écrit. La modification est refusée, en disant pourquoi, si une visite arriverait après sa fenêtre, si la route dépasserait le quart, ou si l'intervenant n'a pas les compétences requises.
- **Réaffecter** — En cas d'absence, d'urgence ou d'imprévu, écrivez le motif de réaffectation puis relancez : la version porte le motif. Un intervenant absent ce jour-là n'est plus proposé.
- **Appliquer aux assignations** — Le plan ne change pas l'agenda tant qu'il n'est pas appliqué. Sous « Appliquer le plan aux assignations », choisissez le motif de la réaffectation (absence, départ, répartition de la charge…), ajoutez au besoin une précision, puis « Appliquer aux assignations ». Chaque intervention revient à l'intervenant de sa route; celui qui la tenait en est retiré avec ce motif. Les contrôles d'assignation s'appliquent : s'ils lèvent des avertissements, écrivez un motif d'acceptation et appliquez de nouveau; un conflit bloquant refuse le tout, sauf dérogation : si votre rôle le permet, le bouton « Déroger et appliquer » paraît après le refus, et le motif d'acceptation devient le motif de la dérogation, consignée sur chaque assignation et au journal. Une intervention conjointe, déjà commencée ou annulée reste telle quelle et est nommée avec sa raison. Chaque intervenant touché reçoit un avis à son agenda.
- **Versions** — Chaque optimisation ajoute une version au plan; les précédentes sont conservées et ne se modifient pas.
- **Route exécutée** — Sous « Route exécutée », « Comparer au réalisé » met chaque étape du plan en regard de la visite réellement faite : l'arrivée prévue, l'arrivée réelle (début du service rendu confirmé), l'écart en minutes et le constat — à l'heure, en retard, en avance, non constatée, ou faite dans un autre ordre. La tolérance qui sépare « à l'heure » d'un écart est un paramètre du module planification. Pour chaque écart, choisissez la visite et le motif (circulation, urgence chez un usager…), ajoutez au besoin une précision, puis « Motiver l'écart ». Un motif s'ajoute aux précédents, qui restent conservés; le plus récent s'affiche. Le tracé réellement parcouru n'apparaît que si votre organisme l'a choisi : le paramètre « Recueillir le tracé de la route exécutée » du module terrain est éteint par défaut. Allumé, l'application mobile relève une position toutes les deux minutes pendant la tournée seulement, arrondie à la grille choisie et conservée le nombre de jours fixé; la carte montre alors la route planifiée en trait plein et la route exécutée en tirets. Éteint, l'écran le dit et ne montre que le plan.
- **En cas de difficulté** — « Lieu introuvable » : l'adresse de l'intervention n'a pas pu être localisée; corrigez-la à la planification. « Aucun intervenant compétent » : reconnaissez la compétence à un membre de l'équipe ou assignez à la main. Un moteur de routes non configuré se signale : adressez-vous à l'exploitation.

## Partenaires, portail partenaire et mandats (module `partenaires`)

### Écran « Répertoire des partenaires » — web, `/partenaires`

- **Ouvert à** : Intervenant clinique, Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Il tient les partenaires et prestataires du réseau à qui l'établissement peut orienter une demande : EÉSAD, résidences privées pour aînés, ressources intermédiaires et de type familial, autres fournisseurs autorisés. Chaque partenaire a ses coordonnées, les territoires qu'il dessert, les services qu'il offre, sa capacité, ses responsables et son statut.
- **Partenaires : répertoire et mandats en cours** — Cet écran est une vue de la page « Partenaires » : « Répertoire » (fiches, ententes, comptes du portail, disponibilités) et « Mandats en cours » (messages, signalements, pièces ouvertes au partenaire, pièces qu'il dépose en quarantaine, services déclarés hors plan). Seules les vues qui vous sont offertes paraissent, et chacune garde son adresse. Les formulaires s'ouvrent sous le bouton qui les ouvre, jamais par-dessus la liste.
- **Inscrire ou modifier un partenaire** — « Inscrire un partenaire » ouvre la fiche : nom, type, téléphone ou courriel, au moins un territoire desservi, au moins un service offert, au moins un responsable. La capacité (le nombre de mandats qu'il tient en même temps) est facultative; elle se compare aux mandats en cours, sans rien bloquer. Chaque modification ajoute une version de la fiche : l'historique dit ce qu'était le partenaire à chaque moment.
- **Suspendre un partenaire** — Choisissez le statut « Suspendu » et dites pourquoi. Un partenaire suspendu ne reçoit plus d'orientation et son portail se ferme; ses mandats et ses échanges restent lisibles.
- **Disponibilités du partenaire** — La fiche ouverte d'un partenaire montre la disponibilité qu'il a déclarée pour aujourd'hui (nombre de nouvelles prises en charge qu'il peut accepter, et jusqu'à quand) et ses déclarations à venir. Consultez-la avant d'orienter une demande; zéro place dit qu'il n'en prend aucune.
- **Ententes de base** — Une entente dit quels services l'établissement peut confier au partenaire, et pendant quelle période. On n'oriente une demande vers un partenaire que si une entente en vigueur couvre le service demandé. Une entente ne se modifie pas : une entente révisée s'inscrit comme une nouvelle. Les tarifs ne sont pas tenus ici.
- **Comptes du portail** — L'administration rattache au partenaire le compte d'une personne qui porte le rôle « Partenaire » : c'est ce compte qui ouvre le portail au nom du partenaire. Un compte n'est rattaché qu'à un seul partenaire. Le retrait d'un rattachement est motivé et ferme aussitôt le portail à la personne.
- **Règles par type de partenaire** — À l'écran Référentiels, chaque type de partenaire dit si ses partenaires ouvrent le portail (et reçoivent des orientations) et s'ils confirment les services qu'ils rendent. Les natures de signalement s'y règlent aussi.

### Écran « Mandats confiés aux partenaires » — web, `/mandats-partenaires`

- **Ouvert à** : Intervenant clinique, Pilotage clinique
- **À quoi sert l'écran** — Il réunit les mandats que les partenaires ont acceptés sur les demandes de vos équipes : l'usager, le service confié, l'échéance de la demande, les messages échangés et les écarts ou événements signalés par le partenaire.
- **Partenaires : répertoire et mandats en cours** — Cet écran est une vue de la page « Partenaires » : « Répertoire » (fiches, ententes, comptes du portail, disponibilités) et « Mandats en cours » (messages, signalements, pièces ouvertes au partenaire, pièces qu'il dépose en quarantaine, services déclarés hors plan). Seules les vues qui vous sont offertes paraissent, et chacune garde son adresse. Les formulaires s'ouvrent sous le bouton qui les ouvre, jamais par-dessus la liste.
- **Orienter une demande vers un partenaire** — Depuis la demande, « Orienter vers un partenaire » propose les partenaires actifs dont une entente couvre le service demandé. L'usager doit admettre le partage avec les partenaires du réseau (consentement par finalité). Le partenaire accepte ou refuse depuis son portail; tant qu'il n'a pas répondu, votre équipe peut retirer l'orientation. Accepter lui confie un mandat; la demande reste à votre équipe.
- **Échanger avec le partenaire** — Écrivez au partenaire sous le mandat. Les messages ne se modifient pas. Les pièces jointes ne sont pas encore offertes.
- **Prendre en charge un signalement** — Un écart ou un événement signalé par le partenaire attend votre prise en charge : dites la suite que vous y donnez. Le partenaire en est avisé dans son portail.
- **Mettre fin au mandat** — « Mettre fin au mandat » exige un motif. Le partenaire ne peut plus y écrire ni y signaler; ce qui a été échangé reste lisible.
- **Consentement retiré** — Si l'usager retire son consentement au partage avec les partenaires, le mandat ne montre plus son nom ni les échanges, ni à vous ni au partenaire, et rien ne s'y écrit plus.
- **Ouvrir une pièce jointe au partenaire** — Rien du dossier n'est partagé par défaut. Sur un mandat en cours, sous « Pièces ouvertes au partenaire », choisissez une pièce du dossier puis « Ouvrir au partenaire » : il la lira et la téléchargera depuis son portail, tant que le mandat est en cours et que l'usager admet le partage avec les partenaires. « Retirer le partage » la lui referme aussitôt; partages et retraits restent consignés.
- **Reconnaître ou contester un service déclaré** — Sous « Services rendus hors plan », le partenaire déclare les services rendus sur le mandat que vous n'aviez pas planifiés : jour, durée et ce qui a été fait. « Reconnaître » les accepte; « Contester » demande un motif, que le partenaire lira à son portail. La décision ne se prend qu'une fois.
- **Accepter ou refuser une pièce déposée par le partenaire** — Sous « Pièces déposées par le partenaire », les fichiers que le partenaire a déposés attendent en quarantaine : rien n'entre seul au dossier. « Télécharger » vous permet de l'examiner. « Accepter » demande la catégorie où verser la pièce : elle rejoint alors les pièces jointes du dossier. « Refuser » demande un motif, que le partenaire lira à son portail. La ligne « Antivirus » dit l'état de l'analyse; « non analysé » signifie qu'aucun antivirus n'est branché : vous pouvez accepter la pièce, et l'acceptation est consignée avec cet état. La décision ne se prend qu'une fois.

### Écran « Portail du partenaire » — web, `/portail-partenaire`

- **Ouvert à** : Partenaire du réseau
- **À quoi sert l'écran** — Il vous montre ce que l'établissement vous confie, et rien d'autre : vos avis, les demandes qui vous sont orientées et vos mandats.
- **Activer votre second facteur** — Un second facteur d'authentification est obligatoire pour tout compte de partenaire. À votre première connexion, l'écran « Activez votre second facteur » vous guide en quatre étapes : installer une application d'authentification sur votre téléphone, choisir « Activer le second facteur » et scanner le code QR (ou recopier la clé), saisir le code à six chiffres puis « Confirmer », et noter vos codes de secours. Rien d'autre ne s'ouvre avant : « Continuer vers l'application » paraît une fois le facteur actif et les codes notés. Ensuite, chaque connexion demande le code de l'application, ou un code de secours si vous n'avez pas votre téléphone.
- **Lire le portail dans l'ordre** — Sous le titre, une phrase dit ce que les règles de votre type de partenaire vous ouvrent. Les liens « Sections du portail » mènent, dans l'ordre, aux avis, aux demandes orientées, à vos mandats, aux visites à confirmer, aux plans partagés, à vos disponibilités et aux documents partagés — seules les sections ouvertes paraissent —, puis aux « Échanges » avec l'établissement. Chaque avis dit « Action requise » ou « Information »; son bouton (« Voir la demande », « Lire le message », « Voir le mandat ») vous mène à ce qu'il désigne, dans la page.
- **Vos avis** — Les avis disent ce qui attend un geste de votre part (nouvelle demande à accepter ou refuser, message de l'établissement, échéance prochaine d'une demande), puis ce qui a changé (demande retirée, mandat terminé, signalement pris en charge, fin prochaine d'une entente). Ils sont dans le portail. Quand un avis nouveau vous attend, un courriel vous en prévient à l'adresse de votre fiche, au plus une fois l'heure : il dit seulement que du nouveau vous attend, jamais quoi ni pour qui; ouvrez le portail pour le lire.
- **Déclarer vos disponibilités** — Sous « Mes disponibilités », indiquez la période (du, au), le nombre de nouvelles prises en charge que vous pouvez accepter et, au besoin, une précision, puis « Déclarer ». La déclaration la plus récente qui couvre un jour fait foi : pour fermer une semaine, déclarez zéro place sur cette semaine. L'établissement la lit au répertoire avant de vous orienter une demande.
- **Accepter ou refuser une demande** — « Accepter » vous confie un mandat sur la demande. « Refuser » exige un motif. Vous pouvez commenter la demande avant de répondre. Si aucune entente en vigueur ne couvre le service, l'établissement doit d'abord la renouveler.
- **Historique des échanges** — Sous chaque demande orientée, « Historique des échanges » déplie la chronologie de vos échanges avec l'établissement sur cette demande : orientation et réponse, commentaires, messages, signalements, pièces partagées ou déposées, fin du mandat — qui, de quelle organisation, quand et quoi. Vous n'y voyez que vos propres échanges, pour les fonctions que votre type de partenaire ouvre; si l'usager n'admet plus le partage, les contenus sont cachés.
- **Échanger, signaler, confirmer** — Sous chaque mandat, écrivez à l'équipe qui le suit et signalez un écart ou un événement qui demande un suivi. Les visites planifiées sur la demande paraissent sous « Visites à confirmer » : ouvrez-en une pour confirmer le service rendu, par le mécanisme « Confirmation par le partenaire ».
- **Ce que vous ne voyez pas** — Le dossier de l'usager ne vous est pas ouvert. Si l'usager n'admet pas le partage avec les partenaires, son nom et les échanges sont retenus. Un mandat terminé reste lisible, sans plus rien y écrire.
- **Lire les documents partagés** — Sous « Documents partagés », vous trouvez les pièces que l'établissement vous a ouvertes sur vos mandats en cours. « Télécharger » enregistre le document sur votre poste : conservez-le selon votre entente. Un document disparaît de la liste quand l'établissement retire le partage, quand le mandat prend fin ou quand l'usager n'admet plus le partage.
- **Lire les plans partagés** — Sous « Plans partagés, en lecture seule », vous trouvez les plans d'usagers auxquels l'établissement vous a nommé et ouvert l'accès, avec votre rôle et le dernier jour de l'accès. « Lire le plan » montre la version en vigueur : les éléments dont vous êtes responsable, ou le plan complet si l'établissement vous l'a ouvert. Vous ne pouvez rien y modifier; chaque lecture est inscrite au dossier et l'établissement la voit. Un plan disparaît de la liste quand l'accès prend fin ou est retiré, ou quand l'usager n'admet plus le partage.
- **Déclarer un service rendu hors plan** — Sur un mandat en cours, sous « Services rendus hors plan », indiquez le jour du service, sa durée en minutes et ce qui a été fait, puis « Déclarer le service ». Un service se déclare une fois rendu, jamais à l'avance. L'établissement le reconnaît ou le conteste avec un motif; l'état s'affiche à côté du service. Les visites que l'établissement a planifiées se confirment, elles, sous « Visites à confirmer ».
- **Déposer une pièce pour l'établissement** — Sur un mandat en cours, sous « Pièces déposées par le partenaire », donnez un titre, choisissez un fichier PDF, JPEG ou PNG de 8 Mo au plus, puis « Déposer la pièce ». Le contenu du fichier doit correspondre à son type : un fichier renommé est refusé. La pièce attend en quarantaine que l'établissement l'accepte ou la refuse; son état et, s'il y a lieu, le motif du refus s'affichent à côté d'elle.

### Écran « Clients de l'API externe » — web, `/clients-externes`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Admettre le système d'un partenaire à l'API d'échange externe : il échange alors avec la plateforme sans passer par le portail — lire les demandes qui lui sont orientées, y répondre, écrire sur ses mandats, déclarer ses services, déposer des pièces — selon les scopes que vous lui accordez. Le haut de l'écran dit quel émetteur de jetons la plateforme exige, ou qu'aucun n'est configuré.
- **Avant d'enregistrer** — Le client doit d'abord exister chez l'émetteur de jetons, qui vous en donne l'identifiant (« client_id »). Créez ensuite, dans les comptes, un compte de service au seul rôle partenaire, et rattachez-le au partenaire dans le répertoire : le système agira sous ce compte, au nom de ce partenaire seulement.
- **Enregistrer un client** — Saisissez l'identifiant du client chez l'émetteur et le compte de service, cochez les scopes accordés, puis « Enregistrer le client ». Cochez « Exiger que chaque jeton soit lié au certificat client » si le partenaire se connecte en TLS mutuel : un jeton qui n'est pas lié à son certificat sera alors refusé.
- **Révoquer** — « Révoquer » ouvre le champ du motif ; « Confirmer la révocation » refuse aussitôt les jetons de ce client, même encore valides chez l'émetteur. La révocation ne se défait pas : pour rétablir l'accès, enregistrez un nouveau client chez l'émetteur.
- **En cas de difficulté** — « Opération refusée » : le message dit la règle — compte inconnu, compte qui porte un autre rôle que partenaire, identifiant de client déjà enregistré sur la plateforme, aucun scope coché. Un partenaire dont les appels sont refusés doit vérifier que son jeton vient de l'émetteur affiché, pour l'audience affichée, et qu'il porte les scopes accordés. Chaque appel admis est inscrit au journal d'utilisation.

### Écran « Règles par type de prestataire » — web, `/regles-des-types-de-partenaires`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Régler, pour chaque type de prestataire du continuum (EÉSAD, RPA, RI, RTF, autre fournisseur autorisé, et tout type que vous ajoutez au référentiel), ce que ses partenaires ouvrent au portail, ce qu'ils voient du dossier et à quelles conditions. Un type que vous n'avez jamais réglé n'ouvre rien : ni portail, ni renseignement, ni compte.
- **Choisir un type** — La liste « Type de prestataire » dit, pour chaque type, la version de ses règles en vigueur, ou qu'il n'est pas réglé. Choisir un type affiche ses règles en vigueur, cochées : c'est le point de départ de la prochaine version.
- **Ce qui se règle** — Les fonctions du portail ouvertes (orientations, messages, signalements, confirmation des visites, services déclarés, disponibilités, pièces partagées, dépôt de pièces); les renseignements du dossier montrés — le service demandé reste toujours lisible, le nom, l'objet, le motif et l'échéance seulement si vous les cochez; les catégories de pièces que l'équipe peut ouvrir et celles où les dépôts se versent; la durée maximale d'un mandat; le nombre maximal de comptes par partenaire; l'approbation des services déclarés; les plages horaires d'accès, à l'heure de l'établissement. « Aucune durée maximale » et « Aucun nombre maximal » se cochent : sans limite est un choix, jamais un oubli. Le second facteur exigé de chaque compte se lit sans se régler à « aucun » : il est obligatoire pour tout compte de partenaire.
- **Publier une version** — Saisissez le motif (l'entente, la décision ou la demande qui justifie ces règles), puis « Publier la version ». Les règles s'appliquent aussitôt au portail et à l'API d'échange externe : une fonction décochée est refusée, un renseignement décoché disparaît, une pièce d'une catégorie décochée ne se lit plus. Chaque version est signée, datée et inscrite au journal; « Voir les versions publiées » les relit toutes.
- **En cas de difficulté** — « Opération refusée » : le message dit la règle — motif absent, règles identiques à celles en vigueur, heure mal formée, catégorie de pièces inactive. Un partenaire qui ne voit plus une fonction ou un renseignement doit en demander l'ouverture pour son type. L'API d'échange externe agit sous un compte de partenaire : tant que la personne de ce compte n'a pas activé son second facteur, l'API reste fermée à ce partenaire.

### Parcours : Confier une demande à un partenaire

- **Pour** : Intervenante, pilote clinique, partenaire
- **Orienter** — Sur la demande, choisissez le partenaire et dites pourquoi vous orientez la demande.
- **Le partenaire répond** — Dans son portail, le partenaire accepte, ou refuse en donnant un motif. L'acceptation lui confie un mandat.
- **Suivre le mandat** — À l'écran « Mandats des partenaires », lisez les messages, prenez en charge les signalements et, le moment venu, mettez fin au mandat.
- **En cas de difficulté** — « Aucune entente en vigueur avec ce partenaire ne couvre le service demandé » : inscrivez ou renouvelez l'entente au répertoire. « L'usager a refusé de consentir… » : le consentement au partage avec les partenaires se recueille à l'écran Consentements. « Votre compte n'est rattaché à aucun partenaire actif » : l'administration doit rattacher votre compte.

## Services rendus, corrections et rapprochement (module `services-rendus`)

### Écran « Services rendus : écarts, corrections, suivi et factures » — web, `/services-rendus`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Il rapproche, pour chaque intervention planifiée de vos équipes, ce qui était autorisé (la demande de services ou le plan d'intervention d'où elle découle), ce qui était planifié, ce qui a été rendu et ce qui a été facturé, et liste les occurrences où ils ne concordent pas. La page réunit quatre vues, chacune à son adresse, dans la barre sous le titre : « File des écarts », « Corrections à approuver (n) », « Suivi des interventions » et « Factures des prestataires ». Une vue n'est offerte qu'à qui a la permission de l'ouvrir; les anciennes adresses « /suivi-des-interventions » et « /factures-des-prestataires » mènent aux vues correspondantes.
- **Lire la file des écarts** — Choisissez la période (31 jours au plus) et, au besoin, une équipe, puis « Afficher ». La phrase sous les filtres dit combien d'occurrences sont en écart sur combien de rapprochées. Le tableau donne, pour chaque occurrence : quand, l'usager et le service, l'équipe et les intervenants planifiés, le statut rendu (« Non confirmé » s'il n'y en a pas), les lignes facturées, et chaque écart en toutes lettres : sans autorisation (aucune demande ni aucun plan en vigueur ne l'autorise), service hors de ce qu'autorise la demande, occurrence passée dont le service n'est pas confirmé, service qui n'a pas été entièrement réalisé, service rendu différent du service planifié, durée rendue différente de la durée planifiée au-delà de la tolérance de l'établissement, facturé en écart. Sur un écran étroit, chaque rangée devient une fiche.
- **L'occurrence choisie** — « Voir l'occurrence du … » ouvre, à côté du tableau sur un grand écran ou dessous sur un écran étroit, le panneau de l'occurrence : ce qui était prévu, ses écarts, le service rendu et chacune de ses versions. Rien ne s'affiche par-dessus la file. Si rien n'est confirmé, le formulaire « Confirmer le service » y est ouvert; sinon, « Proposer une correction ». L'adresse nomme l'occurrence (« ?occurrence= ») : un lien gardé la rouvre. « Ouvrir l'occurrence dans l'agenda » mène à sa journée; « Fermer » ramène au bouton de sa rangée. Après une confirmation ou une correction, la file et les corrections se relisent.
- **Le service facturé** — Les lignes des factures de prestataires reçues à l'écran « Factures des prestataires » rejoignent la file : sous chaque occurrence, les lignes qui la facturent (même usager, même jour, même service), avec leurs écarts; une ligne discordante met l'occurrence en écart « Facturé par un prestataire ». Les lignes facturées pour un usager de la file sans occurrence qu'elles facturent sont listées à part, sous « Facturé sans occurrence planifiée ». Les autres lignes restent à l'écran des factures.
- **Approuver ou refuser une correction** — La vue « Corrections à approuver » montre, pour chaque correction, la version en vigueur et la version proposée, son auteur et son motif, et « Voir l'occurrence du … » qui ouvre son panneau dans la file. « Approuver » fait valoir la correction; « Refuser » exige un motif — sans motif, le champ le dit et reçoit le curseur —, et la correction refusée reste au dossier. Vous ne tranchez jamais votre propre correction : une autre personne qui a la permission d'approuver en décide. Chaque décision est journalisée.
- **Règles de l'établissement** — Les paramètres du module « Services rendus » fixent les mécanismes de confirmation offerts, les statuts qui exigent une justification et la tolérance d'écart de durée, en minutes. Trois mécanismes produisent une preuve et restent désactivés tant que l'établissement ne les active pas : la signature de l'usager sur l'appareil de l'intervenant (tracé, ou nom tapé; le récapitulatif signé est scellé), la confirmation géolocalisée sur place (seuls le constat et la distance arrondie à 50 m ou plus sont conservés, avec la tolérance en mètres) et l'appel de confirmation consigné par l'équipe. Chacun se permet aussi par les rôles; sa preuve s'affiche sous la version qu'elle accompagne. Les statuts de réalisation, les motifs de non-réalisation et les tâches réalisées se règlent à l'écran Référentiels.

### Écran « Suivi des interventions » — web, `/suivi-des-interventions`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Il montre, pour une équipe de votre portée et une période, chaque intervention planifiée avec son état : planifiée, non assignée, réalisée, partiellement réalisée, non réalisée, refusée, reportée, annulée, suspendue avec les services de l'usager ou remplacée. Un décompte donne le nombre d'interventions dans chaque état, zéro compris. C'est une vue de la page « Services rendus », à côté de la file des écarts et des corrections à approuver.
- **D'où vient l'état** — Rien ne le saisit : il se déduit. Le dernier constat en vigueur du service rendu fait l'état (réalisé, refusé, reporté…). Sans constat, une intervention annulée à la planification est annulée, une intervention tenue par une suspension des services est suspendue, une intervention prévue sans aucun intervenant est non assignée; les autres sont planifiées, avec la mention « déplacée » si elles ont changé d'heure. Une correction de service rendu qui attend son approbation ne change pas encore l'état.
- **Choisir la période et les filtres** — Choisissez l'équipe, la période (92 jours au plus; par défaut le mois en cours) et, au besoin, un état ou un intervenant, puis « Afficher ». Le décompte suit le filtre d'intervenant; le filtre d'état ne retient que les lignes de cet état. L'équipe voit ses interventions, assignées ou non, et celles où l'un de ses membres est assigné ailleurs.
- **Consignes de sécurité** — Sous l'usager, « Consignes de sécurité en vigueur » rappelle la catégorie et le texte de chaque consigne inscrite à sa fiche et en vigueur aujourd'hui (risque au domicile, consigne de déplacement, intervention à deux). Elles ne sont montrées qu'aux personnes qui peuvent lire les consignes.
- **En cas de difficulté** — « La période va du premier au dernier jour, 92 jours au plus » : raccourcissez la période. « Choisissez un état du suivi » : l'état demandé n'existe pas. « Équipe introuvable » : l'équipe n'est pas dans votre portée.

### Parcours : Confirmer et corriger un service rendu

- **Pour** : Intervenante, pilote clinique
- **Ouvrir une occurrence** — Dans l'agenda, « Service rendu » dans le panneau d'une intervention ouvre ce qui était prévu (heure, usager, équipe, service, lieu, durée, intervenants), le service rendu et toutes ses versions, et les écarts de l'occurrence. La coordination l'ouvre aussi depuis la page « Services rendus », par « Voir l'occurrence du … » dans la file des écarts : le même contenu s'y affiche en panneau, à côté de la file.
- **Choisir le mécanisme de confirmation** — L'intervenante assignée à l'occurrence confirme elle-même le service (« Confirmation par l'intervenant »). Le pilotage peut le saisir après coup (« Saisie administrative a posteriori ») en citant sa provenance : feuille de route, appel de l'intervenante. Seuls les mécanismes que l'établissement offre et que votre rôle permet sont proposés.
- **Dire ce qui a été rendu** — Choisissez le statut : réalisé, partiellement réalisé, non réalisé, refusé, annulé, reporté ou remplacé. Un service réalisé, même en partie, dit son début, sa fin, sa durée effective (une pause s'en retranche), son lieu et les tâches réalisées. Un service qui n'a pas eu lieu ne porte ni période ni tâche. Le service rendu est par défaut celui qui était planifié.
- **Justifier** — Quand le service n'a pas été entièrement réalisé, choisissez le motif qui le justifie; « Autre motif » demande une précision. Les statuts qui exigent un motif sont réglés par l'établissement.
- **Corriger** — Un service confirmé ne se modifie pas : « Proposer une correction » ajoute une nouvelle version, avec le motif de la correction. Elle attend l'approbation d'une autre personne; d'ici là, la version précédente reste en vigueur. Une seule correction attend à la fois.
- **Première intervention d'une demande** — Quand l'intervention découle d'une demande de services, le premier service rendu, même en partie, constate la première intervention de la demande : il n'est plus nécessaire de la déclarer à la main.
- **En cas de difficulté** — « Ce service n'a pas été entièrement réalisé : choisissez le motif qui le justifie » : choisissez un motif. « Un service se confirme une fois rendu » : sa fin est encore à venir. « Ce service est déjà confirmé » : proposez plutôt une correction. « On n'approuve pas sa propre correction » : une autre personne en décide.

## Facturation des prestataires : tarifs, factures et rapprochement (module `facturation`)

### Écran « Factures des prestataires » — web, `/factures-des-prestataires`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Rapprocher les factures des prestataires (EÉSAD, résidences, fournisseurs) avec ce qui était autorisé et ce qui a été réalisé : chaque ligne facturée est confrontée à l'entente et à son tarif, au mandat confié au prestataire pour l'usager, et au service réalisé ce jour-là. C'est une vue de la page « Services rendus » (« Factures des prestataires »); le format d'import de chaque prestataire se règle toujours à l'écran « Formats des factures ».
- **Tarifs** — Choisissez le prestataire, puis, pour une de ses ententes, le service, l'unité (heure ou visite), le prix unitaire et la date de début. Un tarif ne se modifie pas : un nouveau tarif prend le relais.
- **Importer une grille tarifaire** — Sous les tarifs, « Importer une grille tarifaire » : un fichier CSV avec l'en-tête reference;service;unite;prix;du;au — la référence de l'entente, le code du service, HEURE ou VISITE, le prix en dollars, la période (fin facultative). « Essayer à blanc » dit chaque ligne acceptée ou refusée, avec son numéro et sa raison, sans rien inscrire. Sans ligne refusée, écrivez un motif puis « Mettre en vigueur » : la grille devient une version datée, dont les tarifs l'emportent sur les plus anciens pour les jours qu'ils couvrent.
- **Importer une facture** — Indiquez le numéro et la période facturée, puis le fichier (2 Mio au plus). L'écran dit le format en vigueur pour ce prestataire : sans autre réglage, c'est le format livré TFP1 — une ligne d'en-tête « nam;date;service;quantite;montant », puis une ligne par service (date AAAA-MM-JJ, montant en dollars). Une ligne illisible ou hors période fait refuser l'import, en disant laquelle.
- **Lire les écarts et décider** — « Détail » montre chaque ligne, le montant facturé et le montant au tarif, et ses écarts en clair : usager ou service inconnu, hors entente, non autorisé, non réalisé, quantité excédentaire, sans tarif, montant hors tarif, unité différente de celle du tarif, déjà facturé. Approuvez — un motif est exigé si des écarts demeurent — ou contestez avec un motif. La décision est définitive et journalisée.

### Écran « Formats des factures » — web, `/formats-de-factures`

- **Ouvert à** : Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Dire comment se lit le fichier de factures d'un prestataire, sans développement. Le format livré, TFP1, s'applique tant qu'aucun autre n'est en vigueur; le format d'un prestataire l'emporte sur celui de tous les prestataires.
- **Décrire une version** — Sous « Décrire une nouvelle version », nommez le format et choisissez le prestataire visé. Indiquez l'encodage, le séparateur et les lignes à ignorer, puis la colonne de chaque champ : son nom dans l'en-tête, ou sa position à partir de 1. Précisez le format de date (AAAA, MM, JJ), l'écriture des nombres et les unités. Les correspondances se saisissent une par ligne, « code du fichier = valeur ». Une version ne se modifie pas : « Reprendre dans une nouvelle version » part d'une version existante.
- **Essayer à blanc** — « Essayer à blanc » lit un fichier sans rien importer : le bilan dit les lignes lues, le montant, les codes de service inconnus et chaque ligne fautive. Seuls l'empreinte du fichier et le résultat sont enregistrés.
- **Mettre en vigueur, revenir en arrière** — Après un essai réussi, « Mettre en vigueur » demande un motif; les factures suivantes du prestataire se lisent ainsi. « Revenir au format hérité » rend le format de l'établissement, ou TFP1. L'historique garde chaque changement, son auteur et son motif.

## Interfaces HL7 v2 avec les systèmes du réseau et changements de situation (module `interfaces`)

### Écran « Suivi des interfaces » — web, `/interfaces`

- **Ouvert à** : Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Suivre les messages HL7 v2 que les systèmes du réseau envoient à la plateforme : par flux, les messages reçus, traités, en erreur et rejetés, les doublons, les reprises et les délais de réception. Les alertes disent quoi vérifier : des messages en erreur à reprendre, des rejets à revoir avec l'émetteur, ou un flux silencieux depuis trop longtemps.
- **Diagnostiquer un message** — Filtrez par flux et par statut, puis « Diagnostic » : chaque traitement du message est listé avec l'accusé rendu (AA accepté, AE erreur, AR rejet), le code d'erreur HL7, le segment en cause et ce qu'il faut corriger. Les descriptions ne répètent jamais l'identifiant d'un usager.
- **Reprendre** — Un message en erreur ou rejeté se reprend une fois la cause levée — par exemple l'identifiant porté à la fiche de l'usager. La reprise relit le message conservé, chiffré, tel qu'il a été reçu; elle s'ajoute aux traitements sans les effacer. Un message déjà traité ne se reprend pas : s'il revient de l'émetteur, c'est un doublon, et il reçoit le même accusé.
- **Transmission à I-CLSC** — Le flux « iclsc », sortant, porte les statistiques transmises à I-CLSC en messages HL7 v2, toutes les quinze minutes, vers l'engin d'intégration Mirth : les interventions directes ou indirectes du SAD réalisées par un intervenant assigné, et leurs corrections approuvées, pour les usagers qui portent leur identifiant I-CLSC. Une demande créée n'en produit pas. Chaque statistique part une seule fois. Si l'engin ne répond pas, les messages partent par fichier de repli. Un message refusé ou qui n'a pu partir reste en erreur, conservé : il est remis au passage suivant, ou par « Reprendre ». Un service offert marqué hors du SAD au référentiel n'est pas transmis.
- **Lire le contenu** — « Lire le contenu » affiche le message segment par segment. Il nomme des usagers : la lecture exige sa propre permission et elle est journalisée.

### Écran « Reçus d'I-CLSC » — web, `/faits-iclsc`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Voir ce qu'I-CLSC a déposé : demandes, épisodes, assignations, statuts et identifiants I-CLSC, rapprochés de l'usager par son identifiant I-CLSC (ou par son NAM pour un identifiant). I-CLSC reste le système source : rien n'est appliqué d'office.
- **Accepter ou écarter** — « Accepter » dit le fait pris en compte; pour un identifiant, « Porter l'identifiant à la fiche » l'ajoute aux identifiants sources de l'usager — refusé s'il est déjà porté par une autre fiche. « Écarter » exige un motif. La décision est conservée avec son auteur et sa date.
- **Un lot en erreur** — Un fait dont l'usager ne porte pas encore l'identifiant I-CLSC laisse son lot en erreur au suivi des interfaces (flux iclsc-entrant) : portez l'identifiant à la fiche, puis reprenez le lot. Un lot reçu deux fois n'est traité qu'une fois.

### Écran « Changements de situation » — web, `/changements-de-situation`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Recevoir des systèmes sources autorisés les changements de situation d'un usager : une hospitalisation, une admission en hébergement (un transfert vers une unité d'hébergement compris), un décès, un retour à domicile, un départ en congé temporaire ou le retour de ce congé. Un transfert d'une unité à une autre pendant un séjour déjà signalé ne crée pas de nouvelle alerte. Chaque changement est une alerte à l'équipe, rapprochée de l'usager par son identifiant source; rien n'est suspendu d'office.
- **Horaires, charges et continuité** — Cet écran fait partie de la page « Horaires, charges et continuité » : trois onglets — « Horaires et disponibilités », « Charges », « Continuité » — et, sous l'onglet courant, ses vues (« Semaine de l’équipe », « Horaires des intervenants », « Mon horaire »; « Charge de travail », « Charges de cas »; « Remplacer, suspendre, transférer », « Changements de situation »). Seules les vues qui vous sont offertes paraissent, et chaque vue garde son adresse. À côté des horaires et des charges, le panneau « Absences et continuité » donne les absences de la semaine d'une équipe, chacune avec « Remplacer … », puis « Transférer une charge », « Suspendre des services » et le nombre de changements de situation à décider.
- **Suspendre les services** — Pour une hospitalisation, un hébergement, un décès ou un départ en congé temporaire, choisissez le motif de suspension, le premier jour et, au besoin, le dernier, puis « Suspendre les services ». La suspension est celle de l'écran Continuité : les interventions à venir sont tenues en attente, et se reprennent au retour.
- **Écarter l'alerte** — Si le changement n'a pas d'incidence — services déjà repris, erreur de la source —, écrivez le motif et « Écarter l'alerte ». La décision est conservée avec son auteur et sa date.
- **Prendre acte d'une annulation** — La source peut annuler une admission, un transfert, une sortie, un départ en congé ou un retour de congé. Le changement est alors dit annulé et revient à traiter, même s'il était décidé : aucun service n'est repris ni levé d'office. Vérifiez la situation, ajustez la suspension au besoin à l'écran Continuité, écrivez ce que vous en concluez, puis « Prendre acte de l'annulation ».

## Charges de travail et charges de cas (module `charges`)

### Écran « Charge de travail d'une équipe et de ses intervenants » — web, `/charge-de-travail`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Il compare, sur une période, les heures planifiées (les interventions de l'agenda) aux heures réalisées (la durée des services rendus confirmés), pour l'équipe et pour chacun de ses intervenants, puis par type d'activité (visite à domicile, appel, téléconsultation, rencontre, coordination…).
- **Horaires, charges et continuité** — Cet écran fait partie de la page « Horaires, charges et continuité » : trois onglets — « Horaires et disponibilités », « Charges », « Continuité » — et, sous l'onglet courant, ses vues (« Semaine de l’équipe », « Horaires des intervenants », « Mon horaire »; « Charge de travail », « Charges de cas »; « Remplacer, suspendre, transférer », « Changements de situation »). Seules les vues qui vous sont offertes paraissent, et chaque vue garde son adresse. À côté des horaires et des charges, le panneau « Absences et continuité » donne les absences de la semaine d'une équipe, chacune avec « Remplacer … », puis « Transférer une charge », « Suspendre des services » et le nombre de changements de situation à décider.
- **Choisir l'équipe, la période et les filtres** — Choisissez l'équipe (celles de votre portée), la période — 92 jours au plus; par défaut, le mois en cours —, puis, au besoin, le territoire de résidence de l'usager et le type d'activité, et « Afficher ». Une activité sans usager (rencontre, coordination) ne réside dans aucun territoire : un filtre de territoire l'écarte.
- **Lire les heures** — L'équipe compte chacune de ses activités une fois, assignées ou non; les activités sans intervenant assigné sont comptées à part. Chaque intervenant compte toutes les activités où il est assigné, celles d'une autre équipe à laquelle il prête main-forte comprises : une intervention conjointe compte pour chacun. Une occurrence annulée ne compte plus au planifié. Le réalisé est la durée de la version en vigueur du service rendu; une correction en attente n'y compte pas encore.
- **Heures directes et indirectes** — Les heures directes sont celles passées avec l'usager : le temps des types d'activité marqués « direct » au référentiel des modes d'intervention (semés : visite à domicile, appel, téléconsultation, intervention conjointe). La rencontre interprofessionnelle et la coordination sont indirectes. L'administrateur règle l'attribut « direct » de chaque mode dans Référentiels; un mode ajouté est indirect tant qu'il ne l'a pas marqué. Le tableau par intervenant et les totaux donnent le direct planifié et le direct réalisé.

### Écran « Charges de cas et attribution des usagers » — web, `/charges-de-cas`

- **Ouvert à** : Pilotage clinique
- **À quoi sert l'écran** — Il montre, aujourd'hui, combien d'usagers chaque intervenant suit, comparé à la charge de cas cible de son port d'attache, puis la répartition par territoire de résidence et par programme : usagers rattachés, usagers qui ont un intervenant, capacité des intervenants attachés au territoire. On y attribue un usager à un intervenant et on termine une attribution.
- **Horaires, charges et continuité** — Cet écran fait partie de la page « Horaires, charges et continuité » : trois onglets — « Horaires et disponibilités », « Charges », « Continuité » — et, sous l'onglet courant, ses vues (« Semaine de l’équipe », « Horaires des intervenants », « Mon horaire »; « Charge de travail », « Charges de cas »; « Remplacer, suspendre, transférer », « Changements de situation »). Seules les vues qui vous sont offertes paraissent, et chaque vue garde son adresse. À côté des horaires et des charges, le panneau « Absences et continuité » donne les absences de la semaine d'une équipe, chacune avec « Remplacer … », puis « Transférer une charge », « Suspendre des services » et le nombre de changements de situation à décider.
- **La cible** — La cible est le paramètre « charge de cas cible par intervenant » du module Usagers : fixé pour l'établissement, il se surcharge par territoire ou par unité à l'écran « Paramètres par territoire ». Il vaut au port d'attache de l'intervenant; sans port d'attache, c'est la valeur de l'établissement. Zéro veut dire qu'aucune cible n'est fixée : l'écran ne dit alors ni dépassement ni place libre.
- **Filtrer par territoire ou par programme** — Les filtres portent sur l'usager. Avec un filtre, chaque intervenant montre ses usagers retenus sur l'ensemble de ses usagers, et seuls paraissent ceux qui en ont, ou qui ont leur port d'attache dans le territoire choisi.
- **Attribuer un usager** — Cherchez l'usager par son nom ou son NAM, ouvrez ses attributions, choisissez l'intervenant, son rôle auprès de l'usager et, au besoin, le jour à compter duquel l'attribution vaut (aujourd'hui par défaut, jamais à venir), puis « Attribuer ». Un rôle exclusif, comme l'intervenant pivot, n'a qu'un titulaire à la fois : terminez d'abord l'attribution en cours. Les rôles se règlent à l'écran Référentiels (« Rôles auprès de l'usager »).
- **Terminer une attribution** — Une attribution ne se modifie pas : elle se termine, à compter d'un jour, avec un motif (départ, réorientation, erreur d'attribution). Elle reste à l'historique de l'usager, avec qui l'a attribuée et qui l'a terminée. Changer d'intervenant, c'est terminer l'une et en ajouter une autre.
- **En cas de difficulté** — « Ce rôle n'a qu'un titulaire à la fois » : terminez l'attribution de son titulaire. « Cet usager est déjà attribué à… » : il l'est déjà à cet intervenant. « Choisissez un intervenant membre d'une équipe active de votre portée » : l'intervenant n'est membre d'aucune de vos équipes. « Dites pourquoi l'attribution prend fin » : le motif est obligatoire.

## Organisation : territoires, points de service, équipes (module `organisation`)

### Écran « Organisation du réseau » — web, `/organisation`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — La structure de l'établissement : territoires (réseaux locaux de services), unités administratives (CLSC, points de service, ports d'attache) et équipes. C'est l'équipe responsable d'un épisode qui reçoit ses tâches ; sans elle, elles retombent sur la personne qui a inscrit l'usager.
- **Constituer le réseau** — Réservé au pilotage clinique : « Ajouter » un territoire, puis une unité dans ce territoire, puis « Constituer une équipe » — unité, nom et membres (identifiants de connexion séparés par des virgules).
- **Décrire une unité** — « Modifier » une unité : son nom, son adresse, son type (CLSC, point de service, port d'attache) et les services qu'elle offre. Types, services et programmes sont des listes de l'établissement : on les complète à l'écran Référentiels, sans développement.
- **Désactiver sans supprimer** — « Désactiver » un territoire ou une unité le retire des choix : rien de neuf ne s'y rattache plus. Les usagers, intervenants, équipes et paramètres qui le nomment le gardent, et il reste lisible. « Réactiver » le rend de nouveau disponible.
- **Tenir les équipes à jour** — « Ajouter un membre », « Retirer » un membre, « Désactiver » une équipe : elle cesse de recevoir des tâches, et les épisodes qu'elle a suivis la mentionnent toujours.
- **En cas de difficulté** — « Le territoire est désactivé » : réactivez-le avant d'y ajouter une unité. Une équipe sans membre ne reçoit rien. « Vous n'appartenez à aucune équipe » : demandez au pilotage clinique de vous y ajouter.

### Écran « Paramètres par territoire » — web, `/parametres-locaux`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Fixer, pour un territoire ou une unité administrative, une valeur différente de celle de l'établissement — par exemple une charge de cas cible plus basse dans un CLSC aux longues distances. Seuls les paramètres que la plateforme lit par lieu y figurent.
- **Lire d'où vient une valeur** — Chaque valeur montre sa provenance : « unité », « territoire », « établissement » ou « défaut ». La plus précise l'emporte : unité, puis territoire, puis établissement, puis défaut du module.
- **Fixer une valeur** — Choisissez le lieu, saisissez la valeur et sa date d'effet, puis « Enregistrer ». Une valeur ne s'applique jamais avant sa date : aujourd'hui au plus tôt.
- **Revenir à la valeur héritée** — « Revenir à la valeur héritée » rend le lieu à la valeur du niveau supérieur à partir de la date choisie. Rien ne s'efface : l'historique garde chaque valeur, son auteur et sa date.
- **En cas de difficulté** — « … est désactivé » : un lieu désactivé ne reçoit plus de valeur; réactivez-le à l'écran Organisation. « vaut pour tout l'établissement » : ce paramètre se règle à l'écran Paramètres.

## Questionnaires (module `questionnaires`)

### Écran « Questionnaires » — web, `/questionnaires`

- **Ouvert à** : Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Créer et modifier des questionnaires sans programmation.
- **Rédiger** — « Nouveau questionnaire » (code et titre), puis « Créer le brouillon ». « Ajouter une question », ou « Partir d'une série clinique » pour insérer des questions toutes faites ; « Enregistrer le brouillon ». L'aperçu montre ce que l'usager verra.
- **Destination** — Le questionnaire s'adresse à l'usager, dans son espace, ou à l'intervenant, au dossier de l'usager. Les options d'un champ tiré d'un référentiel sont figées à la publication.
- **Formulaires de départ du soutien à domicile** — Dans un brouillon, « Partir d'une série clinique » propose deux formulaires de l'intervenante que l'organisme tient déjà au dossier : « Risques à domicile — sécurité des intervenants » (date de l'évaluation, risques présents, visite à deux, animaux, consignes d'accès, autres précautions) et « Équipements, aides techniques et fournitures remis » (nature, ce qui est remis, quantité, date, prêté ou remis sans retour, retour prévu, consignes expliquées). « Insérer » les ajoute à la suite des questions du brouillon : ajustez-les, destinez le formulaire à l'intervenant — l'application de l'usager ne rend ni date ni choix multiple —, puis publiez. N'inscrivez ni code de porte ni emplacement de clé dans les consignes d'accès. Un risque qui doit s'afficher en tête du dossier s'ajoute aussi aux consignes de sécurité de la fiche. Les équipements se consignent ici, sans inventaire : le prêt d'équipement reste à I-CLSC (addenda 1, réponses 26 et 29).
- **Publier** — « Publier une version » fige une version : les réponses déjà recueillies restent attachées à la leur. Un questionnaire sans question ne peut pas être publié ; pour un instrument sous licence, la publication est refusée tant que le droit d'usage n'est pas confirmé.
- **Champs enrichis** — Pour un formulaire de l'intervenant : types « Date », « Choix multiple » et « Valeur calculée ». Sous chaque question : « Section » (code d'une section), « N'afficher que si » (une condition, par exemple « contient(SIGNES, 'ECOULEMENT') »), « Calcul » pour une valeur calculée (par exemple « arrondi(POIDS / (TAILLE * TAILLE), 1) »), et « Source » pour préremplir la question depuis le dossier (fiche de l'usager, dossier de santé, dernière mesure). Une condition ou un calcul ne lit que les questions placées avant.
- **Sections et validations croisées** — « Sections et validations croisées » : une section regroupe des questions qui se suivent; « Répétable » permet d'en remplir plusieurs lignes (une par plaie, par médicament), jusqu'au maximum indiqué. Une validation croisée dit ce qui doit être vrai (par exemple « FIN >= DEBUT ») et quoi corriger sinon; son message s'affiche sous la question choisie. « Enregistrer la structure ».
- **Applicabilité** — Cochez, par dimension — professions, rôles, services, programmes, territoires, contextes d'intervention —, à qui l'outil s'adresse. Une dimension sans case cochée ne restreint rien. « Enregistrer l'applicabilité »; la prochaine version publiée en hérite.
- **Essayer avant de publier** — « Essayer le brouillon » affiche le formulaire tel qu'il serait publié; remplissez-le, puis « Faire évaluer la saisie par le serveur » : le verdict montre les questions posées, les valeurs calculées et les validations déclenchées. Rien n'est enregistré, ni version, ni fiche.
- **Retirer une version** — « Retrait daté d'une version » : choisissez la version, dites pourquoi, et, au besoin, à partir de quand (sinon maintenant). Retirer la version en vigueur retire l'outil sans faire revenir l'ancienne; les fiches déjà remplies restent lisibles avec leur version. Publier une nouvelle version le rend de nouveau disponible.
- **En cas de difficulté** — « Ce code est déjà pris par un brouillon existant » : ouvrez ce brouillon, ou choisissez un autre code. Une expression refusée indique la position du caractère à corriger. Un formulaire destiné à l'usager ne peut pas utiliser les nouveautés : l'application mobile ne sait pas les afficher. Un brouillon jamais publié s'abandonne : « Abandonner le brouillon… », puis « Abandonner définitivement » l'efface et libère son code. Un questionnaire déjà publié ne s'abandonne pas : ses versions restent au dossier.
- **Gabarits de notes d'intervention** — Au bas de l'écran : un gabarit propose un texte de départ, et au besoin un type de note, à l'intervenante qui rédige. Cochez, par dimension (professions, rôles, services, programmes, territoires, contextes d'intervention), à qui il s'adresse; une dimension sans case cochée ne restreint rien. Chaque enregistrement est une version nouvelle; « Retirer » cesse de le proposer sans toucher aux brouillons ni aux notes déjà écrits, « Rétablir » le propose de nouveau.

### Écran « Questionnaires » — mobile, onglet `questionnaires`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant, Personne suivie
- **Où les trouver** — Dans l'onglet « Fiches » (Mes fiches et questionnaires), section « Questionnaires ».
- **Répondre** — « Répondre » ouvre un questionnaire. « Envoyer mes réponses » reste inactif tant qu'une question attend sa réponse ; « Revenir » referme.
- **En cas de difficulté** — « Aucun questionnaire à remplir aujourd'hui » : il n'y a rien à faire. Les questionnaires ne sont pas disponibles hors connexion ; si l'envoi échoue, réessayez quand le réseau sera revenu.

## Objets connectés et parc d'appareils (module `objets-connectes`)

### Écran « Parc d'appareils » — web, `/parc`

- **Ouvert à** : Intervenant clinique, Pilotage clinique, Gestion du parc
- **À quoi sert l'écran** — Quel appareil est chez qui, depuis quand, et ce qui doit être récupéré. Filtres par état et par famille.
- **Entrer un appareil** — « Entrer un appareil » : numéro de série (unique dans l'établissement) et modèle ; la famille est imposée par le modèle. Un modèle hors catalogue s'inventorie, mais la plateforme ne saura pas décoder ses trames : ses mesures devront être saisies à la main.
- **Faire circuler un appareil** — Selon l'état, un seul geste est proposé : « Attribuer… » (en réserve), « Activer » (attribué), « Récupérer » (actif au domicile), « Désinfecter » (récupération demandée), « Remettre en réserve » (en désinfection). « Signaler un défaut » est offert tant que l'appareil est en réserve, attribué ou actif.
- **En cas de difficulté** — « Aucun appareil ne correspond aux critères appliqués » : élargissez les filtres. « Comment connecter un appareil » mène à la documentation technique.

### Écran « Objets connectés » — web, `/objets-connectes`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique, Gestion du parc
- **À quoi sert l'écran** — Le catalogue des modèles pris en charge et leur fiche, les appareils connectés aux dossiers, et les trames reçues.
- **Fiche du modèle** — La mise en service y est détaillée pas à pas. Le statut d'homologation est déclaratif et doit être confirmé auprès du fabricant avant tout déploiement clinique.
- **Connecter un appareil** — Numéro de série, modèle et usager, puis « Connecter ». « Simuler une trame » puis « Déposer cette trame » permet d'essayer la chaîne.
- **Suivre et retirer** — « Trames » montre ce que l'appareil a transmis, décodé ou refusé avec le motif ; toute trame est conservée telle quelle. « Clore » clôture l'appairage au retrait de l'appareil.

### Écran « Connecter un appareil » — web, `/integration`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique, Gestion du parc
- **À quoi sert l'écran** — La documentation technique du chemin d'une mesure : protocole, format, adresse et authentification. Les tables de référence y sont lues depuis le serveur.
- **Règles du raccordement** — HTTPS sur le port 443 seulement. Sans appairage, une trame est reçue puis écartée. Cinq cents mesures au plus par lot. L'adresse du serveur se configure par son nom, jamais par une adresse IP. Le serveur refuse une heure située dans le futur.
- **Vérifier** — Depuis la passerelle, une réponse « 401 » est un bon signe : le réseau et le certificat fonctionnent, seule manque l'authentification. La description OpenAPI est réservée aux habilitations pilotage et parc.
- **En cas de difficulté** — « Contrat d'intégration indisponible pour l'instant » : réessayez plus tard.

### Écran « Console d'essai » — web, `/console-objets`

- **Ouvert à** : Intervenant clinique, Pilotage clinique, Gestion du parc, Administration des comptes
- **À quoi sert l'écran** — Éprouver les trames d'un modèle avec le décodeur de production, sans rien enregistrer, avant de confier l'appareil à quelqu'un.
- **Essayer** — Choisissez le modèle, puis « Émettre une trame simulée », ou « Décoder cette charge » pour une charge hexadécimale relevée sur le terrain.
- **Mettre en service** — Après un essai réussi, le magasinier saisit le numéro de série et choisit « Entrer au parc ». Les autres habilitations ouvrent le banc d'essai, non le parc.
- **En cas de difficulté** — « Trame non comprise » : rien n'a été enregistré ; vérifiez que le modèle choisi correspond à l'appareil.

### Parcours : Mettre un appareil en service

- **Pour** : Magasinier
- **Entrer l'appareil au parc** — Écran Parc. Le modèle se choisit dans le catalogue : c'est son code qui dit à la plateforme comment lire ses trames. Un modèle hors catalogue s'inventorie, mais ses mesures devront être saisies à la main.
- **Suivre la marche à suivre du modèle** — Écran Objets connectés, fiche du modèle : la mise en service y est détaillée pas à pas — préparation, passerelle si nécessaire, appairage, vérification.
- **Vérifier avant de quitter le domicile** — Faire une mesure devant la personne, puis la retrouver à son dossier. Sans cela, on repart sans savoir si l'appareil transmet, et le silence se confond avec l'absence de mesure.
- **Au retrait : clôturer l'appairage** — Sans quoi les mesures suivantes iraient au dossier de la personne précédente. Puis désinfection avant remise en circulation.
- **Quand rien n'arrive : remonter le chemin de la mesure** — Écran « Connecter un appareil ». Il dit par où passe une mesure — protocole, format, adresse d'envoi — et permet de situer où la chaîne s'interrompt : appareil muet, passerelle qui n'émet plus, ou appairage clôturé par mégarde. C'est aussi la page à transmettre à un fabricant qui veut brancher un modèle non catalogué.

### Parcours : Raccorder un appareil — contrat technique

- **Pour** : Magasinier, pilotage clinique, fabricant ou intégrateur
- **Une seule porte : HTTPS sur le port 443** — Aucun autre port n'est ouvert vers la plateforme — ni MQTT direct, ni port propriétaire. Une passerelle ou un relais de fabricant traduit le protocole radio de l'appareil (Bluetooth, LoRaWAN, Zigbee, cellulaire) en un appel HTTPS. C'est ce qui permet de n'exposer qu'une seule surface, et de la protéger une fois.
- **Deux chemins d'entrée, et ce qui les distingue** — « POST /api/objets-connectes/trames » est le chemin des appareils : la personne mesurée est déduite de l'appairage, à partir du numéro de série. « POST /api/ingestion/mesures » est celui des systèmes déjà autorisés — application de l'usager, saisie assistée en RI ou RPA, relais téléphonique, report de carnet — et c'est alors l'appelant qui désigne la personne, et qui en répond.
- **Pourquoi un appareil ne nomme jamais la personne** — Parce qu'il suffirait de changer un identifiant dans une trame pour écrire une saturation au dossier de quelqu'un d'autre. Le numéro de série ne vaut que ce que l'appairage en dit — et l'appairage est un geste tracé, posé par une personne habilitée. Clôturer l'appairage au retrait relève de la même règle.
- **L'heure qui fait foi est celle de la prise** — Jamais celle de la réception. Une passerelle qui revient en ligne après trois jours de coupure retransmet tout son tampon d'un coup : ses mesures s'inscrivent aux heures où elles ont réellement été prises, et les seuils sont évalués sur ces heures-là. C'est ce qui rend une transmission tardive lisible plutôt que trompeuse.
- **La charge binaire se transmet en hexadécimal** — Et non en base64 : l'hexadécimal se relit octet par octet quand on cherche pourquoi une trame n'a pas été décodée. Les formats reconnus sont le binaire GATT (IEEE-11073), Cayenne LPP, Zigbee ZCL IAS Zone, le JSON normalisé de la plateforme et le JSON d'un fabricant accompagné de sa table de correspondance.
- **Chaque paramètre porte son code LOINC** — Saturation 59408-5, poids 29463-7, glycémie 2339-0, température 8310-5. C'est ce code qui fait foi hors de la plateforme, et qui permet à une mesure de voyager vers un dossier clinique sans perdre son sens.
- **Configurer le réseau : un nom, jamais une adresse IP** — Ce sont les passerelles qu'on configure, non les capteurs. On y inscrit l'adresse de dépôt sous forme de nom (le certificat est délivré au nom : une adresse IP fait échouer la validation, et elle change à chaque redéploiement), on autorise la sortie sur le port 443, et on vérifie la résolution de noms. Aucune entrée n'est requise : la passerelle appelle, elle n'est jamais appelée — donc ni redirection de port, ni adresse publique.
- **L'horloge de la passerelle, ce qu'on oublie toujours** — Une mesure porte son heure de prise, et le serveur refuse une heure située dans le futur : une passerelle dont l'horloge avance voit ses mesures rejetées, sans que rien à l'écran n'explique pourquoi. Une horloge en retard les inscrit au mauvais moment, et les seuils sont évalués sur ces heures-là. Synchroniser l'heure (NTP) fait partie de la mise en service, au même titre que l'appairage.
- **Vérifier avant de quitter les lieux** — Depuis la passerelle, appeler l'adresse de dépôt : une réponse « 401 » est un bon signe — le nom se résout, le certificat est accepté, le serveur répond, il ne manque que l'authentification. C'est ce qui distingue un problème de réseau d'un problème d'identifiant, et cela s'établit en une commande.
- **Les tables complètes sont à jour dans l’application** — Écran « Connecter un appareil » : protocoles, formats, familles d'appareils, paramètres et modes de collecte y sont lus depuis le serveur, jamais recopiés — une documentation recopiée devient fausse à la première évolution, et personne ne s'en aperçoit avant d'avoir perdu des heures. La description OpenAPI complète y est offerte à qui a l'habilitation d'intégration.

### Dépannage : L'appareil ne transmet pas. Que vérifier ?

Qu'il est bien apparié au dossier de la bonne personne, que la passerelle est branchée si le modèle en exige une, et que sa date est à l'heure : une date fausse de plus de cinq minutes fait refuser ses mesures.

## Socle de la plateforme (module `plateforme`)

### Écran « Journal des accès » — web, `/journal`

- **Ouvert à** : Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Chaque acte journalisé de l'établissement : sa date, son auteur, le dossier visé et son issue (« Accordé » ou « Refusé »). Consulter ce journal y laisse aussi une trace.
- **Choisir la période** — Champs « Du » et « Au (inclus) », puis « Afficher ». Sans date : les sept derniers jours. Au plus 400 jours par consultation. « Page précédente » et « Page suivante » parcourent les résultats.
- **Exporter** — « Exporter la période (CSV) » reprend exactement la période affichée, à remettre à l'organisme sur demande ; l'export est lui-même journalisé.
- **Vérifier l'intégrité** — « Vérifier de nouveau » recalcule la chaîne d'empreintes. Notez l'empreinte de tête hors de la plateforme. Si la chaîne est rompue, l'écran indique l'entrée en cause : signalez-le au responsable de la sécurité.
- **En cas de difficulté** — « Aucun acte sur cette période » : élargissez la période. « La vérification n'a pas pu être faite » : réessayez dans un moment. Les entrées antérieures au scellement restent exportables, mais ne sont pas vérifiables.

### Écran « Utilisation de la plateforme » — web, `/utilisation`

- **Ouvert à** : Pilotage clinique, Extraction des données
- **À quoi sert l'écran** — Ce que la plateforme sert réellement à faire, mesuré depuis le journal des actes : intervenants actifs, actes, notes et temps d'intervention, appels, et postes ouverts, occupés ou inutilisés.
- **Indicateurs et rapports** — Cet écran est une vue de la page « Indicateurs et rapports » : la barre sous l'en-tête mène, chacune à son adresse, aux « Cibles de Santé Québec » (en tête : la rubrique « Indicateurs » du rail s'y ouvre), aux « Rapports », au « Constructeur », aux « Tableaux de bord », au « Dictionnaire » de données, à l'« Extraction » et à l'« Utilisation ». Seules les vues qui vous sont ouvertes y figurent; la vue courante est marquée.
- **Choisir la période** — « 7 jours », « 30 jours » ou « 90 jours ».
- **En cas de difficulté** — « Aucun acte journalisé sur la période » : choisissez une période plus longue.

### Écran « Paramètres » — web, `/parametres`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Les réglages datés de l'établissement, présentés par module.
- **Fixer une valeur** — Saisissez la valeur, la date « À partir du », puis « Fixer ». La valeur en vigueur est rappelée à côté du champ, et « Historique » déplie les valeurs passées.
- **Règles** — Une nouvelle valeur s'applique à partir de la date choisie — aujourd'hui au plus tôt — et l'ancienne reste à l'historique. Une valeur est obligatoire et doit respecter les bornes indiquées ; une valeur programmée s'affiche sous « À venir ». « fuseauHoraire » (module plateforme) est le fuseau de l'établissement, par exemple America/Toronto : il fixe le jour où une date d'effet commence et les bornes du journal des accès. Module identite : « connexionInstitutionnelleObligatoire » refuse le mot de passe local au personnel, sauf accès locaux autorisés par l'exploitation ; « verrouillageApresEchecs » et « verrouillageDureeMinutes » règlent le verrouillage ; « sessionInactiviteMinutes » ferme une session inactive ; « reauthentificationApresMinutes » fixe l'ancienneté au-delà de laquelle une action sensible redemande votre identité ; « revalidationInstitutionnelleMinutes » borne la durée d'une session ouverte par le service d'identités. Ces valeurs s'appliquent aux sessions ouvertes après leur date d'effet. Module usager : « accesAuDossierLimiteAuTerritoire », éteint par défaut, limite en plus de l'équipe la lecture du dossier aux territoires de la personne — celui de son port d'attache et ceux des points de service de ses équipes actives ; un usager sans territoire reste lisible par son équipe, et une personne que rien ne situe ne lit plus aucun dossier rattaché. Les rôles qui s'exercent sur tout l'établissement ne sont pas bornés.
- **En cas de difficulté** — « Aucun paramètre pour vos modules » : aucun module actif de l'établissement ne déclare de paramètre.

### Écran « Libellés de l'interface » — web, `/libelles-de-l-interface`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Renommer, pour votre établissement seulement, les écrans et les menus de l'interface — le nom d'un menu, d'une entrée et la phrase qui la précise, le titre, les boutons et les intitulés des écrans passés aux clés (accueil, demandes de services, services rendus, en-tête), le nom des niveaux d'alerte —, en français comme en anglais. Le texte livré avec la plateforme reste la référence : on peut toujours y revenir. Chacun choisit la langue de son interface par le bouton « English » ou « Français » de l'en-tête; un libellé non traduit s'affiche en français.
- **Trouver un libellé** — Saisissez un mot dans « Rechercher un libellé » puis « Rechercher » : la recherche porte sur la clé, le texte livré et votre texte, sans égard aux accents ni aux majuscules. Chaque ligne montre la clé, puis, pour chaque langue, le texte livré et le vôtre s'il y en a un, avec qui l'a saisi et quand.
- **Renommer** — « Modifier » ouvre le champ de la langue choisie. Saisissez le nouveau texte, puis « Enregistrer ». Le menu change au prochain chargement de l'interface, sans redémarrage ; votre propre écran est relu aussitôt. « Revenir au libellé livré » rend le texte d'origine. « Historique » montre chaque changement de la clé, le plus récent d'abord ; rien ne s'y efface.
- **Règles** — Un libellé tient sur une ligne, en 1000 caractères au plus, et ne contient ni chevron « < > », ni balise, ni entité HTML. Un texte livré qui contient un paramètre entre doubles accolades, comme « {{environnement}} », doit le garder tel quel : l'interface y place la valeur à l'affichage. Seules les clés livrées se renomment.
- **En cas de difficulté** — « Opération refusée » : le message dit la règle à respecter — texte vide, trop long, HTML, paramètre perdu ou ajouté. « Aucun libellé ne correspond » : élargissez la recherche ou videz-la. Un menu qui garde l'ancien nom se met à jour au prochain chargement de la page.

### Écran « Gouvernance de l'IA » — web, `/gouvernance-ia`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Consulter les autorisations écrites de l'organisme d'utiliser l'IA et la fiche de chaque système (finalité, données, résultats, limites, décisions influencées, supervision, évaluation, moteur, fournisseur et lieu de traitement); retenir le moteur de chaque système; exporter l'inventaire.
- **Retenir un moteur** — Sous « Moteurs retenus et inventaire », choisissez le moteur, la date d'effet (vide : aujourd'hui) et le motif, puis « Retenir ce moteur ». Un modèle d'IA n'est retenu que sous une autorisation écrite en vigueur à cette date; revenir aux règles locales est toujours permis. Le choix est daté, conservé avec votre nom et journalisé.
- **Exporter l'inventaire** — « Exporter l'inventaire et les fiches (JSON) » produit l'inventaire des systèmes, leurs fiches, les tiers qui reçoivent des données et le registre des autorisations, tel qu'il sert ce jour-là. L'export est journalisé.
- **Règle** — Les autorisations ne se modifient pas ici : pour en changer une, adressez l'écrit de l'organisme à l'exploitation. Aucun moteur traité hors du Canada n'est offert (Devis 20.3).
- **En cas de difficulté** — « Aucune autorisation en vigueur, et aucun module d'IA n'est activé » décrit la situation normale d'un établissement sans IA. « Ne sert pas aujourd'hui » : le moteur retenu est un modèle dont l'autorisation a expiré ou a été retirée; retenez les règles locales ou faites inscrire une nouvelle autorisation. « Le registre est indisponible pour le moment » : réessayez plus tard.

### Écran « Événements de sécurité » — web, `/evenements-de-securite`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Lire les événements de sécurité de l'établissement tels que le fournisseur les a signalés (Contrat 10.23.05), avec leurs mesures et leurs rapports.
- **Ajouter une observation** — « Ajouter une observation » sur un événement : le champ « Observation » est obligatoire. Elle s'ajoute au registre, datée et signée ; rien n'y est modifié.
- **À surveiller** — Un événement non signalé à l'organisme est mis en évidence avec le temps écoulé depuis la prise de connaissance : le contrat exige un signalement immédiat.
- **En cas de difficulté** — « Aucun événement de sécurité inscrit » : le registre est vide pour votre établissement.

### Écran « Données de l'établissement » — web, `/donnees`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Exporter toutes les données de l'établissement dans un format ouvert, et suivre les demandes de transmission de l'organisme.
- **Exporter** — « Exporter toutes les données (ZIP) » produit une archive : chaque table en deux formats — un fichier CSV UTF-8 (dossier « donnees ») pour le tableur, et le même en JSON Lines (dossier « donnees-jsonl ») qui garde les types : nombres, booléens, valeurs absentes, dates ISO 8601 — avec le dictionnaire des données et un manifeste d'empreintes SHA-256 de chaque fichier. Les secrets d'authentification n'en font pas partie. L'export est journalisé, et la plateforme ne conserve pas les paquets : enregistrez l'archive.
- **Chiffrer pour le destinataire** — Collez dans « Clé publique OpenPGP du destinataire » la clé publique que l'organisme désigne (sortie de gpg --armor --export), puis « Enregistrer la clé ». Chaque archive est ensuite chiffrée pour elle (fichier .zip.gpg) et seul le détenteur de la clé privée l'ouvre : gpg --output donnees.zip --decrypt donnees.zip.gpg. Une clé RSA de moins de 3072 bits, une clé expirée, révoquée ou privée est refusée, avec le motif sous le champ. « Remplacer la clé » en enregistre une nouvelle. Sans clé, l'archive part en clair.
- **Consigner une demande** — « Objet de la demande », « Reçue le » et « Délai fixé par l'organisme » sont obligatoires, puis « Consigner la demande ». Le délai restant ou le dépassement s'affiche pour chaque demande.
- **Répondre à une demande** — Choisissez la demande dans « En réponse à une demande » avant d'exporter : la remise s'inscrit d'elle-même.

### Écran « Registre des établissements » — web, `/exploitation`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Inscrire, mettre en service, suspendre, réactiver et clôturer les établissements. Ce registre ouvre et ferme des locataires ; il n'entre dans aucun.
- **Inscrire** — « Code » (définitif) et « Nom », éventuellement « Inscrire en préparation » — fermé aux sessions jusqu'à la mise en service — et un « Modèle de paramétrage », puis « Inscrire ». Le modèle choisi s'applique à l'établissement neuf dans le même geste ; le résumé de son rapport s'affiche sous le formulaire, et le rapport complet se relit dans « Modèles de paramétrage ».
- **Pour chaque établissement** — « Administrateurs » ouvre un compte d'administration (mot de passe provisoire de 12 caractères au moins ; le compte reçoit le seul rôle d'administration). « Modules » active ou désactive un module, à une date d'effet facultative. « Contrat » enregistre le contrat et ses options. Dans « Modules », « Régler » ouvre les réglages d'un module ; « Historique des réglages » y liste chaque version enregistrée, signée et datée, qui ne se modifie plus. « Identités » déclare le fournisseur d'identités de l'établissement (OpenID Connect) : libellé du bouton, émetteur, identifiant du client, référence du secret sous la forme env:NOM_DE_VARIABLE — jamais le secret lui-même —, revendication de l'identifiant, puis « Enregistrer le fournisseur » ; l'écran dit si le secret est fourni au serveur. Le même panneau tient l'inventaire des accès locaux autorisés : compte, motif, justification et date de revue, au plus un an plus tard.
- **Fiche de l'établissement** — « Fiche » ouvre la préparation de l'établissement — contrat, administrateur actif et contacts de l'organisme (requis), modules au-delà du socle et fournisseur d'identités (recommandés), chacun « Fait » ou « À faire » —, son nom, que « Renommer » change (le code, lui, est définitif), et les contacts de l'organisme : « Ajouter un contact », fonction, nom, courriel et téléphone facultatif, puis « Enregistrer les contacts » (dix au plus). La liste de préparation informe sans bloquer la mise en service. Le premier administrateur s'ouvre aussi en préparation.
- **Règles** — Suspendre n'efface rien. « Engager la clôture » et « Clôturer » demandent une confirmation : la clôture est définitive. Désactiver un module ne supprime aucune donnée : elles reviennent à l'identique s'il est réactivé. N'ajoutez une portée au-delà d'« openid » (nom, courriel) qu'avec la référence de l'approbation de l'organisme : seul l'identifiant est nécessaire pour retrouver le compte.
- **En cas de difficulté** — « Établissement suspendu : réactivez-le avant d'y ouvrir un compte d'administration. » Un module d'IA activé reste non offert tant qu'aucune autorisation d'IA n'est en vigueur.

### Écran « Catalogue des modules » — web, `/exploitation/modules`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Lister, en lecture seule, les modules que la version déployée sait offrir : version, dépendances, nature, permissions et état.
- **Règle** — Le catalogue est déclaré par le code déployé : il ne se modifie pas ici. Un module « Socle, toujours actif » ne se désactive pas ; les autres s'activent par établissement, depuis le registre des établissements.

### Écran « Notes de version » — web, `/exploitation/notes-de-version`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Rédiger la note d'une mise à jour, puis la publier avant son déploiement en production : publiée, elle paraît dans l'écran « Nouveautés » de tous les comptes à partir de sa date de publication.
- **Rédiger un brouillon** — « Numéro de version », « Titre », « Publication prévue le » et « Date d'effet en production » sont obligatoires; la publication précède la date d'effet. Chaque rubrique — nouveautés, modifications, impacts connus, actions attendues — a deux zones, une pour les utilisateurs et une pour les administrateurs : un élément par ligne. Puis « Enregistrer le brouillon ».
- **Modifier** — « Modifier » rouvre un brouillon dans le formulaire. Une note publiée ne se modifie plus : ce qui a été annoncé reste tel qu'annoncé.
- **Publier** — « Publier » fige la note. La publication est refusée le jour de la date d'effet ou après, et pour une note sans nouveauté ni modification. Une seule note par numéro de version.

### Écran « Travaux planifiés » — web, `/exploitation/travaux-planifies`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Annoncer une fenêtre de maintenance, par environnement, aux établissements qu'elle touche : l'avis part par courriel aux contacts déclarés à la fiche de chaque établissement, et la fenêtre paraît en bandeau dans l'application des personnes concernées, jusqu'à sa fin.
- **Annoncer des travaux** — Choisir l'« Environnement », le « Début » et la « Fin » en heure locale, puis la portée : « Toute la plateforme » ou des « Établissements choisis ». Le « Motif » dit ce qui sera indisponible et pourquoi; le motif en anglais est facultatif et sert l'interface anglaise. Puis « Annoncer et aviser les établissements ».
- **Préavis et plafond** — Le serveur refuse un avis trop tardif : 20 jours ouvrables avant des travaux en test et formation, 30 avant la production. « Correctif urgent » lève ce préavis. Une fenêtre « Exclure du calcul de disponibilité » s'annonce au moins 7 jours civils à l'avance, et les fenêtres exclues d'un environnement ne dépassent pas 4 heures par mois : au-delà, l'annonce est refusée et la saisie reste en place.
- **Suivre et annuler** — « Fenêtres annoncées » montre chaque fenêtre avec son état, sa portée, les avis remis ou non remis et les établissements sans contact, qui n'ont pas été avisés. « Annuler » demande une confirmation sous la fenêtre, puis envoie un avis d'annulation; une fenêtre commencée ne s'annule plus.
- **Exclusions du mois** — Choisir l'environnement et le mois, puis « Afficher » : les minutes que le rapport de disponibilité du mois exclut, fenêtre par fenêtre — seules les fenêtres annoncées à temps et non annulées.

### Écran « Jours fériés du contrat » — web, `/exploitation/jours-feries`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Tenir la liste des jours fériés du contrat : ces jours ne comptent ni dans les heures de soutien (délais de prise en charge et de résolution des demandes) ni dans le préavis de 20 ou 30 jours ouvrables des travaux planifiés. La liste vaut pour toute la plateforme et se prolonge sans redéploiement.
- **Jusqu'à quand la liste porte** — Le haut de l'écran dit le dernier jour inscrit. S'il tombe dans moins de six mois, l'écran presse de prolonger la liste : au-delà du dernier jour inscrit, les délais se comptent comme si aucun jour n'était férié.
- **Inscrire un jour férié** — Choisir le « Jour », saisir son « Nom » et, si on le souhaite, son nom en anglais, puis « Inscrire ». Seul un jour à venir s'inscrit : aujourd'hui et le passé sont refusés, parce que des délais ont déjà été comptés avec eux. Un jour déjà inscrit est refusé aussi.
- **Retirer un jour férié** — « Retirer » demande une confirmation sous la ligne. Seul un jour à venir se retire; un jour arrivé ou passé est marqué « Passé ». Pour changer le nom d'un jour, le retirer puis l'inscrire de nouveau.
- **Qui voit quoi** — L'exploitation seule lit et change la liste. Chaque inscription et chaque retrait sont inscrits au journal; les autres instances de l'application relisent la liste dans la minute.

### Écran « Incidents d'exploitation » — web, `/exploitation/incidents`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Lire, mois par mois, les incidents de la plateforme que la supervision a signalés : c'est la rubrique « incidents significatifs » du rapport d'exploitation.
- **D'où viennent les incidents** — Alertmanager envoie chaque alerte déclenchée puis résolue; Télésoin la consigne sans rien effacer. Une alerte répétée reste un seul incident.
- **Lire le mois** — Choisir le mois, puis « Afficher ». Le tableau donne le nombre d'incidents par gravité, ceux en cours, les délais dépassés et le plus long rétablissement.
- **Délais** — Seuls P1 et P2 ont un délai de rétablissement en heures d'horloge (3 h). Pour P3 et P4, aucun délai n'est calculé tant que les heures de soutien ne sont pas fixées.

### Écran « Tentatives sur compte inconnu » — web, `/exploitation/tentatives-sur-compte-inconnu`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Lire les tentatives de connexion sur un identifiant qu'aucun compte ne porte : la plateforme les consigne sans établissement, puisque l'identifiant n'appartient à personne.
- **Ce qui est conservé** — Jamais l'identifiant saisi : seulement son empreinte, calculée sous une clé propre à la base. Deux tentatives sur le même identifiant ont la même empreinte; la colonne « Tentatives sur cette empreinte » les compte dans la période, et « Répétée » signale cinq tentatives ou plus.
- **Choisir la période** — Choisir le premier et le dernier jour, puis « Afficher ». Sans choix, les trente derniers jours. La période ne dépasse pas 400 jours : le registre n'en garde pas davantage.
- **Parcourir** — Les tentatives les plus récentes d'abord, par pages; « Page suivante » et « Page précédente » les parcourent.
- **Traçabilité** — Chaque consultation de ce registre est inscrite au journal, refus compris.

### Écran « Journal de l’exploitation » — web, `/exploitation/journal`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Revoir ce que les comptes de l'exploitation ont fait sur les établissements : qui, quand, quel acte, sur quel établissement, accordé ou refusé. C'est la revue périodique des comptes privilégiés.
- **Ce qui n'y paraît jamais** — L'usager concerné par un acte : l'exploitation ne voit rien de ce qui se soigne. Chaque établissement voit, dans son propre journal, les actes de l'exploitation qui le visent.
- **Choisir la période et l'établissement** — Choisir le premier et le dernier jour, et au besoin un établissement, puis « Afficher ». Sans choix, les trente derniers jours de tous les établissements; 400 jours au plus.
- **Parcourir** — Les actes les plus récents d'abord, par pages; « Page suivante » et « Page précédente » les parcourent. « Refusé » signale un acte que la plateforme a refusé.
- **Traçabilité** — Chaque consultation de ce journal y est elle-même inscrite.

### Écran « Vue d’ensemble des établissements » — web, `/exploitation/vue-d-ensemble`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Voir d'un coup d'œil chaque établissement de la plateforme : l'état de son cycle de vie, ses licences au regard du plafond du contrat, ses modules actifs, ses comptes d'administration actifs et son dernier incident.
- **Lire une ligne** — « 18 / 20 » : licences utilisées sur le plafond du contrat; « En alerte » dès que le seuil du contrat est atteint; « Sans plafond » s'il n'y a pas de contrat ou pas de plafond. Les modules du socle, toujours actifs, ne sont pas listés. Le dernier incident est la plus récente demande de soutien d'incident ou de sécurité de l'établissement, « En cours » ou « Résolu ».
- **Filtrer** — Choisir un état, chercher dans le code ou le nom (sans égard aux accents), ne garder que les licences en alerte ou les établissements sans administrateur actif, puis « Afficher ». Les critères se cumulent.
- **Exporter** — « Exporter en CSV » enregistre les lignes retenues par les mêmes filtres, sous des en-têtes de colonnes stables, pour un tableur ou le rapport d'exploitation.
- **Ce qui n'y paraît pas** — Aucun usager, aucun nom de personne, aucun texte d'une demande de soutien. Aucun quota d'envoi ou de stockage n'est fixé par établissement : il n'y a donc pas de consommation de quota à montrer.
- **Traçabilité** — Chaque consultation et chaque export sont inscrits au journal.

### Écran « Billetterie du soutien » — web, `/exploitation/billetterie`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Traiter les demandes de soutien de tous les établissements et celles que la supervision ouvre pour une alerte P1 ou P2 : qualifier, prendre en charge, commenter, résoudre, fermer.
- **Lire la file** — Chaque demande montre son numéro de référence, son état, sa priorité et ses échéances de prise en charge et de résolution; une échéance dépassée est signalée en toutes lettres.
- **Qualifier et prendre en charge** — Choisir le niveau de priorité (Contrat 10.19.01), puis « Prendre en charge » : c'est le retour d'appel qui arrête le délai de réponse; le délai de résolution commence alors.
- **Commenter et résoudre** — Un commentaire public est lu par le demandeur; cocher « Note interne » pour une note qu'il ne lira pas. « Résoudre » exige la correction ou le contournement appliqué.
- **Délais** — Les cibles sont celles du Devis 14.1 et du Contrat 10.19.03, comptées en heures de soutien (8 h à 17 h, jours ouvrables, hors jours fériés) ou à l'horloge pour les urgences; une cible non fixée n'est pas calculée.

### Écran « Événements de sécurité (exploitation) » — web, `/exploitation/evenements-de-securite`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Détecter, qualifier et signaler les événements de sécurité, documenter les mesures et les preuves, puis produire le rapport post-événement.
- **Détecter et qualifier** — « Lancer la détection », puis « Qualifier » chaque détection : l'ouvrir en événement ou l'écarter, avec un motif obligatoire. Une détection n'est qu'une proposition.
- **Suivre un événement** — « Ouvrir un événement » (établissement concerné, intitulé, prise de connaissance), puis « Signaler à l'organisme », « Consigner une mesure », « Consigner une preuve », « Ajouter un complément » et « Produire le rapport ».
- **Règles** — La prise de connaissance fait courir le délai de signalement : laissée vide, c'est maintenant. Rien ne s'efface : chaque ajout est daté et signé.

### Écran « Cycles de vie » — web, `/cycles-de-vie`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Il définit les états d'une tâche et les actions qui la font avancer, propres à votre établissement. Chaque publication crée une version; une tâche déjà ouverte garde les règles de la version sous laquelle elle a été créée.
- **Lire la version en vigueur** — La carte « Version N en vigueur » liste chaque action sous la forme « Action : état de départ → état d'arrivée », avec la permission requise et, le cas échéant, « motif exigé ».
- **Composer la version suivante** — Dans « Composer la version suivante », « Ajouter un état » puis saisissez son code, son libellé et sa nature (À faire, En cours, Faite, Annulée) : la nature est ce que lisent la file et les compteurs. Cochez l'état initial. « Ajouter une transition » : code, action, état de départ, état d'arrivée, permission et, au besoin, « Motif exigé ».
- **Publier** — « Publier la version N » envoie la version entière au serveur, qui la vérifie. « Repartir de la version en vigueur » abandonne les modifications.
- **En cas de difficulté** — « Publication refusée : … » donne la raison, par exemple un état inatteignable, un état qui n'a aucune sortie sans clore la tâche, ou une permission qu'aucun module ne déclare. Corrigez la ligne en cause et publiez de nouveau.

### Écran « Nouveautés » — web, `/nouveautes`

- **Ouvert à** : Intervenant clinique, Inscription au suivi, Pilotage clinique, Gestion du parc, Extraction des données, Personnel de milieu de vie, Partenaire du réseau, Proche aidant, Personne suivie, Administration des comptes, Exploitation de la plateforme
- **À quoi sert l'écran** — Il dit quelle version de la plateforme est en service, ce que la prochaine mise à jour va changer pour vous, et ce qui a été livré.
- **Version en service** — La carte « Version en service » donne la version, le commit et la date de construction. « Inconnu : construite hors du dépôt git » signifie que la version a été construite sans historique : donnez alors la version et la date.
- **Notes de version** — La carte « Notes de version » présente chaque mise à jour annoncée, avec sa date d'effet : « À venir » tant qu'elle n'est pas déployée, « En vigueur » ensuite. Chaque note est publiée avant son déploiement et se lit par rubrique — nouveautés, modifications, impacts connus, actions attendues — avec le public visé : utilisateurs ou administrateurs. Lisez les actions attendues avant la date d'effet.
- **Notes de livraison** — La carte « Notes de livraison » liste les livraisons, la plus récente d'abord, avec leur commit et les exigences livrées.
- **En cas de difficulté** — « Les nouveautés sont indisponibles pour le moment » : réessayez plus tard; la version reste aussi indiquée dans l'application mobile, onglet Compte.

### Écran « Destruction des renseignements » — web, `/destructions`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — En lecture seule : les instructions de destruction données par votre organisme et les documents qui en font foi (Contrat 10.23.06). La destruction elle-même est exécutée par l'exploitation.
- **Lire une instruction** — La carte « Instructions de l'organisme » montre chaque instruction : sa portée (un usager ou tout l'établissement), qui l'a donnée, son échéance et sa situation. Une fois exécutée, « Journal d'effacement » déplie, table par table, les lignes effacées, l'empreinte SHA-256 et les tables conservées avec leur motif.
- **Télécharger le document** — « Télécharger le document (PDF) » produit le compte rendu (un usager) ou l'attestation (fin de contrat). Elle dit ce qui a été fait, et ce qui ne l'a pas été.
- **En cas de difficulté** — « Aucune instruction de destruction » : aucune instruction n'a été consignée pour votre établissement. Une demande de destruction se transmet à l'exploitation par les voies prévues au contrat.

### Écran « Destruction des renseignements (exploitation) » — web, `/exploitation/destructions`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Consigner l'instruction de destruction d'un organisme, l'exécuter, conserver le journal d'effacement 3 ans et produire l'attestation (annexe 10.23.06 C).
- **Consigner une instruction** — Dans « Consigner une instruction », choisissez l'établissement et la portée : un usager (son identifiant et le délai fixé par l'organisme) ou tout l'établissement, possible seulement s'il est clôturé. Indiquez qui l'a donnée pour l'organisme (nom et fonction) et la date de l'instruction, puis « Consigner l'instruction ».
- **Exécuter** — « Exécuter la destruction » ouvre une confirmation : la destruction est définitive. Le serveur efface en une seule transaction, recompte chaque table et annule tout s'il reste une ligne. « Le journal d'effacement est inscrit » confirme l'exécution.
- **Attestation** — « Télécharger l'attestation (PDF) » produit le document fidèle au journal; les champs de signature restent à remplir par la personne autorisée.
- **En cas de difficulté** — Une destruction de tout l'établissement est refusée tant qu'il n'est pas clôturé, et la clôture attend la remise du paquet de fin de contrat (écran Registre des établissements, « Fin de contrat »).

### Écran « Demandes de soutien » — web, `/demandes-de-soutien`

- **Ouvert à** : Intervenant clinique, Pilotage clinique, Administration des comptes
- **À quoi sert l'écran** — Demander de l'aide au soutien de la plateforme, obtenir un numéro de référence et suivre la demande jusqu'à sa fermeture.
- **Ouvrir une demande** — Choisir la catégorie et la gravité perçue, écrire un objet et décrire le problème, sans aucun renseignement de santé. Le numéro de référence (SOU-AAAA-NNNNNN) s'affiche aussitôt : le citer au téléphone.
- **Suivre** — La liste montre l'état, la priorité attribuée par le soutien et les échéances de prise en charge et de résolution. « Suivre » ouvre l'historique et permet d'ajouter un commentaire.
- **Rouvrir ou fermer** — Une demande résolue se ferme d'un clic quand le problème est réglé, ou se rouvre avec un motif s'il revient.

### Écran « Super-administration de l’établissement » — web, `/super-administration`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Réunir ce que l'administration règle pour tout l'établissement : les modules qui lui sont offerts, ses demandes de soutien en cours par priorité (P1 à P4) et ses comptes.
- **Activer ou désactiver un module** — Chaque module montre son état et ce qu'il requiert. « Désactiver » demande une confirmation : le module disparaît dès aujourd'hui pour tout le personnel, sans qu'aucune donnée soit supprimée, et revient à l'identique à sa réactivation. Un module socle est toujours actif.
- **Suivre les demandes de soutien** — Le nombre de demandes en cours s'affiche par priorité attribuée par le soutien de la plateforme, qui fait foi; une demande pas encore qualifiée est comptée « À qualifier ». « Ouvrir ou suivre une demande de soutien » mène à l'écran Demandes de soutien.
- **Comptes** — Le nombre de comptes actifs et verrouillés s'affiche; « Gérer les comptes » mène à l'écran Comptes de l'établissement.
- **En cas de difficulté** — Un refus « requis par » ou « requiert » nomme le module à désactiver ou à activer d'abord. Les réglages détaillés d'un module restent l'affaire de l'exploitation de la plateforme.

### Écran « Accès de soutien » — web, `/soutien`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Autoriser, refuser ou retirer l'accès que le soutien de la plateforme demande à votre établissement (Devis 16.7), et voir ce qu'il a lu. Rien n'est ouvert sans votre approbation; l'accès s'éteint de lui-même à son échéance, à l'heure de votre établissement.
- **Lire une demande** — Chaque demande indique qui la fait, son motif, la référence du billet de soutien, ce qu'elle permet de lire (paramètres en vigueur, journal d'utilisation sans l'usager concerné) et la durée demandée. Sa situation est « En attente », « En cours », « Refusé », « Révoqué » ou « Expiré ».
- **Approuver ou refuser** — Sous une demande « En attente », « Approuver » ouvre l'accès pour la durée demandée, ou pour moins si vous indiquez une « Durée accordée (heures) ». « Refuser » exige un motif. Votre identité vous est redemandée si votre dernière confirmation est ancienne.
- **Révoquer un accès en cours** — Sous un accès « En cours », indiquez un motif puis « Révoquer » : la lecture suivante du soutien est refusée. Tant qu'un accès est en cours, un bandeau le signale en haut de chaque page.
- **Voir ce qui a été lu** — « Voir les actes » liste chaque lecture faite sous l'accès, avec sa portée, son auteur et son heure. Les mêmes lectures figurent au journal des accès de votre établissement, marquées comme faites par la plateforme.
- **En cas de difficulté** — « Déjà décidée » : une autre personne de l'administration a répondu avant vous; actualisez. La durée maximale qu'on peut vous demander est le paramètre « soutienDureeMaximaleHeures » de l'écran Paramètres.

### Écran « Accès de soutien (exploitation) » — web, `/exploitation/soutien`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Demander à un établissement un accès de soutien motivé, borné dans le temps et limité à ce qu'il faut lire, puis lire sous cet accès une fois qu'il l'a approuvé (Devis 16.7). Aucun renseignement de santé n'est accessible par ce moyen.
- **Demander un accès** — Dans « Demander un accès », indiquez le code de l'établissement, le motif et la référence du billet de soutien, cochez ce qu'il faut lire (paramètres en vigueur, journal d'utilisation) et la durée en heures, au plus le plafond fixé par l'établissement, puis « Envoyer la demande ».
- **Suivre ses demandes** — « Demandes d'accès » montre chaque demande et sa situation. Rien n'est lisible tant qu'elle est « En attente »; l'échéance s'affiche à l'heure de l'établissement une fois l'accès approuvé.
- **Lire sous un accès en cours** — Sous un accès « En cours », « Lire les paramètres » ou « Lire le journal » affiche ce que la portée permet. Chaque lecture est vérifiée à l'instant même, rattachée à l'accès et versée au journal de l'établissement.
- **En cas de difficulté** — « Accès refusé » : l'accès a expiré, a été révoqué, ou ne couvre pas cette lecture; faites une nouvelle demande. Seule la personne qui a demandé l'accès peut l'utiliser.

### Écran « Lecture analytique (exploitation) » — web, `/exploitation/lecture-analytique`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Ouvrir et révoquer les comptes PostgreSQL de lecture des vues analytiques d'un établissement. Un compte ne lit que les vues pseudonymisées du schéma « analytique » de son établissement — jamais une table, jamais un autre établissement —, directement dans la base ou par le flux OData (Power BI, Excel).
- **Ouvrir un compte** — Choisissez l'établissement, nommez l'usage (par exemple « powerbi »), puis « Ouvrir le compte ». L'établissement doit d'abord avoir activé le paramètre « accesEnLectureAnalytique » du module « rapports ».
- **Remettre le mot de passe** — Le mot de passe s'affiche une seule fois, avec le nom du compte, le schéma et l'adresse du flux OData. Remettez-le par un canal sûr, puis « J'ai remis le mot de passe ». Il n'est conservé nulle part : perdu, on révoque le compte et on en ouvre un autre.
- **Révoquer** — « Révoquer » retire aussitôt la connexion et l'accès aux vues, même pour une session déjà ouverte. Le compte reste au registre, révoqué ; son nom ne se réattribue pas.
- **En cas de difficulté** — « Opération refusée » : l'accès en lecture n'est pas activé par l'établissement, ou un compte de ce nom existe déjà — nommez un autre usage. Chaque ouverture et chaque révocation sont versées au journal de l'établissement.

### Écran « Ma journée et tableau de coordination » — web, `/accueil`

- **Ouvert à** : Intervenants, coordination clinique
- **À quoi sert l'écran** — La page d'accueil s'ouvre sur ce qui est à faire aujourd'hui, selon votre rôle. L'intervenante y trouve « Ma journée » : ses interventions du jour, ses tâches, les documents à cosigner ou à approuver et ses brouillons à terminer. La coordination y trouve le « Tableau de coordination » : la charge de travail de l'équipe, les interventions par état, les anomalies de planification et la file des demandes. Les autres profils y trouvent la liste de leurs espaces.
- **Ma journée** — Les tuiles du haut donnent les nombres du jour et mènent à l'écran qui détaille. Chaque intervention est un lien vers l'espace de l'usager; son état et toute consigne de sécurité sont écrits en toutes lettres. « Nouvelle tâche » ouvre, sous l'en-tête, le formulaire « Ouvrir une tâche » (usager, « Ce qu'il faut faire », « Échéance »); « Annuler » le referme. La carte « À terminer » liste vos brouillons de notes et de formulaires, tous usagers confondus : chacun rouvre l'onglet « Notes et formulaires » de son usager, où il se reprend.
- **Tableau de coordination** — Choisissez l'« Équipe » et la « Période » (cette semaine ou ce mois-ci) : la charge, le décompte et les anomalies se relisent. Le tableau de charge donne, par intervenant, les heures planifiées, réalisées, l'écart et les heures directes, avec la ligne des non assignées. Les boutons du « Décompte par état » filtrent la liste des interventions de cet état; un second clic retire le filtre. « Régler » ouvre l'agenda pour assigner ou déplacer l'intervention.
- **En cas de difficulté** — Une carte qui ne peut être lue le dit à sa place, avec le motif, et offre « Réessayer »; les autres restent utilisables. Une carte que vos accès ne permettent pas n'est pas affichée. Un brouillon d'un usager que vous ne suivez plus n'apparaît pas dans « À terminer ».

### Écran « Facturation des usagers » — web, `/facturation-des-usagers`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Le relevé mensuel de votre établissement : usagers actifs, nouveaux et terminés, usagers facturables au court terme (item 12) et au long terme (item 11), montant du mois et cumul de l'année du contrat contre le volume du bordereau.
- **Choisir le mois** — Champ « Mois du relevé », puis « Afficher le relevé ». Un mois non clos est « Provisoire » : il change tant que des suivis s'ouvrent ou se ferment. Un mois clos est figé, et son empreinte est vérifiée à chaque lecture.
- **Lire le détail** — Le « Détail sous pseudonyme » liste chaque usager facturable une seule fois, au long terme s'il a eu les deux types dans le mois. Le pseudonyme est propre à l'établissement : l'exploitation de la plateforme ne le reçoit jamais.
- **Exporter** — « Exporter en CSV », « en PDF » ou « en JSON » enregistre le relevé et son détail; chaque export est journalisé.
- **En cas de difficulté** — « Relevé indisponible » : le contrat ou la grille de prix n'est pas encore saisi, ou le mois sort de la période du contrat. Adressez-vous au soutien de la plateforme.

### Écran « Facturation des usagers (exploitation) » — web, `/exploitation/facturation-des-usagers`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Les totaux du mois, établissement par établissement : situation, usagers facturables, montant net et consommation du volume du bordereau. L'exploitation ne voit jamais un usager, même sous pseudonyme.
- **Saisir la grille de prix** — « Ouvrir » un établissement, puis « Grille de prix du contrat » : choisissez le modèle de licence, ajoutez les années du contrat et saisissez les coûts unitaires annuels du bordereau signé. Chaque enregistrement crée une nouvelle version; les mois clos gardent la leur.
- **Clore le mois** — Un mois écoulé se clôt par « Clore le mois », puis « Clore et figer ». Le relevé est alors figé par une empreinte SHA-256 et ne se clôt qu'une fois.
- **Émettre un avoir** — Sur un mois clos, « Émettre un avoir » demande un montant et un motif. Les avoirs s'ajoutent sans jamais modifier le relevé, et leur total ne peut dépasser le montant du mois.
- **Exporter** — « Exporter en CSV », « en PDF » ou « en JSON » enregistre les totaux du relevé, sans détail d'usager.

### Dépannage : Comment me retrouver dans l'interface ?

La barre du haut porte ce qu'on cherche de partout : « Rechercher un usager » (nom, prénom et nom, date de naissance, NAM ou numéro de dossier; raccourci Ctrl+K, ou Commande+K sur Mac — les flèches choisissent, Entrée ouvre la fiche, Échap referme), vos « Tâches » et vos « Messages » avec leur nombre, la langue, et votre nom, qui ouvre le panneau du compte : profil, mode d'emploi de l'écran, nouveautés, thème et déconnexion. À gauche, le rail range les écrans par ce qu'on vient y faire — Ma journée (ou Coordination, ou Accueil), Demandes, Usagers, Agenda et tournées, Services rendus, Partenaires, Indicateurs — et, en bas, Administration. Chaque rubrique ouvre une page qui liste ses écrans; celle où vous êtes déplie ses écrans dans le rail, et le fil d'Ariane, au-dessus du titre, permet d'y remonter. N'y figurent que les écrans que votre établissement et vos accès vous offrent. Sur un écran de moins de 1024 pixels, le rail se replie derrière le bouton « Menu »; sur téléphone, « Rechercher » ouvre la recherche à la place de la page.

### Dépannage : Pourquoi un écran m'est-il refusé ?

Deux messages, deux causes. « Écran non accessible » : votre habilitation ne l'ouvre pas. « Fonction non offerte à votre établissement » : le module de cet écran n'est pas activé pour votre établissement. Dans les deux cas, adressez-vous à la personne qui gère les accès de votre établissement. Un écran absent de votre barre de navigation ne vous est pas caché par erreur, et son mode d'emploi n'est pas affiché non plus.

### Dépannage : Pourquoi me demande-t-on de confirmer mon identité ?

Certaines actions sont protégées : modifier un réglage ou un compte dans la console d'administration, exporter ou détruire des données. Si votre dernière preuve d'identité est trop ancienne, une boîte « Confirmez votre identité » s'ouvre : votre mot de passe, et le code de votre second facteur s'il est activé, ou un passage par le service d'identités de votre établissement. L'action est ensuite refaite pour vous — ou, après le service d'identités, à refaire.

### Dépannage : Pourquoi ma session s'est-elle fermée ?

Après une période sans activité fixée par votre établissement, la session se ferme : un poste partagé ne reste pas ouvert à qui passe. Une session ouverte par le service d'identités de l'établissement doit aussi y être revalidée périodiquement : l'écran de connexion vous y renvoie de lui-même, et si votre compte a été désactivé dans l'annuaire de l'établissement, l'accès est refusé.

## Rapports, volumétrie et évaluation (module `rapports`)

### Écran « Rapports » — web, `/rapports`

- **Ouvert à** : Pilotage clinique, Extraction des données
- **À quoi sert l'écran** — Des agrégations des mêmes faits que l'extraction d'évaluation : les chiffres ne peuvent pas diverger.
- **Indicateurs et rapports** — Cet écran est une vue de la page « Indicateurs et rapports » : la barre sous l'en-tête mène, chacune à son adresse, aux « Cibles de Santé Québec » (en tête : la rubrique « Indicateurs » du rail s'y ouvre), aux « Rapports », au « Constructeur », aux « Tableaux de bord », au « Dictionnaire » de données, à l'« Extraction » et à l'« Utilisation ». Seules les vues qui vous sont ouvertes y figurent; la vue courante est marquée.
- **Produire un rapport** — Choisissez la période (de 7 jours à 1 an), puis le rapport. « Exporter en CSV » enregistre le rapport tel qu'il est affiché, filtres et tri compris; « Que compte chaque colonne ? » explique chaque colonne.
- **Filtrer et trier** — « Ajouter le filtre » : une colonne, une comparaison (contient, égal, au moins, au plus — ces deux dernières sur les colonnes de nombres) et une valeur; les filtres se cumulent. Un clic sur le nom d'une colonne trie le tableau, un second clic inverse le sens.
- **Vues enregistrées** — « Enregistrer cette vue » garde le rapport, la période, les filtres et le tri sous un nom. Le pilotage peut la partager à l'une de ses équipes ou à l'établissement. Une vue ne garde aucun chiffre : l'ouvrir recalcule le rapport sous vos propres droits. Seule la personne qui l'a enregistrée la supprime.
- **Voir le détail** — Sur les rapports qui l'offrent (délais des demandes, usagers en attente d'un premier service), « Détail » d'une ligne liste les demandes qu'elle compte, avec l'usager, l'équipe et le délai ou l'attente, et ouvre chaque demande. La liste ne montre que les demandes que vous verriez dans la file des demandes, et sa consultation est inscrite au journal.
- **Cibles de Santé Québec** — L'onglet « Cibles de Santé Québec », en tête des indicateurs (adresse « /rapports/cibles »), suit à la date choisie les usagers en attente d'un premier service et la durée de l'attente (en cours, et écoulée jusqu'au premier service sur les 30 derniers jours) : une carte par indicateur donne la mesure, la cible de l'établissement, l'écart dit en mots (« 3 usager(s) au-dessus de la cible », « 10 jour(s) sous la cible », « Exactement à la cible », ou pourquoi il n'y en a pas) et le statut écrit (« Cible atteinte », « Cible non atteinte », « Sans mesure sur la période », « À fixer par l'établissement ») — la couleur du bord ne fait que le redoubler. L'attente commence à la réception de la demande et finit à sa première intervention, ou à sa clôture sans service. Aucune cible n'est livrée : le pilotage déclare chacune (indicateur, statistique, portée, valeur, période de validité, source); une nouvelle version l'emporte sur les jours qu'elle couvre et la précédente reste à l'historique. La ventilation par programme-service, service et priorité, et le détail par usager, sont aux rapports « Usagers en attente d'un premier service » et « Durée de l'attente d'un premier service » (« Ouvrir les rapports »).
- **En cas de difficulté** — « Aucune donnée sur cette période » n'est pas un résultat nul : c'est l'absence de résultat. « Aucune ligne ne correspond aux filtres » : retirez un filtre.

### Écran « Dictionnaire de données » — web, `/dictionnaire-de-donnees`

- **Ouvert à** : Pilotage clinique, Extraction des données, Administration des comptes
- **À quoi sert l'écran** — Décrire chaque table et chaque colonne des données de l'établissement : son type, si elle est obligatoire et ce qu'elle signifie. C'est le même dictionnaire que celui remis dans l'export complet des données.
- **Indicateurs et rapports** — Cet écran est une vue de la page « Indicateurs et rapports » : la barre sous l'en-tête mène, chacune à son adresse, aux « Cibles de Santé Québec » (en tête : la rubrique « Indicateurs » du rail s'y ouvre), aux « Rapports », au « Constructeur », aux « Tableaux de bord », au « Dictionnaire » de données, à l'« Extraction » et à l'« Utilisation ». Seules les vues qui vous sont ouvertes y figurent; la vue courante est marquée.
- **Chercher** — Tapez un nom de table, de colonne ou un mot de leur signification : seules les tables qui correspondent restent affichées. Ouvrez une table pour lire ses colonnes.
- **Télécharger** — « Télécharger le dictionnaire (CSV) » enregistre une ligne par colonne, pour un tableur ou un outil d'analyse de l'établissement.
- **Règle** — Le dictionnaire ne contient aucune donnée : seulement des noms et des significations. « Ce que l'export laisse » dit quelles tables ou colonnes ne sortent pas, et pourquoi.

### Écran « Constructeur de rapports » — web, `/constructeur-de-rapports`

- **Ouvert à** : Pilotage clinique, Extraction des données
- **À quoi sert l'écran** — Composer vous-même un rapport sur les vues analytiques de l'établissement — demandes, occurrences planifiées, services rendus, plans d'intervention, évaluations, notes, orientations, mandats des partenaires, heures autorisées —, l'afficher, l'exporter en CSV ou l'enregistrer. Les usagers y sont pseudonymisés : aucun nom, aucun NAM, aucun texte clinique. Les vues et leurs colonnes sont celles du dictionnaire de données.
- **Indicateurs et rapports** — Cet écran est une vue de la page « Indicateurs et rapports » : la barre sous l'en-tête mène, chacune à son adresse, aux « Cibles de Santé Québec » (en tête : la rubrique « Indicateurs » du rail s'y ouvre), aux « Rapports », au « Constructeur », aux « Tableaux de bord », au « Dictionnaire » de données, à l'« Extraction » et à l'« Utilisation ». Seules les vues qui vous sont ouvertes y figurent; la vue courante est marquée.
- **Composer** — Choisissez une « Vue analytique », cochez les colonnes à montrer, puis « Ajouter un filtre » au besoin : colonne, comparaison (contient, égal à, au moins, au plus) et valeur — un jour AAAA-MM-JJ pour une date, « vrai » ou « faux » pour une case. Cochez « Compter les lignes par combinaison des colonnes choisies » pour obtenir un tableau de comptes.
- **Afficher et exporter** — « Afficher le rapport » montre les 500 premières lignes ; « Exporter en CSV » en télécharge jusqu'à 50 000, ouvrables dans Excel.
- **Enregistrer** — Nommez le rapport, puis « Enregistrer comme nouveau rapport ». Avec le droit de partage, il peut être montré à tout l'établissement. Un rapport ne garde que sa définition : l'ouvrir le recalcule avec les données du jour, sous vos droits. Seul son auteur le met à jour ou le supprime.
- **En cas de difficulté** — « Constructeur non activé » : l'administration de l'établissement l'active par le paramètre « constructeurDeRapports » du module « rapports ». « Opération refusée » : le message dit quelle colonne, comparaison ou valeur corriger, ou que le nom est déjà pris.

### Écran « Tableaux de bord analytiques » — web, `/tableaux-de-bord`

- **Ouvert à** : Pilotage clinique, Extraction des données
- **À quoi sert l'écran** — Composer vous-même des tableaux de bord graphiques sur les vues analytiques de l'établissement — demandes, occurrences planifiées, services rendus, plans d'intervention, évaluations, notes, orientations, mandats des partenaires, heures autorisées —, les enregistrer, les partager et les rafraîchir. Les usagers y sont pseudonymisés; les vues et leurs colonnes sont celles du dictionnaire de données, comme au constructeur de rapports.
- **Indicateurs et rapports** — Cet écran est une vue de la page « Indicateurs et rapports » : la barre sous l'en-tête mène, chacune à son adresse, aux « Cibles de Santé Québec » (en tête : la rubrique « Indicateurs » du rail s'y ouvre), aux « Rapports », au « Constructeur », aux « Tableaux de bord », au « Dictionnaire » de données, à l'« Extraction » et à l'« Utilisation ». Seules les vues qui vous sont ouvertes y figurent; la vue courante est marquée.
- **Composer une tuile** — Choisissez une « Vue analytique », puis le « Type de graphique » : barres, lignes (une courbe suit une colonne datée ou numérique), anneau (les parts d'un tout : nombre de lignes ou somme) ou indicateur (une seule valeur). Choisissez la « Mesure » — nombre de lignes, somme, moyenne, minimum ou maximum d'une colonne numérique — et, sauf pour un indicateur, la colonne par laquelle « Regrouper par »; une colonne datée se découpe par jour, mois ou année. Donnez un « Titre de la tuile » : il nomme aussi le graphique pour les lecteurs d'écran.
- **Aperçu et tableau** — « Afficher l'aperçu » lit la vue et dessine le graphique; « Ajouter au tableau » l'ajoute comme tuile (douze au plus). Sous chaque graphique, « Tableau des données » ouvre les mêmes valeurs en tableau, au clavier comme à la souris. Un anneau montre ses cinq plus grandes parts et réunit les autres en « Autres »; des barres s'arrêtent à 50 groupes et le disent.
- **Enregistrer, partager, rafraîchir** — Nommez le tableau, puis « Enregistrer comme nouveau tableau ». Avec le droit de partage, il peut être montré à tout l'établissement. Un tableau ne garde que ses définitions : « Ouvrir » le relit avec les données du jour, sous vos droits, et « Rafraîchir le tableau » relit chaque tuile. Seul son auteur le met à jour ou le supprime.
- **En cas de difficulté** — « Tableaux de bord non activés » : l'administration de l'établissement active le constructeur par le paramètre « constructeurDeRapports » du module « rapports ». « Graphique indisponible » : le message dit quoi changer — une colonne non datée, un anneau aux trop nombreux groupes, une tuile dont la colonne a quitté le dictionnaire. Pour un outil de BI de l'établissement (Metabase, Power BI…), l'exploitation ouvre un compte de lecture analytique.

### Écran « Extraction des données d'évaluation » — web, `/extraction`

- **Ouvert à** : Pilotage clinique, Extraction des données
- **À quoi sert l'écran** — Télécharger les jeux de données d'évaluation, en format ouvert, colonnes documentées, identifiants pseudonymisés de façon stable d'une extraction à l'autre.
- **Indicateurs et rapports** — Cet écran est une vue de la page « Indicateurs et rapports » : la barre sous l'en-tête mène, chacune à son adresse, aux « Cibles de Santé Québec » (en tête : la rubrique « Indicateurs » du rail s'y ouvre), aux « Rapports », au « Constructeur », aux « Tableaux de bord », au « Dictionnaire » de données, à l'« Extraction » et à l'« Utilisation ». Seules les vues qui vous sont ouvertes y figurent; la vue courante est marquée.
- **Extraire** — « Début » et « Fin » de la période, le format de chaque jeu — CSV, classeur, JSON ou PDF —, puis « Extraire ».
- **Règle** — La période doit être renseignée, ordonnée, et ne pas dépasser quinze mois.

## Référentiels (listes de valeurs de l'établissement) (module `referentiel`)

### Écran « Référentiels » — web, `/referentiels`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Administrer les listes de valeurs proposées dans les écrans de l'établissement. Choisissez une liste à gauche : le nombre de valeurs actives y est indiqué.
- **Ajouter ou modifier** — « Ajouter une valeur » : libellé français (obligatoire), libellé anglais (facultatif), code, et au besoin un code externe. « Modifier », « Monter » et « Descendre » ajustent une valeur existante et son ordre. Certaines listes portent des cases que la plateforme lit à la place du code : dans « Catégories de consigne de sécurité », cochez « exigeDeuxIntervenants » pour qu'une consigne de cette catégorie fasse contrôler, à l'assignation d'une intervention planifiée, qu'aucun intervenant n'y aille seul (cochée par défaut sur « Intervention à deux » seulement).
- **Échanger avec un tableur** — « Exporter (CSV) » télécharge les valeurs du type affiché : code, libellés, actif (oui ou non), parent, code externe et attributs. Corrigez le fichier, puis « Importer un fichier CSV… » : l'écran montre d'abord un aperçu, ligne par ligne (créée, modifiée, inchangée, refusée et pourquoi). Une seule ligne refusée et rien n'est enregistré; sans refus, « Appliquer l'import » enregistre tout. Une valeur absente du fichier reste en place, et « actif » à « non » la désactive : l'import ne supprime jamais.
- **Règles** — Une valeur ne se supprime pas : désactivée, elle n'est plus proposée, et les données qui la portent restent lisibles. « Réactiver » la propose de nouveau. Le code — majuscules, chiffres, tiret ou soulignement — ne changera plus : il sert aux imports, exports et correspondances. Les valeurs désactivées restent affichées; quand elles s'accumulent, « Masquer les valeurs désactivées » les retire de la liste, et « Monter » ou « Descendre » passent alors par-dessus.
- **En cas de difficulté** — « Aucun référentiel pour vos modules » : aucun module actif de l'établissement ne déclare de liste de valeurs.

### Écran « Dictionnaire des interventions et des services » — web, `/dictionnaire-des-interventions`

- **Ouvert à** : Pilotage clinique, Extraction des données, Administration des comptes
- **À quoi sert l'écran** — Documenter chaque type d'intervention et chaque service offert : ce qu'il recouvre, dans quelle unité on le compte, sa durée normée s'il y en a une, depuis quand la définition vaut, et ses codes dans les nomenclatures de l'établissement (I-CLSC, nomenclature locale…).
- **Définir** — Choisissez une valeur, puis « Définir » : définition (obligatoire), unité de mesure, durée normée en minutes, valide du et au. Le code, le libellé et l'activation restent à l'écran des référentiels.
- **Correspondances** — « Ajouter la correspondance » : la nomenclature, le code, un libellé facultatif et la date de début. Une nomenclature n'a qu'un code à la fois pour une valeur : « Fermer » met fin à l'ancien, puis ajoutez le nouveau. Une correspondance fermée reste lisible pour le passé. Un code saisi par erreur, qui n'a pas encore valu un jour passé, se retire : « Retirer » le marque « retirée, saisie par erreur », il ne vaut aucun jour, ne sort plus au CSV, et le bon code s'ajoute aussitôt.
- **Télécharger** — « Télécharger le dictionnaire (CSV) » enregistre une ligne par correspondance, pour rapprocher les rapports des nomenclatures de l'établissement.
- **Règle** — Seule l'administration de l'établissement modifie le dictionnaire, et chaque modification est inscrite au journal. Aucune unité, durée ni code n'est fourni d'office : ils viennent de l'établissement.

## Identité et accès (module `identite`)

### Écran « Comptes de l'établissement » — web, `/administration`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Ouvrir, fermer et dépanner les comptes de votre établissement, et de lui seul. Ce rôle ne donne accès à aucune donnée de santé.
- **Ouvrir un compte** — « Identifiant de connexion », « Nom affiché », « Mot de passe initial » (12 caractères au moins) et au moins une habilitation, puis « Ouvrir le compte ». Dès trois lettres du « Nom affiché », les comptes déjà ouverts ou fermés à un nom semblable sont proposés, et un nom déjà porté est signalé : vérifiez qu'il s'agit d'une autre personne, ou rouvrez son compte plutôt que d'en ouvrir un second. Le mot de passe initial est connu de deux personnes : la plateforme exige qu'il soit changé à la première connexion. Le compte d'un usager ne s'ouvre pas ici : il s'ouvre par une invitation à usage unique, depuis son dossier, qui le rattache à sa fiche.
- **Dépanner** — « Fermer » et « Rouvrir » un compte. « Réinitialiser… » attribue un mot de passe provisoire que la personne devra changer à sa prochaine connexion. « Vérifier l'identité… » compare ses réponses aux questions de récupération ; la vérification est consignée au journal. « Désarmer le second facteur » le retire.
- **En cas de difficulté** — « Les réponses ne concordent pas » : n'ouvrez pas l'accès sur cette base. Une personne qui n'a pas rédigé de questions de récupération doit être identifiée autrement.
- **Second facteur imposé** — Le second facteur est obligatoire pour les comptes d'administration et pour les accès locaux autorisés. À sa connexion, un tel compte sans second facteur est conduit à « Activez votre second facteur » et ne peut rien faire d'autre avant de l'avoir activé. « Désarmer le second facteur » sert au téléphone perdu : la personne devra en activer un nouveau à sa connexion suivante.

### Écran « Rôles » — web, `/roles`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Composer des rôles à partir des permissions des modules, les attribuer aux comptes, séparer les tâches entre permissions et exporter la matrice des rôles.
- **Composer et attribuer** — « Créer un rôle » : libellé, code (majuscules, chiffres ou soulignement) et permissions par module, puis « Enregistrer ». « Attribuer » demande l'identifiant du compte ; « Retirer » enlève le rôle à un titulaire ; « Désactiver » et « Réactiver » le mettent hors d'usage ou l'y remettent.
- **Historique** — « Historique » liste les versions publiées du rôle, de la plus récente à la plus ancienne — libellé, permissions, portée, activation — avec qui l'a signée et quand, puis ses attributions et retraits. Chaque modification publie une nouvelle version ; aucune ne se modifie ni ne s'efface. Les rôles de départ sont signés « plateforme ».
- **Séparation des tâches** — Sous « Séparation des tâches », choisissez une « Première permission », une « Seconde permission » et un « Motif », puis « Déclarer l'incompatibilité » : aucun rôle ne pourra plus réunir ces deux permissions, et aucune attribution ne pourra les faire cumuler à une même personne, rôles de départ et rôles désactivés compris. Un refus nomme les deux permissions et cite le motif. Une paire qu'un rôle réunit déjà est refusée : retirez d'abord l'une des deux de ce rôle. « Lever » remet la paire en usage; la règle levée reste inscrite. Aucune règle n'est livrée : l'établissement déclare les siennes.
- **Matrice des rôles** — « Exporter la matrice des rôles (CSV) » télécharge une ligne par permission et une colonne par rôle — X quand le rôle l'accorde, rôles désactivés signalés —, et pour chaque permission celles qui lui sont déclarées incompatibles. L'export est inscrit au journal.
- **Règle** — Les rôles de départ reprennent les accès d'origine : « Renommer » change leur libellé pour votre établissement, mais leurs permissions ne se modifient pas — composez un rôle personnalisé pour un besoin particulier.

### Écran « Règles de consignation » — web, `/regles-de-consignation`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Décider quels champs d'exercice peuvent consigner chaque type de note, chaque formulaire clinique, chaque type de plan d'intervention et chaque paramètre mesuré, si leur correction exige un motif, et quels champs d'exercice l'établissement reconnaît à chaque compte. Le serveur le vérifie à chaque consignation, rectification, addenda et correction de fiche, à l'ouverture et à chaque révision d'un plan, et à chaque mesure qu'un intervenant saisit pour un usager. Aucune règle n'est semée : sans règle, la permission seule décide.
- **Définir une règle** — « Type d'information » : « Type de note », « Formulaire clinique », « Type de plan d'intervention » ou « Paramètre mesuré ». Choisissez ensuite la valeur dans la liste : seules celles du catalogue de l'établissement s'y trouvent (un formulaire doit être publié pour l'intervenant). Si le serveur refuse — formulaire retiré entre-temps, par exemple —, la raison s'affiche sous le formulaire, qui garde la saisie. Cochez les « Champs d'exercice autorisés » — aucun coché : tous les champs, la permission de consigner suffit. « Toute correction exige un motif » : coché par défaut. Puis « Enregistrer la règle ». Redéfinir une règle ajoute une définition plus récente, qui fait foi; les précédentes restent au registre.
- **Champs d'exercice d'un compte** — « Identifiant du compte », puis « Afficher » : les champs reconnus et leur registre. « Reconnaître ce champ » en ajoute un; « Retirer » l'ôte. Chaque geste est inscrit au registre avec qui l'a fait et quand, et versé au journal.
- **Règle** — Sans règle définie, un type reste ouvert à toute personne qui a la permission de consigner, et sa correction exige un motif. Les champs d'exercice sont les valeurs du référentiel « profession » : complétez-le à l'écran des référentiels. La profession que la personne déclare à son profil ne donne aucun droit.
- **En cas de difficulté** — « Compte introuvable dans cet établissement » : vérifiez l'identifiant de connexion. « Aucune valeur … dans « profession » » : la valeur a été retirée du référentiel; rechargez l'écran.

### Écran « Mon compte » — mobile, onglet `compte`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant, Personne suivie
- **Qui je suis** — Votre photo, votre nom et votre établissement. « Modifier mon nom et mon métier » change ce que votre équipe voit.
- **Qui a accès à mes données** — La liste des personnes que vous avez autorisées. « Retirer cet accès » vous demande pourquoi, puis le retire ; un accès retiré reste affiché avec sa date.
- **Mot de passe** — « Si j'oublie mon mot de passe » : rédigez vos questions de récupération. « Changer mon mot de passe » le remplace.
- **Mes consentements** — Pour la personne suivie, dans son propre dossier : « Mes consentements » montre chaque usage de vos renseignements et votre position, datée. « J'accepte », « Je refuse » ou « Je retire mon accord » s'inscrit tout de suite à votre dossier, avec sa date ; l'historique reste affiché. Il faut le réseau : rien n'est gardé sur le téléphone pour partir plus tard.
- **Mode d'emploi** — Le mode d'emploi de l'application s'ouvre depuis cet onglet.
- **Fermer la session** — « Me déconnecter ». Les mesures prises sans réseau restent conservées sur l'appareil et partiront à votre prochaine ouverture.

### Parcours : Ouvrir et fermer les accès

- **Pour** : Administration des comptes
- **Créer un compte** — L'établissement est le vôtre, il ne se choisit pas. Le mot de passe initial est provisoire : la personne devra le changer à sa première connexion.
- **Désactiver plutôt que supprimer** — Un compte supprimé rendrait illisible le journal d'utilisation, qui désigne ses actes. Il se désactive, et ses actes restent attribuables.

### Parcours : Se connecter par le service d'identités de l'établissement

- **Pour** : Personnel de l'établissement
- **Connexion institutionnelle** — À l'écran de connexion, « Se connecter avec » suivi du nom du service de votre établissement vous conduit chez lui : vous y saisissez le mot de passe de votre établissement, jamais ici. Vous revenez connecté.
- **Compte local autorisé** — Si votre établissement exige la connexion institutionnelle, le mot de passe de la plateforme est refusé au personnel, sauf aux comptes autorisés par l'exploitation (accès d'urgence, exploitation). Le message vous indique alors le bouton à utiliser.

## Conservation, gel et épuration des données (module `conservation`)

### Écran « Conservation et épuration » — web, `/conservation`

- **Ouvert à** : Administration des comptes
- **À quoi sert l'écran** — Appliquer le calendrier de conservation approuvé par votre organisme (Devis 16.19) : combien de temps chaque catégorie de données est conservée, les gels qui suspendent toute épuration, et les épurations qui détruisent ce qui est échu, après approbation, avec leur rapport d'exécution.
- **Fixer une durée de conservation** — Dans « Calendrier de conservation », « Nouvelle version » sous la catégorie : choisissez « À fixer », une durée en mois ou « Conservation permanente », le point de départ (inscription, dernière activité, fin du dernier épisode, ou date de l'entrée pour le journal), la date d'entrée en vigueur et la référence de l'approbation du calendrier, puis « Consigner la version ». Les versions précédentes restent lisibles sous « Versions de… ». Tant qu'une durée est à fixer, rien n'est détruit. Le journal d'utilisation se conserve au moins 12 mois.
- **Épurer les pièces jointes d'une catégorie documentaire** — Pour conserver un type de document moins longtemps que le dossier, créez, à l'écran Référentiels, une catégorie de conservation dont l'objet conservé est « PIECES_JOINTES » et dont l'attribut « Code de la catégorie de pièce jointe visée » reprend le code d'une catégorie de pièce jointe (par exemple PHOTO_CLINIQUE). Fixez ensuite sa durée ici, à partir du « Dépôt de la pièce jointe ». À l'échéance, seules les pièces de cette catégorie déposées avant le seuil sont proposées, usager par usager; à l'approbation, elles sont effacées avec leurs retraits et leurs partages aux partenaires, et le reste du dossier demeure. Un gel sur l'usager ou sur la catégorie les retient.
- **Archiver un dossier à l'échéance** — Sous la catégorie du dossier de l'usager, « Nouvelle version », choisissez « À l'échéance : Archiver (conservation semi-active) ». À l'échéance, le dossier est proposé à l'archivage plutôt qu'à la destruction. À l'approbation par une autre personne, il est scellé dans un paquet d'archive (l'export du dossier), chiffré pour la clé du destinataire si elle est enregistrée, déposé avec son empreinte SHA-256, puis mis en lecture seule : toute écriture à son dossier est refusée, et il quitte la liste du registre (case « Dossiers archivés seulement » pour le retrouver). Un dossier ne s'archive qu'une fois; un gel retient son archivage.
- **Relire un dossier archivé** — La section « Dossiers archivés » liste chaque dossier archivé, son paquet, son format, sa taille et son empreinte. « Télécharger le paquet » le remet tel qu'il a été scellé, après en avoir revérifié l'empreinte; chaque relecture est inscrite au journal, l'usager nommé. Le versement réel à BAnQ se fait hors de la plateforme : téléchargez le paquet et versez-le selon la procédure de votre organisme.
- **Poser ou lever un gel** — Dans « Gels », « Poser un gel » : visez un usager (son identifiant, tel qu'à sa fiche) ou une catégorie, indiquez le motif et l'autorité qui l'ordonne, puis « Poser le gel ». Tant qu'il est actif, rien de ce qu'il vise n'est épuré, et le journal d'utilisation ne l'est pas non plus. « Lever » le retire, avec son propre motif et son autorité; le gel levé reste à l'historique.
- **Proposer, approuver ou refuser une épuration** — L'ordonnanceur propose chaque jour ce qui est échu et n'est pas gelé; « Proposer une épuration » le fait sur-le-champ. « Voir le détail » liste chaque élément, son échéance et la règle qui le fonde. Une autre personne que celle qui a proposé coche « Je comprends que cette destruction est irréversible » puis « Approuver et détruire », ou indique un motif et « Refuser l'épuration ». Un dossier à archiver n'est pas détruit : il est scellé, puis mis en lecture seule.
- **Lire le rapport d'exécution** — Après l'approbation, « Rapport d'exécution » dit, élément par élément, ce qui a été détruit (avec l'instruction de destruction, visible aussi à l'écran Destruction des renseignements), épargné — gelé ou plus échu au moment d'agir — ou en échec. Pour des pièces jointes, « Éléments effacés » nomme chaque pièce effacée par son identifiant. Un dossier archivé est dit « Archivé », avec l'usager, son paquet et son empreinte SHA-256. Le rapport est conservé.
- **En cas de difficulté** — « Rien n'est échu » : aucune donnée n'a dépassé sa durée, ou les durées sont à fixer. « Une proposition attend déjà » : décidez d'abord celle qui attend. « Celui qui propose ne l'approuve pas » : demandez à une autre personne de l'administration. « Le dossier de cet usager est archivé » : il est en lecture seule; relisez-le par son paquet.

## Modèles de paramétrage (module `modele`)

### Écran « Modèles de paramétrage » — web, `/exploitation/modeles-de-parametrage`

- **Ouvert à** : Exploitation de la plateforme
- **À quoi sert l'écran** — Capturer le paramétrage d'un établissement pilote — listes de valeurs, rôles, paramètres, formulaires publiés, cycles de vie configurés — et l'appliquer à d'autres établissements.
- **Capturer** — « Code » (minuscules, chiffres et tirets), « Libellé » et « Depuis l'établissement », puis « Capturer ».
- **Appliquer** — « Appliquer à » un établissement, puis « Appliquer ». Une application ajoute ce qui manque et ne défait rien, sauf si « Aligner ce qui existe déjà sur le modèle » est coché. Le rapport d'application détaille chaque élément, son issue et le motif d'un refus.
- **Formulaires et cycles de vie** — Un formulaire arrive en brouillon : sa publication reste au pilotage clinique de l'établissement, qui confirme aussi son propre droit d'usage d'un instrument sous licence. Un cycle de vie est publié, après validation, si l'établissement suit encore le cycle par défaut ; s'il a configuré le sien, il le garde, sauf alignement.

## Contenu éducatif (module `education`)

### Écran « Mes fiches » — mobile, onglet `fiches`

- **Ouvert à** : Personnel de milieu de vie, Proche aidant, Personne suivie
- **Où les trouver** — Dans l'onglet « Fiches » (Mes fiches et questionnaires), section « Fiches d'information »; le nombre de fiches à lire est écrit sur le choix de la section.
- **À lire ou toutes** — La liste s'ouvre sur « À lire » tant qu'une fiche attend votre lecture; « Toutes » montre aussi celles que vous avez déjà lues.
- **À quoi sert l'onglet** — Les fiches d'information que votre équipe vous a remises, nouvelles ou déjà lues.
- **Lire une fiche** — « Lire », puis « J'ai lu cette fiche » : l'indiquer évite qu'on vous la réexplique au téléphone. « Revenir » ramène à la liste.
- **En cas de difficulté** — Les fiches ne sont pas disponibles hors connexion : elles reviennent avec le réseau. « Votre équipe ne vous a pas encore remis de fiche » : il n'y a rien à lire pour l'instant.

## Application mobile de l'intervenant : tournée hors ligne et synchronisation (module `terrain`)

### Écran « Ma journée » — mobile, onglet `journee`

- **Ouvert à** : Intervenant clinique
- **À quoi sert l'écran** — C'est l'écran d'ouverture sur le téléphone : la prochaine visite avec son adresse et ses consignes de sécurité, le compte de vos visites, de vos tâches, des documents à signer et des messages non lus, puis ce qui a changé à votre tournée depuis ce matin.
- **Partir vers la prochaine visite** — La carte « Prochaine visite » montre la visite en cours ou la suivante, jamais une visite annulée. Lisez la consigne avant d'entrer, puis « Ouvrir la tournée » pour la fiche, la note et la confirmation du service.
- **Ce qui a changé depuis ce matin** — Le premier téléchargement du jour sert de repère : une visite ajoutée, retirée, déplacée (avec l'heure d'avant) ou annulée depuis s'affiche ici, dans l'ordre de l'horaire. Le repère est gardé chiffré sur l'appareil et s'efface avec la tournée.
- **Les compteurs mènent à l'écran** — Touchez « Visites » pour la tournée, « Tâches » pour vos tâches, « À signer » pour les documents qui attendent votre cosignature ou votre approbation. Lisez le document, cochez « J'ai lu le document en entier », choisissez de signer ou de refuser (motif exigé, transmis à l'auteur), puis entrez votre mot de passe : chaque signature le redemande, et elle exige le réseau. Un document qui exige votre signature personnelle se signe sur le poste.
- **Sans réseau** — La prochaine visite, le compte des visites et les changements viennent de la tournée gardée sur l'appareil, et l'écran le dit. Les tâches, les documents à signer et les messages exigent le serveur : chacun dit qu'il n'a pas pu être lu, sans masquer les autres.

### Écran « Ma tournée » — mobile, onglet `tournee`

- **Ouvert à** : Intervenant clinique
- **Télécharger la tournée avant de partir** — Ouvrez « Ma tournée » pendant que le téléphone a du réseau : l'application télécharge vos visites du jour (et des jours suivants si l'établissement l'a réglé), et pour chaque personne visitée son nom, l'adresse du lieu de prestation, les consignes de sécurité en vigueur et le plan en vigueur résumé. Rien d'autre de son dossier n'est emporté.
- **Lire la fiche d'intervention** — Touchez une visite pour ouvrir sa fiche. Les consignes de sécurité sont en tête, écrites en toutes lettres : lisez-les avant d'entrer. Une visite annulée reste à l'horaire, marquée comme telle, sans fiche.
- **Pendant la visite** — La visite s'ouvre par-dessus la tournée; « ‹ Ma tournée » y ramène. Touchez « Je suis sur place » en arrivant : l'heure devient le début proposé du service, corrigeable avant la confirmation. Cochez au fil de la visite les interventions prévues au plan; elles restent cochées jusqu'à l'effacement de la tournée, et « Ajouter les interventions cochées à la note » les reprend dans votre note.
- **Saisir sans réseau** — Confirmez le service rendu (statut, période ou motif) et rédigez votre note d'intervention, même sans réseau. Chaque saisie s'inscrit dans la file de l'appareil avec son état : en attente, envoyée, en conflit ou refusée.
- **Synchroniser** — Les saisies partent d'elles-mêmes quand l'écran est ouvert et que le réseau revient, ou par « Synchroniser maintenant ». Si quelqu'un a confirmé la visite avant vous, votre saisie n'écrase rien : elle est conservée et une tâche de réconciliation est ouverte pour l'équipe, qui l'appliquera ou l'écartera avec un motif. Une saisie refusée dit pourquoi.
- **Le témoin des envois** — En haut de chaque écran, une ligne dit l'état des envois : « tout est envoyé », « 2 saisies en attente », « hors ligne », « 1 à trancher ». Touchez-la pour ouvrir « Envois et hors ligne » : ce qui attend sur l'appareil (« Réessayer maintenant » n'est qu'un raccourci, l'envoi repart de lui-même), ce qui est à trancher quand le bureau a modifié la même visite pendant votre saisie (lisez les deux versions, puis « Garder la mienne » ou écartez la vôtre avec un motif; rien n'est écrasé sans décision), et ce que l'appareil garde, jusqu'à quand.
- **Ce qui reste sur le téléphone** — La tournée s'efface d'elle-même à l'échéance fixée par l'établissement, même sans réseau, et tout s'efface à la déconnexion. Une saisie quitte l'appareil dès que le serveur en accuse réception. Sans trousseau sécurisé sur l'appareil, rien n'est écrit sur le téléphone : l'écran le dit, et une saisie non envoyée se perd si l'application est fermée.

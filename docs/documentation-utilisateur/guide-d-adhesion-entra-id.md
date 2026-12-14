# Guide d'adhésion à Télésoin par Microsoft Entra ID — pour l'administrateur de l'organisme

> Destinataire : l'administrateur Entra ID de l'organisme (direction des technologies de l'information).
> Références : US-629, ADR-0025, ADR-0158, ADR-0249; étude `docs/XX977349-261102/analyse/entra-id.md`, partie A.
> Durée typique : une heure chez l'organisme, puis une heure de vérification conjointe.

## 1. Ce que l'adhésion change, et ce qu'elle ne change pas

- **Votre Entra ID authentifie** : compte, mot de passe, authentification multifacteur, accès conditionnel et
  désactivation restent chez vous. Les membres de votre personnel se connectent à Télésoin avec leur compte habituel.
- **Télésoin autorise** : chaque personne doit avoir un compte Télésoin, ouvert par l'administration de son
  établissement. La connexion n'en crée aucun. Les rôles et les permissions sont attribués dans Télésoin.
- **Aucune permission Microsoft Graph** n'est demandée. Télésoin ne lit que la portée `openid`, plus les groupes si
  vous l'approuvez (§ 5).
- **Désactiver un compte dans Entra ID suffit** : la session Télésoin doit être revalidée chez vous au plus tard au
  délai fixé par l'établissement, et ce compte désactivé sera alors refusé.

## 2. Ce que VINA IT Solution vous transmet

| Élément | Exemple | Usage |
|---|---|---|
| Nom de l'application | `VINA-SAD-Production` | Ce que vous verrez dans « Applications d'entreprise » |
| Identifiant de l'application (client) | `xxxxxxxx-xxxx-…` | À vérifier lors du consentement |
| Lien de consentement administrateur | `https://login.microsoftonline.com/<votre-tenant-id>/adminconsent?client_id=…` | Étape 3.1 |
| Adresse de retour | `https://<api>/api/session/federation/retour` | Déjà inscrite chez VINA; rien à faire chez vous |

L'application est inscrite dans le locataire de VINA IT Solution. Elle s'authentifie auprès de votre Entra ID par
**certificat** : la clé privée reste dans le coffre Azure Key Vault de VINA, et aucun secret n'est échangé avec vous.

## 3. Ce que vous faites dans votre locataire

1. **Consentement administrateur.** Ouvrez le lien de consentement en tant qu'administrateur d'application ou
   administrateur général, vérifiez le nom et l'identifiant de l'application, puis acceptez. Microsoft crée alors
   l'application d'entreprise dans votre locataire.
2. **Affectation exigée.** Dans *Applications d'entreprise › VINA-SAD-Production › Propriétés*, réglez « Affectation
   requise ? » sur **Oui**. Dans *Utilisateurs et groupes*, affectez les groupes ou les personnes autorisés.
   Une personne non affectée est refusée par Entra ID avant même d'atteindre Télésoin.
3. **Authentification multifacteur et accès conditionnel.** Appliquez vos politiques habituelles à l'application.
   Si vous exigez l'authentification multifacteur, dites-le à VINA : Télésoin refusera alors tout jeton qui ne
   l'atteste pas.
4. **Transmettez à VINA** :
   - votre **Tenant ID** (Microsoft Entra ID › Vue d'ensemble › ID de locataire) ;
   - la **revendication de rattachement** à utiliser à la première connexion, en général l'UPN
     (`preferred_username`) ;
   - la liste des **établissements Télésoin** servis par ce locataire. Un même locataire peut en servir plusieurs.

## 4. Ce que fait l'exploitation de Télésoin

Dans *Exploitation › Établissement › Identités*, pour chaque établissement :

1. « Préremplir pour Microsoft Entra ID » à partir de votre Tenant ID. L'émetteur devient
   `https://login.microsoftonline.com/<tenant-id>/v2.0`, et le locataire est vérifié dans chaque jeton (`tid`).
2. Méthode du client : **certificat**. La référence désigne le certificat gardé dans Key Vault
   (`env:OIDC_<CODE>_CERTIFICAT`).
3. « Essayer la connexion » vérifie, sans personne devant l'écran :
   - la découverte ;
   - les clés publiées ;
   - le locataire ;
   - la présence du certificat ;
   - son échéance. Un certificat à moins de 30 jours de son échéance est signalé.
4. Activer le fournisseur. Le bouton de connexion de l'établissement apparaît alors à l'écran de connexion.

## 5. Facultatif : vos groupes proposent des rôles

Si vous le souhaitez, vos groupes peuvent **proposer** un rôle Télésoin à la première connexion d'une personne.

- Approbation : la lecture des groupes est une donnée de plus. Elle exige votre approbation écrite, dont la référence
  est inscrite dans Télésoin.
- Dans Entra ID : *Inscription d'application › Configuration du jeton › Ajouter une revendication de groupes*, en
  limitant aux **groupes affectés à l'application**. Au-delà de 200 groupes, Entra ID ne les met plus dans le jeton,
  et Télésoin n'en lit alors aucun.
- Dans Télésoin : l'administration de l'établissement associe chaque groupe, par son identifiant d'objet, à un rôle
  (*Administration › Rôles › Groupes du fournisseur d’identités*).
- À la première connexion seulement, les groupes de la personne **proposent** les rôles associés. L'administration de
  l'établissement confirme ou refuse chaque proposition. **Aucun rôle n'est attribué par un groupe**, et les
  connexions suivantes ne recalculent rien : retirer quelqu'un d'un groupe ne lui retire pas son rôle dans Télésoin.

## 6. Vérification conjointe

| Essai | Attendu |
|---|---|
| Une personne affectée, avec un compte Télésoin, se connecte | Session ouverte dans son établissement, avec les rôles de Télésoin |
| Une personne affectée sans compte Télésoin | Refus : « Connexion refusée par le fournisseur d'identités » |
| Une personne non affectée | Refus par Entra ID (`AADSTS50105`) |
| Un compte désactivé dans Entra ID | Refus à la prochaine revalidation |
| Authentification multifacteur exigée, non faite | Refus |
| Groupes approuvés : première connexion d'une personne membre d'un groupe associé | Une proposition de rôle attend l'administration; aucun rôle n'est attribué d'office |

⛔ Cette vérification sur votre locataire réel est la seule étape que VINA ne peut faire seule. Jusque-là, les
essais tournent contre le « VINA Annuaire simulé », qui n'est pas Entra ID (`telesoin/bac-a-sable/entra-simule`).

## 7. Une personne dans plusieurs établissements

Plusieurs établissements peuvent relever de votre locataire. Chaque établissement lie ses propres comptes : la
connexion à l'établissement A n'ouvre jamais un compte de l'établissement B.

Une même personne qui travaille dans deux établissements a toutefois **deux comptes Télésoin**, et les identifiants
de connexion sont uniques sur toute la plateforme. À la première connexion, le compte est retrouvé par la
revendication de rattachement (l'UPN), qui ne peut désigner qu'un seul de ces comptes.

Pour le second établissement, **l'administration de cet établissement prépare la liaison** (ADR-0261) :

1. Vous lui transmettez l'**ID d'objet** de la personne : centre d'administration Microsoft Entra › Utilisateurs ›
   la personne › Vue d'ensemble, valeur « ID d'objet » (un GUID, par exemple
   `3f2504e0-4f89-41d3-9a0c-0305e82c3301`).
2. Dans Télésoin, l'administration de l'établissement ouvre Administration › Comptes, choisit « Liaison Entra ID » sur
   le compte de la personne, saisit l'ID d'objet, puis « Préparer la liaison ». Le compte porte alors l'étiquette
   « Liaison Entra ID en attente ».
3. À sa première connexion à cet établissement, la personne s'authentifie comme d'habitude. Télésoin reconnaît son
   ID d'objet et votre locataire, et lie ce compte à son identité. La personne garde **une seule identité** Entra ID,
   avec un compte et des rôles dans chaque établissement.

La liaison préparée expire si la personne ne s'est pas connectée dans le délai fixé par l'établissement (30 jours par
défaut, paramètre « liaisonPrepareeJours »). Elle se révoque au même endroit. Elle ne donne aucun rôle : le compte
garde les siens. Elle est refusée si le compte est déjà lié, ou si cette identité ouvre déjà un autre compte du même
établissement. Préparation et révocation sont journalisées.

Une autre revendication de rattachement, convenue avec VINA, reste possible.

## 8. Renouvellement et retrait

- **Certificat** : VINA le renouvelle avant son échéance, dans son propre coffre. Vous n'avez rien à faire.
- **Retrait** : supprimez l'application d'entreprise de votre locataire, ou retirez-en les affectations. Les
  connexions sont refusées dès la revalidation suivante. Les comptes et le journal restent dans Télésoin, selon les
  règles de conservation.

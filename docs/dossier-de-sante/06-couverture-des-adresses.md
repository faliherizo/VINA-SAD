# Aucune adresse orpheline — comment c'est garanti

**VINA TÉLÉSOIN** · complément à [l'architecture](02-architecture.md)

---

## Le défaut qu'on écarte

Une adresse d'API qu'aucune interface n'appelle est, au choix :

- **du code mort** — écrit, testé, déployé, maintenu, pour rien ;
- ou pire, une **fonctionnalité qu'on croit livrée** et qui n'est atteignable par personne.

Le second cas est le vrai danger. Il ne se voit ni à la compilation, ni dans les essais du serveur —
qui passent, puisque l'adresse fonctionne —, ni à la revue de code, où chacun regarde son côté. Il se
découvre en production, par une infirmière qui cherche un écran dont on lui a annoncé l'existence.

C'est exactement ce qui s'était produit ici : **dix adresses d'organisation** (territoires, points de
service, équipes) vivaient depuis des mois sans qu'aucun écran ne les serve. Constituer une équipe
responsable supposait une insertion en base ; faute d'équipe, les tâches d'un épisode retombaient sur
la personne qui avait inscrit l'usager.

---

## Le contrôle

`telesoin-ui/outils/verifier-adresses.mjs`, exécutable par `npm run verifier-adresses`.

```
190 adresse(s) déclarée(s) par le serveur.
4 arborescence(s) de consommateurs examinée(s).

Aucune adresse orpheline : toutes sont appelées par au moins une interface.
```

### Ce qu'il fait

1. Lit les **contrôleurs Spring** et en extrait chaque couple verbe + chemin, en composant
   l'éventuel `@RequestMapping` de classe.
2. Découpe chaque chemin en ses **morceaux littéraux** — `/api/alertes/{id}/prise-en-charge` donne
   `api/alertes` et `prise-en-charge`.
3. Cherche **tous les morceaux d'une adresse dans un même fichier** des interfaces : Angular
   (`telesoin-ui/src/app`), mobile (`telesoin-mobile/src`), essais de bout en bout et simulateur.
4. Échoue en nommant chaque adresse orpheline et le fichier qui la déclare.

### Pourquoi par morceaux, et non par l'adresse entière

Aucune interface n'écrit une adresse d'un seul tenant. Elle interpole un identifiant, et souvent
assemble le dernier segment ailleurs :

```ts
await this.agir(identifiant, 'prise-en-charge', {}, 'Alerte prise en charge');
```

Chercher `/api/alertes/{identifiant}/prise-en-charge` ne trouverait rien. Chercher `api/alertes`
**et** `prise-en-charge` dans le même fichier trouve, et ne se laisse pas abuser par deux fichiers
sans rapport.

### Ce qu'il ne fait pas

Le contrôle lit les sources, pas le graphe d'appel. Il ne dit pas qu'un écran atteignable *appelle
effectivement* l'adresse dans un parcours réel — c'est l'affaire du
[balayage des habilitations](../../telesoin/telesoin-ui/e2e/pile-reelle/balayage-des-habilitations.spec.ts),
qui ouvre chaque écran avec chacun des cinq profils et refuse le moindre 401 ou 403 inattendu.

Un contrôle plus fin serait plus juste, et personne ne l'écrirait. Celui-ci attrape le défaut qu'on
vise — une adresse ajoutée et jamais branchée — pour trente lignes de lecture de fichiers.

---

## Les dérogations

Deux, et chacune porte sa raison dans le code :

| Adresse | Raison |
|---|---|
| `GET /actuator/health` | Sonde de Docker, appelée par l'orchestrateur |
| `POST /api/ingestion/mesures` | Ingestion machine : passerelles et simulateur, jamais un écran |
| `GET /api/session/federation/retour` | Atteinte par **redirection du fournisseur d'identité**, jamais appelée par un écran : c'est le navigateur que le fournisseur y envoie, et l'application n'en apprend l'issue qu'au retour sur `/connexion` (AD-65) |

Une dérogation sans justification écrite ferait de la liste un tapis sous lequel glisser les oublis,
et la vérification cesserait de servir.

---

## Ce que la vérification a fait apparaître

En l'introduisant, elle a nommé **dix-neuf adresses orphelines**, toutes antérieures aux deux
chantiers en cours. Elles ont été branchées :

| Adresses | Écran créé ou complété |
|---|---|
| 10 adresses d'organisation | **Nouvel écran** `/organisation` — territoires, points de service, équipes et leurs membres |
| `POST /api/suivis/{id}/suspension`, `/reactivation`, `/cloture` | Bloc **« Conduite du suivi »** dans le dossier de télésuivi |
| `GET /api/parc/usagers/{id}`, `GET /api/tableau-bord/usagers/{id}/alertes` | Même bloc : appareils posés chez la personne, toutes ses alertes |
| `POST /api/session/mot-de-passe` | Section **« Mon mot de passe »** dans *Mon compte* |
| `POST /api/alertes/{id}/consultation` | Consigné à l'ouverture d'une alerte depuis le tableau de bord |
| `GET /api/appels/compteurs`, `GET /api/interventions/charge` | Indicateurs de charge et d'appels dans *Utilisation* |

Une adresse a ensuite été **ajoutée** plutôt que branchée : `GET /api/communication/mes-conversations`.
Elle n'existait pas, et son absence était la cause d'un défaut qui ne se voyait pas dans le compte
des orphelines — la plateforme ne savait pas répondre à « ai-je des messages à lire ? », de sorte
qu'aucun écran ne pouvait poser la question. C'est l'objet de l'écran `/messagerie` et de
l'indicateur d'en-tête (AD-37).

> **La distinction que rétablit `POST /api/alertes/{id}/consultation`** mérite d'être notée : elle
> sépare le **délai avant consultation** du **délai avant prise en charge** (section 17.3 de l'avis).
> Sans cet appel, les deux se confondaient, et le premier n'existait tout simplement pas dans les
> indicateurs.

---

## Où le contrôle s'exécute

- `npm run verifier-adresses` — localement, en une seconde ;
- dans la chaîne d'intégration, au même titre que la compilation : une adresse orpheline arrête la
  construction, comme une baisse de couverture.

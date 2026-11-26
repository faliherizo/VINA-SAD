# US-523 et US-524 — Chart Helm de production sur AKS, vérifié sans abonnement

- **Exigences** : Devis 13.4, 13.7, 13.9, 16.9, 17.5, 18.11 (ADR-0133, ADR-0134, ADR-0136)
- **US-523** : en tant qu'exploitant, je déploie Télésoin sur AKS par un chart versionné, avec des valeurs par
  environnement, sans secret dans le dépôt.
- **US-524** : en tant que responsable de la qualité, je vérifie le chart à chaque changement sans abonnement Azure :
  schémas, profil de sécurité des pods, déploiement réel sur une grappe locale, politiques réseau appliquées.
- **Exécution** : `telesoin/outils/kubernetes/verifier-le-chart.sh` (toutes les étapes), ou `--sans-grappe`
  (étapes 1 à 3).

## Cas d'essai

| # | Étant donné | Quand | Alors |
|---|---|---|---|
| 1 | les fichiers de relais TLS et `livekit.yaml` de docker-compose | on compare ceux du chart | ils sont identiques octet pour octet |
| 2 | les valeurs de production, de démonstration, locales | `helm lint --strict` | aucune erreur ni avertissement |
| 3 | les valeurs de production **sans** les identifiants de l'abonnement | `helm template` | le rendu est refusé, la valeur manquante nommée |
| 4 | les trois rendus | kubeconform strict, Kubernetes 1.31, schéma de la CRD SecretProviderClass | toutes les ressources sont valides |
| 5 | chaque Deployment, StatefulSet et Job rendu | on lit chaque conteneur | lecture seule, aucune capacité, non root, sans élévation, mémoire bornée, aucun jeton de compte de service |
| 6 | un espace de noms en Pod Security `restricted` | le rendu de production est soumis à l'admission du serveur | aucune violation |
| 7 | une base PostgreSQL qui refuse le clair, des secrets Kubernetes | `helm install --wait` (valeurs locales) | le travail `migration` crée le compte d'exécution puis joue les migrations sous le propriétaire; l'API et l'interface deviennent prêtes |
| 8 | l'installation faite | on lit `pg_stat_activity` | l'API n'est connectée que sous `telesoin_execution`; les tables appartiennent au propriétaire |
| 9 | l'interface derrière son relais TLS | `curl` vérifiant l'autorité et le nom `ui` | la page est servie; `/api/openapi` est relayé à l'API (401/403 sans session) |
| 10 | l'image de l'interface | son point d'entrée écrit la configuration avec les mêmes variables | la configuration montée par le chart est identique |
| 11 | deux courtiers Artemis | ils démarrent | le pont de grappe TLS est connecté (AMQ221027) |
| 12 | un pod sans étiquette | il joint `postgresql:5432`, `api:8080`, `clamav:3311` | chaque connexion est bloquée |
| 13 | le même pod aux étiquettes de l'API | il joint `postgresql:5432` | la connexion aboutit (témoin positif : la politique distingue) |
| 14 | l'espace de noms `restricted` | on crée un pod privilégié | l'admission le refuse |

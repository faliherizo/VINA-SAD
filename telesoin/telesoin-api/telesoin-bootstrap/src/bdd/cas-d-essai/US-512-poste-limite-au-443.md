# Cas d'essai — US-512 : démonstration derrière un pare-feu limité au 443, au bac à sable

- **Exigences** : Devis 23.5 et 23.10 — « démonstration sur l'hébergement cible derrière un pare-feu limité au 443
  (non faisable ici) ».
- **Objets essayés** : poste simulé `bac-a-sable/pare-feu-443` (Chromium de Playwright, pare-feu iptables du poste,
  autorité d'essai au magasin de confiance), relais TLS livré (`relais-tls.conf.template`, route `/rtc`), nginx de
  l'interface, LiveKit et son relais TLS, coturn (TURN sur TLS 443), API complète sur PostgreSQL — ADR-0048, ADR-0131.
- **Fonctionnalité** : sans scénario Cucumber — le parcours est un essai de bout en bout réseau, exécuté par
  `PareFeuLimiteAu443Test` (un seul essai, qui enchaîne CE-01 à CE-06).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Poste dont seul TCP/443 sort | Ouverture de `https://relais.essai/` dans Chromium | 200, page « Télésoin », HSTS | Interface par le 443, certificat vérifié |
| CE-02 | CE-01 | Ouverture de session (mot de passe) puis lecture de la session | 200 et 200 | API par le 443 |
| CE-03 | CE-02 | WebSocket STOMP `wss://relais.essai/ws/telesoin`, abonnement au fil d'un usager | Diffusion reçue | Temps réel par le 443 |
| CE-04 | Jeton média et accès TURN émis par l'API | `Room.connect` LiveKit sur `wss://relais.essai` (`/rtc`), micro publié | Salle « connected », piste publiée | Signalisation par le 443 |
| CE-05 | CE-04 | — | coturn journalise une allocation réussie vers le serveur média | Média par TURN/TLS 443 |
| CE-06 | Poste limité au 443 | Connexions vers 7981 et 7443 du serveur média, 8080 du relais, 8080 de l'API | Toutes injoignables; 443 joignable | Le pare-feu du poste est effectif |

# Cas d'essai — US-623 : mode de réalisation consigné au service rendu (application)

- **Exigences** : Devis 2.6 et 11.x, précisés par l'addenda no 3, Q19 : « la solution doit permettre de distinguer
  le mode de réalisation de chaque intervention selon le cadre normatif (p. ex. présentiel ou visioconférence) afin
  que les statistiques reflètent la réalité ». Un outil de visioconférence intégré n'est pas exigé.
- **Objet essayé** : `ConfirmerLesServicesRendus`, `CorrigerLesServicesRendus` et `SynchroniserLesSaisies`
  (ADR-0043, ADR-0050, ADR-0233), sur des doublures en mémoire.
- **Fonctionnalités** : `src/bdd/resources/bdd/application/servicerendu/mode-de-realisation.feature` (CE-01 à
  CE-04) et `src/bdd/resources/bdd/application/tournee/synchronisation-des-saisies.feature` (CE-09 de US-407, qui
  est le CE-05 ci-dessous).
- **Données** : la visite d'hier chez un usager, issue d'une demande, assignée à « inf.a »; le référentiel « Modes de
  réalisation des interventions » de l'établissement porte les quatre semences : « En présence, au domicile de
  l'usager » (PRESENCE_A_DOMICILE), « En présence, hors du domicile » (PRESENCE_HORS_DOMICILE), « Par téléphone »
  (TELEPHONE) et « En visioconférence » (VISIOCONFERENCE). Leur code externe — le code du cadre normatif I-CLSC —
  est saisi par l'établissement à l'implantation.
- **Valeur par défaut** : un service rendu qui ne dit pas son mode — tout service rendu d'avant l'addenda, une saisie
  d'un appareil qui ne le connaît pas encore — est « non précisé »; rien n'est inventé pour le passé.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | La visite d'hier, assignée à « inf.a » | « inf.a » la confirme réalisée en visioconférence | Le service rendu est en vigueur et dit « En visioconférence » | Q19 : le mode réel est consigné au service rendu |
| CE-02 | Même visite | « inf.a » la confirme réalisée sans dire le mode | Le service rendu est en vigueur; son mode n'est pas précisé | Valeur par défaut « non précisé » |
| CE-03 | Même visite | « inf.a » la confirme refusée par l'usager, en visioconférence | Refus : un service qui n'a pas eu lieu n'a pas de mode | Le mode accompagne la réalisation |
| CE-04 | « inf.a » l'a confirmée réalisée en visioconférence | Elle propose de corriger le mode en « Par téléphone »; le pilotage approuve | La correction est en vigueur, en mode « Par téléphone » | Le mode se corrige comme le reste (7.5) |
| CE-05 | Une confirmation hors ligne qui dit le mode de réalisation | Synchronisation | Appliquée; le mode parvient tel quel aux services rendus | Hors ligne compris (6.8) |

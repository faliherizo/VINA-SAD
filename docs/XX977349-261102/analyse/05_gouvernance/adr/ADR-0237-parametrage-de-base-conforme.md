# ADR-0237 — Paramétrage de base conforme : une valeur livrée, documentée et modifiable pour chaque décision de l'organisme

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : US-627 (§ 5.1 de `03_roadmap_stories/05_stories_restantes.md`)
- **S'appuie sur** : ADR-0005 (modules et paramètres déclarés), ADR-0024 (paramètres datés), ADR-0082 (séparation des
  tâches), ADR-0086 et ADR-0135 (anonymisation outillée), ADR-0229 (persistance)
- **Migrations** : aucune — les paires de base s'écrivent dans la table existante `incompatibilite_permissions`
  (Liquibase 123), par son dépôt existant

## Contexte et problème

Quinze critères du Devis laissent une valeur à la décision de l'organisme (traduction, plafond des accès de
soutien, textes libres à anonymiser, journaux des échanges d'interface, finalités de consentement, calendrier de
conservation, modèle d'accès, paires de permissions à séparer, etc.). Laisser ces critères « en attente de
l'organisme » rend la solution non conforme au dépôt. Le mécanisme existe presque partout; il manque la valeur.

Deux de ces valeurs manquaient aussi dans le produit :

1. **16.12** — la liste des textes libres à anonymiser (`textes-libres.conf`) était livrée vide : une copie anonymisée
   gardait les notes, résumés, motifs et messages d'origine.
2. **18.8** — aucune paire de permissions incompatibles n'était semée : la séparation des tâches existait sans rien
   séparer tant que l'administration n'en déclarait pas.

## Options considérées

1. **Laisser chaque critère en attente de la décision de l'organisme.** Rejetée : non conforme au dépôt, et chaque
   valeur deviendrait une adaptation facturée alors que le critère 1.2 exige un réglage sans livraison.
2. **Coder des règles fixes.** Rejetée : l'organisme ne pourrait plus les changer lui-même (1.2), et ADR-0082 veut
   des règles déclarées, non codées.
3. **Livrer une valeur de base par critère, là où l'organisme la règle déjà, et la documenter (retenue).**
   - Les valeurs qui existent comme paramètre ou référentiel restent où elles sont; un test les épingle
     (`ParametrageDeBaseTest`) et le document `01_analyse/parametrage-de-base.md` les cite, avec l'écran où
     l'organisme les change.
   - **16.12** : `textes-libres.conf` liste par défaut tous les textes libres qu'une personne saisit (une centaine de
     colonnes); un texte vide reste vide (une contrainte l'exige pour un brouillon de note inscrit). Les codes, le
     contenu structuré, le paramétrage livré et les traces techniques en sont exclus, chacun avec son motif écrit dans
     le fichier.
   - **18.8** : deux paires de base (`PairesDeSeparationDeBase`) — composer les rôles / extraire les données; gérer
     les comptes / écrire au dossier de santé — déclarées **à l'inscription d'un établissement**, signées
     « plateforme » comme les rôles de départ. Le registre des établissements (socle) appelle un port
     `ParametrageDeBaseALInscription` que le module d'identité réalise (`PoserLesPairesDeBase`) : la dépendance va du
     module vers le socle. Les paires passent par la même vérification que toute déclaration; aucun rôle de départ ne
     les réunit (vérifié à chaque construction). Une fois posées, ce sont des règles ordinaires que l'administration
     lève ou complète à l'écran « Séparation des tâches ».
4. **Semer les paires par migration Liquibase dans tous les établissements existants.** Écartée : un établissement
   réel est inscrit après le déploiement, donc la migration ne le toucherait pas; et elle imposerait une règle
   nouvelle à des comptes qui cumulent déjà ces rôles dans les établissements de démonstration et d'essai.

## Conséquences

- Chaque critère du § 5.1 a une valeur de base, un endroit où l'organisme la change sans livraison, et une preuve
  (test nommé). Changer une valeur de base, c'est changer `ParametrageDeBaseTest` et le document dans le même
  changement.
- Les établissements déjà inscrits (démonstration OVH, essais) ne reçoivent pas les paires de base; leur
  administration les déclare au besoin.
- Une copie anonymisée n'a plus de texte libre d'origine; un écran de test montre « Texte anonymisé » à la place.
  `AnonymisationSurPostgresTest` le vérifie sur une base migrée et peuplée.
- Restent hors de ce paramétrage, signalés comme travaux distincts : la vue regroupée ou la redirection d'un dossier
  versé (19.7, aucune des deux n'existe encore), la correspondance groupes du fournisseur d'identités → rôles (18.8,
  écartée par ADR-0025 tant que l'organisme ne la demande pas), et la signature VinaSign par défaut des archives
  (20.2, 22.1), qui suppose le service VinaSign hébergé pour la production.

# ADR-0087 — Les libellés de l'interface surchargés par l'établissement

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **1.2** (les libellés, listes de valeurs, règles, formulaires et paramètres locaux peuvent
  être configurés par des administrateurs autorisés, sans développement du fournisseur)
- **S'appuie sur** : DYN-05 (paramètres datés), ADR-0024 (surcharges locales de paramètres, retour à l'héritage par
  une surcharge sans valeur), DYN-09 (navigation par permission), ADR-0031 (journalisation)
- **Migration** : Liquibase 127
- **Story** : US-438
- **Complété par** : ADR-0108 (libellés des écrans, interface servie en anglais, `Role` et `NiveauAlerte`)

## Contexte et problème

Les listes de valeurs, les formulaires, les paramètres et les règles se configuraient déjà sans livraison. Les
**libellés de l'interface** — le nom d'un menu, d'une entrée et la phrase qui la précise, le bandeau
d'environnement — ne le pouvaient pas : ils étaient écrits dans le plan de navigation de l'interface Angular
(`plan-de-navigation.ts`). L'interface n'a pas de mécanisme de traduction à l'exécution (pas de `TranslateLoader`,
pas de `$localize`) : le seul fichier `i18n` est celui du serveur (`i18n/libelles.properties`, modules et
référentiels). Renommer « Administration » en « Gestion » pour un établissement exigeait donc une livraison, pour
tous.

## Décision

1. **Fichiers de référence** livrés avec le serveur, un par langue : `i18n/interface_fr.properties` et
   `i18n/interface_en.properties` (UTF-8). Les clés suivent le plan de navigation —
   `navigation.<groupe>.libelle`, `navigation.<groupe>.<chemin>.libelle|precision` — et le bandeau
   (`coquille.environnement.bandeau`). Ils restent **la référence** : `CatalogueDesLibelles` les charge au
   démarrage et refuse de démarrer si une langue n'a pas exactement les clés et les paramètres du français.
   `LibellesDuPlanDeNavigationTest` vérifie que le texte français du plan est, mot pour mot, la valeur livrée, et
   que chaque groupe et chaque entrée y ont leurs clés.
2. **Surcharge par clé et par langue, pour l'établissement seul.** `SurchargesDeLibelles` (domaine) valide à la
   frontière : clé livrée seulement, langue livrée seulement, texte non vide d'au plus 200 caractères sur une
   ligne, **aucun HTML** (ni chevron, ni entité), et **les paramètres d'interpolation `{{nom}}` du libellé livré
   conservés** — ni perdus, ni inventés. Tout refus est un 422 rédigé.
3. **Retour au libellé livré** par une surcharge sans valeur (comme ADR-0024); refusé s'il n'y a rien à rétablir.
4. **Historique en ajout seul** : `surcharge_de_libelle` (Liquibase 127), protégée par
   `configuration_versionnee_en_ajout_seul` — seule la destruction de fin de contrat l'efface. La plus récente
   pour une clé et une langue fait foi. Chaque geste est journalisé (`SURCHARGER_UN_LIBELLE`,
   `RETABLIR_UN_LIBELLE`).
5. **Nouvelle permission** `plateforme.libelles.administrer`, déclarée par le module `plateforme` et donnée au rôle
   de départ « Administration de l'établissement »; écran `/libelles-de-l-interface` ouvert par elle (DYN-09).
6. **Application au chargement de l'interface, sans redémarrage.** `GET /api/interface/libelles` rend, pour
   l'établissement de la personne connectée et la langue de la requête (`Accept-Language`, le français si la
   langue n'est pas livrée), chaque libellé effectif. Le service Angular `LibellesDeLInterface` le lit à chaque
   connexion — et l'écran d'administration le relit après chaque changement —; la coquille affiche
   `libelle(clé, repli)`. Le **repli** est le texte livré que porte le plan : avant la connexion, ou si la lecture
   échoue (requête marquée `SANS_ANNONCE`, aucun message d'erreur), le menu garde ses libellés livrés. L'identité
   d'un groupe (identifiants HTML, groupe ouvert) reste son nom de plan : un menu renommé ne change ni son
   identifiant ni son comportement.

Adresses : `GET /api/administration/libelles?recherche=`, `GET /api/administration/libelles/{cle}/historique`,
`PUT /api/administration/libelles/{cle}/{langue}` (`{valeur}`), `DELETE /api/administration/libelles/{cle}/{langue}`
(retour au livré, par ajout), `GET /api/interface/libelles`.

## Options écartées

- **ngx-translate ou `$localize`** : `$localize` compile une langue par paquet (aucune surcharge à l'exécution);
  ngx-translate ajoute une dépendance pour un besoin — un dictionnaire et une interpolation `{{nom}}` — que vingt
  lignes couvrent, et aurait exigé de réécrire chaque gabarit d'un coup.
- **Fichiers de référence côté interface** (`assets/i18n/*.json`) : le serveur ne pourrait pas valider qu'une clé
  existe ni que ses paramètres sont conservés; la validation doit vivre à la frontière, chez celui qui écrit.
- **Remplacer le texte du plan par des clés seules** : un serveur injoignable viderait le menu, et chaque scénario
  de bout en bout devrait simuler une lecture de plus; le repli livré évite les deux.
- **Une ligne par clé, mise à jour en place** : on perdrait qui a renommé quoi, et quand.
- **Accepter du HTML « sûr »** : un libellé est du texte; un chevron saisi ici finirait tôt ou tard dans un export
  ou un courriel qui l'interpréterait.

## Conséquences

- Positives : un établissement renomme ses menus, en français et en anglais, sans livraison; le fichier livré
  reste la référence et un retour est toujours possible; tout geste est tracé (`CatalogueDesLibellesTest`,
  `SurchargesDeLibellesTest`, `GererLesLibellesDeLInterfaceTest`, `CatalogueDesLibellesParRessourcesTest`,
  `LibellesDeLInterfaceControllerTest`, `LibellesSurPostgresTest`, `LibellesDuPlanDeNavigationTest`,
  `DestructionSurPostgresTest`, BDD US-438, Karma `libelles.spec.ts`, `libelles-de-l-interface.spec.ts`,
  `intercepteurs.spec.ts`, e2e `libelles-de-l-interface.spec.ts` et `mise-en-page.spec.ts`).
- Négatives : seuls les menus, leurs précisions et le bandeau sont des clés à ce jour; le texte propre de chaque
  écran (titres, boutons) reste écrit dans son gabarit et passera aux clés écran par écran, sans changer le
  mécanisme. L'interface ne s'affiche qu'en français : les surcharges anglaises sont saisies, validées et servies,
  et s'appliqueront quand la page sera servie en anglais (`lang` du document).
- Reste (critère 1.2 toujours 🟡) : les énumérations `Role` et `NiveauAlerte`, DYN-06, question 1.2.

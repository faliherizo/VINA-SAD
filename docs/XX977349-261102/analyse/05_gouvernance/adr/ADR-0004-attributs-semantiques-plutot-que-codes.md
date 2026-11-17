# ADR-0004 — Le code dépend d'attributs sémantiques, jamais de valeurs de liste

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-201, US-203, US-208, toutes les stories SAD

## Contexte et problème

Mandat : « pas de paramètre statique, pas de référence d'objet/table statique ». Exigence FONC-T03,
DYN-TX-01. Écarts G-10 à G-15 : ~35 énumérations métier dans `telesoin`, et du comportement
attaché aux valeurs, par exemple :

- `Profession.estSoignante()` (`domain/profil/Profession.java`) code la liste des professions soignantes;
- `Role.consommeUneLicenceDIntervenant()` (`domain/partage/Role.java`) exclut trois rôles nommés;
- `NiveauAlerte` (18 fichiers API) ordonne la gravité par position d'énumération.

Si les valeurs deviennent des données administrables, comment le code peut-il encore décider
(« cette visite compte-t-elle comme réalisée? ») sans connaître les codes?

## Facteurs de décision

- Un administrateur de tenant doit pouvoir ajouter « Visite conjointe » sans livraison.
- Le comportement doit rester testable et déterministe.
- Pas de chaînes magiques (`if (code.equals("REALISEE"))`).
- Validation des données saisies par l'administrateur.

## Options envisagées

1. **Attributs sémantiques typés, déclarés par le code dans le schéma du type de référentiel, valorisés par l'administrateur** (retenue).
2. Garder les énumérations pour les valeurs « structurantes » et des référentiels pour le reste.
3. Comparer des codes réservés (`SYS_REALISEE`) que l'administrateur ne peut pas modifier.
4. Règles libres (scripts) saisies par l'administrateur.

## Décision

Option 1. Chaque `type_referentiel` porte un `schema_attributs` (JSON Schema) déclaré par le module :
ex. `etat-visite` → `{ compte_comme_realisee: boolean, est_terminal: boolean }`. Le code lit
`valeur.attribut(COMPTE_COMME_REALISEE)` via un objet valeur typé `AttributSemantique<T>`; il ne
référence jamais un `code`. Les contraintes de cohérence (ex. « au moins un état `est_initial` ») sont
des invariants du type, vérifiés à la publication.

Option 2 écartée : la frontière « structurant » glisse et recrée des énumérations. Option 3 : code
magique déguisé. Option 4 : injection de code, invérifiable (TGV, sécurité).

## Conséquences

**Positives** : listes extensibles sans livraison; comportement exprimé en langage métier;
les tests portent sur les attributs.
**Négatives** : chaque nouvel attribut est une livraison (c'est voulu : c'est une capacité); un
paramétrage incohérent devient possible → validations à la publication indispensables.

## Conformité

- ArchUnit `AucuneEnumerationMetier` : seules les énumérations d'une liste blanche (techniques :
  `ProtocoleTransport`, `FormatMessage`, `SecondFacteur`, états du moteur de formulaire…) sont admises dans `domain`.
- ArchUnit : aucun appel à `ValeurReferentiel.code()` hors couche infrastructure d'import/export.
- Test de contrat par type : invariants du `schema_attributs` vérifiés.

## Liens

ADR-0006, ADR-0011 · DYN-TX-01, FONC-T03 · US-201, US-203.

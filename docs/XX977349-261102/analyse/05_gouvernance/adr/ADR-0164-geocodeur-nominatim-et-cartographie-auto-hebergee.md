# ADR-0164 — Géocodeur Nominatim auto-hébergé, cartographie complète au profil `cartographie`

- **Statut** : Accepté, remplacé en partie par l'ADR-0277 (chart et flux en TLS). Composition, données de démonstration et essais sur la pile réelle sont écrits. Leur exécution
  sur conteneurs attend une machine libre (voir « Preuves »).
- **Date** : 2026-11-28
- **Exigences** : critères 6.1, 6.2, 6.3 et 6.6 (routes, matrice des déplacements, carte, route planifiée); 5.4 pour
  le flux HL7 d'essai
- **S'appuie sur** : ADR-0062 (moteurs des routes : géocodeur au format Nominatim, OSRM, VROOM), ADR-0097 (fond de
  carte PMTiles servi par l'interface), ADR-0104 (tracés), ADR-0133 (production Azure en Canada Central), ADR-0063 et
  ADR-0152 (interfaces HL7 v2)
- **Migration** : Liquibase 203, contexte `demo` seulement

## Contexte et problème

La planification des routes repose sur trois moteurs : un géocodeur, OSRM pour la matrice des déplacements et les
tracés, et VROOM pour l'optimisation. Ils n'avaient été éprouvés que par les essais Java du bac à sable. Le géocodeur
y était un simulateur, une table de cinq adresses. La pile de démonstration n'en démarrait aucun, et l'API ne
recevait même pas leurs adresses. Les cas e2e EF-6.1-4, EF-6.2-4, EF-6.3-3 et EF-6.6-4 restaient donc non
applicables. Il manquait aussi une équipe de démonstration à des adresses que ces moteurs connaissent.

L'utilisateur a tranché : le géocodeur est **Nominatim auto-hébergé**. Selon la règle déjà suivie (ADR-0161), un
service auto-hébergeable devient un composant réel; on n'écrit pas de produit de simulation.

## Options considérées

1. **Nominatim auto-hébergé** (image officielle `mediagis/nominatim`), qui importe un extrait OpenStreetMap complet de
   Rimouski, adresses comprises. **Retenue.**
2. Un produit VINA de géocodage (table d'adresses au format Nominatim). **Écarté** : ce serait un simulateur de plus,
   alors que le vrai service s'héberge sans peine; il ne prouverait que sa propre table.
3. Nominatim sur l'extrait versionné des essais. **Écarté** : cet extrait ne porte que les voies carrossables, sans
   lieux nommés ni numéros, et ne géocoderait pas une adresse.
4. Inscrire les visites de démonstration au jeu Liquibase. **Écarté** : leurs services, modes et priorités sont des
   valeurs de référentiel semées à la première lecture (`ChargementDesReferentiels`). Les insérer d'avance laisserait
   ces référentiels incomplets, sans libellés ni attributs.

## Décision

- **Profil Compose `cartographie`** : `itineraires` (OSRM v5.27.1), `optimiseur` (VROOM v1.14.0) et `geocodeur`
  (`mediagis/nominatim:4.5`), à côté du fond de carte `tuiles`. Chacun a une limite de mémoire, un contrôle de santé
  et reste dans le réseau interne, sans port publié. La base de Nominatim vit dans le volume `donnees-geocodeur`.
- **Préparation hors git** : `bac-a-sable/preparer-la-cartographie.sh` construit le graphe OSRM, puis télécharge une
  fois l'extrait complet de la boîte de Rimouski par l'API Overpass (`rimouski-adresses.osm.bz2`, ODbL). Nominatim
  l'importe au premier démarrage, sans rien télécharger lui-même.
- **Câblage** : l'API reçoit `TELESOIN_ROUTES_GEOCODEUR`, `TELESOIN_ROUTES_ITINERAIRES` et
  `TELESOIN_ROUTES_OPTIMISEUR`, vides par défaut : sans moteur, la planification se dit indisponible, comme avant.
  L'adaptateur `GeocodeurNominatim` est inchangé : il parlait déjà le format de Nominatim.
- **Démonstration** : Liquibase 203 (contexte `demo`) crée le CLSC de Rimouski, au 165, rue des Gouverneurs, l'équipe
  « Soutien à domicile — Rimouski » et l'horaire de ses deux intervenantes. Les visites, elles, sont planifiées par
  les essais au moyen de l'API de planification, comme le ferait un répartiteur.
- **Flux HL7 d'essai** : la surcharge `docker-compose.banc-hl7.yml` ouvre le flux `adt-banc` (MSH-3 `VINA-BANC-HL7`,
  port 2575, publié sur la boucle locale seulement). Liquibase 203 porte l'identifiant source R-77-VBH (autorité
  ICLSC) à la fiche de Tremblay, Louise, et ne sème le référentiel `systeme-source` que s'il est vide, à l'identique
  de sa semence.

## Conséquences

- Les quatre cas de cartographie deviennent des essais sur la pile réelle (🐳). Ce qui reste hors logiciel est
  désormais porté par deux cas non applicables : EF-6.1-5 (service hébergé au Canada et ses critères, question 6.1)
  et EF-6.3-4 (hébergement au Canada, E-11).
- ~~Le serveur OVH et le chart Helm n'ont **pas** ces services.~~ **Remplacé** : OVH les a depuis l'ADR-0212
  (démonstration), et le chart depuis l'ADR-0277 (`cartographie.actif`, géocodeur dans un espace « baseline »).
  L'ADR-0277 fait aussi passer en TLS (relais voisins, port 8443) chaque flux de l'API vers les moteurs. Les adresses
  `http://geocodeur:8080`, `http://itineraires:5000` et `http://optimiseur:3000` ci-dessus sont refusées sous le
  profil `prod`.
- L'extrait est versionné nulle part : il se reconstitue par le script. Overpass peut refuser ou ralentir une
  requête; la préparation se rejoue sans retélécharger ce qui est déjà là.
- Le premier démarrage du géocodeur prend plusieurs minutes (import). Son contrôle de santé accorde vingt minutes.

## Preuves

- `e2e/pile-reelle/cartographie-sur-pile-reelle.spec.ts` (EF-6.1-4, EF-6.2-4, EF-6.3-3, EF-6.6-4) et
  `e2e/pile-reelle/banc-hl7-sur-pile-reelle.spec.ts` (EF-5.4-6, EF-5.4-7). Ils sont écrits; leur exécution, son
  résultat et les commandes sont dans `e2e/exigences/fonctionnelles/cas-sections-05-a-06.md`, section « Cas sur la
  pile réelle ».
- `MigrationsSansSuperUtilisateurSurPostgresTest` applique Liquibase 203 sur PostgreSQL.

# ADR-0212 — Cartographie de démonstration OpenStreetMap sur le serveur OVH

- **Statut** : Accepté
- **Date** : 2026-12-10
- **Exigence** : Devis **6.1 à 6.7** (routes de l'équipe : géocodage, optimisation, carte, réaffectation, réalisé)
- **S'appuie sur** : ADR-0062 (routes sur moteurs libres), ADR-0097 (fond de carte PMTiles), ADR-0161 (services
  auto-hébergés sur OVH), ADR-0162 (livraison par paliers), ADR-0164 (géocodeur Nominatim)
- **Story** : US-612
- **Attente externe inchangée** : E-11, service cartographique de **production** hébergé au Canada

## Contexte et problème

La cartographie fonctionne dans le bac à sable depuis l'ADR-0164. Elle repose sur OSRM pour les itinéraires, VROOM
pour l'optimisation, Nominatim pour le géocodage et une archive PMTiles pour le fond de carte, tous alimentés par
l'extrait OpenStreetMap de Rimouski. Elle n'était pas déployée sur le serveur de démonstration OVH, pour deux raisons :

- **la mémoire.** L'hôte est partagé avec d'autres projets VINA. Le 2026-12-10, il avait 1,9 Go disponibles sur
  11,7 Go, et sa mémoire d'échange était pleine. Le profil du bac à sable réserve jusqu'à 2 Gio à Nominatim, avec
  1 Gio de mémoire partagée;
- **la livraison.** La chaîne (ADR-0162) ne dépose sur l'hôte que des images promues et les fichiers de composition.
  Le graphe OSRM, l'extrait des adresses et l'archive du fond de carte n'y arrivaient pas, et le service `tuiles` se
  construit sur place, ce que `--no-build` interdit.

Les cas OVH 6.1-1 à 6.6-1 restaient donc ⛔. Le 2026-12-09, l'organisme a autorisé OpenStreetMap pour la
**démonstration**.

## Options considérées

1. **Livrer les données dans une image** construite et promue par la chaîne, en cinquième image du manifeste.
2. **Préparer les données sur l'hôte**, en y exécutant les scripts du bac à sable.
3. **Préparer sur un poste et déposer une fois hors des livraisons**, avec des services éteints par défaut, qu'un
   réglage du `.env` de l'hôte allume.
4. **Un géocodeur maison**, plus léger que Nominatim, qui servirait le format `/search` à partir de l'extrait.
5. **Un service cartographique hébergé** (tuiles et géocodage publics d'OpenStreetMap).

## Décision

L'option 3 est retenue. Le choix se décompose en cinq parties.

**Services.** La surcharge OVH (`deploiement/ovh/docker-compose.production.yml`) reprend `itineraires`, `optimiseur`,
`geocodeur` et `tuiles` sous un profil interpolé : `${TELESOIN_PROFIL_CARTOGRAPHIE:-cartographie}`.
- Par défaut, ce profil n'est pas celui que la livraison active (`auto-heberge`). Les services restent donc éteints, et
  un palier sans données n'est pas affecté.
- `COMPOSE_PROFILES` ne convient pas : Compose l'ignore dès qu'un `--profile` est passé, et la livraison en passe un.
  Ce comportement a été vérifié.

**Données.** Le graphe OSRM, l'extrait des adresses, l'archive PMTiles et ses glyphes se préparent sur un poste avec
les scripts existants du bac à sable. Le script `deploiement/ovh/deposer-la-cartographie.sh` les dépose ensuite une
fois dans `~/<racine>/cartographie`, hors du dossier des livraisons : une nouvelle version ne les efface pas.
- Le script refuse de partir si une donnée manque.
- Il ajoute au `.env` du palier les réglages qui allument la cartographie, sans écraser une valeur déjà posée :
  le profil, le dossier des données, les adresses des trois moteurs et `TELESOIN_FOND_DE_CARTE`.
- Il démarre les services avec la composition de la livraison.
- Ses essais (`deploiement/pipeline/deposer-la-cartographie.test.mjs`) l'exécutent pour de vrai contre un hôte simulé.

**Fond de carte.** Sur OVH, le service `tuiles` ne construit rien (`build: !reset null`). Il prend une image
`busybox` qui recopie l'archive déposée dans le volume que l'interface sert sous `/tuiles/`.

**Mémoire.** Les limites ont été mesurées sur l'extrait de Rimouski, en refaisant l'import complet sous ces limites :

| Service | Mesuré | Limite |
|---|---:|---:|
| OSRM | ≈ 8 Mio | 96 Mio |
| VROOM | ≈ 45 à 95 Mio | 192 Mio |
| Nominatim, en service | ≈ 375 Mio | 640 Mio |
| Nominatim, pendant l'import | pic échantillonné ≈ 230 Mio | 640 Mio |

- La mémoire partagée de Nominatim est ramenée à 128 Mio.
- Ses tampons PostgreSQL passent à 64 Mo; les réglages par défaut de l'image visent la planète entière.
- Ses quatre processus de service sont fixés par l'image.

**Ce qui ne change pas.**
- Les moteurs ne sont joints que par le réseau interne de la pile.
- Ils ne reçoivent que des adresses de lieux et des coordonnées, jamais un nom d'usager.
- Les données sont publiques (OpenStreetMap, ODbL).
- Le service de production hébergé au Canada reste à retenir par l'organisme (E-11).

## Conséquences

- Les cas OVH 6.1-1 à 6.6-1 s'exécutent sur la démonstration. Le cas 6.1-2 (cartographie indisponible) reste éprouvé
  hors OVH, ou sur un palier où le profil n'est pas allumé.
- L'hôte porte environ 1,7 Go d'image Nominatim et environ 0,4 Go de base de géocodage. Le disque, déjà à 94 %,
  demande une surveillance; le volume du géocodeur peut se reconstruire à partir de l'extrait.
- L'image Nominatim est tirée de Docker Hub par étiquette, comme dans le bac à sable : elle n'est ni signée ni promue
  par la chaîne. C'est acceptable pour la démonstration, pas pour la production (E-11).
- Mettre à jour les données revient à préparer de nouveau, puis déposer de nouveau. Le géocodeur ne réimporte que si
  son volume est vidé.
- Le jour où l'organisme retiendra son service (E-11), il suffira de régler les adresses `TELESOIN_ROUTES_*` et
  `TELESOIN_FOND_DE_CARTE`, puis d'éteindre le profil.

## Options écartées

1. **Une image de données.** Il faudrait ajouter une cinquième image au manifeste, à la signature, à la promotion par
   empreinte et au chart, pour des données de démonstration publiques qui changent rarement. Le coût ne se justifie
   pas tant que la production passe par E-11.
2. **Préparer sur l'hôte.** Il faudrait y installer les scripts et les images d'osmium et de tilemaker, et y faire
   tourner l'extraction OSRM sur un hôte déjà à court de mémoire. Préparer sur un poste revient au même, sans cette
   charge.
4. **Un géocodeur maison.** Il faudrait refaire la hiérarchie des adresses (rue, ville, code postal) que Nominatim
   construit. Nominatim tient en 640 Mio sur l'extrait, et l'adaptateur `GeocodeurNominatim` reste inchangé.
5. **Les services publics d'OpenStreetMap.** Leurs politiques d'usage interdisent le géocodage en lot et l'usage
   applicatif des tuiles. Des adresses de visites y sortiraient vers un tiers hors Canada.

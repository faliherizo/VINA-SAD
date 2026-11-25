# Cas d'essai — US-456 : carte de la route du jour dans l'onglet « Tournée »

- **Exigences** : Devis 6.4 (route consultable sur l'appareil), 6.8 (hors ligne), 16.11 (minimisation) — ADR-0104.
- **Objet essayé** : `src/intervenant/carte-de-tournee.ts` (sans React Native), libellés de `libelles.ts`.
- **Essais** : `carte-de-tournee.test.ts` (`npm test`); l'affichage MapLibre (`src/composants/CarteDeTournee.tsx`,
  `CarteMapLibre.tsx`) reste à constater sur appareil réel (E-21).

| Cas | Situation | Résultat attendu | Règle vérifiée |
|---|---|---|---|
| CE-01 | En ligne, fond configuré, route d'aujourd'hui dans le paquet | La carte se montre : visites numérotées 1, 2… dans l'ordre de la route | 6.4 |
| CE-02 | Hors ligne | La carte se retire; « Hors ligne : … La liste des visites, plus bas, reste complète. » | 6.8 : la liste demeure |
| CE-03 | Sans route du jour, sans fond configuré, route d'un autre jour | La carte se retire, la raison est dite en toutes lettres, la liste demeure | 6.4 |
| CE-04 | Route avec tracé | Le trait suit les rues; l'emprise contient le départ, chaque visite et le tracé | 6.3, 6.4 |
| CE-05 | Tracé absent, vide, tronqué ou d'un seul point | Les visites sont reliées en ligne droite (tirets), la légende le dit | pas de chemin faux |
| CE-06 | Pastilles | Chacune se décrit par son rang, l'heure et le service de la visite, comme la liste | 1.1.1 : rien que la liste ne dise |
| CE-07 | Carte montrée | Ni nom, ni adresse en clair, ni consigne, ni plan : des positions et des rangs | 16.11 |
| CE-08 | Style | Une seule adresse : l'archive configurée; ni `glyphs` ni `sprite` | aucune requête vers un tiers |
| CE-09 | Couleurs | Tracé ≥ 3:1 sur le fond, les voies et leur bordure; chiffre des pastilles ≥ 4,5:1 | WCAG 1.4.11, 1.4.3 |
| CE-10 | Adresse du fond | Chemin sur le serveur de l'API ou adresse absolue; en clair, seulement vers le poste de développement | sécurité du transport |

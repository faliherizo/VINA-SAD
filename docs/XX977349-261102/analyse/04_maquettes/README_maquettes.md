# Maquettes UI — conceptuelles

> Révision 2026-11-16 : les maquettes de **toutes** les pages (super-admin, admin du tenant, conformité, SAD) sont dans [maquettes_pages.md](maquettes_pages.md), en fil de fer Markdown. Les six écrans SVG/PNG ci-dessous restent des illustrations de direction visuelle; la table de correspondance est en tête de `maquettes_pages.md`.

Six écrans SVG et PNG sont fournis :
1. Tableau de bord
2. Dossier de prise en charge (candidat, à confirmer)
3. Planification des interventions (à confirmer)
4. Intervention terrain / formulaire générique (à confirmer)
5. Studio de configuration dynamique
6. Sécurité, audit et réversibilité

Ces écrans ne sont pas des exigences du Devis absent. Ils illustrent une direction UI, avec composants générés depuis les métadonnées et contrôles d'accès côté serveur. Les champs cliniques, rôles, actions et menus doivent être validés par les utilisateurs et le Devis.

## Accessibilité et qualité UI — critères de conception
- HTML sémantique : `header`, `nav`, `main`, `section`, `form`, `label`, `button`, `table` selon leur rôle; éviter les imbrications inutiles et éléments interactifs imbriqués.
- Navigation clavier complète, focus visible, ordre logique et absence de piège clavier.
- Libellés explicites, erreurs associées aux champs, annonces accessibles pour changements d'état.
- Contraste conforme WCAG 2.2 AA à vérifier avec outils.
- Responsive et zoom; tableaux avec en-têtes explicites.
- Aucun état communiqué uniquement par la couleur.
- Les maquettes sont des wireframes, non une certification d'accessibilité.

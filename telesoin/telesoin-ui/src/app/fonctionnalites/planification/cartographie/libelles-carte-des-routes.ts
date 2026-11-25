/**
 * Libellés de `carte-des-routes.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CARTE_DES_ROUTES = {
  'ecran.carte-des-routes.carte-des-routes': 'Carte des routes',
  'ecran.carte-des-routes.le-fond-de-carte-n-a-pas-pu-etre-affiche':
    "Le fond de carte n'a pas pu être affiché sur ce poste : chaque route reste détaillée dans son tableau.",
  'ecran.carte-des-routes.legende-de-la-carte-des-routes': 'Légende de la carte des routes',
  'ecran.carte-des-routes.route-de-visite-s-km-min-de-trajet-trace':
    'Route de {{intervenant}} — {{visites}} visite(s), {{distanceKm}} km, {{trajetMinutes}} min de trajet; tracé par les rues',
  'ecran.carte-des-routes.route-de-visite-s-km-min-de-trajet-visites':
    'Route de {{intervenant}} — {{visites}} visite(s), {{distanceKm}} km, {{trajetMinutes}} min de trajet; visites reliées en ligne droite',
  'ecran.carte-des-routes.carre-point-de-depart-cercles-numerotes':
    "Carré : point de départ; cercles numérotés : séquence des visites; trait : le chemin planifié par les rues, ou une ligne droite d'une visite à l'autre quand le plan n'a pas de tracé. Fond de carte hébergé avec la plateforme — © les contributeurs d'",
  'ecran.carte-des-routes.openstreetmap': 'OpenStreetMap',
  'ecran.carte-des-routes.donnees-sous-licence-odbl': ', données sous licence ODbL.',
} as const;

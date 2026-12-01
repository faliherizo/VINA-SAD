/**
 * Libellés de `milieu-de-vie.ts`, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_MILIEU_DE_VIE = {
  'ecran.milieu-de-vie.titre': 'Milieu de vie',
  'ecran.milieu-de-vie.precision-du-titre':
    "Où vit l'usager, et depuis quand. La planification en tire le lieu d'intervention par défaut.",
  'ecran.milieu-de-vie.declarer': 'Déclarer un milieu de vie',
  'ecran.milieu-de-vie.aucun': "Aucun milieu de vie n'est déclaré au dossier.",
  'ecran.milieu-de-vie.milieu': 'Milieu',
  'ecran.milieu-de-vie.adresse': 'Adresse',
  'ecran.milieu-de-vie.depuis': 'Depuis',
  'ecran.milieu-de-vie.type': 'Type de milieu',
  'ecran.milieu-de-vie.choisir-un-type': 'Choisir un type de milieu',
  'ecran.milieu-de-vie.ressource': 'Ressource du répertoire des partenaires',
  'ecran.milieu-de-vie.aucune-ressource': 'Aucune ressource du répertoire',
  'ecran.milieu-de-vie.aide-ressource': "Facultatif : la RPA, la RI ou la RTF qui héberge l'usager, si elle est au répertoire.",
  'ecran.milieu-de-vie.precision': 'Précision',
  'ecran.milieu-de-vie.aide-precision': "Facultatif : chambre, nom d'une résidence hors du répertoire…",
  'ecran.milieu-de-vie.adresse-d-intervention': "Adresse où l'on intervient",
  'ecran.milieu-de-vie.aide-adresse':
    "Proposée d'après l'adresse de la ressource ou le lieu de prestation de la fiche; modifiable.",
  'ecran.milieu-de-vie.depuis-le': "Depuis le (premier jour où l'usager y vit)",
  'ecran.milieu-de-vie.aide-depuis':
    'Un milieu déclaré au même jour remplace le précédent; un jour à venir annonce un changement.',
  'ecran.milieu-de-vie.enregistrer': 'Enregistrer le milieu de vie',
  'ecran.milieu-de-vie.annuler': 'Annuler',
  'ecran.milieu-de-vie.incomplet': "Choisissez le type de milieu et le jour depuis lequel l'usager y vit.",
  'ecran.milieu-de-vie.declare': 'Milieu de vie déclaré : {{milieu}}.',
  'ecran.milieu-de-vie.historique': 'Historique du milieu de vie',
  'ecran.milieu-de-vie.periode-ouverte': 'Depuis le {{depuis}}',
  'ecran.milieu-de-vie.periode-fermee': 'Du {{depuis}} au {{jusquAu}}',
  'ecran.milieu-de-vie.en-vigueur': 'En vigueur',
  'ecran.milieu-de-vie.a-venir': 'À venir',
  'ecran.milieu-de-vie.remplacee': 'Remplacée par une déclaration du même jour',
  'ecran.milieu-de-vie.declaree-par': 'Déclaré par {{par}} le {{le}}',
  'ecran.milieu-de-vie.aucune-periode': "Aucune déclaration à l'historique.",
  'ecran.milieu-de-vie.indisponible': 'Le milieu de vie ne peut pas être lu pour le moment.',
} as const;

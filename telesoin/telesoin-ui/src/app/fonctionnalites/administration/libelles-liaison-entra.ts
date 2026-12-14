/**
 * Libellés de `liaison-entra.ts` et de `service-liaisons-entra.ts`, par clé du fichier de référence
 * `i18n/interface_fr.properties` (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le
 * serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_LIAISON_ENTRA = {
  'ecran.liaison-entra.titre': 'Préparer la liaison Entra ID',
  'ecran.liaison-entra.explication':
    'Pour une personne qui travaille aussi dans un autre établissement : son identifiant de connexion désigne déjà son compte là-bas. Indiquez ici l’identité Entra ID qui ouvrira ce compte-ci à sa première connexion. Rien n’est accordé de plus : le compte garde ses rôles.',
  'ecran.liaison-entra.chargement': 'Chargement…',
  'ecran.liaison-entra.illisible': 'L’état de la liaison n’a pas pu être lu. Fermez puis rouvrez cette fenêtre.',
  'ecran.liaison-entra.sans-fournisseur':
    'Aucun fournisseur d’identités n’est déclaré pour votre établissement : l’exploitation de la plateforme doit d’abord le déclarer.',
  'ecran.liaison-entra.deja-liee': 'Ce compte est lié à son identité Entra ID depuis le {{le}}. Il n’y a rien à préparer.',
  'ecran.liaison-entra.en-attente': 'Liaison en attente de la première connexion',
  'ecran.liaison-entra.objet-attendu': 'Identifiant d’objet attendu',
  'ecran.liaison-entra.sujet-attendu': 'Sujet attendu',
  'ecran.liaison-entra.preparee-par': 'Préparée par',
  'ecran.liaison-entra.par-le': '{{par}}, le {{le}}',
  'ecran.liaison-entra.expire-le': 'Expire le',
  'ecran.liaison-entra.revoquer': 'Révoquer la liaison préparée',
  'ecran.liaison-entra.objet': 'Identifiant d’objet (Object ID)',
  'ecran.liaison-entra.objet-aide':
    'Dans le centre d’administration Microsoft Entra : Utilisateurs › la personne › Vue d’ensemble, valeur « ID d’objet ». Forme attendue : 8-4-4-4-12 caractères hexadécimaux, par exemple 3f2504e0-4f89-41d3-9a0c-0305e82c3301.',
  'ecran.liaison-entra.objet-invalide':
    'L’identifiant d’objet doit être un GUID : 32 caractères hexadécimaux en groupes de 8-4-4-4-12, par exemple 3f2504e0-4f89-41d3-9a0c-0305e82c3301. Copiez la valeur « ID d’objet » de la fiche de la personne.',
  'ecran.liaison-entra.validite': 'La liaison attend la première connexion de la personne pendant le délai fixé par l’établissement (30 jours par défaut), puis expire.',
  'ecran.liaison-entra.preparer': 'Préparer la liaison',
  'ecran.liaison-entra.liaison-preparee': 'Liaison préparée',
  'ecran.liaison-entra.ouvrira-le-compte': 'L’identité Entra ID saisie ouvrira le compte {{compte}} à sa première connexion.',
  'ecran.liaison-entra.liaison-revoquee': 'Liaison révoquée',
  'ecran.liaison-entra.n-ouvrira-plus': 'Plus aucune identité préparée n’ouvrira le compte {{compte}}.',
  'ecran.liaison-entra.ouvrir': 'Liaison Entra ID',
  'ecran.liaison-entra.badge-en-attente': 'Liaison Entra ID en attente',
} as const;

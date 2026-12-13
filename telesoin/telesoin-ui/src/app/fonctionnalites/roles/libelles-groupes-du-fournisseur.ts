/**
 * Libellés de `groupes-du-fournisseur.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_GROUPES_DU_FOURNISSEUR = {
  'ecran.groupes-du-fournisseur.groupes-du-fournisseur': 'Groupes du fournisseur d’identités',
  'ecran.groupes-du-fournisseur.explication':
    'À la première connexion institutionnelle d’une personne, ses groupes Entra ID proposent des rôles personnalisés. Rien n’est accordé avant votre confirmation, et les rôles ne sont jamais recalculés à partir du jeton aux connexions suivantes.',
  'ecran.groupes-du-fournisseur.correspondances': 'Correspondances entre groupes et rôles',
  'ecran.groupes-du-fournisseur.aucune-correspondance': 'Aucune correspondance déclarée.',
  'ecran.groupes-du-fournisseur.chargement': 'Chargement…',
  'ecran.groupes-du-fournisseur.groupe': 'Groupe (identifiant d’objet)',
  'ecran.groupes-du-fournisseur.nom-du-groupe': 'Nom du groupe',
  'ecran.groupes-du-fournisseur.role-propose': 'Rôle proposé',
  'ecran.groupes-du-fournisseur.declaree': 'Déclarée',
  'ecran.groupes-du-fournisseur.par-le': '{{par}}, {{le}}',
  'ecran.groupes-du-fournisseur.actions': 'Actions',
  'ecran.groupes-du-fournisseur.retirer': 'Retirer',
  'ecran.groupes-du-fournisseur.la-correspondance': 'la correspondance du groupe {{groupe}} vers {{role}}',
  'ecran.groupes-du-fournisseur.declarer-une-correspondance': 'Déclarer une correspondance',
  'ecran.groupes-du-fournisseur.groupe-aide': 'L’identifiant d’objet du groupe dans Entra ID, tel que le jeton le porte.',
  'ecran.groupes-du-fournisseur.choisir-un-role': 'Choisir un rôle personnalisé',
  'ecran.groupes-du-fournisseur.aucun-role-personnalise':
    'Créez d’abord un rôle personnalisé : seuls ceux-ci se proposent par groupe.',
  'ecran.groupes-du-fournisseur.declarer': 'Déclarer la correspondance',
  'ecran.groupes-du-fournisseur.saisissez-le-groupe-et-choisissez-un-role':
    'Saisissez l’identifiant du groupe et choisissez un rôle.',
  'ecran.groupes-du-fournisseur.correspondance-declaree': 'Correspondance déclarée',
  'ecran.groupes-du-fournisseur.le-groupe-proposera': 'Le groupe {{groupe}} proposera le rôle {{role}}.',
  'ecran.groupes-du-fournisseur.correspondance-retiree': 'Correspondance retirée',
  'ecran.groupes-du-fournisseur.le-groupe-ne-proposera-plus': 'Le groupe {{groupe}} ne proposera plus le rôle {{role}}.',
  'ecran.groupes-du-fournisseur.propositions-en-attente': 'Propositions de rôles en attente',
  'ecran.groupes-du-fournisseur.aucune-proposition': 'Aucune proposition en attente.',
  'ecran.groupes-du-fournisseur.compte': 'Compte',
  'ecran.groupes-du-fournisseur.proposee-le': 'Proposée le',
  'ecran.groupes-du-fournisseur.confirmer': 'Confirmer',
  'ecran.groupes-du-fournisseur.refuser': 'Refuser',
  'ecran.groupes-du-fournisseur.le-role-pour': 'le rôle {{role}} pour {{compte}}',
  'ecran.groupes-du-fournisseur.role-attribue': 'Rôle attribué',
  'ecran.groupes-du-fournisseur.a-maintenant-le-role': '{{compte}} a maintenant le rôle {{role}}.',
  'ecran.groupes-du-fournisseur.proposition-refusee': 'Proposition refusée',
  'ecran.groupes-du-fournisseur.n-aura-pas-le-role': '{{compte}} n’aura pas le rôle {{role}}.',
} as const;

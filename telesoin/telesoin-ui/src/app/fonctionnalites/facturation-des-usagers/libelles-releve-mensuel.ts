/**
 * Libellés de `releve-mensuel.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_RELEVE_MENSUEL = {
  'ecran.releve-mensuel.titre': 'Relevé de {{mois}}',
  'ecran.releve-mensuel.provisoire': 'Provisoire — le mois n’est pas clos',
  'ecran.releve-mensuel.clos': 'Clos le {{closLe}} par {{closPar}}',
  'ecran.releve-mensuel.contexte':
    'Année {{annee}} du contrat · grille de prix version {{version}} · {{modele}}',
  'ecran.releve-mensuel.modele-usagers': 'licences par usager (items 11 et 12)',
  'ecran.releve-mensuel.modele-utilisateurs': 'licences par utilisateur (items 5 à 10)',
  'ecran.releve-mensuel.effectifs': 'Usagers suivis dans le mois',
  'ecran.releve-mensuel.legende-effectifs': 'Usagers suivis : au début, nouveaux, terminés, à la fin',
  'ecran.releve-mensuel.actifs-au-debut': 'Actifs au début',
  'ecran.releve-mensuel.nouveaux': 'Nouveaux',
  'ecran.releve-mensuel.termines': 'Terminés',
  'ecran.releve-mensuel.actifs-a-la-fin': 'Actifs à la fin',
  'ecran.releve-mensuel.bascules': 'Passés au long terme',
  'ecran.releve-mensuel.facturation': 'Facturation par type de suivi',
  'ecran.releve-mensuel.legende-facturation':
    'Facturation du mois par type de suivi, et cumul de l’année du contrat contre le volume du bordereau',
  'ecran.releve-mensuel.type': 'Type de suivi',
  'ecran.releve-mensuel.court-terme': 'Court terme (item 12)',
  'ecran.releve-mensuel.long-terme': 'Long terme (item 11)',
  'ecran.releve-mensuel.facturables': 'Facturables',
  'ecran.releve-mensuel.cout-unitaire': 'Coût unitaire annuel',
  'ecran.releve-mensuel.montant-du-mois': 'Montant du mois',
  'ecran.releve-mensuel.cumul': 'Cumul usagers-mois',
  'ecran.releve-mensuel.volume': 'Volume annuel',
  'ecran.releve-mensuel.consommation': 'Consommation',
  'ecran.releve-mensuel.ecart': 'Écart au prorata',
  'ecran.releve-mensuel.alerte': 'Seuil d’alerte dépassé',
  'ecran.releve-mensuel.sans-alerte': 'Dans le volume',
  'ecran.releve-mensuel.non-renseigne': '—',
  'ecran.releve-mensuel.montant': '{{montant}} $',
  'ecran.releve-mensuel.pourcentage': '{{valeur}} %',
  'ecran.releve-mensuel.montant-total': 'Montant du mois',
  'ecran.releve-mensuel.total-des-avoirs': 'Avoirs',
  'ecran.releve-mensuel.montant-net': 'Montant net',
  'ecran.releve-mensuel.sans-montant':
    'Ce relevé ne porte pas de montant : le modèle de licence du contrat n’est pas facturé à l’usager.',
  'ecran.releve-mensuel.empreinte': 'Empreinte SHA-256 du relevé clos',
  'ecran.releve-mensuel.integre': 'Empreinte vérifiée : le relevé n’a pas changé depuis sa clôture.',
  'ecran.releve-mensuel.altere':
    'Empreinte non concordante : le relevé a changé depuis sa clôture. Signalez-le au soutien de la plateforme.',
  'ecran.releve-mensuel.avoirs': 'Avoirs émis',
  'ecran.releve-mensuel.legende-avoirs': 'Avoirs émis sur le relevé clos, du premier au dernier',
  'ecran.releve-mensuel.numero': 'Numéro',
  'ecran.releve-mensuel.motif': 'Motif',
  'ecran.releve-mensuel.emis': 'Émis le',
  'ecran.releve-mensuel.emis-par': 'Émis par',
  'ecran.releve-mensuel.aucun-avoir': 'Aucun avoir émis sur ce mois.',
} as const;

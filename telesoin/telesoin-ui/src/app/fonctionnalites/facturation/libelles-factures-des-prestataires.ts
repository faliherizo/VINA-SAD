/**
 * Libellés de `factures-des-prestataires.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_FACTURES_DES_PRESTATAIRES = {
  'ecran.factures-des-prestataires.factures-des-prestataires': 'Factures des prestataires',
  'ecran.factures-des-prestataires.chaque-ligne-facturee-est-rapprochee':
    "Chaque ligne facturée est rapprochée de l'entente et de son tarif, du mandat confié et du service réalisé. Une facture s'approuve — avec un motif si des écarts demeurent — ou se conteste.",
  'ecran.factures-des-prestataires.choix-du-prestataire': 'Choix du prestataire',
  'ecran.factures-des-prestataires.prestataire': 'Prestataire',
  'ecran.factures-des-prestataires.choisir': 'Choisir…',
  'ecran.factures-des-prestataires.tarifs-des-ententes': 'Tarifs des ententes',
  'ecran.factures-des-prestataires.aucun-tarif-chaque-ligne-facturee-sera':
    'Aucun tarif : chaque ligne facturée sera « sans tarif ».',
  'ecran.factures-des-prestataires.au': 'au {{au}}',
  'ecran.factures-des-prestataires.par-heure': '{{nomDuService}} : {{dollars}} par heure, du {{du}}{{au}}',
  'ecran.factures-des-prestataires.par-visite': '{{nomDuService}} : {{dollars}} par visite, du {{du}}{{au}}',
  'ecran.factures-des-prestataires.entente': 'Entente',
  'ecran.factures-des-prestataires.service': 'Service',
  'ecran.factures-des-prestataires.unite': 'Unité',
  'ecran.factures-des-prestataires.heure': 'Heure',
  'ecran.factures-des-prestataires.visite': 'Visite',
  'ecran.factures-des-prestataires.prix-unitaire': 'Prix unitaire ($)',
  'ecran.factures-des-prestataires.a-compter': 'À compter du',
  'ecran.factures-des-prestataires.ajouter-le-tarif': 'Ajouter le tarif',
  'ecran.factures-des-prestataires.importer-une-facture': 'Importer une facture',
  'ecran.factures-des-prestataires.numero-de-la-facture': 'Numéro de la facture',
  'ecran.factures-des-prestataires.periode': 'Période du',
  'ecran.factures-des-prestataires.au-2': 'au',
  'ecran.factures-des-prestataires.importer-et-rapprocher': 'Importer et rapprocher',
  'ecran.factures-des-prestataires.factures-recues': 'Factures reçues',
  'ecran.factures-des-prestataires.aucune-facture-recue': 'Aucune facture reçue.',
  'ecran.factures-des-prestataires.facture': 'Facture {{numero}}',
  'ecran.factures-des-prestataires.approuvee': 'Approuvée.',
  'ecran.factures-des-prestataires.contestee': 'Contestée.',
  'ecran.factures-des-prestataires.a-decider': 'À décider.',
  'ecran.factures-des-prestataires.du-au-ligne-s-en-ecart':
    ', du {{du}} au {{au}} : {{dollars}} — {{lignesEnEcart}} ligne(s) en écart sur {{lignes}} ({{dollars2}}). {{decision}}',
  'ecran.factures-des-prestataires.detail': 'Détail',
  'ecran.factures-des-prestataires.facture-rapprochement': 'Facture {{numero}} : rapprochement',
  'ecran.factures-des-prestataires.ligne': 'Ligne',
  'ecran.factures-des-prestataires.nam': 'NAM',
  'ecran.factures-des-prestataires.jour': 'Jour',
  'ecran.factures-des-prestataires.quantite': 'Quantité',
  'ecran.factures-des-prestataires.facture-2': 'Facturé',
  'ecran.factures-des-prestataires.au-tarif': 'Au tarif',
  'ecran.factures-des-prestataires.ecarts': 'Écarts',
  'ecran.factures-des-prestataires.concorde': 'Concorde',
  'ecran.factures-des-prestataires.approuvee-2': 'Approuvée par {{decideePar}}{{motif}}.',
  'ecran.factures-des-prestataires.contestee-2': 'Contestée par {{decideePar}}{{motif}}.',
  'ecran.factures-des-prestataires.decision': 'Décision',
  'ecran.factures-des-prestataires.approuver': 'Approuver',
  'ecran.factures-des-prestataires.contester': 'Contester',
  'ecran.factures-des-prestataires.motif': 'Motif',
  'ecran.factures-des-prestataires.decider': 'Décider',
  'ecran.factures-des-prestataires.tarif-ajoute': 'Tarif ajouté',
  'ecran.factures-des-prestataires.par-heure-2': '{{dollars}} par heure.',
  'ecran.factures-des-prestataires.par-visite-2': '{{dollars}} par visite.',
  'ecran.factures-des-prestataires.facture-rapprochee': 'Facture rapprochée',
  'ecran.factures-des-prestataires.ligne-s-en-ecart': '{{lignesEnEcart}} ligne(s) en écart sur {{lignes}}.',
  'ecran.factures-des-prestataires.ecart-usager-inconnu':
    "Aucun usager de l'établissement ne porte ce NAM",
  'ecran.factures-des-prestataires.ecart-service-inconnu':
    'Code de service inconnu',
  'ecran.factures-des-prestataires.ecart-hors-entente':
    'Service hors de toute entente en vigueur avec le prestataire',
  'ecran.factures-des-prestataires.ecart-non-autorise':
    'Aucun mandat du prestataire pour cet usager et ce service ce jour-là',
  'ecran.factures-des-prestataires.ecart-non-realise':
    'Aucun service réalisé pour cet usager, ce service et ce jour',
  'ecran.factures-des-prestataires.ecart-realise-hors-mandat':
    'Réalisé hors mandat du prestataire : rendu ce jour-là, mais pas par le prestataire sous son mandat',
  'ecran.factures-des-prestataires.ecart-quantite-excedentaire':
    'Quantité facturée au-delà de la quantité réalisée',
  'ecran.factures-des-prestataires.ecart-tarif-absent':
    'Aucun tarif en vigueur pour ce service',
  'ecran.factures-des-prestataires.ecart-montant-hors-tarif':
    "Montant différent de la quantité au tarif de l'entente",
  'ecran.factures-des-prestataires.ecart-unite-differente':
    'Unité facturée différente de celle du tarif',
  'ecran.factures-des-prestataires.ecart-en-double':
    'Service déjà facturé pour cet usager et ce jour',
} as const;

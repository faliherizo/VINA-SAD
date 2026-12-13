/**
 * Langues de l'interface (critère 1.2, ADR-0108).
 *
 * <p>Le français est la langue de la plateforme (Charte de la langue française, Contrat 10.03);
 * l'anglais est offert à qui le choisit. Les libellés de chaque langue viennent du serveur
 * (`i18n/interface_<langue>.properties`, surchargés par l'établissement), avec repli sur le français.
 */

export type CodeDeLangue = 'fr' | 'en';

export const FRANCAIS: CodeDeLangue = 'fr';

/** Une langue offerte, nommée dans sa propre langue : c'est ainsi qu'on la reconnaît (WCAG 3.1.2). */
export interface LangueOfferte {
  readonly code: CodeDeLangue;
  readonly nom: string;
}

export const LANGUES_OFFERTES: readonly LangueOfferte[] = [
  { code: 'fr', nom: 'Français' },
  { code: 'en', nom: 'English' },
];

/** Où le choix est retenu, d'une connexion à l'autre, dans ce navigateur. */
const PREFERENCE = 'telesoin.langue';

/** La langue retenue dans ce navigateur, le français à défaut — ou si le stockage est refusé. */
export function languePreferee(): CodeDeLangue {
  try {
    const retenue = localStorage.getItem(PREFERENCE);
    return LANGUES_OFFERTES.find((langue) => langue.code === retenue)?.code ?? FRANCAIS;
  } catch {
    return FRANCAIS;
  }
}

export function memoriserLaLangue(langue: CodeDeLangue): void {
  try {
    localStorage.setItem(PREFERENCE, langue);
  } catch {
    // Navigation privée ou stockage refusé : le choix vaut pour cette session seulement.
  }
}

/** L'autre langue offerte : celle que propose le sélecteur. */
export function autreLangue(langue: CodeDeLangue): LangueOfferte {
  return LANGUES_OFFERTES.find((offerte) => offerte.code !== langue) ?? LANGUES_OFFERTES[0];
}

/**
 * Écrans dont chaque texte visible passe par une clé, par adresse, avec le fichier de leur gabarit
 * (relatif à `src/app`).
 *
 * <p>Sur ces écrans, le contenu principal annonce la langue servie; sur les autres, il annonce le
 * français, qu'il affiche encore (WCAG 3.1.1 et 3.1.2) : la coquille traduite n'y fait pas mentir le
 * contenu. Un écran qui affiche un document servi dans la langue choisie, avec repli français par page (mode
 * d'emploi, ADR-0122), y figure : chaque page en repli annonce elle-même sa langue.
 * `outils/verifier-libelles.mjs` refuse qu'un fichier listé ici garde un texte en dur.
 */
export const ECRANS_TRADUITS: ReadonlyMap<string, string> = new Map([
  ['/accueil', 'fonctionnalites/accueil/accueil.ts'],
  ['/rubriques/:cle', 'coquille/page-de-rubrique.ts'],
  ['/administration', 'fonctionnalites/administration/administration.ts'],
  ['/aide', 'fonctionnalites/aide/aide.ts'],
  ['/agenda/occurrences/:occurrence/service-rendu', 'fonctionnalites/services-rendus/occurrence-a-rendre.ts'],
  ['/suivi-des-interventions', 'fonctionnalites/services-rendus/suivi-des-interventions.ts'],
  ['/factures-des-prestataires', 'fonctionnalites/facturation/factures-des-prestataires.ts'],
  ['/activation', 'fonctionnalites/activation/activation.ts'],
  ['/demande-d-acces', 'fonctionnalites/demande-d-acces/demande-d-acces.ts'],
  ['/demandes-d-acces-au-portail', 'fonctionnalites/demandes-d-acces/demandes-d-acces-au-portail.ts'],
  ['/agenda', 'fonctionnalites/planification/agenda.ts'],
  ['/changements-de-situation', 'fonctionnalites/interfaces/changements-de-situation.ts'],
  ['/faits-iclsc', 'fonctionnalites/interfaces/faits-iclsc.ts'],
  ['/charge-de-travail', 'fonctionnalites/charges/charge-de-travail.ts'],
  ['/charges-de-cas', 'fonctionnalites/charges/charges-de-cas.ts'],
  ['/clients-externes', 'fonctionnalites/clients-externes/clients-externes.ts'],
  ['/regles-des-types-de-partenaires', 'fonctionnalites/partenaires/regles-des-types-de-partenaires.ts'],
  ['/cohorte', 'fonctionnalites/cohorte/cohorte.ts'],
  ['/connexion', 'fonctionnalites/connexion/connexion.ts'],
  ['/consentements', 'fonctionnalites/consentements/consentements.ts'],
  ['/conservation', 'fonctionnalites/conservation/conservation.ts'],
  ['/console-objets', 'fonctionnalites/console-objets/console-objets.ts'],
  ['/constructeur-de-rapports', 'fonctionnalites/rapports/constructeur-de-rapports.ts'],
  ['/continuite', 'fonctionnalites/planification/continuite.ts'],
  ['/cycles-de-vie', 'fonctionnalites/cycles-de-vie/cycles-de-vie.ts'],
  ['/demandes', 'fonctionnalites/demandes/demandes.ts'],
  ['/formats-de-factures', 'fonctionnalites/facturation/formats-de-factures.ts'],
  ['/demandes-de-soutien', 'fonctionnalites/billetterie/demandes-de-soutien.ts'],
  ['/demandes/:identifiant', 'fonctionnalites/demandes/demande.ts'],
  ['/demandes/listes-d-attente', 'fonctionnalites/demandes/listes-d-attente.ts'],
  ['/demandes/orientations', 'fonctionnalites/demandes/demandes.ts'],
  ['/destructions', 'fonctionnalites/destructions/destructions.ts'],
  ['/dictionnaire-de-donnees', 'fonctionnalites/rapports/dictionnaire-de-donnees.ts'],
  ['/dictionnaire-des-interventions', 'fonctionnalites/dictionnaire-des-interventions/dictionnaire-des-interventions.ts'],
  ['/disponibilites-de-l-equipe', 'fonctionnalites/horaires/disponibilites-de-l-equipe.ts'],
  ['/donnees', 'fonctionnalites/donnees/donnees.ts'],
  ['/doublons-d-usagers', 'fonctionnalites/registre/doublons-d-usagers.ts'],
  ['/imports-rsipa', 'fonctionnalites/registre/imports-rsipa.ts'],
  ['/evenements-de-securite', 'fonctionnalites/evenements-de-securite/evenements-de-securite.ts'],
  ['/exploitation', 'fonctionnalites/exploitation/exploitation.ts'],
  ['/exploitation/billetterie', 'fonctionnalites/billetterie/billetterie-exploitation.ts'],
  ['/exploitation/destructions', 'fonctionnalites/destructions/exploitation-destructions.ts'],
  ['/exploitation/evenements-de-securite', 'fonctionnalites/evenements-de-securite/exploitation-securite.ts'],
  ['/exploitation/incidents', 'fonctionnalites/exploitation/incidents-exploitation.ts'],
  ['/exploitation/journal', 'fonctionnalites/exploitation/journal-exploitation.ts'],
  ['/exploitation/vue-d-ensemble', 'fonctionnalites/exploitation/vue-d-ensemble.ts'],
  ['/exploitation/lecture-analytique', 'fonctionnalites/exploitation/lecture-analytique.ts'],
  ['/exploitation/modeles-de-parametrage', 'fonctionnalites/modeles/modeles.ts'],
  ['/exploitation/modules', 'fonctionnalites/catalogue-modules/catalogue-modules.ts'],
  ['/exploitation/notes-de-version', 'fonctionnalites/exploitation/notes-de-version.ts'],
  ['/exploitation/soutien', 'fonctionnalites/soutien/soutien-exploitation.ts'],
  ['/exploitation/tentatives-sur-compte-inconnu', 'fonctionnalites/exploitation/tentatives-compte-inconnu.ts'],
  ['/exploitation/travaux-planifies', 'fonctionnalites/exploitation/travaux-planifies.ts'],
  ['/exploitation/jours-feries', 'fonctionnalites/exploitation/jours-feries.ts'],
  ['/extraction', 'fonctionnalites/extraction/extraction.ts'],
  ['/gouvernance-ia', 'fonctionnalites/gouvernance-ia/gouvernance-ia.ts'],
  ['/fin-de-contrat', 'fonctionnalites/fin-de-contrat/accuse-de-reception.ts'],
  ['/horaire-des-rappels', 'fonctionnalites/rappels/reglage-rappels.ts'],
  ['/horaires', 'fonctionnalites/horaires/horaires.ts'],
  ['/import-de-demarrage', 'fonctionnalites/import-de-demarrage/import-de-demarrage.ts'],
  ['/integration', 'fonctionnalites/integration/integration.ts'],
  ['/interfaces', 'fonctionnalites/interfaces/suivi-des-interfaces.ts'],
  ['/interpretations', 'fonctionnalites/interpretation/file-interpretation.ts'],
  ['/interpretations/:identifiant', 'fonctionnalites/interpretation/lecture-interpretation.ts'],
  ['/journal', 'fonctionnalites/journal/journal.ts'],
  ['/lancement-contextuel', 'fonctionnalites/registre/lancement-contextuel.ts'],
  ['/libelles-de-l-interface', 'fonctionnalites/libelles/libelles-de-l-interface.ts'],
  ['/listes-d-attente', 'fonctionnalites/demandes/listes-d-attente.ts'],
  ['/mandats-partenaires', 'fonctionnalites/partenaires/mandats-des-partenaires.ts'],
  ['/mes-acces', 'fonctionnalites/mes-acces/mes-acces.ts'],
  ['/messagerie', 'fonctionnalites/messagerie/messagerie.ts'],
  ['/echanges', 'fonctionnalites/echanges/echanges-securises.ts'],
  ['/messages', 'fonctionnalites/messages/avis-reunis.ts'],
  ['/mon-compte', 'fonctionnalites/mon-compte/mon-compte.ts'],
  ['/mon-espace/:identifiant', 'fonctionnalites/espace-usager/espace-usager.ts'],
  ['/mon-horaire', 'fonctionnalites/horaires/mon-horaire.ts'],
  ['/mon-suivi', 'fonctionnalites/espace-usager/mon-suivi.ts'],
  ['/nouveautes', 'fonctionnalites/nouveautes/nouveautes.ts'],
  ['/objets-connectes', 'fonctionnalites/objets-connectes/objets-connectes.ts'],
  ['/organisation', 'fonctionnalites/organisation/organisation.ts'],
  ['/parametres', 'fonctionnalites/parametres/parametres.ts'],
  ['/parametres-locaux', 'fonctionnalites/parametres-locaux/parametres-locaux.ts'],
  ['/parc', 'fonctionnalites/parc/parc.ts'],
  ['/partenaires', 'fonctionnalites/partenaires/repertoire-des-partenaires.ts'],
  ['/plans-d-intervention', 'fonctionnalites/plans-d-intervention/plans-d-intervention.ts'],
  ['/portail-partenaire', 'fonctionnalites/partenaires/portail-partenaire.ts'],
  ['/protocoles', 'fonctionnalites/protocoles/protocoles.ts'],
  ['/questionnaires', 'fonctionnalites/questionnaires/questionnaires.ts'],
  ['/rapports', 'fonctionnalites/rapports/rapports.ts'],
  ['/rapports/cibles', 'fonctionnalites/rapports/cibles-d-indicateurs.ts'],
  ['/parametrage/types-de-plan', 'fonctionnalites/administration-et-parametrage/types-de-plan.ts'],
  ['/rubriques/administration', 'fonctionnalites/administration-et-parametrage/page-de-l-administration.ts'],
  ['/rattachements', 'fonctionnalites/rattachements/rattachements.ts'],
  ['/referentiels', 'fonctionnalites/referentiels/referentiels.ts'],
  ['/registre-usagers', 'fonctionnalites/registre/registre.ts'],
  ['/regles-de-consignation', 'fonctionnalites/regles-de-consignation/regles-de-consignation.ts'],
  ['/roles', 'fonctionnalites/roles/roles.ts'],
  ['/routes', 'fonctionnalites/planification/routes.ts'],
  ['/second-facteur-requis', 'fonctionnalites/mon-compte/second-facteur-requis.ts'],
  ['/services-rendus', 'fonctionnalites/services-rendus/services-rendus.ts'],
  ['/services-rendus/corrections', 'fonctionnalites/services-rendus/corrections-a-approuver.ts'],
  ['/services-rendus/suivi-des-interventions', 'fonctionnalites/services-rendus/suivi-des-interventions.ts'],
  ['/services-rendus/factures-des-prestataires', 'fonctionnalites/facturation/factures-des-prestataires.ts'],
  ['/signatures', 'fonctionnalites/signatures/signatures.ts'],
  ['/signatures/regles', 'fonctionnalites/signatures/regles-de-signature.ts'],
  ['/soutien', 'fonctionnalites/soutien/soutien.ts'],
  ['/super-administration', 'fonctionnalites/super-administration/super-administration.ts'],
  ['/tableau-bord', 'fonctionnalites/tableau-bord/tableau-bord.ts'],
  ['/tableaux-de-bord', 'fonctionnalites/tableaux-de-bord/tableaux-de-bord.ts'],
  ['/taches', 'fonctionnalites/taches/taches.ts'],
  ['/taches/:tache/reconciliation', 'fonctionnalites/taches/reconciliation-de-saisie.ts'],
  ['/usagers/:identifiant', 'fonctionnalites/espace-du-dossier/espace-du-dossier.ts'],
  ['/usagers/:identifiant/apercu', 'fonctionnalites/espace-du-dossier/apercu-du-dossier.ts'],
  ['/usagers/:identifiant/documents', 'fonctionnalites/espace-du-dossier/onglet-documents.ts'],
  ['/usagers/:identifiant/partenaires', 'fonctionnalites/espace-du-dossier/onglet-de-renvoi.ts'],
  ['/usagers/:identifiant/plans', 'fonctionnalites/espace-du-dossier/onglet-plans.ts'],
  ['/usagers/:identifiant/services', 'fonctionnalites/espace-du-dossier/onglet-de-renvoi.ts'],
  ['/usagers/:identifiant/chronologie', 'fonctionnalites/fiche-usager/dossier-chronologique.ts'],
  ['/usagers/:identifiant/fiche', 'fonctionnalites/fiche-usager/fiche-usager.ts'],
  ['/usagers/:identifiant/fiche/historique', 'fonctionnalites/fiche-usager/historique-de-la-fiche.ts'],
  ['/usagers/:identifiant/historique', 'fonctionnalites/fiche-usager/dossier-chronologique.ts'],
  ['/usagers/:identifiant/notes-et-formulaires', 'fonctionnalites/dossier-usager/dossier-usager.ts'],
  ['/usagers/:identifiant/sante', 'fonctionnalites/espace-du-dossier/onglet-sante.ts'],
  ['/utilisation', 'fonctionnalites/utilisation/utilisation.ts'],
]);

/** La langue du contenu principal à cette adresse, la langue servie étant celle-ci. */
export function langueDuContenu(chemin: string, servie: CodeDeLangue): CodeDeLangue {
  return estTraduit(chemin.split(/[?#]/)[0] ?? '') ? servie : FRANCAIS;
}

/** Vrai si l'adresse est celle d'un écran traduit; `:parametre` tient lieu d'un segment quelconque. */
function estTraduit(adresse: string): boolean {
  if (ECRANS_TRADUITS.has(adresse)) return true;
  const segments = adresse.split('/');
  return [...ECRANS_TRADUITS.keys()].some((route) => {
    const attendus = route.split('/');
    return (
      attendus.length === segments.length &&
      attendus.every((attendu, rang) => (attendu.startsWith(':') ? segments[rang] !== '' : attendu === segments[rang]))
    );
  });
}

import { Page, Route } from '@playwright/test';

/**
 * Doublure des consentements par finalité (lot 10, critère 16.18, ADR-0028) : les cinq finalités semées
 * par le serveur, les moyens de recueil, et un historique propre à la page que les déclarations
 * allongent et que les lectures relisent — comme le serveur.
 *
 * <p>Les règles d'enchaînement sont celles du domaine (HistoriqueDuConsentement) : un accord en vigueur
 * se révoque, un refus ne se répète pas, la version du texte est exigée d'un accord ou d'un refus.
 * L'état et l'effet se recalculent comme le fait FinaliteDeConsentement.
 */

type Nature = 'ACCORD' | 'REFUS' | 'REVOCATION';
type Etat = 'NON_DECLARE' | 'ACCORDE' | 'REFUSE' | 'REVOQUE';

interface Declaration {
  identifiant: string;
  rang: number;
  nature: Nature;
  survenueA: string;
  recueilliPar: string;
  moyen: string;
  versionDuTexte: string | null;
  motif: string | null;
}

interface Finalite {
  identifiant: string;
  libelle: string;
  traitement: string;
  traitementEnClair: string;
  consentementExige: boolean;
}

const FINALITES: readonly Finalite[] = [
  { identifiant: '00000075-0000-4000-8000-000000000001', libelle: 'Communications (rappels par courriel ou SMS)', traitement: 'COMMUNICATIONS', traitementEnClair: 'l\'envoi de communications à l\'usager', consentementExige: false },
  { identifiant: '00000075-0000-4000-8000-000000000002', libelle: 'Portail de l\'usager', traitement: 'PORTAIL', traitementEnClair: 'l\'usage du portail par l\'usager', consentementExige: false },
  { identifiant: '00000075-0000-4000-8000-000000000003', libelle: 'Recherche', traitement: 'RECHERCHE', traitementEnClair: 'l\'utilisation des renseignements à des fins de recherche', consentementExige: true },
  { identifiant: '00000075-0000-4000-8000-000000000004', libelle: 'Objets connectés', traitement: 'OBJETS_CONNECTES', traitementEnClair: 'la collecte de mesures par un objet connecté', consentementExige: false },
  { identifiant: '00000075-0000-4000-8000-000000000005', libelle: 'Partage avec les partenaires du réseau (RI, RPA…)', traitement: 'PARTENAIRES', traitementEnClair: 'l\'accès d\'un partenaire du réseau au dossier', consentementExige: false },
];

const MOYENS = [
  { id: '00000076-0000-4000-8000-000000000001', code: 'VERBAL_EN_PERSONNE', libelle: 'Verbalement, en personne', libelleFrancais: 'Verbalement, en personne', ordre: 0, active: true },
  { id: '00000076-0000-4000-8000-000000000002', code: 'VERBAL_AU_TELEPHONE', libelle: 'Verbalement, au téléphone', libelleFrancais: 'Verbalement, au téléphone', ordre: 1, active: true },
  { id: '00000076-0000-4000-8000-000000000003', code: 'ECRIT_SIGNE', libelle: 'Formulaire écrit signé', libelleFrancais: 'Formulaire écrit signé', ordre: 2, active: true },
];

function etatApres(nature: Nature | undefined): Etat {
  switch (nature) {
    case 'ACCORD':
      return 'ACCORDE';
    case 'REFUS':
      return 'REFUSE';
    case 'REVOCATION':
      return 'REVOQUE';
    default:
      return 'NON_DECLARE';
  }
}

function admis(finalite: Finalite, etat: Etat): boolean {
  return etat === 'ACCORDE' || (etat === 'NON_DECLARE' && !finalite.consentementExige);
}

/** Le refus que le serveur opposerait à cet enchaînement, ou null. */
function refus(etat: Etat, nature: Nature, version: string | null, derniere?: Declaration): string | null {
  if (nature !== 'REVOCATION' && !version) {
    return 'La version du texte présenté à l\'usager est obligatoire pour un accord ou un refus : c\'est sur ce texte qu\'il s\'est prononcé.';
  }
  if (nature === 'ACCORD' && etat === 'ACCORDE' && derniere?.versionDuTexte === version) {
    return 'L\'usager a déjà consenti à cette finalité sur cette version du texte.';
  }
  if (nature === 'REFUS' && etat === 'ACCORDE') {
    return 'Un consentement accordé ne se refuse pas : il se révoque, ce qui garde la trace de ce qui est retiré.';
  }
  if (nature === 'REFUS' && etat === 'REFUSE') {
    return 'Le refus de l\'usager est déjà consigné pour cette finalité.';
  }
  if (nature === 'REVOCATION' && etat !== 'ACCORDE') {
    return 'Aucun consentement accordé n\'est en vigueur pour cette finalité : il n\'y a rien à révoquer.';
  }
  return null;
}

export async function simulerLesConsentementsParFinalite(page: Page): Promise<void> {
  // Un accord déjà consigné pour la première fiche du registre simulé : l'historique a de quoi se lire.
  const historiques = new Map<string, Declaration[]>([
    [`9629ae7d-c43e-47d5-bb40-74b3af9d01a8/${FINALITES[3].identifiant}`, [{
      identifiant: '00000077-0000-4000-8000-000000000001', rang: 1, nature: 'ACCORD', survenueA: '2026-10-02T15:30:00Z',
      recueilliPar: 'inf.tremblay', moyen: MOYENS[2].libelle, versionDuTexte: 'Formulaire F-12, version 3', motif: null,
    }]],
  ]);
  let compteur = 1;

  const lignes = (usager: string, finalite: Finalite): Declaration[] => historiques.get(`${usager}/${finalite.identifiant}`) ?? [];
  const vue = (usager: string) => FINALITES.map((finalite) => {
    const historique = [...lignes(usager, finalite)].sort((a, b) => b.rang - a.rang);
    const etat = etatApres(historique[0]?.nature);
    return { ...finalite, active: true, etat, admis: admis(finalite, etat), historique };
  });

  await page.route('**/api/referentiels/moyen-de-recueil-du-consentement', async (route) => {
    await route.fulfill({ json: MOYENS });
  });

  await page.route('**/api/registre-usagers/*/consentements-par-finalite', async (route: Route) => {
    const usager = new URL(route.request().url()).pathname.split('/').at(-2)!;
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: vue(usager) });
      return;
    }
    const corps = route.request().postDataJSON() as { finalite: string; nature: Nature; moyen: string; versionDuTexte?: string; motif?: string };
    const finalite = FINALITES.find((candidate) => candidate.identifiant === corps.finalite);
    const moyen = MOYENS.find((candidat) => candidat.id === corps.moyen);
    if (!finalite || !moyen || !corps.nature) {
      await route.fulfill({ status: 400, contentType: 'application/problem+json', json: { title: 'Requête invalide', status: 400, detail: 'Indiquez la déclaration, sa finalité et le moyen de recueil.' } });
      return;
    }
    const existantes = lignes(usager, finalite);
    const derniere = existantes.at(-1);
    const version = corps.versionDuTexte?.trim() || null;
    const motifDuRefus = refus(etatApres(derniere?.nature), corps.nature, version, derniere);
    if (motifDuRefus) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail: motifDuRefus } });
      return;
    }
    compteur++;
    historiques.set(`${usager}/${finalite.identifiant}`, [...existantes, {
      identifiant: `00000077-0000-4000-8000-${String(compteur).padStart(12, '0')}`, rang: existantes.length + 1,
      nature: corps.nature, survenueA: '2026-11-19T15:00:00Z', recueilliPar: 'inf.tremblay', moyen: moyen.libelle,
      versionDuTexte: corps.nature === 'REVOCATION' ? null : version, motif: corps.motif?.trim() || null,
    }]);
    await route.fulfill({ status: 201, json: { identifiant: String(compteur), message: 'Déclaration consignée.' } });
  });
}

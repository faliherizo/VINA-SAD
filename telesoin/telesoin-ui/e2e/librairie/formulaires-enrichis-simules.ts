import { Page, Route } from '@playwright/test';

import { DefinitionEvaluee, QuestionEvaluee, evaluerFormulaire } from '../../src/app/partage/evaluation-formulaire';
import { lireJour } from '../../src/app/partage/expressions';

/**
 * Doublure du moteur de formulaires enrichi (lot A3, critères 4.3, 4.4, 4.5, 4.9 et 4.10, ADR-0032) :
 * formulaires applicables selon le contexte, saisie progressive préremplie avec sa provenance,
 * sauvegarde, reprise, finalisation revalidée, abandon; côté conception, sources, dimensions,
 * structure, applicabilité, essai et retrait.
 *
 * <p>La finalisation et l'essai évaluent avec l'évaluateur du navigateur — le même algorithme que le
 * serveur, prouvé par les cas partagés —, de sorte que la doublure refuse ce que le serveur refuserait.
 */

export const USAGER_DES_FORMULAIRES = '44444444-4444-4444-8444-444444444444';
export const AUJOURDHUI = '2026-11-19';

type Question = QuestionEvaluee & { readonly source?: string | null; readonly [propriete: string]: unknown };
type Formulaire = Omit<DefinitionEvaluee, 'questions'> & {
  code: string;
  numeroVersion: number;
  titre: string;
  questions: readonly Question[];
  contextes?: readonly string[];
};

/** Évaluation des plaies : sections, groupe répétable, calcul, date, choix multiple, préremplissage. */
export const SUIVI_DES_PLAIES: Formulaire = {
  code: 'SUIVI-PLAIES',
  numeroVersion: 1,
  titre: 'Suivi des plaies à domicile',
  contextes: ['DOMICILE'],
  sections: [
    { code: 'IDENTITE', libelle: 'Identité', repetable: false, maximum: 1 },
    { code: 'PLAIES', libelle: 'Plaies', repetable: true, maximum: 3 },
  ],
  validations: [
    {
      code: 'SURFACE-BORNEE',
      expression: 'somme(SURFACE) <= 30',
      message: 'La surface totale dépasse 30 cm² : vérifiez la surface de chaque plaie.',
      codeQuestion: 'TOTAL',
    },
  ],
  questions: [
    { code: 'NAISSANCE', libelle: 'Date de naissance', aide: null, type: 'DATE', choix: [], obligatoire: true, condition: null, section: 'IDENTITE', source: 'USAGER.DATE_DE_NAISSANCE' },
    { code: 'ALLERGIES', libelle: 'Allergies connues', aide: null, type: 'TEXTE', choix: [], obligatoire: false, condition: null, section: 'IDENTITE', source: 'SANTE.ALLERGIES' },
    { code: 'AGE', libelle: 'Âge', aide: null, type: 'CALCUL', choix: [], obligatoire: false, condition: null, section: 'IDENTITE', calcul: 'annees(NAISSANCE, aujourdhui())' },
    { code: 'SIEGE', libelle: 'Siège de la plaie', aide: null, type: 'TEXTE', choix: [], obligatoire: true, condition: null, section: 'PLAIES' },
    { code: 'SURFACE', libelle: 'Surface (cm²)', aide: null, type: 'NUMERIQUE', choix: [], obligatoire: false, condition: null, section: 'PLAIES' },
    {
      code: 'SIGNES', libelle: 'Signes observés', aide: null, type: 'CHOIX_MULTIPLE', obligatoire: false, condition: null,
      choix: [{ code: 'ROUGEUR', libelle: 'Rougeur' }, { code: 'ECOULEMENT', libelle: 'Écoulement' }],
    },
    { code: 'TOTAL', libelle: 'Surface totale (cm²)', aide: null, type: 'CALCUL', choix: [], obligatoire: false, condition: null, calcul: 'somme(SURFACE)' },
    { code: 'AVIS', libelle: 'Avis demandé au médecin', aide: null, type: 'TEXTE', choix: [], obligatoire: true, condition: null, afficherSi: "contient(SIGNES, 'ECOULEMENT')" },
  ],
};

const SOURCES: Record<string, { libelle: string; valeur: string; date: string }> = {
  'USAGER.DATE_DE_NAISSANCE': { libelle: "Date de naissance (fiche de l'usager)", valeur: '1940-03-01', date: '2026-01-05T14:00:00Z' },
  'SANTE.ALLERGIES': { libelle: "Allergies et intolérances (dossier de santé, lu à l'ouverture)", valeur: 'Pénicilline', date: '2026-11-19T13:00:00Z' },
};

const JOUR = (lireJour(AUJOURDHUI) as { valeur: number }).valeur;

function sansSections(formulaire: Formulaire) {
  const { contextes, ...publie } = formulaire;
  void contextes;
  return publie;
}

async function refuser(route: Route, detail: string): Promise<void> {
  await route.fulfill({ status: 422, contentType: 'application/problem+json', json: { title: 'Règle métier', status: 422, detail } });
}

/**
 * Branche la doublure. {@code offerts} sont les formulaires du moteur d'origine déjà servis par la
 * doublure générale; {@code fiches} est sa liste de fiches, que la finalisation alimente.
 */
export async function simulerLesFormulairesEnrichis(
  page: Page,
  offerts: readonly Formulaire[],
  fiches: object[],
): Promise<void> {
  const tous: Formulaire[] = [...offerts, SUIVI_DES_PLAIES];
  const saisies = new Map<string, Record<string, unknown>>();
  const provenances: Record<string, Record<string, unknown>> = {};
  const retraits: object[] = [];
  let compteur = 0;

  await page.route('**/api/referentiels/contexte-d-intervention', async (route) => {
    await route.fulfill({
      json: [
        { id: 'ctx-1', code: 'DOMICILE', libelle: 'Visite à domicile', active: true, parent: null },
        { id: 'ctx-2', code: 'TELECONSULTATION', libelle: 'Téléconsultation', active: true, parent: null },
      ],
    });
  });

  await page.route('**/api/formulaires/usagers/*/applicables**', async (route) => {
    const contexte = new URL(route.request().url()).searchParams.get('contexte');
    await route.fulfill({
      json: tous.filter((formulaire) => !formulaire.contextes || formulaire.contextes.includes(contexte ?? '')).map(sansSections),
    });
  });

  await page.route('**/api/formulaires/*/usagers/*/saisies', async (route) => {
    const code = decodeURIComponent(new URL(route.request().url()).pathname.split('/')[3]);
    const formulaire = tous.find((candidat) => candidat.code === code);
    if (!formulaire) {
      await route.fulfill({ status: 404, json: { title: 'Introuvable', status: 404, detail: 'Formulaire introuvable ou retiré.' } });
      return;
    }
    const reponses: Record<string, string> = {};
    const origines: Record<string, object> = {};
    for (const question of formulaire.questions) {
      const source = question.source ? SOURCES[question.source] : undefined;
      if (source) {
        reponses[question.code] = source.valeur;
        origines[question.code] = { source: question.source, libelle: source.libelle, valeurLue: source.valeur, dateDeLaDonnee: source.date };
      }
    }
    compteur += 1;
    const maintenant = new Date().toISOString();
    const saisie = {
      identifiant: `saisie-${compteur}`, formulaire: sansSections(formulaire), statut: 'EN_COURS', reponses, origines,
      contexte: (route.request().postDataJSON() as { contexte: string | null }).contexte, ouverteA: maintenant,
      modifieeA: maintenant, aujourdhui: AUJOURDHUI,
    };
    saisies.set(saisie.identifiant, saisie);
    await route.fulfill({ status: 201, json: saisie });
  });

  await page.route('**/api/formulaires/usagers/*/saisies', async (route) => {
    await route.fulfill({
      json: [...saisies.values()].filter((saisie) => saisie['statut'] === 'EN_COURS').map((saisie) => ({
        identifiant: saisie['identifiant'],
        codeFormulaire: (saisie['formulaire'] as Formulaire).code,
        numeroVersion: (saisie['formulaire'] as Formulaire).numeroVersion,
        ouverteA: saisie['ouverteA'],
        modifieeA: saisie['modifieeA'],
        nombreDeReponses: Object.keys(saisie['reponses'] as object).length,
      })),
    });
  });

  await page.route('**/api/formulaires/usagers/*/saisies/*', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').pop() ?? '';
    const saisie = saisies.get(identifiant);
    if (!saisie) {
      await route.fulfill({ status: 404, json: { title: 'Introuvable', status: 404, detail: 'Saisie introuvable.' } });
      return;
    }
    const methode = route.request().method();
    if (methode === 'GET') {
      await route.fulfill({ json: saisie });
    } else if (methode === 'PUT') {
      saisie['reponses'] = (route.request().postDataJSON() as { reponses: Record<string, string> }).reponses;
      saisie['modifieeA'] = new Date().toISOString();
      await route.fulfill({ json: { modifieeA: saisie['modifieeA'] } });
    } else {
      saisie['statut'] = 'ABANDONNEE';
      await route.fulfill({ status: 204 });
    }
  });

  await page.route('**/api/formulaires/usagers/*/saisies/*/finalisation', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2) ?? '';
    const saisie = saisies.get(identifiant) as Record<string, unknown>;
    const formulaire = saisie['formulaire'] as Formulaire;
    const reponses = (route.request().postDataJSON() as { reponses: Record<string, string> }).reponses;
    saisie['reponses'] = reponses;
    const evaluation = evaluerFormulaire(formulaire, reponses, JOUR);
    if (evaluation.anomalies.length > 0) {
      await refuser(route, evaluation.anomalies.map((anomalie) => anomalie.message).join(' '));
      return;
    }
    saisie['statut'] = 'FINALISEE';
    const fiche = `fiche-enrichie-${identifiant}`;
    fiches.unshift({
      identifiant: fiche, codeFormulaire: formulaire.code, numeroVersion: formulaire.numeroVersion, titre: formulaire.titre,
      rempliA: new Date().toISOString(), auteur: 'inf.tremblay', reponses: evaluation.retenues,
    });
    const origines = saisie['origines'] as Record<string, { valeurLue: string }>;
    provenances[fiche] = Object.fromEntries(
      Object.entries(origines).filter(([code, origine]) => evaluation.retenues[code] === origine.valeurLue),
    );
    await route.fulfill({ status: 201, json: { identifiant: fiche, message: 'Fiche enregistrée au dossier.' } });
  });

  await page.route('**/api/formulaires/usagers/*/provenances', async (route) => {
    await route.fulfill({ json: provenances });
  });

  // ------------------------------------------------ Conception enrichie
  await page.route('**/api/questionnaires/sources-de-preremplissage', async (route) => {
    await route.fulfill({
      json: Object.entries(SOURCES).map(([code, source]) => ({
        code, libelle: source.libelle, typeConseille: code.endsWith('NAISSANCE') ? 'DATE' : 'TEXTE',
      })),
    });
  });
  await page.route('**/api/questionnaires/applicabilite/dimensions', async (route) => {
    await route.fulfill({
      json: {
        professions: [{ code: 'INFIRMIERE', libelle: 'Infirmière ou infirmier', active: true }],
        roles: [{ code: 'ROLE_TS_INTERVENANT', libelle: 'ROLE_TS_INTERVENANT', active: true }],
        services: [{ code: 'SOINS_INFIRMIERS', libelle: 'Soins infirmiers', active: true }],
        programmes: [{ code: 'SAPA', libelle: 'Soutien à l’autonomie des personnes âgées', active: true }],
        territoires: [{ code: 'T-CHARLESBOURG', libelle: 'Charlesbourg', active: true }],
        contextes: [{ code: 'DOMICILE', libelle: 'Visite à domicile', active: true }],
      },
    });
  });
  await page.route('**/api/questionnaires/*/structure', async (route) => {
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/questionnaires/*/applicabilite', async (route) => {
    await route.fulfill({ status: 204 });
  });
  await page.route('**/api/questionnaires/*/essai', async (route) => {
    const reponses = (route.request().postDataJSON() as { reponses: Record<string, string> }).reponses ?? {};
    const evaluation = evaluerFormulaire(SUIVI_DES_PLAIES, reponses, JOUR);
    await route.fulfill({
      json: {
        formulaire: sansSections(SUIVI_DES_PLAIES), aujourdhui: AUJOURDHUI, posees: evaluation.posees,
        retenues: evaluation.retenues, occurrences: evaluation.occurrences, anomalies: evaluation.anomalies,
      },
    });
  });
  await page.route('**/api/questionnaires/*/retraits', async (route) => {
    await route.fulfill({ json: retraits });
  });
  await page.route('**/api/questionnaires/*/versions/*/retrait', async (route) => {
    const morceaux = new URL(route.request().url()).pathname.split('/');
    const demande = route.request().postDataJSON() as { motif: string; effectifA: string | null };
    const retrait = {
      code: morceaux[3], numeroVersion: Number(morceaux[5]), effectifA: demande.effectifA ?? new Date().toISOString(),
      consigneA: new Date().toISOString(), auteur: 'pilote.clinique', motif: demande.motif,
    };
    retraits.push(retrait);
    await route.fulfill({ status: 201, json: retrait });
  });
}

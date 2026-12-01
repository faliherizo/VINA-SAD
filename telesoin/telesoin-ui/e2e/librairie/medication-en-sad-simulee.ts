import { Page } from '@playwright/test';

/**
 * Doublure de la médication en SAD (addenda 1, Q40; ADR-0176) : administrations consignées et suivi infirmier, avec un
 * état propre à la page que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : une prise non donnée dit pourquoi; une prise prévue ne se
 * documente qu'une fois et passe « documentée »; un addendum marque la consignation corrigée; un écart d'adhésion, un
 * effet ou une réaction exigent une intervention; une réaction versée au volet et une tâche de suivi se disent. Le
 * Tiotropium du dossier de santé simulé est le médicament du profil. Aucun point d'entrée du circuit pharmaceutique.
 */

const VOIE_INHALEE = { id: '0000000b-0000-4000-8000-000000000002', code: 'INHALEE', libelle: 'Voie inhalée', active: true };
const VOIE_ORALE = { id: '0000000b-0000-4000-8000-000000000001', code: 'ORALE', libelle: 'Voie orale', active: true };
const ADHESIONS = [
  { id: 'a5610000-0000-4000-8000-000000000001', code: 'PRISE_CONFORME', libelle: 'Prise conforme', estUnEcart: false },
  { id: 'a5610000-0000-4000-8000-000000000002', code: 'PRISE_PARTIELLE', libelle: 'Prise partielle ou irrégulière',
    estUnEcart: true },
  { id: 'a5610000-0000-4000-8000-000000000004', code: 'REFUS', libelle: 'Refus de la personne', estUnEcart: true },
];
const MEDICAMENT = { identifiant: 'm1', denomination: 'Tiotropium 18 µg, inhalateur', posologie: '1 inhalation le matin',
  voie: VOIE_INHALEE, actif: true };

type Saisie = Record<string, unknown>;
type Correction = { corrige: string; motif: string } | null;

interface AdministrationSimulee {
  identifiant: string;
  issue: 'PREVUE' | 'DONNEE' | 'NON_DONNEE';
  prevueA: string | null;
  administreeA: string | null;
  dose: string | null;
  motif: string | null;
  realise: string | null;
  correction: Correction;
  consigneeA: string;
}

interface ObservationSimulee {
  identifiant: string;
  medicament: string | null;
  observeeA: string;
  adhesion: string;
  effetsSecondaires: string | null;
  reaction: string | null;
  intervention: string | null;
  allergie: string | null;
  tache: string | null;
  correction: Correction;
  consigneeA: string;
}

const REFUS_D_ECART =
  "Un écart d'adhésion, un effet ou une réaction observés appellent une intervention : dites ce qui a été fait.";

export async function simulerLaMedicationEnSad(page: Page): Promise<void> {
  const administrations: AdministrationSimulee[] = [{
    identifiant: 'ad-5610-1', issue: 'PREVUE', prevueA: '2026-12-01T13:00:00Z', administreeA: null,
    dose: '1 inhalation', motif: null, realise: null, correction: null, consigneeA: '2026-11-30T21:00:00Z',
  }];
  const observations: ObservationSimulee[] = [];

  const etat = (administration: AdministrationSimulee) => {
    if (administrations.some((autre) => autre.correction?.corrige === administration.identifiant)) return 'CORRIGEE';
    if (administration.issue !== 'PREVUE') return 'CONSIGNEE';
    return administrations.some((autre) => autre.realise === administration.identifiant) ? 'REALISEE' : 'A_FAIRE';
  };

  const vue = () => ({
    usager: 'simule', medicaments: [MEDICAMENT], voies: [VOIE_ORALE, VOIE_INHALEE], adhesions: ADHESIONS,
    administrations: [...administrations].reverse().map((une) => ({
      identifiant: une.identifiant, medicament: MEDICAMENT.identifiant, denomination: MEDICAMENT.denomination,
      issue: une.issue, etat: etat(une), prevueA: une.prevueA, administreeA: une.administreeA, dose: une.dose,
      voie: VOIE_INHALEE, motif: une.motif, realise: une.realise,
      realiseePar: administrations.find((autre) => autre.realise === une.identifiant)?.identifiant ?? null,
      corrige: une.correction?.corrige ?? null, motifDeCorrection: une.correction?.motif ?? null,
      corrigeePar: administrations.find((autre) => autre.correction?.corrige === une.identifiant)?.identifiant ?? null,
      consigneePar: 'inf.tremblay', consigneeA: une.consigneeA,
    })),
    observations: [...observations].reverse().map((une) => {
      const adhesion = ADHESIONS.find((valeur) => valeur.id === une.adhesion) ?? ADHESIONS[0];
      return {
        identifiant: une.identifiant, medicament: une.medicament,
        denomination: une.medicament ? MEDICAMENT.denomination : null, observeeA: une.observeeA,
        adhesion: { id: adhesion.id, code: adhesion.code, libelle: adhesion.libelle, active: true },
        ecart: adhesion.estUnEcart || !!une.effetsSecondaires || !!une.reaction,
        effetsSecondaires: une.effetsSecondaires, reaction: une.reaction, intervention: une.intervention,
        allergie: une.allergie, tache: une.tache, corrige: une.correction?.corrige ?? null,
        motifDeCorrection: une.correction?.motif ?? null,
        corrigeePar: observations.find((autre) => autre.correction?.corrige === une.identifiant)?.identifiant ?? null,
        consigneePar: 'inf.tremblay', consigneeA: une.consigneeA,
      };
    }),
  });

  const refus = (detail: string) => ({ status: 422, contentType: 'application/problem+json',
    json: { title: 'Règle métier non respectée', detail } });

  await page.route('**/api/usagers/*/sante/suivi-de-la-medication', async (route) => {
    await route.fulfill({ json: vue() });
  });

  await page.route('**/api/usagers/*/sante/suivi-de-la-medication/administrations', async (route) => {
    const saisie = (route.request().postDataJSON() ?? {}) as Saisie;
    const issue = saisie['issue'] as AdministrationSimulee['issue'];
    if (issue === 'NON_DONNEE' && !saisie['motif']) {
      await route.fulfill(refus('Une prise non donnée dit pourquoi; elle n\'a pas d\'heure d\'administration.'));
      return;
    }
    if (saisie['realise'] && administrations.some((autre) => autre.realise === saisie['realise'])) {
      await route.fulfill(refus('Cette prise n\'est plus à faire : elle est déjà documentée, ou corrigée.'));
      return;
    }
    administrations.push({
      identifiant: `ad-5610-${administrations.length + 1}`, issue, prevueA: (saisie['prevueA'] as string) ?? null,
      administreeA: (saisie['administreeA'] as string) ?? null, dose: (saisie['dose'] as string) ?? null,
      motif: (saisie['motif'] as string) ?? null, realise: (saisie['realise'] as string) ?? null,
      correction: (saisie['correction'] as Correction) ?? null, consigneeA: new Date().toISOString(),
    });
    await route.fulfill({ status: 201, json: vue() });
  });

  await page.route('**/api/usagers/*/sante/suivi-de-la-medication/observations', async (route) => {
    const saisie = (route.request().postDataJSON() ?? {}) as Saisie;
    const adhesion = ADHESIONS.find((valeur) => valeur.id === saisie['adhesion']);
    const ecart = !!adhesion?.estUnEcart || !!saisie['effetsSecondaires'] || !!saisie['reaction'];
    if (ecart && !saisie['intervention']) {
      await route.fulfill(refus(REFUS_D_ECART));
      return;
    }
    const rang = observations.length + 1;
    observations.push({
      identifiant: `ob-5610-${rang}`, medicament: (saisie['medicament'] as string) ?? null,
      observeeA: String(saisie['observeeA']), adhesion: String(saisie['adhesion']),
      effetsSecondaires: (saisie['effetsSecondaires'] as string) ?? null, reaction: (saisie['reaction'] as string) ?? null,
      intervention: (saisie['intervention'] as string) ?? null, allergie: saisie['allergie'] ? `al-5610-${rang}` : null,
      tache: saisie['suite'] ? `ta-5610-${rang}` : null, correction: (saisie['correction'] as Correction) ?? null,
      consigneeA: new Date().toISOString(),
    });
    await route.fulfill({ status: 201, json: vue() });
  });
}

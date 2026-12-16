import { expect, request } from '@playwright/test';

import { personneFictive } from '../../../ovh/librairie/nam-ovh';
import { MOT_DE_PASSE, RoleDuFilm, identifiantDe, nomDe } from '../moteur/comptes';
import { enCoulisses, jetonAntiRejeu } from '../moteur/coulisses';
import { FILM_BASE } from '../moteur/scene';

/**
 * Hors champ, avant l'acte 12 : les établissements des lots 1 et 2, leurs comptes et leurs usagers, ouverts par l'API
 * comme le ferait l'exploitation, puis chaque administration. Rejouable : ce qui existe déjà est gardé.
 */
export interface EtablissementDuFilm {
  readonly code: string;
  readonly nom: string;
  readonly administration: RoleDuFilm;
  readonly intervenante: RoleDuFilm;
  readonly usagers: readonly { readonly nom: string; readonly prenom: string; readonly lettres: string }[];
}

export const GASPESIE: EtablissementDuFilm = {
  code: 'SQ-GAS', nom: 'Santé Québec — Gaspésie', administration: 'administrationGaspesie', intervenante: 'intervenanteGaspesie',
  usagers: [{ nom: 'Bernier', prenom: 'Alma', lettres: 'BERA' }, { nom: 'Cloutier', prenom: 'Edna', lettres: 'CLOE' }],
};

export const BAS_SAINT_LAURENT: EtablissementDuFilm = {
  code: 'SQ-BSL', nom: 'Santé Québec — Bas-Saint-Laurent', administration: 'administrationBasSaintLaurent',
  intervenante: 'intervenanteBasSaintLaurent',
  usagers: [{ nom: 'Lepage', prenom: 'Simone', lettres: 'LEPS' }, { nom: 'Ouellet', prenom: 'Annette', lettres: 'OUEA' }],
};

/** Graine fixe : d'une répétition à la prise, la même personne garde le même numéro, donc la même fiche. */
export const namDe = (etablissement: EtablissementDuFilm, rang: number): string =>
  personneFictive(etablissement.code, rang, etablissement.usagers[rang]!.lettres).nam;

/** Identifiant de la fiche de la première personne de chaque établissement, retenu pour le contrôle du refus. */
const fiches = new Map<string, string>();
export const ficheDe = (etablissement: EtablissementDuFilm): string => {
  const fiche = fiches.get(etablissement.code);
  if (!fiche) throw new Error(`${etablissement.code} : établissement non préparé.`);
  return fiche;
};

/** Dans l'ordre de leurs dépendances. */
const MODULES = ['organisation', 'usager'];

const provisoire = `Provisoire-${crypto.randomUUID()}`;

/** La première connexion d'un compte neuf : le mot de passe provisoire cède la place à celui de la démonstration. */
async function remplacerLeMotDePasse(role: RoleDuFilm): Promise<void> {
  const contexte = await request.newContext({ baseURL: FILM_BASE });
  const ouverture = await contexte.post('/api/session', { data: { identifiant: identifiantDe(role), motDePasse: provisoire } });
  expect(ouverture.status(), `première connexion de ${role}`).toBe(200);
  await contexte.get('/api/session');
  const changement = await contexte.post('/api/session/mot-de-passe', {
    data: { ancien: provisoire, nouveau: MOT_DE_PASSE }, headers: await jetonAntiRejeu(contexte),
  });
  expect(changement.status(), `mot de passe de ${role} : ${await changement.text()}`).toBe(204);
  await contexte.dispose();
}

async function inscrire(etablissement: EtablissementDuFilm): Promise<void> {
  const { code, nom, administration } = etablissement;
  const ouvert = await enCoulisses('exploitation', async ({ lire, ecrire }) => {
    await ecrire('/api/session/reauthentification', { motDePasse: MOT_DE_PASSE });
    const inscrits = await lire<readonly { code: string }[]>('/api/exploitation/etablissements');
    if (!inscrits.some((un) => un.code === code)) await ecrire('/api/exploitation/etablissements', { code, nom, enPreparation: false });
    // Un établissement neuf n'a que le socle : le registre des usagers relève d'un module que l'exploitation lui offre.
    const modules = `/api/exploitation/etablissements/${code}/modules`;
    const offerts = await lire<readonly { cle: string; actif: boolean }[]>(modules);
    for (const cle of MODULES) {
      if (!offerts.some((un) => un.cle === cle && un.actif)) await ecrire(`${modules}/${cle}/activation`, { aPartirDu: null });
    }
    const administrateurs = `/api/exploitation/etablissements/${code}/administrateurs`;
    if ((await lire<readonly { identifiant: string }[]>(administrateurs)).length > 0) return false;
    await ecrire(administrateurs, {
      identifiant: identifiantDe(administration), nomAffichage: nomDe(administration), motDePasseProvisoire: provisoire,
    });
    return true;
  });
  if (ouvert) await remplacerLeMotDePasse(administration);
}

async function ouvrirLIntervenante({ administration, intervenante }: EtablissementDuFilm): Promise<void> {
  const identifiant = identifiantDe(intervenante);
  const ouvert = await enCoulisses(administration, async ({ lire, ecrire }) => {
    await ecrire('/api/session/reauthentification', { motDePasse: MOT_DE_PASSE });
    const comptes = await lire<readonly { identifiant: string }[]>('/api/administration/comptes');
    if (comptes.some((un) => un.identifiant === identifiant)) return false;
    await ecrire('/api/administration/comptes', {
      identifiant, nomAffichage: nomDe(intervenante), roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'], motDePasseInitial: provisoire,
    });
    return true;
  });
  if (ouvert) await remplacerLeMotDePasse(intervenante);
}

async function inscrireLesUsagers(etablissement: EtablissementDuFilm): Promise<void> {
  await enCoulisses(etablissement.intervenante, async ({ ecrire }) => {
    for (const [rang, { nom, prenom, lettres }] of etablissement.usagers.entries()) {
      const { nam, dateDeNaissance } = personneFictive(etablissement.code, rang, lettres);
      const fiche = await ecrire<{ identifiant: string }>('/api/registre-usagers', { nam, nom, prenom, dateDeNaissance });
      if (rang === 0) fiches.set(etablissement.code, fiche.identifiant);
    }
  });
}

export async function preparerLesDeuxEtablissements(): Promise<void> {
  for (const etablissement of [GASPESIE, BAS_SAINT_LAURENT]) {
    if (fiches.has(etablissement.code)) continue;
    await inscrire(etablissement);
    await ouvrirLIntervenante(etablissement);
    await inscrireLesUsagers(etablissement);
  }
}

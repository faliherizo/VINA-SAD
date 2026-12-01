import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  FinaliteDeLUsager,
  choixOfferts,
  consentementsOfferts,
  explicationDuRefus,
  finalitesAMontrer,
  formaterLaDate,
  libelleDuChoix,
  libellesDeMesConsentements as libelles,
  lignesDeLHistorique,
  messageDEchec,
  nomAccessibleDuChoix,
  positionDeLUsager,
  suiteDuChargement,
} from '../mes-consentements';

const JOUR = (valeur: string) => `[${valeur.slice(0, 10)}]`;

function finalite(valeurs: Partial<FinaliteDeLUsager>): FinaliteDeLUsager {
  return {
    identifiant: 'f-communications',
    libelle: 'Communications',
    active: true,
    traitementEnClair: null,
    etat: 'NON_DECLARE',
    historique: [],
    ...valeurs,
  };
}

const ACCORD = {
  identifiant: 'd-2',
  nature: 'ACCORD',
  survenueA: '2026-11-20T15:00:00Z',
  moyen: 'Par l’usager, depuis son espace',
  motif: null,
} as const;
const REFUS = { identifiant: 'd-1', nature: 'REFUS', survenueA: '2026-10-02T15:00:00Z', moyen: 'En personne', motif: '  Pas maintenant ' } as const;
const RETRAIT = { identifiant: 'd-3', nature: 'REVOCATION', survenueA: '2026-11-28T15:00:00Z', moyen: null, motif: '' } as const;

class ErreurAStatut extends Error {
  constructor(message: string, readonly statut: number) {
    super(message);
  }
}

describe('Mes consentements sur le téléphone de l’usager (Devis 16.18)', () => {
  it('MC-01 : l’usager, dans son propre dossier, seulement', () => {
    assert.equal(consentementsOfferts(['ROLE_TS_USAGER'], 'u-1', 'u-1'), true);
    assert.equal(consentementsOfferts(['ROLE_TS_USAGER'], 'u-1', 'u-2'), false);
    assert.equal(consentementsOfferts(['ROLE_TS_PROCHE'], 'p-1', 'p-1'), false);
    assert.equal(consentementsOfferts(['ROLE_TS_MILIEU_VIE'], 'm-1', 'u-1'), false);
    assert.equal(consentementsOfferts(['ROLE_TS_INTERVENANT'], 'i-1', 'i-1'), false);
    assert.equal(consentementsOfferts(undefined, 'u-1', 'u-1'), false);
    assert.equal(consentementsOfferts(['ROLE_TS_USAGER'], '', ''), false);
  });

  it('MC-02 : jamais déclarée, on accepte ou on refuse', () => {
    const vierge = finalite({});
    assert.deepEqual(choixOfferts(vierge), ['ACCORD', 'REFUS']);
    assert.equal(positionDeLUsager(vierge), libelles.etatNonDeclare);
  });

  it('MC-03 : acceptée, seul le retrait s’offre, et la position est datée', () => {
    const acceptee = finalite({ etat: 'ACCORDE', historique: [ACCORD, REFUS] });
    assert.deepEqual(choixOfferts(acceptee), ['REVOCATION']);
    assert.equal(positionDeLUsager(acceptee, JOUR), `${libelles.etatAccorde} depuis le [2026-11-20]`);
  });

  it('MC-04 : refusée ou retirée, seul l’accord s’offre', () => {
    assert.deepEqual(choixOfferts(finalite({ etat: 'REFUSE', historique: [REFUS] })), ['ACCORD']);
    const retiree = finalite({ etat: 'REVOQUE', historique: [RETRAIT, ACCORD] });
    assert.deepEqual(choixOfferts(retiree), ['ACCORD']);
    assert.equal(positionDeLUsager(retiree, JOUR), `${libelles.etatRevoque} depuis le [2026-11-28]`);
    assert.equal(positionDeLUsager(finalite({ etat: 'REFUSE', historique: [REFUS] }), JOUR), `${libelles.etatRefuse} depuis le [2026-10-02]`);
  });

  it('MC-05 : désactivée, aucun choix; montrée seulement si elle garde un historique', () => {
    const desactivee = finalite({ identifiant: 'f-recherche', active: false, etat: 'ACCORDE', historique: [ACCORD] });
    const oubliee = finalite({ identifiant: 'f-vide', active: false });
    const active = finalite({});
    assert.deepEqual(choixOfferts(desactivee), []);
    assert.deepEqual(finalitesAMontrer([active, desactivee, oubliee]), [active, desactivee]);
  });

  it('MC-06 : l’historique se lit ligne par ligne, geste en toutes lettres, moyen et motif', () => {
    const lignes = lignesDeLHistorique(finalite({ etat: 'REVOQUE', historique: [RETRAIT, ACCORD, REFUS] }), JOUR);
    assert.deepEqual(lignes, [
      `[2026-11-28] — ${libelles.revocation}`,
      `[2026-11-20] — ${libelles.accord} (Par l’usager, depuis son espace)`,
      `[2026-10-02] — ${libelles.refus} (En personne) — « Pas maintenant »`,
    ]);
    assert.deepEqual(lignesDeLHistorique(finalite({})), []);
  });

  it('MC-07 : chaque bouton annonce l’action et la finalité', () => {
    const recherche = finalite({ libelle: 'Recherche' });
    assert.equal(nomAccessibleDuChoix('ACCORD', recherche), `${libelles.jAccepte} : Recherche`);
    assert.equal(nomAccessibleDuChoix('REFUS', recherche), `${libelles.jeRefuse} : Recherche`);
    assert.equal(nomAccessibleDuChoix('REVOCATION', recherche), `${libelles.jeRetire} : Recherche`);
    assert.equal(libelleDuChoix('ACCORD'), libelles.jAccepte);
  });

  it('MC-09 : l’explication du serveur passe telle quelle', async () => {
    const reponse = { status: 422, json: async () => ({ title: 'Refus', detail: ' Cette finalité est désactivée. ' }) };
    assert.equal(await explicationDuRefus(reponse), 'Cette finalité est désactivée.');
    assert.equal(messageDEchec(new ErreurAStatut('Cette finalité est désactivée.', 422)), 'Cette finalité est désactivée.');
  });

  it('MC-10 : un refus sans explication le dit en phrase, jamais par un code seul', async () => {
    assert.equal(await explicationDuRefus({ status: 500, json: async () => ({ detail: '   ' }) }), libelles.refusSansExplication);
    assert.equal(await explicationDuRefus({ status: 500, json: async () => ({ detail: 42 }) }), libelles.refusSansExplication);
    assert.equal(await explicationDuRefus({ status: 500, json: async () => null }), libelles.refusSansExplication);
    assert.equal(await explicationDuRefus({ status: 502, json: async () => 'texte' }), libelles.refusSansExplication);
    assert.equal(
      await explicationDuRefus({ status: 502, json: async () => { throw new SyntaxError('pas du JSON'); } }),
      libelles.refusSansExplication,
    );
  });

  it('MC-11 : sans réseau, le choix n’est pas inscrit et rien n’est mis en file', () => {
    assert.equal(messageDEchec(new TypeError('Network request failed')), libelles.horsLigne);
    assert.equal(messageDEchec('panne'), libelles.horsLigne);
    assert.equal(messageDEchec(null), libelles.horsLigne);
    assert.equal(messageDEchec({ statut: 422, message: 'objet sans Error' }), libelles.horsLigne);
    assert.match(libelles.enLigneSeulement, /Rien n’est gardé/);
  });

  it('MC-12 : une lecture refusée masque l’écran; une panne le dit indisponible', () => {
    assert.equal(suiteDuChargement(new ErreurAStatut('Ressource indisponible (403)', 403)), 'masque');
    assert.equal(suiteDuChargement(new ErreurAStatut('Ressource indisponible (404)', 404)), 'masque');
    assert.equal(suiteDuChargement(new ErreurAStatut('Ressource indisponible (500)', 500)), 'indisponible');
    assert.equal(suiteDuChargement(new TypeError('Network request failed')), 'indisponible');
    assert.equal(suiteDuChargement(undefined), 'indisponible');
  });

  it('MC-06 : la date se lit en français; une valeur illisible reste telle quelle', () => {
    assert.match(formaterLaDate('2026-11-20T15:00:00Z'), /20 novembre 2026/);
    assert.equal(formaterLaDate('pas une date'), 'pas une date');
    assert.match(positionDeLUsager(finalite({ etat: 'ACCORDE', historique: [ACCORD] })), /novembre 2026/);
  });
});

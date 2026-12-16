import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { ContenuDeConfirmation } from '../contrats';
import {
  CommandeConstatEnLigne,
  ConfirmationsEnLigne,
  OccurrenceEnLigne,
  SAISIE_VIDE,
  ServiceDeLocalisation,
  cheminDuTrace,
  commandeEnLigne,
  confirmerEnLigne,
  confirmerHorsLigne,
  estDejaConfirme,
  etatDeLaPosition,
  libellesDesPreuves,
  localisateurSur,
  mecanismesMobiles,
  preuveDepuis,
  recapitulatif,
  segmentsDuChemin,
} from '../preuves';

/**
 * Critère 7.6 du Devis (ADR-0103) : sur l'appareil de l'intervenant, l'usager signe d'un tracé ou de son nom tapé,
 * la position n'est relevée qu'une fois et son refus se consigne; la preuve part avec la confirmation, en ligne.
 */

const TRACE = 'M 10 10 L 20 20 L 30 25 L 40 20 L 50 30 L 60 35';
const CONSTAT: ContenuDeConfirmation = { statut: 'realise', debut: '2026-11-20T09:00', fin: '2026-11-20T09:45',
  dureeMinutes: 45, motif: null, precision: null };
const OCCURRENCE: OccurrenceEnLigne = { occurrence: 'o1', usager: 'Tremblay, Louise', lieu: '12 rue des Érables',
  mecanismes: [], serviceRendu: null };

function service(permis: boolean, position?: () => Promise<{ latitude: number; longitude: number;
  precision: number | null }>): ServiceDeLocalisation {
  return {
    demanderLaPermission: async () => permis,
    position: position ?? (async () => ({ latitude: 46.8, longitude: -71.2, precision: 12.4 })),
  };
}

class ServeurEnMemoire implements ConfirmationsEnLigne {
  readonly recues: { occurrence: string; commande: CommandeConstatEnLigne }[] = [];
  refus: Error | string | null = null;

  async occurrence() {
    return OCCURRENCE;
  }

  async confirmer(occurrence: string, commande: CommandeConstatEnLigne) {
    if (this.refus !== null) {
      throw this.refus;
    }
    this.recues.push({ occurrence, commande });
    return OCCURRENCE;
  }
}

describe('Service déjà confirmé ou non, tel que le serveur le dit', () => {
  const { serviceRendu: _, ...sansLeChamp } = OCCURRENCE;

  it('reste à confirmer quand le serveur omet le champ, ce qu’il fait de tout champ vide', () => {
    assert.equal(estDejaConfirme(sansLeChamp), false);
  });

  it('reste à confirmer quand le champ arrive vide', () => {
    assert.equal(estDejaConfirme(OCCURRENCE), false);
  });

  it('est confirmé dès qu’un constat est rendu', () => {
    assert.equal(estDejaConfirme({ ...OCCURRENCE, serviceRendu: { versions: [] } }), true);
  });
});

describe('Preuves de confirmation sur l’appareil (ADR-0103)', () => {
  it('le tracé devient un chemin vectoriel borné dans le cadre de 300 × 150', () => {
    const chemin = cheminDuTrace([[{ x: 0, y: 0 }, { x: 600, y: 300 }, { x: 700, y: -5 }], [], [{ x: 301, y: 151 }]],
      600, 300);
    assert.equal(chemin, 'M 0 0 L 300 150 L 300 0 M 151 76');
    assert.equal(segmentsDuChemin(chemin), 2);
    assert.equal(segmentsDuChemin(''), 0);
    assert.equal(cheminDuTrace([[{ x: 1, y: 1 }]], 0, 0), 'M 300 150');
  });

  it('seuls les mécanismes offerts que l’appareil sait employer sont proposés', () => {
    assert.deepEqual(mecanismesMobiles(['SAISIE_ADMINISTRATIVE', 'PAR_L_INTERVENANT', 'GEOLOCALISATION',
      'APPEL_DE_CONFIRMATION', 'SIGNATURE_DE_L_USAGER']), ['PAR_L_INTERVENANT', 'GEOLOCALISATION', 'SIGNATURE_DE_L_USAGER']);
  });

  it('la position : relevée une fois, refusée ou indisponible, sans jamais bloquer', async () => {
    assert.deepEqual(await localisateurSur(service(true)).relever(), { latitude: 46.8, longitude: -71.2,
      precisionMetres: 12 });
    assert.deepEqual(await localisateurSur(service(true, async () => ({ latitude: 1, longitude: 2, precision: null })))
      .relever(), { latitude: 1, longitude: 2, precisionMetres: 0 });
    assert.deepEqual(await localisateurSur(service(false)).relever(), { indisponible: 'PERMISSION_REFUSEE' });
    assert.deepEqual(await localisateurSur(service(true, async () => {
      throw new Error('délai dépassé');
    })).relever(), { indisponible: 'POSITION_INDISPONIBLE' });
  });

  it('l’état de la position se dit en clair, sans coordonnées', () => {
    assert.equal(etatDeLaPosition(null), libellesDesPreuves.positionNonRelevee);
    assert.match(etatDeLaPosition({ indisponible: 'PERMISSION_REFUSEE' }), /permission refusée/);
    const releve = etatDeLaPosition({ latitude: 46.8, longitude: -71.2, precisionMetres: 9 });
    assert.match(releve, /incertitude 9 m/);
    assert.doesNotMatch(releve, /46\.8/);
  });

  it('compose la preuve de chaque mécanisme, ou dit ce qui manque', () => {
    const signee = { ...SAISIE_VIDE, signataire: ' Louise ', trace: TRACE };
    assert.deepEqual(preuveDepuis('SIGNATURE_DE_L_USAGER', signee),
      { preuve: { signature: { signataire: 'Louise', qualite: 'USAGER', trace: TRACE } } });
    assert.deepEqual(preuveDepuis('SIGNATURE_DE_L_USAGER', { ...signee, moyen: 'NOM_TAPE', qualite: 'REPRESENTANT',
      trace: '' }), { preuve: { signature: { signataire: 'Louise', qualite: 'REPRESENTANT', trace: null } } });
    assert.deepEqual(preuveDepuis('SIGNATURE_DE_L_USAGER', { ...signee, signataire: ' ' }),
      { erreur: 'Écrivez le nom de qui signe.' });
    assert.ok('erreur' in preuveDepuis('SIGNATURE_DE_L_USAGER', { ...signee, trace: 'M 1 1 L 2 2' }));
    assert.ok('erreur' in preuveDepuis('SIGNATURE_DE_L_USAGER', { ...signee, trace: TRACE + ' L 1 1'.repeat(4000) }));

    assert.ok('erreur' in preuveDepuis('GEOLOCALISATION', SAISIE_VIDE));
    assert.deepEqual(preuveDepuis('GEOLOCALISATION', { ...SAISIE_VIDE, releve: { latitude: 1, longitude: 2,
      precisionMetres: 3 } }), { preuve: { position: { latitude: 1, longitude: 2, precisionMetres: 3, indisponible: null } } });
    assert.deepEqual(preuveDepuis('GEOLOCALISATION', { ...SAISIE_VIDE, releve: { indisponible: 'POSITION_INDISPONIBLE' } }),
      { preuve: { position: { latitude: null, longitude: null, precisionMetres: null,
        indisponible: 'POSITION_INDISPONIBLE' } } });
    assert.deepEqual(preuveDepuis('PAR_L_INTERVENANT', signee), { preuve: null });
  });

  it('le récapitulatif dit l’usager, le statut et la période', () => {
    assert.equal(recapitulatif('Tremblay, Louise', 'Réalisé', CONSTAT),
      'Usager : Tremblay, Louise\nStatut : Réalisé\nPériode : de 2026-11-20 09:00 à 2026-11-20 09:45 (45 min)');
    assert.equal(recapitulatif(null, 'Non réalisé', { ...CONSTAT, debut: null, fin: null }),
      'Usager : —\nStatut : Non réalisé');
  });

  it('US-620 (7.1) : le récapitulatif dit aussi le service, le lieu et les tâches, par leurs libellés', () => {
    const listes = {
      services: [{ id: 'aide', libelle: 'Aide à domicile', nature: null, precisionExigee: false }],
      taches: [{ id: 'bain', libelle: 'Bain assisté', nature: null, precisionExigee: false }],
    };
    const precise = { ...CONSTAT, service: 'aide', lieu: 'Chez sa fille', taches: ['bain', 'ancienne'] };
    assert.equal(recapitulatif('Tremblay, Louise', 'Réalisé', precise, listes),
      'Usager : Tremblay, Louise\nStatut : Réalisé\nService : Aide à domicile\n'
      + 'Période : de 2026-11-20 09:00 à 2026-11-20 09:45 (45 min)\nLieu : Chez sa fille\n'
      + 'Tâches réalisées : Bain assisté, ancienne');
    assert.equal(recapitulatif(null, 'Réalisé', { ...precise, debut: null, fin: null, taches: [] }),
      'Usager : —\nStatut : Réalisé\nService : aide\nLieu : Chez sa fille');
  });

  it('US-620 (7.1) : la commande en ligne porte le service, le lieu et les tâches du constat', () => {
    const commande = commandeEnLigne('PAR_L_INTERVENANT', { ...CONSTAT, service: 'aide', lieu: 'Chez sa fille',
      taches: ['bain'] }, null);
    assert.equal(commande.service, 'aide');
    assert.equal(commande.lieu, 'Chez sa fille');
    assert.deepEqual(commande.taches, ['bain']);
  });

  it('US-623 (Q19) : le récapitulatif et la commande en ligne portent le mode de réalisation', () => {
    const listes = { modes: [{ id: 'visio', libelle: 'En visioconférence', nature: null, precisionExigee: false }] };
    assert.equal(recapitulatif(null, 'Réalisé', { ...CONSTAT, modeDeRealisation: 'visio' }, listes),
      'Usager : —\nStatut : Réalisé\nPériode : de 2026-11-20 09:00 à 2026-11-20 09:45 (45 min)\n'
      + 'Mode de réalisation : En visioconférence');
    assert.ok(!recapitulatif(null, 'Réalisé', { ...CONSTAT, modeDeRealisation: null }, listes).includes('Mode'));
    assert.equal(commandeEnLigne('PAR_L_INTERVENANT', { ...CONSTAT, modeDeRealisation: 'visio' }, null)
      .modeDeRealisation, 'visio');
    assert.equal(commandeEnLigne('PAR_L_INTERVENANT', CONSTAT, null).modeDeRealisation, null);
  });

  it('confirme en ligne : la commande porte le constat, le mécanisme et sa preuve', async () => {
    const serveur = new ServeurEnMemoire();
    const resultat = await confirmerEnLigne(serveur, 'o1', 'SIGNATURE_DE_L_USAGER',
      { constat: CONSTAT, saisie: { ...SAISIE_VIDE, signataire: 'Louise', trace: TRACE } });
    assert.deepEqual(resultat, { confirme: true, message: libellesDesPreuves.confirme });
    assert.deepEqual(serveur.recues[0]?.commande, commandeEnLigne('SIGNATURE_DE_L_USAGER', CONSTAT,
      { signature: { signataire: 'Louise', qualite: 'USAGER', trace: TRACE } }));
    assert.equal(serveur.recues[0]?.commande.lieu, null);
    assert.equal((await serveur.occurrence()).occurrence, 'o1');
  });

  it('une preuve incomplète ne part pas; un refus du serveur est dit tel quel, sans mise en file', async () => {
    const serveur = new ServeurEnMemoire();
    assert.deepEqual(await confirmerEnLigne(serveur, 'o1', 'GEOLOCALISATION', { constat: CONSTAT, saisie: SAISIE_VIDE }),
      { confirme: false, message: 'Relevez votre position, ou confirmez sans la partager.' });
    serveur.refus = new Error('Ce mécanisme de confirmation n’est pas offert dans votre établissement.');
    assert.deepEqual(await confirmerEnLigne(serveur, 'o1', 'PAR_L_INTERVENANT', { constat: CONSTAT, saisie: SAISIE_VIDE }),
      { confirme: false, message: 'Ce mécanisme de confirmation n’est pas offert dans votre établissement.' });
    serveur.refus = 'panne';
    assert.deepEqual(await confirmerEnLigne(serveur, 'o1', 'PAR_L_INTERVENANT', { constat: CONSTAT, saisie: SAISIE_VIDE }),
      { confirme: false, message: libellesDesPreuves.refuse });
    serveur.refus = new TypeError('Network request failed');
    assert.deepEqual(await confirmerEnLigne(serveur, 'o1', 'PAR_L_INTERVENANT', { constat: CONSTAT, saisie: SAISIE_VIDE }),
      { confirme: false, message: libellesDesPreuves.indisponible, horsLigne: true }, 'réseau absent : dit en français');
    serveur.refus = Object.assign(new Error('Confirmation refusée (503)'), { statut: 503 });
    assert.deepEqual(await confirmerEnLigne(serveur, 'o1', 'PAR_L_INTERVENANT', { constat: CONSTAT, saisie: SAISIE_VIDE }),
      { confirme: false, message: 'Confirmation refusée (503)', horsLigne: true }, 'panne : la file reste offerte');
    serveur.refus = Object.assign(new Error('Déjà confirmé'), { statut: 422 });
    assert.deepEqual(await confirmerEnLigne(serveur, 'o1', 'PAR_L_INTERVENANT', { constat: CONSTAT, saisie: SAISIE_VIDE }),
      { confirme: false, message: 'Déjà confirmé' }, 'un refus ne se met jamais en file');
    assert.equal(serveur.recues.length, 0);
  });

  it('hors ligne, la confirmation entre en file avec sa preuve; incomplète, elle n’y entre pas', async () => {
    const recues: ContenuDeConfirmation[] = [];
    const file = async (constat: ContenuDeConfirmation) => recues.push(constat);
    const signee = { ...SAISIE_VIDE, signataire: 'Louise', moyen: 'NOM_TAPE' as const };
    assert.deepEqual(await confirmerHorsLigne(file, 'SIGNATURE_DE_L_USAGER', { constat: CONSTAT, saisie: signee }),
      { confirme: true, message: libellesDesPreuves.enFile });
    await confirmerHorsLigne(file, 'PAR_L_INTERVENANT', { constat: CONSTAT, saisie: SAISIE_VIDE });
    assert.deepEqual(recues, [{ ...CONSTAT, preuve: { signature: { signataire: 'Louise', qualite: 'USAGER',
      trace: null } } }, CONSTAT]);
    assert.equal((await confirmerHorsLigne(file, 'GEOLOCALISATION', { constat: CONSTAT, saisie: SAISIE_VIDE }))
      .confirme, false);
    const pleine = () => Promise.reject(new Error('File pleine'));
    assert.deepEqual(await confirmerHorsLigne(pleine, 'SIGNATURE_DE_L_USAGER', { constat: CONSTAT, saisie: signee }),
      { confirme: false, message: 'File pleine' });
    assert.equal((await confirmerHorsLigne(() => Promise.reject('panne'), 'SIGNATURE_DE_L_USAGER',
      { constat: CONSTAT, saisie: signee })).message, 'panne');
  });
});

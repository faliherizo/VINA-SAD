import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { ContenuDeConfirmation } from '../contrats';
import { CommandeConstatEnLigne, ConfirmationsEnLigne, OccurrenceEnLigne, SAISIE_VIDE, SaisieDeLaPreuve,
  confirmerHorsLigne, preuveDepuis } from '../preuves';
import {
  AdresseDeSessionRefusee,
  SessionSurPlace,
  SignatureOuverte,
  SignaturesSurPlaceEnLigne,
  abandonnerLaSignature,
  annonceDeLEtat,
  avecLEnveloppe,
  avisDuMessage,
  confirmerApresLaSignature,
  etatApresAvis,
  hauteurDeLaSession,
  libellesDeLaSignatureSurPlace,
  navigationAdmise,
  ouvrirLaSignatureSurPlace,
  signatureSurPlaceOfferte,
  verifierLAdresse,
} from '../signature-sur-place';

/**
 * Critère 7.6 (ADR-0209, ADR-0262) : l'usager, ou son représentant légal, signe sur place dans une session intégrée de
 * VinaSign, depuis l'application de l'intervenant. Cas : `cas-d-essai-signature-sur-place.md` (SP-01 à SP-09).
 */

const ORIGINE = 'https://vinasign.exemple.ca';
const SESSION: SessionSurPlace = { enveloppe: 'env-1', adresse: `${ORIGINE}/integre/jeton_A-1`, origine: ORIGINE,
  expireLe: '2026-12-13T10:05:00Z' };
const CONSTAT: ContenuDeConfirmation = { statut: 'realise', debut: '2026-12-13T09:00', fin: '2026-12-13T09:45',
  dureeMinutes: 45, motif: null, precision: null };
const SAISIE: SaisieDeLaPreuve = { ...SAISIE_VIDE, signataire: '  Louise Tremblay ', moyen: 'SUR_PLACE' };
const OCCURRENCE: OccurrenceEnLigne = { occurrence: 'o-1', usager: 'Tremblay, Louise', lieu: '', mecanismes: [],
  serviceRendu: null };

class FournisseurEnMemoire implements SignaturesSurPlaceEnLigne {
  readonly ouvertes: { occurrence: string; commande: CommandeConstatEnLigne }[] = [];
  readonly annulees: { occurrence: string; enveloppe: string; commande: CommandeConstatEnLigne }[] = [];
  session: SessionSurPlace = SESSION;
  refus: unknown = null;
  refusDAnnulation = false;

  async ouvrir(occurrence: string, commande: CommandeConstatEnLigne) {
    if (this.refus !== null) {
      throw this.refus;
    }
    this.ouvertes.push({ occurrence, commande });
    return this.session;
  }

  async annuler(occurrence: string, enveloppe: string, commande: CommandeConstatEnLigne) {
    this.annulees.push({ occurrence, enveloppe, commande });
    if (this.refusDAnnulation) {
      throw new Error('VinaSign indisponible');
    }
  }
}

class ServeurEnMemoire implements ConfirmationsEnLigne {
  readonly recues: CommandeConstatEnLigne[] = [];
  refus: unknown = null;

  async occurrence() {
    return OCCURRENCE;
  }

  async confirmer(_occurrence: string, commande: CommandeConstatEnLigne) {
    if (this.refus !== null) {
      throw this.refus;
    }
    this.recues.push(commande);
    return OCCURRENCE;
  }
}

async function ouvrir(fournisseur = new FournisseurEnMemoire()): Promise<SignatureOuverte> {
  const ouverte = await ouvrirLaSignatureSurPlace(fournisseur, 'o-1', { constat: CONSTAT, saisie: SAISIE });
  assert.ok('session' in ouverte);
  return ouverte;
}

describe('Signature sur place dans VinaSign, depuis l’appareil (ADR-0209, ADR-0262)', () => {
  it('SP-01 : seule une session intégrée sur l’origine configurée, en https, est affichée', () => {
    assert.equal(verifierLAdresse(SESSION.adresse, ORIGINE), ORIGINE);
    assert.equal(verifierLAdresse(`${ORIGINE}/integre/abc?langue=fr`, ORIGINE), ORIGINE);
    assert.equal(verifierLAdresse('https://VINASIGN.exemple.ca/integre/abc', ORIGINE), ORIGINE);
    for (const refusee of ['http://vinasign.exemple.ca/integre/abc', 'https://autre.exemple.ca/integre/abc',
      `${ORIGINE}/s/abc`, `${ORIGINE}/integre/abc/plus`, `${ORIGINE}/integre/a%20b`, 'pas une adresse',
      `${ORIGINE}:8443/integre/abc`, 'javascript:alert(1)']) {
      assert.throws(() => verifierLAdresse(refusee, ORIGINE), AdresseDeSessionRefusee, refusee);
    }
  });

  it('SP-01 : en http, seulement sur le poste du développeur ou l’émulateur (10.0.2.2)', () => {
    for (const poste of ['http://localhost:8089', 'http://127.0.0.1:8089', 'http://10.0.2.2:8089']) {
      assert.equal(verifierLAdresse(`${poste}/integre/j1`, poste), poste);
    }
    assert.throws(() => verifierLAdresse('http://192.168.0.2:8089/integre/j1', 'http://192.168.0.2:8089'),
      (erreur: Error) => erreur instanceof AdresseDeSessionRefusee && erreur.name === 'AdresseDeSessionRefusee'
        && /origine de VinaSign/.test(erreur.message));
  });

  it('SP-02 : la vue ne quitte jamais l’origine de VinaSign', () => {
    assert.equal(navigationAdmise(`${ORIGINE}/integre/abc`, ORIGINE), true);
    assert.equal(navigationAdmise(`${ORIGINE}/api/v1/signataire/x`, ORIGINE), true);
    assert.equal(navigationAdmise(ORIGINE, ORIGINE), true);
    assert.equal(navigationAdmise('https://ailleurs.exemple.ca/', ORIGINE), false);
    assert.equal(navigationAdmise('http://vinasign.exemple.ca/integre/abc', ORIGINE), false);
    assert.equal(navigationAdmise('about:blank', ORIGINE), false);
  });

  it('SP-03 : seuls les avis de VinaSign sont lus, en texte du pont natif ou en objet de l’iframe', () => {
    assert.equal(avisDuMessage('{"source":"vinasign","avis":"signed"}'), 'signed');
    assert.equal(avisDuMessage({ source: 'vinasign', avis: 'declined' }), 'declined');
    for (const autre of ['{"source":"autre","avis":"signed"}', '{"source":"vinasign","avis":"pirate"}', 'pas du json',
      null, 42, '"signed"', { avis: 'signed' }]) {
      assert.equal(avisDuMessage(autre), null, JSON.stringify(autre));
    }
  });

  it('SP-04 : chaque avis mène à un état, et chaque état fini s’annonce', () => {
    assert.deepEqual(['ready', 'signed', 'declined', 'error', 'closed'].map((avis) => etatApresAvis(avis as never)),
      ['session', 'signee', 'refusee', 'erreur', 'fermee']);
    assert.equal(annonceDeLEtat('session'), null);
    assert.equal(annonceDeLEtat('signee'), libellesDeLaSignatureSurPlace.signee);
    assert.equal(annonceDeLEtat('refusee'), libellesDeLaSignatureSurPlace.refusee);
    assert.equal(annonceDeLEtat('erreur'), libellesDeLaSignatureSurPlace.erreur);
    assert.equal(annonceDeLEtat('fermee'), libellesDeLaSignatureSurPlace.abandonnee);
  });

  it('SP-05 : l’ouverture envoie la confirmation telle qu’elle sera signée, sans tracé ni enveloppe', async () => {
    const fournisseur = new FournisseurEnMemoire();
    const ouverte = await ouvrir(fournisseur);
    assert.deepEqual(ouverte.session, SESSION);
    assert.equal(fournisseur.ouvertes.length, 1);
    assert.equal(fournisseur.ouvertes[0]!.occurrence, 'o-1');
    assert.deepEqual(fournisseur.ouvertes[0]!.commande, ouverte.commande);
    assert.equal(ouverte.commande.mode, 'SIGNATURE_DE_L_USAGER');
    assert.equal(ouverte.commande.statut, 'realise');
    assert.deepEqual(ouverte.commande.preuve, { signature: { signataire: 'Louise Tremblay', qualite: 'USAGER',
      trace: null, enveloppe: null } });
  });

  it('SP-05 : le représentant légal est déclaré comme tel', async () => {
    const fournisseur = new FournisseurEnMemoire();
    await ouvrirLaSignatureSurPlace(fournisseur, 'o-1', { constat: CONSTAT,
      saisie: { ...SAISIE, qualite: 'REPRESENTANT' } });
    assert.equal(fournisseur.ouvertes[0]!.commande.preuve?.signature?.qualite, 'REPRESENTANT');
  });

  it('SP-06 : sans nom, rien ne s’ouvre; un refus du serveur ou une adresse étrangère se disent', async () => {
    const fournisseur = new FournisseurEnMemoire();
    assert.deepEqual(await ouvrirLaSignatureSurPlace(fournisseur, 'o-1', { constat: CONSTAT,
      saisie: { ...SAISIE, signataire: '  ' } }), { erreur: 'Écrivez le nom de qui signe.' });
    assert.equal(fournisseur.ouvertes.length, 0);

    fournisseur.refus = new Error('Signature électronique indisponible');
    assert.deepEqual(await ouvrirLaSignatureSurPlace(fournisseur, 'o-1', { constat: CONSTAT, saisie: SAISIE }),
      { erreur: 'Signature électronique indisponible' });
    fournisseur.refus = 'sans message';
    assert.deepEqual(await ouvrirLaSignatureSurPlace(fournisseur, 'o-1', { constat: CONSTAT, saisie: SAISIE }),
      { erreur: libellesDeLaSignatureSurPlace.erreur });

    fournisseur.refus = null;
    fournisseur.session = { ...SESSION, adresse: 'https://piege.exemple.ca/integre/abc' };
    assert.deepEqual(await ouvrirLaSignatureSurPlace(fournisseur, 'o-1', { constat: CONSTAT, saisie: SAISIE }),
      { erreur: 'Adresse de session hors de l’origine de VinaSign configurée.' });
  });

  it('SP-07 : la confirmation nomme l’enveloppe, et la même commande part', async () => {
    const ouverte = await ouvrir();
    const serveur = new ServeurEnMemoire();
    assert.deepEqual(await confirmerApresLaSignature(serveur, 'o-1', ouverte),
      { confirme: true, message: 'Service confirmé, avec sa preuve.' });
    assert.deepEqual(serveur.recues, [{ ...ouverte.commande, preuve: { signature: { signataire: 'Louise Tremblay',
      qualite: 'USAGER', trace: null, enveloppe: 'env-1' } } }]);
  });

  it('SP-07 : une enveloppe pas signée chez VinaSign est refusée par le serveur, et le refus se lit', async () => {
    const ouverte = await ouvrir();
    const serveur = new ServeurEnMemoire();
    serveur.refus = new Error('Le fournisseur ne dit pas cette signature faite.');
    assert.deepEqual(await confirmerApresLaSignature(serveur, 'o-1', ouverte),
      { confirme: false, message: 'Le fournisseur ne dit pas cette signature faite.' });
    serveur.refus = { statut: 500 };
    assert.deepEqual(await confirmerApresLaSignature(serveur, 'o-1', ouverte),
      { confirme: false, message: libellesDeLaSignatureSurPlace.erreur });
  });

  it('SP-07 : sans preuve de signature, la commande reste telle quelle', () => {
    const commande = { mode: 'PAR_L_INTERVENANT', preuve: null } as unknown as CommandeConstatEnLigne;
    assert.equal(avecLEnveloppe(commande, 'env-1'), commande);
  });

  it('SP-08 : l’abandon annule l’enveloppe; un échec d’annulation ne bloque pas', async () => {
    const fournisseur = new FournisseurEnMemoire();
    const ouverte = await ouvrir(fournisseur);
    assert.equal(await abandonnerLaSignature(fournisseur, 'o-1', ouverte), libellesDeLaSignatureSurPlace.abandonnee);
    assert.deepEqual(fournisseur.annulees, [{ occurrence: 'o-1', enveloppe: 'env-1', commande: ouverte.commande }]);
    fournisseur.refusDAnnulation = true;
    assert.equal(await abandonnerLaSignature(fournisseur, 'o-1', ouverte), libellesDeLaSignatureSurPlace.abandonnee);
  });

  it('SP-09 : offerte seulement en ligne et si l’établissement l’a retenue; jamais mise en file', async () => {
    const offre = { fournisseur: 'vinasign', origine: ORIGINE };
    assert.equal(signatureSurPlaceOfferte(offre, false), true);
    assert.equal(signatureSurPlaceOfferte(offre, true), false);
    assert.equal(signatureSurPlaceOfferte(null, false), false);
    assert.equal(signatureSurPlaceOfferte(undefined, false), false);
    assert.equal(signatureSurPlaceOfferte({ fournisseur: '', origine: ORIGINE }, false), false);
    assert.equal(signatureSurPlaceOfferte({ fournisseur: 'vinasign', origine: '' }, false), false);

    assert.deepEqual(preuveDepuis('SIGNATURE_DE_L_USAGER', SAISIE),
      { erreur: 'La signature sur place exige le réseau : faites tracer la signature, ou taper le nom.' });
    const enFile: unknown[] = [];
    const resultat = await confirmerHorsLigne(async (constat) => enFile.push(constat), 'SIGNATURE_DE_L_USAGER',
      { constat: CONSTAT, saisie: SAISIE });
    assert.equal(resultat.confirme, false);
    assert.deepEqual(enFile, []);
  });

  it('SP-10 : la session prend les deux tiers de la fenêtre, et tient sur un téléphone couché', () => {
    assert.equal(hauteurDeLaSession(800), 533);
    assert.equal(hauteurDeLaSession(360), 280);
    assert.equal(hauteurDeLaSession(0), 280);
  });
});

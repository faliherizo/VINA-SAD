import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  correctionDeLaSignature,
  etapeAttendue,
  libelleDuGeste,
  libellesDesSignatures,
  phraseDeLEchec,
} from '../libelles-des-signatures';
import {
  ActionDeSignature,
  CleDuDocument,
  DocumentATraiter,
  DocumentDeSignature,
  EtapeRefusable,
  GestePrepare,
  LONGUEUR_DU_MOTIF,
  PortDesSignatures,
  PreuveDIdentite,
  SaisieDeLaSignature,
  accomplirLeGeste,
  cleDe,
  gestesOfferts,
  preparerLeGeste,
} from '../signatures';

const A_TRAITER: DocumentATraiter = {
  usager: 'u-1',
  nomDeLUsager: 'Tremblay, Louise',
  type: 'PTI',
  libelleDuType: "Plan thérapeutique infirmier",
  document: 'd-1',
  titre: 'PTI du 2026-12-01',
  auteur: 'Roy, Nadia',
  signeLeLocal: '2026-12-01 14:05',
  etape: 'COSIGNATURE',
  role: { libelle: 'Infirmière clinicienne' },
  rang: 2,
};

function document(actions: readonly ActionDeSignature[], exigee?: boolean): DocumentDeSignature {
  return {
    libelleDuType: 'Plan thérapeutique infirmier',
    titre: 'PTI du 2026-12-01',
    auteur: 'Roy, Nadia',
    empreinte: 'ab12',
    integre: true,
    actes: [],
    actions,
    ...(exigee === undefined ? {} : { signaturePersonnelle: { exigee } }),
  };
}

const SAISIE: SaisieDeLaSignature = { motDePasse: 'secret', code: '', motif: '', lu: true };

class ErreurDuServeur extends Error {
  constructor(readonly statut: number) {
    super(`refus ${statut}`);
  }
}

interface Appel {
  readonly quoi: string;
  readonly avec: unknown;
}

function port(echecs: { preuve?: Error; acte?: Error } = {}): PortDesSignatures & { appels: Appel[] } {
  const appels: Appel[] = [];
  return {
    appels,
    aTraiter: async () => [A_TRAITER],
    document: async () => document(['COSIGNER']),
    reauthentifier: async (preuve: PreuveDIdentite) => {
      appels.push({ quoi: 'preuve', avec: preuve });
      if (echecs.preuve) throw echecs.preuve;
    },
    agir: async (cle: CleDuDocument, action: ActionDeSignature) => {
      appels.push({ quoi: 'acte', avec: { cle, action } });
      if (echecs.acte) throw echecs.acte;
    },
    refuser: async (cle: CleDuDocument, etape: EtapeRefusable, motif: string) => {
      appels.push({ quoi: 'refus', avec: { cle, etape, motif } });
      if (echecs.acte) throw echecs.acte;
    },
  };
}

const COSIGNER: GestePrepare = {
  preuve: { motDePasse: 'secret' },
  geste: { nature: 'acte', action: 'COSIGNER' },
  motif: null,
};

describe('US-591 — documents à signer sur le téléphone', () => {
  it('CE-01 : les gestes viennent des actions du serveur; un refus suit la cosignature et l’approbation', () => {
    assert.deepEqual(gestesOfferts(document(['COSIGNER'])), [
      { nature: 'acte', action: 'COSIGNER' },
      { nature: 'refus', etape: 'COSIGNATURE' },
    ]);
    assert.deepEqual(gestesOfferts(document(['APPROUVER'], false)), [
      { nature: 'acte', action: 'APPROUVER' },
      { nature: 'refus', etape: 'APPROBATION' },
    ]);
    assert.deepEqual(gestesOfferts(document(['SIGNER'])), [{ nature: 'acte', action: 'SIGNER' }]);
    assert.deepEqual(gestesOfferts(document([])), []);
    assert.deepEqual(gestesOfferts(document(['COSIGNER'], true)), [], 'signature personnelle : sur le poste');
    assert.deepEqual(cleDe(A_TRAITER), { usager: 'u-1', type: 'PTI', document: 'd-1' });
  });

  it('CE-02 : la saisie exige la lecture, le mot de passe et, pour un refus, un motif borné', () => {
    const cosigner = { nature: 'acte', action: 'COSIGNER' } as const;
    const refus = { nature: 'refus', etape: 'COSIGNATURE' } as const;
    assert.deepEqual(preparerLeGeste(cosigner, { ...SAISIE, lu: false }), { valide: false, champ: 'lecture' });
    assert.deepEqual(preparerLeGeste(cosigner, { ...SAISIE, motDePasse: '' }), { valide: false, champ: 'motDePasse' });
    assert.deepEqual(preparerLeGeste(refus, { ...SAISIE, motif: '   ' }), { valide: false, champ: 'motif' });
    assert.deepEqual(preparerLeGeste(refus, { ...SAISIE, motif: 'x'.repeat(LONGUEUR_DU_MOTIF + 1) }),
      { valide: false, champ: 'motif' });
    assert.deepEqual(preparerLeGeste(cosigner, { ...SAISIE, motif: 'oublié là', code: ' 123456 ' }), {
      valide: true,
      corps: { preuve: { motDePasse: 'secret', code: '123456' }, geste: cosigner, motif: null },
    });
    assert.deepEqual(preparerLeGeste(refus, { ...SAISIE, motif: ' Dose à revoir ' }), {
      valide: true,
      corps: { preuve: { motDePasse: 'secret' }, geste: refus, motif: 'Dose à revoir' },
    });
  });

  it('CE-03 : l’identité est confirmée avant l’acte, puis l’acte ou le refus part', async () => {
    const cle = cleDe(A_TRAITER);
    const p = port();
    assert.deepEqual(await accomplirLeGeste(p, cle, COSIGNER), { reussi: true });
    assert.deepEqual(p.appels.map((a) => a.quoi), ['preuve', 'acte']);
    assert.deepEqual(p.appels[1]?.avec, { cle, action: 'COSIGNER' });

    const r = port();
    const refus: GestePrepare = { ...COSIGNER, geste: { nature: 'refus', etape: 'APPROBATION' }, motif: 'Incomplet' };
    assert.deepEqual(await accomplirLeGeste(r, cle, refus), { reussi: true });
    assert.deepEqual(r.appels[1], { quoi: 'refus', avec: { cle, etape: 'APPROBATION', motif: 'Incomplet' } });
    const sansMotif = port();
    await accomplirLeGeste(sansMotif, cle, { ...refus, motif: null });
    assert.deepEqual(sansMotif.appels[1]?.avec, { cle, etape: 'APPROBATION', motif: '' });
  });

  it('CE-04 : chaque échec dit ce que la personne peut faire ensuite', async () => {
    const cle = cleDe(A_TRAITER);
    const issue = async (echecs: { preuve?: Error; acte?: Error }) => accomplirLeGeste(port(echecs), cle, COSIGNER);
    assert.deepEqual(await issue({ preuve: new ErreurDuServeur(401) }), { reussi: false, echec: 'identite' });
    assert.deepEqual(await issue({ preuve: new ErreurDuServeur(400) }), { reussi: false, echec: 'identite' });
    assert.deepEqual(await issue({ preuve: new TypeError('Network request failed') }),
      { reussi: false, echec: 'hors-ligne' });
    assert.deepEqual(await issue({ preuve: new ErreurDuServeur(503) }), { reussi: false, echec: 'indisponible' });
    assert.deepEqual(await issue({ acte: new ErreurDuServeur(409) }), { reussi: false, echec: 'document-change' });
    assert.deepEqual(await issue({ acte: new ErreurDuServeur(403) }), { reussi: false, echec: 'identite' });
    assert.deepEqual(await issue({ acte: new ErreurDuServeur(401) }), { reussi: false, echec: 'identite' });
    assert.deepEqual(await issue({ acte: new ErreurDuServeur(503) }), { reussi: false, echec: 'indisponible' });
    assert.deepEqual(await issue({ acte: new ErreurDuServeur(422) }), { reussi: false, echec: 'refuse' });
    const preuveRefusee = port({ preuve: new ErreurDuServeur(401) });
    await accomplirLeGeste(preuveRefusee, cle, COSIGNER);
    assert.deepEqual(preuveRefusee.appels.map((a) => a.quoi), ['preuve'], 'aucun acte sans identité confirmée');
    const nul = { ...port(), reauthentifier: async () => Promise.reject(null) };
    assert.deepEqual(await accomplirLeGeste(nul, cle, COSIGNER), { reussi: false, echec: 'hors-ligne' });
  });

  it('CE-05 : libellés — étape attendue, geste, correction et échec écrits', () => {
    assert.equal(etapeAttendue(A_TRAITER), 'Cosignature attendue (étape 2)');
    assert.equal(etapeAttendue({ ...A_TRAITER, etape: 'APPROBATION', rang: 0 }), 'Approbation attendue');
    assert.equal(libelleDuGeste({ nature: 'acte', action: 'APPROUVER' }), 'Approuver');
    assert.equal(libelleDuGeste({ nature: 'acte', action: 'SIGNER' }), 'Signer');
    assert.equal(libelleDuGeste({ nature: 'refus', etape: 'COSIGNATURE' }), 'Refuser la cosignature');
    assert.match(correctionDeLaSignature('lecture'), /J’ai lu le document/);
    assert.match(correctionDeLaSignature('motif'), /pourquoi/);
    assert.match(correctionDeLaSignature('motDePasse'), /mot de passe/);
    assert.match(phraseDeLEchec('document-change'), /relisez-le/);
    assert.match(phraseDeLEchec('hors-ligne'), /retour du réseau/);
    assert.match(phraseDeLEchec('identite'), /Identité non confirmée/);
    assert.match(phraseDeLEchec('indisponible'), /Rien n’a été consigné/);
    assert.match(phraseDeLEchec('refuse'), /refusé/);
    assert.equal(libellesDesSignatures.pour('PTI', 'Tremblay, Louise'), 'PTI · Tremblay, Louise');
    assert.equal(libellesDesSignatures.signePar('Roy, Nadia', '2026-12-01 14:05'),
      'Signé par Roy, Nadia le 2026-12-01 14:05');
    assert.equal(libellesDesSignatures.attendu('Infirmière'), 'Attendu de : Infirmière');
    assert.equal(libellesDesSignatures.lire('PTI'), 'Lire « PTI »');
    assert.equal(libellesDesSignatures.empreinte('ab'), 'Empreinte : ab');
    assert.equal(libellesDesSignatures.reussi('Cosigner'), 'Cosigner : c’est fait.');
  });
});

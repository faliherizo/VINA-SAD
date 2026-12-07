import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  DiscussionDEquipe,
  FilDEchange,
  LONGUEUR_DU_MESSAGE,
  PortDesEchanges,
  RangementDesReponses,
  ReponseEnAttente,
  envoyerLesReponsesEnAttente,
  envoyerOuGarder,
  garderEnAttente,
  preparerLeMessage,
  rangerLesDiscussions,
  reponsesEnAttente,
} from '../echanges';
import {
  correctionDuMessage,
  enTeteDuMessage,
  libellesDesEchanges,
  momentDuMessage,
  phraseDeLEnvoi,
  phraseDuBilan,
  resumeDeLaDiscussion,
} from '../libelles-des-echanges';

function discussion(identifiant: string, nature: DiscussionDEquipe['nature'], nonLus: number,
  dernierMessageLe: string | null, archive = false): DiscussionDEquipe {
  return {
    identifiant, nature, nom: `Fil ${identifiant}`, nonLus, dernierMessageLe, dernierAuteur: 'Roy, Nadia',
    apercu: 'Visite déplacée à 15 h', archive,
  };
}

class ErreurDuServeur extends Error {
  constructor(readonly statut: number) {
    super(`refus ${statut}`);
  }
}

function coffre(initiales: readonly ReponseEnAttente[] = []): RangementDesReponses & { ecritures: number } {
  let garde: unknown = initiales.length > 0 ? initiales : null;
  const c = {
    ecritures: 0,
    lire: async <T,>() => garde as T | null,
    ecrire: async (_entree: 'reponsesEnAttente', donnees: unknown) => {
      c.ecritures += 1;
      garde = donnees;
    },
  };
  return c;
}

function port(refus: (texte: string) => Error | null = () => null): PortDesEchanges & { envoyes: string[] } {
  const envoyes: string[] = [];
  return {
    envoyes,
    discussions: async () => ({ discussions: [], nonLus: 0 }),
    fil: async () => ({}) as FilDEchange,
    marquerLu: async () => undefined,
    envoyer: async (_fil: string, texte: string) => {
      const erreur = refus(texte);
      if (erreur) throw erreur;
      envoyes.push(texte);
    },
  };
}

const reponse = (texte: string): ReponseEnAttente => ({ fil: 'f-1', texte, ecriteLe: '2026-12-07T13:00:00Z' });

describe('US-592 — messages de l’équipe sur le téléphone', () => {
  it('CE-01 : non lus en tête, puis l’équipe avant les groupes et les fils à deux, puis le plus récent; sans archives', () => {
    const rangees = rangerLesDiscussions([
      discussion('a-deux-recent', 'A_DEUX', 0, '2026-12-07T12:00:00Z'),
      discussion('transverse', 'TRANSVERSE', 0, '2026-12-07T13:00:00Z'),
      discussion('equipe', 'EQUIPE', 0, '2026-12-06T08:00:00Z'),
      discussion('a-deux-non-lu', 'A_DEUX', 2, '2026-12-05T08:00:00Z'),
      discussion('a-deux-ancien', 'A_DEUX', 0, '2026-12-01T08:00:00Z'),
      discussion('a-deux-vide', 'A_DEUX', 0, null),
      discussion('archive', 'EQUIPE', 5, '2026-12-07T13:00:00Z', true),
    ]);
    assert.deepEqual(rangees.map((d) => d.identifiant),
      ['a-deux-non-lu', 'equipe', 'transverse', 'a-deux-recent', 'a-deux-ancien', 'a-deux-vide']);
  });

  it('CE-02 : une réponse est rognée, non vide, et bornée à 4000 caractères', () => {
    assert.deepEqual(preparerLeMessage('  Bien reçu  '), { valide: true, texte: 'Bien reçu' });
    assert.deepEqual(preparerLeMessage('   '), { valide: false, raison: 'vide' });
    assert.deepEqual(preparerLeMessage('x'.repeat(LONGUEUR_DU_MESSAGE + 1)), { valide: false, raison: 'trop-long' });
    assert.equal(preparerLeMessage('x'.repeat(LONGUEUR_DU_MESSAGE)).valide, true);
  });

  it('CE-03 : envoyée en ligne; gardée au coffre sans réseau; refusée par le serveur, pas gardée', async () => {
    const c = coffre();
    assert.equal(await envoyerOuGarder(port(), c, reponse('un')), 'envoye');
    assert.deepEqual(await reponsesEnAttente(c), []);
    assert.equal(await envoyerOuGarder(port(() => new TypeError('Network request failed')), c, reponse('deux')),
      'en-attente');
    assert.equal(await envoyerOuGarder(port(() => new ErreurDuServeur(403)), c, reponse('trois')), 'refuse');
    assert.deepEqual(await reponsesEnAttente(c), [reponse('deux')]);
    await garderEnAttente(c, reponse('quatre'));
    assert.deepEqual((await reponsesEnAttente(c)).map((r) => r.texte), ['deux', 'quatre']);
  });

  it('CE-04 : les réponses en attente partent dans l’ordre; la suite attend au premier échec réseau', async () => {
    const vide = coffre();
    assert.deepEqual(await envoyerLesReponsesEnAttente(port(), vide), { envoyees: 0, refusees: 0, enAttente: 0 });
    assert.equal(vide.ecritures, 0, 'rien à réécrire');

    const c = coffre([reponse('a'), reponse('b'), reponse('c'), reponse('d')]);
    const p = port((texte) => (texte === 'b' ? new ErreurDuServeur(403) : texte === 'c' ? new TypeError('réseau') : null));
    assert.deepEqual(await envoyerLesReponsesEnAttente(p, c), { envoyees: 1, refusees: 1, enAttente: 2 });
    assert.deepEqual(p.envoyes, ['a']);
    assert.deepEqual((await reponsesEnAttente(c)).map((r) => r.texte), ['c', 'd']);

    const coupe = coffre([reponse('x')]);
    assert.deepEqual(await envoyerLesReponsesEnAttente(port(() => new TypeError('réseau')), coupe),
      { envoyees: 0, refusees: 0, enAttente: 1 });
    assert.equal(coupe.ecritures, 0, 'rien n’a bougé');
  });

  it('CE-05 : libellés — moment, résumé du fil avec « Non lu » écrit, en-tête, issues et bilan', () => {
    const maintenant = new Date(2026, 11, 7, 14, 0);
    assert.equal(momentDuMessage(new Date(2026, 11, 7, 8, 5).toISOString(), maintenant), '08 h 05');
    assert.match(momentDuMessage(new Date(2026, 11, 6, 8, 5).toISOString(), maintenant), /^6 déc/);
    const d = discussion('e', 'EQUIPE', 1, new Date(2026, 11, 7, 9, 30).toISOString());
    assert.equal(resumeDeLaDiscussion(d, maintenant), "Groupe de l'équipe · Non lu · 09 h 30\nRoy, Nadia : Visite déplacée à 15 h");
    assert.equal(resumeDeLaDiscussion({ ...d, nonLus: 3, dernierAuteur: null }, maintenant),
      "Groupe de l'équipe · 3 non lus · 09 h 30\nVisite déplacée à 15 h");
    assert.equal(resumeDeLaDiscussion({ ...d, nature: 'A_DEUX', nonLus: 0, dernierMessageLe: null, apercu: null },
      maintenant), 'À deux');
    assert.equal(resumeDeLaDiscussion({ ...d, nature: 'TRANSVERSE', nonLus: 0 }, maintenant).split('\n')[0],
      'Groupe · 09 h 30');
    const message = { identifiant: 'm', auteur: 'inf.roy', nomAuteur: 'Roy, Nadia', texte: 'Oui',
      envoyeLe: new Date(2026, 11, 7, 10, 0).toISOString() };
    assert.equal(enTeteDuMessage(message, 'inf.roy', maintenant), 'Vous · 10 h 00');
    assert.equal(enTeteDuMessage(message, 'autre', maintenant), 'Roy, Nadia · 10 h 00');
    assert.match(phraseDeLEnvoi('envoye'), /envoyée/);
    assert.match(phraseDeLEnvoi('en-attente'), /retour du réseau/);
    assert.match(phraseDeLEnvoi('refuse'), /refusé/);
    assert.equal(phraseDuBilan({ envoyees: 0, refusees: 0, enAttente: 3 }), null);
    assert.equal(phraseDuBilan({ envoyees: 1, refusees: 0, enAttente: 0 }), '1 réponse en attente envoyée.');
    assert.equal(phraseDuBilan({ envoyees: 2, refusees: 2, enAttente: 0 }),
      '2 réponses en attente envoyées. 2 réponses refusées par le serveur.');
    assert.equal(phraseDuBilan({ envoyees: 0, refusees: 1, enAttente: 0 }), '1 réponse refusée par le serveur.');
    assert.equal(libellesDesEchanges.ouvrir('Équipe', 0), 'Équipe');
    assert.equal(libellesDesEchanges.ouvrir('Équipe', 1), 'Équipe, 1 non lu');
    assert.equal(libellesDesEchanges.ouvrir('Équipe', 2), 'Équipe, 2 non lus');
    assert.equal(libellesDesEchanges.prive('Roy'), 'En privé à Roy');
    assert.equal(libellesDesEchanges.enAttente(1), '1 réponse en attente du réseau : envoi au retour.');
    assert.equal(libellesDesEchanges.enAttente(2), '2 réponses en attente du réseau : envois au retour.');
    assert.match(correctionDuMessage.vide, /Écrivez/);
  });
});

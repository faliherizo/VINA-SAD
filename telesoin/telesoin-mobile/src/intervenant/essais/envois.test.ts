import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  ConsignationDesDecisions,
  LONGUEUR_DU_MOTIF_D_ECART,
  PortDesReconciliations,
  etatDesEnvois,
  motifDEcartValide,
  pourQuiEtQuand,
  temoinDes,
  trancher,
} from '../envois';
import { FileDeSaisies, TraceDeSaisie } from '../file-de-saisies';
import { libellesDesEnvois, phraseDeLaDecision } from '../libelles-des-envois';
import { HorlogeReglable, PAQUET, VISITE, coffreEnMemoire, identifiantsSuivis } from './doublures';

function trace(identifiantClient: string, etat: TraceDeSaisie['etat'], tache: string | null = null): TraceDeSaisie {
  return { identifiantClient, nature: 'NOTE_D_INTERVENTION', occurrence: VISITE.occurrence, etat, motif: null, tache };
}

class ErreurDuServeur extends Error {
  constructor(readonly statut: number) {
    super(`refus ${statut}`);
  }
}

function port(erreur: Error | null = null): PortDesReconciliations & { appels: unknown[] } {
  const appels: unknown[] = [];
  return {
    appels,
    consulter: async () => { throw new Error('non employé'); },
    appliquer: async (tache: string, versionLue: number) => {
      appels.push({ appliquer: tache, versionLue });
      if (erreur) throw erreur;
    },
    ecarter: async (tache: string, motif: string) => {
      appels.push({ ecarter: tache, motif });
      if (erreur) throw erreur;
    },
  };
}

function file(): ConsignationDesDecisions & { consignees: unknown[] } {
  const consignees: unknown[] = [];
  return {
    consignees,
    consignerLaDecision: async (identifiantClient, etat, motif) => {
      consignees.push({ identifiantClient, etat, motif });
    },
  };
}

const CONFLIT = { ...trace('c-1', 'en-conflit', 't-1'), tache: 't-1' };

describe('US-593 — témoin et écran des envois (M10)', () => {
  it('CE-01 : l’état sépare l’attente, les conflits et les refus', () => {
    const etat = etatDesEnvois([trace('a', 'en-attente'), trace('b', 'envoyee'), trace('c', 'en-conflit', 't'),
      trace('d', 'refusee')], false);
    assert.deepEqual([etat.enAttente, etat.aTrancher, etat.refusees].map((liste) => liste.map((t) => t.identifiantClient)),
      [['a'], ['c'], ['d']]);
    assert.equal(etat.enLigne, false);
  });

  it('CE-02 : le témoin le dit en mots, et son ton appelle une décision', () => {
    const temoin = (traces: readonly TraceDeSaisie[], enLigne: boolean) => temoinDes(etatDesEnvois(traces, enLigne));
    assert.deepEqual(temoin([trace('b', 'envoyee')], true), { texte: 'tout est envoyé', ton: 'calme' });
    assert.deepEqual(temoin([], false), { texte: 'hors ligne, rien en attente', ton: 'attente' });
    assert.deepEqual(temoin([trace('a', 'en-attente')], true), { texte: '1 saisie en attente', ton: 'attente' });
    assert.deepEqual(temoin([trace('a', 'en-attente'), trace('b', 'en-attente')], false),
      { texte: 'hors ligne · 2 saisies en attente', ton: 'attente' });
    assert.deepEqual(temoin([trace('c', 'en-conflit', 't'), trace('a', 'en-attente')], true),
      { texte: '1 à trancher · 1 saisie en attente', ton: 'decision' });
  });

  it('CE-03 : pour qui et quand, d’après le paquet; rien d’inventé', () => {
    assert.match(pourQuiEtQuand(trace('a', 'en-attente'), PAQUET) ?? '', new RegExp(`${VISITE.jour} ${VISITE.debut}$`));
    assert.equal(pourQuiEtQuand(trace('a', 'en-attente'), null), null);
    assert.equal(pourQuiEtQuand({ ...trace('a', 'en-attente'), occurrence: 'disparue' }, PAQUET), null);
    const sansDossier = { ...PAQUET, dossiers: [] };
    assert.equal(pourQuiEtQuand(trace('a', 'en-attente'), sansDossier), `${VISITE.jour} ${VISITE.debut}`);
  });

  it('CE-04 : garder la mienne applique sous la version lue, puis la file la compte envoyée', async () => {
    const p = port();
    const f = file();
    assert.equal(await trancher(p, f, CONFLIT, { sens: 'garder', versionLue: 4 }), 'consignee');
    assert.deepEqual(p.appels, [{ appliquer: 't-1', versionLue: 4 }]);
    assert.deepEqual(f.consignees, [{ identifiantClient: 'c-1', etat: 'envoyee', motif: null }]);
  });

  it('CE-05 : écarter transmet le motif rogné, puis la file la compte refusée avec ce motif', async () => {
    const p = port();
    const f = file();
    assert.equal(await trancher(p, f, CONFLIT, { sens: 'ecarter', motif: '  Doublon de la saisie du bureau ' }),
      'consignee');
    assert.deepEqual(p.appels, [{ ecarter: 't-1', motif: 'Doublon de la saisie du bureau' }]);
    assert.deepEqual(f.consignees, [{ identifiantClient: 'c-1', etat: 'refusee', motif: 'Écartée : Doublon de la saisie du bureau' }]);
    assert.equal(motifDEcartValide('  '), false);
    assert.equal(motifDEcartValide('x'.repeat(LONGUEUR_DU_MOTIF_D_ECART + 1)), false);
    assert.equal(motifDEcartValide('Doublon'), true);
  });

  it('CE-06 : un échec ne consigne rien, et dit quoi faire', async () => {
    const issue = async (erreur: Error) => {
      const f = file();
      const resultat = await trancher(port(erreur), f, CONFLIT, { sens: 'garder', versionLue: 1 });
      assert.deepEqual(f.consignees, []);
      return resultat;
    };
    assert.equal(await issue(new ErreurDuServeur(409)), 'version-changee');
    assert.equal(await issue(new ErreurDuServeur(403)), 'non-permise');
    assert.equal(await issue(new ErreurDuServeur(401)), 'non-permise');
    assert.equal(await issue(new ErreurDuServeur(422)), 'refusee');
    assert.equal(await issue(new TypeError('Network request failed')), 'hors-ligne');
    for (const cas of ['consignee', 'version-changee', 'non-permise', 'hors-ligne', 'refusee'] as const) {
      assert.ok(phraseDeLaDecision(cas).length > 0);
    }
    assert.match(phraseDeLaDecision('version-changee'), /relisez/);
  });

  it('CE-07 : la file consigne la décision sur la seule trace en conflit', async () => {
    const horloge = new HorlogeReglable(new Date('2026-11-20T15:00:00Z'));
    const coffre = coffreEnMemoire(horloge);
    const saisies = new FileDeSaisies(coffre, identifiantsSuivis(), horloge.horloge);
    await saisies.noter(VISITE, { type: 'EVOLUTION', resume: 'Plaie propre', dureeMinutes: 20,
      realiseeA: '2026-11-20T14:30:00Z' });
    await saisies.noter(VISITE, { type: 'EVOLUTION', resume: 'Deuxième', dureeMinutes: 10,
      realiseeA: '2026-11-20T14:40:00Z' });
    const [premiere, deuxieme] = (await saisies.enAttente()).map((s) => s.identifiantClient);
    await saisies.accuser([
      { identifiantClient: premiere!, issue: 'EN_CONFLIT', dejaRecue: false, motif: 'Visite modifiée', tache: 't-1' },
      { identifiantClient: deuxieme!, issue: 'APPLIQUEE', dejaRecue: false, motif: null, tache: null },
    ]);
    await saisies.consignerLaDecision(premiere!, 'refusee', 'Écartée : doublon');
    await saisies.consignerLaDecision(deuxieme!, 'refusee', 'ne doit rien changer');
    const etats = await saisies.etats();
    // Les plus récentes d'abord.
    assert.deepEqual(etats.map((t) => [t.identifiantClient, t.etat, t.motif]), [
      [deuxieme, 'envoyee', null],
      [premiere, 'refusee', 'Écartée : doublon'],
    ]);
  });

  it('CE-08 : libellés', () => {
    assert.equal(libellesDesEnvois.temoin('tout est envoyé'), 'État des envois : tout est envoyé');
    assert.equal(libellesDesEnvois.enAttente(2), "En attente sur l'appareil (2)");
    assert.equal(libellesDesEnvois.aTrancher(1), 'À trancher (1)');
    assert.equal(libellesDesEnvois.refusees(3), 'Refusées par le serveur (3)');
    assert.equal(libellesDesEnvois.voir('Note'), 'Voir le conflit : Note');
    assert.equal(libellesDesEnvois.effacement('2026-12-08T17:30:00Z', 'America/Toronto'),
      'Effacement le 8 décembre 2026 à 12 h 30, réseau ou non.');
  });
});

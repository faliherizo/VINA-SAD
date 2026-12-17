import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { bilan, etatDuReseau, expiration, libelleDeLEtat, libelles, provenance } from '../libelles';
import { dossierDe, dureeEnMinutes, heureLocale, obtenirLaTournee, parJour } from '../tournee';
import { coffreChiffre, HorlogeReglable, PAQUET, VISITE } from './doublures';

describe('Obtention de la tournée', () => {
  it('range au coffre le paquet du serveur, puis le relit sans réseau jusqu’à son échéance', async () => {
    const temps = new HorlogeReglable(new Date('2026-11-20T12:00:00Z'));
    const { coffre } = coffreChiffre(temps);

    assert.deepEqual(await obtenirLaTournee(coffre, async () => PAQUET), { paquet: PAQUET, provenance: 'serveur' });
    const horsLigne = () => Promise.reject(new TypeError('Network request failed'));
    assert.deepEqual(await obtenirLaTournee(coffre, horsLigne), { paquet: PAQUET, provenance: 'appareil' });

    temps.avancer(24 * 3600 * 1000);
    assert.deepEqual(await obtenirLaTournee(coffre, horsLigne), { paquet: null, provenance: 'aucune' });
  });

  it('trouve le dossier d’une visite, et aucun pour une visite sans usager emporté', () => {
    assert.equal(dossierDe(PAQUET, VISITE)?.nom, 'Gagnon, Rita');
    assert.equal(dossierDe(PAQUET, PAQUET.visites[0]!), null);
  });

  it('range les visites par jour et par heure', () => {
    const jours = parJour(PAQUET);
    assert.deepEqual(jours.map(([jour, visites]) => [jour, visites.map((visite) => visite.occurrence)]),
      [['2026-11-20', ['occ-1', 'occ-2']], ['2026-11-21', ['occ-3']]]);
  });

  it('prépare les heures de la confirmation', () => {
    assert.equal(heureLocale('2026-11-20', '09:00'), '2026-11-20T09:00');
    assert.equal(dureeEnMinutes('09:00', '10:15'), 75);
    assert.equal(dureeEnMinutes('10:00', '09:00'), 0);
    assert.equal(dureeEnMinutes('9', ''), 0);
  });
});

describe('Libellés de l’écran', () => {
  it('nomme chaque état en toutes lettres', () => {
    assert.equal(libelleDeLEtat('en-attente'), 'En attente d’envoi');
    assert.equal(libelleDeLEtat('envoyee'), 'Envoyée');
    assert.match(libelleDeLEtat('en-conflit'), /réconciliation/);
    assert.equal(libelleDeLEtat('refusee'), 'Refusée');
  });

  it('dit d’où vient la tournée et quand elle s’efface', () => {
    assert.match(provenance('serveur', null), /à jour/);
    assert.equal(provenance('appareil', '2026-11-20T13:05:09.198210901Z', 'America/Toronto'),
      'Hors ligne : tournée téléchargée le 20 novembre 2026 à 08 h 05.');
    assert.match(provenance('appareil', null), /—/);
    assert.equal(provenance('aucune', null), libelles.aucunPaquet);
    assert.equal(expiration('2026-11-21T12:00:00Z', 'America/Toronto'),
      'Cette tournée s’effacera de l’appareil le 21 novembre 2026 à 07 h 00, réseau ou non.');
  });

  it('résume une synchronisation selon son issue', () => {
    const base = { envoyees: 1, enConflit: 0, refusees: 0, restantes: 0, horsLigne: false, refusDuServeur: null };
    assert.match(bilan(base), /terminée/);
    assert.match(bilan({ ...base, horsLigne: true }), /Pas de réseau/);
    assert.match(bilan({ ...base, refusDuServeur: 422 }), /422/);
  });

  it('TO-01 à TO-03 (US-552) : le bandeau hors ligne dit ce qui attend, et se tait en ligne', () => {
    assert.equal(etatDuReseau(true, 3), null);
    assert.match(etatDuReseau(false, 0) ?? '', /^Hors ligne : la tournée reste lisible/);
    assert.match(etatDuReseau(false, 1) ?? '', /^Hors ligne : 1 saisie attend sur l’appareil/);
    assert.match(etatDuReseau(false, 4) ?? '', /^Hors ligne : 4 saisies attendent .*au retour du réseau\.$/);
  });
});

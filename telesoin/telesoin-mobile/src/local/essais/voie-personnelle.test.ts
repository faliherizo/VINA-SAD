import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  DELAI_INITIAL_MS,
  DELAI_MAXIMAL_MS,
  Prise,
  SignalPersonnel,
  adresseDeLaVoie,
  codageDesTrames,
  lireLeSignal,
  lireLesTrames,
  ouvrirLaVoie,
} from '../voie-personnelle';

const NUL = '\u0000';

class PriseDouble implements Prise {
  onopen: (() => void) | null = null;
  onmessage: ((evenement: { readonly data: unknown }) => void) | null = null;
  onclose: (() => void) | null = null;
  onerror: (() => void) | null = null;
  readonly envoyees: string[] = [];
  readonly binaires: Uint8Array[] = [];
  fermee = false;

  send(trame: string | Uint8Array): void {
    if (typeof trame === 'string') {
      this.envoyees.push(trame);
    } else {
      this.binaires.push(trame);
    }
  }

  close(): void {
    this.fermee = true;
  }

  recevoir(donnees: string): void {
    this.onmessage?.({ data: donnees });
  }
}

/** Une horloge à la main : chaque attente est notée, et l'essai la déclenche quand il le décide. */
function banc(coder?: (trame: string) => string | Uint8Array) {
  const prises: PriseDouble[] = [];
  const attentes: { rappel: () => void; delai: number; annulee: boolean }[] = [];
  const recus: SignalPersonnel[] = [];
  const voie = ouvrirLaVoie('wss://api.exemple/ws/telesoin', (signal) => recus.push(signal), {
    ouvrirUnePrise: () => {
      const prise = new PriseDouble();
      prises.push(prise);
      return prise;
    },
    attendre: (rappel, delai) => {
      const attente = { rappel, delai, annulee: false };
      attentes.push(attente);
      return attente;
    },
    annulerLAttente: (attente) => {
      (attente as { annulee: boolean }).annulee = true;
    },
    coder,
  });
  const derniere = () => prises[prises.length - 1]!;
  return { prises, attentes, recus, voie, derniere };
}

describe('Voie individuelle du téléphone (US-633, ADR-0238)', () => {
  it('VP-01 : l’adresse suit celle de l’API, en ws ou wss', () => {
    assert.equal(adresseDeLaVoie('https://api.telesoin.exemple/'), 'wss://api.telesoin.exemple/ws/telesoin');
    assert.equal(adresseDeLaVoie('http://10.0.2.2:8080'), 'ws://10.0.2.2:8080/ws/telesoin');
  });

  it('VP-02 : se connecte, puis s’abonne à sa seule file, une fois connectée', () => {
    const { derniere } = banc();
    derniere().onopen?.();
    assert.match(derniere().envoyees[0]!, /^CONNECT\naccept-version:1\.2\n/);
    derniere().recevoir(`CONNECTED\nversion:1.2\n\n${NUL}`);
    assert.equal(derniere().envoyees[1], `SUBSCRIBE\nid:signaux\ndestination:/user/queue/signaux\n\n${NUL}`);
  });

  it('VP-03 : remet chaque signal lisible; ignore battements, corps étrangers et commandes inconnues', () => {
    const { derniere, recus } = banc();
    derniere().recevoir('\n');
    derniere().recevoir(`MESSAGE\ndestination:/user/queue/signaux\n\n{"nature":"MESSAGE","usager":"u1","appel":null}${NUL}`
      + `\nMESSAGE\n\n{"nature":"APPEL","usager":"u1"}${NUL}`);
    derniere().recevoir(`MESSAGE\n\npas du json${NUL}RECEIPT\n\n${NUL}MESSAGE${NUL}`);
    assert.deepEqual(recus, [{ nature: 'MESSAGE', usager: 'u1' }, { nature: 'APPEL', usager: 'u1' }]);
  });

  it('VP-04 : coupée, elle se reprend après un délai qui double jusqu’au plafond; connectée, le délai revient', () => {
    const { prises, attentes, derniere } = banc();
    const delais: number[] = [];
    for (let tour = 0; tour < 7; tour += 1) {
      derniere().onclose?.();
      delais.push(attentes.at(-1)!.delai);
      attentes.at(-1)!.rappel();
    }
    assert.deepEqual(delais, [2_000, 4_000, 8_000, 16_000, 32_000, DELAI_MAXIMAL_MS, DELAI_MAXIMAL_MS]);
    assert.equal(prises.length, 8);

    derniere().recevoir(`CONNECTED\n\n${NUL}`);
    derniere().onerror?.();
    assert.equal(attentes.at(-1)!.delai, DELAI_INITIAL_MS);
  });

  it('VP-05 : une trame ERROR ferme la prise et se reprend; un événement d’une prise perdue est ignoré', () => {
    const { prises, attentes, derniere } = banc();
    const premiere = derniere();
    premiere.recevoir(`ERROR\nmessage:refus\n\n${NUL}`);
    assert.equal(premiere.fermee, true);
    assert.equal(attentes.length, 1);
    premiere.onclose?.();
    assert.equal(attentes.length, 1, 'la fermeture qui suit l’erreur ne double pas la reprise');
    attentes[0]!.rappel();
    assert.equal(prises.length, 2);
  });

  it('VP-06 : fermée, elle annule la reprise en attente et ne se rouvre plus', () => {
    const { prises, attentes, voie, derniere } = banc();
    derniere().onclose?.();
    voie.fermer();
    assert.equal(attentes[0]!.annulee, true);

    const autre = banc();
    autre.voie.fermer();
    assert.equal(autre.derniere().fermee, true);
    autre.derniere().onclose?.();
    assert.equal(autre.attentes.length, 0);
    assert.equal(prises.length, 1);
  });

  it('VP-07 : lecture des trames et des signaux, à part', () => {
    assert.deepEqual(lireLesTrames(`\r\nCONNECTED${NUL}`), [{ commande: 'CONNECTED', corps: '' }]);
    assert.equal(lireLeSignal('{"nature":"AUTRE","usager":"u1"}'), null);
    assert.equal(lireLeSignal('{"nature":"LECTURE","usager":3}'), null);
    assert.deepEqual(lireLeSignal('{"nature":"LECTURE","usager":"u1"}'), { nature: 'LECTURE', usager: 'u1' });
  });

  it('VP-08 : sur l’application installée, les trames partent en binaire, octet nul compris (US-634)', () => {
    assert.equal(codageDesTrames('web'), undefined);
    const coder = codageDesTrames('android');
    const { derniere } = banc(coder);
    derniere().onopen?.();
    derniere().recevoir(`CONNECTED\nversion:1.2\n\n`);
    const [connexion, abonnement] = derniere().binaires.map((octets) => new TextDecoder().decode(octets));
    assert.deepEqual(derniere().envoyees, []);
    assert.ok(connexion!.startsWith('CONNECT\n') && connexion!.endsWith(NUL));
    assert.equal(abonnement, `SUBSCRIBE\nid:signaux\ndestination:/user/queue/signaux\n\n${NUL}`);
  });
});

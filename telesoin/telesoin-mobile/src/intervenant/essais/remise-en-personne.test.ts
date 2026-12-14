import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { echeanceDite, langueDeLaRemise, libellesDeLaRemise } from '../libelles-de-la-remise';
import {
  DemandeDeRemise,
  InvitationRemise,
  LienDActivationRefuse,
  PortailEnLigne,
  VuePortail,
  cheminDuCodeQr,
  codeQrDe,
  demandeEnPersonne,
  effacerEnQuittant,
  enGroupes,
  gesteDeRemise,
  lienComplet,
  phraseDeLEchec,
  remettreEnPersonne,
  tailleDuModule,
} from '../remise-en-personne';

/**
 * US-644 (ADR-0244, ADR-0265) : l'intervenante remet l'invitation au portail en personne, depuis l'application.
 * Cas : `cas-d-essai-remise-en-personne.md` (RP-01 à RP-10).
 */

const RACINE = 'https://telesoin.exemple.ca';
const JETON = 'AbCdEfGhIjKlMnOpQrStUv';
const REMISE: InvitationRemise = {
  invitation: { identifiant: 'i-1', etat: 'ACTIVE', echeance: '2026-12-21T15:00:00Z' },
  codeDeRemise: 'K7QP2M9X',
  lienDActivation: `/activation#jeton=${JETON}`,
  remise: { lien: 'EN_PERSONNE', code: 'EN_PERSONNE' },
};
const JAMAIS_INVITE: VuePortail = { compte: null, invitationDeLUsager: null };

class PortailEnMemoire implements PortailEnLigne {
  readonly appels: { geste: string; usager: string; demande?: DemandeDeRemise }[] = [];
  vue: VuePortail = JAMAIS_INVITE;
  remise: InvitationRemise = REMISE;
  refus: unknown = null;

  async lire(usager: string) {
    this.appels.push({ geste: 'lire', usager });
    if (this.refus !== null) throw this.refus;
    return this.vue;
  }

  async inviter(usager: string, demande: DemandeDeRemise) {
    this.appels.push({ geste: 'inviter', usager, demande });
    return this.remise;
  }

  async reemettre(usager: string, demande: DemandeDeRemise) {
    this.appels.push({ geste: 'reemettre', usager, demande });
    return this.remise;
  }
}

describe('RP-01 — le geste suit l’état du portail', () => {
  it('jamais invité, ou invitation échue : inviter', () => {
    assert.equal(gesteDeRemise(JAMAIS_INVITE), 'inviter');
    assert.equal(gesteDeRemise({ invitationDeLUsager: { identifiant: 'i', etat: 'ECHUE', echeance: '' } }), 'inviter');
    assert.equal(gesteDeRemise({ compte: { actif: false, suspension: null }, invitationDeLUsager: null }), 'inviter');
  });

  it('invitation active ou compte ouvert : réémettre', () => {
    assert.equal(gesteDeRemise({ invitationDeLUsager: { identifiant: 'i', etat: 'ACTIVE', echeance: '' } }),
      'reemettre');
    assert.equal(gesteDeRemise({ compte: { actif: true, suspension: null }, invitationDeLUsager: null }), 'reemettre');
  });

  it('compte suspendu : aucune remise', () => {
    assert.equal(gesteDeRemise({ compte: { actif: false, suspension: { motif: 'DECES', depuis: '2026-12-01' } },
      invitationDeLUsager: { identifiant: 'i', etat: 'ACTIVE', echeance: '' } }), 'suspendu');
  });
});

describe('RP-02 — la demande : lien et code en personne, dans la langue de l’écran', () => {
  it('les deux parts par la même main', () => {
    assert.deepEqual(demandeEnPersonne('en-CA'), { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE',
      langue: 'en-CA' });
  });
});

describe('RP-03 — le code QR se calcule sur l’appareil', () => {
  const lien = `${RACINE}/activation#jeton=${JETON}`;
  const symbole = codeQrDe(lien);

  it('chaque rangée couvre le côté, zone de silence de quatre modules comprise', () => {
    assert.equal(symbole.rangees.length, symbole.cote);
    for (const rangee of symbole.rangees) {
      assert.equal(rangee.reduce((somme, segment) => somme + segment.longueur, 0), symbole.cote);
      rangee.slice(1).forEach((segment, rang) => assert.notEqual(segment.sombre, rangee[rang]!.sombre));
    }
    for (const rang of [0, 1, 2, 3, symbole.cote - 1]) {
      assert.deepEqual(symbole.rangees[rang], [{ sombre: false, longueur: symbole.cote }]);
    }
  });

  it('le motif de repérage du coin commence après la zone de silence : sept modules sombres', () => {
    assert.deepEqual(symbole.rangees[4]!.slice(0, 2), [{ sombre: false, longueur: 4 }, { sombre: true, longueur: 7 }]);
    // Version 1 à 40 : 21 à 177 modules, plus la zone de silence.
    assert.ok(symbole.cote >= 29 && (symbole.cote - 8 - 17) % 4 === 0);
  });

  it('le même lien donne le même symbole; un autre lien, un autre', () => {
    assert.deepEqual(codeQrDe(lien), symbole);
    assert.notDeepEqual(codeQrDe(`${lien}x`), symbole);
  });

  it('le tracé SVG nomme chaque segment sombre, en unités de module', () => {
    const chemin = cheminDuCodeQr(symbole);
    assert.ok(chemin.startsWith('M4 4h7v1h-7z'));
    const sombres = symbole.rangees.flat().filter((segment) => segment.sombre).length;
    assert.equal(chemin.split('z').length - 1, sombres);
  });

  it('la taille d’un module tient dans la place, jamais sous 3 points, jamais au-delà de 320 points en tout', () => {
    assert.equal(tailleDuModule(41, 264), 6);
    assert.equal(tailleDuModule(41, 2000), 7);
    assert.equal(tailleDuModule(41, 40), 3);
  });
});

describe('RP-04 — le lien complet, sur l’origine de la plateforme', () => {
  it('le lien relatif se complète sur l’origine de la racine, chemin et casse ôtés', () => {
    assert.equal(lienComplet('https://Telesoin.Exemple.ca:8443/api/', `/activation#jeton=${JETON}`),
      `https://telesoin.exemple.ca:8443/activation#jeton=${JETON}`);
  });

  it('un lien déjà complet reste tel quel s’il mène à la page d’activation en https', () => {
    assert.equal(lienComplet(RACINE, `https://autre.exemple.ca/activation#jeton=${JETON}`),
      `https://autre.exemple.ca/activation#jeton=${JETON}`);
  });

  it('http seulement sur le poste du développeur', () => {
    assert.equal(lienComplet('http://10.0.2.2:8089', `/activation#jeton=${JETON}`),
      `http://10.0.2.2:8089/activation#jeton=${JETON}`);
    assert.throws(() => lienComplet('http://telesoin.exemple.ca', `/activation#jeton=${JETON}`),
      LienDActivationRefuse);
  });

  it('un autre chemin, une adresse illisible ou une racine illisible sont refusés', () => {
    assert.throws(() => lienComplet(RACINE, '/connexion'), LienDActivationRefuse);
    assert.throws(() => lienComplet(RACINE, 'javascript:alert(1)'), LienDActivationRefuse);
    assert.throws(() => lienComplet('pas une adresse', `/activation#jeton=${JETON}`), LienDActivationRefuse);
    assert.throws(() => lienComplet(RACINE, 'https://telesoin.exemple.ca'), LienDActivationRefuse);
  });
});

describe('RP-05 — le code se lit en deux groupes', () => {
  it('huit caractères : deux groupes de quatre; sinon tel quel', () => {
    assert.equal(enGroupes('K7QP2M9X'), 'K7QP 2M9X');
    assert.equal(enGroupes('ABC'), 'ABC');
  });
});

describe('RP-06 — remettre : lire, puis inviter ou réémettre', () => {
  it('jamais invité : invitation en personne, code et lien montrés', async () => {
    const portail = new PortailEnMemoire();
    const issue = await remettreEnPersonne({ portail, racine: RACINE, langue: 'fr-CA' }, 'u-1');
    assert.ok('montree' in issue);
    assert.equal(issue.montree.code, 'K7QP 2M9X');
    assert.equal(issue.montree.lien, `${RACINE}/activation#jeton=${JETON}`);
    assert.equal(issue.montree.echeance, '2026-12-21T15:00:00Z');
    assert.equal(issue.montree.reemise, false);
    assert.deepEqual(issue.montree.codeQr, codeQrDe(issue.montree.lien));
    assert.deepEqual(portail.appels, [{ geste: 'lire', usager: 'u-1' },
      { geste: 'inviter', usager: 'u-1', demande: demandeEnPersonne('fr-CA') }]);
  });

  it('invitation active : réémission, dite comme telle', async () => {
    const portail = new PortailEnMemoire();
    portail.vue = { invitationDeLUsager: { identifiant: 'i-0', etat: 'ACTIVE', echeance: '' } };
    const issue = await remettreEnPersonne({ portail, racine: RACINE, langue: 'en-CA' }, 'u-1');
    assert.ok('montree' in issue && issue.montree.reemise);
    assert.deepEqual(portail.appels.map((appel) => appel.geste), ['lire', 'reemettre']);
    assert.equal(portail.appels[1]!.demande!.langue, 'en-CA');
  });

  it('compte suspendu : rien n’est émis, la raison est dite', async () => {
    const portail = new PortailEnMemoire();
    portail.vue = { compte: { actif: false, suspension: { motif: 'FIN_DU_SUIVI', depuis: '2026-12-01' } },
      invitationDeLUsager: null };
    const issue = await remettreEnPersonne({ portail, racine: RACINE, langue: 'fr-CA' }, 'u-1');
    assert.deepEqual(issue, { erreur: libellesDeLaRemise('fr-CA').compteSuspendu });
    assert.deepEqual(portail.appels.map((appel) => appel.geste), ['lire']);
  });
});

describe('RP-07 — rien n’est montré sans les deux parts ni hors de la page d’activation', () => {
  it('une part manquante : refus, aucun code montré', async () => {
    for (const remise of [{ ...REMISE, codeDeRemise: null }, { ...REMISE, lienDActivation: null }]) {
      const portail = new PortailEnMemoire();
      portail.remise = remise;
      assert.deepEqual(await remettreEnPersonne({ portail, racine: RACINE, langue: 'fr-CA' }, 'u-1'),
        { erreur: libellesDeLaRemise('fr-CA').lienRefuse });
    }
  });

  it('un lien vers une autre page : refusé', async () => {
    const portail = new PortailEnMemoire();
    portail.remise = { ...REMISE, lienDActivation: 'https://piege.exemple/activation-falsifiee' };
    assert.deepEqual(await remettreEnPersonne({ portail, racine: RACINE, langue: 'en-CA' }, 'u-1'),
      { erreur: libellesDeLaRemise('en-CA').lienRefuse });
  });
});

describe('RP-08 — refus du serveur et réseau absent', () => {
  it('le refus du serveur est rendu tel qu’il l’explique', async () => {
    const portail = new PortailEnMemoire();
    portail.refus = new Error('Le consentement « portail » n’est pas accordé.');
    assert.deepEqual(await remettreEnPersonne({ portail, racine: RACINE, langue: 'fr-CA' }, 'u-1'),
      { erreur: 'Le consentement « portail » n’est pas accordé.' });
  });

  it('un échec de fetch, ou un échec sans message : le réseau est dit absent', () => {
    assert.equal(phraseDeLEchec(new TypeError('Network request failed'), 'fr-CA'),
      libellesDeLaRemise('fr-CA').horsLigne);
    assert.equal(phraseDeLEchec('coupure', 'en-CA'), libellesDeLaRemise('en-CA').horsLigne);
    assert.equal(phraseDeLEchec(new Error(''), 'fr-CA'), libellesDeLaRemise('fr-CA').horsLigne);
  });
});

describe('RP-09 — ce qui est montré s’efface en quittant le premier plan', () => {
  it('« background » et « inactive » effacent; « active » garde', () => {
    assert.equal(effacerEnQuittant('background'), true);
    assert.equal(effacerEnQuittant('inactive'), true);
    assert.equal(effacerEnQuittant('active'), false);
  });
});

describe('RP-10 — libellés fr-CA et en-CA', () => {
  it('les deux langues portent les mêmes libellés, et l’échéance se dit dans chacune', () => {
    const fr = libellesDeLaRemise('fr-CA');
    const en = libellesDeLaRemise('en-CA');
    assert.deepEqual(Object.keys(fr).sort(), Object.keys(en).sort());
    assert.equal(fr.echeance('21 décembre 2026'), 'Valable jusqu’au 21 décembre 2026.');
    assert.equal(en.echeance('December 21, 2026'), 'Valid until December 21, 2026.');
    assert.notEqual(fr.remettre, en.remettre);
  });

  it('la langue de l’appareil : l’anglais s’il le demande, le français sinon', () => {
    assert.equal(langueDeLaRemise('en-US'), 'en-CA');
    assert.equal(langueDeLaRemise('fr-CA'), 'fr-CA');
    assert.equal(langueDeLaRemise('es-MX'), 'fr-CA');
    assert.equal(langueDeLaRemise(undefined), 'fr-CA');
  });

  it('l’échéance dite au fuseau de l’établissement; une date illisible reste telle quelle', () => {
    assert.match(echeanceDite('2026-12-21T15:00:00Z', 'fr-CA', 'America/Toronto'), /21 décembre 2026.*10 h 00/);
    assert.match(echeanceDite('2026-12-21T15:00:00Z', 'en-CA', 'America/Toronto'), /December 21, 2026.*10:00/);
    assert.equal(echeanceDite('bientôt', 'fr-CA'), 'bientôt');
  });
});

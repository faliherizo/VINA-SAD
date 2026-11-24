import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  activerLesNotificationsPoussees,
  EcranDeNotification,
  ecranDuLien,
  PasserelleDeNotifications,
  PlateformeDAppareil,
} from '../notifications-poussees';

/** Doublure de la passerelle Expo : on règle la permission, le jeton et l'avis qui a lancé l'application. */
class PasserelleSimulee implements PasserelleDeNotifications {
  premierPlan = false;
  demandes = 0;
  ecoutes = 0;
  arrets = 0;
  private toucher: ((donnees: unknown) => void) | null = null;

  constructor(readonly plateforme: PlateformeDAppareil | null,
              private readonly permission: boolean | Error = true,
              private readonly lancement: unknown = null,
              private readonly jetonRendu: string | Error = 'ExponentPushToken[abc123]') {}

  afficherAuPremierPlan() {
    this.premierPlan = true;
  }

  async obtenirLaPermission() {
    this.demandes += 1;
    if (this.permission instanceof Error) {
      throw this.permission;
    }
    return this.permission;
  }

  async jeton() {
    if (this.jetonRendu instanceof Error) {
      throw this.jetonRendu;
    }
    return this.jetonRendu;
  }

  ecouterLesTouchers(surToucher: (donnees: unknown) => void) {
    this.ecoutes += 1;
    this.toucher = surToucher;
    return () => {
      this.arrets += 1;
    };
  }

  async dernierToucher() {
    if (this.lancement instanceof Error) {
      throw this.lancement;
    }
    return this.lancement;
  }

  toucherUnAvis(donnees: unknown) {
    this.toucher?.(donnees);
  }
}

function enregistreur(echec?: Error) {
  const inscrits: [string, PlateformeDAppareil][] = [];
  return {
    inscrits,
    enregistrer: async (jeton: string, plateforme: PlateformeDAppareil) => {
      if (echec) {
        throw echec;
      }
      inscrits.push([jeton, plateforme]);
    },
  };
}

const attendreLesPromesses = () => new Promise((fin) => setImmediate(fin));

describe('Notifications poussées de l’intervenant (critère 6.5, ADR-0095)', () => {
  it('inscrit le jeton Expo au serveur une fois la permission accordée', async () => {
    const passerelle = new PasserelleSimulee('IOS');
    const { inscrits, enregistrer } = enregistreur();

    const activation = activerLesNotificationsPoussees(passerelle, enregistrer, () => undefined);

    assert.equal(await activation.etat, 'enregistrees');
    assert.deepEqual(inscrits, [['ExponentPushToken[abc123]', 'IOS']]);
    assert.equal(passerelle.premierPlan, true);
  });

  it('n’inscrit rien quand la permission est refusée', async () => {
    const passerelle = new PasserelleSimulee('ANDROID', false);
    const { inscrits, enregistrer } = enregistreur();

    assert.equal(await activerLesNotificationsPoussees(passerelle, enregistrer, () => undefined).etat, 'refusees');
    assert.deepEqual(inscrits, []);
  });

  it('survit à un réseau absent : l’inscription sera retentée à la prochaine connexion', async () => {
    const { enregistrer } = enregistreur(new TypeError('Network request failed'));

    const etat = activerLesNotificationsPoussees(new PasserelleSimulee('ANDROID'), enregistrer, () => undefined).etat;

    assert.equal(await etat, 'non-enregistrees');
  });

  it('survit à un jeton refusé par le service Expo ou à une permission illisible', async () => {
    const { enregistrer } = enregistreur();
    const sansJeton = new PasserelleSimulee('IOS', true, null, new Error('Service Expo injoignable'));
    const permissionIllisible = new PasserelleSimulee('IOS', new Error('Module natif absent'));

    assert.equal(await activerLesNotificationsPoussees(sansJeton, enregistrer, () => undefined).etat,
      'non-enregistrees');
    assert.equal(await activerLesNotificationsPoussees(permissionIllisible, enregistrer, () => undefined).etat,
      'non-enregistrees');
  });

  it('ne fait rien hors d’un appareil iOS ou Android', async () => {
    const passerelle = new PasserelleSimulee(null);
    const { inscrits, enregistrer } = enregistreur();

    const activation = activerLesNotificationsPoussees(passerelle, enregistrer, () => undefined);
    activation.arreter();

    assert.equal(await activation.etat, 'non-prises-en-charge');
    assert.equal(passerelle.demandes + passerelle.ecoutes, 0);
    assert.deepEqual(inscrits, []);
  });

  it('ouvre la tournée quand l’avis touché désigne l’agenda, et ignore un lien inconnu', async () => {
    const passerelle = new PasserelleSimulee('IOS');
    const ouverts: EcranDeNotification[] = [];

    const activation = activerLesNotificationsPoussees(passerelle, enregistreur().enregistrer,
      (ecran) => ouverts.push(ecran));
    await activation.etat;
    passerelle.toucherUnAvis({ sujet: 'TOURNEE_MODIFIEE', lien: '/agenda' });
    passerelle.toucherUnAvis({ sujet: 'INTERVENTION_A_PLANIFIER', lien: '/routes' });
    passerelle.toucherUnAvis({ lien: '/usagers/123' });
    activation.arreter();

    assert.deepEqual(ouverts, ['tournee']);
    assert.equal(passerelle.arrets, 1);
  });

  it('ouvre la tournée quand l’application a été lancée par l’avis touché', async () => {
    const passerelle = new PasserelleSimulee('ANDROID', true, { lien: '/agenda' });
    const ouverts: EcranDeNotification[] = [];

    activerLesNotificationsPoussees(passerelle, enregistreur().enregistrer, (ecran) => ouverts.push(ecran));
    await attendreLesPromesses();

    assert.deepEqual(ouverts, ['tournee']);
  });

  it('ignore un lancement illisible', async () => {
    const passerelle = new PasserelleSimulee('ANDROID', true, new Error('Réponse illisible'));
    const ouverts: EcranDeNotification[] = [];

    activerLesNotificationsPoussees(passerelle, enregistreur().enregistrer, (ecran) => ouverts.push(ecran));
    await attendreLesPromesses();

    assert.deepEqual(ouverts, []);
  });

  it('lit le lien des données d’un avis, et rien d’autre', () => {
    assert.equal(ecranDuLien({ lien: '/agenda' }), 'tournee');
    assert.equal(ecranDuLien({ lien: 'toString' }), null);
    assert.equal(ecranDuLien({ lien: 42 }), null);
    assert.equal(ecranDuLien({}), null);
    assert.equal(ecranDuLien(null), null);
    assert.equal(ecranDuLien('/agenda'), null);
  });
});

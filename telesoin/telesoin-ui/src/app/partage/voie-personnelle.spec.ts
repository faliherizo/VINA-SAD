import { TestBed } from '@angular/core/testing';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { SignalPersonnel, VoiePersonnelle } from './voie-personnelle';

/** Double du client STOMP : aucun serveur joint, l'essai joue l'ouverture, les signaux et les coupures. */
class ClientDouble {
  reconnectDelay = 5_000;
  onConnect: () => void = () => undefined;
  onStompError: () => void = () => undefined;
  onWebSocketError: () => void = () => undefined;
  onWebSocketClose: () => void = () => undefined;
  activations = 0;
  desactivations = 0;
  readonly abonnements = new Map<string, (message: IMessage) => void>();

  activate(): void {
    this.activations += 1;
  }

  deactivate(): Promise<void> {
    this.desactivations += 1;
    return Promise.resolve();
  }

  subscribe(destination: string, rappel: (message: IMessage) => void): StompSubscription {
    this.abonnements.set(destination, rappel);
    return { id: destination, unsubscribe: () => undefined };
  }

  recevoir(corps: SignalPersonnel): void {
    this.abonnements.get('/user/queue/signaux')?.({ body: JSON.stringify(corps) } as IMessage);
  }
}

/** Voie individuelle (US-633, ADR-0238) : sa seule file, l'invitation à relire, et une reprise qui s'espace. */
describe('VoiePersonnelle', () => {
  let voie: VoiePersonnelle;
  let contexte: ContexteUtilisateur;
  let clients: ClientDouble[];
  let adresses: string[];
  const dernier = () => clients[clients.length - 1];

  beforeEach(() => {
    jasmine.clock().install();
    voie = TestBed.inject(VoiePersonnelle);
    contexte = TestBed.inject(ContexteUtilisateur);
    contexte.definir({
      identifiant: 'inf.roy', nomAffichage: 'Julie Roy', etablissement: 'SQ-CN', nomEtablissement: 'CISSS',
      roles: ['ROLE_TS_INTERVENANT'],
    });
    clients = [];
    adresses = [];
    voie.fabriqueDeClient = (url) => {
      adresses.push(url);
      const client = new ClientDouble();
      clients.push(client);
      return client as unknown as Client;
    };
  });

  afterEach(() => {
    voie.arreter();
    jasmine.clock().uninstall();
  });

  it('s’ouvre une fois, sur la même origine, et ne s’abonne qu’à la file de la personne', () => {
    voie.demarrer();
    voie.demarrer();
    expect(clients.length).toBe(1);
    expect(adresses[0]).toBe(`ws://${window.location.host}/ws/telesoin`);
    expect(dernier().reconnectDelay).withContext('la reprise est conduite par la voie').toBe(0);
    dernier().onConnect();
    expect([...dernier().abonnements.keys()]).toEqual(['/user/queue/signaux']);
  });

  it('sans personne connectée, rien ne s’ouvre', () => {
    contexte.effacer();
    voie.demarrer();
    expect(clients.length).toBe(0);
  });

  it('relaie chaque signal; seuls un message et une lecture comptent comme arrivées', () => {
    const recus: SignalPersonnel[] = [];
    voie.signaux.subscribe((signal) => recus.push(signal));
    voie.demarrer();
    dernier().onConnect();

    dernier().recevoir({ nature: 'MESSAGE', usager: 'u1', appel: null });
    dernier().recevoir({ nature: 'LECTURE', usager: 'u1', appel: null });
    dernier().recevoir({ nature: 'APPEL', usager: 'u1', appel: null });

    expect(recus.map((signal) => signal.nature)).toEqual(['MESSAGE', 'LECTURE', 'APPEL']);
    expect(voie.arrivees()).toBe(2);
  });

  it('coupée, elle se reprend après un délai qui double jusqu’au plafond, puis revient au délai initial', () => {
    voie.demarrer();
    const delais: number[] = [];
    for (let tour = 0; tour < 7; tour += 1) {
      const avant = clients.length;
      dernier().onWebSocketClose();
      let attendu = 0;
      while (clients.length === avant) {
        jasmine.clock().tick(1_000);
        attendu += 1_000;
      }
      delais.push(attendu);
    }
    expect(delais).toEqual([2_000, 4_000, 8_000, 16_000, 32_000, 60_000, 60_000]);

    dernier().onConnect();
    dernier().onStompError();
    jasmine.clock().tick(1_999);
    const avant = clients.length;
    jasmine.clock().tick(1);
    expect(clients.length).withContext('connexion réussie : délai remis à zéro').toBe(avant + 1);
  });

  it('une erreur réseau se reprend aussi; un événement d’une connexion abandonnée est ignoré', () => {
    voie.demarrer();
    const premier = dernier();
    premier.onWebSocketError();
    expect(premier.desactivations).toBe(1);
    premier.onWebSocketClose();
    premier.onConnect();
    expect(premier.abonnements.size).withContext('connexion abandonnée').toBe(0);
    jasmine.clock().tick(2_000);
    expect(clients.length).toBe(2);
  });

  it('arrêtée pendant l’attente, elle ne se reprend pas; déconnectée entre-temps non plus', () => {
    voie.demarrer();
    dernier().onWebSocketClose();
    voie.arreter();
    jasmine.clock().tick(120_000);
    expect(clients.length).toBe(1);

    voie.demarrer();
    dernier().onWebSocketClose();
    contexte.effacer();
    jasmine.clock().tick(120_000);
    expect(clients.length).toBe(2);
  });

  it('la fabrique par défaut construit un vrai client STOMP', () => {
    const neuve = TestBed.runInInjectionContext(() => new VoiePersonnelle());
    expect(neuve.fabriqueDeClient('ws://ici/ws/telesoin')).toBeInstanceOf(Client);
  });
});

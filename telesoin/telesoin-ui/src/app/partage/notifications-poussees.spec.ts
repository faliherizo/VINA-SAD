import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { EcransOuverts } from '../noyau/ecrans-ouverts';
import {
  FILE_DES_NOTIFICATIONS,
  NotificationPoussee,
  NotificationsPoussees,
  estUneNotification,
} from './notifications-poussees';

/** Double du client STOMP : aucun serveur; l'essai joue l'ouverture, la réception et les pannes. */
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

  recevoir(corps: string): void {
    this.abonnements.get(FILE_DES_NOTIFICATIONS)?.({ body: corps } as IMessage);
  }
}

const ANOMALIE: NotificationPoussee = {
  identifiant: 'n1',
  sujet: 'INTERVENTION_A_PLANIFIER',
  titre: 'Une intervention reste à planifier',
  corps: "Ouvrez l'écran des routes pour voir les anomalies.",
  lien: '/routes',
  le: '2026-11-24T09:15:00',
};
const TOURNEE: NotificationPoussee = {
  identifiant: 'n2',
  sujet: 'TOURNEE_MODIFIEE',
  titre: 'Votre tournée a changé',
  corps: 'Ouvrez Télésoin pour voir vos interventions à jour.',
  lien: '/agenda',
  le: '2026-11-24T10:00:00',
};

async function laisserFiler(): Promise<void> {
  for (let i = 0; i < 10; i += 1) {
    await Promise.resolve();
  }
}

/** Notifications poussées de la personne connectée (critères 6.5 et 6.7, ADR-0095). */
describe('NotificationsPoussees', () => {
  let service: NotificationsPoussees;
  let serveur: HttpTestingController;
  let clients: ClientDouble[];
  let ouverts: Set<string>;
  let utilisateur: { identifiant: string } | null;
  const adresse = urlApi('/api/notifications');

  beforeEach(() => {
    localStorage.removeItem('telesoin.notifications.masquees.repartiteur');
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    serveur = TestBed.inject(HttpTestingController);
    ouverts = new Set(['/routes']);
    utilisateur = { identifiant: 'repartiteur' };
    const ecrans = TestBed.inject(EcransOuverts);
    spyOn(ecrans, 'charger').and.resolveTo();
    spyOn(ecrans, 'ouvertParLeServeur').and.callFake((chemin: string) => ouverts.has(chemin));
    spyOn(TestBed.inject(ContexteUtilisateur), 'utilisateur').and.callFake((() => utilisateur) as never);
    service = TestBed.inject(NotificationsPoussees);
    clients = [];
    service.fabriqueDeClient = () => {
      const client = new ClientDouble();
      clients.push(client);
      return client as unknown as Client;
    };
  });

  afterEach(() => {
    service.arreter();
    serveur.verify();
  });

  async function demarrer(lues: object = [ANOMALIE]): Promise<void> {
    const demarrage = service.demarrer();
    await laisserFiler();
    const requete = serveur.expectOne(adresse);
    expect(requete.request.headers.get('X-Telesoin-Arriere-Plan')).toBe('1');
    requete.flush(lues);
    await demarrage;
  }

  it('lit les notifications à l’ouverture, puis reçoit en direct, sans doublon, la plus récente d’abord', async () => {
    await demarrer();
    expect(service.visibles()).toEqual([ANOMALIE]);
    expect(clients.length).toBe(1);
    expect(clients[0].reconnectDelay).toBe(0);

    clients[0].onConnect();
    clients[0].recevoir(JSON.stringify(TOURNEE));
    clients[0].recevoir(JSON.stringify(ANOMALIE));

    expect(service.visibles().map((une) => une.identifiant)).toEqual(['n2', 'n1']);
    expect(service.annonce()).toBe('Nouvelle notification : Votre tournée a changé. Ouvrez Télésoin pour voir vos interventions à jour.');
  });

  it('écarte une charge illisible, incomplète ou dont le lien sort de l’application', async () => {
    await demarrer([ANOMALIE, { identifiant: 'x' }, 'texte']);
    clients[0].onConnect();
    clients[0].recevoir('{pas du json');
    clients[0].recevoir(JSON.stringify({ ...TOURNEE, lien: 'https://ailleurs.example' }));
    clients[0].recevoir(JSON.stringify({ ...TOURNEE, lien: '//ailleurs.example' }));

    expect(service.visibles()).toEqual([ANOMALIE]);
    expect(service.annonce()).toBe('');
    expect(estUneNotification(null)).toBeFalse();
    expect(estUneNotification(TOURNEE)).toBeTrue();
  });

  it('masque une notification, et s’en souvient pour la même personne', async () => {
    await demarrer();
    service.masquer('n1');
    expect(service.visibles()).toEqual([]);

    await demarrer();
    expect(service.visibles()).toEqual([]);
  });

  it('tient pour vides une liste qui n’en est pas une et une mémoire illisible', async () => {
    localStorage.setItem('telesoin.notifications.masquees.repartiteur', '{illisible');
    await demarrer({ pas: 'une liste' });
    expect(service.visibles()).toEqual([]);
    localStorage.setItem('telesoin.notifications.masquees.repartiteur', '"chaine"');
    await demarrer();
    expect(service.visibles()).toEqual([ANOMALIE]);
  });

  it('garde le choix pour la page quand la mémoire du navigateur refuse l’écriture', async () => {
    await demarrer();
    spyOn(localStorage, 'setItem').and.throwError('quota');
    expect(() => service.masquer('n1')).not.toThrow();
    expect(service.visibles()).toEqual([]);
  });

  it('reste silencieux quand la lecture échoue, et ouvre tout de même la voie directe', async () => {
    const demarrage = service.demarrer();
    await laisserFiler();
    serveur.expectOne(adresse).error(new ProgressEvent('panne'));
    await demarrage;
    expect(service.visibles()).toEqual([]);
    expect(clients.length).toBe(1);
  });

  it('reprend la voie à délai doublé, puis se replie sur une relecture périodique', async () => {
    jasmine.clock().install();
    try {
      await demarrer();
      clients[0].onWebSocketClose();
      clients[0].onWebSocketError();
      expect(clients[0].desactivations).toBe(1);
      jasmine.clock().tick(NotificationsPoussees.DELAI_INITIAL_MS);
      expect(clients.length).toBe(2);
      clients[1].onStompError();
      jasmine.clock().tick(NotificationsPoussees.DELAI_INITIAL_MS * 2);
      expect(clients.length).toBe(3);
      clients[2].onWebSocketError();
      jasmine.clock().tick(NotificationsPoussees.DELAI_INITIAL_MS * 10);
      expect(clients.length).toBe(3);

      jasmine.clock().tick(NotificationsPoussees.RELECTURE_MS);
      await laisserFiler();
      serveur.expectOne(adresse).flush([TOURNEE]);
      await laisserFiler();
      expect(service.visibles().map((une) => une.identifiant)).toEqual(['n2', 'n1']);
    } finally {
      service.arreter();
      jasmine.clock().uninstall();
    }
  });

  it('remet le compte des échecs à zéro à chaque connexion réussie, et ignore un client abandonné', async () => {
    jasmine.clock().install();
    try {
      await demarrer();
      clients[0].onWebSocketClose();
      jasmine.clock().tick(NotificationsPoussees.DELAI_INITIAL_MS);
      clients[1].onConnect();
      clients[1].onWebSocketClose();
      jasmine.clock().tick(NotificationsPoussees.DELAI_INITIAL_MS);
      expect(clients.length).toBe(3);
      clients[0].onConnect();
      expect(clients[0].abonnements.size).toBe(0);
      clients[2].onWebSocketClose();
      service.arreter();
      jasmine.clock().tick(NotificationsPoussees.DELAI_INITIAL_MS * 4);
      expect(clients.length).toBe(3);
    } finally {
      service.arreter();
      jasmine.clock().uninstall();
    }
  });

  it('ne fait rien pour qui ni les routes ni l’agenda ne sont ouverts, ni sans personne connectée', async () => {
    ouverts = new Set();
    await service.demarrer();
    serveur.expectNone(adresse);
    utilisateur = null;
    await service.demarrer();
    serveur.expectNone(adresse);
    expect(clients.length).toBe(0);
  });

  it('s’active aussi pour l’intervenant, à qui l’agenda est ouvert', async () => {
    ouverts = new Set(['/agenda']);
    await demarrer([TOURNEE]);
    expect(service.visibles()).toEqual([TOURNEE]);
  });

  it('n’ouvre pas la voie si un arrêt survient pendant la lecture', async () => {
    const demarrage = service.demarrer();
    await laisserFiler();
    const requete = serveur.expectOne(adresse);
    service.arreter();
    requete.flush([ANOMALIE]);
    await demarrage;
    expect(clients.length).toBe(0);
  });

  it('ouvre la voie STOMP de l’application, sur la même origine', async () => {
    const adresses: string[] = [];
    const parDefaut = TestBed.runInInjectionContext(() => new NotificationsPoussees()).fabriqueDeClient;
    service.fabriqueDeClient = (url) => {
      adresses.push(url);
      const client = new ClientDouble();
      clients.push(client);
      return client as unknown as Client;
    };
    await demarrer();
    expect(adresses).toEqual([`ws://${window.location.host}/ws/telesoin`]);
    expect(parDefaut('ws://localhost/ws/telesoin')).toBeInstanceOf(Client);
  });
});

/** La cloche ne paraît qu'à qui un écran avisé est ouvert (ADR-0268) : l'offre suit l'identité et le serveur. */
describe('NotificationsPoussees › offre de la cloche', () => {
  it('suit la personne connectée et les écrans que le serveur lui ouvre', async () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const service = TestBed.inject(NotificationsPoussees);
    const contexte = TestBed.inject(ContexteUtilisateur);
    const serveur = TestBed.inject(HttpTestingController);
    expect(service.offertes()).toBeFalse();

    contexte.definir({ identifiant: 'u', nomAffichage: 'Julie', etablissement: 'E', nomEtablissement: 'CISSS', roles: [] });
    const chargement = TestBed.inject(EcransOuverts).charger();
    serveur.expectOne((requete) => requete.url.endsWith('/api/navigation')).flush([{ chemin: '/agenda', module: 'AGENDA' }]);
    await chargement;
    expect(service.offertes()).toBeTrue();

    contexte.effacer();
    expect(service.offertes()).toBeFalse();
  });
});

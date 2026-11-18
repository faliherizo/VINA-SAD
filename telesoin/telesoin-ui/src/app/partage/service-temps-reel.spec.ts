import { TestBed } from '@angular/core/testing';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { Horloge } from '../noyau/horloge';
import { Notifications } from '../noyau/notifications';
import { EtatDeSession, Session } from '../noyau/session';
import { RefusTempsReel, ServiceTempsReel } from './service-temps-reel';

/**
 * Double du client STOMP : il ne joint aucun serveur, et laisse l'essai jouer l'ouverture, les
 * messages reçus, les erreurs et les fermetures que le vrai client signalerait.
 */
class ClientDouble {
  connectHeaders: Record<string, string> = {};
  reconnectDelay = 5_000;
  onConnect: () => void = () => undefined;
  onStompError: () => void = () => undefined;
  onWebSocketError: () => void = () => undefined;
  onWebSocketClose: () => void = () => undefined;
  readonly activations = { nombre: 0 };
  desactivations = 0;
  readonly abonnements = new Map<string, (message: IMessage) => void>();
  readonly desabonnes: string[] = [];

  activate(): void {
    this.activations.nombre += 1;
  }

  deactivate(): Promise<void> {
    this.desactivations += 1;
    return Promise.resolve();
  }

  subscribe(destination: string, rappel: (message: IMessage) => void): StompSubscription {
    this.abonnements.set(destination, rappel);
    return { id: destination, unsubscribe: () => this.desabonnes.push(destination) };
  }

  recevoir(destination: string, corps: unknown): void {
    this.abonnements.get(destination)?.({ body: JSON.stringify(corps) } as IMessage);
  }

  /** Ce que fait le serveur quand il retire un droit : une trame ERROR, puis la fermeture. */
  refuserParLeServeur(): void {
    this.onStompError();
    this.onWebSocketClose();
  }
}

/** Double de la session : le verdict est fixé par l'essai, et chaque vérification est comptée. */
class SessionDouble {
  verdict: EtatDeSession = 'ouverte';
  verifications = 0;

  verifierLaSession(): Promise<EtatDeSession> {
    this.verifications += 1;
    return Promise.resolve(this.verdict);
  }
}

/** Laisse s'achever la vérification de session et ce qui la suit, toutes deux asynchrones. */
async function laisserDecider(): Promise<void> {
  for (let i = 0; i < 10; i += 1) {
    await Promise.resolve();
  }
}

/**
 * Voie temps réel : identité dans les en-têtes, refus sur la seule file de l'auteur, reprise bornée
 * après une panne — et, surtout, aucune reprise après un refus du serveur, qui produisait une
 * boucle sans fin depuis que le serveur revalide chaque diffusion (ADR-0022).
 */
describe('ServiceTempsReel', () => {
  let service: ServiceTempsReel;
  let contexte: ContexteUtilisateur;
  let session: SessionDouble;
  let avis: Notifications;
  let clients: ClientDouble[];
  let adresses: string[];
  let instant: number;

  const dernier = () => clients[clients.length - 1];
  const avertissements = () => avis.messages().filter((avi) => avi.ton === 'avertissement');

  beforeEach(() => {
    jasmine.clock().install();
    session = new SessionDouble();
    instant = Date.UTC(2026, 10, 18, 14, 0, 0);
    TestBed.configureTestingModule({
      providers: [
        { provide: Session, useValue: session },
        { provide: Horloge, useValue: { maintenant: () => new Date(instant) } },
      ],
    });
    service = TestBed.inject(ServiceTempsReel);
    contexte = TestBed.inject(ContexteUtilisateur);
    avis = TestBed.inject(Notifications);
    contexte.definir({
      identifiant: 'inf.tremblay',
      nomAffichage: 'Louise Tremblay',
      etablissement: 'SQ-CN',
      nomEtablissement: 'Capitale-Nationale',
      roles: ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'],
    });
    clients = [];
    adresses = [];
    service.fabriqueDeClient = (url) => {
      adresses.push(url);
      const client = new ClientDouble();
      clients.push(client);
      return client as unknown as Client;
    };
  });

  afterEach(() => {
    service.fermer();
    jasmine.clock().uninstall();
  });

  it("se connecte sur la même origine, sans déclarer aucune identité dans la trame de connexion", () => {
    service.ouvrir('U-1');

    expect(service.etat()).toBe('ouverture');
    expect(dernier().activations.nombre).toBe(1);
    // Même origine : le navigateur joint le témoin de session à la poignée de main, et c'est lui
    // qui fait foi (ADR-0022). Une identité déclarée par le client ne serait pas lue.
    expect(adresses[0]).toBe(`ws://${window.location.host}/ws/telesoin`);
    expect(dernier().connectHeaders).toEqual({});
    // La reprise automatique du client est coupée : c'est le service qui la conduit.
    expect(dernier().reconnectDelay).toBe(0);
  });

  it("sans identité, n'ouvre rien et annonce le mode dégradé", () => {
    contexte.effacer();

    service.ouvrir('U-1');

    expect(clients.length).toBe(0);
    expect(service.etat()).toBe('degrade');
  });

  it("une fois ouverte, distribue chaque fil à son flux, et le refus sur la seule file de l'auteur", () => {
    const messages: unknown[] = [];
    const appels: unknown[] = [];
    const notifications: unknown[] = [];
    const refus: RefusTempsReel[] = [];
    service.messages.subscribe((m) => messages.push(m));
    service.appels.subscribe((a) => appels.push(a));
    service.notifications.subscribe((n) => notifications.push(n));
    service.refus.subscribe((r) => refus.push(r));

    service.ouvrir('U-1');
    dernier().onConnect();

    expect(service.etat()).toBe('ouvert');
    expect([...dernier().abonnements.keys()]).toEqual([
      '/topic/usagers/U-1/messages',
      '/topic/usagers/U-1/appels',
      '/topic/usagers/U-1/notifications',
      '/user/queue/refus',
    ]);
    dernier().recevoir('/topic/usagers/U-1/messages', { texte: 'Bonjour' });
    dernier().recevoir('/topic/usagers/U-1/appels', { salle: 'S-1' });
    dernier().recevoir('/topic/usagers/U-1/notifications', { titre: 'Alerte', detail: 'SpO2' });
    dernier().recevoir('/user/queue/refus', { refus: true, motif: 'Consentement absent' });

    expect(messages).toEqual([{ texte: 'Bonjour' }]);
    expect(appels).toEqual([{ salle: 'S-1' }]);
    expect(notifications).toEqual([{ titre: 'Alerte', detail: 'SpO2' }]);
    // Le message refusé n'arrive jamais sur le fil des autres participants.
    expect(refus).toEqual([{ refus: true, motif: 'Consentement absent' }]);
  });

  it("rouvrir pour le même usager déjà ouvert ne recrée pas la voie; changer d'usager la remplace", () => {
    service.ouvrir('U-1');
    dernier().onConnect();
    const premier = dernier();

    service.ouvrir('U-1');
    expect(clients.length).toBe(1);

    service.ouvrir('U-2');
    expect(clients.length).toBe(2);
    expect(premier.desabonnes.length).toBe(4);
    expect(premier.desactivations).toBe(1);
    expect(service.etat()).toBe('ouverture');
  });

  it("une fermeture voulue n'est pas un échec, et coupe les abonnements", async () => {
    service.ouvrir('U-1');
    const client = dernier();
    client.onConnect();

    service.fermer();
    client.onWebSocketClose();
    await laisserDecider();
    jasmine.clock().tick(60_000);

    expect(service.etat()).toBe('ferme');
    expect(client.desabonnes.length).toBe(4);
    expect(client.desactivations).toBe(1);
    expect(clients.length).toBe(1);
  });

  it("ignore ce que signale un client abandonné : seul le client de la tentative en cours décide", async () => {
    service.ouvrir('U-1');
    const abandonne = dernier();
    service.ouvrir('U-2');

    // Une connexion ou un refus tardif de l'ancien dossier ne doit ni l'ouvrir ni l'arrêter.
    abandonne.onConnect();
    abandonne.onStompError();
    await laisserDecider();

    expect(abandonne.abonnements.size).toBe(0);
    expect(session.verifications).toBe(0);
    expect(service.etat()).toBe('ouverture');
  });

  describe('refus décidé par le serveur', () => {
    it("trame ERROR, session ouverte : la voie s'arrête, sans reprise, et l'avis est donné une fois", async () => {
      service.ouvrir('U-1');
      const client = dernier();
      client.onConnect();

      // Le consentement du proche a été retiré : la diffusion suivante est remplacée par ERROR.
      client.refuserParLeServeur();
      await laisserDecider();

      expect(avertissements().map((avi) => avi.titre)).toEqual([
        'Mises à jour en direct interrompues',
      ]);
      // Sans jargon : ni « STOMP », ni « WebSocket », ni « ERROR » sous les yeux de la personne.
      expect(avertissements()[0].detail).toContain('Votre accès à ce dossier a changé');
      expect(avertissements()[0].detail).not.toMatch(/stomp|websocket|error|401/i);

      jasmine.clock().tick(10 * 60_000);
      expect(service.etat()).toBe('retire');
      // C'était la boucle : reconnexion acceptée, abonnement refusé, ERROR, reconnexion…
      expect(clients.length).toBe(1);
      expect(client.desactivations).toBe(1);
      expect(session.verifications).toBe(1);
    });

    it("revenir sur le même dossier ne rouvre pas la voie et ne répète pas l'avis; un autre dossier s'ouvre", async () => {
      service.ouvrir('U-1');
      dernier().onConnect();
      dernier().refuserParLeServeur();
      await laisserDecider();

      service.fermer();
      service.ouvrir('U-1');

      expect(service.etat()).toBe('retire');
      expect(clients.length).toBe(1);
      expect(avertissements().length).toBe(1);

      // Le droit retiré porte sur un dossier : les autres dossiers suivis restent en direct.
      service.ouvrir('U-2');
      expect(clients.length).toBe(2);
      expect(service.etat()).toBe('ouverture');
    });

    it("le refus vaut pour la personne connectée, non pour la suivante dans le même onglet", async () => {
      service.ouvrir('U-1');
      dernier().refuserParLeServeur();
      await laisserDecider();

      contexte.definir({
        identifiant: 'inf.gagnon',
        nomAffichage: 'Marc Gagnon',
        etablissement: 'SQ-CN',
        nomEtablissement: 'Capitale-Nationale',
        roles: ['ROLE_TS_INTERVENANT'],
      });
      service.ouvrir('U-1');

      expect(clients.length).toBe(2);
      expect(service.etat()).toBe('ouverture');
    });

    it('trame ERROR, session close : la fin de session commune prend la main, sans avis ni reprise', async () => {
      session.verdict = 'close';
      service.ouvrir('U-1');
      dernier().onConnect();

      dernier().refuserParLeServeur();
      await laisserDecider();
      jasmine.clock().tick(10 * 60_000);

      expect(service.etat()).toBe('ferme');
      expect(clients.length).toBe(1);
      expect(avertissements()).toEqual([]);
    });

    it('trame ERROR à la connexion même (compte désactivé) : aucune reprise', async () => {
      session.verdict = 'close';
      service.ouvrir('U-1');

      dernier().refuserParLeServeur();
      await laisserDecider();
      jasmine.clock().tick(10 * 60_000);

      expect(service.etat()).toBe('ferme');
      expect(clients.length).toBe(1);
    });

    it('poignée de main refusée (401) : la session close arrête la voie, sans aucune reprise', async () => {
      session.verdict = 'close';
      service.ouvrir('U-1');

      // Le navigateur ne rend pas le statut : un 401 se présente comme une erreur puis une fermeture.
      dernier().onWebSocketError();
      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(10 * 60_000);

      expect(session.verifications).toBe(1);
      expect(service.etat()).toBe('ferme');
      expect(clients.length).toBe(1);
      expect(avertissements()).toEqual([]);
    });

    it("une vérification qui revient après la fermeture de la voie ne décide plus rien", async () => {
      service.ouvrir('U-1');
      dernier().refuserParLeServeur();

      service.ouvrir('U-2');
      await laisserDecider();

      expect(service.etat()).toBe('ouverture');
      expect(avertissements()).toEqual([]);
    });
  });

  describe('panne de réseau', () => {
    it('reprend après un délai qui double, puis bascule en mode dégradé au troisième échec', async () => {
      service.ouvrir('U-1');

      dernier().onWebSocketClose();
      await laisserDecider();
      expect(service.etat()).toBe('ouverture');
      jasmine.clock().tick(ServiceTempsReel.DELAI_INITIAL_MS - 1);
      expect(clients.length).withContext('pas avant le délai').toBe(1);
      jasmine.clock().tick(1);
      expect(clients.length).toBe(2);

      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(2 * ServiceTempsReel.DELAI_INITIAL_MS - 1);
      expect(clients.length).withContext('le délai a doublé').toBe(2);
      jasmine.clock().tick(1);
      expect(clients.length).toBe(3);

      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(10 * 60_000);

      expect(service.etat()).toBe('degrade');
      expect(clients.length).withContext('reprise bornée').toBe(3);
      // Une panne n'est pas un retrait de droit : l'écran l'explique par le réseau, sans avis.
      expect(avertissements()).toEqual([]);
    });

    it('une erreur suivie de la fermeture du même client ne compte que pour un échec', async () => {
      service.ouvrir('U-1');

      dernier().onWebSocketError();
      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(ServiceTempsReel.DELAI_INITIAL_MS);

      expect(clients.length).toBe(2);
      expect(service.etat()).toBe('ouverture');
    });

    it('un serveur injoignable pendant la vérification se traite comme la panne qu’il est', async () => {
      session.verdict = 'injoignable';
      service.ouvrir('U-1');

      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(ServiceTempsReel.DELAI_INITIAL_MS);

      expect(clients.length).toBe(2);
    });

    it("une coupure après la connexion ne vérifie pas la session : la reprise s'en chargera", async () => {
      service.ouvrir('U-1');
      dernier().onConnect();

      dernier().onWebSocketClose();
      await laisserDecider();

      expect(session.verifications).toBe(0);
      expect(service.etat()).toBe('ouverture');
      jasmine.clock().tick(ServiceTempsReel.DELAI_INITIAL_MS);
      expect(clients.length).toBe(2);
    });

    it("une connexion acceptée puis aussitôt coupée n'efface pas les échecs passés", async () => {
      service.ouvrir('U-1');
      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(ServiceTempsReel.DELAI_INITIAL_MS);
      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(2 * ServiceTempsReel.DELAI_INITIAL_MS);

      dernier().onConnect();
      instant += ServiceTempsReel.PERIODE_SAINE_MS - 1;
      dernier().onWebSocketClose();
      await laisserDecider();

      expect(service.etat()).toBe('degrade');
    });

    it('une connexion restée saine assez longtemps remet le compte des échecs à zéro', async () => {
      service.ouvrir('U-1');
      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(ServiceTempsReel.DELAI_INITIAL_MS);
      dernier().onWebSocketClose();
      await laisserDecider();
      jasmine.clock().tick(2 * ServiceTempsReel.DELAI_INITIAL_MS);

      dernier().onConnect();
      instant += ServiceTempsReel.PERIODE_SAINE_MS;
      dernier().onWebSocketClose();
      await laisserDecider();

      expect(service.etat()).toBe('ouverture');
      // Premier échec d'une nouvelle série : le délai repart du début.
      jasmine.clock().tick(ServiceTempsReel.DELAI_INITIAL_MS);
      expect(clients.length).toBe(4);
    });

    it('fermer pendant l’attente annule la reprise prévue', async () => {
      service.ouvrir('U-1');
      dernier().onWebSocketClose();
      await laisserDecider();

      service.fermer();
      jasmine.clock().tick(10 * 60_000);

      expect(clients.length).toBe(1);
      expect(service.etat()).toBe('ferme');
    });
  });
});

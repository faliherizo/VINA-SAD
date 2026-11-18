import { TestBed } from '@angular/core/testing';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { RefusTempsReel, ServiceTempsReel } from './service-temps-reel';

/**
 * Double du client STOMP : il ne joint aucun serveur, et laisse l'essai jouer l'ouverture, les
 * messages reçus, les erreurs et les fermetures que le vrai client signalerait.
 */
class ClientDouble {
  connectHeaders: Record<string, string> = {};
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
}

/**
 * Voie temps réel : identité dans les en-têtes, refus sur la seule file de l'auteur, et repli
 * annoncé au bout de trois échecs — un pare-feu qui ferme la montée en WebSocket ne doit pas
 * laisser l'usager croire que personne ne lui écrit.
 */
describe('ServiceTempsReel', () => {
  let service: ServiceTempsReel;
  let contexte: ContexteUtilisateur;
  let clients: ClientDouble[];
  let adresses: string[];

  const dernier = () => clients[clients.length - 1];

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ServiceTempsReel);
    contexte = TestBed.inject(ContexteUtilisateur);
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

  it("se connecte sur la même origine, sans déclarer aucune identité dans la trame de connexion", () => {
    service.ouvrir('U-1');

    expect(service.etat()).toBe('ouverture');
    expect(dernier().activations.nombre).toBe(1);
    // Même origine : le navigateur joint le témoin de session à la poignée de main, et c'est lui
    // qui fait foi (ADR-0022). Une identité déclarée par le client ne serait pas lue.
    expect(adresses[0]).toBe(`ws://${window.location.host}/ws/telesoin`);
    expect(dernier().connectHeaders).toEqual({});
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

  it('bascule en mode dégradé au troisième échec, quelle que soit sa nature, et cesse de réessayer', () => {
    service.ouvrir('U-1');
    const client = dernier();

    client.onStompError();
    client.onWebSocketError();
    expect(service.etat()).toBe('ouverture');

    // Une fermeture nette compte comme un échec : c'est ce que fait un mandataire sans WebSocket.
    client.onWebSocketClose();
    expect(service.etat()).toBe('degrade');
    expect(client.desactivations).toBe(1);

    // La désactivation provoque sa propre fermeture : elle ne doit pas être comptée de nouveau.
    client.onWebSocketClose();
    expect(service.etat()).toBe('degrade');
    expect(client.desactivations).toBe(1);
  });

  it('une connexion réussie remet le compte des échecs à zéro', () => {
    service.ouvrir('U-1');
    const client = dernier();
    client.onWebSocketError();
    client.onWebSocketError();
    client.onConnect();

    client.onWebSocketError();
    client.onWebSocketError();
    expect(service.etat()).toBe('ouvert');
  });

  it("une fermeture voulue n'est pas un échec, et coupe les abonnements", () => {
    service.ouvrir('U-1');
    const client = dernier();
    client.onConnect();

    service.fermer();
    client.onWebSocketClose();

    expect(service.etat()).toBe('ferme');
    expect(client.desabonnes.length).toBe(4);
    expect(client.desactivations).toBe(1);
  });
});

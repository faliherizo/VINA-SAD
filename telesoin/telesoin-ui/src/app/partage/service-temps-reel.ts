import { Injectable, inject, signal } from '@angular/core';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import { Subject } from 'rxjs';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';

/** État de la voie temps réel, tel qu'affiché à l'utilisateur. */
export type EtatTempsReel = 'ferme' | 'ouverture' | 'ouvert' | 'degrade';

export interface RefusTempsReel {
  readonly refus: boolean;
  readonly motif: string;
}

/**
 * Voie temps réel : messagerie instantanée, signalisation d'appel et notifications.
 *
 * <p>Trois décisions se lisent dans ce service :
 *
 * <ul>
 *   <li>la <strong>séparation diffusion / individuel</strong>. Un message refusé par le serveur —
 *       faute de consentement, ou parce que le suivi est clos — n'arrive jamais sur le fil ; il
 *       revient à son seul auteur sur la file des refus. Confondre les deux ferait apparaître aux
 *       autres participants un message que le serveur vient de rejeter ;</li>
 *   <li>le <strong>repli</strong>. Après trois échecs de poignée de main, le service annonce l'état
 *       « dégradé » et l'écran retombe sur le rechargement périodique. Un pare-feu d'établissement
 *       qui bloque la montée en WebSocket ne doit pas priver l'usager de sa messagerie ;</li>
 *   <li>la <strong>fabrique de client injectable</strong>. Elle rend le service éprouvable sans
 *       serveur : le double contrôle l'ouverture, la réception et l'échec.</li>
 * </ul>
 */
@Injectable({ providedIn: 'root' })
export class ServiceTempsReel {
  /** Échecs tolérés avant bascule sur le mode dégradé. */
  static readonly TENTATIVES_MAXIMALES = 3;

  private readonly contexte = inject(ContexteUtilisateur);

  private readonly messagesRecus = new Subject<unknown>();
  private readonly appelsRecus = new Subject<unknown>();
  private readonly notificationsRecues = new Subject<{ titre: string; detail: string }>();
  private readonly refusRecus = new Subject<RefusTempsReel>();

  private readonly etatCourant = signal<EtatTempsReel>('ferme');
  readonly etat = this.etatCourant.asReadonly();

  readonly messages = this.messagesRecus.asObservable();
  readonly appels = this.appelsRecus.asObservable();
  readonly notifications = this.notificationsRecues.asObservable();
  readonly refus = this.refusRecus.asObservable();

  /** Fabrique de client STOMP, remplaçable en test. */
  fabriqueDeClient: (url: string) => Client = (url) => new Client({ brokerURL: url });

  private client: Client | null = null;
  private fermetureVoulue = false;
  private abonnements: StompSubscription[] = [];
  private tentatives = 0;
  private usagerSuivi: string | null = null;

  /**
   * Ouvre la voie pour un usager donné.
   *
   * <p>L'identité voyage dans les en-têtes de connexion, non dans la charge des messages : un client
   * qui pourrait déclarer son identité message par message pourrait écrire au nom d'un autre.
   */
  ouvrir(identifiantUsager: string): void {
    if (this.usagerSuivi === identifiantUsager && this.etatCourant() === 'ouvert') {
      return;
    }
    this.fermer();
    this.usagerSuivi = identifiantUsager;
    this.fermetureVoulue = false;
    this.etatCourant.set('ouverture');

    const utilisateur = this.contexte.utilisateur();
    if (!utilisateur) {
      // Sans identité, la poignée de main serait refusée : mieux vaut ne pas l'ouvrir que de
      // laisser l'écran croire à une voie en cours d'établissement.
      this.etatCourant.set('degrade');
      return;
    }

    const client = this.fabriqueDeClient(this.adresse());

    client.connectHeaders = {
      'X-Telesoin-Utilisateur': utilisateur.identifiant,
      'X-Telesoin-Etablissement': utilisateur.etablissement,
      'X-Telesoin-Roles': utilisateur.roles.join(','),
    };

    client.onConnect = () => {
      this.tentatives = 0;
      this.etatCourant.set('ouvert');
      this.sAbonner(client, identifiantUsager, utilisateur.identifiant);
    };

    client.onStompError = () => this.constaterUnEchec();
    client.onWebSocketError = () => this.constaterUnEchec();

    // Une fermeture nette compte aussi comme un échec. C'est le cas le plus fréquent en
    // établissement : un mandataire qui n'accepte pas la montée en WebSocket ferme proprement la
    // connexion, sans erreur. Ne compter que les erreurs laissait alors le client se reconnecter
    // indéfiniment, en silence, et l'usager croyait que personne ne lui écrivait.
    client.onWebSocketClose = () => {
      if (!this.fermetureVoulue) {
        this.constaterUnEchec();
      }
    };

    this.client = client;
    client.activate();
  }

  fermer(): void {
    this.fermetureVoulue = true;
    this.abonnements.forEach((abonnement) => abonnement.unsubscribe());
    this.abonnements = [];
    void this.client?.deactivate();
    this.client = null;
    this.usagerSuivi = null;
    this.etatCourant.set('ferme');
  }

  private sAbonner(client: Client, identifiantUsager: string, utilisateur: string): void {
    const lire = (message: IMessage): unknown => JSON.parse(message.body);

    this.abonnements = [
      client.subscribe(`/topic/usagers/${identifiantUsager}/messages`, (message) =>
        this.messagesRecus.next(lire(message)),
      ),
      client.subscribe(`/topic/usagers/${identifiantUsager}/appels`, (message) =>
        this.appelsRecus.next(lire(message)),
      ),
      client.subscribe(`/topic/usagers/${identifiantUsager}/notifications`, (message) =>
        this.notificationsRecues.next(
          lire(message) as { titre: string; detail: string },
        ),
      ),
      // File individuelle : c'est ici que revient un message refusé, et nulle part ailleurs.
      client.subscribe(`/user/queue/refus`, (message) =>
        this.refusRecus.next(lire(message) as RefusTempsReel),
      ),
    ];
  }

  /**
   * Constate un échec et bascule en mode dégradé au bout de trois tentatives.
   *
   * <p>Le mode dégradé n'est pas un échec silencieux : l'écran l'affiche, et retombe sur le
   * rechargement périodique. Un usager qui ignore que sa voie est coupée croit que personne ne lui
   * écrit.
   */
  private constaterUnEchec(): void {
    this.tentatives += 1;
    if (this.tentatives >= ServiceTempsReel.TENTATIVES_MAXIMALES) {
      this.fermetureVoulue = true;
      this.etatCourant.set('degrade');
      void this.client?.deactivate();
      this.client = null;
    }
  }

  /** Adresse de la voie montante, sur la même origine que l'application. */
  private adresse(): string {
    const protocole = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${protocole}//${window.location.host}/ws/telesoin`;
  }
}

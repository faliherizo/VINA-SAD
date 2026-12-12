import { Injectable, inject, signal } from '@angular/core';
import { Client, IMessage } from '@stomp/stompjs';
import { Subject } from 'rxjs';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { VueAppel } from './service-appels';

/** Ce que le serveur signale à une personne (ADR-0238) : la nature, le dossier, et la vue d'un appel. */
export interface SignalPersonnel {
  readonly nature: 'MESSAGE' | 'LECTURE' | 'APPEL';
  readonly usager: string;
  readonly appel: VueAppel | null;
}

/**
 * Voie individuelle : « relisez, il s'est passé quelque chose dans un dossier que vous suivez » (US-633, ADR-0238).
 *
 * <p>La voie de {@link ServiceTempsReel} suit <em>un</em> dossier, celui de l'écran ouvert. Hors de ce dossier, un
 * message de l'usager ne se voyait qu'au relevé de la minute, et un appel de l'usager ne sonnait nulle part. Celle-ci
 * suit la personne : ouverte dès la connexion, elle s'abonne à sa seule file ({@code /user/queue/signaux}), que le
 * serveur ne remplit que des dossiers qu'elle peut lire.
 *
 * <p>Elle n'est qu'un accélérateur : coupée, elle se reprend après un délai qui double (jusqu'à une minute), et le
 * relevé périodique demeure le filet. Elle ne porte jamais le contenu d'un message — seulement l'invitation à relire.
 */
@Injectable({ providedIn: 'root' })
export class VoiePersonnelle {
  /** Délai avant la première reprise; il double à chaque échec, jusqu'au plafond. */
  static readonly DELAI_INITIAL_MS = 2_000;
  static readonly DELAI_MAXIMAL_MS = 60_000;

  private readonly contexte = inject(ContexteUtilisateur);
  private readonly recus = new Subject<SignalPersonnel>();
  private readonly compteDesArrivees = signal(0);

  /** Chaque signal reçu, dans l'ordre. */
  readonly signaux = this.recus.asObservable();

  /** Change à chaque message écrit ou lu dans un dossier suivi : qui tient un compte de non-lus le relève alors. */
  readonly arrivees = this.compteDesArrivees.asReadonly();

  /** Fabrique de client STOMP, remplaçable en test. */
  fabriqueDeClient: (url: string) => Client = (url) => new Client({ brokerURL: url });

  private client: Client | null = null;
  private reprise: ReturnType<typeof setTimeout> | null = null;
  private delai = VoiePersonnelle.DELAI_INITIAL_MS;

  /** Ouvre la voie de la personne connectée. Sans effet si elle est ouverte, ou sans personne connectée. */
  demarrer(): void {
    if (this.client !== null || this.reprise !== null || !this.contexte.utilisateur()) {
      return;
    }
    this.etablir();
  }

  arreter(): void {
    if (this.reprise !== null) {
      clearTimeout(this.reprise);
      this.reprise = null;
    }
    this.abandonner();
    this.delai = VoiePersonnelle.DELAI_INITIAL_MS;
  }

  private etablir(): void {
    const client = this.fabriqueDeClient(this.adresse());
    client.reconnectDelay = 0;
    client.onConnect = () => {
      if (this.client !== client) {
        return;
      }
      this.delai = VoiePersonnelle.DELAI_INITIAL_MS;
      client.subscribe('/user/queue/signaux', (message) => this.recevoir(message));
    };
    // Une trame ERROR, une erreur ou une fermeture : la voie se reprend plus tard. Un refus durable (session close)
    // est constaté par la fin de session commune, qui arrête la voie.
    client.onStompError = () => this.reprendre(client);
    client.onWebSocketError = () => this.reprendre(client);
    client.onWebSocketClose = () => this.reprendre(client);
    this.client = client;
    client.activate();
  }

  private recevoir(message: IMessage): void {
    const signal = JSON.parse(message.body) as SignalPersonnel;
    if (signal.nature === 'MESSAGE' || signal.nature === 'LECTURE') {
      this.compteDesArrivees.update((nombre) => nombre + 1);
    }
    this.recus.next(signal);
  }

  private reprendre(client: Client): void {
    if (this.client !== client) {
      return;
    }
    this.abandonner();
    const delai = this.delai;
    this.delai = Math.min(this.delai * 2, VoiePersonnelle.DELAI_MAXIMAL_MS);
    this.reprise = setTimeout(() => {
      this.reprise = null;
      if (this.contexte.utilisateur()) {
        this.etablir();
      }
    }, delai);
  }

  private abandonner(): void {
    // L'abonnement meurt avec sa connexion : le résilier sur une connexion tombée lèverait une erreur.
    const client = this.client;
    this.client = null;
    void client?.deactivate();
  }

  /** Même origine que l'application : le navigateur y joint le témoin de session (ADR-0022). */
  private adresse(): string {
    const protocole = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${protocole}//${window.location.host}/ws/telesoin`;
  }
}

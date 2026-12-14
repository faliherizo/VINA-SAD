import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Client, IMessage } from '@stomp/stompjs';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { EcransOuverts } from '../noyau/ecrans-ouverts';
import { ARRIERE_PLAN } from '../noyau/session';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_NOTIFICATIONS_POUSSEES } from './libelles-notifications-poussees';

/**
 * Une notification poussée par la plateforme (critères 6.5 et 6.7 du Devis, ADR-0095).
 *
 * <p>Son contenu est fixé par le serveur selon son sujet, et minimisé : ni nom d'usager ni
 * renseignement de santé — « Votre tournée a changé », non le détail. Le détail se lit à l'écran
 * vers lequel pointe le lien.
 */
export interface NotificationPoussee {
  readonly identifiant: string;
  readonly sujet: string;
  readonly titre: string;
  readonly corps: string;
  /** Chemin de l'application (« /routes », « /agenda »); jamais une adresse externe. */
  readonly lien: string;
  /** Heure locale de l'établissement, « AAAA-MM-JJTHH:MM:SS ». */
  readonly le: string;
}

/** Écrans dont la personne doit être avisée en direct : le répartiteur (routes), l'intervenant (agenda). */
const ECRANS_AVISES = ['/routes', '/agenda'] as const;

/** File individuelle : le courtier la résout vers la seule session qui s'y abonne. */
export const FILE_DES_NOTIFICATIONS = '/user/queue/notifications';

const ADRESSE = '/api/notifications';

/**
 * Notifications poussées de la personne connectée : lues à l'ouverture, puis reçues en direct sur
 * la voie STOMP de l'application.
 *
 * <p>Trois choix :
 *
 * <ul>
 *   <li>la <strong>panne est silencieuse</strong>. Une notification est un raccourci, non la seule
 *       façon d'apprendre un changement : l'agenda et l'écran des routes font foi. Un message
 *       d'erreur à chaque page, parce qu'un mandataire bloque la montée en WebSocket, n'aiderait
 *       personne; la voie reprend à délai doublé, puis l'écran retombe sur une relecture
 *       périodique;</li>
 *   <li>la <strong>charge reçue est vérifiée</strong> : seul un chemin de l'application devient un
 *       lien, pour qu'une charge altérée ne mène jamais hors de la plateforme;</li>
 *   <li>« Masquer » est un <strong>choix d'affichage</strong> de ce navigateur, non une prise de
 *       connaissance consignée : il ne s'enregistre qu'ici, et une mémoire indisponible (navigation
 *       privée) ne fait que tout réafficher.</li>
 * </ul>
 */
@Injectable({ providedIn: 'root' })
export class NotificationsPoussees {
  private readonly t = libellesDeLEcran(LIBELLES_NOTIFICATIONS_POUSSEES);
  /** Échecs de la voie tolérés avant la relecture périodique. */
  static readonly TENTATIVES_MAXIMALES = 3;
  /** Délai avant la première reprise; il double ensuite. */
  static readonly DELAI_INITIAL_MS = 2_000;
  /** Période de relecture quand la voie directe est perdue. */
  static readonly RELECTURE_MS = 60_000;

  private readonly http = inject(HttpClient);
  private readonly ecrans = inject(EcransOuverts);
  private readonly contexte = inject(ContexteUtilisateur);

  private readonly recues = signal<readonly NotificationPoussee[]>([]);
  private readonly masquees = signal<ReadonlySet<string>>(new Set());
  private readonly annonceCourante = signal('');

  /** Notifications à montrer, de la plus récente à la plus ancienne. */
  readonly visibles = computed(() => this.recues().filter((une) => !this.masquees().has(une.identifiant)));

  /** La cloche ne paraît qu'à qui peut recevoir une notification : celle d'un écran avisé qui lui est ouvert. */
  readonly offertes = computed(
    () => !!this.contexte.utilisateur() && ECRANS_AVISES.some((chemin) => this.ecrans.ouvertParLeServeur(chemin) === true),
  );

  /** Ce qu'annonce la région polie aux technologies d'assistance à l'arrivée d'une notification. */
  readonly annonce = this.annonceCourante.asReadonly();

  /** Fabrique de client STOMP, remplaçable en test. */
  fabriqueDeClient: (url: string) => Client = (url) => new Client({ brokerURL: url });

  private client: Client | null = null;
  private tentatives = 0;
  private reprise: ReturnType<typeof setTimeout> | null = null;
  private relecture: ReturnType<typeof setInterval> | null = null;
  private generation = 0;

  /** Démarre pour la personne connectée, si l'un des écrans avisés lui est ouvert; sinon s'arrête. */
  async demarrer(): Promise<void> {
    this.arreter();
    const generation = this.generation;
    if (!this.contexte.utilisateur()) {
      return;
    }
    await this.ecrans.charger();
    if (generation !== this.generation || !this.offertes()) {
      return;
    }
    this.masquees.set(this.lireLesMasquees());
    await this.relire();
    if (generation === this.generation) {
      this.etablir();
    }
  }

  arreter(): void {
    this.generation += 1;
    this.annulerLesMinuteries();
    this.abandonnerLeClient();
    this.tentatives = 0;
    this.recues.set([]);
    this.annonceCourante.set('');
  }

  masquer(identifiant: string): void {
    const masquees = new Set(this.masquees());
    masquees.add(identifiant);
    this.masquees.set(masquees);
    this.ecrireLesMasquees(masquees);
  }

  private async relire(): Promise<void> {
    try {
      const lues = await firstValueFrom(
        this.http.get<readonly unknown[]>(urlApi(ADRESSE), { headers: ARRIERE_PLAN }),
      );
      this.fusionner((Array.isArray(lues) ? lues : []).filter(estUneNotification));
    } catch {
      // Panne silencieuse : l'agenda et l'écran des routes font foi.
    }
  }

  private etablir(): void {
    const client = this.fabriqueDeClient(this.adresse());
    client.reconnectDelay = 0;
    client.onConnect = () => {
      if (this.client !== client) {
        return;
      }
      this.tentatives = 0;
      client.subscribe(FILE_DES_NOTIFICATIONS, (message) => this.recevoir(message));
    };
    client.onStompError = () => this.constaterUnEchec(client);
    client.onWebSocketError = () => this.constaterUnEchec(client);
    client.onWebSocketClose = () => this.constaterUnEchec(client);
    this.client = client;
    client.activate();
  }

  private recevoir(message: IMessage): void {
    let charge: unknown;
    try {
      charge = JSON.parse(message.body);
    } catch {
      return;
    }
    if (!estUneNotification(charge)) {
      return;
    }
    const nouvelle = !this.recues().some((une) => une.identifiant === charge.identifiant);
    this.fusionner([charge]);
    if (nouvelle) {
      this.annonceCourante.set(this.t('ecran.notifications-poussees.nouvelle-notification', { charge: charge.titre, corps: charge.corps }));
    }
  }

  /** Ajoute sans doublon, la plus récente d'abord. */
  private fusionner(arrivees: readonly NotificationPoussee[]): void {
    const parIdentifiant = new Map(this.recues().map((une) => [une.identifiant, une]));
    arrivees.forEach((une) => parIdentifiant.set(une.identifiant, une));
    this.recues.set([...parIdentifiant.values()].sort((une, autre) => autre.le.localeCompare(une.le)));
  }

  private constaterUnEchec(client: Client): void {
    if (this.client !== client) {
      return;
    }
    this.abandonnerLeClient();
    this.tentatives += 1;
    if (this.tentatives >= NotificationsPoussees.TENTATIVES_MAXIMALES) {
      this.relecture = setInterval(() => void this.relire(), NotificationsPoussees.RELECTURE_MS);
      return;
    }
    this.reprise = setTimeout(() => {
      this.reprise = null;
      this.etablir();
    }, NotificationsPoussees.DELAI_INITIAL_MS * 2 ** (this.tentatives - 1));
  }

  private abandonnerLeClient(): void {
    const client = this.client;
    this.client = null;
    void client?.deactivate();
  }

  private annulerLesMinuteries(): void {
    if (this.reprise !== null) {
      clearTimeout(this.reprise);
      this.reprise = null;
    }
    if (this.relecture !== null) {
      clearInterval(this.relecture);
      this.relecture = null;
    }
  }

  private cleDeMemoire(): string {
    return `telesoin.notifications.masquees.${this.contexte.utilisateur()?.identifiant ?? ''}`;
  }

  private lireLesMasquees(): ReadonlySet<string> {
    try {
      const brut = JSON.parse(localStorage.getItem(this.cleDeMemoire()) ?? '[]') as unknown;
      return new Set(Array.isArray(brut) ? brut.filter((une): une is string => typeof une === 'string') : []);
    } catch {
      return new Set();
    }
  }

  private ecrireLesMasquees(masquees: ReadonlySet<string>): void {
    try {
      localStorage.setItem(this.cleDeMemoire(), JSON.stringify([...masquees]));
    } catch {
      // Mémoire indisponible : le choix vaut pour cette page seulement.
    }
  }

  /** Même origine que l'application : le navigateur joint le témoin de session à la poignée de main. */
  private adresse(): string {
    const protocole = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${protocole}//${window.location.host}/ws/telesoin`;
  }
}

/** Une charge n'est retenue que complète, et son lien que s'il reste dans l'application. */
export function estUneNotification(charge: unknown): charge is NotificationPoussee {
  if (typeof charge !== 'object' || charge === null) {
    return false;
  }
  const une = charge as Record<string, unknown>;
  const textes = ['identifiant', 'sujet', 'titre', 'corps', 'lien', 'le'].every((cle) => typeof une[cle] === 'string');
  return textes && /^\/(?!\/)/.test(une['lien'] as string);
}

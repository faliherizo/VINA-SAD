import { Injectable, inject, signal } from '@angular/core';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import { Subject } from 'rxjs';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { Horloge } from '../noyau/horloge';
import { Notifications } from '../noyau/notifications';
import { Session } from '../noyau/session';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SERVICE_TEMPS_REEL } from './libelles-service-temps-reel';

/**
 * État de la voie temps réel, tel qu'affiché à l'utilisateur.
 *
 * <p>« Retirée » se distingue de « dégradée » : la seconde est une panne de réseau, que l'écran
 * explique par le réseau; la première est une décision du serveur — le droit de suivre ce dossier
 * a été retiré —, et l'expliquer par le réseau enverrait la personne chercher la panne au mauvais
 * endroit.
 */
export type EtatTempsReel = 'ferme' | 'ouverture' | 'ouvert' | 'degrade' | 'retire';

export interface RefusTempsReel {
  readonly refus: boolean;
  readonly motif: string;
}

/**
 * Voie temps réel : messagerie instantanée, signalisation d'appel et notifications.
 *
 * <p>Quatre décisions se lisent dans ce service :
 *
 * <ul>
 *   <li>la <strong>séparation diffusion / individuel</strong>. Un message refusé par le serveur —
 *       faute de consentement, ou parce que le suivi est clos — n'arrive jamais sur le fil ; il
 *       revient à son seul auteur sur la file des refus. Confondre les deux ferait apparaître aux
 *       autres participants un message que le serveur vient de rejeter ;</li>
 *   <li>le <strong>repli</strong>. Une coupure de réseau est reprise après un délai qui double, et
 *       au troisième échec le service annonce l'état « dégradé » : l'écran retombe sur le
 *       rechargement périodique. Un pare-feu d'établissement qui bloque la montée en WebSocket ne
 *       doit pas priver l'usager de sa messagerie ;</li>
 *   <li>le <strong>refus du serveur n'est pas une panne</strong>. Depuis l'ADR-0022, le serveur
 *       revalide chaque diffusion et ferme la connexion par une trame ERROR quand le droit a été
 *       retiré. Reprendre comme après une panne produisait une boucle sans fin — connexion
 *       acceptée, diffusion refusée, fermeture —, qui chargeait le serveur sans jamais rien dire à
 *       la personne. Le refus arrête donc la voie, et le dit une fois ;</li>
 *   <li>la <strong>fabrique de client injectable</strong>. Elle rend le service éprouvable sans
 *       serveur : le double contrôle l'ouverture, la réception et l'échec.</li>
 * </ul>
 */
@Injectable({ providedIn: 'root' })
export class ServiceTempsReel {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_TEMPS_REEL);
  /** Échecs tolérés avant bascule sur le mode dégradé. */
  static readonly TENTATIVES_MAXIMALES = 3;

  /** Délai avant la première reprise; il double à chaque échec suivant. */
  static readonly DELAI_INITIAL_MS = 2_000;

  /**
   * Durée de connexion au-delà de laquelle les échecs passés sont oubliés.
   *
   * <p>Les oublier dès la connexion acceptée laissait reprendre sans fin une voie qui tombe sitôt
   * ouverte : chaque reprise réussissait, et le compte ne montait jamais jusqu'au repli.
   */
  static readonly PERIODE_SAINE_MS = 30_000;

  private readonly contexte = inject(ContexteUtilisateur);
  private readonly session = inject(Session);
  private readonly horloge = inject(Horloge);
  private readonly avis = inject(Notifications);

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

  /**
   * Le client de la tentative en cours. Un rappel venu d'un autre client — tentative abandonnée,
   * voie fermée — est ignoré : c'est ce qui empêche une fermeture voulue, ou la fermeture qui suit
   * une trame ERROR, d'être comptée comme une panne.
   */
  private client: Client | null = null;
  private abonnements: StompSubscription[] = [];
  private tentatives = 0;
  private connecteDepuis: number | null = null;
  private reprise: ReturnType<typeof setTimeout> | null = null;
  private usagerSuivi: string | null = null;

  /**
   * Change à chaque fermeture : une vérification de session qui revient après que la voie a été
   * fermée, ou rouverte sur un autre dossier, ne doit plus rien décider.
   */
  private generation = 0;

  /**
   * Dossiers dont le serveur a refusé la diffusion, par personne connectée. Revenir sur le même
   * dossier ne rouvre pas la voie : le refus serait le même, et l'avis serait répété.
   */
  private readonly refusesParLeServeur = new Set<string>();

  /**
   * Ouvre la voie pour un usager donné.
   *
   * <p>Aucune identité n'est déclarée, ni à la connexion ni dans les messages : la voie est ouverte
   * sur la même origine que l'application, et le navigateur joint de lui-même le témoin de session
   * (HttpOnly) à la poignée de main. C'est la session qui fait foi (ADR-0022). Les en-têtes
   * d'identité de la trame CONNECT, envoyés jusqu'ici, permettaient à n'importe quel client de se
   * déclarer n'importe qui ; le serveur ne les lit plus.
   */
  ouvrir(identifiantUsager: string): void {
    if (this.usagerSuivi === identifiantUsager && this.etatCourant() === 'ouvert') {
      return;
    }
    this.fermer();
    this.usagerSuivi = identifiantUsager;

    if (!this.contexte.utilisateur()) {
      // Sans session ouverte, la poignée de main serait refusée : mieux vaut ne pas l'ouvrir que de
      // laisser l'écran croire à une voie en cours d'établissement.
      this.etatCourant.set('degrade');
      return;
    }
    if (this.refusesParLeServeur.has(this.cleDeRefus(identifiantUsager))) {
      this.etatCourant.set('retire');
      return;
    }
    this.tentatives = 0;
    this.etablir(identifiantUsager);
  }

  fermer(): void {
    this.generation += 1;
    this.annulerLaReprise();
    this.abonnements.forEach((abonnement) => abonnement.unsubscribe());
    this.abandonnerLeClient();
    this.usagerSuivi = null;
    this.etatCourant.set('ferme');
  }

  private etablir(identifiantUsager: string): void {
    this.etatCourant.set('ouverture');
    const client = this.fabriqueDeClient(this.adresse());

    // La reprise est conduite ici, et non par le client : lui reprendrait à délai fixe, sans
    // limite, et sans distinguer un refus du serveur d'une panne.
    client.reconnectDelay = 0;
    client.onConnect = () => this.constaterLaConnexion(client, identifiantUsager);
    client.onStompError = () => void this.constaterUnRefus(client, identifiantUsager);
    client.onWebSocketError = () => void this.constaterUneCoupure(client, identifiantUsager);
    // Une fermeture nette compte aussi comme un échec. C'est le cas le plus fréquent en
    // établissement : un mandataire qui n'accepte pas la montée en WebSocket ferme proprement la
    // connexion, sans erreur. Ne compter que les erreurs laissait alors le client se reconnecter
    // indéfiniment, en silence, et l'usager croyait que personne ne lui écrivait.
    client.onWebSocketClose = () => void this.constaterUneCoupure(client, identifiantUsager);

    this.client = client;
    client.activate();
  }

  private constaterLaConnexion(client: Client, identifiantUsager: string): void {
    if (this.client !== client) {
      return;
    }
    this.connecteDepuis = this.horloge.maintenant().getTime();
    this.etatCourant.set('ouvert');
    this.sAbonner(client, identifiantUsager);
  }

  /**
   * Coupure sans trame ERROR : panne de réseau, ou poignée de main refusée.
   *
   * <p>Le navigateur ne rend pas le statut HTTP d'une poignée de main refusée : un 401 y ressemble
   * trait pour trait à un réseau coupé. Quand la coupure survient avant toute connexion, la session
   * est donc vérifiée par une requête ordinaire; close, c'est la fin de session commune qui prend
   * la main, et reprendre la voie n'aurait aucun sens.
   */
  private async constaterUneCoupure(client: Client, identifiantUsager: string): Promise<void> {
    if (this.client !== client) {
      return;
    }
    const avantToutEchange = this.connecteDepuis === null;
    this.compterUnEchec();
    this.abandonnerLeClient();

    if (avantToutEchange && (await this.laSessionAPrisFin())) {
      return;
    }
    this.reprendreOuReplier(identifiantUsager);
  }

  /**
   * Trame ERROR : le serveur a décidé de fermer, ce n'est pas une panne.
   *
   * <p>Elle ne dit pas, d'une façon sur laquelle l'interface puisse compter, lequel des droits a
   * été retiré : son texte est rédigé pour le journal du serveur, pas pour l'écran. La session est
   * donc vérifiée; close, la fin de session commune prend la main. Ouverte, c'est le droit sur ce
   * dossier qui a été retiré — consentement, appartenance à l'équipe — : la voie de ce dossier
   * s'arrête, et la personne en est avisée une seule fois.
   */
  private async constaterUnRefus(client: Client, identifiantUsager: string): Promise<void> {
    if (this.client !== client) {
      return;
    }
    // Abandonner avant d'attendre : la fermeture qui suit la trame ERROR viendrait sinon d'un
    // client encore courant, et serait comptée comme une panne.
    this.abandonnerLeClient();
    if (await this.laSessionAPrisFin()) {
      return;
    }
    this.refusesParLeServeur.add(this.cleDeRefus(identifiantUsager));
    this.etatCourant.set('retire');
    // Un avertissement et non une erreur : rien n'a échoué, et l'écran reste utilisable. La région
    // des avis est « polite » : l'annonce attend la fin de la lecture en cours et ne déplace pas le
    // focus.
    this.avis.avertissement(
      this.t('ecran.service-temps-reel.mises-a-jour-en-direct-interrompues'),
      this.t('ecran.service-temps-reel.votre-acces-a-ce-dossier-a-change-les-nouveaux'),
    );
  }

  /**
   * Vrai si la session est close, ou si la voie a été fermée ou rouverte pendant la vérification
   * — dans les deux cas, il ne reste rien à décider ici.
   */
  private async laSessionAPrisFin(): Promise<boolean> {
    const generation = this.generation;
    const session = await this.session.verifierLaSession();
    if (generation !== this.generation) {
      return true;
    }
    if (session === 'close') {
      this.fermer();
      return true;
    }
    return false;
  }

  private compterUnEchec(): void {
    const connecteDepuis = this.connecteDepuis;
    const sainAvantLaCoupure =
      connecteDepuis !== null &&
      this.horloge.maintenant().getTime() - connecteDepuis >= ServiceTempsReel.PERIODE_SAINE_MS;
    this.tentatives = sainAvantLaCoupure ? 1 : this.tentatives + 1;
  }

  /**
   * Reprend après un délai qui double, ou bascule en mode dégradé au bout des tentatives permises.
   *
   * <p>Le mode dégradé n'est pas un échec silencieux : l'écran l'affiche, et retombe sur le
   * rechargement périodique. Un usager qui ignore que sa voie est coupée croit que personne ne lui
   * écrit.
   */
  private reprendreOuReplier(identifiantUsager: string): void {
    if (this.tentatives >= ServiceTempsReel.TENTATIVES_MAXIMALES) {
      this.etatCourant.set('degrade');
      return;
    }
    this.etatCourant.set('ouverture');
    const delai = ServiceTempsReel.DELAI_INITIAL_MS * 2 ** (this.tentatives - 1);
    this.reprise = setTimeout(() => {
      this.reprise = null;
      this.etablir(identifiantUsager);
    }, delai);
  }

  /**
   * Lâche le client courant. Ses abonnements ne sont pas résiliés un à un : sa connexion est
   * tombée, ou va l'être, et ils meurent avec elle.
   */
  private abandonnerLeClient(): void {
    const client = this.client;
    this.client = null;
    this.connecteDepuis = null;
    this.abonnements = [];
    void client?.deactivate();
  }

  private annulerLaReprise(): void {
    if (this.reprise !== null) {
      clearTimeout(this.reprise);
      this.reprise = null;
    }
  }

  /** Le refus vaut pour la personne connectée : une autre, dans le même onglet, a ses propres droits. */
  private cleDeRefus(identifiantUsager: string): string {
    return `${this.contexte.utilisateur()?.identifiant}|${identifiantUsager}`;
  }

  private sAbonner(client: Client, identifiantUsager: string): void {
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

  /** Adresse de la voie montante, sur la même origine que l'application. */
  private adresse(): string {
    const protocole = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${protocole}//${window.location.host}/ws/telesoin`;
  }
}

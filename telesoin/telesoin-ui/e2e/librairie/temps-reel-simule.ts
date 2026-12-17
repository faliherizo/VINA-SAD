import { Page, WebSocketRoute } from '@playwright/test';

/**
 * Courtier STOMP simulé, branché sur la vraie connexion WebSocket du navigateur.
 *
 * <p>Sans lui, la moitié de la communication resterait invisible aux scénarios : un appel entrant,
 * une notification, un refus n'arrivent <em>que</em> par cette voie. Les intercepter au niveau du
 * service Angular n'éprouverait rien — c'est précisément la trame STOMP, son abonnement et son
 * aiguillage qui sont en cause, et c'est là qu'un défaut se loge (une erreur d'abonnement ne produit
 * aucun message d'erreur, seulement un silence). La trame CONNECT ne porte plus d'identité : la
 * session, jointe par le navigateur à la poignée de main, en tient lieu (ADR-0022).
 *
 * <p>Le courtier n'est donc pas un bouchon posé devant le client STOMP : c'est un serveur STOMP
 * minimal, qui parle le protocole. Le client réel s'y connecte, s'y abonne, et reçoit de vraies
 * trames.
 */

/** Octet nul : le protocole STOMP termine chaque trame par lui. */
const FIN_DE_TRAME = String.fromCharCode(0);

interface Trame {
  readonly commande: string;
  readonly entetes: Record<string, string>;
  readonly corps: string;
}

/** Ce que le scénario pilote : publier sur une destination, et relire ce que le client a envoyé. */
export interface CourtierSimule {
  /** Publie une charge JSON sur une destination, comme le ferait le serveur. */
  publier(destination: string, charge: unknown): Promise<void>;
  /** Attend qu'un abonnement à cette destination existe — la connexion est asynchrone. */
  attendreLAbonnement(destination: string): Promise<void>;
  /** Trames envoyées par le client, pour vérifier ce qu'il déclare à la connexion. */
  envoisDuClient(): readonly Trame[];
  /**
   * Retire le droit sur les dossiers, comme le fait le serveur depuis qu'il revalide chaque diffusion (ADR-0022) :
   * une trame ERROR à chaque connexion abonnée à un dossier ({@code /topic/…}), puis la fermeture; tout abonnement
   * ultérieur à un dossier est refusé de même, ce qui rend visible une reprise en boucle. La file de la personne
   * ({@code /user/…}, ADR-0238) n'est pas touchée : le serveur ne la refuse qu'à une session close.
   */
  retirerLeDroit(motif: string): void;
}

export async function simulerLeTempsReel(page: Page): Promise<CourtierSimule> {
  const abonnements = new Map<string, { route: WebSocketRoute; identifiant: string }>();
  const envois: Trame[] = [];
  let compteurDeMessages = 0;
  let droitRetire: string | null = null;
  const connexions = new Set<WebSocketRoute>();

  await page.routeWebSocket('**/ws/telesoin', (route) => {
    connexions.add(route);
    route.onClose(() => connexions.delete(route));
    route.onMessage((charge) => {
      const brut = typeof charge === 'string' ? charge : charge.toString();
      for (const trame of decouper(brut)) {
        traiter(trame, route);
      }
    });
    // Aucune connexion vers un vrai serveur n'est ouverte : la route est entièrement simulée.
  });

  function traiter(trame: Trame, route: WebSocketRoute): void {
    switch (trame.commande) {
      case 'CONNECT':
      case 'STOMP':
        envois.push(trame);
        // « heart-beat:0,0 » est indispensable : sans lui, le client réclamerait des battements que
        // ce courtier n'émet pas et couperait la liaison au bout de quelques secondes — le scénario
        // échouerait alors pour une raison étrangère à ce qu'il éprouve.
        route.send(`CONNECTED\nversion:1.2\nheart-beat:0,0\n\n${FIN_DE_TRAME}`);
        break;
      case 'SUBSCRIBE':
        envois.push(trame);
        if (droitRetire !== null && estUnDossier(trame.entetes['destination'])) {
          refuser(route, droitRetire);
          break;
        }
        abonnements.set(trame.entetes['destination'], {
          route,
          identifiant: trame.entetes['id'],
        });
        break;
      case 'DISCONNECT':
        if (trame.entetes['receipt']) {
          route.send(`RECEIPT\nreceipt-id:${trame.entetes['receipt']}\n\n${FIN_DE_TRAME}`);
        }
        break;
      default:
        envois.push(trame);
    }
  }

  function refuser(route: WebSocketRoute, motif: string): void {
    route.send(`ERROR\nmessage:${motif}\n\n${FIN_DE_TRAME}`);
    void route.close();
  }

  return {
    async publier(destination, charge): Promise<void> {
      const abonnement = abonnements.get(destination);
      if (!abonnement) {
        throw new Error(
          `Aucun abonnement à « ${destination} ». Le client ne s'y est pas abonné : publier ` +
            `dans le vide ferait passer le scénario pour un succès.`,
        );
      }
      compteurDeMessages += 1;
      abonnement.route.send(
        `MESSAGE\ndestination:${destination}\nsubscription:${abonnement.identifiant}\n` +
          `message-id:${compteurDeMessages}\ncontent-type:application/json\n\n` +
          `${JSON.stringify(charge)}${FIN_DE_TRAME}`,
      );
    },

    async attendreLAbonnement(destination): Promise<void> {
      const echeance = Date.now() + 10_000;
      while (!abonnements.has(destination)) {
        if (Date.now() > echeance) {
          throw new Error(`Le client ne s'est pas abonné à « ${destination} » en dix secondes.`);
        }
        await page.waitForTimeout(50);
      }
    },

    envoisDuClient: () => envois,

    retirerLeDroit(motif): void {
      droitRetire = motif;
      const abonnees = new Set<WebSocketRoute>();
      for (const [destination, { route }] of abonnements) {
        if (estUnDossier(destination)) {
          abonnees.add(route);
        }
      }
      for (const [destination, { route }] of [...abonnements]) {
        if (abonnees.has(route)) {
          abonnements.delete(destination);
        }
      }
      for (const route of abonnees) {
        refuser(route, motif);
      }
    },
  };
}

/** Un dossier se suit sur un sujet ({@code /topic/usagers/…}); la file de la personne commence par {@code /user/}. */
function estUnDossier(destination: string | undefined): boolean {
  return destination?.startsWith('/topic/') ?? false;
}

/** Une charge WebSocket peut porter plusieurs trames, et un battement de cœur n'en porte aucune. */
function decouper(brut: string): Trame[] {
  return brut
    .split(FIN_DE_TRAME)
    .map((morceau) => morceau.replace(/^\n+/, ''))
    .filter((morceau) => morceau.trim().length > 0)
    .map(analyser);
}

function analyser(brut: string): Trame {
  const [enTete, ...reste] = brut.split('\n\n');
  const lignes = enTete.split('\n');
  const commande = lignes.shift() ?? '';
  const entetes: Record<string, string> = {};

  for (const ligne of lignes) {
    const separateur = ligne.indexOf(':');
    if (separateur > 0) {
      entetes[ligne.slice(0, separateur)] = ligne.slice(separateur + 1);
    }
  }

  return { commande, entetes, corps: reste.join('\n\n') };
}

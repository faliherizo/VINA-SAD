import { createHmac, randomUUID } from 'node:crypto';

import { Page, Route, WebSocketRoute } from '@playwright/test';

/**
 * Un seul serveur simulé pour deux applications (US-633) : l'infirmière dans l'application web, l'usager ou son
 * proche dans l'application mobile (rendu web d'Expo), chacun dans son propre contexte de navigateur.
 *
 * <p>Il tient l'état — messages et drapeau « lu », appels et leur état — et chaque écriture publie ce que publie le
 * serveur réel : le fil du dossier ({@code /topic/usagers/{id}/messages|appels}) aux pages qui s'y sont abonnées, et le
 * <strong>signal individuel</strong> ({@code /user/queue/signaux}, ADR-0238) à chaque personne qui suit le dossier.
 * Ce comportement est épinglé côté serveur par {@code MessagerieTempsReelTest} (vraie connexion WebSocket) : le
 * simulateur ne promet rien que le serveur ne fasse.
 *
 * <p>Le drapeau « lu » suit la règle du serveur (US-633) : seul l'autre côté du fil lève la lecture d'un message.
 *
 * <p>Le média, lui, n'est pas simulé : le jeton remis est signé avec la clé de développement de LiveKit, et la salle,
 * la négociation ICE et les pistes sont réelles quand le conteneur répond.
 */

const FIN_DE_TRAME = String.fromCharCode(0);

export type RoleAuteur = 'INTERVENANT' | 'USAGER' | 'PROCHE_AIDANT';

export interface Personne {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly roleAuteur: RoleAuteur;
  readonly libelleRoleAuteur: string;
}

export interface MessageSimule {
  readonly identifiant: string;
  readonly auteur: string;
  readonly nomAuteur: string;
  readonly roleAuteur: RoleAuteur;
  readonly libelleRoleAuteur: string;
  readonly contenu: string;
  readonly envoyeA: string;
  lu: boolean;
}

export type EtatAppel = 'OUVERT' | 'EN_COURS' | 'TERMINE' | 'MANQUE' | 'ANNULE' | 'REFUSE';

interface AppelSimule {
  readonly identifiant: string;
  readonly nature: string;
  readonly libelleNature: string;
  readonly avecVideo: boolean;
  readonly ouvertPar: string;
  readonly ouvertA: string;
  etat: EtatAppel;
  termineA: string | null;
  participants: string[];
  demarreA: number | null;
}

export interface Media {
  readonly adresse: string;
  readonly cle: string;
  readonly secret: string;
}

const LIBELLES_DES_ETATS: Record<EtatAppel, string> = {
  OUVERT: 'Ouvert', EN_COURS: 'En cours', TERMINE: 'Terminé', MANQUE: 'Manqué', ANNULE: 'Annulé', REFUSE: 'Refusé',
};

const cote = (role: RoleAuteur) => role === 'INTERVENANT' ? 'equipe' : 'usager';

/** Jeton LiveKit signé HS256 avec la clé de développement : la salle est réelle, l'identité celle de la personne. */
export function jetonLiveKit(media: Media, identite: string, salle: string): string {
  const base64 = (valeur: object) => Buffer.from(JSON.stringify(valeur)).toString('base64url');
  const maintenant = Math.floor(Date.now() / 1000);
  const corps = `${base64({ alg: 'HS256', typ: 'JWT' })}.${base64({
    iss: media.cle, sub: identite, name: identite, nbf: maintenant - 10, exp: maintenant + 600,
    video: { room: salle, roomJoin: true, canPublish: true, canSubscribe: true },
  })}`;
  return `${corps}.${createHmac('sha256', media.secret).update(corps).digest('base64url')}`;
}

interface Branchement {
  readonly personne: Personne;
  readonly abonnements: Map<WebSocketRoute, Map<string, string>>;
}

export class ServeurPartage {
  readonly messages: MessageSimule[];
  private readonly appels: AppelSimule[] = [];
  private readonly branchements: Branchement[] = [];
  private compteur = 0;
  /** Ce qui a été demandé au serveur, dans l'ordre : « POST /api/appels/…/refus », etc. */
  readonly journal: string[] = [];

  constructor(
    readonly usager: { readonly identifiant: string; readonly nomAffichage: string },
    historique: readonly MessageSimule[],
    private readonly media: Media,
    private readonly natures: Readonly<Record<string, string>>,
  ) {
    this.messages = historique.map((message) => ({ ...message }));
  }

  /** Branche une page : son courtier STOMP et ses routes d'API, au nom de cette personne. À appeler en dernier. */
  async brancher(page: Page, personne: Personne): Promise<void> {
    const branchement: Branchement = { personne, abonnements: new Map() };
    this.branchements.push(branchement);
    await page.routeWebSocket('**/ws/telesoin', (route) => this.courtier(route, branchement));
    await this.routesDeLaMessagerie(page, personne);
    await this.routesDesAppels(page, personne);
  }

  /** Les signaux reçus par une personne, en clair : ce que la page a pu entendre. */
  abonnementsDe(identifiant: string): readonly string[] {
    return this.branchements.filter((b) => b.personne.identifiant === identifiant)
      .flatMap((b) => [...b.abonnements.values()].flatMap((parDestination) => [...parDestination.keys()]));
  }

  etatDuDernierAppel(): EtatAppel | null {
    return this.appels.at(-1)?.etat ?? null;
  }

  // ------------------------------------------------------------------------------------------------ Courtier STOMP

  private courtier(route: WebSocketRoute, branchement: Branchement): void {
    branchement.abonnements.set(route, new Map());
    route.onClose(() => branchement.abonnements.delete(route));
    route.onMessage((charge) => {
      const brut = typeof charge === 'string' ? charge : charge.toString();
      for (const trame of brut.split(FIN_DE_TRAME).map((t) => t.replace(/^[\r\n]+/, '')).filter((t) => t.trim())) {
        const [entete = ''] = trame.split('\n\n');
        const [commande, ...lignes] = entete.split('\n');
        const entetes = Object.fromEntries(lignes.map((ligne) => [ligne.slice(0, ligne.indexOf(':')),
          ligne.slice(ligne.indexOf(':') + 1)]));
        if (commande === 'CONNECT' || commande === 'STOMP') {
          route.send(`CONNECTED\nversion:1.2\nheart-beat:0,0\n\n${FIN_DE_TRAME}`);
        } else if (commande === 'SUBSCRIBE') {
          branchement.abonnements.get(route)?.set(entetes['destination'] ?? '', entetes['id'] ?? '');
        } else if (commande === 'UNSUBSCRIBE') {
          const abonnements = branchement.abonnements.get(route);
          for (const [destination, id] of abonnements ?? []) {
            if (id === entetes['id']) abonnements?.delete(destination);
          }
        } else if (commande === 'DISCONNECT' && entetes['receipt']) {
          route.send(`RECEIPT\nreceipt-id:${entetes['receipt']}\n\n${FIN_DE_TRAME}`);
        }
      }
    });
  }

  /** Publie à chaque abonnement à cette destination, dans toutes les pages branchées. */
  private publier(destination: string, charge: unknown, seulement?: Branchement): void {
    for (const branchement of seulement ? [seulement] : this.branchements) {
      for (const [route, abonnements] of branchement.abonnements) {
        const id = abonnements.get(destination);
        if (id === undefined) continue;
        this.compteur += 1;
        route.send(`MESSAGE\ndestination:${destination}\nsubscription:${id}\nmessage-id:${this.compteur}\n`
          + `content-type:application/json\n\n${JSON.stringify(charge)}${FIN_DE_TRAME}`);
      }
    }
  }

  /** Le signal individuel : chacune des personnes branchées suit le dossier (une personne non liée n'est pas branchée). */
  private signaler(nature: 'MESSAGE' | 'LECTURE' | 'APPEL', appel: unknown = null): void {
    for (const branchement of this.branchements) {
      this.publier('/user/queue/signaux', { nature, usager: this.usager.identifiant, appel }, branchement);
    }
  }

  // ----------------------------------------------------------------------------------------------------- Messagerie

  private async routesDeLaMessagerie(page: Page, personne: Personne): Promise<void> {
    await page.route('**/api/communication/usagers/*/messages**', async (route) => {
      if (route.request().method() === 'POST') {
        const corps = route.request().postDataJSON() as { contenu: string };
        const message: MessageSimule = {
          identifiant: randomUUID(), auteur: personne.identifiant, nomAuteur: personne.nomAffichage,
          roleAuteur: personne.roleAuteur, libelleRoleAuteur: personne.libelleRoleAuteur, contenu: corps.contenu,
          envoyeA: new Date().toISOString(), lu: false,
        };
        this.messages.push(message);
        this.journal.push(`message de ${personne.identifiant}`);
        await route.fulfill({ status: 201, json: message });
        this.publier(`/topic/usagers/${this.usager.identifiant}/messages`, message);
        this.signaler('MESSAGE');
        return;
      }
      const elements = [...this.messages].reverse();
      await route.fulfill({ json: { elements, numeroPage: 0, taillePage: 50, total: elements.length, page: 0 } });
    });

    await page.route('**/api/communication/messages/*/lecture', async (route) => {
      const identifiant = new URL(route.request().url()).pathname.split('/').at(-2);
      const message = this.messages.find((m) => m.identifiant === identifiant);
      await route.fulfill({ status: 204, body: '' });
      // La règle du serveur : seul l'autre côté du fil lit, et une lecture déjà faite ne se signale pas deux fois.
      if (message && !message.lu && cote(message.roleAuteur) !== cote(personne.roleAuteur)) {
        message.lu = true;
        this.journal.push(`lecture par ${personne.identifiant}`);
        this.signaler('LECTURE');
      }
    });

    await page.route('**/api/communication/mes-conversations', async (route) => {
      const aLire = this.messages.filter((m) => !m.lu && cote(m.roleAuteur) !== cote(personne.roleAuteur));
      const dernier = this.messages.at(-1);
      await route.fulfill({ json: {
        messagesNonLus: aLire.length,
        conversationsAvecDuNonLu: aLire.length > 0 ? 1 : 0,
        conversations: dernier ? [{
          usager: this.usager.identifiant, nomAffichage: this.usager.nomAffichage, messagesNonLus: aLire.length,
          dernierMessageA: dernier.envoyeA, dernierAuteur: dernier.auteur, nomDernierAuteur: dernier.nomAuteur,
          apercu: dernier.contenu,
        }] : [],
      } });
    });
  }

  // --------------------------------------------------------------------------------------------------------- Appels

  private vue(appel: AppelSimule) {
    return {
      identifiant: appel.identifiant, usager: this.usager.identifiant, nature: appel.nature,
      libelleNature: appel.libelleNature, avecVideo: appel.avecVideo, etat: appel.etat,
      libelleEtat: LIBELLES_DES_ETATS[appel.etat], ouvertPar: appel.ouvertPar, ouvertA: appel.ouvertA,
      termineA: appel.termineA, participants: [...appel.participants],
      dureeSecondes: appel.demarreA && appel.termineA
        ? Math.round((Date.parse(appel.termineA) - appel.demarreA) / 1000) : null,
      alerteLiee: null, enregistre: false,
    };
  }

  private acces(appel: AppelSimule, personne: Personne) {
    return {
      appel: this.vue(appel), jeton: jetonLiveKit(this.media, personne.identifiant, `appel-${appel.identifiant}`),
      nomDeSalle: `appel-${appel.identifiant}`, adresseServeur: this.media.adresse,
      expireA: new Date(Date.now() + 300_000).toISOString(), peutPublier: true, relais: [],
    };
  }

  private annoncer(appel: AppelSimule): void {
    const vue = this.vue(appel);
    this.publier(`/topic/usagers/${this.usager.identifiant}/appels`, vue);
    this.signaler('APPEL', vue);
  }

  private clore(appel: AppelSimule, etat: EtatAppel): void {
    appel.etat = etat;
    appel.termineA = new Date().toISOString();
  }

  private async routesDesAppels(page: Page, personne: Personne): Promise<void> {
    await page.route('**/api/appels/usagers/*/ouverts', async (route) => {
      await route.fulfill({ json: this.appels.filter((a) => a.etat === 'OUVERT' || a.etat === 'EN_COURS')
        .map((a) => this.vue(a)) });
    });
    await page.route(/\/api\/appels\/usagers\/[^/]+(\?.*)?$/, async (route) => {
      const elements = [...this.appels].reverse().map((a) => this.vue(a));
      await route.fulfill({ json: { elements, numeroPage: 0, taillePage: 10, total: elements.length } });
    });
    await page.route('**/api/appels', async (route) => {
      if (route.request().method() !== 'POST') return route.fallback();
      const demande = route.request().postDataJSON() as { nature: string; avecVideo: boolean };
      const appel: AppelSimule = {
        identifiant: randomUUID(), nature: demande.nature, libelleNature: this.natures[demande.nature] ?? demande.nature,
        avecVideo: demande.avecVideo, ouvertPar: personne.identifiant, ouvertA: new Date().toISOString(),
        etat: 'OUVERT', termineA: null, participants: [personne.identifiant], demarreA: null,
      };
      this.appels.push(appel);
      this.journal.push(`appel ouvert par ${personne.identifiant}`);
      await route.fulfill({ status: 201, json: this.acces(appel, personne) });
      this.annoncer(appel);
    });
    await page.route(/\/api\/appels\/[^/]+\/(entree|sortie|fin|annulation|refus)$/, async (route) => this.geste(route, personne));
  }

  private async geste(route: Route, personne: Personne): Promise<void> {
    const [, identifiant, geste] = /\/api\/appels\/([^/]+)\/([a-z]+)$/.exec(new URL(route.request().url()).pathname) ?? [];
    const appel = this.appels.find((a) => a.identifiant === identifiant);
    this.journal.push(`${geste} par ${personne.identifiant}`);
    const clos = !appel || !['OUVERT', 'EN_COURS'].includes(appel.etat);
    if (clos) {
      await route.fulfill({ status: 409, json: { message: 'Cet appel est clos.' } });
      return;
    }
    if (geste === 'entree') {
      if (!appel.participants.includes(personne.identifiant)) appel.participants.push(personne.identifiant);
      if (appel.etat === 'OUVERT' && appel.participants.length >= 2) {
        appel.etat = 'EN_COURS';
        appel.demarreA = Date.now();
      }
      await route.fulfill({ json: this.acces(appel, personne) });
    } else {
      if (geste === 'sortie') {
        appel.participants = appel.participants.filter((p) => p !== personne.identifiant);
        if (appel.participants.length === 0) this.clore(appel, appel.etat === 'EN_COURS' ? 'TERMINE' : 'ANNULE');
      }
      // Comme SessionAppel.raccrocher : l'appel qui sonne encore s'annule, la conversation engagée se termine.
      if (geste === 'fin') this.clore(appel, appel.etat === 'OUVERT' ? 'ANNULE' : 'TERMINE');
      if (geste === 'annulation') this.clore(appel, 'ANNULE');
      if (geste === 'refus') this.clore(appel, 'REFUSE');
      await route.fulfill({ status: 204, body: '' });
    }
    this.annoncer(appel);
  }
}

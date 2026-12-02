import { Page, Route } from '@playwright/test';

import DONNEES from '../donnees/echanges.json' with { type: 'json' };
import { identiteDuScenario } from './connexion';

/**
 * Doublure des échanges sécurisés (US-581, addenda 1 Q35, ADR-0182) : sert `donnees/echanges.json` pour les points
 * d'entrée `/api/echanges/**` que l'écran appelle, avec un état propre à la page que les écritures modifient et que
 * les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : la personne lit sous son propre compte (« moi »); un
 * partenaire ne connaît que les groupes transverses où l'établissement l'a invité, sans groupe à créer ni fil à deux;
 * seul le modérateur (le pilotage, ici) gère le groupe; un compte de partenaire entre comme membre.
 *
 * <p>À déclarer après `simulerLApi`, qui sert par défaut une colonne vide : la dernière route l'emporte.
 */

type Profil = keyof typeof DONNEES.comptes;
type Json = Record<string, unknown>;

interface Message {
  readonly identifiant: string;
  readonly auteur: string;
  readonly nomAuteur: string;
  readonly envoyeLe: string;
  texte: string | null;
  pieces: Json[];
  reactions: { reaction: string; nombre: number; parMoi: boolean }[];
  readonly modification: { modifie: boolean; versions: number } & Json;
}

interface Fil {
  readonly identifiant: string;
  readonly nature: string;
  readonly nom: string;
  readonly moi: string;
  readonly participants: { compte: string; nom: string; role: string; partenaire: string | null; actif: boolean }[];
  readonly messages: Message[];
  readonly appel: { entrant: boolean } & Json | null;
  readonly droits: { ecrire: boolean; gerer: boolean; appeler: boolean };
}

/** Le profil des données qui correspond au compte du scénario. */
function profil(): Profil {
  const roles = identiteDuScenario()?.roles ?? [];
  if (roles.includes('ROLE_TS_PARTENAIRE')) return 'partenaire';
  if (roles.includes('ROLE_TS_PILOTAGE')) return 'pilote';
  return 'intervenant';
}

function copie<T>(valeur: T): T {
  return JSON.parse(JSON.stringify(valeur)) as T;
}

export async function simulerLesEchanges(page: Page): Promise<void> {
  const fils = copie(DONNEES.fils) as unknown as Record<string, Fil>;
  const lus = new Set<string>();
  let rang = 0;
  const nouvelId = () => `00000581-0000-4000-8000-${String(900 + ++rang).padStart(12, '0')}`;
  const moi = () => DONNEES.comptes[profil()];
  const estPartenaire = () => profil() === 'partenaire';

  /** Le fil tel que la personne le voit : sous son compte, avec les droits de son profil. */
  const vu = (fil: Fil): Fil => ({
    ...fil,
    moi: moi().compte,
    droits: { ...fil.droits, gerer: fil.droits.gerer && profil() === 'pilote' },
  });

  const discussions = () => {
    const toutes = DONNEES.discussions.discussions
      .filter((une) => !estPartenaire() || une.nature === 'TRANSVERSE')
      .map((une) => (lus.has(une.identifiant) ? { ...une, nonLus: 0 } : une));
    return {
      discussions: toutes,
      nonLus: toutes.reduce((somme, une) => somme + une.nonLus, 0),
      peutCreerUnGroupe: !estPartenaire() && DONNEES.discussions.peutCreerUnGroupe,
      peutEcrireADeux: !estPartenaire() && DONNEES.discussions.peutEcrireADeux,
    };
  };

  const refus = (route: Route, statut: number, detail: string) =>
    route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });

  /** Un message nouveau, écrit par la personne, avec les pièces jointes qu'elle envoie (analysées saines). */
  const ecrire = (fil: Fil, texte: string, priveA: string | null, repondA: string | null, pieces: string[]): Message => {
    const destinataire = fil.participants.find((un) => un.compte === priveA);
    const message = {
      identifiant: nouvelId(), fil: fil.identifiant, auteur: moi().compte, nomAuteur: moi().nom, texte,
      envoyeLe: '2027-03-10T14:40:00Z',
      modification: { modifie: false, modifieLe: null, versions: 1, supprime: false, supprimePar: null,
        nomSupprimePar: null, supprimeLe: null },
      destination: { priveA, nomPriveA: destinataire?.nom ?? null, repondA },
      pieces: pieces.map((nom) => ({ identifiant: nouvelId(), nom, typeDuContenu: 'application/pdf', taille: 20480,
        analyse: 'SAIN' })),
      reactions: [], acheminement: { destinataires: fil.participants.length - 1, recus: 0, lus: 0 },
    } as unknown as Message;
    fil.messages.push(message);
    return message;
  };

  await page.route('**/api/echanges**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = decodeURIComponent(url.pathname.replace(/^.*\/api\/echanges/, ''));
    const methode = requete.method();

    if (chemin === '' && methode === 'GET') return route.fulfill({ json: discussions() });
    if (chemin === '/annuaire') return route.fulfill({ json: DONNEES.annuaire });
    if (chemin === '/appels/entrants') {
      const entrants = Object.values(fils).map((fil) => fil.appel)
        .filter((appel) => appel !== null && appel.entrant && !estPartenaire());
      return route.fulfill({ json: entrants });
    }
    if (chemin === '/recherche') {
      const terme = (url.searchParams.get('q') ?? '').toLowerCase();
      const trouvailles = Object.values(fils)
        .filter((fil) => !estPartenaire() || fil.nature === 'TRANSVERSE')
        .flatMap((fil) => fil.messages
          .filter((message) => (message.texte ?? '').toLowerCase().includes(terme))
          .map((message) => ({ fil: fil.identifiant, nomDuFil: fil.nom, message: message.identifiant,
            auteur: message.nomAuteur, envoyeLe: message.envoyeLe, apercu: (message.texte ?? '').slice(0, 80) })));
      return route.fulfill({ json: trouvailles });
    }

    const trouve = /^\/fils\/([^/]+)(\/.*)?$/.exec(chemin);
    const fil = trouve ? fils[trouve[1]] : undefined;
    if (!trouve || !fil || (estPartenaire() && fil.nature !== 'TRANSVERSE')) {
      return refus(route, 404, 'Ce fil est introuvable.');
    }
    const suite = trouve[2] ?? '';
    const corps = (): Json => (requete.postDataJSON() ?? {}) as Json;

    if (suite === '' && methode === 'GET') return route.fulfill({ json: vu(fil) });
    if (suite === '/lecture') {
      lus.add(fil.identifiant);
      return route.fulfill({ json: { fil: fil.identifiant, cree: false } });
    }
    if (suite === '/messages') {
      const saisie = corps();
      return route.fulfill({ status: 201, json: ecrire(fil, String(saisie['texte'] ?? ''),
        (saisie['priveA'] as string | null) ?? null, (saisie['repondA'] as string | null) ?? null, []) });
    }
    if (suite === '/messages/avec-pieces') {
      const brut = requete.postDataBuffer()?.toString('latin1') ?? '';
      const champ = (nom: string) => new RegExp(`name="${nom}"\\r\\n\\r\\n([^\\r]*)`).exec(brut)?.[1] ?? null;
      const pieces = [...brut.matchAll(/filename="([^"]+)"/g)].map((une) => une[1]);
      return route.fulfill({ status: 201, json: ecrire(fil, champ('texte') ?? '', champ('priveA'), champ('repondA'), pieces) });
    }
    if (suite === '/participants' && methode === 'POST') {
      const saisie = corps();
      const personne = [...DONNEES.annuaire.collegues, ...DONNEES.annuaire.partenaires]
        .find((une) => une.compte === saisie['compte']);
      if (!personne) return refus(route, 422, 'Cette personne n’est pas dans l’annuaire.');
      fil.participants.push({ compte: personne.compte, nom: personne.nom,
        role: personne.partenaire ? 'MEMBRE' : String(saisie['role'] ?? 'MEMBRE'), partenaire: personne.partenaire,
        actif: true });
      return route.fulfill({ json: { fil: fil.identifiant, cree: false } });
    }

    const surMessage = /^\/messages\/([^/]+)(\/.*)?$/.exec(suite);
    const message = surMessage ? fil.messages.find((un) => un.identifiant === surMessage[1]) : undefined;
    if (surMessage && message) {
      const geste = surMessage[2] ?? '';
      if (geste === '' && methode === 'PUT') {
        if (message.auteur !== moi().compte) return refus(route, 403, 'Seul l’auteur modifie son message.');
        message.texte = String(corps()['texte'] ?? '');
        Object.assign(message.modification, { modifie: true, modifieLe: '2027-03-10T14:45:00Z',
          versions: message.modification.versions + 1 });
        return route.fulfill({ json: message });
      }
      if (geste === '/suppression') {
        message.texte = null;
        message.pieces = [];
        Object.assign(message.modification, { supprime: true, supprimePar: moi().compte, nomSupprimePar: moi().nom,
          supprimeLe: '2027-03-10T14:46:00Z' });
        return route.fulfill({ json: message });
      }
      if (geste === '/reactions') {
        const code = String(corps()['reaction']);
        const reactions = message.reactions;
        const existante = reactions.find((une) => une.reaction === code);
        if (existante?.parMoi) {
          existante.nombre -= 1;
          existante.parMoi = false;
        } else if (existante) {
          existante.nombre += 1;
          existante.parMoi = true;
        } else {
          reactions.push({ reaction: code, nombre: 1, parMoi: true });
        }
        message.reactions = reactions.filter((une) => une.nombre > 0);
        return route.fulfill({ json: message });
      }
    }
    if (/^\/pieces\/[^/]+\/contenu$/.test(suite)) {
      return route.fulfill({ contentType: 'application/pdf', body: '%PDF-1.4\n' });
    }
    return refus(route, 404, `Point d’entrée non simulé : ${methode} ${chemin}`);
  });
}

import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { ARRIERE_PLAN } from '../../noyau/session';
import { AccesRelais } from '../../partage/service-appels';

/**
 * Une relève de fond ne compte pas comme activité (18.14) et n'annonce pas son échec : elle se répète chaque minute
 * sur tout écran, et un refus passager couvrirait de messages d'erreur un écran qui n'a rien demandé.
 */
const EN_FOND = { headers: ARRIERE_PLAN, context: new HttpContext().set(SANS_ANNONCE, true) };

/** Ce qu'est un fil (NatureDuFil, ADR-0182). */
export type NatureDuFil = 'EQUIPE' | 'TRANSVERSE' | 'A_DEUX';
export type RoleDansLeFil = 'MEMBRE' | 'MODERATEUR';
/** L'ensemble fermé des réactions : chacune se dit en mots, jamais par sa seule icône. */
export type CodeDeReaction = 'pouce' | 'fait' | 'merci' | 'regarde';
export const REACTIONS: readonly CodeDeReaction[] = ['pouce', 'fait', 'merci', 'regarde'];
export type EtatDeLAppelDeFil = 'SONNE' | 'EN_COURS' | 'TERMINE' | 'MANQUE';
export type EtatDeLInvite = 'INVITE' | 'PRESENT' | 'PARTI' | 'IGNORE';

/** Une discussion de la colonne. */
export interface Discussion {
  readonly identifiant: string;
  readonly nature: NatureDuFil;
  readonly nom: string;
  readonly nonLus: number;
  readonly dernierMessageLe: string | null;
  readonly dernierAuteur: string | null;
  readonly apercu: string | null;
  readonly archive: boolean;
  readonly appelEnCours: boolean;
}

export interface Discussions {
  readonly discussions: readonly Discussion[];
  readonly nonLus: number;
  readonly peutCreerUnGroupe: boolean;
  readonly peutEcrireADeux: boolean;
}

export interface Participant {
  readonly compte: string;
  readonly nom: string;
  readonly role: RoleDansLeFil;
  readonly partenaire: string | null;
  readonly actif: boolean;
}

export interface PieceVue {
  readonly identifiant: string;
  readonly nom: string;
  readonly typeDuContenu: string;
  readonly taille: number;
  readonly analyse: 'SAIN' | 'NON_ANALYSE';
}

export interface ReactionVue {
  readonly reaction: CodeDeReaction;
  readonly nombre: number;
  readonly parMoi: boolean;
}

/** Un message tel que la personne le voit; supprimé, il garde sa place sans texte. */
export interface MessageVu {
  readonly identifiant: string;
  readonly fil: string;
  readonly auteur: string;
  readonly nomAuteur: string;
  readonly texte: string | null;
  readonly envoyeLe: string;
  readonly modification: {
    readonly modifie: boolean;
    readonly modifieLe: string | null;
    readonly versions: number;
    readonly supprime: boolean;
    readonly supprimePar: string | null;
    readonly nomSupprimePar: string | null;
    readonly supprimeLe: string | null;
  };
  readonly destination: { readonly priveA: string | null; readonly nomPriveA: string | null; readonly repondA: string | null };
  readonly pieces: readonly PieceVue[];
  readonly reactions: readonly ReactionVue[];
  /** Servi à l'auteur seulement. */
  readonly acheminement: { readonly destinataires: number; readonly recus: number; readonly lus: number } | null;
}

export interface InviteVu {
  readonly compte: string;
  readonly nom: string;
  readonly etat: EtatDeLInvite;
}

export interface AppelDeFilVu {
  readonly identifiant: string;
  readonly fil: string;
  readonly lancePar: string;
  readonly nomLancePar: string;
  readonly avecVideo: boolean;
  readonly etat: EtatDeLAppelDeFil;
  readonly lanceLe: string;
  readonly debuteLe: string | null;
  readonly termineLe: string | null;
  readonly presents: number;
  readonly monEtat: EtatDeLInvite | null;
  readonly entrant: boolean;
  readonly invites: readonly InviteVu[];
}

export interface FilVu {
  readonly identifiant: string;
  readonly nature: NatureDuFil;
  readonly nom: string;
  readonly archive: boolean;
  readonly moi: string;
  readonly participants: readonly Participant[];
  readonly messages: readonly MessageVu[];
  readonly appel: AppelDeFilVu | null;
  readonly droits: { readonly ecrire: boolean; readonly gerer: boolean; readonly appeler: boolean };
}

export interface Personne {
  readonly compte: string;
  readonly nom: string;
  readonly partenaire: string | null;
}

export interface Annuaire {
  readonly collegues: readonly Personne[];
  readonly partenaires: readonly Personne[];
}

export interface Trouvaille {
  readonly fil: string;
  readonly nomDuFil: string;
  readonly message: string;
  readonly auteur: string;
  readonly envoyeLe: string;
  readonly apercu: string;
}

export interface FilOuvert {
  readonly fil: string;
  readonly cree: boolean;
}

/** L'appel et le jeton court d'entrée dans sa salle. */
export interface AccesAppel {
  readonly appel: AppelDeFilVu;
  readonly jeton: {
    readonly jeton: string;
    readonly nomDeSalle: string;
    readonly expireA: string;
    readonly adresseServeur: string;
    readonly peutPublier: boolean;
    readonly relais?: readonly AccesRelais[];
  };
}

/** Ce qu'on envoie : le texte, à qui, en réponse à quoi. */
export interface Brouillon {
  readonly texte: string;
  readonly priveA?: string | null;
  readonly repondA?: string | null;
}

/**
 * Les échanges sécurisés entre intervenants et avec les partenaires admis (addenda 1, Q35; ADR-0182). Le service ne
 * décide rien : la portée, les droits et l'antivirus sont au serveur; un fil hors de portée y est introuvable.
 */
@Injectable({ providedIn: 'root' })
export class ServiceEchangesSecurises {
  private readonly http = inject(HttpClient);

  private adresse(chemin = ''): string {
    return urlApi(`/api/echanges${chemin}`);
  }

  private fil(fil: string, chemin = ''): string {
    return this.adresse(`/fils/${encodeURIComponent(fil)}${chemin}`);
  }

  /** La colonne des discussions; la relève vaut accusé de réception. En fond : elle ne compte pas comme activité. */
  discussions(enFond = false): Promise<Discussions> {
    return firstValueFrom(this.http.get<Discussions>(this.adresse(), enFond ? EN_FOND : {}));
  }

  lireLeFil(fil: string, enFond = false): Promise<FilVu> {
    return firstValueFrom(this.http.get<FilVu>(this.fil(fil), enFond ? EN_FOND : {}));
  }

  marquerLu(fil: string): Promise<FilOuvert> {
    return firstValueFrom(this.http.post<FilOuvert>(this.fil(fil, '/lecture'), {}));
  }

  /** Un message seul part en JSON; avec des fichiers, en formulaire multipartie. */
  envoyer(fil: string, brouillon: Brouillon, fichiers: readonly File[] = []): Promise<MessageVu> {
    const corps = { texte: brouillon.texte, priveA: brouillon.priveA ?? null, repondA: brouillon.repondA ?? null };
    if (fichiers.length === 0) {
      return firstValueFrom(this.http.post<MessageVu>(this.fil(fil, '/messages'), corps));
    }
    const formulaire = new FormData();
    formulaire.append('texte', corps.texte);
    if (corps.priveA) formulaire.append('priveA', corps.priveA);
    if (corps.repondA) formulaire.append('repondA', corps.repondA);
    fichiers.forEach((fichier) => formulaire.append('fichiers', fichier, fichier.name));
    return firstValueFrom(this.http.post<MessageVu>(this.fil(fil, '/messages/avec-pieces'), formulaire));
  }

  modifier(fil: string, message: string, texte: string): Promise<MessageVu> {
    return firstValueFrom(this.http.put<MessageVu>(this.fil(fil, `/messages/${encodeURIComponent(message)}`), { texte }));
  }

  supprimer(fil: string, message: string): Promise<MessageVu> {
    return firstValueFrom(this.http.post<MessageVu>(this.fil(fil, `/messages/${encodeURIComponent(message)}/suppression`), {}));
  }

  reagir(fil: string, message: string, reaction: CodeDeReaction): Promise<MessageVu> {
    return firstValueFrom(
      this.http.post<MessageVu>(this.fil(fil, `/messages/${encodeURIComponent(message)}/reactions`), { reaction }),
    );
  }

  piece(fil: string, piece: string): Promise<Blob> {
    return firstValueFrom(
      this.http.get(this.fil(fil, `/pieces/${encodeURIComponent(piece)}/contenu`), { responseType: 'blob' }),
    );
  }

  annuaire(): Promise<Annuaire> {
    return firstValueFrom(this.http.get<Annuaire>(this.adresse('/annuaire')));
  }

  rechercher(terme: string): Promise<readonly Trouvaille[]> {
    return firstValueFrom(this.http.get<Trouvaille[]>(this.adresse('/recherche'), { params: { q: terme.trim() } }));
  }

  creerUnGroupe(nom: string, membres: readonly string[]): Promise<FilOuvert> {
    return firstValueFrom(this.http.post<FilOuvert>(this.adresse('/groupes'), { nom: nom.trim(), membres }));
  }

  ouvrirADeux(compte: string): Promise<FilOuvert> {
    return firstValueFrom(this.http.post<FilOuvert>(this.adresse('/a-deux'), { compte }));
  }

  inviter(fil: string, compte: string, role: RoleDansLeFil): Promise<FilOuvert> {
    return firstValueFrom(this.http.post<FilOuvert>(this.fil(fil, '/participants'), { compte, role }));
  }

  changerLeRole(fil: string, compte: string, role: RoleDansLeFil): Promise<FilOuvert> {
    return firstValueFrom(
      this.http.put<FilOuvert>(this.fil(fil, `/participants/${encodeURIComponent(compte)}/role`), { role }),
    );
  }

  retirer(fil: string, compte: string): Promise<FilOuvert> {
    return firstValueFrom(this.http.post<FilOuvert>(this.fil(fil, `/participants/${encodeURIComponent(compte)}/retrait`), {}));
  }

  archiver(fil: string): Promise<FilOuvert> {
    return firstValueFrom(this.http.post<FilOuvert>(this.fil(fil, '/archivage'), {}));
  }

  /** Les appels qui sonnent pour la personne, dans tous ses fils; relevés en fond. */
  entrants(): Promise<readonly AppelDeFilVu[]> {
    return firstValueFrom(this.http.get<AppelDeFilVu[]>(this.adresse('/appels/entrants'), { headers: ARRIERE_PLAN }));
  }

  lancer(fil: string, avecVideo: boolean): Promise<AccesAppel> {
    return firstValueFrom(this.http.post<AccesAppel>(this.fil(fil, '/appels'), { avecVideo }));
  }

  rejoindre(fil: string, appel: string): Promise<AccesAppel> {
    return firstValueFrom(this.http.post<AccesAppel>(this.fil(fil, `/appels/${encodeURIComponent(appel)}/entree`), {}));
  }

  quitter(fil: string, appel: string): Promise<AppelDeFilVu> {
    return firstValueFrom(this.http.post<AppelDeFilVu>(this.fil(fil, `/appels/${encodeURIComponent(appel)}/sortie`), {}));
  }

  ignorer(fil: string, appel: string): Promise<AppelDeFilVu> {
    return firstValueFrom(this.http.post<AppelDeFilVu>(this.fil(fil, `/appels/${encodeURIComponent(appel)}/refus`), {}));
  }
}

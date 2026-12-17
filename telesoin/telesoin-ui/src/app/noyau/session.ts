import { HttpClient, HttpContext, HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from './configuration';
import { SANS_ANNONCE } from './sans-annonce';
import { ContexteUtilisateur, Role, Utilisateur } from './contexte-utilisateur';

const CLE_SESSION = 'telesoin.session';

/**
 * Un fournisseur d'identités offert à l'écran de connexion : un par établissement qui l'a activé
 * (ADR-0025).
 */
export interface OffreDeFederation {
  readonly etablissement: string;
  readonly libelle: string;
}

/**
 * En-tête des requêtes que l'interface émet d'elle-même (sonde de session, relevé de messagerie).
 *
 * <p>Elles ne comptent pas comme activité pour le délai d'inactivité (devis 18.14) : sans cela, une
 * page laissée ouverte sur un poste partagé ne serait jamais inactive.
 */
export const ARRIERE_PLAN = new HttpHeaders({ 'X-Telesoin-Arriere-Plan': '1' });

/**
 * Verdict d'une vérification de session.
 *
 * <p>« Injoignable » est distinct de « close » : un réseau coupé ne dit rien de la session, et la
 * traiter comme close déconnecterait la personne à chaque hoquet du réseau.
 */
export type EtatDeSession = 'ouverte' | 'close' | 'injoignable';

/** Ce que le serveur rend d'une session ouverte. Aucun jeton : le témoin fait tout. */
interface VueSession {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly etablissement: string;
  readonly nomEtablissement: string;
  readonly roles: readonly string[];
  /** Permissions résolues (ADR-0007); absentes d'un serveur qui ne les rend pas encore. */
  readonly permissions?: readonly string[];
  readonly motDePasseAChanger: boolean;
  /** Vrai quand le mot de passe ne suffit pas : la session n'est pas encore ouverte. */
  readonly secondFacteurExige?: boolean;
  /** Le second facteur est imposé au compte et n'est pas encore actif (devis 18.5). */
  readonly secondFacteurAEnroler?: boolean;
  /** Établissement dont le fournisseur a ouvert la session; absent pour un mot de passe. */
  readonly etablissementFederation?: string | null;
}

/**
 * Résolution de l'identité au démarrage de l'application.
 *
 * <p>Trois sources, dans cet ordre :
 *
 * <ol>
 *   <li>la <strong>session déposée par le fournisseur d'identité</strong>, lorsque
 *       l'établissement en a configuré un : le retour de fédération dépose le témoin côté serveur,
 *       et l'application reprend la session par {@link Session#reprendreDepuisLeServeur} ;</li>
 *   <li>une session <strong>injectée par un scénario de bout en bout</strong>, ce qui permet aux
 *       tests de se placer dans la peau d'un intervenant, d'un usager ou d'un proche aidant sans
 *       dépendre d'un mécanisme d'authentification ;</li>
 *   <li>à défaut, <strong>aucune identité</strong> : l'application conduit alors à l'écran de
 *       connexion. Retomber sur un compte par défaut, comme elle le faisait, masquait l'absence de
 *       connexion — et rendait indétectable le fait qu'il n'y en avait pas.</li>
 * </ol>
 *
 * <p>Isoler ce point unique évite d'avoir une identité codée en dur dans la coquille de
 * l'application — ce qui, précisément, la rendait intestable.
 */
/**
 * Les refus de la connexion se disent sur l'écran de connexion, sous le champ fautif, dans ses mots à lui. Annoncés
 * aussi par l'avis général, ils doublaient ce message, et le contredisaient : un code faux s'y lisait « identifiant
 * ou mot de passe incorrect », la réponse indifférenciée du serveur.
 */
const ECRAN_DE_CONNEXION = new HttpContext().set(SANS_ANNONCE, true);

@Injectable({ providedIn: 'root' })
export class Session {
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly http = inject(HttpClient);
  private readonly routeur = inject(Router);
  private motifDeFin: string | null = null;

  /**
   * Reprend la session existante, s'il y en a une.
   *
   * <p>Ne retombe plus sur un compte de développement : l'application supposait ainsi une identité
   * d'infirmière sans que personne ne se soit connecté, ce qui rendait la connexion invisible — et
   * rendait invisible, du même coup, le fait qu'il n'y en avait pas.
   */
  demarrer(): void {
    // Le stockage local d'abord, pour que l'écran s'affiche sans attendre le réseau ; le serveur
    // ensuite, qui tranche. Interroger le serveur seul ferait clignoter l'application à chaque
    // rechargement — écran de connexion, puis contenu.
    const existante = this.lireLaSession();
    if (existante) {
      this.contexte.definir(existante);
    }
    void this.reprendreLaSessionDuServeur();
  }

  /**
   * Reprend la session que le serveur tient, s'il en tient une.
   *
   * <p>C'est elle qui fait autorité : le stockage local ne prouve rien — il est écrit par la page,
   * donc par quiconque exécute du script dans l'onglet. Une session refusée par le serveur est donc
   * effacée ici, faute de quoi l'application afficherait une identité que chaque requête refuse.
   *
   * <p>L'absence de session n'efface rien en développement : les scénarios de bout en bout
   * injectent leur identité dans le stockage local, et le serveur d'essai les authentifie par
   * en-têtes. Effacer ferait échouer deux cent soixante scénarios sur un mécanisme d'essai.
   */
  /**
   * Reprend la session que le serveur tient, et dit si elle existe.
   *
   * <p>Sert au retour d'une fédération : le témoin vient d'être déposé par une redirection, et
   * l'application n'en sait rien — rien n'a transité par la page. Rendre le verdict plutôt que de
   * le taire permet à l'écran de connexion de dire « connexion refusée » au lieu de rester
   * silencieux devant un formulaire vide.
   */
  async reprendreDepuisLeServeur(): Promise<boolean> {
    await this.reprendreLaSessionDuServeur();
    return this.contexte.estAuthentifie();
  }

  /**
   * Les fournisseurs d'identités offerts, un par établissement qui l'a activé.
   *
   * <p>Interrogés plutôt que déduits d'une configuration de l'interface : c'est le serveur qui
   * décide, et une interface qui afficherait un bouton d'après sa propre configuration finirait
   * par en montrer un que le serveur refuse — ou par en cacher un qu'il offre.
   */
  async offresDeFederation(): Promise<readonly OffreDeFederation[]> {
    return firstValueFrom(
      this.http.get<readonly OffreDeFederation[]>(urlApi('/api/session/federation')),
    ).catch(() => []);
  }

  /**
   * Où envoyer la personne pour qu'elle s'authentifie chez le fournisseur de son établissement.
   *
   * <p>L'adresse est calculée par le serveur, qui y place l'état, le nonce et le défi PKCE, et
   * retient la demande dans la session. La page ne fabrique rien : un état choisi ici ne prouverait
   * rien au retour, puisqu'il serait comparé à lui-même.
   *
   * @param reauthentification confirmer l'identité de la session en cours avant une action sensible
   */
  async adresseDeFederation(etablissement: string, reauthentification = false): Promise<string> {
    const parametres: Record<string, string> = reauthentification
      ? { etablissement, invite: 'reauthentification' }
      : { etablissement };
    const depart = await firstValueFrom(
      this.http.get<{ adresse: string }>(urlApi('/api/session/federation/depart'), { params: parametres }),
    );
    return depart.adresse;
  }

  /**
   * Les établissements qui offrent l'identité numérique citoyenne à leurs usagers et à leurs proches (US-649,
   * ADR-0264) : demandés au serveur, comme les fournisseurs du personnel, jamais déduits de la page.
   */
  async offresDIdentiteNumerique(): Promise<readonly OffreDeFederation[]> {
    return firstValueFrom(
      this.http.get<readonly OffreDeFederation[]>(urlApi('/api/session/identite-numerique')),
    ).catch(() => []);
  }

  /**
   * Où envoyer l'usager ou le proche pour qu'il s'authentifie par l'identité numérique. Le compte doit avoir été
   * lié à cette identité à son activation : la connexion ne rapproche jamais une identité d'un compte à la volée.
   */
  async adresseDIdentiteNumerique(etablissement: string): Promise<string> {
    const depart = await firstValueFrom(
      this.http.get<{ adresse: string }>(urlApi('/api/session/identite-numerique/depart'), {
        params: { etablissement },
      }),
    );
    return depart.adresse;
  }

  /**
   * Confirme l'identité par mot de passe — et code, si un second facteur est actif — avant une
   * action sensible (devis 18.9).
   */
  async reauthentifier(motDePasse: string, code: string): Promise<void> {
    await firstValueFrom(
      this.http.post<void>(urlApi('/api/session/reauthentification'), {
        motDePasse,
        ...(code.trim() ? { code: code.trim() } : {}),
      }),
    );
  }

  private async reprendreLaSessionDuServeur(): Promise<void> {
    try {
      const session = await firstValueFrom(
        this.http.get<VueSession>(urlApi('/api/session')),
      );
      const utilisateur = versUtilisateur(session);
      sessionStorage.setItem(CLE_SESSION, JSON.stringify(utilisateur));
      this.contexte.definir(utilisateur);
    } catch (erreur) {
      this.constaterLaFinDeSession(erreur);
    }
  }

  /**
   * Demande au serveur si la session tient encore, sans rien changer si elle tient.
   *
   * <p>Sert à la voie temps réel : le navigateur ne lui rend pas le statut d'une poignée de main
   * refusée, ni la cause d'une trame ERROR. Seule une requête ordinaire distingue une session close
   * (401) d'un réseau coupé. Une session close est alors traitée exactement comme au démarrage —
   * identité effacée, retour à la connexion —, pour qu'il n'existe qu'une seule façon de finir.
   */
  async verifierLaSession(): Promise<EtatDeSession> {
    try {
      await firstValueFrom(
        this.http.get<VueSession>(urlApi('/api/session'), { headers: ARRIERE_PLAN }),
      );
      return 'ouverte';
    } catch (erreur) {
      if (erreur instanceof HttpErrorResponse && erreur.status === 401) {
        this.constaterLaFinDeSession(erreur);
        return 'close';
      }
      return 'injoignable';
    }
  }

  /**
   * Rend, une seule fois, le motif de la dernière fin de session constatée.
   *
   * <p>Le paramètre d'adresse ne suffit pas : si la session prend fin pendant un changement de page, la garde
   * d'authentification conduit elle aussi à la connexion, sans motif, et sa redirection peut l'emporter. L'écran de
   * connexion lit donc le motif ici quand l'adresse ne le porte pas.
   */
  prendreLeMotifDeFin(): string | null {
    const motif = this.motifDeFin;
    this.motifDeFin = null;
    return motif;
  }

  constaterLaFinDeSession(erreur?: unknown): void {
    /*
     * Pas de session côté serveur : on efface l'identité locale.
     *
     * Le stockage local était auparavant conservé, au motif que les scénarios de bout en bout y
     * injectent leur identité. La conséquence se voyait en exploitation, pas en essai : une fois
     * la session expirée, un simple rechargement rouvrait l'application <strong>comme si l'on
     * était encore connecté</strong> — la garde laissait entrer, puis chaque requête répondait
     * « Accès refusé ». On y lisait une application cassée, alors que la session avait
     * simplement pris fin.
     *
     * Le double d'essai rend désormais la session qu'il a injectée, comme le ferait le vrai
     * serveur. C'était à lui de ressembler au serveur, non à l'application de garder un repli
     * permissif pour lui complaire.
     */
    const avaitUneIdentite = this.contexte.estAuthentifie();
    sessionStorage.removeItem(CLE_SESSION);
    this.contexte.effacer();

    /*
     * Effacer ne suffit pas : il faut conduire à la connexion.
     *
     * La garde de route a déjà laissé passer — elle s'exécute avant que la sonde ne réponde, sur
     * la foi du stockage local, et c'est ce qui permet à l'écran de s'afficher sans attendre le
     * réseau. Sans redirection, la personne reste donc sur l'adresse demandée, devant un écran
     * qui se vide sans rien expliquer.
     *
     * Seulement si une identité venait d'être invalidée : un visiteur qui n'était pas connecté
     * lit la page publique du produit, et le renvoyer à la connexion serait un rapt.
     */
    // Un refus motivé (inactivité, revalidation) a déjà conduit à la connexion avec son motif :
    // naviguer encore ici l'effacerait.
    const motive = erreur instanceof HttpErrorResponse && !!erreur.headers?.get('X-Telesoin-Session');
    if (avaitUneIdentite && !motive) {
      this.motifDeFin = 'session-terminee';
      void this.routeur.navigate(['/connexion'], { queryParams: { motif: 'session-terminee' } });
    }
  }

  /**
   * Ouvre une session par mot de passe.
   *
   * <p>Le serveur répond en déposant un témoin {@code HttpOnly} : ni l'identité, ni les rôles, ni
   * l'établissement ne sont modifiables depuis la page. Ce qui est écrit ici dans le stockage local
   * n'est qu'un reflet, pour éviter un écran vide au rechargement — le serveur ne s'y fie jamais.
   */
  async ouvrirParMotDePasse(identifiant: string, motDePasse: string): Promise<VueSession> {
    const session = await firstValueFrom(
      this.http.post<VueSession>(urlApi('/api/session'), { identifiant, motDePasse }, { context: ECRAN_DE_CONNEXION }),
    );

    /*
     * Le mot de passe est juste, la session ne l'est pas encore.
     *
     * Rien n'est déposé ici : ni identité, ni stockage local. Le serveur n'a d'ailleurs rien rendu
     * — ni nom, ni rôles —, et écrire une identité vide ferait croire à l'application qu'elle est
     * connectée. L'écran passe à la saisie du code ; c'est la seconde étape qui ouvrira.
     */
    if (session.secondFacteurExige) {
      return session;
    }

    this.ouvrir(versUtilisateur(session));
    return session;
  }

  /**
   * Seconde étape : le code temporel, ou un code de secours.
   *
   * <p>Le témoin de session ouvert par la première étape porte à lui seul le lien entre les deux
   * appels ; rien n'est retenu ici. Un identifiant conservé dans la page aurait survécu à un
   * rechargement au mauvais moment, et proposé de reprendre une attente que le serveur a oubliée.
   */
  async acheverAvecLeSecondFacteur(code: string, codeDeSecours: boolean): Promise<VueSession> {
    const session = await firstValueFrom(
      this.http.post<VueSession>(urlApi('/api/session/second-facteur'), { code, codeDeSecours }, { context: ECRAN_DE_CONNEXION }),
    );

    this.ouvrir(versUtilisateur(session));
    return session;
  }

  /** Ouvre une session et la conserve, pour survivre à un rechargement de page. */
  ouvrir(utilisateur: Utilisateur): void {
    sessionStorage.setItem(CLE_SESSION, JSON.stringify(utilisateur));
    this.contexte.definir(utilisateur);
  }

  terminer(): void {
    sessionStorage.removeItem(CLE_SESSION);
    this.contexte.effacer();
    // La session du serveur est fermée elle aussi : ne vider que le stockage local laisserait le
    // témoin valable, et un simple rechargement rouvrirait la session qu'on vient de quitter.
    firstValueFrom(this.http.delete(urlApi('/api/session'))).catch(() => undefined);
  }

  private lireLaSession(): Utilisateur | null {
    try {
      const brut = sessionStorage.getItem(CLE_SESSION);
      if (!brut) {
        return null;
      }
      const candidat = JSON.parse(brut) as Partial<Utilisateur>;
      return estUneIdentiteComplete(candidat) ? candidat : null;
    } catch {
      // Une session illisible n'est pas une session : on retombe sur le compte par défaut
      // plutôt que d'empêcher l'application de démarrer.
      return null;
    }
  }
}

/**
 * L'identité que l'interface retient d'une réponse du serveur.
 *
 * <p>Les permissions ne sont recopiées que si le serveur les rend : un champ vide inventé ici se
 * lirait « aucune permission », et retirerait à chacun les gestes que ses rôles de départ ouvrent.
 */
function versUtilisateur(session: VueSession): Utilisateur {
  return {
    identifiant: session.identifiant,
    nomAffichage: session.nomAffichage,
    etablissement: session.etablissement,
    nomEtablissement: session.nomEtablissement,
    roles: session.roles as readonly Role[],
    ...(session.permissions ? { permissions: session.permissions } : {}),
    ...(session.etablissementFederation
      ? { etablissementFederation: session.etablissementFederation }
      : {}),
  };
}

function estUneListeDeTextes(valeur: unknown): boolean {
  return Array.isArray(valeur) && valeur.every((element) => typeof element === 'string');
}

function estUneIdentiteComplete(candidat: Partial<Utilisateur>): candidat is Utilisateur {
  return (
    typeof candidat.identifiant === 'string' &&
    typeof candidat.nomAffichage === 'string' &&
    typeof candidat.etablissement === 'string' &&
    typeof candidat.nomEtablissement === 'string' &&
    estUneListeDeTextes(candidat.roles) &&
    // Des permissions mal formées ne valent ni « toutes » ni « aucune » : la session est écartée,
    // et le serveur, interrogé juste après, rend l'identité qui fait foi.
    (candidat.permissions === undefined || estUneListeDeTextes(candidat.permissions))
  );
}

/** Rôles connus, exportés pour les scénarios de bout en bout. */
export const ROLES_CONNUS: readonly Role[] = [
  'ROLE_TS_INTERVENANT',
  'ROLE_TS_INSCRIPTION',
  'ROLE_TS_PILOTAGE',
  'ROLE_TS_PARC',
  'ROLE_TS_EXTRACTION',
  'ROLE_TS_MILIEU_VIE',
  'ROLE_TS_PARTENAIRE',
  'ROLE_TS_PROCHE',
  'ROLE_TS_USAGER',
];

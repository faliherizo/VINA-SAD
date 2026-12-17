import type { NatureDAppel } from '../local/appel-de-l-equipe';
import type { InscriptionDeSonnerie } from '../local/sonnerie-poussee';
import { ProchaineVisite } from '../local/accueil';
import { enTeteDuClient } from '../local/client-installe';
import {
  AccesAccorde,
  Correspondant,
  DecisionDAide,
  Espace,
  FicheRemise,
  MaSante,
  Message,
  MesureEnAttente,
  MonCompte,
  Parametre,
  Profession,
  Profil,
  QuestionnaireAremplir,
  Rappel,
  RapportDeSante,
  ReponseAssistant,
  EtatDesQuestions,
  RedactionDeQuestion,
  SectionDAide,
  UsagerAccessible,
  VersionDeLaPlateforme,
  VueSession,
} from './contrats';
import { EtatDeSession, VeilleDeRevocation, etatDeSession } from '../local/etat-de-session';
import { messageDuRefusDeConnexion } from '../local/refus-de-connexion';
import { suiteDeLEnvoi } from '../local/file-des-mesures';
import { FinaliteDeLUsager, NatureDeDeclaration, explicationDuRefus } from '../local/mes-consentements';
import { FILE_DES_MESURES } from './file-envoi';
import { RACINE_PAR_DEFAUT } from './serveur';
import { PaquetDeTournee, ReponseDeSynchronisation, SaisieDeTerrain } from '../intervenant/contrats';
import { CommandeConstatEnLigne, OccurrenceEnLigne } from '../intervenant/preuves';
import { SessionSurPlace } from '../intervenant/signature-sur-place';
import { DemandeDeRemise, InvitationRemise, VuePortail } from '../intervenant/remise-en-personne';
import { VERSION_DU_LANGAGE } from '../intervenant/langage/expression';
import { PageDeTaches, PortDesTaches, compterLesTaches, lireMesTachesOuvertes } from '../intervenant/taches';
import { PortDeLaJournee } from '../intervenant/journee';
import { DiscussionsDeLEquipe, FilDEchange, PortDesEchanges } from '../intervenant/echanges';
import { PortDesReconciliations, Reconciliation } from '../intervenant/envois';
import { PositionDeTournee } from '../intervenant/trace-de-tournee';
import {
  ActionDeSignature,
  CleDuDocument,
  DocumentATraiter,
  DocumentDeSignature,
  PortDesSignatures,
} from '../intervenant/signatures';
import {
  DemandeDActivation,
  OffreDIdentiteNumerique,
  messageDEchec as messageDEchecDActivation,
  offresDIdentiteNumerique,
} from '../local/activation';

/**
 * Accès à l'API de la plateforme.
 *
 * <p>Une saisie est <strong>toujours</strong> mise en file d'abord, puis l'envoi est tenté. C'est
 * l'inverse du réflexe habituel, et c'est délibéré : sur le territoire de l'Abitibi-Témiscamingue,
 * l'absence de réseau est la situation ordinaire, pas l'exception. L'usager doit voir sa mesure
 * enregistrée immédiatement, sans savoir ni avoir à comprendre si elle est partie.
 */

export interface Configuration {
  readonly racineApi: string;
  /**
   * Qui je suis.
   *
   * <p>Distinct de l'usager suivi : un proche aidant consulte l'espace d'une autre personne, et
   * confondre les deux ferait porter ses lectures au nom de l'usager — l'audit du serveur
   * attribuerait alors à la personne suivie des consultations qu'elle n'a pas faites.
   */
  readonly identifiantUtilisateur: string;
  /** L'usager dont on consulte l'espace ; le même que soi lorsqu'on est l'usager. */
  readonly identifiantUsager: string;
  readonly etablissement: string;
  /** Rôles portés par la session ; l'usager est le cas ordinaire, le proche aidant l'autre. */
  readonly roles?: readonly string[];
}

/**
 * Échec de requête qui garde le code du serveur.
 *
 * <p>Un message d'erreur formaté ne se relit pas : l'écran ne pouvait pas distinguer un serveur
 * muet d'un serveur qui refuse. L'assistant annonçait donc une panne — « l'aide automatisée ne
 * répond pas » — là où la vraie cause était un consentement jamais donné, que la personne pouvait
 * accorder elle-même en deux gestes. On lui cachait la seule chose qu'elle pouvait faire.
 */
export class ErreurApi extends Error {
  constructor(message: string, readonly statut: number) {
    super(message);
    this.name = 'ErreurApi';
  }
}

let configuration: Configuration = {
  racineApi: RACINE_PAR_DEFAUT,
  identifiantUtilisateur: '',
  identifiantUsager: '',
  etablissement: '',
};

export function configurer(valeurs: Configuration): void {
  configuration = valeurs;
}


function entetes(): Record<string, string> {
  return { 'Content-Type': 'application/json', ...enTeteDuClient(globalThis.navigator) };
}

/**
 * Options communes à toute requête : le témoin de session voyage, et rien d'autre.
 *
 * <p>L'identité n'est plus portée par des en-têtes. Elle vit dans un témoin <em>HttpOnly</em> posé
 * par le serveur à l'ouverture de session : le code de l'application ne peut donc pas le lire, et
 * un défaut d'affichage ne peut pas le divulguer. Les en-têtes précédents étaient l'inverse — une
 * identité déclarée par le client, que le serveur croyait sur parole, et que le drapeau
 * « entetes-de-developpement » désactive partout ailleurs qu'en développement. L'application ne
 * pouvait donc pas se connecter à un serveur réel.
 *
 * <p>Sur iOS et Android, la pile réseau native tient le bocal à témoins ; sur le web d'Expo, c'est
 * le navigateur. Dans les deux cas, « include » est nécessaire : « same-origin » suffirait au web
 * servi par le même hôte, jamais à une application qui appelle une API distante.
 */
const AVEC_SESSION: RequestInit = { credentials: 'include' };

/** Toute réponse passe par elle : une session révoquée par le serveur se constate à la première requête. */
export const VEILLE_DE_REVOCATION = new VeilleDeRevocation();

async function appeler(adresse: string, options: RequestInit): Promise<Response> {
  return VEILLE_DE_REVOCATION.observer(await fetch(adresse, options));
}

/**
 * Jeton anti-rejeu de la session courante.
 *
 * <p>Conservé en mémoire seulement : il vaut le temps d'une session, et l'écrire sur l'appareil
 * ajouterait un secret à conserver sans rien apporter — il se redemande en une requête.
 */
let jetonAntiRejeu: string | null = null;

function retenirLeJeton(session: VueSession): VueSession {
  jetonAntiRejeu = session.jetonAntiRejeu ?? null;
  return session;
}

/**
 * En-têtes d'une écriture : le jeton anti-rejeu s'y ajoute lorsqu'il y en a un.
 *
 * <p>Sans lui, le serveur refuse toute écriture en 403 — une application qui ne saurait que lire.
 * Le nom de l'en-tête est celui qu'attend Spring Security ; le changer d'un côté sans l'autre
 * produit exactement le même refus, sans message qui l'explique.
 */
function entetesDEcriture(): Record<string, string> {
  return jetonAntiRejeu
    ? { ...entetes(), 'X-XSRF-TOKEN': jetonAntiRejeu }
    : entetes();
}

export async function chargerLEspace(): Promise<Espace> {
  const reponse = await appeler(
    `${configuration.racineApi}/api/espace-usager/${configuration.identifiantUsager}`,
    { ...AVEC_SESSION, headers: entetes() },
  );
  if (!reponse.ok) {
    throw new ErreurApi(`Espace indisponible (${reponse.status})`, reponse.status);
  }
  return (await reponse.json()) as Espace;
}

/**
 * Enregistre une mesure : mise en file locale, puis tentative d'envoi.
 *
 * @returns {@code true} si la mesure est déjà parvenue au serveur, {@code false} si elle attend
 *          en file — dans les deux cas, elle n'est pas perdue
 */
export async function transmettreUneMesure(
  parametre: Parametre,
  valeur: number,
  priseA: Date = new Date(),
): Promise<boolean> {
  const enAttente = await FILE_DES_MESURES.mettreEnAttente(configuration.identifiantUsager, parametre, valeur, priseA);
  return envoyer(enAttente);
}

/** Vide la file : appelée au retour du réseau et au démarrage de l'application. */
export async function viderLaFile(): Promise<number> {
  const file = await FILE_DES_MESURES.lire();
  let transmises = 0;

  for (const mesure of file) {
    if (await envoyer(mesure)) {
      transmises++;
    }
  }
  return transmises;
}

async function envoyer(mesure: MesureEnAttente): Promise<boolean> {
  try {
    const reponse = await appeler(
      // Le dossier de la mesure, non le dossier courant : voir « MesureEnAttente.usager ».
      `${configuration.racineApi}/api/espace-usager/${mesure.usager}/mesures`,
      {
        ...AVEC_SESSION,
        method: 'POST',
        headers: entetesDEcriture(),
        body: JSON.stringify({
          parametre: mesure.parametre,
          valeur: mesure.valeur,
          // L'heure de prise voyage avec la mesure : c'est elle qui gouverne le rapprochement
          // avec l'occurrence attendue, côté serveur.
          priseA: mesure.priseA,
        }),
      },
    );

    return await appliquerLaSuite(mesure, reponse.ok, reponse.status);
  } catch {
    // Réseau absent : la mesure reste en file, elle partira au prochain passage.
    return false;
  }
}

async function appliquerLaSuite(mesure: MesureEnAttente, recue: boolean, statut: number): Promise<boolean> {
  if (recue) {
    await FILE_DES_MESURES.retirer(mesure.identifiantLocal);
    return true;
  }
  const suite = suiteDeLEnvoi(statut);
  if (suite === 'oublier-le-dossier') {
    await FILE_DES_MESURES.oublierLeDossier(mesure.usager);
  } else if (suite === 'compter') {
    await FILE_DES_MESURES.compterUnRefus(mesure.identifiantLocal);
  } else if (suite === 'retirer') {
    await FILE_DES_MESURES.retirer(mesure.identifiantLocal);
  }
  return false;
}


// ------------------------------------------------------------------ Lectures simples

/**
 * Lecture d'une ressource de l'API.
 *
 * <p>Une lecture qui échoue lève : l'écran décide alors s'il conserve ce qu'il affichait — c'est le
 * cas des tâches, où l'usager doit pouvoir continuer à saisir sans réseau — ou s'il annonce
 * l'indisponibilité. Avaler l'erreur ici priverait chaque écran de ce choix.
 */
async function lire<T>(chemin: string): Promise<T> {
  const reponse = await appeler(`${configuration.racineApi}${chemin}`, { ...AVEC_SESSION, headers: entetes() });
  if (!reponse.ok) {
    throw new ErreurApi(`Ressource indisponible (${reponse.status})`, reponse.status);
  }
  return (await reponse.json()) as T;
}

async function ecrire<T>(chemin: string, corps: unknown, methode = 'POST'): Promise<T | null> {
  const reponse = await appeler(`${configuration.racineApi}${chemin}`, {
    ...AVEC_SESSION,
    method: methode,
    headers: entetesDEcriture(),
    body: corps === undefined ? undefined : JSON.stringify(corps),
  });
  if (!reponse.ok) {
    throw new ErreurApi(`Envoi refusé (${reponse.status})`, reponse.status);
  }
  const texte = await reponse.text();
  return texte ? (JSON.parse(texte) as T) : null;
}


/**
 * Onglets que le serveur ouvre à la personne connectée : modules actifs de son établissement, et
 * permission « domicile » de chaque module (US-105, FONC-T06, DYN-09). L'application ne décide
 * d'aucun onglet par le rôle : un rôle personnalisé reçoit exactement les onglets de ses permissions.
 *
 * <p>`null` quand la réponse n'est pas exploitable — réseau absent, serveur plus ancien : on
 * n'escamote alors aucun onglet. Masquer toute l'application faute de réseau priverait l'usager de
 * la saisie hors ligne, qui est justement faite pour ce cas.
 */
export async function chargerLesOngletsOuverts(): Promise<ReadonlySet<string> | null> {
  try {
    const ecrans = await lire<unknown>('/api/navigation?surface=MOBILE');
    if (!Array.isArray(ecrans)) {
      return null;
    }
    return new Set(ecrans.map((ecran: { chemin?: unknown }) => String(ecran.chemin)));
  } catch {
    return null;
  }
}

/**
 * Modules offerts à l'établissement de la personne connectée (FONC-T06).
 *
 * <p>Les onglets ne suffisent pas : l'aide automatisée n'a pas d'onglet — elle vit dans les
 * messages —, et la veille interroge la messagerie et les fiches sans qu'on ouvre leur onglet.
 * Le serveur dit quels modules sont offerts; l'application retire ce qui en relève.
 *
 * <p>`null` quand la réponse n'est pas exploitable — même règle que les onglets : une panne ne
 * retire rien, l'API refuse ce qu'elle doit refuser.
 */
export async function chargerLesModulesOfferts(): Promise<ReadonlySet<string> | null> {
  try {
    const modules = await lire<unknown>('/api/navigation/modules');
    if (!Array.isArray(modules) || !modules.every((cle) => typeof cle === 'string')) {
      return null;
    }
    return new Set(modules as string[]);
  } catch {
    return null;
  }
}

/**
 * Personnes que j'accompagne.
 *
 * <p>Interrogée avant de savoir de quel dossier il s'agit : un proche aidant ne connaît pas
 * l'identifiant technique de la personne qu'il accompagne, et le lui demander rendrait son accès
 * réel mais inutilisable.
 */
export async function mesAcces(): Promise<readonly UsagerAccessible[]> {
  return lire<UsagerAccessible[]>('/api/espace-usager/mes-acces');
}

// ---------------------------------------------------------------------- Questionnaires

export async function chargerLesQuestionnaires(): Promise<readonly QuestionnaireAremplir[]> {
  const espace = await lire<Espace & { questionnaires?: QuestionnaireAremplir[] }>(
    `/api/espace-usager/${configuration.identifiantUsager}`,
  );
  return espace.questionnaires ?? [];
}

export async function repondreAuQuestionnaire(
  code: string,
  reponses: Record<string, string>,
): Promise<void> {
  await ecrire(
    `/api/espace-usager/${configuration.identifiantUsager}/questionnaires/${encodeURIComponent(code)}`,
    { reponses },
  );
}

// -------------------------------------------------------------------------- Assistant

/**
 * Pose une question à l'aide automatisée.
 *
 * <p>Chaque question est indépendante : aucune conversation n'est conservée, ni ici ni sur le
 * serveur. Un fil gardé deviendrait un second dossier, hors du dossier, que personne ne relirait.
 * Ce qui mérite d'être gardé part à l'équipe par la messagerie, où c'est daté, imputé et lu.
 */
export async function poserUneQuestion(question: string): Promise<ReponseAssistant> {
  const reponse = await ecrire<ReponseAssistant>(
    `/api/assistant/usagers/${configuration.identifiantUsager}/questions`,
    { question },
  );
  if (!reponse) {
    throw new Error("L'assistant n'a pas répondu.");
  }
  return reponse;
}

// ---------------------------------------------------------------------------- Session

/**
 * Ouvre une session avec un identifiant et un mot de passe.
 *
 * <p>Le serveur renouvelle l'identifiant de session à l'ouverture et pose un témoin ; rien de
 * secret ne transite ensuite par le code de l'application. Ce que la réponse contient — le nom
 * affiché, l'établissement, les rôles — sert à l'écran, jamais à s'autoriser : c'est le témoin,
 * relu par le serveur à chaque requête, qui décide.
 */
export async function ouvrirUneSession(
  identifiant: string,
  motDePasse: string,
): Promise<VueSession> {
  const reponse = await appeler(`${configuration.racineApi}/api/session`, {
    ...AVEC_SESSION,
    method: 'POST',
    headers: entetes(),
    body: JSON.stringify({ identifiant, motDePasse }),
  });
  if (!reponse.ok) {
    // Un seul message pour tout refus d'identité; l'attente demandée et la panne se disent (refus-de-connexion.ts).
    const detail = reponse.status === 429
      ? ((await reponse.json().catch(() => null)) as { detail?: string } | null)?.detail
      : null;
    throw new Error(messageDuRefusDeConnexion(reponse.status, detail));
  }
  return retenirLeJeton((await reponse.json()) as VueSession);
}

/**
 * Les établissements qui offrent l'identité numérique gouvernementale (US-649), lus sans session. Une panne vaut
 * « aucune offre » : l'activation par mot de passe reste toujours possible.
 */
export async function lireLesOffresDIdentiteNumerique(racine: string): Promise<readonly OffreDIdentiteNumerique[]> {
  try {
    const reponse = await fetch(`${racine}/api/session/identite-numerique`, { ...AVEC_SESSION, headers: entetes() });
    return reponse.ok ? offresDIdentiteNumerique(await reponse.json()) : [];
  } catch {
    return [];
  }
}

/** Le compte ouvert par l'activation : l'identifiant attribué, et le second facteur imposé ou proposé (US-643). */
export interface CompteActive {
  readonly identifiant: string;
  readonly nature: 'USAGER' | 'PROCHE';
  readonly secondFacteur: 'IMPOSE' | 'PROPOSE';
}

/**
 * Active le compte du portail depuis le lien reçu (US-643, ADR-0244), sans session.
 *
 * <p>Toujours vers le serveur configuré (console MDM ou défaut), jamais vers un hôte lu dans le lien : un lien forgé
 * ne doit pas pouvoir recueillir le mot de passe choisi. Un seul message pour tout refus (activation.ts).
 */
export async function activerLeCompte(racine: string, demande: DemandeDActivation): Promise<CompteActive> {
  let reponse: Response;
  try {
    reponse = await fetch(`${racine}/api/activation`, {
      ...AVEC_SESSION, method: 'POST', headers: entetes(), body: JSON.stringify(demande),
    });
  } catch {
    throw new Error(messageDEchecDActivation(0, null));
  }
  if (!reponse.ok) {
    const detail = ((await reponse.json().catch(() => null)) as { detail?: string } | null)?.detail;
    throw new Error(messageDEchecDActivation(reponse.status, detail));
  }
  return (await reponse.json()) as CompteActive;
}

/**
 * Seconde étape : le code temporel, ou un code de secours.
 *
 * <p>Le témoin posé par la première étape porte à lui seul le lien entre les deux appels ; rien
 * n'est retenu ici. Un identifiant conservé sur l'appareil aurait survécu à une fermeture au
 * mauvais moment, et proposé de reprendre une attente que le serveur a oubliée.
 *
 * <p>Le verrouillage se dit, le reste non : « reprenez dans quelques minutes » est la seule
 * information qui évite de s'acharner, et elle ne renseigne pas sur le compte.
 */
export async function acheverAvecLeSecondFacteur(
  code: string,
  codeDeSecours: boolean,
): Promise<VueSession> {
  const reponse = await appeler(`${configuration.racineApi}/api/session/second-facteur`, {
    ...AVEC_SESSION,
    method: 'POST',
    headers: entetesDEcriture(),
    body: JSON.stringify({ code, codeDeSecours }),
  });
  if (!reponse.ok) {
    let detail: string | null = null;
    try {
      detail = ((await reponse.json()) as { detail?: string }).detail ?? null;
    } catch {
      detail = null;
    }
    throw new Error(
      detail && detail.includes('quelques minutes')
        ? detail
        : "Ce code ne correspond pas. Vérifiez l'heure de votre appareil, puis reprenez le code affiché.",
    );
  }
  return retenirLeJeton((await reponse.json()) as VueSession);
}

/**
 * Ce que le serveur dit de la session gardée par l'appareil, interrogé au démarrage : c'est ce qui permet de ne rien
 * conserver d'exploitable. Sans réseau, on ne conclut pas à son absence : l'état est inconnu, et l'application s'ouvre
 * hors ligne sur ce que l'appareil garde encore.
 */
export async function etatDeLaSessionCourante(): Promise<EtatDeSession> {
  try {
    const reponse = await appeler(`${configuration.racineApi}/api/session`, {
      ...AVEC_SESSION,
      headers: entetes(),
    });
    if (reponse.ok) {
      retenirLeJeton((await reponse.json()) as VueSession);
    }
    return etatDeSession(reponse);
  } catch {
    return etatDeSession(null);
  }
}

export async function fermerLaSessionServeur(): Promise<void> {
  try {
    await appeler(`${configuration.racineApi}/api/session`, {
      ...AVEC_SESSION,
      method: 'DELETE',
      headers: entetesDEcriture(),
    });
  } catch {
    // Le serveur inaccessible ne doit pas empêcher de se déconnecter de l'appareil : la session
    // locale part quand même, et celle du serveur expirera d'elle-même.
  }
}

/**
 * Les questions de récupération de son compte : y en a-t-il, et combien ?
 *
 * <p>Ni les énoncés, ni les réponses ne redescendent ici. Les réponses sont empreintes en base et
 * ne sont jamais rendues ; les énoncés ne servent qu'à l'administration, au téléphone, lorsqu'elle
 * vérifie une identité. Un écran qui les afficherait les montrerait à qui emprunte le téléphone.
 */
export async function chargerMesQuestionsDeRecuperation(): Promise<EtatDesQuestions> {
  const reponse = await appeler(`${configuration.racineApi}/api/questions-de-recuperation`, {
    ...AVEC_SESSION,
    headers: entetes(),
  });
  if (!reponse.ok) {
    throw new Error('Les questions de récupération ne sont pas disponibles.');
  }
  return (await reponse.json()) as EtatDesQuestions;
}

/**
 * Rédige ses questions de récupération.
 *
 * <p>Les siennes, et seulement les siennes : le serveur prend le compte dans la session, jamais
 * dans la demande. Répondre juste ne déverrouillera rien — cela gagera une demande que
 * l'administration achèvera —, et l'écran le dit avant la saisie plutôt qu'après.
 */
export async function definirMesQuestionsDeRecuperation(
  questions: readonly RedactionDeQuestion[],
): Promise<void> {
  const reponse = await appeler(`${configuration.racineApi}/api/questions-de-recuperation`, {
    ...AVEC_SESSION,
    method: 'PUT',
    headers: entetesDEcriture(),
    body: JSON.stringify({ questions }),
  });
  if (!reponse.ok) {
    let detail: string | null = null;
    try {
      detail = ((await reponse.json()) as { detail?: string }).detail ?? null;
    } catch {
      detail = null;
    }
    // Le serveur porte les règles — trois questions au moins, une réponse d'au moins trois
    // caractères, pas deux fois la même question — et les dit en français. Les redire ici les
    // ferait diverger le jour où l'une changerait.
    throw new Error(detail ?? "Vos questions n'ont pas été enregistrées.");
  }
}

/**
 * Change son propre mot de passe.
 *
 * <p>L'ancien en est la preuve : c'est un acte de la personne, non une administration. Un compte
 * ouvert par l'établissement porte un mot de passe provisoire, et le changer est la première chose
 * que l'application demande.
 */
export async function changerMonMotDePasse(ancien: string, nouveau: string): Promise<void> {
  const reponse = await appeler(`${configuration.racineApi}/api/session/mot-de-passe`, {
    ...AVEC_SESSION,
    method: 'POST',
    headers: entetesDEcriture(),
    body: JSON.stringify({ ancien, nouveau }),
  });
  if (!reponse.ok) {
    throw new Error("Le mot de passe n'a pas été changé.");
  }
}

// ---------------------------------------------------------------------------- Profil

export async function chargerLesProfessions(): Promise<readonly Profession[]> {
  return lire<Profession[]>('/api/referentiels/profession');
}

/**
 * Décrit qui l'on est : le nom que l'équipe verra, et le métier lorsqu'il y en a un.
 *
 * <p>Le profil n'est <strong>jamais</strong> une source d'autorisation — il se modifie soi-même, et
 * une donnée qu'on se donne ne peut pas décider de ses droits. Il rend seulement reconnaissable une
 * personne déjà autorisée : un usager âgé qui voit « inf.tremblay » ne sait pas qui l'appelle.
 */
export async function decrireMonProfil(
  nomAffichage: string,
  profession: string,
  precision?: string,
): Promise<void> {
  await ecrire('/api/profils/moi', { nomAffichage, profession, precision: precision ?? null }, 'PUT');
}

/**
 * Dépose une photo de profil.
 *
 * <p>Le fichier part tel quel ; c'est le serveur qui le décode, le redimensionne et le
 * <strong>ré-encode</strong>. Ce ré-encodage n'est pas une commodité : il efface les métadonnées de
 * prise de vue, dont les coordonnées GPS — c'est-à-dire, pour une photo prise au domicile,
 * l'adresse de la personne. La publier à son entourage soignant serait divulguer où elle habite
 * sans qu'elle l'ait jamais décidé.
 *
 * <p>Pas de {@code Content-Type} posé à la main : la limite du multipart est engendrée par la pile
 * réseau, et l'écrire soi-même produit un corps que le serveur ne sait pas découper.
 */
export async function deposerMaPhoto(uri: string, nomDuFichier: string, type: string): Promise<void> {
  const corps = new FormData();
  // Le triplet attendu par React Native pour un fichier local ; un Blob ne fonctionne pas en natif.
  corps.append('fichier', { uri, name: nomDuFichier, type } as unknown as Blob);

  const enTetes = entetesDEcriture();
  delete enTetes['Content-Type'];

  const reponse = await appeler(`${configuration.racineApi}/api/profils/moi/photo`, {
    ...AVEC_SESSION,
    method: 'POST',
    headers: enTetes,
    body: corps,
  });
  if (!reponse.ok) {
    throw new Error("La photo n'a pas été enregistrée.");
  }
}

export async function retirerMaPhoto(): Promise<void> {
  await ecrire('/api/profils/moi/photo', undefined, 'DELETE');
}

/**
 * Adresse de la photo d'une personne, à donner à une balise d'image.
 *
 * <p>La pile réseau native porte le témoin de session : l'image se charge donc authentifiée, sans
 * que le code ait à lire quoi que ce soit. Le compteur de version force le rechargement après un
 * dépôt ou un retrait — sans lui, l'ancienne photo resterait affichée et la personne croirait que
 * son geste n'a rien fait.
 */
export function adresseDeLaPhoto(identifiant: string, version: number): string {
  return `${configuration.racineApi}/api/profils/${encodeURIComponent(identifiant)}/photo?v=${version}`;
}

// ------------------------------------------------------------------- Qui je peux joindre

export async function chargerLesCorrespondants(): Promise<readonly Correspondant[]> {
  return lire<Correspondant[]>(
    `/api/appels/usagers/${configuration.identifiantUsager}/correspondants`,
  );
}

// ----------------------------------------------------------------------------- Rappels

/**
 * Rappels en cours pour l'usagère.
 *
 * <p>Le serveur décide lesquels sont pertinents à cet instant : il connaît l'horaire de
 * l'établissement — heures de service, avance, délai de grâce — que le téléphone ignore. Filtrer
 * ici referait ce calcul avec des données plus pauvres, et enverrait un rappel à trois heures du
 * matin le jour où les deux implantations divergeraient.
 */
export async function chargerLesRappels(): Promise<readonly Rappel[]> {
  return lire<Rappel[]>(
    `/api/communication/usagers/${configuration.identifiantUsager}/rappels`,
  );
}

// -------------------------------------------------------------------------- Messagerie

export async function chargerLesMessages(): Promise<readonly Message[]> {
  const page = await lire<{ elements: Message[] }>(
    `/api/communication/usagers/${configuration.identifiantUsager}/messages?page=0&taille=50`,
  );
  return page.elements;
}

export async function envoyerUnMessage(contenu: string): Promise<void> {
  await ecrire(
    `/api/communication/usagers/${configuration.identifiantUsager}/messages`,
    { contenu },
  );
}

export async function marquerLu(identifiantMessage: string): Promise<void> {
  await ecrire(
    `/api/communication/messages/${encodeURIComponent(identifiantMessage)}/lecture`,
    undefined,
  );
}

// --------------------------------------------------------------------- Contenu éducatif

export async function chargerLesFiches(): Promise<readonly FicheRemise[]> {
  return lire<FicheRemise[]>(
    `/api/education/usagers/${configuration.identifiantUsager}/remises`,
  );
}

export async function marquerLaFicheLue(identifiantRemise: string): Promise<void> {
  await ecrire(
    `/api/education/remises/${encodeURIComponent(identifiantRemise)}/lecture`,
    undefined,
  );
}

// ----------------------------------------------------------------------------- Ma santé

/**
 * Le dossier de santé, en lecture seule.
 *
 * <p>Aucune fonction d'écriture n'existe dans ce fichier pour ce volet, et ce n'est pas un oubli :
 * le téléphone d'une personne suivie n'est pas le lieu où l'on consigne un diagnostic. Le serveur
 * n'expose d'ailleurs aucune adresse d'écriture ici.
 */
/** Les prochaines visites de la personne (US-594, M11) : minimisées au serveur, ni adresse ni nom d'intervenante. */
export async function chargerMesProchainesVisites(): Promise<readonly ProchaineVisite[]> {
  return lire<ProchaineVisite[]>(`/api/espace-usager/${configuration.identifiantUsager}/prochaines-visites`);
}

export async function chargerMaSante(): Promise<MaSante> {
  return lire<MaSante>(`/api/espace-usager/${configuration.identifiantUsager}/sante`);
}

/**
 * Rapports de santé déjà relus par l'équipe de soins.
 *
 * <p>Un rapport non relu n'apparaît jamais : présenter à quelqu'un, sur son téléphone, une lecture
 * automatique évoquant une décompensation avant qu'aucun soignant ne l'ait vue, c'est lui laisser
 * une nuit d'inquiétude devant une phrase que personne ne peut lui expliquer.
 */
export async function chargerMesRapports(): Promise<readonly RapportDeSante[]> {
  return lire<RapportDeSante[]>(
    `/api/espace-usager/${configuration.identifiantUsager}/rapport-de-sante`,
  );
}

/** Demande un rapport après avoir répondu à un questionnaire. */
export async function demanderMonRapport(): Promise<{ readonly message: string }> {
  const accuse = await ecrire<{ message: string }>(
    `/api/espace-usager/${configuration.identifiantUsager}/rapport-de-sante`,
    undefined,
  );
  return accuse ?? { message: 'Votre demande a été transmise à votre équipe de soins.' };
}

export async function chargerMonConsentementDAide(): Promise<DecisionDAide> {
  return lire<DecisionDAide>(
    `/api/espace-usager/${configuration.identifiantUsager}/consentement-aide`,
  );
}

/**
 * Consigne la décision de la personne.
 *
 * <p>Deux consentements distincts, et le second ne vaut rien sans le premier : accepter qu'une
 * machine relise son dossier n'est pas accepter que ses données quittent l'établissement. Le
 * serveur refuse la combinaison contradictoire ; l'écran ne doit pas laisser la composer.
 */
export async function deciderDeLAide(
  accorde: boolean,
  autoriseLeRedacteurDistant: boolean,
  note?: string,
): Promise<DecisionDAide> {
  const decision = await ecrire<DecisionDAide>(
    `/api/espace-usager/${configuration.identifiantUsager}/consentement-aide`,
    {
      accorde,
      autoriseLeRedacteurDistant: accorde && autoriseLeRedacteurDistant,
      note: note?.trim() || null,
    },
  );
  if (!decision) {
    throw new Error("La décision n'a pas pu être enregistrée.");
  }
  return decision;
}

// --------------------------------------------------------------------- Mes consentements

/**
 * Les finalités et la position de l'usager (Devis 16.18) : la même adresse que l'espace web (US-472), réservée par le
 * serveur à l'usager lui-même (403 pour toute autre personne).
 */
export async function chargerMesConsentements(): Promise<readonly FinaliteDeLUsager[]> {
  return lire<FinaliteDeLUsager[]>(`/api/registre-usagers/${configuration.identifiantUsager}/mes-consentements`);
}

/**
 * Consigne un accord, un refus ou un retrait de l'usager. En ligne seulement, et sans file : un consentement se
 * déclare au moment où on le donne, non au retour du réseau. Le refus du serveur garde son explication.
 */
export async function declarerMonConsentement(finalite: string, nature: NatureDeDeclaration): Promise<void> {
  const reponse = await appeler(
    `${configuration.racineApi}/api/registre-usagers/${configuration.identifiantUsager}/mes-consentements`,
    { ...AVEC_SESSION, method: 'POST', headers: entetesDEcriture(), body: JSON.stringify({ finalite, nature }) },
  );
  if (!reponse.ok) {
    throw new ErreurApi(await explicationDuRefus(reponse), reponse.status);
  }
}

// ------------------------------------------------------------------------- Mode d'emploi

/** Le mode d'emploi de la personne connectée (FONC-S10), le même que celui de l'interface web. */
export async function chargerLeModeDEmploi(): Promise<SectionDAide[]> {
  return lire<SectionDAide[]>('/api/aide');
}

// ------------------------------------------------------------------------- Mon compte

export async function chargerMonCompte(): Promise<MonCompte> {
  return lire<MonCompte>('/api/mon-compte');
}

/** FONC-S12 — version en service; les notes de livraison se lisent sur l'écran « Nouveautés » du web. */
export async function chargerLaVersion(): Promise<VersionDeLaPlateforme> {
  return (await lire<{ readonly version: VersionDeLaPlateforme }>('/api/nouveautes')).version;
}

export async function chargerMonProfil(): Promise<Profil> {
  return lire<Profil>('/api/profils/moi');
}

/**
 * Retire un accès accordé à un tiers.
 *
 * <p>Le motif voyage dans le corps, et la méthode est « POST » : un corps sur « DELETE » se perd
 * chez certains mandataires, et le motif avec lui.
 */
export async function retirerUnAcces(acces: AccesAccorde, motif: string): Promise<void> {
  await ecrire(
    `/api/suivis/consentements/${encodeURIComponent(acces.identifiant)}/revocation`,
    { motif: motif.trim() || "Retiré par l'usager" },
  );
}

/** Appels ouverts que l'usager peut rejoindre : c'est ce qui fait « sonner » son téléphone. */
export async function appelsOuverts(): Promise<readonly AppelOuvert[]> {
  return lire<AppelOuvert[]>(`/api/appels/usagers/${configuration.identifiantUsager}/ouverts`);
}

export interface AppelOuvert {
  readonly identifiant: string;
  readonly libelleNature: string;
  readonly avecVideo: boolean;
  readonly participants: readonly string[];
}

/** Le relais média qu'annonce le serveur avec le jeton (ADR-0048), aux noms des champs du client. */
export interface RelaisMedia {
  readonly adresses: readonly string[];
  readonly utilisateur: string;
  readonly motDePasse: string;
}

/** L'entrée dans un appel : le jeton de cinq minutes, l'adresse du serveur média et les relais. */
export interface AccesAUnAppel {
  readonly appel: AppelOuvert;
  readonly jeton: string;
  readonly adresseServeur: string;
  readonly peutPublier: boolean;
  readonly relais?: readonly RelaisMedia[];
}

/** Les natures d'appel de l'établissement : l'usager n'ouvre que celles que l'attribut lui ouvre. */
export async function naturesDAppel(): Promise<readonly NatureDAppel[]> {
  return lire<NatureDAppel[]>('/api/referentiels/nature-d-appel');
}

/** « Appeler mon équipe » (US-633) : l'appel s'ouvre au dossier, et l'équipe est avisée où qu'elle soit. */
export async function appelerMonEquipe(nature: string): Promise<AccesAUnAppel> {
  const acces = await ecrire<AccesAUnAppel>('/api/appels',
    { usager: configuration.identifiantUsager, nature, avecVideo: false });
  if (!acces) {
    throw new ErreurApi('Appel refusé', 502);
  }
  return acces;
}

/** Répondre : le serveur ajoute l'usager aux participants, et l'infirmière voit l'appel passer « en cours ». */
export async function entrerDansLAppel(identifiantAppel: string): Promise<AccesAUnAppel> {
  const acces = await ecrire<AccesAUnAppel>(`/api/appels/${encodeURIComponent(identifiantAppel)}/entree`, undefined);
  if (!acces) {
    throw new ErreurApi('Entrée refusée', 502);
  }
  return acces;
}

/** Refuser (US-633) : l'appel se clôt « Refusé », et l'infirmière l'apprend au lieu d'attendre seule. */
export async function refuserLAppel(identifiantAppel: string): Promise<void> {
  await ecrire(`/api/appels/${encodeURIComponent(identifiantAppel)}/refus`, undefined);
}

/** Raccrocher : l'appel à deux se termine pour les deux. */
export async function terminerLAppel(identifiantAppel: string): Promise<void> {
  await ecrire(`/api/appels/${encodeURIComponent(identifiantAppel)}/fin`, undefined);
}

/**
 * Paquet de tournée de l'intervenant connecté (lot F, ADR-0050) : ses visites et, pour chaque usager
 * visité, ce que la visite exige de savoir. Rangé chiffré par le coffre, effacé à son échéance. L'appareil annonce la
 * version du langage d'expressions qu'il évalue (ADR-0140) : un formulaire qui en exige une plus récente arrive nommé,
 * sans se remplir hors ligne.
 */
export async function chargerLaTournee(): Promise<PaquetDeTournee> {
  return lire<PaquetDeTournee>(`/api/terrain/tournee?langage=${VERSION_DU_LANGAGE}`);
}

/**
 * Envoie un lot de saisies faites hors ligne (au plus cent). L'erreur garde le code du serveur : le
 * synchroniseur distingue ainsi un réseau absent, qui ne lève qu'une erreur de « fetch », d'un refus.
 */
export async function synchroniserLesSaisies(
  saisies: readonly SaisieDeTerrain[],
): Promise<ReponseDeSynchronisation> {
  const reponse = await ecrire<ReponseDeSynchronisation>('/api/terrain/synchronisations', { saisies });
  if (!reponse) {
    throw new ErreurApi('Réponse de synchronisation vide', 502);
  }
  return reponse;
}

/**
 * Envoie les positions relevées pendant la tournée (critère 6.6, ADR-0207), si l'établissement en recueille le tracé.
 * Un refus (422 : recueil éteint) garde son code : l'appareil efface alors ce qu'il gardait.
 */
export async function envoyerLesPositionsDeLaTournee(positions: readonly PositionDeTournee[]): Promise<void> {
  await ecrire<unknown>('/api/terrain/positions', { positions });
}

/**
 * Inscrit le jeton Expo de l'appareil de l'intervenant connecté (critère 6.5, ADR-0095), pour qu'un changement à sa
 * tournée lui soit poussé. Réinscrire le même jeton ne crée rien de plus.
 */
export async function enregistrerMonAppareil(jeton: string, plateforme: 'IOS' | 'ANDROID'): Promise<void> {
  await ecrire('/api/notifications/appareils', { jeton, plateforme }, 'PUT');
}

/**
 * L'occurrence d'une visite et les mécanismes de confirmation que le serveur offre à la personne (critère 7.6,
 * ADR-0103) : la signature de l'usager et la géolocalisation n'y figurent que si l'établissement les a activées.
 */
export async function consulterLOccurrence(occurrence: string): Promise<OccurrenceEnLigne> {
  return lire<OccurrenceEnLigne>(`/api/services-rendus/occurrences/${encodeURIComponent(occurrence)}`);
}

/**
 * Confirme le service d'une visite en ligne, avec la preuve du mécanisme (ADR-0103). Le refus du serveur garde son
 * explication (« detail » du problème) : l'intervenant doit savoir quoi corriger, devant l'usager.
 */
export async function confirmerLOccurrence(
  occurrence: string,
  commande: CommandeConstatEnLigne,
): Promise<OccurrenceEnLigne> {
  const reponse = await appeler(
    `${configuration.racineApi}/api/services-rendus/occurrences/${encodeURIComponent(occurrence)}`,
    { ...AVEC_SESSION, method: 'POST', headers: entetesDEcriture(), body: JSON.stringify(commande) },
  );
  if (!reponse.ok) {
    let detail = '';
    try {
      detail = String(((await reponse.json()) as { detail?: unknown }).detail ?? '');
    } catch {
      detail = '';
    }
    throw new ErreurApi(detail || `Confirmation refusée (${reponse.status})`, reponse.status);
  }
  return (await reponse.json()) as OccurrenceEnLigne;
}

/**
 * Ouvre la signature de l'usager sur place dans une session intégrée du fournisseur (critère 7.6, ADR-0209,
 * ADR-0262) : le corps est la confirmation telle qu'elle sera envoyée, dont le serveur fait l'empreinte. Le refus
 * garde son explication (fournisseur indisponible, offre retirée).
 */
export async function ouvrirLaSignatureSurPlace(occurrence: string, commande: CommandeConstatEnLigne)
  : Promise<SessionSurPlace> {
  const reponse = await appeler(cheminDeLaSignatureSurPlace(occurrence),
    { ...AVEC_SESSION, method: 'POST', headers: entetesDEcriture(), body: JSON.stringify(commande) });
  if (!reponse.ok) {
    throw new ErreurApi(await detailDuRefus(reponse, 'Signature sur place refusée'), reponse.status);
  }
  return (await reponse.json()) as SessionSurPlace;
}

/** Annule chez le fournisseur une enveloppe abandonnée sans signature (ADR-0209). */
export async function annulerLaSignatureSurPlace(occurrence: string, enveloppe: string,
  commande: CommandeConstatEnLigne): Promise<void> {
  const reponse = await appeler(`${cheminDeLaSignatureSurPlace(occurrence)}/${encodeURIComponent(enveloppe)}/annulation`,
    { ...AVEC_SESSION, method: 'POST', headers: entetesDEcriture(), body: JSON.stringify(commande) });
  if (!reponse.ok) {
    throw new ErreurApi(await detailDuRefus(reponse, 'Annulation refusée'), reponse.status);
  }
}

/**
 * Le portail de l'usager vu du personnel (US-642, US-644) : son état, puis l'invitation remise en personne par
 * l'intervenante. Les mêmes points d'entrée que l'écran web; le code et le lien ne sortent qu'une fois, dans la
 * réponse de l'émission, et ne sont écrits nulle part sur l'appareil.
 */
export async function lireLePortailDeLUsager(usager: string): Promise<VuePortail> {
  const reponse = await appeler(cheminDuPortail(usager), { ...AVEC_SESSION, headers: entetes() });
  if (!reponse.ok) {
    throw new ErreurApi(await detailDuRefus(reponse, 'Portail de l’usager illisible'), reponse.status);
  }
  return (await reponse.json()) as VuePortail;
}

/** Émet l'invitation de l'usager, lien et code remis en personne (US-644). */
export function inviterAuPortail(usager: string, demande: DemandeDeRemise): Promise<InvitationRemise> {
  return emettreLInvitation(`${cheminDuPortail(usager)}/invitations`, { nature: 'USAGER', ...demande });
}

/** Réémet l'invitation de l'usager (US-645) : la précédente est révoquée une fois la nouvelle remise. */
export function reemettreLInvitation(usager: string, demande: DemandeDeRemise): Promise<InvitationRemise> {
  return emettreLInvitation(`${cheminDuPortail(usager)}/invitations/reemission`, demande);
}

async function emettreLInvitation(adresse: string, corps: object): Promise<InvitationRemise> {
  const reponse = await appeler(adresse,
    { ...AVEC_SESSION, method: 'POST', headers: entetesDEcriture(), body: JSON.stringify(corps) });
  if (!reponse.ok) {
    throw new ErreurApi(await detailDuRefus(reponse, 'Invitation refusée'), reponse.status);
  }
  return (await reponse.json()) as InvitationRemise;
}

function cheminDuPortail(usager: string): string {
  return `${configuration.racineApi}/api/registre-usagers/${encodeURIComponent(usager)}/portail`;
}

/** La racine de la plateforme jointe : le lien d'activation se complète sur son origine. */
export function racineDeLaPlateforme(): string {
  return configuration.racineApi;
}

function cheminDeLaSignatureSurPlace(occurrence: string): string {
  return `${configuration.racineApi}/api/services-rendus/occurrences/${encodeURIComponent(occurrence)}/signature-sur-place`;
}

/** L'explication du refus (« detail » du problème RFC 9457), ou le libellé donné suivi du code. */
async function detailDuRefus(reponse: Response, libelle: string): Promise<string> {
  try {
    const detail = String(((await reponse.json()) as { detail?: unknown }).detail ?? '');
    return detail || `${libelle} (${reponse.status})`;
  } catch {
    return `${libelle} (${reponse.status})`;
  }
}

/**
 * Écriture dont le refus garde l'explication du serveur (« detail » du problème RFC 9457) : une transition de tâche
 * refusée doit dire pourquoi, sur place, et la saisie reste à l'écran pour être corrigée.
 */
async function ecrireEnExpliquant(chemin: string, corps: unknown): Promise<void> {
  const reponse = await appeler(`${configuration.racineApi}${chemin}`, {
    ...AVEC_SESSION,
    method: 'POST',
    headers: entetesDEcriture(),
    body: JSON.stringify(corps),
  });
  if (!reponse.ok) {
    let detail = '';
    try {
      detail = String(((await reponse.json()) as { detail?: unknown }).detail ?? '');
    } catch {
      detail = '';
    }
    throw new ErreurApi(detail || `Envoi refusé (${reponse.status})`, reponse.status);
  }
}

/** Taille d'une page de la file : celle que le téléphone montre sans pagination. */
const TACHES_PAR_PAGE = 50;

/**
 * Les tâches de l'intervenante (US-589, ADR-0193; Devis 5.6, 5.7), par les adresses que l'écran web emploie déjà :
 * sa file par état, les compteurs, les transitions du cycle de vie et l'ouverture d'une tâche ponctuelle.
 */
export const TACHES_EN_LIGNE: PortDesTaches = {
  mesTaches: (moi, etat) => lire<PageDeTaches>(
    `/api/taches?assigneA=${encodeURIComponent(moi)}&etat=${encodeURIComponent(etat)}&taille=${TACHES_PAR_PAGE}`),
  transiter: (identifiant, code, corps) => ecrireEnExpliquant(
    `/api/taches/${encodeURIComponent(identifiant)}/transitions/${encodeURIComponent(code)}`, corps),
  ouvrir: (corps) => ecrireEnExpliquant('/api/taches', corps),
  consulter: (identifiant) => ecrireEnExpliquant(`/api/taches/${encodeURIComponent(identifiant)}/consultation`, {}),
};

/**
 * Les compteurs de la journée de l'intervenante (US-590, ADR-0193) : tâches, documents à signer, messages non lus, par
 * les adresses que l'écran web emploie déjà. Chacun se lit pour soi.
 */
export const JOURNEE_EN_LIGNE: PortDeLaJournee = {
  compteursDesTaches: async (moi) => compterLesTaches(await lireMesTachesOuvertes(TACHES_EN_LIGNE, moi)),
  documentsATraiter: () => lire<readonly unknown[]>('/api/signatures/a-traiter'),
  echanges: () => ECHANGES_EN_LIGNE.discussions(),
};

const SUITE_DE_L_ACTION: Readonly<Record<ActionDeSignature, string>> = {
  SIGNER: 'signature',
  COSIGNER: 'cosignature',
  APPROUVER: 'approbation',
};

function adresseDuDocument(cle: CleDuDocument): string {
  return `/api/signatures/usagers/${encodeURIComponent(cle.usager)}/documents/${encodeURIComponent(cle.type)}/`
    + encodeURIComponent(cle.document);
}

/**
 * La signature des documents cliniques par l'intervenante (US-591, ADR-0193, ADR-0041), par les adresses que l'écran
 * web emploie déjà. La réauthentification précède chaque acte : le serveur consomme la preuve à l'acte.
 */
export const SIGNATURES_EN_LIGNE: PortDesSignatures = {
  aTraiter: () => lire<readonly DocumentATraiter[]>('/api/signatures/a-traiter'),
  document: (cle) => lire<DocumentDeSignature>(adresseDuDocument(cle)),
  reauthentifier: (preuve) => ecrireEnExpliquant('/api/session/reauthentification', preuve),
  agir: (cle, action) => ecrireEnExpliquant(`${adresseDuDocument(cle)}/${SUITE_DE_L_ACTION[action]}`, {}),
  refuser: (cle, etape, motif) => ecrireEnExpliquant(`${adresseDuDocument(cle)}/refus`, { etape, motif }),
};

const adresseDuFil = (fil: string) => `/api/echanges/fils/${encodeURIComponent(fil)}`;

/**
 * Les messages de l'équipe (US-592, ADR-0193, ADR-0182), par les adresses que l'écran web emploie déjà : les fils de
 * la personne, un fil, sa lecture et la réponse.
 */
export const ECHANGES_EN_LIGNE: PortDesEchanges = {
  discussions: () => lire<DiscussionsDeLEquipe>('/api/echanges'),
  fil: (fil) => lire<FilDEchange>(adresseDuFil(fil)),
  marquerLu: (fil) => ecrireEnExpliquant(`${adresseDuFil(fil)}/lecture`, {}),
  envoyer: (fil, texte) => ecrireEnExpliquant(`${adresseDuFil(fil)}/messages`, { texte }),
};

const adresseDeLaReconciliation = (tache: string) => `/api/terrain/reconciliations/${encodeURIComponent(tache)}`;

/**
 * La réconciliation d'une saisie en conflit (US-593, M10, ADR-0084), par les adresses que l'écran web emploie déjà :
 * lire les deux versions, garder la sienne sous la version lue, ou l'écarter avec un motif.
 */
export const RECONCILIATIONS_EN_LIGNE: PortDesReconciliations = {
  consulter: (tache) => lire<Reconciliation>(adresseDeLaReconciliation(tache)),
  appliquer: (tache, versionLue) => ecrireEnExpliquant(`${adresseDeLaReconciliation(tache)}/application`, { versionLue }),
  ecarter: (tache, motif) => ecrireEnExpliquant(`${adresseDeLaReconciliation(tache)}/ecart`, { motif }),
};

// ---------------------------------------------------------------------- Sonnerie des appels (US-634)

/**
 * Inscrit le téléphone pour qu'un appel de l'équipe le fasse sonner application fermée (US-634, ADR-0251) : le jeton
 * PushKit (iOS) ou FCM (Android), pour la personne suivie. La poussée qui en découle ne porte rien de clinique.
 */
export async function inscrireLAppareilDeSonnerie(inscription: InscriptionDeSonnerie): Promise<void> {
  await ecrire('/api/appels/appareils-de-sonnerie', inscription, 'PUT');
}

/** À la déconnexion : le téléphone ne sonne plus pour la personne précédente. */
export async function retirerLAppareilDeSonnerie(jeton: string): Promise<void> {
  await ecrire('/api/appels/appareils-de-sonnerie/retrait', { jeton });
}

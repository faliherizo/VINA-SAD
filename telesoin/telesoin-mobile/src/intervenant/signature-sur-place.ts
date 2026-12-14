import { ContenuDeConfirmation } from './contrats';
import {
  CommandeConstatEnLigne,
  ConfirmationsEnLigne,
  MecanismeMobile,
  SaisieDeLaPreuve,
  commandeEnLigne,
  confirmerEnLigne,
} from './preuves';

/**
 * La signature de l'usager, ou de son représentant légal, sur place dans une session intégrée de VinaSign, depuis
 * l'application de l'intervenant (critère 7.6, ADR-0209, ADR-0262) : le même contrat que l'écran web. Le serveur ouvre
 * la session — seuls l'empreinte du récapitulatif, le nom déclaré et, pour un représentant, celui de l'usager partent
 * chez VinaSign —, l'application l'affiche dans une vue web intégrée restreinte à l'origine de VinaSign, puis la
 * confirmation nomme l'enveloppe, que le serveur relit chez VinaSign avant de rien consigner.
 *
 * <p>Sans React Native : le serveur est un port, ce qui rend ces règles vérifiables par les essais Node. Aucun avis de
 * VinaSign n'est cru sur parole; un avis manqué n'empêche rien, puisque la relecture par le serveur fait foi.
 */

/** Avis émis par l'interface du signataire de VinaSign (VS-055). */
export type AvisVinaSign = 'ready' | 'signed' | 'declined' | 'error' | 'closed';

const AVIS: readonly AvisVinaSign[] = ['ready', 'signed', 'declined', 'error', 'closed'];

/** Le fournisseur retenu par l'établissement pour signer sur place, et l'origine de son interface intégrée. */
export interface OffreDeSignatureSurPlace {
  readonly fournisseur: string;
  readonly origine: string;
}

/** La session du fournisseur : l'enveloppe, l'adresse éphémère (cinq minutes, usage unique), l'origine, l'échéance. */
export interface SessionSurPlace {
  readonly enveloppe: string;
  readonly adresse: string;
  readonly origine: string;
  readonly expireLe: string;
}

/** Port du serveur pour la session sur place (`POST …/signature-sur-place`, `POST …/{enveloppe}/annulation`). */
export interface SignaturesSurPlaceEnLigne {
  ouvrir(occurrence: string, commande: CommandeConstatEnLigne): Promise<SessionSurPlace>;
  annuler(occurrence: string, enveloppe: string, commande: CommandeConstatEnLigne): Promise<void>;
}

/** L'adresse de session n'est pas celle d'une session intégrée sur l'origine attendue : elle n'est pas affichée. */
export class AdresseDeSessionRefusee extends Error {
  constructor() {
    super('Adresse de session hors de l’origine de VinaSign configurée.');
    this.name = 'AdresseDeSessionRefusee';
  }
}

export const libellesDeLaSignatureSurPlace = {
  moyen: 'Signer sur place dans une session VinaSign',
  avis: 'À « Confirmer maintenant », la session de VinaSign s’ouvre sur cet appareil : la personne y signe le '
    + 'récapitulatif ci-dessus. VinaSign reçoit le nom de qui signe et l’empreinte du récapitulatif, jamais son texte.',
  auNomDe: (usager: string) => `Le représentant légal signe au nom de l’usager, ${usager}.`,
  titre: 'Signature sur place avec VinaSign',
  consigne: (signataire: string) =>
    `Remettez l’appareil à ${signataire}. La personne signe dans la session de VinaSign ci-dessous.`,
  vue: 'Signature sur place dans VinaSign',
  ouverture: 'Ouverture de la session de VinaSign…',
  signee: 'Signature reçue de VinaSign : confirmation du service en cours.',
  refusee: 'La personne a refusé de signer : rien n’est confirmé. Fermez la session.',
  erreur: 'La signature dans VinaSign n’a pas abouti : rien n’est confirmé. Fermez la session et réessayez, ou '
    + 'faites tracer la signature.',
  adresseRefusee: 'La session de signature ne vient pas de l’adresse de VinaSign configurée : elle n’est pas affichée.',
  abandonnee: 'Signature sur place abandonnée : rien n’est confirmé.',
  terminer: 'La personne a signé : confirmer',
  fermer: 'Fermer sans signer',
  horsLigne: 'La signature sur place exige le réseau : faites tracer la signature, ou taper le nom.',
} as const;

const ADRESSE = /^(https?):\/\/([A-Za-z0-9.-]+)(:\d{1,5})?(\/[^?#]*)?([?#].*)?$/;
const CHEMIN_DE_SESSION = /^\/integre\/[A-Za-z0-9_-]+$/;
/**
 * Hôtes du poste du développeur, seuls admis en http : la boucle locale, et l'alias de l'hôte vu de l'émulateur
 * Android (10.0.2.2), par lequel l'émulateur joint la doublure sans redirection (ADR-0132).
 */
const HOTES_DU_POSTE: readonly string[] = ['localhost', '127.0.0.1', '10.0.2.2'];

interface AdresseLue {
  readonly origine: string;
  readonly chemin: string;
  readonly http: boolean;
  readonly hote: string;
}

/** L'adresse découpée sans `URL`, dont React Native n'offre pas tous les accesseurs; `null` si illisible. */
function lire(adresse: string): AdresseLue | null {
  const morceaux = ADRESSE.exec(adresse);
  if (!morceaux) {
    return null;
  }
  const [, protocole, hote, port] = morceaux as unknown as [string, string, string, string | undefined];
  const hoteMinuscule = hote.toLowerCase();
  return { origine: `${protocole}://${hoteMinuscule}${port ?? ''}`, chemin: morceaux[4] ?? '/',
    http: protocole === 'http', hote: hoteMinuscule };
}

/** Vrai si l'adresse est servie depuis l'origine attendue, en https (en http seulement sur le poste du développeur). */
function surLOrigine(lue: AdresseLue | null, origine: string): lue is AdresseLue {
  if (!lue || lue.origine !== origine.toLowerCase()) {
    return false;
  }
  return !lue.http || HOTES_DU_POSTE.includes(lue.hote);
}

/** L'origine de l'adresse, si elle est celle attendue et une session intégrée; sinon, refus typé. */
export function verifierLAdresse(adresse: string, origine: string): string {
  const lue = lire(adresse);
  if (!surLOrigine(lue, origine) || !CHEMIN_DE_SESSION.test(lue.chemin)) {
    throw new AdresseDeSessionRefusee();
  }
  return lue.origine;
}

/**
 * La vue intégrée ne quitte jamais l'origine de VinaSign : toute autre navigation (lien, redirection) est refusée,
 * pour que la personne à qui l'on tend l'appareil ne puisse pas en sortir vers le web.
 */
export function navigationAdmise(adresse: string, origine: string): boolean {
  return surLOrigine(lire(adresse), origine);
}

/**
 * L'avis contenu dans un message de la vue intégrée, au format `{ source: 'vinasign', avis }` — en texte JSON (pont
 * de la vue native) ou en objet (`postMessage` de l'iframe) —; `null` pour tout autre message.
 */
export function avisDuMessage(donnees: unknown): AvisVinaSign | null {
  let lues = donnees;
  if (typeof donnees === 'string') {
    try {
      lues = JSON.parse(donnees);
    } catch {
      return null;
    }
  }
  const message = lues as { source?: unknown; avis?: unknown } | null;
  if (typeof message !== 'object' || message?.source !== 'vinasign') {
    return null;
  }
  return AVIS.find((avis) => avis === message.avis) ?? null;
}

/** L'état de la session après un avis : seul « signé » mène à la confirmation, que le serveur vérifie. */
export type EtatDeLaSession = 'session' | 'signee' | 'refusee' | 'erreur' | 'fermee';

export function etatApresAvis(avis: AvisVinaSign): EtatDeLaSession {
  const etats: Readonly<Record<AvisVinaSign, EtatDeLaSession>> = {
    ready: 'session', signed: 'signee', declined: 'refusee', error: 'erreur', closed: 'fermee',
  };
  return etats[avis];
}

/** Ce qui s'annonce pour un état de la session; `null` tant que la session est ouverte. */
export function annonceDeLEtat(etat: EtatDeLaSession): string | null {
  const annonces: Readonly<Record<EtatDeLaSession, string | null>> = {
    session: null, signee: libellesDeLaSignatureSurPlace.signee, refusee: libellesDeLaSignatureSurPlace.refusee,
    erreur: libellesDeLaSignatureSurPlace.erreur, fermee: libellesDeLaSignatureSurPlace.abandonnee,
  };
  return annonces[etat];
}

/** La session ouverte, et la commande qu'elle signe : la même partira avec l'enveloppe à la confirmation. */
export interface SignatureOuverte {
  readonly session: SessionSurPlace;
  readonly commande: CommandeConstatEnLigne;
}

const MODE: MecanismeMobile = 'SIGNATURE_DE_L_USAGER';

/**
 * Ouvre la session chez le fournisseur pour la confirmation telle qu'elle sera envoyée. Le nom de qui signe est
 * exigé; un refus du serveur (offre retirée, fournisseur indisponible) est rendu en clair, rien n'est ouvert.
 */
export async function ouvrirLaSignatureSurPlace(
  serveur: SignaturesSurPlaceEnLigne,
  occurrence: string,
  entree: { readonly constat: ContenuDeConfirmation; readonly saisie: SaisieDeLaPreuve },
): Promise<SignatureOuverte | { readonly erreur: string }> {
  const signataire = entree.saisie.signataire.trim();
  if (!signataire) {
    return { erreur: 'Écrivez le nom de qui signe.' };
  }
  const commande = commandeEnLigne(MODE, entree.constat, { signature: { signataire, qualite: entree.saisie.qualite,
    trace: null, enveloppe: null } });
  try {
    const session = await serveur.ouvrir(occurrence, commande);
    verifierLAdresse(session.adresse, session.origine);
    return { session, commande };
  } catch (echec) {
    return { erreur: echec instanceof Error && echec.message ? echec.message
      : libellesDeLaSignatureSurPlace.erreur };
  }
}

/** La commande de la confirmation : la même que celle signée, l'enveloppe nommée dans la preuve. */
export function avecLEnveloppe(commande: CommandeConstatEnLigne, enveloppe: string): CommandeConstatEnLigne {
  const signature = commande.preuve?.signature;
  return signature ? { ...commande, preuve: { signature: { ...signature, enveloppe } } } : commande;
}

/** Confirme après la signature : le serveur relit l'enveloppe chez VinaSign et refuse si elle n'est pas signée. */
export async function confirmerApresLaSignature(
  serveur: ConfirmationsEnLigne,
  occurrence: string,
  ouverte: SignatureOuverte,
): Promise<{ readonly confirme: boolean; readonly message: string }> {
  const commande = avecLEnveloppe(ouverte.commande, ouverte.session.enveloppe);
  try {
    await serveur.confirmer(occurrence, commande);
    return { confirme: true, message: 'Service confirmé, avec sa preuve.' };
  } catch (echec) {
    return { confirme: false, message: echec instanceof Error && echec.message ? echec.message
      : libellesDeLaSignatureSurPlace.erreur };
  }
}

/**
 * Abandonne la session sans signature : l'enveloppe est annulée chez VinaSign. Une enveloppe qu'on n'a pu annuler
 * expire d'elle-même : l'échec ne bloque pas l'intervenant.
 */
export async function abandonnerLaSignature(serveur: SignaturesSurPlaceEnLigne, occurrence: string,
  ouverte: SignatureOuverte): Promise<string> {
  await serveur.annuler(occurrence, ouverte.session.enveloppe, ouverte.commande).catch(() => undefined);
  return libellesDeLaSignatureSurPlace.abandonnee;
}

/** La signature sur place n'est offerte qu'en ligne, et si l'établissement l'a retenue pour cette visite. */
export function signatureSurPlaceOfferte(offre: OffreDeSignatureSurPlace | null | undefined, horsLigne: boolean)
  : offre is OffreDeSignatureSurPlace {
  return !horsLigne && !!offre?.fournisseur && !!offre.origine;
}

/** La plus petite hauteur de la session : elle tient sur un téléphone couché (WCAG 1.3.4); son contenu défile. */
const HAUTEUR_MINIMALE_DE_LA_SESSION = 280;

/** Les deux tiers de la fenêtre, jamais moins que le minimum : la vue vit dans un écran qui défile. */
export function hauteurDeLaSession(hauteurDeLaFenetre: number): number {
  return Math.max(HAUTEUR_MINIMALE_DE_LA_SESSION, Math.round((hauteurDeLaFenetre * 2) / 3));
}

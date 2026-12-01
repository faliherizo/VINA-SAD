/**
 * « Mes consentements » sur le téléphone de l'usager (Devis 16.18, ADR-0028; même sémantique que l'espace web, US-472).
 *
 * <p>Chaque choix est une déclaration de plus, datée — jamais une case qu'on décoche : retirer un accord n'efface pas
 * l'accord. Le moyen de recueil et la version du texte présenté sont fixés par le serveur, non par l'application.
 *
 * <p>Sans réseau ni React : ce qui se décide ici — qui voit l'écran, quels choix s'offrent, ce qui s'écrit et
 * s'annonce, ce qu'on dit d'un refus — s'éprouve sous Node; l'écran ne fait qu'afficher.
 */

export type EtatDuConsentement = 'NON_DECLARE' | 'ACCORDE' | 'REFUSE' | 'REVOQUE';

export type NatureDeDeclaration = 'ACCORD' | 'REFUS' | 'REVOCATION';

/** Une déclaration de l'historique, telle que le serveur la rend (`VueDeclaration`), la plus récente d'abord. */
export interface DeclarationDeLUsager {
  readonly identifiant: string;
  readonly nature: NatureDeDeclaration;
  readonly survenueA: string;
  readonly moyen: string | null;
  readonly motif: string | null;
}

/** Une finalité et la position de l'usager, telles que le serveur les rend (`VueFinalite`). */
export interface FinaliteDeLUsager {
  readonly identifiant: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly traitementEnClair: string | null;
  readonly etat: EtatDuConsentement;
  readonly historique: readonly DeclarationDeLUsager[];
}

export const libellesDeMesConsentements = {
  titre: 'Mes consentements',
  ouvrir: 'Mes consentements',
  explication:
    'Pour chaque usage de vos renseignements, vous pouvez accepter, refuser, ou retirer un accord déjà donné. Votre '
    + 'choix prend effet tout de suite et reste inscrit à votre dossier, avec sa date. Vous pouvez en parler d’abord '
    + 'avec votre équipe de soins.',
  enLigneSeulement:
    'Vos choix s’inscrivent directement à votre dossier : il faut le réseau. Rien n’est gardé sur le téléphone pour '
    + 'partir plus tard.',
  chargement: 'Chargement de vos consentements…',
  indisponible:
    'Vos consentements viennent du serveur, qui ne répond pas. Ils ne sont pas gardés sur le téléphone : réessayez '
    + 'quand le réseau sera revenu.',
  masque: 'Ces consentements ne s’affichent qu’à la personne suivie elle-même.',
  aucuneFinalite: 'Votre établissement ne vous demande aucun consentement pour l’instant.',
  etatAccorde: 'Vous avez accepté',
  etatRefuse: 'Vous avez refusé',
  etatRevoque: 'Vous avez retiré votre accord',
  etatNonDeclare: 'Vous ne vous êtes pas prononcé',
  plusDemande: 'Votre établissement ne demande plus ce consentement; votre historique reste à votre dossier.',
  dependance: 'Ce qui en dépend',
  historique: 'Historique',
  accord: 'Accepté',
  refus: 'Refusé',
  revocation: 'Accord retiré',
  jAccepte: 'J’accepte',
  jeRefuse: 'Je refuse',
  jeRetire: 'Je retire mon accord',
  choixInscrit: 'Votre choix est inscrit à votre dossier.',
  refusSansExplication: 'Votre choix n’a pas été inscrit. Réessayez, ou parlez-en à votre équipe de soins.',
  horsLigne:
    'Le réseau ne répond pas : votre choix n’est pas inscrit, et il ne partira pas seul. Touchez-le de nouveau quand '
    + 'le réseau sera revenu.',
  revenir: 'Revenir au compte',
} as const;

const ETATS: Readonly<Record<EtatDuConsentement, string>> = {
  ACCORDE: libellesDeMesConsentements.etatAccorde,
  REFUSE: libellesDeMesConsentements.etatRefuse,
  REVOQUE: libellesDeMesConsentements.etatRevoque,
  NON_DECLARE: libellesDeMesConsentements.etatNonDeclare,
};

const GESTES: Readonly<Record<NatureDeDeclaration, string>> = {
  ACCORD: libellesDeMesConsentements.accord,
  REFUS: libellesDeMesConsentements.refus,
  REVOCATION: libellesDeMesConsentements.revocation,
};

const CHOIX: Readonly<Record<NatureDeDeclaration, string>> = {
  ACCORD: libellesDeMesConsentements.jAccepte,
  REFUS: libellesDeMesConsentements.jeRefuse,
  REVOCATION: libellesDeMesConsentements.jeRetire,
};

const ROLE_USAGER = 'ROLE_TS_USAGER';

/**
 * L'écran est-il celui de ce compte ? Seule la personne suivie se prononce pour elle-même : un proche ou un milieu de
 * vie ne le fait pas à sa place, et l'on ne demande pas au serveur ce qu'il refuserait (403).
 */
export function consentementsOfferts(
  roles: readonly string[] | undefined,
  identifiantUtilisateur: string,
  identifiantUsager: string,
): boolean {
  return (roles ?? []).includes(ROLE_USAGER) && identifiantUtilisateur !== '' && identifiantUtilisateur === identifiantUsager;
}

/** Les finalités actives, et celles qui, désactivées depuis, gardent un historique pour l'usager. */
export function finalitesAMontrer(finalites: readonly FinaliteDeLUsager[]): readonly FinaliteDeLUsager[] {
  return finalites.filter((finalite) => finalite.active || finalite.historique.length > 0);
}

/**
 * Les choix offerts, dans l'ordre d'affichage — ceux de l'espace web : accepter tant qu'on n'a pas accepté; retirer
 * un accord donné; refuser tant qu'on ne s'est pas prononcé. Une finalité désactivée n'en offre aucun.
 */
export function choixOfferts(finalite: FinaliteDeLUsager): readonly NatureDeDeclaration[] {
  if (!finalite.active) {
    return [];
  }
  if (finalite.etat === 'ACCORDE') {
    return ['REVOCATION'];
  }
  return finalite.etat === 'NON_DECLARE' ? ['ACCORD', 'REFUS'] : ['ACCORD'];
}

export function libelleDuChoix(nature: NatureDeDeclaration): string {
  return CHOIX[nature];
}

/** Plusieurs « J'accepte » à la suite ne se distinguent pas à l'oreille (WCAG 2.4.6) : la finalité y figure. */
export function nomAccessibleDuChoix(nature: NatureDeDeclaration, finalite: FinaliteDeLUsager): string {
  return `${CHOIX[nature]} : ${finalite.libelle}`;
}

/** Date longue, en français du Canada; une valeur illisible s'affiche telle quelle plutôt que « Invalid Date ». */
export function formaterLaDate(valeur: string): string {
  const date = new Date(valeur);
  return Number.isNaN(date.getTime())
    ? valeur
    : date.toLocaleDateString('fr-CA', { day: 'numeric', month: 'long', year: 'numeric' });
}

/** La position, écrite en toutes lettres — jamais portée par la seule couleur — et datée de la dernière déclaration. */
export function positionDeLUsager(finalite: FinaliteDeLUsager, formater: (valeur: string) => string = formaterLaDate): string {
  const derniere = finalite.historique[0];
  const etat = ETATS[finalite.etat];
  return derniere ? `${etat} depuis le ${formater(derniere.survenueA)}` : etat;
}

/** Une ligne par déclaration, la plus récente d'abord : date, geste, moyen, motif. */
export function lignesDeLHistorique(
  finalite: FinaliteDeLUsager,
  formater: (valeur: string) => string = formaterLaDate,
): readonly string[] {
  return finalite.historique.map((declaration) => {
    const moyen = declaration.moyen ? ` (${declaration.moyen})` : '';
    const motif = declaration.motif?.trim() ? ` — « ${declaration.motif.trim()} »` : '';
    return `${formater(declaration.survenueA)} — ${GESTES[declaration.nature]}${moyen}${motif}`;
  });
}

/** Une lecture refusée (403, 404 : le compte a changé depuis) masque l'écran; toute autre panne le dit indisponible. */
export function suiteDuChargement(erreur: unknown): 'masque' | 'indisponible' {
  const statut = statutDe(erreur);
  return statut === 403 || statut === 404 ? 'masque' : 'indisponible';
}

/** Ce que la réponse refusée doit relire : son corps de problème (RFC 9457), s'il en a un. */
export interface ReponseRefusee {
  readonly status: number;
  json(): Promise<unknown>;
}

/**
 * L'explication du serveur, telle quelle (« detail » du problème) : c'est lui qui sait pourquoi il refuse, et
 * l'usager doit savoir quoi faire. À défaut, une phrase qui le dit, jamais un code seul.
 */
export async function explicationDuRefus(reponse: ReponseRefusee): Promise<string> {
  try {
    const corps = await reponse.json();
    const detail = corps !== null && typeof corps === 'object' ? (corps as { detail?: unknown }).detail : undefined;
    return typeof detail === 'string' && detail.trim() ? detail.trim() : libellesDeMesConsentements.refusSansExplication;
  } catch {
    return libellesDeMesConsentements.refusSansExplication;
  }
}

/**
 * Ce qu'on dit d'un choix qui n'a pas abouti : le refus du serveur porte son explication (erreur à statut); sans
 * statut, la requête n'est pas partie — le réseau manque, et rien n'est mis en file.
 */
export function messageDEchec(erreur: unknown): string {
  return statutDe(erreur) === null || !(erreur instanceof Error)
    ? libellesDeMesConsentements.horsLigne
    : erreur.message;
}

function statutDe(erreur: unknown): number | null {
  if (erreur === null || typeof erreur !== 'object') {
    return null;
  }
  const statut = (erreur as { statut?: unknown }).statut;
  return typeof statut === 'number' ? statut : null;
}

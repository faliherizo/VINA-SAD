import type { QuestionADEmander, QuestionnaireAremplir, TypeQuestion } from '../services/contrats';
import type { PreuveEnvoyee } from './preuves';

/**
 * Contrat de l'API de la tournée (lot F, ADR-0050) : `GET /api/terrain/tournee` et
 * `POST /api/terrain/synchronisations`. Les noms de champs sont ceux du serveur.
 */

export interface VisiteDeTournee {
  readonly occurrence: string;
  /** Jour local de l'établissement, « 2026-11-20 ». */
  readonly jour: string;
  /** Heure locale, « 09:00 ». */
  readonly debut: string;
  readonly fin: string;
  readonly mode: string | null;
  readonly service: string | null;
  readonly lieu: string | null;
  readonly usager: string | null;
  readonly annulee: boolean;
  /** Version du service rendu au téléchargement; la confirmation la renvoie telle quelle. */
  readonly versionDuService: number;
  /** Mécanismes de confirmation offerts à la personne (critère 7.6, ADR-0118); absents d'un serveur antérieur. */
  readonly mecanismes?: readonly string[];
}

/** Un plan en vigueur, élément actif par élément actif (critère 4.2). */
export interface PlanDeTournee {
  readonly type: string;
  readonly titre: string;
  readonly version: number;
  readonly enVigueurDepuis: string;
  readonly elements: readonly {
    readonly probleme: string;
    readonly objectif: string;
    readonly moyens: string;
    readonly echeance: string | null;
    readonly resultatAttendu: string | null;
  }[];
}

/**
 * Types qu'une question de la tournée peut porter : ceux de l'application de l'usager, plus la date (« AAAA-MM-JJ ») et
 * le choix multiple (codes séparés par des virgules), saisis hors ligne depuis ADR-0129, et la valeur calculée, évaluée
 * sur l'appareil depuis ADR-0140.
 */
export type TypeDeQuestionDeTournee = TypeQuestion | 'DATE' | 'CHOIX_MULTIPLE' | 'CALCUL';

export interface QuestionDeTournee extends Omit<QuestionADEmander, 'type'> {
  readonly type: TypeDeQuestionDeTournee;
  /** Code de sa section; absent hors section (ADR-0140). */
  readonly section?: string | null;
  /** Expression qui décide si elle est posée; absente si elle l'est toujours. */
  readonly afficherSi?: string | null;
  /** Expression de sa valeur, pour une question calculée. */
  readonly calcul?: string | null;
}

/** Une section; répétable, elle se remplit en lignes `CODE[1]` à `CODE[maximum]`. */
export interface SectionDeTournee {
  readonly code: string;
  readonly libelle: string;
  readonly repetable: boolean;
  readonly maximum: number;
}

/** Une validation croisée : fausse, son message s'affiche sous la question désignée. */
export interface ValidationDeTournee {
  readonly code: string;
  readonly expression: string;
  readonly message: string;
  readonly codeQuestion: string;
}

/** Un formulaire emporté; sans questions s'il ne se remplit qu'en ligne. */
export interface FormulaireDeTournee extends Omit<QuestionnaireAremplir, 'questions'> {
  readonly remplissable: boolean;
  readonly questions: readonly QuestionDeTournee[];
  /**
   * Version du langage d'expressions que le formulaire exige de l'appareil (ADR-0140); 0 ou absente s'il n'y a rien à
   * évaluer. Plus récente que celle de l'appareil, le formulaire ne se remplit pas ici, et l'écran le dit.
   */
  readonly langage?: number;
  readonly sections?: readonly SectionDeTournee[];
  readonly validations?: readonly ValidationDeTournee[];
}

/**
 * Une valeur du dossier emportée pour préremplir une question hors ligne (critère 6.8, ADR-0143) : celles que les
 * questions des formulaires emportés déclarent, et rien d'autre, datées de leur lecture à la composition du paquet.
 */
export interface PreremplissageDeTournee {
  readonly formulaire: string;
  readonly question: string;
  /** La source telle que l'écran la nomme, « Nom (fiche de l'usager) ». */
  readonly libelle: string;
  readonly valeur: string;
  /** Instant de la lecture, ISO 8601 : l'écran dit « valeur du dossier au … », le serveur la compare au rejeu. */
  readonly lueA: string;
}

export interface DossierDeTournee {
  readonly usager: string;
  readonly nom: string;
  readonly adresse: string | null;
  readonly consignes: readonly string[];
  readonly plans: readonly string[];
  /** Les mêmes plans en détail; absents d'un serveur antérieur. */
  readonly plansALire?: readonly PlanDeTournee[];
  /** Codes des formulaires qui s'appliquent à la personne. */
  readonly formulaires?: readonly string[];
  /** Valeurs du dossier qui préremplissent leurs questions (ADR-0143); absentes d'un serveur antérieur. */
  readonly preremplissages?: readonly PreremplissageDeTournee[];
}

export interface PaquetDeTournee {
  readonly intervenant: string;
  readonly du: string;
  readonly au: string;
  readonly telechargeA: string;
  /** Instant où l'appareil doit avoir effacé le paquet, réseau ou non. */
  readonly expireA: string;
  readonly visites: readonly VisiteDeTournee[];
  readonly dossiers: readonly DossierDeTournee[];
  /** Listes de la saisie; absentes d'un serveur antérieur au lot F complet. */
  readonly listes?: ListesDeSaisie | null;
  /**
   * La route planifiée d'aujourd'hui pour la carte (critère 6.4, ADR-0104); `null` si la personne n'a pas été routée,
   * absente d'un serveur antérieur.
   */
  readonly trajet?: TrajetDeTournee | null;
  readonly formulaires?: readonly FormulaireDeTournee[];
  /**
   * Fuseau de l'établissement (« America/Toronto ») : `aujourdhui()` des calculs hors ligne y est lu, comme le serveur
   * le relira au rejeu (ADR-0140); absent d'un serveur antérieur.
   */
  readonly fuseau?: string;
  /**
   * Le réglage du tracé de la route exécutée (critère 6.6, ADR-0207) : éteint, l'appareil ne relève aucune position;
   * absent d'un serveur antérieur, qui ne le recueille pas.
   */
  readonly traceExecutee?: ReglageDeLaTrace;
}

/** Le recueil du tracé de la route exécutée, tel que l'établissement l'a réglé. */
export interface ReglageDeLaTrace {
  readonly recueillie: boolean;
  /** Pas de la grille sur laquelle chaque position est ramenée, en mètres. */
  readonly pasMetres: number;
}

/** Une visite de la route, à son rang (1 : la première), localisée à l'adresse déjà emportée avec elle. */
export interface ArretDeTrajet {
  readonly occurrence: string;
  readonly rang: number;
  readonly latitude: number;
  readonly longitude: number;
}

/** La route du jour : départ, visites dans l'ordre, et tracé par les rues. */
export interface TrajetDeTournee {
  /** Jour local de l'établissement, « 2026-11-20 ». */
  readonly jour: string;
  readonly departLatitude: number;
  readonly departLongitude: number;
  readonly arrets: readonly ArretDeTrajet[];
  /** Polyligne encodée de précision 5; `null` si une visite du tracé n'est pas emportée, ou sans tracé. */
  readonly trace: string | null;
}

/** Une valeur de référentiel proposée à la saisie. */
export interface Choix {
  readonly id: string;
  readonly libelle: string;
  /** Nature d'un statut de réalisation (REALISE, NON_REALISE…); `null` pour les autres listes. */
  readonly nature: string | null;
  /** Vrai pour un motif qui exige une précision écrite. */
  readonly precisionExigee: boolean;
}

/** Statuts de réalisation, motifs de non-réalisation et types de note que la personne peut consigner. */
export interface ListesDeSaisie {
  readonly statuts: readonly Choix[];
  readonly motifs: readonly Choix[];
  readonly typesDeNote: readonly Choix[];
  /** Critère 7.1 (US-620) : services que la confirmation peut nommer; absents d'un serveur antérieur. */
  readonly services?: readonly Choix[];
  /** Critère 7.1 (US-620) : tâches réalisées que la confirmation peut cocher; absentes d'un serveur antérieur. */
  readonly taches?: readonly Choix[];
  /** Addenda 3, Q19 (US-623) : modes de réalisation que la confirmation peut nommer; absents d'un serveur antérieur. */
  readonly modes?: readonly Choix[];
}

export type NatureDeSaisie = 'CONFIRMATION_DE_SERVICE' | 'NOTE_D_INTERVENTION' | 'FORMULAIRE';

export interface ContenuDeConfirmation {
  readonly statut: string;
  /** Heure locale de l'établissement, « 2026-11-20T09:00 ». */
  readonly debut: string | null;
  readonly fin: string | null;
  readonly dureeMinutes: number | null;
  readonly motif: string | null;
  readonly precision: string | null;
  /** Critère 7.1 (US-620) : le service rendu s'il diffère du planifié; absent ou `null`, celui du planifié. */
  readonly service?: string | null;
  /** Le lieu de la prestation s'il diffère du planifié; absent ou `null`, celui du planifié. */
  readonly lieu?: string | null;
  /** Les tâches réalisées cochées. */
  readonly taches?: readonly string[];
  /** Addenda 3, Q19 (US-623) : le mode de réalisation d'un service rendu; absent ou `null`, non précisé. */
  readonly modeDeRealisation?: string | null;
  /** Preuve recueillie hors ligne (ADR-0118); scellée ou comparée au lieu par le serveur au rejeu. */
  readonly preuve?: PreuveEnvoyee;
}

/** Une valeur du dossier emportée qu'une réponse a reprise telle quelle, renvoyée pour être comparée (ADR-0143). */
export interface ValeurEmportee {
  readonly valeur: string;
  readonly lueA: string;
}

/** Un formulaire rempli : la version emportée et les réponses aux questions posées. */
export interface ContenuDeFormulaire {
  readonly code: string;
  readonly numeroVersion: number;
  readonly reponses: Readonly<Record<string, string>>;
  /** Les valeurs du dossier que les réponses ont reprises, par code de question; absentes s'il n'y en a pas. */
  readonly preremplissages?: Readonly<Record<string, ValeurEmportee>>;
}

/**
 * La signature apposée sur l'appareil, hors ligne (addenda 1 Q24, ADR-0171) : le compte qui signe, l'instant de
 * l'horloge de l'appareil et l'empreinte SHA-256 du contenu canonique, en hexadécimal minuscule.
 */
export interface SignatureDeNote {
  readonly signataire: string;
  /** ISO 8601, à la milliseconde. */
  readonly signeeA: string;
  readonly empreinte: string;
}

export interface ContenuDeNote {
  readonly type: string;
  readonly resume: string;
  readonly dureeMinutes: number;
  /** Instant de l'intervention, ISO 8601. */
  readonly realiseeA: string;
  /** Présente si la note a été signée sur l'appareil; le serveur la vérifie avant de consigner la note. */
  readonly signature?: SignatureDeNote;
}

/** Une saisie telle que le serveur la reçoit. */
export interface SaisieDeTerrain {
  readonly identifiantClient: string;
  readonly nature: NatureDeSaisie;
  readonly occurrence: string;
  readonly versionAttendue: number;
  readonly saisieA: string;
  readonly confirmation?: ContenuDeConfirmation;
  readonly note?: ContenuDeNote;
  readonly formulaire?: ContenuDeFormulaire;
}

export type IssueDeSaisie = 'APPLIQUEE' | 'EN_CONFLIT' | 'REFUSEE';

export interface ResultatDeSaisie {
  readonly identifiantClient: string;
  readonly issue: IssueDeSaisie;
  readonly dejaRecue: boolean;
  readonly motif: string | null;
  readonly tache: string | null;
}

export interface ReponseDeSynchronisation {
  readonly resultats: readonly ResultatDeSaisie[];
}

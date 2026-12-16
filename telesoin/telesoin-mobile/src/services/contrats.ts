/**
 * Contrats partagés avec l'API, en miroir de `ConsulterEspaceUsager` côté serveur.
 *
 * <p>Ils sont identiques à ceux de l'interface web (`partage/modeles-espace.ts`). Cette duplication
 * est assumée pour le pilote : mutualiser suppose un paquet partagé et une chaîne de publication que
 * deux écrans ne justifient pas encore. Le jour où l'application grandira, le contrat sera engendré
 * depuis la description OpenAPI du serveur — c'est la seule mutualisation qui ne dérive pas.
 */

export type Parametre =
  | 'POIDS'
  | 'TEMPERATURE'
  | 'SATURATION_OXYGENE'
  | 'FREQUENCE_CARDIAQUE'
  | 'TENSION_SYSTOLIQUE'
  | 'TENSION_DIASTOLIQUE'
  | 'GLYCEMIE';

export interface Tache {
  readonly identifiant: string;
  readonly parametre: Parametre;
  readonly libelle: string;
  readonly unite: string;
  readonly echeance: string;
  readonly enRetard: boolean;
}

export interface MesureFaite {
  readonly parametre: Parametre;
  readonly libelle: string;
  readonly valeur: number;
  readonly unite: string;
  readonly priseA: string;
}

export interface Espace {
  readonly usager: string;
  readonly codeProtocole: string;
  readonly taches: readonly Tache[];
  readonly dernieresMesures: readonly MesureFaite[];
  readonly toutEstFait: boolean;
}

/** Mesure en attente d'envoi, telle qu'elle est conservée sur l'appareil. */
export interface MesureEnAttente {
  readonly identifiantLocal: string;
  /**
   * Dossier auquel la mesure appartient, retenu au moment de la <em>prise</em>.
   *
   * <p>L'envoi s'adressait auparavant au dossier courant au moment de la transmission. Tant qu'un
   * appareil ne servait qu'à une personne, cela revenait au même ; un proche aidant qui accompagne
   * deux personnes se reconnecte au nom de l'autre, et une saturation prise pour l'une partait
   * alors dans le dossier de l'autre — sans que rien ne le signale, ni sur l'appareil ni au
   * serveur, une valeur plausible ne se distinguant pas d'une valeur juste.
   */
  readonly usager: string;
  readonly parametre: Parametre;
  readonly valeur: number;
  /** Heure réelle de la prise — c'est elle qui fait foi, jamais l'heure d'envoi. */
  readonly priseA: string;
  readonly tentatives: number;
}

// ------------------------------------------------------------------ Questionnaires

/** Les types du moteur, tels que le serveur les nomme (TypeQuestion côté domaine). */
export type TypeQuestion = 'OUI_NON' | 'ECHELLE' | 'CHOIX_UNIQUE' | 'NUMERIQUE' | 'TEXTE';

export interface OptionDeReponse {
  readonly code: string;
  readonly libelle: string;
}

/** Condition d'affichage : la question n'est posée que si une réponse antérieure l'appelle. */
export interface ConditionADemander {
  readonly codeQuestion: string;
  readonly valeursAttendues: readonly string[];
}

export interface QuestionADEmander {
  readonly code: string;
  readonly libelle: string;
  readonly aide?: string | null;
  readonly type: TypeQuestion;
  readonly choix: readonly OptionDeReponse[];
  readonly obligatoire: boolean;
  /** Absente quand la question est toujours posée — le serveur omet les champs nuls. */
  readonly condition?: ConditionADemander | null;
}

export interface QuestionnaireAremplir {
  readonly code: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly questions: readonly QuestionADEmander[];
}

// ------------------------------------------------------------------------- Rappels

/**
 * Un rappel de mesure, tel que l'usagère le lit.
 *
 * <p>Le message est rédigé par le serveur, jamais assemblé ici : c'est lui qui sait si la mesure
 * est attendue ou déjà en retard, et les deux formulations ne s'interchangent pas — inquiéter
 * quelqu'un qui n'a rien manqué est le contraire de ce que sert un rappel.
 */
export interface Rappel {
  readonly occurrence: string;
  readonly parametre: string;
  readonly libelle: string;
  readonly echeance: string;
  readonly enRetard: boolean;
  readonly message: string;
}

// ---------------------------------------------------------------------- Messagerie

export interface Message {
  readonly identifiant: string;
  readonly auteur: string;
  readonly roleAuteur: string;
  readonly libelleRoleAuteur: string;
  readonly contenu: string;
  readonly envoyeA: string;
  readonly lu: boolean;
}

// ------------------------------------------------------------------ Contenu éducatif

export interface FicheRemise {
  readonly identifiant: string;
  readonly codeFiche: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly resume?: string | null;
  readonly contenu: string;
  readonly remiseA: string;
  /**
   * Absent tant que la fiche n'a pas été lue.
   *
   * <p>Optionnel, non simplement nullable : le serveur omet les champs nuls, et déclarer
   * {@code string | null} laisserait croire à une valeur là où il n'y a pas de clé.
   */
  readonly lueA?: string | null;
}

// ------------------------------------------------------------------------ Assistant

/**
 * Réponse de l'aide automatisée.
 *
 * <p>Deux issues, et deux seulement : soit elle répond en citant ce sur quoi elle s'appuie, soit
 * elle oriente vers l'équipe en disant pourquoi. Le serveur refuse toute autre forme — notamment
 * une réponse sans source, qui serait une réponse tirée d'ailleurs que du dossier de la personne.
 */
export interface ReponseAssistant {
  readonly texte: string;
  readonly sources: readonly string[];
  readonly orienteVersLEquipe: boolean;
  readonly motifDOrientation: string | null;
  /** Déjà rédigé : la personne n'a pas à réécrire sa question pour l'équipe. */
  readonly messageProposeALEquipe: string | null;
  readonly signature: string;
}

// ------------------------------------------------------------------------- Session

/**
 * Ce que le serveur rend d'une session ouverte : jamais l'empreinte, jamais un jeton.
 *
 * <p>{@code identifiant} porte l'<strong>identité métier</strong>, non l'identifiant de connexion :
 * c'est elle que le domaine compare au dossier, et c'est ce qui permet à une usagère de se
 * connecter sous un nom lisible tout en ouvrant son propre dossier.
 */
export interface VueSession {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly etablissement: string;
  readonly nomEtablissement: string;
  readonly roles: readonly string[];
  /** Vrai après une ouverture de compte ou une réinitialisation : le changement est exigé. */
  readonly motDePasseAChanger: boolean;
  /**
   * Jeton anti-rejeu à renvoyer sur chaque écriture.
   *
   * <p>Un navigateur le lit dans un témoin et le renvoie seul ; une application native ne le peut
   * pas — son bocal à témoins appartient à la pile réseau du système. Nul en développement, où la
   * protection est désactivée.
   */
  readonly jetonAntiRejeu?: string | null;
  /**
   * Vrai quand le mot de passe ne suffit pas : la session n'est pas encore ouverte.
   *
   * <p>Dans ce cas la réponse ne porte ni nom, ni rôles, ni établissement — les rendre « en
   * attendant » suffirait à contourner le facteur. Seul le jeton anti-rejeu est fourni : c'est
   * avec lui que la seconde étape sera soumise.
   */
  readonly secondFacteurExige?: boolean;
}

// -------------------------------------------------------------------------- Compte

export interface RoleVu {
  readonly code: string;
  readonly libelle: string;
  readonly portee: string;
}

/** Un accès accordé à un tiers, tel que l'usager doit pouvoir le relire et le retirer. */
export interface AccesAccorde {
  readonly identifiant: string;
  readonly beneficiaire: string;
  readonly libelleType: string;
  readonly consultation: boolean;
  readonly saisie: boolean;
  readonly notifications: boolean;
  readonly accordeA: string;
  /** Absent tant que l'accès n'a pas été retiré — le serveur omet les champs nuls. */
  readonly revoqueA?: string | null;
  readonly actif: boolean;
}

export interface EquipeVue {
  readonly identifiant: string;
  readonly libelle: string;
  readonly pointDeService: string;
}

/**
 * FONC-S12 — version de la plateforme en service, telle que sa construction l'a écrite. Le commit
 * vaut « null » quand la construction s'est faite hors du dépôt git : il est alors dit inconnu.
 */
export interface VersionDeLaPlateforme {
  readonly numero: string;
  readonly commit: string | null;
  readonly construiteLe: string | null;
}

export interface MonCompte {
  readonly identifiant: string;
  readonly etablissement: string;
  readonly roles: readonly RoleVu[];
  readonly equipes: readonly EquipeVue[];
  readonly accesAccordes: readonly AccesAccorde[];
  readonly estUnUsager: boolean;
  readonly estUnProfessionnel: boolean;
}

/** Ce qu'une personne montre d'elle : nom affiché, métier, photo. */
export interface Profil {
  readonly identifiant: string;
  readonly nomAffichage: string;
  /** Identifiant de la valeur du référentiel « profession » montrée, nul s'il n'y en a aucune. */
  readonly profession: string | null;
  readonly libelleProfession: string | null;
  readonly precisionProfession?: string | null;
  readonly avecPhoto: boolean;
}

/**
 * Un métier proposé à la description de soi : une valeur active du référentiel « profession » de
 * l'établissement (FONC-T03). On transmet son identifiant, jamais son code ni son libellé, que
 * l'administration peut changer.
 */
export interface Profession {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
}

/**
 * Une personne joignable depuis le domicile.
 *
 * <p>La liste vient du serveur, jamais du téléphone : c'est le consentement et l'équipe soignante
 * qui décident qui figure ici. Un carnet d'adresses local se désynchroniserait du jour où un proche
 * retire son accès, et continuerait de proposer d'appeler quelqu'un qui n'a plus le droit d'entrer.
 */
export interface Correspondant {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly role: string;
  readonly libelleRole: string;
  readonly profession: string | null;
  readonly libelleProfession: string | null;
  readonly avecPhoto: boolean;
  readonly enLigne: boolean;
}

// --------------------------------------------------------- Personnes que j'accompagne

/**
 * Une personne suivie, telle qu'un proche aidant ou un milieu de vie la voit.
 *
 * <p>C'est le consentement qui l'ouvre, non le rôle : un membre du personnel d'une résidence sans
 * consentement ne voit rien, et c'est la règle attendue.
 */
export interface UsagerAccessible {
  readonly usager: string;
  /** « Nom, Prénom » de la fiche (US-610); absent d'un serveur plus ancien ou d'une fiche illisible. */
  readonly nomUsager?: string | null;
  readonly etablissement: string;
  /** Identifiant de la valeur du référentiel « type-de-beneficiaire »; seul le libellé s'affiche. */
  readonly typeDeLien: string;
  readonly libelleLien: string;
  readonly peutSaisir: boolean;
  readonly recoitDesNotifications: boolean;
  readonly suiviOuvert: boolean;
  readonly codeProtocole?: string | null;
  readonly consentementDepuis: string;
}

// --------------------------------------------------------- Ma santé

/** Un problème de santé consigné par l'équipe de soins. */
export interface ProblemeDeSante {
  readonly identifiant: string;
  readonly libelle: string;
  readonly systemeDeCodage?: string | null;
  readonly code?: string | null;
  readonly constateA: string;
  readonly statut: string;
  readonly statutLibelle: string;
  readonly precision?: string | null;
  readonly actif: boolean;
}

/**
 * Une allergie, avec sa criticité en toutes lettres.
 *
 * <p>Le libellé accompagne toujours la couleur : c'est l'écran qu'on montre à l'urgence, et une
 * pastille rouge sans mot ne dit rien à qui ne distingue pas les rouges.
 */
export interface AllergieDeclaree {
  readonly identifiant: string;
  readonly substance: string;
  readonly categorieLibelle: string;
  readonly criticite: string;
  readonly criticiteLibelle: string;
  readonly gravite: number;
  readonly reaction?: string | null;
  readonly opposable: boolean;
}

export interface VoletAllergique {
  readonly statut: {
    readonly etat: string;
    readonly libelle: string;
    readonly questionPosee: boolean;
  };
  readonly allergies: readonly AllergieDeclaree[];
}

export interface MedicamentPris {
  readonly identifiant: string;
  readonly denomination: string;
  readonly posologie: string;
  readonly voieLibelle: string;
  readonly sourceLibelle: string;
  readonly debutA: string;
  readonly finA?: string | null;
  readonly motifDArret?: string | null;
  readonly active: boolean;
}

export interface ConsultationVue {
  readonly identifiant: string;
  readonly typeLibelle: string;
  readonly motif: string;
  readonly realiseeA: string;
  readonly constat?: string | null;
  readonly suite?: string | null;
  readonly statut: string;
}

export interface MaSante {
  readonly problemes: readonly ProblemeDeSante[];
  readonly allergies: VoletAllergique;
  readonly medication: readonly MedicamentPris[];
  readonly consultations: readonly ConsultationVue[];
}

// --------------------------------------------------------- Rapport de santé

export interface SuiteProposee {
  readonly libelle: string;
  readonly delaiEnHeures: number;
  readonly justification: string;
}

/**
 * Rapport de santé, tel que la personne suivie le voit.
 *
 * <p>Il n'existe qu'après relecture par l'équipe de soins, et ne porte <strong>jamais</strong> les
 * pistes cliniques : ce sont des hypothèses de travail entre soignants, qui se lisent comme un
 * verdict hors de ce cadre.
 */
export interface RapportDeSante {
  readonly identifiant: string;
  readonly redigeeA: string;
  readonly niveau: string;
  readonly niveauLibelle: string;
  /** Celui qui lui est destiné : le serveur en tient deux, l'un pour l'équipe, l'autre pour elle. */
  readonly resume: string;
  readonly recommandations: readonly SuiteProposee[];
  readonly reluPar: string;
  readonly commentaireDuRelecteur?: string | null;
}

/** Décision de la personne sur l'aide automatisée — deux consentements distincts. */
export interface DecisionDAide {
  readonly sollicite: boolean;
  readonly accorde: boolean;
  readonly autoriseLeRedacteurDistant: boolean;
  readonly decideA?: string | null;
  readonly recueilliPar?: string | null;
  readonly note?: string | null;
  readonly redacteurConfigure: string;
  readonly redacteurTransmetHorsDuParc: boolean;
  /** Le rédacteur est un modèle d'IA, soumis à l'autorisation de l'organisme (FONC-S13). */
  readonly redacteurFondeSurUnModele?: boolean;
  /** Pourquoi le modèle ne peut pas rédiger ici; absent si rien ne l'empêche. */
  readonly empechementDeLAutorisationIa?: string | null;
  readonly lectureActuellementPossible: boolean;
}

// ------------------------------------------------- Questions de récupération

/**
 * Ce que le serveur dit des questions de récupération d'un compte.
 *
 * <p>Un compte, un nombre — jamais les énoncés, et surtout jamais les réponses. Les réponses sont
 * empreintes en base et ne redescendent nulle part ; les énoncés eux-mêmes ne servent qu'à
 * l'administration, au téléphone, lorsqu'elle vérifie une identité.
 */
export interface EtatDesQuestions {
  readonly definies: boolean;
  readonly nombre: number;
}

/** Ce qu'une personne soumet : son énoncé, et sa réponse en clair. */
export interface RedactionDeQuestion {
  readonly enonce: string;
  readonly reponse: string;
}

/**
 * Une section du mode d'emploi (FONC-S10), telle que le serveur la publie : seulement celles des
 * modules actifs de l'établissement et des écrans que la personne peut ouvrir.
 */
export interface SectionDAide {
  readonly titre: string;
  readonly pourQui: string;
  readonly roles: readonly string[];
  readonly contenu: string;
  readonly module: string;
  /** Surface de l'écran documenté ; absente pour un parcours ou une question courante. */
  readonly surface?: 'WEB' | 'MOBILE' | null;
  /** Onglet mobile ou chemin web documenté ; absent pour un parcours ou une question courante. */
  readonly ecran?: string | null;
}

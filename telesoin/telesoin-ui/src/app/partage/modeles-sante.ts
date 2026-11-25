import { Traduction, livre } from '../noyau/libelles';
import { LIBELLES_MODELES_SANTE } from './libelles-modeles-sante';

/**
 * Modèles du dossier de santé et de l'aide à l'interprétation.
 *
 * Miroir fidèle de ce que l'API rend : les noms de champs sont ceux du serveur, sans traduction
 * intermédiaire. Une couche de renommage entre les deux se paie au premier ajout de champ, quand il
 * faut la modifier à deux endroits et qu'on n'en modifie qu'un.
 */

// ------------------------------------------------------------------ Dossier de santé

export interface Probleme {
  readonly identifiant: string;
  readonly libelle: string;
  readonly systemeDeCodage?: string;
  readonly code?: string;
  readonly constateA: string;
  readonly statut: 'ACTIF' | 'RESOLU' | 'ERRONE';
  readonly statutLibelle: string;
  readonly resoluA?: string;
  readonly resoluPar?: string;
  readonly precision?: string;
  readonly consignePar: string;
  readonly consigneA: string;
  readonly motifDErreur?: string;
  readonly actif: boolean;
}

export interface Allergie {
  readonly identifiant: string;
  readonly substance: string;
  readonly categorie: string;
  readonly categorieLibelle: string;
  readonly criticite: string;
  readonly criticiteLibelle: string;
  readonly gravite: number;
  readonly reaction?: string;
  readonly statut: string;
  readonly statutLibelle: string;
  readonly opposable: boolean;
  readonly consigneeA: string;
  readonly consigneePar: string;
  readonly reviseeA?: string;
  readonly reviseePar?: string;
  readonly motifDeRevision?: string;
}

export interface StatutAllergique {
  readonly etat: 'NON_DOCUMENTE' | 'AUCUNE_CONNUE' | 'DOCUMENTE';
  readonly libelle: string;
  readonly questionPosee: boolean;
  readonly declareA?: string;
  readonly declarePar?: string;
}

export interface VoletAllergique {
  readonly statut: StatutAllergique;
  readonly allergies: readonly Allergie[];
}

export interface Medicament {
  readonly identifiant: string;
  readonly codeProduit?: string;
  readonly denomination: string;
  readonly posologie: string;
  readonly voie: string;
  readonly voieLibelle: string;
  readonly source: string;
  readonly sourceLibelle: string;
  readonly prescripteur?: string;
  readonly debutA: string;
  readonly finA?: string;
  readonly motifDArret?: string;
  readonly arreteePar?: string;
  readonly active: boolean;
  readonly derogee: boolean;
  readonly derogationAllergie?: string;
  readonly consigneeA: string;
  readonly consigneePar: string;
}

export interface Consultation {
  readonly identifiant: string;
  readonly type: string;
  readonly typeLibelle: string;
  readonly motif: string;
  readonly realiseeA: string;
  readonly consigneeA: string;
  readonly auteur: string;
  readonly signesVitaux: { readonly lignes: readonly string[] };
  readonly referentielCode?: string;
  readonly referentielTitre?: string;
  readonly referentielVersion?: number;
  readonly statut: 'EN_COURS' | 'CLOSE' | 'RECTIFIEE';
  readonly statutLibelle: string;
  readonly constat?: string;
  readonly niveauDUrgence?: string;
  readonly niveauDUrgenceLibelle?: string;
  readonly suite?: string;
  readonly closeA?: string;
  readonly problemesFiges: readonly string[];
  readonly medicationFigee: readonly string[];
  readonly allergiesFigees: readonly string[];
  readonly consultationRectifiee?: string;
  readonly rectifieePar?: string;
  readonly faitFoi: boolean;
}

export interface DossierDeSante {
  readonly problemes: readonly Probleme[];
  readonly allergies: VoletAllergique;
  readonly medication: readonly Medicament[];
  readonly consultations: readonly Consultation[];
}

export type NatureChronologie =
  | 'PROBLEME'
  | 'ALLERGIE'
  | 'MEDICATION'
  | 'CONSULTATION'
  | 'MESURE'
  | 'ALERTE'
  | 'INTERPRETATION';

export interface EntreeChronologie {
  readonly identifiant: string;
  readonly nature: NatureChronologie;
  readonly natureLibelle: string;
  readonly titre: string;
  readonly detail?: string;
  readonly survenueA: string;
  readonly saisieA: string;
  readonly auteur: string;
}

export interface Produit {
  readonly code: string;
  readonly libelle: string;
  readonly nomGenerique?: string;
  readonly actif: boolean;
}

// ------------------------------------------------------------------ Aide à l'interprétation

export interface Observation {
  readonly sujet: string;
  readonly constat: string;
  readonly appui: string;
}

export interface Piste {
  readonly intitule: string;
  readonly raisonnement: string;
  readonly certitude: string;
  readonly elementsAVerifier: readonly string[];
}

export interface Recommandation {
  readonly libelle: string;
  readonly delaiEnHeures: number;
  readonly justification: string;
}

export interface Revue {
  readonly auteur: string;
  readonly statut: 'VALIDEE' | 'CORRIGEE' | 'ECARTEE';
  readonly commentaire?: string;
  readonly faiteA: string;
}

export interface Synthese {
  readonly identifiant: string;
  readonly usager: string;
  readonly declencheur: string;
  readonly redigeeA: string;
  readonly fenetreDebut: string;
  readonly fenetreFin: string;
  readonly sourcesLues: number;
  readonly niveau: string;
  readonly niveauLibelle: string;
  readonly resume: string;
  readonly observations: readonly Observation[];
  readonly pistes: readonly Piste[];
  readonly recommandations: readonly Recommandation[];
  readonly signature: string;
  readonly etat: string;
  readonly statuee: boolean;
  readonly opposable: boolean;
  readonly perimee: boolean;
  readonly revue?: Revue;
}

/**
 * Ce que l'usager voit de sa propre synthèse.
 *
 * <p>Ni les pistes cliniques — une hypothèse à confirmer par examen, lue seule chez soi, ne se
 * distingue pas d'un diagnostic — ni les <strong>observations</strong> : elles citent les valeurs et
 * le seuil appliqué, à l'usage d'une personne soignante qui doit pouvoir contredire la machine.
 *
 * <p>Le résumé, lui, est celui qui lui est destiné : le serveur en tient deux, l'un pour l'équipe,
 * l'autre pour elle.
 */
export interface ExtraitDeSynthese {
  readonly identifiant: string;
  readonly redigeeA: string;
  readonly niveau: string;
  readonly niveauLibelle: string;
  readonly resume: string;
  readonly recommandations: readonly Recommandation[];
  readonly reluPar: string;
  readonly commentaireDuRelecteur?: string;
}

export interface DecisionDeConsentement {
  readonly usager: string;
  readonly sollicite: boolean;
  readonly accorde: boolean;
  readonly autoriseLeRedacteurDistant: boolean;
  readonly decideA?: string;
  readonly recueilliPar?: string;
  readonly note?: string;
  readonly redacteurConfigure: string;
  readonly redacteurTransmetHorsDuParc: boolean;
  /** Le rédacteur est un modèle d'IA, soumis à l'autorisation écrite de l'organisme (FONC-S13). */
  readonly redacteurFondeSurUnModele: boolean;
  /** Pourquoi le modèle ne peut pas rédiger ici (aucune autorisation, retirée, expirée); absent sinon. */
  readonly empechementDeLAutorisationIa?: string;
  readonly lectureActuellementPossible: boolean;
}

export interface TacheRetenue {
  readonly identifiantTache: string;
  readonly libelle: string;
  readonly echeance: string;
  readonly dejaOuverte: boolean;
}

/**
 * Couleur d'appui pour une criticité d'allergie, selon son rang de gravité.
 *
 * Le rang est un attribut de la criticité, que l'établissement administre (FONC-T03) : l'écran ne
 * connaît aucun code, et une criticité ajoutée prend la couleur de son rang.
 *
 * La couleur n'est jamais seule à porter l'information : le libellé l'accompagne toujours, à
 * l'écran comme dans le nom accessible. Le critère 1.4.1 de la WCAG l'exige, et une personne
 * daltonienne ne lirait sinon rien de la gravité.
 */
export function tonDeGravite(gravite: number): 'neutre' | 'attention' | 'grave' | 'critique' {
  if (gravite >= 4) {
    return 'critique';
  }
  if (gravite === 3) {
    return 'grave';
  }
  return gravite === 2 ? 'attention' : 'neutre';
}

/** Une valeur de référentiel avec ses attributs sémantiques, tels que l'API les rend (ADR-0004). */
export interface ValeurAttribuee {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly attributs: Readonly<Record<string, string>>;
}

/** Lecture d'un attribut booléen : seul « true » est vrai, comme côté serveur. */
export function attributVrai(valeur: ValeurAttribuee | undefined, cle: string): boolean {
  return valeur?.attributs?.[cle] === 'true';
}

/**
 * Les volets du dossier de santé que la personne peut écrire : permission et champ d'exercice, ensemble
 * (Devis 4.1, US-452). Le serveur vérifie chaque écriture; l'écran ne propose que ce qui est permis.
 */
export interface VoletsPermis {
  readonly problemes: boolean;
  readonly allergies: boolean;
  readonly medication: boolean;
  readonly consultations: boolean;
}

/** Aucun volet : la valeur tant que le serveur n'a pas répondu, ou s'il n'a pas pu répondre. */
export const AUCUN_VOLET_PERMIS: VoletsPermis = {
  problemes: false,
  allergies: false,
  medication: false,
  consultations: false,
};

/** Les listes du dossier de santé dont l'écran lit les attributs, pas seulement les libellés. */
export interface ListesDuDossier {
  readonly categories: readonly ValeurAttribuee[];
  readonly criticites: readonly ValeurAttribuee[];
  readonly sources: readonly ValeurAttribuee[];
  readonly niveaux: readonly ValeurAttribuee[];
}

/** Ton d'appui pour un degré de préoccupation d'une synthèse. */
export function tonDePreoccupation(niveau: string): 'neutre' | 'attention' | 'grave' | 'critique' {
  switch (niveau) {
    case 'A_EVALUER_SANS_DELAI':
      return 'critique';
    case 'A_EVALUER':
      return 'grave';
    case 'A_SURVEILLER':
      return 'attention';
    default:
      return 'neutre';
  }
}

/** Délai proposé, rendu en langage courant plutôt qu'en heures brutes. */
export function delaiLisible(heures: number, traduire: Traduction<keyof typeof LIBELLES_MODELES_SANTE> = livre(LIBELLES_MODELES_SANTE)): string {
  if (heures < 24) {
    return traduire('ecran.modeles-sante.dans-les-heures', { heures });
  }
  const jours = Math.round(heures / 24);
  return jours === 1 ? traduire('ecran.modeles-sante.dans-la-journee') : traduire('ecran.modeles-sante.dans-les-jours', { jours });
}

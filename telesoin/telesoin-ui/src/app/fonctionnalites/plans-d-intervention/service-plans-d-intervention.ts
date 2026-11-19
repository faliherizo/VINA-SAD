import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page, TAILLE_PAGE_PAR_DEFAUT } from '../../partage/modeles-pagination';

export type EtatDeLElement = 'ACTIF' | 'ATTEINT' | 'CESSE';
export type NatureDuResponsable = 'INTERVENANT' | 'EQUIPE' | 'PARTENAIRE';
export type NatureDuChangement = 'AJOUTE' | 'MODIFIE' | 'ATTEINT' | 'CESSE';

/** Un type de plan proposé à l'ouverture, avec ce que ses attributs décident. */
export interface TypeDePlan {
  readonly identifiant: string;
  readonly libelle: string;
  readonly interdisciplinaire: boolean;
  readonly intersectoriel: boolean;
  readonly professionResponsable?: string | null;
}

export interface Option {
  readonly reference: string;
  readonly libelle: string;
}

export interface ResponsablesPossibles {
  readonly equipes: readonly Option[];
  readonly intervenants: readonly Option[];
}

export interface ResponsableLu {
  readonly nature: NatureDuResponsable;
  readonly natureEnClair: string;
  readonly reference?: string | null;
  readonly libelle: string;
}

export interface ElementLu {
  readonly cle: string;
  readonly intention: {
    readonly problematique: string;
    readonly problemeDeSante?: string | null;
    readonly problemeDeSanteLibelle?: string | null;
    readonly objectif: string;
    readonly moyens: string;
  };
  readonly responsables: readonly ResponsableLu[];
  readonly suivi: {
    readonly echeance?: string | null;
    readonly resultatAttendu?: string | null;
    readonly resultatAtteint?: string | null;
    readonly etat: EtatDeLElement;
    readonly etatEnClair: string;
    readonly motifDeCessation?: string | null;
  };
}

export interface Bilan {
  readonly ajouts: number;
  readonly modifications: number;
  readonly atteints: number;
  readonly cessations: number;
}

/** Une version dans la chronologie. */
export interface VersionResumee {
  readonly numero: number;
  readonly enVigueurLe: string;
  readonly auteur: string;
  readonly enregistreeA: string;
  readonly motif?: string | null;
  readonly situation: 'EN_VIGUEUR' | 'A_VENIR' | 'REMPLACEE';
  readonly situationEnClair: string;
  readonly bilan: Bilan;
}

export interface VersionLue {
  readonly resume: VersionResumee;
  readonly elements: readonly ElementLu[];
}

export interface PlanLu {
  readonly identifiant: string;
  readonly type: TypeDePlan;
  readonly titre: string;
  readonly demandeDeService?: string | null;
  readonly versionEnVigueur?: number | null;
  readonly chronologie: readonly VersionResumee[];
  readonly courante: VersionLue;
}

export interface ResumeDuPlan {
  readonly identifiant: string;
  readonly type: string;
  readonly titre: string;
  readonly ouvertPar: string;
  readonly ouvertA: string;
  readonly versionEnVigueur?: number | null;
  readonly derniereVersion: number;
  readonly reviseA: string;
  readonly elementsActifs: number;
}

export interface Ecart {
  readonly champ: string;
  readonly libelle: string;
  readonly avant?: string | null;
  readonly apres?: string | null;
}

export interface Changement {
  readonly element: string;
  readonly nature: NatureDuChangement;
  readonly natureEnClair: string;
  readonly objectif: string;
  readonly ecarts: readonly Ecart[];
}

export interface Comparaison {
  readonly de: VersionResumee;
  readonly a: VersionResumee;
  readonly dateDEntreeEnVigueurChangee: boolean;
  readonly changements: readonly Changement[];
}

/** Un problème de la liste des problèmes du dossier, qu'un élément peut viser. */
export interface ProblemeDuDossier {
  readonly identifiant: string;
  readonly libelle: string;
  readonly actif: boolean;
}

export interface UsagerTrouve {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly namFormate?: string;
}

/** Un responsable tel que le formulaire le tient. */
export interface ResponsableSaisi {
  nature: NatureDuResponsable;
  reference: string;
  libelle: string;
}

/** Un élément tel que le formulaire le tient; {@code cle} est vide pour un élément nouveau. */
export interface ElementSaisi {
  cle: string;
  problematique: string;
  problemeDeSante: string;
  objectif: string;
  moyens: string;
  responsables: ResponsableSaisi[];
  echeance: string;
  resultatAttendu: string;
  resultatAtteint: string;
  etat: EtatDeLElement;
  motifDeCessation: string;
}

export interface ContenuSaisi {
  enVigueurLe: string;
  motif: string;
  elements: ElementSaisi[];
}

/**
 * Plans d'intervention d'un usager (critères 4.2 et 4.11 du Devis, ADR-0030) : lire, ouvrir, réviser,
 * lire une version et comparer deux versions.
 */
@Injectable({ providedIn: 'root' })
export class ServicePlansDIntervention {
  private readonly http = inject(HttpClient);

  usagers(terme: string, page = 0): Promise<Page<UsagerTrouve>> {
    let parametres = new HttpParams().set('page', page).set('taille', TAILLE_PAGE_PAR_DEFAUT);
    if (terme.trim()) {
      parametres = parametres.set('terme', terme.trim());
    }
    return firstValueFrom(
      this.http.get<Page<UsagerTrouve>>(urlApi('/api/registre-usagers'), { params: parametres }),
    );
  }

  types(): Promise<TypeDePlan[]> {
    return firstValueFrom(this.http.get<TypeDePlan[]>(urlApi('/api/plans-d-intervention/types')));
  }

  responsables(): Promise<ResponsablesPossibles> {
    return firstValueFrom(this.http.get<ResponsablesPossibles>(urlApi('/api/plans-d-intervention/responsables')));
  }

  /** Les problèmes du dossier de santé de l'usager, que les éléments peuvent viser. */
  async problemes(usager: string): Promise<ProblemeDuDossier[]> {
    const dossier = await firstValueFrom(
      this.http.get<{ problemes?: ProblemeDuDossier[] }>(urlApi(`/api/usagers/${encodeURIComponent(usager)}/sante`)),
    );
    return dossier.problemes ?? [];
  }

  plans(usager: string): Promise<ResumeDuPlan[]> {
    return firstValueFrom(this.http.get<ResumeDuPlan[]>(adresse(usager)));
  }

  plan(usager: string, plan: string): Promise<PlanLu> {
    return firstValueFrom(this.http.get<PlanLu>(`${adresse(usager)}/${encodeURIComponent(plan)}`));
  }

  version(usager: string, plan: string, numero: number): Promise<VersionLue> {
    return firstValueFrom(
      this.http.get<VersionLue>(`${adresse(usager)}/${encodeURIComponent(plan)}/versions/${numero}`),
    );
  }

  comparer(usager: string, plan: string, de: number, a: number): Promise<Comparaison> {
    const parametres = new HttpParams().set('de', de).set('a', a);
    return firstValueFrom(
      this.http.get<Comparaison>(`${adresse(usager)}/${encodeURIComponent(plan)}/comparaison`, { params: parametres }),
    );
  }

  async ouvrir(usager: string, type: string, titre: string, contenu: ContenuSaisi): Promise<string> {
    const accuse = await firstValueFrom(
      this.http.post<{ identifiant: string }>(adresse(usager), { type, titre: titre.trim(), contenu: envoi(contenu) }),
    );
    return accuse.identifiant;
  }

  async reviser(usager: string, plan: string, versionLue: number, contenu: ContenuSaisi): Promise<number> {
    const enregistree = await firstValueFrom(
      this.http.post<{ numero: number }>(`${adresse(usager)}/${encodeURIComponent(plan)}/versions`, {
        versionLue,
        contenu: envoi(contenu),
      }),
    );
    return enregistree.numero;
  }
}

function adresse(usager: string): string {
  return urlApi(`/api/plans-d-intervention/usagers/${encodeURIComponent(usager)}`);
}

/** Un texte vide n'est pas envoyé : le serveur le lit comme absent. */
function texte(valeur: string): string | undefined {
  return valeur.trim() || undefined;
}

/** Le contenu tel que le serveur l'attend : textes nettoyés, champs vides omis. */
export function envoi(contenu: ContenuSaisi): object {
  return {
    enVigueurLe: contenu.enVigueurLe,
    motif: texte(contenu.motif),
    elements: contenu.elements.map((element) => ({
      cle: element.cle || undefined,
      problematique: element.problematique.trim(),
      problemeDeSante: element.problemeDeSante || undefined,
      objectif: element.objectif.trim(),
      moyens: element.moyens.trim(),
      responsables: element.responsables.map((responsable) =>
        responsable.nature === 'PARTENAIRE'
          ? { nature: responsable.nature, libelle: responsable.libelle.trim() }
          : { nature: responsable.nature, reference: responsable.reference },
      ),
      echeance: element.echeance || undefined,
      resultatAttendu: texte(element.resultatAttendu),
      resultatAtteint: texte(element.resultatAtteint),
      etat: element.etat,
      motifDeCessation: element.etat === 'CESSE' ? texte(element.motifDeCessation) : undefined,
    })),
  };
}

/** Un élément vierge, actif, sans responsable. */
export function elementVierge(): ElementSaisi {
  return {
    cle: '',
    problematique: '',
    problemeDeSante: '',
    objectif: '',
    moyens: '',
    responsables: [],
    echeance: '',
    resultatAttendu: '',
    resultatAtteint: '',
    etat: 'ACTIF',
    motifDeCessation: '',
  };
}

/** La version lue, reprise dans le formulaire de révision : chaque élément garde sa clé. */
export function elementsAReviser(version: VersionLue): ElementSaisi[] {
  return version.elements.map((element) => ({
    cle: element.cle,
    problematique: element.intention.problematique,
    problemeDeSante: element.intention.problemeDeSante ?? '',
    objectif: element.intention.objectif,
    moyens: element.intention.moyens,
    responsables: element.responsables.map((responsable) => ({
      nature: responsable.nature,
      reference: responsable.reference ?? '',
      libelle: responsable.libelle,
    })),
    echeance: element.suivi.echeance ?? '',
    resultatAttendu: element.suivi.resultatAttendu ?? '',
    resultatAtteint: element.suivi.resultatAtteint ?? '',
    etat: element.suivi.etat,
    motifDeCessation: element.suivi.motifDeCessation ?? '',
  }));
}

/** Ce qu'une version a changé, en mots : « 1 ajouté, 2 modifiés ». Jamais la couleur seule. */
export function bilanEnClair(bilan: Bilan): string {
  const parties = [
    accorder(bilan.ajouts, 'ajouté'),
    accorder(bilan.modifications, 'modifié'),
    accorder(bilan.atteints, 'atteint'),
    accorder(bilan.cessations, 'cessé'),
  ].filter((partie): partie is string => partie !== null);
  return parties.length > 0 ? parties.join(', ') : 'Date d’entrée en vigueur seulement';
}

function accorder(nombre: number, mot: string): string | null {
  if (nombre === 0) {
    return null;
  }
  return `${nombre} ${mot}${nombre > 1 ? 's' : ''}`;
}

/** Libellé d'un état, pour les listes de choix. */
export function etatEnClair(etat: EtatDeLElement): string {
  switch (etat) {
    case 'ATTEINT':
      return 'Atteint';
    case 'CESSE':
      return 'Cessé';
    default:
      return 'Actif';
  }
}

/** Libellé d'une nature de responsable, pour les listes de choix. */
export function natureEnClair(nature: NatureDuResponsable): string {
  switch (nature) {
    case 'EQUIPE':
      return 'Équipe';
    case 'PARTENAIRE':
      return 'Partenaire';
    default:
      return 'Intervenant';
  }
}

/** Une valeur avant ou après, ou ce que son absence veut dire. */
export function valeurEnClair(valeur: string | null | undefined): string {
  return valeur ?? '(vide)';
}

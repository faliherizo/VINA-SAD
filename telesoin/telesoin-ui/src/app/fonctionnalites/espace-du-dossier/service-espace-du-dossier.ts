import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { Allergie, DossierDeSante } from '../../partage/modeles-sante';
import { Page } from '../../partage/modeles-pagination';
import { ElementDeChronologie, ResultatDuDossier } from '../fiche-usager/service-chronologie-du-dossier';
import { MilieuxDeVie } from '../fiche-usager/service-milieu-de-vie';
import { Agenda, Occurrence } from '../planification/service-planification';
import { ResumeDuPlan } from '../plans-d-intervention/service-plans-d-intervention';
import { VueTache } from '../taches/service-taches';

/** L'identité de l'usager, telle que le registre la rend (GererLesUsagers.VueUsager). */
export interface IdentiteDeLUsager {
  readonly identifiant: string;
  readonly nam: string;
  readonly nomAffichage: string;
  readonly dateDeNaissance: string;
}

/** Gravité à partir de laquelle une allergie est mise en évidence au bandeau : « grave » et « critique ». */
const GRAVITE_EN_EVIDENCE = 3;

/** Nombre d'éléments que montre chaque carte de l'aperçu : la carte résume, l'onglet détaille. */
export const ELEMENTS_PAR_CARTE = 3;

/**
 * Le NAM masqué : les quatre derniers caractères seulement, précédés de points. Le NAM entier se lit à la
 * fiche, sous ses droits; le bandeau, visible de tous ceux qui ouvrent le dossier, n'en a pas besoin.
 */
export function namMasque(nam: string): string {
  const propre = nam.replace(/\s/g, '');
  return `•••• ${propre.slice(-4)}`;
}

/** L'âge révolu au jour donné (« AAAA-MM-JJ »), anniversaire compris. */
export function ageAu(dateDeNaissance: string, aujourdHui: string): number {
  const [anneeNaissance, moisNaissance, jourNaissance] = dateDeNaissance.split('-').map(Number);
  const [annee, mois, jour] = aujourdHui.split('-').map(Number);
  const anniversairePasse = mois > moisNaissance || (mois === moisNaissance && jour >= jourNaissance);
  return annee - anneeNaissance - (anniversairePasse ? 0 : 1);
}

/** L'allergie opposable la plus grave, si elle est au moins « grave »; sinon rien. */
export function allergieEnEvidence(allergies: readonly Allergie[]): Allergie | null {
  return (
    allergies
      .filter((allergie) => allergie.opposable && allergie.gravite >= GRAVITE_EN_EVIDENCE)
      .reduce<Allergie | null>((pire, allergie) => (!pire || allergie.gravite > pire.gravite ? allergie : pire), null)
  );
}

/** Les occurrences de l'usager qui ne sont ni passées ni annulées, de la plus proche à la plus lointaine. */
export function prochainesDe(agenda: Agenda, usager: string, maintenant: Date): readonly Occurrence[] {
  return agenda.jours
    .flatMap((jour) => jour.occurrences)
    .filter(
      (occurrence) =>
        occurrence.usager?.identifiant === usager &&
        occurrence.statut !== 'ANNULEE' &&
        new Date(occurrence.fin).getTime() >= maintenant.getTime(),
    )
    .sort((une, autre) => une.debut.localeCompare(autre.debut));
}

/** Une tâche est ouverte tant qu'elle n'est ni faite ni annulée. */
export function estOuverte(tache: VueTache): boolean {
  return tache.etat === 'A_FAIRE' || tache.etat === 'EN_COURS';
}

/**
 * Lectures de l'espace de l'usager (US-569, ADR-0181) : son bandeau et son aperçu.
 *
 * <p>Toutes passent par des adresses existantes, sans ajout au serveur. Aucune n'annonce son échec : chaque carte
 * dit elle-même qu'elle n'a pu être lue, et une carte en panne ne doit pas couvrir l'écran de messages d'erreur
 * pour une information qui n'est qu'un résumé.
 */
@Injectable({ providedIn: 'root' })
export class ServiceEspaceDuDossier {
  private readonly http = inject(HttpClient);

  identite(usager: string): Promise<IdentiteDeLUsager> {
    return this.lire<IdentiteDeLUsager>(`/api/registre-usagers/${encodeURIComponent(usager)}`);
  }

  milieuDeVie(usager: string): Promise<MilieuxDeVie> {
    return this.lire<MilieuxDeVie>(`/api/registre-usagers/${encodeURIComponent(usager)}/milieux-de-vie`);
  }

  async allergieGrave(usager: string): Promise<Allergie | null> {
    const dossier = await this.lire<DossierDeSante>(`/api/usagers/${encodeURIComponent(usager)}/sante`);
    return allergieEnEvidence(dossier.allergies.allergies);
  }

  /** Les plans dont une version est en vigueur. */
  async plansEnVigueur(usager: string): Promise<readonly ResumeDuPlan[]> {
    const plans = await this.lire<ResumeDuPlan[]>(
      `/api/plans-d-intervention/usagers/${encodeURIComponent(usager)}`,
    );
    return plans.filter((plan) => plan.versionEnVigueur != null);
  }

  /** Les tâches ouvertes de l'usager, dans la portée de la personne. */
  async tachesOuvertes(usager: string): Promise<readonly VueTache[]> {
    const page = await this.lire<Page<VueTache>>('/api/taches', new HttpParams().set('usager', usager));
    return page.elements.filter(estOuverte);
  }

  /**
   * Les prochaines interventions de l'usager inscrites à l'agenda de la personne, sur sept jours. L'agenda n'est
   * lisible que par intervenant ou par équipe : celles d'une autre équipe n'y paraissent pas.
   */
  async prochainesInterventions(usager: string, maintenant: Date): Promise<readonly Occurrence[]> {
    const agenda = await this.lire<Agenda>('/api/planification/agenda', new HttpParams().set('vue', 'SEMAINE'));
    return prochainesDe(agenda, usager, maintenant);
  }

  /** Les éléments les plus récents de la chronologie, chacun sous les droits de sa rubrique. */
  async dernieresNotes(usager: string): Promise<readonly ElementDeChronologie[]> {
    const resultat = await this.lire<ResultatDuDossier<ElementDeChronologie>>(
      `/api/registre-usagers/${encodeURIComponent(usager)}/dossier/chronologie`,
      new HttpParams().set('page', 0).set('taille', ELEMENTS_PAR_CARTE),
    );
    return resultat.page.elements;
  }

  private lire<T>(adresse: string, params = new HttpParams()): Promise<T> {
    return firstValueFrom(
      this.http.get<T>(urlApi(adresse), { params, context: new HttpContext().set(SANS_ANNONCE, true) }),
    );
  }
}

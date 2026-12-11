import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_RAPPORTS } from './libelles-service-rapports';

export interface VueColonne {
  readonly nom: string;
  readonly description: string;
  readonly type: string;
}

export interface VueTypeRapport {
  readonly code: string;
  readonly titre: string;
  readonly description: string;
  readonly colonnes: readonly VueColonne[];
  /** Colonnes qui désignent une ligne dont le détail s'ouvre; vide si le rapport n'en offre pas. */
  readonly dimensionsDuDetail?: readonly string[];
}

export interface VueRapport {
  readonly code: string;
  readonly titre: string;
  readonly description: string;
  readonly colonnes: readonly string[];
  readonly descriptionsColonnes: readonly string[];
  readonly lignes: readonly (readonly string[])[];
  readonly debut: string;
  readonly fin: string;
  readonly produitA: string;
  readonly vide: boolean;
}

/** Les quatre comparaisons d'un filtre (critère 11.2) — les deux dernières sur une colonne de nombres. */
export type Operateur = 'CONTIENT' | 'EGAL' | 'AU_MOINS' | 'AU_PLUS';
export type Sens = 'CROISSANT' | 'DECROISSANT';
export type Partage = 'PERSONNELLE' | 'EQUIPE' | 'ETABLISSEMENT';

export interface Filtre {
  readonly colonne: string;
  readonly operateur: Operateur;
  readonly valeur: string;
}

export interface Tri {
  readonly colonne: string;
  readonly sens: Sens;
}

/** Une vue enregistrée : des paramètres, jamais un résultat (ADR-0034). */
export interface VueEnregistree {
  readonly identifiant: string;
  readonly nom: string;
  readonly codeRapport: string;
  readonly titreRapport: string;
  readonly periodeJours: number;
  readonly codeTerritoire: string | null;
  readonly filtres: readonly Filtre[];
  readonly triColonne: string | null;
  readonly triSens: Sens | null;
  readonly partage: Partage;
  readonly equipe: string | null;
  readonly libelleEquipe: string | null;
  readonly mienne: boolean;
  readonly modifieeA: string;
}

export interface ElementDuDetail {
  /** L'écran de l'élément; absent pour un appareil ou une entrée du journal, qui n'en ont pas (US-618). */
  readonly lien: string | null;
  readonly cellules: readonly string[];
}

/** La liste des éléments derrière une ligne d'un rapport (critère 11.2, US-618). */
export interface DetailDUnIndicateur {
  readonly code: string;
  readonly titre: string;
  readonly ligne: Readonly<Record<string, string>>;
  readonly colonnes: readonly VueColonne[];
  readonly elements: readonly ElementDuDetail[];
  readonly tronque: boolean;
  readonly debut: string;
  readonly fin: string;
}

export interface EquipeDePartage {
  readonly identifiant: string;
  readonly libelle: string;
  readonly active: boolean;
}

export const OPERATEURS = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_RAPPORTS> = livre(LIBELLES_SERVICE_RAPPORTS)): readonly { readonly code: Operateur; readonly libelle: string; readonly numerique: boolean }[] => ([
  { code: 'CONTIENT', get libelle() { return traduire('ecran.service-rapports.contient'); }, numerique: false },
  { code: 'EGAL', get libelle() { return traduire('ecran.service-rapports.egal'); }, numerique: false },
  { code: 'AU_MOINS', get libelle() { return traduire('ecran.service-rapports.au-moins'); }, numerique: true },
  { code: 'AU_PLUS', get libelle() { return traduire('ecran.service-rapports.au-plus'); }, numerique: true },
]);

export const PERIODES: readonly { readonly jours: number; readonly libelle: string }[] = [
  { jours: 7, libelle: '7 jours' },
  { jours: 30, libelle: '30 jours' },
  { jours: 90, libelle: '90 jours' },
  { jours: 365, libelle: '1 an' },
];

/** Vrai si la colonne porte des nombres : on la trie et on la compare comme tels. */
export function estNumerique(type: string | undefined): boolean {
  return type === 'entier' || type === 'décimal';
}

/** Libellé d'une comparaison, tel que l'écran l'affiche. */
export function operateurEnClair(code: Operateur, traduire: Traduction<keyof typeof LIBELLES_SERVICE_RAPPORTS> = livre(LIBELLES_SERVICE_RAPPORTS)): string {
  return OPERATEURS(traduire).find((operateur) => operateur.code === code)?.libelle ?? code;
}

/** Le sens qui suit un clic sur l'en-tête : croissant d'abord, puis décroissant, puis croissant. */
export function triSuivant(courant: Tri | null, colonne: string): Tri {
  if (courant?.colonne === colonne && courant.sens === 'CROISSANT') {
    return { colonne, sens: 'DECROISSANT' };
  }
  return { colonne, sens: 'CROISSANT' };
}

/** Valeur de {@code aria-sort} d'un en-tête : l'état du tri, annoncé aux lecteurs d'écran. */
export function etatDuTri(tri: Tri | null, colonne: string): 'ascending' | 'descending' | 'none' {
  if (tri?.colonne !== colonne) {
    return 'none';
  }
  return tri.sens === 'CROISSANT' ? 'ascending' : 'descending';
}

/**
 * Production de rapports (lot G), filtres, tri, vues enregistrées et détail (lot K1, critère 11.2).
 *
 * <p>Le rapport est recalculé à chaque demande, jamais mémorisé côté navigateur : un tableau
 * affiché avec une période qui n'est plus celle du sélecteur est un tableau qui ment sans le dire.
 * Filtres et tri partent au serveur, qui les vérifie contre les colonnes déclarées du rapport : l'écran
 * ne filtre ni ne trie lui-même, l'export CSV dit donc exactement ce que l'écran montre.
 */
@Injectable({ providedIn: 'root' })
export class ServiceRapports {
  private readonly http = inject(HttpClient);

  private readonly catalogueCourant = signal<readonly VueTypeRapport[]>([]);
  private readonly rapportCourant = signal<VueRapport | null>(null);
  private readonly chargementEnCours = signal(false);
  private readonly periodeJours = signal(30);
  private readonly filtresCourants = signal<readonly Filtre[]>([]);
  private readonly triCourant = signal<Tri | null>(null);
  private readonly vuesCourantes = signal<readonly VueEnregistree[]>([]);
  private readonly detailCourant = signal<DetailDUnIndicateur | null>(null);

  readonly catalogue = this.catalogueCourant.asReadonly();
  readonly rapport = this.rapportCourant.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly jours = this.periodeJours.asReadonly();
  readonly filtres = this.filtresCourants.asReadonly();
  readonly tri = this.triCourant.asReadonly();
  readonly vues = this.vuesCourantes.asReadonly();
  readonly detail = this.detailCourant.asReadonly();

  /** Le type du rapport affiché, avec ses colonnes typées et son détail éventuel. */
  readonly typeCourant = computed(() => {
    const code = this.rapportCourant()?.code;
    return this.catalogueCourant().find((type) => type.code === code) ?? null;
  });

  async chargerLeCatalogue(): Promise<void> {
    try {
      this.catalogueCourant.set(
        await firstValueFrom(this.http.get<VueTypeRapport[]>(urlApi('/api/rapports'))),
      );
    } catch {
      this.catalogueCourant.set([]);
    }
  }

  changerLaPeriode(jours: number): void {
    this.periodeJours.set(jours);
    this.relire();
  }

  /** Un autre rapport : ses colonnes ne sont pas celles du précédent, filtres et tri repartent de zéro. */
  async choisir(code: string): Promise<void> {
    if (this.rapportCourant()?.code !== code) {
      this.filtresCourants.set([]);
      this.triCourant.set(null);
    }
    await this.produire(code);
  }

  ajouterUnFiltre(filtre: Filtre): void {
    this.filtresCourants.set([...this.filtresCourants(), { ...filtre, valeur: filtre.valeur.trim() }]);
    this.relire();
  }

  retirerLeFiltre(rang: number): void {
    this.filtresCourants.set(this.filtresCourants().filter((_, position) => position !== rang));
    this.relire();
  }

  trierPar(colonne: string): void {
    this.triCourant.set(triSuivant(this.triCourant(), colonne));
    this.relire();
  }

  private async produire(code: string): Promise<void> {
    this.chargementEnCours.set(true);
    this.detailCourant.set(null);
    try {
      this.rapportCourant.set(
        await firstValueFrom(
          this.http.get<VueRapport>(urlApi(`/api/rapports/${encodeURIComponent(code)}`), {
            params: this.parametres(),
          }),
        ),
      );
    } catch {
      this.rapportCourant.set(null);
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  /**
   * Adresse de l'export CSV, filtres et tri compris.
   *
   * <p>Un lien, non un téléchargement fabriqué en mémoire : le serveur écrit le fichier au fil de
   * la lecture, et le navigateur n'a jamais à tenir le résultat entier.
   */
  adresseCsv(code: string): string {
    return urlApi(`/api/rapports/${encodeURIComponent(code)}/csv?${this.parametres().toString()}`);
  }

  async chargerLesVues(): Promise<void> {
    try {
      this.vuesCourantes.set(
        await firstValueFrom(this.http.get<VueEnregistree[]>(urlApi('/api/rapports/vues'))),
      );
    } catch {
      this.vuesCourantes.set([]);
    }
  }

  /** Enregistre l'affichage courant sous un nom; rejette si le serveur refuse (nom pris, partage refusé). */
  async enregistrerLaVue(nom: string, partage: Partage, equipe: string | null): Promise<VueEnregistree> {
    const rapport = this.rapportCourant();
    if (!rapport) {
      throw new Error('Aucun rapport affiché à enregistrer.');
    }
    const tri = this.triCourant();
    const enregistree = await firstValueFrom(
      this.http.post<VueEnregistree>(urlApi('/api/rapports/vues'), {
        nom: nom.trim(),
        codeRapport: rapport.code,
        periodeJours: this.periodeJours(),
        codeTerritoire: null,
        filtres: this.filtresCourants(),
        triColonne: tri?.colonne ?? null,
        triSens: tri?.sens ?? null,
        partage,
        equipe: partage === 'EQUIPE' ? equipe : null,
      }),
    );
    await this.chargerLesVues();
    return enregistree;
  }

  /** Rejoue une vue : ses paramètres, puis le rapport produit sous les droits de la personne. */
  async ouvrirLaVue(vue: VueEnregistree): Promise<void> {
    this.periodeJours.set(vue.periodeJours);
    this.filtresCourants.set(vue.filtres);
    this.triCourant.set(vue.triColonne ? { colonne: vue.triColonne, sens: vue.triSens ?? 'CROISSANT' } : null);
    await this.produire(vue.codeRapport);
  }

  async supprimerLaVue(vue: VueEnregistree): Promise<void> {
    await firstValueFrom(this.http.delete(urlApi(`/api/rapports/vues/${encodeURIComponent(vue.identifiant)}`)));
    await this.chargerLesVues();
  }

  /** Ouvre le détail d'une ligne : ses valeurs de dimension désignent la ligne, comme au serveur. */
  async ouvrirLeDetail(ligne: readonly string[]): Promise<void> {
    const rapport = this.rapportCourant();
    const dimensions = this.typeCourant()?.dimensionsDuDetail ?? [];
    if (!rapport || dimensions.length === 0) {
      return;
    }
    let parametres = this.parametresDePeriode();
    for (const dimension of dimensions) {
      parametres = parametres.set(`ligne.${dimension}`, ligne[rapport.colonnes.indexOf(dimension)] ?? '');
    }
    this.detailCourant.set(
      await firstValueFrom(
        this.http.get<DetailDUnIndicateur>(urlApi(`/api/rapports/${encodeURIComponent(rapport.code)}/detail`), {
          params: parametres,
        }),
      ),
    );
  }

  fermerLeDetail(): void {
    this.detailCourant.set(null);
  }

  /** Les équipes actives de la personne : les seules auxquelles elle peut partager une vue. */
  async mesEquipes(): Promise<readonly EquipeDePartage[]> {
    try {
      const equipes = await firstValueFrom(
        this.http.get<EquipeDePartage[]>(urlApi('/api/organisation/mes-equipes')),
      );
      return equipes.filter((equipe) => equipe.active);
    } catch {
      return [];
    }
  }

  private relire(): void {
    const courant = this.rapportCourant();
    if (courant) {
      void this.produire(courant.code);
    }
  }

  private parametresDePeriode(): HttpParams {
    return new HttpParams().set('jours', this.periodeJours());
  }

  private parametres(): HttpParams {
    let parametres = this.parametresDePeriode();
    for (const filtre of this.filtresCourants()) {
      parametres = parametres.append('filtre', `${filtre.colonne}:${filtre.operateur}:${filtre.valeur}`);
    }
    const tri = this.triCourant();
    if (tri) {
      parametres = parametres.set('tri', tri.colonne).set('sens', tri.sens);
    }
    return parametres;
  }
}

import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Page, TAILLE_PAGE_PAR_DEFAUT, accumuler, aUnePageSuivante, pageVide } from '../../partage/modeles-pagination';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_REGISTRE } from './libelles-service-registre';

/** Une fiche du registre local. */
export interface VueUsager {
  readonly identifiant: string;
  readonly nam: string;
  readonly namFormate: string;
  readonly nom: string;
  readonly prenom: string;
  readonly nomAffichage: string;
  readonly dateDeNaissance: string;
  readonly telephone?: string | null;
  readonly courriel?: string | null;
  readonly source: string;
  readonly libelleSource: string;
  readonly creeA: string;
  readonly modifieA?: string | null;
}

/** Une identité telle que le dossier clinique la rend. */
export interface VueIdentite {
  readonly nam: string;
  readonly namFormate: string;
  readonly nom: string;
  readonly prenom: string;
  readonly dateDeNaissance: string;
  readonly telephone?: string | null;
  readonly courriel?: string | null;
  readonly dejaInscrit: boolean;
}

export interface VueAnnuaire {
  readonly source: string;
  readonly identites: readonly VueIdentite[];
}

export interface Ecart {
  readonly champ: string;
  readonly libelle: string;
  readonly dossierClinique?: string | null;
  readonly local?: string | null;
  readonly differe: boolean;
}

export interface Rapprochement {
  readonly nam: string;
  readonly issue: 'NOUVEAU' | 'IDENTIQUE' | 'DIVERGENT';
  readonly ecarts: readonly Ecart[];
}

export interface LigneRefusee {
  readonly numeroLigne: number;
  readonly motif: string;
}

export interface CompteRenduImport {
  readonly source: string;
  readonly lues: number;
  readonly creees: number;
  readonly deja: number;
  readonly refusees: number;
  readonly refus: readonly LigneRefusee[];
  readonly usagers: readonly VueUsager[];
}

export interface FormatAttendu {
  readonly attendues: readonly string[];
  readonly exemple: string;
}

export interface Saisie {
  readonly nam: string;
  readonly nom: string;
  readonly prenom: string;
  readonly dateDeNaissance: string;
  readonly telephone: string;
  readonly courriel: string;
}

/**
 * Registre des usagers : recherche locale, dossier clinique, import de fichier.
 *
 * <p>Un seul service pour les trois voies d'entrée, parce qu'elles alimentent une seule liste :
 * après un rapatriement ou un import, c'est le même registre qui doit être à jour. Les séparer
 * aurait conduit à un écran où la fiche que l'on vient de créer n'apparaît pas.
 *
 * <p>Aucune liste n'est chargée intégralement : le serveur pagine, l'écran accumule à la demande.
 */
@Injectable({ providedIn: 'root' })
export class ServiceRegistre {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_REGISTRE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly fiches = signal<readonly VueUsager[]>([]);
  private readonly dernierePage = signal<Page<VueUsager>>(pageVide<VueUsager>());
  private readonly termeCourant = signal('');
  /** ADR-0092 : la liste courante écarte les dossiers archivés; ce filtre les montre seuls. */
  private readonly archivesSeulement = signal(false);
  private readonly chargement = signal(false);

  private readonly annuaireCourant = signal<VueAnnuaire | null>(null);
  private readonly rechercheAnnuaire = signal(false);
  private readonly comparaisonCourante = signal<Rapprochement | null>(null);
  private readonly identiteCourante = signal<VueIdentite | null>(null);

  private readonly compteRenduCourant = signal<CompteRenduImport | null>(null);
  private readonly formatCourant = signal<FormatAttendu | null>(null);
  private readonly importEnCours = signal(false);

  readonly elements = this.fiches.asReadonly();
  readonly terme = this.termeCourant.asReadonly();
  readonly archives = this.archivesSeulement.asReadonly();
  readonly enChargement = this.chargement.asReadonly();
  readonly total = computed(() => this.dernierePage().total);
  readonly resteACharger = computed(() => aUnePageSuivante(this.dernierePage()));

  readonly annuaire = this.annuaireCourant.asReadonly();
  readonly enRechercheAnnuaire = this.rechercheAnnuaire.asReadonly();
  readonly comparaison = this.comparaisonCourante.asReadonly();
  readonly identiteExaminee = this.identiteCourante.asReadonly();

  readonly compteRendu = this.compteRenduCourant.asReadonly();
  readonly format = this.formatCourant.asReadonly();
  readonly enImport = this.importEnCours.asReadonly();

  /** Écarts réels, seuls dignes d'un arbitrage : les champs identiques encombreraient la décision. */
  readonly ecartsReels = computed(() =>
    (this.comparaisonCourante()?.ecarts ?? []).filter((ecart) => ecart.differe),
  );

  // ------------------------------------------------------------------ Registre local

  async rafraichir(): Promise<void> {
    await this.charger(0);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargement()) {
      return;
    }
    await this.charger(this.dernierePage().numeroPage + 1);
  }

  rechercher(terme: string): void {
    this.termeCourant.set(terme);
    void this.charger(0);
  }

  /** Le filtre « archivés » (ADR-0092), pour qui a la permission de consulter les archives. */
  filtrerLesArchives(archives: boolean): void {
    this.archivesSeulement.set(archives);
    void this.charger(0);
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargement.set(true);
    try {
      const parametres = new HttpParams()
        .set('terme', this.termeCourant())
        .set('page', numeroPage)
        .set('taille', TAILLE_PAGE_PAR_DEFAUT)
        .set('archives', this.archivesSeulement());

      const page = await firstValueFrom(
        this.http.get<Page<VueUsager>>(urlApi('/api/registre-usagers'), { params: parametres }),
      );

      // Une nouvelle recherche remplace ; une page suivante accumule. Empiler les résultats d'un
      // critère abandonné donnerait une liste qui ne correspond à aucune recherche.
      this.fiches.set(numeroPage === 0 ? page.elements : accumuler(this.fiches(), page));
      this.dernierePage.set(page);
    } catch {
      this.notifications.erreur(this.t('ecran.service-registre.le-registre-n-a-pas-pu-etre-charge'));
    } finally {
      this.chargement.set(false);
    }
  }

  async creer(saisie: Saisie): Promise<VueUsager | null> {
    try {
      const cree = await firstValueFrom(
        this.http.post<VueUsager>(urlApi('/api/registre-usagers'), saisie),
      );
      this.notifications.succes(this.t('ecran.service-registre.fiche-creee'), cree.nomAffichage);
      await this.rafraichir();
      return cree;
    } catch (echec) {
      this.notifications.erreur(this.t('ecran.service-registre.la-fiche-n-a-pas-ete-creee'), motif(echec));
      return null;
    }
  }

  // ------------------------------------------------- Dossier clinique informatisé

  async chercherAuDossierClinique(terme: string): Promise<void> {
    this.rechercheAnnuaire.set(true);
    this.comparaisonCourante.set(null);
    this.identiteCourante.set(null);
    try {
      this.annuaireCourant.set(
        await firstValueFrom(
          this.http.get<VueAnnuaire>(urlApi('/api/registre-usagers/dossier-clinique'), {
            params: new HttpParams().set('terme', terme),
          }),
        ),
      );
    } catch (echec) {
      this.annuaireCourant.set(null);
      this.notifications.erreur(this.t('ecran.service-registre.le-dossier-clinique-n-a-pas-repondu'), motif(echec));
    } finally {
      this.rechercheAnnuaire.set(false);
    }
  }

  /**
   * Compare avant de rapatrier.
   *
   * <p>Toujours, même lorsque la personne n'est pas encore inscrite : c'est ce qui distingue une
   * création d'un écrasement, et l'écran doit le dire avant le geste, non après.
   */
  async comparer(identite: VueIdentite): Promise<void> {
    this.identiteCourante.set(identite);
    this.comparaisonCourante.set(null);
    try {
      this.comparaisonCourante.set(
        await firstValueFrom(
          this.http.get<Rapprochement>(
            urlApi(`/api/registre-usagers/dossier-clinique/${encodeURIComponent(identite.nam)}/comparaison`),
          ),
        ),
      );
    } catch (echec) {
      this.notifications.erreur(this.t('ecran.service-registre.la-comparaison-a-echoue'), motif(echec));
    }
  }

  async rapatrier(nam: string, ecraserLesEcarts: boolean): Promise<boolean> {
    try {
      const fiche = await firstValueFrom(
        this.http.post<VueUsager>(urlApi('/api/registre-usagers/dossier-clinique/rapatriement'), {
          nam,
          ecraserLesEcarts,
        }),
      );
      this.notifications.succes(this.t('ecran.service-registre.fiche-rapatriee'), fiche.nomAffichage);
      this.comparaisonCourante.set(null);
      this.identiteCourante.set(null);
      await Promise.all([this.rafraichir(), this.rechargerLAnnuaire()]);
      return true;
    } catch (echec) {
      this.notifications.erreur(this.t('ecran.service-registre.le-rapatriement-a-ete-refuse'), motif(echec));
      return false;
    }
  }

  private async rechargerLAnnuaire(): Promise<void> {
    // Le drapeau « déjà inscrit » vient de changer : sans ce rechargement, l'écran proposerait de
    // rapatrier une seconde fois la personne que l'on vient d'inscrire.
    const annuaire = this.annuaireCourant();
    if (annuaire) {
      await this.chercherAuDossierClinique('');
    }
  }

  oublierLaComparaison(): void {
    this.comparaisonCourante.set(null);
    this.identiteCourante.set(null);
  }

  // ------------------------------------------------------------- Import de fichier

  async chargerLeFormat(): Promise<void> {
    if (this.formatCourant()) {
      return;
    }
    try {
      this.formatCourant.set(
        await firstValueFrom(
          this.http.get<FormatAttendu>(urlApi('/api/registre-usagers/import/format')),
        ),
      );
    } catch {
      // Le format est une aide : son absence ne doit pas empêcher l'import.
    }
  }

  async importer(fichier: File): Promise<void> {
    this.importEnCours.set(true);
    this.compteRenduCourant.set(null);
    try {
      const charge = new FormData();
      charge.append('fichier', fichier, fichier.name);

      const compte = await firstValueFrom(
        this.http.post<CompteRenduImport>(urlApi('/api/registre-usagers/import'), charge),
      );
      this.compteRenduCourant.set(compte);

      if (compte.refusees > 0) {
        // Un avertissement, non une erreur : les lignes valables sont bien entrées, et présenter
        // l'ensemble comme un échec ferait relancer un import déjà à moitié fait.
        this.notifications.avertissement(
          this.t('ecran.service-registre.fiche-s-creee-s-ligne-s-refusee', { creees: compte.creees, refusees: compte.refusees }),
          this.t('ecran.service-registre.le-detail-des-refus-figure-ci-dessous-ligne'),
        );
      } else {
        this.notifications.succes(this.t('ecran.service-registre.fiche-s-creee', { creees: compte.creees }),
          compte.deja > 0 ? this.t('ecran.service-registre.personne-s-figuraient-deja-au-registre', { deja: compte.deja }) : undefined);
      }
      await this.rafraichir();
    } catch (echec) {
      this.notifications.erreur(this.t('ecran.service-registre.le-fichier-n-a-pas-pu-etre-importe'), motif(echec));
    } finally {
      this.importEnCours.set(false);
    }
  }

  oublierLeCompteRendu(): void {
    this.compteRenduCourant.set(null);
  }
}

/**
 * Motif lisible d'un refus du serveur.
 *
 * <p>Le message du serveur est repris tel quel : il dit pourquoi la règle a refusé — un numéro
 * d'assurance maladie non conforme, une date manquante — et le remplacer par « une erreur est
 * survenue » retirerait à l'utilisateur le seul élément qui lui permet de corriger sa saisie.
 */
function motif(echec: unknown): string | undefined {
  const detail = (echec as { error?: { detail?: string; message?: string } })?.error;
  return detail?.detail ?? detail?.message ?? undefined;
}

import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { aUnePageSuivante, accumuler } from '../../partage/modeles-pagination';
import { Choix, SERVICE_OFFERT, Territoire } from '../organisation/service-organisation';
import { CATEGORIES, CategorieDeFile, Demande, ServiceDemandes, urgenceRedite } from './service-demandes';
import { LIBELLES_DES_DEMANDES } from './libelles-des-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';

/** Ce que la file affiche : en lecture, lue, ou en panne (filtres conservés). */
type EtatDeLaFile = 'lecture' | 'lue' | 'erreur';

/**
 * Vue « File de travail » de la page Demandes (critère 2.1, maquette E02) : catégories en boutons bascule avec leur
 * nombre, filtres par service et par territoire (US-574, Q-E02-1), puis le tableau des demandes dans l'ordre du
 * serveur — rang de priorité, échéance, réception.
 *
 * <p>Tout se filtre et se compte en base, dans la portée de la personne : rien n'est retrié ni recompté sur la page
 * reçue. « Urgente », « échue » et « Incomplète » sont écrits, jamais portés par la seule couleur. Sous 1024 px, le
 * tableau devient une liste de cartes, chaque cellule précédée de son en-tête : aucun défilement horizontal.
 */
@Component({
  selector: 'ts-file-des-demandes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, RouterLink],
  styles: [
    STYLES_DES_DEMANDES,
    `
      .file td[data-titre]::before {
        display: none;
      }

      .file__usager {
        display: inline-flex;
        align-items: center;
        min-height: var(--ts-cible-min);
        font-weight: var(--ts-graisse-forte);
        overflow-wrap: anywhere;
      }

      .file__mots {
        display: flex;
        flex-wrap: wrap;
        gap: var(--ts-espace-1);
        margin: 0;
      }

      @media (max-width: 63.9375rem) {
        /* En cartes, la file n'a plus de cadre : chaque demande porte déjà le sien. */
        .cadre-de-la-file {
          overflow: visible;
          border: 0;
          background: transparent;
        }

        .file thead {
          position: absolute;
          width: 1px;
          height: 1px;
          overflow: hidden;
          clip: rect(0 0 0 0);
          white-space: nowrap;
        }

        .file,
        .file tbody,
        .file tr,
        .file td {
          display: block;
          width: 100%;
        }

        .file tr {
          padding: var(--ts-espace-3);
          margin-bottom: var(--ts-espace-2);
          border: 1px solid var(--ts-bordure);
          border-radius: var(--ts-rayon-m);
          background: var(--ts-surface);
        }

        .file td {
          border: 0;
          padding: var(--ts-espace-1) 0;
        }

        .file td[data-titre]::before {
          content: attr(data-titre);
          display: block;
          font-size: var(--ts-taille-s);
          color: var(--ts-texte-attenue);
        }
      }
    `,
  ],
  template: `
    <section class="ts-carte" aria-labelledby="titre-file">
      <div class="ts-carte__entete">
        <h2 id="titre-file">{{ t('ecran.demandes.file') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <!-- Une liste nommée, et non un groupe : le rôle « group » posé sur la liste orphelinait ses éléments (WCAG 1.3.1). -->
        <ul class="filtres" [attr.aria-label]="t('ecran.demandes.categories')">
          @for (categorie of categories; track categorie.code) {
            <li>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-pressed]="categorie.code === categorieCourante()"
                (click)="choisir(categorie.code)"
              >
                {{ t('ecran.demandes.categorie', { categorie: libelleDeCategorie(categorie.code), nombre: nombreDe(categorie.code) }) }}
              </button>
            </li>
          }
        </ul>
        <form class="barre" role="search" [attr.aria-label]="t('ecran.demandes.filtres')" (submit)="$event.preventDefault()">
          <div class="champ">
            <label for="file-service">{{ t('ecran.demandes.service') }}</label>
            <select id="file-service" class="ts-champ__controle" name="service" [ngModel]="service()" (ngModelChange)="filtrerParService($event)">
              <option value="">{{ t('ecran.demandes.tous-les-services') }}</option>
              @for (valeur of services(); track valeur.id) {
                <option [value]="valeur.id">{{ valeur.libelle }}</option>
              }
            </select>
          </div>
          @if (territoires().length > 0) {
            <div class="champ">
              <label for="file-territoire">{{ t('ecran.demandes.territoire-de-la-file') }}</label>
              <select id="file-territoire" class="ts-champ__controle" name="territoire" [ngModel]="territoire()" (ngModelChange)="filtrerParTerritoire($event)">
                <option value="">{{ t('ecran.demandes.tous-les-territoires') }}</option>
                @for (valeur of territoires(); track valeur.code) {
                  <option [value]="valeur.code">{{ libelleDuTerritoire(valeur) }}</option>
                }
              </select>
            </div>
          }
        </form>

        <p class="aide" role="status">{{ resultat() }}</p>

        @if (etat() === 'erreur') {
          <div class="ts-avis ts-avis--avertissement" role="alert">
            <p>{{ t('ecran.demandes.erreur') }}</p>
            <button type="button" class="ts-bouton" (click)="recharger()">{{ t('ecran.demandes.reessayer') }}</button>
          </div>
        }

        @if (etat() === 'lecture' && demandes().length === 0) {
          <div class="ts-squelette" aria-hidden="true"></div>
        } @else if (demandes().length === 0 && etat() === 'lue') {
          <p class="vide">{{ t('ecran.demandes.aucune') }}</p>
        } @else if (demandes().length > 0) {
          <!-- La file défile dans son cadre, jamais la page (WCAG 1.4.10) : à 1024 px, le rail ouvert, elle n'a pas toute sa largeur. -->
          <div class="ts-tableau-cadre cadre-de-la-file" tabindex="0" role="region" aria-labelledby="titre-file">
          <table class="ts-tableau file">
            <caption class="ts-lecteur-ecran">{{ t('ecran.demandes.legende', { categorie: libelleDeCategorie(categorieCourante()) }) }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.demandes.colonne.priorite') }}</th>
                <th scope="col">{{ t('ecran.demandes.colonne.usager') }}</th>
                <th scope="col">{{ t('ecran.demandes.colonne.service') }}</th>
                <th scope="col">{{ t('ecran.demandes.colonne.recue') }}</th>
                <th scope="col">{{ t('ecran.demandes.colonne.echeance') }}</th>
                <th scope="col">{{ t('ecran.demandes.colonne.etat') }}</th>
                <th scope="col">{{ t('ecran.demandes.colonne.assignation') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (demande of demandes(); track demande.identifiant) {
                <tr>
                  <td [attr.data-titre]="t('ecran.demandes.colonne.priorite')">
                    <p class="file__mots">
                      @if (demande.urgente) {
                        <span class="ts-badge ts-badge--urgente">{{ t('ecran.demandes.urgente') }}</span>
                      }
                      @if (!demande.urgente || !urgenceRedite(demande)) {
                        <span>{{ demande.priorite.libelle }}</span>
                      }
                    </p>
                  </td>
                  <td [attr.data-titre]="t('ecran.demandes.colonne.usager')">
                    <a class="file__usager" [id]="'demande-' + demande.identifiant" [routerLink]="['/demandes', demande.identifiant]">{{ demande.nomUsager }}</a>
                  </td>
                  <td [attr.data-titre]="t('ecran.demandes.colonne.service')">{{ demande.service.libelle }}</td>
                  <td [attr.data-titre]="t('ecran.demandes.colonne.recue')">{{ demande.recueA | date: 'short' }}</td>
                  <td [attr.data-titre]="t('ecran.demandes.colonne.echeance')">
                    @if (demande.echeance) {
                      {{ demande.echeance | date: 'short' }}
                      @if (demande.echue) {
                        <span class="signal">{{ t('ecran.demandes.echue') }}</span>
                      }
                    } @else {
                      {{ t('ecran.demandes.sans-echeance') }}
                    }
                  </td>
                  <td [attr.data-titre]="t('ecran.demandes.colonne.etat')">
                    {{ demande.libelleEtat }}
                    @if (demande.elementsManquants) {
                      <span class="signal">{{ t('ecran.demandes.incomplete') }}</span> {{ demande.elementsManquants }}
                    }
                  </td>
                  <td [attr.data-titre]="t('ecran.demandes.colonne.assignation')">{{ assignation(demande) }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>
        }
        @if (reste()) {
          <button type="button" class="ts-bouton ts-bouton--discret" (click)="pageSuivante()">
            {{ t('ecran.demandes.plus') }}
          </button>
        }
      </div>
    </section>
  `,
})
export class FileDesDemandes {
  protected readonly t = libellesDeLEcran(LIBELLES_DES_DEMANDES);
  protected readonly urgenceRedite = urgenceRedite;
  private readonly service$ = inject(ServiceDemandes);
  private readonly injecteur = inject(Injector);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Change quand une demande vient d'être reçue : la file se relit depuis sa première page. */
  readonly version = input(0);

  protected readonly categories = CATEGORIES();
  protected readonly categorieCourante = signal<CategorieDeFile>('OUVERTES');
  protected readonly service = signal('');
  protected readonly territoire = signal('');
  protected readonly services = signal<readonly Choix[]>([]);
  protected readonly territoires = signal<readonly Territoire[]>([]);
  protected readonly demandes = signal<readonly Demande[]>([]);
  protected readonly total = signal(0);
  protected readonly compteurs = signal<Partial<Record<CategorieDeFile, number>>>({});
  protected readonly reste = signal(false);
  protected readonly etat = signal<EtatDeLaFile>('lecture');
  private page = 0;

  /** La phrase de résultat, annoncée à chaque lecture : « 5 demande(s) affichée(s) sur 24. » */
  protected readonly resultat = computed(() =>
    this.etat() === 'lecture'
      ? this.t('ecran.demandes.chargement')
      : this.t('ecran.demandes.resultat', { affichees: this.demandes().length, total: this.total() }),
  );

  constructor() {
    void this.chargerLesFiltres();
    effect(() => {
      this.version();
      untracked(() => void this.recharger());
    });
  }

  protected libelleDeCategorie(categorie: CategorieDeFile): string {
    return this.t(CLES_DES_CATEGORIES[categorie]);
  }

  protected nombreDe(categorie: CategorieDeFile): string {
    return String(this.compteurs()[categorie] ?? 0);
  }

  protected libelleDuTerritoire(territoire: Territoire): string {
    return territoire.actif ? territoire.libelle : this.t('ecran.demandes.territoire-desactive', { libelle: territoire.libelle });
  }

  protected assignation(demande: Demande): string {
    return demande.intervenant
      ? this.t('ecran.demandes.assignee-a', { intervenant: demande.intervenant, equipe: demande.equipe.libelle })
      : this.t('ecran.demandes.non-assignee', { equipe: demande.equipe.libelle });
  }

  protected async choisir(categorie: CategorieDeFile): Promise<void> {
    this.categorieCourante.set(categorie);
    await this.recharger();
  }

  protected async filtrerParService(service: string): Promise<void> {
    this.service.set(service);
    await this.recharger();
  }

  protected async filtrerParTerritoire(territoire: string): Promise<void> {
    this.territoire.set(territoire);
    await this.recharger();
  }

  /** Relit la file depuis sa première page, filtres conservés. */
  protected async recharger(): Promise<void> {
    this.page = 0;
    await this.chargerLaFile();
  }

  /** La page suivante s'ajoute; le focus va à la première demande ajoutée, pour poursuivre la lecture là. */
  protected async pageSuivante(): Promise<void> {
    const premiereAjoutee = this.demandes().length;
    this.page += 1;
    await this.chargerLaFile();
    const demande = this.demandes()[premiereAjoutee];
    if (demande) {
      afterNextRender(
        () => this.hote.nativeElement.querySelector<HTMLElement>(`#demande-${CSS.escape(demande.identifiant)}`)?.focus(),
        { injector: this.injecteur },
      );
    }
  }

  private async chargerLaFile(): Promise<void> {
    this.etat.set('lecture');
    try {
      const [page, compteurs] = await Promise.all([
        this.service$.file(this.categorieCourante(), this.service(), this.page, this.territoire()),
        this.service$.compteurs(),
      ]);
      this.demandes.set(accumuler(this.demandes(), page));
      this.total.set(page.total);
      this.reste.set(aUnePageSuivante(page));
      this.compteurs.set(compteurs);
      this.etat.set('lue');
    } catch {
      this.reste.set(false);
      this.etat.set('erreur');
    }
  }

  private async chargerLesFiltres(): Promise<void> {
    const [services, territoires] = await Promise.all([
      this.service$.options(SERVICE_OFFERT).catch(() => []),
      this.service$.territoires(),
    ]);
    this.services.set(services);
    this.territoires.set(territoires);
  }
}

/** La clé du libellé de chaque catégorie de la file (ADR-0108). */
const CLES_DES_CATEGORIES: Readonly<Record<CategorieDeFile, keyof typeof LIBELLES_DES_DEMANDES>> = {
  OUVERTES: 'ecran.demandes.categorie.ouvertes',
  NOUVELLES: 'ecran.demandes.categorie.nouvelles',
  URGENTES: 'ecran.demandes.categorie.urgentes',
  INCOMPLETES: 'ecran.demandes.categorie.incompletes',
  ASSIGNEES: 'ecran.demandes.categorie.assignees',
  EN_ATTENTE: 'ecran.demandes.categorie.en-attente',
  ECHUES: 'ecran.demandes.categorie.echues',
};

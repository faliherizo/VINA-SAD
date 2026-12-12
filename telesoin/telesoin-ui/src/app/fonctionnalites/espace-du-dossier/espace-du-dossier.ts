import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';
import { libellesDeLEcran } from '../../noyau/libelles';
import { BandeauDeLUsager, LectureDeLIdentite } from './bandeau-de-l-usager';
import { FusionDuDossier } from './fusion-du-dossier';
import { LIBELLES_ESPACE_DU_DOSSIER } from './libelles-espace-du-dossier';
import { ecranOffert } from './routage-de-l-espace';
import { ServiceEspaceDuDossier } from './service-espace-du-dossier';

type CleDeLOnglet = keyof typeof LIBELLES_ESPACE_DU_DOSSIER & `ecran.espace-du-dossier.onglet-${string}`;

/** Un onglet de l'espace : son adresse sous `/usagers/{id}/`, son libellé, et s'il est offert à la personne. */
export interface OngletDuDossier {
  readonly chemin: string;
  readonly cle: CleDeLOnglet;
}

/** Les onglets, dans l'ordre de la maquette E05 ④; l'Aperçu, toujours offert, ouvre l'espace. */
export const ONGLETS_DU_DOSSIER: readonly OngletDuDossier[] = [
  { chemin: 'apercu', cle: 'ecran.espace-du-dossier.onglet-apercu' },
  { chemin: 'fiche', cle: 'ecran.espace-du-dossier.onglet-fiche' },
  { chemin: 'chronologie', cle: 'ecran.espace-du-dossier.onglet-chronologie' },
  { chemin: 'sante', cle: 'ecran.espace-du-dossier.onglet-sante' },
  { chemin: 'plans', cle: 'ecran.espace-du-dossier.onglet-plans' },
  { chemin: 'notes-et-formulaires', cle: 'ecran.espace-du-dossier.onglet-notes-et-formulaires' },
  { chemin: 'services', cle: 'ecran.espace-du-dossier.onglet-services' },
  { chemin: 'documents', cle: 'ecran.espace-du-dossier.onglet-documents' },
  { chemin: 'partenaires', cle: 'ecran.espace-du-dossier.onglet-partenaires' },
  { chemin: 'historique', cle: 'ecran.espace-du-dossier.onglet-historique' },
];

/** L'onglet que désigne une adresse de l'espace : le segment qui suit `/usagers/{id}/`, sans paramètres ni fragment. */
export function ongletDeLAdresse(adresse: string): string {
  const chemin = adresse.split(/[?#]/)[0] ?? '';
  return chemin.split('/')[3] ?? '';
}

/**
 * Espace de l'usager (US-569, ADR-0181, maquette E05) : un seul espace par usager, le bandeau d'identité et de
 * consignes au-dessus d'onglets qui ont chacun leur adresse.
 *
 * <p>Les onglets sont des <strong>liens de navigation</strong>, non un `tablist` ARIA : chacun est une page, que
 * l'adresse, le retour arrière et le lecteur d'écran traitent comme toute page. Un onglet dont la permission ou
 * l'écran manque n'est pas rendu — la même décision que les gardes des routes, pour ne jamais offrir un onglet qui
 * s'ouvrirait sur un refus.
 *
 * <p>Sous 600 px, les dix onglets deviennent la liste « Section du dossier », validée par un bouton : changer de page
 * au seul choix d'une option surprendrait (WCAG 3.2.2). Le bandeau complet n'y reste pas collé — il prendrait un
 * tiers de l'écran : passé hors de vue, il se réduit à une ligne collée en haut, dont la place est réservée dans le
 * flux pour qu'elle ne recouvre jamais le contenu au moment où elle paraît.
 */
@Component({
  selector: 'ts-espace-du-dossier',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, BandeauDeLUsager, FusionDuDossier],
  template: `
    <div #bandeau>
      <ts-bandeau-de-l-usager
        [usager]="identifiant()"
        [lecture]="lecture()"
        (consignesLues)="consignes.set($event)"
      />
    </div>

    <!-- Critère 19.7, US-637 (ADR-0243) : redirection d'un dossier versé, ou vue regroupée du dossier conservé. -->
    <ts-fusion-du-dossier [usager]="identifiant()" />

    <nav class="onglets" [attr.aria-label]="t('ecran.espace-du-dossier.sections-du-dossier')">
      <ul>
        @for (onglet of onglets(); track onglet.chemin) {
          <li>
            <a
              [routerLink]="['/usagers', identifiant(), onglet.chemin]"
              routerLinkActive="onglet--actif"
              ariaCurrentWhenActive="page"
              >{{ t(onglet.cle) }}</a
            >
          </li>
        }
      </ul>
    </nav>

    <form class="section" (submit)="afficherLaSection($event)">
      <label for="section-du-dossier">{{ t('ecran.espace-du-dossier.section-du-dossier') }}</label>
      <div class="section__rangee">
        <select
          id="section-du-dossier"
          class="ts-champ__controle"
          [value]="sectionChoisie()"
          (change)="choisirLaSection($any($event.target).value)"
        >
          @for (onglet of onglets(); track onglet.chemin) {
            <option [value]="onglet.chemin" [selected]="onglet.chemin === sectionChoisie()">{{ t(onglet.cle) }}</option>
          }
        </select>
        <button type="submit" class="ts-bouton">{{ t('ecran.espace-du-dossier.afficher-la-section') }}</button>
      </div>
    </form>

    <!-- Place réservée : la ligne paraît sans rien pousser ni recouvrir (maquette E05, 390 px). -->
    <div class="resume-du-dossier" [class.resume-du-dossier--visible]="!bandeauVisible()">
      <button
        type="button"
        class="resume-du-dossier__bouton"
        [attr.title]="t('ecran.espace-du-dossier.revenir-au-bandeau')"
        (click)="revenirAuBandeau()"
      >
        <span class="resume-du-dossier__nom">{{ nom() }}</span>
        @if (consignes() > 0) {
          <span aria-hidden="true">·</span>
          <span class="resume-du-dossier__consignes"><span aria-hidden="true">⚠</span> {{ resumeDesConsignes() }}</span>
        }
      </button>
    </div>

    <div class="contenu-de-l-onglet">
      <router-outlet />
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      min-width: 0;
    }

    .onglets ul {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
      border-bottom: 1px solid var(--ts-bordure);
    }

    .onglets a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      padding: 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      text-decoration: none;
      border-bottom: 3px solid transparent;
    }

    .onglets a:hover {
      color: var(--ts-texte);
      background: var(--ts-surface-survol);
    }

    /* L'onglet actif se reconnaît à sa graisse et à son trait, non à sa seule couleur (WCAG 1.4.1). */
    .onglets a.onglet--actif {
      color: var(--ts-accent-fort);
      font-weight: var(--ts-graisse-forte);
      border-bottom-color: var(--ts-accent);
    }

    .section {
      display: none;
      flex-direction: column;
      gap: var(--ts-espace-1);
    }

    .section label {
      font-weight: var(--ts-graisse-moyenne);
    }

    .section__rangee {
      display: flex;
      gap: var(--ts-espace-2);
    }

    .section select {
      flex: 1 1 auto;
      min-width: 0;
      min-height: var(--ts-cible-min);
    }

    .resume-du-dossier {
      display: none;
    }

    .contenu-de-l-onglet {
      min-width: 0;
    }

    @media (max-width: 37.5rem) {
      .onglets {
        display: none;
      }

      .section {
        display: flex;
      }

      /* Collée sous le haut de la fenêtre; sa hauteur reste réservée quand elle est cachée. */
      .resume-du-dossier {
        display: block;
        position: sticky;
        top: 0;
        z-index: 30;
        min-height: var(--ts-cible-min);
        visibility: hidden;
      }

      .resume-du-dossier--visible {
        visibility: visible;
      }

      .resume-du-dossier__bouton {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: var(--ts-espace-1) var(--ts-espace-2);
        width: 100%;
        min-height: var(--ts-cible-min);
        padding: var(--ts-espace-2) var(--ts-espace-3);
        font: inherit;
        text-align: left;
        color: var(--ts-texte);
        background: var(--ts-surface);
        border: 1px solid var(--ts-bordure);
        border-radius: var(--ts-rayon-m);
        box-shadow: var(--ts-ombre-2);
        cursor: pointer;
      }

      .resume-du-dossier__nom {
        font-weight: var(--ts-graisse-forte);
        overflow-wrap: anywhere;
      }

      .resume-du-dossier__consignes {
        color: var(--ts-vigilance);
        font-weight: var(--ts-graisse-forte);
      }
    }
  `,
})
export class EspaceDuDossier {
  protected readonly t = libellesDeLEcran(LIBELLES_ESPACE_DU_DOSSIER);
  private readonly service = inject(ServiceEspaceDuDossier);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly ecrans = inject(EcransOuverts);
  private readonly routeur = inject(Router);

  /** Alimenté par le routeur grâce à `withComponentInputBinding()`. */
  readonly identifiant = input.required<string>();

  protected readonly lecture = signal<LectureDeLIdentite>({ etat: 'chargement' });
  protected readonly consignes = signal(0);
  protected readonly bandeauVisible = signal(true);
  private readonly ongletActif = signal(ongletDeLAdresse(this.routeur.url));
  private readonly choixEnCours = signal<string | null>(null);
  private readonly bandeau = viewChild.required<ElementRef<HTMLElement>>('bandeau');

  protected readonly nom = computed(() => {
    const lecture = this.lecture();
    return lecture.etat === 'lue' ? lecture.identite.nomAffichage : '';
  });

  protected readonly resumeDesConsignes = computed(() =>
    this.consignes() === 1
      ? this.t('ecran.espace-du-dossier.une-consigne')
      : this.t('ecran.espace-du-dossier.des-consignes', { nombre: this.consignes() }),
  );

  /** Les onglets offerts à la personne : mêmes permissions que les gardes des routes (app.routes.ts). */
  protected readonly onglets = computed(() => ONGLETS_DU_DOSSIER.filter((onglet) => this.estOffert(onglet.chemin)));

  /** La section que propose la liste : le choix en cours, sinon l'onglet affiché. */
  protected readonly sectionChoisie = computed(() => this.choixEnCours() ?? this.ongletActif());

  constructor() {
    void this.ecrans.charger();
    effect(() => {
      void this.lireLIdentite(this.identifiant());
    });
    this.routeur.events
      .pipe(
        filter((evenement): evenement is NavigationEnd => evenement instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe((evenement) => {
        this.ongletActif.set(ongletDeLAdresse(evenement.urlAfterRedirects));
        this.choixEnCours.set(null);
      });
    const destruction = inject(DestroyRef);
    afterNextRender(() => destruction.onDestroy(this.observerLeBandeau()));
  }

  protected afficherLaSection(evenement: Event): void {
    evenement.preventDefault();
    void this.routeur.navigate(['/usagers', this.identifiant(), this.sectionChoisie()]);
  }

  /** Le choix dans la liste, retenu jusqu'à ce qu'on l'affiche ou qu'on change de page. */
  protected choisirLaSection(chemin: string): void {
    this.choixEnCours.set(chemin);
  }

  /** La ligne réduite ramène au bandeau complet, et y place le focus pour que la lecture reprenne de là. */
  protected revenirAuBandeau(): void {
    const region = this.bandeau().nativeElement.querySelector<HTMLElement>('[tabindex="-1"]');
    this.bandeau().nativeElement.scrollIntoView({ block: 'start' });
    region?.focus({ preventScroll: true });
  }

  /** Suit la visibilité du bandeau complet; rend la fonction qui cesse de le suivre. */
  private observerLeBandeau(): () => void {
    const observateur = new IntersectionObserver((entrees) => this.suivreLeBandeau(entrees));
    observateur.observe(this.bandeau().nativeElement);
    return () => observateur.disconnect();
  }

  protected suivreLeBandeau(entrees: readonly Pick<IntersectionObserverEntry, 'isIntersecting'>[]): void {
    const derniere = entrees.at(-1);
    if (derniere) {
      this.bandeauVisible.set(derniere.isIntersecting);
    }
  }

  private async lireLIdentite(usager: string): Promise<void> {
    this.lecture.set({ etat: 'chargement' });
    try {
      this.lecture.set({ etat: 'lue', identite: await this.service.identite(usager) });
    } catch {
      this.lecture.set({ etat: 'illisible' });
    }
  }

  /**
   * Ce qui offre chaque onglet, recopié des gardes de ses routes (app.routes.ts) et des appels exigerPermission
   * qu'elles reprennent. Un onglet absent de la table — l'Aperçu — est toujours offert.
   */
  private readonly offres: Readonly<Record<string, () => boolean>> = {
    fiche: () => this.permet('usager.fiches.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_PILOTAGE'),
    chronologie: () => this.permet('usager.chronologie.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
    historique: () => this.permet('usager.chronologie.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
    sante: () => this.permet('dossier-sante.dossier.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
    'notes-et-formulaires': () => this.permet('dossier-sante.dossier.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
    plans: () => this.permet('dossier-sante.plans.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
    documents: () =>
      this.permet('dossier-sante.pieces-jointes.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE') ||
      this.permet('usager.dossier.exporter', 'ROLE_TS_PILOTAGE'),
    services: () => this.ecranOuvert('/agenda') || this.ecranOuvert('/services-rendus'),
    partenaires: () => this.ecranOuvert('/mandats-partenaires'),
  };

  private estOffert(chemin: string): boolean {
    return this.offres[chemin]?.() ?? true;
  }

  private permet(permission: string, ...roles: readonly Role[]): boolean {
    return this.contexte.possedeLaPermission(permission, ...roles);
  }

  private ecranOuvert(chemin: string): boolean {
    return ecranOffert(this.ecrans, this.contexte, chemin);
  }
}

import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterRenderEffect,
  computed,
  effect,
  inject,
  input,
  untracked,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';

import { SiModuleOffert } from '../../noyau/si-module-offert';
import { GuideDUsage } from './guide-d-usage';
import { SectionDAide, ServiceAide } from './service-aide';
import { CITATION, LibellesDeLInterface, libellesDeLEcran, scinder } from '../../noyau/libelles';
import { LIBELLES_AIDE } from './libelles-aide';

/**
 * Mode d'emploi de l'application.
 *
 * <p>Organisé par <strong>métier</strong>, non par écran : personne ne cherche « comment utiliser
 * l'écran des tâches », on cherche « comment ouvrir un suivi » ou « comment installer un appareil
 * chez quelqu'un ». Un sommaire d'écrans se lit comme un inventaire, et ne répond à aucune
 * question.
 *
 * <p>Le guide de son propre métier vient en premier ; les autres restent lisibles — c'est ainsi
 * qu'une intervenante comprend ce que le magasinier a déjà fait, et pourquoi l'appareil n'est pas
 * encore apparié.
 *
 * <p>Le mode d'emploi est servi dans la langue de l'interface (critère 1.2, ADR-0122) et relu à chaque changement
 * de langue; une page qui n'est pas traduite s'affiche en français et l'annonce (`lang`, WCAG 3.1.2).
 *
 * <p>Chaque écran a aussi sa section (FONC-S10), rangée à part sous « Les écrans » : c'est
 * l'aide contextuelle. Le bouton « Mode d'emploi » de l'en-tête ouvre cet écran avec
 * {@code ?ecran=<chemin>}, et la section de l'écran d'où l'on vient s'affiche alors en tête, le
 * focus posé sur son titre.
 *
 * <p>La mise en service d'un appareil <em>précis</em> n'est pas ici : elle est sur la fiche du
 * modèle, à l'écran des objets connectés, où elle est déduite de ce que le modèle déclare. La
 * recopier ici en produirait une seconde version, qui dériverait de la première.
 */
@Component({
  selector: 'ts-aide',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, GuideDUsage, SiModuleOffert],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.aide.mode-d-emploi') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.aide.ce-qu-on-vient-faire-dans-l-application-metier') }}
          <a routerLink="/integration">{{ t('ecran.aide.connecter-un-appareil') }}</a> {{ t('ecran.aide.decrit-le-chemin-technique-d-une-mesure') }}
          <a routerLink="/objets-connectes">{{ t('ecran.aide.objets-connectes') }}</a>.
        </p>
      </div>
    </header>

    @if (sectionCourante(); as section) {
      <section class="ts-panneau ecran-courant" aria-labelledby="aide-ecran-courant">
        @let surLEcran = scinder(t('ecran.aide.sur-l-ecran', { section: citation }));
        @let revenir = scinder(t('ecran.aide.revenir-a-l-ecran', { section: citation }));
        <h2 id="aide-ecran-courant" class="section__titre" tabindex="-1" #titreEcranCourant>
          {{ surLEcran[0] }}<span [attr.lang]="langueDe(section)">{{ section.titre }}</span>{{ surLEcran[1] }}
        </h2>
        <p class="guide__pour-qui" [attr.lang]="langueDe(section)">{{ section.pourQui }}</p>
        <p class="guide__contenu" [attr.lang]="langueDe(section)">{{ section.contenu }}</p>
        <p class="retour">
          <a [routerLink]="section.ecran">{{ revenir[0] }}<span [attr.lang]="langueDe(section)">{{ section.titre }}</span>{{ revenir[1] }}</a>
        </p>
      </section>
    }

    <!--
      Le guide en tête, le mode d'emploi dessous.

      Qui ouvre cet écran a une question précise, pas l'envie de lire huit guides. Mettre la
      recherche après le contenu obligerait à faire défiler pour poser la question, puis à remonter
      pour lire la réponse.
    -->
    <!-- FONC-T06 : le guide répond par le module d'assistance IA; éteint, le mode d'emploi reste seul. -->
    <ts-guide-d-usage *tsSiModuleOffert="'ia-assistance'" />

    @if (service.sectionsDuMetier().length > 0) {
      <section class="ts-panneau" [attr.aria-label]="t('ecran.aide.votre-metier')">
        <h2 class="section__titre">{{ t('ecran.aide.pour-vous') }}</h2>
        @for (guide of service.sectionsDuMetier(); track guide.titre) {
          <article class="guide guide--mien" [attr.lang]="langueDe(guide)">
            <h3>{{ guide.titre }}</h3>
            <p class="guide__pour-qui">{{ guide.pourQui }}</p>
            <p class="guide__contenu">{{ guide.contenu }}</p>
          </article>
        }
      </section>
    }

    <section class="ts-panneau" [attr.aria-label]="t('ecran.aide.les-autres-metiers')">
      <h2 class="section__titre">{{ t('ecran.aide.ce-que-font-les-autres') }}</h2>
      <p class="precision">
        {{ t('ecran.aide.lisible-par-tous-et-c-est-voulu-savoir') }}
      </p>

      @for (guide of service.autresSections(); track guide.titre) {
        <details class="guide" [attr.lang]="langueDe(guide)">
          <summary>
            <strong>{{ guide.titre }}</strong>
            <span class="guide__pour-qui">{{ guide.pourQui }}</span>
          </summary>
          <p class="guide__contenu">{{ guide.contenu }}</p>
        </details>
      }
    </section>

    @if (service.ecransWeb().length > 0) {
      <section class="ts-panneau" [attr.aria-label]="t('ecran.aide.les-ecrans')">
        <h2 class="section__titre">{{ t('ecran.aide.les-ecrans') }}</h2>
        <p class="precision">
          {{ t('ecran.aide.un-ecran-a-la-fois-a-quoi-il-sert-ce-qu-on-y') }}
        </p>
        @for (ecran of service.ecransWeb(); track ecran.ecran) {
          <details class="guide" [open]="ecran.ecran === ecranDemande()" [attr.lang]="langueDe(ecran)">
            <summary>
              <strong>{{ ecran.titre }}</strong>
              <span class="guide__pour-qui">{{ ecran.pourQui }}</span>
            </summary>
            <p class="guide__contenu">{{ ecran.contenu }}</p>
          </details>
        }
      </section>
    }

    <section class="ts-panneau" [attr.aria-label]="t('ecran.aide.questions-frequentes')">
      <h2 class="section__titre">{{ t('ecran.aide.ce-qu-on-demande-souvent') }}</h2>
      <dl class="questions">
        @for (question of service.questionsCourantes(); track question.titre) {
          <div [attr.lang]="langueDe(question)">
            <dt>{{ question.titre }}</dt>
            <dd>{{ question.contenu }}</dd>
          </div>
        }
      </dl>
    </section>
  `,
  styleUrl: './aide.css',
})
export class Aide {
  protected readonly t = libellesDeLEcran(LIBELLES_AIDE);
  protected readonly service = inject(ServiceAide);
  private readonly libelles = inject(LibellesDeLInterface);
  protected readonly citation = CITATION;
  protected readonly scinder = scinder;

  /** Écran d'où l'on vient, lu du paramètre « ecran » de l'adresse (aide contextuelle). */
  readonly ecran = input<string>();

  protected readonly ecranDemande = computed(() => this.ecran() ?? null);

  protected readonly sectionCourante = computed(() =>
    this.service.sectionDeLEcran(this.ecran()),
  );

  private readonly titreEcranCourant =
    viewChild<ElementRef<HTMLElement>>('titreEcranCourant');

  /*
   * Le focus va au titre de la section de l'écran, une fois chargée : une personne au clavier ou au
   * lecteur d'écran arrive ainsi sur ce qu'elle est venue chercher, au lieu de repartir de l'en-tête.
   */
  private readonly focusSurLEcranCourant = afterRenderEffect(() => {
    this.titreEcranCourant()?.nativeElement.focus();
  });

  /** Lu à l'ouverture, puis relu dans la nouvelle langue quand la personne en change (ADR-0122). */
  private readonly chargement = effect(() => {
    this.libelles.langueServie();
    untracked(() => void this.service.charger());
  });

  /** La langue d'une section quand elle diffère de celle de l'écran (page non traduite); rien sinon. */
  protected langueDe(section: SectionDAide): string | null {
    return section.langue && section.langue !== this.libelles.langueServie() ? section.langue : null;
  }

}

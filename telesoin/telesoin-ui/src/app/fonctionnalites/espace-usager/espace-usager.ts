import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { SiModuleOffert } from '../../noyau/si-module-offert';
import { Assistant } from '../../partage/assistant';
import { Echanges } from '../../partage/echanges';
import { MaSante } from './ma-sante';
import { MesConsentements } from './mes-consentements';
import { SuiviClinique } from '../../partage/suivi-clinique';
import { Parametre } from '../../partage/modeles';
import {
  OptionDeReponse,
  QuestionADEmander,
  QuestionnaireAremplir,
  Tache,
  choixDe,
  questionsPosees,
} from '../../partage/modeles-espace';
import { ServiceEspace } from './service-espace';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_ESPACE_USAGER } from './libelles-espace-usager';
import { LIBELLES_MODELES_ESPACE } from '../../partage/libelles-modeles-espace';

/**
 * Espace de l'usager : ce qu'il a à faire aujourd'hui, et rien d'autre.
 *
 * <p>Cet écran s'adresse à une personne possiblement âgée, peu à l'aise avec le numérique, seule
 * chez elle (section 10.4 de l'avis). Il ne réutilise donc pas la densité de l'interface des
 * intervenants ; il applique cinq règles, toutes visibles dans le gabarit :
 *
 * <ul>
 *   <li><strong>une action par écran</strong> — une tâche s'ouvre, se remplit, se ferme ;</li>
 *   <li><strong>gros caractères et grandes cibles</strong> — jamais en dessous de 44 px, et le
 *       corps de texte est augmenté d'un cran par rapport à l'interface professionnelle ;</li>
 *   <li><strong>vocabulaire non technique</strong> — « Votre poids », pas « paramètre POIDS » ;</li>
 *   <li><strong>aucune donnée anxiogène</strong> — ni alerte, ni seuil, ni tendance : leur
 *       interprétation appartient à l'équipe clinique ;</li>
 *   <li><strong>confirmation explicite</strong> — après chaque envoi, l'usager sait que c'est fait.</li>
 * </ul>
 */
@Component({
  selector: 'ts-espace-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, Assistant, Echanges, SuiviClinique, MaSante, MesConsentements, SiModuleOffert, DateRegionale, RouterLink],
  template: `
    @if (service.enChargement()) {
      <p class="chargement" role="status">{{ t('ecran.espace-usager.chargement-de-votre-suivi') }}</p>
    } @else if (service.estNonAutorise()) {
      <!--
        Un refus d'accès, dit comme tel — et non comme une panne.

        On arrive ici par une adresse conservée, un lien reçu, un signet : le dossier existe, mais
        on ne l'accompagne pas. « Réessayez dans quelques minutes » serait faux, et ferait attendre
        devant un écran qui ne changera jamais. Aucun nom n'est donné : dire de qui il s'agit
        divulguerait précisément ce que le refus protège.
      -->
      <section class="ts-carte bloc">
        <h1>{{ t('ecran.espace-usager.ce-suivi-n-est-pas-le-votre') }}</h1>
        <p class="texte">
          {{ t('ecran.espace-usager.vous-n-avez-pas-acces-a-ce-dossier-c') }}
        </p>
        <a class="gros-bouton" routerLink="/accueil">{{ t('ecran.espace-usager.revenir-a-mon-accueil') }}</a>
      </section>
    } @else if (service.estIndisponible()) {
      <section class="ts-carte bloc">
        <h1>{{ t('ecran.espace-usager.votre-suivi-n-est-pas-accessible') }}</h1>
        <p class="texte">
          {{ t('ecran.espace-usager.nous-ne-parvenons-pas-a-afficher-votre-suivi') }}
        </p>
        <button type="button" class="gros-bouton" (click)="recharger()">{{ t('ecran.espace-usager.reessayer') }}</button>
      </section>
    } @else if (service.espace(); as espace) {
      <header class="bienvenue">
        <h1>{{ t('ecran.espace-usager.bonjour') }}</h1>
        @if (espace.toutEstFait) {
          <p class="texte">
            {{ t('ecran.espace-usager.vous-n-avez-rien-a-faire-pour-le-moment-merci') }}
          </p>
        } @else {
          <p class="texte">
            {{ t('ecran.espace-usager.voici-ce-qu-il-y-a-a-faire-aujourd-hui') }}
            <strong>{{ espace.taches.length }}</strong>
            {{ t(espace.taches.length > 1 ? 'ecran.espace-usager.mesures-sont-attendues' : 'ecran.espace-usager.mesure-est-attendue') }}.
          </p>
        }
      </header>

      @for (tache of espace.taches; track tache.identifiant) {
        <section class="ts-carte bloc" [class.bloc--retard]="tache.enRetard">
          <h2>{{ tache.libelle }}</h2>

          @if (tache.enRetard) {
            <p class="rappel">{{ t('ecran.espace-usager.cette-mesure-etait-attendue-vous-pouvez') }}</p>
          } @else {
            <p class="texte">{{ t('ecran.espace-usager.prevue-vers-h', { echeance: (tache.echeance | date: 'HH') }) }}</p>
          }

          @if (tacheOuverte() === tache.identifiant) {
            <div class="saisie">
              <label class="etiquette-saisie" [attr.for]="'valeur-' + tache.identifiant">
                {{ t('ecran.espace-usager.inscrivez-votre', { tache: tache.libelle.toLowerCase() }) }}
                @if (tache.unite) {
                  <span class="unite">{{ t('ecran.espace-usager.en', { unite: tache.unite }) }}</span>
                }
              </label>

              <input
                class="champ-nombre"
                [id]="'valeur-' + tache.identifiant"
                type="number"
                inputmode="decimal"
                step="0.1"
                autocomplete="off"
                [(ngModel)]="valeurSaisie"
                [attr.aria-describedby]="'aide-' + tache.identifiant"
              />
              <p class="aide" [id]="'aide-' + tache.identifiant">
                {{ t('ecran.espace-usager.utilisez-le-point-ou-la-virgule') }}
              </p>

              <div class="actions">
                <button
                  type="button"
                  class="gros-bouton"
                  [disabled]="!valeurEstValide() || service.enEnvoi()"
                  (click)="envoyerLaMesure(tache)"
                >
                  {{ t(service.enEnvoi() ? 'ecran.espace-usager.envoi' : 'ecran.espace-usager.envoyer') }}
                </button>
                <button type="button" class="gros-bouton gros-bouton--efface" (click)="fermer()">
                  {{ t('ecran.espace-usager.annuler') }}
                </button>
              </div>
            </div>
          } @else {
            <button type="button" class="gros-bouton" (click)="ouvrir(tache.identifiant)">
              {{ t('ecran.espace-usager.saisir-ma-mesure') }}
            </button>
          }
        </section>
      }

      @for (questionnaire of espace.questionnaires; track questionnaire.code) {
        <section class="ts-carte bloc">
          <h2>{{ questionnaire.titre }}</h2>

          @if (questionnaireOuvert() === questionnaire.code) {
            <form class="questionnaire" (ngSubmit)="envoyerLeQuestionnaire(questionnaire)">
              @for (question of questionsAPoser(questionnaire); track question.code) {
                <fieldset class="question">
                  <legend>
                    {{ question.libelle }}
                    @if (!question.obligatoire) {
                      <span class="facultatif">{{ t('ecran.espace-usager.facultatif') }}</span>
                    }
                  </legend>

                  @if (question.aide) {
                    <p class="question__aide">{{ question.aide }}</p>
                  }

                  @if (question.type === 'TEXTE') {
                    <textarea
                      class="champ-texte"
                      rows="3"
                      [attr.aria-label]="question.libelle"
                      [ngModel]="reponses()[question.code]"
                      [ngModelOptions]="{ standalone: true }"
                      (ngModelChange)="repondre(question.code, $event)"
                    ></textarea>
                  } @else {
                    <div class="choix">
                      @for (choix of options(question); track choix.code) {
                        <label
                          class="choix__option"
                          [class.choix__option--retenu]="reponses()[question.code] === choix.code"
                        >
                          <input
                            type="radio"
                            [name]="question.code"
                            [value]="choix.code"
                            [checked]="reponses()[question.code] === choix.code"
                            (change)="repondre(question.code, choix.code)"
                          />
                          <span>{{ choix.libelle }}</span>
                        </label>
                      }
                    </div>
                  }
                </fieldset>
              }

              <div class="actions">
                <button type="submit" class="gros-bouton" [disabled]="service.enEnvoi()">
                  {{ t(service.enEnvoi() ? 'ecran.espace-usager.envoi' : 'ecran.espace-usager.envoyer-mes-reponses') }}
                </button>
                <button type="button" class="gros-bouton gros-bouton--efface" (click)="fermer()">
                  {{ t('ecran.espace-usager.annuler') }}
                </button>
              </div>
            </form>
          } @else {
            <button type="button" class="gros-bouton" (click)="ouvrirLeQuestionnaire(questionnaire.code)">
              {{ t('ecran.espace-usager.repondre-aux-questions') }}
            </button>
          }
        </section>
      }

      @if (espace.dernieresMesures.length > 0) {
        <section class="ts-carte bloc bloc--discret">
          <h2>{{ t('ecran.espace-usager.ce-que-vous-avez-deja-transmis') }}</h2>
          <ul class="historique">
            @for (mesure of espace.dernieresMesures; track mesure.priseA + mesure.parametre) {
              <li>
                <span class="historique__libelle">{{ mesure.libelle }}</span>
                <span class="historique__valeur ts-chiffres">{{ mesure.valeur }} {{ mesure.unite }}</span>
                <span class="historique__date">{{ mesure.priseA | date: 'short' }}</span>
              </li>
            }
          </ul>
        </section>
      }

      <!--
        FONC-T06 : chaque bloc qui relève d'un autre module que l'espace de l'usager n'est inséré que
        si ce module est offert à l'établissement — absent, non grisé, comme l'onglet du menu.
        Les fiches remises (contenu éducatif) se règlent dans « ts-suivi-clinique » lui-même.
      -->
      <ts-ma-sante *tsSiModuleOffert="'dossier-sante'" [identifiant]="identifiant()" />

      <!-- Devis 16.18 (US-472) : l'usager se prononce lui-même; masqué pour toute autre personne. -->
      <ts-mes-consentements [identifiant]="identifiant()" />

      <!--
        L'aide automatisée juste au-dessus du fil, non dans un écran à part.

        Sa porte de sortie mène de toute façon ici : dès qu'une question touche la santé, elle
        passe la main à l'équipe, et le message transmis apparaît immédiatement dans les échanges
        ci-dessous. Les séparer obligerait à changer d'écran au moment précis où l'on vient de
        décider d'écrire.
      -->
      <ts-assistant *tsSiModuleOffert="'ia-assistance'" [identifiantUsager]="identifiant()" />

      <ts-echanges
        *tsSiModuleOffert="'communication'"
        [identifiantUsager]="identifiant()"
        [avecRappels]="false"
      />
      <ts-suivi-clinique [identifiantUsager]="identifiant()" [vueProfessionnelle]="false" />

      <p class="secours" role="note">
        {{ t('ecran.espace-usager.en-cas-d-urgence-composez') }} <strong>911</strong>{{ t('ecran.espace-usager.cet-espace-ne-remplace-pas-un-appel-a-votre') }}
      </p>
    }
  `,
  styles: `
    /* Corps de texte augmenté d'un cran : cet écran se lit à bout de bras, parfois sans lunettes. */
    :host {
      display: block;
      max-width: 38rem;
      margin: 0 auto;
      font-size: var(--ts-taille-l);
      line-height: 1.6;
    }

    h1 {
      font-size: var(--ts-taille-xxl);
    }

    h2 {
      font-size: var(--ts-taille-xl);
      margin-bottom: var(--ts-espace-3);
    }

    .bienvenue {
      margin-bottom: var(--ts-espace-5);
    }

    .texte,
    .chargement {
      margin: var(--ts-espace-2) 0 0;
      color: var(--ts-texte-attenue);
    }

    .bloc {
      padding: var(--ts-espace-5);
      margin-bottom: var(--ts-espace-4);
    }

    .bloc--retard {
      border-color: var(--ts-vigilance);
    }

    .bloc--discret {
      background: var(--ts-surface-attenuee);
    }

    .rappel {
      margin: 0 0 var(--ts-espace-3);
      color: var(--ts-vigilance);
      font-weight: var(--ts-graisse-moyenne);
    }

    /* Cible confortable, bien au-delà du minimum de 44 px. */
    /* Le gros bouton suit l'échéance de la mesure : sans écart, le texte le touchait (ADR-0146). */
    .gros-bouton {
      margin-top: var(--ts-espace-3);
      display: inline-flex;
      align-items: center;
      justify-content: center;
      width: 100%;
      min-height: 3.5rem;
      padding: 0 var(--ts-espace-5);
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-forte);
      color: var(--ts-texte-inverse);
      background: var(--ts-accent);
      border: 2px solid var(--ts-accent);
      border-radius: var(--ts-rayon-m);
      cursor: pointer;
    }

    .gros-bouton:hover:not(:disabled) {
      background: var(--ts-accent-fort);
      border-color: var(--ts-accent-fort);
    }

    .gros-bouton:disabled {
      opacity: 0.55;
      cursor: not-allowed;
    }

    .gros-bouton--efface {
      color: var(--ts-texte);
      background: transparent;
      border-color: var(--ts-bordure-forte);
    }

    .gros-bouton--efface:hover {
      background: var(--ts-surface-survol);
    }

    .saisie {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .etiquette-saisie {
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-moyenne);
    }

    .unite {
      color: var(--ts-texte-attenue);
    }

    .champ-nombre {
      width: 100%;
      min-height: 3.5rem;
      padding: 0 var(--ts-espace-4);
      font-size: var(--ts-taille-xxl);
      font-variant-numeric: tabular-nums;
      text-align: center;
      background: var(--ts-surface);
      border: 2px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
    }

    .champ-texte {
      width: 100%;
      padding: var(--ts-espace-3);
      font-size: var(--ts-taille-m);
      background: var(--ts-surface);
      border: 2px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      resize: vertical;
    }

    .aide {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .actions {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    .question {
      margin: 0 0 var(--ts-espace-5);
      padding: 0;
      border: none;
    }

    .question__aide {
      margin: 0 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      max-width: 60ch;
    }

    .question legend {
      padding: 0;
      margin-bottom: var(--ts-espace-3);
      font-weight: var(--ts-graisse-moyenne);
    }

    .facultatif {
      font-weight: var(--ts-graisse-normale);
      color: var(--ts-texte-discret);
    }

    .choix {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    /* L'étiquette entière est cliquable : viser un petit rond est difficile avec un tremblement. */
    .choix__option {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-3);
      min-height: 3.25rem;
      padding: 0 var(--ts-espace-4);
      background: var(--ts-surface);
      border: 2px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      cursor: pointer;
    }

    .choix__option--retenu {
      border-color: var(--ts-accent);
      background: var(--ts-accent-doux);
    }

    .choix__option input {
      width: 1.5rem;
      height: 1.5rem;
      accent-color: var(--ts-accent);
    }

    .historique {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    .historique li {
      display: flex;
      align-items: baseline;
      gap: var(--ts-espace-3);
    }

    .historique__valeur {
      font-weight: var(--ts-graisse-forte);
    }

    .historique__date {
      margin-left: auto;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-discret);
    }

    .secours {
      padding: var(--ts-espace-4);
      font-size: var(--ts-taille-m);
      color: var(--ts-texte-attenue);
      text-align: center;
      border-top: 1px solid var(--ts-bordure);
    }
  `,
})
export class EspaceUsager {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_ESPACE_USAGER, ...LIBELLES_MODELES_ESPACE });
  /** Alimenté par le routeur grâce à `withComponentInputBinding()`. */
  readonly identifiant = input.required<string>();

  protected readonly service = inject(ServiceEspace);

  protected valeurSaisie: number | null = null;

  private readonly tacheEnCours = signal<string | null>(null);
  private readonly questionnaireEnCours = signal<string | null>(null);
  private readonly reponsesEnCours = signal<Record<string, string>>({});

  protected readonly tacheOuverte = this.tacheEnCours.asReadonly();
  protected readonly questionnaireOuvert = this.questionnaireEnCours.asReadonly();
  protected readonly reponses = this.reponsesEnCours.asReadonly();

  /**
   * Questions à poser maintenant, au vu de ce qui est déjà coché.
   *
   * <p>Une question de relance apparaît dès que la réponse qui l'appelle est cochée, et disparaît
   * si l'usager se ravise. Poser à tout le monde les mêmes vingt questions est le meilleur moyen
   * qu'un questionnaire ne soit pas rempli ; et une question sans objet à laquelle on répond quand
   * même produit une donnée fausse.
   */
  protected questionsAPoser(
    questionnaire: QuestionnaireAremplir,
  ): readonly QuestionADEmander[] {
    return questionsPosees(questionnaire.questions, this.reponsesEnCours());
  }

  constructor() {
    effect(() => {
      void this.service.charger(this.identifiant());
    });
  }

  protected options(question: QuestionADEmander): readonly OptionDeReponse[] {
    return choixDe(question, this.t);
  }

  protected valeurEstValide(): boolean {
    return this.valeurSaisie !== null && !Number.isNaN(this.valeurSaisie) && this.valeurSaisie > 0;
  }

  protected ouvrir(identifiantTache: string): void {
    this.valeurSaisie = null;
    this.questionnaireEnCours.set(null);
    this.tacheEnCours.set(identifiantTache);
  }

  protected ouvrirLeQuestionnaire(code: string): void {
    this.tacheEnCours.set(null);
    this.reponsesEnCours.set({});
    this.questionnaireEnCours.set(code);
  }

  protected fermer(): void {
    this.tacheEnCours.set(null);
    this.questionnaireEnCours.set(null);
    this.valeurSaisie = null;
  }

  protected repondre(codeQuestion: string, valeur: string): void {
    this.reponsesEnCours.update((reponses) => ({ ...reponses, [codeQuestion]: valeur }));
  }

  protected async envoyerLaMesure(tache: Tache): Promise<void> {
    if (!this.valeurEstValide()) {
      return;
    }
    const transmise = await this.service.transmettreUneMesure(
      this.identifiant(),
      tache.parametre as Parametre,
      this.valeurSaisie as number,
    );
    if (transmise) {
      this.fermer();
    }
  }

  protected async envoyerLeQuestionnaire(questionnaire: QuestionnaireAremplir): Promise<void> {
    const transmis = await this.service.transmettreUnQuestionnaire(
      this.identifiant(),
      questionnaire.code,
      this.reponses(),
    );
    if (transmis) {
      this.fermer();
    }
  }

  protected recharger(): void {
    void this.service.charger(this.identifiant());
  }
}

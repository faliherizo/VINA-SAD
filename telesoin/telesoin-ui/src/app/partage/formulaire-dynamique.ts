import { NgTemplateOutlet } from '@angular/common';
import { DateRegionale } from '../noyau/formats-regionaux';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';

import {
  QuestionSaisie,
  SectionSaisie,
  ValidationSaisie,
} from '../fonctionnalites/questionnaires/service-questionnaires';
import { Anomalie, evaluerFormulaire } from './evaluation-formulaire';
import { lireJour } from './expressions';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_EVALUATION_FORMULAIRE } from './libelles-evaluation-formulaire';
import { LIBELLES_FORMULAIRE_DYNAMIQUE } from './libelles-formulaire-dynamique';

/** Un formulaire publié, tel que le serveur le décrit : la version fait foi, l'écran ne l'invente pas. */
export interface FormulairePublie {
  readonly code: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly questions: readonly QuestionSaisie[];
  readonly sections?: readonly SectionSaisie[] | null;
  readonly validations?: readonly ValidationSaisie[] | null;
}

/** D'où vient une réponse préremplie (critère 4.4) : la source, la valeur lue et sa date. */
export interface OrigineAffichee {
  readonly source: string;
  readonly libelle: string;
  readonly valeurLue: string;
  readonly dateDeLaDonnee: string;
}

/**
 * Questions effectivement posées, au vu des réponses : même règle que le domaine
 * ({@code VersionQuestionnaire.questionsPosees}). Une réponse donnée à une question ensuite masquée
 * n'appelle plus rien — sans quoi l'écran afficherait une branche que le serveur refusera.
 */
export function questionsPosees(
  questions: readonly QuestionSaisie[],
  reponses: Readonly<Record<string, string>>,
): readonly QuestionSaisie[] {
  const posees = new Set(
    evaluerFormulaire({ questions }, reponses, aujourdhuiLocal()).posees,
  );
  return questions.filter((question) => posees.has(question.code));
}

function aujourdhuiLocal(): number {
  const maintenant = new Date();
  const iso = `${maintenant.getFullYear()}-${String(maintenant.getMonth() + 1).padStart(2, '0')}-${String(
    maintenant.getDate(),
  ).padStart(2, '0')}`;
  return (lireJour(iso) as { valeur: number }).valeur;
}

/** Un bloc de rendu : des questions hors section, une section simple, ou un groupe répétable. */
interface Bloc {
  readonly cle: string;
  readonly section: SectionSaisie | null;
  readonly questions: readonly QuestionSaisie[];
}

const RANG = /^(.+)\[([0-9]{1,3})\]$/;

/**
 * Rendu générique d'un formulaire publié (DYN-07, lot A3) : chaque type a son contrôle, les sections
 * regroupent, les groupes répétables s'ajoutent ligne à ligne, les conditions et les calculs
 * s'évaluent à la frappe avec le même évaluateur que le serveur ({@link evaluerFormulaire}), et les
 * validations croisées s'affichent sous le champ qu'elles désignent, reliées par
 * {@code aria-describedby}. Seules les réponses aux questions posées partent au serveur — qui refait
 * de toute façon tout le calcul.
 */
@Component({
  selector: 'ts-formulaire-dynamique',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, NgTemplateOutlet],
  template: `
    <form class="formulaire" (submit)="soumettre($event)" novalidate>
      @if (tentative() && anomalies().length > 0) {
        <div class="erreurs" role="alert" [id]="prefixe() + '-erreurs'">
          @if (manquantes().length > 0) {
            <p>
              {{ t('ecran.formulaire-dynamique.reponse-attendue') }}
              @for (libelle of manquantes(); track $index; let dernier = $last) {
                {{ libelle }}{{ dernier ? '.' : ',' }}
              }
            </p>
          }
          @if (autresAnomalies().length > 0) {
            <ul>
              @for (anomalie of autresAnomalies(); track $index) {
                <li><a [href]="'#' + identifiant(anomalie.cle)">{{ anomalie.message }}</a></li>
              }
            </ul>
          }
        </div>
      }
      @for (bloc of blocs(); track bloc.cle) {
        @if (bloc.section === null) {
          @for (question of bloc.questions; track question.code) {
            <ng-container
              *ngTemplateOutlet="champ; context: { $implicit: question, cle: question.code }"
            />
          }
        } @else if (!bloc.section.repetable) {
          <fieldset class="section">
            <legend>{{ bloc.section.libelle }}</legend>
            @for (question of bloc.questions; track question.code) {
              <ng-container
                *ngTemplateOutlet="champ; context: { $implicit: question, cle: question.code }"
              />
            }
          </fieldset>
        } @else {
          <fieldset class="section">
            <legend>{{ bloc.section.libelle }}</legend>
            @for (rang of rangsDe(bloc.section); track rang) {
              <fieldset class="ligne">
                <legend>{{ t('ecran.formulaire-dynamique.ligne', { section: bloc.section.libelle, rang }) }}</legend>
                @for (question of bloc.questions; track question.code) {
                  <ng-container
                    *ngTemplateOutlet="
                      champ;
                      context: { $implicit: question, cle: question.code + '[' + rang + ']' }
                    "
                  />
                }
                <button
                  type="button"
                  class="ts-bouton"
                  (click)="retirerLaLigne(bloc.section, rang)"
                >
                  {{ t('ecran.formulaire-dynamique.retirer-la-ligne', { rang }) }}
                </button>
              </fieldset>
            }
            <button
              type="button"
              class="ts-bouton"
              [disabled]="rangsDe(bloc.section).length >= bloc.section.maximum"
              (click)="ajouterUneLigne(bloc.section)"
            >
              {{ t('ecran.formulaire-dynamique.ajouter-une-ligne', { section: bloc.section.libelle }) }}
            </button>
          </fieldset>
        }
      }
      <button type="submit" class="ts-bouton ts-bouton--principal">{{ libelleEnvoi() ?? t('ecran.formulaire-dynamique.enregistrer-la-fiche') }}</button>

      <ng-template #champ let-question let-cle="cle">
        @if (estPosee(cle)) {
          @switch (question.type) {
            @case ('CALCUL') {
              <div class="ts-champ calcul">
                <span class="ts-champ__intitule" [id]="identifiant(cle) + '-intitule'">{{
                  question.libelle
                }}</span>
                <output
                  [id]="identifiant(cle)"
                  [attr.aria-labelledby]="identifiant(cle) + '-intitule'"
                  [attr.aria-describedby]="decrit(question, cle)"
                  >{{ calcule(cle) || t('ecran.formulaire-dynamique.non-calculable-pour-l-instant') }}</output
                >
                <ng-container *ngTemplateOutlet="suite; context: { $implicit: question, cle: cle }" />
              </div>
            }
            @case ('TEXTE') {
              <div class="ts-champ">
                <label class="ts-champ__intitule" [for]="identifiant(cle)">
                  {{ question.libelle }}{{ (question.obligatoire ? ' ' + t('ecran.formulaire-dynamique.obligatoire') : '') }}
                </label>
                <textarea
                  class="ts-champ__controle"
                  rows="3"
                  [id]="identifiant(cle)"
                  [attr.aria-describedby]="decrit(question, cle)"
                  [attr.aria-invalid]="enErreur(cle) ? 'true' : null"
                  [value]="valeur(cle)"
                  (input)="repondre(cle, $event)"
                ></textarea>
                <ng-container *ngTemplateOutlet="suite; context: { $implicit: question, cle: cle }" />
              </div>
            }
            @case ('NUMERIQUE') {
              <div class="ts-champ">
                <label class="ts-champ__intitule" [for]="identifiant(cle)">
                  {{ question.libelle }}{{ (question.obligatoire ? ' ' + t('ecran.formulaire-dynamique.obligatoire') : '') }}
                </label>
                <input
                  type="text"
                  inputmode="decimal"
                  class="ts-champ__controle"
                  [id]="identifiant(cle)"
                  [attr.aria-describedby]="decrit(question, cle)"
                  [attr.aria-invalid]="enErreur(cle) ? 'true' : null"
                  [value]="valeur(cle)"
                  (input)="repondre(cle, $event)"
                />
                <ng-container *ngTemplateOutlet="suite; context: { $implicit: question, cle: cle }" />
              </div>
            }
            @case ('DATE') {
              <div class="ts-champ">
                <label class="ts-champ__intitule" [for]="identifiant(cle)">
                  {{ question.libelle }}{{ (question.obligatoire ? ' ' + t('ecran.formulaire-dynamique.obligatoire') : '') }}
                </label>
                <input
                  type="date"
                  class="ts-champ__controle"
                  [id]="identifiant(cle)"
                  [attr.aria-describedby]="decrit(question, cle)"
                  [attr.aria-invalid]="enErreur(cle) ? 'true' : null"
                  [value]="valeur(cle)"
                  (input)="repondre(cle, $event)"
                />
                <ng-container *ngTemplateOutlet="suite; context: { $implicit: question, cle: cle }" />
              </div>
            }
            @case ('CHOIX_MULTIPLE') {
              <fieldset
                class="groupe"
                [id]="identifiant(cle)"
                [attr.aria-describedby]="decrit(question, cle)"
                [attr.aria-invalid]="enErreur(cle) ? 'true' : null"
              >
                <legend>{{ question.libelle }}{{ (question.obligatoire ? ' ' + t('ecran.formulaire-dynamique.obligatoire') : '') }}</legend>
                @for (option of question.choix; track option.code) {
                  <label class="option">
                    <input
                      type="checkbox"
                      [name]="identifiant(cle)"
                      [value]="option.code"
                      [checked]="estCoche(cle, option.code)"
                      (change)="basculer(cle, option.code, $event)"
                    />
                    {{ option.libelle }}
                  </label>
                }
                <ng-container *ngTemplateOutlet="suite; context: { $implicit: question, cle: cle }" />
              </fieldset>
            }
            @default {
              <fieldset
                class="groupe"
                [id]="identifiant(cle)"
                [attr.aria-describedby]="decrit(question, cle)"
                [attr.aria-invalid]="enErreur(cle) ? 'true' : null"
              >
                <legend>{{ question.libelle }}{{ (question.obligatoire ? ' ' + t('ecran.formulaire-dynamique.obligatoire') : '') }}</legend>
                @for (option of options(question); track option.code) {
                  <label class="option">
                    <input
                      type="radio"
                      [name]="identifiant(cle)"
                      [value]="option.code"
                      [checked]="valeur(cle) === option.code"
                      (change)="repondre(cle, $event)"
                    />
                    {{ option.libelle }}
                  </label>
                }
                <ng-container *ngTemplateOutlet="suite; context: { $implicit: question, cle: cle }" />
              </fieldset>
            }
          }
        }
      </ng-template>

      <ng-template #suite let-question let-cle="cle">
        @if (question.aide) {
          <p class="aide" [id]="identifiant(cle) + '-aide'">{{ question.aide }}</p>
        }
        @if (origineIntacte(cle); as origine) {
          <p class="provenance" [id]="identifiant(cle) + '-provenance'">
            {{ t('ecran.formulaire-dynamique.prerempli-depuis-donnee', { origine: origine.libelle, dateDeLaDonnee: (origine.dateDeLaDonnee | date: 'd MMMM y, HH:mm') }) }}
          </p>
        }
        @if (erreurDe(cle); as message) {
          <p class="erreur" [id]="identifiant(cle) + '-erreur'">{{ message }}</p>
        }
      </ng-template>
    </form>
  `,
  styles: `
    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    .section,
    .ligne {
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      margin: 0;
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    .section > legend,
    .ligne > legend {
      font-weight: 700;
      padding: 0 var(--ts-espace-1);
    }
    .groupe {
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      margin: 0;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      min-width: 0;
    }
    .groupe legend {
      font-weight: 600;
      padding: 0 var(--ts-espace-1);
    }
    .option {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 2.75rem;
    }
    .option input {
      inline-size: 1.5rem;
      block-size: 1.5rem;
    }
    .aide,
    .provenance,
    .erreur {
      margin: 0;
      flex-basis: 100%;
    }
    .aide,
    .provenance {
      color: var(--ts-texte-attenue);
    }
    .erreur {
      color: var(--ts-critique);
      font-weight: 600;
    }
    .calcul output {
      font-weight: 700;
      overflow-wrap: anywhere;
    }
    .erreurs {
      border: 2px solid var(--ts-critique);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      overflow-wrap: anywhere;
    }
    .erreurs p,
    .erreurs ul {
      margin: 0;
    }
    .erreurs a {
      display: inline-block;
      min-height: 2.75rem;
      line-height: 2.75rem;
    }
    button {
      justify-self: start;
      min-height: 2.75rem;
      max-width: 100%;
      white-space: normal;
    }
  `,
})
export class FormulaireDynamique {
  protected readonly t = libellesDeLEcran(LIBELLES_FORMULAIRE_DYNAMIQUE);
  /** Les anomalies de la saisie, dans la langue de l'écran (ADR-0122). */
  private readonly tEvaluation = libellesDeLEcran(LIBELLES_EVALUATION_FORMULAIRE, { annonce: false });
  readonly formulaire = input.required<FormulairePublie>();
  readonly libelleEnvoi = input<string>();
  /** Réponses au départ : préremplies à l'ouverture, ou celles d'une saisie reprise. */
  readonly reponsesInitiales = input<Readonly<Record<string, string>>>({});
  readonly origines = input<Readonly<Record<string, OrigineAffichee>>>({});
  /** Date du jour (AAAA-MM-JJ) que les expressions lisent; celle du poste à défaut. */
  readonly aujourdhui = input<string | null>(null);
  readonly soumis = output<Record<string, string>>();
  /** Chaque modification, avec toutes les réponses — c'est ce que la sauvegarde automatique enregistre. */
  readonly modifie = output<Record<string, string>>();

  protected readonly reponses = signal<Record<string, string>>({});
  protected readonly lignes = signal<Record<string, number>>({});
  protected readonly tentative = signal(false);

  private readonly jour = computed(() => {
    const lu = lireJour(this.aujourdhui());
    return lu.nature === 'jour' ? lu.valeur : aujourdhuiLocal();
  });

  /** Les réponses, plus une clé vide par ligne affichée : une ligne vide se montre et s'évalue. */
  private readonly reponsesAffichees = computed(() => {
    // Évaluées telles qu'elles partiront : sans espaces de bord, comme le serveur les retient.
    const affichees: Record<string, string> = Object.fromEntries(
      Object.entries(this.reponses()).map(([cle, valeur]) => [cle, valeur.trim()]),
    );
    for (const bloc of this.blocs()) {
      if (bloc.section?.repetable) {
        const premiere = bloc.questions[0].code;
        for (const rang of this.rangsDe(bloc.section)) {
          affichees[`${premiere}[${rang}]`] ??= '';
        }
      }
    }
    return affichees;
  });

  protected readonly evaluation = computed(() =>
    evaluerFormulaire(this.formulaire(), this.reponsesAffichees(), this.jour(), this.tEvaluation),
  );
  private readonly posees = computed(() => new Set(this.evaluation().posees));
  /**
   * Une réponse restée dans une branche ensuite masquée n'est pas une faute de l'intervenante : elle
   * ne part pas au serveur (seules les questions posées sont envoyées), comme la saisie progressive
   * ne la retient pas à la finalisation.
   */
  protected readonly anomalies = computed(() =>
    this.evaluation().anomalies.filter((anomalie) => anomalie.nature !== 'HORS_PARCOURS'),
  );
  protected readonly manquantes = computed(() =>
    this.anomalies()
      .filter((anomalie) => anomalie.nature === 'MANQUANTE')
      .map((anomalie) => this.libelleDe(anomalie)),
  );
  protected readonly autresAnomalies = computed(() =>
    this.anomalies().filter((anomalie) => anomalie.nature !== 'MANQUANTE'),
  );

  protected readonly blocs = computed<readonly Bloc[]>(() => {
    const sections = new Map((this.formulaire().sections ?? []).map((section) => [section.code, section]));
    const blocs: { cle: string; section: SectionSaisie | null; questions: QuestionSaisie[] }[] = [];
    for (const question of this.formulaire().questions) {
      const section = question.section ? (sections.get(question.section) ?? null) : null;
      const dernier = blocs.at(-1);
      if (dernier && dernier.section !== null && dernier.section === section) {
        dernier.questions.push(question);
      } else if (dernier && dernier.section === null && section === null) {
        dernier.questions.push(question);
      } else {
        blocs.push({ cle: section?.code ?? `hors-${question.code}`, section, questions: [question] });
      }
    }
    return blocs;
  });

  constructor() {
    effect(() => {
      const initiales = { ...this.reponsesInitiales() };
      untracked(() => {
        this.reponses.set(initiales);
        this.lignes.set(this.lignesDepuis(initiales));
        this.tentative.set(false);
      });
    });
  }

  protected prefixe(): string {
    return this.formulaire().code.toLowerCase();
  }

  /** Identifiant d'un champ : « CODE[2] » devient « code-2 », pour rester un identifiant valide. */
  protected identifiant(cle: string): string {
    return `${this.prefixe()}-${cle.toLowerCase().replace(/[^a-z0-9_-]+/g, '-').replace(/-+$/, '')}`;
  }

  protected estPosee(cle: string): boolean {
    return this.posees().has(cle);
  }

  protected valeur(cle: string): string {
    return this.reponses()[cle] ?? '';
  }

  protected calcule(cle: string): string {
    return this.evaluation().calculs[cle] ?? '';
  }

  protected rangsDe(section: SectionSaisie): number[] {
    const nombre = this.lignes()[section.code] ?? 1;
    return Array.from({ length: nombre }, (_, indice) => indice + 1);
  }

  protected options(question: QuestionSaisie): readonly { code: string; libelle: string }[] {
    return question.type === 'OUI_NON'
      ? [
          { code: 'OUI', libelle: this.t('ecran.formulaire-dynamique.oui') },
          { code: 'NON', libelle: this.t('ecran.formulaire-dynamique.non') },
        ]
      : question.choix;
  }

  protected origineIntacte(cle: string): OrigineAffichee | null {
    const origine = this.origines()[cle];
    return origine && origine.valeurLue === this.valeur(cle) ? origine : null;
  }

  protected erreurDe(cle: string): string | null {
    if (!this.tentative()) {
      return null;
    }
    const anomalie = this.anomalies().find((candidate) => candidate.cle === cle);
    return anomalie ? anomalie.message : null;
  }

  protected enErreur(cle: string): boolean {
    return this.erreurDe(cle) !== null;
  }

  protected decrit(question: QuestionSaisie, cle: string): string | null {
    const parties = [
      question.aide ? `${this.identifiant(cle)}-aide` : null,
      this.origineIntacte(cle) ? `${this.identifiant(cle)}-provenance` : null,
      this.enErreur(cle) ? `${this.identifiant(cle)}-erreur` : null,
    ].filter((partie): partie is string => partie !== null);
    return parties.length > 0 ? parties.join(' ') : null;
  }

  protected estCoche(cle: string, code: string): boolean {
    return this.valeur(cle)
      .split(',')
      .map((partie) => partie.trim())
      .includes(code);
  }

  protected repondre(cle: string, evenement: Event): void {
    this.fixer(cle, (evenement.target as HTMLInputElement).value);
  }

  protected basculer(cle: string, code: string, evenement: Event): void {
    const coche = (evenement.target as HTMLInputElement).checked;
    const codes = this.valeur(cle)
      .split(',')
      .map((partie) => partie.trim())
      .filter((partie) => partie.length > 0 && partie !== code);
    if (coche) {
      codes.push(code);
    }
    const ordre = (this.formulaire().questions.find((question) => question.code === cle.replace(RANG, '$1'))
      ?.choix ?? []).map((option) => option.code);
    codes.sort((a, b) => ordre.indexOf(a) - ordre.indexOf(b));
    this.fixer(cle, codes.join(','));
  }

  protected ajouterUneLigne(section: SectionSaisie): void {
    this.lignes.update((lignes) => ({
      ...lignes,
      [section.code]: Math.min(section.maximum, (lignes[section.code] ?? 1) + 1),
    }));
  }

  /** Retire une ligne et renumérote les suivantes : le rang d'une ligne reste celui qu'elle affiche. */
  protected retirerLaLigne(section: SectionSaisie, rang: number): void {
    const codes = new Set(
      this.formulaire()
        .questions.filter((question) => question.section === section.code)
        .map((question) => question.code),
    );
    const suivantes: Record<string, string> = {};
    for (const [cle, valeur] of Object.entries(this.reponses())) {
      const repetee = RANG.exec(cle);
      if (!repetee || !codes.has(repetee[1])) {
        suivantes[cle] = valeur;
        continue;
      }
      const ligne = Number(repetee[2]);
      if (ligne !== rang) {
        suivantes[ligne > rang ? `${repetee[1]}[${ligne - 1}]` : cle] = valeur;
      }
    }
    this.lignes.update((lignes) => ({
      ...lignes,
      [section.code]: Math.max(1, (lignes[section.code] ?? 1) - 1),
    }));
    this.reponses.set(suivantes);
    this.modifie.emit(this.nonVides());
  }

  protected soumettre(evenement: Event): void {
    evenement.preventDefault();
    this.tentative.set(true);
    if (this.anomalies().length > 0) {
      return;
    }
    const envoyees: Record<string, string> = {};
    const calculees = new Set(
      this.formulaire()
        .questions.filter((question) => question.type === 'CALCUL')
        .map((question) => question.code),
    );
    for (const cle of this.evaluation().posees) {
      const valeur = (this.reponses()[cle] ?? '').trim();
      if (valeur && !calculees.has(cle.replace(RANG, '$1'))) {
        envoyees[cle] = valeur;
      }
    }
    this.soumis.emit(envoyees);
  }

  /** Après un enregistrement, la saisie repart d'une page blanche. */
  reinitialiser(): void {
    this.reponses.set({});
    this.lignes.set({});
    this.tentative.set(false);
  }

  private fixer(cle: string, valeur: string): void {
    this.reponses.update((courantes) => ({ ...courantes, [cle]: valeur }));
    this.modifie.emit(this.nonVides());
  }

  private nonVides(): Record<string, string> {
    return Object.fromEntries(
      Object.entries(this.reponses()).filter(([, valeur]) => valeur.trim().length > 0),
    );
  }

  private lignesDepuis(reponses: Readonly<Record<string, string>>): Record<string, number> {
    const lignes: Record<string, number> = {};
    const sectionDe = new Map(
      this.formulaire().questions.map((question) => [question.code, question.section ?? null]),
    );
    for (const cle of Object.keys(reponses)) {
      const repetee = RANG.exec(cle);
      const section = repetee ? sectionDe.get(repetee[1]) : null;
      if (repetee && section) {
        lignes[section] = Math.max(lignes[section] ?? 1, Number(repetee[2]));
      }
    }
    return lignes;
  }

  private libelleDe(anomalie: Anomalie): string {
    const base = anomalie.cle.replace(RANG, '$1');
    const rang = RANG.exec(anomalie.cle)?.[2];
    const libelle = this.formulaire().questions.find((question) => question.code === base)?.libelle ?? base;
    return rang ? this.t('ecran.formulaire-dynamique.ligne-2', { libelle, rang }) : libelle;
  }
}

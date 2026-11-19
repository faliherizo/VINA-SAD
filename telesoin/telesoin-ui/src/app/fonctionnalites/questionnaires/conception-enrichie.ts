import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';

import { FormulaireDynamique } from '../../partage/formulaire-dynamique';
import {
  Dimension,
  ServiceFormulairesEnrichis,
  VueEssai,
} from './service-formulaires-enrichis';
import { ApplicabiliteSaisie, VueBrouillon, VueVersion } from './service-questionnaires';

interface SectionEditable {
  code: string;
  libelle: string;
  repetable: boolean;
  maximum: number;
}

interface ValidationEditable {
  code: string;
  expression: string;
  message: string;
  codeQuestion: string;
}

const DIMENSIONS: readonly { readonly cle: Dimension; readonly libelle: string }[] = [
  { cle: 'professions', libelle: 'Professions' },
  { cle: 'roles', libelle: 'Rôles' },
  { cle: 'services', libelle: 'Services' },
  { cle: 'programmes', libelle: 'Programmes' },
  { cle: 'territoires', libelle: 'Territoires' },
  { cle: 'contextes', libelle: "Contextes d'intervention" },
];

type Selection = Record<Dimension, readonly string[]>;

const AUCUNE: Selection = {
  professions: [],
  roles: [],
  services: [],
  programmes: [],
  territoires: [],
  contextes: [],
};

/**
 * Conception enrichie d'un formulaire (lot A3, ADR-0032) : sections et validations croisées
 * (critère 4.3), règle d'applicabilité (4.9), essai en bac à sable et retrait daté d'une version
 * (4.10).
 *
 * <p>Comme l'éditeur d'origine, l'écran n'anticipe aucune règle : la structure se vérifie à l'essai
 * et à la publication, et le serveur dit ce qui ne va pas.
 */
@Component({
  selector: 'ts-conception-enrichie',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormulaireDynamique],
  template: `
    <section class="enrichie" [attr.aria-labelledby]="p() + '-titre-structure'">
      <h3 [id]="p() + '-titre-structure'">Sections et validations croisées</h3>
      <p class="precision">
        Une section regroupe des questions qui se suivent; répétable, elle se remplit autant de fois
        qu'il le faut (une ligne par plaie, par médicament). Une validation croisée dit ce qui doit
        être vrai entre plusieurs réponses, et quoi corriger sinon.
      </p>

      @for (section of sections(); track $index; let rang = $index) {
        <fieldset class="ligne">
          <legend>Section {{ rang + 1 }}</legend>
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="p() + '-section-code-' + rang">Code</label>
            <input
              type="text"
              class="ts-champ__controle"
              [id]="p() + '-section-code-' + rang"
              [value]="section.code"
              (input)="majSection(rang, 'code', $event)"
            />
          </div>
          <div class="ts-champ large">
            <label class="ts-champ__intitule" [for]="p() + '-section-libelle-' + rang">Intitulé</label>
            <input
              type="text"
              class="ts-champ__controle"
              [id]="p() + '-section-libelle-' + rang"
              [value]="section.libelle"
              (input)="majSection(rang, 'libelle', $event)"
            />
          </div>
          <label class="case">
            <input
              type="checkbox"
              [checked]="section.repetable"
              (change)="majRepetable(rang, $event)"
            />
            <span>Répétable</span>
          </label>
          @if (section.repetable) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="p() + '-section-maximum-' + rang">
                Lignes au plus (1 à 50)
              </label>
              <input
                type="number"
                min="1"
                max="50"
                class="ts-champ__controle"
                [id]="p() + '-section-maximum-' + rang"
                [value]="section.maximum"
                (input)="majMaximum(rang, $event)"
              />
            </div>
          }
          <button type="button" class="ts-bouton ts-bouton--secondaire" (click)="retirerSection(rang)">
            Retirer la section {{ rang + 1 }}
          </button>
        </fieldset>
      }
      <button
        type="button"
        class="ts-bouton ts-bouton--secondaire"
        [id]="p() + '-ajouter-section'"
        (click)="ajouterSection()"
      >
        Ajouter une section
      </button>

      @for (validation of validations(); track $index; let rang = $index) {
        <fieldset class="ligne">
          <legend>Validation croisée {{ rang + 1 }}</legend>
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="p() + '-validation-code-' + rang">Code</label>
            <input
              type="text"
              class="ts-champ__controle"
              [id]="p() + '-validation-code-' + rang"
              [value]="validation.code"
              (input)="majValidation(rang, 'code', $event)"
            />
          </div>
          <div class="ts-champ large">
            <label class="ts-champ__intitule" [for]="p() + '-validation-expression-' + rang">
              Ce qui doit être vrai (expression)
            </label>
            <input
              type="text"
              class="ts-champ__controle"
              [id]="p() + '-validation-expression-' + rang"
              [value]="validation.expression"
              (input)="majValidation(rang, 'expression', $event)"
              [attr.aria-describedby]="p() + '-validation-aide-' + rang"
            />
            <span class="ts-champ__aide" [id]="p() + '-validation-aide-' + rang">
              Par exemple « FIN &gt;= DEBUT ». Une réponse manquante ne déclenche rien.
            </span>
          </div>
          <div class="ts-champ large">
            <label class="ts-champ__intitule" [for]="p() + '-validation-message-' + rang">
              Message : ce qu'il faut corriger
            </label>
            <input
              type="text"
              class="ts-champ__controle"
              [id]="p() + '-validation-message-' + rang"
              [value]="validation.message"
              (input)="majValidation(rang, 'message', $event)"
            />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="p() + '-validation-question-' + rang">
              Affiché sous la question
            </label>
            <select
              class="ts-champ__controle"
              [id]="p() + '-validation-question-' + rang"
              (change)="majValidation(rang, 'codeQuestion', $event)"
            >
              <option value="">Choisir…</option>
              @for (question of brouillon().questions; track question.code) {
                <option [value]="question.code" [selected]="question.code === validation.codeQuestion">
                  {{ question.code }} — {{ question.libelle }}
                </option>
              }
            </select>
          </div>
          <button type="button" class="ts-bouton ts-bouton--secondaire" (click)="retirerValidation(rang)">
            Retirer la validation {{ rang + 1 }}
          </button>
        </fieldset>
      }
      <div class="actions">
        <button
          type="button"
          class="ts-bouton ts-bouton--secondaire"
          [id]="p() + '-ajouter-validation'"
          (click)="ajouterValidation()"
        >
          Ajouter une validation
        </button>
        <button
          type="button"
          class="ts-bouton ts-bouton--principal"
          [id]="p() + '-enregistrer-structure'"
          (click)="enregistrerLaStructure()"
        >
          Enregistrer la structure
        </button>
      </div>
    </section>

    <section class="enrichie" [attr.aria-labelledby]="p() + '-titre-applicabilite'">
      <h3 [id]="p() + '-titre-applicabilite'">Applicabilité</h3>
      <p class="precision" [id]="p() + '-aide-applicabilite'">
        À qui et dans quelle situation l'outil s'adresse. Une dimension sans case cochée ne restreint
        rien; une dimension cochée exige que la situation porte l'une des valeurs. La règle prend effet
        à la prochaine publication.
      </p>
      @if (service.dimensions(); as offertes) {
        <div class="dimensions">
          @for (dimension of dimensions; track dimension.cle) {
            <fieldset class="dimension" [attr.aria-describedby]="p() + '-aide-applicabilite'">
              <legend>{{ dimension.libelle }}</legend>
              @for (option of offertes[dimension.cle]; track option.code) {
                <label class="case">
                  <input
                    type="checkbox"
                    [value]="option.code"
                    [checked]="estCochee(dimension.cle, option.code)"
                    (change)="basculer(dimension.cle, option.code, $event)"
                  />
                  <span>{{ option.libelle }}{{ option.active ? '' : ' (désactivée)' }}</span>
                </label>
              } @empty {
                <p class="vide">Aucune valeur déclarée.</p>
              }
            </fieldset>
          }
        </div>
      } @else {
        <p class="vide">Les dimensions de l'établissement ne sont pas disponibles.</p>
      }
      <button
        type="button"
        class="ts-bouton ts-bouton--principal"
        [id]="p() + '-enregistrer-applicabilite'"
        (click)="enregistrerLApplicabilite()"
      >
        Enregistrer l'applicabilité
      </button>
    </section>

    <section class="enrichie" [attr.aria-labelledby]="p() + '-titre-essai'">
      <h3 [id]="p() + '-titre-essai'">Essai en bac à sable</h3>
      <p class="precision">
        L'essai construit la version que la publication produirait et l'évalue au serveur. Rien n'est
        enregistré : ni version, ni fiche, ni lecture du dossier d'un usager réel.
      </p>
      <button type="button" class="ts-bouton" [id]="p() + '-essayer'" (click)="essayer()">
        Essayer le brouillon
      </button>
      @if (essai(); as courant) {
        <div class="essai">
          <ts-formulaire-dynamique
            [formulaire]="courant.formulaire"
            [aujourdhui]="courant.aujourdhui"
            libelleEnvoi="Vérifier au serveur"
            (modifie)="reponsesEssai.set($event)"
            (soumis)="verifier($event)"
          />
          <button
            type="button"
            class="ts-bouton ts-bouton--secondaire"
            [id]="p() + '-verifier'"
            (click)="verifier(reponsesEssai())"
          >
            Faire évaluer la saisie par le serveur, même incomplète
          </button>
        </div>
      }
      <div class="verdict" role="status" [id]="p() + '-verdict'">
        @if (verdict(); as resultat) {
          <h4>Verdict du serveur</h4>
          <p>Questions posées : {{ resultat.posees.join(', ') || 'aucune' }}.</p>
          <dl>
            @for (cle of clesRetenues(); track cle) {
              <div>
                <dt>{{ cle }}</dt>
                <dd>{{ resultat.retenues[cle] }}</dd>
              </div>
            }
          </dl>
          @if (resultat.anomalies.length === 0) {
            <p>Aucune anomalie : la saisie serait acceptée.</p>
          } @else {
            <ul>
              @for (anomalie of resultat.anomalies; track $index) {
                <li>{{ anomalie.cle }} : {{ anomalie.message }}</li>
              }
            </ul>
          }
        }
      </div>
    </section>

    @if (versions().length > 0) {
      <section class="enrichie" [attr.aria-labelledby]="p() + '-titre-retrait'">
        <h3 [id]="p() + '-titre-retrait'">Retrait daté d'une version</h3>
        <p class="precision">
          Une version retirée ne s'offre plus à une nouvelle saisie à partir de la date choisie. Les
          fiches déjà remplies restent lisibles avec elle. Retirer la version en vigueur retire
          l'outil; publier une nouvelle version le rend de nouveau disponible.
        </p>
        @if (service.retraits().length > 0) {
          <ul class="retraits">
            @for (retrait of service.retraits(); track retrait.numeroVersion) {
              <li>
                <strong>Version {{ retrait.numeroVersion }}</strong> retirée à compter du
                {{ retrait.effectifA | date: 'd MMMM y, HH:mm' }} par {{ retrait.auteur }} —
                {{ retrait.motif }}
              </li>
            }
          </ul>
        }
        @if (versionsRetirables().length > 0) {
          <div class="retrait">
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="p() + '-retrait-version'">Version à retirer</label>
              <select
                class="ts-champ__controle"
                [id]="p() + '-retrait-version'"
                (change)="versionARetirer.set($any($event.target).value)"
              >
                <option value="">Choisir…</option>
                @for (version of versionsRetirables(); track version.numeroVersion) {
                  <option [value]="version.numeroVersion">Version {{ version.numeroVersion }}</option>
                }
              </select>
            </div>
            <div class="ts-champ large">
              <label class="ts-champ__intitule" [for]="p() + '-retrait-motif'">Motif (obligatoire)</label>
              <textarea
                class="ts-champ__controle"
                rows="2"
                [id]="p() + '-retrait-motif'"
                [value]="motif()"
                (input)="motif.set($any($event.target).value)"
              ></textarea>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="p() + '-retrait-date'">
                À compter du (facultatif)
              </label>
              <input
                type="datetime-local"
                class="ts-champ__controle"
                [id]="p() + '-retrait-date'"
                [attr.aria-describedby]="p() + '-retrait-date-aide'"
                [value]="effectifA()"
                (input)="effectifA.set($any($event.target).value)"
              />
              <span class="ts-champ__aide" [id]="p() + '-retrait-date-aide'">
                Vide : maintenant. Jamais dans le passé.
              </span>
            </div>
            <button
              type="button"
              class="ts-bouton ts-bouton--principal"
              [id]="p() + '-retirer-version'"
              [disabled]="!versionARetirer() || !motif().trim()"
              (click)="retirer()"
            >
              Retirer la version
            </button>
          </div>
        }
      </section>
    }
    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
  `,
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-4);
      min-width: 0;
    }
    .enrichie {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-3);
    }
    .enrichie h3,
    .enrichie h4 {
      margin: 0;
    }
    .precision,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 70ch;
    }
    .ligne,
    .dimension {
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      margin: 0;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      align-items: flex-end;
      min-width: 0;
    }
    .ligne legend,
    .dimension legend {
      font-weight: 600;
      padding: 0 var(--ts-espace-1);
    }
    .ligne .ts-champ,
    .retrait .ts-champ {
      min-width: 0;
      flex: 1 1 12rem;
    }
    .ligne .large,
    .retrait .large {
      flex: 2 1 18rem;
    }
    .dimensions {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    .case {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 2.75rem;
      overflow-wrap: anywhere;
      min-width: 0;
    }
    .case input {
      inline-size: 1.5rem;
      block-size: 1.5rem;
      flex: none;
    }
    .actions,
    .retrait {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      align-items: flex-end;
      min-width: 0;
    }
    button {
      min-height: 2.75rem;
      max-width: 100%;
      white-space: normal;
      justify-self: start;
    }
    .essai,
    .verdict {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
      overflow-wrap: anywhere;
    }
    .verdict dl {
      margin: 0;
      display: grid;
      gap: var(--ts-espace-1);
    }
    .verdict dl div {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
    .verdict dt {
      font-weight: 600;
    }
    .verdict dd {
      margin: 0;
    }
    .retraits {
      margin: 0;
      padding-left: var(--ts-espace-4);
      overflow-wrap: anywhere;
    }
  `,
})
export class ConceptionEnrichie implements OnInit {
  readonly brouillon = input.required<VueBrouillon>();
  readonly versions = input<readonly VueVersion[]>([]);

  protected readonly service = inject(ServiceFormulairesEnrichis);
  protected readonly dimensions = DIMENSIONS;

  protected readonly sections = signal<readonly SectionEditable[]>([]);
  protected readonly validations = signal<readonly ValidationEditable[]>([]);
  protected readonly selection = signal<Selection>(AUCUNE);
  protected readonly essai = signal<VueEssai | null>(null);
  protected readonly verdict = signal<VueEssai | null>(null);
  protected readonly reponsesEssai = signal<Record<string, string>>({});
  protected readonly versionARetirer = signal('');
  protected readonly motif = signal('');
  protected readonly effectifA = signal('');
  protected readonly annonce = signal('');

  protected readonly p = computed(() => this.brouillon().code.toLowerCase());
  protected readonly clesRetenues = computed(() => Object.keys(this.verdict()?.retenues ?? {}));
  protected readonly versionsRetirables = computed(() => {
    const retirees = new Set(this.service.retraits().map((retrait) => retrait.numeroVersion));
    return this.versions().filter((version) => !retirees.has(version.numeroVersion));
  });

  constructor() {
    effect(() => {
      const brouillon = this.brouillon();
      untracked(() => this.recopier(brouillon));
    });
  }

  ngOnInit(): void {
    void this.service.chargerLesDimensions();
  }

  protected majSection(rang: number, champ: 'code' | 'libelle', evenement: Event): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.sections.update((sections) =>
      sections.map((section, indice) => (indice === rang ? { ...section, [champ]: valeur } : section)),
    );
  }

  protected majRepetable(rang: number, evenement: Event): void {
    const repetable = (evenement.target as HTMLInputElement).checked;
    this.sections.update((sections) =>
      sections.map((section, indice) => (indice === rang ? { ...section, repetable } : section)),
    );
  }

  protected majMaximum(rang: number, evenement: Event): void {
    const maximum = Number((evenement.target as HTMLInputElement).value) || 1;
    this.sections.update((sections) =>
      sections.map((section, indice) => (indice === rang ? { ...section, maximum } : section)),
    );
  }

  protected ajouterSection(): void {
    this.sections.update((sections) => [
      ...sections,
      { code: `S${sections.length + 1}`, libelle: '', repetable: false, maximum: 10 },
    ]);
  }

  protected retirerSection(rang: number): void {
    this.sections.update((sections) => sections.filter((_, indice) => indice !== rang));
  }

  protected majValidation(
    rang: number,
    champ: 'code' | 'expression' | 'message' | 'codeQuestion',
    evenement: Event,
  ): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.validations.update((validations) =>
      validations.map((validation, indice) =>
        indice === rang ? { ...validation, [champ]: valeur } : validation,
      ),
    );
  }

  protected ajouterValidation(): void {
    this.validations.update((validations) => [
      ...validations,
      { code: `V${validations.length + 1}`, expression: '', message: '', codeQuestion: '' },
    ]);
  }

  protected retirerValidation(rang: number): void {
    this.validations.update((validations) => validations.filter((_, indice) => indice !== rang));
  }

  protected async enregistrerLaStructure(): Promise<void> {
    const enregistree = await this.service.structurer(
      this.brouillon().code,
      this.sections().map((section) => ({
        code: section.code.trim().toUpperCase(),
        libelle: section.libelle.trim(),
        repetable: section.repetable,
        maximum: section.repetable ? section.maximum : 1,
      })),
      this.validations().map((validation) => ({
        code: validation.code.trim().toUpperCase(),
        expression: validation.expression.trim(),
        message: validation.message.trim(),
        codeQuestion: validation.codeQuestion,
      })),
    );
    if (enregistree) {
      this.annonce.set('Sections et validations enregistrées.');
    }
  }

  protected estCochee(dimension: Dimension, code: string): boolean {
    return this.selection()[dimension].includes(code);
  }

  protected basculer(dimension: Dimension, code: string, evenement: Event): void {
    const cochee = (evenement.target as HTMLInputElement).checked;
    this.selection.update((selection) => {
      const autres = selection[dimension].filter((valeur) => valeur !== code);
      return { ...selection, [dimension]: cochee ? [...autres, code] : autres };
    });
  }

  protected async enregistrerLApplicabilite(): Promise<void> {
    const selection = this.selection();
    const applicabilite: ApplicabiliteSaisie = {
      professions: selection.professions,
      roles: selection.roles,
      services: selection.services,
      programmes: selection.programmes,
      territoires: selection.territoires,
      contextes: selection.contextes,
    };
    if (await this.service.rendreApplicable(this.brouillon().code, applicabilite)) {
      this.annonce.set("Règle d'applicabilité enregistrée.");
    }
  }

  protected async essayer(): Promise<void> {
    this.verdict.set(null);
    this.reponsesEssai.set({});
    const resultat = await this.service.essayer(this.brouillon().code, {});
    this.essai.set(resultat);
    if (resultat) {
      this.annonce.set('Essai prêt : remplissez le formulaire, puis faites-le vérifier au serveur.');
    }
  }

  protected async verifier(reponses: Readonly<Record<string, string>>): Promise<void> {
    const resultat = await this.service.essayer(this.brouillon().code, reponses);
    if (resultat) {
      this.verdict.set(resultat);
    }
  }

  protected async retirer(): Promise<void> {
    const numero = Number(this.versionARetirer());
    const date = this.effectifA();
    const effectif = date ? new Date(date).toISOString() : null;
    if (await this.service.retirer(this.brouillon().code, numero, this.motif().trim(), effectif)) {
      this.versionARetirer.set('');
      this.motif.set('');
      this.effectifA.set('');
      this.annonce.set(`Version ${numero} retirée.`);
    }
  }

  private recopier(brouillon: VueBrouillon): void {
    this.sections.set((brouillon.sections ?? []).map((section) => ({ ...section })));
    this.validations.set((brouillon.validations ?? []).map((validation) => ({ ...validation })));
    const applicabilite = brouillon.applicabilite;
    this.selection.set(
      applicabilite
        ? {
            professions: [...applicabilite.professions],
            roles: [...applicabilite.roles],
            services: [...applicabilite.services],
            programmes: [...applicabilite.programmes],
            territoires: [...applicabilite.territoires],
            contextes: [...applicabilite.contextes],
          }
        : AUCUNE,
    );
    this.essai.set(null);
    this.verdict.set(null);
    void this.service.chargerLesRetraits(brouillon.code);
  }
}

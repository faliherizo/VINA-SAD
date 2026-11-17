import { HttpClient } from '@angular/common/http';
import { DatePipe, KeyValuePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { FormulaireDynamique, FormulairePublie } from '../../partage/formulaire-dynamique';

/** Fiche remplie, relue avec la version qui l'a recueillie. */
export interface VueFiche {
  readonly identifiant: string;
  readonly codeFormulaire: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly rempliA: string;
  readonly auteur: string;
  readonly reponses: Readonly<Record<string, string>>;
}

/**
 * Formulaires de l'intervenant au dossier de l'usager (DYN-07) : évaluations et grilles conçues dans
 * l'éditeur de questionnaires, remplies ici, et relues avec leur version.
 */
@Component({
  selector: 'ts-formulaires-cliniques',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormulaireDynamique, DatePipe, KeyValuePipe],
  template: `
    <section class="ts-carte" aria-labelledby="titre-formulaires">
      <div class="ts-carte__entete">
        <h2 id="titre-formulaires">Formulaires cliniques</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
        @if (offerts().length === 0) {
          <p class="vide">
            Aucun formulaire de l'intervenant n'est publié. Le pilotage clinique en conçoit dans
            l'éditeur de questionnaires, destination « intervenant ».
          </p>
        } @else {
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="formulaire-choisi">Formulaire à remplir</label>
            <select id="formulaire-choisi" class="ts-champ__controle" (change)="choisir($event)">
              <option value="">Choisir…</option>
              @for (formulaire of offerts(); track formulaire.code) {
                <option [value]="formulaire.code" [selected]="formulaire.code === choisi()?.code">
                  {{ formulaire.titre }} (version {{ formulaire.numeroVersion }})
                </option>
              }
            </select>
          </div>
          @if (choisi(); as formulaire) {
            <ts-formulaire-dynamique [formulaire]="formulaire" (soumis)="remplir(formulaire, $event)" />
          }
        }

        <h3>Fiches remplies</h3>
        @if (fiches().length === 0) {
          <p class="vide">Aucune fiche remplie pour cette personne.</p>
        } @else {
          <ul class="fiches">
            @for (fiche of fiches(); track fiche.identifiant) {
              <li>
                <strong>{{ fiche.titre }}</strong>
                <span class="meta">
                  version {{ fiche.numeroVersion }} · {{ fiche.rempliA | date: 'd MMM y, HH:mm' }} ·
                  {{ fiche.auteur }}
                </span>
                <dl>
                  @for (reponse of fiche.reponses | keyvalue; track reponse.key) {
                    <div>
                      <dt>{{ libelle(fiche, reponse.key) }}</dt>
                      <dd>{{ valeur(fiche, reponse.key, reponse.value) }}</dd>
                    </div>
                  }
                </dl>
              </li>
            }
          </ul>
        }
      </div>
    </section>
  `,
  styles: `
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }
    .fiches {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-3);
    }
    .fiches li {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-2);
    }
    .meta {
      display: block;
      color: var(--ts-texte-attenue);
    }
    dl {
      margin: var(--ts-espace-2) 0 0;
      display: grid;
      gap: var(--ts-espace-1);
    }
    dl div {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
    dt {
      font-weight: 600;
    }
    dd {
      margin: 0;
    }
  `,
})
export class FormulairesCliniques implements OnInit {
  readonly identifiantUsager = input.required<string>();

  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly rendu = viewChild(FormulaireDynamique);

  protected readonly offerts = signal<readonly FormulairePublie[]>([]);
  protected readonly fiches = signal<readonly VueFiche[]>([]);
  protected readonly codeChoisi = signal('');
  protected readonly annonce = signal('');
  protected readonly choisi = computed(
    () => this.offerts().find((formulaire) => formulaire.code === this.codeChoisi()) ?? null,
  );

  async ngOnInit(): Promise<void> {
    await Promise.all([this.chargerLesOfferts(), this.chargerLesFiches()]);
  }

  protected choisir(evenement: Event): void {
    this.codeChoisi.set((evenement.target as HTMLSelectElement).value);
  }

  protected async remplir(formulaire: FormulairePublie, reponses: Record<string, string>): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(
            `/api/formulaires/${encodeURIComponent(formulaire.code)}/usagers/${encodeURIComponent(this.identifiantUsager())}`,
          ),
          { reponses },
        ),
      );
    } catch {
      // Le refus est expliqué par l'intercepteur; la saisie reste à l'écran pour être corrigée.
      return;
    }
    this.notifications.succes(`Fiche « ${formulaire.titre} » enregistrée.`);
    this.annonce.set(`Fiche « ${formulaire.titre} » enregistrée.`);
    this.rendu()?.reinitialiser();
    this.codeChoisi.set('');
    await this.chargerLesFiches();
  }

  /** Libellé tel que la version remplie le présentait, s'il s'agit de la version encore offerte. */
  protected libelle(fiche: VueFiche, code: string): string {
    return this.questionDe(fiche, code)?.libelle ?? code;
  }

  protected valeur(fiche: VueFiche, code: string, valeur: string): string {
    const question = this.questionDe(fiche, code);
    if (question?.type === 'OUI_NON') {
      return valeur === 'OUI' ? 'Oui' : 'Non';
    }
    return question?.choix.find((option) => option.code === valeur)?.libelle ?? valeur;
  }

  private questionDe(fiche: VueFiche, code: string) {
    const formulaire = this.offerts().find(
      (offert) => offert.code === fiche.codeFormulaire && offert.numeroVersion === fiche.numeroVersion,
    );
    return formulaire?.questions.find((question) => question.code === code) ?? null;
  }

  private async chargerLesOfferts(): Promise<void> {
    try {
      this.offerts.set(
        await firstValueFrom(this.http.get<FormulairePublie[]>(urlApi('/api/formulaires'))),
      );
    } catch {
      this.offerts.set([]);
    }
  }

  private async chargerLesFiches(): Promise<void> {
    try {
      this.fiches.set(
        await firstValueFrom(
          this.http.get<VueFiche[]>(
            urlApi(`/api/formulaires/usagers/${encodeURIComponent(this.identifiantUsager())}/fiches`),
          ),
        ),
      );
    } catch {
      this.fiches.set([]);
    }
  }
}

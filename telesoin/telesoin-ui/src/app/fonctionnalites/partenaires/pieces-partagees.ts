import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';

export interface VuePartage {
  readonly identifiant: string;
  readonly mandat: string;
  readonly piece: string;
  readonly titre: string;
  readonly categorie: string | null;
  readonly nomDuFichier: string | null;
  readonly par: string;
  readonly le: string;
  readonly actif: boolean;
}

export interface VuePieceDisponible {
  readonly piece: string;
  readonly titre: string;
  readonly categorie: string;
  readonly nomDuFichier: string;
}

export interface VuePartagesDuMandat {
  readonly mandat: string;
  readonly partages: readonly VuePartage[];
  readonly disponibles: readonly VuePieceDisponible[];
}

/**
 * Les pièces jointes du dossier ouvertes au partenaire (critères 8.2 et 8.4, ADR-0080). Rien n'est partagé par
 * défaut : sur un mandat en cours, l'équipe ouvre une pièce précise et peut retirer ce partage; au portail, le
 * partenaire lit et télécharge les pièces de ses mandats en cours, tant que l'usager admet le partage.
 */
@Component({
  selector: 'ts-pieces-partagees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (mode() === 'portail') {
      <section class="ts-carte" aria-labelledby="titre-pieces-partagees">
        <div class="ts-carte__entete"><h2 id="titre-pieces-partagees">Documents partagés</h2></div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Documents partagés par l'établissement">
            @for (une of auPortail(); track une.identifiant) {
              <li class="ligne">
                <span>{{ une.titre }}@if (une.categorie) { · {{ une.categorie }}} — partagé le {{ une.le.slice(0, 10) }}</span>
                <button type="button" class="ts-bouton" [attr.aria-label]="'Télécharger ' + une.titre"
                        (click)="telecharger(une)">Télécharger</button>
              </li>
            } @empty {
              <li>Aucun document partagé avec vous.</li>
            }
          </ul>
        </div>
      </section>
    } @else if (vue(); as v) {
      <div class="mandat">
        <p class="sous-titre">Pièces ouvertes au partenaire</p>
        <ul class="liste" aria-label="Pièces ouvertes au partenaire">
          @for (une of v.partages; track une.identifiant) {
            <li class="ligne">
              <span>{{ une.titre }} — {{ une.actif ? 'ouverte le ' + une.le.slice(0, 10) + ' par ' + une.par : 'partage retiré' }}</span>
              @if (une.actif && enCours()) {
                <button type="button" class="ts-bouton" [attr.aria-label]="'Retirer le partage de ' + une.titre"
                        (click)="retirer(une)">Retirer le partage</button>
              }
            </li>
          } @empty {
            <li>Aucune pièce ouverte : rien n'est partagé par défaut.</li>
          }
        </ul>
        @if (enCours() && v.disponibles.length) {
          <form class="formulaire" (submit)="$event.preventDefault(); partager()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="'piece-' + mandat()">Pièce du dossier à ouvrir</label>
              <select [id]="'piece-' + mandat()" class="ts-champ__controle" [value]="choisie()"
                      (change)="choisie.set($any($event.target).value)">
                <option value="">Choisir une pièce</option>
                @for (piece of v.disponibles; track piece.piece) {
                  <option [value]="piece.piece">{{ piece.titre }} · {{ piece.categorie }}</option>
                }
              </select>
            </div>
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!choisie() || enCoursDEnvoi()">
              Ouvrir au partenaire
            </button>
          </form>
        }
      </div>
    }
  `,
  styles: `
    :host { display: block; min-width: 0; grid-column: 1 / -1; }
    .liste { list-style: none; margin: 0; padding: 0; min-width: 0; display: grid; gap: var(--ts-espace-2); }
    .liste > li { min-width: 0; overflow-wrap: anywhere; }
    .ligne { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center; justify-content: space-between; overflow-wrap: anywhere; }
    .ligne .ts-bouton, .formulaire .ts-bouton { min-height: 44px; }
    .sous-titre { font-weight: 600; margin: var(--ts-espace-2) 0; }
    .formulaire { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: end; margin-top: var(--ts-espace-2); }
    .formulaire .ts-champ { flex: 1 1 14rem; min-width: 0; }
    .formulaire select { width: 100%; max-width: 100%; min-width: 0; }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class PiecesPartagees implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  /** « mandat » : l'équipe ouvre et retire les pièces d'un mandat; « portail » : le partenaire les lit. */
  readonly mode = input<'mandat' | 'portail'>('mandat');
  readonly mandat = input<string>('');
  readonly enCours = input<boolean>(false);

  protected readonly vue = signal<VuePartagesDuMandat | null>(null);
  protected readonly auPortail = signal<readonly VuePartage[]>([]);
  protected readonly choisie = signal('');
  protected readonly enCoursDEnvoi = signal(false);

  private url(): string {
    return urlApi(`/api/mandats-partenaires/${encodeURIComponent(this.mandat())}/pieces`);
  }

  async ngOnInit(): Promise<void> {
    try {
      if (this.mode() === 'portail') {
        this.auPortail.set(await firstValueFrom(this.http.get<VuePartage[]>(urlApi('/api/portail-partenaire/pieces'))));
      } else {
        this.vue.set(await firstValueFrom(this.http.get<VuePartagesDuMandat>(this.url())));
      }
    } catch {
      // Sans droit sur le mandat ni portail, rien ne s'affiche.
      this.vue.set(null);
    }
  }

  protected async partager(): Promise<void> {
    this.enCoursDEnvoi.set(true);
    try {
      this.vue.set(await firstValueFrom(this.http.post<VuePartagesDuMandat>(this.url(), { piece: this.choisie() })));
      this.choisie.set('');
      this.notifications.succes('Pièce ouverte', 'Le partenaire la lira depuis son portail.');
    } catch {
      // Le refus du serveur (consentement, mandat terminé) est affiché par l'intercepteur.
    } finally {
      this.enCoursDEnvoi.set(false);
    }
  }

  protected async retirer(partage: VuePartage): Promise<void> {
    try {
      this.vue.set(await firstValueFrom(this.http.post<VuePartagesDuMandat>(
        `${this.url()}/${encodeURIComponent(partage.identifiant)}/retrait`, { motif: 'Retiré par l’équipe' })));
      this.notifications.succes('Partage retiré', `Le partenaire ne lit plus « ${partage.titre} ».`);
    } catch {
      // L'intercepteur d'erreurs a déjà dit pourquoi.
    }
  }

  protected async telecharger(partage: VuePartage): Promise<void> {
    try {
      const contenu = await firstValueFrom(this.http.get(
        urlApi(`/api/portail-partenaire/pieces/${encodeURIComponent(partage.identifiant)}/contenu`),
        { responseType: 'blob' }));
      const url = URL.createObjectURL(contenu);
      try {
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = partage.nomDuFichier ?? 'document';
        lien.click();
      } finally {
        URL.revokeObjectURL(url);
      }
    } catch {
      // Partage retiré ou mandat terminé : l'intercepteur le dit.
    }
  }
}

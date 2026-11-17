import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page, aUnePageSuivante, pageVide } from '../../partage/modeles-pagination';

interface VueEntree {
  readonly survenuA: string;
  readonly auteur: string;
  readonly roles: readonly string[];
  readonly acte: string;
  readonly libelleActe: string;
  readonly usager: string | null;
  readonly reussi: boolean;
  readonly dureeMillisecondes: number;
}

/**
 * Journal des accès (FONC-S02, Contrat 10.12).
 *
 * <p>Ce que l'établissement doit pouvoir démontrer sans rien demander au fournisseur : qui a fait
 * quoi, quand, sur quel dossier, et si l'accès a été accordé. Un refus y figure comme un succès —
 * c'est souvent lui qu'on cherche. Le dossier n'est nommé que par son identifiant.
 */
@Component({
  selector: 'ts-journal',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Journal des accès</h1>
        <p class="ts-entete-page__precision">
          Chaque acte journalisé de l'établissement : sa date, son auteur, le dossier visé et son
          issue. Consulter ce journal y laisse aussi une trace.
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-periode">
      <div class="ts-carte__entete">
        <h2 id="titre-periode">Période</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="rangee" (submit)="afficher($event)">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="journal-du">Du</label>
            <input id="journal-du" class="ts-champ__controle" type="date" [value]="du()"
                   (input)="du.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="journal-au">Au (inclus)</label>
            <input id="journal-au" class="ts-champ__controle" type="date" [value]="au()"
                   (input)="au.set($any($event.target).value)" />
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">Afficher</button>
        </form>
        <p class="precision">Sans date : les sept derniers jours. Au plus 400 jours par consultation.</p>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-actes">
      <div class="ts-carte__entete">
        <h2 id="titre-actes">Actes</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
        @if (page().elements.length === 0) {
          <p class="vide">Aucun acte sur cette période.</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">Actes journalisés, page {{ page().numeroPage + 1 }}</caption>
              <thead>
                <tr>
                  <th scope="col">Date</th>
                  <th scope="col">Auteur</th>
                  <th scope="col">Acte</th>
                  <th scope="col">Dossier</th>
                  <th scope="col">Issue</th>
                </tr>
              </thead>
              <tbody>
                @for (entree of page().elements; track $index) {
                  <tr>
                    <td class="ts-chiffres">{{ entree.survenuA | date: 'yyyy-MM-dd HH:mm:ss' }}</td>
                    <td>{{ entree.auteur }}</td>
                    <td>{{ entree.libelleActe }}</td>
                    <td class="ts-chiffres">{{ entree.usager ?? '—' }}</td>
                    <td>
                      <span class="ts-badge" [class.ts-badge--urgente]="!entree.reussi">
                        {{ entree.reussi ? 'Accordé' : 'Refusé' }}
                      </span>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <nav class="pagination" aria-label="Pages du journal">
            <button type="button" class="ts-bouton ts-bouton--compact" [disabled]="page().numeroPage === 0"
                    (click)="allerA(page().numeroPage - 1)">Page précédente</button>
            <span>Page {{ page().numeroPage + 1 }} — {{ page().total }} acte(s)</span>
            <button type="button" class="ts-bouton ts-bouton--compact" [disabled]="!aUneSuite()"
                    (click)="allerA(page().numeroPage + 1)">Page suivante</button>
          </nav>
        }
      </div>
    </section>
  `,
  styles: `
    .bloc {
      margin-top: var(--ts-espace-5);
    }

    .rangee {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    .rangee .ts-champ {
      flex: 1 1 12rem;
      min-width: 0;
    }

    .precision,
    .vide {
      margin: var(--ts-espace-3) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .pagination {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }
  `,
})
export class Journal implements OnInit {
  private readonly http = inject(HttpClient);

  protected readonly du = signal('');
  protected readonly au = signal('');
  protected readonly page = signal<Page<VueEntree>>(pageVide());
  protected readonly annonce = signal('');

  ngOnInit(): void {
    void this.charger(0);
  }

  protected aUneSuite(): boolean {
    return aUnePageSuivante(this.page());
  }

  protected afficher(evenement: Event): void {
    evenement.preventDefault();
    void this.charger(0);
  }

  protected allerA(numero: number): void {
    void this.charger(numero);
  }

  private async charger(numeroPage: number): Promise<void> {
    let parametres = new HttpParams().set('page', numeroPage);
    if (this.du()) {
      parametres = parametres.set('du', this.du());
    }
    if (this.au()) {
      parametres = parametres.set('au', this.au());
    }
    this.page.set(
      await firstValueFrom(
        this.http.get<Page<VueEntree>>(urlApi('/api/utilisation/journal'), { params: parametres }),
      ).catch(() => pageVide<VueEntree>()),
    );
    this.annonce.set(`${this.page().total} acte(s) journalisé(s) sur la période.`);
  }
}

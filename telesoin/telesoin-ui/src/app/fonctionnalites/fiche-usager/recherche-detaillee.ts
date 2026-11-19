import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { aUnePageSuivante, accumuler } from '../../partage/modeles-pagination';
import { CriteresDeRecherche, ServiceFicheUsager, UsagerTrouve, criteresDonnes } from './service-fiche-usager';

function criteresVides(): CriteresDeRecherche {
  return { nom: '', prenom: '', dateDeNaissance: '', nam: '', numeroDeDossier: '', adresse: '', identifiantSource: '' };
}

/**
 * Recherche détaillée du registre (critère 3.3 du Devis) : nom, prénom, date de naissance, NAM,
 * numéro de dossier, adresse et identifiant source, chacun dans son champ, cumulés.
 *
 * <p>Repliée par défaut sous la recherche rapide, qu'elle complète sans la remplacer; ouverte, elle
 * s'insère dans le flux de la page. Chaque personne trouvée mène à sa fiche.
 */
@Component({
  selector: 'ts-recherche-detaillee',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, RouterLink],
  styles: `
    :host {
      display: block;
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }

    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(13rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .ts-champ {
      min-width: 0;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .resultats {
      list-style: none;
      margin: var(--ts-espace-3) 0 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-2);
    }

    .resultat {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .resultat > div {
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .meta,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
  template: `
    <button type="button" class="ts-bouton" [attr.aria-expanded]="ouverte()" aria-controls="recherche-detaillee"
            (click)="ouverte.set(!ouverte())">
      {{ ouverte() ? 'Fermer la recherche détaillée' : 'Recherche détaillée' }}
    </button>

    @if (ouverte()) {
      <div id="recherche-detaillee">
        <form class="formulaire" role="search" aria-label="Recherche détaillée d'un usager" (ngSubmit)="rechercher()">
          <div class="grille">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-nom">Nom</label>
              <input id="critere-nom" class="ts-champ__controle" name="nom" [(ngModel)]="criteres.nom" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-prenom">Prénom</label>
              <input id="critere-prenom" class="ts-champ__controle" name="prenom" [(ngModel)]="criteres.prenom" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-naissance">Date de naissance</label>
              <input id="critere-naissance" type="date" class="ts-champ__controle" name="naissance"
                     [(ngModel)]="criteres.dateDeNaissance" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-nam">Numéro d'assurance maladie</label>
              <input id="critere-nam" class="ts-champ__controle" name="nam" autocomplete="off" [(ngModel)]="criteres.nam" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-dossier">Numéro de dossier</label>
              <input id="critere-dossier" class="ts-champ__controle" name="dossier" [(ngModel)]="criteres.numeroDeDossier" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-adresse">Adresse</label>
              <input id="critere-adresse" class="ts-champ__controle" name="adresse" aria-describedby="aide-critere-adresse"
                     [(ngModel)]="criteres.adresse" />
              <span id="aide-critere-adresse" class="ts-champ__aide">Début de la rue, municipalité ou code postal.</span>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-source">Identifiant source</label>
              <input id="critere-source" class="ts-champ__controle" name="source" aria-describedby="aide-critere-source"
                     [(ngModel)]="criteres.identifiantSource" />
              <span id="aide-critere-source" class="ts-champ__aide">Numéro I-CLSC, index patient maître…</span>
            </div>
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">Rechercher</button>
            <button type="button" class="ts-bouton" (click)="effacer()">Effacer les critères</button>
          </div>
        </form>

        <p class="meta" role="status">{{ annonce() }}</p>
        @if (cherche()) {
          <ul class="resultats" aria-label="Usagers trouvés">
            @for (usager of resultats(); track usager.identifiant) {
              <li class="resultat">
                <div>
                  <a [routerLink]="['/usagers', usager.identifiant, 'fiche']">{{ usager.nomAffichage }}</a>
                  <p class="meta">
                    {{ usager.namFormate }} · né(e) le {{ usager.dateDeNaissance | date: 'longDate' }}
                    @if (usager.numeroDeDossier) { · dossier {{ usager.numeroDeDossier }} }
                  </p>
                  @if (usager.adresse) {
                    <p class="meta">{{ usager.adresse }}</p>
                  }
                </div>
              </li>
            } @empty {
              <li class="vide">Aucun usager ne répond à tous ces critères.</li>
            }
          </ul>
          @if (reste()) {
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="pageSuivante()">Afficher plus d'usagers</button>
          }
        }
      </div>
    }
  `,
})
export class RechercheDetaillee {
  private readonly service = inject(ServiceFicheUsager);

  protected readonly ouverte = signal(false);
  protected readonly cherche = signal(false);
  protected readonly resultats = signal<readonly UsagerTrouve[]>([]);
  protected readonly reste = signal(false);
  protected readonly annonce = signal('');
  protected criteres = criteresVides();
  private page = 0;

  protected async rechercher(): Promise<void> {
    if (Object.keys(criteresDonnes(this.criteres)).length === 0) {
      this.annonce.set('Précisez au moins un critère.');
      return;
    }
    this.page = 0;
    this.resultats.set([]);
    await this.charger();
  }

  protected async pageSuivante(): Promise<void> {
    this.page += 1;
    await this.charger();
  }

  protected effacer(): void {
    this.criteres = criteresVides();
    this.cherche.set(false);
    this.resultats.set([]);
    this.annonce.set('');
  }

  private async charger(): Promise<void> {
    try {
      const page = await this.service.rechercher(this.criteres, this.page);
      this.resultats.set(accumuler(this.resultats(), page));
      this.reste.set(aUnePageSuivante(page));
      this.cherche.set(true);
      this.annonce.set(`${page.total} usager(s) trouvé(s).`);
    } catch {
      // L'intercepteur a présenté le refus (critère mal formé, habilitation).
      this.reste.set(false);
    }
  }
}

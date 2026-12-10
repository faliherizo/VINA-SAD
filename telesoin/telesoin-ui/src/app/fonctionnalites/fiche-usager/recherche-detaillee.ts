import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { Page, pageVide } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { CriteresDeRecherche, ServiceFicheUsager, UsagerTrouve, criteresDonnes } from './service-fiche-usager';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_RECHERCHE_DETAILLEE } from './libelles-recherche-detaillee';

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
  imports: [DateRegionale, FormsModule, Pagination, RouterLink],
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
      {{ t(ouverte() ? 'ecran.recherche-detaillee.fermer-la-recherche-detaillee' : 'ecran.recherche-detaillee.recherche-detaillee') }}
    </button>

    @if (ouverte()) {
      <div id="recherche-detaillee">
        <form class="formulaire" role="search" [attr.aria-label]="t('ecran.recherche-detaillee.recherche-detaillee-d-un-usager')" (ngSubmit)="rechercher()">
          <div class="grille">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-nom">{{ t('ecran.recherche-detaillee.nom') }}</label>
              <input id="critere-nom" class="ts-champ__controle" name="nom" [(ngModel)]="criteres.nom" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-prenom">{{ t('ecran.recherche-detaillee.prenom') }}</label>
              <input id="critere-prenom" class="ts-champ__controle" name="prenom" [(ngModel)]="criteres.prenom" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-naissance">{{ t('ecran.recherche-detaillee.date-de-naissance') }}</label>
              <input id="critere-naissance" type="date" class="ts-champ__controle" name="naissance"
                     [(ngModel)]="criteres.dateDeNaissance" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-nam">{{ t('ecran.recherche-detaillee.numero-d-assurance-maladie') }}</label>
              <input id="critere-nam" class="ts-champ__controle" name="nam" autocomplete="off" [(ngModel)]="criteres.nam" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-dossier">{{ t('ecran.recherche-detaillee.numero-de-dossier') }}</label>
              <input id="critere-dossier" class="ts-champ__controle" name="dossier" [(ngModel)]="criteres.numeroDeDossier" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-adresse">{{ t('ecran.recherche-detaillee.adresse') }}</label>
              <input id="critere-adresse" class="ts-champ__controle" name="adresse" aria-describedby="aide-critere-adresse"
                     [(ngModel)]="criteres.adresse" />
              <span id="aide-critere-adresse" class="ts-champ__aide">{{ t('ecran.recherche-detaillee.debut-de-la-rue-municipalite-ou-code-postal') }}</span>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="critere-source">{{ t('ecran.recherche-detaillee.identifiant-source') }}</label>
              <input id="critere-source" class="ts-champ__controle" name="source" aria-describedby="aide-critere-source"
                     [(ngModel)]="criteres.identifiantSource" />
              <span id="aide-critere-source" class="ts-champ__aide">{{ t('ecran.recherche-detaillee.numero-i-clsc-index-patient-maitre') }}</span>
            </div>
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.recherche-detaillee.rechercher') }}</button>
            <button type="button" class="ts-bouton" (click)="effacer()">{{ t('ecran.recherche-detaillee.effacer-les-criteres') }}</button>
          </div>
        </form>

        <p class="meta" role="status">{{ annonce() }}</p>
        @if (cherche()) {
          <ul class="resultats" [attr.aria-label]="t('ecran.recherche-detaillee.usagers-trouves')">
            @for (usager of resultats(); track usager.identifiant) {
              <li class="resultat">
                <div>
                  <a [routerLink]="['/usagers', usager.identifiant, 'fiche']">{{ usager.nomAffichage }}</a>
                  <p class="meta">
                    {{ t('ecran.recherche-detaillee.ne-e', { namFormate: usager.namFormate, dateDeNaissance: (usager.dateDeNaissance | date: 'longDate') }) }}
                    @if (usager.numeroDeDossier) { {{ t('ecran.recherche-detaillee.dossier', { numeroDeDossier: usager.numeroDeDossier }) }} }
                  </p>
                  @if (usager.adresse) {
                    <p class="meta">{{ usager.adresse }}</p>
                  }
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.recherche-detaillee.aucun-usager-ne-repond-a-tous-ces-criteres') }}</li>
            }
          </ul>
          <ts-pagination [pagination]="pages" [objet]="t('ecran.recherche-detaillee.usagers-trouves')" />
        }
      </div>
    }
  `,
})
export class RechercheDetaillee {
  protected readonly t = libellesDeLEcran(LIBELLES_RECHERCHE_DETAILLEE);
  private readonly service = inject(ServiceFicheUsager);

  protected readonly ouverte = signal(false);
  protected readonly cherche = signal(false);
  protected readonly resultats = signal<readonly UsagerTrouve[]>([]);
  protected readonly annonce = signal('');
  protected criteres = criteresVides();
  private readonly dernierePage = signal<Page<UsagerTrouve>>(pageVide());
  /** Dix usagers par page, chacune demandée au serveur (ADR-0205). */
  protected readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.charger(rang));

  protected async rechercher(): Promise<void> {
    if (Object.keys(criteresDonnes(this.criteres)).length === 0) {
      this.annonce.set(this.t('ecran.recherche-detaillee.precisez-au-moins-un-critere'));
      return;
    }
    this.resultats.set([]);
    await this.charger(0);
  }

  protected effacer(): void {
    this.criteres = criteresVides();
    this.cherche.set(false);
    this.resultats.set([]);
    this.annonce.set('');
  }

  private async charger(rang: number): Promise<void> {
    try {
      const page = await this.service.rechercher(this.criteres, rang);
      this.dernierePage.set(page);
      this.resultats.set(page.elements);
      this.cherche.set(true);
      this.annonce.set(this.t('ecran.recherche-detaillee.usager-s-trouve', { total: page.total }));
    } catch {
      // L'intercepteur a présenté le refus (critère mal formé, habilitation).
    }
  }
}

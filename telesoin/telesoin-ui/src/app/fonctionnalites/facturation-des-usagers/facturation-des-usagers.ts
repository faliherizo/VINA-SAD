import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Page } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { LIGNES_PAR_PAGE, PaginationLocale } from '../../partage/pagination-locale';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { LIBELLES_FACTURATION_DES_USAGERS } from './libelles-facturation-des-usagers';
import { ReleveMensuelAffiche } from './releve-mensuel';
import {
  FORMATS_D_EXPORT,
  FormatDExport,
  LigneDuReleve,
  MoisClos,
  ReleveMensuel,
  ServiceFacturationDesUsagers,
  enregistrer,
  moisPrecedent,
} from './service-facturation-des-usagers';

const AUCUNE_LIGNE: Page<LigneDuReleve> = { elements: [], numeroPage: 0, taillePage: LIGNES_PAR_PAGE, total: 0 };

/**
 * Facturation des usagers, côté établissement (US-630, ADR-0250) : l'administration lit les relevés de son
 * établissement, leur détail sous pseudonyme — page par page, le serveur découpant — et les exporte.
 */
@Component({
  selector: 'ts-facturation-des-usagers',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, Pagination, ReleveMensuelAffiche],
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
      min-width: 0;
    }

    :host > * {
      min-width: 0;
    }

    .exports {
      margin-top: var(--ts-espace-4);
    }

    .choix,
    .exports {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      align-items: end;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .precision,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    td,
    th {
      overflow-wrap: anywhere;
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.facturation-des-usagers.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.facturation-des-usagers.precision') }}</p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <form class="choix" (ngSubmit)="afficher()">
      <div class="champ">
        <label for="facturation-mois">{{ t('ecran.facturation-des-usagers.mois') }}</label>
        <input id="facturation-mois" class="ts-champ__controle" type="month" name="mois" required
          [(ngModel)]="mois" />
      </div>
      <button type="submit" class="ts-bouton">{{ t('ecran.facturation-des-usagers.afficher') }}</button>
    </form>

    @if (releve(); as leReleve) {
      <section class="ts-carte" aria-labelledby="titre-releve">
        <div class="ts-carte__entete">
          <h2 id="titre-releve">{{ leReleve.totaux.mois }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ts-releve-mensuel [releve]="leReleve" />
          <div class="exports" role="group" [attr.aria-label]="t('ecran.facturation-des-usagers.exporter')">
            @for (format of formats; track format) {
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="exporter(format)">
                {{ t('ecran.facturation-des-usagers.exporter-en', { format }) }}
              </button>
            }
          </div>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-detail">
        <div class="ts-carte__entete">
          <h2 id="titre-detail">{{ t('ecran.facturation-des-usagers.detail') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="precision">{{ t('ecran.facturation-des-usagers.detail-precision') }}</p>
          @if (pagesDesLignes.total() > 0) {
            <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.facturation-des-usagers.legende-detail')">
              <table class="ts-tableau">
                <caption class="ts-lecteur-ecran">{{ t('ecran.facturation-des-usagers.legende-detail') }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.facturation-des-usagers.pseudonyme') }}</th>
                    <th scope="col">{{ t('ecran.facturation-des-usagers.type') }}</th>
                    <th scope="col">{{ t('ecran.facturation-des-usagers.bascule') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (ligne of pagesDesLignes.elements(); track ligne.pseudonyme) {
                    <tr>
                      <th scope="row"><code>{{ ligne.pseudonyme }}</code></th>
                      <td>{{ t(ligne.type === 'COURT_TERME' ? 'ecran.facturation-des-usagers.court-terme' : 'ecran.facturation-des-usagers.long-terme') }}</td>
                      <td>{{ t(ligne.basculeEnLongTerme ? 'ecran.facturation-des-usagers.oui' : 'ecran.facturation-des-usagers.non') }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <ts-pagination [pagination]="pagesDesLignes" [objet]="t('ecran.facturation-des-usagers.usagers')" />
          } @else {
            <p class="vide">{{ t('ecran.facturation-des-usagers.aucun-usager') }}</p>
          }
        </div>
      </section>
    } @else {
      <p class="vide">{{ t(chargement() ? 'ecran.facturation-des-usagers.chargement' : 'ecran.facturation-des-usagers.indisponible') }}</p>
    }

    <section class="ts-carte" aria-labelledby="titre-historique">
      <div class="ts-carte__entete">
        <h2 id="titre-historique">{{ t('ecran.facturation-des-usagers.historique') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (historique().length > 0) {
          <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.facturation-des-usagers.legende-historique')">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">{{ t('ecran.facturation-des-usagers.legende-historique') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.facturation-des-usagers.mois-clos') }}</th>
                  <th scope="col">{{ t('ecran.facturation-des-usagers.facturables-court-terme') }}</th>
                  <th scope="col">{{ t('ecran.facturation-des-usagers.facturables-long-terme') }}</th>
                  <th scope="col">{{ t('ecran.facturation-des-usagers.montant-net') }}</th>
                  <th scope="col">{{ t('ecran.facturation-des-usagers.clos-le') }}</th>
                  <th scope="col">{{ t('ecran.facturation-des-usagers.ouvrir') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (clos of pagesDeLHistorique.elements(); track clos.mois) {
                  <tr>
                    <th scope="row">{{ clos.mois }}</th>
                    <td class="ts-chiffres">{{ clos.facturablesCourtTerme }}</td>
                    <td class="ts-chiffres">{{ clos.facturablesLongTerme }}</td>
                    <td class="ts-chiffres">{{ t('ecran.facturation-des-usagers.montant', { montant: clos.montantNet }) }}</td>
                    <td>{{ clos.closLe | date: 'medium' }}</td>
                    <td>
                      <button type="button" class="ts-bouton ts-bouton--discret"
                        [attr.aria-label]="t('ecran.facturation-des-usagers.ouvrir-le-mois', { mois: clos.mois })"
                        (click)="ouvrir(clos.mois)">
                        {{ t('ecran.facturation-des-usagers.ouvrir') }}
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <ts-pagination [pagination]="pagesDeLHistorique" [objet]="t('ecran.facturation-des-usagers.historique')" />
        } @else {
          <p class="vide">{{ t('ecran.facturation-des-usagers.aucun-mois-clos') }}</p>
        }
      </div>
    </section>
  `,
})
export class FacturationDesUsagers {
  protected readonly t = libellesDeLEcran(LIBELLES_FACTURATION_DES_USAGERS);
  protected readonly formats = FORMATS_D_EXPORT;
  private readonly service = inject(ServiceFacturationDesUsagers);
  private readonly notifications = inject(Notifications);

  protected mois = moisPrecedent(new Date());
  protected readonly releve = signal<ReleveMensuel | null>(null);
  protected readonly chargement = signal(true);
  protected readonly annonce = signal('');
  protected readonly historique = signal<readonly MoisClos[]>([]);
  private readonly lignes = signal<Page<LigneDuReleve>>(AUCUNE_LIGNE);
  protected readonly pagesDesLignes = new PaginationServeur(this.lignes, (rang) => this.chargerLesLignes(rang));
  protected readonly pagesDeLHistorique = new PaginationLocale(() => this.historique());
  private moisAffiche = this.mois;

  constructor() {
    void this.afficher();
    void this.chargerLHistorique();
  }

  protected async ouvrir(mois: string): Promise<void> {
    this.mois = mois;
    await this.afficher();
  }

  protected async afficher(): Promise<void> {
    this.chargement.set(true);
    this.releve.set(null);
    this.lignes.set(AUCUNE_LIGNE);
    this.moisAffiche = this.mois;
    try {
      this.releve.set(await this.service.releve(this.moisAffiche));
      await this.chargerLesLignes(0);
    } catch {
      // Le refus du serveur (mois hors contrat, grille absente) est annoncé par l'intercepteur.
    } finally {
      this.chargement.set(false);
    }
  }

  protected async exporter(format: FormatDExport): Promise<void> {
    try {
      const fichier = await this.service.exporter(this.moisAffiche, format);
      enregistrer(fichier);
      const detail = this.t('ecran.facturation-des-usagers.exporte-detail', { nom: fichier.nom });
      this.notifications.succes(this.t('ecran.facturation-des-usagers.exporte'), detail);
      this.annonce.set(detail);
    } catch {
      // Refus annoncé par l'intercepteur.
    }
  }

  private async chargerLesLignes(rang: number): Promise<void> {
    this.lignes.set(await this.service.lignes(this.moisAffiche, rang, LIGNES_PAR_PAGE));
  }

  private async chargerLHistorique(): Promise<void> {
    try {
      this.historique.set(await this.service.historique());
    } catch {
      // Le refus du serveur (droit manquant) est annoncé par l'intercepteur.
    }
  }
}

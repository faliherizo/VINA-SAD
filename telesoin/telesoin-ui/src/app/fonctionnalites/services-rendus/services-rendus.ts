import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { Notifications } from '../../noyau/notifications';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import {
  CorrectionAApprouver,
  FileDesEcarts,
  ServiceServicesRendus,
  Version,
  heureEnClair,
  refusEnClair,
  texteOuRien,
} from './service-services-rendus';

/**
 * La file des écarts et les corrections à approuver (critères 7.4, 7.5 et 9.1 du Devis, ADR-0043) : sur une
 * période d'au plus 31 jours, les occurrences des équipes de sa portée où autorisé, planifié et rendu ne
 * concordent pas; et les corrections de services rendus qui attendent une autre personne que leur auteur.
 * Le service facturé l'est aussi (ADR-0071) : chaque ligne de facture de prestataire qui facture une occurrence s'y
 * joint, et le facturé sans occurrence des usagers de la file se lit à part.
 */
@Component({
  selector: 'ts-services-rendus',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink],
  styles: [
    STYLES_DES_HORAIRES,
    `
      .sous-titre {
        margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      }

      .ecarts {
        margin: var(--ts-espace-1) 0 0;
        padding-left: var(--ts-espace-4);
        overflow-wrap: anywhere;
      }

      .lien {
        display: inline-flex;
        align-items: center;
        min-height: 44px;
      }

      .erreur {
        margin: 0;
        padding: var(--ts-espace-3);
        border: 1px solid var(--ts-critique);
        border-radius: var(--ts-rayon-m);
        overflow-wrap: anywhere;
      }

      textarea.ts-champ__controle {
        min-height: 4rem;
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Services rendus</h1>
        <p class="ts-entete-page__precision">
          Écarts entre services autorisés, planifiés et rendus, et corrections qui attendent votre approbation.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-corrections">
      <div class="ts-carte__entete">
        <h2 id="titre-corrections">Corrections à approuver</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste" aria-label="Corrections à approuver">
          @for (correction of corrections(); track correction.serviceRendu) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">
                  {{ correction.jour }} · {{ correction.usager ?? 'Sans usager' }} · {{ correction.equipe }}
                </p>
                <p class="detail">En vigueur : {{ resume(correction.enVigueur) }}</p>
                <p class="detail">Proposée : {{ resume(correction.proposee) }}</p>
                <p class="ligne__meta">
                  Par {{ correction.proposee.auteur }} — motif : {{ correction.proposee.motifDeCorrection }}
                </p>
                <a class="lien" [routerLink]="['/agenda/occurrences', correction.occurrence, 'service-rendu']">
                  Voir l'occurrence du {{ correction.jour }}
                </a>
              </div>
              @if (correction.peutDecider) {
                <form class="formulaire" (ngSubmit)="decider(correction, true)"
                      [attr.aria-label]="'Trancher la correction du ' + correction.jour">
                  <div class="champ">
                    <label [for]="'motif-' + correction.serviceRendu">Motif (obligatoire pour refuser)</label>
                    <textarea [id]="'motif-' + correction.serviceRendu" class="ts-champ__controle" name="motif"
                              maxlength="500" [(ngModel)]="motifs[correction.serviceRendu]"></textarea>
                  </div>
                  @if (erreurs()[correction.serviceRendu]; as erreur) {
                    <p class="erreur" role="alert">{{ erreur }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">Approuver</button>
                    <button type="button" class="ts-bouton" (click)="decider(correction, false)">Refuser</button>
                  </div>
                </form>
              } @else {
                <p class="aide">Votre propre correction : une autre personne en décide.</p>
              }
            </li>
          } @empty {
            <li class="vide">Aucune correction n'attend d'approbation.</li>
          }
        </ul>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-ecarts">
      <div class="ts-carte__entete">
        <h2 id="titre-ecarts">File des écarts</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="chargerLesEcarts()" aria-label="Filtrer les écarts">
          <div class="champ">
            <label for="ecarts-du">Du</label>
            <input id="ecarts-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="ecarts-au">Au</label>
            <input id="ecarts-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="champ">
            <label for="ecarts-equipe">Équipe</label>
            <select id="ecarts-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="equipe">
              <option value="">Toutes mes équipes</option>
              @for (choix of file()?.equipes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">Afficher</button>
        </form>
        @if (erreurDeFile()) {
          <p class="erreur" role="alert">{{ erreurDeFile() }}</p>
        }
        @if (file(); as f) {
          <p class="totaux">
            Du {{ f.du }} au {{ f.au }} : {{ f.lignes.length }} occurrence(s) en écart sur
            {{ f.occurrencesRapprochees }} rapprochée(s), le service facturé par les prestataires compris.
          </p>
          <ul class="liste" aria-label="Occurrences en écart">
            @for (ligne of f.lignes; track ligne.occurrence) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ heure(ligne.debut) }} · {{ ligne.service.libelle }}</p>
                  <p class="detail">
                    {{ ligne.usager ?? 'Sans usager' }} · {{ ligne.equipe }} ·
                    {{ ligne.intervenants.length ? ligne.intervenants.join(', ') : 'À assigner' }}
                  </p>
                  <p class="detail">Statut : {{ ligne.statut ?? 'non confirmé' }}</p>
                  <ul class="ecarts" [attr.aria-label]="'Écarts du ' + heure(ligne.debut)">
                    @for (ecart of ligne.ecarts; track ecart.nature) {
                      <li>{{ ecart.libelle }}</li>
                    }
                  </ul>
                  @if (ligne.facturees?.length) {
                    <ul class="ecarts" [attr.aria-label]="'Facturé pour l’occurrence du ' + heure(ligne.debut)">
                      @for (facturee of ligne.facturees; track facturee.facture + facturee.rang) {
                        <li>
                          Facture {{ facturee.facture }} de {{ facturee.prestataire }}, ligne {{ facturee.rang }} :
                          {{ facturee.ecarts.length ? facturee.ecarts.join('; ') : 'concorde' }}
                        </li>
                      }
                    </ul>
                  }
                  <a class="lien" [routerLink]="['/agenda/occurrences', ligne.occurrence, 'service-rendu']">
                    Ouvrir l'occurrence du {{ heure(ligne.debut) }}
                  </a>
                </div>
              </li>
            } @empty {
              <li class="vide">Aucun écart sur cette période.</li>
            }
          </ul>
          @if (f.factureesSansOccurrence?.length) {
            <h3 class="sous-titre">Facturé sans occurrence planifiée</h3>
            <ul class="liste" aria-label="Facturé sans occurrence planifiée">
              @for (facturee of f.factureesSansOccurrence; track facturee.facture + facturee.rang) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ facturee.jour }} · {{ facturee.service }}</p>
                    <p class="detail">
                      {{ facturee.usager }} · facture {{ facturee.facture }} de {{ facturee.prestataire }},
                      ligne {{ facturee.rang }}
                    </p>
                    <p class="detail">{{ facturee.ecarts.length ? facturee.ecarts.join('; ') : 'Concorde' }}</p>
                  </div>
                </li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
})
export class ServicesRendus {
  private readonly service = inject(ServiceServicesRendus);
  private readonly notifications = inject(Notifications);

  protected readonly heure = heureEnClair;
  protected readonly corrections = signal<readonly CorrectionAApprouver[]>([]);
  protected readonly file = signal<FileDesEcarts | null>(null);
  protected readonly erreurs = signal<Readonly<Record<string, string>>>({});
  protected readonly erreurDeFile = signal('');
  protected readonly annonce = signal('');

  protected du = '';
  protected au = '';
  protected equipe = '';
  protected motifs: Record<string, string> = {};

  constructor() {
    void this.chargerLesCorrections();
    void this.chargerLesEcarts();
  }

  protected resume(version: Version): string {
    const periode = version.debut ? ` · ${heureEnClair(version.debut)}–${heureEnClair(version.fin).slice(11)}` : '';
    const duree = version.dureeMinutes ? ` · ${version.dureeMinutes} min` : '';
    const motif = version.motif ? ` · ${version.motif.libelle}` : '';
    return `${version.statut.libelle} · ${version.service.libelle}${periode}${duree}${motif}`;
  }

  protected async decider(correction: CorrectionAApprouver, approuver: boolean): Promise<void> {
    const cle = correction.serviceRendu;
    this.erreurs.set({ ...this.erreurs(), [cle]: '' });
    try {
      await this.service.decider(cle, correction.proposee.numero, approuver, texteOuRien(this.motifs[cle]));
      const message = approuver ? 'Correction approuvée.' : 'Correction refusée.';
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.chargerLesCorrections();
      await this.chargerLesEcarts();
    } catch (erreur) {
      this.erreurs.set({ ...this.erreurs(), [cle]: refusEnClair(erreur) });
    }
  }

  protected async chargerLesEcarts(): Promise<void> {
    this.erreurDeFile.set('');
    try {
      const file = await this.service.ecarts(this.du || undefined, this.au || undefined, this.equipe || undefined);
      this.file.set(file);
      this.du = file.du;
      this.au = file.au;
    } catch (erreur) {
      this.erreurDeFile.set(refusEnClair(erreur));
    }
  }

  private async chargerLesCorrections(): Promise<void> {
    try {
      this.corrections.set(await this.service.corrections());
    } catch {
      this.corrections.set([]);
    }
  }
}

import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_DES_SERVICES_RENDUS } from './libelles-des-services-rendus';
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
import { LIBELLES_SERVICES_RENDUS } from './libelles-services-rendus';
import { LIBELLES_SERVICE_SERVICES_RENDUS } from './libelles-service-services-rendus';
import { AnnonceDuRefus } from '../../noyau/refus-du-serveur';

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
  imports: [AnnonceDuRefus, FormsModule, RouterLink],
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
        <h1>{{ t('ecran.services-rendus.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.services-rendus.precision') }}</p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-corrections">
      <div class="ts-carte__entete">
        <h2 id="titre-corrections">{{ t('ecran.services-rendus.corrections') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste" [attr.aria-label]="t('ecran.services-rendus.corrections')">
          @for (correction of corrections(); track correction.serviceRendu) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">
                  {{ correction.jour }} · {{ correction.usager ?? t('ecran.services-rendus.sans-usager') }} ·
                  {{ correction.equipe }}
                </p>
                <p class="detail">{{ t('ecran.services-rendus.en-vigueur', { version: resume(correction.enVigueur) }) }}</p>
                <p class="detail">{{ t('ecran.services-rendus.proposee', { version: resume(correction.proposee) }) }}</p>
                <p class="ligne__meta">
                  {{
                    t('ecran.services-rendus.auteur-et-motif', {
                      auteur: correction.proposee.auteur,
                      motif: correction.proposee.motifDeCorrection ?? '',
                    })
                  }}
                </p>
                <a class="lien" [routerLink]="['/agenda/occurrences', correction.occurrence, 'service-rendu']">
                  {{ t('ecran.services-rendus.voir-l-occurrence', { jour: correction.jour }) }}
                </a>
              </div>
              @if (correction.peutDecider) {
                <form class="formulaire" (ngSubmit)="decider(correction, true)"
                      [attr.aria-label]="t('ecran.services-rendus.trancher', { jour: correction.jour })">
                  <div class="champ">
                    <label [for]="'motif-' + correction.serviceRendu">{{ t('ecran.services-rendus.motif') }}</label>
                    <textarea [id]="'motif-' + correction.serviceRendu" class="ts-champ__controle" name="motif"
                              maxlength="500" [(ngModel)]="motifs[correction.serviceRendu]"></textarea>
                  </div>
                  @if (erreurs()[correction.serviceRendu]; as erreur) {
                    <p class="erreur" role="alert" [tsRefusDuServeur]="erreur">{{ erreur }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">
                      {{ t('ecran.services-rendus.approuver') }}
                    </button>
                    <button type="button" class="ts-bouton" (click)="decider(correction, false)">
                      {{ t('ecran.services-rendus.refuser') }}
                    </button>
                  </div>
                </form>
              } @else {
                <p class="aide">{{ t('ecran.services-rendus.propre-correction') }}</p>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.services-rendus.aucune-correction') }}</li>
          }
        </ul>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-ecarts">
      <div class="ts-carte__entete">
        <h2 id="titre-ecarts">{{ t('ecran.services-rendus.file') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="chargerLesEcarts()" [attr.aria-label]="t('ecran.services-rendus.filtrer')">
          <div class="champ">
            <label for="ecarts-du">{{ t('ecran.services-rendus.du') }}</label>
            <input id="ecarts-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="ecarts-au">{{ t('ecran.services-rendus.au') }}</label>
            <input id="ecarts-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="champ">
            <label for="ecarts-equipe">{{ t('ecran.services-rendus.equipe') }}</label>
            <select id="ecarts-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="equipe">
              <option value="">{{ t('ecran.services-rendus.toutes-mes-equipes') }}</option>
              @for (choix of file()?.equipes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.services-rendus.afficher') }}</button>
        </form>
        @if (erreurDeFile()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeFile()">{{ erreurDeFile() }}</p>
        }
        @if (file(); as f) {
          <p class="totaux">
            {{
              t('ecran.services-rendus.totaux', {
                du: f.du,
                au: f.au,
                ecarts: '' + f.lignes.length,
                rapprochees: '' + f.occurrencesRapprochees,
              })
            }}
          </p>
          <ul class="liste" [attr.aria-label]="t('ecran.services-rendus.occurrences-en-ecart')">
            @for (ligne of f.lignes; track ligne.occurrence) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ heure(ligne.debut) }} · {{ ligne.service.libelle }}</p>
                  <p class="detail">
                    {{ ligne.usager ?? t('ecran.services-rendus.sans-usager') }} · {{ ligne.equipe }} ·
                    {{ ligne.intervenants.length ? ligne.intervenants.join(', ') : t('ecran.services-rendus.a-assigner') }}
                  </p>
                  <p class="detail">
                    {{ t('ecran.services-rendus.statut', { statut: ligne.statut ?? t('ecran.services-rendus.non-confirme') }) }}
                  </p>
                  <ul class="ecarts" [attr.aria-label]="t('ecran.services-rendus.ecarts-du', { heure: heure(ligne.debut) })">
                    @for (ecart of ligne.ecarts; track ecart.nature) {
                      <li>{{ ecart.libelle }}</li>
                    }
                  </ul>
                  @if (ligne.facturees?.length) {
                    <ul class="ecarts" [attr.aria-label]="t('ecran.services-rendus.facture-pour', { heure: heure(ligne.debut) })">
                      @for (facturee of ligne.facturees; track facturee.facture + facturee.rang) {
                        <li>
                          {{
                            t('ecran.services-rendus.ligne-facturee', {
                              facture: facturee.facture,
                              prestataire: facturee.prestataire,
                              rang: '' + facturee.rang,
                              ecarts: facturee.ecarts.length
                                ? facturee.ecarts.join('; ')
                                : t('ecran.services-rendus.concorde'),
                            })
                          }}
                        </li>
                      }
                    </ul>
                  }
                  <a class="lien" [routerLink]="['/agenda/occurrences', ligne.occurrence, 'service-rendu']">
                    {{ t('ecran.services-rendus.ouvrir-l-occurrence', { heure: heure(ligne.debut) }) }}
                  </a>
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.services-rendus.aucun-ecart') }}</li>
            }
          </ul>
          @if (f.factureesSansOccurrence?.length) {
            <h3 class="sous-titre">{{ t('ecran.services-rendus.facture-sans-occurrence') }}</h3>
            <ul class="liste" [attr.aria-label]="t('ecran.services-rendus.facture-sans-occurrence')">
              @for (facturee of f.factureesSansOccurrence; track facturee.facture + facturee.rang) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ facturee.jour }} · {{ facturee.service }}</p>
                    <p class="detail">
                      {{
                        t('ecran.services-rendus.facture-et-ligne', {
                          usager: facturee.usager,
                          facture: facturee.facture,
                          prestataire: facturee.prestataire,
                          rang: '' + facturee.rang,
                        })
                      }}
                    </p>
                    <p class="detail">
                      {{ facturee.ecarts.length ? facturee.ecarts.join('; ') : t('ecran.services-rendus.concorde-majuscule') }}
                    </p>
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
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DES_SERVICES_RENDUS, ...LIBELLES_SERVICES_RENDUS, ...LIBELLES_SERVICE_SERVICES_RENDUS });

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
    const duree = version.dureeMinutes ? (' ' + this.t('ecran.services-rendus.min', { dureeMinutes: version.dureeMinutes })) : '';
    const motif = version.motif ? ` · ${version.motif.libelle}` : '';
    return `${version.statut.libelle} · ${version.service.libelle}${periode}${duree}${motif}`;
  }

  protected async decider(correction: CorrectionAApprouver, approuver: boolean): Promise<void> {
    const cle = correction.serviceRendu;
    this.erreurs.set({ ...this.erreurs(), [cle]: '' });
    try {
      await this.service.decider(cle, correction.proposee.numero, approuver, texteOuRien(this.motifs[cle]));
      const message = this.t(
        approuver ? 'ecran.services-rendus.correction-approuvee' : 'ecran.services-rendus.correction-refusee',
      );
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.chargerLesCorrections();
      await this.chargerLesEcarts();
    } catch (erreur) {
      this.erreurs.set({ ...this.erreurs(), [cle]: refusEnClair(erreur, this.t) });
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
      this.erreurDeFile.set(refusEnClair(erreur, this.t));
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

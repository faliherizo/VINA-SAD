import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Choix, choixProposes } from '../organisation/service-organisation';
import { LIBELLES_MILIEU_DE_VIE } from './libelles-milieu-de-vie';
import { MilieuxDeVie, PeriodeDeMilieu, SaisieMilieu, ServiceMilieuDeVie } from './service-milieu-de-vie';

/** Le code du domicile dans la liste de départ : l'adresse proposée est alors le lieu de prestation de la fiche. */
const DOMICILE = 'DOMICILE';

/**
 * Le milieu de vie au dossier de l'usager (addenda 1, Q15; ADR-0172) : où il vit aujourd'hui — domicile, RPA, RI,
 * RTF… —, à quelle adresse et depuis quand, et l'historique des déclarations. Sous les droits de la fiche : qui la
 * modifie déclare un nouveau milieu depuis un jour; rien ne se réécrit.
 *
 * <p>Le formulaire s'ouvre dans le flux de la carte, à la place du bouton : rien ne recouvre la fiche. L'adresse est
 * proposée — celle de la ressource choisie, ou le lieu de prestation pour un domicile — et reste modifiable.
 */
@Component({
  selector: 'ts-milieu-de-vie',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule],
  styles: `
    .proprietes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
      gap: var(--ts-espace-3) var(--ts-espace-5);
      margin: 0;
    }

    .proprietes div {
      min-width: 0;
    }

    .proprietes dt,
    .aide,
    .vide,
    .ligne__meta {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .proprietes dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    h3 {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ligne__titre {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: center;
    }

    .ligne__texte {
      margin: var(--ts-espace-1) 0 0;
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
      margin-bottom: var(--ts-espace-4);
    }

    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(13rem, 1fr));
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

    .erreur {
      margin: 0;
      color: var(--ts-critique);
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-milieu-de-vie">
      <div class="ts-carte__entete">
        <h2 id="titre-milieu-de-vie">{{ t('ecran.milieu-de-vie.titre') }}</h2>
        @if (peutDeclarer() && !saisie() && lu()) {
          <button type="button" class="ts-bouton" (click)="ouvrir()">{{ t('ecran.milieu-de-vie.declarer') }}</button>
        }
      </div>
      <div class="ts-carte__corps">
        <p class="aide">{{ t('ecran.milieu-de-vie.precision-du-titre') }}</p>

        @if (saisie(); as formulaire) {
          <form class="formulaire" novalidate (ngSubmit)="enregistrer()"
                [attr.aria-describedby]="incomplet() ? 'erreur-milieu-de-vie' : null">
            <div class="grille">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="milieu-type">{{ t('ecran.milieu-de-vie.type') }}</label>
                <select id="milieu-type" class="ts-champ__controle" name="type" required
                        [ngModel]="formulaire.type" (ngModelChange)="choisirLeType($event)">
                  <option value="">{{ t('ecran.milieu-de-vie.choisir-un-type') }}</option>
                  @for (type of proposes(); track type.id) {
                    <option [value]="type.id">{{ type.libelle }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="milieu-ressource">{{ t('ecran.milieu-de-vie.ressource') }}</label>
                <select id="milieu-ressource" class="ts-champ__controle" name="ressource"
                        aria-describedby="aide-milieu-ressource"
                        [ngModel]="formulaire.ressource" (ngModelChange)="choisirLaRessource($event)">
                  <option value="">{{ t('ecran.milieu-de-vie.aucune-ressource') }}</option>
                  @for (ressource of milieux()?.ressources ?? []; track ressource.identifiant) {
                    <option [value]="ressource.identifiant">{{ ressource.nom }}</option>
                  }
                </select>
                <span id="aide-milieu-ressource" class="ts-champ__aide">{{ t('ecran.milieu-de-vie.aide-ressource') }}</span>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="milieu-depuis">{{ t('ecran.milieu-de-vie.depuis-le') }}</label>
                <input id="milieu-depuis" type="date" class="ts-champ__controle" name="depuis" required
                       aria-describedby="aide-milieu-depuis" [(ngModel)]="formulaire.depuis" />
                <span id="aide-milieu-depuis" class="ts-champ__aide">{{ t('ecran.milieu-de-vie.aide-depuis') }}</span>
              </div>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="milieu-adresse">{{ t('ecran.milieu-de-vie.adresse-d-intervention') }}</label>
              <input id="milieu-adresse" class="ts-champ__controle" name="adresse" maxlength="300"
                     aria-describedby="aide-milieu-adresse" [(ngModel)]="formulaire.adresse" />
              <span id="aide-milieu-adresse" class="ts-champ__aide">{{ t('ecran.milieu-de-vie.aide-adresse') }}</span>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="milieu-precision">{{ t('ecran.milieu-de-vie.precision') }}</label>
              <input id="milieu-precision" class="ts-champ__controle" name="precision" maxlength="200"
                     aria-describedby="aide-milieu-precision" [(ngModel)]="formulaire.precision" />
              <span id="aide-milieu-precision" class="ts-champ__aide">{{ t('ecran.milieu-de-vie.aide-precision') }}</span>
            </div>
            @if (incomplet()) {
              <p id="erreur-milieu-de-vie" class="erreur" role="alert">{{ t('ecran.milieu-de-vie.incomplet') }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.milieu-de-vie.enregistrer') }}</button>
              <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.milieu-de-vie.annuler') }}</button>
            </div>
          </form>
        }

        @if (indisponible()) {
          <p class="vide">{{ t('ecran.milieu-de-vie.indisponible') }}</p>
        } @else if (milieux(); as vue) {
          @if (vue.enVigueur; as courant) {
            <dl class="proprietes">
              <div><dt>{{ t('ecran.milieu-de-vie.milieu') }}</dt><dd>{{ courant.milieu }}</dd></div>
              <div><dt>{{ t('ecran.milieu-de-vie.adresse') }}</dt><dd>{{ courant.adresse }}</dd></div>
              <div><dt>{{ t('ecran.milieu-de-vie.depuis') }}</dt><dd>{{ courant.depuis | date: 'longDate' }}</dd></div>
            </dl>
          } @else {
            <p class="vide">{{ t('ecran.milieu-de-vie.aucun') }}</p>
          }

          @if (vue.periodes.length > 0) {
            <h3 id="titre-historique-milieu">{{ t('ecran.milieu-de-vie.historique') }}</h3>
            <ul class="liste" aria-labelledby="titre-historique-milieu">
              @for (periode of vue.periodes; track periode.identifiant) {
                <li class="ligne">
                  <div class="ligne__titre">
                    <strong>{{ periode.milieu }}</strong>
                    @if (periode.enVigueur) {
                      <span class="ts-badge ts-badge--succes">{{ t('ecran.milieu-de-vie.en-vigueur') }}</span>
                    } @else if (periode.remplacee) {
                      <span class="ts-badge ts-badge--neutre">{{ t('ecran.milieu-de-vie.remplacee') }}</span>
                    } @else if (aVenir(periode)) {
                      <span class="ts-badge ts-badge--information">{{ t('ecran.milieu-de-vie.a-venir') }}</span>
                    }
                  </div>
                  <p class="ligne__texte">{{ periode.adresse }}</p>
                  @if (!periode.remplacee) {
                    <p class="ligne__meta">{{ duree(periode) }}</p>
                  }
                  <p class="ligne__meta">
                    {{ t('ecran.milieu-de-vie.declaree-par', { par: periode.declarePar, le: (periode.declareLe | date: 'longDate') }) }}
                  </p>
                </li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
})
export class MilieuDeVie {
  protected readonly t = libellesDeLEcran(LIBELLES_MILIEU_DE_VIE);
  private readonly service = inject(ServiceMilieuDeVie);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly dates = new DateRegionale();

  /** Identifiant de l'usager. */
  readonly usager = input.required<string>();
  /** L'adresse du lieu de prestation de la fiche, en clair : proposée pour un domicile. */
  readonly adresseDePrestation = input<string | null>(null);

  protected readonly milieux = signal<MilieuxDeVie | null>(null);
  protected readonly lu = signal(false);
  protected readonly indisponible = signal(false);
  protected readonly types = signal<readonly Choix[]>([]);
  protected readonly saisie = signal<SaisieMilieu | null>(null);
  protected readonly incomplet = signal(false);

  /** Recopie l'appel exigerPermission de GererLeMilieuDeVie.declarer : les droits de la fiche (ADR-0026). */
  protected readonly peutDeclarer = computed(() =>
    this.contexte.possedeLaPermission('usager.fiches.modifier', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'),
  );

  /** Les milieux actifs, plus ceux que l'historique retient, même désactivés depuis. */
  protected readonly proposes = computed(() =>
    choixProposes(this.types(), (this.milieux()?.periodes ?? []).map((periode) => periode.type)),
  );

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
  }

  private async lire(usager: string): Promise<void> {
    try {
      this.milieux.set(await this.service.lire(usager));
      this.indisponible.set(false);
    } catch {
      // L'intercepteur l'a dit; la carte le redit sans rien montrer d'autre.
      this.indisponible.set(true);
    }
    this.lu.set(true);
  }

  protected async ouvrir(): Promise<void> {
    this.incomplet.set(false);
    this.saisie.set({ type: '', ressource: '', precision: '', adresse: '', depuis: '' });
    if (this.types().length === 0) {
      try {
        this.types.set(await this.service.types());
      } catch {
        // L'intercepteur l'a dit; seuls les milieux retenus sont proposés.
      }
    }
  }

  protected fermer(): void {
    this.saisie.set(null);
    this.incomplet.set(false);
  }

  /** Un domicile choisi sans adresse saisie : le lieu de prestation de la fiche est proposé. */
  protected choisirLeType(type: string): void {
    const saisie = this.saisie();
    if (!saisie) {
      return;
    }
    const code = this.proposes().find((choix) => choix.id === type)?.code;
    const adresse = !saisie.adresse && code === DOMICILE ? (this.adresseDePrestation() ?? '') : saisie.adresse;
    this.saisie.set({ ...saisie, type, adresse });
  }

  /** Une ressource choisie sans adresse saisie : son adresse au répertoire est proposée. */
  protected choisirLaRessource(ressource: string): void {
    const saisie = this.saisie();
    if (!saisie) {
      return;
    }
    const choisie = this.milieux()?.ressources.find((une) => une.identifiant === ressource);
    const adresse = !saisie.adresse && choisie?.adresse ? choisie.adresse : saisie.adresse;
    this.saisie.set({ ...saisie, ressource, adresse });
  }

  protected async enregistrer(): Promise<void> {
    const saisie = this.saisie();
    if (!saisie) {
      return;
    }
    this.incomplet.set(!saisie.type || !saisie.depuis);
    if (this.incomplet()) {
      return;
    }
    try {
      const vue = await this.service.declarer(this.usager(), saisie);
      this.milieux.set(vue);
      this.saisie.set(null);
      const declare = vue.periodes.find((periode) => periode.depuis === saisie.depuis) ?? vue.periodes[0];
      this.notifications.succes(this.t('ecran.milieu-de-vie.declare', { milieu: declare?.milieu ?? '' }));
    } catch {
      // Présenté par l'intercepteur : adresse manquante, ressource hors répertoire, droit retiré.
    }
  }

  /** Un milieu non remplacé, pas encore en vigueur, et dont aucun jour n'est passé. */
  protected aVenir(periode: PeriodeDeMilieu): boolean {
    return !periode.enVigueur && !periode.remplacee && !periode.jusquAu
      && (this.milieux()?.enVigueur?.depuis ?? '') < periode.depuis;
  }

  protected duree(periode: PeriodeDeMilieu): string {
    const depuis = this.dates.transform(periode.depuis, 'longDate') ?? periode.depuis;
    if (!periode.jusquAu) {
      return this.t('ecran.milieu-de-vie.periode-ouverte', { depuis });
    }
    const jusquAu = this.dates.transform(periode.jusquAu, 'longDate') ?? periode.jusquAu;
    return this.t('ecran.milieu-de-vie.periode-fermee', { depuis, jusquAu });
  }
}

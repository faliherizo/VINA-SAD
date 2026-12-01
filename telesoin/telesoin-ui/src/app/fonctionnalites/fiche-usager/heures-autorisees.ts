import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DateRegionale, NombreRegional } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Choix, choixProposes } from '../organisation/service-organisation';
import { LIBELLES_HEURES_AUTORISEES } from './libelles-heures-autorisees';
import {
  AutorisationDHeures,
  EtatDAutorisation,
  HeuresAutorisees as VueDesHeures,
  SaisieDHeures,
  ServiceHeuresAutorisees,
} from './service-heures-autorisees';

/** Le badge de chaque état : la couleur double le texte, jamais seule (WCAG 1.4.1). */
const BADGES: Readonly<Record<EtatDAutorisation, { classe: string; cle: keyof typeof LIBELLES_HEURES_AUTORISEES }>> = {
  EN_VIGUEUR: { classe: 'ts-badge--succes', cle: 'ecran.heures-autorisees.etat-en-vigueur' },
  A_VENIR: { classe: 'ts-badge--information', cle: 'ecran.heures-autorisees.etat-a-venir' },
  ECHUE: { classe: 'ts-badge--neutre', cle: 'ecran.heures-autorisees.etat-echue' },
  REMPLACEE: { classe: 'ts-badge--neutre', cle: 'ecran.heures-autorisees.etat-remplacee' },
};

/**
 * Les heures autorisées en allocation directe (CES/AAD) au dossier de l'usager (addenda 1, Q27 et Q37; ADR-0174) :
 * celles qui valent aujourd'hui, par service, et l'historique des décisions. Sous les droits de la fiche : qui la
 * modifie inscrit des heures, ou remplace une autorisation par une décision nouvelle; rien ne se réécrit.
 *
 * <p>Les heures effectuées n'apparaissent pas ici, et rien ne les demande : elles restent au Centre de traitement du
 * CES/AAD. Le formulaire s'ouvre dans le flux de la carte, à la place du bouton : rien ne recouvre la fiche.
 */
@Component({
  selector: 'ts-heures-autorisees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule],
  styles: `
    .aide,
    .vide,
    .ligne__meta {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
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

    .ligne__titre .ts-bouton {
      margin-inline-start: auto;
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

    .formulaire h3 {
      margin: 0;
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
    <section class="ts-carte" aria-labelledby="titre-heures-autorisees">
      <div class="ts-carte__entete">
        <h2 id="titre-heures-autorisees">{{ t('ecran.heures-autorisees.titre') }}</h2>
        @if (peutInscrire() && !saisie() && lu()) {
          <button type="button" class="ts-bouton" (click)="ouvrir(null)">{{ t('ecran.heures-autorisees.inscrire') }}</button>
        }
      </div>
      <div class="ts-carte__corps">
        <p class="aide">{{ t('ecran.heures-autorisees.precision-du-titre') }}</p>

        @if (saisie(); as formulaire) {
          <form class="formulaire" novalidate (ngSubmit)="enregistrer()" aria-labelledby="titre-saisie-heures"
                [attr.aria-describedby]="incomplet() ? 'erreur-heures-autorisees' : null">
            <h3 id="titre-saisie-heures">{{ titreDeLaSaisie() }}</h3>
            <div class="grille">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="heures-nombre">{{ t('ecran.heures-autorisees.heures') }}</label>
                <input id="heures-nombre" type="number" inputmode="decimal" min="0.25" step="0.25"
                       class="ts-champ__controle" name="heures" required aria-describedby="aide-heures-nombre"
                       [(ngModel)]="formulaire.heures" />
                <span id="aide-heures-nombre" class="ts-champ__aide">{{ t('ecran.heures-autorisees.aide-heures') }}</span>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="heures-periodicite">{{ t('ecran.heures-autorisees.periodicite') }}</label>
                <select id="heures-periodicite" class="ts-champ__controle" name="periodicite"
                        [(ngModel)]="formulaire.periodicite">
                  <option value="SEMAINE">{{ t('ecran.heures-autorisees.semaine') }}</option>
                  <option value="MOIS">{{ t('ecran.heures-autorisees.mois') }}</option>
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="heures-service">{{ t('ecran.heures-autorisees.service') }}</label>
                <select id="heures-service" class="ts-champ__controle" name="service" required
                        [(ngModel)]="formulaire.service">
                  <option value="">{{ t('ecran.heures-autorisees.choisir-un-service') }}</option>
                  @for (service of proposes(); track service.id) {
                    <option [value]="service.id">{{ service.libelle }}</option>
                  }
                </select>
              </div>
            </div>
            <div class="grille">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="heures-du">{{ t('ecran.heures-autorisees.du') }}</label>
                <input id="heures-du" type="date" class="ts-champ__controle" name="du" required
                       [(ngModel)]="formulaire.du" />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="heures-au">{{ t('ecran.heures-autorisees.au') }}</label>
                <input id="heures-au" type="date" class="ts-champ__controle" name="au" aria-describedby="aide-heures-au"
                       [(ngModel)]="formulaire.au" />
                <span id="aide-heures-au" class="ts-champ__aide">{{ t('ecran.heures-autorisees.aide-au') }}</span>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="heures-decidee-le">{{ t('ecran.heures-autorisees.decidee-le') }}</label>
                <input id="heures-decidee-le" type="date" class="ts-champ__controle" name="decideeLe" required
                       [(ngModel)]="formulaire.decideeLe" />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="heures-reference">{{ t('ecran.heures-autorisees.reference') }}</label>
                <input id="heures-reference" class="ts-champ__controle" name="reference" maxlength="100"
                       aria-describedby="aide-heures-reference" [(ngModel)]="formulaire.reference" />
                <span id="aide-heures-reference" class="ts-champ__aide">{{ t('ecran.heures-autorisees.aide-reference') }}</span>
              </div>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="heures-besoins">{{ t('ecran.heures-autorisees.besoins') }}</label>
              <input id="heures-besoins" class="ts-champ__controle" name="besoins" maxlength="500"
                     aria-describedby="aide-heures-besoins" [(ngModel)]="formulaire.besoins" />
              <span id="aide-heures-besoins" class="ts-champ__aide">{{ t('ecran.heures-autorisees.aide-besoins') }}</span>
            </div>
            @if (incomplet()) {
              <p id="erreur-heures-autorisees" class="erreur" role="alert">{{ t('ecran.heures-autorisees.incomplet') }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.heures-autorisees.enregistrer') }}</button>
              <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.heures-autorisees.annuler') }}</button>
            </div>
          </form>
        }

        @if (indisponible()) {
          <p class="vide">{{ t('ecran.heures-autorisees.indisponible') }}</p>
        } @else if (heures(); as vue) {
          @if (vue.enVigueur.length === 0) {
            <p class="vide">{{ t('ecran.heures-autorisees.aucune') }}</p>
          }

          @if (vue.historique.length > 0) {
            <h3 id="titre-historique-heures">{{ t('ecran.heures-autorisees.historique') }}</h3>
            <ul class="liste" aria-labelledby="titre-historique-heures">
              @for (autorisation of vue.historique; track autorisation.identifiant) {
                <li class="ligne">
                  <div class="ligne__titre">
                    <strong>{{ quantite(autorisation) }} — {{ autorisation.service.libelle }}</strong>
                    <span class="ts-badge {{ badge(autorisation).classe }}">{{ t(badge(autorisation).cle) }}</span>
                    @if (peutInscrire() && !saisie() && autorisation.etat !== 'REMPLACEE') {
                      <button type="button" class="ts-bouton" (click)="ouvrir(autorisation)"
                              [attr.aria-label]="t('ecran.heures-autorisees.remplacer-l-autorisation', { heures: quantite(autorisation), service: autorisation.service.libelle })">
                        {{ t('ecran.heures-autorisees.remplacer') }}
                      </button>
                    }
                  </div>
                  @if (autorisation.besoins) {
                    <p class="ligne__texte">{{ autorisation.besoins }}</p>
                  }
                  <p class="ligne__meta">{{ periode(autorisation) }}</p>
                  <p class="ligne__meta">{{ decision(autorisation) }}</p>
                  <p class="ligne__meta">
                    {{ t('ecran.heures-autorisees.inscrite-par', { par: autorisation.inscritePar, le: (autorisation.inscriteLe | date: 'longDate') }) }}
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
export class HeuresAutorisees {
  protected readonly t = libellesDeLEcran(LIBELLES_HEURES_AUTORISEES);
  private readonly service = inject(ServiceHeuresAutorisees);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly dates = new DateRegionale();
  private readonly nombres = new NombreRegional();

  /** Identifiant de l'usager. */
  readonly usager = input.required<string>();

  protected readonly heures = signal<VueDesHeures | null>(null);
  protected readonly lu = signal(false);
  protected readonly indisponible = signal(false);
  protected readonly services = signal<readonly Choix[]>([]);
  protected readonly saisie = signal<SaisieDHeures | null>(null);
  protected readonly remplacee = signal<AutorisationDHeures | null>(null);
  protected readonly incomplet = signal(false);

  /** Recopie l'appel exigerPermission de GererLesHeuresAutorisees.autoriser : les droits de la fiche (ADR-0026). */
  protected readonly peutInscrire = computed(() =>
    this.contexte.possedeLaPermission('usager.fiches.modifier', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'),
  );

  /** Les services actifs, plus ceux que l'historique retient, même désactivés depuis. */
  protected readonly proposes = computed(() =>
    choixProposes(this.services(), (this.heures()?.historique ?? []).map((autorisation) => autorisation.service)),
  );

  protected readonly titreDeLaSaisie = computed(() => {
    const remplacee = this.remplacee();
    return remplacee
      ? this.t('ecran.heures-autorisees.remplacer-l-autorisation',
        { heures: this.quantite(remplacee), service: remplacee.service.libelle })
      : this.t('ecran.heures-autorisees.inscrire');
  });

  constructor() {
    effect(() => {
      void this.lire(this.usager());
    });
  }

  private async lire(usager: string): Promise<void> {
    try {
      this.heures.set(await this.service.lire(usager));
      this.indisponible.set(false);
    } catch {
      // L'intercepteur l'a dit; la carte le redit sans rien montrer d'autre.
      this.indisponible.set(true);
    }
    this.lu.set(true);
  }

  /** Ouvre le formulaire : vide, ou repris d'une autorisation que la décision nouvelle remplace. */
  protected async ouvrir(remplacee: AutorisationDHeures | null): Promise<void> {
    this.incomplet.set(false);
    this.remplacee.set(remplacee);
    this.saisie.set({
      heures: remplacee ? String(remplacee.heures) : '',
      periodicite: remplacee?.periodicite ?? 'SEMAINE',
      service: remplacee?.service.id ?? '',
      besoins: remplacee?.besoins ?? '',
      du: '', au: '', decideeLe: '', reference: '',
      remplace: remplacee?.identifiant ?? '',
    });
    if (this.services().length === 0) {
      try {
        this.services.set(await this.service.services());
      } catch {
        // L'intercepteur l'a dit; seuls les services retenus à l'historique sont proposés.
      }
    }
  }

  protected fermer(): void {
    this.saisie.set(null);
    this.remplacee.set(null);
    this.incomplet.set(false);
  }

  protected async enregistrer(): Promise<void> {
    const saisie = this.saisie();
    if (!saisie) {
      return;
    }
    this.incomplet.set(!String(saisie.heures ?? '').trim() || !saisie.service || !saisie.du || !saisie.decideeLe);
    if (this.incomplet()) {
      return;
    }
    try {
      const vue = await this.service.autoriser(this.usager(), { ...saisie, heures: String(saisie.heures) });
      this.heures.set(vue);
      this.fermer();
      const inscrite = vue.historique[0];
      this.notifications.succes(this.t('ecran.heures-autorisees.inscrites',
        { heures: inscrite ? `${this.quantite(inscrite)} — ${inscrite.service.libelle}` : '' }));
    } catch {
      // Présenté par l'intercepteur : plafond de la période, autorisation déjà remplacée, droit retiré.
    }
  }

  protected badge(autorisation: AutorisationDHeures): (typeof BADGES)[EtatDAutorisation] {
    return BADGES[autorisation.etat];
  }

  protected quantite(autorisation: AutorisationDHeures): string {
    // Un nombre et un jour toujours présents : les tubes n'y rendent jamais null.
    const heures = String(this.nombres.transform(autorisation.heures, '1.0-2'));
    return autorisation.periodicite === 'MOIS'
      ? this.t('ecran.heures-autorisees.par-mois', { heures })
      : this.t('ecran.heures-autorisees.par-semaine', { heures });
  }

  protected periode(autorisation: AutorisationDHeures): string {
    const du = this.jour(autorisation.du);
    if (!autorisation.au) {
      return this.t('ecran.heures-autorisees.periode-ouverte', { du });
    }
    return this.t('ecran.heures-autorisees.periode-fermee', { du, au: this.jour(autorisation.au) });
  }

  protected decision(autorisation: AutorisationDHeures): string {
    const le = this.jour(autorisation.decideeLe);
    return autorisation.reference
      ? this.t('ecran.heures-autorisees.decision-reference', { reference: autorisation.reference, le })
      : this.t('ecran.heures-autorisees.decision', { le });
  }

  private jour(jour: string): string {
    return String(this.dates.transform(jour, 'longDate'));
  }
}

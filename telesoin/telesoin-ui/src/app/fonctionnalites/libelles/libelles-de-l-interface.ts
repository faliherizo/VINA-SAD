import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { LibellesDeLInterface as LibellesAffiches } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_LIBELLES_DE_L_INTERFACE } from './libelles-libelles-de-l-interface';

interface VueTraduction {
  readonly langue: string;
  readonly livre: string;
  readonly surcharge: string | null;
  readonly auteur: string | null;
  readonly saisieA: string | null;
  readonly parametres: readonly string[];
}

interface VueLibelle {
  readonly cle: string;
  readonly traductions: readonly VueTraduction[];
}

interface VueSurcharge {
  readonly cle: string;
  readonly langue: string;
  readonly valeur?: string | null;
  readonly auteur: string;
  readonly saisieA: string;
}

/** Nombre de libellés montrés à la fois. */
const TRANCHE = 50;

/** Nom de chaque langue livrée, dans la langue de l'écran. */
const LANGUES: Readonly<Record<string, string>> = { fr: 'Français', en: 'Anglais' };

/**
 * Libellés de l'interface (critère 1.2, ADR-0087) — l'administration de l'établissement renomme les
 * écrans et les menus, par clé de traduction et par langue, et peut revenir au libellé livré.
 *
 * <p>L'écran ne valide rien lui-même : le serveur refuse ce qui viole une règle (vide, trop long, HTML,
 * paramètre perdu) et son message s'affiche dans la région « Messages ». Après un changement, les
 * libellés de la coquille sont relus : le menu change sans redémarrage.
 */
@Component({
  selector: 'ts-libelles-de-l-interface',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.libelles-de-l-interface.libelles-de-l-interface') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.libelles-de-l-interface.renommez-les-ecrans-et-les-menus-pour-votre') }}
        </p>
      </div>
    </header>

    <form class="recherche" role="search" novalidate (submit)="$event.preventDefault(); rechercher()">
      <div class="ts-champ">
        <label class="ts-champ__intitule" for="recherche-libelle">{{ t('ecran.libelles-de-l-interface.rechercher-un-libelle') }}</label>
        <input
          id="recherche-libelle"
          class="ts-champ__controle"
          type="search"
          [value]="recherche()"
          (input)="recherche.set($any($event.target).value)"
        />
      </div>
      <button type="submit" class="ts-bouton">{{ t('ecran.libelles-de-l-interface.rechercher') }}</button>
    </form>

    <p class="attenue" role="status">{{ etat() }}</p>

    @for (libelle of montres(); track libelle.cle) {
      <section class="ts-carte" [attr.aria-labelledby]="identifiant(libelle.cle, 'titre')">
        <div class="ts-carte__entete">
          <h2 [id]="identifiant(libelle.cle, 'titre')">{{ titre(libelle) }}</h2>
          <code class="cle">{{ libelle.cle }}</code>
        </div>
        <div class="ts-carte__corps">
          @for (traduction of libelle.traductions; track traduction.langue) {
            <div class="traduction">
              <p class="langue"><strong>{{ langue(traduction.langue) }}</strong></p>
              <p>{{ t('ecran.libelles-de-l-interface.livre', { livre: traduction.livre }) }}</p>
              @if (traduction.surcharge !== null) {
                <p>
                  {{ t('ecran.libelles-de-l-interface.votre-libelle') }} <strong>{{ traduction.surcharge }}</strong>
                  <span class="attenue"> — {{ traduction.auteur }}, {{ traduction.saisieA | date: 'medium' }}</span>
                </p>
              } @else {
                <p class="attenue">{{ t('ecran.libelles-de-l-interface.aucune-surcharge-le-libelle-livre-s-affiche') }}</p>
              }
              @if (traduction.parametres.length > 0) {
                <p class="attenue">{{ t('ecran.libelles-de-l-interface.parametres-a-garder', { parametres: parametres(traduction) }) }}</p>
              }

              @if (enEdition() === cleDEdition(libelle.cle, traduction.langue)) {
                <form class="edition" novalidate (submit)="$event.preventDefault(); enregistrer(libelle.cle, traduction.langue)">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="identifiant(libelle.cle, traduction.langue)">
                      {{ t('ecran.libelles-de-l-interface.nouveau-libelle', { langue: langue(traduction.langue) }) }}
                    </label>
                    <input
                      class="ts-champ__controle"
                      [id]="identifiant(libelle.cle, traduction.langue)"
                      type="text"
                      [value]="saisie()"
                      (input)="saisie.set($any($event.target).value)"
                    />
                  </div>
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.libelles-de-l-interface.enregistrer') }}</button>
                    <button type="button" class="ts-bouton" (click)="annuler()">{{ t('ecran.libelles-de-l-interface.annuler') }}</button>
                  </div>
                </form>
              } @else {
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="modifier(libelle.cle, traduction)">
                    {{ t('ecran.libelles-de-l-interface.modifier') }}<span class="ts-lecteur-ecran"> — {{ libelle.cle }} ({{ langue(traduction.langue) }})</span>
                  </button>
                  @if (traduction.surcharge !== null) {
                    <button type="button" class="ts-bouton" (click)="retablir(libelle.cle, traduction.langue)">
                      {{ t('ecran.libelles-de-l-interface.revenir-au-libelle-livre') }}<span class="ts-lecteur-ecran">
                        — {{ libelle.cle }} ({{ langue(traduction.langue) }})</span
                      >
                    </button>
                  }
                </div>
              }
            </div>
          }

          <div class="actions">
            <button
              type="button"
              class="ts-bouton"
              [attr.aria-expanded]="historiqueOuvert() === libelle.cle"
              (click)="basculerLHistorique(libelle.cle)"
            >
              {{ t('ecran.libelles-de-l-interface.historique') }}<span class="ts-lecteur-ecran"> — {{ libelle.cle }}</span>
            </button>
          </div>
          @if (historiqueOuvert() === libelle.cle) {
            @if (historique().length > 0) {
              <ul class="historique">
                @for (geste of historique(); track geste.saisieA + geste.langue) {
                  <li>{{ decrire(geste) }} — {{ geste.auteur }}, {{ geste.saisieA | date: 'medium' }}</li>
                }
              </ul>
            } @else {
              <p class="attenue">{{ t('ecran.libelles-de-l-interface.ce-libelle-n-a-jamais-ete-modifie') }}</p>
            }
          }
        </div>
      </section>
    }

    @if (reste()) {
      <button type="button" class="ts-bouton" (click)="montrerLaSuite()">{{ t('ecran.libelles-de-l-interface.afficher-plus') }}</button>
    }
  `,
  styles: `
    .recherche {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: end;
      margin-bottom: var(--ts-espace-3);
    }

    .recherche .ts-champ {
      flex: 1 1 16rem;
    }

    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-3);
    }

    .ts-carte__entete {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      align-items: baseline;
    }

    .cle {
      overflow-wrap: anywhere;
      font-size: var(--ts-taille-s);
    }

    .traduction {
      padding-bottom: var(--ts-espace-3);
    }

    .traduction p {
      margin: var(--ts-espace-1) 0 0;
      overflow-wrap: anywhere;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-2);
    }

    .edition {
      margin-top: var(--ts-espace-2);
    }

    .attenue {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .historique {
      margin: var(--ts-espace-2) 0 0;
      padding-left: var(--ts-espace-3);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }
  `,
})
export class LibellesDeLInterface implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_LIBELLES_DE_L_INTERFACE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly affiches = inject(LibellesAffiches);

  protected readonly libelles = signal<readonly VueLibelle[]>([]);
  /** Plusieurs milliers de libellés (ADR-0108) : montrés par tranches, la recherche portant sur tous. */
  private readonly nombreMontre = signal(TRANCHE);
  protected readonly montres = computed(() => this.libelles().slice(0, this.nombreMontre()));
  protected readonly reste = computed(() => this.libelles().length > this.nombreMontre());
  protected readonly chargement = signal(true);
  protected readonly recherche = signal('');
  protected readonly enEdition = signal<string | null>(null);
  protected readonly saisie = signal('');
  protected readonly historiqueOuvert = signal<string | null>(null);
  protected readonly historique = signal<readonly VueSurcharge[]>([]);

  ngOnInit(): void {
    void this.charger();
  }

  protected montrerLaSuite(): void {
    this.nombreMontre.update((nombre) => nombre + TRANCHE);
  }

  protected etat(): string {
    if (this.chargement()) {
      return this.t('ecran.libelles-de-l-interface.chargement');
    }
    const nombre = this.libelles().length;
    return nombre === 0 ? this.t('ecran.libelles-de-l-interface.aucun-libelle-ne-correspond') : this.t(nombre > 1 ? 'ecran.libelles-de-l-interface.libelles' : 'ecran.libelles-de-l-interface.libelle', { nombre });
  }

  protected identifiant(cle: string, suffixe: string): string {
    return `libelle-${cle.replaceAll('.', '-')}-${suffixe}`;
  }

  protected cleDEdition(cle: string, langue: string): string {
    return `${cle}/${langue}`;
  }

  protected langue(code: string): string {
    return LANGUES[code] ?? code;
  }

  /** Le libellé tel qu'il s'affiche en français, pour nommer la carte. */
  protected titre(libelle: VueLibelle): string {
    const francais = libelle.traductions.find((traduction) => traduction.langue === 'fr') ?? libelle.traductions[0];
    return francais ? (francais.surcharge ?? francais.livre) : libelle.cle;
  }

  /** Ce qu'un geste de l'historique a fait : le texte retenu, ou le retour au livré. */
  protected decrire(geste: VueSurcharge): string {
    // L'API omet un champ nul : le retour au livré arrive sans « valeur », et non avec `null`.
    const quoi = geste.valeur === null || geste.valeur === undefined ? this.t('ecran.libelles-de-l-interface.retour-au-libelle-livre') : `« ${geste.valeur} »`;
    return `${this.langue(geste.langue)} : ${quoi}`;
  }

  protected parametres(traduction: VueTraduction): string {
    return traduction.parametres.map((nom) => `{{${nom}}}`).join(', ');
  }

  protected rechercher(): Promise<void> {
    return this.charger();
  }

  protected modifier(cle: string, traduction: VueTraduction): void {
    this.saisie.set(traduction.surcharge ?? traduction.livre);
    this.enEdition.set(this.cleDEdition(cle, traduction.langue));
  }

  protected annuler(): void {
    this.enEdition.set(null);
  }

  protected async enregistrer(cle: string, langue: string): Promise<void> {
    try {
      await firstValueFrom(this.http.put(this.adresse(cle, langue), { valeur: this.saisie() }));
      this.notifications.succes(this.t('ecran.libelles-de-l-interface.libelle-enregistre'), this.t('ecran.libelles-de-l-interface.s-affiche-desormais', { saisie: this.saisie().trim(), langue: this.langue(langue) }));
      this.enEdition.set(null);
      await this.apresUnChangement(cle);
    } catch {
      // Le refus du serveur (vide, trop long, HTML, paramètre perdu) est affiché par l'intercepteur.
    }
  }

  protected async retablir(cle: string, langue: string): Promise<void> {
    try {
      await firstValueFrom(this.http.delete(this.adresse(cle, langue)));
      this.notifications.succes(this.t('ecran.libelles-de-l-interface.libelle-livre-retabli'), this.t('ecran.libelles-de-l-interface.affiche-de-nouveau-le-texte-livre', { cle, langue: this.langue(langue) }));
      await this.apresUnChangement(cle);
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async basculerLHistorique(cle: string): Promise<void> {
    if (this.historiqueOuvert() === cle) {
      this.historiqueOuvert.set(null);
      return;
    }
    await this.lireLHistorique(cle);
    this.historiqueOuvert.set(cle);
  }

  private async apresUnChangement(cle: string): Promise<void> {
    await Promise.all([this.charger(), this.affiches.charger()]);
    if (this.historiqueOuvert() === cle) {
      await this.lireLHistorique(cle);
    }
  }

  private async lireLHistorique(cle: string): Promise<void> {
    try {
      this.historique.set(
        await firstValueFrom(
          this.http.get<VueSurcharge[]>(urlApi(`/api/administration/libelles/${encodeURIComponent(cle)}/historique`)),
        ),
      );
    } catch {
      this.historique.set([]);
    }
  }

  private adresse(cle: string, langue: string): string {
    return urlApi(`/api/administration/libelles/${encodeURIComponent(cle)}/${encodeURIComponent(langue)}`);
  }

  private async charger(): Promise<void> {
    this.chargement.set(true);
    const recherche = this.recherche().trim();
    try {
      this.libelles.set(
        await firstValueFrom(
          this.http.get<VueLibelle[]>(urlApi('/api/administration/libelles'), {
            params: recherche ? new HttpParams().set('recherche', recherche) : new HttpParams(),
          }),
        ),
      );
    } catch {
      this.libelles.set([]);
    } finally {
      this.chargement.set(false);
    }
  }
}

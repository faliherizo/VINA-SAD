import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Dialogue } from '../../partage/dialogue';
import { DemandeDeSoutien, PrioriteDeSoutien } from '../billetterie/service-billetterie';
import { LIBELLES_SUPER_ADMINISTRATION } from './libelles-super-administration';

interface ModuleDeLEtablissement {
  readonly cle: string;
  readonly socle: boolean;
  readonly actif: boolean;
  readonly dependances: readonly string[];
}

interface LibelleDeModule {
  readonly cle: string;
  readonly libelle: string;
}

interface CompteResume {
  readonly actif: boolean;
  readonly verrouille: boolean;
}

const PRIORITES: readonly PrioriteDeSoutien[] = ['P1', 'P2', 'P3', 'P4'];

/**
 * ADR-0204 — l'espace de super-administration de l'établissement : ses modules, ses demandes de soutien par
 * priorité (P1 à P4) et ses comptes, réunis sur un écran.
 *
 * <p>Les règles des modules (socle, dépendances) sont celles du serveur, qui refuse en expliquant; l'écran
 * n'en recopie aucune. La priorité comptée est celle que le soutien attribue, qui fait foi : une demande encore
 * sans priorité est « à qualifier », quelle que soit la gravité que son auteur a déclarée.
 */
@Component({
  selector: 'ts-super-administration',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Dialogue, RouterLink],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.super-administration.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.super-administration.precision') }}</p>
      </div>
    </header>

    <div class="espace">
      <section class="ts-carte" aria-labelledby="titre-soutien">
        <div class="ts-carte__entete">
          <h2 id="titre-soutien">{{ t('ecran.super-administration.soutien') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="precision">{{ t('ecran.super-administration.soutien-precision') }}</p>
          @if (soutienIndisponible()) {
            <p>{{ t('ecran.super-administration.indisponible') }}</p>
          } @else {
            <ul class="priorites">
              @for (ligne of parPriorite(); track ligne.cle) {
                <li class="priorite" [attr.data-priorite]="ligne.cle">
                  <span class="priorite__nom">{{ ligne.nom }}</span>
                  <span class="priorite__nombre">{{ t('ecran.super-administration.nombre', { nombre: ligne.nombre }) }}</span>
                </li>
              }
            </ul>
          }
          <a class="ts-bouton lien" routerLink="/demandes-de-soutien">{{ t('ecran.super-administration.ouvrir-les-demandes') }}</a>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-comptes">
        <div class="ts-carte__entete">
          <h2 id="titre-comptes">{{ t('ecran.super-administration.comptes') }}</h2>
        </div>
        <div class="ts-carte__corps">
          @if (comptes(); as liste) {
            <p class="comptes">{{ t('ecran.super-administration.comptes-actifs', { actifs: actifs(), total: liste.length }) }}</p>
            @if (verrouilles() > 0) {
              <p class="precision">{{ t('ecran.super-administration.comptes-verrouilles', { nombre: verrouilles() }) }}</p>
            }
          } @else {
            <p>{{ t('ecran.super-administration.indisponible') }}</p>
          }
          <a class="ts-bouton lien" routerLink="/administration">{{ t('ecran.super-administration.gerer-les-comptes') }}</a>
        </div>
      </section>

      <section class="ts-carte modules-carte" aria-labelledby="titre-modules">
        <div class="ts-carte__entete">
          <h2 id="titre-modules">{{ t('ecran.super-administration.modules') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="precision">{{ t('ecran.super-administration.modules-precision') }}</p>
          <ul class="modules" [attr.aria-label]="t('ecran.super-administration.liste-des-modules')">
            @for (module of modules(); track module.cle) {
              <li class="module">
                <div class="module__texte">
                  <span class="module__libelle">{{ libelle(module.cle) }}</span>
                  <span class="module__etat">{{ etat(module) }}</span>
                  @if (module.dependances.length > 0) {
                    <span class="module__requis">{{ t('ecran.super-administration.requiert', { libelles: libelles(module.dependances) }) }}</span>
                  }
                </div>
                @if (!module.socle) {
                  @if (module.actif) {
                    <button type="button" class="ts-bouton" (click)="aDesactiver.set(module.cle)">
                      {{ t('ecran.super-administration.desactiver') }}<span class="ts-lecteur-ecran"> — {{ libelle(module.cle) }}</span>
                    </button>
                  } @else {
                    <button type="button" class="ts-bouton" (click)="activer(module.cle)">
                      {{ t('ecran.super-administration.activer') }}<span class="ts-lecteur-ecran"> — {{ libelle(module.cle) }}</span>
                    </button>
                  }
                }
              </li>
            }
          </ul>
        </div>
      </section>
    </div>

    <ts-dialogue
      [titre]="t('ecran.super-administration.desactiver-un-module')"
      [ouvert]="aDesactiver() !== null"
      (ferme)="aDesactiver.set(null)"
    >
      @if (aDesactiver(); as cle) {
        <p>{{ t('ecran.super-administration.confirmer-la-desactivation', { libelle: libelle(cle) }) }}</p>
        <div class="actions">
          <button type="button" class="ts-bouton" (click)="aDesactiver.set(null)">{{ t('ecran.super-administration.annuler') }}</button>
          <button type="button" class="ts-bouton ts-bouton--principal" (click)="desactiver(cle)">
            {{ t('ecran.super-administration.desactiver') }}
          </button>
        </div>
      }
    </ts-dialogue>
  `,
  styles: `
    .espace {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 20rem), 1fr));
      gap: var(--ts-espace-4);
      align-items: start;
    }

    .modules-carte {
      grid-column: 1 / -1;
    }

    .precision,
    .module__etat,
    .module__requis {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .precision {
      margin: 0 0 var(--ts-espace-3);
    }

    .priorites,
    .modules {
      list-style: none;
      margin: 0 0 var(--ts-espace-3);
      padding: 0;
    }

    .priorite {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2) 0;
      border-bottom: 1px solid var(--ts-bordure);
    }

    .priorite__nom,
    .module__libelle {
      font-weight: 600;
    }

    .comptes {
      margin: 0 0 var(--ts-espace-2);
    }

    .lien {
      display: inline-flex;
      align-items: center;
      min-height: 2.75rem;
      margin-top: var(--ts-espace-2);
    }

    .module {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2) 0;
      border-bottom: 1px solid var(--ts-bordure);
    }

    .module__texte {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
      flex: 1 1 14rem;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: var(--ts-espace-2);
    }
  `,
})
export class SuperAdministration implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_SUPER_ADMINISTRATION);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly modules = signal<readonly ModuleDeLEtablissement[]>([]);
  protected readonly aDesactiver = signal<string | null>(null);
  protected readonly comptes = signal<readonly CompteResume[] | null>(null);
  protected readonly soutienIndisponible = signal(false);
  private readonly demandes = signal<readonly DemandeDeSoutien[]>([]);
  private readonly libellesParCle = signal<ReadonlyMap<string, string>>(new Map());

  protected readonly actifs = computed(() => (this.comptes() ?? []).filter((compte) => compte.actif).length);
  protected readonly verrouilles = computed(() => (this.comptes() ?? []).filter((compte) => compte.verrouille).length);

  protected readonly parPriorite = computed(() => {
    const enCours = this.demandes().filter((demande) => demande.etat !== 'FERME');
    const lignes = PRIORITES.map((priorite) => ({
      cle: priorite,
      nom: this.t('ecran.super-administration.priorite', { priorite }),
      nombre: enCours.filter((demande) => demande.priorite === priorite).length,
    }));
    return [
      ...lignes,
      {
        cle: 'a-qualifier',
        nom: this.t('ecran.super-administration.a-qualifier'),
        nombre: enCours.filter((demande) => !demande.priorite).length,
      },
    ];
  });

  ngOnInit(): void {
    void this.chargerLesLibelles();
    void this.chargerLesModules();
    void this.chargerLesDemandes();
    void this.chargerLesComptes();
  }

  protected libelle(cle: string): string {
    return this.libellesParCle().get(cle) ?? cle;
  }

  protected libelles(cles: readonly string[]): string {
    return cles.map((cle) => this.libelle(cle)).join(' · ');
  }

  protected etat(module: ModuleDeLEtablissement): string {
    if (module.socle) {
      return this.t('ecran.super-administration.socle');
    }
    return this.t(module.actif ? 'ecran.super-administration.actif' : 'ecran.super-administration.inactif');
  }

  protected async activer(cle: string): Promise<void> {
    await this.basculer(cle, 'activation', 'ecran.super-administration.module-active');
  }

  protected async desactiver(cle: string): Promise<void> {
    this.aDesactiver.set(null);
    await this.basculer(cle, 'desactivation', 'ecran.super-administration.module-desactive');
  }

  private async basculer(
    cle: string,
    sens: 'activation' | 'desactivation',
    succes: 'ecran.super-administration.module-active' | 'ecran.super-administration.module-desactive',
  ): Promise<void> {
    try {
      await firstValueFrom(this.http.post(urlApi(`/api/etablissement/modules/${encodeURIComponent(cle)}/${sens}`), {}));
      this.notifications.succes(this.t('ecran.super-administration.modules-mis-a-jour'), this.t(succes, { libelle: this.libelle(cle) }));
    } catch {
      // Le refus du serveur (dépendance, socle, module requis) est déjà affiché par l'intercepteur.
    }
    await this.chargerLesModules();
  }

  private async chargerLesModules(): Promise<void> {
    this.modules.set(
      await firstValueFrom(this.http.get<ModuleDeLEtablissement[]>(urlApi('/api/etablissement/modules'))).catch(() => []),
    );
  }

  private async chargerLesLibelles(): Promise<void> {
    const libelles = await firstValueFrom(
      this.http.get<LibelleDeModule[]>(urlApi('/api/etablissement/modules/libelles')),
    ).catch(() => []);
    this.libellesParCle.set(new Map(libelles.map((module) => [module.cle, module.libelle] as const)));
  }

  private async chargerLesDemandes(): Promise<void> {
    try {
      this.demandes.set(await firstValueFrom(this.http.get<DemandeDeSoutien[]>(urlApi('/api/soutien/demandes'))));
    } catch {
      this.soutienIndisponible.set(true);
    }
  }

  private async chargerLesComptes(): Promise<void> {
    this.comptes.set(
      await firstValueFrom(this.http.get<CompteResume[]>(urlApi('/api/administration/comptes'))).catch(() => null),
    );
  }
}

import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import { RegistreIa, VueGouvernanceIa, VueMoteurIa, VueSystemeDIa, lieuDuMoteur, natureDuMoteur } from './registre-ia';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_GOUVERNANCE_IA } from './libelles-gouvernance-ia';
import { LIBELLES_REGISTRE_IA } from './libelles-registre-ia';

/** Ce que l'établissement saisit pour retenir un moteur (ADR-0027). */
interface SaisieDeChoix {
  moteur: string;
  effectifDu: string;
  motif: string;
}

/** Permission du module « plateforme » : retenir le moteur d'un système d'IA (Devis 20.3). */
export const PERMISSION_CHOISIR_LE_MOTEUR = 'plateforme.gouvernance-ia.choisir-moteur';

/**
 * Gouvernance de l'IA, côté établissement (FONC-S13, Contrat 10.26; Devis 20.3, 21.1-21.4) — ce que
 * l'organisme a autorisé, restreint ou retiré, la fiche de chaque système, et le moteur que
 * l'établissement retient pour chacun.
 *
 * <p>Le registre des autorisations reste en lecture seule : l'autorisation lie l'organisme au
 * fournisseur, qui la tient. Le choix du moteur, lui, appartient à l'établissement (ADR-0027) : il se
 * fait ici, daté et motivé, et un modèle n'est retenu que sous autorisation en vigueur — c'est le
 * serveur qui le décide et qui dit pourquoi. L'inventaire et les fiches s'exportent pour l'organisme.
 *
 * <p>Critère 1.2 (ADR-0122) : l'écran et la fiche des systèmes suivent la langue choisie; l'inventaire exporté
 * reste en français, la langue des documents remis à l'organisme.
 */
@Component({
  selector: 'ts-gouvernance-ia',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RegistreIa],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.gouvernance-ia.gouvernance-de-l-ia') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.gouvernance-ia.les-autorisations-ecrites-de-l-organisme') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-gouvernance">
      <div class="ts-carte__entete"><h2 id="titre-gouvernance">{{ t('ecran.gouvernance-ia.registre') }}</h2></div>
      <div class="ts-carte__corps">
        @if (gouvernance(); as vue) {
          <ts-registre-ia [gouvernance]="vue" prefixe="gouvernance-etablissement" />
        } @else {
          <p class="attenue">{{ t(chargement() ? 'ecran.gouvernance-ia.chargement' : 'ecran.gouvernance-ia.le-registre-est-indisponible-pour-le-moment') }}</p>
        }
      </div>
    </section>

    @if (gouvernance(); as vue) {
      <section class="ts-carte" aria-labelledby="titre-moteurs">
        <div class="ts-carte__entete"><h2 id="titre-moteurs">{{ t('ecran.gouvernance-ia.moteurs-retenus-et-inventaire') }}</h2></div>
        <div class="ts-carte__corps">
          <p class="attenue">
            {{ t('ecran.gouvernance-ia.la-plateforme-offre-pour-chaque-systeme') }}
          </p>
          <div class="export">
            <button type="button" class="ts-bouton" [disabled]="exportEnCours()" (click)="exporter()">
              {{ t('ecran.gouvernance-ia.exporter-l-inventaire-et-les-fiches-json') }}
            </button>
            <p class="attenue" role="status">{{ dernierExport() }}</p>
          </div>

          @for (usage of vue.usages; track usage.cle) {
            <div class="systeme">
              <h3 [id]="'choix-' + usage.cle" [attr.lang]="langueDe(usage)">{{ usage.nom }}</h3>
              <p class="attenue">{{ t('ecran.gouvernance-ia.moteur-retenu-aujourd-hui', { signature: usage.moteurs.retenu.signature }) }}</p>
              @if (!usage.moteurs.offreUnChoix) {
                <p class="attenue">{{ t('ecran.gouvernance-ia.la-plateforme-n-offre-qu-un-moteur') }}</p>
              } @else if (!peutChoisir) {
                <p class="attenue">{{ t('ecran.gouvernance-ia.le-choix-du-moteur-est-reserve') }}</p>
              } @else {
                <form [attr.aria-labelledby]="'choix-' + usage.cle" (submit)="$event.preventDefault(); choisir(usage)">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'moteur-' + usage.cle">{{ t('ecran.gouvernance-ia.moteur-a-retenir') }}</label>
                    <select class="ts-champ__controle" [id]="'moteur-' + usage.cle" required
                            (change)="saisir(usage, 'moteur', $event)">
                      @for (offert of usage.moteurs.offerts; track offert.cle) {
                        <option [value]="offert.cle" [selected]="offert.cle === saisieDe(usage).moteur">
                          {{ libelle(offert) }}
                        </option>
                      }
                    </select>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'effet-' + usage.cle">{{ t('ecran.gouvernance-ia.a-partir-du-vide-aujourd-hui') }}</label>
                    <input class="ts-champ__controle" type="date" [id]="'effet-' + usage.cle" [min]="aujourdHui"
                           (input)="saisir(usage, 'effectifDu', $event)" />
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'motif-' + usage.cle">{{ t('ecran.gouvernance-ia.motif-du-choix') }}</label>
                    <textarea class="ts-champ__controle" rows="2" required maxlength="500" [id]="'motif-' + usage.cle"
                              [attr.aria-describedby]="'motif-aide-' + usage.cle"
                              (input)="saisir(usage, 'motif', $event)"></textarea>
                    <p class="attenue" [id]="'motif-aide-' + usage.cle">
                      {{ t('ecran.gouvernance-ia.par-exemple-la-decision-de-l-organisme') }}
                    </p>
                  </div>
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">
                      {{ t('ecran.gouvernance-ia.retenir-ce-moteur') }}<span class="ts-lecteur-ecran"> — <span [attr.lang]="langueDe(usage)">{{ usage.nom }}</span></span>
                    </button>
                  </div>
                </form>
              }
            </div>
          }
        </div>
      </section>
    }
  `,
  styles: `
    .attenue {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .export {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2) var(--ts-espace-3);
      margin: var(--ts-espace-3) 0;
    }

    .systeme {
      padding: var(--ts-espace-3) 0;
      border-top: 1px solid var(--ts-bordure);
      overflow-wrap: anywhere;
    }

    .systeme h3 {
      margin: 0 0 var(--ts-espace-1);
      font-size: var(--ts-taille-m);
    }

    .ts-champ {
      margin-top: var(--ts-espace-3);
    }

    select.ts-champ__controle {
      max-width: 100%;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }
  `,
})
export class GouvernanceIa implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_GOUVERNANCE_IA, ...LIBELLES_REGISTRE_IA });
  private readonly libelles = inject(LibellesDeLInterface);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly gouvernance = signal<VueGouvernanceIa | null>(null);
  protected readonly chargement = signal(true);
  protected readonly exportEnCours = signal(false);
  protected readonly dernierExport = signal('');
  protected readonly saisies = signal<Readonly<Record<string, SaisieDeChoix>>>({});
  protected readonly aujourdHui = inject(Horloge).aujourdHui();
  protected readonly peutChoisir = inject(ContexteUtilisateur).possedeLaPermission(
    PERMISSION_CHOISIR_LE_MOTEUR,
    'ROLE_TS_ADMINISTRATION',
  );

  ngOnInit(): void {
    void this.charger();
  }

  /** La langue du nom d'un système quand elle diffère de celle de l'écran (fiche non traduite); rien sinon. */
  protected langueDe(usage: VueSystemeDIa): string | null {
    return usage.langue && usage.langue !== this.libelles.langueServie() ? usage.langue : null;
  }

  protected libelle(moteur: VueMoteurIa): string {
    return `${moteur.signature} — ${moteur.fournisseur} — ${lieuDuMoteur(moteur, this.t)} — ${natureDuMoteur(moteur, this.t)}`;
  }

  /** La saisie en cours pour ce système; à défaut, le moteur retenu aujourd'hui. */
  protected saisieDe(usage: VueSystemeDIa): SaisieDeChoix {
    return this.saisies()[usage.cle] ?? { moteur: usage.moteurs.retenu.cle, effectifDu: '', motif: '' };
  }

  protected saisir(usage: VueSystemeDIa, champ: keyof SaisieDeChoix, evenement: Event): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.saisies.update((courantes) => ({ ...courantes, [usage.cle]: { ...this.saisieDe(usage), [champ]: valeur } }));
  }

  protected async choisir(usage: VueSystemeDIa): Promise<void> {
    const saisie = this.saisieDe(usage);
    const corps = { moteur: saisie.moteur, effectifDu: saisie.effectifDu || null, motif: saisie.motif };
    try {
      await firstValueFrom(
        this.http.post(urlApi(`/api/gouvernance-ia/systemes/${encodeURIComponent(usage.cle)}/moteur`), corps),
      );
    } catch {
      // L'intercepteur d'erreurs a déjà dit pourquoi le serveur a refusé (autorisation, date, motif).
      return;
    }
    this.notifications.succes(this.t('ecran.gouvernance-ia.moteur-retenu'), this.t('ecran.gouvernance-ia.le-choix-est-consigne-et-journalise', { usage: usage.nom }));
    this.saisies.update((courantes) => {
      const suivantes = { ...courantes };
      delete suivantes[usage.cle];
      return suivantes;
    });
    await this.charger();
  }

  protected async exporter(): Promise<void> {
    this.exportEnCours.set(true);
    try {
      const contenu = await firstValueFrom(
        this.http.get(urlApi('/api/gouvernance-ia/inventaire'), { responseType: 'blob' }),
      );
      const nom = `inventaire-ia-${this.gouvernance()?.etablissement ?? 'etablissement'}-${this.aujourdHui}.json`;
      this.enregistrer(contenu, nom);
      this.dernierExport.set(this.t('ecran.gouvernance-ia.inventaire-exporte', { nom }));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.exportEnCours.set(false);
    }
  }

  private enregistrer(contenu: Blob, nomDuFichier: string): void {
    const url = URL.createObjectURL(contenu);
    try {
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = nomDuFichier;
      lien.click();
    } finally {
      URL.revokeObjectURL(url);
    }
  }

  private async charger(): Promise<void> {
    try {
      this.gouvernance.set(await firstValueFrom(this.http.get<VueGouvernanceIa>(urlApi('/api/gouvernance-ia'))));
    } catch {
      this.gouvernance.set(null);
    } finally {
      this.chargement.set(false);
    }
  }
}

import { HttpClient } from '@angular/common/http';
import { DateRegionale } from '../../noyau/formats-regionaux';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../../noyau/modules-offerts';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_GESTION_DU_SUIVI } from './libelles-gestion-du-suivi';
import { TransfertDeSuivi } from './transfert-de-suivi';

/** Une ligne du parc, telle qu'elle est posée chez l'usager. */
interface AppareilChezLUsager {
  readonly numeroDeSerie: string;
  readonly libelleFamille: string;
  readonly modele: string;
  readonly libelleEtat: string;
  readonly attribueA?: string;
  readonly reattributions: number;
}

/** Une alerte du dossier, dans la forme de la file. */
interface AlerteDuDossier {
  readonly identifiant: string;
  readonly niveau: string;
  readonly motif: string;
  readonly etat: string;
  readonly genereeA: string;
}

/**
 * Ce qui entoure le suivi d'un usager : ses appareils, ses alertes, et le cycle de vie de l'épisode.
 *
 * <p>Ces trois choses vivaient déjà côté serveur sans qu'aucun écran ne les serve. La conséquence
 * était concrète : suspendre un suivi pendant une hospitalisation supposait une requête à la main,
 * et savoir quels appareils sont chez la personne obligeait à parcourir tout le parc.
 *
 * <p>La <strong>clôture demande son motif</strong> — fin de suivi, hospitalisation, décès,
 * déménagement — parce que « le suivi s'est arrêté » ne se compte pas dans une évaluation, alors
 * que « douze suivis clos pour hospitalisation » se compte.
 */
@Component({
  selector: 'ts-gestion-du-suivi',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, TransfertDeSuivi],
  styles: `
    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(20rem, 100%), 1fr));
      gap: var(--ts-espace-4);
      align-items: start;
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
    }

    .ligne {
      padding: var(--ts-espace-2) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-s);
      background: var(--ts-surface);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ligne strong {
      display: block;
    }

    .meta {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-4);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }
  `,
  template: `
    <section class="ts-carte">
      <div class="ts-carte__entete">
        <h2>{{ t('ecran.gestion-du-suivi.appareils-alertes-et-conduite-du-suivi') }}</h2>
        <!--
          L'état est reformulé, non recopié : l'en-tête du dossier affiche déjà « Suivi actif », et
          répéter la même chaîne à deux endroits d'un même écran fait douter de laquelle fait foi.
        -->
        <span class="ts-etiquette">{{ t(estSuspendu() ? 'ecran.gestion-du-suivi.reprise-en-attente' : 'ecran.gestion-du-suivi.suivi-en-cours') }}</span>
      </div>

      <div class="ts-carte__corps">
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        <div class="grille">
          <!-- FONC-T06 : le parc est un module à part; éteint, sa colonne disparaît et les alertes prennent la largeur. -->
          @if (parcOffert()) {
            <div>
              <h3>{{ t('ecran.gestion-du-suivi.appareils-chez-la-personne') }}</h3>
              @if (!peutVoirLeParc()) {
                <p class="vide">
                  {{ t('ecran.gestion-du-suivi.le-detail-des-appareils-poses-chez-la-personne') }}
                </p>
              } @else if (appareils().length === 0) {
                <p class="vide">{{ t('ecran.gestion-du-suivi.aucun-appareil-attribue') }}</p>
              } @else {
                <ul class="liste">
                  @for (appareil of appareils(); track appareil.numeroDeSerie) {
                    <li class="ligne">
                      <strong>{{ appareil.libelleFamille }} — {{ appareil.modele }}</strong>
                      <span class="meta">
                        {{ t('ecran.gestion-du-suivi.n', { numeroDeSerie: appareil.numeroDeSerie, libelleEtat: appareil.libelleEtat }) }}
                        @if (appareil.attribueA) {
                          {{ t('ecran.gestion-du-suivi.pose', { attribueA: (appareil.attribueA | date: 'longDate') }) }}
                        }
                        @if (appareil.reattributions > 0) {
                          {{ t('ecran.gestion-du-suivi.reattribution', { reattributions: appareil.reattributions }) }}
                        }
                      </span>
                    </li>
                  }
                </ul>
              }
            </div>
          }

          <div>
            <h3>{{ t('ecran.gestion-du-suivi.toutes-les-alertes-du-dossier') }}</h3>
            @if (alertes().length === 0) {
              <p class="vide">{{ t('ecran.gestion-du-suivi.aucune-alerte-produite-pour-cette-personne') }}</p>
            } @else {
              <ul class="liste">
                @for (alerte of alertes(); track alerte.identifiant) {
                  <li class="ligne">
                    <strong>{{ alerte.motif }}</strong>
                    <span class="meta">
                      {{ alerte.niveau }} · {{ alerte.etat }} ·
                      {{ alerte.genereeA | date: 'short' }}
                    </span>
                  </li>
                }
              </ul>
            }
          </div>
        </div>

        @if (peutConduire()) {
          <div class="actions">
            @if (estSuspendu()) {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="reactiver()">
                {{ t('ecran.gestion-du-suivi.reactiver-le-suivi') }}
              </button>
            } @else {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="suspendre()">
                {{ t('ecran.gestion-du-suivi.suspendre-le-suivi') }}
              </button>
            }
            <button
              type="button"
              class="ts-bouton ts-bouton--discret ts-bouton--compact"
              (click)="clore()"
            >
              {{ t('ecran.gestion-du-suivi.clore-le-suivi') }}
            </button>
          </div>
        }
        <ts-transfert-de-suivi [usager]="identifiant()" (transfere)="annonce.set($event); suiviModifie.emit()" />
      </div>
    </section>
  `,
})
export class GestionDuSuivi {
  protected readonly t = libellesDeLEcran(LIBELLES_GESTION_DU_SUIVI);
  readonly identifiant = input.required<string>();
  readonly etatSuivi = input.required<string>();

  /** Émis après une transition, pour que le dossier se recharge sans que ce bloc le connaisse. */
  readonly suiviModifie = output<void>();

  private readonly http = inject(HttpClient);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly appareils = signal<readonly AppareilChezLUsager[]>([]);
  protected readonly alertes = signal<readonly AlerteDuDossier[]>([]);
  protected readonly annonce = signal('');

  /** Conduire un suivi — le suspendre, le clore — relève du soin et de l'inscription. */
  protected readonly peutConduire = computed(() =>
    // Même permission que GererEpisodeSuivi (DYN-09).
    this.contexte.possedeLaPermission('telesurveillance.suivis.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'),
  );

  /**
   * Qui peut savoir quels appareils sont posés chez une personne.
   *
   * <p>Le domaine l'ouvre au soin et au magasin, non au pilotage : régler des seuils ne suppose pas
   * de savoir ce qui est branché chez quelqu'un. L'écran suit cette règle plutôt que de tenter
   * l'appel et d'afficher un refus — un dossier semé d'« accès refusé » se lit comme une panne.
   */
  protected readonly peutVoirLeParc = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_INTERVENANT', 'ROLE_TS_PARC'),
  );

  /**
   * Le suivi est-il suspendu ?
   *
   * <p>Le libellé du serveur est « Suivi suspendu temporairement », non « Suspendu » : une égalité
   * stricte ne correspondait jamais, et le bouton « Réactiver » n'apparaissait donc pas sur un
   * suivi suspendu — le seul cas où il sert.
   */
  protected readonly estSuspendu = computed(() =>
    this.etatSuivi().toLowerCase().includes('suspendu'),
  );

  private readonly modules = inject(ModulesOfferts);

  /** Le parc relève des objets connectés (FONC-T06) : offert, inconnu, ou en attente. */
  private readonly offreDuParc = computed(() => this.modules.aMontrer('objets-connectes'));

  protected readonly parcOffert = computed(() => this.offreDuParc() === true);

  constructor() {
    void this.modules.charger();
    effect(() => {
      const usager = this.identifiant();
      const parc = this.offreDuParc();
      // L'offre en route, on attend : un refus du parc ferait aussi perdre la liste des alertes.
      if (parc !== null) {
        void this.charger(usager, parc);
      }
    });
  }

  private async charger(usager: string, parcOffert: boolean): Promise<void> {
    try {
      const [parc, alertes] = await Promise.all([
        parcOffert && this.peutVoirLeParc()
          ? firstValueFrom(
              this.http.get<AppareilChezLUsager[]>(urlApi(`/api/parc/usagers/${usager}`)),
            )
          : Promise.resolve([] as AppareilChezLUsager[]),
        firstValueFrom(
          this.http.get<AlerteDuDossier[]>(
            urlApi(`/api/tableau-bord/usagers/${usager}/alertes`),
            { params: { limite: 50 } },
          ),
        ),
      ]);
      this.appareils.set(parc);
      this.alertes.set(alertes);
    } catch {
      // L'intercepteur a informé la personne ; les deux listes restent vides et le disent.
    }
  }

  protected async suspendre(): Promise<void> {
    const motif = window.prompt(
      this.t('ecran.gestion-du-suivi.pourquoi-le-suivi-est-il-suspendu'),
    );
    if (motif) {
      await this.agir(
        () =>
          firstValueFrom(
            this.http.post(urlApi(`/api/suivis/${this.identifiant()}/suspension`), { motif }),
          ),
        this.t('ecran.gestion-du-suivi.suivi-suspendu'),
      );
    }
  }

  protected async reactiver(): Promise<void> {
    await this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi(`/api/suivis/${this.identifiant()}/reactivation`), {}),
        ),
      this.t('ecran.gestion-du-suivi.suivi-reactive'),
    );
  }

  /**
   * Motifs de clôture — la liste de la section 17.4 de l'avis, telle que le domaine la porte.
   *
   * <p>Elle est déclarée ici plutôt que saisie librement : « le suivi s'est arrêté » ne se compte
   * pas dans une évaluation, alors que « douze suivis clos pour problème de connectivité » se
   * compte, et oriente ce qu'il faut corriger.
   */
  protected readonly motifsDeCloture: readonly { code: string; libelle: string }[] = ((t) => ([
    { code: 'TERMINE_COMME_PREVU', get libelle() { return t('ecran.gestion-du-suivi.suivi-termine-comme-prevu'); } },
    { code: 'RETRAIT_VOLONTAIRE', get libelle() { return t('ecran.gestion-du-suivi.retrait-volontaire-de-l-usager'); } },
    { code: 'RETRAIT_MOTIF_CLINIQUE', get libelle() { return t('ecran.gestion-du-suivi.retrait-pour-un-motif-clinique'); } },
    { code: 'HOSPITALISATION', get libelle() { return t('ecran.gestion-du-suivi.hospitalisation'); } },
    { code: 'CHANGEMENT_MILIEU_VIE', get libelle() { return t('ecran.gestion-du-suivi.changement-de-milieu-de-vie'); } },
    { code: 'PROBLEME_ADHESION', get libelle() { return t('ecran.gestion-du-suivi.probleme-d-adhesion'); } },
    { code: 'PROBLEME_TECHNOLOGIQUE', get libelle() { return t('ecran.gestion-du-suivi.probleme-technologique'); } },
    { code: 'PROBLEME_CONNECTIVITE', get libelle() { return t('ecran.gestion-du-suivi.probleme-de-connectivite'); } },
    { code: 'PERTE_OU_BRIS_EQUIPEMENT', get libelle() { return t('ecran.gestion-du-suivi.perte-ou-bris-de-l-equipement'); } },
    { code: 'DECES', get libelle() { return t('ecran.gestion-du-suivi.deces'); } },
  ]))(this.t);

  protected async clore(): Promise<void> {
    const motif = window.prompt(
      `${this.t('ecran.gestion-du-suivi.motif-de-cloture')}\n${this.motifsDeCloture.map((choix) => `${choix.code} — ${choix.libelle}`).join('\n')}`,
      'TERMINE_COMME_PREVU',
    );
    if (!motif) {
      return;
    }
    const note = window.prompt(this.t('ecran.gestion-du-suivi.note-de-cloture-facultatif'));
    await this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi(`/api/suivis/${this.identifiant()}/cloture`), {
            motif,
            note: note || null,
          }),
        ),
      this.t('ecran.gestion-du-suivi.suivi-clos'),
    );
  }

  private async agir(action: () => Promise<unknown>, message: string): Promise<void> {
    try {
      await action();
      this.notifications.succes(message);
      this.annonce.set(message);
      this.suiviModifie.emit();
    } catch {
      // Présenté par l'intercepteur — souvent une transition que l'état courant interdit.
    }
  }
}

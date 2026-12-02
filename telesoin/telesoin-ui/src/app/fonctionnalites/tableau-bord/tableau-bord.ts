import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';

import { RouterLink } from '@angular/router';

import { AUnRole } from '../../noyau/a-un-role';
import { BadgeNiveau } from '../../partage/badge-niveau';
import { AnciennetePipe } from '../../partage/formats';
import {
  LigneFile,
  NiveauAlerte,
  libelleEtat,
  libelleParametre,
  unite,
} from '../../partage/modeles';
import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { Dialogue } from '../../partage/dialogue';
import { SelectionReferentiel } from '../../partage/selection-referentiel';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { ServiceAlertes } from './service-alertes';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_TABLEAU_BORD } from './libelles-tableau-bord';
import { LIBELLES_MODELES } from '../../partage/libelles-modeles';

/**
 * Tableau de bord populationnel : la vue de travail principale de l'intervenant.
 *
 * <p>Choix de conception, en rupture avec la grille dense du socle existant :
 *
 * <ul>
 *   <li>une <strong>liste de triage</strong> plutôt qu'un tableau. Chaque alerte est une ligne
 *       cliquable dotée d'un lisere de priorité à gauche, lisible d'un coup d'œil à distance ;</li>
 *   <li>la <strong>valeur déclenchante et le seuil appliqué</strong> côte à côte : c'est la
 *       comparaison qui porte le sens clinique, pas la valeur seule ;</li>
 *   <li>l'<strong>ancienneté</strong> exprimée en clair, et le dépassement du délai de prise en
 *       charge signalé explicitement plutôt que laissé au calcul mental ;</li>
 *   <li>les actions sont dans la ligne : prendre en charge ne demande pas d'ouvrir un écran.</li>
 * </ul>
 */
@Component({
  selector: 'ts-tableau-bord',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    RouterLink,
    AUnRole,
    BadgeNiveau,
    TuileIndicateur,
    ChargeurProgressif,
    AnciennetePipe,
    Dialogue,
    SelectionReferentiel,
  ],
  template: `
    <section class="entete">
      <div class="titre">
        <h1>{{ t('ecran.tableau-bord.tableau-de-bord-populationnel') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.tableau-bord.alertes-ouvertes-de-l-etablissement-les-plus') }}
        </p>
      </div>

      <div class="indicateurs">
        <ts-tuile-indicateur [intitule]="t('ecran.tableau-bord.alertes-ouvertes')" [valeur]="service.nombreTotal()" />
        <ts-tuile-indicateur
          [intitule]="t('ecran.tableau-bord.urgentes-ou-critiques')"
          [valeur]="service.nombreCritiques()"
          [saillante]="service.nombreCritiques() > 0"
        />
        <ts-tuile-indicateur
          [intitule]="t('ecran.tableau-bord.delai-depasse')"
          [valeur]="service.nombreEscalades()"
          [precision]="t('ecran.tableau-bord.prise-en-charge-attendue')"
          [saillante]="service.nombreEscalades() > 0"
        />
        <ts-tuile-indicateur
          [intitule]="t('ecran.tableau-bord.alerte-la-plus-ancienne')"
          [valeur]="service.anciennetePlusVieilleMinutes() | anciennete"
          [numerique]="false"
          [precision]="t('ecran.tableau-bord.de-la-file')"
        />
      </div>
    </section>

    <section class="barre-outils" [attr.aria-label]="t('ecran.tableau-bord.filtres-de-la-file')">
      <div class="filtres" role="group" [attr.aria-label]="t('ecran.tableau-bord.filtrer-par-niveau')">
        @for (niveau of niveaux; track niveau.valeur) {
          <button
            type="button"
            class="ts-bouton ts-bouton--compact filtre"
            [class.filtre--actif]="service.niveauSelectionne() === niveau.valeur"
            [attr.aria-pressed]="service.niveauSelectionne() === niveau.valeur"
            (click)="service.filtrerParNiveau(niveau.valeur)"
          >
            {{ niveau.libelle }}
          </button>
        }
      </div>

      <button
        type="button"
        class="ts-bouton ts-bouton--compact"
        [disabled]="service.enChargement()"
        (click)="service.rafraichir()"
      >
        {{ t(service.enChargement() ? 'ecran.tableau-bord.actualisation' : 'ecran.tableau-bord.actualiser') }}
      </button>
    </section>

    <section class="file" [attr.aria-label]="t('ecran.tableau-bord.file-des-alertes')">
      @if (service.enChargement() && service.elements().length === 0) {
        @for (rang of squelettes; track rang) {
          <div class="ts-squelette squelette-ligne"></div>
        }
      } @else if (service.elements().length === 0) {
        <div class="ts-carte ts-etat-vide">
          <strong>{{ t('ecran.tableau-bord.aucune-alerte-a-traiter') }}</strong>
          <span>
            @if (service.nombreTotal() > 0) {
              {{ t('ecran.tableau-bord.aucune-alerte-ne-correspond-aux-filtres') }}
            } @else {
              {{ t('ecran.tableau-bord.la-file-est-vide-pour-votre-etablissement') }}
            }
          </span>
        </div>
      } @else {
        <ul>
          @for (alerte of service.elements(); track alerte.identifiant) {
            <li class="ligne" [attr.data-niveau]="alerte.niveau">
              <span class="lisere" aria-hidden="true"></span>

              <div class="ligne__principal">
                <div class="ligne__tete">
                  <ts-badge-niveau [niveau]="alerte.niveau" />
                  <span class="ts-badge ts-badge--neutre">{{ etat(alerte) }}</span>
                  @if (alerte.escaladeRequise) {
                    <span class="ts-badge ts-badge--critique">{{ t('ecran.tableau-bord.delai-depasse') }}</span>
                  }
                  <span class="anciennete">{{ alerte.minutesEcoulees | anciennete }}</span>
                </div>

                <!--
                  Suivre le lien consigne que l'alerte a été lue : c'est ce qui distingue le délai
                  avant consultation du délai avant prise en charge (section 17.3 de l'avis). Les
                  confondre faisait disparaître le premier. Le lien mène au dossier de télésuivi, sous l'onglet « Notes et
                  formulaires » (ADR-0181) : l'adresse nue ouvre l'Aperçu, où ni la mesure ni sa tendance ne se lisent.
                -->
                <a
                  class="motif"
                  [routerLink]="['/usagers', alerte.usager, 'notes-et-formulaires']"
                  (click)="service.marquerConsultee(alerte.identifiant)"
                  >{{ alerte.motif }}</a
                >

                <div class="mesure">
                  <span class="ts-etiquette">{{ parametre(alerte) }}</span>
                  @if (alerte.valeurDeclenchante !== null) {
                    <span class="valeur ts-chiffres">
                      {{ alerte.valeurDeclenchante }} {{ uniteDe(alerte) }}
                    </span>
                  }
                  @if (alerte.seuilApplique) {
                    <span class="seuil">
                      {{ t('ecran.tableau-bord.seuil-applique') }}
                      <strong class="ts-chiffres">{{ alerte.seuilApplique }}</strong>
                    </span>
                  }
                </div>
              </div>

              <div class="ligne__actions">
                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact ts-bouton--principal"
                  *tsAUnRole="rolesIntervenant"
                  [disabled]="alerte.etat === 'PRISE_EN_CHARGE'"
                  (click)="service.prendreEnCharge(alerte.identifiant)"
                >
                  {{ t('ecran.tableau-bord.prendre-en-charge') }}
                </button>

                <!--
                  L'escalade manquait, et son absence changeait le sens de l'écran.

                  Une intervenante devant une alerte qui dépasse son champ n'avait le choix
                  qu'entre la garder ouverte — elle reste sur son tableau, sans que personne
                  d'autre la voie — et la fermer, ce qui la déclare traitée. Ni l'un ni l'autre
                  n'est vrai. Escalader dit ce qui s'est réellement passé : elle a été vue, et
                  elle demande quelqu'un d'autre.
                -->
                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact"
                  *tsAUnRole="rolesIntervenant"
                  (click)="basculerEscalade(alerte.identifiant)"
                >
                  {{ t('ecran.tableau-bord.escalader') }}
                </button>

                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact ts-bouton--discret"
                  (click)="basculerFermeture(alerte.identifiant)"
                >
                  {{ t('ecran.tableau-bord.fermer') }}
                </button>
              </div>
            </li>
          }
        </ul>

        <!--
          Un dialogue par action, et non un par alerte.

          Les formulaires étaient auparavant dépliés dans la ligne. Sur une liste de trente
          alertes, cela poussait la suite vers le bas — l'intervenante perdait sa place — et le
          formulaire pouvait s'ouvrir hors de l'écran. Les deux panneaux avaient même dû être
          rendus mutuellement exclusifs à la main, faute de place ; le dialogue rend cette
          exclusion structurelle, puisqu'un seul peut être ouvert.
        -->
        <ts-dialogue
          [titre]="t('ecran.tableau-bord.escalader-l-alerte')"
          [ouvert]="escaladeOuverte() !== null"
          (ferme)="refermerLesFormulaires()"
        >
          @if (alerteEscaladee(); as alerte) {
            <p class="dialogue__contexte">
              {{ alerte.usager }} — {{ parametre(alerte) }} {{ alerte.valeurDeclenchante }}
              {{ uniteDe(alerte) }}
            </p>
            <form class="escalade" (submit)="escalader($event, alerte.identifiant)">
              <label class="ts-champ">
                <span class="ts-champ__intitule" for="motif-escalade">
                  {{ t('ecran.tableau-bord.pourquoi-cette-alerte-demande-quelqu') }}
                </span>
                <input
                  id="motif-escalade"
                  class="ts-champ__controle"
                  name="justification"
                  required
                  minlength="5"
                  [attr.placeholder]="t('ecran.tableau-bord.ex-desaturation-persistante-malgre-l-oxygene')"
                  [value]="justification()"
                  (input)="changerLaJustification($event)"
                />
              </label>
              <!-- La justification est obligatoire : une escalade sans motif oblige la personne
                   qui la reçoit à rappeler pour comprendre, et fait perdre le temps que
                   l'escalade devait gagner. -->
              <button
                type="submit"
                class="ts-bouton ts-bouton--principal"
                [disabled]="justification().trim().length < 5"
              >
                {{ t('ecran.tableau-bord.escalader-l-alerte') }}
              </button>
            </form>
          }
        </ts-dialogue>

        <ts-dialogue
          [titre]="t('ecran.tableau-bord.fermer-l-alerte')"
          [ouvert]="fermetureOuverte() !== null"
          (ferme)="refermerLesFormulaires()"
        >
          @if (alerteFermee(); as alerte) {
            <p class="dialogue__contexte">
              {{ alerte.usager }} — {{ parametre(alerte) }} {{ alerte.valeurDeclenchante }}
              {{ uniteDe(alerte) }}
            </p>
            <!-- Les motifs viennent du référentiel de l'établissement (FONC-T03) : un motif ajouté
                 par l'administration paraît ici sans livraison, un motif désactivé n'est plus offert.
                 La fermeture est un geste distinct du choix : un clic sur une liste de boutons
                 fermait l'alerte au premier motif effleuré. -->
            <form class="fermeture-alerte" (submit)="fermer($event, alerte.identifiant)">
              <ts-selection-referentiel
                class="fermeture-alerte__motif"
                type="motif-de-fermeture-d-alerte"
                [libelle]="t('ecran.tableau-bord.disposition-a-documenter')"
                [aide]="t('ecran.tableau-bord.ce-qui-a-ete-fait-ou-constate-un-faux-positif')"
                [(valeur)]="motifChoisi"
              />
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motifChoisi()">
                {{ t('ecran.tableau-bord.fermer-l-alerte') }}
              </button>
            </form>
          }
        </ts-dialogue>

        <ts-chargeur-progressif
          [charges]="service.nombreCharges()"
          [total]="service.nombreTotal()"
          libelle="alertes"
          [resteACharger]="service.resteACharger()"
          [enChargement]="service.enChargement()"
          (chargerLaSuite)="service.chargerLaSuite()"
        />
      }
    </section>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
    }

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .barre-outils {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    /* Cinq filtres ne tiennent pas sur une ligne de téléphone : sans passage à la ligne,
       la page défilait latéralement — défaut relevé par les contrôles de mise en page. */
    .filtres {
      display: flex;
      flex-wrap: wrap;
      /* 8 px entre filtres et jusqu'au bord du bandeau (ADR-0146) : à 4 px, les filtres touchaient le
         bord de leur fond commun. */
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
    }

    .filtre {
      border-color: transparent;
      background: transparent;
    }

    .filtre--actif {
      background: var(--ts-surface);
      border-color: var(--ts-bordure-forte);
      box-shadow: var(--ts-ombre-1);
    }

    .recherche {
      flex: 1 1 16rem;
      display: flex;
    }

    .recherche input {
      width: 100%;
    }

    .file ul {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .squelette-ligne {
      height: 6.5rem;
      margin-bottom: var(--ts-espace-2);
    }

    /* Liseré de priorité : repère latéral constant, lisible en balayage vertical rapide. */
    .ligne {
      position: relative;
      display: grid;
      grid-template-columns: 1fr auto;
      gap: var(--ts-espace-4);
      padding: var(--ts-espace-4) var(--ts-espace-5) var(--ts-espace-4) var(--ts-espace-6);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-l);
      box-shadow: var(--ts-ombre-1);
      transition:
        box-shadow var(--ts-transition),
        border-color var(--ts-transition);
    }

    .ligne:hover {
      border-color: var(--ts-bordure-forte);
      box-shadow: var(--ts-ombre-2);
    }

    .lisere {
      position: absolute;
      inset: var(--ts-espace-3) auto var(--ts-espace-3) var(--ts-espace-3);
      width: 4px;
      border-radius: var(--ts-rayon-rond);
      background: var(--ts-information);
    }

    .ligne[data-niveau='VIGILANCE'] .lisere {
      background: var(--ts-vigilance);
    }
    .ligne[data-niveau='URGENTE'] .lisere {
      background: var(--ts-urgente);
    }
    .ligne[data-niveau='CRITIQUE'] .lisere {
      background: var(--ts-critique);
    }

    .ligne__tete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .anciennete {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    /* Le motif ouvre le dossier de l'usager : c'est le geste suivant le plus fréquent. */
    .motif {
      display: inline-flex;
      align-items: center;
      min-height: 1.75rem;
      margin: var(--ts-espace-2) 0;
      font-size: var(--ts-taille-m);
      color: var(--ts-texte);
      text-decoration: none;
    }

    .motif:hover,
    .motif:focus-visible {
      color: var(--ts-accent);
      text-decoration: underline;
    }

    .mesure {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: var(--ts-espace-3);
    }

    .valeur {
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-forte);
    }

    .seuil {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .ligne__actions {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      align-items: stretch;
    }

    .dialogue__contexte {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .escalade {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      margin-top: var(--ts-espace-3);
      padding-top: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
    }

    .escalade .ts-champ {
      flex: 1 1 20rem;
      min-width: 0;
    }

    .fermeture {
      grid-column: 1 / -1;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding-top: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
    }

    .fermeture-alerte {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    /*
     * Classe propre au sélecteur du motif de fermeture (ADR-0146) : il portait « .motif », la classe du
     * lien d'alerte (« inline-flex », centré, marges verticales). Le sélecteur en héritait, et sa liste
     * débordait de la boîte du dialogue de 27 px à gauche — anneau de focus rogné, bouton « Fermer
     * l'alerte » à 7 px.
     */
    .fermeture-alerte__motif {
      flex: 1 1 16rem;
      min-width: 0;
    }

    @media (max-width: 48rem) {
      .ligne {
        grid-template-columns: 1fr;
      }

      .ligne__actions {
        flex-direction: row;
        flex-wrap: wrap;
      }
    }
  `,
})
export class TableauBord implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_TABLEAU_BORD, ...LIBELLES_MODELES });
  protected readonly service = inject(ServiceAlertes);

  protected readonly rolesIntervenant = ['ROLE_TS_INTERVENANT'] as const;
  protected readonly squelettes = [1, 2, 3, 4] as const;

  protected readonly niveaux: readonly {
    valeur: NiveauAlerte | 'TOUS';
    libelle: string;
  }[] = ((t) => ([
    { valeur: 'TOUS', get libelle() { return t('ecran.tableau-bord.toutes'); } },
    { valeur: 'CRITIQUE', get libelle() { return t('ecran.tableau-bord.critiques'); } },
    { valeur: 'URGENTE', get libelle() { return t('ecran.tableau-bord.urgentes'); } },
    { valeur: 'VIGILANCE', get libelle() { return t('ecran.tableau-bord.vigilance'); } },
    { valeur: 'INFORMATION', get libelle() { return t('ecran.tableau-bord.information'); } },
  ]))(this.t);

  /** Identifiant du motif choisi dans le référentiel « motif-de-fermeture-d-alerte ». */
  protected readonly motifChoisi = signal<string | null>(null);

  private readonly fermetureEnCours = signal<string | null>(null);
  protected readonly fermetureOuverte = this.fermetureEnCours.asReadonly();

  private readonly escaladeEnCours = signal<string | null>(null);
  protected readonly escaladeOuverte = this.escaladeEnCours.asReadonly();
  private readonly justificationSaisie = signal('');
  protected readonly justification = this.justificationSaisie.asReadonly();

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  /**
   * L'alerte visée par chaque dialogue.
   *
   * <p>Relue dans la liste plutôt que recopiée à l'ouverture : la file se rafraîchit toute seule,
   * et un instantané pris à l'ouverture afficherait sous les yeux de l'intervenante une valeur qui
   * n'est plus celle du dossier. Si l'alerte disparaît de la file — quelqu'un d'autre l'a traitée —
   * le dialogue se vide plutôt que de proposer une action sans objet.
   */
  protected readonly alerteEscaladee = computed(
    () =>
      this.service.elements().find((ligne) => ligne.identifiant === this.escaladeEnCours()) ?? null,
  );

  protected readonly alerteFermee = computed(
    () =>
      this.service.elements().find((ligne) => ligne.identifiant === this.fermetureEnCours()) ??
      null,
  );

  /** Une seule sortie pour les deux dialogues : Échap, la croix et le clic sur le fond y mènent. */
  protected refermerLesFormulaires(): void {
    this.escaladeEnCours.set(null);
    this.fermetureEnCours.set(null);
  }

  protected basculerFermeture(identifiant: string): void {
    this.escaladeEnCours.set(null);
    this.fermetureEnCours.update((courant) => (courant === identifiant ? null : identifiant));
  }

  protected async fermer(evenement: Event, identifiant: string): Promise<void> {
    evenement.preventDefault();
    const motif = this.motifChoisi();
    if (!motif) {
      return;
    }
    await this.service.fermer(identifiant, motif);
    this.fermetureEnCours.set(null);
  }

  protected basculerEscalade(identifiant: string): void {
    // Les deux panneaux s'excluent : ouvrir l'un ferme l'autre. Les laisser coexister
    // superposerait deux formulaires sur la même alerte, dont un seul peut aboutir.
    this.fermetureEnCours.set(null);
    this.escaladeEnCours.update((courant) => (courant === identifiant ? null : identifiant));
    this.justificationSaisie.set('');
  }

  protected changerLaJustification(evenement: Event): void {
    this.justificationSaisie.set((evenement.target as HTMLInputElement).value);
  }

  protected async escalader(evenement: Event, identifiant: string): Promise<void> {
    evenement.preventDefault();
    await this.service.escalader(identifiant, this.justificationSaisie().trim());
    this.escaladeEnCours.set(null);
    this.justificationSaisie.set('');
  }

  protected etat(alerte: LigneFile): string {
    return libelleEtat(alerte.etat, this.t);
  }

  protected parametre(alerte: LigneFile): string {
    return libelleParametre(alerte.parametre, this.t);
  }

  protected uniteDe(alerte: LigneFile): string {
    return unite(alerte.parametre);
  }
}

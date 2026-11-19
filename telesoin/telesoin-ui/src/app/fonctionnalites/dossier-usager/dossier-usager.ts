import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { BadgeNiveau } from '../../partage/badge-niveau';
import { BandeauConsignes } from '../../partage/bandeau-consignes';
import { Echanges } from '../../partage/echanges';
import { SuiviClinique } from '../../partage/suivi-clinique';
import { GraphiqueTendance, PointTendance } from '../../partage/graphique-tendance';
import { SerieParametre, bornesDe } from '../../partage/modeles-dossier';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { SiModuleOffert } from '../../noyau/si-module-offert';
import { FormulairesCliniques } from './formulaires-cliniques';
import { GestionDuSuivi } from './gestion-du-suivi';
import { ServiceDossier } from './service-dossier';

/**
 * Dossier de télésuivi d'un usager — lot 3.3 de la feuille de route.
 *
 * <p>Deux partis pris de conception :
 *
 * <ul>
 *   <li>l'<strong>adhésion est décomposée par cause</strong>, sur une barre segmentée. Un taux
 *       global de 70 % ne dit pas quoi faire ; « 12 mesures non prises et 4 prises mais non
 *       transmises » indique s'il faut rappeler l'usager ou vérifier sa passerelle. C'est
 *       exactement la distinction que la section 17.2 de l'avis demande de rendre exploitable ;</li>
 *   <li>chaque tendance porte la <strong>bande de normalité de l'usager</strong>, parce qu'une
 *       saturation à 89 % est banale chez un usager MPOC et préoccupante chez un autre.</li>
 * </ul>
 */
@Component({
  selector: 'ts-dossier-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    RouterLink,
    BadgeNiveau,
    TuileIndicateur,
    GraphiqueTendance,
    Echanges,
    SuiviClinique,
    GestionDuSuivi,
    FormulairesCliniques,
    SiModuleOffert,
    DatePipe,
    BandeauConsignes,
  ],
  template: `
    <nav class="fil" aria-label="Fil d'Ariane">
      <a routerLink="/tableau-bord">Tableau de bord</a>
      <span aria-hidden="true">›</span>
      <span>Dossier de télésuivi</span>
    </nav>

    @if (service.enChargement()) {
      <div class="ts-squelette squelette"></div>
    } @else if (service.refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>Accès refusé</strong>
        <span>{{ raison }}</span>
        <a routerLink="/accueil" class="ts-bouton ts-bouton--compact">Revenir à l'accueil</a>
      </div>
    } @else if (service.estIntrouvable() || !service.dossier()) {
      <div class="ts-carte ts-etat-vide">
        <strong>Dossier introuvable</strong>
        <span>
          Aucun épisode de suivi ouvert pour cet usager dans votre établissement.
        </span>
        <a routerLink="/tableau-bord" class="ts-bouton ts-bouton--compact">Revenir au tableau de bord</a>
      </div>
    } @else if (service.dossier(); as dossier) {
      <!-- Critère 3.5 : ce qu'il faut savoir avant d'intervenir, en tête du dossier. -->
      <ts-bandeau-consignes [usager]="identifiant()" />

      <section class="entete">
        <div>
          <h1>Dossier de télésuivi</h1>
          <p class="sous-titre">
            Protocole <strong>{{ dossier.codeProtocole }}</strong> · {{ dossier.etatSuivi }} ·
            actif depuis le {{ dossier.activeA | date: 'longDate' }}
          </p>
        </div>

        <div class="liens-dossier">
          <a class="ts-bouton ts-bouton--compact" [routerLink]="['/usagers', identifiant(), 'sante']">
            Ouvrir le dossier de santé
          </a>
          @if (peutLireLaFiche()) {
            <a class="ts-bouton ts-bouton--compact" [routerLink]="['/usagers', identifiant(), 'fiche']">
              Ouvrir la fiche de l'usager
            </a>
          }
        </div>

        <div class="indicateurs">
          <ts-tuile-indicateur intitule="Jours de suivi" [valeur]="dossier.joursDeSuivi" />
          <ts-tuile-indicateur
            intitule="Taux de transmission"
            [valeur]="dossier.adherence.tauxTransmissionPourcent + ' %'"
            precision="des mesures attendues"
            [saillante]="dossier.adherence.tauxTransmissionPourcent < 80"
          />
          <ts-tuile-indicateur
            intitule="Version des seuils"
            [valeur]="dossier.versionSeuils"
            precision="paramétrage en vigueur"
          />
          <ts-tuile-indicateur intitule="Alertes récentes" [valeur]="dossier.alertes.length" />
        </div>
      </section>

      <section class="ts-carte">
        <div class="ts-carte__entete">
          <h2>Adhésion aux mesures attendues</h2>
          <span class="ts-etiquette">{{ dossier.adherence.attendues }} occurrences échues</span>
        </div>

        <div class="ts-carte__corps">
          @if (dossier.adherence.attendues === 0) {
            <p class="vide">Aucune occurrence échue : le suivi vient de commencer.</p>
          } @else {
            <div
              class="barre"
              role="img"
              [attr.aria-label]="resumeAdherence()"
            >
              @if (dossier.adherence.satisfaites > 0) {
                <span
                  class="segment segment--satisfaites"
                  [style.flex-grow]="dossier.adherence.satisfaites"
                ></span>
              }
              @if (dossier.adherence.prisesNonTransmises > 0) {
                <span
                  class="segment segment--differees"
                  [style.flex-grow]="dossier.adherence.prisesNonTransmises"
                ></span>
              }
              @if (dossier.adherence.nonPrises > 0) {
                <span
                  class="segment segment--absentes"
                  [style.flex-grow]="dossier.adherence.nonPrises"
                ></span>
              }
            </div>

            <ul class="legende">
              <li>
                <span class="pastille pastille--satisfaites" aria-hidden="true"></span>
                <strong class="ts-chiffres">{{ dossier.adherence.satisfaites }}</strong>
                transmises à temps
              </li>
              <li>
                <span class="pastille pastille--differees" aria-hidden="true"></span>
                <strong class="ts-chiffres">{{ dossier.adherence.prisesNonTransmises }}</strong>
                prises mais non transmises
                <span class="cause">— barrière de connectivité</span>
              </li>
              <li>
                <span class="pastille pastille--absentes" aria-hidden="true"></span>
                <strong class="ts-chiffres">{{ dossier.adherence.nonPrises }}</strong>
                non prises
                <span class="cause">— adhésion de l'usager</span>
              </li>
            </ul>
          }
        </div>
      </section>

      <section class="ts-carte">
        <div class="ts-carte__entete">
          <h2>Tendances</h2>
          <span class="ts-etiquette">bande verte : seuils de l'usager</span>
        </div>

        <div class="ts-carte__corps">
          @if (dossier.series.length === 0) {
            <p class="vide">Aucune mesure enregistrée pour cet usager.</p>
          } @else {
            <div class="tendances">
              @for (serie of dossier.series; track serie.parametre) {
                <article class="tendance">
                  <header class="tendance__entete">
                    <span class="ts-etiquette">{{ serie.libelle }}</span>
                    <span class="derniere ts-chiffres">
                      {{ derniereValeur(serie) }} {{ serie.unite }}
                    </span>
                    @if (serie.seuilApplicable) {
                      <span class="seuil ts-chiffres">{{ serie.seuilApplicable }}</span>
                    }
                  </header>

                  <ts-graphique-tendance
                    [libelle]="serie.libelle"
                    [unite]="serie.unite"
                    [valeurs]="pointsDe(serie)"
                    [borneInferieure]="bornes(serie).inferieure"
                    [borneSuperieure]="bornes(serie).superieure"
                  />
                </article>
              }
            </div>
          }
        </div>
      </section>

      <section class="ts-carte">
        <div class="ts-carte__entete">
          <h2>Alertes récentes</h2>
        </div>

        <div class="ts-carte__corps">
          @if (dossier.alertes.length === 0) {
            <p class="vide">Aucune alerte pour cet usager.</p>
          } @else {
            <ul class="alertes">
              @for (alerte of dossier.alertes; track alerte.identifiant) {
                <li class="alerte">
                  <ts-badge-niveau [niveau]="alerte.niveau" />
                  <span class="alerte__motif">{{ alerte.motif }}</span>
                  <span class="alerte__date">{{ alerte.genereeA | date: 'short' }}</span>
                </li>
              }
            </ul>
          }
        </div>
      </section>

      <ts-gestion-du-suivi
        [identifiant]="identifiant()"
        [etatSuivi]="dossier.etatSuivi"
        (suiviModifie)="recharger()"
      />

      <!--
        FONC-T06 : les échanges et les formulaires cliniques relèvent d'autres modules que le
        dossier; éteints, ils sont absents de la fiche, non affichés puis refusés. Le parc et le
        contenu éducatif se règlent dans leur composant, qui n'en retire qu'une partie.
      -->
      <ts-echanges
        *tsSiModuleOffert="'communication'"
        [identifiantUsager]="identifiant()"
        [avecRappels]="true"
        [vueProfessionnelle]="true"
      />
      <ts-suivi-clinique [identifiantUsager]="identifiant()" [vueProfessionnelle]="true" />
      @if (estIntervenant()) {
        <ts-formulaires-cliniques *tsSiModuleOffert="'questionnaires'" [identifiantUsager]="identifiant()" />
      }
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .fil {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-discret);
    }

    /* Dans un conteneur en boîte flexible, le lien cesse d'être « en ligne » : l'exception du
       critère de taille de cible ne s'applique plus, il lui faut donc une hauteur propre. */
    .fil a {
      display: inline-flex;
      align-items: center;
      min-height: 1.75rem;
    }

    .squelette {
      height: 20rem;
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

    /* Le lien vers le dossier de santé, en flux et non superposé aux indicateurs : c'est la
       superposition la plus banale, et elle ne se voit qu'à une largeur donnée. */
    .liens-dossier {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin: var(--ts-espace-2) 0;
    }

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }

    /* Barre d'adhésion : les proportions sont portées par flex-grow, donc exactes. */
    .barre {
      display: flex;
      height: 1.25rem;
      overflow: hidden;
      border-radius: var(--ts-rayon-rond);
      background: var(--ts-surface-attenuee);
    }

    .segment--satisfaites { background: var(--ts-succes); }
    .segment--differees { background: var(--ts-vigilance); }
    .segment--absentes { background: var(--ts-urgente); }

    .legende {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-5);
      margin-top: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }

    .legende li {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .pastille {
      width: 0.625rem;
      height: 0.625rem;
      border-radius: var(--ts-rayon-rond);
    }

    .pastille--satisfaites { background: var(--ts-succes); }
    .pastille--differees { background: var(--ts-vigilance); }
    .pastille--absentes { background: var(--ts-urgente); }

    .cause {
      color: var(--ts-texte-discret);
    }

    .tendances {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(18rem, 100%), 1fr));
      gap: var(--ts-espace-5);
    }

    .tendance__entete {
      display: flex;
      align-items: baseline;
      gap: var(--ts-espace-3);
      margin-bottom: var(--ts-espace-2);
    }

    .derniere {
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-forte);
    }

    .seuil {
      margin-left: auto;
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .alertes {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .alerte {
      display: flex;
      align-items: center;
      /* La date passe à la ligne plutôt que de pousser la page : elle refuse de se couper, et un
         motif d'alerte un peu long la chassait hors de l'écran sur un petit téléphone. */
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      padding-bottom: var(--ts-espace-2);
      border-bottom: 1px solid var(--ts-bordure);
    }

    .alerte:last-child {
      border-bottom: none;
      padding-bottom: 0;
    }

    .alerte__motif {
      /* « flex: 1 » seul ne descend pas sous la largeur du contenu : sans « min-width: 0 », un
         motif long tient la rangée ouverte et fait déborder toute la page. */
      flex: 1 1 0;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .alerte__date {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
      white-space: nowrap;
    }
  `,
})
export class DossierUsager {
  /** Alimenté par le routeur grâce à `withComponentInputBinding()`. */
  readonly identifiant = input.required<string>();

  protected readonly service = inject(ServiceDossier);
  private readonly contexte = inject(ContexteUtilisateur);
  /** DYN-07 : remplir un formulaire clinique est un acte de l'intervenant, non du pilotage. */
  protected readonly estIntervenant = computed(() => this.contexte.possedeUnDes('ROLE_TS_INTERVENANT'));
  /** La fiche SAD (critère 3.2), sous sa propre permission (GererLaFicheUsager). */
  protected readonly peutLireLaFiche = computed(() =>
    this.contexte.possedeLaPermission(
      'usager.fiches.consulter',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_INSCRIPTION',
      'ROLE_TS_PILOTAGE',
    ),
  );

  protected readonly resumeAdherence = computed(() => {
    const adherence = this.service.dossier()?.adherence;
    if (!adherence) {
      return '';
    }
    return (
      `${adherence.satisfaites} mesures transmises à temps, ` +
      `${adherence.prisesNonTransmises} prises mais non transmises, ` +
      `${adherence.nonPrises} non prises, sur ${adherence.attendues} attendues.`
    );
  });

  constructor() {
    effect(() => {
      void this.service.charger(this.identifiant());
    });
  }

  /**
   * Recharge le dossier après une transition du suivi.
   *
   * <p>Le bloc de conduite ne connaît pas le dossier : il signale qu'il a agi, et c'est l'écran qui
   * décide de se relire. Sans cela, l'état du suivi affiché resterait celui d'avant la suspension,
   * et les boutons proposeraient encore de suspendre ce qui l'est déjà.
   */
  protected recharger(): void {
    void this.service.charger(this.identifiant());
  }

  protected pointsDe(serie: SerieParametre): readonly PointTendance[] {
    return serie.points.map((point) => ({
      priseA: point.priseA,
      valeur: point.valeur,
      transmiseEnDiffere: point.transmiseEnDiffere,
    }));
  }

  protected bornes(serie: SerieParametre): { inferieure: number | null; superieure: number | null } {
    return bornesDe(serie.seuilApplicable);
  }

  protected derniereValeur(serie: SerieParametre): string {
    const dernier = serie.points[serie.points.length - 1];
    return dernier ? String(dernier.valeur) : '—';
  }
}

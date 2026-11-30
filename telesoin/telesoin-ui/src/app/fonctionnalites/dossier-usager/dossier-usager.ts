import { DateRegionale } from '../../noyau/formats-regionaux';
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
import { ModulesOfferts } from '../../noyau/modules-offerts';
import { SiModuleOffert } from '../../noyau/si-module-offert';
import { FormulairesCliniques } from './formulaires-cliniques';
import { GestionDuSuivi } from './gestion-du-suivi';
import { PriseEnCharge } from './prise-en-charge';
import { ServiceDossier } from './service-dossier';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DOSSIER_USAGER } from './libelles-dossier-usager';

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
    PriseEnCharge,
    FormulairesCliniques,
    SiModuleOffert,
    DateRegionale,
    BandeauConsignes,
  ],
  template: `
    @if (telesuivi() === false) {
      <!--
        ADR-0166 : sans télésurveillance, hors du périmètre de l'appel d'offres, le dossier de l'usager est celui du
        soutien à domicile — sa prise en charge, ses consignes, ses échanges, son suivi et ses formulaires.
      -->
      <nav class="fil" [attr.aria-label]="t('ecran.dossier-usager.fil-d-ariane')">
        <a routerLink="/accueil">{{ t('ecran.dossier-usager.accueil') }}</a>
        <span aria-hidden="true">›</span>
        <span>{{ t('ecran.dossier-usager.dossier-de-l-usager') }}</span>
      </nav>

      <ts-bandeau-consignes [usager]="identifiant()" />

      <section class="entete">
        <div>
          <h1>{{ t('ecran.dossier-usager.dossier-de-l-usager') }}</h1>
        </div>
        <div class="liens-dossier">
          <a class="ts-bouton ts-bouton--compact" [routerLink]="['/usagers', identifiant(), 'sante']">
            {{ t('ecran.dossier-usager.ouvrir-le-dossier-de-sante') }}
          </a>
          @if (peutLireLaFiche()) {
            <a class="ts-bouton ts-bouton--compact" [routerLink]="['/usagers', identifiant(), 'fiche']">
              {{ t('ecran.dossier-usager.ouvrir-la-fiche-de-l-usager') }}
            </a>
          }
        </div>
      </section>

      <ts-prise-en-charge [usager]="identifiant()" />
      <ts-echanges
        *tsSiModuleOffert="'communication'"
        [identifiantUsager]="identifiant()"
        [avecRappels]="false"
        [vueProfessionnelle]="true"
      />
      <ts-suivi-clinique [identifiantUsager]="identifiant()" [vueProfessionnelle]="true" />
      @if (estIntervenant()) {
        <ts-formulaires-cliniques *tsSiModuleOffert="'questionnaires'" [identifiantUsager]="identifiant()" />
      }
    } @else {
    <nav class="fil" [attr.aria-label]="t('ecran.dossier-usager.fil-d-ariane')">
      <a routerLink="/tableau-bord">{{ t('ecran.dossier-usager.tableau-de-bord') }}</a>
      <span aria-hidden="true">›</span>
      <span>{{ t('ecran.dossier-usager.dossier-de-telesuivi') }}</span>
    </nav>

    @if (telesuivi() === null || service.enChargement()) {
      <div class="ts-squelette squelette"></div>
    } @else if (service.refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>{{ t('ecran.dossier-usager.acces-refuse') }}</strong>
        <span>{{ raison }}</span>
        <a routerLink="/accueil" class="ts-bouton ts-bouton--compact">{{ t('ecran.dossier-usager.revenir-a-l-accueil') }}</a>
      </div>
    } @else if (service.estIntrouvable() || !service.dossier()) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.dossier-usager.dossier-introuvable') }}</strong>
        <span>
          {{ t('ecran.dossier-usager.aucun-episode-de-suivi-ouvert-pour-cet-usager') }}
        </span>
        <a routerLink="/tableau-bord" class="ts-bouton ts-bouton--compact">{{ t('ecran.dossier-usager.revenir-au-tableau-de-bord') }}</a>
      </div>
    } @else if (service.dossier(); as dossier) {
      <!-- Critère 3.5 : ce qu'il faut savoir avant d'intervenir, en tête du dossier. -->
      <ts-bandeau-consignes [usager]="identifiant()" />

      <section class="entete">
        <div>
          <h1>{{ t('ecran.dossier-usager.dossier-de-telesuivi') }}</h1>
          <p class="sous-titre">
            {{ t('ecran.dossier-usager.protocole') }} <strong>{{ dossier.codeProtocole }}</strong> {{ t('ecran.dossier-usager.actif-depuis', { etatSuivi: dossier.etatSuivi, activeA: (dossier.activeA | date: 'longDate') }) }}
          </p>
        </div>

        <div class="liens-dossier">
          <a class="ts-bouton ts-bouton--compact" [routerLink]="['/usagers', identifiant(), 'sante']">
            {{ t('ecran.dossier-usager.ouvrir-le-dossier-de-sante') }}
          </a>
          @if (peutLireLaFiche()) {
            <a class="ts-bouton ts-bouton--compact" [routerLink]="['/usagers', identifiant(), 'fiche']">
              {{ t('ecran.dossier-usager.ouvrir-la-fiche-de-l-usager') }}
            </a>
          }
        </div>

        <div class="indicateurs">
          <ts-tuile-indicateur [intitule]="t('ecran.dossier-usager.jours-de-suivi')" [valeur]="dossier.joursDeSuivi" />
          <ts-tuile-indicateur
            [intitule]="t('ecran.dossier-usager.taux-de-transmission')"
            [valeur]="dossier.adherence.tauxTransmissionPourcent + ' %'"
            [precision]="t('ecran.dossier-usager.des-mesures-attendues')"
            [saillante]="dossier.adherence.tauxTransmissionPourcent < 80"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.dossier-usager.version-des-seuils')"
            [valeur]="dossier.versionSeuils"
            [precision]="t('ecran.dossier-usager.parametrage-en-vigueur')"
          />
          <ts-tuile-indicateur [intitule]="t('ecran.dossier-usager.alertes-recentes')" [valeur]="dossier.alertes.length" />
        </div>
      </section>

      <section class="ts-carte">
        <div class="ts-carte__entete">
          <h2>{{ t('ecran.dossier-usager.adhesion-aux-mesures-attendues') }}</h2>
          <span class="ts-etiquette">{{ t('ecran.dossier-usager.occurrences-echues', { attendues: dossier.adherence.attendues }) }}</span>
        </div>

        <div class="ts-carte__corps">
          @if (dossier.adherence.attendues === 0) {
            <p class="vide">{{ t('ecran.dossier-usager.aucune-occurrence-echue-le-suivi-vient') }}</p>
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
                {{ t('ecran.dossier-usager.transmises-a-temps') }}
              </li>
              <li>
                <span class="pastille pastille--differees" aria-hidden="true"></span>
                <strong class="ts-chiffres">{{ dossier.adherence.prisesNonTransmises }}</strong>
                {{ t('ecran.dossier-usager.prises-mais-non-transmises') }}
                <span class="cause">{{ t('ecran.dossier-usager.barriere-de-connectivite') }}</span>
              </li>
              <li>
                <span class="pastille pastille--absentes" aria-hidden="true"></span>
                <strong class="ts-chiffres">{{ dossier.adherence.nonPrises }}</strong>
                {{ t('ecran.dossier-usager.non-prises') }}
                <span class="cause">{{ t('ecran.dossier-usager.adhesion-de-l-usager') }}</span>
              </li>
            </ul>
          }
        </div>
      </section>

      <section class="ts-carte">
        <div class="ts-carte__entete">
          <h2>{{ t('ecran.dossier-usager.tendances') }}</h2>
          <span class="ts-etiquette">{{ t('ecran.dossier-usager.bande-verte-seuils-de-l-usager') }}</span>
        </div>

        <div class="ts-carte__corps">
          @if (dossier.series.length === 0) {
            <p class="vide">{{ t('ecran.dossier-usager.aucune-mesure-enregistree-pour-cet-usager') }}</p>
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
          <h2>{{ t('ecran.dossier-usager.alertes-recentes') }}</h2>
        </div>

        <div class="ts-carte__corps">
          @if (dossier.alertes.length === 0) {
            <p class="vide">{{ t('ecran.dossier-usager.aucune-alerte-pour-cet-usager') }}</p>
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
  protected readonly t = libellesDeLEcran(LIBELLES_DOSSIER_USAGER);
  /** Alimenté par le routeur grâce à `withComponentInputBinding()`. */
  readonly identifiant = input.required<string>();

  protected readonly service = inject(ServiceDossier);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly modules = inject(ModulesOfferts);
  /**
   * La télésurveillance est-elle offerte (ADR-0166)? Vrai : le dossier de télésuivi. Faux : celui du soutien à
   * domicile. Inconnu : on attend, plutôt que de demander un dossier que le serveur refuserait.
   */
  protected readonly telesuivi = computed(() => this.modules.aMontrer('telesurveillance'));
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
      this.t('ecran.dossier-usager.mesures-transmises-a-temps-prises-mais-non', { satisfaites: adherence.satisfaites, prisesNonTransmises: adherence.prisesNonTransmises, nonPrises: adherence.nonPrises, attendues: adherence.attendues })
    );
  });

  constructor() {
    void this.modules.charger();
    effect(() => {
      const usager = this.identifiant();
      if (this.telesuivi() === true) {
        void this.service.charger(usager);
      }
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

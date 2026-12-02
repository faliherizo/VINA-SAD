import { ChangeDetectionStrategy, Component, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { AvisReuni, momentDe } from './composer-les-avis';
import { LIBELLES_AVIS_REUNIS } from './libelles-avis-reunis';
import { OffreDesMessages } from './offre-des-messages';
import { ServiceDesAvis } from './service-des-avis';

type Cle = keyof typeof LIBELLES_AVIS_REUNIS;

/**
 * Les avis réunis de la page Messages (US-580; Devis 6.5, 6.7, 8.6, 10.1; maquette E16 ⑤) : les changements de
 * situation à trancher, les corrections à approuver, les affectations changées, les tâches en retard, les avis du
 * portail partenaire et les notifications poussées, chacun avec sa nature écrite, son objet, sa date et son geste.
 *
 * <p>Chaque avis est un `article` titré par sa nature; « Action requise » ou « Information » s'écrit, la couleur ne
 * fait que redoubler. Le nom accessible d'un geste commence par son texte visible et nomme l'avis (« J'en prends
 * connaissance : Affectation changée, Intervention confiée »). Une prise de connaissance retire l'avis : le focus va
 * au titre de la liste, et la page le dit dans sa région polie.
 */
@Component({
  selector: 'ts-avis-reunis',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  styles: `
    :host { display: block; min-width: 0; }
    .rappel, .etat, .detail { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); overflow-wrap: anywhere; }
    .rappel { margin-bottom: var(--ts-espace-4); }
    .ts-carte__corps { display: grid; gap: var(--ts-espace-3); min-width: 0; }
    .ts-carte__entete h2 { margin: 0; }
    .ts-carte__entete h2:focus-visible { outline: 3px solid var(--ts-accent); outline-offset: 2px; }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-3); }
    article {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-left: 4px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }
    article[data-action-requise='true'] { border-left-color: var(--ts-accent); }
    .avis__texte { flex: 1 1 18rem; display: grid; gap: var(--ts-espace-1); min-width: 0; }
    h3 { margin: 0; font-size: var(--ts-taille-m); overflow-wrap: anywhere; }
    .objet { margin: 0; overflow-wrap: anywhere; }
    .geste { display: inline-flex; align-items: center; min-height: var(--ts-cible-min); }
    .ts-bouton { min-height: var(--ts-cible-min); }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center; }
  `,
  template: `
    <h1>{{ t('ecran.avis-reunis.titre') }}</h1>
    <p class="rappel">{{ t('ecran.avis-reunis.rappel') }}</p>

    <section class="ts-carte" aria-labelledby="titre-des-avis">
      <div class="ts-carte__entete">
        <h2 id="titre-des-avis" tabindex="-1" #titre>{{ t('ecran.avis-reunis.liste') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="etat" role="status">{{ etat() }}</p>

        @if (service.enPanne().length > 0) {
          <div class="actions">
            <p class="etat">{{ t('ecran.avis-reunis.en-panne', { sources: sourcesEnPanne() }) }}</p>
            <button type="button" class="ts-bouton" (click)="relire()">{{ t('ecran.avis-reunis.reessayer') }}</button>
          </div>
        }

        @if (service.avis().length > 0) {
          <ul class="liste">
            @for (un of service.avis(); track un.identifiant) {
              <li>
                <article [attr.aria-labelledby]="'avis-' + $index" [attr.data-action-requise]="un.actionRequise">
                  <div class="avis__texte">
                    <h3 [id]="'avis-' + $index">{{ nature(un) }}</h3>
                    <p class="etat">{{ etatDe(un) }}</p>
                    <p class="objet">{{ objet(un) }}</p>
                    @if (un.detail) {
                      <p class="detail">{{ un.detail }}</p>
                    }
                  </div>
                  @if (un.geste.sorte === 'lien') {
                    <a class="geste" [routerLink]="un.geste.chemin" [attr.aria-label]="nomDuGeste(un)">{{ geste(un) }}</a>
                  } @else {
                    <button type="button" class="ts-bouton" [attr.aria-label]="nomDuGeste(un)"
                            (click)="prendreConnaissance(un, un.geste.avis)">{{ geste(un) }}</button>
                  }
                </article>
              </li>
            }
          </ul>
        }
      </div>
    </section>
  `,
})
export class AvisReunis {
  protected readonly t = libellesDeLEcran(LIBELLES_AVIS_REUNIS);
  protected readonly service = inject(ServiceDesAvis);
  private readonly offre = inject(OffreDesMessages);
  private readonly titre = viewChild.required<ElementRef<HTMLElement>>('titre');
  private readonly annonce = signal('');

  /** L'état de la colonne, dit dans la région polie : la lecture, le vide, le compte, ou le geste qui vient d'aboutir. */
  protected readonly etat = computed(() => {
    if (this.annonce()) {
      return this.annonce();
    }
    if (this.service.enLecture()) {
      return this.t('ecran.avis-reunis.lecture');
    }
    const avis = this.service.avis();
    return avis.length === 0
      ? this.t('ecran.avis-reunis.aucun')
      : this.t('ecran.avis-reunis.resume', { nombre: avis.length, actions: this.service.aTraiter() });
  });

  protected readonly sourcesEnPanne = computed(() =>
    this.service.enPanne().map((source) => this.t(`ecran.avis-reunis.source.${source}` as Cle)).join(', '));

  protected nature(un: AvisReuni): string {
    return this.t(`ecran.avis-reunis.nature.${un.nature}` as Cle);
  }

  protected geste(un: AvisReuni): string {
    return this.t(`ecran.avis-reunis.geste.${un.nature}` as Cle);
  }

  protected objet(un: AvisReuni): string {
    if (un.nature === 'taches') {
      return this.t('ecran.avis-reunis.objet-taches', { nombre: un.nombre ?? 0 });
    }
    return un.debut ? this.t('ecran.avis-reunis.objet-et-debut', { objet: un.objet, quand: this.quand(un.debut) }) : un.objet;
  }

  protected etatDe(un: AvisReuni): string {
    const etat = this.t(un.actionRequise ? 'ecran.avis-reunis.action-requise' : 'ecran.avis-reunis.information');
    return un.le ? this.t('ecran.avis-reunis.etat-et-date', { etat, quand: this.quand(un.le) }) : etat;
  }

  protected nomDuGeste(un: AvisReuni): string {
    return this.t('ecran.avis-reunis.nom-du-geste', { geste: this.geste(un), nature: this.nature(un), objet: this.objet(un) });
  }

  private quand(le: string): string {
    const moment = momentDe(le);
    return moment.heures === null
      ? moment.jour
      : this.t('ecran.avis-reunis.jour-et-heure', { jour: moment.jour, heures: moment.heures, minutes: moment.minutes });
  }

  protected async relire(): Promise<void> {
    this.annonce.set('');
    await this.service.relire(this.offre.offre().sources);
  }

  protected async prendreConnaissance(un: AvisReuni, identifiant: string): Promise<void> {
    try {
      await this.service.prendreConnaissance(identifiant);
    } catch {
      // Le refus du serveur est annoncé par l'intercepteur; l'avis reste à sa place.
      return;
    }
    this.annonce.set(this.t('ecran.avis-reunis.pris-en-connaissance', { objet: this.objet(un) }));
    this.titre().nativeElement.focus();
  }
}

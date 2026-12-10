import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { Notifications } from '../../noyau/notifications';
import {
  CorrespondanceLue,
  FicheDuDictionnaire,
  LISTES_DOCUMENTEES,
  NOMENCLATURE_EXTERNE,
  OptionDeReferentiel,
  ServiceDictionnaireDesInterventions,
  UNITE_DE_MESURE,
  dureeOuRien,
  etatDeLaFiche,
  texteOuRien,
} from './service-dictionnaire-des-interventions';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DICTIONNAIRE_DES_INTERVENTIONS } from './libelles-dictionnaire-des-interventions';
import { LIBELLES_SERVICE_DICTIONNAIRE_DES_INTERVENTIONS } from './libelles-service-dictionnaire-des-interventions';

/** Le formulaire ouvert sous une fiche : sa définition, ou une correspondance de plus. */
interface Edition {
  readonly valeur: string;
  readonly nature: 'definition' | 'correspondance';
}

/**
 * Dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034).
 *
 * <p>Chaque type d'intervention et chaque service offert, tels que leurs référentiels les tiennent, avec
 * ce que le dictionnaire y ajoute : définition, unité, durée normée, validité, correspondances datées vers
 * les nomenclatures de l'établissement. Les formulaires s'ouvrent dans le flux, sous leur fiche — aucun
 * panneau ne recouvre la liste. Seule l'administration les voit.
 */
@Component({
  selector: 'ts-dictionnaire-des-interventions',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.dictionnaire-des-interventions.dictionnaire-des-interventions-et-des-services') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.dictionnaire-des-interventions.ce-que-recouvre-chaque-type-d-intervention') }}
        </p>
      </div>
      <a class="ts-bouton telecharger" [href]="adresseCsv">{{ t('ecran.dictionnaire-des-interventions.telecharger-le-dictionnaire-csv') }}</a>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @for (liste of listes(); track liste.type) {
      <section class="ts-carte" [attr.aria-labelledby]="'titre-' + liste.type">
        <div class="ts-carte__entete">
          <h2 [id]="'titre-' + liste.type">{{ liste.libelle }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="liste.libelle">
            @for (fiche of liste.fiches; track fiche.valeur) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ fiche.libelle }} <span class="code">{{ fiche.code }}</span></p>
                  <p class="ligne__meta">
                    {{ etat(fiche) }}{{ (fiche.active ? '' : ' ' + t('ecran.dictionnaire-des-interventions.valeur-desactivee')) }}
                    {{ fiche.codeExterne ? (' ' + t('ecran.dictionnaire-des-interventions.code-externe', { codeExterne: fiche.codeExterne })) : '' }}
                  </p>
                  @if (fiche.definition) {
                    <dl class="proprietes">
                      <div><dt>{{ t('ecran.dictionnaire-des-interventions.definition') }}</dt><dd>{{ fiche.definition }}</dd></div>
                      <div><dt>{{ t('ecran.dictionnaire-des-interventions.unite') }}</dt><dd>{{ fiche.unite?.libelle ?? t('ecran.dictionnaire-des-interventions.non-precisee') }}</dd></div>
                      <div><dt>{{ t('ecran.dictionnaire-des-interventions.duree-normee') }}</dt><dd>{{ fiche.dureeNormeeMinutes ? t('ecran.dictionnaire-des-interventions.min', { dureeNormeeMinutes: fiche.dureeNormeeMinutes }) : t('ecran.dictionnaire-des-interventions.aucune') }}</dd></div>
                      <div><dt>{{ t('ecran.dictionnaire-des-interventions.valide') }}</dt><dd>{{ t('ecran.dictionnaire-des-interventions.du', { valideDu: fiche.valideDu, valideAu: fiche.valideAu ? (' ' + t('ecran.dictionnaire-des-interventions.au', { valideAu: fiche.valideAu })) : '' }) }}</dd></div>
                    </dl>
                  }
                  @if (fiche.correspondances.length > 0) {
                    <ul class="correspondances" [attr.aria-label]="t('ecran.dictionnaire-des-interventions.correspondances', { fiche: fiche.libelle })">
                      @for (correspondance of fiche.correspondances; track correspondance.identifiant) {
                        <li>
                          <span>
                            {{ correspondance.nomenclature.libelle }} : <strong>{{ correspondance.code }}</strong>
                            {{ t(correspondance.retiree ? 'ecran.dictionnaire-des-interventions.du-retiree' : correspondance.enVigueur ? 'ecran.dictionnaire-des-interventions.du-en-vigueur' : 'ecran.dictionnaire-des-interventions.du-hors-vigueur', { correspondance: correspondance.libelle ? '(' + correspondance.libelle + ')' : '', valideDu: correspondance.valideDu, valideAu: correspondance.valideAu ? (' ' + t('ecran.dictionnaire-des-interventions.au', { valideAu: correspondance.valideAu })) : '' }) }}
                          </span>
                          @if (peutAdministrer() && fermable(correspondance)) {
                            <button type="button" class="ts-bouton ts-bouton--compact"
                                    [attr.aria-label]="t('ecran.dictionnaire-des-interventions.fermer-la-correspondance', { correspondance: correspondance.code, fiche: fiche.libelle })"
                                    (click)="fermer(fiche, correspondance.identifiant, correspondance.code)">
                              {{ t('ecran.dictionnaire-des-interventions.fermer') }}
                            </button>
                          }
                          @if (peutAdministrer() && retirable(correspondance)) {
                            <button type="button" class="ts-bouton ts-bouton--compact"
                                    [attr.aria-label]="t('ecran.dictionnaire-des-interventions.retirer-la-correspondance', { correspondance: correspondance.code, fiche: fiche.libelle })"
                                    (click)="retirer(fiche, correspondance.identifiant, correspondance.code)">
                              {{ t('ecran.dictionnaire-des-interventions.retirer') }}
                            </button>
                          }
                        </li>
                      }
                    </ul>
                  }
                </div>
                @if (peutAdministrer()) {
                  <div class="actions">
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuverte(fiche, 'definition')"
                            [attr.aria-label]="t('ecran.dictionnaire-des-interventions.definir', { fiche: fiche.libelle })" (click)="ouvrir(fiche, 'definition')">
                      {{ t('ecran.dictionnaire-des-interventions.definir-2') }}
                    </button>
                    @if (fiche.definition) {
                      <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuverte(fiche, 'correspondance')"
                              [attr.aria-label]="t('ecran.dictionnaire-des-interventions.ajouter-une-correspondance', { fiche: fiche.libelle })"
                              (click)="ouvrir(fiche, 'correspondance')">
                        {{ t('ecran.dictionnaire-des-interventions.ajouter-une-correspondance-2') }}
                      </button>
                    }
                  </div>
                }
                @if (estOuverte(fiche, 'definition')) {
                  <form class="formulaire" (ngSubmit)="definir(fiche)">
                    <div class="champ">
                      <label [for]="'definition-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.definition') }}</label>
                      <textarea [id]="'definition-' + fiche.valeur" class="ts-champ__controle" name="definition"
                                maxlength="2000" required [(ngModel)]="definition"></textarea>
                    </div>
                    <div class="grille">
                      <div class="champ">
                        <label [for]="'unite-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.unite-de-mesure') }}</label>
                        <select [id]="'unite-' + fiche.valeur" class="ts-champ__controle" name="unite" [(ngModel)]="unite">
                          <option value="">{{ t('ecran.dictionnaire-des-interventions.non-precisee') }}</option>
                          @for (option of unites(); track option.id) {
                            <option [value]="option.id">{{ option.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="champ">
                        <label [for]="'duree-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.duree-normee-minutes') }}</label>
                        <input [id]="'duree-' + fiche.valeur" class="ts-champ__controle" name="duree" type="number"
                               min="1" max="1440" inputmode="numeric" [(ngModel)]="duree" />
                      </div>
                      <div class="champ">
                        <label [for]="'du-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.valide-2') }}</label>
                        <input [id]="'du-' + fiche.valeur" class="ts-champ__controle" name="du" type="date" [(ngModel)]="du" />
                      </div>
                      <div class="champ">
                        <label [for]="'au-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.valide-jusqu-au-exclu-facultatif') }}</label>
                        <input [id]="'au-' + fiche.valeur" class="ts-champ__controle" name="au" type="date" [(ngModel)]="au" />
                      </div>
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.dictionnaire-des-interventions.enregistrer-la-definition') }}</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.dictionnaire-des-interventions.annuler') }}</button>
                    </div>
                  </form>
                }
                @if (estOuverte(fiche, 'correspondance')) {
                  <form class="formulaire" (ngSubmit)="ajouter(fiche)">
                    <div class="grille">
                      <div class="champ">
                        <label [for]="'nomenclature-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.nomenclature') }}</label>
                        <select [id]="'nomenclature-' + fiche.valeur" class="ts-champ__controle" name="nomenclature"
                                required [(ngModel)]="nomenclature">
                          <option value="">{{ t('ecran.dictionnaire-des-interventions.choisissez') }}</option>
                          @for (option of nomenclatures(); track option.id) {
                            <option [value]="option.id">{{ option.libelle }}</option>
                          }
                        </select>
                      </div>
                      <div class="champ">
                        <label [for]="'code-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.code-dans-la-nomenclature') }}</label>
                        <input [id]="'code-' + fiche.valeur" class="ts-champ__controle" name="code" maxlength="60" required
                               [(ngModel)]="code" />
                      </div>
                      <div class="champ">
                        <label [for]="'libelle-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.libelle-facultatif') }}</label>
                        <input [id]="'libelle-' + fiche.valeur" class="ts-champ__controle" name="libelle" maxlength="200"
                               [(ngModel)]="libelle" />
                      </div>
                      <div class="champ">
                        <label [for]="'debut-' + fiche.valeur">{{ t('ecran.dictionnaire-des-interventions.valide-2') }}</label>
                        <input [id]="'debut-' + fiche.valeur" class="ts-champ__controle" name="debut" type="date" [(ngModel)]="du" />
                      </div>
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.dictionnaire-des-interventions.ajouter-la-correspondance') }}</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.dictionnaire-des-interventions.annuler') }}</button>
                    </div>
                  </form>
                }
              </li>
            }
          </ul>
        </div>
      </section>
    } @empty {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.dictionnaire-des-interventions.aucune-valeur-a-documenter') }}</strong>
        <span>{{ t('ecran.dictionnaire-des-interventions.aucun-type-d-intervention-ni-service-offert') }}</span>
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .telecharger {
      min-height: 44px;
      display: inline-flex;
      align-items: center;
    }

    .liste,
    .correspondances {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .correspondances {
      margin-top: var(--ts-espace-3);
    }

    .correspondances li {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .correspondances span {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      align-items: flex-start;
      justify-content: space-between;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne__principal {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .ligne__titre {
      margin: 0 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .code {
      font-weight: normal;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .ligne__meta {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .proprietes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-2) var(--ts-espace-4);
      margin: var(--ts-espace-3) 0 0;
    }

    .proprietes div {
      min-width: 0;
    }

    .proprietes dt {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .proprietes dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .actions .ts-bouton,
    .correspondances .ts-bouton {
      min-height: 44px;
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      flex: 1 1 100%;
      padding: var(--ts-espace-4);
      margin: var(--ts-espace-3) 0;
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .champ .ts-champ__controle {
      min-height: 44px;
    }

    .champ textarea {
      min-height: 5rem;
    }
  `,
})
export class DictionnaireDesInterventions {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DICTIONNAIRE_DES_INTERVENTIONS, ...LIBELLES_SERVICE_DICTIONNAIRE_DES_INTERVENTIONS });
  private readonly service = inject(ServiceDictionnaireDesInterventions);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly horloge = inject(Horloge);

  protected readonly adresseCsv = this.service.adresseCsv();
  protected readonly fiches = signal<readonly FicheDuDictionnaire[]>([]);
  protected readonly unites = signal<readonly OptionDeReferentiel[]>([]);
  protected readonly nomenclatures = signal<readonly OptionDeReferentiel[]>([]);
  protected readonly edition = signal<Edition | null>(null);
  protected readonly annonce = signal('');

  protected definition = '';
  protected unite = '';
  protected duree: string | number = '';
  protected du = '';
  protected au = '';
  protected nomenclature = '';
  protected code = '';
  protected libelle = '';

  protected readonly peutAdministrer = computed(() =>
    this.contexte.possedeLaPermission('referentiel.dictionnaire.administrer', 'ROLE_TS_ADMINISTRATION'),
  );

  /** Les fiches regroupées par liste documentée, dans l'ordre où le serveur les rend. */
  protected readonly listes = computed(() =>
    Object.entries(LISTES_DOCUMENTEES(this.t))
      .map(([type, libelle]) => ({ type, libelle, fiches: this.fiches().filter((fiche) => fiche.type === type) }))
      .filter((liste) => liste.fiches.length > 0),
  );

  constructor() {
    void this.charger();
    if (this.peutAdministrer()) {
      void this.chargerLesOptions();
    }
  }

  protected etat(fiche: FicheDuDictionnaire): string {
    return etatDeLaFiche(fiche, this.t);
  }

  protected estOuverte(fiche: FicheDuDictionnaire, nature: Edition['nature']): boolean {
    const ouverte = this.edition();
    return ouverte !== null && ouverte.valeur === fiche.valeur && ouverte.nature === nature;
  }

  protected ouvrir(fiche: FicheDuDictionnaire, nature: Edition['nature']): void {
    this.definition = fiche.definition ?? '';
    this.unite = fiche.unite?.identifiant ?? '';
    this.duree = fiche.dureeNormeeMinutes ?? '';
    this.du = nature === 'definition' ? (fiche.valideDu ?? '') : '';
    this.au = fiche.valideAu ?? '';
    this.nomenclature = '';
    this.code = '';
    this.libelle = '';
    this.edition.set(this.estOuverte(fiche, nature) ? null : { valeur: fiche.valeur, nature });
  }

  protected async definir(fiche: FicheDuDictionnaire): Promise<void> {
    await this.agir(
      () =>
        this.service.definir(fiche, {
          definition: this.definition,
          unite: texteOuRien(this.unite),
          dureeNormeeMinutes: dureeOuRien(this.duree),
          valideDu: texteOuRien(this.du),
          valideAu: texteOuRien(this.au),
        }),
      this.t('ecran.dictionnaire-des-interventions.definition-de-enregistree', { fiche: fiche.libelle }),
    );
  }

  protected async ajouter(fiche: FicheDuDictionnaire): Promise<void> {
    await this.agir(
      () =>
        this.service.ajouterUneCorrespondance(fiche, {
          nomenclature: this.nomenclature,
          code: this.code,
          libelle: texteOuRien(this.libelle),
          valideDu: texteOuRien(this.du),
          valideAu: null,
        }),
      this.t('ecran.dictionnaire-des-interventions.correspondance-ajoutee', { trim: this.code.trim(), fiche: fiche.libelle }),
    );
  }

  /**
   * Une correspondance en vigueur, sans fin, se ferme aujourd'hui — à condition d'avoir commencé avant : le serveur
   * refuse une période qui finirait le jour où elle commence, et l'écran n'offre pas un geste voué au refus.
   */
  protected fermable(correspondance: CorrespondanceLue): boolean {
    return correspondance.enVigueur && !correspondance.valideAu && correspondance.valideDu < this.horloge.aujourdHui();
  }

  /**
   * Une correspondance qui n'a pas encore valu un jour passé — elle commence aujourd'hui ou plus tard — se retire,
   * saisie par erreur (US-608) : la nomenclature peut recevoir le bon code sans attendre le lendemain.
   */
  protected retirable(correspondance: CorrespondanceLue): boolean {
    return !correspondance.retiree && correspondance.valideDu >= this.horloge.aujourdHui();
  }

  protected async retirer(fiche: FicheDuDictionnaire, correspondance: string, code: string): Promise<void> {
    await this.agir(
      () => this.service.retirerUneCorrespondance(fiche, correspondance),
      this.t('ecran.dictionnaire-des-interventions.correspondance-retiree', { code, fiche: fiche.libelle }),
    );
  }

  protected async fermer(fiche: FicheDuDictionnaire, correspondance: string, code: string): Promise<void> {
    await this.agir(
      () => this.service.fermerUneCorrespondance(fiche, correspondance, null),
      this.t('ecran.dictionnaire-des-interventions.correspondance-de-fermee-aujourd-hui', { code, fiche: fiche.libelle }),
    );
  }

  private async agir(action: () => Promise<unknown>, message: string): Promise<void> {
    try {
      await action();
      this.edition.set(null);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.charger();
    } catch {
      // Le refus du serveur — définition vide, chevauchement de codes — est présenté par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      this.fiches.set(await this.service.consulter());
    } catch {
      this.fiches.set([]);
    }
  }

  private async chargerLesOptions(): Promise<void> {
    try {
      const [unites, nomenclatures] = await Promise.all([
        this.service.options(UNITE_DE_MESURE),
        this.service.options(NOMENCLATURE_EXTERNE),
      ]);
      this.unites.set(unites);
      this.nomenclatures.set(nomenclatures);
    } catch {
      this.unites.set([]);
    }
  }
}

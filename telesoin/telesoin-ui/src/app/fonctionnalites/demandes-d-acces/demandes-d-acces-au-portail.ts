import { ChangeDetectionStrategy, Component, ElementRef, Injector, afterNextRender, inject, signal, viewChild } from '@angular/core';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { ChampAutocompletion, Suggestion } from '../../partage/champ-autocompletion';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { Pagination } from '../../partage/pagination';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { SaisieDansLeFlux, ValeursSaisies } from '../../partage/saisie-dans-le-flux';
import { LIBELLES_DEMANDES_D_ACCES_AU_PORTAIL } from './libelles-demandes-d-acces-au-portail';
import { DemandeEnAttente, ServiceDemandesDAccesAuPortail } from './service-demandes-d-acces-au-portail';

/**
 * File des demandes d'accès au portail (US-650, ADR-0244) : celles que l'usager a faites lui-même et qu'aucune fiche
 * n'a rapprochées d'office (nom, date de naissance et courriel concordant avec une seule fiche).
 *
 * <p>L'intervenante vérifie l'identité, choisit la fiche (autocomplétion dès trois lettres) et accepte : l'accord est
 * consigné, l'invitation part au courriel <em>de la fiche</em>. Ou elle rejette, motif obligatoire. La file ne montre
 * que ce que la personne a saisi : aucune donnée clinique. Les refus du serveur sont annoncés par l'intercepteur.
 */
@Component({
  selector: 'ts-demandes-d-acces-au-portail',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChampAutocompletion, DateRegionale, Pagination, SaisieDansLeFlux],
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
      min-width: 0;
    }

    :host > * {
      min-width: 0;
    }

    td,
    th {
      overflow-wrap: anywhere;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .rejet {
      display: grid;
      gap: var(--ts-espace-2);
    }

    .vide,
    .consigne {
      margin: 0;
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .rapprochement {
      display: grid;
      gap: var(--ts-espace-3);
    }

    .rapprochement h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .rapprochement p {
      margin: 0;
      overflow-wrap: anywhere;
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.demandes-d-acces.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.demandes-d-acces.precision') }}</p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-file">
      <div class="ts-carte__entete">
        <h2 id="titre-file">{{ t('ecran.demandes-d-acces.file') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (chargement()) {
          <p class="vide">{{ t('ecran.demandes-d-acces.chargement') }}</p>
        } @else if (indisponible()) {
          <p class="vide">{{ t('ecran.demandes-d-acces.indisponible') }}</p>
        } @else if (pages.total() === 0) {
          <p class="vide">{{ t('ecran.demandes-d-acces.vide') }}</p>
        } @else {
          <div class="ts-tableau-cadre">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">{{ t('ecran.demandes-d-acces.legende') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.demandes-d-acces.demandeur') }}</th>
                  <th scope="col">{{ t('ecran.demandes-d-acces.date-de-naissance') }}</th>
                  <th scope="col">{{ t('ecran.demandes-d-acces.courriel') }}</th>
                  <th scope="col">{{ t('ecran.demandes-d-acces.recue-le') }}</th>
                  <th scope="col">{{ t('ecran.demandes-d-acces.echeance') }}</th>
                  <th scope="col">{{ t('ecran.demandes-d-acces.actions') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (demande of pages.elements(); track demande.identifiant) {
                  <tr>
                    <th scope="row">{{ nom(demande) }}</th>
                    <td>{{ demande.dateDeNaissance | date: 'longDate' }}</td>
                    <td>{{ demande.courriel }}</td>
                    <td>{{ demande.recueA | date: 'medium' }}</td>
                    <td>{{ demande.echeance | date: 'longDate' }}</td>
                    <td>
                      <div class="rejet">
                        <div class="actions">
                          <button type="button" class="ts-bouton ts-bouton--principal"
                                  [attr.aria-label]="t('ecran.demandes-d-acces.accepter-la-demande', { nom: nom(demande) })"
                                  [attr.aria-expanded]="enRapprochement()?.identifiant === demande.identifiant"
                                  (click)="ouvrirLeRapprochement(demande, $event)">
                            {{ t('ecran.demandes-d-acces.accepter') }}
                          </button>
                          <button type="button" class="ts-bouton ts-bouton--discret"
                                  [attr.aria-label]="t('ecran.demandes-d-acces.rejeter-la-demande', { nom: nom(demande) })"
                                  [attr.aria-expanded]="rejetOuvert() === demande.identifiant"
                                  (click)="ouvrirLeRejet(demande, $event)">
                            {{ t('ecran.demandes-d-acces.rejeter') }}
                          </button>
                        </div>
                        @if (rejetOuvert() === demande.identifiant) {
                          <ts-saisie-dans-le-flux
                            [identifiant]="'rejet-' + demande.identifiant"
                            [titre]="t('ecran.demandes-d-acces.rejeter-la-demande', { nom: nom(demande) })"
                            [champs]="champsDuRejet()"
                            [confirmer]="t('ecran.demandes-d-acces.confirmer-le-rejet')"
                            [annuler]="t('ecran.demandes-d-acces.garder')"
                            [destructif]="true"
                            [enCours]="envoi()"
                            [origine]="origine"
                            (confirme)="rejeter(demande, $event)"
                            (annule)="rejetOuvert.set(null)"
                          />
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <ts-pagination [pagination]="pages" [objet]="t('ecran.demandes-d-acces.file')" />
        }
      </div>
    </section>

    @if (enRapprochement(); as demande) {
      <section class="ts-carte" aria-labelledby="titre-rapprochement">
        <div class="ts-carte__corps rapprochement">
          <h2 id="titre-rapprochement" tabindex="-1" #titreRapprochement>
            {{ t('ecran.demandes-d-acces.rapprochement', { nom: nom(demande) }) }}
          </h2>
          <p>{{ t('ecran.demandes-d-acces.rapprochement.saisi', { naissance: jour(demande.dateDeNaissance), courriel: demande.courriel }) }}</p>
          <p class="consigne">{{ t('ecran.demandes-d-acces.rapprochement.consigne') }}</p>
          <ts-champ-autocompletion
            identifiant="rapprochement-fiche"
            [intitule]="t('ecran.demandes-d-acces.fiche')"
            [aide]="t('ecran.demandes-d-acces.fiche.aide')"
            [requis]="true"
            [rechercher]="chercher"
            (choisie)="fiche.set($event.valeur)"
          />
          <div class="actions">
            <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="envoi() || fiche() === ''"
                    (click)="accepter(demande)">
              {{ t('ecran.demandes-d-acces.confirmer') }}
            </button>
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermerLeRapprochement()">
              {{ t('ecran.demandes-d-acces.annuler') }}
            </button>
          </div>
        </div>
      </section>
    }
  `,
})
export class DemandesDAccesAuPortail {
  protected readonly t = libellesDeLEcran(LIBELLES_DEMANDES_D_ACCES_AU_PORTAIL);
  private readonly service = inject(ServiceDemandesDAccesAuPortail);
  private readonly notifications = inject(Notifications);
  private readonly dateRegionale = new DateRegionale();
  private readonly injecteur = inject(Injector);
  private readonly titreRapprochement = viewChild<ElementRef<HTMLElement>>('titreRapprochement');

  private readonly dernierePage = signal<Page<DemandeEnAttente>>(pageVide());
  protected readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.charger(rang));
  protected readonly chargement = signal(true);
  protected readonly indisponible = signal(false);
  protected readonly annonce = signal('');
  protected readonly envoi = signal(false);
  protected readonly rejetOuvert = signal<string | null>(null);
  protected readonly enRapprochement = signal<DemandeEnAttente | null>(null);
  protected readonly fiche = signal('');
  protected origine: HTMLElement | null = null;

  protected readonly champsDuRejet = () => [
    { nom: 'motif', libelle: this.t('ecran.demandes-d-acces.motif'), nature: 'zone' as const, obligatoire: true, longueurMax: 500 },
  ];

  /** Les fiches de l'établissement, dès trois lettres, avec ce qui distingue deux homonymes. */
  protected readonly chercher = async (saisie: string): Promise<readonly Suggestion[]> =>
    (await this.service.fiches(saisie)).map((fiche) => ({
      valeur: fiche.identifiant,
      libelle: fiche.nomAffichage,
      details: this.t('ecran.demandes-d-acces.fiche.details', {
        naissance: this.jour(fiche.dateDeNaissance ?? ''),
        nam: fiche.namFormate ?? '',
      }),
    }));

  constructor() {
    void this.charger(0);
  }

  protected nom(demande: DemandeEnAttente): string {
    return `${demande.prenom} ${demande.nom}`;
  }

  protected jour(jour: string): string {
    return this.dateRegionale.transform(jour, 'longDate') ?? jour;
  }

  protected ouvrirLeRejet(demande: DemandeEnAttente, evenement: Event): void {
    this.origine = evenement.currentTarget as HTMLElement | null;
    this.rejetOuvert.set(this.rejetOuvert() === demande.identifiant ? null : demande.identifiant);
  }

  protected ouvrirLeRapprochement(demande: DemandeEnAttente, evenement: Event): void {
    this.origine = evenement.currentTarget as HTMLElement | null;
    this.fiche.set('');
    this.enRapprochement.set(demande);
    afterNextRender(() => this.titreRapprochement()?.nativeElement.focus(), { injector: this.injecteur });
  }

  protected fermerLeRapprochement(): void {
    this.enRapprochement.set(null);
    this.origine?.focus();
  }

  protected async accepter(demande: DemandeEnAttente): Promise<void> {
    await this.traiter(() => this.service.accepter(demande.identifiant, this.fiche()), () => {
      this.enRapprochement.set(null);
      this.signaler('ecran.demandes-d-acces.acceptee', 'ecran.demandes-d-acces.acceptee-detail', demande);
    });
  }

  protected async rejeter(demande: DemandeEnAttente, valeurs: ValeursSaisies): Promise<void> {
    await this.traiter(() => this.service.rejeter(demande.identifiant, valeurs['motif']), () => {
      this.rejetOuvert.set(null);
      this.signaler('ecran.demandes-d-acces.rejetee', 'ecran.demandes-d-acces.rejetee-detail', demande);
    });
  }

  private async traiter(geste: () => Promise<void>, apres: () => void): Promise<void> {
    this.envoi.set(true);
    try {
      await geste();
      apres();
      await this.pages.relire();
    } catch {
      // Refus annoncé par l'intercepteur (fiche sans courriel, compte déjà ouvert, demande déjà traitée).
    } finally {
      this.envoi.set(false);
    }
  }

  private signaler(
    titre: keyof typeof LIBELLES_DEMANDES_D_ACCES_AU_PORTAIL,
    detail: keyof typeof LIBELLES_DEMANDES_D_ACCES_AU_PORTAIL,
    demande: DemandeEnAttente,
  ): void {
    const texte = this.t(detail, { nom: this.nom(demande) });
    this.notifications.succes(this.t(titre), texte);
    this.annonce.set(texte);
  }

  private async charger(rang: number): Promise<void> {
    try {
      this.dernierePage.set(await this.service.file(rang));
      this.indisponible.set(false);
    } catch {
      this.indisponible.set(true);
    } finally {
      this.chargement.set(false);
    }
  }
}

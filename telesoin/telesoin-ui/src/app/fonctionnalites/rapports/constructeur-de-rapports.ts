import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import {
  Apercu,
  CatalogueAnalytique,
  ColonneDuCatalogue,
  Comparaison,
  Definition,
  FiltreSaisi,
  LIBELLES_DES_COMPARAISONS,
  Partage,
  RapportEnregistre,
  ServiceConstructeurDeRapports,
  VueDuCatalogue,
  definitionComplete,
} from './service-constructeur-de-rapports';

/**
 * Constructeur de rapports (critère 11.3 du Devis, ADR-0098) : choisir une vue analytique, ses colonnes, des filtres,
 * compter, afficher, exporter en CSV, enregistrer. Les vues sont pseudonymisées et la liste des vues et colonnes est
 * celle du dictionnaire de données : rien d'autre ne se choisit.
 */
@Component({
  selector: 'ts-constructeur-de-rapports',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Constructeur de rapports</h1>
        <p class="ts-entete-page__precision">
          Composez un rapport sur les vues analytiques de l'établissement — usagers pseudonymisés —, affichez-le,
          exportez-le en CSV ou enregistrez-le pour le rejouer.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (catalogue(); as contenu) {
      <section class="ts-carte" aria-labelledby="titre-composer">
        <div class="ts-carte__entete"><h2 id="titre-composer">Composer</h2></div>
        <div class="ts-carte__corps composer">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="vue-analytique">Vue analytique</label>
            <select id="vue-analytique" class="ts-champ__controle" [value]="vue()"
                    (change)="choisirLaVue($any($event.target).value)">
              <option value="">— Choisir une vue —</option>
              @for (proposee of contenu.vues; track proposee.nom) {
                <option [value]="proposee.nom">{{ proposee.nom }}</option>
              }
            </select>
            @if (vueChoisie(); as choisie) {
              <p class="ts-champ__aide">{{ choisie.description }}</p>
            }
          </div>

          @if (vueChoisie(); as choisie) {
            <fieldset class="groupe">
              <legend>Colonnes</legend>
              <ul class="colonnes">
                @for (colonne of choisie.colonnes; track colonne.nom) {
                  <li>
                    <label class="case">
                      <input type="checkbox" [checked]="colonnes().includes(colonne.nom)"
                             (change)="basculer(colonne.nom, $any($event.target).checked)" />
                      <span><strong>{{ colonne.nom }}</strong> <span class="aide">{{ colonne.description }}</span></span>
                    </label>
                  </li>
                }
              </ul>
            </fieldset>

            <fieldset class="groupe">
              <legend>Filtres</legend>
              @for (filtre of filtres(); track $index; let rang = $index) {
                <div class="filtre">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="filtre-colonne-{{ rang }}">Colonne du filtre {{ rang + 1 }}</label>
                    <select id="filtre-colonne-{{ rang }}" class="ts-champ__controle" [value]="filtre.colonne"
                            (change)="changerLeFiltre(rang, { colonne: $any($event.target).value })">
                      @for (colonne of choisie.colonnes; track colonne.nom) {
                        <option [value]="colonne.nom">{{ colonne.nom }}</option>
                      }
                    </select>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="filtre-comparaison-{{ rang }}">Comparaison du filtre {{ rang + 1 }}</label>
                    <select id="filtre-comparaison-{{ rang }}" class="ts-champ__controle" [value]="filtre.operateur"
                            (change)="changerLeFiltre(rang, { operateur: $any($event.target).value })">
                      @for (comparaison of comparaisonsDe(choisie, filtre.colonne); track comparaison) {
                        <option [value]="comparaison">{{ libelles[comparaison] }}</option>
                      }
                    </select>
                  </div>
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="filtre-valeur-{{ rang }}">Valeur du filtre {{ rang + 1 }}</label>
                    @if (natureDe(choisie, filtre.colonne) === 'BOOLEEN') {
                      <select id="filtre-valeur-{{ rang }}" class="ts-champ__controle" [value]="filtre.valeur"
                              (change)="changerLeFiltre(rang, { valeur: $any($event.target).value })">
                        <option value="">— Choisir —</option>
                        <option value="vrai">vrai</option>
                        <option value="faux">faux</option>
                      </select>
                    } @else {
                      <input id="filtre-valeur-{{ rang }}" class="ts-champ__controle" maxlength="200"
                             [type]="typeDeSaisie(choisie, filtre.colonne)" [value]="filtre.valeur"
                             [attr.inputmode]="natureDe(choisie, filtre.colonne) === 'NOMBRE' ? 'decimal' : null"
                             (input)="changerLeFiltre(rang, { valeur: $any($event.target).value })" />
                    }
                  </div>
                  <button type="button" class="ts-bouton ts-bouton--discret retirer" (click)="retirerLeFiltre(rang)">
                    Retirer le filtre {{ rang + 1 }}
                  </button>
                </div>
              } @empty {
                <p class="aide">Aucun filtre : toutes les lignes de la vue.</p>
              }
              <button type="button" class="ts-bouton" (click)="ajouterUnFiltre()" [disabled]="filtres().length >= 10">
                Ajouter un filtre
              </button>
            </fieldset>

            <label class="case">
              <input type="checkbox" [checked]="compter()" (change)="compter.set($any($event.target).checked)" />
              <span>Compter les lignes par combinaison des colonnes choisies</span>
            </label>

            <div class="actions">
              <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!complete()"
                      (click)="afficher()">Afficher le rapport</button>
              <button type="button" class="ts-bouton" [disabled]="!complete()" (click)="exporter()">
                Exporter en CSV
              </button>
            </div>
          }
        </div>
      </section>

      @if (apercu(); as resultat) {
        <section class="ts-carte" aria-labelledby="titre-resultat">
          <div class="ts-carte__entete">
            <h2 id="titre-resultat" tabindex="-1">Résultat ({{ resultat.lignes.length }} ligne(s))</h2>
          </div>
          <div class="ts-carte__corps">
            @if (resultat.suite) {
              <p class="aide">Les 500 premières lignes seulement : exportez en CSV pour la suite.</p>
            }
            @if (resultat.lignes.length === 0) {
              <p class="aide">Aucune ligne ne correspond.</p>
            } @else {
              <div class="ts-tableau-cadre" tabindex="0" role="region" aria-label="Résultat du rapport">
                <table class="ts-tableau">
                  <caption class="ts-lecteur-ecran">Rapport sur la vue {{ vue() }}</caption>
                  <thead>
                    <tr>
                      @for (entete of resultat.entetes; track $index) {
                        <th scope="col">{{ entete }}</th>
                      }
                    </tr>
                  </thead>
                  <tbody>
                    @for (ligne of resultat.lignes; track $index) {
                      <tr>
                        @for (cellule of ligne; track $index) {
                          <td>{{ cellule }}</td>
                        }
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }
          </div>
        </section>
      }

      <section class="ts-carte" aria-labelledby="titre-enregistrer">
        <div class="ts-carte__entete"><h2 id="titre-enregistrer">Enregistrer</h2></div>
        <div class="ts-carte__corps enregistrer">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="nom-du-rapport">Nom du rapport</label>
            <input id="nom-du-rapport" class="ts-champ__controle" maxlength="120" [value]="nom()"
                   (input)="nom.set($any($event.target).value)" />
          </div>
          @if (peutPartager()) {
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="partage-du-rapport">Partage</label>
              <select id="partage-du-rapport" class="ts-champ__controle" [value]="partage()"
                      (change)="partage.set($any($event.target).value)">
                <option value="PERSONNELLE">Pour moi seulement</option>
                <option value="ETABLISSEMENT">Pour tout l'établissement</option>
              </select>
            </div>
          }
          <div class="actions">
            <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!complete() || !nom().trim()"
                    (click)="enregistrer()">Enregistrer comme nouveau rapport</button>
            @if (ouvert(); as courant) {
              <button type="button" class="ts-bouton" [disabled]="!complete() || !nom().trim()"
                      (click)="mettreAJour(courant)">Mettre à jour « {{ courant.nom }} »</button>
            }
          </div>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-enregistres">
        <div class="ts-carte__entete"><h2 id="titre-enregistres">Rapports enregistrés</h2></div>
        <div class="ts-carte__corps">
          <ul class="enregistres">
            @for (rapport of enregistres(); track rapport.identifiant) {
              <li>
                <span class="nom">
                  <strong>{{ rapport.nom }}</strong>
                  <span class="aide">{{ rapport.definition.vue }} · {{ rapport.partage === 'ETABLISSEMENT'
                    ? 'partagé à l’établissement' : 'personnel' }} · {{ rapport.modifieA | date: 'medium' }}</span>
                </span>
                <span class="boutons">
                  <button type="button" class="ts-bouton" (click)="ouvrir(rapport)">Ouvrir « {{ rapport.nom }} »</button>
                  @if (rapport.mien) {
                    <button type="button" class="ts-bouton ts-bouton--danger" (click)="supprimer(rapport)">
                      Supprimer « {{ rapport.nom }} »
                    </button>
                  }
                </span>
              </li>
            } @empty {
              <li class="aide">Aucun rapport enregistré.</li>
            }
          </ul>
        </div>
      </section>
    } @else if (inactif()) {
      <div class="ts-carte ts-etat-vide">
        <strong>Constructeur non activé</strong>
        <span>{{ inactif() }}</span>
      </div>
    } @else if (erreur()) {
      <div class="ts-carte ts-etat-vide">
        <strong>Catalogue indisponible</strong>
        <span>Les vues analytiques n'ont pas pu être lues.</span>
      </div>
    } @else {
      <div class="ts-squelette squelette"></div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .composer,
    .enregistrer {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .ts-champ {
      max-width: 32rem;
    }

    .ts-champ__controle {
      min-height: 44px;
    }

    .groupe {
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m, 8px);
      padding: var(--ts-espace-3);
      margin: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    legend {
      font-weight: var(--ts-graisse-moyenne);
      padding: 0 var(--ts-espace-1);
    }

    .colonnes,
    .enregistres {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .case {
      display: flex;
      align-items: flex-start;
      gap: var(--ts-espace-2);
      min-height: 44px;
      cursor: pointer;
    }

    .case input {
      width: 24px;
      height: 24px;
      flex: none;
      margin: 0;
    }

    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .filtre {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      align-items: flex-end;
    }

    .filtre .ts-champ {
      flex: 1 1 12rem;
      min-width: 0;
    }

    .actions,
    .boutons {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .ts-bouton {
      min-height: 44px;
    }

    .enregistres li {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      align-items: center;
    }

    .nom {
      display: flex;
      flex-direction: column;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .ts-tableau-cadre {
      overflow-x: auto;
      max-width: 100%;
    }

    .squelette {
      height: 12rem;
    }
  `,
})
export class ConstructeurDeRapports implements OnInit {
  private readonly service = inject(ServiceConstructeurDeRapports);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly libelles = LIBELLES_DES_COMPARAISONS;
  protected readonly catalogue = signal<CatalogueAnalytique | null>(null);
  protected readonly erreur = signal(false);
  protected readonly inactif = signal<string | null>(null);
  protected readonly vue = signal('');
  protected readonly colonnes = signal<readonly string[]>([]);
  protected readonly filtres = signal<readonly FiltreSaisi[]>([]);
  protected readonly compter = signal(false);
  protected readonly apercu = signal<Apercu | null>(null);
  protected readonly enregistres = signal<readonly RapportEnregistre[]>([]);
  protected readonly ouvert = signal<RapportEnregistre | null>(null);
  protected readonly nom = signal('');
  protected readonly partage = signal<Partage>('PERSONNELLE');
  protected readonly annonce = signal('');

  protected readonly vueChoisie = computed(() =>
    this.catalogue()?.vues.find((candidate) => candidate.nom === this.vue()) ?? null,
  );
  protected readonly definition = computed<Definition>(() => ({
    vue: this.vue(),
    colonnes: this.colonnes(),
    filtres: this.filtres(),
    compter: this.compter(),
  }));
  protected readonly complete = computed(() => definitionComplete(this.definition()));
  protected readonly peutPartager = computed(() =>
    this.contexte.possedeLaPermission('rapports.vues.partager', 'ROLE_TS_PILOTAGE'),
  );

  async ngOnInit(): Promise<void> {
    try {
      this.catalogue.set(await this.service.catalogue());
      await this.rechargerLesEnregistres();
    } catch (echec) {
      if (echec instanceof HttpErrorResponse && echec.status === 403) {
        this.inactif.set(String(echec.error?.detail ?? 'Le constructeur de rapports ne vous est pas ouvert.'));
      } else {
        this.erreur.set(true);
      }
    }
  }

  protected choisirLaVue(nom: string): void {
    this.vue.set(nom);
    this.colonnes.set([]);
    this.filtres.set([]);
    this.apercu.set(null);
  }

  protected basculer(colonne: string, coche: boolean): void {
    const ordre = this.vueChoisie()?.colonnes.map((candidate) => candidate.nom) ?? [];
    const retenues = new Set(this.colonnes());
    if (coche) {
      retenues.add(colonne);
    } else {
      retenues.delete(colonne);
    }
    this.colonnes.set(ordre.filter((nom) => retenues.has(nom)));
  }

  protected ajouterUnFiltre(): void {
    const premiere = this.vueChoisie()?.colonnes[0];
    if (!premiere) {
      return;
    }
    this.filtres.update((filtres) => [...filtres, { colonne: premiere.nom, operateur: premiere.comparaisons[0]!, valeur: '' }]);
  }

  protected retirerLeFiltre(rang: number): void {
    this.filtres.update((filtres) => filtres.filter((_, indice) => indice !== rang));
  }

  protected changerLeFiltre(rang: number, changement: Partial<FiltreSaisi>): void {
    const vue = this.vueChoisie();
    this.filtres.update((filtres) =>
      filtres.map((filtre, indice) => {
        if (indice !== rang) {
          return filtre;
        }
        const nouveau = { ...filtre, ...changement };
        if (changement.colonne && vue) {
          const admises = this.comparaisonsDe(vue, changement.colonne);
          return { ...nouveau, operateur: admises.includes(nouveau.operateur) ? nouveau.operateur : admises[0]!, valeur: '' };
        }
        return nouveau;
      }),
    );
  }

  protected comparaisonsDe(vue: VueDuCatalogue, colonne: string): readonly Comparaison[] {
    return this.colonneDe(vue, colonne)?.comparaisons ?? [];
  }

  protected natureDe(vue: VueDuCatalogue, colonne: string): string {
    return this.colonneDe(vue, colonne)?.nature ?? 'TEXTE';
  }

  protected typeDeSaisie(vue: VueDuCatalogue, colonne: string): string {
    const nature = this.natureDe(vue, colonne);
    return nature === 'DATE' || nature === 'INSTANT' ? 'date' : 'text';
  }

  protected async afficher(): Promise<void> {
    try {
      const resultat = await this.service.apercu(this.definition());
      this.apercu.set(resultat);
      this.annonce.set(`${resultat.lignes.length} ligne(s) affichée(s).`);
      setTimeout(() => document.getElementById('titre-resultat')?.focus());
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async exporter(): Promise<void> {
    try {
      const contenu = await this.service.exporter(this.definition());
      const adresse = URL.createObjectURL(contenu);
      try {
        const lien = document.createElement('a');
        lien.href = adresse;
        lien.download = `rapport-${this.vue()}.csv`;
        lien.click();
      } finally {
        URL.revokeObjectURL(adresse);
      }
      this.annonce.set('Rapport exporté en CSV.');
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async enregistrer(): Promise<void> {
    try {
      const rapport = await this.service.enregistrer(this.nom().trim(), this.definition(), this.partage());
      this.ouvert.set(rapport);
      this.notifications.succes('Rapport enregistré', `« ${rapport.nom} » se rejoue depuis la liste.`);
      await this.rechargerLesEnregistres();
    } catch {
      // Le refus du serveur (nom déjà pris, partage non permis) est affiché par l'intercepteur.
    }
  }

  protected async mettreAJour(courant: RapportEnregistre): Promise<void> {
    try {
      const rapport = await this.service.modifier(courant.identifiant, this.nom().trim(), this.definition(), this.partage());
      this.ouvert.set(rapport);
      this.notifications.succes('Rapport mis à jour', `« ${rapport.nom} » est enregistré.`);
      await this.rechargerLesEnregistres();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async ouvrir(rapport: RapportEnregistre): Promise<void> {
    this.vue.set(rapport.definition.vue);
    this.colonnes.set(rapport.definition.colonnes);
    this.filtres.set(rapport.definition.filtres);
    this.compter.set(rapport.definition.compter);
    this.nom.set(rapport.nom);
    this.partage.set(rapport.partage);
    this.ouvert.set(rapport.mien ? rapport : null);
    this.annonce.set(`Rapport « ${rapport.nom} » ouvert.`);
    await this.afficher();
  }

  protected async supprimer(rapport: RapportEnregistre): Promise<void> {
    try {
      await this.service.supprimer(rapport.identifiant);
      if (this.ouvert()?.identifiant === rapport.identifiant) {
        this.ouvert.set(null);
      }
      this.annonce.set(`Rapport « ${rapport.nom} » supprimé.`);
      await this.rechargerLesEnregistres();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  private colonneDe(vue: VueDuCatalogue, colonne: string): ColonneDuCatalogue | undefined {
    return vue.colonnes.find((candidate) => candidate.nom === colonne);
  }

  private async rechargerLesEnregistres(): Promise<void> {
    this.enregistres.set(await this.service.enregistres());
  }
}

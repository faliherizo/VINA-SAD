import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { DisponibilitesDuPartenaire } from './disponibilites-du-partenaire';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { LIBELLES_REFUS_DE_PARTENAIRE } from './libelles-refus-de-partenaire';
import { refusDePartenaire } from './refus-de-partenaire';
import {
  CommandeFiche,
  DetailDuPartenaire,
  Partenaire,
  ServicePartenaires,
  TerritoireConnu,
  ValeurProposee,
  commandeDepuisFiche,
  dateEnClair,
} from './service-partenaires';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_REPERTOIRE_DES_PARTENAIRES } from './libelles-repertoire-des-partenaires';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/** Un responsable tel que le formulaire le tient : des champs texte, nettoyés à l'envoi. */
interface ResponsableSaisi {
  nom: string;
  fonction: string;
  telephone: string;
  courriel: string;
}

/** La fiche telle que le formulaire la tient : ses responsables en rangées, des cases pour la desserte. */
interface Saisie {
  nom: string;
  type: string;
  adresse: string;
  telephone: string;
  courriel: string;
  territoires: string[];
  services: string[];
  capacite: number | null;
  responsables: ResponsableSaisi[];
  statut: 'ACTIF' | 'SUSPENDU';
  motif: string;
}

type Geste =
  | { readonly nature: 'inscription' }
  | { readonly nature: 'modification'; readonly partenaire: string }
  | { readonly nature: 'entente'; readonly partenaire: string }
  | { readonly nature: 'compte'; readonly partenaire: string }
  | { readonly nature: 'retrait'; readonly partenaire: string; readonly rattachement: string };

function saisieVide(): Saisie {
  return {
    nom: '', type: '', adresse: '', telephone: '', courriel: '', territoires: [], services: [], capacite: null,
    responsables: [responsableVide()], statut: 'ACTIF', motif: '',
  };
}

function responsableVide(): ResponsableSaisi {
  return { nom: '', fonction: '', telephone: '', courriel: '' };
}

/** Le plafond du domaine (`FicheDuPartenaire.RESPONSABLES_MAXIMAUX`) : l'écran n'offre pas d'en ajouter au-delà. */
const RESPONSABLES_MAXIMAUX = 10;

function texte(valeur: string): string | null {
  return valeur.trim() ? valeur.trim() : null;
}

/**
 * Le répertoire des partenaires et prestataires (critères 8.1 et 8.3 du Devis, ADR-0047) : fiches en versions,
 * ententes de base et comptes rattachés pour le portail. Les formulaires s'ouvrent dans le flux, sous le geste
 * qui les ouvre : rien ne recouvre la liste.
 */
@Component({
  selector: 'ts-repertoire-des-partenaires',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DisponibilitesDuPartenaire, FormsModule, NgTemplateOutlet],
  styles: [
    STYLES_DES_HORAIRES,
    `
      .erreur {
        margin: 0;
        padding: var(--ts-espace-3);
        border: 1px solid var(--ts-critique);
        border-radius: var(--ts-rayon-m);
        overflow-wrap: anywhere;
      }

      .sous-liste {
        margin: var(--ts-espace-1) 0 0;
        padding-left: var(--ts-espace-4);
        overflow-wrap: anywhere;
      }

      .responsable {
        margin: var(--ts-espace-2) 0;
        min-width: 0;
      }

      h3 {
        margin: var(--ts-espace-3) 0 var(--ts-espace-1);
        font-size: var(--ts-taille-m);
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.repertoire-des-partenaires.repertoire-des-partenaires') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.repertoire-des-partenaires.partenaires-et-prestataires-du-reseau') }}
        </p>
      </div>
      @if (peutGerer()) {
        <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="estOuvert('inscription')"
                (click)="ouvrir({ nature: 'inscription' })">{{ t('ecran.repertoire-des-partenaires.inscrire-un-partenaire') }}</button>
      }
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (estOuvert('inscription')) {
      <section class="ts-carte" aria-labelledby="titre-inscription">
        <div class="ts-carte__entete"><h2 id="titre-inscription">{{ t('ecran.repertoire-des-partenaires.nouveau-partenaire') }}</h2></div>
        <div class="ts-carte__corps">
          <ng-container *ngTemplateOutlet="formulaireDeFiche" />
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-partenaires">
      <div class="ts-carte__entete"><h2 id="titre-partenaires">{{ t('ecran.repertoire-des-partenaires.partenaires') }}</h2></div>
      <div class="ts-carte__corps">
        @if (erreurDeLecture()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeLecture()">{{ erreurDeLecture() }}</p>
        }
        <ul class="liste" [attr.aria-label]="t('ecran.repertoire-des-partenaires.partenaires-du-repertoire')">
          @for (partenaire of partenaires(); track partenaire.identifiant) {
            <li class="ligne" [attr.data-statut]="partenaire.fiche.statut">
              <div class="ligne__principal">
                <p class="ligne__titre">{{ partenaire.fiche.nom }}</p>
                <p class="detail">{{ partenaire.fiche.type.libelle }} · {{ partenaire.fiche.libelleStatut }}</p>
                <p class="detail">{{ t('ecran.repertoire-des-partenaires.territoires', { libelles: libelles(partenaire.fiche.territoires) }) }}</p>
                <p class="detail">{{ t('ecran.repertoire-des-partenaires.services', { libelles: libelles(partenaire.fiche.services) }) }}</p>
                <p class="detail">
                  {{ t('ecran.repertoire-des-partenaires.mandats-en-cours', { mandatsEnCours: partenaire.mandatsEnCours }) }}
                  @if ((partenaire.fiche.capacite ?? null) !== null) {
                    {{ t(partenaire.capaciteAtteinte ? 'ecran.repertoire-des-partenaires.sur-une-capacite-de-capacite-atteinte' : 'ecran.repertoire-des-partenaires.sur-une-capacite', { capacite: partenaire.fiche.capacite }) }}
                  }
                </p>
                <p class="ligne__meta">
                  {{ partenaire.recoitDesOrientations ? t('ecran.repertoire-des-partenaires.recoit-des-orientations', { servicesCouverts: (libelles(partenaire.servicesCouverts) || t('ecran.repertoire-des-partenaires.aucun-service-sous-entente')) }) : t('ecran.repertoire-des-partenaires.ne-recoit-pas-d-orientation-suspendu-ou-type') }}
                </p>
              </div>
              <div class="actions">
                <button type="button" class="ts-bouton" [attr.aria-expanded]="estLaFicheOuverte(partenaire)"
                        [attr.aria-label]="t('ecran.repertoire-des-partenaires.ouvrir-la-fiche', { fiche: partenaire.fiche.nom })" (click)="basculer(partenaire)">
                  {{ t(estLaFicheOuverte(partenaire) ? 'ecran.repertoire-des-partenaires.fermer-la-fiche' : 'ecran.repertoire-des-partenaires.ouvrir-la-fiche-2') }}
                </button>
              </div>
              @if (ouvert(); as detail) {
                @if (detail.partenaire.identifiant === partenaire.identifiant) {
                  <div class="formulaire" role="group" [attr.aria-label]="t('ecran.repertoire-des-partenaires.fiche', { fiche: partenaire.fiche.nom })">
                    <p class="detail">
                      {{ detail.partenaire.fiche.telephone ?? '' }} {{ detail.partenaire.fiche.courriel ?? '' }}
                      {{ detail.partenaire.fiche.adresse ?? '' }}
                    </p>
                    <!-- Critère 8.4 (ADR-0077) : la disponibilité que le partenaire déclare, lue avant d'orienter. -->
                    <ts-disponibilites-du-partenaire mode="repertoire" [partenaire]="detail.partenaire.identifiant" />
                    <h3>{{ t('ecran.repertoire-des-partenaires.responsables') }}</h3>
                    <ul class="sous-liste">
                      @for (responsable of detail.partenaire.fiche.responsables; track $index) {
                        <li>{{ responsable.nom }}{{ responsable.fonction ? ', ' + responsable.fonction : '' }} —
                          {{ responsable.telephone ?? responsable.courriel }}</li>
                      }
                    </ul>
                    @if (peutGerer()) {
                      <div class="actions">
                        <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('modification')"
                                (click)="modifier(detail)">{{ t('ecran.repertoire-des-partenaires.modifier-ou-suspendre') }}</button>
                        <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('entente')"
                                (click)="ouvrir({ nature: 'entente', partenaire: partenaire.identifiant })">{{ t('ecran.repertoire-des-partenaires.ajouter-une-entente') }}</button>
                      </div>
                    }
                    @if (estOuvert('modification')) {
                      <ng-container *ngTemplateOutlet="formulaireDeFiche" />
                    }
                    @if (estOuvert('entente')) {
                      <form class="formulaire" (ngSubmit)="inscrireUneEntente(partenaire.identifiant)" [attr.aria-label]="t('ecran.repertoire-des-partenaires.nouvelle-entente')">
                        <div class="ts-formulaire">
                          <div class="ts-champ">
                            <label class="ts-champ__intitule" for="entente-reference">{{ t('ecran.repertoire-des-partenaires.reference-de-l-entente') }}</label>
                            <input id="entente-reference" class="ts-champ__controle" name="reference" maxlength="100"
                                   [(ngModel)]="entente.reference" required />
                          </div>
                          <div class="ts-champ">
                            <label class="ts-champ__intitule" for="entente-debut">{{ t('ecran.repertoire-des-partenaires.premier-jour') }}</label>
                            <input id="entente-debut" class="ts-champ__controle" type="date" name="debut"
                                   [(ngModel)]="entente.debut" required />
                          </div>
                          <div class="ts-champ">
                            <label class="ts-champ__intitule" for="entente-fin">{{ t('ecran.repertoire-des-partenaires.dernier-jour-facultatif') }}</label>
                            <input id="entente-fin" class="ts-champ__controle" type="date" name="fin" [(ngModel)]="entente.fin" />
                          </div>
                        </div>
                        <fieldset>
                          <legend>{{ t('ecran.repertoire-des-partenaires.services-couverts') }}</legend>
                          @for (service of detail.partenaire.fiche.services; track service.identifiant) {
                            <label class="case">
                              <input type="checkbox" [checked]="entente.services.includes(service.identifiant)"
                                     (change)="basculerDans(entente.services, service.identifiant)" />
                              {{ service.libelle }}
                            </label>
                          }
                        </fieldset>
                        <ng-container *ngTemplateOutlet="erreurEtActions" />
                      </form>
                    }
                    <h3>{{ t('ecran.repertoire-des-partenaires.ententes') }}</h3>
                    <ul class="sous-liste">
                      @for (entente of detail.ententes; track entente.identifiant) {
                        <li>{{ t(entente.enVigueur ? 'ecran.repertoire-des-partenaires.du-au-en-vigueur' : 'ecran.repertoire-des-partenaires.du-au-hors-vigueur', { reference: entente.reference, debut: entente.debut, fin: entente.fin ?? t('ecran.repertoire-des-partenaires.sans-terme'), libelles: libelles(entente.services) }) }}</li>
                      } @empty {
                        <li>{{ t('ecran.repertoire-des-partenaires.aucune-entente-le-partenaire-ne-peut-recevoir') }}</li>
                      }
                    </ul>
                    <h3>{{ t('ecran.repertoire-des-partenaires.comptes-du-portail') }}</h3>
                    <ul class="sous-liste">
                      @for (compte of detail.comptes; track compte.identifiant) {
                        <li>
                          {{ t('ecran.repertoire-des-partenaires.rattache', { compte: compte.compte, rattachePar: compte.rattachePar, date: date(compte.rattacheLe) }) }}
                          @if (compte.actif) {
                            @if (peutRattacher()) {
                              <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.repertoire-des-partenaires.retirer-le-compte', { compte: compte.compte })"
                                      (click)="ouvrir({ nature: 'retrait', partenaire: partenaire.identifiant, rattachement: compte.identifiant })">{{ t('ecran.repertoire-des-partenaires.retirer') }}</button>
                            }
                          } @else {
                            {{ t('ecran.repertoire-des-partenaires.retire', { date: date(compte.retireLe), motifDuRetrait: compte.motifDuRetrait }) }}
                          }
                          @if (estOuvertPour(compte.identifiant)) {
                            <form class="formulaire" (ngSubmit)="retirer(partenaire.identifiant, compte.identifiant)"
                                  [attr.aria-label]="t('ecran.repertoire-des-partenaires.retirer-le-compte', { compte: compte.compte })">
                              <div class="champ">
                                <label for="retrait-motif">{{ t('ecran.repertoire-des-partenaires.motif-du-retrait') }}</label>
                                <input id="retrait-motif" class="ts-champ__controle" name="motif" maxlength="500"
                                       [(ngModel)]="motif" required />
                              </div>
                              <ng-container *ngTemplateOutlet="erreurEtActions" />
                            </form>
                          }
                        </li>
                      } @empty {
                        <li>{{ t('ecran.repertoire-des-partenaires.aucun-compte-rattache') }}</li>
                      }
                    </ul>
                    @if (peutRattacher()) {
                      <div class="actions">
                        <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('compte')"
                                (click)="ouvrir({ nature: 'compte', partenaire: partenaire.identifiant })">{{ t('ecran.repertoire-des-partenaires.rattacher-un-compte') }}</button>
                      </div>
                      @if (estOuvert('compte')) {
                        <form class="formulaire" (ngSubmit)="rattacher(partenaire.identifiant)" [attr.aria-label]="t('ecran.repertoire-des-partenaires.rattacher-un-compte')">
                          <div class="champ">
                            <label for="compte-identifiant">{{ t('ecran.repertoire-des-partenaires.identifiant-du-compte-au-role-partenaire') }}</label>
                            <input id="compte-identifiant" class="ts-champ__controle" name="compte" maxlength="128"
                                   [(ngModel)]="compte" required />
                          </div>
                          <ng-container *ngTemplateOutlet="erreurEtActions" />
                        </form>
                      }
                    }
                    <h3>{{ t('ecran.repertoire-des-partenaires.versions-de-la-fiche') }}</h3>
                    <ul class="sous-liste">
                      @for (version of detail.versions; track version.numero) {
                        <li>{{ t('ecran.repertoire-des-partenaires.version', { numero: version.numero, libelleStatut: version.fiche.libelleStatut, motif: version.fiche.motif ? ' (' + version.fiche.motif + ')' : '', auteur: version.auteur, date: date(version.inscriteLe) }) }}</li>
                      }
                    </ul>
                  </div>
                }
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.repertoire-des-partenaires.aucun-partenaire-au-repertoire') }}</li>
          }
        </ul>
      </div>
    </section>

    <ng-template #erreurEtActions>
      @if (erreur()) {
        <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
      }
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.repertoire-des-partenaires.enregistrer') }}</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer()">{{ t('ecran.repertoire-des-partenaires.annuler') }}</button>
      </div>
    </ng-template>

    <ng-template #formulaireDeFiche>
      <form class="formulaire" (ngSubmit)="enregistrerLaFiche()" [attr.aria-label]="t('ecran.repertoire-des-partenaires.fiche-du-partenaire')">
        <div class="ts-formulaire">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-nom">{{ t('ecran.repertoire-des-partenaires.nom') }}</label>
            <input id="fiche-nom" class="ts-champ__controle" name="nom" maxlength="200" [(ngModel)]="saisie.nom" required />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-type">{{ t('ecran.repertoire-des-partenaires.type-de-partenaire') }}</label>
            <select id="fiche-type" class="ts-champ__controle" name="type" [(ngModel)]="saisie.type" required>
              <option value="">—</option>
              @for (type of types(); track type.id) {
                <option [value]="type.id">{{ type.libelle }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-telephone">{{ t('ecran.repertoire-des-partenaires.telephone') }}</label>
            <input id="fiche-telephone" class="ts-champ__controle" name="telephone" maxlength="40" [(ngModel)]="saisie.telephone" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-courriel">{{ t('ecran.repertoire-des-partenaires.courriel') }}</label>
            <input id="fiche-courriel" class="ts-champ__controle" type="email" name="courriel" maxlength="200" [(ngModel)]="saisie.courriel" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-adresse">{{ t('ecran.repertoire-des-partenaires.adresse-facultative') }}</label>
            <input id="fiche-adresse" class="ts-champ__controle" name="adresse" maxlength="300" [(ngModel)]="saisie.adresse" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-capacite">{{ t('ecran.repertoire-des-partenaires.capacite-en-mandats-facultative') }}</label>
            <input id="fiche-capacite" class="ts-champ__controle" type="number" min="1" name="capacite" [(ngModel)]="saisie.capacite" />
          </div>
        </div>
        <fieldset>
          <legend>{{ t('ecran.repertoire-des-partenaires.territoires-desservis') }}</legend>
          @for (territoire of territoires(); track territoire.code) {
            <label class="case">
              <input type="checkbox" [checked]="saisie.territoires.includes(territoire.code)"
                     (change)="basculerDans(saisie.territoires, territoire.code)" />
              {{ territoire.libelle }}
            </label>
          } @empty {
            <div class="champ">
              <label for="fiche-territoires">{{ t('ecran.repertoire-des-partenaires.codes-des-territoires-separes-par-des-virgules') }}</label>
              <input id="fiche-territoires" class="ts-champ__controle" name="codesDeTerritoire" [(ngModel)]="codesDeTerritoire" />
            </div>
          }
        </fieldset>
        <fieldset>
          <legend>{{ t('ecran.repertoire-des-partenaires.services-offerts') }}</legend>
          @for (service of services(); track service.id) {
            <label class="case">
              <input type="checkbox" [checked]="saisie.services.includes(service.id)"
                     (change)="basculerDans(saisie.services, service.id)" />
              {{ service.libelle }}
            </label>
          }
        </fieldset>
        <fieldset>
          <legend>{{ t('ecran.repertoire-des-partenaires.responsables-du-partenaire') }}</legend>
          <p class="detail" id="responsables-consigne">
            {{ t('ecran.repertoire-des-partenaires.consigne-des-responsables', { maximum: responsablesMaximaux }) }}
          </p>
          @for (responsable of saisie.responsables; track responsable; let rang = $index) {
            <fieldset class="responsable">
              <legend>{{ t('ecran.repertoire-des-partenaires.responsable-numero', { numero: rang + 1 }) }}</legend>
              <div class="ts-formulaire">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'responsable-nom-' + rang">{{ t('ecran.repertoire-des-partenaires.nom-du-responsable') }}</label>
                  <input [id]="'responsable-nom-' + rang" class="ts-champ__controle" [name]="'responsableNom' + rang" maxlength="200"
                         [(ngModel)]="responsable.nom" />
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'responsable-fonction-' + rang">{{ t('ecran.repertoire-des-partenaires.fonction') }}</label>
                  <input [id]="'responsable-fonction-' + rang" class="ts-champ__controle" [name]="'responsableFonction' + rang"
                         maxlength="200" [(ngModel)]="responsable.fonction" />
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'responsable-telephone-' + rang">{{ t('ecran.repertoire-des-partenaires.telephone-du-responsable') }}</label>
                  <input [id]="'responsable-telephone-' + rang" class="ts-champ__controle" [name]="'responsableTelephone' + rang"
                         maxlength="40" [(ngModel)]="responsable.telephone" />
                </div>
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'responsable-courriel-' + rang">{{ t('ecran.repertoire-des-partenaires.courriel-du-responsable') }}</label>
                  <input [id]="'responsable-courriel-' + rang" class="ts-champ__controle" type="email" [name]="'responsableCourriel' + rang"
                         maxlength="200" [(ngModel)]="responsable.courriel" />
                </div>
              </div>
              @if (saisie.responsables.length > 1) {
                <div class="actions">
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirerLeResponsable(rang)"
                          [attr.aria-label]="t('ecran.repertoire-des-partenaires.retirer-le-responsable-numero', { numero: rang + 1 })">
                    {{ t('ecran.repertoire-des-partenaires.retirer-ce-responsable') }}
                  </button>
                </div>
              }
            </fieldset>
          }
          @if (saisie.responsables.length < responsablesMaximaux) {
            <div class="actions">
              <button type="button" class="ts-bouton" (click)="ajouterUnResponsable()">
                {{ t('ecran.repertoire-des-partenaires.ajouter-un-responsable') }}
              </button>
            </div>
          }
        </fieldset>
        <div class="ts-formulaire">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-statut">{{ t('ecran.repertoire-des-partenaires.statut') }}</label>
            <select id="fiche-statut" class="ts-champ__controle" name="statut" [(ngModel)]="saisie.statut">
              <option value="ACTIF">{{ t('ecran.repertoire-des-partenaires.actif') }}</option>
              <option value="SUSPENDU">{{ t('ecran.repertoire-des-partenaires.suspendu') }}</option>
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="fiche-motif">{{ t('ecran.repertoire-des-partenaires.motif-de-la-suspension') }}</label>
            <input id="fiche-motif" class="ts-champ__controle" name="motif" maxlength="500" [(ngModel)]="saisie.motif" />
          </div>
        </div>
        <ng-container *ngTemplateOutlet="erreurEtActions" />
      </form>
    </ng-template>
  `,
})
export class RepertoireDesPartenaires {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_REPERTOIRE_DES_PARTENAIRES, ...LIBELLES_REFUS_DE_PARTENAIRE });
  private readonly service = inject(ServicePartenaires);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly detection = inject(ChangeDetectorRef);

  protected readonly partenaires = signal<readonly Partenaire[]>([]);
  protected readonly ouvert = signal<DetailDuPartenaire | null>(null);
  protected readonly geste = signal<Geste | null>(null);
  protected readonly types = signal<readonly ValeurProposee[]>([]);
  protected readonly services = signal<readonly ValeurProposee[]>([]);
  protected readonly territoires = signal<readonly TerritoireConnu[]>([]);
  protected readonly erreur = signal('');
  protected readonly erreurDeLecture = signal('');
  protected readonly annonce = signal('');
  protected readonly date = dateEnClair;

  protected readonly responsablesMaximaux = RESPONSABLES_MAXIMAUX;
  protected saisie: Saisie = saisieVide();
  protected codesDeTerritoire = '';
  protected entente = { reference: '', debut: '', fin: '', services: [] as string[] };
  protected compte = '';
  protected motif = '';

  protected readonly peutGerer = computed(() =>
    this.contexte.possedeLaPermission('partenaires.repertoire.gerer', 'ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutRattacher = computed(() =>
    this.contexte.possedeLaPermission('partenaires.comptes.rattacher', 'ROLE_TS_ADMINISTRATION'),
  );

  constructor() {
    void this.charger();
  }

  protected libelles(choix: readonly { readonly libelle: string }[]): string {
    return choix.map((c) => c.libelle).join(', ');
  }

  protected estOuvert(nature: Geste['nature']): boolean {
    return this.geste()?.nature === nature;
  }

  protected estOuvertPour(rattachement: string): boolean {
    const geste = this.geste();
    return geste?.nature === 'retrait' && geste.rattachement === rattachement;
  }

  protected ouvrir(geste: Geste): void {
    this.erreur.set('');
    this.motif = '';
    this.compte = '';
    if (geste.nature === 'inscription') {
      this.saisie = saisieVide();
      void this.chargerLesChoix();
    }
    if (geste.nature === 'entente') {
      this.entente = { reference: '', debut: '', fin: '', services: [] };
    }
    this.geste.set(geste);
  }

  protected fermer(): void {
    this.geste.set(null);
    this.erreur.set('');
  }

  protected basculerDans(liste: string[], valeur: string): void {
    const rang = liste.indexOf(valeur);
    if (rang >= 0) {
      liste.splice(rang, 1);
    } else {
      liste.push(valeur);
    }
  }

  protected estLaFicheOuverte(partenaire: Partenaire): boolean {
    return this.ouvert()?.partenaire.identifiant === partenaire.identifiant;
  }

  protected async basculer(partenaire: Partenaire): Promise<void> {
    this.geste.set(null);
    if (this.estLaFicheOuverte(partenaire)) {
      this.ouvert.set(null);
      return;
    }
    try {
      this.ouvert.set(await this.service.partenaire(partenaire.identifiant));
    } catch (erreur) {
      this.erreurDeLecture.set(refusDePartenaire(erreur, this.t));
    }
  }

  protected ajouterUnResponsable(): void {
    if (this.saisie.responsables.length >= RESPONSABLES_MAXIMAUX) {
      return;
    }
    this.saisie.responsables.push(responsableVide());
    this.porterLeFocusSur(this.saisie.responsables.length - 1);
  }

  /** Le bouton retiré disparaît avec sa rangée : le focus passe au nom de la rangée voisine (WCAG 2.4.3). */
  protected retirerLeResponsable(rang: number): void {
    const retire = this.saisie.responsables.splice(rang, 1)[0];
    this.annonce.set(this.t('ecran.repertoire-des-partenaires.responsable-retire-du-formulaire', {
      nom: retire.nom.trim() || `${rang + 1}`,
    }));
    this.porterLeFocusSur(Math.max(rang - 1, 0));
  }

  private porterLeFocusSur(rang: number): void {
    this.detection.detectChanges();
    this.hote.nativeElement.querySelector<HTMLInputElement>(`#responsable-nom-${rang}`)?.focus();
  }

  protected modifier(detail: DetailDuPartenaire): void {
    const commande = commandeDepuisFiche(detail.partenaire.fiche);
    this.ouvrir({ nature: 'modification', partenaire: detail.partenaire.identifiant });
    void this.chargerLesChoix();
    this.saisie = {
      nom: commande.nom, type: commande.type, adresse: commande.adresse ?? '', telephone: commande.telephone ?? '',
      courriel: commande.courriel ?? '', territoires: [...commande.territoires], services: [...commande.services],
      capacite: commande.capacite, statut: commande.statut, motif: commande.motif ?? '',
      responsables: commande.responsables.length === 0 ? [responsableVide()] : commande.responsables.map((r) => ({
        nom: r.nom, fonction: r.fonction ?? '', telephone: r.telephone ?? '', courriel: r.courriel ?? '',
      })),
    };
  }

  protected async enregistrerLaFiche(): Promise<void> {
    const geste = this.geste();
    const commande = this.commande();
    await this.agir(async () => {
      if (geste?.nature === 'modification') {
        this.ouvert.set(await this.service.modifier(geste.partenaire, commande));
        return this.t('ecran.repertoire-des-partenaires.nouvelle-version-de-la-fiche-enregistree');
      }
      this.ouvert.set(await this.service.inscrire(commande));
      return this.t('ecran.repertoire-des-partenaires.partenaire-inscrit-au-repertoire');
    });
  }

  protected async inscrireUneEntente(partenaire: string): Promise<void> {
    await this.agir(async () => {
      this.ouvert.set(await this.service.inscrireUneEntente(partenaire, {
        reference: this.entente.reference, services: [...this.entente.services], debut: this.entente.debut,
        fin: this.entente.fin || null,
      }));
      return this.t('ecran.repertoire-des-partenaires.entente-inscrite');
    });
  }

  protected async rattacher(partenaire: string): Promise<void> {
    await this.agir(async () => {
      this.ouvert.set(await this.service.rattacher(partenaire, this.compte.trim()));
      return this.t('ecran.repertoire-des-partenaires.compte-rattache-au-partenaire');
    });
  }

  protected async retirer(partenaire: string, rattachement: string): Promise<void> {
    await this.agir(async () => {
      this.ouvert.set(await this.service.retirer(partenaire, rattachement, this.motif));
      return this.t('ecran.repertoire-des-partenaires.rattachement-retire');
    });
  }

  private commande(): CommandeFiche {
    // Une rangée laissée sans nom est une rangée vide, pas un responsable : le domaine refuserait un responsable sans nom.
    const responsables = this.saisie.responsables.filter((r) => texte(r.nom))
      .map((r) => ({ nom: r.nom.trim(), fonction: texte(r.fonction), telephone: texte(r.telephone), courriel: texte(r.courriel) }));
    const codes = this.codesDeTerritoire.split(',').map((code) => code.trim()).filter((code) => code);
    const capacite = this.saisie.capacite === null || `${this.saisie.capacite}` === '' ? null : Number(this.saisie.capacite);
    return {
      nom: this.saisie.nom, type: this.saisie.type, adresse: texte(this.saisie.adresse),
      telephone: texte(this.saisie.telephone), courriel: texte(this.saisie.courriel),
      territoires: [...this.saisie.territoires, ...codes], services: [...this.saisie.services], capacite,
      responsables, statut: this.saisie.statut, motif: texte(this.saisie.motif),
    };
  }

  private async agir(action: () => Promise<string>): Promise<void> {
    this.erreur.set('');
    try {
      const message = await action();
      this.geste.set(null);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.charger();
    } catch (erreur) {
      this.erreur.set(refusDePartenaire(erreur, this.t));
    }
  }

  private async charger(): Promise<void> {
    try {
      this.partenaires.set(await this.service.partenaires());
      this.erreurDeLecture.set('');
    } catch (erreur) {
      this.erreurDeLecture.set(refusDePartenaire(erreur, this.t));
    }
  }

  private async chargerLesChoix(): Promise<void> {
    if (this.types().length > 0) {
      return;
    }
    const [types, services] = await Promise.all([
      this.service.options('type-de-partenaire').catch(() => []),
      this.service.options('service-offert').catch(() => []),
    ]);
    this.types.set(types);
    this.services.set(services);
    try {
      this.territoires.set((await this.service.territoires()).filter((t) => t.actif));
    } catch {
      // Sans accès à la structure, les codes de territoire se saisissent en clair.
      this.territoires.set([]);
    }
  }
}

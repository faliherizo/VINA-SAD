import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { aUnePageSuivante, accumuler } from '../../partage/modeles-pagination';
import { Choix, Equipe, PROGRAMME, SERVICE_OFFERT } from '../organisation/service-organisation';
import {
  CATEGORIES,
  CategorieDeFile,
  Demande,
  Orientation,
  PRIORITE,
  PROVENANCE,
  ServiceDemandes,
  UsagerTrouve,
  instantOuRien,
  texteOuRien,
} from './service-demandes';
import { LIBELLES_DES_DEMANDES } from './libelles-des-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';
import { LIBELLES_SERVICE_DEMANDES } from './libelles-service-demandes';

interface ListesDeReception {
  readonly services: readonly Choix[];
  readonly programmes: readonly Choix[];
  readonly provenances: readonly Choix[];
  readonly priorites: readonly Choix[];
  readonly equipes: readonly Equipe[];
}

/**
 * File de travail des demandes de services (critère 2.1 du Devis, ADR-0029) : par catégorie, avec
 * un compteur chacune, filtrable par service, paginée — et, pour qui en a le droit, la réception d'une
 * demande et les orientations adressées à ses équipes (critère 2.4).
 *
 * <p>La file et ses compteurs viennent du serveur, dans la portée de la personne : rien n'est filtré ni
 * compté sur la page reçue. Le formulaire de réception s'ouvre dans le flux de la page.
 */
@Component({
  selector: 'ts-demandes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, RouterLink],
  styles: [STYLES_DES_DEMANDES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.demandes.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.demandes.precision') }}</p>
      </div>
      @if (peutRecevoir()) {
        <div>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            [attr.aria-expanded]="reception() !== null"
            aria-controls="reception-demande"
            (click)="basculerLaReception()"
          >
            {{ t('ecran.demandes.recevoir') }}
          </button>
        </div>
      }
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (reception(); as listes) {
      <section id="reception-demande" class="ts-carte" aria-labelledby="titre-reception">
        <div class="ts-carte__entete">
          <h2 id="titre-reception">{{ t('ecran.demandes.recevoir') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <form class="barre" role="search" (ngSubmit)="chercherLUsager()">
            <div class="champ">
              <label for="reception-nom">{{ t('ecran.demandes.nom-de-l-usager') }}</label>
              <input id="reception-nom" class="ts-champ__controle" name="nom" [(ngModel)]="nomCherche" required />
            </div>
            <button type="submit" class="ts-bouton">{{ t('ecran.demandes.chercher-l-usager') }}</button>
          </form>
          <form class="formulaire" (ngSubmit)="recevoir()">
            <div class="grille">
              <div class="champ">
                <label for="reception-usager">{{ t('ecran.demandes.usager') }}</label>
                <select id="reception-usager" class="ts-champ__controle" name="usager" [(ngModel)]="saisie.usager" required>
                  <option value="">{{ t('ecran.demandes.usager.invite') }}</option>
                  @for (usager of usagersTrouves(); track usager.identifiant) {
                    <option [value]="usager.identifiant">
                      {{ t('ecran.demandes.usager.option', { nom: usager.nomAffichage, nam: usager.namFormate }) }}
                    </option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-service">{{ t('ecran.demandes.service-demande') }}</label>
                <select id="reception-service" class="ts-champ__controle" name="service" [(ngModel)]="saisie.service" required>
                  <option value="">—</option>
                  @for (valeur of listes.services; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-programme">{{ t('ecran.demandes.programme') }}</label>
                <select id="reception-programme" class="ts-champ__controle" name="programme" [(ngModel)]="saisie.programme">
                  <option value="">{{ t('ecran.demandes.non-precise') }}</option>
                  @for (valeur of listes.programmes; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-provenance">{{ t('ecran.demandes.provenance') }}</label>
                <select id="reception-provenance" class="ts-champ__controle" name="provenance" [(ngModel)]="saisie.provenance" required>
                  <option value="">—</option>
                  @for (valeur of listes.provenances; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-priorite">{{ t('ecran.demandes.priorite') }}</label>
                <select id="reception-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="saisie.priorite" required>
                  <option value="">—</option>
                  @for (valeur of listes.priorites; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-equipe">{{ t('ecran.demandes.equipe') }}</label>
                <select id="reception-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe" required>
                  <option value="">—</option>
                  @for (equipe of listes.equipes; track equipe.identifiant) {
                    <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-territoire">{{ t('ecran.demandes.territoire') }}</label>
                <input id="reception-territoire" class="ts-champ__controle" name="territoire" [(ngModel)]="saisie.territoire" />
              </div>
              <div class="champ">
                <label for="reception-recue">{{ t('ecran.demandes.recue-le') }}</label>
                <input id="reception-recue" type="datetime-local" class="ts-champ__controle" name="recueA" [(ngModel)]="saisie.recueA" />
              </div>
              <div class="champ">
                <label for="reception-echeance">{{ t('ecran.demandes.echeance') }}</label>
                <input id="reception-echeance" type="datetime-local" class="ts-champ__controle" name="echeance" [(ngModel)]="saisie.echeance" />
              </div>
            </div>
            <div class="champ">
              <label for="reception-objet">{{ t('ecran.demandes.objet') }}</label>
              <textarea id="reception-objet" class="ts-champ__controle" name="objet" maxlength="2000" [(ngModel)]="saisie.objet" required></textarea>
            </div>
            <div class="champ">
              <label for="reception-manquants">{{ t('ecran.demandes.elements-manquants') }}</label>
              <textarea id="reception-manquants" class="ts-champ__controle" name="manquants" maxlength="1000" [(ngModel)]="saisie.elementsManquants"></textarea>
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.demandes.enregistrer') }}</button>
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="reception.set(null)">
                {{ t('ecran.demandes.annuler') }}
              </button>
            </div>
          </form>
        </div>
      </section>
    }

    @if (aRepondre().length > 0) {
      <section class="ts-carte" aria-labelledby="titre-orientations">
        <div class="ts-carte__entete">
          <h2 id="titre-orientations">{{ t('ecran.demandes.orientations') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste">
            @for (orientation of aRepondre(); track orientation.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    <a [routerLink]="['/demandes', orientation.demande]">{{ orientation.nomUsager }}</a>
                  </p>
                  <p class="ligne__meta">
                    {{
                      t('ecran.demandes.orientation', {
                        emettrice: orientation.emettrice.libelle,
                        destinataire: versQui(orientation),
                        le: (orientation.proposeeA | date: 'short') ?? '',
                        motif: orientation.motif,
                      })
                    }}
                  </p>
                </div>
              </li>
            }
          </ul>
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-file">
      <div class="ts-carte__entete">
        <h2 id="titre-file">{{ t('ecran.demandes.file') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="filtres" [attr.aria-label]="t('ecran.demandes.categories')">
          @for (categorie of categories; track categorie.code) {
            <li>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-pressed]="categorie.code === categorieCourante()"
                (click)="choisir(categorie.code)"
              >
                {{
                  t('ecran.demandes.categorie', {
                    categorie: t(cleDeCategorie(categorie.code)),
                    nombre: '' + (compteurs()[categorie.code] ?? 0),
                  })
                }}
              </button>
            </li>
          }
        </ul>
        <div class="barre">
          <div class="champ">
            <label for="file-service">{{ t('ecran.demandes.service') }}</label>
            <select id="file-service" class="ts-champ__controle" name="service" [ngModel]="service()" (ngModelChange)="filtrerParService($event)">
              <option value="">{{ t('ecran.demandes.tous-les-services') }}</option>
              @for (valeur of services(); track valeur.id) {
                <option [value]="valeur.id">{{ valeur.libelle }}</option>
              }
            </select>
          </div>
        </div>
        <ul class="liste" [attr.aria-label]="t('ecran.demandes.liste')">
          @for (demande of demandes(); track demande.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">
                  <a [routerLink]="['/demandes', demande.identifiant]">
                    {{ t('ecran.demandes.ligne', { usager: demande.nomUsager, service: demande.service.libelle }) }}
                  </a>
                </p>
                <p class="ligne__meta">
                  @if (demande.urgente) {
                    <span class="signal">{{ t('ecran.demandes.urgente') }}</span>
                  }
                  {{
                    t('ecran.demandes.etat', {
                      priorite: demande.priorite.libelle,
                      etat: demande.libelleEtat,
                      equipe: demande.equipe.libelle,
                      assignation: demande.intervenant
                        ? t('ecran.demandes.assignee-a', { intervenant: demande.intervenant })
                        : t('ecran.demandes.non-assignee'),
                    })
                  }}
                </p>
                <p class="ligne__meta">
                  {{ t('ecran.demandes.recue-a', { le: (demande.recueA | date: 'short') ?? '' }) }}
                  @if (demande.echeance) {
                    {{ t('ecran.demandes.echeance-a', { le: (demande.echeance | date: 'short') ?? '' }) }}
                    @if (demande.echue) {
                      <span class="signal">{{ t('ecran.demandes.echue') }}</span>
                    }
                  }
                  @if (demande.elementsManquants) {
                    · <span class="signal">{{ t('ecran.demandes.incomplete') }}</span> {{ demande.elementsManquants }}
                  }
                </p>
              </div>
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.demandes.aucune') }}</li>
          }
        </ul>
        @if (reste()) {
          <button type="button" class="ts-bouton ts-bouton--discret" (click)="pageSuivante()">
            {{ t('ecran.demandes.plus') }}
          </button>
        }
      </div>
    </section>
  `,
})
export class Demandes {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DES_DEMANDES, ...LIBELLES_SERVICE_DEMANDES });
  private readonly service$ = inject(ServiceDemandes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly categories = CATEGORIES(this.t);
  protected readonly categorieCourante = signal<CategorieDeFile>('OUVERTES');
  protected readonly service = signal('');
  protected readonly services = signal<readonly Choix[]>([]);
  protected readonly demandes = signal<readonly Demande[]>([]);
  protected readonly compteurs = signal<Partial<Record<CategorieDeFile, number>>>({});
  protected readonly aRepondre = signal<readonly Orientation[]>([]);
  protected readonly reception = signal<ListesDeReception | null>(null);
  protected readonly usagersTrouves = signal<readonly UsagerTrouve[]>([]);
  protected readonly reste = signal(false);
  protected readonly annonce = signal('');
  private page = 0;

  protected nomCherche = '';
  protected saisie = saisieVide();

  protected readonly peutRecevoir = computed(() =>
    this.contexte.possedeLaPermission(
      'demandes.demandes.recevoir',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_PILOTAGE',
      'ROLE_TS_INSCRIPTION',
    ),
  );
  private readonly peutOrienter = computed(() =>
    this.contexte.possedeLaPermission('demandes.orientations.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    void this.chargerTout();
  }

  protected cleDeCategorie(categorie: CategorieDeFile): keyof typeof LIBELLES_DES_DEMANDES {
    return CLES_DES_CATEGORIES[categorie];
  }

  /** Le destinataire d'une orientation : l'équipe, sinon le partenaire, sinon son retrait. */
  protected versQui(orientation: Orientation): string {
    return orientation.destinataire?.libelle ?? orientation.partenaire?.nom ?? this.t('ecran.demandes.destinataire-retire');
  }

  protected async choisir(categorie: CategorieDeFile): Promise<void> {
    this.categorieCourante.set(categorie);
    this.page = 0;
    await this.chargerLaFile();
  }

  protected async filtrerParService(service: string): Promise<void> {
    this.service.set(service);
    this.page = 0;
    await this.chargerLaFile();
  }

  protected async pageSuivante(): Promise<void> {
    this.page += 1;
    await this.chargerLaFile();
  }

  protected async basculerLaReception(): Promise<void> {
    if (this.reception()) {
      this.reception.set(null);
      return;
    }
    try {
      const [services, programmes, provenances, priorites, equipes] = await Promise.all([
        this.service$.options(SERVICE_OFFERT),
        this.service$.options(PROGRAMME),
        this.service$.options(PROVENANCE),
        this.service$.options(PRIORITE),
        this.service$.equipes(),
      ]);
      this.saisie = saisieVide();
      this.reception.set({ services, programmes, provenances, priorites, equipes: equipes.filter((e) => e.active) });
    } catch {
      // L'intercepteur a présenté la panne; le formulaire ne s'ouvre pas sur des listes vides.
    }
  }

  protected async chercherLUsager(): Promise<void> {
    if (!this.nomCherche.trim()) {
      return;
    }
    try {
      const trouves = await this.service$.rechercherDesUsagers(this.nomCherche);
      this.usagersTrouves.set(trouves);
      this.saisie.usager = trouves.length === 1 ? trouves[0].identifiant : '';
      this.annonce.set(this.t('ecran.demandes.usagers-trouves', { nombre: String(trouves.length) }));
    } catch {
      this.usagersTrouves.set([]);
    }
  }

  protected async recevoir(): Promise<void> {
    const s = this.saisie;
    try {
      const recue = await this.service$.recevoir({
        usager: s.usager,
        service: s.service,
        programme: texteOuRien(s.programme),
        territoire: texteOuRien(s.territoire),
        provenance: s.provenance,
        priorite: s.priorite,
        echeance: instantOuRien(s.echeance),
        objet: s.objet,
        elementsManquants: texteOuRien(s.elementsManquants),
        equipe: s.equipe,
        recueA: instantOuRien(s.recueA),
      });
      const message = this.t('ecran.demandes.recue', { nom: recue.nomUsager });
      this.notifications.succes(message);
      this.annonce.set(message);
      this.reception.set(null);
      this.page = 0;
      await this.chargerLaFile();
    } catch {
      // Le refus du serveur — champ manquant, valeur désactivée, équipe hors de portée — est affiché
      // par l'intercepteur.
    }
  }

  private async chargerTout(): Promise<void> {
    await Promise.all([this.chargerLaFile(), this.chargerLesServices(), this.chargerLesOrientations()]);
  }

  private async chargerLaFile(): Promise<void> {
    try {
      const [page, compteurs] = await Promise.all([
        this.service$.file(this.categorieCourante(), this.service(), this.page),
        this.service$.compteurs(),
      ]);
      this.demandes.set(accumuler(this.demandes(), page));
      this.reste.set(aUnePageSuivante(page));
      this.compteurs.set(compteurs);
    } catch {
      this.reste.set(false);
    }
  }

  private async chargerLesServices(): Promise<void> {
    try {
      this.services.set(await this.service$.options(SERVICE_OFFERT));
    } catch {
      this.services.set([]);
    }
  }

  private async chargerLesOrientations(): Promise<void> {
    if (!this.peutOrienter()) {
      return;
    }
    try {
      this.aRepondre.set(await this.service$.aRepondre());
    } catch {
      this.aRepondre.set([]);
    }
  }
}

/** La clé du libellé de chaque catégorie de la file (ADR-0108). */
const CLES_DES_CATEGORIES: Readonly<Record<CategorieDeFile, keyof typeof LIBELLES_DES_DEMANDES>> = {
  OUVERTES: 'ecran.demandes.categorie.ouvertes',
  NOUVELLES: 'ecran.demandes.categorie.nouvelles',
  URGENTES: 'ecran.demandes.categorie.urgentes',
  INCOMPLETES: 'ecran.demandes.categorie.incompletes',
  ASSIGNEES: 'ecran.demandes.categorie.assignees',
  EN_ATTENTE: 'ecran.demandes.categorie.en-attente',
  ECHUES: 'ecran.demandes.categorie.echues',
};

function saisieVide() {
  return {
    usager: '',
    service: '',
    programme: '',
    territoire: '',
    provenance: '',
    priorite: '',
    equipe: '',
    recueA: '',
    echeance: '',
    objet: '',
    elementsManquants: '',
  };
}

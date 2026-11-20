import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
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
  destinataireEnClair,
  instantOuRien,
  texteOuRien,
} from './service-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';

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
  imports: [DatePipe, FormsModule, RouterLink],
  styles: [STYLES_DES_DEMANDES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Demandes de services</h1>
        <p class="ts-entete-page__precision">
          La file de travail des demandes adressées au soutien à domicile : nouvelles, urgentes,
          incomplètes, assignées, en attente et échues. Ouvrez une demande pour la traiter.
        </p>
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
            Recevoir une demande
          </button>
        </div>
      }
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (reception(); as listes) {
      <section id="reception-demande" class="ts-carte" aria-labelledby="titre-reception">
        <div class="ts-carte__entete">
          <h2 id="titre-reception">Recevoir une demande</h2>
        </div>
        <div class="ts-carte__corps">
          <form class="barre" role="search" (ngSubmit)="chercherLUsager()">
            <div class="champ">
              <label for="reception-nom">Nom de l'usager</label>
              <input id="reception-nom" class="ts-champ__controle" name="nom" [(ngModel)]="nomCherche" required />
            </div>
            <button type="submit" class="ts-bouton">Chercher l'usager</button>
          </form>
          <form class="formulaire" (ngSubmit)="recevoir()">
            <div class="grille">
              <div class="champ">
                <label for="reception-usager">Usager</label>
                <select id="reception-usager" class="ts-champ__controle" name="usager" [(ngModel)]="saisie.usager" required>
                  <option value="">— Cherchez l'usager par son nom —</option>
                  @for (usager of usagersTrouves(); track usager.identifiant) {
                    <option [value]="usager.identifiant">{{ usager.nomAffichage }} ({{ usager.namFormate }})</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-service">Service demandé</label>
                <select id="reception-service" class="ts-champ__controle" name="service" [(ngModel)]="saisie.service" required>
                  <option value="">—</option>
                  @for (valeur of listes.services; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-programme">Programme (facultatif)</label>
                <select id="reception-programme" class="ts-champ__controle" name="programme" [(ngModel)]="saisie.programme">
                  <option value="">Non précisé</option>
                  @for (valeur of listes.programmes; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-provenance">Provenance</label>
                <select id="reception-provenance" class="ts-champ__controle" name="provenance" [(ngModel)]="saisie.provenance" required>
                  <option value="">—</option>
                  @for (valeur of listes.provenances; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-priorite">Priorité</label>
                <select id="reception-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="saisie.priorite" required>
                  <option value="">—</option>
                  @for (valeur of listes.priorites; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-equipe">Équipe qui la prend</label>
                <select id="reception-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe" required>
                  <option value="">—</option>
                  @for (equipe of listes.equipes; track equipe.identifiant) {
                    <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-territoire">Territoire (code, facultatif)</label>
                <input id="reception-territoire" class="ts-champ__controle" name="territoire" [(ngModel)]="saisie.territoire" />
              </div>
              <div class="champ">
                <label for="reception-recue">Reçue le (vide : maintenant)</label>
                <input id="reception-recue" type="datetime-local" class="ts-champ__controle" name="recueA" [(ngModel)]="saisie.recueA" />
              </div>
              <div class="champ">
                <label for="reception-echeance">Échéance de traitement (facultative)</label>
                <input id="reception-echeance" type="datetime-local" class="ts-champ__controle" name="echeance" [(ngModel)]="saisie.echeance" />
              </div>
            </div>
            <div class="champ">
              <label for="reception-objet">Objet de la demande</label>
              <textarea id="reception-objet" class="ts-champ__controle" name="objet" maxlength="2000" [(ngModel)]="saisie.objet" required></textarea>
            </div>
            <div class="champ">
              <label for="reception-manquants">Éléments manquants (facultatif)</label>
              <textarea id="reception-manquants" class="ts-champ__controle" name="manquants" maxlength="1000" [(ngModel)]="saisie.elementsManquants"></textarea>
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer la demande</button>
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="reception.set(null)">Annuler</button>
            </div>
          </form>
        </div>
      </section>
    }

    @if (aRepondre().length > 0) {
      <section class="ts-carte" aria-labelledby="titre-orientations">
        <div class="ts-carte__entete">
          <h2 id="titre-orientations">Orientations à traiter</h2>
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
                    De {{ orientation.emettrice.libelle }} vers {{ versQui(orientation) }}, le
                    {{ orientation.proposeeA | date: 'short' }} : {{ orientation.motif }}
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
        <h2 id="titre-file">File de travail</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="filtres" aria-label="Catégories de la file">
          @for (categorie of categories; track categorie.code) {
            <li>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-pressed]="categorie.code === categorieCourante()"
                (click)="choisir(categorie.code)"
              >
                {{ categorie.libelle }} ({{ compteurs()[categorie.code] ?? 0 }})
              </button>
            </li>
          }
        </ul>
        <div class="barre">
          <div class="champ">
            <label for="file-service">Service</label>
            <select id="file-service" class="ts-champ__controle" name="service" [ngModel]="service()" (ngModelChange)="filtrerParService($event)">
              <option value="">Tous les services</option>
              @for (valeur of services(); track valeur.id) {
                <option [value]="valeur.id">{{ valeur.libelle }}</option>
              }
            </select>
          </div>
        </div>
        <ul class="liste" aria-label="Demandes">
          @for (demande of demandes(); track demande.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">
                  <a [routerLink]="['/demandes', demande.identifiant]">{{ demande.nomUsager }} — {{ demande.service.libelle }}</a>
                </p>
                <p class="ligne__meta">
                  @if (demande.urgente) {
                    <span class="signal">Urgente · </span>
                  }
                  Priorité {{ demande.priorite.libelle }} · {{ demande.libelleEtat }} · {{ demande.equipe.libelle }}
                  · {{ demande.intervenant ? 'assignée à ' + demande.intervenant : 'non assignée' }}
                </p>
                <p class="ligne__meta">
                  Reçue le {{ demande.recueA | date: 'short' }}
                  @if (demande.echeance) {
                    · échéance {{ demande.echeance | date: 'short' }}
                    @if (demande.echue) {
                      <span class="signal">(échue)</span>
                    }
                  }
                  @if (demande.elementsManquants) {
                    · <span class="signal">Incomplète :</span> {{ demande.elementsManquants }}
                  }
                </p>
              </div>
            </li>
          } @empty {
            <li class="vide">Aucune demande dans cette catégorie.</li>
          }
        </ul>
        @if (reste()) {
          <button type="button" class="ts-bouton ts-bouton--discret" (click)="pageSuivante()">Afficher plus de demandes</button>
        }
      </div>
    </section>
  `,
})
export class Demandes {
  protected readonly versQui = destinataireEnClair;
  private readonly service$ = inject(ServiceDemandes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);

  protected readonly categories = CATEGORIES;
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
      this.annonce.set(`${trouves.length} usager(s) trouvé(s).`);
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
      const message = `Demande de ${recue.nomUsager} reçue.`;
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

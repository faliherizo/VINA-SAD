import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  inject,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Choix, Equipe, PROGRAMME, SERVICE_OFFERT, Territoire } from '../organisation/service-organisation';
import { PRIORITE, PROVENANCE, ServiceDemandes, UsagerTrouve, instantOuRien, texteOuRien } from './service-demandes';
import { LIBELLES_DES_DEMANDES } from './libelles-des-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';

/** Les listes du formulaire, lues une fois à l'ouverture. */
interface ListesDeReception {
  readonly services: readonly Choix[];
  readonly programmes: readonly Choix[];
  readonly provenances: readonly Choix[];
  readonly priorites: readonly Choix[];
  readonly equipes: readonly Equipe[];
  readonly territoires: readonly Territoire[];
}

/**
 * Réception d'une demande de services (critère 2.1, maquette E02), ouverte dans le flux de la page, entre l'en-tête
 * et les vues : jamais en fenêtre superposée.
 *
 * <p>Le registre d'abord (critère 3.1) : l'usager se cherche par son nom avant toute saisie; sans résultat, le lien
 * mène à la recherche détaillée et à l'inscription (E04), plutôt qu'à une fiche créée ici en double. Le territoire
 * se choisit dans la liste de l'établissement; laissé vide, le serveur reprend celui de l'usager.
 */
@Component({
  selector: 'ts-reception-de-demande',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, RouterLink],
  styles: [STYLES_DES_DEMANDES],
  template: `
    @if (listes(); as listes) {
      <section class="ts-carte" aria-labelledby="titre-reception">
        <div class="ts-carte__entete">
          <h2 id="titre-reception">{{ t('ecran.demandes.recevoir') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <form class="barre" role="search" [attr.aria-label]="t('ecran.demandes.chercher-l-usager')" (ngSubmit)="chercherLUsager()">
            <div class="champ">
              <label for="reception-nom">{{ t('ecran.demandes.nom-de-l-usager') }}</label>
              <input #nom id="reception-nom" class="ts-champ__controle" name="nom" autocomplete="off" [(ngModel)]="nomCherche" required />
            </div>
            <button type="submit" class="ts-bouton">{{ t('ecran.demandes.chercher-l-usager') }}</button>
          </form>
          <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
          @if (aucunUsager()) {
            <p class="aide" role="note">
              {{ t('ecran.demandes.aucun-usager') }}
              <a routerLink="/registre-usagers">{{ t('ecran.demandes.inscrire-au-registre') }}</a>
            </p>
          }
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
                  <option value=""></option>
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
                  <option value=""></option>
                  @for (valeur of listes.provenances; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-priorite">{{ t('ecran.demandes.priorite') }}</label>
                <select id="reception-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="saisie.priorite" required>
                  <option value=""></option>
                  @for (valeur of listes.priorites; track valeur.id) {
                    <option [value]="valeur.id">{{ valeur.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-equipe">{{ t('ecran.demandes.equipe') }}</label>
                <select id="reception-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe" required>
                  <option value=""></option>
                  @for (equipe of listes.equipes; track equipe.identifiant) {
                    <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="reception-territoire">{{ t('ecran.demandes.territoire') }}</label>
                <select id="reception-territoire" class="ts-champ__controle" name="territoire" [(ngModel)]="saisie.territoire">
                  <option value="">{{ t('ecran.demandes.territoire.usager') }}</option>
                  @for (territoire of listes.territoires; track territoire.code) {
                    <option [value]="territoire.code">{{ territoire.libelle }}</option>
                  }
                </select>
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
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermee.emit()">
                {{ t('ecran.demandes.annuler') }}
              </button>
            </div>
          </form>
        </div>
      </section>
    }
  `,
})
export class ReceptionDeDemande {
  protected readonly t = libellesDeLEcran(LIBELLES_DES_DEMANDES);
  private readonly service = inject(ServiceDemandes);
  private readonly injecteur = inject(Injector);

  /** La demande est reçue : le nom de l'usager, pour l'annoncer. */
  readonly recue = output<string>();
  /** Le formulaire se ferme sans rien enregistrer, ou ne peut s'ouvrir faute de ses listes. */
  readonly fermee = output();

  protected readonly listes = signal<ListesDeReception | null>(null);
  protected readonly usagersTrouves = signal<readonly UsagerTrouve[]>([]);
  protected readonly aucunUsager = signal(false);
  protected readonly annonce = signal('');
  private readonly champDuNom = viewChild<ElementRef<HTMLInputElement>>('nom');

  protected nomCherche = '';
  protected saisie = saisieVide();

  constructor() {
    void this.chargerLesListes();
  }

  protected async chercherLUsager(): Promise<void> {
    if (!this.nomCherche.trim()) {
      return;
    }
    try {
      const trouves = await this.service.rechercherDesUsagers(this.nomCherche);
      this.usagersTrouves.set(trouves);
      this.aucunUsager.set(trouves.length === 0);
      this.saisie.usager = trouves.length === 1 ? trouves[0].identifiant : '';
      this.annonce.set(this.t('ecran.demandes.usagers-trouves', { nombre: String(trouves.length) }));
    } catch {
      this.usagersTrouves.set([]);
    }
  }

  protected async recevoir(): Promise<void> {
    const s = this.saisie;
    try {
      const recue = await this.service.recevoir({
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
      this.recue.emit(recue.nomUsager);
    } catch {
      // Le refus du serveur — champ manquant, valeur désactivée, équipe hors de portée — est affiché par
      // l'intercepteur; la saisie reste.
    }
  }

  private async chargerLesListes(): Promise<void> {
    try {
      const [services, programmes, provenances, priorites, equipes, territoires] = await Promise.all([
        this.service.options(SERVICE_OFFERT),
        this.service.options(PROGRAMME),
        this.service.options(PROVENANCE),
        this.service.options(PRIORITE),
        this.service.equipes(),
        this.service.territoires(),
      ]);
      this.listes.set({
        services,
        programmes,
        provenances,
        priorites,
        equipes: equipes.filter((equipe) => equipe.active),
        territoires: territoires.filter((territoire) => territoire.actif),
      });
      afterNextRender(() => this.champDuNom()?.nativeElement.focus(), { injector: this.injecteur });
    } catch {
      // L'intercepteur a présenté la panne; le formulaire ne s'ouvre pas sur des listes vides.
      this.fermee.emit();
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

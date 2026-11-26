import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Notifications } from '../../noyau/notifications';
import {
  CATEGORIES,
  ETATS,
  FAITS,
  PRIORITES,
  RESPECTS,
  echeanceEnClair,
  libelleDeLaCategorie,
  libelleDeLaPriorite,
} from './libelles-billetterie';
import {
  CategorieDeDemande,
  DemandeDeSoutien,
  PrioriteDeSoutien,
  ServiceBilletterie,
} from './service-billetterie';
import { STYLES_BILLETTERIE } from './styles-billetterie';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DEMANDES_DE_SOUTIEN } from './libelles-demandes-de-soutien';
import { LIBELLES_LIBELLES_BILLETTERIE } from './libelles-libelles-billetterie';
import { AnnonceDuRefus } from '../../noyau/refus-du-serveur';

/**
 * Demandes de soutien de l'établissement (Devis 14.1, 14.2; ADR-0105) — consigner une demande, obtenir son numéro de
 * référence et la suivre jusqu'à sa fermeture : échéances, historique public, commentaire, réouverture, fermeture.
 */
@Component({
  selector: 'ts-demandes-de-soutien',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale, FormsModule],
  styles: STYLES_BILLETTERIE,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.demandes-de-soutien.demandes-de-soutien') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.demandes-de-soutien.demander-de-l-aide-au-soutien-de-la-plateforme') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-nouvelle">
      <div class="ts-carte__entete">
        <h2 id="titre-nouvelle">{{ t('ecran.demandes-de-soutien.ouvrir-une-demande') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="formulaire" novalidate (ngSubmit)="ouvrir()">
          <div class="champ">
            <label for="demande-categorie">{{ t('ecran.demandes-de-soutien.categorie') }}</label>
            <select id="demande-categorie" class="ts-champ__controle" name="categorie" [(ngModel)]="saisie.categorie">
              @for (categorie of categories; track categorie.code) {
                <option [value]="categorie.code">{{ categorie.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="demande-gravite">{{ t('ecran.demandes-de-soutien.gravite-percue') }}</label>
            <select
              id="demande-gravite"
              class="ts-champ__controle"
              name="gravite"
              aria-describedby="demande-gravite-aide"
              [(ngModel)]="saisie.graviteDeclaree"
            >
              @for (priorite of priorites; track priorite.code) {
                <option [value]="priorite.code">{{ priorite.libelle }}</option>
              }
            </select>
            <p class="aide" id="demande-gravite-aide">
              {{ t('ecran.demandes-de-soutien.le-soutien-attribue-la-priorite-qui-fait-foi') }}
            </p>
          </div>
          <div class="champ">
            <label for="demande-objet">{{ t('ecran.demandes-de-soutien.objet') }}</label>
            <input id="demande-objet" class="ts-champ__controle" name="objet" maxlength="200" [(ngModel)]="saisie.objet" />
          </div>
          <div class="champ">
            <label for="demande-description">{{ t('ecran.demandes-de-soutien.description-du-probleme') }}</label>
            <textarea
              id="demande-description"
              class="ts-champ__controle"
              name="description"
              rows="4"
              maxlength="4000"
              aria-describedby="demande-description-aide"
              [(ngModel)]="saisie.description"
            ></textarea>
            <p class="aide" id="demande-description-aide">
              {{ t('ecran.demandes-de-soutien.ce-que-vous-faisiez-ce-qui-s-est-produit') }}
            </p>
          </div>
          @if (erreur()) {
            <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
          }
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="envoi()">{{ t('ecran.demandes-de-soutien.envoyer-la-demande') }}</button>
          </div>
        </form>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-demandes">
      <div class="ts-carte__entete">
        <h2 id="titre-demandes">{{ t('ecran.demandes-de-soutien.mes-demandes') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste">
          @for (demande of demandes(); track demande.identifiant) {
            <li class="demande">
              <p class="demande__titre">
                <span class="numero">{{ demande.numero }}</span>
                {{ demande.objet }}
                <span class="ts-badge">{{ etats[demande.etat] }}</span>
                <span class="ts-badge">{{ t('ecran.demandes-de-soutien.priorite', { priorite: priorite(demande.priorite) }) }}</span>
              </p>
              <p class="demande__meta">
                {{ t('ecran.demandes-de-soutien.ouverte', { categorie: categorie(demande.categorie), ouvertA: (demande.ouvertA | date: 'medium'), demandeur: demande.demandeur }) }}
              </p>
              <p class="demande__meta">
                {{ t('ecran.demandes-de-soutien.prise-en-charge') }}
                <span class="ts-badge" [class]="respects[demande.priseEnCharge.respect].teinte">
                  {{ echeance(demande.priseEnCharge) }}
                </span>
                {{ t('ecran.demandes-de-soutien.resolution') }}
                <span class="ts-badge" [class]="respects[demande.resolution.respect].teinte">
                  {{ echeance(demande.resolution) }}
                </span>
              </p>
              <div class="actions">
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-expanded]="ouverte() === demande.identifiant"
                  [attr.aria-controls]="'suivi-' + demande.identifiant"
                  (click)="suivre(demande)"
                >
                  {{ t(ouverte() === demande.identifiant ? 'ecran.demandes-de-soutien.masquer-le-suivi' : 'ecran.demandes-de-soutien.suivre') }}
                  <span class="ts-lecteur-ecran">{{ demande.numero }}</span>
                </button>
              </div>
              @if (ouverte() === demande.identifiant) {
                <div class="formulaire" [id]="'suivi-' + demande.identifiant">
                  <p class="demande__texte">{{ demande.description }}</p>
                  <h3 class="ts-lecteur-ecran">{{ t('ecran.demandes-de-soutien.historique', { numero: demande.numero }) }}</h3>
                  <ul class="historique">
                    @for (fait of demande.faits; track fait.identifiant) {
                      <li>
                        <p class="fait__entete">
                          {{ faits[fait.nature] }}@if (fait.priorite) { ({{ fait.priorite }}) } — {{ fait.auteur }},
                          {{ fait.survenuA | date: 'medium' }}
                        </p>
                        @if (fait.texte) {
                          <p class="fait__texte">{{ fait.texte }}</p>
                        }
                      </li>
                    }
                  </ul>
                  @if (demande.etat !== 'FERME') {
                    <div class="champ">
                      <label [for]="'commentaire-' + demande.identifiant">{{ t('ecran.demandes-de-soutien.commentaire') }}</label>
                      <textarea
                        [id]="'commentaire-' + demande.identifiant"
                        class="ts-champ__controle"
                        name="commentaire"
                        rows="2"
                        maxlength="4000"
                        [(ngModel)]="commentaire"
                      ></textarea>
                    </div>
                    <div class="actions">
                      <button type="button" class="ts-bouton" (click)="commenter(demande)">{{ t('ecran.demandes-de-soutien.ajouter-le-commentaire') }}</button>
                    </div>
                  }
                  @if (demande.etat === 'RESOLU' || demande.etat === 'FERME') {
                    <div class="champ">
                      <label [for]="'motif-' + demande.identifiant">{{ t('ecran.demandes-de-soutien.motif-de-reouverture') }}</label>
                      <textarea
                        [id]="'motif-' + demande.identifiant"
                        class="ts-champ__controle"
                        name="motif"
                        rows="2"
                        maxlength="4000"
                        [(ngModel)]="motif"
                      ></textarea>
                    </div>
                    <div class="actions">
                      <button type="button" class="ts-bouton" (click)="rouvrir(demande)">{{ t('ecran.demandes-de-soutien.rouvrir-la-demande') }}</button>
                      @if (demande.etat === 'RESOLU') {
                        <button type="button" class="ts-bouton ts-bouton--principal" (click)="fermer(demande)">
                          {{ t('ecran.demandes-de-soutien.fermer-la-demande-le-probleme-est-regle') }}
                        </button>
                      }
                    </div>
                  }
                  @if (erreurDeSuivi()) {
                    <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeSuivi()">{{ erreurDeSuivi() }}</p>
                  }
                </div>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.demandes-de-soutien.aucune-demande-de-soutien') }}</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class DemandesDeSoutien {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DEMANDES_DE_SOUTIEN, ...LIBELLES_LIBELLES_BILLETTERIE });
  private readonly service = inject(ServiceBilletterie);
  private readonly notifications = inject(Notifications);

  protected readonly categories = CATEGORIES(this.t);
  protected readonly priorites = PRIORITES(this.t);
  protected readonly etats = ETATS(this.t);
  protected readonly faits = FAITS(this.t);
  protected readonly respects = RESPECTS(this.t);
  protected readonly echeance = (valeur: Parameters<typeof echeanceEnClair>[0]) => echeanceEnClair(valeur, this.t);
  protected readonly categorie = (valeur: Parameters<typeof libelleDeLaCategorie>[0]) => libelleDeLaCategorie(valeur, this.t);
  protected readonly priorite = (valeur: Parameters<typeof libelleDeLaPriorite>[0]) => libelleDeLaPriorite(valeur, this.t);

  protected readonly demandes = signal<readonly DemandeDeSoutien[]>([]);
  protected readonly ouverte = signal<string | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly erreurDeSuivi = signal<string | null>(null);
  protected readonly envoi = signal(false);
  protected readonly annonce = signal('');

  protected saisie: { categorie: CategorieDeDemande; graviteDeclaree: PrioriteDeSoutien; objet: string; description: string } =
    DemandesDeSoutien.vierge();
  protected commentaire = '';
  protected motif = '';

  constructor() {
    void this.charger();
  }

  private static vierge() {
    return { categorie: 'UTILISATION' as CategorieDeDemande, graviteDeclaree: 'P4' as PrioriteDeSoutien, objet: '', description: '' };
  }

  protected async ouvrir(): Promise<void> {
    const erreur = !this.saisie.objet.trim()
      ? this.t('ecran.demandes-de-soutien.indiquez-l-objet-de-la-demande')
      : !this.saisie.description.trim()
        ? this.t('ecran.demandes-de-soutien.decrivez-le-probleme')
        : null;
    this.erreur.set(erreur);
    if (erreur) {
      return;
    }
    this.envoi.set(true);
    try {
      const ouverte = await this.service.ouvrir({
        categorie: this.saisie.categorie,
        graviteDeclaree: this.saisie.graviteDeclaree,
        objet: this.saisie.objet.trim(),
        description: this.saisie.description.trim(),
      });
      this.saisie = DemandesDeSoutien.vierge();
      this.signaler(this.t('ecran.demandes-de-soutien.demande-ouverte-citez-ce-numero-pour-la-suivre', { numero: ouverte.numero }));
      await this.charger();
    } catch {
      // Refus du serveur : l'intercepteur le présente; la saisie reste.
    } finally {
      this.envoi.set(false);
    }
  }

  protected async suivre(demande: DemandeDeSoutien): Promise<void> {
    this.erreurDeSuivi.set(null);
    if (this.ouverte() === demande.identifiant) {
      this.ouverte.set(null);
      return;
    }
    this.commentaire = '';
    this.motif = '';
    try {
      this.remplacer(await this.service.demande(demande.identifiant));
      this.ouverte.set(demande.identifiant);
    } catch {
      await this.charger();
    }
  }

  protected async commenter(demande: DemandeDeSoutien): Promise<void> {
    if (!this.exiger(this.commentaire, this.t('ecran.demandes-de-soutien.ecrivez-le-commentaire'))) {
      return;
    }
    await this.agir(this.service.commenter(demande.identifiant, this.commentaire.trim()), this.t('ecran.demandes-de-soutien.commentaire-ajoute'));
    this.commentaire = '';
  }

  protected async rouvrir(demande: DemandeDeSoutien): Promise<void> {
    if (!this.exiger(this.motif, this.t('ecran.demandes-de-soutien.indiquez-pourquoi-la-demande-doit-etre'))) {
      return;
    }
    await this.agir(this.service.rouvrir(demande.identifiant, this.motif.trim()), this.t('ecran.demandes-de-soutien.demande-rouverte', { numero: demande.numero }));
    this.motif = '';
  }

  protected async fermer(demande: DemandeDeSoutien): Promise<void> {
    await this.agir(this.service.fermer(demande.identifiant), this.t('ecran.demandes-de-soutien.demande-fermee', { numero: demande.numero }));
  }

  private exiger(texte: string, message: string): boolean {
    this.erreurDeSuivi.set(texte.trim() ? null : message);
    return !!texte.trim();
  }

  private async agir(geste: Promise<DemandeDeSoutien>, message: string): Promise<void> {
    try {
      this.remplacer(await geste);
      this.signaler(message);
    } catch {
      // Refus du serveur (état changé entre-temps) : l'intercepteur le présente; la liste se met à jour.
      await this.charger();
    }
  }

  private remplacer(demande: DemandeDeSoutien): void {
    this.demandes.update((liste) => liste.map((existante) => (existante.identifiant === demande.identifiant ? demande : existante)));
  }

  private signaler(message: string): void {
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private async charger(): Promise<void> {
    try {
      this.demandes.set(await this.service.mesDemandes());
    } catch {
      this.demandes.set([]);
    }
  }
}

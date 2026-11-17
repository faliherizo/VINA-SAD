import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';

import { Dialogue } from '../../partage/dialogue';
import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { SelecteurUsager } from '../../partage/selecteur-usager';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { ETATS_TACHE, EtatTache, ServiceTaches, VueTache } from './service-taches';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';

/**
 * File des tâches de suivi — section 8 de l'avis (lot G).
 *
 * <p>Deux partis pris de conception :
 *
 * <ul>
 *   <li>l'écran <strong>ouvre par défaut sur ce qui reste à faire</strong>, pas sur l'historique
 *       complet. Une file qui commence par les tâches closes se lit comme une archive, et cesse
 *       d'être consultée ;</li>
 *   <li>le <strong>retard est signalé sur la ligne</strong>, non déduit d'une date à comparer
 *       mentalement. C'est la seule information qui doit sauter aux yeux dans une liste longue.</li>
 * </ul>
 */
@Component({
  selector: 'ts-taches',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SelecteurUsager, TuileIndicateur, ChargeurProgressif, DatePipe, RouterLink, Dialogue],
  template: `
    <section class="entete">
      <div>
        <h1>Tâches de suivi</h1>
        <p class="sous-titre">
          Ce qui reste à faire pour la cohorte, du plus urgent au moins pressant.
        </p>
      </div>

      @if (service.compteurs(); as compteurs) {
        <div class="indicateurs">
          <ts-tuile-indicateur intitule="Ouvertes" [valeur]="compteurs.ouvertes" />
          <ts-tuile-indicateur
            intitule="En retard"
            [valeur]="compteurs.enRetard"
            precision="échéance dépassée"
            [saillante]="compteurs.enRetard > 0"
          />
          <ts-tuile-indicateur
            intitule="Achevées"
            [valeur]="compteurs.faitesTrenteJours"
            precision="30 derniers jours"
          />
        </div>
      }
    </section>

    <section class="barre-outils" aria-label="Filtres des tâches">
      <div class="groupe" role="group" aria-label="Filtrer par état">
        @for (option of etats; track option.libelle) {
          <button
            type="button"
            class="ts-bouton ts-bouton--compact"
            [attr.aria-pressed]="service.etat() === option.code"
            (click)="service.filtrerParEtat(option.code)"
          >
            {{ option.libelle }}
          </button>
        }
      </div>

      <button
        type="button"
        class="ts-bouton ts-bouton--compact"
        [attr.aria-pressed]="service.enRetardSeulement()"
        (click)="service.basculerLeRetard()"
      >
        En retard seulement
      </button>

      <button
        type="button"
        class="ts-bouton ts-bouton--principal"
        [attr.aria-expanded]="formulaireOuvert()"
        aria-controls="formulaire-tache"
        (click)="basculerLeFormulaire()"
      >
        Ouvrir une tâche
      </button>
    </section>

    @if (formulaireOuvert()) {
      <section id="formulaire-tache" class="ts-carte formulaire" aria-label="Ouverture d'une tâche">
        <h2>Nouvelle tâche</h2>
        <div class="formulaire__champs">
          <!-- Recherche, et non saisie d'un identifiant : demander de taper trente-six caractères
               garantissait une demande invalide, que le serveur ne pouvait même pas lire — « 400 »
               sans explication, et la tâche jamais ouverte. -->
          <ts-selecteur-usager [(usager)]="usagerChoisi" />
          <p class="formulaire__note">
            La tâche revient à l'équipe responsable de l'épisode de cet usager.
          </p>

          <label class="ts-champ">
            <span class="ts-champ__intitule">Ce qu'il y a à faire</span>
            <input #libelle type="text" class="ts-champ__controle" autocomplete="off" required />
          </label>

          <label class="ts-champ">
            <span class="ts-champ__intitule">Échéance</span>
            <input #echeance type="date" class="ts-champ__controle" required />
          </label>
        </div>

        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="basculerLeFormulaire()">Annuler</button>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            [disabled]="usagerChoisi().length === 0"
            (click)="ouvrir(libelle, echeance)"
          >
            Ouvrir la tâche
          </button>
        </div>
      </section>
    }

    <section aria-label="File des tâches">
      @if (service.enChargement() && service.elements().length === 0) {
        @for (rang of squelettes; track rang) {
          <div class="ts-squelette squelette-ligne"></div>
        }
      } @else if (service.elements().length === 0) {
        <div class="ts-carte ts-etat-vide">
          <strong>Aucune tâche</strong>
          <span>Rien ne correspond aux critères appliqués.</span>
        </div>
      } @else {
        <div class="ts-carte">
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                Tâches de suivi,
                {{
                  service.nombreCharges()
                }}
                lignes chargées sur
                {{
                  service.total()
                }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">Tâche</th>
                  <th scope="col">Personne concernée</th>
                  <th scope="col">Échéance</th>
                  <th scope="col">Porteur</th>
                  <th scope="col">Origine</th>
                  <th scope="col">État</th>
                  <th scope="col">
                    <span class="ts-lecteur-ecran">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                @for (tache of service.elements(); track tache.identifiant) {
                  <tr [class.en-retard]="tache.enRetard">
                    <td>
                      {{ tache.libelle }}
                      @if (tache.motifDeCloture) {
                        <span class="motif">Motif : {{ tache.motifDeCloture }}</span>
                      }
                    </td>
                    <td>
                      <!--
                        Qui, et où intervenir.
                        La file disait quoi faire et pour quand, jamais pour qui : il fallait ouvrir
                        chaque tâche pour savoir laquelle pressait. Le lien conduit là où le geste
                        se pose — le dossier de télésuivi, sauf pour une tâche née d'une lecture,
                        qui appelle l'aide à l'interprétation.
                        Il n'est offert qu'à qui peut l'ouvrir : un agent d'inscription ou un
                        magasinier voit la file, non les dossiers, et un lien refusé se lirait comme
                        une panne.
                      -->
                      @if (peutOuvrirLeDossier()) {
                        <a [routerLink]="destination(tache)" [fragment]="ancre(tache)">
                          {{ tache.nomUsager }}
                        </a>
                      } @else {
                        {{ tache.nomUsager }}
                      }
                    </td>
                    <td>
                      {{ tache.echeance | date: 'mediumDate' }}
                      @if (tache.enRetard) {
                        <span class="ts-badge ts-badge--urgente">En retard</span>
                      }
                    </td>
                    <td class="ts-chiffres identifiant">
                      {{ tache.assigneA ?? (tache.equipeAssignee ? 'Équipe' : '—') }}
                    </td>
                    <td>{{ tache.libelleOrigine }}</td>
                    <td>
                      <span class="ts-badge" [class]="classeEtat(tache.etat)">
                        {{ tache.libelleEtat }}
                      </span>
                    </td>
                    <td class="actions">
                      @if (tache.etat === 'A_FAIRE') {
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="service.demarrer(tache.identifiant)"
                        >
                          Démarrer<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span>
                        </button>
                      }
                      @if (tache.etat === 'A_FAIRE' || tache.etat === 'EN_COURS') {
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="service.terminer(tache.identifiant)"
                        >
                          Achever<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span>
                        </button>
                        <!--
                          La réassignation manquait, et son absence se contournait mal : une tâche
                          confiée à quelqu'un d'absent restait à son nom, ou se fermait pour être
                          rouverte au nom d'un autre — ce qui efface du même coup son historique et
                          son échéance d'origine.
                        -->
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="basculerLaReassignation(tache.identifiant)"
                        >
                          Réassigner…<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span>
                        </button>
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--compact"
                          (click)="annuler(tache)"
                        >
                          Annuler<span class="ts-lecteur-ecran"> — {{ tache.libelle }}</span>
                        </button>
                      } @else {
                        <span class="aucune-action">—</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>

            <!--
      Réassigner quittait le tableau en y insérant une ligne : la file se décalait sous les yeux
      de la personne au moment même où elle désignait quelqu'un.
    -->
            <ts-dialogue
              titre="Réassigner la tâche"
              [ouvert]="reassignationOuverte() !== null"
              (ferme)="fermerLaReassignation()"
            >
              @if (tacheAReassigner(); as tache) {
                <p class="dialogue__contexte">{{ tache.libelle }} — {{ tache.nomUsager }}</p>
                <form class="reassignation__forme" (submit)="reassigner($event, tache.identifiant)">
                  <label class="ts-champ">
                    <span class="ts-champ__intitule" for="qui-reassignation">Confier à</span>
                    <input
                      id="qui-reassignation"
                      class="ts-champ__controle"
                      name="assigneA"
                      required
                      placeholder="Identifiant de la personne"
                      [value]="destinataire()"
                      (input)="changerLeDestinataire($event)"
                    />
                  </label>
                  <button
                    type="submit"
                    class="ts-bouton ts-bouton--principal"
                    [disabled]="destinataire().trim().length === 0"
                  >
                    Réassigner
                  </button>
                </form>
              }
            </ts-dialogue>
          </div>

          <ts-chargeur-progressif
            [charges]="service.nombreCharges()"
            [total]="service.total()"
            libelle="tâches"
            [resteACharger]="service.resteACharger()"
            [enChargement]="service.enChargement()"
            (chargerLaSuite)="service.chargerLaSuite()"
          />
        </div>
      }
    </section>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    /* Chaque section doit pouvoir descendre sous la largeur de son contenu. Un enfant de conteneur
       flexible a « min-width: auto » par défaut : la section s'élargissait donc jusqu'à la table,
       et le cadre défilant intérieur ne servait à rien puisqu'il n'avait rien à contenir. */
    :host > * {
      min-width: 0;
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

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .barre-outils {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    .groupe {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .barre-outils .ts-bouton--principal {
      margin-left: auto;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      padding: var(--ts-espace-5);
    }

    .formulaire h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .formulaire__note {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .formulaire__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-4);
    }

    .formulaire__actions {
      display: flex;
      justify-content: flex-end;
      gap: var(--ts-espace-3);
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5);
      min-width: 0;
    }

    /* Le tableau défile dans son propre cadre : la page ne défile jamais latéralement.

       « contain: paint » est indispensable, et non décoratif : avec « overflow-x: auto » seul, le
       débordement du tableau remontait jusqu'à la racine du document, qui se mettait à défiler
       horizontalement — 458 px de dérive sur un téléphone, alors que le cadre, lui, était bien
       dimensionné. Déclarer que la peinture est confinée à la boîte supprime cette propagation
       sans rien retirer au défilement intérieur. */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th,
    td {
      padding: var(--ts-espace-3);
      text-align: left;
      border-bottom: 1px solid var(--ts-bordure);
      vertical-align: top;
    }

    tr.en-retard td:first-child {
      border-left: 3px solid var(--ts-urgente);
      padding-left: calc(var(--ts-espace-3) - 3px);
    }

    .motif,
    /*
     * Pas de « display: block » ici : la règle porte sur une cellule de tableau.
     *
     * Le lui appliquer la sort de la disposition tabulaire — elle cesse d'appartenir à sa rangée et
     * se dessine en boîte autonome, avec sa propre largeur et son propre filet. C'est ce trait
     * court sous « Équipe », qui n'appartenait à aucune bordure de rangée.
     */
    .identifiant {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .reassignation__forme {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3) 0;
    }

    .reassignation__forme .ts-champ {
      flex: 1 1 18rem;
      min-width: 0;
    }

    .aucune-action {
      color: var(--ts-texte-attenue);
    }

    .squelette-ligne {
      height: 3rem;
      margin-bottom: var(--ts-espace-2);
    }
  `,
})
export class Taches implements OnInit {
  protected readonly service = inject(ServiceTaches);
  private readonly contexte = inject(ContexteUtilisateur);

  /**
   * Le dossier n'est offert qu'à qui peut l'ouvrir.
   *
   * <p>La file est ouverte à l'inscription et au magasin, qui y suivent leurs propres tâches ; les
   * dossiers, non. Leur proposer le lien produirait le défaut que la plateforme s'interdit :
   * offrir ce que le serveur refusera.
   */
  protected peutOuvrirLeDossier(): boolean {
    return this.contexte.possedeUnDes('ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE');
  }

  /** Là où le geste se pose, selon ce qui a fait naître la tâche. */
  protected destination(tache: VueTache): readonly string[] {
    return tache.origine === 'INTERPRETATION'
      ? ['/usagers', tache.usager, 'sante']
      : ['/usagers', tache.usager];
  }

  /** Une tâche retenue d'une lecture ouvre le dossier à l'endroit de cette lecture. */
  protected ancre(tache: VueTache): string | undefined {
    return tache.origine === 'INTERPRETATION' ? 'interpretation' : undefined;
  }
  protected readonly etats = ETATS_TACHE;
  protected readonly squelettes = [0, 1, 2, 3, 4];

  private readonly formulaire = signal(false);
  protected readonly formulaireOuvert = this.formulaire.asReadonly();

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  protected basculerLeFormulaire(): void {
    this.formulaire.update((ouvert) => !ouvert);
  }

  /** Usager retenu dans le sélecteur ; vide tant qu'aucun n'est choisi. */
  protected readonly usagerChoisi = signal('');

  protected async ouvrir(libelle: HTMLInputElement, echeance: HTMLInputElement): Promise<void> {
    const usager = this.usagerChoisi();
    if (!usager || !libelle.value.trim() || !echeance.value) {
      return;
    }

    // Le champ de date rend une date seule ; l'échéance est portée à la fin de la journée, sans
    // quoi une tâche créée pour aujourd'hui serait en retard dès sa création.
    const echeanceInstant = new Date(`${echeance.value}T23:59:00`).toISOString();

    if (await this.service.ouvrir(usager, libelle.value.trim(), echeanceInstant)) {
      this.usagerChoisi.set('');
      libelle.value = '';
      echeance.value = '';
      this.formulaire.set(false);
    }
  }
  private readonly reassignationEnCours = signal<string | null>(null);

  /**
   * Ce que vise le dialogue, relu dans la liste plutôt que recopié à l'ouverture.
   *
   * <p>La liste se rafraîchit ; un instantané pris à l'ouverture montrerait un état périmé. Si
   * la tâche en disparaît — quelqu'un d'autre s'en est chargé — le dialogue se vide plutôt que de
   * proposer une action devenue sans objet.
   */
  protected readonly tacheAReassigner = computed(
    () =>
      this.service
        .elements()
        .find((element) => element.identifiant === this.reassignationEnCours()) ?? null,
  );

  protected fermerLaReassignation(): void {
    this.reassignationEnCours.set(null);
  }
  protected readonly reassignationOuverte = this.reassignationEnCours.asReadonly();
  private readonly destinataireSaisi = signal('');
  protected readonly destinataire = this.destinataireSaisi.asReadonly();

  protected basculerLaReassignation(identifiant: string): void {
    this.reassignationEnCours.update((courant) => (courant === identifiant ? null : identifiant));
    this.destinataireSaisi.set('');
  }

  protected changerLeDestinataire(evenement: Event): void {
    this.destinataireSaisi.set((evenement.target as HTMLInputElement).value);
  }

  protected async reassigner(evenement: Event, identifiant: string): Promise<void> {
    evenement.preventDefault();
    if (await this.service.reassigner(identifiant, this.destinataireSaisi().trim())) {
      this.reassignationEnCours.set(null);
      this.destinataireSaisi.set('');
    }
  }

  protected async annuler(tache: VueTache): Promise<void> {
    const motif = window.prompt(
      `Pourquoi cette tâche est-elle écartée ?\n« ${tache.libelle} »`,
      '',
    );
    if (motif && motif.trim()) {
      await this.service.annuler(tache.identifiant, motif.trim());
    }
  }

  protected classeEtat(etat: EtatTache): string {
    return {
      A_FAIRE: 'ts-badge--vigilance',
      EN_COURS: 'ts-badge--information',
      FAITE: 'ts-badge--succes',
      ANNULEE: 'ts-badge--neutre',
    }[etat];
  }
}

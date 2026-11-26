import { DateRegionale } from '../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { ChargeurProgressif } from './chargeur-progressif';
import { Dialogue } from './dialogue';
import { PanneauDeSignature } from './panneau-de-signature';
import { RedactionDeNote } from './redaction-de-note';
import { ServiceDossierClinique, VueNote, VueTypePermis } from './service-dossier-clinique';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SUIVI_CLINIQUE } from './libelles-suivi-clinique';

/**
 * Interventions documentées et contenu éducatif d'un usager — section 8 de l'avis (lot G).
 *
 * <p>Le même composant sert le dossier professionnel et l'espace de l'usager, dans deux modes :
 * l'intervenant consigne et remet, l'usager lit ce qu'on lui a remis.
 *
 * <p>Une note ne se modifie pas et ne s'efface pas. L'écran n'offre donc ni « Modifier » ni
 * « Supprimer » — seulement « Rectifier », qui ajoute une note désignant la précédente. Offrir un
 * bouton que le serveur refuserait apprend à ignorer les messages d'erreur.
 */
@Component({
  selector: 'ts-suivi-clinique',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [ServiceDossierClinique],
  imports: [ChargeurProgressif, DateRegionale, Dialogue, PanneauDeSignature, RedactionDeNote],
  template: `
    @if (vueProfessionnelle()) {
      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.suivi-clinique.interventions-realisees')">
        <header class="bloc__entete">
          <h2>{{ t('ecran.suivi-clinique.interventions') }}</h2>
          <span class="ts-etiquette">
            {{ t('ecran.suivi-clinique.note-s-min-consignees', { total: service.total(), minutesCumulees: service.minutesCumulees() }) }}
          </span>
        </header>

        <p class="precision">
          {{ t('ecran.suivi-clinique.ce-qui-se-passe-entre-les-alertes-appels') }}
        </p>

        @if (!peutConsigner()) {
          <!-- Consigner un acte clinique est le fait d'un intervenant : un pilote lit les notes
               pour mesurer la charge de son service, il ne soigne pas. Lui offrir le formulaire le
               faisait rédiger, puis lire « Accès refusé » à l'enregistrement. -->
          <p class="precision" role="note">
            {{ t('ecran.suivi-clinique.votre-habilitation-vous-permet-de-lire-ces') }}
          </p>
        } @else {
        <!-- Devis 4.5, 4.9 (ADR-0057) : la note se rédige dans un brouillon enregistré au serveur, repris
             plus tard, amorcé au besoin par un gabarit ciblé, puis inscrite par un geste explicite. -->
        <ts-redaction-de-note
          [usager]="identifiantUsager()"
          [typesPermis]="typesPermis()"
          (inscrite)="service.rechargerLesNotes()"
        />
        }

        @if (service.enChargement() && service.notes().length === 0) {
          <div class="ts-squelette squelette-fil"></div>
        } @else if (service.notes().length === 0) {
          <p class="vide">{{ t('ecran.suivi-clinique.aucune-intervention-consignee-pour-cet-usager') }}</p>
        } @else {
          <ul class="notes">
            @for (note of service.notes(); track note.identifiant) {
              <li class="note" [class.note--rectification]="note.noteRectifiee">
                <div class="note__entete">
                  <strong>{{ note.libelleType }}</strong>
                  <span class="note__meta">
                    {{ t('ecran.suivi-clinique.min', { realiseeA: (note.realiseeA | date: 'medium'), dureeMinutes: note.dureeMinutes, auteur: note.auteur }) }}@if (note.service) {
                      · {{ note.service.libelle }}
                    }
                  </span>
                </div>
                <p class="note__resume">{{ note.resume }}</p>
                @if (note.tardive) {
                  <!-- Devis 4.6 : dite en mots, non par une couleur seule. -->
                  <p class="note__mention note__tardive">
                    <span class="ts-etiquette">{{ t('ecran.suivi-clinique.note-tardive') }}</span>
                    {{ t('ecran.suivi-clinique.consignee-le-soit-apres-l-intervention', { consigneeA: (note.consigneeA | date: 'medium'), delai: delai(note) }) }}
                  </p>
                }
                @if (note.noteRectifiee) {
                  <p class="note__mention">{{ t('ecran.suivi-clinique.rectifie-une-note-anterieure-qui-demeure') }}</p>
                  <!-- Une rectification antérieure à l'exigence du motif n'en a pas : l'écran le
                       dit, plutôt que de laisser croire à un oubli ou d'inventer une raison. -->
                  <p class="note__mention">
                    @if (note.motifRectification) {
                      {{ t('ecran.suivi-clinique.motif', { motifRectification: note.motifRectification }) }}
                    } @else {
                      {{ t('ecran.suivi-clinique.motif-non-consigne-anterieur') }}
                    }
                  </p>
                }
                @if (note.addenda.length > 0) {
                  <!-- Devis 4.6 : l'addenda se lit sous la note, qu'il complète sans la masquer. -->
                  <ul class="addenda" [attr.aria-label]="t('ecran.suivi-clinique.addenda-de-la-note')">
                    @for (complement of note.addenda; track complement.identifiant) {
                      <li>
                        <span class="addenda__meta">
                          {{ t('ecran.suivi-clinique.addenda', { consigneA: (complement.consigneA | date: 'medium'), auteur: complement.auteur }) }}
                        </span>
                        <span class="addenda__texte">{{ complement.texte }}</span>
                        <button
                          type="button"
                          class="ts-bouton ts-bouton--discret"
                          [attr.aria-expanded]="signatureOuverte() === idAddenda(note, complement)"
                          [attr.aria-label]="t('ecran.suivi-clinique.signature-de-l-addenda', { consigneA: (complement.consigneA | date: 'medium') })"
                          (click)="basculerLaSignature(idAddenda(note, complement))"
                        >
                          {{ t('ecran.suivi-clinique.signature') }}
                        </button>
                        @if (signatureOuverte() === idAddenda(note, complement)) {
                          <ts-panneau-de-signature [usager]="identifiantUsager()" type="addenda-de-note"
                                                   [document]="idAddenda(note, complement)" />
                        }
                      </li>
                    }
                  </ul>
                }
                <!-- Critère 4.8 (ADR-0041) : la note se signe, se cosigne et s'approuve selon la règle de l'établissement. -->
                <button
                  type="button"
                  class="ts-bouton ts-bouton--discret"
                  [attr.aria-expanded]="signatureOuverte() === note.identifiant"
                  [attr.aria-label]="t('ecran.suivi-clinique.signature-de-la-note', { consigneeA: (note.consigneeA | date: 'medium') })"
                  (click)="basculerLaSignature(note.identifiant)"
                >
                  {{ t('ecran.suivi-clinique.signature') }}
                </button>
                @if (signatureOuverte() === note.identifiant) {
                  <ts-panneau-de-signature [usager]="identifiantUsager()" type="note-d-intervention"
                                           [document]="note.identifiant" />
                }
                @if (peutConsigner()) {
                  <!-- Rectifier ajoute une note qui désigne la précédente; un addenda la complète
                       sans la corriger. Deux actes cliniques de plus, soumis à la même habilitation
                       que la consignation. -->
                  <div class="note__actions">
                    <button
                      type="button"
                      class="ts-bouton ts-bouton--compact"
                      aria-haspopup="dialog"
                      (click)="ouvrirLaRectification(note)"
                    >
                      {{ t('ecran.suivi-clinique.rectifier') }}<span class="ts-lecteur-ecran"> {{ t('ecran.suivi-clinique.cette-note') }}</span>
                    </button>
                    <button
                      type="button"
                      class="ts-bouton ts-bouton--compact"
                      aria-haspopup="dialog"
                      (click)="ouvrirLAddenda(note)"
                    >
                      {{ t('ecran.suivi-clinique.ajouter-un-addenda') }}<span class="ts-lecteur-ecran"> {{ t('ecran.suivi-clinique.a-cette-note') }}</span>
                    </button>
                  </div>
                }
              </li>
            }
          </ul>

          <!--
            Devis 4.6, 4.7 : une rectification dit pourquoi elle corrige. Un dialogue plutôt que
            l'invite du navigateur, qui ne portait qu'un champ : il en faut deux, nommés, et
            l'invite native échappe aux contrôles d'accessibilité de l'écran.
          -->
          <ts-dialogue
            [titre]="t('ecran.suivi-clinique.rectifier-la-note')"
            [ouvert]="noteARectifier() !== null"
            (ferme)="fermerLaRectification()"
          >
            @if (noteARectifier(); as note) {
              <p class="rectification__originale">
                {{ t('ecran.suivi-clinique.note-d-origine-qui-demeure-lisible', { resume: note.resume }) }}
              </p>
              <form class="rectification" (submit)="rectifier($event, note)">
                <label class="ts-champ">
                  <span class="ts-champ__intitule">{{ t('ecran.suivi-clinique.texte-rectifie') }}</span>
                  <textarea
                    id="texte-rectifie"
                    class="ts-champ__controle"
                    name="resume"
                    rows="3"
                    maxlength="4000"
                    required
                    [value]="texteRectifie()"
                    (input)="changerLeTexte($event)"
                  ></textarea>
                </label>
                <label class="ts-champ">
                  <span class="ts-champ__intitule">
                    {{ t(note.motifDeCorrectionExige ? 'ecran.suivi-clinique.motif-de-la-rectification-obligatoire' : 'ecran.suivi-clinique.motif-de-la-rectification-facultatif') }}
                  </span>
                  <textarea
                    id="motif-rectification"
                    class="ts-champ__controle"
                    name="motif"
                    rows="2"
                    maxlength="512"
                    [required]="note.motifDeCorrectionExige"
                    aria-describedby="aide-motif-rectification"
                    [value]="motifRectification()"
                    (input)="changerLeMotif($event)"
                  ></textarea>
                </label>
                <p id="aide-motif-rectification" class="precision">
                  {{ t('ecran.suivi-clinique.le-motif-est-consigne-avec-la-note') }}
                </p>
                <button
                  type="submit"
                  class="ts-bouton ts-bouton--principal"
                  [disabled]="!rectificationPrete(note)"
                >
                  {{ t('ecran.suivi-clinique.rectifier') }}
                </button>
              </form>
            }
          </ts-dialogue>

          <!-- Devis 4.6 : un addenda complète la note sans la rectifier; elle reste telle quelle. -->
          <ts-dialogue
            [titre]="t('ecran.suivi-clinique.ajouter-un-addenda')"
            [ouvert]="noteACompleter() !== null"
            (ferme)="fermerLAddenda()"
          >
            @if (noteACompleter(); as note) {
              <p class="rectification__originale">
                {{ t('ecran.suivi-clinique.note-completee-qui-reste-inchangee', { resume: note.resume }) }}
              </p>
              <form class="rectification" (submit)="completer($event, note)">
                <label class="ts-champ">
                  <span class="ts-champ__intitule">{{ t('ecran.suivi-clinique.texte-de-l-addenda') }}</span>
                  <textarea
                    id="texte-addenda"
                    class="ts-champ__controle"
                    name="texte"
                    rows="3"
                    maxlength="4000"
                    required
                    aria-describedby="aide-addenda"
                    [value]="texteAddenda()"
                    (input)="changerLAddenda($event)"
                  ></textarea>
                </label>
                <p id="aide-addenda" class="precision">
                  {{ t('ecran.suivi-clinique.l-addenda-s-affiche-sous-la-note') }}
                </p>
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!addendaPret()">
                  {{ t('ecran.suivi-clinique.ajouter-l-addenda') }}
                </button>
              </form>
            }
          </ts-dialogue>

          <ts-chargeur-progressif
            [charges]="service.nombreCharges()"
            [total]="service.total()"
            libelle="notes"
            [resteACharger]="service.resteACharger()"
            [enChargement]="service.enChargement()"
            (chargerLaSuite)="service.chargerLaSuite()"
          />
        }
      </section>
    }

    <!-- FONC-T06 : sans le module du contenu éducatif, la section est absente, non vide. -->
    @if (educationOfferte()) {
      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.suivi-clinique.contenu-educatif')">
        <header class="bloc__entete">
          <h2>{{ t(vueProfessionnelle() ? 'ecran.suivi-clinique.contenu-educatif-remis' : 'ecran.suivi-clinique.vos-fiches') }}</h2>
          @if (service.fichesNonLues() > 0) {
            <span class="ts-badge ts-badge--information">
              {{ t('ecran.suivi-clinique.non-lue', { fichesNonLues: service.fichesNonLues() }) }}
            </span>
          }
        </header>

        @if (vueProfessionnelle() && service.bibliotheque().length > 0) {
          <div class="saisie">
            <label class="ts-champ large">
              <span class="ts-champ__intitule">{{ t('ecran.suivi-clinique.fiche-a-remettre') }}</span>
              <select #fiche class="ts-champ__controle">
                @for (option of service.bibliotheque(); track option.code) {
                  <option [value]="option.code">{{ option.titre }}</option>
                }
              </select>
            </label>
            <button type="button" class="ts-bouton" (click)="remettre(fiche)">{{ t('ecran.suivi-clinique.remettre') }}</button>
          </div>
        }

        @if (service.remises().length === 0) {
          <p class="vide">
            {{ t(vueProfessionnelle() ? 'ecran.suivi-clinique.aucune-fiche-remise-a-cet-usager' : 'ecran.suivi-clinique.aucune-fiche-ne-vous-a-ete-remise') }}
          </p>
        } @else {
          <ul class="fiches">
            @for (remise of service.remises(); track remise.identifiant) {
              <li class="fiche" [class.fiche--non-lue]="!remise.lueA">
                <div>
                  <strong>{{ remise.titre }}</strong>
                  @if (remise.resume) {
                    <span class="fiche__resume">{{ remise.resume }}</span>
                  }
                  <span class="fiche__meta">
                    {{ t('ecran.suivi-clinique.version-remise', { numeroVersion: remise.numeroVersion, remiseA: (remise.remiseA | date: 'mediumDate') }) }}
                    @if (remise.lueA) {
                      {{ t('ecran.suivi-clinique.lue', { lueA: (remise.lueA | date: 'mediumDate') }) }}
                    }
                  </span>
                  <!--
                    Le texte est repliable, non masqué : la liste reste lisible quand un usager a
                    reçu dix fiches, et il n'y a pas d'écran supplémentaire à atteindre pour lire
                    celle qu'on vient de lui remettre.
                  -->
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--efface fiche__bascule"
                    [attr.aria-expanded]="ouverte() === remise.identifiant"
                    (click)="basculer(remise.identifiant)"
                  >
                    {{ t(ouverte() === remise.identifiant ? 'ecran.suivi-clinique.replier' : 'ecran.suivi-clinique.lire-la-fiche') }}
                    <span class="ts-lecteur-ecran"> {{ remise.titre }}</span>
                  </button>
                  @if (ouverte() === remise.identifiant) {
                    <p class="fiche__contenu">{{ remise.contenu }}</p>
                  }
                </div>
                @if (!remise.lueA && !vueProfessionnelle()) {
                  <button
                    type="button"
                    class="ts-bouton"
                    (click)="service.marquerLue(remise.identifiant)"
                  >
                    {{ t('ecran.suivi-clinique.j-ai-lu') }}<span class="ts-lecteur-ecran"> {{ t('ecran.suivi-clinique.la-fiche', { remise: remise.titre }) }}</span>
                  </button>
                }
              </li>
            }
          </ul>
        }
      </section>
    }
  `,
  styles: `
    :host {
      display: contents;
    }

    .bloc {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .bloc__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .bloc__entete h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .precision,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      max-width: 68ch;
    }

    .saisie {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(9rem, 100%), 1fr));
      align-items: end;
      gap: var(--ts-espace-3);
    }

    .saisie .large {
      grid-column: span 2;
    }

    .saisie .court {
      max-width: 8rem;
    }

    .notes,
    .fiches {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .note,
    .fiche {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .fiche {
      flex-direction: row;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .fiche--non-lue {
      border-left: 3px solid var(--ts-information);
    }

    .note--rectification {
      border-left: 3px solid var(--ts-vigilance);
    }

    .note__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      justify-content: space-between;
      gap: var(--ts-espace-2);
    }

    .note__resume {
      margin: 0;
    }

    .note__meta,
    .note__mention,
    .fiche__meta,
    .fiche__contenu {
      margin: var(--ts-espace-2) 0 0;
      white-space: pre-line;
      max-width: 68ch;
    }

    .fiche__bascule {
      align-self: flex-start;
      margin-top: var(--ts-espace-2);
    }

    .fiche__resume {
      display: block;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
    }

    .note button {
      align-self: flex-start;
    }

    .note__actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .note__tardive .ts-etiquette {
      margin-inline-end: var(--ts-espace-2);
    }

    .addenda {
      list-style: none;
      margin: 0;
      padding: 0 0 0 var(--ts-espace-3);
      border-left: 2px solid var(--ts-bordure);
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .addenda li {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      overflow-wrap: anywhere;
    }

    .addenda__meta {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .addenda__texte {
      white-space: pre-line;
      max-width: 68ch;
    }

    .rectification {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3) 0;
    }

    .rectification button {
      align-self: flex-start;
    }

    .rectification__originale {
      margin: 0;
      overflow-wrap: anywhere;
      max-width: 68ch;
    }

    .squelette-fil {
      height: 6rem;
    }
  `,
})
export class SuiviClinique {
  protected readonly t = libellesDeLEcran(LIBELLES_SUIVI_CLINIQUE);
  /** Usager dont on documente le suivi. */
  readonly identifiantUsager = input.required<string>();

  /**
   * Vrai côté intervenant : les notes d'intervention et la bibliothèque de fiches sont alors
   * affichées, et la consignation offerte.
   *
   * <p>Ce drapeau gouverne aussi ce qui est <strong>demandé au serveur</strong>. Il ne le faisait
   * pas : l'espace de l'usager réclamait les notes d'intervention et leurs types, que le serveur
   * refuse — deux « Accès refusé » à chaque ouverture, pour des données que l'écran ne montrait
   * même pas. Une requête qu'on sait refusée ne doit pas partir : elle apprend à l'usager que
   * l'application se plaint sans raison, et le jour où le refus est réel il ne le lira pas.
   */
  readonly vueProfessionnelle = input(false);

  protected readonly service = inject(ServiceDossierClinique);

  private readonly contexte = inject(ContexteUtilisateur);

  /**
   * Cette personne peut-elle consigner une intervention ?
   *
   * <p>La liste reproduit celle qu'applique le cas d'utilisation, et c'est lui qui décide : ce
   * calcul n'autorise rien, il évite d'offrir une action que l'enregistrement refuserait. Un pilote
   * clinique lit les notes pour mesurer la charge de son service ; documenter un acte de soin est
   * le fait de celui qui l'a posé.
   */
  protected readonly peutConsigner = computed(() =>
    // Même permission que DocumenterUneIntervention (DYN-09).
    this.contexte.possedeLaPermission('dossier-sante.dossier.consigner', 'ROLE_TS_INTERVENANT'),
  );

  /** Fiche dont le texte est déplié ; une seule à la fois, pour que la liste reste parcourable. */
  private readonly ficheOuverte = signal<string | null>(null);

  protected readonly ouverte = this.ficheOuverte.asReadonly();

  protected basculer(identifiant: string): void {
    this.ficheOuverte.update((courante) => (courante === identifiant ? null : identifiant));
  }

  private readonly modules = inject(ModulesOfferts);

  /** Le contenu éducatif est un module à part (FONC-T06) : offert, inconnu, ou en attente. */
  private readonly offreEducation = computed(() => this.modules.aMontrer('education'));

  protected readonly educationOfferte = computed(() => this.offreEducation() === true);

  constructor() {
    void this.modules.charger();
    effect(() => {
      const usager = this.identifiantUsager();
      const professionnelle = this.vueProfessionnelle();
      const education = this.offreEducation();
      // L'offre en route, on attend : demander les fiches maintenant, c'est risquer le refus.
      if (usager && education !== null) {
        void this.service.charger(usager, professionnelle, education);
      }
    });
    effect(() => {
      // Les types permis ne se demandent qu'à qui peut consigner : le serveur les refuserait aux autres.
      if (this.vueProfessionnelle() && this.peutConsigner()) {
        void this.service.typesPermis().then((types) => this.typesPermis.set(types));
      }
    });
  }

  /** Note visée par le dialogue de rectification; une seule à la fois. */
  private readonly noteVisee = signal<VueNote | null>(null);
  protected readonly noteARectifier = this.noteVisee.asReadonly();
  private readonly texteSaisi = signal('');
  protected readonly texteRectifie = this.texteSaisi.asReadonly();
  private readonly motifSaisi = signal('');
  protected readonly motifRectification = this.motifSaisi.asReadonly();

  /** Le texte d'origine est proposé : on corrige le plus souvent un détail, non toute la note. */
  protected ouvrirLaRectification(note: VueNote): void {
    this.noteVisee.set(note);
    this.texteSaisi.set(note.resume);
    this.motifSaisi.set('');
  }

  protected fermerLaRectification(): void {
    this.noteVisee.set(null);
  }

  protected changerLeTexte(evenement: Event): void {
    this.texteSaisi.set((evenement.target as HTMLTextAreaElement).value);
  }

  protected changerLeMotif(evenement: Event): void {
    this.motifSaisi.set((evenement.target as HTMLTextAreaElement).value);
  }

  /**
   * Un texte qui change quelque chose, et un motif si la règle du type l'exige (Devis 4.7) : le
   * serveur refuserait la rectification sinon.
   */
  protected rectificationPrete(note: VueNote): boolean {
    const texte = this.texteSaisi().trim();
    const motifPresent = this.motifSaisi().trim().length > 0;
    return texte.length > 0 && texte !== note.resume && (motifPresent || !note.motifDeCorrectionExige);
  }

  /** Les types de note que la personne peut consigner (Devis 4.1). */
  protected readonly typesPermis = signal<readonly VueTypePermis[]>([]);

  /** Le délai de consignation, en mots : heures au-delà d'une heure, jours au-delà de deux jours. */
  protected delai(note: VueNote): string {
    const minutes = note.delaiDeConsignationMinutes;
    if (minutes >= 2 * 24 * 60) {
      return this.t('ecran.suivi-clinique.jours', { floor: Math.floor(minutes / (24 * 60)) });
    }
    if (minutes >= 60) {
      return `${Math.floor(minutes / 60)} h`;
    }
    return this.t('ecran.suivi-clinique.min-2', { minutes });
  }

  /** Le document dont le panneau de signature est ouvert (critère 4.8); un seul à la fois. */
  protected readonly signatureOuverte = signal<string | null>(null);

  protected basculerLaSignature(document: string): void {
    this.signatureOuverte.set(this.signatureOuverte() === document ? null : document);
  }

  /** L'identifiant de document d'un addenda : celui de sa note, suivi de « -a- » et du sien (ADR-0041). */
  protected idAddenda(note: VueNote, addenda: { readonly identifiant: string }): string {
    return `${note.identifiant}-a-${addenda.identifiant}`;
  }

  /** Note visée par le dialogue d'addenda; une seule à la fois. */
  private readonly noteAComplementer = signal<VueNote | null>(null);
  protected readonly noteACompleter = this.noteAComplementer.asReadonly();
  private readonly addendaSaisi = signal('');
  protected readonly texteAddenda = this.addendaSaisi.asReadonly();

  protected ouvrirLAddenda(note: VueNote): void {
    this.noteAComplementer.set(note);
    this.addendaSaisi.set('');
  }

  protected fermerLAddenda(): void {
    this.noteAComplementer.set(null);
  }

  protected changerLAddenda(evenement: Event): void {
    this.addendaSaisi.set((evenement.target as HTMLTextAreaElement).value);
  }

  protected addendaPret(): boolean {
    return this.addendaSaisi().trim().length > 0;
  }

  protected async completer(evenement: Event, note: VueNote): Promise<void> {
    evenement.preventDefault();
    if (!this.addendaPret()) {
      return;
    }
    if (await this.service.completer(note.identifiant, this.addendaSaisi().trim())) {
      this.noteAComplementer.set(null);
    }
  }

  protected async rectifier(evenement: Event, note: VueNote): Promise<void> {
    evenement.preventDefault();
    if (!this.rectificationPrete(note)) {
      return;
    }
    if (await this.service.rectifier(note.identifiant, this.texteSaisi().trim(), this.motifSaisi().trim())) {
      this.noteVisee.set(null);
    }
  }

  protected async remettre(fiche: HTMLSelectElement): Promise<void> {
    if (fiche.value) {
      await this.service.remettreUneFiche(fiche.value);
    }
  }
}

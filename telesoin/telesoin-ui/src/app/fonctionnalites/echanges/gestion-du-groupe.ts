import { ChangeDetectionStrategy, Component, computed, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { LIBELLES_GESTION_DU_GROUPE } from './libelles-gestion-du-groupe';
import { Annuaire, FilVu, Participant, RoleDansLeFil, ServiceEchangesSecurises } from './service-echanges-securises';

/**
 * La gestion d'un groupe transverse (ADR-0182) : ses personnes et leur rôle, l'invitation d'un collègue ou du compte
 * d'un partenaire actif, l'archivage. Le panneau s'ouvre dans le flux du fil, jamais par-dessus. Le serveur décide :
 * un geste refusé est expliqué par l'intercepteur, et rien n'est changé ici.
 */
@Component({
  selector: 'ts-gestion-du-groupe',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: `
    :host { display: block; }
    .panneau { border: 1px solid var(--ts-bordure-forte); border-radius: var(--ts-rayon-m); padding: var(--ts-espace-4); display: grid; gap: var(--ts-espace-3); min-width: 0; }
    .entete { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: var(--ts-espace-2); }
    h3, h4 { margin: 0; }
    .introduction, .aide { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); overflow-wrap: anywhere; }
    .personnes { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-2); }
    .personne { display: flex; flex-wrap: wrap; align-items: center; gap: var(--ts-espace-2); justify-content: space-between; min-width: 0; }
    .personne__nom { overflow-wrap: anywhere; min-width: 0; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .ts-bouton { min-height: 44px; }
    .ts-champ__controle { min-height: 44px; max-width: 100%; }
    form { display: grid; gap: var(--ts-espace-2); }
  `,
  template: `
    <section class="panneau" aria-labelledby="titre-gestion-du-groupe">
      <div class="entete">
        <h3 id="titre-gestion-du-groupe">{{ t('ecran.gestion-du-groupe.titre') }}</h3>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer.emit()">
          {{ t('ecran.gestion-du-groupe.fermer') }}
        </button>
      </div>
      <p class="introduction">{{ t('ecran.gestion-du-groupe.introduction') }}</p>

      <h4>{{ t('ecran.gestion-du-groupe.personnes') }}</h4>
      <ul class="personnes">
        @for (personne of fil().participants; track personne.compte) {
          <li class="personne">
            <span class="personne__nom">
              <strong>{{ personne.nom }}</strong> —
              {{ personne.role === 'MODERATEUR' ? t('ecran.gestion-du-groupe.moderateur') : t('ecran.gestion-du-groupe.membre') }}
              @if (personne.partenaire) {
                · {{ t('ecran.gestion-du-groupe.partenaire', { partenaire: personne.partenaire }) }}
              }
              @if (!personne.actif) {
                · {{ t('ecran.gestion-du-groupe.parti') }}
              }
            </span>
            @if (personne.actif && personne.compte !== fil().moi) {
              <span class="actions">
                @if (!personne.partenaire) {
                  <button type="button" class="ts-bouton ts-bouton--compact" (click)="basculerLeRole(personne)">
                    {{ personne.role === 'MODERATEUR'
                      ? t('ecran.gestion-du-groupe.rendre-membre', { nom: personne.nom })
                      : t('ecran.gestion-du-groupe.nommer-moderateur', { nom: personne.nom }) }}
                  </button>
                }
                <button type="button" class="ts-bouton ts-bouton--compact" (click)="retirer(personne)">
                  {{ t('ecran.gestion-du-groupe.retirer', { nom: personne.nom }) }}
                </button>
              </span>
            }
          </li>
        }
      </ul>

      <form novalidate (submit)="$event.preventDefault(); inviter()">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="gestion-personne">{{ t('ecran.gestion-du-groupe.personne-a-inviter') }}</label>
          <select id="gestion-personne" class="ts-champ__controle" name="personne" [ngModel]="choisie()"
                  (ngModelChange)="choisie.set($event)">
            <option value="">{{ t('ecran.gestion-du-groupe.choisir') }}</option>
            <optgroup [label]="t('ecran.gestion-du-groupe.collegues')">
              @for (personne of invitables().collegues; track personne.compte) {
                <option [value]="personne.compte">{{ personne.nom }}</option>
              }
            </optgroup>
            @if (invitables().partenaires.length > 0) {
              <optgroup [label]="t('ecran.gestion-du-groupe.partenaires')">
                @for (personne of invitables().partenaires; track personne.compte) {
                  <option [value]="personne.compte">
                    {{ t('ecran.gestion-du-groupe.personne-et-partenaire', { nom: personne.nom, partenaire: personne.partenaire ?? '' }) }}
                  </option>
                }
              </optgroup>
            }
          </select>
        </div>
        @if (!choisieEstPartenaire()) {
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="gestion-role">{{ t('ecran.gestion-du-groupe.role') }}</label>
            <select id="gestion-role" class="ts-champ__controle" name="role" [ngModel]="role()"
                    (ngModelChange)="role.set($event)">
              <option value="MEMBRE">{{ t('ecran.gestion-du-groupe.membre') }}</option>
              <option value="MODERATEUR">{{ t('ecran.gestion-du-groupe.moderateur') }}</option>
            </select>
          </div>
        } @else {
          <p class="aide">{{ t('ecran.gestion-du-groupe.role-partenaire') }}</p>
        }
        <div class="actions">
          <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!choisie()">
            {{ t('ecran.gestion-du-groupe.inviter') }}
          </button>
        </div>
      </form>

      <p class="aide" id="gestion-archiver-aide">{{ t('ecran.gestion-du-groupe.archiver-aide') }}</p>
      <div class="actions">
        <button type="button" class="ts-bouton" aria-describedby="gestion-archiver-aide" (click)="archiver()">
          {{ t('ecran.gestion-du-groupe.archiver') }}
        </button>
      </div>
    </section>
  `,
})
export class GestionDuGroupe {
  protected readonly t = libellesDeLEcran(LIBELLES_GESTION_DU_GROUPE);
  private readonly service = inject(ServiceEchangesSecurises);
  private readonly notifications = inject(Notifications);

  readonly fil = input.required<FilVu>();
  readonly annuaire = input.required<Annuaire>();
  /** Un geste a changé le groupe : le fil se relit. */
  readonly change = output<string>();
  readonly fermer = output<void>();

  protected readonly choisie = signal('');
  protected readonly role = signal<RoleDansLeFil>('MEMBRE');

  /** Qui n'est pas déjà, aujourd'hui, du groupe. */
  protected readonly invitables = computed<Annuaire>(() => {
    const presents = new Set(this.fil().participants.filter((un) => un.actif).map((un) => un.compte));
    return {
      collegues: this.annuaire().collegues.filter((un) => !presents.has(un.compte)),
      partenaires: this.annuaire().partenaires.filter((un) => !presents.has(un.compte)),
    };
  });

  protected readonly choisieEstPartenaire = computed(() =>
    this.annuaire().partenaires.some((un) => un.compte === this.choisie()));

  protected async inviter(): Promise<void> {
    const compte = this.choisie();
    const personne = [...this.annuaire().collegues, ...this.annuaire().partenaires].find((un) => un.compte === compte);
    try {
      await this.service.inviter(this.fil().identifiant, compte, this.choisieEstPartenaire() ? 'MEMBRE' : this.role());
      this.choisie.set('');
      this.role.set('MEMBRE');
      this.change.emit(this.t('ecran.gestion-du-groupe.invite', { nom: personne?.nom ?? compte }));
    } catch {
      // Présenté par l'intercepteur : compte inconnu, déjà membre, partenaire inactif.
    }
  }

  protected async basculerLeRole(personne: Participant): Promise<void> {
    try {
      await this.service.changerLeRole(this.fil().identifiant, personne.compte,
        personne.role === 'MODERATEUR' ? 'MEMBRE' : 'MODERATEUR');
      this.change.emit(this.t('ecran.gestion-du-groupe.role-change', { nom: personne.nom }));
    } catch {
      // Présenté par l'intercepteur : le dernier modérateur reste.
    }
  }

  protected async retirer(personne: Participant): Promise<void> {
    try {
      await this.service.retirer(this.fil().identifiant, personne.compte);
      this.change.emit(this.t('ecran.gestion-du-groupe.retire', { nom: personne.nom }));
    } catch {
      // Présenté par l'intercepteur.
    }
  }

  protected async archiver(): Promise<void> {
    try {
      await this.service.archiver(this.fil().identifiant);
      this.notifications.succes(this.t('ecran.gestion-du-groupe.archive'));
      this.change.emit(this.t('ecran.gestion-du-groupe.archive'));
    } catch {
      // Présenté par l'intercepteur.
    }
  }
}

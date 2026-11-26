import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { MasqueNam, namEstValide, normaliserNam } from '../../partage/nam';
import { LIBELLES_INDEX_PATIENT } from './libelles-index-patient';
import { PersonneDeLIndex, ReponseDeLIndex, ServiceIndexPatient } from './service-index-patient';
import { DateRegionale } from '../../noyau/formats-regionaux';

/**
 * Interroger l'index patient maître à l'inscription (critère 19.9, ADR-0111) : l'index propose, la personne choisit.
 * Une fiche qui diffère n'est ni écrasée ni fusionnée : les écarts sont montrés, la correction se fait ailleurs.
 */
@Component({
  selector: 'ts-index-patient',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, MasqueNam],
  template: `
    <form class="grille" (ngSubmit)="chercher()">
      <div class="ts-champ">
        <label class="ts-champ__intitule" for="index-nam">{{ t('ecran.index-patient.nam') }}</label>
        <input tsMasqueNam id="index-nam" name="nam" class="ts-champ__controle" autocomplete="off"
               aria-describedby="index-aide" [(ngModel)]="nam" />
      </div>
      <div class="ts-champ">
        <label class="ts-champ__intitule" for="index-nom">{{ t('ecran.index-patient.nom') }}</label>
        <input id="index-nom" name="nom" class="ts-champ__controle" autocomplete="off" [(ngModel)]="nom" />
      </div>
      <div class="ts-champ">
        <label class="ts-champ__intitule" for="index-prenom">{{ t('ecran.index-patient.prenom') }}</label>
        <input id="index-prenom" name="prenom" class="ts-champ__controle" autocomplete="off" [(ngModel)]="prenom" />
      </div>
      <div class="ts-champ">
        <label class="ts-champ__intitule" for="index-naissance">{{ t('ecran.index-patient.naissance') }}</label>
        <input id="index-naissance" name="naissance" type="date" class="ts-champ__controle" [(ngModel)]="naissance" />
      </div>
      <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours() || !complete()">
        {{ t('ecran.index-patient.interroger') }}
      </button>
    </form>
    <p id="index-aide" class="precision">{{ t('ecran.index-patient.aide') }}</p>

    @if (indisponible()) {
      <p role="alert" class="ts-etat-vide">{{ indisponible() }}</p>
    }
    @if (reponse(); as recue) {
      @if (recue.personnes.length === 0) {
        <p role="status" class="ts-etat-vide">{{ t('ecran.index-patient.personne') }}</p>
      } @else {
        <p role="status" class="precision">{{ t('ecran.index-patient.reponses', { nombre: recue.personnes.length }) }}</p>
      }
      @if (recue.limiteAtteinte) {
        <p class="precision">{{ t('ecran.index-patient.limite') }}</p>
      }
      @if (recue.illisibles > 0) {
        <p class="precision">{{ t('ecran.index-patient.illisibles', { nombre: recue.illisibles }) }}</p>
      }
      <ul class="personnes">
        @for (personne of recue.personnes; track $index) {
          <li>
            <div class="qui">
              <strong>{{ personne.nom }}, {{ personne.prenom }}</strong>
              <span class="precision">
                {{ personne.nam || t('ecran.index-patient.sans-nam') }} · {{ (personne.dateDeNaissance | date: 'longDate') || t('ecran.index-patient.sans-naissance') }}
              </span>
              <span>{{ t(enClair(personne)) }}</span>
              @for (ecart of personne.ecarts; track ecart.champ) {
                <span class="precision">
                  {{ t('ecran.index-patient.ecart', { champ: ecart.libelle, index: ecart.dossierClinique || '—', registre: ecart.local || '—' }) }}
                </span>
              }
            </div>
            @if (personne.identifiant && (personne.issue === 'NOUVEAU' || personne.issue === 'IDENTIQUE')) {
              <button type="button" class="ts-bouton" [disabled]="enCours()" (click)="retenir(personne.identifiant)">
                {{ t(personne.issue === 'NOUVEAU' ? 'ecran.index-patient.inscrire' : 'ecran.index-patient.rattacher') }}
                <span class="ts-lecteur-ecran">{{ personne.nom }}, {{ personne.prenom }}</span>
              </button>
            }
          </li>
        }
      </ul>
    }
  `,
  styles: `
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(11rem, 1fr)); gap: var(--ts-espace-3);
      align-items: end; }
    .precision { margin: 0; font-size: var(--ts-taille-s); color: var(--ts-texte-attenue); }
    .personnes { display: flex; flex-direction: column; gap: var(--ts-espace-2); margin: 0; padding: 0;
      list-style: none; }
    .personnes li { display: flex; flex-wrap: wrap; align-items: center; gap: var(--ts-espace-3);
      padding: var(--ts-espace-3); border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-m); }
    .qui { display: flex; flex-direction: column; flex: 1 1 16rem; gap: var(--ts-espace-1); overflow-wrap: anywhere; }
    :host { display: flex; flex-direction: column; gap: var(--ts-espace-3); }
  `,
})
export class IndexPatient {
  /** Une fiche vient d'être créée ou rattachée : la liste du registre est à relire. */
  readonly retenue = output<string>();

  protected readonly t = libellesDeLEcran(LIBELLES_INDEX_PATIENT);
  private readonly service = inject(ServiceIndexPatient);
  private readonly notifications = inject(Notifications);

  protected readonly reponse = signal<ReponseDeLIndex | null>(null);
  protected readonly indisponible = signal('');
  protected readonly enCours = signal(false);
  protected nam = '';
  protected nom = '';
  protected prenom = '';
  protected naissance = '';

  /** Le NAM valide, ou le nom et le prénom : une méthode, parce que `ngModel` n'est pas un signal. */
  protected complete(): boolean {
    const nam = normaliserNam(this.nam);
    return nam ? namEstValide(nam) : this.nom.trim() !== '' && this.prenom.trim() !== '';
  }

  protected async chercher(): Promise<void> {
    if (!this.complete()) {
      return;
    }
    await this.executer(async () => {
      this.reponse.set(null);
      this.reponse.set(await this.service.chercher({
        nam: normaliserNam(this.nam) || null, nom: this.nom.trim() || null, prenom: this.prenom.trim() || null,
        dateDeNaissance: this.naissance || null,
      }));
    });
  }

  protected async retenir(identifiant: string): Promise<void> {
    await this.executer(async () => {
      const { usager, creee } = await this.service.retenir(identifiant);
      this.notifications.succes(this.t(creee ? 'ecran.index-patient.fiche-creee' : 'ecran.index-patient.fiche-rattachee'));
      this.reponse.set(null);
      this.retenue.emit(usager);
    });
  }

  protected enClair(personne: PersonneDeLIndex): keyof typeof LIBELLES_INDEX_PATIENT {
    return `ecran.index-patient.issue-${personne.issue.toLowerCase() as Lowercase<typeof personne.issue>}`;
  }

  private async executer(geste: () => Promise<void>): Promise<void> {
    this.enCours.set(true);
    this.indisponible.set('');
    try {
      await geste();
    } catch (echec) {
      // L'explication du serveur (index muet, refus, écart) est dite ici, là où l'on cherche.
      this.indisponible.set((echec as { error?: { detail?: string } }).error?.detail
        ?? this.t('ecran.index-patient.sans-reponse'));
    } finally {
      this.enCours.set(false);
    }
  }
}

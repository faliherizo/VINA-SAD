import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_ACCUSE_DE_RECEPTION } from './libelles-accuse-de-reception';
import { AnnonceDuRefus } from '../../noyau/refus-du-serveur';

interface AccuseConsigne {
  readonly code: string;
  readonly accuseA: string;
  readonly signataire: string;
  readonly fonction: string;
}

/**
 * Accusé de réception du paquet de fin de contrat, côté organisme (FONC-S05, Contrat 10.06).
 *
 * <p>Écran public : l'établissement est en clôture et n'ouvre plus de sessions. Ce qui autorise
 * l'accusé est l'empreinte SHA-256 de l'archive reçue. L'écran peut la calculer lui-même, dans le
 * navigateur : l'archive — toutes les données de santé de l'établissement — n'est jamais envoyée,
 * seule son empreinte l'est.
 */
@Component({
  selector: 'ts-accuse-de-reception',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale],
  template: `
    <div class="page">
      <section class="carte" aria-labelledby="titre-accuse">
        <h1 id="titre-accuse">{{ t('ecran.accuse-de-reception.accuse-de-reception-fin-de-contrat') }}</h1>
        <p class="explication">
          {{ t('ecran.accuse-de-reception.a-l-expiration-du-contrat-le-fournisseur-remet') }}
        </p>

        @if (consigne(); as accuse) {
          <p class="confirmation" role="status">
            {{ t('ecran.accuse-de-reception.reception-consignee-le-pour-au-nom', { accuseA: (accuse.accuseA | date: 'medium'), accuse: accuse.code, signataire: accuse.signataire, fonction: accuse.fonction }) }}
          </p>
        } @else {
          <form class="formulaire" (submit)="$event.preventDefault(); accuser()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-code">{{ t('ecran.accuse-de-reception.code-de-l-etablissement') }}</label>
              <input id="accuse-code" class="ts-champ__controle" maxlength="32" autocomplete="off" spellcheck="false"
                     [value]="code()" (input)="code.set($any($event.target).value.toUpperCase())" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-archive">{{ t('ecran.accuse-de-reception.archive-recue-facultatif-calcule-l-empreinte') }}</label>
              <input id="accuse-archive" type="file" accept=".zip,application/zip" class="ts-champ__controle"
                     aria-describedby="accuse-archive-aide" (change)="calculer($any($event.target).files?.[0])" />
              <p id="accuse-archive-aide" class="precision">
                {{ t('ecran.accuse-de-reception.l-archive-reste-sur-votre-poste-seule') }}
              </p>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-empreinte">{{ t('ecran.accuse-de-reception.empreinte-sha-256-de-l-archive') }}</label>
              <input id="accuse-empreinte" class="ts-champ__controle empreinte" maxlength="80" autocomplete="off"
                     spellcheck="false" aria-describedby="accuse-empreinte-aide"
                     [value]="empreinte()" (input)="empreinte.set($any($event.target).value)" />
              <p id="accuse-empreinte-aide" class="precision">
                {{ t('ecran.accuse-de-reception.64-caracteres-hexadecimaux-sans-l-archive-ici') }} <code>{{ t('ecran.accuse-de-reception.shasum-a-256-archive-zip') }}</code> {{ t('ecran.accuse-de-reception.macos-linux') }} <code>{{ t('ecran.accuse-de-reception.certutil-hashfile-archive-zip-sha256') }}</code> {{ t('ecran.accuse-de-reception.windows') }}
              </p>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-signataire">{{ t('ecran.accuse-de-reception.votre-nom') }}</label>
              <input id="accuse-signataire" class="ts-champ__controle" maxlength="128" autocomplete="name"
                     [value]="signataire()" (input)="signataire.set($any($event.target).value)" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-fonction">{{ t('ecran.accuse-de-reception.votre-fonction') }}</label>
              <input id="accuse-fonction" class="ts-champ__controle" maxlength="128" autocomplete="organization-title"
                     [value]="fonction()" (input)="fonction.set($any($event.target).value)" />
            </div>
            @if (refus()) {
              <p class="echec" role="alert" [tsRefusDuServeur]="refus()">{{ refus() }}</p>
            }
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!estComplet() || enCours()">
              {{ t('ecran.accuse-de-reception.accuser-reception') }}
            </button>
          </form>
        }
      </section>
    </div>
  `,
  styles: `
    .page {
      display: flex;
      justify-content: center;
      padding: var(--ts-espace-3) 0;
    }

    .carte {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      width: 100%;
      max-width: 44rem;
      min-width: 0;
      padding: var(--ts-espace-5);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    h1 {
      margin: 0;
      font-size: var(--ts-taille-l);
    }

    .explication,
    .confirmation {
      margin: 0;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .precision {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .echec {
      margin: 0;
      padding: var(--ts-espace-3);
      color: var(--ts-critique);
      background: var(--ts-critique-fond);
      border-radius: var(--ts-rayon-m);
      font-size: var(--ts-taille-s);
    }

    .empreinte {
      font-family: var(--ts-police-chiffres, monospace);
    }
  `,
})
export class AccuseDeReception {
  protected readonly t = libellesDeLEcran(LIBELLES_ACCUSE_DE_RECEPTION);
  private readonly http = inject(HttpClient);

  protected readonly code = signal('');
  protected readonly empreinte = signal('');
  protected readonly signataire = signal('');
  protected readonly fonction = signal('');
  protected readonly enCours = signal(false);
  protected readonly refus = signal('');
  protected readonly consigne = signal<AccuseConsigne | null>(null);

  protected estComplet(): boolean {
    return (
      this.code().trim().length > 0 &&
      /^[0-9a-fA-F]{64}$/.test(this.empreinte().trim()) &&
      this.signataire().trim().length > 0 &&
      this.fonction().trim().length > 0
    );
  }

  protected async calculer(archive: File | undefined): Promise<void> {
    if (!archive) {
      return;
    }
    const empreinte = await crypto.subtle.digest('SHA-256', await archive.arrayBuffer());
    this.empreinte.set(Array.from(new Uint8Array(empreinte), (octet) => octet.toString(16).padStart(2, '0')).join(''));
  }

  protected async accuser(): Promise<void> {
    this.enCours.set(true);
    this.refus.set('');
    try {
      this.consigne.set(
        await firstValueFrom(
          this.http.post<AccuseConsigne>(urlApi('/api/fin-de-contrat/accuse-de-reception'), {
            etablissement: this.code().trim(),
            empreinte: this.empreinte().trim(),
            signataire: this.signataire().trim(),
            fonction: this.fonction().trim(),
          }),
        ),
      );
    } catch (erreur) {
      // Redit ici, près du bouton : la notification disparaît, et la personne doit savoir quoi corriger.
      this.refus.set((erreur as HttpErrorResponse).error?.detail ?? this.t('ecran.accuse-de-reception.accuse-refuse-verifiez-le-code-et-l-empreinte'));
    } finally {
      this.enCours.set(false);
    }
  }
}

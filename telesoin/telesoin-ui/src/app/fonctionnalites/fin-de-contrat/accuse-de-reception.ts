import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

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
  imports: [DatePipe],
  template: `
    <div class="page">
      <section class="carte" aria-labelledby="titre-accuse">
        <h1 id="titre-accuse">Accusé de réception — fin de contrat</h1>
        <p class="explication">
          À l'expiration du contrat, le fournisseur remet à l'organisme toutes ses données (Contrat 10.06).
          Accusez réception du paquet reçu : l'empreinte SHA-256 de l'archive prouve que c'est bien celui
          qui a été remis, et qu'il n'a pas été altéré en chemin.
        </p>

        @if (consigne(); as accuse) {
          <p class="confirmation" role="status">
            Réception consignée le {{ accuse.accuseA | date: 'medium' }} pour {{ accuse.code }}, au nom de
            {{ accuse.signataire }} ({{ accuse.fonction }}).
          </p>
        } @else {
          <form class="formulaire" (submit)="$event.preventDefault(); accuser()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-code">Code de l'établissement</label>
              <input id="accuse-code" class="ts-champ__controle" maxlength="32" autocomplete="off" spellcheck="false"
                     [value]="code()" (input)="code.set($any($event.target).value.toUpperCase())" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-archive">Archive reçue (facultatif : calcule l'empreinte)</label>
              <input id="accuse-archive" type="file" accept=".zip,application/zip" class="ts-champ__controle"
                     aria-describedby="accuse-archive-aide" (change)="calculer($any($event.target).files?.[0])" />
              <p id="accuse-archive-aide" class="precision">
                L'archive reste sur votre poste : seule son empreinte est calculée ici.
              </p>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-empreinte">Empreinte SHA-256 de l'archive</label>
              <input id="accuse-empreinte" class="ts-champ__controle empreinte" maxlength="80" autocomplete="off"
                     spellcheck="false" aria-describedby="accuse-empreinte-aide"
                     [value]="empreinte()" (input)="empreinte.set($any($event.target).value)" />
              <p id="accuse-empreinte-aide" class="precision">
                64 caractères hexadécimaux. Sans l'archive ici : <code>shasum -a 256 archive.zip</code> (macOS, Linux)
                ou <code>certutil -hashfile archive.zip SHA256</code> (Windows).
              </p>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-signataire">Votre nom</label>
              <input id="accuse-signataire" class="ts-champ__controle" maxlength="128" autocomplete="name"
                     [value]="signataire()" (input)="signataire.set($any($event.target).value)" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="accuse-fonction">Votre fonction</label>
              <input id="accuse-fonction" class="ts-champ__controle" maxlength="128" autocomplete="organization-title"
                     [value]="fonction()" (input)="fonction.set($any($event.target).value)" />
            </div>
            @if (refus()) {
              <p class="echec" role="alert">{{ refus() }}</p>
            }
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!estComplet() || enCours()">
              Accuser réception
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
      this.refus.set((erreur as HttpErrorResponse).error?.detail ?? 'Accusé refusé. Vérifiez le code et l’empreinte.');
    } finally {
      this.enCours.set(false);
    }
  }
}

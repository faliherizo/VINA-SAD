import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_PHOTO_DE_PROFIL } from './libelles-photo-de-profil';

/**
 * Photo de profil, chargée par la voie authentifiée.
 *
 * <p>Une balise {@code <img src="…">} ne porte <strong>aucun en-tête</strong> : le navigateur émet
 * la requête lui-même, hors de la couche HTTP de l'application, et l'identité — qui voyage
 * aujourd'hui dans des en-têtes — n'y figure pas. Le serveur répondait donc « 401 », et
 * <em>aucune photo ne s'est jamais affichée</em>. Le défaut était silencieux : l'image manquante
 * ressemble à une personne qui n'a pas déposé de photo.
 *
 * <p>L'image est donc demandée comme n'importe quelle autre ressource, puis rattachée sous forme
 * d'adresse locale. Celle-ci est <strong>libérée à la destruction</strong> : une adresse d'objet
 * qu'on n'annule pas retient l'image en mémoire pour la durée de la session, et une liste de
 * correspondants qu'on ouvre et referme cent fois retient cent images.
 *
 * <p>Le jour où l'identité passera par un témoin de session — lot 7.2 —, la balise simple
 * suffira : le navigateur enverra le témoin de lui-même. Ce composant disparaîtra alors.
 */
@Component({
  selector: 'ts-photo-de-profil',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (adresseLocale(); as adresse) {
      <img [src]="adresse" [alt]="texteAlternatif()" [class]="classeImage()" />
    } @else {
      <span [class]="classeSubstitut()" aria-hidden="true">{{ initiales() }}</span>
    }
  `,
  styles: `
    :host {
      display: contents;
    }
  `,
})
export class PhotoDeProfil {
  protected readonly t = libellesDeLEcran(LIBELLES_PHOTO_DE_PROFIL);
  /** Personne dont on montre le visage. */
  readonly identifiant = input.required<string>();

  /** Faux quand la personne n'a pas déposé de photo : on n'interroge alors pas le serveur. */
  readonly avecPhoto = input(false);

  readonly nomAffichage = input('');

  /** Classes appliquées à l'image et au substitut, pour que l'appelant garde sa mise en forme. */
  readonly classeImage = input('');
  readonly classeSubstitut = input('');

  private readonly http = inject(HttpClient);
  private readonly destruction = inject(DestroyRef);

  private readonly adresse = signal<string | null>(null);

  /**
   * Dernière adresse locale, hors signal.
   *
   * <p>Volontairement un champ ordinaire : la libération doit pouvoir lire l'adresse courante, et
   * elle est appelée <em>depuis l'effet</em>. Lire le signal là ferait dépendre l'effet de ce qu'il
   * écrit — il se redéclencherait sans fin, et la photo se rechargeait en boucle, une requête après
   * l'autre, tant que l'écran restait ouvert.
   */
  private derniereAdresse: string | null = null;

  protected readonly adresseLocale = this.adresse.asReadonly();

  constructor() {
    effect((surDestruction) => {
      const identifiant = this.identifiant();
      const disponible = this.avecPhoto();

      this.liberer();
      if (!identifiant || !disponible) {
        return;
      }

      let annule = false;
      surDestruction(() => {
        annule = true;
      });

      void this.charger(identifiant).then((adresse) => {
        if (annule && adresse) {
          URL.revokeObjectURL(adresse);
          return;
        }
        this.derniereAdresse = adresse;
        this.adresse.set(adresse);
      });
    });

    this.destruction.onDestroy(() => this.liberer());
  }

  /** Initiales, à défaut de photo : deux lettres valent mieux qu'un carré vide. */
  protected initiales(): string {
    return this.nomAffichage()
      .split(/[\s.@-]+/)
      .filter((morceau) => morceau.length > 0)
      .slice(0, 2)
      .map((morceau) => morceau[0]?.toUpperCase() ?? '')
      .join('');
  }

  protected texteAlternatif(): string {
    // Vide et « aria-hidden » serait plus juste dans une liste où le nom figure déjà à côté ;
    // ici la photo peut être seule, et un nom vaut mieux qu'un silence.
    return this.nomAffichage() ? this.t('ecran.photo-de-profil.photo', { nomAffichage: this.nomAffichage() }) : this.t('ecran.photo-de-profil.photo-de-profil');
  }

  private async charger(identifiant: string): Promise<string | null> {
    try {
      const image = await firstValueFrom(
        this.http.get(urlApi(`/api/profils/${encodeURIComponent(identifiant)}/photo`), {
          responseType: 'blob',
        }),
      );
      return URL.createObjectURL(image);
    } catch {
      // Une photo absente n'est pas une erreur à signaler : la personne n'en a pas déposé, ou son
      // établissement n'est pas le nôtre. Les initiales prennent le relais.
      return null;
    }
  }

  private liberer(): void {
    if (this.derniereAdresse) {
      URL.revokeObjectURL(this.derniereAdresse);
      this.derniereAdresse = null;
    }
    this.adresse.set(null);
  }
}

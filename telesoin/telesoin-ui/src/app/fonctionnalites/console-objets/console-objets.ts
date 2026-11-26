import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ServiceConsole } from './service-console';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CONSOLE_OBJETS } from './libelles-console-objets';

/**
 * Console d'essai : éprouver un appareil avant de le confier à quelqu'un.
 *
 * <p>Jusqu'ici, la seule façon de savoir si un appareil transmettait était de l'apparier à une
 * personne réelle et d'attendre. On essayait donc sur le dossier de quelqu'un, et un modèle
 * incompatible se découvrait au domicile — après le déplacement.
 *
 * <p>La console sépare les deux temps. Le <strong>banc</strong> décode sans rien écrire : ni
 * appairage, ni dossier, ni mesure enregistrée. La <strong>mise en service</strong> n'a lieu
 * qu'ensuite, et seulement pour un appareil dont on a vu la mesure ressortir correctement.
 */
@Component({
  selector: 'ts-console-objets',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, RouterLink],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.console-objets.console-d-essai') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.console-objets.eprouver-un-appareil-sans-toucher-au-dossier') }}
          <a routerLink="/integration">{{ t('ecran.console-objets.connecter-un-appareil') }}</a>.
        </p>
      </div>
    </header>

    <section class="ts-carte bloc" aria-labelledby="titre-choix">
      <div class="ts-carte__entete">
        <h2 id="titre-choix">{{ t('ecran.console-objets.1-choisir-le-modele-a-eprouver') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <!--
          Association explicite « for »/« id », non un « label » enveloppant.
          Enveloppé, le nom accessible d'une liste déroulante absorbe le texte de toutes ses
          options : un lecteur d'écran annonce alors le catalogue entier en guise d'intitulé.
        -->
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-a-eprouver">{{ t('ecran.console-objets.modele') }}</label>
          <select
            id="modele-a-eprouver"
            class="ts-champ__controle"
            [value]="modeleChoisi()"
            (change)="choisirLeModele($any($event.target).value)"
          >
            <option value="">{{ t('ecran.console-objets.choisir') }}</option>
            @for (modele of service.modeles(); track modele.code) {
              <option [value]="modele.code">
                {{ modele.fabricant }} {{ modele.modele }} — {{ modele.libelleFamille }}
              </option>
            }
          </select>
        </div>

        @if (modele(); as choisi) {
          <dl class="fiche">
            <div><dt>{{ t('ecran.console-objets.protocole') }}</dt><dd>{{ choisi.libelleProtocole }}</dd></div>
            <div><dt>{{ t('ecran.console-objets.format-de-trame') }}</dt><dd>{{ choisi.libelleFormat }}</dd></div>
            <div>
              <dt>{{ t('ecran.console-objets.passerelle') }}</dt>
              <dd>{{ t(choisi.exigeUnePasserelle ? 'ecran.console-objets.requise' : 'ecran.console-objets.non-requise') }}</dd>
            </div>
            <div>
              <dt>{{ t('ecran.console-objets.mesures-attendues') }}</dt>
              <dd>{{ choisi.parametresRecueillis.join(', ') || '—' }}</dd>
            </div>
          </dl>
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-essai">
      <div class="ts-carte__entete">
        <h2 id="titre-essai">{{ t('ecran.console-objets.2-emettre-une-trame-et-lire') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="rangee">
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.console-objets.valeur-a-simuler') }}</span>
            <input
              class="ts-champ__controle"
              type="number"
              inputmode="decimal"
              [value]="valeur()"
              (input)="valeur.set($any($event.target).valueAsNumber)"
            />
          </label>
          <button
            type="button"
            class="ts-bouton ts-bouton--principal"
            [disabled]="!modeleChoisi() || service.enChargement()"
            (click)="eprouver()"
          >
            {{ t('ecran.console-objets.emettre-une-trame-simulee') }}
          </button>
        </div>

        <details class="repli">
          <summary>{{ t('ecran.console-objets.soumettre-une-charge-relevee-sur-le-terrain') }}</summary>
          <p class="precision">
            {{ t('ecran.console-objets.celle-qu-un-fabricant-a-fournie-ou-qu-on') }}
          </p>
          <div class="rangee">
            <label class="ts-champ">
              <span class="ts-champ__intitule">{{ t('ecran.console-objets.charge-hexadecimale') }}</span>
              <input
                class="ts-champ__controle"
                [value]="chargeSaisie()"
                (input)="chargeSaisie.set($any($event.target).value)"
                [attr.placeholder]="t('ecran.console-objets.015e004800ea0708150e1835')"
                spellcheck="false"
              />
            </label>
            <button
              type="button"
              class="ts-bouton"
              [disabled]="!modeleChoisi() || !chargeSaisie() || service.enChargement()"
              (click)="eprouverLaCharge()"
            >
              {{ t('ecran.console-objets.decoder-cette-charge') }}
            </button>
          </div>
        </details>

        @if (service.simulation(); as trame) {
          <p class="charge">
            <span class="charge__intitule">{{ t('ecran.console-objets.trame-emise') }}</span>
            <code>{{ trame.chargeHexadecimale ?? apercuDesChamps(trame.champs) }}</code>
          </p>
        }

        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (service.resultat(); as resultat) {
          @if (resultat.decodee) {
            <div class="verdict verdict--reussi">
              <strong>{{ t('ecran.console-objets.trame-comprise') }}</strong>
              {{ t('ecran.console-objets.decodee-comme', { libelleFormat: resultat.libelleFormat }) }}
            </div>

            <div class="tableau-defilant">
              <table>
                <caption class="ts-lecteur-ecran">{{ t('ecran.console-objets.mesures-extraites-de-la-trame') }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.console-objets.mesure') }}</th>
                    <th scope="col">{{ t('ecran.console-objets.valeur') }}</th>
                    <th scope="col">{{ t('ecran.console-objets.code-loinc') }}</th>
                    <th scope="col">{{ t('ecran.console-objets.heure-de-prise') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (lecture of resultat.lectures; track lecture.parametre) {
                    <tr>
                      <td>{{ lecture.libelleParametre }}</td>
                      <td class="ts-chiffres">{{ lecture.valeur }} {{ lecture.unite }}</td>
                      <td class="ts-chiffres">{{ lecture.codeLoinc || '—' }}</td>
                      <td>{{ lecture.priseA | date: 'medium' }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <div class="verdict verdict--echoue">
              <strong>{{ t('ecran.console-objets.trame-non-comprise') }}</strong>
              <span>{{ resultat.motifDEchec }}</span>
            </div>
            <p class="precision">
              {{ t('ecran.console-objets.rien-n-a-ete-enregistre-verifiez-que-le-modele') }}
            </p>
          }
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-service">
      <div class="ts-carte__entete">
        <h2 id="titre-service">{{ t('ecran.console-objets.3-mettre-l-appareil-en-service') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (!peutMettreEnService()) {
          <p class="vide">
            {{ t('ecran.console-objets.eprouver-un-appareil-et-le-mettre-en-service') }}
          </p>
        } @else if (!service.essaiConcluant()) {
          <p class="vide">
            {{ t('ecran.console-objets.eprouvez-d-abord-une-trame-entrer-au-parc') }}
          </p>
        } @else {
          <p class="precision">
            {{ t('ecran.console-objets.l-appareil-entre-a-l-inventaire-et-devient') }}
          </p>
          <div class="rangee">
            <label class="ts-champ">
              <span class="ts-champ__intitule">{{ t('ecran.console-objets.numero-de-serie') }}</span>
              <input
                class="ts-champ__controle"
                [value]="numeroDeSerie()"
                (input)="numeroDeSerie.set($any($event.target).value)"
                [attr.placeholder]="t('ecran.console-objets.oxy-2026-0042')"
                spellcheck="false"
              />
            </label>
            <button
              type="button"
              class="ts-bouton ts-bouton--principal"
              [disabled]="!numeroDeSerie().trim()"
              (click)="mettreEnService()"
            >
              {{ t('ecran.console-objets.entrer-au-parc') }}
            </button>
          </div>
          @if (misEnService()) {
            <p class="verdict verdict--reussi">
              <strong>{{ t('ecran.console-objets.pret-a-etre-apparie') }}</strong>
              {{ t('ecran.console-objets.l-appairage-a-une-personne-suivie-se-pose') }}
              <a routerLink="/objets-connectes">{{ t('ecran.console-objets.objets-connectes') }}</a>.
            </p>
          }
        }
      </div>
    </section>
  `,
  styles: `
    .bloc {
      margin-bottom: var(--ts-espace-5);
    }

    .rangee {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    .rangee .ts-champ {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .fiche {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin: var(--ts-espace-4) 0 0;
    }

    .fiche dt {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .fiche dd {
      margin: 0;
      font-weight: var(--ts-graisse-moyenne);
    }

    .charge {
      margin: var(--ts-espace-4) 0 0;
      overflow-wrap: anywhere;
    }

    .charge__intitule {
      display: block;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .verdict {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin: var(--ts-espace-4) 0;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border-left: 3px solid var(--ts-bordure);
      border-radius: 0 var(--ts-rayon-s) var(--ts-rayon-s) 0;
      background: var(--ts-surface-attenuee);
    }

    /* Le mot précède la couleur : « comprise » ou « non comprise » se lit sans distinguer les
       teintes, ce qu'un daltonien ne fait pas. */
    .verdict--reussi {
      border-left-color: var(--ts-succes);
    }

    .verdict--echoue {
      border-left-color: var(--ts-urgente);
    }

    .repli {
      margin: var(--ts-espace-4) 0;
    }

    .repli summary {
      min-height: var(--ts-cible-min);
      display: flex;
      align-items: center;
      cursor: pointer;
    }

    .precision,
    .vide {
      margin: var(--ts-espace-2) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }
  `,
})
export class ConsoleObjets implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_CONSOLE_OBJETS);
  protected readonly service = inject(ServiceConsole);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly modeleChoisi = signal('');
  protected readonly valeur = signal(94);
  protected readonly chargeSaisie = signal('');
  protected readonly numeroDeSerie = signal('');
  protected readonly misEnService = signal(false);

  /**
   * Mettre en service, c'est entrer au parc : le geste se décide par la permission que le serveur
   * exige, {@code objets-connectes.parc.gerer} ({@code GererLeParc.entrerEnParc}).
   *
   * <p>La console est ouverte plus largement que le parc : l'administration des accès, l'intervenante
   * et le pilotage y éprouvent un appareil — le banc ne touche à aucun dossier — sans pouvoir engager
   * l'inventaire. Leur offrir le bouton produisait un refus du serveur sur un geste que l'écran avait
   * proposé, et on y lisait une application cassée plutôt qu'une portée d'habilitation.
   *
   * <p>Décider par le seul rôle du magasin (DYN-09) refusait à l'inverse le bouton à un rôle
   * personnalisé qui porte la permission. Le rôle de départ ne tranche plus que si la session ne
   * rend pas de permissions, comme côté serveur.
   */
  protected readonly peutMettreEnService = computed(() =>
    this.contexte.possedeLaPermission('objets-connectes.parc.gerer', 'ROLE_TS_PARC'),
  );

  protected readonly modele = computed(() =>
    this.service.modeles().find((candidat) => candidat.code === this.modeleChoisi()),
  );

  /** Ce que le lecteur d'écran annonce : un verdict coloré ne s'entend pas. */
  protected readonly annonce = computed(() => {
    const resultat = this.service.resultat();
    if (!resultat) {
      return '';
    }
    return resultat.decodee
      ? this.t('ecran.console-objets.trame-comprise-mesure-s-extraite', { lectures: resultat.lectures.length })
      : this.t('ecran.console-objets.trame-non-comprise-2', { motifDEchec: resultat.motifDEchec ?? '' });
  });

  ngOnInit(): void {
    void this.service.chargerLesModeles();
  }

  protected choisirLeModele(code: string): void {
    this.modeleChoisi.set(code);
    this.misEnService.set(false);
  }

  protected async eprouver(): Promise<void> {
    this.misEnService.set(false);
    await this.service.eprouver(this.modeleChoisi(), this.valeur());
  }

  protected async eprouverLaCharge(): Promise<void> {
    this.misEnService.set(false);
    await this.service.eprouverUneCharge(this.modeleChoisi(), this.chargeSaisie());
  }

  protected async mettreEnService(): Promise<void> {
    const choisi = this.modele();
    if (!choisi) {
      return;
    }
    const entre = await this.service.mettreEnService(
      this.numeroDeSerie().trim(),
      choisi.famille,
      choisi.modele,
    );
    this.misEnService.set(entre);
  }

  protected apercuDesChamps(champs: Record<string, string> | null | undefined): string {
    return champs ? JSON.stringify(champs) : '—';
  }
}

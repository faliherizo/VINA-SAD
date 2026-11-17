import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ServiceConsole } from './service-console';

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
  imports: [DatePipe, RouterLink],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Console d'essai</h1>
        <p class="ts-entete-page__precision">
          Éprouver un appareil sans toucher au dossier de personne : la charge passe par le décodeur
          de production, et rien n'est enregistré. La mise en service vient après, si la mesure
          ressort juste. Le chemin technique complet est décrit dans
          <a routerLink="/integration">Connecter un appareil</a>.
        </p>
      </div>
    </header>

    <section class="ts-carte bloc" aria-labelledby="titre-choix">
      <div class="ts-carte__entete">
        <h2 id="titre-choix">1 · Choisir le modèle à éprouver</h2>
      </div>
      <div class="ts-carte__corps">
        <!--
          Association explicite « for »/« id », non un « label » enveloppant.
          Enveloppé, le nom accessible d'une liste déroulante absorbe le texte de toutes ses
          options : un lecteur d'écran annonce alors le catalogue entier en guise d'intitulé.
        -->
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="modele-a-eprouver">Modèle</label>
          <select
            id="modele-a-eprouver"
            class="ts-champ__controle"
            [value]="modeleChoisi()"
            (change)="choisirLeModele($any($event.target).value)"
          >
            <option value="">Choisir…</option>
            @for (modele of service.modeles(); track modele.code) {
              <option [value]="modele.code">
                {{ modele.fabricant }} {{ modele.modele }} — {{ modele.libelleFamille }}
              </option>
            }
          </select>
        </div>

        @if (modele(); as choisi) {
          <dl class="fiche">
            <div><dt>Protocole</dt><dd>{{ choisi.libelleProtocole }}</dd></div>
            <div><dt>Format de trame</dt><dd>{{ choisi.libelleFormat }}</dd></div>
            <div>
              <dt>Passerelle</dt>
              <dd>{{ choisi.exigeUnePasserelle ? 'Requise' : 'Non requise' }}</dd>
            </div>
            <div>
              <dt>Mesures attendues</dt>
              <dd>{{ choisi.parametresRecueillis.join(', ') || '—' }}</dd>
            </div>
          </dl>
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-essai">
      <div class="ts-carte__entete">
        <h2 id="titre-essai">2 · Émettre une trame et lire ce que la plateforme comprend</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="rangee">
          <label class="ts-champ">
            <span class="ts-champ__intitule">Valeur à simuler</span>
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
            Émettre une trame simulée
          </button>
        </div>

        <details class="repli">
          <summary>Soumettre une charge relevée sur le terrain</summary>
          <p class="precision">
            Celle qu'un fabricant a fournie, ou qu'on a captée d'un appareil réel. C'est le même
            décodeur qui la lit — un banc indulgent ne rassurerait que sur lui-même.
          </p>
          <div class="rangee">
            <label class="ts-champ">
              <span class="ts-champ__intitule">Charge hexadécimale</span>
              <input
                class="ts-champ__controle"
                [value]="chargeSaisie()"
                (input)="chargeSaisie.set($any($event.target).value)"
                placeholder="015E004800EA0708150E1835"
                spellcheck="false"
              />
            </label>
            <button
              type="button"
              class="ts-bouton"
              [disabled]="!modeleChoisi() || !chargeSaisie() || service.enChargement()"
              (click)="eprouverLaCharge()"
            >
              Décoder cette charge
            </button>
          </div>
        </details>

        @if (service.simulation(); as trame) {
          <p class="charge">
            <span class="charge__intitule">Trame émise</span>
            <code>{{ trame.chargeHexadecimale ?? apercuDesChamps(trame.champs) }}</code>
          </p>
        }

        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (service.resultat(); as resultat) {
          @if (resultat.decodee) {
            <div class="verdict verdict--reussi">
              <strong>Trame comprise.</strong>
              Décodée comme « {{ resultat.libelleFormat }} ».
            </div>

            <div class="tableau-defilant">
              <table>
                <caption class="ts-lecteur-ecran">Mesures extraites de la trame</caption>
                <thead>
                  <tr>
                    <th scope="col">Mesure</th>
                    <th scope="col">Valeur</th>
                    <th scope="col">Code LOINC</th>
                    <th scope="col">Heure de prise</th>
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
              <strong>Trame non comprise.</strong>
              <span>{{ resultat.motifDEchec }}</span>
            </div>
            <p class="precision">
              Rien n'a été enregistré. Vérifiez que le modèle choisi correspond à l'appareil : c'est
              lui qui décide du décodeur, et deux modèles d'un même fabricant ne parlent pas
              toujours le même format.
            </p>
          }
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-service">
      <div class="ts-carte__entete">
        <h2 id="titre-service">3 · Mettre l'appareil en service</h2>
      </div>
      <div class="ts-carte__corps">
        @if (!peutMettreEnService()) {
          <p class="vide">
            Éprouver un appareil et le mettre en service sont deux gestes distincts : le premier
            ne touche à rien, le second engage l'inventaire. Votre habilitation ouvre le banc
            d'essai, non le parc — la mise en service revient au magasin.
          </p>
        } @else if (!service.essaiConcluant()) {
          <p class="vide">
            Éprouvez d'abord une trame. Entrer au parc un appareil dont on n'a pas vu la mesure
            ressortir revient à le tenir pour bon sans l'avoir vérifié — et le défaut se
            découvrirait au domicile de quelqu'un.
          </p>
        } @else {
          <p class="precision">
            L'appareil entre à l'inventaire et devient disponible pour un appairage. C'est
            l'appairage, posé plus tard, qui le rattachera à une personne — jamais l'appareil
            lui-même.
          </p>
          <div class="rangee">
            <label class="ts-champ">
              <span class="ts-champ__intitule">Numéro de série</span>
              <input
                class="ts-champ__controle"
                [value]="numeroDeSerie()"
                (input)="numeroDeSerie.set($any($event.target).value)"
                placeholder="OXY-2026-0042"
                spellcheck="false"
              />
            </label>
            <button
              type="button"
              class="ts-bouton ts-bouton--principal"
              [disabled]="!numeroDeSerie().trim()"
              (click)="mettreEnService()"
            >
              Entrer au parc
            </button>
          </div>
          @if (misEnService()) {
            <p class="verdict verdict--reussi">
              <strong>Prêt à être apparié.</strong>
              L'appairage à une personne suivie se pose à l'écran
              <a routerLink="/objets-connectes">Objets connectés</a>.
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
  protected readonly service = inject(ServiceConsole);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly modeleChoisi = signal('');
  protected readonly valeur = signal(94);
  protected readonly chargeSaisie = signal('');
  protected readonly numeroDeSerie = signal('');
  protected readonly misEnService = signal(false);

  /**
   * Entrer un appareil à l'inventaire relève du parc, non du banc.
   *
   * <p>La console est ouverte plus largement qu'il ne l'est : l'administration des accès peut
   * éprouver un appareil — le banc ne touche à aucun dossier — sans pouvoir engager l'inventaire.
   * Lui offrir le bouton produirait un refus du serveur sur un geste que l'écran a proposé.
   */
  /**
   * Mettre en service, c'est entrer au parc — et cela n'appartient qu'au magasin.
   *
   * <p>L'écran l'ouvrait à l'intervenante et au pilote clinique, que le cas d'utilisation
   * {@code GererLeParc.entrerEnParc} refuse : il exige {@code ROLE_TS_PARC} seul. Une infirmière
   * remplissait donc le formulaire, l'envoyait, et lisait « Rôle requis absent du contexte
   * d'autorisation ». On y lit une application cassée, non une portée d'habilitation.
   *
   * <p>Le message qui prend la place du formulaire existait déjà et disait juste : il ne
   * s'affichait simplement jamais à ceux qu'il concernait.
   */
  protected readonly peutMettreEnService = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_PARC'),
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
      ? `Trame comprise : ${resultat.lectures.length} mesure(s) extraite(s).`
      : `Trame non comprise. ${resultat.motifDEchec ?? ''}`;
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

import { ChangeDetectionStrategy, Component, ElementRef, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DEMANDE_D_ACCES } from './libelles-demande-d-acces';
import { EtablissementOuvert, ServiceDemandeDAcces, motifDEchec } from './service-demande-d-acces';

/** Les champs de la demande, dans l'ordre où l'écran les présente — et où le focus va au premier fautif. */
export const CHAMPS = ['etablissement', 'prenom', 'nom', 'dateDeNaissance', 'courriel', 'accord'] as const;
export type Champ = (typeof CHAMPS)[number];

type Valeurs = Record<Exclude<Champ, 'accord'>, string> & { accord: boolean };

const MESSAGES: Record<Champ, keyof typeof LIBELLES_DEMANDE_D_ACCES> = {
  etablissement: 'ecran.connexion.demande-d-acces.erreur.etablissement',
  prenom: 'ecran.connexion.demande-d-acces.erreur.prenom',
  nom: 'ecran.connexion.demande-d-acces.erreur.nom',
  dateDeNaissance: 'ecran.connexion.demande-d-acces.erreur.date-de-naissance',
  courriel: 'ecran.connexion.demande-d-acces.erreur.courriel',
  accord: 'ecran.connexion.demande-d-acces.erreur.accord',
};

const COURRIEL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Le jour d'aujourd'hui, « AAAA-MM-JJ », au fuseau du navigateur : une naissance le précède. */
export function aujourdHui(maintenant = new Date()): string {
  const mois = String(maintenant.getMonth() + 1).padStart(2, '0');
  return `${maintenant.getFullYear()}-${mois}-${String(maintenant.getDate()).padStart(2, '0')}`;
}

/** Les champs fautifs d'une saisie, dans l'ordre de l'écran. */
export function champsFautifs(valeurs: Valeurs, jour = aujourdHui()): readonly Champ[] {
  const valide: Record<Champ, boolean> = {
    etablissement: valeurs.etablissement !== '',
    prenom: valeurs.prenom.trim() !== '',
    nom: valeurs.nom.trim() !== '',
    dateDeNaissance: valeurs.dateDeNaissance !== '' && valeurs.dateDeNaissance < jour,
    courriel: COURRIEL.test(valeurs.courriel.trim()),
    accord: valeurs.accord,
  };
  return CHAMPS.filter((champ) => !valide[champ]);
}

/**
 * « Demander l'accès au portail » (US-650, ADR-0244) : l'usager demande lui-même l'ouverture de son compte.
 *
 * <p>Écran public, comme la connexion. La demande n'ouvre aucun compte et l'écran ne dit jamais si une fiche
 * concorde : la confirmation est la même dans tous les cas (anti-énumération). L'accord explicite se donne par une
 * case décochée au départ. Le défi anti-robot est une preuve de travail que le navigateur calcule seul : aucun
 * casse-tête à voir ni à entendre. Un champ piège, hors de l'écran et inatteignable, reste vide pour une personne.
 *
 * <p>Les erreurs se disent champ par champ, liées au champ (`aria-describedby`), et le focus va au premier fautif.
 */
@Component({
  selector: 'ts-demande-d-acces',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <main class="page" id="contenu">
      <section class="carte" aria-labelledby="titre-demande">
        <h1 id="titre-demande" tabindex="-1">{{ t(recue() ? 'ecran.connexion.demande-d-acces.recue.titre' : texte('titre')) }}</h1>

        @if (recue()) {
          <p class="confirmation" role="status">{{ t(texte('recue')) }}</p>
          <p class="explication">{{ t(texte('recue.aide')) }}</p>
          <a class="ts-bouton ts-bouton--principal" routerLink="/connexion">{{ t('ecran.connexion.demande-d-acces.retour') }}</a>
        } @else {
          <p class="explication">{{ t(texte('introduction')) }}</p>
          <p class="explication">{{ t('ecran.connexion.demande-d-acces.obligatoires') }}</p>

          @if (fautifs().length > 0) {
            <p class="echec" role="alert">{{ t('ecran.connexion.demande-d-acces.erreurs') }}</p>
          }

          <form class="formulaire" novalidate (submit)="$event.preventDefault(); envoyer()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="demande-etablissement">{{ t('ecran.connexion.demande-d-acces.etablissement') }}</label>
              <select id="demande-etablissement" name="etablissement" class="ts-champ__controle" required
                      [attr.aria-invalid]="enErreur('etablissement') ? 'true' : null"
                      [attr.aria-describedby]="decrit('etablissement')"
                      (change)="saisir('etablissement', $event)">
                <option value="" [selected]="valeurs().etablissement === ''">{{ t('ecran.connexion.demande-d-acces.etablissement.choisir') }}</option>
                @for (etablissement of etablissements() ?? []; track etablissement.code) {
                  <option [value]="etablissement.code" [selected]="valeurs().etablissement === etablissement.code">{{ etablissement.nom }}</option>
                }
              </select>
              @if (listeIndisponible()) {
                <p class="ts-champ__aide">{{ t('ecran.connexion.demande-d-acces.etablissements-indisponibles') }}</p>
              }
              @if (enErreur('etablissement')) {
                <p class="ts-champ__aide ts-champ__aide--erreur" id="demande-etablissement-erreur">{{ message('etablissement') }}</p>
              }
            </div>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="demande-prenom">{{ t('ecran.connexion.demande-d-acces.prenom') }}</label>
              <input id="demande-prenom" name="prenom" class="ts-champ__controle" autocomplete="given-name" maxlength="100" required
                     [attr.aria-invalid]="enErreur('prenom') ? 'true' : null" [attr.aria-describedby]="decrit('prenom')"
                     [value]="valeurs().prenom" (input)="saisir('prenom', $event)" />
              @if (enErreur('prenom')) {
                <p class="ts-champ__aide ts-champ__aide--erreur" id="demande-prenom-erreur">{{ message('prenom') }}</p>
              }
            </div>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="demande-nom">{{ t('ecran.connexion.demande-d-acces.nom') }}</label>
              <input id="demande-nom" name="nom" class="ts-champ__controle" autocomplete="family-name" maxlength="100" required
                     [attr.aria-invalid]="enErreur('nom') ? 'true' : null" [attr.aria-describedby]="decrit('nom')"
                     [value]="valeurs().nom" (input)="saisir('nom', $event)" />
              @if (enErreur('nom')) {
                <p class="ts-champ__aide ts-champ__aide--erreur" id="demande-nom-erreur">{{ message('nom') }}</p>
              }
            </div>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="demande-dateDeNaissance">{{ t('ecran.connexion.demande-d-acces.date-de-naissance') }}</label>
              <input id="demande-dateDeNaissance" name="dateDeNaissance" type="date" class="ts-champ__controle" required
                     autocomplete="bday" [max]="jour"
                     [attr.aria-invalid]="enErreur('dateDeNaissance') ? 'true' : null" [attr.aria-describedby]="decrit('dateDeNaissance')"
                     [value]="valeurs().dateDeNaissance" (input)="saisir('dateDeNaissance', $event)" />
              @if (enErreur('dateDeNaissance')) {
                <p class="ts-champ__aide ts-champ__aide--erreur" id="demande-dateDeNaissance-erreur">{{ message('dateDeNaissance') }}</p>
              }
            </div>

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="demande-courriel">{{ t('ecran.connexion.demande-d-acces.courriel') }}</label>
              <input id="demande-courriel" name="courriel" type="email" class="ts-champ__controle" autocomplete="email" maxlength="254" required
                     spellcheck="false" autocapitalize="none"
                     [attr.aria-invalid]="enErreur('courriel') ? 'true' : null" [attr.aria-describedby]="decrit('courriel', 'demande-courriel-aide')"
                     [value]="valeurs().courriel" (input)="saisir('courriel', $event)" />
              <p class="ts-champ__aide" id="demande-courriel-aide">{{ t('ecran.connexion.demande-d-acces.courriel.aide') }}</p>
              @if (enErreur('courriel')) {
                <p class="ts-champ__aide ts-champ__aide--erreur" id="demande-courriel-erreur">{{ message('courriel') }}</p>
              }
            </div>

            <div class="accord">
              <input id="demande-accord" name="accord" type="checkbox" class="accord__case" required
                     [checked]="valeurs().accord"
                     [attr.aria-invalid]="enErreur('accord') ? 'true' : null" [attr.aria-describedby]="decrit('accord', 'demande-accord-aide')"
                     (change)="cocher($event)" />
              <label class="accord__libelle" for="demande-accord">{{ t('ecran.connexion.demande-d-acces.accord') }}</label>
              <p class="ts-champ__aide accord__aide" id="demande-accord-aide">{{ t('ecran.connexion.demande-d-acces.accord.aide') }}</p>
              @if (enErreur('accord')) {
                <p class="ts-champ__aide ts-champ__aide--erreur accord__aide" id="demande-accord-erreur">{{ message('accord') }}</p>
              }
            </div>

            <!-- Champ piège : hors de l'écran, retiré de l'arbre d'accessibilité et de la tabulation. -->
            <div class="piege" aria-hidden="true" inert>
              <label for="demande-site-web">{{ t('ecran.connexion.demande-d-acces.site-web') }}</label>
              <input id="demande-site-web" name="siteWeb" type="text" tabindex="-1" autocomplete="off"
                     [value]="siteWeb()" (input)="piege($event)" />
            </div>

            @if (enCours()) {
              <p class="explication" role="status">{{ t('ecran.connexion.demande-d-acces.verification') }}</p>
            }
            @if (echec()) {
              <p class="echec" role="alert">{{ echec() }}</p>
            }

            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="enCours()">
              {{ t(enCours() ? 'ecran.connexion.demande-d-acces.envoi-en-cours' : 'ecran.connexion.demande-d-acces.envoyer') }}
            </button>
          </form>
        }
      </section>
    </main>
  `,
  styles: `
    .page {
      display: flex;
      justify-content: center;
      padding: var(--ts-espace-5);
      background: var(--ts-fond);
    }

    .carte {
      position: relative;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      width: 100%;
      max-width: 40rem;
      padding: var(--ts-espace-6);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    /* Fenêtre compacte (ADR-0195) : la coquille borde déjà le contenu, sans carte ni double marge. */
    @media (max-width: 37.4999rem) {
      .page {
        padding: 0;
      }

      .carte {
        padding: 0;
        background: none;
        border: none;
      }
    }

    h1,
    p {
      margin: 0;
    }

    h1 {
      font-size: var(--ts-taille-l);
    }

    .explication {
      color: var(--ts-texte-attenue);
      max-width: 65ch;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    /* Cibles confortables : un écran public, souvent lu par une personne âgée (WCAG 2.5.8, portée à 44 px). */
    .ts-champ__controle,
    .ts-bouton {
      min-height: 44px;
    }

    .ts-bouton {
      align-self: flex-start;
      display: inline-flex;
      align-items: center;
    }

    .accord {
      display: grid;
      grid-template-columns: 44px minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-2);
      align-items: start;
    }

    .accord__case {
      width: 44px;
      height: 44px;
      margin: 0;
      accent-color: var(--ts-accent);
    }

    .accord__libelle {
      align-self: center;
      font-weight: var(--ts-graisse-moyenne);
    }

    .accord__aide {
      grid-column: 2;
    }

    /* Hors de l'écran, non masqué par display : un robot qui remplit tout le remplit aussi. */
    .piege {
      position: absolute;
      left: -10000px;
      top: auto;
      width: 1px;
      height: 1px;
      overflow: hidden;
    }

    /* Hors de l'écran, mais mesuré comme les autres : il ne doit pas passer pour une cible trop petite. */
    .piege input {
      min-height: 44px;
    }

    .echec {
      padding: var(--ts-espace-3);
      color: var(--ts-critique);
      background: var(--ts-critique-fond);
      border-radius: var(--ts-rayon-m);
    }

    .confirmation {
      padding: var(--ts-espace-3);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
    }
  `,
})
export class DemandeDAcces implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_DEMANDE_D_ACCES);
  protected readonly message = (champ: Champ) => this.t(MESSAGES[champ]);
  private readonly libelles = inject(LibellesDeLInterface);
  private readonly service = inject(ServiceDemandeDAcces);
  private readonly route = inject(ActivatedRoute);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly etablissements = signal<readonly EtablissementOuvert[] | null>(null);
  protected readonly listeIndisponible = signal(false);
  protected readonly valeurs = signal<Valeurs>({
    etablissement: '', prenom: '', nom: '', dateDeNaissance: '', courriel: '', accord: false,
  });
  protected readonly siteWeb = signal('');
  protected readonly fautifs = signal<readonly Champ[]>([]);
  protected readonly enCours = signal(false);
  protected readonly echec = signal<string | null>(null);
  protected readonly recue = signal(false);
  protected readonly jour = aujourdHui();
  /**
   * US-645 : « Mot de passe oublié » passe par la même demande, le même point d'entrée et la même réponse (aucun indice
   * sur l'existence d'un compte, ADR-0244); seuls le titre et les explications changent.
   */
  private readonly oubli = this.route.snapshot.data?.['oubli'] === true;

  /** La clé du texte propre au parcours : la demande d'accès, ou le mot de passe oublié. */
  protected texte(partie: 'titre' | 'introduction' | 'recue' | 'recue.aide'): keyof typeof LIBELLES_DEMANDE_D_ACCES {
    return this.oubli ? `ecran.connexion.mot-de-passe-oublie.${partie}` : `ecran.connexion.demande-d-acces.${partie}`;
  }

  ngOnInit(): void {
    void this.libelles.chargerAvantConnexion();
    void this.chargerLesEtablissements();
  }

  protected enErreur(champ: Champ): boolean {
    return this.fautifs().includes(champ);
  }

  protected decrit(champ: Champ, aide?: string): string | null {
    const ids = [aide, this.enErreur(champ) ? `demande-${champ}-erreur` : undefined].filter(Boolean);
    return ids.length > 0 ? ids.join(' ') : null;
  }

  protected saisir(champ: Exclude<Champ, 'accord'>, evenement: Event): void {
    const valeur = (evenement.target as HTMLInputElement | HTMLSelectElement).value;
    this.valeurs.update((avant) => ({ ...avant, [champ]: valeur }));
  }

  protected cocher(evenement: Event): void {
    const accord = (evenement.target as HTMLInputElement).checked;
    this.valeurs.update((avant) => ({ ...avant, accord }));
  }

  protected piege(evenement: Event): void {
    this.siteWeb.set((evenement.target as HTMLInputElement).value);
  }

  protected async envoyer(): Promise<void> {
    const fautifs = champsFautifs(this.valeurs(), this.jour);
    this.fautifs.set(fautifs);
    this.echec.set(null);
    if (fautifs.length > 0) {
      this.focaliser(fautifs[0]);
      return;
    }
    await this.deposer();
  }

  private async deposer(): Promise<void> {
    this.enCours.set(true);
    try {
      await this.service.deposer(this.saisie());
      this.recue.set(true);
    } catch (erreur) {
      this.echec.set(this.messageDEchec(erreur));
    } finally {
      this.enCours.set(false);
    }
  }

  private saisie() {
    const valeurs = this.valeurs();
    return {
      ...valeurs,
      prenom: valeurs.prenom.trim(),
      nom: valeurs.nom.trim(),
      courriel: valeurs.courriel.trim(),
      langue: this.libelles.langueChoisie() === 'en' ? ('en-CA' as const) : ('fr-CA' as const),
      siteWeb: this.siteWeb(),
    };
  }

  private messageDEchec(erreur: unknown): string {
    switch (motifDEchec(erreur)) {
      case 'saisie':
        return this.t('ecran.connexion.demande-d-acces.refus-saisie');
      case 'trop-d-essais':
        return this.t('ecran.connexion.demande-d-acces.trop-d-essais');
      default:
        return this.t('ecran.connexion.demande-d-acces.injoignable');
    }
  }

  private focaliser(champ: Champ): void {
    queueMicrotask(() => this.hote.nativeElement.querySelector<HTMLElement>(`#demande-${champ}`)?.focus());
  }

  private async chargerLesEtablissements(): Promise<void> {
    try {
      const liste = await this.service.etablissements();
      this.etablissements.set(liste);
      this.preselectionner(liste);
    } catch {
      this.listeIndisponible.set(true);
    }
  }

  /** Le code de l'adresse (`?etablissement=…`, lien du site de l'établissement), ou l'unique établissement. */
  private preselectionner(liste: readonly EtablissementOuvert[]): void {
    const demande = this.route.snapshot.queryParamMap.get('etablissement');
    const retenu = liste.find((etablissement) => etablissement.code === demande) ?? (liste.length === 1 ? liste[0] : null);
    if (retenu) {
      this.valeurs.update((avant) => ({ ...avant, etablissement: retenu.code }));
    }
  }
}

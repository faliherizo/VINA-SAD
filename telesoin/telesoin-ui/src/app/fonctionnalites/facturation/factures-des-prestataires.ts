import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { GrilleTarifaire } from './grille-tarifaire';
import { LIBELLES_DES_FACTURES_DES_PRESTATAIRES } from './libelles-des-factures';
import { TAILLE_MAXIMALE, fichierEnBase64 } from './modele-de-format';
import { DetailDuPartenaire, Partenaire, ServicePartenaires } from '../partenaires/service-partenaires';
import { LIBELLES_FACTURES_DES_PRESTATAIRES } from './libelles-factures-des-prestataires';
import { regionDuDocument } from '../../noyau/formats-regionaux';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

export interface VueTarif {
  readonly identifiant: string;
  readonly entente: string;
  readonly service: string;
  readonly unite: 'HEURE' | 'VISITE';
  readonly prixEnCents: number;
  readonly du: string;
  readonly au: string | null;
}

export interface VueLigne {
  readonly rang: number;
  readonly nam: string;
  readonly jour: string;
  readonly service: string;
  readonly quantite: string;
  readonly montantEnCents: number;
  readonly montantAttenduEnCents?: number | null;
  readonly ecarts: readonly string[];
  readonly libellesDEcarts: readonly string[];
}

export interface VueFacture {
  readonly identifiant: string;
  readonly partenaire: string;
  readonly numero: string;
  readonly du: string;
  readonly au: string;
  readonly recueLe: string;
  readonly montantEnCents: number;
  readonly montantEnEcartEnCents: number;
  readonly lignesEnEcart: number;
  readonly lignes: number;
  readonly decision: 'APPROUVEE' | 'CONTESTEE' | null;
  readonly motif: string | null;
  readonly decideePar: string | null;
  readonly detail: readonly VueLigne[];
}

/**
 * La clé de libellé de chaque écart d'une ligne (critère 9.1) : traduite à l'écran, comme le reste de la page. Un écart
 * que l'interface ne connaît pas encore garde le libellé que le serveur a rendu.
 */
const CLES_DES_ECARTS: Readonly<Partial<Record<string, keyof typeof LIBELLES_FACTURES_DES_PRESTATAIRES>>> = {
  USAGER_INCONNU: 'ecran.factures-des-prestataires.ecart-usager-inconnu',
  SERVICE_INCONNU: 'ecran.factures-des-prestataires.ecart-service-inconnu',
  HORS_ENTENTE: 'ecran.factures-des-prestataires.ecart-hors-entente',
  NON_AUTORISE: 'ecran.factures-des-prestataires.ecart-non-autorise',
  NON_REALISE: 'ecran.factures-des-prestataires.ecart-non-realise',
  REALISE_HORS_MANDAT: 'ecran.factures-des-prestataires.ecart-realise-hors-mandat',
  QUANTITE_EXCEDENTAIRE: 'ecran.factures-des-prestataires.ecart-quantite-excedentaire',
  TARIF_ABSENT: 'ecran.factures-des-prestataires.ecart-tarif-absent',
  MONTANT_HORS_TARIF: 'ecran.factures-des-prestataires.ecart-montant-hors-tarif',
  UNITE_DIFFERENTE: 'ecran.factures-des-prestataires.ecart-unite-differente',
  EN_DOUBLE: 'ecran.factures-des-prestataires.ecart-en-double',
};

/** Le format qui lira les factures du prestataire; sans version, le format livré (ADR-0110). */
export interface VueFormatEnVigueur {
  readonly nom: string;
  readonly version?: number | null;
}


/** Un montant en cents, en dollars canadiens : « 52,50 $ ». */
export function enDollars(cents: number | null | undefined): string {
  return cents == null ? '—' : new Intl.NumberFormat(regionDuDocument(), { style: 'currency', currency: 'CAD' }).format(cents / 100);
}

/**
 * Factures des prestataires (critère 9.1, ADR-0067) : les tarifs des ententes, l'import d'une facture au format
 * en vigueur (ADR-0110), son rapprochement ligne à ligne avec l'autorisé et le réalisé — chaque écart dit en clair —, et sa décision motivée.
 */
@Component({
  selector: 'ts-factures-des-prestataires',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, GrilleTarifaire],
  template: `
    @if (!integree()) {
      <h1>{{ t('ecran.factures-des-prestataires.factures-des-prestataires') }}</h1>
    }
    <p class="introduction">
      {{ t('ecran.factures-des-prestataires.chaque-ligne-facturee-est-rapprochee') }}
    </p>

    <section class="ts-carte" aria-labelledby="titre-prestataire">
      <div class="ts-carte__entete"><h2 id="titre-prestataire">{{ t('ecran.factures-des-prestataires.choix-du-prestataire') }}</h2></div>
      <div class="ts-carte__corps grille">
        <div class="ts-champ">
          <label class="ts-champ__intitule" for="facturation-partenaire">{{ t('ecran.factures-des-prestataires.prestataire') }}</label>
          <select id="facturation-partenaire" class="ts-champ__controle" (change)="choisir($any($event.target).value)">
            <option value="">{{ t('ecran.factures-des-prestataires.choisir') }}</option>
            @for (partenaire of partenaires(); track partenaire.identifiant) {
              <option [value]="partenaire.identifiant">{{ partenaire.fiche.nom }}</option>
            }
          </select>
        </div>
      </div>
    </section>

    @if (detail(); as d) {
      <section class="ts-carte" aria-labelledby="titre-tarifs">
        <div class="ts-carte__entete"><h2 id="titre-tarifs">{{ t('ecran.factures-des-prestataires.tarifs-des-ententes') }}</h2></div>
        <div class="ts-carte__corps">
          @if (tarifs().length === 0) {
            <p role="status">{{ t('ecran.factures-des-prestataires.aucun-tarif-chaque-ligne-facturee-sera') }}</p>
          }
          <ul class="tarifs" role="list">
            @for (tarif of tarifs(); track tarif.identifiant) {
              <li>{{ t(tarif.unite === 'HEURE' ? 'ecran.factures-des-prestataires.par-heure' : 'ecran.factures-des-prestataires.par-visite', { nomDuService: nomDuService(tarif.service), dollars: dollars(tarif.prixEnCents), du: tarif.du, au: tarif.au ? (' ' + t('ecran.factures-des-prestataires.au', { au: tarif.au })) : '' }) }}</li>
            }
          </ul>
          <form class="grille" (submit)="$event.preventDefault(); ajouterUnTarif()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="tarif-entente">{{ t('ecran.factures-des-prestataires.entente') }}</label>
              <select id="tarif-entente" class="ts-champ__controle" (change)="entente.set($any($event.target).value)">
                <option value="">{{ t('ecran.factures-des-prestataires.choisir') }}</option>
                @for (uneEntente of d.ententes; track uneEntente.identifiant) {
                  <option [value]="uneEntente.identifiant">{{ uneEntente.reference }}</option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="tarif-service">{{ t('ecran.factures-des-prestataires.service') }}</label>
              <select id="tarif-service" class="ts-champ__controle" (change)="service.set($any($event.target).value)">
                <option value="">{{ t('ecran.factures-des-prestataires.choisir') }}</option>
                @for (unService of servicesDeLEntente(); track unService.identifiant) {
                  <option [value]="unService.identifiant">{{ unService.libelle }}</option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="tarif-unite">{{ t('ecran.factures-des-prestataires.unite') }}</label>
              <select id="tarif-unite" class="ts-champ__controle" (change)="unite.set($any($event.target).value)">
                <option value="HEURE">{{ t('ecran.factures-des-prestataires.heure') }}</option>
                <option value="VISITE">{{ t('ecran.factures-des-prestataires.visite') }}</option>
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="tarif-prix">{{ t('ecran.factures-des-prestataires.prix-unitaire') }}</label>
              <input id="tarif-prix" class="ts-champ__controle" inputmode="decimal" [value]="prix()"
                     (input)="prix.set($any($event.target).value)" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="tarif-du">{{ t('ecran.factures-des-prestataires.a-compter') }}</label>
              <input id="tarif-du" type="date" class="ts-champ__controle" [value]="tarifDu()"
                     (input)="tarifDu.set($any($event.target).value)" />
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton" [disabled]="!entente() || !service() || !prixEnCents() || !tarifDu()">
                {{ t('ecran.factures-des-prestataires.ajouter-le-tarif') }}
              </button>
            </div>
          </form>
          <ts-grille-tarifaire [partenaire]="partenaire()" (appliquee)="rechargerLesTarifs()" />
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-import">
        <div class="ts-carte__entete"><h2 id="titre-import">{{ t('ecran.factures-des-prestataires.importer-une-facture') }}</h2></div>
        <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); importer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="facture-numero">{{ t('ecran.factures-des-prestataires.numero-de-la-facture') }}</label>
            <input id="facture-numero" class="ts-champ__controle" maxlength="60" [value]="numero()"
                   (input)="numero.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="facture-du">{{ t('ecran.factures-des-prestataires.periode') }}</label>
            <input id="facture-du" type="date" class="ts-champ__controle" [value]="du()"
                   (input)="du.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="facture-au">{{ t('ecran.factures-des-prestataires.au-2') }}</label>
            <input id="facture-au" type="date" class="ts-champ__controle" [value]="au()"
                   (input)="au.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="facture-fichier">{{ t('ecran.factures-des-prestataires.fichier') }}</label>
            <input id="facture-fichier" type="file" accept=".csv,.txt,text/plain,text/csv" class="ts-champ__controle"
                   aria-describedby="facture-fichier-aide" (change)="lireLeFichier($any($event.target).files)" />
            <p id="facture-fichier-aide" class="precision">{{ aideDuFormat() }}</p>
            @if (tropGros()) {
              <p role="alert">{{ t('ecran.factures-des-prestataires.fichier.trop-gros') }}</p>
            }
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal"
                    [disabled]="!numero().trim() || !du() || !au() || !fichier()">{{ t('ecran.factures-des-prestataires.importer-et-rapprocher') }}</button>
          </div>
        </form>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-factures">
      <div class="ts-carte__entete"><h2 id="titre-factures">{{ t('ecran.factures-des-prestataires.factures-recues') }}</h2></div>
      <div class="ts-carte__corps">
        @if (factures().length === 0) {
          <p role="status">{{ t('ecran.factures-des-prestataires.aucune-facture-recue') }}</p>
        }
        <ul class="factures" role="list">
          @for (facture of pagesDesFactures.elements(); track facture.identifiant) {
            <li class="facture">
              <p class="facture__titre">
                <strong>{{ t('ecran.factures-des-prestataires.facture', { numero: facture.numero }) }}</strong>{{ t('ecran.factures-des-prestataires.du-au-ligne-s-en-ecart', { du: facture.du, au: facture.au, dollars: dollars(facture.montantEnCents), lignesEnEcart: facture.lignesEnEcart, lignes: facture.lignes, dollars2: dollars(facture.montantEnEcartEnCents), decision: facture.decision === 'APPROUVEE' ? t('ecran.factures-des-prestataires.approuvee') : t(facture.decision === 'CONTESTEE' ? 'ecran.factures-des-prestataires.contestee' : 'ecran.factures-des-prestataires.a-decider') }) }}
              </p>
              <button type="button" class="ts-bouton" (click)="ouvrir(facture)"
                      [attr.aria-expanded]="ouverte()?.identifiant === facture.identifiant">{{ t('ecran.factures-des-prestataires.detail') }}</button>
            </li>
          }
        </ul>
        <ts-pagination [pagination]="pagesDesFactures" [objet]="t('ecran.factures-des-prestataires.factures-recues')" />
      </div>
    </section>

    @if (ouverte(); as f) {
      <section class="ts-carte" aria-labelledby="titre-detail">
        <div class="ts-carte__entete"><h2 id="titre-detail">{{ t('ecran.factures-des-prestataires.facture-rapprochement', { numero: f.numero }) }}</h2></div>
        <div class="ts-carte__corps">
          <table class="tableau">
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.factures-des-prestataires.ligne') }}</th><th scope="col">{{ t('ecran.factures-des-prestataires.nam') }}</th><th scope="col">{{ t('ecran.factures-des-prestataires.jour') }}</th><th scope="col">{{ t('ecran.factures-des-prestataires.service') }}</th>
                <th scope="col">{{ t('ecran.factures-des-prestataires.quantite') }}</th><th scope="col">{{ t('ecran.factures-des-prestataires.facture-2') }}</th><th scope="col">{{ t('ecran.factures-des-prestataires.au-tarif') }}</th><th scope="col">{{ t('ecran.factures-des-prestataires.ecarts') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (ligne of f.detail; track ligne.rang) {
                <tr>
                  <td data-intitule="Ligne">{{ ligne.rang }}</td>
                  <td data-intitule="NAM">{{ ligne.nam }}</td>
                  <td data-intitule="Jour">{{ ligne.jour }}</td>
                  <td data-intitule="Service">{{ ligne.service }}</td>
                  <td data-intitule="Quantité">{{ ligne.quantite }}</td>
                  <td data-intitule="Facturé">{{ dollars(ligne.montantEnCents) }}</td>
                  <td data-intitule="Au tarif">{{ dollars(ligne.montantAttenduEnCents) }}</td>
                  <td data-intitule="Écarts">{{ ligne.ecarts.length ? ecartsEnClair(ligne) : t('ecran.factures-des-prestataires.concorde') }}</td>
                </tr>
              }
            </tbody>
          </table>
          @if (f.decision) {
            <p role="status">{{ t(f.decision === 'APPROUVEE' ? 'ecran.factures-des-prestataires.approuvee-2' : 'ecran.factures-des-prestataires.contestee-2', { decideePar: f.decideePar, motif: f.motif ? ' — ' + f.motif : '' }) }}</p>
          } @else {
            <form class="grille decision" (submit)="$event.preventDefault(); decider(f)">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="decision-issue">{{ t('ecran.factures-des-prestataires.decision') }}</label>
                <select id="decision-issue" class="ts-champ__controle" (change)="issue.set($any($event.target).value)">
                  <option value="APPROUVEE">{{ t('ecran.factures-des-prestataires.approuver') }}</option>
                  <option value="CONTESTEE">{{ t('ecran.factures-des-prestataires.contester') }}</option>
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="decision-motif">{{ t('ecran.factures-des-prestataires.motif') }}</label>
                <input id="decision-motif" class="ts-champ__controle" maxlength="500" [value]="motif()"
                       (input)="motif.set($any($event.target).value)" />
              </div>
              <div class="actions"><button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.factures-des-prestataires.decider') }}</button></div>
            </form>
          }
        </div>
      </section>
    }
  `,
  styles: `
    .introduction, .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr)); gap: var(--ts-espace-3); align-items: end; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .tarifs, .factures { list-style: none; margin: 0 0 var(--ts-espace-3); padding: 0; display: grid; gap: var(--ts-espace-2); }
    .facture { border-bottom: 1px solid var(--ts-bordure); padding-bottom: var(--ts-espace-2); }
    .facture__titre { margin: 0 0 var(--ts-espace-1); overflow-wrap: anywhere; }
    .decision { margin-top: var(--ts-espace-3); }
    .tableau { width: 100%; border-collapse: collapse; }
    .tableau th, .tableau td { text-align: left; padding: var(--ts-espace-1) var(--ts-espace-2); border-bottom: 1px solid var(--ts-bordure);
      overflow-wrap: anywhere; }
    /* Sur un écran étroit, chaque ligne devient une fiche : aucun défilement horizontal. */
    @media (max-width: 60rem) {
      .tableau, .tableau tbody, .tableau tr, .tableau td { display: block; width: 100%; }
      .tableau thead { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
      .tableau tr { border-bottom: 1px solid var(--ts-bordure); padding: var(--ts-espace-2) 0; }
      .tableau td { border: 0; }
      .tableau td::before { content: attr(data-intitule) " : "; font-weight: 600; }
    }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class FacturesDesPrestataires implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly partenairesService = inject(ServicePartenaires);
  private readonly notifications = inject(Notifications);

  /** Vue de la page Services rendus (US-577) : le titre de page est celui de la page qui l'héberge. */
  readonly integree = input(false);

  protected readonly t = libellesDeLEcran({ ...LIBELLES_DES_FACTURES_DES_PRESTATAIRES, ...LIBELLES_FACTURES_DES_PRESTATAIRES });
  protected readonly pagesDesFactures = new PaginationLocale(() => this.factures());
  protected readonly partenaires = signal<readonly Partenaire[]>([]);
  protected readonly partenaire = signal('');
  protected readonly detail = signal<DetailDuPartenaire | null>(null);
  protected readonly tarifs = signal<readonly VueTarif[]>([]);
  protected readonly factures = signal<readonly VueFacture[]>([]);
  protected readonly ouverte = signal<VueFacture | null>(null);
  protected readonly entente = signal('');
  protected readonly service = signal('');
  protected readonly unite = signal<'HEURE' | 'VISITE'>('HEURE');
  protected readonly prix = signal('');
  protected readonly tarifDu = signal('');
  protected readonly numero = signal('');
  protected readonly du = signal('');
  protected readonly au = signal('');
  protected readonly format = signal<VueFormatEnVigueur | null>(null);
  protected readonly fichier = signal('');
  protected readonly tropGros = signal(false);
  protected readonly issue = signal<'APPROUVEE' | 'CONTESTEE'>('APPROUVEE');
  protected readonly motif = signal('');
  protected readonly servicesDeLEntente = computed(() =>
    this.detail()?.ententes.find((uneEntente) => uneEntente.identifiant === this.entente())?.services ?? []);
  protected readonly prixEnCents = computed(() => {
    const valeur = Number(this.prix().replace(',', '.'));
    return Number.isFinite(valeur) && valeur > 0 ? Math.round(valeur * 100) : 0;
  });

  ngOnInit(): void {
    void this.partenairesService.partenaires().then((liste) => this.partenaires.set(liste), () => undefined);
    void this.chargerLesFactures();
  }

  /** Les écarts d'une ligne, chacun dans la langue de la page (US-616 : « réalisé hors mandat du prestataire »). */
  protected ecartsEnClair(ligne: VueLigne): string {
    return ligne.ecarts.map((code, rang) => {
      const cle = CLES_DES_ECARTS[code];
      return cle ? this.t(cle) : (ligne.libellesDEcarts[rang] ?? code);
    }).join(' ; ');
  }

  protected dollars(cents: number | null | undefined): string {
    return enDollars(cents);
  }

  protected aideDuFormat(): string {
    const format = this.format();
    if (!format) {
      return '';
    }
    return !format.version
      ? this.t('ecran.factures-des-prestataires.fichier.format-livre', { nom: format.nom })
      : this.t('ecran.factures-des-prestataires.fichier.format', { nom: format.nom, version: `${format.version}` });
  }

  protected nomDuService(identifiant: string): string {
    return this.detail()?.ententes.flatMap((uneEntente) => uneEntente.services)
      .find((unService) => unService.identifiant === identifiant)?.libelle ?? identifiant;
  }

  protected async choisir(partenaire: string): Promise<void> {
    this.partenaire.set(partenaire);
    this.detail.set(null);
    this.format.set(null);
    if (!partenaire) {
      return;
    }
    try {
      this.detail.set(await this.partenairesService.partenaire(partenaire));
      await this.chargerLesTarifs();
      await this.chargerLesFactures();
      this.format.set(await firstValueFrom(this.http.get<VueFormatEnVigueur>(
        urlApi(`/api/facturation/partenaires/${encodeURIComponent(partenaire)}/format`))));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async ajouterUnTarif(): Promise<void> {
    try {
      await firstValueFrom(this.http.post<VueTarif>(
        urlApi(`/api/facturation/partenaires/${encodeURIComponent(this.partenaire())}/tarifs`),
        { entente: this.entente(), service: this.service(), unite: this.unite(), prixEnCents: this.prixEnCents(),
          du: this.tarifDu(), au: null }));
      this.notifications.succes(this.t('ecran.factures-des-prestataires.tarif-ajoute'), this.t(this.unite() === 'HEURE' ? 'ecran.factures-des-prestataires.par-heure-2' : 'ecran.factures-des-prestataires.par-visite-2', { dollars: this.dollars(this.prixEnCents()) }));
      this.prix.set('');
      await this.chargerLesTarifs();
    } catch {
      // Le refus du serveur (entente, service) est affiché par l'intercepteur.
    }
  }

  protected async lireLeFichier(fichiers: FileList | null): Promise<void> {
    const choisi = fichiers?.[0];
    this.tropGros.set(!!choisi && choisi.size > TAILLE_MAXIMALE);
    this.fichier.set(choisi && !this.tropGros() ? await fichierEnBase64(choisi) : '');
  }

  protected async importer(): Promise<void> {
    try {
      const facture = await firstValueFrom(this.http.post<VueFacture>(urlApi('/api/facturation/factures'),
        { partenaire: this.partenaire(), numero: this.numero().trim(), du: this.du(), au: this.au(),
          fichier: this.fichier() }));
      this.notifications.succes(this.t('ecran.factures-des-prestataires.facture-rapprochee'), this.t('ecran.factures-des-prestataires.ligne-s-en-ecart', { lignesEnEcart: facture.lignesEnEcart, lignes: facture.lignes }));
      this.ouverte.set(facture);
      await this.chargerLesFactures();
    } catch {
      // Le refus du serveur (lignes illisibles, période) est affiché par l'intercepteur.
    }
  }

  protected async ouvrir(facture: VueFacture): Promise<void> {
    if (this.ouverte()?.identifiant === facture.identifiant) {
      this.ouverte.set(null);
      return;
    }
    try {
      this.ouverte.set(await firstValueFrom(this.http.get<VueFacture>(
        urlApi(`/api/facturation/factures/${encodeURIComponent(facture.identifiant)}`))));
    } catch {
      this.ouverte.set(null);
    }
  }

  protected async decider(facture: VueFacture): Promise<void> {
    try {
      this.ouverte.set(await firstValueFrom(this.http.post<VueFacture>(
        urlApi(`/api/facturation/factures/${encodeURIComponent(facture.identifiant)}/decision`),
        { issue: this.issue(), motif: this.motif().trim() || null })));
      this.motif.set('');
      await this.chargerLesFactures();
    } catch {
      // Le refus du serveur (motif exigé) est affiché par l'intercepteur.
    }
  }

  /** Une grille vient d'entrer en vigueur (US-469) : ses tarifs s'affichent. */
  protected async rechargerLesTarifs(): Promise<void> {
    await this.chargerLesTarifs();
  }

  private async chargerLesTarifs(): Promise<void> {
    this.tarifs.set(await firstValueFrom(this.http.get<VueTarif[]>(
      urlApi(`/api/facturation/partenaires/${encodeURIComponent(this.partenaire())}/tarifs`))));
  }

  private async chargerLesFactures(): Promise<void> {
    try {
      const params = this.partenaire() ? new HttpParams().set('partenaire', this.partenaire()) : new HttpParams();
      this.factures.set(await firstValueFrom(this.http.get<VueFacture[]>(urlApi('/api/facturation/factures'), { params })));
    } catch {
      this.factures.set([]);
    }
  }
}

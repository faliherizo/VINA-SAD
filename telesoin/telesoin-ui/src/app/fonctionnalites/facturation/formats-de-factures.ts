import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Partenaire, ServicePartenaires } from '../partenaires/service-partenaires';
import { EditeurDeFormat, ModeleDeSaisie } from './editeur-de-format';
import { enDollars } from './factures-des-prestataires';
import { LIBELLES_DES_FORMATS_DE_FACTURES } from './libelles-des-formats';
import { TAILLE_MAXIMALE, VueEssai, VueFormats, VueVersion, fichierEnBase64 } from './modele-de-format';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

type Geste = 'essayer' | 'activer' | 'retablir';

/**
 * Formats d'import des factures des prestataires (critère 9.1, ADR-0110) : décrire une version, l'essayer à blanc sur
 * un fichier, la mettre en vigueur, revenir au format hérité — sans développement. L'historique est en ajout seul.
 */
@Component({
  selector: 'ts-formats-de-factures',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale, EditeurDeFormat],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.formats-de-factures.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.formats-de-factures.precision') }}</p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-versions">
      <div class="ts-carte__entete"><h2 id="titre-versions">{{ t('ecran.formats-de-factures.versions') }}</h2></div>
      <div class="ts-carte__corps">
        @if (formats()?.versions?.length === 0) {
          <p role="status">{{ t('ecran.formats-de-factures.versions.aucune') }}</p>
        }
        <ul class="liste" role="list">
          @for (version of formats()?.versions; track version.identifiant) {
            <li class="version">
              <p class="nom"><strong>{{ nommer(version) }}</strong></p>
              <p class="precision">
                {{ etat(version) }} — {{ t('ecran.formats-de-factures.version.creee', { auteur: version.creePar, le: (version.creeLe | date: 'yyyy-MM-dd HH:mm') ?? '' }) }}
              </p>
              <div class="actions">
                <button type="button" class="ts-bouton" [attr.aria-label]="precis('reprendre', version)" (click)="reprendre(version)">
                  {{ t('ecran.formats-de-factures.reprendre') }}</button>
                <button type="button" class="ts-bouton" [attr.aria-label]="precis('essayer', version)"
                        [attr.aria-expanded]="ouvert(version, 'essayer')" (click)="ouvrir(version, 'essayer')">
                  {{ t('ecran.formats-de-factures.essayer') }}</button>
                @if (version.enVigueur) {
                  <button type="button" class="ts-bouton" [attr.aria-label]="precis('retablir', version)"
                          [attr.aria-expanded]="ouvert(version, 'retablir')" (click)="ouvrir(version, 'retablir')">
                    {{ t('ecran.formats-de-factures.retablir') }}</button>
                } @else {
                  <button type="button" class="ts-bouton" [disabled]="!version.essayee" [attr.aria-label]="precis('activer', version)"
                          [attr.aria-expanded]="ouvert(version, 'activer')" (click)="ouvrir(version, 'activer')">
                    {{ t('ecran.formats-de-factures.activer') }}</button>
                }
              </div>

              @if (ouvert(version, 'essayer')) {
                <section class="panneau" aria-labelledby="titre-essai">
                  <h3 id="titre-essai">{{ t('ecran.formats-de-factures.essai.titre', { version: nommer(version) }) }}</h3>
                  <form class="grille" novalidate (submit)="$event.preventDefault(); essayer(version)">
                    @if (!version.prestataire) {
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" for="essai-prestataire">{{ t('ecran.formats-de-factures.essai.prestataire') }}</label>
                        <select id="essai-prestataire" class="ts-champ__controle" (change)="prestataire.set($any($event.target).value)">
                          <option value=""></option>
                          @for (partenaire of partenaires(); track partenaire.identifiant) {
                            <option [value]="partenaire.identifiant">{{ partenaire.fiche.nom }}</option>
                          }
                        </select>
                      </div>
                    }
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" for="essai-fichier">{{ t('ecran.formats-de-factures.essai.fichier') }}</label>
                      <input id="essai-fichier" type="file" accept=".csv,.txt,text/plain,text/csv" class="ts-champ__controle"
                             aria-describedby="essai-fichier-aide" (change)="lireLeFichier($any($event.target).files)" />
                      <p id="essai-fichier-aide" class="precision">{{ t('ecran.formats-de-factures.essai.fichier.aide') }}</p>
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal"
                              [disabled]="!fichier() || (!version.prestataire && !prestataire())">
                        {{ t('ecran.formats-de-factures.essai.lancer') }}</button>
                    </div>
                  </form>
                  @if (tropGros()) {
                    <p role="alert">{{ t('ecran.formats-de-factures.essai.trop-gros') }}</p>
                  }
                  @if (essai(); as e) {
                    <p role="status"><strong>{{ bilan(e) }}</strong></p>
                    @if (e.servicesInconnus.length > 0) {
                      <p class="codes">{{ t('ecran.formats-de-factures.essai.services-inconnus', { codes: e.servicesInconnus.join(', ') }) }}</p>
                    }
                    @if (e.erreurs.length > 0) {
                      <h4>{{ t('ecran.formats-de-factures.essai.erreurs') }}</h4>
                      <!-- Rédigées par le serveur, en français. -->
                      <ul class="erreurs" lang="fr">
                        @for (erreur of e.erreurs; track erreur) {
                          <li>{{ erreur }}</li>
                        }
                      </ul>
                    }
                    @if (e.apercu.length > 0) {
                      <table class="tableau">
                        <caption>{{ t('ecran.formats-de-factures.essai.apercu') }}</caption>
                        <thead>
                          <tr>
                            <th scope="col">{{ t('ecran.formats-de-factures.apercu.ligne') }}</th>
                            <th scope="col">{{ t('ecran.formats-de-factures.apercu.nam') }}</th>
                            <th scope="col">{{ t('ecran.formats-de-factures.apercu.jour') }}</th>
                            <th scope="col">{{ t('ecran.formats-de-factures.apercu.service') }}</th>
                            <th scope="col">{{ t('ecran.formats-de-factures.apercu.quantite') }}</th>
                            <th scope="col">{{ t('ecran.formats-de-factures.apercu.montant') }}</th>
                          </tr>
                        </thead>
                        <tbody>
                          @for (ligne of e.apercu; track ligne.numero) {
                            <tr>
                              <td [attr.data-intitule]="t('ecran.formats-de-factures.apercu.ligne')">{{ ligne.numero }}</td>
                              <td [attr.data-intitule]="t('ecran.formats-de-factures.apercu.nam')">{{ ligne.nam }}</td>
                              <td [attr.data-intitule]="t('ecran.formats-de-factures.apercu.jour')">{{ ligne.jour }}</td>
                              <td [attr.data-intitule]="t('ecran.formats-de-factures.apercu.service')">{{ ligne.service }}</td>
                              <td [attr.data-intitule]="t('ecran.formats-de-factures.apercu.quantite')">{{ ligne.quantite }}</td>
                              <td [attr.data-intitule]="t('ecran.formats-de-factures.apercu.montant')">{{ dollars(ligne.montantEnCents) }}</td>
                            </tr>
                          }
                        </tbody>
                      </table>
                    }
                  }
                </section>
              }

              @if (ouvert(version, 'activer') || ouvert(version, 'retablir')) {
                <section class="panneau" aria-labelledby="titre-motif">
                  <h3 id="titre-motif">{{ precis(geste()!, version) }}</h3>
                  <form class="grille" novalidate (submit)="$event.preventDefault(); changer(version)">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" for="changement-motif">{{ t('ecran.formats-de-factures.motif') }}</label>
                      <input id="changement-motif" class="ts-champ__controle" maxlength="300" required [value]="motif()"
                             (input)="motif.set($any($event.target).value)" />
                    </div>
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motif().trim()">
                        {{ t('ecran.formats-de-factures.confirmer') }}</button>
                      <button type="button" class="ts-bouton" (click)="fermer()">{{ t('ecran.formats-de-factures.annuler') }}</button>
                    </div>
                  </form>
                </section>
              }
            </li>
          }
        </ul>
      </div>
    </section>

    @if (modele(); as m) {
      <section class="ts-carte" aria-labelledby="titre-nouvelle">
        <div class="ts-carte__entete"><h2 id="titre-nouvelle" tabindex="-1">{{ t('ecran.formats-de-factures.nouvelle') }}</h2></div>
        <div class="ts-carte__corps">
          <p class="precision">{{ t('ecran.formats-de-factures.nouvelle.precision') }}</p>
          <ts-editeur-de-format [modele]="m" [partenaires]="partenaires()" (valide)="enregistrer($event)" />
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-historique">
      <div class="ts-carte__entete"><h2 id="titre-historique">{{ t('ecran.formats-de-factures.historique') }}</h2></div>
      <div class="ts-carte__corps">
        @if (formats()?.historique?.length === 0) {
          <p role="status">{{ t('ecran.formats-de-factures.historique.aucun') }}</p>
        }
        <ul class="liste" role="list">
          @for (changement of pagesDeLHistorique.elements(); track $index) {
            <li>
              <p class="nom">{{ !changement.nom
                ? t('ecran.formats-de-factures.historique.retour', { portee: portee(changement.prestataire) })
                : t('ecran.formats-de-factures.historique.activation', { nom: changement.nom, numero: '' + changement.numero, portee: portee(changement.prestataire) }) }}</p>
              <p class="precision">{{ t('ecran.formats-de-factures.historique.auteur', { par: changement.par, le: (changement.le | date: 'yyyy-MM-dd HH:mm') ?? '', motif: changement.motif }) }}</p>
            </li>
          }
        </ul>
        <ts-pagination [pagination]="pagesDeLHistorique" [objet]="t('ecran.formats-de-factures.historique')" />
      </div>
    </section>
  `,
  styles: `
    section { margin: var(--ts-espace-3) 0; }
    .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0 0 var(--ts-espace-2); overflow-wrap: anywhere; }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-3); }
    .version { border-bottom: 1px solid var(--ts-bordure); padding-bottom: var(--ts-espace-3); min-width: 0; }
    .nom { margin: 0; overflow-wrap: anywhere; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(13rem, 100%), 1fr)); gap: var(--ts-espace-3); align-items: end; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .panneau { border: 1px solid var(--ts-bordure); padding: var(--ts-espace-3); min-width: 0; }
    .panneau h3, .panneau h4 { margin: 0 0 var(--ts-espace-2); overflow-wrap: anywhere; }
    .erreurs, .codes { overflow-wrap: anywhere; }
    .tableau { width: 100%; border-collapse: collapse; }
    .tableau caption { text-align: left; font-weight: 600; }
    .tableau th, .tableau td { text-align: left; padding: var(--ts-espace-1) var(--ts-espace-2); border-bottom: 1px solid var(--ts-bordure);
      overflow-wrap: anywhere; }
    /* Sur un écran étroit, chaque ligne devient une fiche : aucun défilement horizontal. */
    @media (max-width: 60rem) {
      .tableau, .tableau caption, .tableau tbody, .tableau tr, .tableau td { display: block; width: 100%; }
      .tableau thead { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
      .tableau tr { border-bottom: 1px solid var(--ts-bordure); padding: var(--ts-espace-2) 0; }
      .tableau td { border: 0; }
      .tableau td::before { content: attr(data-intitule) " : "; font-weight: 600; }
    }
  `,
})
export class FormatsDeFactures implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly partenairesService = inject(ServicePartenaires);
  private readonly notifications = inject(Notifications);

  protected readonly t = libellesDeLEcran(LIBELLES_DES_FORMATS_DE_FACTURES);
  protected readonly pagesDeLHistorique = new PaginationLocale(() => this.formats()?.historique);
  protected readonly formats = signal<VueFormats | null>(null);
  protected readonly partenaires = signal<readonly Partenaire[]>([]);
  protected readonly modele = signal<ModeleDeSaisie | null>(null);
  protected readonly choisie = signal('');
  protected readonly geste = signal<Geste | null>(null);
  protected readonly prestataire = signal('');
  protected readonly fichier = signal('');
  protected readonly tropGros = signal(false);
  protected readonly essai = signal<VueEssai | null>(null);
  protected readonly motif = signal('');

  ngOnInit(): void {
    // Les partenaires d'abord : la saisie nomme ceux des correspondances.
    void this.partenairesService.partenaires().then((liste) => this.partenaires.set(liste), () => undefined)
      .then(() => this.charger());
  }

  protected dollars(cents: number): string {
    return enDollars(cents);
  }

  protected portee(prestataire: string | null | undefined): string {
    return !prestataire ? this.t('ecran.formats-de-factures.portee.tous')
      : this.partenaires().find((partenaire) => partenaire.identifiant === prestataire)?.fiche.nom ?? prestataire;
  }

  protected nommer(version: VueVersion): string {
    return this.t('ecran.formats-de-factures.version', { nom: version.nom, numero: `${version.numero}`,
      portee: this.portee(version.prestataire) });
  }

  protected etat(version: VueVersion): string {
    if (version.enVigueur) {
      return this.t('ecran.formats-de-factures.etat.en-vigueur');
    }
    return this.t(version.essayee ? 'ecran.formats-de-factures.etat.essayee' : 'ecran.formats-de-factures.etat.a-essayer');
  }

  protected precis(geste: Geste | 'reprendre', version: VueVersion): string {
    return this.t('ecran.formats-de-factures.geste.precis', { geste: this.t(`ecran.formats-de-factures.${geste}`),
      version: this.nommer(version) });
  }

  protected bilan(essai: VueEssai): string {
    return this.t(essai.reussi ? 'ecran.formats-de-factures.essai.reussi' : 'ecran.formats-de-factures.essai.echec',
      { lignes: `${essai.lignesLues}`, montant: enDollars(essai.montantEnCents) });
  }

  protected ouvert(version: VueVersion, geste: Geste): boolean {
    return this.choisie() === version.identifiant && this.geste() === geste;
  }

  protected ouvrir(version: VueVersion, geste: Geste): void {
    const dejaOuvert = this.ouvert(version, geste);
    this.fermer();
    if (!dejaOuvert) {
      this.choisie.set(version.identifiant);
      this.geste.set(geste);
    }
  }

  protected fermer(): void {
    this.choisie.set('');
    this.geste.set(null);
    this.prestataire.set('');
    this.fichier.set('');
    this.tropGros.set(false);
    this.essai.set(null);
    this.motif.set('');
  }

  protected reprendre(version: VueVersion): void {
    this.modele.set({ nom: version.nom, prestataire: version.prestataire ?? null, description: version.description });
    document.getElementById('titre-nouvelle')?.focus();
  }

  protected async lireLeFichier(fichiers: FileList | null): Promise<void> {
    const choisi = fichiers?.[0];
    this.essai.set(null);
    this.tropGros.set(!!choisi && choisi.size > TAILLE_MAXIMALE);
    this.fichier.set(choisi && !this.tropGros() ? await fichierEnBase64(choisi) : '');
  }

  protected async enregistrer(saisie: ModeleDeSaisie): Promise<void> {
    try {
      const version = await firstValueFrom(this.http.post<VueVersion>(urlApi('/api/facturation/formats'), saisie));
      this.notifications.succes(this.t('ecran.formats-de-factures.enregistree', { numero: `${version.numero}` }));
      await this.charger();
    } catch {
      // Le refus du serveur (colonne manquante, date, correspondance) est affiché par l'intercepteur.
    }
  }

  protected async essayer(version: VueVersion): Promise<void> {
    try {
      this.essai.set(await firstValueFrom(this.http.post<VueEssai>(
        urlApi(`/api/facturation/formats/${encodeURIComponent(version.identifiant)}/essais`),
        { prestataire: this.prestataire() || null, fichier: this.fichier() })));
      await this.charger();
    } catch {
      this.essai.set(null);
    }
  }

  protected async changer(version: VueVersion): Promise<void> {
    const retour = this.geste() === 'retablir';
    const motif = this.motif().trim();
    try {
      this.formats.set(await firstValueFrom(retour
        ? this.http.post<VueFormats>(urlApi('/api/facturation/formats/retours'), { prestataire: version.prestataire ?? null, motif })
        : this.http.post<VueFormats>(
            urlApi(`/api/facturation/formats/${encodeURIComponent(version.identifiant)}/activation`), { motif })));
      this.notifications.succes(this.t(retour ? 'ecran.formats-de-factures.retabli' : 'ecran.formats-de-factures.en-vigueur'));
      this.fermer();
    } catch {
      // Le refus du serveur (essai à faire, déjà en vigueur) est affiché par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    try {
      const formats = await firstValueFrom(this.http.get<VueFormats>(urlApi('/api/facturation/formats')));
      this.formats.set(formats);
      if (this.modele() === null) {
        this.modele.set({ nom: '', prestataire: null, description: formats.livre });
      }
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }
}

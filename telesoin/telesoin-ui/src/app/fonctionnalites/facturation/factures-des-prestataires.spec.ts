import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { FacturesDesPrestataires, VueFacture, enDollars } from './factures-des-prestataires';
import { GrilleTarifaire } from './grille-tarifaire';

/** Factures des prestataires (critère 9.1, ADR-0067) : tarifs, import, rapprochement, décision. */
describe('Factures des prestataires', () => {
  let fixture: ComponentFixture<FacturesDesPrestataires>;
  let http: HttpTestingController;
  const factures = urlApi('/api/facturation/factures');
  const formatEnVigueur = urlApi('/api/facturation/partenaires/p-1/format');
  const choix = (identifiant: string, libelle: string) => ({ identifiant, libelle });
  const partenaire = { identifiant: 'p-1', fiche: { nom: 'EÉSAD de la Côte' } };
  const detail = { partenaire, versions: [], comptes: [], ententes: [{ identifiant: 'e-1', reference: 'E-2027',
    services: [choix('s-1', 'Aide à domicile')], debut: '2027-01-01', fin: null, enVigueur: true, inscritePar: 'pil',
    inscriteLe: '2027-01-01T00:00:00Z' }] };
  const tarif = { identifiant: 't-1', entente: 'e-1', service: 's-1', unite: 'HEURE', prixEnCents: 3500,
    du: '2027-01-01', au: null };
  const facture: VueFacture = { identifiant: 'f-1', partenaire: 'p-1', numero: 'F-1', du: '2027-03-01',
    au: '2027-03-31', recueLe: '2027-03-10T15:00:00Z', montantEnCents: 12250, montantEnEcartEnCents: 7000,
    lignesEnEcart: 1, lignes: 2, decision: null, motif: null, decideePar: null, detail: [
      { rang: 1, nam: 'TREL48531216', jour: '2027-03-02', service: 'AIDE', quantite: '1.5', montantEnCents: 5250,
        montantAttenduEnCents: 5250, ecarts: [], libellesDEcarts: [] },
      { rang: 2, nam: 'TREL48531216', jour: '2027-03-03', service: 'AIDE', quantite: '2', montantEnCents: 7000,
        montantAttenduEnCents: null, ecarts: ['NON_REALISE'], libellesDEcarts: ['Aucun service réalisé'] }] };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  async function choisirLePartenaire(): Promise<void> {
    saisir('#facturation-partenaire', 'p-1', 'change');
    http.expectOne(urlApi('/api/partenaires/p-1')).flush(detail);
    await stabiliser();
    http.expectOne(urlApi('/api/facturation/partenaires/p-1/tarifs')).flush([tarif]);
    await stabiliser();
    http.expectOne((r) => r.url === factures && r.params.get('partenaire') === 'p-1').flush([facture]);
    await stabiliser();
    http.expectOne(formatEnVigueur).flush({ nom: 'TFP1' });
    await stabiliser();
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [FacturesDesPrestataires], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FacturesDesPrestataires);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/partenaires')).flush([partenaire]);
    http.expectOne((r) => r.url === factures).flush([]);
    await stabiliser();
  });

  afterEach(() => {
    // La grille tarifaire (US-469) lit ses versions : son propre essai la couvre.
    http.match((r) => r.url.includes('/grilles')).forEach((requete) => requete.flush([]));
    http.verify();
  });

  it('seule, porte son titre de page; en vue de la page Services rendus (US-577), le laisse à la page', () => {
    expect(racine().querySelector('h1')!.textContent).toContain('Factures des prestataires');
    fixture.componentRef.setInput('integree', true);
    fixture.detectChanges();
    expect(racine().querySelector('h1')).toBeNull();
    expect(racine().querySelector('#titre-prestataire')).not.toBeNull();
  });

  it('une grille mise en vigueur fait relire les tarifs (US-469)', async () => {
    await choisirLePartenaire();
    const grille = fixture.debugElement.query((element) => element.name === 'ts-grille-tarifaire');
    expect(grille).withContext('la grille tarifaire suit les tarifs').not.toBeNull();
    (grille.componentInstance as GrilleTarifaire).appliquee.emit();
    await stabiliser();
    http.expectOne(urlApi('/api/facturation/partenaires/p-1/tarifs')).flush([tarif]);
    await stabiliser();
  });

  it('choisit un prestataire : ses tarifs, ses factures; ajoute un tarif en dollars', async () => {
    expect(racine().textContent).toContain('Aucune facture reçue');
    await choisirLePartenaire();
    expect(racine().textContent).toContain('Aide à domicile : 35,00');
    saisir('#tarif-entente', 'e-1', 'change');
    saisir('#tarif-service', 's-1', 'change');
    saisir('#tarif-unite', 'VISITE', 'change');
    saisir('#tarif-prix', '9,5');
    saisir('#tarif-du', '2027-03-01');
    bouton('Ajouter le tarif').click();
    const requete = http.expectOne(urlApi('/api/facturation/partenaires/p-1/tarifs'));
    expect(requete.request.body).toEqual({ entente: 'e-1', service: 's-1', unite: 'VISITE', prixEnCents: 950,
      du: '2027-03-01', au: null });
    requete.flush(tarif);
    await stabiliser();
    http.expectOne(urlApi('/api/facturation/partenaires/p-1/tarifs')).flush([tarif]);
    await stabiliser();
  });

  it('importe un fichier, octets tels quels, montre le rapprochement, puis conteste avec un motif', async () => {
    await choisirLePartenaire();
    saisir('#facture-numero', ' F-1 ');
    saisir('#facture-du', '2027-03-01');
    saisir('#facture-au', '2027-03-31');
    const fichier = new File(['nam;date;service;quantite;montant\n'], 'f-1.csv', { type: 'text/csv' });
    const champ = racine().querySelector<HTMLInputElement>('#facture-fichier')!;
    const transfert = new DataTransfer();
    transfert.items.add(fichier);
    champ.files = transfert.files;
    champ.dispatchEvent(new Event('change'));
    // La lecture du fichier (base64) est asynchrone : on attend que le bouton s'active, et non un délai fixe, qui
    // échouait sous charge.
    const importer = bouton('Importer et rapprocher') as HTMLButtonElement;
    for (let essai = 0; essai < 250 && importer.disabled; essai++) {
      await new Promise((resolution) => setTimeout(resolution, 20));
      fixture.detectChanges();
    }
    expect(importer.disabled).withContext('fichier lu').toBeFalse();
    importer.click();
    const importation = http.expectOne((r) => r.url === factures && r.method === 'POST');
    expect(importation.request.body).toEqual({ partenaire: 'p-1', numero: 'F-1', du: '2027-03-01', au: '2027-03-31',
      fichier: btoa('nam;date;service;quantite;montant\n') });
    importation.flush(facture);
    await stabiliser();
    http.expectOne((r) => r.url === factures && r.method === 'GET').flush([facture]);
    await stabiliser();
    expect(racine().querySelector('tbody')!.textContent).toContain('Aucun service réalisé');
    expect(racine().querySelector('tbody')!.textContent).toContain('Concorde');

    saisir('#decision-issue', 'CONTESTEE', 'change');
    saisir('#decision-motif', 'Visite non réalisée');
    bouton('Décider').click();
    const decision = http.expectOne(urlApi('/api/facturation/factures/f-1/decision'));
    expect(decision.request.body).toEqual({ issue: 'CONTESTEE', motif: 'Visite non réalisée' });
    decision.flush({ ...facture, decision: 'CONTESTEE', motif: 'Visite non réalisée', decideePar: 'pil' });
    await stabiliser();
    http.expectOne((r) => r.url === factures).flush([]);
    await stabiliser();
    expect(racine().textContent).toContain('Contestée par pil — Visite non réalisée');
  });

  it('ouvre et referme le détail; les refus laissent l’écran utilisable', async () => {
    await choisirLePartenaire();
    bouton('Détail').click();
    http.expectOne(urlApi('/api/facturation/factures/f-1')).flush({ ...facture, decision: 'APPROUVEE', decideePar: 'pil' });
    await stabiliser();
    expect(racine().textContent).toContain('Approuvée par pil.');
    bouton('Détail').click();
    await stabiliser();
    expect(racine().querySelector('table')).toBeNull();
    bouton('Détail').click();
    http.expectOne(urlApi('/api/facturation/factures/f-1')).flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().querySelector('table')).toBeNull();
    saisir('#tarif-entente', 'e-1', 'change');
    saisir('#tarif-service', 's-1', 'change');
    saisir('#tarif-prix', 'x');
    expect(bouton('Ajouter le tarif').disabled).toBeTrue();
    saisir('#facturation-partenaire', '', 'change');
    expect(racine().querySelector('#tarif-entente')).toBeNull();
  });

  it('dit chaque écart dans la langue de la page, dont « réalisé hors mandat du prestataire » (US-616)', async () => {
    await choisirLePartenaire();
    bouton('Détail').click();
    http.expectOne(urlApi('/api/facturation/factures/f-1')).flush({ ...facture, detail: [
      { ...facture.detail[1], rang: 1, ecarts: ['NON_AUTORISE', 'REALISE_HORS_MANDAT'],
        libellesDEcarts: ['Aucun mandat', 'Réalisé par un autre'] },
      { ...facture.detail[1], rang: 2, ecarts: ['ECART_A_VENIR', 'ECART_SANS_LIBELLE'],
        libellesDEcarts: ['Libellé rendu par le serveur'] }] });
    await stabiliser();
    const lignes = racine().querySelectorAll('tbody tr');
    expect(lignes[0].textContent).toContain(
      'Aucun mandat du prestataire pour cet usager et ce service ce jour-là ; Réalisé hors mandat du prestataire');
    expect(lignes[1].textContent).toContain('Libellé rendu par le serveur ; ECART_SANS_LIBELLE');
  });

  it('les refus du serveur : choix, tarif, import, décision, liste', async () => {
    saisir('#facturation-partenaire', 'p-1', 'change');
    http.expectOne(urlApi('/api/partenaires/p-1')).flush({}, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    await choisirLePartenaire();
    saisir('#tarif-entente', 'e-1', 'change');
    saisir('#tarif-service', 's-1', 'change');
    saisir('#tarif-prix', '35');
    saisir('#tarif-du', '2027-03-01');
    bouton('Ajouter le tarif').click();
    http.expectOne(urlApi('/api/facturation/partenaires/p-1/tarifs')).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    racine().querySelector<HTMLInputElement>('#facture-fichier')!.dispatchEvent(new Event('change'));
    await stabiliser();
    expect(bouton('Importer et rapprocher').disabled).toBeTrue();
    (fixture.componentInstance as unknown as { fichier: { set(v: string): void } }).fichier.set('eA==');
    saisir('#facture-numero', 'F-9');
    saisir('#facture-du', '2027-03-01');
    saisir('#facture-au', '2027-03-31');
    bouton('Importer et rapprocher').click();
    http.expectOne((r) => r.url === factures && r.method === 'POST').flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    bouton('Détail').click();
    http.expectOne(urlApi('/api/facturation/factures/f-1')).flush(facture);
    await stabiliser();
    bouton('Décider').click();
    const decision = http.expectOne(urlApi('/api/facturation/factures/f-1/decision'));
    expect(decision.request.body.motif).toBeNull();
    decision.flush({}, { status: 422, statusText: 'Motif exigé' });
    await stabiliser();
    saisir('#facturation-partenaire', 'p-1', 'change');
    http.expectOne(urlApi('/api/partenaires/p-1')).flush(detail);
    await stabiliser();
    http.expectOne(urlApi('/api/facturation/partenaires/p-1/tarifs')).flush([]);
    await stabiliser();
    http.expectOne((r) => r.url === factures).flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    http.expectOne(formatEnVigueur).flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun tarif');
    expect(racine().textContent).toContain('Aucune facture reçue');
  });

  it('dit le format en vigueur chez le prestataire, et refuse un fichier de plus de 2 Mio sans le lire', async () => {
    await choisirLePartenaire();
    expect(racine().querySelector('#facture-fichier-aide')!.textContent).toContain('TFP1 (livré)');
    (fixture.componentInstance as unknown as { format: { set(v: unknown): void } }).format.set({ nom: 'Minutes', version: 2 });
    fixture.detectChanges();
    expect(racine().querySelector('#facture-fichier-aide')!.textContent).toContain('Minutes, version 2');
    const transfert = new DataTransfer();
    transfert.items.add(new File([new Uint8Array(2 * 1024 * 1024 + 1)], 'gros.csv'));
    const champ = racine().querySelector<HTMLInputElement>('#facture-fichier')!;
    champ.files = transfert.files;
    champ.dispatchEvent(new Event('change'));
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('2 Mio');
    expect(bouton('Importer et rapprocher').disabled).toBeTrue();
  });

  it('dit un montant en dollars canadiens', () => {
    expect(enDollars(5250)).toContain('52,50');
    expect(enDollars(null)).toBe('—');
    expect(enDollars(undefined)).toBe('—');
  });
});

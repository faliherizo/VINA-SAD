import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { GrilleTarifaire } from './grille-tarifaire';

/** La grille tarifaire importée (critère 9.1, US-469) : essai à blanc, refus ligne par ligne, mise en vigueur. */
describe('Grille tarifaire', () => {
  let fixture: ComponentFixture<GrilleTarifaire>;
  let http: HttpTestingController;
  let appliquees: number;
  const grilles = urlApi('/api/facturation/partenaires/p-1/grilles');
  const version = { identifiant: 'g-1', numero: 1, tarifs: 2, empreinte: 'ab', motif: 'Grille 2027', par: 'pilote',
    le: '2027-01-02T10:00:00Z' };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll('button')).find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  async function choisirLeFichier(contenu: string | null): Promise<void> {
    const champ = racine().querySelector<HTMLInputElement>('#grille-fichier')!;
    const transfert = new DataTransfer();
    if (contenu !== null) {
      transfert.items.add(new File([contenu], 'grille.csv', { type: 'text/csv' }));
    }
    Object.defineProperty(champ, 'files', { value: transfert.files, configurable: true });
    champ.dispatchEvent(new Event('change'));
    // La lecture du fichier est asynchrone : avec un contenu, on attend que « Essayer à blanc » s'active, et non un
    // délai fixe, qui échouait sous charge; sans fichier, un tour de boucle suffit.
    await new Promise((resolution) => setTimeout(resolution, 20));
    fixture.detectChanges();
    const essayer = bouton('Essayer à blanc') as HTMLButtonElement;
    for (let essai = 0; contenu && essai < 250 && essayer.disabled; essai++) {
      await new Promise((resolution) => setTimeout(resolution, 20));
      fixture.detectChanges();
    }
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [GrilleTarifaire], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GrilleTarifaire);
    fixture.componentRef.setInput('partenaire', 'p-1');
    appliquees = 0;
    fixture.componentInstance.appliquee.subscribe(() => appliquees++);
    fixture.detectChanges();
    http.expectOne(grilles).flush([]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('essaie à blanc et dit chaque ligne refusée; rien ne se met en vigueur', async () => {
    expect(bouton('Essayer').disabled).toBeTrue();
    await choisirLeFichier('reference;service;unite;prix;du;au\nE-1;SAD;JOUR;x;;\n');
    bouton('Essayer').click();
    const essai = http.expectOne(`${grilles}/essai`);
    expect(essai.request.body).toEqual({ contenu: 'reference;service;unite;prix;du;au\nE-1;SAD;JOUR;x;;\n' });
    essai.flush({ acceptees: 0, refus: [{ ligne: 2, motif: 'Unité « JOUR » : HEURE ou VISITE.' }], applicable: false });
    await stabiliser();
    expect(racine().textContent).toContain('Ligne 2 : Unité « JOUR »');
    expect(bouton('Mettre en vigueur')).toBeUndefined();
  });

  it('met en vigueur avec un motif, puis relit les versions', async () => {
    await choisirLeFichier('grille');
    bouton('Essayer').click();
    http.expectOne(`${grilles}/essai`).flush({ acceptees: 2, refus: [], applicable: true });
    await stabiliser();
    expect(bouton('Mettre en vigueur').disabled).toBeTrue();
    const motif = racine().querySelector<HTMLInputElement>('#grille-motif')!;
    motif.value = ' Grille 2027 ';
    motif.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    bouton('Mettre en vigueur').click();
    const requete = http.expectOne((r) => r.url === grilles && r.method === 'POST');
    expect(requete.request.body).toEqual({ contenu: 'grille', motif: 'Grille 2027' });
    requete.flush(version);
    await stabiliser();
    http.expectOne((r) => r.url === grilles && r.method === 'GET').flush([version]);
    await stabiliser();
    expect(appliquees).toBe(1);
    expect(racine().textContent).toContain('Version 1 : 2 tarif(s)');
  });

  it('un refus du serveur laisse l’écran utilisable; sans fichier, rien à essayer', async () => {
    await choisirLeFichier('grille');
    bouton('Essayer').click();
    http.expectOne(`${grilles}/essai`).flush({}, { status: 422, statusText: 'x' });
    await stabiliser();
    bouton('Essayer').click();
    http.expectOne(`${grilles}/essai`).flush({ acceptees: 1, refus: [], applicable: true });
    await stabiliser();
    const motif = racine().querySelector<HTMLInputElement>('#grille-motif')!;
    motif.value = 'M';
    motif.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    bouton('Mettre en vigueur').click();
    http.expectOne((r) => r.url === grilles && r.method === 'POST').flush({}, { status: 422, statusText: 'x' });
    await stabiliser();
    expect(appliquees).toBe(0);
    await choisirLeFichier(null);
    expect(bouton('Essayer').disabled).toBeTrue();
  });

  it('des versions illisibles laissent la liste vide', async () => {
    const autre = TestBed.createComponent(GrilleTarifaire);
    autre.componentRef.setInput('partenaire', 'p-2');
    autre.detectChanges();
    http.expectOne(urlApi('/api/facturation/partenaires/p-2/grilles')).flush({}, { status: 403, statusText: 'x' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    expect((autre.nativeElement as HTMLElement).textContent).not.toContain('Versions');
  });
});

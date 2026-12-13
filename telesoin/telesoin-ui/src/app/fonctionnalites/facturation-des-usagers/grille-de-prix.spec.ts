import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { GrilleDePrix, ITEMS_DU_MODELE, SEUIL_PROPOSE, anneeSuivante, prixRepris } from './grille-de-prix';
import { GrillesDePrix, VersionDeGrille } from './service-facturation-des-usagers';

const ADRESSE = urlApi('/api/exploitation/facturation-des-usagers/etablissements/SQ-CN/grille');

const VERSION: VersionDeGrille = {
  version: 1,
  modele: 'USAGERS',
  seuilDAlerte: 90,
  saisieLe: '2027-01-02T15:00:00Z',
  saisiePar: 'vina',
  prix: [
    { item: 11, annee: 1, coutUnitaireAnnuel: '120.00', volume: 10 },
    { item: 12, annee: 1, coutUnitaireAnnuel: '60.00', volume: null },
  ],
};

/** Grille de prix d'un établissement, saisie par l'exploitation en versions (US-630, ADR-0250). */
describe('Grille de prix', () => {
  let fixture: ComponentFixture<GrilleDePrix>;
  let http: HttpTestingController;
  let page: HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function texte(): string {
    return page.textContent?.replace(/\s+/g, ' ') ?? '';
  }

  function bouton(debut: string): HTMLButtonElement {
    return Array.from(page.querySelectorAll('button')).find((element) => element.textContent?.trim().startsWith(debut))!;
  }

  async function ouvrir(grilles: GrillesDePrix): Promise<void> {
    http.expectOne(ADRESSE).flush(grilles);
    await stabiliser();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GrilleDePrix],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GrilleDePrix);
    fixture.componentRef.setInput('code', 'SQ-CN');
    page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('sans grille, n’invente aucun prix : il faut ajouter une année', async () => {
    expect(texte()).toContain('Chargement de la grille…');
    await ouvrir({ etablissement: 'SQ-CN', enVigueur: null, versions: [] });
    expect(texte()).toContain('Aucune grille saisie');
    expect(texte()).toContain('Aucun prix : ajoutez une année du contrat.');
    expect(bouton('Enregistrer').disabled).toBeTrue();

    bouton('Ajouter l’année 1').click();
    await stabiliser();
    expect(page.querySelectorAll('fieldset').length).toBe(2);
    expect((page.querySelector('#grille-cout-1') as HTMLInputElement).value).toBe('');
    expect(texte()).toContain('Ajouter l’année 2');
  });

  it('reprend la version en vigueur, la retouche et enregistre une nouvelle version', async () => {
    await ouvrir({ etablissement: 'SQ-CN', enVigueur: VERSION, versions: [VERSION] });
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    expect(texte()).toContain('Version 1 en vigueur');
    expect(page.querySelectorAll('tbody tr').length).toBe(1);
    expect((page.querySelector('#grille-seuil') as HTMLInputElement).value).toBe('90');
    expect((page.querySelector('#grille-cout-1') as HTMLInputElement).value).toBe('120.00');
    expect((page.querySelector('#grille-volume-2') as HTMLInputElement).value).toBe('');

    const cout = page.querySelector('#grille-cout-2') as HTMLInputElement;
    cout.value = ' 65.00 ';
    cout.dispatchEvent(new Event('input'));
    (page.querySelector('button[aria-label="Retirer le prix 1"]') as HTMLButtonElement).click();
    await stabiliser();
    expect(page.querySelectorAll('fieldset').length).toBe(1);

    page.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await stabiliser();
    const refusee = http.expectOne(ADRESSE);
    expect(refusee.request.method).toBe('PUT');
    expect(refusee.request.body).toEqual({
      modele: 'USAGERS',
      seuilDAlerte: 90,
      prix: [{ item: 12, annee: 1, coutUnitaireAnnuel: '65.00', volume: null }],
    });
    refusee.flush({ title: 'Prix mal formé' }, { status: 422, statusText: 'Unprocessable Entity' });
    await stabiliser();
    expect(succes).not.toHaveBeenCalled();

    page.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await stabiliser();
    const version2 = { ...VERSION, version: 2 };
    http.expectOne(ADRESSE).flush({ etablissement: 'SQ-CN', enVigueur: version2, versions: [version2, VERSION] });
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Grille enregistrée', 'La version 2 de la grille est en vigueur.');
    expect(page.querySelectorAll('tbody tr').length).toBe(2);
  });

  it('change de modèle : les items suivent, la saisie repart à vide', async () => {
    await ouvrir({ etablissement: 'SQ-CN', enVigueur: VERSION, versions: [VERSION] });
    const modele = page.querySelector('#grille-modele') as HTMLSelectElement;
    modele.value = 'UTILISATEURS';
    modele.dispatchEvent(new Event('change'));
    await stabiliser();
    expect(page.querySelectorAll('fieldset').length).toBe(0);
    bouton('Ajouter l’année 1').click();
    await stabiliser();
    expect(page.querySelectorAll('fieldset').length).toBe(6);
    expect((page.querySelector('#grille-item-1') as HTMLSelectElement).options.length).toBe(6);
    expect(texte()).toContain('Par utilisateur (items 5 à 10)');
  });

  it('dit la grille indisponible si le serveur la refuse', async () => {
    http.expectOne(ADRESSE).flush({ title: 'Refus' }, { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(texte()).toContain('Grille indisponible.');
  });

  it('reprend les prix et compte les années', () => {
    http.expectOne(ADRESSE).flush({ etablissement: 'SQ-CN', versions: [] });
    expect(prixRepris(null)).toEqual([]);
    expect(prixRepris(VERSION)[0]).toEqual({ item: 11, annee: 1, cout: '120.00', volume: '10' });
    expect(prixRepris(VERSION)[1].volume).toBe('');
    expect(anneeSuivante([])).toBe(1);
    expect(anneeSuivante(prixRepris(VERSION))).toBe(2);
    expect(ITEMS_DU_MODELE.USAGERS).toEqual([11, 12]);
    expect(SEUIL_PROPOSE).toBe(80);
  });
});

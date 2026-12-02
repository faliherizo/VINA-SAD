import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { BandeauConsignes } from './bandeau-consignes';
import { ServiceConsignes } from './service-consignes';

const ADRESSE = (r: { url: string }) => r.url === urlApi('/api/registre-usagers/u-1/consignes-de-securite');
const CONSIGNE = {
  identifiant: 'c-1', usager: 'u-1', categorie: { id: 'k', code: 'DEUX', libelle: 'Intervention à deux', active: true },
  texte: 'Chien à attacher', debut: '2026-11-01', fin: '2026-12-31', auteur: 'inf', consigneeA: '', enVigueur: true,
  retiree: false,
};

/** Critère 3.5 : le bandeau des consignes en vigueur, relu quand une consigne change ailleurs (US-569). */
describe('Bandeau des consignes de sécurité', () => {
  let http: HttpTestingController;
  let permis: boolean;

  beforeEach(() => {
    permis = true;
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => permis } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function monter(lues: number[]): Promise<ComponentFixture<BandeauConsignes>> {
    const fixture = TestBed.createComponent(BandeauConsignes);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.componentInstance.consignesLues.subscribe((nombre) => lues.push(nombre));
    fixture.detectChanges();
    return fixture;
  }

  async function stable(fixture: ComponentFixture<BandeauConsignes>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('montre les consignes en vigueur, dit leur nombre, et se relit quand une consigne est ajoutée ailleurs', async () => {
    const lues: number[] = [];
    const fixture = await monter(lues);
    http.expectOne(ADRESSE).flush([CONSIGNE]);
    await stable(fixture);

    const texte = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(texte).toContain('Attention — consignes de sécurité en vigueur');
    expect(texte).toContain('Intervention à deux');
    expect(texte).toContain("jusqu'au");
    expect(lues).toEqual([1]);

    const consignee = TestBed.inject(ServiceConsignes).consigner('u-1', { categorie: 'k', texte: 'x', debut: '', fin: '' });
    http.expectOne(ADRESSE).flush(CONSIGNE);
    await consignee;
    await stable(fixture);
    http.expectOne(ADRESSE).flush([]);
    await stable(fixture);

    expect((fixture.nativeElement as HTMLElement).querySelector('section')).withContext('rien à dire, rien d’affiché').toBeNull();
    expect(lues).toEqual([1, 0]);
  });

  it('sans permission, ne demande rien; en panne, se tait', async () => {
    permis = false;
    const lues: number[] = [];
    let fixture = await monter(lues);
    await stable(fixture);
    expect(lues).toEqual([0]);
    fixture.destroy();

    permis = true;
    fixture = await monter(lues);
    http.expectOne(ADRESSE).flush('panne', { status: 503, statusText: 'Service Unavailable' });
    await stable(fixture);
    expect(lues).toEqual([0, 0]);
  });
});

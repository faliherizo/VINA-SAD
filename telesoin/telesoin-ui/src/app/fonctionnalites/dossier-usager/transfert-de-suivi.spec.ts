import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { TransfertDeSuivi } from './transfert-de-suivi';

/** FONC-P10 (ADR-0119) : le suivi d'un usager passe à une autre équipe, motivé, sous la permission de réattribuer. */
describe('Transfert du suivi à une autre équipe', () => {
  let http: HttpTestingController;
  let permis: boolean;

  function monter(): ComponentFixture<TransfertDeSuivi> {
    const fixture = TestBed.createComponent(TransfertDeSuivi);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    permis = true;
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => permis } }],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function choisir(fixture: ComponentFixture<TransfertDeSuivi>, equipe: string, motif: string): void {
    const page: HTMLElement = fixture.nativeElement;
    const liste = page.querySelector<HTMLSelectElement>('#equipe-transfert')!;
    liste.value = equipe;
    liste.dispatchEvent(new Event('change'));
    const texte = page.querySelector<HTMLTextAreaElement>('#motif-transfert')!;
    texte.value = motif;
    texte.dispatchEvent(new Event('input'));
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('sans la permission, rien ne s’affiche ni ne se charge', () => {
    permis = false;
    const fixture = monter();
    expect(fixture.nativeElement.querySelector('form')).toBeNull();
  });

  it('dit ce qui manque, puis transfère et annonce l’équipe', async () => {
    const fixture = monter();
    http.expectOne(urlApi('/api/organisation/equipes')).flush([{ identifiant: 'e-2', libelle: 'Soins Ouest' }]);
    await fixture.whenStable();
    fixture.detectChanges();
    const transferts: string[] = [];
    fixture.componentInstance.transfere.subscribe((message) => transferts.push(message));

    choisir(fixture, 'e-2', '   ');
    expect(fixture.nativeElement.querySelector('[role="alert"]')).not.toBeNull();

    choisir(fixture, 'e-2', ' Déménagement ');
    const envoi = http.expectOne(urlApi('/api/suivis/u-1/equipe'));
    expect(envoi.request.body).toEqual({ equipe: 'e-2', motif: 'Déménagement' });
    envoi.flush(null);
    await fixture.whenStable();
    expect(transferts).toEqual(["Suivi transféré à l'équipe Soins Ouest."]);
  });

  it('un refus du serveur ou une liste indisponible ne casse rien', async () => {
    const fixture = monter();
    http.expectOne(urlApi('/api/organisation/equipes')).flush('refus', { status: 403, statusText: 'Forbidden' });
    await fixture.whenStable();
    fixture.componentInstance['equipes'].set([{ identifiant: 'e-2', libelle: 'Soins Ouest' }]);
    fixture.detectChanges();
    choisir(fixture, 'e-2', 'Déménagement');
    http.expectOne(urlApi('/api/suivis/u-1/equipe')).flush('refus', { status: 422, statusText: 'Unprocessable' });
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('#motif-transfert').value).toBe('Déménagement');
  });
});

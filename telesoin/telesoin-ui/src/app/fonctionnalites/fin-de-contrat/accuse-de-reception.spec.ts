import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { AccuseDeReception } from './accuse-de-reception';

/** FONC-S05 — l'organisme accuse réception de son paquet de fin de contrat, sans session. */
describe('Accusé de réception de fin de contrat', () => {
  let fixture: ComponentFixture<AccuseDeReception>;
  let http: HttpTestingController;

  const adresse = urlApi('/api/fin-de-contrat/accuse-de-reception');
  const empreinte = 'AB'.repeat(32);

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function element<T extends HTMLElement>(selecteur: string): T {
    return (fixture.nativeElement as HTMLElement).querySelector<T>(selecteur)!;
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = element<HTMLInputElement>(selecteur);
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function remplir(): void {
    saisir('#accuse-code', 'sq-gim ');
    saisir('#accuse-empreinte', ` ${empreinte} `);
    saisir('#accuse-signataire', ' Marie Tremblay ');
    saisir('#accuse-fonction', 'Archiviste');
  }

  function envoyer(): HTMLButtonElement {
    return element<HTMLButtonElement>('button[type="submit"]');
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [AccuseDeReception], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AccuseDeReception);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('n’envoie rien tant que le code, une empreinte de 64 signes, le nom et la fonction manquent', () => {
    expect(envoyer().disabled).toBeTrue();
    remplir();
    expect(envoyer().disabled).toBeFalse();
    saisir('#accuse-empreinte', 'abc');
    expect(envoyer().disabled).toBeTrue();
  });

  it('envoie l’accusé et confirme la réception consignée', async () => {
    remplir();
    expect(element<HTMLInputElement>('#accuse-code').value).toBe('SQ-GIM ');
    envoyer().click();
    fixture.detectChanges();
    expect(envoyer().disabled).toBeTrue();

    const requete = http.expectOne(adresse);
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({
      etablissement: 'SQ-GIM', empreinte, signataire: 'Marie Tremblay', fonction: 'Archiviste',
    });
    requete.flush({ code: 'SQ-GIM', accuseA: '2026-11-25T15:00:00Z', signataire: 'Marie Tremblay', fonction: 'Archiviste' });
    await stabiliser();

    const confirmation = element('[role="status"]').textContent ?? '';
    expect(confirmation).toContain('Réception consignée');
    expect(confirmation).toContain('SQ-GIM');
    expect(confirmation).toContain('Marie Tremblay (Archiviste)');
    expect(element('form')).toBeNull();
  });

  it('redit le refus du serveur près du bouton, et un refus sans détail en termes généraux', async () => {
    remplir();
    envoyer().click();
    http.expectOne(adresse).flush({ detail: 'Aucune remise en attente d’accusé.' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(element('[role="alert"]').textContent).toContain('Aucune remise en attente d’accusé.');
    expect(envoyer().disabled).toBeFalse();

    envoyer().click();
    http.expectOne(adresse).error(new ProgressEvent('error'));
    await stabiliser();
    expect(element('[role="alert"]').textContent).toContain('Vérifiez le code et l’empreinte');
  });

  it('calcule l’empreinte SHA-256 de l’archive choisie, sans l’envoyer', async () => {
    const archive = new File([new TextEncoder().encode('abc')], 'paquet.zip', { type: 'application/zip' });
    const composant = fixture.componentInstance as unknown as { calculer(fichier: File | undefined): Promise<void> };

    await composant.calculer(undefined);
    expect(element<HTMLInputElement>('#accuse-empreinte').value).toBe('');

    await composant.calculer(archive);
    fixture.detectChanges();
    expect(element<HTMLInputElement>('#accuse-empreinte').value)
      .toBe('ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad');
    http.expectNone(adresse);
  });
});

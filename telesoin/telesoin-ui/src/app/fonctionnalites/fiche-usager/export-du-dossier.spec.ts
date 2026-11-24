import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ExportDuDossier } from './export-du-dossier';
import { ArchiveDuDossier, ExportImpossible, ServiceExportDuDossier } from './service-export-du-dossier';

const USAGER = '11111111-1111-4111-8111-111111111111';

/**
 * Bouton « Exporter le dossier » (critère 3.8, ADR-0054) et choix du format (critère 22.2, ADR-0088) : l'archive
 * par défaut, le Bundle FHIR R4 sur demande; le nom et l'empreinte du fichier reçu, ou l'échec dit en clair.
 */
describe('ExportDuDossier', () => {
  let service: jasmine.SpyObj<ServiceExportDuDossier>;
  let fixture: ComponentFixture<ExportDuDossier>;

  function creer(): HTMLElement {
    fixture = TestBed.createComponent(ExportDuDossier);
    fixture.componentRef.setInput('usager', USAGER);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  async function exporter(racine: HTMLElement): Promise<void> {
    racine.querySelector<HTMLButtonElement>('button')!.click();
    await new Promise((resolu) => setTimeout(resolu));
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceExportDuDossier>('ServiceExportDuDossier', ['exporter', 'enregistrer']);
    TestBed.configureTestingModule({
      imports: [ExportDuDossier],
      providers: [{ provide: ServiceExportDuDossier, useValue: service }],
    });
  });

  it('propose l’archive par défaut, puis FHIR R4, sous un intitulé', () => {
    const racine = creer();
    const liste = racine.querySelector('select')!;
    expect(racine.querySelector('label')!.textContent).toContain("Format de l'export");
    expect(Array.from(liste.options).map((option) => option.value)).toEqual(['ARCHIVE', 'FHIR_R4']);
    expect(liste.value).toBe('ARCHIVE');
  });

  it('exporte au format choisi, puis dit le nom et l’empreinte du fichier', async () => {
    const fichier: ArchiveDuDossier = {
      nom: `dossier-${USAGER}-2026-11-20.fhir.json`,
      empreinte: 'ab'.repeat(32),
      contenu: new Blob(['{}']),
    };
    service.exporter.and.resolveTo(fichier);
    const racine = creer();
    const liste = racine.querySelector('select')!;
    liste.value = 'FHIR_R4';
    liste.dispatchEvent(new Event('change'));

    await exporter(racine);

    expect(service.exporter).toHaveBeenCalledWith(USAGER, 'FHIR_R4');
    expect(service.enregistrer).toHaveBeenCalledWith(fichier);
    expect(racine.querySelector('[role="status"]')!.textContent)
      .toContain(`Dossier exporté : ${fichier.nom}. Empreinte SHA-256 du fichier : ${'ab'.repeat(32)}.`);
    expect(racine.querySelector('[role="alert"]')).toBeNull();
    expect(racine.querySelector('button')!.disabled).toBeFalse();
  });

  it('sans empreinte transmise, le dit', async () => {
    service.exporter.and.resolveTo({ nom: 'dossier.zip', empreinte: null, contenu: new Blob(['PK']) });
    const racine = creer();

    await exporter(racine);

    expect(service.exporter).toHaveBeenCalledWith(USAGER, 'ARCHIVE');
    expect(racine.querySelector('[role="status"]')!.textContent).toContain('non transmise');
  });

  it('un refus est dit en clair', async () => {
    service.exporter.and.rejectWith(new ExportImpossible('Cet usager est introuvable dans votre établissement.'));
    const racine = creer();

    await exporter(racine);

    expect(racine.querySelector('[role="alert"]')!.textContent)
      .toContain("L'export du dossier a échoué : Cet usager est introuvable dans votre établissement.");
    expect(service.enregistrer).not.toHaveBeenCalled();
  });

  it('un fichier que le navigateur ne peut enregistrer est dit aussi', async () => {
    service.exporter.and.resolveTo({ nom: 'dossier.zip', empreinte: null, contenu: new Blob(['PK']) });
    service.enregistrer.and.throwError('refusé');
    const racine = creer();

    await exporter(racine);

    expect(racine.querySelector('[role="alert"]')!.textContent).toContain("le fichier n'a pas pu être enregistré.");
  });
});

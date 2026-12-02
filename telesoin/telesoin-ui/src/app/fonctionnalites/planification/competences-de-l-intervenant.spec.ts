import { ComponentFixture, TestBed } from '@angular/core/testing';

import { CompetencesDeLIntervenantEncart } from './competences-de-l-intervenant';
import { ServicePlanification } from './service-planification';

const PERMIS = { id: 'c-1', code: 'PERMIS', libelle: 'Permis de conduire', attribueePar: 'pilote', attribueeA: '2026-11-01' };

/** Critère 5.3 (ADR-0040) : reconnaître et retirer une compétence, sous l'agenda d'un intervenant. */
describe('Compétences de l’intervenant', () => {
  let service: jasmine.SpyObj<ServicePlanification>;
  let fixture: ComponentFixture<CompetencesDeLIntervenantEncart>;
  let annonces: string[];

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePlanification>('ServicePlanification', ['competences', 'attribuer', 'retirer']);
    TestBed.configureTestingModule({ providers: [{ provide: ServicePlanification, useValue: service }] });
  });

  async function monter(): Promise<HTMLElement> {
    fixture = TestBed.createComponent(CompetencesDeLIntervenantEncart);
    fixture.componentRef.setInput('intervenant', 'ts.cote');
    fixture.componentRef.setInput('competences', [{ id: 'c-1', code: 'PERMIS', libelle: 'Permis de conduire', active: true }]);
    annonces = [];
    fixture.componentInstance.annonce.subscribe((message) => annonces.push(message));
    fixture.detectChanges();
    await stabiliser();
    return fixture.nativeElement as HTMLElement;
  }

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  async function soumettre(page: HTMLElement): Promise<void> {
    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
  }

  it('lit, reconnaît puis retire une compétence, chaque geste annoncé', async () => {
    service.competences.and.resolveTo({ intervenant: 'ts.cote', competences: [] });
    const page = await monter();
    expect(page.querySelector('h2')?.textContent?.trim()).toBe('Compétences reconnues à ts.cote');
    expect(page.querySelector('li')?.textContent?.trim()).toBe('Aucune compétence reconnue.');

    await soumettre(page);
    expect(service.attribuer).not.toHaveBeenCalled();

    const liste = page.querySelector<HTMLSelectElement>('select')!;
    liste.value = 'c-1';
    liste.dispatchEvent(new Event('change'));
    service.attribuer.and.resolveTo({ intervenant: 'ts.cote', competences: [PERMIS] });
    await soumettre(page);
    expect(service.attribuer).toHaveBeenCalledWith('ts.cote', 'c-1', null);
    expect(page.querySelector('li .ligne__meta')?.textContent?.trim()).toBe('Reconnue par pilote · sans échéance');
    expect(annonces).toEqual(['Compétence reconnue.']);

    service.retirer.and.resolveTo({ intervenant: 'ts.cote', competences: [] });
    page.querySelector<HTMLButtonElement>('li button')!.click();
    await stabiliser();
    expect(service.retirer).toHaveBeenCalledWith('ts.cote', 'c-1');
    expect(annonces).toEqual(['Compétence reconnue.', 'Compétence retirée.']);
  });

  it('les refus sont laissés à l’intercepteur : rien n’est annoncé', async () => {
    service.competences.and.resolveTo({ intervenant: 'ts.cote', competences: [PERMIS] });
    const page = await monter();
    service.retirer.and.rejectWith(new Error('refus'));
    page.querySelector<HTMLButtonElement>('li button')!.click();
    await stabiliser();
    const liste = page.querySelector<HTMLSelectElement>('select')!;
    liste.value = 'c-1';
    liste.dispatchEvent(new Event('change'));
    service.attribuer.and.rejectWith(new Error('refus'));
    await soumettre(page);
    expect(annonces).toEqual([]);

    service.competences.and.rejectWith(new Error('refus'));
    fixture.componentRef.setInput('intervenant', 'inf.tremblay');
    await stabiliser();
    expect(page.querySelector('li')?.textContent?.trim()).toBe('Aucune compétence reconnue.');
  });

  it('US-582 : la date de validité part avec la compétence, et se dit en mots — valide jusqu’au, ou échue', async () => {
    service.competences.and.resolveTo({ intervenant: 'ts.cote', competences: [
      { ...PERMIS, valideJusquau: '2027-12-31', echue: false },
      { ...PERMIS, id: 'c-2', libelle: 'RCR', valideJusquau: '2026-11-20', echue: true },
    ] });
    const page = await monter();
    expect([...page.querySelectorAll('li .ligne__meta')].map((meta) => meta.textContent?.trim())).toEqual([
      'Reconnue par pilote · valide jusqu’au 2027-12-31',
      'Reconnue par pilote · échue : valide jusqu’au 2026-11-20 seulement',
    ]);
    expect(page.querySelector('#competence-valide-jusqu-au')!.getAttribute('aria-describedby')).toBe('aide-valide-jusqu-au');

    const liste = page.querySelector<HTMLSelectElement>('select')!;
    liste.value = 'c-1';
    liste.dispatchEvent(new Event('change'));
    const date = page.querySelector<HTMLInputElement>('#competence-valide-jusqu-au')!;
    date.value = '2028-01-31';
    date.dispatchEvent(new Event('input'));
    service.attribuer.and.resolveTo({ intervenant: 'ts.cote', competences: [] });
    await soumettre(page);
    expect(service.attribuer).toHaveBeenCalledWith('ts.cote', 'c-1', '2028-01-31');
    expect((fixture.componentInstance as unknown as { valideJusquau: string }).valideJusquau)
      .withContext('la saisie repart à vide pour la compétence suivante').toBe('');
  });
});

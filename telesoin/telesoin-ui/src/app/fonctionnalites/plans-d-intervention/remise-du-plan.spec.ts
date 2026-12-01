import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RemiseDuPlan } from './remise-du-plan';
import { PlanRemis, RemiseImpossible, ServicePlanRemis } from './service-plan-remis';

const USAGER = '11111111-1111-4111-8111-111111111111';
const PLAN = '22222222-2222-4222-8222-222222222222';

/**
 * « Remettre le plan à l'usager » (addenda 1, Q19; ADR-0179) : la version affichée, dans la langue choisie — celle de
 * l'interface d'abord —; le nom du PDF produit, ou l'échec dit en clair.
 */
describe('RemiseDuPlan', () => {
  let service: jasmine.SpyObj<ServicePlanRemis>;
  let fixture: ComponentFixture<RemiseDuPlan>;

  function creer(): HTMLElement {
    fixture = TestBed.createComponent(RemiseDuPlan);
    fixture.componentRef.setInput('usager', USAGER);
    fixture.componentRef.setInput('plan', PLAN);
    fixture.componentRef.setInput('version', 2);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  async function produire(racine: HTMLElement): Promise<void> {
    racine.querySelector<HTMLButtonElement>('button')!.click();
    await new Promise((resolu) => setTimeout(resolu));
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServicePlanRemis>('ServicePlanRemis', ['remettre', 'enregistrer']);
    TestBed.configureTestingModule({
      imports: [RemiseDuPlan],
      providers: [{ provide: ServicePlanRemis, useValue: service }],
    });
  });

  it('nomme la version remise et propose chaque langue, nommée dans sa langue, sous un intitulé', () => {
    const racine = creer();
    expect(racine.querySelector('h4')!.textContent).toContain("Remettre le plan à l'usager");
    expect(racine.textContent).toContain('La version 2');
    const liste = racine.querySelector<HTMLSelectElement>('#remise-langue')!;
    expect(racine.querySelector('label[for="remise-langue"]')!.textContent).toContain('Langue du document');
    expect(Array.from(liste.options).map((option) => [option.value, option.lang, option.textContent!.trim()]))
      .toEqual([['fr', 'fr', 'Français'], ['en', 'en', 'English']]);
    expect(liste.value).toBe('fr');
  });

  it('produit la version affichée dans la langue choisie, l’enregistre, puis dit son nom', async () => {
    const remis: PlanRemis = { nom: 'plan-d-intervention-v2.pdf', contenu: new Blob(['%PDF-']) };
    service.remettre.and.resolveTo(remis);
    const racine = creer();
    const liste = racine.querySelector<HTMLSelectElement>('#remise-langue')!;
    liste.value = 'en';
    liste.dispatchEvent(new Event('change'));

    await produire(racine);

    expect(service.remettre).toHaveBeenCalledWith(USAGER, PLAN, 2, 'en');
    expect(service.enregistrer).toHaveBeenCalledWith(remis);
    expect(racine.querySelector('[role="status"]')!.textContent).toContain('Plan produit : plan-d-intervention-v2.pdf.');
    expect(racine.querySelector('[role="alert"]')).toBeNull();
    expect(racine.querySelector('button')!.disabled).toBeFalse();
  });

  it('un refus est dit en clair', async () => {
    service.remettre.and.rejectWith(new RemiseImpossible('Ce plan, ou cette version, est introuvable pour cet usager.'));
    const racine = creer();

    await produire(racine);

    expect(racine.querySelector('[role="alert"]')!.textContent)
      .toContain('Le plan n’a pas été produit : Ce plan, ou cette version, est introuvable pour cet usager.');
    expect(racine.querySelector('[role="status"]')!.textContent!.trim()).toBe('');
  });

  it('un fichier que le navigateur n’a pu enregistrer est dit aussi', async () => {
    service.remettre.and.resolveTo({ nom: 'plan.pdf', contenu: new Blob() });
    service.enregistrer.and.throwError('bloqué');
    const racine = creer();

    await produire(racine);

    expect(racine.querySelector('[role="alert"]')!.textContent).toContain('n’a pas pu être enregistré');
  });

  it('pendant la production, le bouton est occupé et le dit', async () => {
    let terminer!: (remis: PlanRemis) => void;
    service.remettre.and.returnValue(new Promise((resolu) => (terminer = resolu)));
    const racine = creer();
    racine.querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();

    const bouton = racine.querySelector<HTMLButtonElement>('button')!;
    expect(bouton.disabled).toBeTrue();
    expect(bouton.getAttribute('aria-busy')).toBe('true');
    expect(bouton.textContent).toContain('Production en cours');
    terminer({ nom: 'plan.pdf', contenu: new Blob() });
    await produire(racine);
  });
});

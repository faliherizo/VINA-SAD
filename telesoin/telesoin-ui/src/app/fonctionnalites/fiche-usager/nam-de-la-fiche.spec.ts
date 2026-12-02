import { ComponentFixture, TestBed } from '@angular/core/testing';

import { NamDeLaFiche, namMasqueAuCentre } from './nam-de-la-fiche';
import { ServiceFicheUsager } from './service-fiche-usager';

const LOUISE = 'u-louise';
const ROBERT = 'u-robert';

/**
 * Le NAM de la fiche (maquette E05, Q-E05-2; ADR-0181, note 3) : masqué par défaut, affiché par un geste que le
 * serveur consigne — et le NAM montré est celui que rend ce geste, jamais celui que la fiche a reçu.
 */
describe('NamDeLaFiche', () => {
  let service: jasmine.SpyObj<ServiceFicheUsager>;
  let fixture: ComponentFixture<NamDeLaFiche>;

  function creer(usager = LOUISE, nam = 'TREL48031216'): HTMLElement {
    fixture = TestBed.createComponent(NamDeLaFiche);
    fixture.componentRef.setInput('usager', usager);
    fixture.componentRef.setInput('nam', nam);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  async function cliquer(racine: HTMLElement): Promise<void> {
    racine.querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceFicheUsager>('ServiceFicheUsager', ['afficherLeNam']);
    TestBed.configureTestingModule({
      imports: [NamDeLaFiche],
      providers: [{ provide: ServiceFicheUsager, useValue: service }],
    });
  });

  it('masque le centre du NAM, séparateurs ignorés', () => {
    expect(namMasqueAuCentre('TREL48031216')).toBe('TREL •••• 1216');
    expect(namMasqueAuCentre('trel-4803-1216')).toBe('TREL •••• 1216');
  });

  it('montre le NAM masqué par défaut, avec un nom accessible qui le dit, sans rien demander au serveur', () => {
    const racine = creer();

    expect(racine.querySelector('.nam[aria-hidden="true"]')!.textContent!.trim()).toBe('TREL •••• 1216');
    expect(racine.querySelector('.ts-lecteur-ecran')!.textContent)
      .toContain('Numéro d’assurance maladie masqué, se terminant par 1216');
    expect(racine.textContent).not.toContain('4803');
    expect(racine.querySelector('button')!.textContent!.trim()).toBe('Afficher le NAM');
    expect(racine.querySelector('button')!.getAttribute('aria-describedby')).toBe('aide-affichage-du-nam');
    expect(racine.querySelector('#aide-affichage-du-nam')!.textContent).toContain('consigné au journal des accès');
    expect(service.afficherLeNam).not.toHaveBeenCalled();
  });

  it('« Afficher le NAM » montre le NAM rendu par le geste, puis « Masquer le NAM » le masque sans appel', async () => {
    service.afficherLeNam.and.resolveTo({ nam: 'TREL48031216', namFormate: 'TREL-4803-1216' });
    const racine = creer();

    await cliquer(racine);

    expect(service.afficherLeNam).toHaveBeenCalledOnceWith(LOUISE);
    expect(racine.querySelector('.nam')!.textContent!.trim()).toBe('TREL-4803-1216');
    expect(racine.querySelector('.ts-lecteur-ecran')).toBeNull();
    expect(racine.querySelector('button')!.textContent!.trim()).toBe('Masquer le NAM');
    expect(racine.querySelector('button')!.disabled).toBeFalse();

    await cliquer(racine);

    expect(service.afficherLeNam).toHaveBeenCalledTimes(1);
    expect(racine.querySelector('.nam')!.textContent!.trim()).toBe('TREL •••• 1216');
    expect(racine.querySelector('button')!.textContent!.trim()).toBe('Afficher le NAM');
  });

  it('pendant la demande, le bouton est occupé et désactivé', async () => {
    let rendre!: (valeur: { nam: string; namFormate: string }) => void;
    service.afficherLeNam.and.returnValue(new Promise((resolu) => (rendre = resolu)));
    const racine = creer();

    racine.querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();

    const bouton = racine.querySelector('button')!;
    expect(bouton.disabled).toBeTrue();
    expect(bouton.getAttribute('aria-busy')).toBe('true');

    rendre({ nam: 'TREL48031216', namFormate: 'TREL-4803-1216' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(bouton.disabled).toBeFalse();
    expect(bouton.getAttribute('aria-busy')).toBeNull();
  });

  it('un refus ou une panne est dit, et le NAM reste masqué', async () => {
    service.afficherLeNam.and.rejectWith(new Error('403'));
    const racine = creer();

    await cliquer(racine);

    expect(racine.querySelector('[role="alert"]')!.textContent)
      .toContain('Le NAM ne peut pas être affiché pour le moment.');
    expect(racine.querySelector('.nam')!.textContent!.trim()).toBe('TREL •••• 1216');

    service.afficherLeNam.and.resolveTo({ nam: 'TREL48031216', namFormate: 'TREL-4803-1216' });
    await cliquer(racine);
    expect(racine.querySelector('[role="alert"]')).toBeNull();
  });

  it('passer à un autre usager masque de nouveau le NAM', async () => {
    service.afficherLeNam.and.resolveTo({ nam: 'TREL48031216', namFormate: 'TREL-4803-1216' });
    const racine = creer();
    await cliquer(racine);

    fixture.componentRef.setInput('usager', ROBERT);
    fixture.componentRef.setInput('nam', 'GAGR52110518');
    fixture.detectChanges();

    expect(racine.querySelector('.nam')!.textContent!.trim()).toBe('GAGR •••• 0518');
    expect(racine.querySelector('button')!.textContent!.trim()).toBe('Afficher le NAM');
  });
});

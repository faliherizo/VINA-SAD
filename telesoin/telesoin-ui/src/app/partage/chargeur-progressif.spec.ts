import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ChargeurProgressif } from './chargeur-progressif';

/** Pied de liste : la sentinelle et le bouton demandent la suite; jamais deux fois, jamais après la fin. */
describe('ChargeurProgressif', () => {
  let fixture: ComponentFixture<ChargeurProgressif>;
  let croiser: (visible: boolean) => void;
  let observes: Element[];
  let deconnecte: jasmine.Spy;
  let demandes: number;
  const natif = window.IntersectionObserver;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  beforeEach(() => {
    observes = [];
    deconnecte = jasmine.createSpy('disconnect');
    window.IntersectionObserver = class {
      constructor(rappel: IntersectionObserverCallback, options?: IntersectionObserverInit) {
        expect(options?.rootMargin).withContext('demandée avant d’atteindre l’écran').toBe('300px');
        croiser = (visible) =>
          rappel([{ isIntersecting: visible } as IntersectionObserverEntry], this as unknown as IntersectionObserver);
      }
      observe(element: Element): void {
        observes.push(element);
      }
      unobserve(element: Element): void {
        observes = observes.filter((observe) => observe !== element);
      }
      disconnect = deconnecte;
    } as unknown as typeof IntersectionObserver;

    demandes = 0;
    fixture = TestBed.createComponent(ChargeurProgressif);
    fixture.componentInstance.chargerLaSuite.subscribe(() => demandes++);
    regler({ charges: 10, total: 412, resteACharger: true });
  });

  afterEach(() => (window.IntersectionObserver = natif));

  function regler(entrees: Record<string, unknown>): void {
    for (const [nom, valeur] of Object.entries(entrees)) {
      fixture.componentRef.setInput(nom, valeur);
    }
    fixture.detectChanges();
  }

  it('annonce où l’on en est', () => {
    expect(racine().querySelector('[role="status"]')!.textContent!.replace(/\s+/g, ' ').trim())
      .toBe('10 sur 412 éléments');
  });

  it('demande la suite quand la sentinelle approche, non quand elle s’éloigne', () => {
    expect(observes.length).toBe(1);
    croiser(false);
    expect(demandes).toBe(0);
    croiser(true);
    expect(demandes).toBe(1);
  });

  it('n’en demande pas une seconde pendant la lecture; le bouton reste atteignable et le dit', () => {
    regler({ enChargement: true });
    croiser(true);
    expect(demandes).toBe(0);
    const bouton = racine().querySelector('button')!;
    expect(bouton.disabled).toBeFalse();
    expect(bouton.getAttribute('aria-busy')).toBe('true');
    expect(bouton.textContent).toContain('Chargement…');
  });

  it('réarme l’observation à chaque tranche reçue, non après une lecture échouée', () => {
    let rearmements = 0;
    const suivre = (entrees: Record<string, unknown>) => {
      const avant = observes;
      regler(entrees);
      if (observes !== avant) rearmements++;
    };
    suivre({ enChargement: true });
    suivre({ enChargement: false });
    expect(rearmements).withContext('échec : le compte n’a pas bougé').toBe(0);
    suivre({ charges: 20 });
    expect(rearmements).toBe(1);
    expect(observes.length).toBe(1);
  });

  it('le bouton demande la suite sans défilement', () => {
    racine().querySelector('button')!.click();
    expect(demandes).toBe(1);
  });

  it('à la fin, retire la commande, cesse d’observer et ne demande plus rien', () => {
    regler({ resteACharger: false });
    expect(racine().querySelector('button')).toBeNull();
    expect(observes).toEqual([]);
    croiser(true);
    expect(demandes).toBe(0);
  });

  it('cesse d’observer quand la liste est quittée', () => {
    fixture.destroy();
    expect(deconnecte).toHaveBeenCalledTimes(1);
  });
});

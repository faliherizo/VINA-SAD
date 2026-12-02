import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ObjetsConnectes } from './objets-connectes';
import { ServiceObjetsConnectes, VueAppairage } from './service-objets-connectes';

/**
 * Clore un appairage demande son motif sous la ligne de l'appareil, dans le flux : le motif courant est
 * proposé, un motif vide est signalé à côté du champ, et un refus garde la saisie.
 */
describe('Objets connectés — clôture d’un appairage', () => {
  const appairage: VueAppairage = {
    numeroDeSerie: 'OXY-001', codeModele: 'NONIN', fabricant: 'Nonin', modele: '3230', famille: 'OXYMETRE',
    protocole: 'BLE', format: null, usager: 'u-1', appairePar: 'mag.roy', appaireA: '2026-11-01T12:00:00Z',
    termineA: null, motifDeFin: null, actif: true,
  };

  let service: jasmine.SpyObj<ServiceObjetsConnectes>;
  let fixture: ComponentFixture<ObjetsConnectes>;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const bouton = (debut: string): HTMLButtonElement =>
    [...racine().querySelectorAll<HTMLButtonElement>('button')].find((candidat) => candidat.textContent!.trim().startsWith(debut))!;

  async function stabiliser(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function confirmer(): void {
    racine().querySelector('ts-saisie-dans-le-flux form')!.dispatchEvent(new Event('submit', { cancelable: true }));
  }

  beforeEach(async () => {
    const elements = signal<readonly VueAppairage[]>([appairage]);
    service = jasmine.createSpyObj<ServiceObjetsConnectes>(
      'ServiceObjetsConnectes',
      ['rafraichir', 'clore', 'inspecter', 'appairer', 'simuler', 'deposerLaSimulation', 'basculerSansTelephone', 'chargerLaSuite'],
      {
        catalogue: signal([]),
        elements,
        enChargement: signal(false),
        trames: signal([]),
        inspecte: signal(null),
        simulation: signal(null),
        sansTelephone: signal(false),
        total: computed(() => elements().length),
        nombreCharges: computed(() => elements().length),
        resteACharger: signal(false),
        appareilsActifs: computed(() => elements().filter((ligne) => ligne.actif).length),
      },
    );
    service.rafraichir.and.resolveTo();
    service.clore.and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [ObjetsConnectes],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ServiceObjetsConnectes, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeUnDes: () => true, possedeLaPermission: () => true } },
      ],
    });
    fixture = TestBed.createComponent(ObjetsConnectes);
    document.body.appendChild(fixture.nativeElement);
    await stabiliser();
  });

  afterEach(() => racine().remove());

  it('le motif s’ouvre sous la ligne, le motif courant proposé; vidé, il est exigé; confirmé, il part', async () => {
    const declencheur = bouton('Clore');
    declencheur.click();
    await stabiliser();

    expect(declencheur.getAttribute('aria-expanded')).toBe('true');
    const ligne = racine().querySelector('tr.saisie-de-cloture')!;
    expect(ligne.querySelector('td')!.getAttribute('colspan')).toBe('7');
    expect(ligne.querySelector('#cloture-OXY-001-titre')!.textContent).toContain('Clore l’appairage OXY-001');
    const motif = ligne.querySelector<HTMLInputElement>('#cloture-OXY-001-motif')!;
    expect(motif.value).toBe('Récupération de fin de suivi');
    expect(document.activeElement).toBe(motif);

    motif.value = ' ';
    motif.dispatchEvent(new Event('input'));
    confirmer();
    await stabiliser();
    expect(service.clore).not.toHaveBeenCalled();
    expect(ligne.querySelector('#cloture-OXY-001-motif-erreur')).not.toBeNull();

    motif.value = 'Appareil perdu';
    motif.dispatchEvent(new Event('input'));
    confirmer();
    await stabiliser();
    expect(service.clore).toHaveBeenCalledOnceWith('OXY-001', 'Appareil perdu');
    expect(racine().querySelector('tr.saisie-de-cloture')).toBeNull();
    expect(document.activeElement).toBe(declencheur);
  });

  it('un refus garde le motif ouvert; Annuler, comme un second clic, le referme', async () => {
    service.clore.and.resolveTo(false);
    bouton('Clore').click();
    await stabiliser();
    confirmer();
    await stabiliser();
    expect(service.clore).toHaveBeenCalledOnceWith('OXY-001', 'Récupération de fin de suivi');
    expect(racine().querySelector('tr.saisie-de-cloture')).not.toBeNull();

    bouton('Annuler').click();
    await stabiliser();
    expect(racine().querySelector('tr.saisie-de-cloture')).toBeNull();

    bouton('Clore').click();
    await stabiliser();
    bouton('Clore').click();
    await stabiliser();
    expect(racine().querySelector('tr.saisie-de-cloture')).toBeNull();
  });
});

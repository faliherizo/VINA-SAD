import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ServiceTaches, VueTache, VueTransition } from './service-taches';
import { Taches } from './taches';

/**
 * Une transition à motif (DYN-08) demande son motif sous la ligne de la tâche, dans le flux : plus de
 * fenêtre du navigateur, un motif vide est signalé à côté du champ, et un refus garde la saisie.
 */
describe('Tâches de suivi — transition à motif', () => {
  const ecarter: VueTransition = { code: 'ECARTER', libelle: 'Écarter', motifExige: true, realisationExigee: false };
  const soumettre: VueTransition = { code: 'SOUMETTRE', libelle: 'Soumettre', motifExige: false, realisationExigee: false };
  const tache = {
    identifiant: 't-1', usager: 'u-1', nomUsager: 'Jeanne Roy', libelle: 'Rappeler la famille', echeance: '2026-12-03',
    assigneA: 'inf.roy', equipeAssignee: null, etat: 'A_FAIRE', libelleEtat: 'À faire', origine: 'MANUELLE',
    libelleOrigine: 'Manuelle', enRetard: false, motifDeCloture: null, creePar: 'inf.roy', creeeA: '2026-12-01',
    etatDuCycle: 'A_FAIRE', transitions: [ecarter, soumettre], motifDeReassignationExige: false,
  } as unknown as VueTache;

  let service: jasmine.SpyObj<ServiceTaches>;
  let fixture: ComponentFixture<Taches>;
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
    const elements = signal<readonly VueTache[]>([tache]);
    service = jasmine.createSpyObj<ServiceTaches>(
      'ServiceTaches',
      ['rafraichir', 'transiter', 'achever', 'historique', 'reassigner', 'ouvrir', 'filtrerParEtat', 'basculerLeRetard', 'chargerLaSuite'],
      {
        elements,
        enChargement: signal(false),
        compteurs: signal(null),
        etat: signal('A_FAIRE'),
        enRetardSeulement: signal(false),
        total: computed(() => elements().length),
        nombreCharges: computed(() => elements().length),
        resteACharger: signal(false),
      },
    );
    service.rafraichir.and.resolveTo();
    service.transiter.and.resolveTo(true);
    TestBed.configureTestingModule({
      imports: [Taches],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ServiceTaches, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeUnDes: () => true, possedeLaPermission: () => true } },
      ],
    });
    fixture = TestBed.createComponent(Taches);
    document.body.appendChild(fixture.nativeElement);
    await stabiliser();
  });

  afterEach(() => racine().remove());

  it('sans motif exigé, la transition part aussitôt', async () => {
    bouton('Soumettre').click();
    await stabiliser();
    expect(service.transiter).toHaveBeenCalledOnceWith('t-1', soumettre);
    expect(racine().querySelector('ts-saisie-dans-le-flux')).toBeNull();
  });

  it('le motif s’ouvre sous la ligne, exige une réponse, puis part et se referme', async () => {
    const declencheur = bouton('Écarter…');
    declencheur.click();
    await stabiliser();

    expect(declencheur.getAttribute('aria-expanded')).toBe('true');
    const ligne = racine().querySelector('tr.saisie-du-motif')!;
    expect(ligne.querySelector('td')!.getAttribute('colspan')).toBe('7');
    expect(ligne.querySelector('#motif-t-1-titre')!.textContent).toContain('Écarter — « Rappeler la famille »');
    const motif = ligne.querySelector<HTMLTextAreaElement>('#motif-t-1-motif')!;
    expect(document.activeElement).toBe(motif);
    expect(ligne.querySelector('label')!.textContent).toBe('Motif (obligatoire)');

    confirmer();
    await stabiliser();
    expect(service.transiter).not.toHaveBeenCalled();
    expect(ligne.querySelector('#motif-t-1-motif-erreur')).not.toBeNull();

    motif.value = 'Doublon d’une autre demande';
    motif.dispatchEvent(new Event('input'));
    confirmer();
    await stabiliser();
    expect(service.transiter).toHaveBeenCalledOnceWith('t-1', ecarter, 'Doublon d’une autre demande');
    expect(racine().querySelector('tr.saisie-du-motif')).toBeNull();
    expect(document.activeElement).toBe(declencheur);
  });

  it('un refus garde le motif ouvert; Annuler, comme un second clic, le referme sans rien envoyer', async () => {
    service.transiter.and.resolveTo(false);
    bouton('Écarter…').click();
    await stabiliser();
    const motif = racine().querySelector<HTMLTextAreaElement>('#motif-t-1-motif')!;
    motif.value = 'Hors délai';
    motif.dispatchEvent(new Event('input'));
    confirmer();
    await stabiliser();
    expect(racine().querySelector('tr.saisie-du-motif')).not.toBeNull();

    bouton('Annuler').click();
    await stabiliser();
    expect(racine().querySelector('tr.saisie-du-motif')).toBeNull();

    bouton('Écarter…').click();
    await stabiliser();
    bouton('Écarter…').click();
    await stabiliser();
    expect(racine().querySelector('tr.saisie-du-motif')).toBeNull();
    expect(service.transiter).toHaveBeenCalledTimes(1);
  });
});

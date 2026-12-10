import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { RouteExecutee, VueEtapeExecutee, VueExecution } from './route-executee';

/** Route exécutée comparée au plan (critère 6.6, ADR-0070) : constat, écart, séquence, et motif des écarts. */
describe('Route exécutée', () => {
  let fixture: ComponentFixture<RouteExecutee>;
  let http: HttpTestingController;
  const url = urlApi('/api/planification/equipes/e-1/routes/execution');
  const motifs = urlApi('/api/referentiels/motif-d-ecart-de-route');
  const aLHeure: VueEtapeExecutee = {
    occurrence: 'o-1', lieu: '12, rue des Érables', rangPrevu: 1, arriveePrevue: '2026-11-24T09:00',
    departPrevu: '2026-11-24T09:45', arriveeReelle: '2026-11-24T09:05', departReel: '2026-11-24T09:50', rangReel: 1,
    ponctualite: 'A_L_HEURE', enClair: 'À l\'heure', ecartMinutes: 5, horsSequence: false, aJustifier: false,
    justification: null,
  };
  const enRetard: VueEtapeExecutee = {
    ...aLHeure, occurrence: 'o-2', lieu: null, rangPrevu: 2, arriveePrevue: '2026-11-24T10:00',
    arriveeReelle: '2026-11-24T09:20', rangReel: 1, ponctualite: 'EN_AVANCE', enClair: 'Arrivée en avance',
    ecartMinutes: -40, horsSequence: true, aJustifier: true,
  };
  const nonConstatee: VueEtapeExecutee = {
    ...aLHeure, occurrence: 'o-3', rangPrevu: 3, arriveeReelle: null, departReel: null, rangReel: null,
    ponctualite: 'NON_CONSTATEE', enClair: 'Non constatée : aucun service rendu confirmé', ecartMinutes: 0,
    aJustifier: true, justification: { motif: 'Usager absent ou en retard', precision: 'Personne au domicile', par: 'pilote',
      le: '2026-11-24T16:00' },
  };
  const execution: VueExecution = {
    version: 2, jour: '2026-11-24', toleranceMinutes: 15, traceRecueillie: false,
    routes: [{ intervenant: 'inf.a', etapes: [aLHeure, enRetard, nonConstatee], ecartsNonJustifies: 1,
      tracePlanifie: null, traceExecutee: null }],
  };
  /** CLSC, rue des Érables, CLSC; puis deux positions relevées pendant la tournée (ADR-0207). */
  const tracee: VueExecution = {
    ...execution, traceRecueillie: true,
    routes: [{ ...execution.routes[0], tracePlanifie: 'stufHvkfaLbuBfiBcuBgiB',
      traceExecutee: { polyligne: '_}sfHnwgaLn}@n}@', positions: 2, premiere: '2026-11-24T09:45', derniere: '2026-11-24T10:10' } }],
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim() === texte)!;
  }

  function choisir(id: string, valeur: string): void {
    const liste = racine().querySelector<HTMLSelectElement>(`#${id}`)!;
    liste.value = valeur;
    liste.dispatchEvent(new Event('change'));
  }

  async function comparer(reponse: VueExecution = execution): Promise<void> {
    bouton('Comparer au réalisé').click();
    await stabiliser();
    http.expectOne(motifs).flush([{ id: 'm-1', code: 'CIRCULATION', libelle: 'Circulation ou conditions routières' }]);
    await stabiliser();
    const lecture = http.expectOne((r) => r.url === url);
    expect(lecture.request.params.get('jour')).toBe('2026-11-24');
    lecture.flush(reponse);
    await stabiliser();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [RouteExecutee], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(RouteExecutee);
    fixture.componentRef.setInput('equipe', 'e-1');
    fixture.componentRef.setInput('jour', '2026-11-24');
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('compare le plan au réalisé : constat en mots, écart signé, séquence, motif ou « À motiver »', async () => {
    await comparer();
    const texte = racine().textContent!;
    expect(texte).toContain('Version 2 du plan — tolérance de 15 minutes');
    expect(texte).toContain('1 écart(s) à motiver');
    const lignes = racine().querySelectorAll('tbody tr');
    expect(lignes.length).toBe(3);
    expect(lignes[0].textContent).toContain('09:00');
    expect(lignes[0].textContent).toContain('+5 min');
    expect(lignes[0].textContent).toContain('Aucun écart');
    expect(lignes[1].textContent).toContain('-40 min');
    expect(lignes[1].textContent).toContain('Lieu inconnu');
    expect(lignes[1].textContent).toContain('faite au rang 1, hors séquence');
    expect(lignes[1].textContent).toContain('À motiver');
    expect(lignes[2].textContent).toContain('Non constatée');
    expect(lignes[2].textContent).toContain('Usager absent ou en retard — Personne au domicile (pilote)');
    expect(racine().querySelectorAll('#ecart-visite option').length).toBe(3);
  });

  it('ADR-0207 : recueil éteint, la vue le dit et ne dessine aucun tracé', async () => {
    await comparer();
    expect(racine().textContent).toContain('Le tracé de la route exécutée n\'est pas recueilli');
    expect(racine().querySelector('ts-trace-comparee')).toBeNull();
  });

  it('ADR-0207 : recueil allumé, chaque route montre son tracé planifié et son tracé exécuté', async () => {
    await comparer(tracee);
    expect(racine().textContent).not.toContain('n\'est pas recueilli');
    const trace = racine().querySelector('ts-trace-comparee')!;
    expect(trace.querySelector('.trace__planifie')).not.toBeNull();
    expect(trace.querySelector('.trace__execute')).not.toBeNull();
    expect(trace.textContent).toContain('2 position(s) relevée(s) pendant la tournée de inf.a, de 09:45 à 10:10.');
  });

  it('motive un écart : visite, motif et précision partent; la route se relit', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    await comparer();
    expect(bouton('Motiver l’écart').disabled).toBeTrue();
    choisir('ecart-visite', 'o-2');
    choisir('ecart-motif', 'm-1');
    const precision = racine().querySelector<HTMLInputElement>('#ecart-precision')!;
    precision.value = ' Pont fermé ';
    precision.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    bouton('Motiver l’écart').click();
    const envoi = http.expectOne(`${url}/justifications`);
    expect(envoi.request.body).toEqual({ jour: '2026-11-24', occurrence: 'o-2', motif: 'm-1', precision: 'Pont fermé' });
    envoi.flush({ ...execution, routes: [{ ...execution.routes[0], ecartsNonJustifies: 0 }] });
    await stabiliser();
    expect(succes).toHaveBeenCalled();
    expect(racine().textContent).toContain('0 écart(s) à motiver');
  });

  it('un refus laisse l’écran tel quel; sans plan, rien ne s’affiche; les motifs ne se rechargent pas', async () => {
    await comparer();
    choisir('ecart-visite', 'o-2');
    choisir('ecart-motif', 'm-1');
    fixture.detectChanges();
    bouton('Motiver l’écart').click();
    http.expectOne(`${url}/justifications`).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().textContent).toContain('1 écart(s) à motiver');

    bouton('Comparer au réalisé').click();
    await stabiliser();
    http.expectOne((r) => r.url === url).flush({}, { status: 422, statusText: 'Aucun plan' });
    await stabiliser();
    expect(racine().querySelector('table')).toBeNull();
  });

  it('sans motifs disponibles, la comparaison se fait quand même', async () => {
    bouton('Comparer au réalisé').click();
    await stabiliser();
    http.expectOne(motifs).flush({}, { status: 500, statusText: 'Panne' });
    await stabiliser();
    http.expectOne((r) => r.url === url).flush({ ...execution, routes: [] });
    await stabiliser();
    expect(racine().querySelector('#ecart-motif')).toBeNull();
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { InterventionSuivie, SuiviDesInterventions } from './service-suivi-des-interventions';
import { SuiviDesInterventionsEcran } from './suivi-des-interventions';

/**
 * Suivi des interventions (critère 5.6, ADR-0051), écran seul ou vue de la page Services rendus (US-577) : le
 * décompte par état, la liste filtrée, l'état écrit en toutes lettres, et le refus du serveur dit en clair.
 */
describe('Suivi des interventions', () => {
  let fixture: ComponentFixture<SuiviDesInterventionsEcran>;
  let http: HttpTestingController;
  const URL = urlApi('/api/services-rendus/suivi-des-interventions');
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function intervention(autres: Partial<InterventionSuivie> = {}): InterventionSuivie {
    return {
      occurrence: 'o1', jour: '2027-03-02', debut: '2027-03-02T09:00:00', fin: '2027-03-02T10:00:00',
      mode: { id: 'DOMICILE', libelle: 'À domicile' }, service: { id: 's1', libelle: 'Aide à domicile' },
      usager: { identifiant: 'u1', nom: 'Boucher, Sophie' }, participants: ['inf.tremblay'], etat: 'REALISEE',
      libelleEtat: 'Réalisée', statut: 'Réalisé', deplacee: false, consignes: [], ...autres,
    };
  }

  function suivi(autres: Partial<SuiviDesInterventions> = {}): SuiviDesInterventions {
    return {
      du: '2027-03-01', au: '2027-03-31', equipe: 'e1', etat: null, intervenant: null,
      equipes: [{ id: 'e1', libelle: 'SAD Est' }], etats: [{ id: 'REALISEE', libelle: 'Réalisée' }],
      intervenants: ['inf.tremblay'], decompte: [{ etat: 'REALISEE', libelle: 'Réalisée', nombre: 1 }], total: 1,
      interventions: [intervention(), intervention({ occurrence: 'o2', usager: null, statut: null, libelleEtat: 'Non assignée' })],
      ...autres,
    };
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function creer(integree: boolean): void {
    TestBed.configureTestingModule({
      imports: [SuiviDesInterventionsEcran],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(SuiviDesInterventionsEcran);
    fixture.componentRef.setInput('integree', integree);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  it('seul, porte son titre de page; lit le mois par défaut, le décompte et chaque état écrit', async () => {
    creer(false);
    http.expectOne(URL).flush(suivi());
    await stabiliser();

    expect(racine().querySelector('h1')!.textContent).toContain('Suivi des interventions');
    expect(racine().querySelector('.decompte')!.textContent).toContain('Réalisée');
    const lignes = racine().querySelectorAll('.liste > li');
    expect(lignes.length).toBe(2);
    expect(lignes[0].textContent).toContain('Boucher, Sophie');
    expect(lignes[0].textContent).toContain('Réalisée');
    expect(lignes[1].textContent).toContain('Sans usager');
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('2027-03-01');
    expect((racine().querySelector('#suivi-equipe') as HTMLSelectElement).value).toBe('e1');
    expect(racine().querySelector('.totaux')!.textContent).toBe('Du 2027-03-01 au 2027-03-31 — 1 intervention(s).');
  });

  it('filtré par état, le total dit combien de ses interventions sont à cet état et affichées', async () => {
    creer(true);
    http.expectOne(URL).flush(suivi({ etat: 'REALISEE', total: 12, interventions: [intervention()] }));
    await stabiliser();
    expect(racine().querySelector('.totaux')!.textContent)
      .toBe('Du 2027-03-01 au 2027-03-31 — 12 intervention(s), dont 1 à l\'état « Réalisée », affichée(s) ci-dessous.');
  });

  it('un état sans libellé connu reste nommé par son code plutôt que tu', async () => {
    creer(true);
    http.expectOne(URL).flush(suivi({ etat: 'ANNULEE', total: 3, interventions: [] }));
    await stabiliser();
    expect(racine().querySelector('.totaux')!.textContent).toContain('dont 0 à l\'état « ANNULEE »');
  });

  it('en vue de la page Services rendus, ni titre de page ni en-tête : la page porte le sien', async () => {
    creer(true);
    http.expectOne(URL).flush(suivi({ equipe: null, interventions: [] }));
    await stabiliser();

    expect(racine().querySelector('h1')).toBeNull();
    expect(racine().querySelector('header')).toBeNull();
    expect(racine().querySelector('.note')!.textContent!.trim()).not.toBe('');
    expect(racine().querySelector('.liste .vide')).not.toBeNull();
  });

  it('envoie les filtres choisis, et dit le refus du serveur sans effacer la saisie', async () => {
    creer(true);
    http.expectOne(URL).flush(suivi());
    await stabiliser();

    const etat = racine().querySelector<HTMLSelectElement>('#suivi-etat')!;
    etat.value = etat.options[1].value;
    etat.dispatchEvent(new Event('change'));
    const intervenant = racine().querySelector<HTMLSelectElement>('#suivi-intervenant')!;
    intervenant.value = intervenant.options[1].value;
    intervenant.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    racine().querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    const requete = http.expectOne((r) => r.url === URL && r.params.get('etat') === 'REALISEE');
    expect(requete.request.params.get('intervenant')).toBe('inf.tremblay');
    expect(requete.request.params.get('equipe')).toBe('e1');
    requete.flush({ detail: 'La période va du premier au dernier jour, 92 jours au plus.' }, { status: 422, statusText: 'Refus' });
    await stabiliser();

    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('92 jours au plus');
    expect(racine().querySelectorAll('.liste > li').length).toBe(2);
  });
});

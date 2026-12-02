import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { FileDesEcarts } from './file-des-ecarts';
import { FileDesEcarts as File, LigneDEcart } from './service-services-rendus';

/**
 * Vue « File des écarts » (critères 7.4 et 9.1, US-577, maquette E12 ④ ⑤) : un tableau légendé à en-têtes de
 * colonne, chaque écart écrit, le facturé rapproché, un bouton par rangée et la rangée choisie marquée.
 */
describe('File des écarts', () => {
  let fixture: ComponentFixture<FileDesEcarts>;
  let http: HttpTestingController;
  const URL = urlApi('/api/services-rendus/ecarts');
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  function ligne(autres: Partial<LigneDEcart> = {}): LigneDEcart {
    return {
      occurrence: 'o1', jour: '2027-03-02', debut: '2027-03-02T09:00:00', usager: 'Boucher, Sophie', equipe: 'SAD Est',
      service: { id: 's1', libelle: 'Aide à domicile' }, intervenants: ['inf.tremblay'], statut: 'Réalisé',
      ecarts: [{ nature: 'DUREE_DIFFERENTE', libelle: 'Durée différente du planifié : +25 min' }], ...autres,
    };
  }

  function file(autres: Partial<File> = {}): File {
    return {
      du: '2027-03-01', au: '2027-03-31', equipe: null, equipes: [{ id: 'e1', libelle: 'SAD Est' }],
      occurrencesRapprochees: 12,
      lignes: [
        ligne(),
        ligne({
          occurrence: 'o2', usager: null, intervenants: [], statut: null,
          ecarts: [{ nature: 'NON_CONFIRME', libelle: 'Non confirmé' }, { nature: 'FACTURE_EN_ECART', libelle: 'Facturé en écart' }],
          facturees: [
            { facture: 'F-1', prestataire: 'EÉSAD de la Côte', rang: 2, ecarts: ['Aucun service réalisé'] },
            { facture: 'F-1', prestataire: 'EÉSAD de la Côte', rang: 3, ecarts: [] },
          ],
        }),
      ],
      factureesSansOccurrence: [
        { facture: 'F-2', prestataire: 'Coop', rang: 1, ecarts: [], jour: '2027-03-04', usager: 'Roy, Jean', service: 'AIDE' },
        { facture: 'F-2', prestataire: 'Coop', rang: 2, ecarts: ['Sans tarif'], jour: '2027-03-05', usager: 'Roy, Jean', service: 'AIDE' },
      ],
      ...autres,
    };
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [FileDesEcarts], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FileDesEcarts);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('dit la lecture, puis les totaux; un tableau légendé, chaque écart et le facturé écrits', async () => {
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Lecture de la file des écarts');
    http.expectOne(URL).flush(file());
    await stabiliser();

    expect(racine().querySelector('[role="status"]')!.textContent)
      .toContain('Du 2027-03-01 au 2027-03-31 : 2 occurrence(s) en écart sur 12 rapprochée(s)');
    const tableau = racine().querySelector('table')!;
    expect(tableau.querySelector('caption')!.textContent).toContain('Occurrences en écart du 2027-03-01 au 2027-03-31');
    expect(Array.from(tableau.querySelectorAll('thead th')).map((th) => [th.textContent?.trim(), th.getAttribute('scope')]))
      .toEqual([['Quand', 'col'], ['Usager et service', 'col'], ['Planifié', 'col'], ['Rendu', 'col'], ['Facturé', 'col'], ['Écart', 'col']]);
    const rangees = tableau.querySelectorAll('tbody tr');
    expect(rangees[0].textContent).toContain("Voir l'occurrence du 2027-03-02 09:00");
    expect(rangees[0].textContent).toContain('Boucher, Sophie · Aide à domicile');
    expect(rangees[0].textContent).toContain('SAD Est : inf.tremblay');
    expect(rangees[0].textContent).toContain('Non facturé');
    expect(rangees[0].textContent).toContain('Durée différente du planifié : +25 min');
    expect(rangees[1].textContent).toContain('Sans usager');
    expect(rangees[1].textContent).toContain('SAD Est : à assigner');
    expect(rangees[1].textContent).toContain('Non confirmé');
    expect(rangees[1].textContent).toContain('Facture F-1 de EÉSAD de la Côte, ligne 2 : Aucun service réalisé');
    expect(rangees[1].textContent).toContain('ligne 3 : concorde');

    const sansOccurrence = racine().querySelectorAll('table')[1];
    expect(sansOccurrence.getAttribute('aria-labelledby')).toBe('titre-facture-sans-occurrence');
    expect(racine().querySelector('#titre-facture-sans-occurrence')!.textContent).toContain('Facturé sans occurrence planifiée');
    expect(sansOccurrence.textContent).toContain('ligne 1 : Concorde');
    expect(sansOccurrence.textContent).toContain('ligne 2 : Sans tarif');
  });

  it('« Voir l’occurrence » émet son identifiant; la rangée choisie porte aria-current', async () => {
    http.expectOne(URL).flush(file());
    await stabiliser();
    const vues: string[] = [];
    fixture.componentInstance.voir.subscribe((occurrence) => vues.push(occurrence));

    racine().querySelector<HTMLButtonElement>('[data-occurrence="o2"]')!.click();
    expect(vues).toEqual(['o2']);
    fixture.componentRef.setInput('choisie', 'o2');
    fixture.detectChanges();
    const rangees = racine().querySelectorAll('tbody tr');
    expect(rangees[0].getAttribute('aria-current')).toBeNull();
    expect(rangees[1].getAttribute('aria-current')).toBe('true');
  });

  it('sans écart, le dit; envoie la période et l’équipe choisies', async () => {
    http.expectOne(URL).flush(file({ lignes: [], factureesSansOccurrence: undefined }));
    await stabiliser();
    expect(racine().textContent).toContain('Aucun écart sur cette période.');
    expect(racine().querySelector('table')).toBeNull();

    const equipe = racine().querySelector<HTMLSelectElement>('#ecarts-equipe')!;
    equipe.value = equipe.options[1].value;
    equipe.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    racine().querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    const requete = http.expectOne((r) => r.url === URL && r.params.get('equipe') === 'e1');
    expect(requete.request.params.get('du')).toBe('2027-03-01');
    expect(requete.request.params.get('au')).toBe('2027-03-31');
    requete.flush(file({ lignes: [] }));
    await stabiliser();
  });

  it('une panne dit le refus du serveur, sans totaux', async () => {
    http.expectOne(URL).flush({ detail: 'La période compte 31 jours au plus.' }, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('31 jours au plus');
    expect(racine().querySelector('[role="status"]')!.textContent!.trim()).toBe('');
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { VueGabaritDeNote } from '../../partage/service-redaction-de-note';
import { GabaritsDeNotes } from './gabarits-de-notes';

/** Gabarits de notes (Devis 4.9, ADR-0057) : définir, cibler, modifier, retirer et rétablir. */
describe('Gabarits de notes', () => {
  const GABARITS = urlApi('/api/interventions/gabarits');
  const TYPES = urlApi('/api/referentiels/type-d-intervention');
  const DIMENSIONS = urlApi('/api/questionnaires/applicabilite/dimensions');
  const AUCUN = { professions: [], roles: [], services: [], programmes: [], territoires: [], contextes: [] };
  const visite: VueGabaritDeNote = {
    code: 'VISITE', version: 2, libelle: 'Visite à domicile', type: 't-1', texte: 'Constat :',
    applicabilite: { ...AUCUN, professions: ['INFIRMIERE'], contextes: ['DOMICILE'] }, actif: true,
    definiPar: 'pilote', definiA: '2026-11-21T08:00:00Z',
  };
  const libre: VueGabaritDeNote = { ...visite, code: 'LIBRE', libelle: 'Note libre', type: null,
    applicabilite: AUCUN, actif: false };

  let fixture: ComponentFixture<GabaritsDeNotes>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  async function demarrer(gabarits: VueGabaritDeNote[]): Promise<void> {
    const dimensions = { ...AUCUN, professions: [{ code: 'INFIRMIERE', libelle: 'Infirmière', active: true },
      { code: 'ANCIENNE', libelle: 'Ancienne', active: false }] };
    fixture = TestBed.createComponent(GabaritsDeNotes);
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(GABARITS).flush(gabarits);
    http.expectOne(TYPES).flush([{ id: 't-1', code: 'APPEL', libelle: 'Appel', active: true, parent: null },
      { id: 't-0', code: 'OLD', libelle: 'Ancien', active: false, parent: null }]);
    http.expectOne(DIMENSIONS).flush(dimensions);
    await stabiliser();
  }

  function bouton(texte: string): HTMLButtonElement | undefined {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find(
      (candidat) => candidat.textContent?.trim() === texte);
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GabaritsDeNotes],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    spyOn(TestBed.inject(Notifications), 'succes');
  });

  afterEach(() => http.verify());

  it('liste les gabarits et leur ciblage en mots; seuls les types actifs sont offerts', async () => {
    await demarrer([visite, libre]);

    const lignes = racine().querySelectorAll('.liste li');
    expect(lignes[0].textContent).toContain('proposé; professions : INFIRMIERE · contextes d\'intervention : DOMICILE');
    expect(lignes[1].textContent).toContain('retiré; proposé à tous');
    expect(racine().querySelectorAll('#type-du-gabarit option').length).toBe(2);
    expect(racine().textContent).toContain('Ancienne (désactivée)');
    expect(racine().textContent).toContain('Aucune valeur déclarée.');
  });

  it('dit qu’aucun gabarit n’existe et que les dimensions manquent; un refus de lecture vide la liste', async () => {
    fixture = TestBed.createComponent(GabaritsDeNotes);
    fixture.detectChanges();
    await stabiliser();
    http.expectOne(GABARITS).flush(null, { status: 403, statusText: 'Refus' });
    http.expectOne(TYPES).flush(null, { status: 403, statusText: 'Refus' });
    http.expectOne(DIMENSIONS).flush(null, { status: 403, statusText: 'Refus' });
    await stabiliser();

    expect(racine().textContent).toContain('Aucun gabarit n\'est encore défini.');
    expect(racine().textContent).toContain('Les dimensions de l\'établissement ne sont pas disponibles.');
  });

  it('définit un gabarit ciblé, puis relit la liste et vide le formulaire', async () => {
    await demarrer([]);
    expect(bouton('Enregistrer le gabarit')!.disabled).toBeTrue();

    saisir('#code-du-gabarit', ' VISITE ');
    saisir('#libelle-du-gabarit', ' Visite ');
    saisir('#texte-du-gabarit', 'Constat :');
    saisir('#type-du-gabarit', 't-1', 'change');
    const case_ = racine().querySelector<HTMLInputElement>('.dimension input[type="checkbox"]')!;
    case_.checked = true;
    case_.dispatchEvent(new Event('change'));
    case_.checked = false;
    case_.dispatchEvent(new Event('change'));
    case_.checked = true;
    case_.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    bouton('Enregistrer le gabarit')!.click();
    await stabiliser();

    const definition = http.expectOne(urlApi('/api/interventions/gabarits/VISITE'));
    expect(definition.request.method).toBe('PUT');
    expect(definition.request.body).toEqual({ libelle: 'Visite', type: 't-1', texte: 'Constat :',
      applicabilite: { ...AUCUN, professions: ['INFIRMIERE'] }, actif: true });
    definition.flush(visite);
    await stabiliser();
    http.expectOne(GABARITS).flush([visite]);
    await stabiliser();

    expect(racine().querySelector<HTMLInputElement>('#code-du-gabarit')!.value).toBe('');
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Gabarit enregistré.');
  });

  it('un refus laisse le formulaire tel quel; un formulaire incomplet ne part pas', async () => {
    await demarrer([]);
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    await stabiliser();
    http.expectNone(urlApi('/api/interventions/gabarits/'));

    saisir('#code-du-gabarit', 'X');
    saisir('#libelle-du-gabarit', 'X');
    saisir('#texte-du-gabarit', 'X');
    bouton('Enregistrer le gabarit')!.click();
    await stabiliser();
    http.expectOne(urlApi('/api/interventions/gabarits/X')).flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#code-du-gabarit')!.value).toBe('X');
  });

  it('ouvre un gabarit pour modification, code figé, puis repart d’un nouveau', async () => {
    await demarrer([visite, libre]);

    bouton('Modifier')!.click();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLInputElement>('#code-du-gabarit')!.readOnly).toBeTrue();
    expect(racine().querySelector<HTMLInputElement>('#libelle-du-gabarit')!.value).toBe('Visite à domicile');
    expect(racine().querySelector<HTMLInputElement>('.dimension input[type="checkbox"]')!.checked).toBeTrue();
    expect(racine().textContent).toContain('Modifier le gabarit');

    racine().querySelectorAll<HTMLButtonElement>('.liste li button')[2].click();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLSelectElement>('#type-du-gabarit')!.value).toBe('');

    bouton('Nouveau gabarit')!.click();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLInputElement>('#code-du-gabarit')!.readOnly).toBeFalse();
  });

  it('retire un gabarit proposé et rétablit un gabarit retiré, par une version de plus', async () => {
    await demarrer([visite, libre]);

    bouton('Retirer')!.click();
    await stabiliser();
    const retrait = http.expectOne(urlApi('/api/interventions/gabarits/VISITE'));
    expect(retrait.request.body.actif).toBeFalse();
    retrait.flush(visite);
    await stabiliser();
    http.expectOne(GABARITS).flush([visite, libre]);
    await stabiliser();

    bouton('Rétablir')!.click();
    await stabiliser();
    const retablissement = http.expectOne(urlApi('/api/interventions/gabarits/LIBRE'));
    expect(retablissement.request.body.actif).toBeTrue();
    retablissement.flush(libre);
    await stabiliser();
    http.expectOne(GABARITS).flush([visite, libre]);
    await stabiliser();
  });
});

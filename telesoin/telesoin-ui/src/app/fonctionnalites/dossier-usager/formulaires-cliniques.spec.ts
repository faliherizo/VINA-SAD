import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { FormulairePublie } from '../../partage/formulaire-dynamique';
import { FormulairesCliniques, VueFiche } from './formulaires-cliniques';

/** Formulaires de l'intervenant au dossier (DYN-07) : choisir, remplir, relire avec la version. */
describe('Formulaires cliniques du dossier', () => {
  const USAGER = 'u-1';
  const grille: FormulairePublie = {
    code: 'GRILLE',
    numeroVersion: 1,
    titre: 'Grille de chute',
    questions: [
      {
        code: 'CHUTE',
        libelle: 'Chute récente?',
        aide: null,
        type: 'OUI_NON',
        choix: [],
        obligatoire: true,
        condition: null,
      },
      {
        code: 'MODALITE',
        libelle: 'Modalité',
        aide: null,
        type: 'CHOIX_UNIQUE',
        choix: [
          { code: 'APPEL', libelle: 'Appel' },
          { code: 'VISITE', libelle: 'Visite' },
        ],
        obligatoire: false,
        condition: null,
      },
    ],
  };
  const fiche = (numeroVersion: number): VueFiche => ({
    identifiant: `f-${numeroVersion}`,
    codeFormulaire: 'GRILLE',
    numeroVersion,
    titre: 'Grille de chute',
    rempliA: '2027-11-15T12:00:00Z',
    auteur: 'inf.tremblay',
    reponses: { CHUTE: 'OUI', MODALITE: 'VISITE', AUTRE: 'brut' },
  });

  let fixture: ComponentFixture<FormulairesCliniques>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function demarrer(offerts: FormulairePublie[], fiches: VueFiche[] | null): Promise<void> {
    fixture.detectChanges();
    http.expectOne(urlApi('/api/formulaires')).flush(offerts);
    const lecture = http.expectOne(urlApi(`/api/formulaires/usagers/${USAGER}/fiches`));
    if (fiches) {
      lecture.flush(fiches);
    } else {
      lecture.flush('refus', { status: 403, statusText: 'Forbidden' });
    }
    await fixture.whenStable();
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [FormulairesCliniques],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FormulairesCliniques);
    fixture.componentRef.setInput('identifiantUsager', USAGER);
  });

  afterEach(() => http.verify());

  it('dit qu’aucun formulaire n’est publié, et qu’aucune fiche n’existe', async () => {
    await demarrer([], null);
    expect(racine().textContent).toContain("Aucun formulaire de l'intervenant n'est publié");
    expect(racine().textContent).toContain('Aucune fiche remplie');
  });

  it('relit une fiche avec les libellés de sa version, et ses codes à défaut', async () => {
    await demarrer([grille], [fiche(1), fiche(3)]);
    const fiches = racine().querySelectorAll('.fiches li');
    expect(fiches[0].textContent).toContain('Chute récente?');
    expect(fiches[0].textContent).toContain('Oui');
    expect(fiches[0].textContent).toContain('Visite');
    expect(fiches[0].textContent).toContain('brut');
    expect(fiches[1].textContent).toContain('CHUTE');
  });

  it('remplit le formulaire choisi, l’annonce, puis recharge les fiches', async () => {
    await demarrer([grille], []);
    const select = racine().querySelector<HTMLSelectElement>('#formulaire-choisi')!;
    select.value = 'GRILLE';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const oui = racine().querySelector<HTMLInputElement>('input[name="grille-chute"][value="OUI"]')!;
    oui.checked = true;
    oui.dispatchEvent(new Event('change'));
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));

    const envoi = http.expectOne(urlApi(`/api/formulaires/GRILLE/usagers/${USAGER}`));
    expect(envoi.request.body).toEqual({ reponses: { CHUTE: 'OUI' } });
    envoi.flush({ identifiant: 'f-9', message: 'Fiche enregistrée.' });
    await fixture.whenStable();
    http.expectOne(urlApi(`/api/formulaires/usagers/${USAGER}/fiches`)).flush([fiche(1)]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Grille de chute');
    expect(racine().querySelector('ts-formulaire-dynamique')).toBeNull();
    expect(racine().querySelectorAll('.fiches li').length).toBe(1);
  });

  it('garde la saisie à l’écran quand le serveur refuse', async () => {
    await demarrer([grille], []);
    const select = racine().querySelector<HTMLSelectElement>('#formulaire-choisi')!;
    select.value = 'GRILLE';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const oui = racine().querySelector<HTMLInputElement>('input[name="grille-chute"][value="OUI"]')!;
    oui.checked = true;
    oui.dispatchEvent(new Event('change'));
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));

    http.expectOne(urlApi(`/api/formulaires/GRILLE/usagers/${USAGER}`))
      .flush('refus', { status: 422, statusText: 'Unprocessable' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(racine().querySelector('ts-formulaire-dynamique')).not.toBeNull();
  });
});

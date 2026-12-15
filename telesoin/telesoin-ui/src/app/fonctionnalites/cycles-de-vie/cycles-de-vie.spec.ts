import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { CyclesDeVie, VueObjet } from './cycles-de-vie';

/** DYN-08 : composer la version suivante d'un cycle de vie, la publier, lire le refus du serveur. */
describe('Cycles de vie', () => {
  const ADRESSE = urlApi('/api/administration/cycles-de-vie');
  const PERMISSION = 'prise-en-charge.taches.gerer';
  const objet: VueObjet = {
    cle: 'tache',
    natures: ['ANNULEE', 'A_FAIRE', 'EN_COURS', 'FAITE', 'NOUVELLE', 'EN_ATTENTE', 'FERMEE', 'REFUSEE'],
    naturesTerminales: ['ANNULEE', 'FAITE'],
    natureInitiale: 'A_FAIRE',
    versions: [
      {
        objet: 'tache',
        version: 2,
        publiePar: 'admin.gim',
        publieA: '2027-01-02T10:00:00Z',
        contenu: {
          etatInitial: 'A_FAIRE',
          etats: [
            { code: 'A_FAIRE', libelle: 'À faire', nature: 'A_FAIRE' },
            { code: 'FAITE', libelle: 'Faite', nature: 'FAITE' },
          ],
          transitions: [
            { code: 'TERMINER', libelle: 'Terminer', de: 'A_FAIRE', vers: 'FAITE', permission: PERMISSION, motifExige: false },
          ],
        },
      },
      {
        objet: 'tache',
        version: 1,
        publiePar: 'plateforme',
        publieA: '2027-01-01T10:00:00Z',
        contenu: { etatInitial: 'A_FAIRE', etats: [], transitions: [] },
      },
    ],
  };

  let fixture: ComponentFixture<CyclesDeVie>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function demarrer(permissions: string[] | null = [PERMISSION]): Promise<void> {
    fixture.detectChanges();
    const liste = http.expectOne(urlApi('/api/administration/cycles-de-vie/permissions-exigibles'));
    if (permissions) {
      liste.flush(permissions);
    } else {
      liste.flush('refus', { status: 403, statusText: 'Forbidden' });
    }
    http.expectOne(ADRESSE).flush(['tache']);
    await fixture.whenStable();
    http.expectOne(`${ADRESSE}/tache`).flush(objet);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function saisir(etiquette: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement>(`[aria-label="${etiquette}"]`)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ.tagName === 'SELECT' ? 'change' : 'input'));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return [...racine().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent!.includes(texte))!;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CyclesDeVie],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CyclesDeVie);
  });

  afterEach(() => http.verify());

  it('chaque nature se lit en toutes lettres, jamais par son code', async () => {
    await demarrer();
    const options = [...racine().querySelector('select')!.options].map((option) => option.text.trim());
    expect(options).toEqual(['Annulée (clôt la tâche)', 'À faire', 'En cours', 'Faite (clôt la tâche)', 'Nouvelle', 'En attente', 'Fermée', 'Refusée']);
  });

  it('montre la version en vigueur et les versions antérieures, et part de la version en vigueur', async () => {
    await demarrer();
    expect(racine().textContent).toContain('Version 2 en vigueur');
    expect(racine().textContent).toContain('Terminer : À faire → Faite');
    expect(racine().textContent).toContain('Versions antérieures : version 1.');
    expect(racine().querySelectorAll('tbody tr').length).toBe(3);
    expect(bouton('Publier la version 3')).toBeTruthy();
    expect(racine().querySelectorAll('datalist option').length).toBe(1);
  });

  it('compose un état intermédiaire et sa transition; renommer un état suit ses transitions; publie', async () => {
    await demarrer(null);
    bouton('Ajouter un état').click();
    fixture.detectChanges();
    saisir('Code de l’état 3', 'a_valider');
    saisir('Libellé de l’état 3', 'À valider');
    saisir('Nature de l’état 3', 'EN_COURS');
    bouton('Ajouter une transition').click();
    fixture.detectChanges();
    saisir('Code de la transition 2', 'soumettre');
    saisir('Action de la transition 2', 'Soumettre');
    saisir('État d’arrivée de la transition 2', 'A_VALIDER');
    saisir('Permission de la transition 2', PERMISSION);
    const motif = racine().querySelector<HTMLInputElement>('[aria-label="Motif exigé pour la transition 2"]')!;
    motif.checked = true;
    motif.dispatchEvent(new Event('change'));
    saisir('Code de l’état 1', 'nouvelle');
    const initial = racine().querySelector<HTMLInputElement>('[aria-label="État initial : Faite"]')!;
    initial.checked = true;
    initial.dispatchEvent(new Event('change'));
    const deNouveau = racine().querySelector<HTMLInputElement>('[aria-label="État initial : À faire"]')!;
    deNouveau.checked = true;
    deNouveau.dispatchEvent(new Event('change'));

    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    const publication = http.expectOne(`${ADRESSE}/tache/versions`);
    expect(publication.request.body.etatInitial).toBe('NOUVELLE');
    expect(publication.request.body.etats.map((e: { code: string }) => e.code)).toEqual(['NOUVELLE', 'FAITE', 'A_VALIDER']);
    expect(publication.request.body.transitions).toEqual([
      { code: 'TERMINER', libelle: 'Terminer', de: 'NOUVELLE', vers: 'FAITE', permission: PERMISSION, motifExige: false },
      { code: 'SOUMETTRE', libelle: 'Soumettre', de: 'NOUVELLE', vers: 'A_VALIDER', permission: PERMISSION, motifExige: true },
    ]);
    publication.flush({ ...objet.versions[0], version: 3 });
    await fixture.whenStable();
    http.expectOne(ADRESSE).flush(['tache']);
    await fixture.whenStable();
    http.expectOne(`${ADRESSE}/tache`).flush(objet);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Version 3 publiée.');
  });

  it('garde la raison du refus à l’écran; retirer et repartir de la version en vigueur l’efface', async () => {
    await demarrer();
    bouton('Retirer la transition Terminer').click();
    bouton('Retirer l’état Faite').click();
    fixture.detectChanges();
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne(`${ADRESSE}/tache/versions`).flush(
      { detail: 'Au moins un état doit clore le cycle.' },
      { status: 422, statusText: 'Unprocessable' },
    );
    await fixture.whenStable();
    fixture.detectChanges();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('Au moins un état doit clore');

    bouton('Repartir de la version en vigueur').click();
    fixture.detectChanges();
    expect(racine().querySelector('[role="alert"]')).toBeNull();
    expect(racine().querySelectorAll('tbody tr').length).toBe(3);
  });

  it('un refus sans détail se dit quand même; sans accès, l’écran reste vide', async () => {
    await demarrer();
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne(`${ADRESSE}/tache/versions`).flush('x', { status: 500, statusText: 'x' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('n’a pas accepté');

    const autre = TestBed.createComponent(CyclesDeVie);
    autre.detectChanges();
    http.expectOne(urlApi('/api/administration/cycles-de-vie/permissions-exigibles')).flush([]);
    http.expectOne(ADRESSE).flush('refus', { status: 403, statusText: 'Forbidden' });
    await autre.whenStable();
    autre.detectChanges();
    expect((autre.nativeElement as HTMLElement).querySelector('form')).toBeNull();
  });
});

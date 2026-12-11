import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { GabaritsDeNotes } from './gabarits-de-notes';
import { VueGabaritAdministre } from './service-gabarits-de-notes';

/**
 * Gabarits de notes (Devis 4.9 et 4.10, ADR-0057, ADR-0219) : définir, cibler, modifier, essayer sans publier,
 * publier, consulter les versions, retirer par un retrait daté et motivé, et rétablir.
 */
describe('Gabarits de notes', () => {
  const GABARITS = urlApi('/api/interventions/gabarits');
  const TYPES = urlApi('/api/referentiels/type-d-intervention');
  const DIMENSIONS = urlApi('/api/questionnaires/applicabilite/dimensions');
  const AUCUN = { professions: [], roles: [], services: [], programmes: [], territoires: [], contextes: [] };
  const visite: VueGabaritAdministre = {
    code: 'VISITE', version: 2, libelle: 'Visite à domicile', type: 't-1', texte: 'Constat :',
    applicabilite: { ...AUCUN, professions: ['INFIRMIERE'], contextes: ['DOMICILE'] }, actif: true,
    definiPar: 'pilote', definiA: '2026-11-21T08:00:00Z', etat: 'PROPOSEE', retrait: null,
  };
  const retrait = { code: 'LIBRE', version: 2, effectifA: '2026-11-22T08:00:00Z',
    consigneA: '2026-11-22T08:00:00Z', auteur: 'pilote', motif: 'Remplacé par la note structurée' };
  const libre: VueGabaritAdministre = { ...visite, code: 'LIBRE', libelle: 'Note libre', type: null,
    applicabilite: AUCUN, etat: 'RETIREE', retrait };
  const prevu: VueGabaritAdministre = { ...visite, code: 'BILAN', libelle: 'Bilan', etat: 'RETRAIT_PREVU',
    retrait: { ...retrait, code: 'BILAN', effectifA: '2027-01-15T08:00:00Z', motif: 'Fin du programme' } };

  let fixture: ComponentFixture<GabaritsDeNotes>;
  let http: HttpTestingController;
  let succes: jasmine.Spy;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  async function demarrer(gabarits: VueGabaritAdministre[]): Promise<void> {
    const dimensions = { ...AUCUN,
      professions: [{ code: 'INFIRMIERE', libelle: 'Infirmière', active: true },
        { code: 'ANCIENNE', libelle: 'Ancienne', active: false }],
      roles: [{ code: 'PILOTE', libelle: 'Pilote', active: true }],
      contextes: [{ code: 'DOMICILE', libelle: 'Domicile', active: true }] };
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

  function remplir(): void {
    saisir('#code-du-gabarit', ' VISITE ');
    saisir('#libelle-du-gabarit', ' Visite ');
    saisir('#texte-du-gabarit', 'Constat :');
  }

  const annonce = (): string => racine().querySelector('[role="status"]')!.textContent ?? '';

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GabaritsDeNotes],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    succes = spyOn(TestBed.inject(Notifications), 'succes');
  });

  afterEach(() => http.verify());

  it('liste les gabarits, leur état, leur retrait et leur ciblage en mots; seuls les types actifs sont offerts', async () => {
    await demarrer([visite, libre, prevu]);

    const lignes = racine().querySelectorAll('.liste li');
    expect(lignes[0].textContent).toContain('proposé; professions : INFIRMIERE · contextes d\'intervention : DOMICILE');
    expect(lignes[1].textContent).toContain('retiré; proposé à tous');
    expect(lignes[1].textContent).toContain('Motif du retrait : Remplacé par la note structurée');
    expect(lignes[2].textContent).toContain('retrait prévu le 15 janvier 2027');
    expect(lignes[2].textContent).toContain('Fin du programme');
    expect(lignes[0].querySelector('.motif')).toBeNull();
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
    expect(racine().querySelector('.exemple')).toBeNull();
  });

  it('publie un gabarit ciblé, puis relit la liste et vide le formulaire', async () => {
    await demarrer([]);
    expect(bouton('Publier le gabarit')!.disabled).toBeTrue();
    expect(bouton('Essayer sans publier')!.disabled).toBeTrue();

    remplir();
    saisir('#type-du-gabarit', 't-1', 'change');
    const case_ = racine().querySelector<HTMLInputElement>('.dimension input[type="checkbox"]')!;
    case_.checked = true;
    case_.dispatchEvent(new Event('change'));
    case_.checked = false;
    case_.dispatchEvent(new Event('change'));
    case_.checked = true;
    case_.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    bouton('Publier le gabarit')!.click();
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
    expect(annonce()).toContain('Gabarit publié.');
    expect(succes).toHaveBeenCalledWith('Version du gabarit publiée.');
  });

  it('un refus laisse le formulaire tel quel; un formulaire incomplet ne part ni à l’essai ni à la publication', async () => {
    await demarrer([]);
    racine().querySelector('form')!.dispatchEvent(new Event('submit'));
    bouton('Essayer sans publier')!.disabled = false;
    bouton('Essayer sans publier')!.click();
    await stabiliser();
    http.expectNone(urlApi('/api/interventions/gabarits/'));

    saisir('#code-du-gabarit', 'X');
    saisir('#libelle-du-gabarit', 'X');
    saisir('#texte-du-gabarit', 'X');
    bouton('Publier le gabarit')!.click();
    await stabiliser();
    http.expectOne(urlApi('/api/interventions/gabarits/X')).flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#code-du-gabarit')!.value).toBe('X');
    expect(succes).not.toHaveBeenCalled();
  });

  it('essaie la version sur une situation d’exemple sans rien publier', async () => {
    await demarrer([]);
    remplir();
    saisir('#exemple-professions', 'INFIRMIERE', 'change');
    saisir('#exemple-roles', 'PILOTE', 'change');
    saisir('#exemple-contextes', 'DOMICILE', 'change');
    bouton('Essayer sans publier')!.click();
    await stabiliser();

    const essai = http.expectOne(urlApi('/api/interventions/gabarits/VISITE/essai'));
    expect(essai.request.method).toBe('POST');
    expect(essai.request.body).toEqual({
      gabarit: { libelle: 'Visite', type: null, texte: 'Constat :', applicabilite: AUCUN, actif: true },
      situation: { profession: 'INFIRMIERE', roles: ['PILOTE'], services: [], programmes: [], territoire: null,
        contexte: 'DOMICILE' },
    });
    essai.flush({ version: 1, propose: true, motifs: [], type: null, texte: 'Constat :' });
    await stabiliser();

    expect(racine().textContent).toContain('Résultat de l\'essai');
    expect(annonce()).toContain('La version 1 serait publiée et proposée dans cette situation.');
    expect(racine().querySelector('.amorce')!.textContent).toContain('Le brouillon partirait de : Constat :');
    expect(succes).not.toHaveBeenCalled();

    saisir('#exemple-roles', '', 'change');
    bouton('Essayer sans publier')!.click();
    await stabiliser();
    const second = http.expectOne(urlApi('/api/interventions/gabarits/VISITE/essai'));
    expect(second.request.body.situation.roles).toEqual([]);
    second.flush({ version: 1, propose: false, motifs: ['profession hors ciblage', 'contexte hors ciblage'],
      type: 't-1', texte: 'Constat :' });
    await stabiliser();
    expect(annonce()).toContain('non proposée dans cette situation : profession hors ciblage; contexte hors ciblage.');
  });

  it('un essai refusé efface le résultat précédent sans rien annoncer', async () => {
    await demarrer([]);
    remplir();
    bouton('Essayer sans publier')!.click();
    await stabiliser();
    http.expectOne(urlApi('/api/interventions/gabarits/VISITE/essai'))
      .flush({ version: 1, propose: true, motifs: [], type: null, texte: 'Constat :' });
    await stabiliser();
    bouton('Essayer sans publier')!.click();
    await stabiliser();
    http.expectOne(urlApi('/api/interventions/gabarits/VISITE/essai'))
      .flush(null, { status: 422, statusText: 'Refus' });
    await stabiliser();

    expect(racine().textContent).not.toContain('Résultat de l\'essai');
  });

  it('ouvre un gabarit pour modification, code figé, puis repart d’un nouveau', async () => {
    await demarrer([visite, libre]);

    bouton('Modifier')!.click();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLInputElement>('#code-du-gabarit')!.readOnly).toBeTrue();
    expect(racine().querySelector<HTMLInputElement>('#libelle-du-gabarit')!.value).toBe('Visite à domicile');
    expect(racine().querySelector<HTMLInputElement>('.dimension input[type="checkbox"]')!.checked).toBeTrue();
    expect(racine().textContent).toContain('Modifier le gabarit');
    expect(annonce()).toContain('Gabarit « Visite à domicile » ouvert pour modification.');

    racine().querySelectorAll<HTMLButtonElement>('.liste li')[1].querySelector<HTMLButtonElement>('button')!.click();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLSelectElement>('#type-du-gabarit')!.value).toBe('');

    bouton('Nouveau gabarit')!.click();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLInputElement>('#code-du-gabarit')!.readOnly).toBeFalse();
  });

  it('retire une version par un retrait daté et motivé; le motif est obligatoire', async () => {
    await demarrer([visite, libre]);

    bouton('Retirer')!.click();
    fixture.detectChanges();
    expect(racine().textContent).toContain('Retrait daté de « Visite à domicile », version 2');
    expect(bouton('Retirer')!.getAttribute('aria-expanded')).toBe('true');
    expect(bouton('Confirmer le retrait')!.disabled).toBeTrue();
    saisir('#motif-du-retrait', '  Remplacé  ');
    saisir('#date-du-retrait', '2027-01-15T08:00');
    bouton('Confirmer le retrait')!.click();
    await stabiliser();

    const demande = http.expectOne(urlApi('/api/interventions/gabarits/VISITE/versions/2/retrait'));
    expect(demande.request.method).toBe('POST');
    expect(demande.request.body).toEqual({ motif: 'Remplacé', effectifA: new Date('2027-01-15T08:00').toISOString() });
    demande.flush(retrait, { status: 201, statusText: 'Créé' });
    await stabiliser();
    http.expectOne(GABARITS).flush([{ ...visite, etat: 'RETRAIT_PREVU', retrait }, libre]);
    await stabiliser();

    expect(racine().querySelector('#motif-du-retrait')).toBeNull();
    expect(annonce()).toContain('Version 2 de « Visite à domicile » retirée.');
    expect(succes).toHaveBeenCalledWith(
      'Retrait consigné : les brouillons déjà ouverts depuis cette version la gardent.');
  });

  it('un retrait sans date part maintenant; un refus garde le panneau; Annuler le ferme', async () => {
    await demarrer([visite]);

    bouton('Retirer')!.click();
    fixture.detectChanges();
    saisir('#motif-du-retrait', 'Erreur');
    bouton('Confirmer le retrait')!.click();
    await stabiliser();
    const demande = http.expectOne(urlApi('/api/interventions/gabarits/VISITE/versions/2/retrait'));
    expect(demande.request.body).toEqual({ motif: 'Erreur', effectifA: null });
    demande.flush(null, { status: 409, statusText: 'Conflit' });
    await stabiliser();

    expect(racine().querySelector('#motif-du-retrait')).not.toBeNull();
    expect(succes).not.toHaveBeenCalled();
    bouton('Annuler')!.click();
    fixture.detectChanges();
    expect(racine().querySelector('#motif-du-retrait')).toBeNull();
  });

  it('rétablit un gabarit retiré en publiant une version de plus, proposée', async () => {
    await demarrer([visite, libre]);

    bouton('Rétablir')!.click();
    await stabiliser();
    const retablissement = http.expectOne(urlApi('/api/interventions/gabarits/LIBRE'));
    expect(retablissement.request.method).toBe('PUT');
    expect(retablissement.request.body).toEqual({ libelle: 'Note libre', type: null, texte: 'Constat :',
      applicabilite: AUCUN, actif: true });
    retablissement.flush(libre);
    await stabiliser();
    http.expectOne(GABARITS).flush([visite, { ...libre, version: 3, etat: 'PROPOSEE', retrait: null }]);
    await stabiliser();

    expect(bouton('Rétablir')).toBeUndefined();
  });

  it('montre les versions publiées avec leur retrait, puis les referme', async () => {
    await demarrer([visite, libre]);

    racine().querySelectorAll<HTMLButtonElement>('.liste li')[1].querySelectorAll<HTMLButtonElement>('button')[1]
      .click();
    await stabiliser();
    http.expectOne(urlApi('/api/interventions/gabarits/LIBRE/versions')).flush([
      { ...libre, version: 3, etat: 'RETRAIT_PREVU', retrait: { ...retrait, version: 3,
        effectifA: '2027-01-15T08:00:00Z', motif: 'Fin prévue' } },
      { ...libre, etat: 'RETIREE', retrait },
      { ...libre, version: 1, etat: 'PROPOSEE', retrait: null, actif: true },
      { ...libre, version: 0, etat: 'RETIREE', retrait: null, actif: false },
    ]);
    await stabiliser();

    const versions = racine().querySelectorAll('.versions li');
    expect(racine().textContent).toContain('Versions de « Note libre »');
    expect(versions[0].textContent).toContain('Version 3 — retrait prévu le 15 janvier 2027');
    expect(versions[0].textContent).toContain('Fin prévue');
    expect(versions[1].textContent).toContain('Version 2 — retirée le 22 novembre 2026');
    expect(versions[2].textContent).toContain('Version 1 — publiée le 21 novembre 2026');
    expect(versions[3].textContent).toContain('Version 0 — version inactive');

    bouton('Fermer les versions')!.click();
    fixture.detectChanges();
    expect(racine().querySelector('.versions')).toBeNull();
  });

  it('une lecture des versions refusée montre une liste vide', async () => {
    await demarrer([visite]);

    bouton('Versions')!.click();
    await stabiliser();
    http.expectOne(urlApi('/api/interventions/gabarits/VISITE/versions'))
      .flush(null, { status: 403, statusText: 'Refus' });
    await stabiliser();

    expect(bouton('Versions')!.getAttribute('aria-expanded')).toBe('true');
    expect(racine().querySelectorAll('.versions li').length).toBe(0);
  });
});

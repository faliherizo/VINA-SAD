import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ReglesDeConsignation } from './regles-de-consignation';
import { ChampsDuCompte, RegleDeConsignation } from './service-regles-de-consignation';

/**
 * Règles de consignation et champs d'exercice (Devis 4.1, 4.7; ADR-0039) : lecture des règles, définition
 * pour un type de note ou un formulaire, champs d'exercice d'un compte attribués et retirés.
 */
describe('Règles de consignation', () => {
  const INFIRMIERE = { identifiant: 'p-1', code: 'INFIRMIERE', libelle: 'Infirmière', actif: true };
  const regleDeLaVisite: RegleDeConsignation = {
    nature: 'TYPE_DE_NOTE', reference: 't-2', champs: [INFIRMIERE], motifDeCorrectionExige: false,
    definiePar: 'admin.cn', definieA: '2026-11-18T14:00:00Z',
  };
  const regleDeLaGrille: RegleDeConsignation = {
    nature: 'FICHE_DE_FORMULAIRE', reference: 'GRILLE', champs: [], motifDeCorrectionExige: true,
    definiePar: null, definieA: null,
  };
  const compte = (champs: ChampsDuCompte['champs'], mouvements: ChampsDuCompte['mouvements'] = []): ChampsDuCompte => ({
    compte: 'inf.tremblay', champs, mouvements,
  });

  let fixture: ComponentFixture<ReglesDeConsignation>;
  let http: HttpTestingController;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    }
  }

  async function demarrer(regles: RegleDeConsignation[] | null): Promise<void> {
    fixture.detectChanges();
    http.expectOne(urlApi('/api/referentiels/type-d-intervention')).flush([
      { id: 't-1', code: 'APPEL', libelle: 'Appel' }, { id: 't-2', code: 'VISITE', libelle: 'Visite à domicile' }]);
    http.expectOne(urlApi('/api/referentiels/profession')).flush([
      { id: 'p-1', code: 'INFIRMIERE', libelle: 'Infirmière' }, { id: 'p-2', code: 'TS', libelle: 'Travail social' }]);
    await stabiliser();
    const lecture = http.expectOne(urlApi('/api/consignation/regles'));
    if (regles === null) {
      lecture.flush('refus', { status: 403, statusText: 'Forbidden' });
    } else {
      lecture.flush(regles);
    }
    await stabiliser();
  }

  function saisir(selecteur: string, valeur: string): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
  }

  function soumettre(texte: string): void {
    Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find(
      (bouton) => bouton.textContent?.includes(texte))!.click();
    fixture.detectChanges();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ReglesDeConsignation],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ReglesDeConsignation);
  });

  afterEach(() => http.verify());

  it('relit les règles en clair : libellé du type, champs, motif, auteur', async () => {
    await demarrer([regleDeLaVisite, regleDeLaGrille]);

    const lignes = racine().querySelectorAll('.liste .ligne');
    expect(lignes[0].textContent).toContain('Visite à domicile');
    expect(lignes[0].textContent).toContain('Infirmière');
    expect(lignes[0].textContent).toContain('motif de correction facultatif');
    expect(lignes[0].textContent).toContain('Définie par admin.cn');
    expect(lignes[1].textContent).toContain('GRILLE');
    expect(lignes[1].textContent).toContain('tous les champs d’exercice');
    expect(lignes[1].textContent).toContain('motif de correction exigé');
  });

  it('sans règle, ou lecture refusée, dit que chaque type suit la règle par défaut', async () => {
    await demarrer(null);
    expect(racine().textContent).toContain('Aucune règle définie');
  });

  it('définit une règle de type de note avec ses champs, puis une de formulaire; un refus garde la saisie', async () => {
    await demarrer([]);
    const notifications = TestBed.inject(Notifications);
    spyOn(notifications, 'succes');

    saisir('#type-de-la-regle', 't-2');
    const cases = racine().querySelectorAll<HTMLInputElement>('.champs input[type="checkbox"]');
    cases[0].click();
    cases[1].click();
    cases[1].click();
    fixture.detectChanges();
    soumettre('Enregistrer la règle');
    const envoi = http.expectOne(urlApi('/api/consignation/regles/TYPE_DE_NOTE/t-2'));
    expect(envoi.request.method).toBe('PUT');
    expect(envoi.request.body).toEqual({ champs: ['p-1'], motifDeCorrectionExige: true });
    envoi.flush(regleDeLaVisite);
    await stabiliser();
    http.expectOne(urlApi('/api/consignation/regles')).flush([regleDeLaVisite]);
    await stabiliser();
    expect(notifications.succes).toHaveBeenCalledWith('Règle de consignation enregistrée.');

    saisir('#nature-de-la-regle', 'FICHE_DE_FORMULAIRE');
    await stabiliser();
    saisir('#formulaire-de-la-regle', 'GRILLE');
    await stabiliser();
    soumettre('Enregistrer la règle');
    http.expectOne(urlApi('/api/consignation/regles/FICHE_DE_FORMULAIRE/GRILLE'))
      .flush('refus', { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#formulaire-de-la-regle')!.value).toBe('GRILLE');
  });

  it('affiche les champs d’un compte, en reconnaît un, en retire un, et garde l’affichage sur un refus', async () => {
    await demarrer([]);
    saisir('#compte-vise', 'inf.tremblay');
    await stabiliser();
    soumettre('Afficher');
    http.expectOne(urlApi('/api/consignation/comptes/inf.tremblay/champs')).flush(compte([]));
    await stabiliser();
    expect(racine().textContent).toContain('Aucun champ d\'exercice reconnu à ce compte.');

    saisir('#champ-a-attribuer', 'p-1');
    await stabiliser();
    soumettre('Reconnaître ce champ');
    http.expectOne(urlApi('/api/consignation/comptes/inf.tremblay/champs/p-1')).flush(compte([INFIRMIERE], [
      { champ: INFIRMIERE, attribution: true, par: 'admin.cn', le: '2026-11-19T15:00:00Z' }]));
    await stabiliser();
    expect(racine().textContent).toContain('Attribué : Infirmière — par admin.cn');
    expect(racine().querySelectorAll('#champ-a-attribuer option').length).toBe(2);

    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer le champ Infirmière à inf.tremblay"]')!.click();
    http.expectOne(urlApi('/api/consignation/comptes/inf.tremblay/champs/p-1/retrait'))
      .flush('refus', { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(racine().textContent).toContain('Infirmière');

    racine().querySelector<HTMLButtonElement>('[aria-label="Retirer le champ Infirmière à inf.tremblay"]')!.click();
    http.expectOne(urlApi('/api/consignation/comptes/inf.tremblay/champs/p-1/retrait')).flush(compte([], [
      { champ: INFIRMIERE, attribution: true, par: 'admin.cn', le: '2026-11-19T15:00:00Z' },
      { champ: INFIRMIERE, attribution: false, par: 'admin.cn', le: '2026-11-19T15:05:00Z' }]));
    await stabiliser();
    expect(racine().textContent).toContain('Retiré : Infirmière');
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Champ « Infirmière » retiré.');
  });

  it('un compte vide n’est pas cherché; un type de note inconnu s’affiche par sa référence', async () => {
    await demarrer([{ ...regleDeLaVisite, reference: 't-inconnu' }]);
    soumettre('Afficher');
    http.expectNone(urlApi('/api/consignation/comptes//champs'));
    expect(racine().querySelector('.liste .ligne')!.textContent).toContain('t-inconnu');
  });
});

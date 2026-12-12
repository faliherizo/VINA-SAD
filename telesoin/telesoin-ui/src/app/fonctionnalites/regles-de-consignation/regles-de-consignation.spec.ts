import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ReglesDeConsignation } from './regles-de-consignation';
import { ChampsDuCompte, ReferenceConsignable, RegleDeConsignation } from './service-regles-de-consignation';

/**
 * Règles de consignation et champs d'exercice (Devis 4.1, 4.7; ADR-0039, ADR-0056) : lecture des règles,
 * définition pour un type de note, un formulaire, un type de plan ou un paramètre choisi au catalogue, refus en
 * clair dans le flux, champs d'exercice d'un compte attribués et retirés.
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

  const REFERENCES: ReferenceConsignable[] = [
    { nature: 'TYPE_DE_NOTE', reference: 't-1', libelle: 'Appel', actif: true },
    { nature: 'TYPE_DE_NOTE', reference: 't-2', libelle: 'Visite à domicile', actif: true },
    { nature: 'TYPE_DE_NOTE', reference: 't-3', libelle: 'Type retiré', actif: false },
    { nature: 'FICHE_DE_FORMULAIRE', reference: 'GRILLE', libelle: 'Grille de risque de chute', actif: true },
    { nature: 'TYPE_DE_PLAN', reference: 'pl-1', libelle: 'Plan thérapeutique infirmier (PTI)', actif: true },
    { nature: 'PARAMETRE_DE_MESURE', reference: 'GLYCEMIE', libelle: 'Glycémie capillaire', actif: true },
  ];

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
    http.expectOne(urlApi('/api/consignation/references')).flush(REFERENCES);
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
    expect(lignes[1].textContent).toContain('Grille de risque de chute');
    expect(lignes[1].textContent).toContain('Formulaire clinique');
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

    expect(racine().querySelectorAll('#reference-de-la-regle option').length).toBe(3);
    saisir('#reference-de-la-regle', 't-2');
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
    saisir('#reference-de-la-regle', 'GRILLE');
    await stabiliser();
    soumettre('Enregistrer la règle');
    http.expectOne(urlApi('/api/consignation/regles/FICHE_DE_FORMULAIRE/GRILLE')).flush(
      { detail: 'Le formulaire « GRILLE » n’existe pas au catalogue des formulaires cliniques en vigueur.' },
      { status: 422, statusText: 'Unprocessable Entity' });
    await stabiliser();
    expect(racine().querySelector<HTMLSelectElement>('#reference-de-la-regle')!.value).toBe('GRILLE');
    expect(racine().querySelector('.formulaire [role="alert"]')!.textContent).toContain('n’existe pas au catalogue');

    soumettre('Enregistrer la règle');
    http.expectOne(urlApi('/api/consignation/regles/FICHE_DE_FORMULAIRE/GRILLE'))
      .flush('refus', { status: 403, statusText: 'Forbidden' });
    await stabiliser();
    expect(racine().querySelector('.formulaire [role="alert"]')!.textContent)
      .toContain('Vous n’avez pas la permission de faire ce geste.');
  });

  it('règle un type de plan et un paramètre mesuré, choisis dans leur catalogue', async () => {
    await demarrer([{ ...regleDeLaVisite, nature: 'TYPE_DE_PLAN', reference: 'pl-1' }]);
    expect(racine().querySelector('.liste .ligne')!.textContent).toContain('Plan thérapeutique infirmier (PTI)');
    expect(racine().querySelector('.liste .ligne')!.textContent).toContain('Type de plan d’intervention');

    saisir('#nature-de-la-regle', 'TYPE_DE_PLAN');
    await stabiliser();
    expect(racine().querySelector('label[for="reference-de-la-regle"]')!.textContent).toContain('Type de plan');
    saisir('#reference-de-la-regle', 'pl-1');
    await stabiliser();
    soumettre('Enregistrer la règle');
    http.expectOne(urlApi('/api/consignation/regles/TYPE_DE_PLAN/pl-1')).flush(regleDeLaVisite);
    await stabiliser();
    http.expectOne(urlApi('/api/consignation/regles')).flush([]);
    await stabiliser();

    saisir('#nature-de-la-regle', 'PARAMETRE_DE_MESURE');
    await stabiliser();
    saisir('#reference-de-la-regle', 'GLYCEMIE');
    await stabiliser();
    soumettre('Enregistrer la règle');
    http.expectOne(urlApi('/api/consignation/regles/PARAMETRE_DE_MESURE/GLYCEMIE')).flush(regleDeLaVisite);
    await stabiliser();
    http.expectOne(urlApi('/api/consignation/regles')).flush([]);
    await stabiliser();
    expect(racine().querySelector('.formulaire [role="alert"]')).toBeNull();
  });

  it('sans catalogue lisible, dit qu’aucune valeur n’est offerte', async () => {
    fixture.detectChanges();
    http.expectOne(urlApi('/api/consignation/references')).flush('refus', { status: 403, statusText: 'Forbidden' });
    http.expectOne(urlApi('/api/referentiels/profession')).flush([]);
    await stabiliser();
    http.expectOne(urlApi('/api/consignation/regles')).flush([]);
    await stabiliser();
    expect(racine().querySelector('#aide-reference')!.textContent).toContain('Aucune valeur offerte');
    expect(racine().textContent).toContain('Aucune règle définie');
  });

  it('affiche les champs d’un compte, en reconnaît un, en retire un, et garde l’affichage sur un refus', async () => {
    await demarrer([]);
    // US-635 : le compte se propose dès trois caractères; choisir la suggestion remplit l'identifiant exact.
    saisir('#compte-vise', 'trem');
    await new Promise((fin) => setTimeout(fin, 300));
    const suggestions = http.expectOne((requete) => requete.url === urlApi('/api/organisation/intervenants-connus'));
    expect(suggestions.request.params.get('saisie')).toBe('trem');
    suggestions.flush([{ identifiant: 'inf.tremblay', nom: 'Julie Tremblay' }]);
    await stabiliser();
    expect(racine().querySelector('#compte-vise-etat')!.textContent).toContain('1 suggestion(s)');
    racine().querySelector<HTMLElement>('#compte-vise-suggestion-0')!.click();
    await stabiliser();
    expect(racine().querySelector<HTMLInputElement>('#compte-vise')!.value).toBe('inf.tremblay');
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

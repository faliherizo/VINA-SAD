import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Notifications } from '../../noyau/notifications';
import { Attribution, AttributionsDeLUsager, ChargeDeCas, ChargeDIntervenant, ServiceCharges } from './service-charges';
import { ChargesDeCasEcran } from './charges-de-cas';

function intervenant(nom: string, valeurs: Partial<ChargeDIntervenant>): ChargeDIntervenant {
  return { intervenant: nom, unite: 'CLSC Gaspé', usagers: 10, usagersRetenus: 4, cible: 12, provenance: 'UNITE',
    depassement: 0, placesLibres: 2, pourcentage: 83, ...valeurs };
}

function charge(territoire: string | null = null, programme: string | null = null): ChargeDeCas {
  return {
    le: '2026-12-02', territoire, programme,
    territoires: [{ id: 'T-01', libelle: 'Gaspé' }], programmes: [{ id: 'sad', libelle: 'SAD' }], roles: [],
    intervenants: [
      intervenant('inf.roy', {}),
      intervenant('inf.tremblay', { unite: null, cible: 8, usagers: 10, provenance: 'TERRITOIRE', depassement: 2,
        placesLibres: 0 }),
      intervenant('inf.gagnon', { cible: 10, usagers: 10, provenance: 'ETABLISSEMENT', placesLibres: 0 }),
      intervenant('inf.cote', { cible: 0, provenance: 'DEFAUT' }),
      intervenant('inf.leblanc', { provenance: 'INCONNUE' }),
    ],
    parTerritoire: [
      { code: 'T-01', libelle: 'Gaspé', rattaches: 30, attribues: 25, sansIntervenant: 5, capacite: 28,
        capacitePartielle: false, depassement: 2,
        programmes: [{ programme: { id: 'sad', libelle: 'SAD' }, rattaches: 30, attribues: 25, sansIntervenant: 5 }] },
      { code: 'T-02', libelle: 'Percé', rattaches: 4, attribues: 4, sansIntervenant: 0, capacite: 10,
        capacitePartielle: true, depassement: 0, programmes: [] },
    ],
  };
}

const ACTIVE: Attribution = { identifiant: 'at-1', usager: 'u-1', intervenant: 'inf.roy', role: { id: 'pivot', libelle: 'Pivot' },
  exclusif: true, debut: '2026-06-01', attribueePar: 'chef.cote', attribueeA: '2026-06-01T09:00', fin: null,
  motifDeFin: null, termineePar: null, active: true };
const TERMINEE: Attribution = { ...ACTIVE, identifiant: 'at-0', intervenant: 'inf.gagnon', debut: '2026-01-01',
  fin: '2026-05-31', motifDeFin: 'Changement de secteur', termineePar: 'chef.cote', active: false };

function historique(attributions: Attribution[] = [ACTIVE, TERMINEE]): AttributionsDeLUsager {
  return { usager: 'u-1', nom: 'Usager Fictif', le: '2026-12-02',
    roles: [{ id: 'pivot', libelle: 'Pivot' }, { id: 'professionnel', libelle: 'Professionnel' }], attributions };
}

const USAGER = { identifiant: 'u-1', nomAffichage: 'Usager Fictif', dateDeNaissance: '1940-01-01' };

/** Charge de cas : usagers par intervenant contre la cible, répartition, attributions (critère 5.10, ADR-0045). */
describe('Charges de cas', () => {
  let service: jasmine.SpyObj<ServiceCharges>;
  let fixture: ComponentFixture<ChargesDeCasEcran>;
  let succes: jasmine.Spy;

  const page = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const textes = (selecteur: string): string[] =>
    [...page().querySelectorAll(selecteur)].map((element) => element.textContent!.replace(/\s+/g, ' ').trim());
  const bouton = (texte: string): HTMLButtonElement =>
    [...page().querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === texte)!;
  const alertes = (): string[] => textes('[role="alert"]');

  async function stabiliser(): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  async function saisir(selecteur: string, valeur: string): Promise<void> {
    const champ = page().querySelector<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    await stabiliser();
  }

  /** La combobox attend 250 ms que la frappe s'arrête avant de chercher. */
  async function laisserPasserLaPauseDeFrappe(): Promise<void> {
    await new Promise((fin) => setTimeout(fin, 300));
    await stabiliser();
  }

  async function cliquer(element: HTMLElement): Promise<void> {
    element.click();
    await stabiliser();
  }

  async function monter(): Promise<void> {
    fixture = TestBed.createComponent(ChargesDeCasEcran);
    fixture.detectChanges();
    await stabiliser();
  }

  async function ouvrirLUsager(): Promise<void> {
    await monter();
    await saisir('#cas-terme', 'Fictif');
    await cliquer(bouton('Rechercher'));
    await cliquer(bouton('Voir les attributions de Usager Fictif'));
  }

  beforeEach(() => {
    service = jasmine.createSpyObj<ServiceCharges>('ServiceCharges',
      ['cas', 'rechercherDesUsagers', 'attributions', 'attribuer', 'terminer']);
    service.cas.and.callFake((territoire, programme) => Promise.resolve(charge(territoire ?? null, programme ?? null)));
    service.rechercherDesUsagers.and.resolveTo([USAGER]);
    service.attributions.and.resolveTo(historique());
    service.attribuer.and.resolveTo(historique());
    service.terminer.and.resolveTo(historique([{ ...ACTIVE, fin: '2026-12-02', motifDeFin: 'Fin', termineePar: 'chef.cote',
      active: false }]));
    TestBed.configureTestingModule({ providers: [{ provide: ServiceCharges, useValue: service }] });
    succes = spyOn(TestBed.inject(Notifications), 'succes');
  });

  it('montre chaque intervenant contre sa cible, l’état en toutes lettres et la provenance de la cible', async () => {
    await monter();
    expect(service.cas).toHaveBeenCalledWith(undefined, undefined);
    expect(page().querySelector('[role="status"]')?.textContent).toBe('Charge de cas affichée.');
    expect(textes('.totaux')).toEqual(['Au 2026-12-02.']);
    const lignes = [...page().querySelectorAll('tbody tr')].map((tr) =>
      [...tr.children].map((cellule) => cellule.textContent!.replace(/\s+/g, ' ').trim()));
    expect(lignes).toEqual([
      ['inf.roy', 'CLSC Gaspé', '10', '12 (fixée pour son unité)', '2 place(s) libre(s)'],
      ['inf.tremblay', 'Aucun', '10', '8 (fixée pour son territoire)', 'Dépasse la cible de 2'],
      ['inf.gagnon', 'CLSC Gaspé', '10', '10 (de l’établissement)', 'Cible atteinte'],
      ['inf.cote', 'CLSC Gaspé', '10', '— (par défaut)', 'Aucune cible fixée'],
      ['inf.leblanc', 'CLSC Gaspé', '10', '12 (INCONNUE)', '2 place(s) libre(s)'],
    ]);
  });

  it('par territoire : rattachés, capacité — dépassée ou partielle — et programmes', async () => {
    await monter();
    expect(textes('[aria-label="Charge de cas par territoire"] > li .ligne__titre')).toEqual(['Gaspé', 'Percé']);
    expect(textes('[aria-label="Charge de cas par territoire"] > li .detail')).toEqual([
      '30 usager(s) rattaché(s), 25 avec un intervenant, 5 sans intervenant.', 'Capacité : 28 — dépassée de 2',
      '4 usager(s) rattaché(s), 4 avec un intervenant, 0 sans intervenant.',
      'Capacité : 10 au moins (un intervenant attaché n’a pas de cible)',
    ]);
    expect(textes('[aria-label="Programmes de Gaspé"] li')).toEqual(['SAD : 30 rattaché(s), 25 avec un intervenant']);
  });

  it('filtré, chaque intervenant compte ses usagers retenus sur l’ensemble; sans ligne, le dit', async () => {
    await monter();
    await saisir('#cas-territoire', 'T-01');
    await saisir('#cas-programme', 'sad');
    await cliquer(bouton('Afficher'));
    expect(service.cas).toHaveBeenCalledWith('T-01', 'sad');
    expect(textes('tbody tr:first-child td')[1]).toBe('4 sur 10');

    service.cas.and.resolveTo({ ...charge(), intervenants: [], parTerritoire: [] });
    await cliquer(bouton('Afficher'));
    expect(textes('tbody td')).toEqual(['Aucun intervenant ne répond à ce filtre.']);
    expect(textes('li.vide')).toEqual(['Aucun territoire.']);
  });

  it('un refus de lecture est dit : son détail, ou à défaut un message selon le statut', async () => {
    service.cas.and.rejectWith(new HttpErrorResponse({ status: 404 }));
    await monter();
    expect(alertes()).toEqual(['Cette équipe, cet usager ou cette attribution est introuvable.']);
    service.cas.and.rejectWith(new Error('réseau'));
    await cliquer(bouton('Afficher'));
    expect(alertes()).toEqual(['Le serveur a refusé la demande.']);
  });

  it('la recherche ignore un terme vide, dit « aucun usager », ou montre les usagers trouvés', async () => {
    await monter();
    await saisir('#cas-terme', '   ');
    await cliquer(bouton('Rechercher'));
    expect(service.rechercherDesUsagers).not.toHaveBeenCalled();
    expect(page().querySelector('p.vide')).toBeNull();

    service.rechercherDesUsagers.and.rejectWith(new Error('panne'));
    await saisir('#cas-terme', ' Inconnu ');
    await cliquer(bouton('Rechercher'));
    expect(service.rechercherDesUsagers).toHaveBeenCalledWith('Inconnu');
    expect(textes('p.vide')).toEqual(['Aucun usager ne répond à ce terme.']);

    service.rechercherDesUsagers.and.resolveTo([USAGER]);
    await cliquer(bouton('Rechercher'));
    expect(textes('[aria-label="Usagers trouvés"] .ligne__titre')).toEqual(['Usager Fictif']);
    expect(textes('[aria-label="Usagers trouvés"] .ligne__meta')).toEqual(['Né(e) le 1940-01-01']);
  });

  it('ouvre l’historique des attributions d’un usager : en cours, terminées, rôles', async () => {
    await ouvrirLUsager();
    expect(service.attributions).toHaveBeenCalledWith('u-1');
    expect(page().querySelector('[role="status"]')?.textContent).toBe('Attributions de Usager Fictif affichées.');
    expect(page().querySelector('#titre-historique')?.textContent).toBe('Attributions de Usager Fictif');
    // US-635 : l'intervenant se propose dès trois caractères, parmi ceux de la charge.
    await saisir('#cas-intervenant', 'in');
    await laisserPasserLaPauseDeFrappe();
    expect(page().querySelectorAll('#cas-intervenant-suggestions [role="option"]').length).toBe(0);
    await saisir('#cas-intervenant', 'TREMB');
    await laisserPasserLaPauseDeFrappe();
    expect(textes('#cas-intervenant-suggestions [role="option"] strong')).toEqual(['inf.tremblay']);
    await saisir('#cas-intervenant', 'inf.');
    await laisserPasserLaPauseDeFrappe();
    expect(textes('#cas-intervenant-suggestions [role="option"] strong'))
      .toEqual(['inf.roy', 'inf.tremblay', 'inf.gagnon', 'inf.cote', 'inf.leblanc']);
    expect(textes('#cas-role option')).toEqual(['Choisir…', 'Pivot', 'Professionnel']);
    const historiques = '[aria-label="Historique des attributions de Usager Fictif"] > li';
    expect(textes(`${historiques} .ligne__titre`)).toEqual(['inf.roy — Pivot (en cours)', 'inf.gagnon — Pivot (terminée)']);
    expect(textes(`${historiques} .detail`)).toEqual([
      'Depuis le 2026-06-01, attribuée par chef.cote.',
      'Depuis le 2026-01-01, attribuée par chef.cote. Fin le 2026-05-31 par chef.cote : Changement de secteur.',
    ]);
    expect(page().querySelectorAll(`${historiques} form`).length).withContext('seule l’active se termine').toBe(1);
  });

  it('un historique illisible est dit; un usager sans attribution le dit', async () => {
    service.attributions.and.rejectWith(new HttpErrorResponse({ status: 403 }));
    await ouvrirLUsager();
    expect(alertes()).toEqual([]);
    expect(page().querySelector('#titre-historique')).toBeNull();

    service.attributions.and.resolveTo(historique([]));
    await cliquer(bouton('Voir les attributions de Usager Fictif'));
    expect(textes('li.vide')).toEqual(['Aucune attribution pour cet usager.']);
  });

  it('attribue un usager : notifie, annonce, relit la charge; un refus est dit dans le formulaire', async () => {
    await ouvrirLUsager();
    await saisir('#cas-intervenant', 'inf.tremblay');
    await saisir('#cas-role', 'professionnel');
    service.cas.calls.reset();
    await cliquer(bouton('Attribuer'));
    expect(service.attribuer).toHaveBeenCalledWith({ usager: 'u-1', intervenant: 'inf.tremblay', role: 'professionnel', debut: null });
    expect(succes).toHaveBeenCalledWith('Usager attribué.');
    expect(page().querySelector('[role="status"]')?.textContent)
      .withContext('la relecture de la charge ne couvre pas l’annonce du geste').toBe('Usager Fictif est attribué(e) à inf.tremblay.');
    expect(service.cas).toHaveBeenCalled();

    service.attribuer.and.rejectWith(new HttpErrorResponse({ status: 409, error: { detail: 'Un pivot est déjà attribué.' } }));
    await saisir('#cas-debut', '2026-11-15');
    await cliquer(bouton('Attribuer'));
    expect(service.attribuer).toHaveBeenCalledWith(jasmine.objectContaining({ debut: '2026-11-15' }));
    expect(alertes()).toEqual(['Un pivot est déjà attribué.']);
  });

  it('termine une attribution avec sa date et son motif; un refus est dit sous l’attribution', async () => {
    await ouvrirLUsager();
    expect(page().querySelector('form[aria-label="Terminer l’attribution de inf.roy"]')).not.toBeNull();

    service.terminer.and.rejectWith(new HttpErrorResponse({ status: 422, error: { detail: 'Le motif est obligatoire.' } }));
    await cliquer(bouton('Terminer l\'attribution de inf.roy'));
    expect(service.terminer).toHaveBeenCalledWith('at-1', null, '');
    expect(alertes()).toEqual(['Le motif est obligatoire.']);

    service.terminer.and.resolveTo(historique([{ ...ACTIVE, fin: '2026-12-01', motifDeFin: 'Fin du suivi',
      termineePar: 'chef.cote', active: false }]));
    await saisir('#fin-at-1', '2026-12-01');
    await saisir('#motif-at-1', 'Fin du suivi');
    await cliquer(bouton('Terminer l\'attribution de inf.roy'));
    expect(service.terminer).toHaveBeenCalledWith('at-1', '2026-12-01', 'Fin du suivi');
    expect(succes).toHaveBeenCalledWith('Attribution terminée.');
    expect(page().querySelector('[role="status"]')?.textContent)
      .withContext('la relecture de la charge ne couvre pas l’annonce du geste').toBe('L\'attribution de inf.roy est terminée.');
    expect(page().querySelector('#fin-at-1')).toBeNull();
  });
});

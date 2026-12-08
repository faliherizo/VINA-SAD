import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Horloge } from '../../noyau/horloge';
import { ServiceDeLAccueil } from './service-de-l-accueil';
import { TableauDeCoordination } from './tableau-de-coordination';

const TOUTES = [
  'charges.travail.consulter', 'services-rendus.interventions.suivre', 'planification.interventions.planifier',
  'demandes.demandes.consulter', 'prise-en-charge.taches.compter',
];

const HEURES = { minutesPlanifiees: 450, minutesRealisees: 420, ecartMinutes: -30, tauxDeRealisation: 0.93,
  activites: 6, directesPlanifiees: 390, directesRealisees: 360 };
const CHARGE = {
  du: '2026-11-30', au: '2026-12-06', equipe: 'e-1', territoire: null, mode: null,
  equipes: [{ id: 'e-1', libelle: 'SAD Limoilou' }, { id: 'e-2', libelle: 'SAD Charlesbourg' }],
  territoires: [], modes: [], deLEquipe: HEURES, nonAssignees: { ...HEURES, minutesPlanifiees: 120, activites: 2 },
  intervenants: [{ intervenant: 'inf.tremblay', membre: true, heures: HEURES }], parMode: [],
};
const DECOMPTE = [
  { etat: 'PLANIFIEE', libelle: 'Planifiées', nombre: 42 },
  { etat: 'NON_ASSIGNEE', libelle: 'Non assignées', nombre: 4 },
  { etat: 'REPORTEE', libelle: 'Reportées', nombre: 0 },
];
const INTERVENTION = { occurrence: 'o-1', jour: '2026-12-02', debut: '09:00', fin: '09:45', service: { libelle: 'Soins de plaie' },
  usager: { identifiant: 'u-1', nom: 'Louise Tremblay' }, libelleEtat: 'Non assignée' };
const SUIVI = { du: '2026-11-30', au: '2026-12-06', equipe: 'e-1', etat: null, intervenant: null,
  equipes: CHARGE.equipes, etats: [], intervenants: [], decompte: DECOMPTE, total: 46, interventions: [] };
const ANOMALIES = { du: '2026-12-01', au: '2026-12-07', anomalies: [
  { occurrence: 'o-1', jour: '2026-12-02', debut: '2026-12-02T09:00', lieu: 'Limoilou', nature: 'NON_ASSIGNEE',
    enClair: 'Intervention prévue que personne ne tient', intervenant: null, autre: null, raison: null },
  { occurrence: 'o-2', jour: '2026-12-03', debut: '2026-12-03T13:30', lieu: null, nature: 'CHEVAUCHEMENT',
    enClair: 'Deux interventions', intervenant: 'inf.roy', autre: '2026-12-03T13:00', raison: null },
  { occurrence: 'o-3', jour: '2026-12-04', debut: '2026-12-04T10:00', lieu: null, nature: 'IMPOSSIBLE_A_PLACER',
    enClair: 'Aucune route', intervenant: null, autre: null, raison: 'Hors du territoire' },
  { occurrence: 'o-4', jour: '2026-12-04', debut: '2026-12-04T11:00', lieu: null, nature: 'AUTRE',
    enClair: 'Nature nouvelle', intervenant: null, autre: null, raison: null },
] };

/** US-573 (maquette E01b) : le tableau de coordination — tuiles, charge, décompte par état, anomalies, demandes. */
describe('Tableau de coordination', () => {
  let permissions: Set<string>;
  let service: jasmine.SpyObj<ServiceDeLAccueil>;

  beforeEach(() => {
    permissions = new Set(TOUTES);
    service = jasmine.createSpyObj<ServiceDeLAccueil>('ServiceDeLAccueil', [
      'chargeDeTravail', 'suivi', 'anomalies', 'compteursDesDemandes', 'compteursDesTaches',
    ]);
    service.chargeDeTravail.and.resolveTo(CHARGE as never);
    service.suivi.and.callFake((_periode, _equipe, etat) => Promise.resolve((etat
      ? { ...SUIVI, etat, interventions: [INTERVENTION, { ...INTERVENTION, occurrence: 'o-9', usager: null }] }
      : SUIVI) as never));
    service.anomalies.and.resolveTo(ANOMALIES as never);
    service.compteursDesDemandes.and.resolveTo({ OUVERTES: 12, URGENTES: 2, ECHUES: 1, INCOMPLETES: 3 });
    service.compteursDesTaches.and.resolveTo({ ouvertes: 9, enRetard: 3, faitesTrenteJours: 20 });
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ServiceDeLAccueil, useValue: service },
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: (permission: string) => permissions.has(permission) } },
        { provide: Horloge, useValue: { aujourdHui: () => '2026-12-02' } },
      ],
    });
  });

  async function monter(): Promise<ComponentFixture<TableauDeCoordination>> {
    const fixture = TestBed.createComponent(TableauDeCoordination);
    fixture.detectChanges();
    await stabiliser(fixture);
    return fixture;
  }

  async function stabiliser(fixture: ComponentFixture<TableauDeCoordination>): Promise<void> {
    for (let tour = 0; tour < 4; tour++) {
      await fixture.whenStable();
      await new Promise((suite) => setTimeout(suite));
      fixture.detectChanges();
    }
  }

  function page(fixture: ComponentFixture<TableauDeCoordination>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function carte(fixture: ComponentFixture<TableauDeCoordination>, titre: string): HTMLElement {
    return [...page(fixture).querySelectorAll<HTMLElement>('section')].find((une) =>
      une.querySelector('h2')?.textContent?.includes(titre))!;
  }

  function selection(fixture: ComponentFixture<TableauDeCoordination>, libelle: string): HTMLSelectElement {
    return [...page(fixture).querySelectorAll('label')].find((etiquette) => etiquette.textContent?.includes(libelle))!
      .querySelector('select')!;
  }

  it('titre, période, tuiles dont le nom porte le nombre, quatre cartes', async () => {
    const fixture = await monter();

    expect(page(fixture).querySelector('h1')?.textContent).toContain('Tableau de coordination');
    expect(page(fixture).querySelector('.sous-titre')?.textContent).toContain('30 novembre 2026');
    const tuiles = [...page(fixture).querySelectorAll('nav[aria-label="Résumé de la coordination"] a')];
    expect(tuiles.map((tuile) => tuile.textContent?.replace(/\s+/g, ' ').trim())).toEqual([
      'Demandes à traiter : 12 2 urgente(s)', 'Interventions non assignées : 4', 'Anomalies de planification : 4 À régler',
      'Tâches en retard : 3',
    ]);
    expect([...page(fixture).querySelectorAll('h2')].map((titre) => titre.textContent?.trim())).toEqual([
      'Charge de travail (heures)', 'Interventions de la période, par état', 'Anomalies de planification', 'File des demandes',
    ]);
    expect(service.chargeDeTravail).toHaveBeenCalledWith({ du: '2026-11-30', au: '2026-12-06' }, null);
    expect(service.anomalies).toHaveBeenCalledWith('e-1');
  });

  it('la charge est un vrai tableau, avec sa légende, ses en-têtes et la ligne des non assignées', async () => {
    const fixture = await monter();
    const tableau = carte(fixture, 'Charge de travail').querySelector('table')!;

    expect(tableau.querySelector('caption')?.textContent).toContain('Charge de travail du');
    expect([...tableau.querySelectorAll('thead th')].every((entete) => entete.getAttribute('scope') === 'col')).toBeTrue();
    const lignes = [...tableau.querySelectorAll('tbody tr')].map((ligne) =>
      [...ligne.querySelectorAll('th, td')].map((cellule) => cellule.textContent?.trim()).join(' | '));
    expect(lignes).toEqual(['inf.tremblay | 7 h 30 | 7 h | −0 h 30 | 6 h 30', 'Non assignées | 2 h | 7 h | −0 h 30 | 6 h 30']);
    expect(tableau.querySelector('td')?.getAttribute('data-entete')).toBe('Planifié');
  });

  it('au-delà de dix intervenants, la charge se pagine; « Non assignées » reste au pied de chaque page', async () => {
    const intervenants = Array.from({ length: 12 }, (_, rang) => ({
      intervenant: `inf.${String(rang + 1).padStart(2, '0')}`, membre: true, heures: HEURES,
    }));
    service.chargeDeTravail.and.resolveTo({ ...CHARGE, intervenants } as never);
    const fixture = await monter();
    const zone = carte(fixture, 'Charge de travail');
    const premieres = () => [...zone.querySelectorAll('tbody tr th')].map((entete) => entete.textContent?.trim());

    expect(premieres().length).toBe(11);
    expect(premieres().at(-1)).toBe('Non assignées');
    expect(zone.querySelector('nav')?.getAttribute('aria-label')).toBe('Pages : Charge par intervenant');

    zone.querySelector<HTMLButtonElement>('nav [data-cible="suivante"]')!.click();
    await stabiliser(fixture);
    expect(premieres()).toEqual(['inf.11', 'inf.12', 'Non assignées']);
  });

  it('sans activité sur la période, la charge le dit', async () => {
    service.chargeDeTravail.and.resolveTo({ ...CHARGE, intervenants: [], nonAssignees: { ...HEURES, activites: 0 } } as never);
    const fixture = await monter();
    expect(carte(fixture, 'Charge de travail').textContent).toContain('Aucune activité sur cette période.');
  });

  it('le décompte se lit en boutons bascule; le filtre choisi est annoncé et liste ses interventions', async () => {
    const fixture = await monter();
    const groupe = page(fixture).querySelector('[role="group"][aria-label="Décompte par état"]')!;
    const boutons = [...groupe.querySelectorAll<HTMLButtonElement>('button')];

    expect(boutons.map((bouton) => bouton.textContent?.trim())).toEqual(['Planifiées 42', 'Non assignées 4', 'Reportées 0']);
    expect(boutons.every((bouton) => bouton.getAttribute('aria-pressed') === 'false')).toBeTrue();

    boutons[1].click();
    await stabiliser(fixture);
    expect(service.suivi).toHaveBeenCalledWith({ du: '2026-11-30', au: '2026-12-06' }, 'e-1', 'NON_ASSIGNEE');
    expect(boutons[1].getAttribute('aria-pressed')).toBe('true');
    const etats = carte(fixture, 'par état');
    expect(etats.querySelector('[aria-live="polite"]')?.textContent).toContain('2 intervention(s) « Non assignées » affichée(s) sur 2.');
    expect(etats.querySelectorAll('li').length).toBe(2);
    expect(etats.textContent).toContain('Sans usager');

    boutons[1].click();
    await stabiliser(fixture);
    expect(boutons[1].getAttribute('aria-pressed')).toBe('false');
    expect(etats.querySelector('[aria-live="polite"]')?.textContent?.trim()).toBe('');
  });

  it('un filtre par état refusé dit le motif sous les boutons', async () => {
    const fixture = await monter();
    service.suivi.and.rejectWith(new HttpErrorResponse({ status: 400, error: { detail: 'État inconnu.' } }));
    page(fixture).querySelector<HTMLButtonElement>('[role="group"] button')!.click();
    await stabiliser(fixture);
    expect(carte(fixture, 'par état').querySelector('.motif')?.textContent).toContain('État inconnu.');
  });

  it('chaque anomalie dit sa raison en mots, son moment, et offre « Régler » vers l’agenda', async () => {
    const fixture = await monter();
    const anomalies = carte(fixture, 'Anomalies de planification');

    expect(anomalies.textContent).toContain(': 4 anomalie(s).');
    const raisons = [...anomalies.querySelectorAll('li strong')].map((raison) => raison.textContent?.trim());
    expect(raisons).toEqual(['Sans intervenant', 'Chevauchement', 'Impossible à placer', 'Nature nouvelle']);
    expect(anomalies.textContent).toContain('2026-12-03 à 13:30 · inf.roy');
    expect(anomalies.textContent).toContain('Hors du territoire');
    const regler = anomalies.querySelector<HTMLAnchorElement>('li a')!;
    expect(regler.getAttribute('href')).toBe('/agenda?occurrence=o-1');
    expect(regler.textContent?.replace(/\s+/g, ' ').trim()).toBe('Régler l’anomalie du 2026-12-02 à 09:00 dans l’agenda');
  });

  it('les raccourcis de la file des demandes disent leur nombre, zéro compris', async () => {
    service.compteursDesDemandes.and.resolveTo({ OUVERTES: 0 });
    const fixture = await monter();
    const raccourcis = [...carte(fixture, 'File des demandes').querySelectorAll('ul a')].map((lien) => lien.textContent?.trim());
    expect(raccourcis).toEqual(['Urgentes 0', 'Échues 0', 'Incomplètes 0']);
    expect(page(fixture).querySelector('nav a:first-child .ts-badge')).toBeNull();
  });

  it('changer d’équipe ou de période relit la charge, le suivi et les anomalies, et efface le filtre', async () => {
    const fixture = await monter();
    page(fixture).querySelector<HTMLButtonElement>('[role="group"] button')!.click();
    await stabiliser(fixture);

    const equipe = selection(fixture, 'Équipe');
    expect([...equipe.options].map((option) => option.textContent?.trim())).toEqual(['SAD Limoilou', 'SAD Charlesbourg']);
    equipe.value = 'e-2';
    equipe.dispatchEvent(new Event('change'));
    await stabiliser(fixture);
    expect(service.chargeDeTravail).toHaveBeenCalledWith({ du: '2026-11-30', au: '2026-12-06' }, 'e-2');
    expect(service.anomalies).toHaveBeenCalledWith('e-2');
    expect(page(fixture).querySelector('[aria-pressed="true"]')).toBeNull();

    const periode = selection(fixture, 'Période');
    periode.value = 'mois';
    periode.dispatchEvent(new Event('change'));
    await stabiliser(fixture);
    expect(service.suivi).toHaveBeenCalledWith({ du: '2026-12-01', au: '2026-12-31' }, 'e-2');

    periode.value = 'semaine';
    periode.dispatchEvent(new Event('change'));
    equipe.value = '';
    equipe.dispatchEvent(new Event('change'));
    await stabiliser(fixture);
    expect(service.chargeDeTravail).toHaveBeenCalledWith({ du: '2026-11-30', au: '2026-12-06' }, null);
  });

  it('sans la charge, l’équipe vient du suivi; sans aucune équipe, les anomalies ne sont pas lues', async () => {
    permissions.delete('charges.travail.consulter');
    let fixture = await monter();
    expect(service.anomalies).toHaveBeenCalledWith('e-1');
    expect(selection(fixture, 'Équipe')).toBeDefined();

    service.anomalies.calls.reset();
    service.suivi.and.resolveTo({ ...SUIVI, equipe: null } as never);
    fixture = await monter();
    expect(service.anomalies).not.toHaveBeenCalled();
    expect(carte(fixture, 'Anomalies de planification')).toBeUndefined();
  });

  it('pendant la lecture, les tuiles ne montrent pas de nombre', async () => {
    service.compteursDesDemandes.and.returnValue(new Promise(() => undefined));
    service.compteursDesTaches.and.returnValue(new Promise(() => undefined));
    service.chargeDeTravail.and.returnValue(new Promise(() => undefined));
    service.suivi.and.returnValue(new Promise(() => undefined));
    const fixture = TestBed.createComponent(TableauDeCoordination);
    fixture.detectChanges();

    const enLecture = [...page(fixture).querySelectorAll('nav a .ts-lecteur-ecran')]
      .filter((texte) => texte.textContent === 'nombre en cours de lecture');
    expect(enLecture.length).toBe(3);
    expect(page(fixture).querySelector('label select')).not.toBeNull();
  });

  it('une carte en échec le dit seule, et « Réessayer » relit chacune', async () => {
    const refus = new HttpErrorResponse({ status: 500 });
    service.chargeDeTravail.and.rejectWith(refus);
    service.suivi.and.rejectWith(refus);
    service.anomalies.and.rejectWith(refus);
    service.compteursDesDemandes.and.rejectWith(refus);
    permissions.add('charges.travail.consulter');
    const fixture = TestBed.createComponent(TableauDeCoordination);
    (fixture.componentInstance as unknown as { equipe: { set(valeur: string): void } }).equipe.set('e-1');
    fixture.detectChanges();
    await stabiliser(fixture);

    expect(carte(fixture, 'Charge de travail').textContent).toContain('La charge de travail ne peut pas être lue pour le moment.');
    expect(page(fixture).querySelector('nav')?.textContent).toContain('Tâches en retard');
    for (const titre of ['Charge de travail', 'par état', 'Anomalies', 'File des demandes']) {
      carte(fixture, titre).querySelector<HTMLButtonElement>('button')!.click();
    }
    await stabiliser(fixture);
    expect(service.chargeDeTravail).toHaveBeenCalledTimes(2);
    expect(service.suivi).toHaveBeenCalledTimes(2);
    expect(service.anomalies).toHaveBeenCalledTimes(2);
    expect(service.compteursDesDemandes).toHaveBeenCalledTimes(2);
  });

  it('sans aucune permission, aucune carte ni tuile : l’écran le dit', async () => {
    permissions = new Set();
    const fixture = await monter();
    expect(page(fixture).querySelector('nav')).toBeNull();
    expect(page(fixture).textContent).toContain('Aucune carte de coordination ne vous est ouverte');
    expect(page(fixture).querySelectorAll('label').length).toBe(1);
  });
});

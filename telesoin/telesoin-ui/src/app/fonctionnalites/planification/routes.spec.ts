import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { Notifications } from '../../noyau/notifications';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Routes, VueBilanDeReprise, VuePlan } from './routes';

/** Routes d'une équipe (critères 6.1 à 6.7, ADR-0062) : lecture, optimisation, verrou, exceptions, schéma. */
describe('Routes de l’équipe', () => {
  let fixture: ComponentFixture<Routes>;
  let http: HttpTestingController;
  const equipes = urlApi('/api/planification/equipes');
  const routes = urlApi('/api/planification/equipes/e-1/routes');
  const plan: VuePlan = {
    identifiant: 'v-1', equipe: 'e-1', jour: '2026-11-24', version: 1, origine: 'Optimisation', par: 'pilote',
    le: '2026-11-23T15:00:00Z',
    routes: [{ intervenant: 'inf.a', departLatitude: 48.4489, departLongitude: -68.523, distanceKm: 6.4, trajetMinutes: 18,
      etapes: [{ occurrence: 'o-1', lieu: '12, rue des Érables', arrivee: '2026-11-24T14:00:00Z',
        depart: '2026-11-24T14:45:00Z', trajetMinutes: 9, distanceKm: 3.2, latitude: 48.43, longitude: -68.54,
        consignes: [{ categorie: 'Risque au domicile', texte: 'Chien non attaché' }] }] }],
    nonAffectees: [{ occurrence: 'o-2', lieu: '1, rue Inconnue', raison: 'LIEU_INTROUVABLE',
      enClair: 'L’adresse du lieu n’a pas pu être localisée.' }],
    verrous: {},
  };

  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Routes], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Routes);
    fixture.detectChanges();
    http.expectOne(equipes).flush([{ identifiant: 'e-1', libelle: 'Équipe SAD', membres: ['inf.a', 'inf.b'] }]);
    await stabiliser();
    http.expectOne(urlApi('/api/referentiels/motif-de-transfert'))
      .flush([{ id: 'm-1', code: 'ABSENCE_DE_L_INTERVENANT', libelle: 'Absence de l’intervenant' }]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('lit un plan : la route, ses étapes, le schéma, et les interventions non affectées avec leur raison', async () => {
    const jour = racine().querySelector<HTMLInputElement>('#routes-jour')!;
    jour.value = '2026-11-24';
    jour.dispatchEvent(new Event('input'));
    bouton('Lire le plan').click();
    const lecture = http.expectOne((r) => r.url === routes);
    expect(lecture.request.params.get('jour')).toBe('2026-11-24');
    lecture.flush(plan);
    await stabiliser();

    expect(racine().textContent).toContain('Version 1 — Optimisation');
    expect(racine().textContent).toContain('Route de inf.a');
    expect(racine().querySelector('tbody')!.textContent).toContain('12, rue des Érables');
    expect(racine().querySelector('tbody ts-consignes-signalees')!.textContent)
      .withContext('critère 3.5 : la consigne suit la visite').toContain('Risque au domicile : Chien non attaché');
    expect(racine().querySelectorAll('svg circle').length).toBe(1);
    expect(racine().querySelector('.exceptions')!.textContent).toContain('n’a pas pu être localisée');
    expect(bouton('Relancer')).toBeTruthy();
  });

  it('la liste des visites précède la carte et en dit tout : résumé, retour au départ, trait en mots (US-576, E11)', async () => {
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush({ ...plan, jour: '2026-11-24', verrous: { 'o-1': 'inf.b' } });
    await stabiliser();

    const resume = racine().querySelector<HTMLButtonElement>('#route-0 button')!;
    expect(resume.textContent!.trim()).toBe('Route de inf.a — 1 visite(s), 6,4 km, trajet 18 min');
    expect(resume.getAttribute('aria-expanded')).toBe('true');
    const lignes = Array.from(racine().querySelectorAll('tbody tr'));
    expect(lignes.length).withContext('la visite, puis le retour').toBe(2);
    expect(lignes[1].textContent).toContain('Retour au point de départ');
    expect(lignes[1].textContent).toContain('9 min');
    expect(lignes[1].textContent).toContain('3,2 km');
    expect(lignes[0].querySelector('td')!.getAttribute('data-intitule')).toBe('Rang');
    expect(lignes[0].querySelector('.verrouillee')!.textContent).toContain('Verrouillée chez inf.b');

    const carte = racine().querySelector('svg[role="img"]')!;
    expect(carte.getAttribute('aria-label'))
      .toBe('Carte de 1 route(s) de l\'équipe Équipe SAD, le 2026-11-24; la liste qui précède en donne le détail.');
    const section = racine().querySelector('#route-0')!.closest('section')!;
    expect(section.compareDocumentPosition(carte) & Node.DOCUMENT_POSITION_FOLLOWING)
      .withContext('la carte suit la liste dans le DOM').toBeTruthy();
    expect(racine().querySelector('.legende')!.textContent).toContain('Route de inf.a — trait plein, 1 visite(s)');
    // L'échantillon de la légende garde sa taille : pris pour le schéma, il poussait le texte hors de l'écran.
    expect(getComputedStyle(racine().querySelector('.legende .echantillon')!).width).toBe('48px');
    expect(racine().querySelector('polyline')!.getAttribute('stroke-dasharray')).toBeNull();

    resume.click();
    fixture.detectChanges();
    expect(resume.getAttribute('aria-expanded')).toBe('false');
    expect(racine().querySelector<HTMLElement>('#corps-route-0')!.hidden).toBeTrue();
    resume.click();
    fixture.detectChanges();
    expect(racine().querySelector<HTMLElement>('#corps-route-0')!.hidden).toBeFalse();
  });

  it('distingue deux routes du schéma par leur trait; une route sans visite n’a pas de retour', async () => {
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush({ ...plan, routes: [plan.routes[0],
      { ...plan.routes[0], intervenant: 'inf.b', distanceKm: 1, trajetMinutes: 2 },
      { ...plan.routes[0], intervenant: 'inf.c', etapes: [] }] });
    await stabiliser();
    const traits = Array.from(racine().querySelectorAll('polyline')).map((trait) => trait.getAttribute('stroke-dasharray'));
    expect(traits).toEqual([null, '9 4.5', '3 4.5']);
    expect(racine().querySelector('.legende')!.textContent).toContain('Route de inf.b — trait tireté');
    const retours = Array.from(racine().querySelectorAll('tr.retour'));
    expect(retours.length).withContext('inf.c n’a aucune visite').toBe(2);
    expect(retours[1].textContent).withContext('un total inférieur aux étapes ne donne pas un retour négatif').toContain('0 min');
  });

  it('bascule entre le plan et la route exécutée, et masque ou affiche la carte', async () => {
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(plan);
    await stabiliser();
    const plan_ = bouton('Plan');
    const executee = bouton('Route exécutée');
    expect(plan_.getAttribute('aria-pressed')).toBe('true');
    executee.click();
    fixture.detectChanges();
    expect(executee.getAttribute('aria-pressed')).toBe('true');
    expect(racine().querySelector('ts-route-executee')).not.toBeNull();
    expect(racine().querySelector('#titre-application')).toBeNull();
    plan_.click();
    fixture.detectChanges();
    expect(racine().querySelector('ts-route-executee')).toBeNull();

    const bascule = bouton('Masquer la carte');
    expect(bascule.getAttribute('aria-expanded')).toBe('true');
    bascule.click();
    fixture.detectChanges();
    expect(racine().querySelector('svg[role="img"]')).toBeNull();
    expect(bouton('Afficher la carte').getAttribute('aria-expanded')).toBe('false');
    bouton('Afficher la carte').click();
    fixture.detectChanges();
    expect(racine().querySelector('svg[role="img"]')).not.toBeNull();
  });

  it('modifie une route à la main : monter, descendre, déplacer vers un autre intervenant (critère 6.2)', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const deux: VuePlan = { ...plan, routes: [{ ...plan.routes[0], etapes: [plan.routes[0].etapes[0],
      { ...plan.routes[0].etapes[0], occurrence: 'o-3', lieu: '150, avenue Rouleau' }] }] };
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(deux);
    await stabiliser();
    const monter = racine().querySelector<HTMLButtonElement>('[aria-label="Monter la visite 1 de inf.a"]')!;
    expect(monter.disabled).toBeTrue();
    expect(racine().querySelector<HTMLButtonElement>('[aria-label="Descendre la visite 2 de inf.a"]')!.disabled).toBeTrue();

    racine().querySelector<HTMLButtonElement>('[aria-label="Descendre la visite 1 de inf.a"]')!.click();
    const permutation = http.expectOne(`${routes}/modification`);
    expect(permutation.request.body).toEqual({ jour: jasmine.any(String), intervenant: 'inf.a', ordre: ['o-3', 'o-1'],
      motif: null });
    permutation.flush({ ...deux, version: 2, origine: 'Modification à la main' });
    await stabiliser();
    expect(succes).toHaveBeenCalledWith('Routes', 'Version 2 du plan : modification à la main.');

    const vers = racine().querySelector<HTMLSelectElement>('#deplacer-o-1')!;
    expect(Array.from(vers.options).map((option) => option.value)).toEqual(['', 'inf.b']);
    vers.value = 'inf.b';
    vers.dispatchEvent(new Event('change'));
    const deplacement = http.expectOne(`${routes}/modification`);
    expect(deplacement.request.body.intervenant).toBe('inf.b');
    expect(deplacement.request.body.ordre).toEqual(['o-1']);
    deplacement.flush({}, { status: 422, statusText: 'Fenêtre' });
    await stabiliser();
    expect(racine().textContent).toContain('Version 2');

    vers.value = '';
    vers.dispatchEvent(new Event('change'));
    http.expectNone(`${routes}/modification`);
  });

  it('déplace une visite au bout d’une route existante', async () => {
    const deuxRoutes: VuePlan = { ...plan, routes: [plan.routes[0], { ...plan.routes[0], intervenant: 'inf.b',
      etapes: [{ ...plan.routes[0].etapes[0], occurrence: 'o-9' }] }] };
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(deuxRoutes);
    await stabiliser();
    const vers = racine().querySelector<HTMLSelectElement>('#deplacer-o-1')!;
    vers.value = 'inf.b';
    vers.dispatchEvent(new Event('change'));
    const deplacement = http.expectOne(`${routes}/modification`);
    expect(deplacement.request.body.ordre).toEqual(['o-9', 'o-1']);
    deplacement.flush(deuxRoutes);
    await stabiliser();
  });

  it('applique le plan aux assignations avec un motif, et dit ce qui est laissé tel quel (critère 6.5)', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(plan);
    await stabiliser();
    expect(bouton('Appliquer aux assignations').disabled).toBeTrue();
    const motif = racine().querySelector<HTMLSelectElement>('#application-motif')!;
    motif.value = 'm-1';
    motif.dispatchEvent(new Event('change'));
    const precision = racine().querySelector<HTMLInputElement>('#application-precision')!;
    precision.value = ' Grippe ';
    precision.dispatchEvent(new Event('input'));
    const acceptation = racine().querySelector<HTMLInputElement>('#application-acceptation')!;
    acceptation.value = 'Validé';
    acceptation.dispatchEvent(new Event('input'));
    await stabiliser();
    bouton('Appliquer aux assignations').click();
    const application = http.expectOne(`${routes}/application`);
    expect(application.request.body).toEqual(jasmine.objectContaining({ motif: 'm-1', precision: 'Grippe',
      motifDAcceptation: 'Validé' }));
    application.flush({ version: 1, changements: [{ occurrence: 'o-1', sortant: 'inf.b', entrant: 'inf.a' }],
      maintenues: [{ occurrence: 'o-3', intervenant: 'inf.a', raison: 'CONJOINTE',
        enClair: 'Intervention conjointe : à réaffecter à la main.' }], avertissementsAcceptes: [], avisEmis: 2 });
    await stabiliser();
    expect(racine().textContent).toContain('1 intervention(s) réaffectée(s), 2 avis envoyé(s)');
    expect(racine().textContent).toContain('à réaffecter à la main');
    expect(succes).toHaveBeenCalled();

    precision.value = '';
    precision.dispatchEvent(new Event('input'));
    acceptation.value = '';
    acceptation.dispatchEvent(new Event('input'));
    bouton('Appliquer aux assignations').click();
    const refusee = http.expectOne(`${routes}/application`);
    expect(refusee.request.body).toEqual(jasmine.objectContaining({ precision: null, motifDAcceptation: null }));
    refusee.flush({ detail: 'Avertissements' }, { status: 409, statusText: 'Conflit' });
    await stabiliser();
    expect(bouton('Appliquer aux assignations').disabled).toBeFalse();
    expect(bouton('Déroger et appliquer')).withContext('un refus sans dérogation possible n’en offre pas').toBeUndefined();
    expect(application.request.body.derogation).toBeFalse();
  });

  it('US-585 : un blocage dérogeable ouvre « Déroger et appliquer », qui exige le motif et porte la dérogation', async () => {
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(plan);
    await stabiliser();
    const motif = racine().querySelector<HTMLSelectElement>('#application-motif')!;
    motif.value = 'm-1';
    motif.dispatchEvent(new Event('change'));
    await stabiliser();
    bouton('Appliquer aux assignations').click();
    http.expectOne(`${routes}/application`).flush({ detail: 'Bloqué', derogeable: true, conflits: [] },
      { status: 422, statusText: 'Bloqué' });
    await stabiliser();
    expect(racine().querySelector('#application-acceptation-aide')?.textContent).toContain('Vous pouvez y déroger');

    bouton('Déroger et appliquer').click();
    await stabiliser();
    http.expectNone(`${routes}/application`);
    expect(racine().querySelector('[role="alert"]')?.textContent?.trim())
      .toBe('Donnez le motif de la dérogation avant de déroger.');

    const acceptation = racine().querySelector<HTMLInputElement>('#application-acceptation')!;
    acceptation.value = 'Seule infirmière de garde';
    acceptation.dispatchEvent(new Event('input'));
    await stabiliser();
    bouton('Déroger et appliquer').click();
    const derogee = http.expectOne(`${routes}/application`);
    expect(derogee.request.body).toEqual(jasmine.objectContaining({ motifDAcceptation: 'Seule infirmière de garde',
      derogation: true }));
    derogee.flush({ version: 1, changements: [], maintenues: [], avertissementsAcceptes: [], avisEmis: 0 });
    await stabiliser();
    expect(bouton('Déroger et appliquer')).toBeUndefined();
  });

  it('sans plan, le dit; une lecture refusée laisse l’écran sans plan', async () => {
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(null, { status: 204, statusText: 'Aucun' });
    await stabiliser();
    expect(racine().textContent).toContain('Aucun plan pour cette équipe');
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush({}, { status: 404, statusText: 'Introuvable' });
    await stabiliser();
    expect(racine().querySelector('table')).toBeNull();
  });

  it('optimise avec un motif de réaffectation, puis verrouille et libère une visite', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const motif = racine().querySelector<HTMLInputElement>('#routes-motif')!;
    motif.value = 'Absence de inf.b';
    motif.dispatchEvent(new Event('input'));
    bouton('Optimiser les routes').click();
    const optimisation = http.expectOne(`${routes}/optimisation`);
    expect(optimisation.request.body).toEqual({ jour: jasmine.any(String), motif: 'Absence de inf.b' });
    optimisation.flush({ ...plan, version: 2, origine: 'Réaffectation', nonAffectees: [], verrous: { 'o-1': 'inf.b' } });
    await stabiliser();
    expect(succes).toHaveBeenCalled();
    expect(racine().textContent).toContain('Toutes les interventions du jour ont une route.');
    const verrou = racine().querySelector<HTMLSelectElement>('#verrou-o-1')!;
    expect(verrou.value).toBe('inf.b');

    verrou.value = 'inf.a';
    verrou.dispatchEvent(new Event('change'));
    http.expectOne(`${routes}/verrous`).flush(null);
    await stabiliser();
    verrou.value = '';
    verrou.dispatchEvent(new Event('change'));
    const libere = http.expectOne(`${routes}/verrous`);
    expect(libere.request.body).toEqual({ occurrence: 'o-1', intervenant: null });
    libere.flush(null);
    await stabiliser();
    expect(succes).toHaveBeenCalledTimes(3);
  });

  it('une optimisation ou un verrou refusés ne figent pas l’écran', async () => {
    bouton('Optimiser les routes').click();
    const refusee = http.expectOne(`${routes}/optimisation`);
    expect(refusee.request.context.get(SANS_ANNONCE)).withContext('l’écran dit le refus, pas l’intercepteur').toBeTrue();
    refusee.flush({}, { status: 500, statusText: 'Erreur' });
    await stabiliser();
    expect(bouton('Optimiser les routes').disabled).toBeFalse();
    expect(racine().querySelector('[role="alert"]')!.textContent).toContain('L\'optimisation n\'a pas pu être faite.');
    expect(racine().querySelector('#routes-refus a')).withContext('aucun renvoi à l’agenda pour un autre refus').toBeNull();
    const ecran = fixture.componentInstance as unknown as Record<string, (...a: unknown[]) => Promise<void>>;
    void ecran['verrouiller'].call(fixture.componentInstance, 'o-1', 'inf.a');
    http.expectOne(`${routes}/verrous`).flush({}, { status: 422, statusText: 'Refus' });
    await stabiliser();
  });

  it('US-635 : un refus rédigé par le serveur est dit tel quel; une optimisation réussie efface le refus', async () => {
    bouton('Optimiser les routes').click();
    http.expectOne(`${routes}/optimisation`).flush({ detail: 'Équipe hors de votre portée.' }, { status: 403, statusText: 'Refus' });
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')!.textContent!.trim()).toBe('Équipe hors de votre portée.');

    bouton('Optimiser les routes').click();
    fixture.detectChanges();
    expect(racine().querySelector('[role="alert"]')).withContext('le refus précédent s’efface à la relance').toBeNull();
    http.expectOne(`${routes}/optimisation`).flush(plan);
    await stabiliser();
    expect(racine().querySelector('[role="alert"]')).toBeNull();
  });

  it('US-635 : service cartographique indisponible — message actionnable, focus, plan affiché conservé', async () => {
    document.body.appendChild(racine());
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush(plan);
    await stabiliser();

    bouton('Relancer').click();
    http.expectOne(`${routes}/optimisation`).flush(
      { code: 'routes-indisponibles', detail: 'Le service cartographique ne répond pas.' },
      { status: 503, statusText: 'Indisponible' });
    await stabiliser();
    await stabiliser();

    const alerte = racine().querySelector<HTMLElement>('[role="alert"]')!;
    expect(alerte.textContent).toContain('Le service cartographique ne répond pas');
    expect(alerte.textContent).toContain('à la main dans l\'agenda');
    const lien = racine().querySelector<HTMLAnchorElement>('#routes-refus a')!;
    expect(lien.textContent!.trim()).toBe('Planifier à la main dans l\'agenda');
    expect(lien.getAttribute('href')).toBe('/agenda');
    expect(document.activeElement).withContext('le focus va au message').toBe(racine().querySelector('#routes-refus'));
    expect(racine().textContent).withContext('le plan non optimisé reste lisible').toContain('Version 1 — Optimisation');
    expect(bouton('Relancer').disabled).toBeFalse();
    racine().remove();
  });

  it('dit qu’un tracé a été reconstitué, et quand; un tracé d’origine ne le dit pas (ADR-0144)', async () => {
    bouton('Lire le plan').click();
    http.expectOne((r) => r.url === routes).flush({ ...plan, routes: [
      { ...plan.routes[0], trace: '_p~iF~ps|U_ulLnnqC', traceReconstitueLe: '2026-11-27T13:00:00Z' },
      { ...plan.routes[0], intervenant: 'inf.b', trace: '_p~iF~ps|U_ulLnnqC' }] });
    await stabiliser();
    const sections = Array.from(racine().querySelectorAll('section'));
    const deA = sections.find((section) => section.textContent?.includes('Route de inf.a'))!;
    const deB = sections.find((section) => section.textContent?.includes('Route de inf.b'))!;
    expect(deA.textContent).toContain('Tracé reconstitué le');
    expect(deB.textContent).not.toContain('Tracé reconstitué');
    expect(racine().textContent).withContext('sans la permission, aucune reprise').not.toContain('Reprise des tracés');
  });
});

describe('Routes de l’équipe — sans équipe', () => {
  it('une liste d’équipes illisible laisse le choix vide', async () => {
    TestBed.configureTestingModule({ imports: [Routes], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Routes);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/planification/equipes')).flush({}, { status: 500, statusText: 'Erreur' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    http.expectOne(urlApi('/api/referentiels/motif-de-transfert')).flush({}, { status: 500, statusText: 'Erreur' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('#application-motif option').length).toBe(0);
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('#routes-equipe option').length).toBe(0);
    http.verify();
  });

});

/** Reprise des tracés manquants (critère 6.3, ADR-0144) : permission propre, bilan dit pour chaque statut. */
describe('Routes de l’équipe — reprise des tracés manquants', () => {
  let fixture: ComponentFixture<Routes>;
  let http: HttpTestingController;
  const reprise = urlApi('/api/planification/routes/traces/reprise');
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const bilan = (statut: VueBilanDeReprise['statut'], reconstituees: number): VueBilanDeReprise => ({
    identifiant: 'b-1', declencheur: 'EXPLOITATION', statut, debut: '2026-11-27T13:00:00Z', fin: '2026-11-27T13:00:02Z',
    reconstituees, sansChemin: 1, lieuxInconnus: 2,
  });

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function reprendre(): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button'))
      .find((b) => b.textContent?.trim() === 'Reprendre les tracés manquants')!;
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Routes], providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
    TestBed.inject(ContexteUtilisateur).definir({ identifiant: 'exploitation', nomAffichage: 'Exploitation',
      etablissement: 'SQ-CN', nomEtablissement: 'CISSS', roles: [],
      permissions: ['planification.traces.reconstituer', 'planification.interventions.planifier'] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Routes);
    fixture.detectChanges();
    http.expectOne(urlApi('/api/planification/equipes'))
      .flush([{ identifiant: 'e-1', libelle: 'Équipe SAD', membres: ['inf.a'] }]);
    await stabiliser();
    http.expectOne(urlApi('/api/referentiels/motif-de-transfert')).flush([]);
    await stabiliser();
  });

  afterEach(() => http.verify());

  it('chaque statut dit ce qui a été fait, ou pourquoi rien ne l’a été', async () => {
    expect(racine().querySelector('#titre-reprise')!.textContent).toBe('Reprise des tracés manquants');
    const attendus: [VueBilanDeReprise['statut'], string][] = [
      ['TERMINEE', 'Reprise terminée : 3 tracé(s) reconstitué(s), 1 route(s) sans chemin sur le réseau, 2 route(s)'],
      ['A_POURSUIVRE', 'D’autres routes attendent : relancez la reprise.'],
      ['MOTEUR_ABSENT', 'Aucun service d’itinéraires n’est configuré : la reprise n’a rien fait.'],
      ['MOTEUR_EN_DEFAUT', 'la reprise s’est arrêtée après 3 tracé(s)'],
    ];
    for (const [statut, message] of attendus) {
      reprendre().click();
      fixture.detectChanges();
      expect(reprendre().disabled).withContext('un passage à la fois').toBeTrue();
      const demande = http.expectOne(reprise);
      expect(demande.request.method).toBe('POST');
      demande.flush(bilan(statut, 3));
      await stabiliser();
      expect(racine().querySelector('#titre-reprise')!.closest('section')!.querySelector('[role="status"]')!.textContent)
        .toContain(message);
      expect(reprendre().disabled).toBeFalse();
    }
  });

  it('un plan affiché est relu après la reprise, pour montrer ses tracés; un refus laisse le bouton actif', async () => {
    Array.from(racine().querySelectorAll<HTMLButtonElement>('button'))
      .find((b) => b.textContent?.trim() === 'Lire le plan')!.click();
    const plan = { identifiant: 'v-1', equipe: 'e-1', jour: '2026-11-20', version: 1, origine: 'Optimisation',
      par: 'pilote', le: '2026-11-20T15:00:00Z', routes: [], nonAffectees: [], verrous: {} };
    http.expectOne((r) => r.url === urlApi('/api/planification/equipes/e-1/routes')).flush(plan);
    await stabiliser();

    reprendre().click();
    http.expectOne(reprise).flush(bilan('TERMINEE', 1));
    await stabiliser();
    http.expectOne((r) => r.url === urlApi('/api/planification/equipes/e-1/routes')).flush(plan);
    await stabiliser();

    reprendre().click();
    http.expectOne(reprise).flush({ detail: 'Refusé' }, { status: 403, statusText: 'Interdit' });
    await stabiliser();
    expect(reprendre().disabled).toBeFalse();
  });
});

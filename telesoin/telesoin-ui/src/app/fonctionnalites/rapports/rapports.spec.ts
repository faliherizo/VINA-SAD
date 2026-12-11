import { computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { Rapports } from './rapports';
import {
  DetailDUnIndicateur,
  EquipeDePartage,
  Filtre,
  Partage,
  ServiceRapports,
  Tri,
  VueEnregistree,
  VueRapport,
  VueTypeRapport,
  triSuivant,
} from './service-rapports';

/**
 * Doublure du service : l'état (rapport, filtres, tri, vues, détail) en signaux que l'essai pose, et les gestes en
 * espions. Le service a ses propres essais contre le serveur; ici, on éprouve ce que l'écran décide et montre.
 */
class ServiceRapportsDouble {
  readonly catalogue = signal<readonly VueTypeRapport[]>([]);
  readonly rapport = signal<VueRapport | null>(null);
  readonly enChargement = signal(false);
  readonly jours = signal(30);
  readonly filtres = signal<readonly Filtre[]>([]);
  readonly tri = signal<Tri | null>(null);
  readonly vues = signal<readonly VueEnregistree[]>([]);
  readonly detail = signal<DetailDUnIndicateur | null>(null);
  readonly typeCourant = computed(() => this.catalogue().find((type) => type.code === this.rapport()?.code) ?? null);

  readonly chargerLeCatalogue = jasmine.createSpy('chargerLeCatalogue').and.resolveTo();
  readonly chargerLesVues = jasmine.createSpy('chargerLesVues').and.resolveTo();
  readonly mesEquipes = jasmine.createSpy('mesEquipes').and.resolveTo([] as EquipeDePartage[]);
  readonly changerLaPeriode = jasmine.createSpy('changerLaPeriode').and.callFake((jours: number) => this.jours.set(jours));
  readonly choisir = jasmine.createSpy('choisir').and.resolveTo();
  readonly ajouterUnFiltre = jasmine.createSpy('ajouterUnFiltre')
    .and.callFake((filtre: Filtre) => this.filtres.set([...this.filtres(), { ...filtre, valeur: filtre.valeur.trim() }]));
  readonly retirerLeFiltre = jasmine.createSpy('retirerLeFiltre')
    .and.callFake((rang: number) => this.filtres.set(this.filtres().filter((_, position) => position !== rang)));
  readonly trierPar = jasmine.createSpy('trierPar').and.callFake((colonne: string) => this.tri.set(triSuivant(this.tri(), colonne)));
  readonly adresseCsv = jasmine.createSpy('adresseCsv').and.callFake((code: string) => `/api/rapports/${code}/csv`);
  readonly enregistrerLaVue = jasmine.createSpy('enregistrerLaVue');
  readonly ouvrirLaVue = jasmine.createSpy('ouvrirLaVue').and.resolveTo();
  readonly supprimerLaVue = jasmine.createSpy('supprimerLaVue').and.resolveTo();
  readonly ouvrirLeDetail = jasmine.createSpy('ouvrirLeDetail');
  readonly fermerLeDetail = jasmine.createSpy('fermerLeDetail').and.callFake(() => this.detail.set(null));
}

const DELAIS: VueTypeRapport = {
  code: 'delais',
  titre: 'Délais des demandes',
  description: 'Délais entre réception et assignation.',
  colonnes: [
    { nom: 'service', description: 'Service demandé', type: 'texte' },
    { nom: 'territoire', description: 'Territoire', type: 'texte' },
    { nom: 'demandes', description: 'Nombre de demandes', type: 'entier' },
  ],
  dimensionsDuDetail: ['service', 'territoire'],
};

const VOLUMES: VueTypeRapport = {
  code: 'volumes', titre: 'Volumes', description: 'Volumes par mois.', colonnes: [{ nom: 'mois', description: 'Mois', type: 'texte' }],
};

const RAPPORT: VueRapport = {
  code: 'delais',
  titre: 'Délais des demandes',
  description: 'd',
  colonnes: ['service', 'territoire', 'demandes'],
  descriptionsColonnes: ['Service demandé', 'Territoire', 'Nombre de demandes'],
  lignes: [['Soins infirmiers', '', '2'], ['Aide à domicile', 'Nord', '5']],
  debut: '2026-10-01T00:00:00Z',
  fin: '2026-10-31T00:00:00Z',
  produitA: '2026-11-01T12:00:00Z',
  vide: false,
};

function vue(identifiant: string, changements: Partial<VueEnregistree> = {}): VueEnregistree {
  return {
    identifiant, nom: `Vue ${identifiant}`, codeRapport: 'delais', titreRapport: 'Délais des demandes', periodeJours: 90,
    codeTerritoire: null, filtres: [], triColonne: null, triSens: null, partage: 'PERSONNELLE', equipe: null,
    libelleEquipe: null, mienne: true, modifieeA: '2026-11-01T00:00:00Z', ...changements,
  };
}

/** Critère 11.2 (ADR-0034) : rapports filtrés, triés, enregistrés en vues, et le détail d'une ligne. */
describe('Rapports', () => {
  let service: ServiceRapportsDouble;
  let notifications: jasmine.SpyObj<Notifications>;

  beforeEach(() => {
    service = new ServiceRapportsDouble();
    notifications = jasmine.createSpyObj<Notifications>('Notifications', ['succes', 'erreur']);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ServiceRapports, useValue: service },
        { provide: Notifications, useValue: notifications },
      ],
    });
  });

  function connecter(roles: Role[]): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'u1', nomAffichage: 'Personne', etablissement: 'E1', nomEtablissement: 'Établissement', roles,
    });
  }

  async function stabiliser(fixture: ComponentFixture<Rapports>): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((fin) => setTimeout(fin));
    fixture.detectChanges();
  }

  async function monter(): Promise<ComponentFixture<Rapports>> {
    const fixture = TestBed.createComponent(Rapports);
    await stabiliser(fixture);
    return fixture;
  }

  async function monterAvecRapport(): Promise<ComponentFixture<Rapports>> {
    service.catalogue.set([DELAIS, VOLUMES]);
    service.rapport.set(RAPPORT);
    return monter();
  }

  function page(fixture: ComponentFixture<Rapports>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function annonce(fixture: ComponentFixture<Rapports>): string {
    return page(fixture).querySelector('[role="status"]')?.textContent ?? '';
  }

  function bouton(fixture: ComponentFixture<Rapports>, selecteur: string): HTMLButtonElement {
    return page(fixture).querySelector<HTMLButtonElement>(selecteur)!;
  }

  function saisir(fixture: ComponentFixture<Rapports>, selecteur: string, valeur: string): void {
    const champ = page(fixture).querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    // L'application détecte les changements après chaque saisie; l'essai le fait à sa place.
    fixture.detectChanges();
  }

  async function soumettre(fixture: ComponentFixture<Rapports>, selecteur: string): Promise<void> {
    page(fixture).querySelector<HTMLFormElement>(selecteur)!.dispatchEvent(new Event('submit'));
    await stabiliser(fixture);
  }

  it('charge catalogue et vues; sans droit de partage, ni équipes ni choix de partage', async () => {
    connecter(['ROLE_TS_INTERVENANT']);
    const fixture = await monter();
    expect(service.chargerLeCatalogue).toHaveBeenCalled();
    expect(service.chargerLesVues).toHaveBeenCalled();
    expect(service.mesEquipes).not.toHaveBeenCalled();
    expect(page(fixture).textContent).toContain('Catalogue indisponible');
    expect(page(fixture).textContent).toContain('Aucune vue enregistrée.');
    expect(page(fixture).textContent).toContain('Aucun rapport sélectionné');
    // La vue « Cibles » vit à /rapports/cibles : l'écran des rapports ne l'inclut plus.
    expect(page(fixture).querySelector('ts-cibles-d-indicateurs')).toBeNull();
  });

  it('période et catalogue : le choix courant est annoncé pressé, le clic part au service', async () => {
    service.catalogue.set([DELAIS, VOLUMES]);
    const fixture = await monter();
    const periodes = [...page(fixture).querySelectorAll<HTMLButtonElement>('[role="group"] button')];
    expect(periodes.map((b) => b.getAttribute('aria-pressed'))).toEqual(['false', 'true', 'false', 'false']);
    periodes[2].click();
    fixture.detectChanges();
    expect(service.changerLaPeriode).toHaveBeenCalledWith(90);
    expect(periodes[2].getAttribute('aria-pressed')).toBe('true');

    const cartes = [...page(fixture).querySelectorAll<HTMLButtonElement>('.catalogue button')];
    expect(cartes.map((c) => c.querySelector('strong')?.textContent)).toEqual(['Délais des demandes', 'Volumes']);
    cartes[1].click();
    expect(service.choisir).toHaveBeenCalledWith('volumes');
    service.rapport.set({ ...RAPPORT, code: 'volumes' });
    fixture.detectChanges();
    expect(cartes[1].getAttribute('aria-pressed')).toBe('true');
    expect(cartes[1].classList).toContain('actif');
  });

  it('pendant le chargement, un squelette tient la place du rapport', async () => {
    service.enChargement.set(true);
    const fixture = await monter();
    expect(page(fixture).querySelector('.squelette-tableau')).not.toBeNull();
  });

  it('montre le rapport : période, export CSV, tableau, dictionnaire des colonnes et bouton de détail', async () => {
    const fixture = await monterAvecRapport();
    const resultat = page(fixture).querySelector('section[aria-label="Résultat du rapport"]')!;
    expect(resultat.querySelector('h2')?.textContent).toBe('Délais des demandes');
    expect(resultat.querySelector('a')?.getAttribute('href')).toBe('/api/rapports/delais/csv');
    expect(resultat.querySelector('caption')?.textContent).toContain('Délais des demandes — 2 lignes.');
    expect([...resultat.querySelectorAll('thead th')].map((th) => th.textContent?.trim()))
      .toEqual(['service', 'territoire', 'demandes', 'Détail']);
    expect([...resultat.querySelectorAll('dd')].map((dd) => dd.textContent)).toEqual(['Service demandé', 'Territoire', 'Nombre de demandes']);
    const details = [...resultat.querySelectorAll<HTMLButtonElement>('tbody button')];
    expect(details.map((b) => b.getAttribute('aria-label')))
      .toEqual(['Voir le détail : Soins infirmiers · (vide)', 'Voir le détail : Aide à domicile · Nord']);
  });

  it('un rapport sans détail n’offre pas la colonne; un rapport vide le dit, filtres ou non', async () => {
    service.catalogue.set([VOLUMES]);
    service.rapport.set({ ...RAPPORT, code: 'volumes' });
    let fixture = await monter();
    expect([...page(fixture).querySelectorAll('thead th')].map((th) => th.textContent?.trim())).not.toContain('Détail');

    service.rapport.set({ ...RAPPORT, vide: true, lignes: [] });
    fixture.detectChanges();
    expect(page(fixture).querySelector('p.vide')?.textContent).toContain('Aucune donnée sur cette période.');
    service.filtres.set([{ colonne: 'service', operateur: 'EGAL', valeur: 'x' }]);
    fixture.detectChanges();
    expect(page(fixture).querySelector('p.vide')?.textContent).toContain('Aucune ligne ne correspond aux filtres.');
    fixture.destroy();

    // Un rapport hors catalogue n'a pas de type : ni détail, ni désignation.
    service.catalogue.set([]);
    service.rapport.set(RAPPORT);
    fixture = await monter();
    expect(page(fixture).querySelector('tbody button')).toBeNull();
  });

  it('trie par en-tête : croissant puis décroissant, état annoncé par aria-sort et indice', async () => {
    const fixture = await monterAvecRapport();
    const entete = () => page(fixture).querySelector('thead th')!;
    expect(entete().getAttribute('aria-sort')).toBe('none');
    entete().querySelector('button')!.click();
    fixture.detectChanges();
    expect(service.trierPar).toHaveBeenCalledWith('service');
    expect(entete().getAttribute('aria-sort')).toBe('ascending');
    expect(entete().querySelector('.tri__indice')?.textContent).toBe('▲');
    expect(annonce(fixture)).toBe('Rapport trié par service, ordre croissant.');
    entete().querySelector('button')!.click();
    fixture.detectChanges();
    expect(entete().getAttribute('aria-sort')).toBe('descending');
    expect(entete().querySelector('.tri__indice')?.textContent).toBe('▼');
    expect(annonce(fixture)).toBe('Rapport trié par service, ordre décroissant.');
  });

  it('filtre : comparaisons selon le type de colonne, valeur requise, filtre retiré', async () => {
    const fixture = await monterAvecRapport();
    const operateurs = () => [...page(fixture).querySelectorAll('#filtre-operateur option')].map((o) => o.textContent?.trim());
    // Colonne de texte par défaut (la première) : « contient » et « égal à » seulement.
    expect(operateurs()).toEqual(['contient', 'égal à']);
    expect(page(fixture).querySelector('#filtre-valeur')?.getAttribute('inputmode')).toBeNull();

    await soumettre(fixture, 'form.filtre');
    expect(notifications.erreur).toHaveBeenCalledWith('Choisissez une colonne et saisissez une valeur pour filtrer.');
    expect(service.ajouterUnFiltre).not.toHaveBeenCalled();

    saisir(fixture, '#filtre-colonne', 'demandes');
    await stabiliser(fixture);
    expect(operateurs()).toEqual(['contient', 'égal à', 'au moins', 'au plus']);
    expect(page(fixture).querySelector('#filtre-valeur')?.getAttribute('inputmode')).toBe('decimal');
    saisir(fixture, '#filtre-operateur', 'AU_MOINS');
    saisir(fixture, '#filtre-valeur', ' 3 ');
    await soumettre(fixture, 'form.filtre');
    expect(service.ajouterUnFiltre).toHaveBeenCalledWith({ colonne: 'demandes', operateur: 'AU_MOINS', valeur: ' 3 ' });
    expect(annonce(fixture)).toBe('Filtre ajouté : demandes au moins 3.');
    await fixture.whenStable();
    expect(page(fixture).querySelector<HTMLInputElement>('#filtre-valeur')?.value).toBe('');

    const retirer = bouton(fixture, 'ul[aria-label="Filtres appliqués"] button');
    expect(retirer.getAttribute('aria-label')).toBe('Retirer le filtre : demandes au moins 3');
    retirer.click();
    fixture.detectChanges();
    expect(service.retirerLeFiltre).toHaveBeenCalledWith(0);
    expect(annonce(fixture)).toBe('Filtre retiré.');
    expect(page(fixture).querySelector('ul[aria-label="Filtres appliqués"]')).toBeNull();
  });

  it('enregistre la vue : nom requis, partage à une équipe pour qui peut partager, refus du serveur sans annonce', async () => {
    connecter(['ROLE_TS_PILOTAGE']);
    service.mesEquipes.and.resolveTo([{ identifiant: 'eq-1', libelle: 'SAD Nord', active: true }]);
    const fixture = await monterAvecRapport();
    expect(service.mesEquipes).toHaveBeenCalled();
    expect([...page(fixture).querySelectorAll('#vue-partage option')].map((o) => o.textContent?.trim()))
      .toEqual(['Personne d\'autre', 'L\'équipe SAD Nord', 'Tout l\'établissement']);

    await soumettre(fixture, 'form.enregistrer');
    expect(notifications.erreur).toHaveBeenCalledWith('Donnez un nom à la vue pour l’enregistrer.');

    saisir(fixture, '#vue-nom', 'Délais du Nord');
    saisir(fixture, '#vue-partage', 'EQUIPE:eq-1');
    service.enregistrerLaVue.and.callFake(async (nom: string) => vue('v9', { nom }));
    await soumettre(fixture, 'form.enregistrer');
    expect(service.enregistrerLaVue).toHaveBeenCalledWith('Délais du Nord', 'EQUIPE' as Partage, 'eq-1');
    expect(notifications.succes).toHaveBeenCalledWith('Vue « Délais du Nord » enregistrée.');
    expect(annonce(fixture)).toBe('Vue « Délais du Nord » enregistrée.');
    expect(page(fixture).querySelector<HTMLInputElement>('#vue-nom')?.value).toBe('');

    saisir(fixture, '#vue-nom', 'Personnelle');
    saisir(fixture, '#vue-partage', 'PERSONNELLE');
    service.enregistrerLaVue.and.rejectWith(new Error('nom pris'));
    notifications.succes.calls.reset();
    await soumettre(fixture, 'form.enregistrer');
    expect(service.enregistrerLaVue).toHaveBeenCalledWith('Personnelle', 'PERSONNELLE' as Partage, null);
    expect(notifications.succes).not.toHaveBeenCalled();
  });

  it('liste les vues : partage en clair, ouverture, suppression des siennes seulement', async () => {
    service.vues.set([
      vue('v1'),
      vue('v2', { partage: 'EQUIPE', libelleEquipe: 'SAD Nord', mienne: false, filtres: [{ colonne: 'a', operateur: 'EGAL', valeur: 'b' }] }),
      vue('v3', { partage: 'ETABLISSEMENT' }),
      vue('v4', { partage: 'EQUIPE', libelleEquipe: null }),
    ]);
    const fixture = await monter();
    const textes = [...page(fixture).querySelectorAll('li.vue span')].map((s) => s.textContent?.trim());
    expect(textes).toEqual([
      'Délais des demandes · 90 jours · 0 filtre(s) · personnelle',
      'Délais des demandes · 90 jours · 1 filtre(s) · équipe SAD Nord · partagée avec vous',
      'Délais des demandes · 90 jours · 0 filtre(s) · tout l\'établissement',
      'Délais des demandes · 90 jours · 0 filtre(s) · équipe',
    ]);
    expect(page(fixture).querySelector('button[aria-label="Supprimer la vue Vue v2"]')).toBeNull();

    bouton(fixture, 'button[aria-label="Ouvrir la vue Vue v2"]').click();
    await stabiliser(fixture);
    expect(service.ouvrirLaVue).toHaveBeenCalledWith(jasmine.objectContaining({ identifiant: 'v2' }));
    expect(annonce(fixture)).toBe('Vue « Vue v2 » ouverte.');

    bouton(fixture, 'button[aria-label="Supprimer la vue Vue v1"]').click();
    await stabiliser(fixture);
    expect(service.supprimerLaVue).toHaveBeenCalledWith(jasmine.objectContaining({ identifiant: 'v1' }));
    expect(notifications.succes).toHaveBeenCalledWith('Vue « Vue v1 » supprimée.');

    service.supprimerLaVue.and.rejectWith(new Error('refus'));
    notifications.succes.calls.reset();
    bouton(fixture, 'button[aria-label="Supprimer la vue Vue v3"]').click();
    await stabiliser(fixture);
    expect(notifications.succes).not.toHaveBeenCalled();
    expect(annonce(fixture)).toBe('Vue « Vue v1 » supprimée.');
  });

  it('ouvre le détail d’une ligne sous le tableau, y porte le focus, et le referme', async () => {
    const fixture = await monterAvecRapport();
    const element = (lien: string, cellules: string[]) => ({ lien, cellules });
    service.ouvrirLeDetail.and.callFake(async () => service.detail.set({
      code: 'delais', titre: 'Délais des demandes', ligne: { service: 'Aide à domicile', territoire: '' },
      colonnes: [{ nom: 'usager', description: 'Usager', type: 'texte' }, { nom: 'jours', description: 'Jours', type: 'entier' }],
      elements: [element('/usagers/1', ['Usager Un', '4']), element('/usagers/2', ['Usager Deux', '7'])],
      tronque: true, debut: RAPPORT.debut, fin: RAPPORT.fin,
    }));
    bouton(fixture, 'button[aria-label="Voir le détail : Aide à domicile · Nord"]').click();
    await stabiliser(fixture);
    expect(service.ouvrirLeDetail).toHaveBeenCalledWith(['Aide à domicile', 'Nord', '5']);
    const detail = page(fixture).querySelector('section[aria-labelledby="titre-detail"]')!;
    expect(detail.querySelector('h2')?.textContent).toBe('Détail — Délais des demandes');
    expect(document.activeElement).toBe(detail.querySelector('h2'));
    expect(detail.querySelector('.periode')?.textContent).toBe('service : Aide à domicile · territoire : (vide) · 2 élément(s)');
    expect(detail.textContent).toContain('Seuls les 2 premiers éléments sont montrés');
    const lignes = [...detail.querySelectorAll('tbody tr')];
    expect(lignes[0].querySelector('a')?.getAttribute('href')).toBe('/usagers/1');
    expect(lignes[0].querySelectorAll('td')[1].textContent?.trim()).toBe('4');

    [...detail.querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim() === 'Fermer le détail')!.click();
    fixture.detectChanges();
    expect(service.fermerLeDetail).toHaveBeenCalled();
    expect(annonce(fixture)).toBe('Détail fermé.');
    expect(page(fixture).querySelector('section[aria-labelledby="titre-detail"]')).toBeNull();
  });

  it('US-618 : un détail anonyme (parc, journal) n’a pas de lien; ses éléments passent par la pagination', async () => {
    const fixture = await monterAvecRapport();
    const elements = Array.from({ length: 30 }, (_, rang) => ({ lien: null, cellules: [`SN-${rang}`, 'Tensiomètre'] }));
    service.detail.set({
      code: 'parc', titre: 'Parc', ligne: { famille: 'TENSIOMETRE' },
      colonnes: [{ nom: 'numero_de_serie', description: 'Numéro de série', type: 'texte' }, { nom: 'modele', description: 'Modèle', type: 'texte' }],
      elements, tronque: false, debut: RAPPORT.debut, fin: RAPPORT.fin,
    });
    fixture.detectChanges();
    const detail = page(fixture).querySelector('section[aria-labelledby="titre-detail"]')!;
    expect(detail.querySelector('tbody a')).toBeNull();
    expect(detail.querySelector('tbody td')?.textContent?.trim()).toBe('SN-0');
    expect(detail.querySelectorAll('tbody tr').length).toBeLessThan(30);
    expect(detail.querySelector('ts-pagination')).not.toBeNull();
  });

  it('un détail sans élément consultable le dit; un refus d’ouverture laisse le rapport tel quel', async () => {
    const fixture = await monterAvecRapport();
    service.detail.set({
      code: 'delais', titre: 'Délais', ligne: { service: 'x' }, colonnes: [], elements: [], tronque: false,
      debut: RAPPORT.debut, fin: RAPPORT.fin,
    });
    fixture.detectChanges();
    expect(page(fixture).textContent).toContain('Aucun élément que vous puissiez consulter derrière cette ligne.');
    expect(page(fixture).textContent).not.toContain('premiers éléments');

    service.detail.set(null);
    service.ouvrirLeDetail.and.rejectWith(new Error('refus'));
    bouton(fixture, 'tbody button').click();
    await stabiliser(fixture);
    expect(page(fixture).querySelector('section[aria-labelledby="titre-detail"]')).toBeNull();
    expect(page(fixture).querySelector('section[aria-label="Résultat du rapport"]')).not.toBeNull();
  });
});

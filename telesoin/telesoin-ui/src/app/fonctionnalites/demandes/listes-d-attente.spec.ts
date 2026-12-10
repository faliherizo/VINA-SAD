import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { ListesDAttente } from './listes-d-attente';
import { Inscription } from './service-demandes';

/**
 * Listes d'attente par service (critère 2.5) : rang du serveur, jours d'attente écrits, priorité changée et sortie
 * motivées, historique à la demande; vue de la page Demandes depuis US-574.
 */
describe('Listes d’attente', () => {
  let fixture: ComponentFixture<ListesDAttente>;
  let http: HttpTestingController;
  let permis: boolean;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const liste = urlApi('/api/demandes/listes-d-attente');
  const choix = (id: string, libelle: string) => ({ id, code: id, libelle, active: true });

  function inscription(identifiant: string, autres: Partial<Inscription> = {}): Inscription {
    return {
      identifiant,
      demande: 'd-' + identifiant,
      usager: 'u1',
      nomUsager: 'Arsenault, Gérard',
      service: choix('s1', 'Soins infirmiers'),
      priorite: choix('r1', 'Régulière'),
      urgente: false,
      equipe: { identifiant: 'e1', libelle: 'SAD Nord' },
      inscriteA: '2027-03-01T15:00:00Z',
      inscritePar: 'inf.roy',
      joursDAttente: 12,
      active: true,
      sortiePar: null,
      sortieA: null,
      motifDeSortie: null,
      ...autres,
    };
  }

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim() === texte)!;
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  async function servirLaListe(elements: Inscription[], total = elements.length, numeroPage = 0): Promise<void> {
    http.expectOne((r) => r.url === liste).flush({ elements, numeroPage, taillePage: 25, total });
    await stabiliser();
  }

  function creer(integree = false, listesEnPanne = false): void {
    TestBed.configureTestingModule({
      imports: [ListesDAttente],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => permis } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ListesDAttente);
    fixture.componentRef.setInput('integree', integree);
    fixture.detectChanges();
    if (listesEnPanne) {
      http.expectOne(urlApi('/api/referentiels/service-offert')).flush({}, { status: 500, statusText: 'Panne' });
      http.expectOne(urlApi('/api/referentiels/priorite-de-demande')).flush([]);
      return;
    }
    http.expectOne(urlApi('/api/referentiels/service-offert')).flush([choix('s1', 'Soins infirmiers')]);
    http.expectOne(urlApi('/api/referentiels/priorite-de-demande')).flush([choix('r2', 'Prioritaire')]);
  }

  beforeEach(() => (permis = true));
  afterEach(() => http.verify());

  it('seule, porte son titre; intégrée à la page Demandes, le laisse à la page', async () => {
    creer();
    await stabiliser();
    expect(racine().querySelector('h1')!.textContent).toContain("Listes d'attente");
    expect(racine().textContent).toContain("Choisissez un service pour voir sa liste d'attente.");
    TestBed.resetTestingModule();

    creer(true);
    await stabiliser();
    expect(racine().querySelector('h1')).toBeNull();
    expect(racine().querySelector('h2')!.textContent).toContain('Liste du service');
  });

  it('lit la liste d’un service, dans l’ordre du serveur, jours d’attente écrits, et la page suivante à la place de la première (ADR-0205)', async () => {
    creer(true);
    await stabiliser();
    saisir('#liste-service', 's1', 'change');
    await servirLaListe([inscription('i1', { urgente: true }), inscription('i2')], 30);
    expect(racine().textContent).toContain('30 demande(s) en attente.');
    const lignes = racine().querySelectorAll('.liste > li');
    expect(lignes[0].textContent).toContain('1.');
    expect(lignes[0].textContent).toContain('Urgente');
    expect(lignes[1].textContent).toContain("12 jour(s) d'attente");
    expect(lignes[0].querySelector('a')!.getAttribute('href')).toBe('/demandes/d-i1');

    bouton('Suivante').click();
    const suivante = http.expectOne((r) => r.url === liste);
    expect(suivante.request.params.get('page')).toBe('1');
    expect(suivante.request.params.get('taille')).toBe('10');
    suivante.flush({ elements: [inscription('i3')], numeroPage: 1, taillePage: 10, total: 30 });
    await stabiliser();
    expect(racine().querySelectorAll('.liste > li').length).withContext('la page suivante remplace la première').toBe(1);

    saisir('#liste-service', '', 'change');
    await stabiliser();
    expect(racine().querySelector('.liste')).toBeNull();
  });

  it('déplie et replie l’historique des priorités; une panne n’ouvre rien', async () => {
    creer(true);
    await stabiliser();
    saisir('#liste-service', 's1', 'change');
    await servirLaListe([inscription('i1')]);

    bouton('Historique').click();
    http.expectOne(urlApi('/api/demandes/listes-d-attente/i1/historique')).flush([
      { avant: null, apres: choix('r1', 'Régulière'), auteur: 'inf.roy', survenuA: '2027-03-01T15:00:00Z', motif: null },
      { avant: choix('r1', 'Régulière'), apres: choix('r2', 'Prioritaire'), auteur: 'inf.roy', survenuA: '2027-03-02T15:00:00Z', motif: 'Chute' },
    ]);
    await stabiliser();
    const historique = racine().querySelector('.commentaires')!;
    expect(historique.textContent).toContain('Inscription à Régulière');
    expect(historique.textContent).toContain('Régulière → Prioritaire');
    expect(historique.textContent).toContain(': Chute');
    expect(bouton('Historique').getAttribute('aria-expanded')).toBe('true');

    bouton('Historique').click();
    fixture.detectChanges();
    expect(racine().querySelector('.commentaires')).toBeNull();

    bouton('Historique').click();
    http.expectOne(urlApi('/api/demandes/listes-d-attente/i1/historique')).flush({}, { status: 500, statusText: 'Panne' });
    await stabiliser();
    expect(racine().querySelector('.commentaires')).toBeNull();
  });

  it('change la priorité et sort de la liste avec un motif, puis relit; un refus garde le formulaire', async () => {
    creer(true);
    await stabiliser();
    saisir('#liste-service', 's1', 'change');
    await servirLaListe([inscription('i1')]);

    bouton('Changer la priorité').click();
    await stabiliser();
    saisir('#priorite-i1', 'r2', 'change');
    saisir('#motif-priorite-i1', 'Chute');
    bouton('Enregistrer la priorité').click();
    const refusee = http.expectOne(urlApi('/api/demandes/listes-d-attente/i1/priorite'));
    expect(refusee.request.body).toEqual({ priorite: 'r2', motif: 'Chute' });
    refusee.flush({}, { status: 422, statusText: 'Refusé' });
    await stabiliser();
    expect(racine().querySelector('#priorite-i1')).not.toBeNull();

    bouton('Enregistrer la priorité').click();
    http.expectOne(urlApi('/api/demandes/listes-d-attente/i1/priorite')).flush(inscription('i1'));
    await stabiliser();
    await servirLaListe([inscription('i1')]);
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('Priorité de Arsenault, Gérard changée.');
    expect(racine().querySelector('#priorite-i1')).toBeNull();

    bouton('Sortir de la liste').click();
    fixture.detectChanges();
    expect(racine().querySelector('#motif-sortie-i1')).not.toBeNull();
    bouton('Sortir de la liste').click();
    fixture.detectChanges();
    expect(racine().querySelector('#motif-sortie-i1')).toBeNull();
  });

  it('confirme la sortie, relit la liste, et « Annuler » referme le formulaire', async () => {
    creer(true);
    await stabiliser();
    saisir('#liste-service', 's1', 'change');
    await servirLaListe([inscription('i1')]);
    bouton('Sortir de la liste').click();
    fixture.detectChanges();
    bouton('Annuler').click();
    fixture.detectChanges();
    expect(racine().querySelector('#motif-sortie-i1')).toBeNull();

    bouton('Sortir de la liste').click();
    await stabiliser();
    bouton('Confirmer la sortie').click();
    http.expectOne(urlApi('/api/demandes/listes-d-attente/i1/sortie')).flush(inscription('i1', { active: false }));
    await stabiliser();
    await servirLaListe([]);
    expect(racine().textContent).toContain("Aucune demande n'attend pour ce service.");
  });

  it('sans le droit de gérer, n’offre que l’historique; une liste en panne ne laisse rien à paginer', async () => {
    permis = false;
    creer(true, true);
    await stabiliser();
    expect(racine().querySelectorAll('#liste-service option').length).toBe(1);
    TestBed.resetTestingModule();

    creer(true);
    await stabiliser();
    saisir('#liste-service', 's1', 'change');
    http.expectOne((r) => r.url === liste).flush({}, { status: 500, statusText: 'Panne' });
    await stabiliser();
    expect(bouton('Changer la priorité')).toBeUndefined();
    expect(bouton("Afficher plus d'inscriptions")).toBeUndefined();
  });
});

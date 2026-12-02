import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { ReceptionDeDemande } from './reception-de-demande';

/**
 * Réception d'une demande (critères 2.1 et 3.1, US-574, maquette E02) : dans le flux, le registre d'abord, le
 * territoire choisi dans la liste de l'établissement; un refus garde la saisie.
 */
describe('Réception d’une demande', () => {
  let fixture: ComponentFixture<ReceptionDeDemande>;
  let http: HttpTestingController;
  let recues: string[];
  let fermetures: number;
  const racine = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const choix = (id: string, libelle: string) => ({ id, code: id.toUpperCase(), libelle, active: true });

  async function stabiliser(): Promise<void> {
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function saisir(selecteur: string, valeur: string, evenement = 'input'): void {
    const champ = racine().querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(evenement));
    fixture.detectChanges();
  }

  function bouton(texte: string): HTMLButtonElement {
    return Array.from(racine().querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.trim() === texte)!;
  }

  function creer(): void {
    TestBed.configureTestingModule({
      imports: [ReceptionDeDemande],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ReceptionDeDemande);
    recues = [];
    fermetures = 0;
    fixture.componentInstance.recue.subscribe((nom) => recues.push(nom));
    fixture.componentInstance.fermee.subscribe(() => (fermetures += 1));
    fixture.detectChanges();
  }

  function servirLesListes(): void {
    http.expectOne(urlApi('/api/referentiels/service-offert')).flush([choix('s1', 'Soins infirmiers')]);
    http.expectOne(urlApi('/api/referentiels/programme')).flush([choix('g1', 'SAPA')]);
    http.expectOne(urlApi('/api/referentiels/provenance-de-demande')).flush([choix('p1', 'Centre hospitalier')]);
    http.expectOne(urlApi('/api/referentiels/priorite-de-demande')).flush([choix('r1', 'Urgente')]);
    http.expectOne(urlApi('/api/organisation/equipes')).flush([
      { identifiant: 'e1', codePointDeService: 'C', libelle: 'SAD Nord', membres: [], active: true },
      { identifiant: 'e2', codePointDeService: 'C', libelle: 'Dissoute', membres: [], active: false },
    ]);
    http.expectOne(urlApi('/api/organisation/territoires')).flush([
      { code: 'GASPE', libelle: 'RLS de La Côte-de-Gaspé', pointsDeService: 1, actif: true },
      { code: 'ROCHER', libelle: 'RLS du Rocher-Percé', pointsDeService: 0, actif: false },
    ]);
  }

  afterEach(() => http.verify());

  it('s’ouvre sur le nom de l’usager, avec les seules équipes et les seuls territoires actifs', async () => {
    creer();
    servirLesListes();
    await stabiliser();
    await stabiliser();

    expect(document.activeElement?.id).toBe('reception-nom');
    expect(racine().querySelector('h2')!.textContent).toContain('Recevoir une demande');
    const territoires = Array.from(racine().querySelectorAll<HTMLOptionElement>('#reception-territoire option')).map((o) => o.textContent?.trim());
    expect(territoires).toEqual(["— Celui de l'usager —", 'RLS de La Côte-de-Gaspé']);
    expect(racine().querySelectorAll('#reception-equipe option').length).toBe(2);
  });

  it('cherche l’usager au registre d’abord, et mène à l’inscription s’il n’y est pas (critère 3.1)', async () => {
    creer();
    servirLesListes();
    await stabiliser();

    bouton("Chercher l'usager").click();
    fixture.detectChanges();
    http.expectNone((r) => r.url === urlApi('/api/registre-usagers/recherche'));

    saisir('#reception-nom', 'Inconnu');
    bouton("Chercher l'usager").click();
    http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche')).flush({ elements: [], numeroPage: 0, taillePage: 10, total: 0 });
    await stabiliser();
    expect(racine().querySelector('[role="note"]')!.textContent).toContain('Aucun usager du registre');
    expect(racine().querySelector('[role="note"] a')!.getAttribute('href')).toBe('/registre-usagers');
    expect(racine().querySelector('[role="status"]')!.textContent).toContain('0 usager(s) trouvé(s).');

    saisir('#reception-nom', 'Arsenault');
    bouton("Chercher l'usager").click();
    const recherche = http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche'));
    expect(recherche.request.params.get('nom')).toBe('Arsenault');
    recherche.flush({ elements: [{ identifiant: 'u1', nomAffichage: 'Arsenault, Gérard', namFormate: 'ARSG 4803 1212' }], numeroPage: 0, taillePage: 10, total: 1 });
    await stabiliser();
    await stabiliser();
    expect(racine().querySelector('[role="note"]')).toBeNull();
    expect(racine().querySelector<HTMLSelectElement>('#reception-usager')!.value).toBe('u1');

    saisir('#reception-nom', 'Panne');
    bouton("Chercher l'usager").click();
    http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche')).flush({}, { status: 500, statusText: 'Panne' });
    await stabiliser();
    expect(racine().querySelectorAll('#reception-usager option').length).toBe(1);
  });

  it('enregistre la demande avec le territoire choisi; un refus garde la saisie', async () => {
    creer();
    servirLesListes();
    await stabiliser();
    saisir('#reception-nom', 'Arsenault');
    bouton("Chercher l'usager").click();
    http.expectOne((r) => r.url === urlApi('/api/registre-usagers/recherche')).flush({ elements: [{ identifiant: 'u1', nomAffichage: 'Arsenault, Gérard', namFormate: 'ARSG 4803 1212' }], numeroPage: 0, taillePage: 10, total: 1 });
    await stabiliser();
    await stabiliser();
    saisir('#reception-service', 's1', 'change');
    saisir('#reception-provenance', 'p1', 'change');
    saisir('#reception-priorite', 'r1', 'change');
    saisir('#reception-equipe', 'e1', 'change');
    saisir('#reception-territoire', 'GASPE', 'change');
    saisir('#reception-objet', 'Soins de plaie');

    bouton('Enregistrer la demande').click();
    const refusee = http.expectOne(urlApi('/api/demandes'));
    expect(refusee.request.body).toEqual(jasmine.objectContaining({ usager: 'u1', territoire: 'GASPE', programme: null, recueA: null }));
    refusee.flush({}, { status: 422, statusText: 'Refusé' });
    await stabiliser();
    expect(recues).toEqual([]);
    expect(racine().querySelector<HTMLTextAreaElement>('#reception-objet')!.value).toBe('Soins de plaie');

    bouton('Enregistrer la demande').click();
    http.expectOne(urlApi('/api/demandes')).flush({ nomUsager: 'Arsenault, Gérard' });
    await stabiliser();
    expect(recues).toEqual(['Arsenault, Gérard']);
  });

  it('« Annuler » referme sans rien enregistrer', async () => {
    creer();
    servirLesListes();
    await stabiliser();
    bouton('Annuler').click();
    expect(fermetures).toBe(1);
  });

  it('ne s’ouvre pas sur des listes vides : une panne referme le formulaire', async () => {
    creer();
    http.expectOne(urlApi('/api/referentiels/service-offert')).flush({}, { status: 500, statusText: 'Panne' });
    http.match(() => true).forEach((requete) => requete.flush([]));
    await stabiliser();
    expect(fermetures).toBe(1);
    expect(racine().querySelector('form')).toBeNull();
  });
});

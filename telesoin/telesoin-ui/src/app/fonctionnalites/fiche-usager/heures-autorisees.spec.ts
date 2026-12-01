import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { HeuresAutorisees } from './heures-autorisees';
import { AutorisationDHeures, HeuresAutorisees as VueDesHeures } from './service-heures-autorisees';

/**
 * Addenda 1, Q27 (ADR-0174) : les heures autorisées CES/AAD au dossier, lues avec leur historique, inscrites ou
 * remplacées sous les droits de la fiche; aucune heure effectuée n'est montrée ni demandée.
 */
describe('Heures autorisées CES/AAD au dossier', () => {
  let http: HttpTestingController;
  let permis: boolean;
  let succes: jasmine.Spy;

  const ADRESSE = urlApi('/api/registre-usagers/u-1/heures-autorisees');
  const SERVICES = urlApi('/api/referentiels/service-offert');
  const AIDE = { id: 's-aide', code: 'AIDE_A_DOMICILE', libelle: 'Aide à domicile', active: true };
  const SOINS = { id: 's-soins', code: 'SOINS_INFIRMIERS', libelle: 'Soins infirmiers', active: true };

  function autorisation(identifiant: string, valeurs: Partial<AutorisationDHeures>): AutorisationDHeures {
    return {
      identifiant, heures: 12, periodicite: 'SEMAINE', service: AIDE, du: '2026-01-05', decideeLe: '2026-01-02',
      etat: 'EN_VIGUEUR', inscritePar: 'inf.tremblay', inscriteLe: '2026-01-05T14:00:00Z', ...valeurs,
    };
  }

  const EN_VIGUEUR = autorisation('a-2', { heures: 15, besoins: 'Aide au bain', reference: 'D-2026-118',
    remplace: 'a-1', du: '2026-03-01' });
  const HISTOIRE: VueDesHeures = {
    usager: 'u-1',
    enVigueur: [EN_VIGUEUR],
    historique: [
      autorisation('a-4', { heures: 40, periodicite: 'MOIS', service: SOINS, du: '2026-12-01', etat: 'A_VENIR' }),
      EN_VIGUEUR,
      autorisation('a-3', { heures: 4.5, du: '2026-01-05', au: '2026-06-30', etat: 'ECHUE' }),
      autorisation('a-1', { etat: 'REMPLACEE', remplaceePar: 'a-2' }),
    ],
  };
  const VIDE: VueDesHeures = { usager: 'u-1', enVigueur: [], historique: [] };

  function monter(): ComponentFixture<HeuresAutorisees> {
    const fixture = TestBed.createComponent(HeuresAutorisees);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.detectChanges();
    return fixture;
  }

  async function stable(fixture: ComponentFixture<HeuresAutorisees>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function page(fixture: ComponentFixture<HeuresAutorisees>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function boutons(fixture: ComponentFixture<HeuresAutorisees>, texte: string): HTMLButtonElement[] {
    return [...page(fixture).querySelectorAll('button')].filter((un) => un.textContent?.trim() === texte);
  }

  function saisir(fixture: ComponentFixture<HeuresAutorisees>, selecteur: string, valeur: string): void {
    const champ = page(fixture).querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event(champ instanceof HTMLSelectElement ? 'change' : 'input'));
    fixture.detectChanges();
  }

  async function lu(fixture: ComponentFixture<HeuresAutorisees>, vue: VueDesHeures): Promise<void> {
    http.expectOne(ADRESSE).flush(vue);
    await stable(fixture);
  }

  async function ouvrir(fixture: ComponentFixture<HeuresAutorisees>, bouton: HTMLButtonElement,
                        services: object[] | null = [AIDE, SOINS]): Promise<void> {
    bouton.click();
    const requete = http.expectOne(SERVICES);
    if (services) {
      requete.flush(services);
    } else {
      requete.flush('indisponible', { status: 503, statusText: 'Service Unavailable' });
    }
    await stable(fixture);
  }

  beforeEach(() => {
    permis = true;
    succes = jasmine.createSpy('succes');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ContexteUtilisateur, useValue: { possedeLaPermission: () => permis } },
        { provide: Notifications, useValue: { succes } }],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('montre l’historique : à venir, en vigueur, échue, remplacée, avec la décision et l’auteur', async () => {
    const fixture = monter();
    await lu(fixture, HISTOIRE);

    const lignes = [...page(fixture).querySelectorAll('li')].map((ligne) => ligne.textContent ?? '');
    expect(lignes[0]).toContain('40 h par mois — Soins infirmiers');
    expect(lignes[0]).toContain('À venir');
    expect(lignes[1]).toContain('15 h par semaine — Aide à domicile');
    expect(lignes[1]).toContain('En vigueur');
    expect(lignes[1]).toContain('Aide au bain');
    expect(lignes[1]).toContain('Décision D-2026-118 du');
    expect(lignes[1]).toContain('Depuis le');
    expect(lignes[2]).toContain('4,5 h par semaine');
    expect(lignes[2]).toContain('Échue');
    expect(lignes[2]).toMatch(/Du .+ au .+/);
    expect(lignes[3]).toContain('Remplacée par une décision plus récente');
    expect(lignes[3]).toContain('Décision du');
    expect(lignes[3]).toContain('Inscrite par inf.tremblay');
    expect(page(fixture).textContent).not.toContain("Aucune heure autorisée n'est en vigueur");
    expect(boutons(fixture, 'Remplacer').length).withContext('la remplacée ne se remplace plus').toBe(3);
    expect(page(fixture).textContent).toContain('ni importées ni versées à I-CLSC');
  });

  it('sans autorisation : le dit; sans droit de modifier la fiche : aucun bouton', async () => {
    permis = false;
    const fixture = monter();
    await lu(fixture, VIDE);

    expect(page(fixture).textContent).toContain("Aucune heure autorisée n'est en vigueur au dossier.");
    expect(page(fixture).querySelector('ul')).toBeNull();
    expect(boutons(fixture, 'Inscrire des heures autorisées').length).toBe(0);
  });

  it('une lecture refusée se dit, sans rien montrer d’autre', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush('refus', { status: 404, statusText: 'Not Found' });
    await stable(fixture);

    expect(page(fixture).textContent).toContain('Les heures autorisées ne peuvent pas être lues pour le moment.');
    await ouvrir(fixture, boutons(fixture, 'Inscrire des heures autorisées')[0], [AIDE]);
    const options = [...page(fixture).querySelectorAll<HTMLOptionElement>('#heures-service option')]
      .map((une) => une.value);
    expect(options).withContext('sans historique lu, les services actifs seuls').toEqual(['', 's-aide']);
  });

  it('refuse une saisie incomplète, puis inscrit les heures et l’annonce', async () => {
    const fixture = monter();
    await lu(fixture, VIDE);
    await ouvrir(fixture, boutons(fixture, 'Inscrire des heures autorisées')[0]);

    expect(page(fixture).querySelector('#titre-saisie-heures')?.textContent).toContain('Inscrire des heures autorisées');
    boutons(fixture, 'Enregistrer les heures autorisées')[0].click();
    await stable(fixture);
    expect(page(fixture).querySelector('[role="alert"]')?.textContent)
      .toContain("Indiquez le nombre d'heures, le service visé");

    saisir(fixture, '#heures-nombre', '12');
    saisir(fixture, '#heures-periodicite', 'MOIS');
    saisir(fixture, '#heures-service', 's-soins');
    saisir(fixture, '#heures-du', '2026-11-02');
    saisir(fixture, '#heures-au', '2027-05-31');
    saisir(fixture, '#heures-decidee-le', '2026-10-28');
    saisir(fixture, '#heures-reference', 'D-1');
    saisir(fixture, '#heures-besoins', 'Repas');
    await stable(fixture);
    boutons(fixture, 'Enregistrer les heures autorisées')[0].click();
    const requete = http.expectOne(ADRESSE);
    expect(requete.request.body).toEqual({ heures: '12', periodicite: 'MOIS', service: 's-soins', besoins: 'Repas',
      du: '2026-11-02', au: '2027-05-31', decideeLe: '2026-10-28', reference: 'D-1', remplace: null });
    requete.flush(HISTOIRE);
    await stable(fixture);

    expect(succes).toHaveBeenCalledWith('Heures autorisées inscrites : 40 h par mois — Soins infirmiers.');
    expect(page(fixture).querySelector('form')).toBeNull();
  });

  it('remplacer reprend l’autorisation; un refus du serveur garde le formulaire; annuler le ferme', async () => {
    const fixture = monter();
    await lu(fixture, HISTOIRE);
    await ouvrir(fixture, boutons(fixture, 'Remplacer')[1], null);

    expect(boutons(fixture, 'Remplacer').length).withContext('rien ne se remplace pendant une saisie').toBe(0);
    expect(page(fixture).querySelector('#titre-saisie-heures')?.textContent)
      .toContain("Remplacer l'autorisation de 15 h par semaine (Aide à domicile)");
    const options = [...page(fixture).querySelectorAll<HTMLOptionElement>('#heures-service option')]
      .map((une) => une.value);
    expect(options).withContext('sans liste, les services retenus à l’historique').toEqual(['', 's-soins', 's-aide']);
    saisir(fixture, '#heures-du', '2026-12-01');
    saisir(fixture, '#heures-decidee-le', '2026-11-20');
    saisir(fixture, '#heures-nombre', '');
    await stable(fixture);
    boutons(fixture, 'Enregistrer les heures autorisées')[0].click();
    await stable(fixture);
    expect(page(fixture).querySelector('[role="alert"]')).withContext('un nombre effacé manque').not.toBeNull();
    saisir(fixture, '#heures-nombre', '15');
    await stable(fixture);
    boutons(fixture, 'Enregistrer les heures autorisées')[0].click();
    const requete = http.expectOne(ADRESSE);
    expect(requete.request.body.remplace).toBe('a-2');
    expect(requete.request.body.heures).toBe('15');
    expect(requete.request.body.besoins).toBe('Aide au bain');
    requete.flush({ message: 'refus' }, { status: 422, statusText: 'Unprocessable Entity' });
    await stable(fixture);
    expect(page(fixture).querySelector('form')).not.toBeNull();
    expect(succes).not.toHaveBeenCalled();

    boutons(fixture, 'Annuler')[0].click();
    fixture.detectChanges();
    expect(page(fixture).querySelector('form')).toBeNull();
    expect(boutons(fixture, 'Remplacer').length).toBe(3);
  });

  it('une réponse sans historique s’annonce sans quantité; enregistrer sans formulaire ne fait rien', async () => {
    const fixture = monter();
    await lu(fixture, VIDE);
    await ouvrir(fixture, boutons(fixture, 'Inscrire des heures autorisées')[0], [AIDE]);
    const composant = fixture.componentInstance as unknown as { enregistrer(): Promise<void>;
      saisie: () => object | null };
    saisir(fixture, '#heures-nombre', '3');
    saisir(fixture, '#heures-service', 's-aide');
    saisir(fixture, '#heures-du', '2026-11-02');
    saisir(fixture, '#heures-decidee-le', '2026-10-28');
    await stable(fixture);
    const enregistrement = composant.enregistrer();
    http.expectOne(ADRESSE).flush(VIDE);
    await enregistrement;
    expect(succes).toHaveBeenCalledWith('Heures autorisées inscrites : .');
    expect(composant.saisie()).toBeNull();
    await composant.enregistrer();
  });

  it('les services déjà chargés ne se relisent pas à la saisie suivante', async () => {
    const fixture = monter();
    await lu(fixture, VIDE);
    await ouvrir(fixture, boutons(fixture, 'Inscrire des heures autorisées')[0]);
    boutons(fixture, 'Annuler')[0].click();
    fixture.detectChanges();
    boutons(fixture, 'Inscrire des heures autorisées')[0].click();
    await stable(fixture);
    http.expectNone(SERVICES);
    expect(page(fixture).querySelectorAll('#heures-service option').length).toBe(3);
  });
});

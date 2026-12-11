import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ParametresLocaux } from './parametres-locaux';

/**
 * Écran « Paramètres par territoire » (critère 1.3, ADR-0024; US-613, ADR-0214) : chaque paramètre nommé par son
 * libellé, chaque valeur à choix dite en mots et saisie dans une liste, une valeur entière dans un champ borné.
 */
describe('Écran des paramètres par territoire', () => {
  let fixture: ComponentFixture<ParametresLocaux>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const racine = urlApi('/api/organisation/parametres-locaux');
  const gravite = {
    cle: 'conflitChevauchement', type: 'string', obligatoire: true, defaut: 'AVERTISSEMENT', minimum: null,
    maximum: null, choix: ['AVERTISSEMENT', 'BLOCAGE'], libelle: 'Conflit de planification : interventions qui se chevauchent',
  };
  const tolerance = {
    cle: 'routeToleranceDEcartMinutes', type: 'integer', obligatoire: true, defaut: '15', minimum: 0, maximum: 240,
    choix: [], libelle: 'routeToleranceDEcartMinutes',
  };
  const cible = {
    cle: 'chargeDeCasCibleParIntervenant', type: 'integer', obligatoire: true, defaut: '0', minimum: 0, maximum: 500,
    choix: [],
  };
  const unite = {
    niveau: 'UNITE', code: 'CLSC-PAB', libelle: 'CLSC de Paspébiac', actif: true,
    valeurs: [
      { cle: 'conflitChevauchement', valeur: 'BLOCAGE', niveau: 'UNITE', codeSource: 'CLSC-PAB' },
      { cle: 'routeToleranceDEcartMinutes', valeur: '30', niveau: 'TERRITOIRE', codeSource: 'GASPE' },
    ],
    historique: [{ cle: 'conflitChevauchement', valeur: 'BLOCAGE', effectifDu: '2026-12-11', auteur: 'admin',
      saisieA: '2026-12-11T15:00:00Z' }],
    unites: [],
  };
  const planification = {
    module: 'planification',
    champs: [gravite, tolerance],
    etablissement: [
      { cle: 'conflitChevauchement', valeur: 'AVERTISSEMENT', niveau: 'DEFAUT', codeSource: '' },
      { cle: 'routeToleranceDEcartMinutes', valeur: '15', niveau: 'ETABLISSEMENT', codeSource: '' },
    ],
    territoires: [
      {
        niveau: 'TERRITOIRE', code: 'GASPE', libelle: 'La Côte-de-Gaspé', actif: true,
        valeurs: [
          { cle: 'conflitChevauchement', valeur: 'NOUVELLE', niveau: 'TERRITOIRE', codeSource: 'GASPE' },
          { cle: 'routeToleranceDEcartMinutes', valeur: '30', niveau: 'TERRITOIRE', codeSource: 'GASPE' },
        ],
        historique: [],
        unites: [unite],
      },
      {
        niveau: 'TERRITOIRE', code: 'BAS', libelle: 'Le Bas-Saint-Laurent', actif: false,
        valeurs: [], historique: [], unites: [],
      },
    ],
  };
  const usager = {
    module: 'usager', champs: [cible],
    etablissement: [{ cle: 'chargeDeCasCibleParIntervenant', valeur: '0', niveau: 'DEFAUT', codeSource: '' }],
    territoires: [],
  };

  async function charger(reponse: object[] = [planification, usager]): Promise<void> {
    await fixture.whenStable();
    http.match(racine).forEach((r) => r.flush(reponse));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function page(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function texte(): string {
    return page().textContent?.replace(/\s+/g, ' ') ?? '';
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [ParametresLocaux],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ParametresLocaux);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await charger();
  });

  afterEach(() => http.verify());

  it('nomme chaque paramètre par le libellé du serveur, sinon par celui de l’écran, sinon par sa clé', () => {
    const titres = Array.from(page().querySelectorAll('h2')).map((titre) => titre.textContent?.trim());
    expect(titres).toEqual([
      'Conflit de planification : interventions qui se chevauchent',
      'routeToleranceDEcartMinutes',
      'Charge de cas cible par intervenant (0 : aucune cible)',
    ]);
  });

  it('dit une gravité en mots, et sa provenance, à chaque lieu', () => {
    expect(texte()).toContain('Établissement : Avertissement (défaut du module).');
    expect(texte()).toContain('Vaut Blocage (fixée pour l’unité)');
    expect(texte()).toContain('Vaut NOUVELLE (fixée pour le territoire GASPE)');
    expect(texte()).toContain('Établissement : 15 (valeur de l’établissement). De 0 à 240.');
    expect(texte()).toContain('Désactivé');
    expect(texte()).toContain('Historique de CLSC de Paspébiac (1)');
  });

  it('un lieu désactivé ne s’offre pas à la saisie', () => {
    const boutons = Array.from(page().querySelectorAll<HTMLButtonElement>('button'))
      .map((bouton) => bouton.getAttribute('aria-label'));
    expect(boutons).toContain('Modifier la valeur pour La Côte-de-Gaspé');
    expect(boutons).not.toContain('Modifier la valeur pour Le Bas-Saint-Laurent');
  });

  it('une gravité se choisit dans une liste nommée, une tolérance dans un champ borné; rouvrir referme', () => {
    ecran['ouvrir'](planification as never, gravite as never, unite as never);
    fixture.detectChanges();
    const liste = page().querySelector<HTMLSelectElement>('select')!;
    expect(page().querySelector(`label[for="${liste.id}"]`)?.textContent).toBe('Valeur pour CLSC de Paspébiac');
    expect(liste.required).toBeTrue();
    expect(Array.from(liste.options).map((option) => option.textContent?.trim()))
      .toEqual(['— Choisissez —', 'Avertissement', 'Blocage']);

    ecran['ouvrir'](planification as never, tolerance as never, unite as never);
    fixture.detectChanges();
    expect(page().querySelector('select')).toBeNull();
    const saisie = page().querySelector<HTMLInputElement>('input[type="number"]')!;
    expect(saisie.min).toBe('0');
    expect(saisie.max).toBe('240');

    ecran['ouvrir'](planification as never, tolerance as never, unite as never);
    fixture.detectChanges();
    expect(page().querySelector('form')).toBeNull();
  });

  it('enregistre la valeur choisie, puis le retour à la valeur héritée, et le dit', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    ecran['ouvrir'](planification as never, gravite as never, unite as never);
    const fixe = ecran['enregistrer'](planification as never, gravite as never, unite as never,
      'BLOCAGE' as never) as Promise<void>;
    const requete = http.expectOne((r) => r.method === 'PUT');
    expect(requete.request.url).toBe(`${racine}/planification/conflitChevauchement`);
    expect(requete.request.body).toEqual({ niveau: 'UNITE', code: 'CLSC-PAB', valeur: 'BLOCAGE', effectifDu: null });
    requete.flush({});
    await charger();
    await fixe;
    expect(succes).toHaveBeenCalledWith('Paramètre enregistré', 'CLSC de Paspébiac : BLOCAGE à partir du jour même.');
    expect(page().querySelector('form')).toBeNull();

    ecran['ouvrir'](planification as never, gravite as never, unite as never);
    (ecran as unknown as { saisie: { du: string } }).saisie.du = '2027-01-01';
    const retour = ecran['enregistrer'](planification as never, gravite as never, unite as never,
      '' as never) as Promise<void>;
    const deuxieme = http.expectOne((r) => r.method === 'PUT');
    expect(deuxieme.request.body).toEqual({ niveau: 'UNITE', code: 'CLSC-PAB', valeur: null, effectifDu: '2027-01-01' });
    deuxieme.flush({});
    await charger();
    await retour;
    expect(succes).toHaveBeenCalledWith('Paramètre enregistré', 'CLSC de Paspébiac revient à la valeur héritée.');
  });

  it('un refus du serveur laisse le formulaire ouvert, sans recharger', async () => {
    ecran['ouvrir'](planification as never, tolerance as never, unite as never);
    const refus = ecran['enregistrer'](planification as never, tolerance as never, unite as never,
      '999' as never) as Promise<void>;
    http.expectOne((r) => r.method === 'PUT').flush({}, { status: 422, statusText: 'Refus' });
    await refus;
    http.expectNone(racine);
    fixture.detectChanges();
    expect(page().querySelector('input[type="number"]')).not.toBeNull();
  });

  it('une panne de lecture le dit, et une valeur absente ne se dit pas', async () => {
    const vide = TestBed.createComponent(ParametresLocaux);
    vide.detectChanges();
    await vide.whenStable();
    http.expectOne(racine).flush('panne', { status: 503, statusText: 'Indisponible' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    vide.detectChanges();
    expect((vide.nativeElement as HTMLElement).textContent).toContain('Aucun paramètre ne se règle par lieu pour vos modules.');
    expect(ecran['lisible'](gravite as never, undefined as never)).toBe('');
    expect(ecran['lisible'](gravite as never, null as never)).toBe('');
    expect(ecran['lisible'](tolerance as never, '12' as never)).toBe('12');
    expect(ecran['provenanceDe']([] as never, 'inconnu' as never)).toBe('');
    expect(ecran['bornes']({ ...tolerance, minimum: null } as never)).toBe('');
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { CiblesDeSanteQuebec } from './cibles-d-indicateurs';
import { CiblesDIndicateurs, RAPPORT_DE_LA_DUREE, RAPPORT_DES_USAGERS, VersionDeCible } from './service-cibles-d-indicateurs';
import { VueRapport } from './service-rapports';

/**
 * Addenda 1, Q33 (ADR-0175) : les cibles de Santé Québec, premier onglet des indicateurs (US-579) — le suivi à une date
 * en cartes, l'écart dit en mots, les versions fixées par l'établissement et la déclaration d'une nouvelle version.
 */
describe('Cibles de Santé Québec', () => {
  let http: HttpTestingController;
  let succes: jasmine.Spy;
  let erreur: jasmine.Spy;

  const CIBLES = urlApi('/api/rapports/cibles');
  const SOINS = { id: 's-1', code: 'SOINS_INFIRMIERS', libelle: 'Soins infirmiers', active: true };

  function version(identifiant: string, valeurs: Partial<VersionDeCible>): VersionDeCible {
    return { identifiant, indicateur: 'USAGERS_EN_ATTENTE', unite: 'USAGERS', statistique: 'NOMBRE',
      niveau: 'ETABLISSEMENT', regroupement: null, valeur: 1, du: '2026-01-01', au: null, source: null,
      etat: 'EN_VIGUEUR', declareePar: 'pilote.sad', declareeLe: '2026-11-15T17:00:00Z', ...valeurs };
  }

  function cibles(valeurs: Partial<CiblesDIndicateurs> = {}): CiblesDIndicateurs {
    return {
      aujourdHui: '2026-11-30',
      indicateurs: [
        { code: 'USAGERS_EN_ATTENTE', unite: 'USAGERS', statistiques: ['NOMBRE'], rapport: RAPPORT_DES_USAGERS },
        { code: 'DUREE_DE_L_ATTENTE', unite: 'JOURS', statistiques: ['MOYENNE', 'MEDIANE', 'PERCENTILE_90'],
          rapport: RAPPORT_DE_LA_DUREE },
      ],
      regroupements: { PROGRAMME: [], SERVICE: [SOINS], PRIORITE: [] },
      versions: [
        version('v-3', { indicateur: 'DUREE_DE_L_ATTENTE', unite: 'JOURS', statistique: 'MEDIANE', niveau: 'SERVICE',
          regroupement: SOINS, valeur: 30, au: '2026-12-31', source: 'Entente de gestion' }),
        version('v-2', { niveau: 'PRIORITE', regroupement: { id: 'x', code: '', libelle: '', active: false },
          valeur: null, etat: 'A_VENIR' }),
        version('v-1', { etat: 'REMPLACEE' }),
      ],
      peutDeclarer: true,
      ...valeurs,
    };
  }

  function rapport(colonnes: string[], lignes: string[][]): VueRapport {
    return { code: 'x', titre: 'x', description: 'x', colonnes, descriptionsColonnes: colonnes, lignes,
      debut: '2026-10-31T04:00:00Z', fin: '2026-12-01T05:00:00Z', produitA: '2026-12-01T05:00:00Z',
      vide: lignes.length === 0 };
  }

  const USAGERS = rapport(['niveau', 'regroupement', 'usagers_en_attente', 'demandes_en_attente', 'inscrites_en_liste',
    'statistique_ciblee', 'cible', 'ecart', 'statut_cible'],
  [['ETABLISSEMENT', '', '2', '3', '1', 'NOMBRE', '1', '+1', 'NON_ATTEINTE']]);
  const DUREES = rapport(['niveau', 'attente', 'demandes', 'moyenne_jours', 'mediane_jours', 'percentile_90_jours',
    'statistique_ciblee', 'cible', 'ecart', 'statut_cible'], [
    ['ETABLISSEMENT', 'EN_COURS', '3', '18.0', '15.0', '27.0', 'MEDIANE', '30.0', '', 'SANS_MESURE'],
    ['ETABLISSEMENT', 'ECOULEE', '1', '20.0', '20.0', '20.0', 'MEDIANE', '30.0', '-10.0', 'ATTEINTE'],
  ]);

  function page(fixture: ComponentFixture<CiblesDeSanteQuebec>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  async function stable(fixture: ComponentFixture<CiblesDeSanteQuebec>): Promise<void> {
    for (let tour = 0; tour < 3; tour++) {
      await fixture.whenStable();
      fixture.detectChanges();
    }
  }

  function repondreAuSuivi(usagers: VueRapport | null = USAGERS, durees: VueRapport = DUREES): void {
    const demandeUsagers = http.expectOne((r) => r.url === urlApi(`/api/rapports/${RAPPORT_DES_USAGERS}`));
    const demandeDurees = http.expectOne((r) => r.url === urlApi(`/api/rapports/${RAPPORT_DE_LA_DUREE}`));
    if (usagers) {
      demandeUsagers.flush(usagers);
    } else {
      demandeUsagers.flush('refus', { status: 403, statusText: 'Forbidden' });
    }
    demandeDurees.flush(durees);
  }

  function creer(): ComponentFixture<CiblesDeSanteQuebec> {
    const fixture = TestBed.createComponent(CiblesDeSanteQuebec);
    fixture.componentRef.setInput('onglet', true);
    fixture.detectChanges();
    return fixture;
  }

  function cartes(fixture: ComponentFixture<CiblesDeSanteQuebec>): string[] {
    return [...page(fixture).querySelectorAll('.carte-indicateur')].map((carte) => carte.textContent?.replace(/\s+/g, ' ') ?? '');
  }

  async function monter(lues: CiblesDIndicateurs = cibles()): Promise<ComponentFixture<CiblesDeSanteQuebec>> {
    const fixture = creer();
    http.expectOne(CIBLES).flush(lues);
    await stable(fixture);
    repondreAuSuivi();
    await stable(fixture);
    return fixture;
  }

  function choisir(fixture: ComponentFixture<CiblesDeSanteQuebec>, selecteur: string, valeur: string): void {
    const liste = page(fixture).querySelector<HTMLSelectElement>(selecteur)!;
    liste.value = valeur;
    liste.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function saisir(fixture: ComponentFixture<CiblesDeSanteQuebec>, selecteur: string, valeur: string): void {
    const champ = page(fixture).querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function soumettre(fixture: ComponentFixture<CiblesDeSanteQuebec>, formulaire: string): void {
    page(fixture).querySelector<HTMLFormElement>(formulaire)!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  beforeEach(() => {
    succes = jasmine.createSpy('succes');
    erreur = jasmine.createSpy('erreur');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: Notifications, useValue: { succes, erreur } }],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('suit les indicateurs à la date en cartes : mesure, cible, écart dit en mots et statut écrit', async () => {
    const fixture = await monter();
    const lues = cartes(fixture);

    expect(page(fixture).querySelector('h1')?.textContent).toBe('Cibles de Santé Québec');
    expect([...page(fixture).querySelectorAll('.carte-indicateur h3')].map((titre) => titre.textContent)).toEqual([
      "Usagers en attente d'un premier service", 'Attente en cours à la date',
      "Attente écoulée jusqu'au premier service (30 derniers jours)"]);
    expect(lues[0]).toContain('2 usager(s) · 3 demande(s), dont 1 inscrite(s) en liste');
    expect(lues[0]).toContain("1 (Nombre d'usagers)");
    expect(lues[0]).toContain('1 usager(s) au-dessus de la cible');
    expect(lues[0]).toContain('✗ Cible non atteinte');
    expect(lues[1]).toContain('Sans mesure sur la période');
    expect(lues[1]).toContain('Aucun écart : rien à mesurer sur la période');
    expect(lues[2]).toContain('médiane 20.0 j');
    expect(lues[2]).toContain('10 jour(s) sous la cible');
    expect(lues[2]).toContain('✓ Cible atteinte');
    expect(page(fixture).querySelector('article[data-statut="NON_ATTEINTE"] [data-statut="NON_ATTEINTE"]')).not.toBeNull();
    expect(page(fixture).querySelector('.cartes')?.getAttribute('aria-label')).toBe("Suivi des cibles de l'établissement au 2026-11-30");
    expect(page(fixture).querySelector('a[href="/rapports"]')?.textContent).toBe('Ouvrir les rapports');
  });

  it('dit l’écart nul, la cible à fixer, et lit un écart décimal à la langue servie', async () => {
    const fixture = creer();
    http.expectOne(CIBLES).flush(cibles());
    await stable(fixture);
    const usagers = rapport(['niveau', 'usagers_en_attente', 'demandes_en_attente', 'inscrites_en_liste', 'cible', 'ecart',
      'statut_cible'], [['ETABLISSEMENT', '1', '1', '0', '1', '0', 'ATTEINTE']]);
    const durees = rapport(['niveau', 'attente', 'demandes', 'statistique_ciblee', 'cible', 'ecart'], [
      ['ETABLISSEMENT', 'EN_COURS', '3', '', '', ''],
      ['ETABLISSEMENT', 'ECOULEE', '1', 'MEDIANE', '30.0', '+2.5']]);
    repondreAuSuivi(usagers, durees);
    await stable(fixture);
    const lues = cartes(fixture);

    expect(lues[0]).toContain('Exactement à la cible');
    const valeurs = [...page(fixture).querySelectorAll('.carte-indicateur')[1].querySelectorAll('dd')]
      .map((valeur) => valeur.textContent?.replace(/\s+/g, ' ').trim());
    expect(valeurs.slice(1)).toEqual(["À fixer par l'établissement", "Aucun écart : la cible est à fixer par l'établissement",
      "– À fixer par l'établissement"]);
    expect(lues[2]).toContain('2,5 jour(s) au-dessus de la cible');
  });

  it('à son ancienne place, au pied des rapports, ne lit ni n’affiche rien', async () => {
    const fixture = TestBed.createComponent(CiblesDeSanteQuebec);
    fixture.detectChanges();
    await stable(fixture);

    http.expectNone(CIBLES);
    expect(page(fixture).textContent?.trim()).toBe('');
  });

  it('montre les versions : portée, valeur ou « à fixer », validité, état, valeur retirée', async () => {
    const fixture = await monter();
    const lignes = [...page(fixture).querySelectorAll('[role="region"]')[0].querySelectorAll('tbody tr')]
      .map((ligne) => ligne.textContent?.replace(/\s+/g, ' ') ?? '');

    expect(lignes[0]).toContain("Durée de l'attente d'un premier service");
    expect(lignes[0]).toContain('Soins infirmiers');
    expect(lignes[0]).toContain('30 jour(s)');
    expect(lignes[0]).toContain('du 2026-01-01 au 2026-12-31');
    expect(lignes[0]).toContain('Entente de gestion');
    expect(lignes[1]).toContain('Valeur retirée du référentiel');
    expect(lignes[1]).toContain("À fixer par l'établissement");
    expect(lignes[1]).toContain('À venir');
    expect(lignes[2]).toContain("L'établissement");
    expect(lignes[2]).toContain('1 usager(s)');
    expect(lignes[2]).toContain('depuis le 2026-01-01');
    expect(lignes[2]).toContain('Remplacée');
  });

  it('sans cible ni droit de déclarer : le dit, sans formulaire; un suivi refusé se dit', async () => {
    const fixture = creer();
    http.expectOne(CIBLES).flush(cibles({ versions: [], peutDeclarer: false }));
    await stable(fixture);
    repondreAuSuivi(null);
    await stable(fixture);

    expect(page(fixture).textContent).toContain("Aucune cible n'est fixée");
    expect(page(fixture).textContent).toContain("Le suivi n'a pas pu être produit pour cette date.");
    expect(page(fixture).querySelector('#cible-indicateur')).toBeNull();
  });

  it('un suivi sans ligne n’affiche pas de cartes; une date vide ne demande rien', async () => {
    const fixture = await monter();
    saisir(fixture, '#cibles-jour', '');
    soumettre(fixture, 'form[aria-labelledby="titre-suivi"]');
    await stable(fixture);
    saisir(fixture, '#cibles-jour', '2026-06-30');
    soumettre(fixture, 'form[aria-labelledby="titre-suivi"]');
    repondreAuSuivi(rapport(['niveau'], []), rapport(['niveau', 'attente'], []));
    await stable(fixture);

    expect(page(fixture).querySelector('.cartes')).toBeNull();
    expect(page(fixture).querySelectorAll('[role="region"]').length).toBe(1);
  });

  it('sans le droit de lire les rapports, rien ne paraît', async () => {
    const fixture = creer();
    http.expectOne(CIBLES).flush('refus', { status: 403, statusText: 'Forbidden' });
    await stable(fixture);

    expect(page(fixture).querySelector('h1')).toBeNull();
  });

  it('déclare une cible de service : statistique de l’indicateur, regroupement exigé, puis suivi relu', async () => {
    const fixture = await monter();
    choisir(fixture, '#cible-indicateur', 'DUREE_DE_L_ATTENTE');
    expect([...page(fixture).querySelectorAll('#cible-statistique option')].map((option) => option.textContent?.trim()))
      .toEqual(['Moyenne', 'Médiane', '90e percentile']);
    choisir(fixture, '#cible-statistique', 'MEDIANE');
    choisir(fixture, '#cible-niveau', 'SERVICE');
    await stable(fixture);
    soumettre(fixture, 'form[aria-labelledby="titre-declarer"]');
    expect(erreur).toHaveBeenCalledWith('Choisissez le programme-service, le service ou la priorité visé.');

    choisir(fixture, '#cible-regroupement', 's-1');
    await stable(fixture);
    saisir(fixture, '#cible-valeur', '30');
    saisir(fixture, '#cible-source', 'Entente de gestion');
    soumettre(fixture, 'form[aria-labelledby="titre-declarer"]');
    const requete = http.expectOne(CIBLES);
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual(jasmine.objectContaining({ indicateur: 'DUREE_DE_L_ATTENTE',
      statistique: 'MEDIANE', niveau: 'SERVICE', valeur: 's-1', cible: '30', du: '2026-11-30',
      source: 'Entente de gestion' }));
    requete.flush(cibles());
    await stable(fixture);
    repondreAuSuivi();
    await stable(fixture);

    expect(succes).toHaveBeenCalledWith('Cible déclarée.');
    expect((page(fixture).querySelector<HTMLSelectElement>('#cible-niveau'))!.value).toBe('ETABLISSEMENT');
  });

  it('refuse une déclaration sans début; un refus du serveur laisse la saisie', async () => {
    const fixture = await monter();
    saisir(fixture, '#cible-du', '');
    soumettre(fixture, 'form[aria-labelledby="titre-declarer"]');
    expect(erreur).toHaveBeenCalledWith('Précisez le jour où la cible commence à valoir.');

    saisir(fixture, '#cible-du', '2026-12-01');
    saisir(fixture, '#cible-valeur', '-3');
    soumettre(fixture, 'form[aria-labelledby="titre-declarer"]');
    http.expectOne(CIBLES).flush({ detail: 'Une cible est un nombre positif ou nul' },
      { status: 422, statusText: 'Unprocessable' });
    await stable(fixture);

    expect(succes).not.toHaveBeenCalled();
    expect(page(fixture).querySelector<HTMLInputElement>('#cible-valeur')!.value).toBe('-3');
    expect(page(fixture).querySelector<HTMLInputElement>('#cible-du')!.value).toBe('2026-12-01');
  });
});

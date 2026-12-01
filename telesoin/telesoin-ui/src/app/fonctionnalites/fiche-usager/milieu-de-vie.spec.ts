import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import { MilieuDeVie } from './milieu-de-vie';
import { MilieuxDeVie, PeriodeDeMilieu } from './service-milieu-de-vie';

/** Addenda 1, Q15 (ADR-0172) : le milieu de vie au dossier, lu avec son historique, déclaré sous les droits de la fiche. */
describe('Milieu de vie au dossier', () => {
  let http: HttpTestingController;
  let permis: boolean;
  let succes: jasmine.Spy;

  const ADRESSE = urlApi('/api/registre-usagers/u-1/milieux-de-vie');
  const TYPES = urlApi('/api/referentiels/milieu-de-vie');
  const DOMICILE = { id: 't-dom', code: 'DOMICILE', libelle: 'Domicile', active: true };
  const RPA = { id: 't-rpa', code: 'RPA', libelle: 'Résidence privée pour aînés (RPA)', active: true };

  function periode(identifiant: string, valeurs: Partial<PeriodeDeMilieu>): PeriodeDeMilieu {
    return {
      identifiant, type: DOMICILE, adresse: '12, rue des Érables', milieu: 'Domicile', depuis: '2026-01-05',
      enVigueur: false, remplacee: false, declarePar: 'inf.tremblay', declareLe: '2026-01-05T14:00:00Z', ...valeurs,
    };
  }

  const EN_VIGUEUR = periode('p-2', { type: RPA, milieu: 'Résidence privée pour aînés (RPA) — Résidence des Pins',
    adresse: '300, boulevard de Gaspé', depuis: '2026-11-02', enVigueur: true });
  const HISTOIRE: MilieuxDeVie = {
    usager: 'u-1',
    enVigueur: EN_VIGUEUR,
    periodes: [
      periode('p-4', { milieu: 'Ressource intermédiaire (RI)', depuis: '2026-12-15' }),
      EN_VIGUEUR,
      periode('p-3', { milieu: 'Ressource de type familial (RTF)', depuis: '2026-11-02', remplacee: true }),
      periode('p-1', { jusquAu: '2026-11-01' }),
    ],
    ressources: [
      { identifiant: 'r-pins', nom: 'Résidence des Pins', adresse: '300, boulevard de Gaspé' },
      { identifiant: 'r-sans', nom: 'Pavillon sans adresse', adresse: null },
    ],
  };
  const VIDE: MilieuxDeVie = { usager: 'u-1', enVigueur: null, periodes: [], ressources: HISTOIRE.ressources };

  function monter(adresseDePrestation: string | null = '12, rue des Érables, Gaspé'): ComponentFixture<MilieuDeVie> {
    const fixture = TestBed.createComponent(MilieuDeVie);
    fixture.componentRef.setInput('usager', 'u-1');
    fixture.componentRef.setInput('adresseDePrestation', adresseDePrestation);
    fixture.detectChanges();
    return fixture;
  }

  async function stable(fixture: ComponentFixture<MilieuDeVie>): Promise<void> {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function page(fixture: ComponentFixture<MilieuDeVie>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(fixture: ComponentFixture<MilieuDeVie>, texte: string): HTMLButtonElement {
    const trouve = [...page(fixture).querySelectorAll('button')].find((un) => un.textContent?.trim() === texte);
    return trouve as HTMLButtonElement;
  }

  function choisir(fixture: ComponentFixture<MilieuDeVie>, selecteur: string, valeur: string): void {
    const liste = page(fixture).querySelector<HTMLSelectElement>(selecteur)!;
    liste.value = valeur;
    liste.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function saisir(fixture: ComponentFixture<MilieuDeVie>, selecteur: string, valeur: string): void {
    const champ = page(fixture).querySelector<HTMLInputElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  async function ouvrir(fixture: ComponentFixture<MilieuDeVie>, types: object[] | null = [DOMICILE, RPA]): Promise<void> {
    bouton(fixture, 'Déclarer un milieu de vie').click();
    const requete = http.expectOne(TYPES);
    if (types) {
      requete.flush(types);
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

  it('montre le milieu en vigueur et l’historique : en vigueur, à venir, remplacée, période close', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush(HISTOIRE);
    await stable(fixture);

    const texte = page(fixture).textContent ?? '';
    expect(texte).toContain('Résidence privée pour aînés (RPA) — Résidence des Pins');
    expect(texte).toContain('300, boulevard de Gaspé');
    const lignes = [...page(fixture).querySelectorAll('li')].map((ligne) => ligne.textContent ?? '');
    expect(lignes[0]).toContain('À venir');
    expect(lignes[0]).toContain('Depuis le');
    expect(lignes[1]).toContain('En vigueur');
    expect(lignes[2]).toContain('Remplacée par une déclaration du même jour');
    expect(lignes[2]).not.toContain('Depuis le');
    expect(lignes[3]).toMatch(/Du .+ au .+/);
    expect(lignes[3]).toContain('Déclaré par inf.tremblay');
  });

  it('sans déclaration : le dit; sans droit de modifier la fiche : aucun bouton', async () => {
    permis = false;
    const fixture = monter();
    http.expectOne(ADRESSE).flush({ usager: 'u-1', periodes: [], ressources: [] });
    await stable(fixture);

    expect(page(fixture).textContent).toContain("Aucun milieu de vie n'est déclaré au dossier.");
    expect(page(fixture).querySelector('ul')).toBeNull();
    expect(bouton(fixture, 'Déclarer un milieu de vie')).toBeUndefined();
  });

  it('une lecture refusée se dit, sans rien montrer d’autre', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush('refus', { status: 404, statusText: 'Not Found' });
    await stable(fixture);

    expect(page(fixture).textContent).toContain('Le milieu de vie ne peut pas être lu pour le moment.');
  });

  it('un domicile propose le lieu de prestation; la ressource ne remplace pas une adresse déjà là', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush(VIDE);
    await stable(fixture);
    await ouvrir(fixture);

    expect(bouton(fixture, 'Déclarer un milieu de vie')).toBeUndefined();
    choisir(fixture, '#milieu-type', 't-dom');
    await stable(fixture);
    expect(page(fixture).querySelector<HTMLInputElement>('#milieu-adresse')!.value).toBe('12, rue des Érables, Gaspé');
    choisir(fixture, '#milieu-ressource', 'r-pins');
    await stable(fixture);
    expect(page(fixture).querySelector<HTMLInputElement>('#milieu-adresse')!.value).toBe('12, rue des Érables, Gaspé');

    bouton(fixture, 'Annuler').click();
    fixture.detectChanges();
    expect(page(fixture).querySelector('form')).toBeNull();
  });

  it('une ressource propose son adresse; sans adresse au répertoire ni lieu de prestation, rien n’est inventé', async () => {
    const fixture = monter(null);
    http.expectOne(ADRESSE).flush(VIDE);
    await stable(fixture);
    await ouvrir(fixture);

    choisir(fixture, '#milieu-ressource', 'r-sans');
    choisir(fixture, '#milieu-type', 't-dom');
    await stable(fixture);
    expect(page(fixture).querySelector<HTMLInputElement>('#milieu-adresse')!.value).toBe('');
    choisir(fixture, '#milieu-type', 't-rpa');
    choisir(fixture, '#milieu-ressource', 'r-pins');
    await stable(fixture);
    expect(page(fixture).querySelector<HTMLInputElement>('#milieu-adresse')!.value).toBe('300, boulevard de Gaspé');
  });

  it('refuse une déclaration incomplète, puis déclare et l’annonce', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush(VIDE);
    await stable(fixture);
    await ouvrir(fixture);

    bouton(fixture, 'Enregistrer le milieu de vie').click();
    await stable(fixture);
    expect(page(fixture).querySelector('[role="alert"]')?.textContent)
      .toContain("Choisissez le type de milieu et le jour depuis lequel l'usager y vit.");

    choisir(fixture, '#milieu-type', 't-rpa');
    choisir(fixture, '#milieu-ressource', 'r-pins');
    saisir(fixture, '#milieu-depuis', '2026-11-02');
    saisir(fixture, '#milieu-precision', 'Chambre 12');
    await stable(fixture);
    bouton(fixture, 'Enregistrer le milieu de vie').click();
    const requete = http.expectOne(ADRESSE);
    expect(requete.request.body).toEqual({ type: 't-rpa', ressource: 'r-pins', precision: 'Chambre 12',
      adresse: '300, boulevard de Gaspé', depuis: '2026-11-02' });
    requete.flush(HISTOIRE);
    await stable(fixture);

    expect(succes).toHaveBeenCalledWith(
      'Milieu de vie déclaré : Résidence privée pour aînés (RPA) — Résidence des Pins.');
    expect(page(fixture).querySelector('form')).toBeNull();
  });

  it('un refus du serveur garde le formulaire; sans liste de types, seuls les milieux retenus sont proposés', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush(HISTOIRE);
    await stable(fixture);
    await ouvrir(fixture, null);

    const options = [...page(fixture).querySelectorAll<HTMLOptionElement>('#milieu-type option')].map((une) => une.value);
    expect(options).toEqual(['', 't-dom', 't-rpa']);
    choisir(fixture, '#milieu-type', 't-dom');
    saisir(fixture, '#milieu-adresse', '4, rue B');
    saisir(fixture, '#milieu-depuis', '2026-12-20');
    await stable(fixture);
    bouton(fixture, 'Enregistrer le milieu de vie').click();
    http.expectOne(ADRESSE).flush({ message: 'refus' }, { status: 422, statusText: 'Unprocessable Entity' });
    await stable(fixture);

    expect(page(fixture).querySelector('form')).not.toBeNull();
    expect(succes).not.toHaveBeenCalled();
  });

  it('une déclaration dont le jour n’est pas à l’historique s’annonce par le premier milieu', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush(VIDE);
    await stable(fixture);
    await ouvrir(fixture, []);
    const composant = fixture.componentInstance as unknown as {
      saisie: () => object | null; choisirLeType(type: string): void; choisirLaRessource(ressource: string): void;
      enregistrer(): Promise<void>;
    };
    composant.choisirLeType('inconnu');
    fixture.detectChanges();
    saisir(fixture, '#milieu-depuis', '2026-11-03');
    await stable(fixture);
    const enregistrement = composant.enregistrer();
    http.expectOne(ADRESSE).flush({ ...HISTOIRE, periodes: [EN_VIGUEUR] });
    await enregistrement;
    expect(succes).toHaveBeenCalledWith(jasmine.stringContaining('Résidence des Pins'));

    expect(composant.saisie()).toBeNull();
    composant.choisirLeType('t-dom');
    composant.choisirLaRessource('r-pins');
    await composant.enregistrer();
    expect(composant.saisie()).toBeNull();
  });

  it('une réponse sans période s’annonce sans nom de milieu', async () => {
    const fixture = monter();
    http.expectOne(ADRESSE).flush(VIDE);
    await stable(fixture);
    await ouvrir(fixture, []);
    const composant = fixture.componentInstance as unknown as { choisirLeType(type: string): void;
      enregistrer(): Promise<void> };
    composant.choisirLeType('t-dom');
    fixture.detectChanges();
    saisir(fixture, '#milieu-depuis', '2026-11-03');
    const enregistrement = composant.enregistrer();
    http.expectOne(ADRESSE).flush(VIDE);
    await enregistrement;
    expect(succes).toHaveBeenCalledWith('Milieu de vie déclaré : .');
  });
});

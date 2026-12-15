import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Parametres } from './parametres';

/** Écran des paramètres (US-205) : valeur en vigueur, bornes, date d'effet, historique. */
describe('Écran des paramètres', () => {
  let fixture: ComponentFixture<Parametres>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const racine = urlApi('/api/administration/parametres');
  const champ = { cle: 'motDePasseLongueurMinimale', type: 'integer', obligatoire: true, defaut: '12', minimum: 12, maximum: 64, choix: [] };
  const module = {
    module: 'identite',
    champs: [champ],
    enVigueur: { motDePasseLongueurMinimale: '14' },
    aVenir: [{ cle: champ.cle, valeur: '16', effectifDu: '2027-01-01', auteur: 'admin', saisieA: '2026-11-17T12:00:00Z' }],
    historique: [{ cle: champ.cle, valeur: '14', effectifDu: '2026-11-01', auteur: 'admin', saisieA: '2026-11-01T12:00:00Z' }],
  };

  async function charger(reponse: object[] = [module]): Promise<void> {
    await fixture.whenStable();
    http.match(racine).forEach((r) => r.flush(reponse));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({ imports: [Parametres], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Parametres);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await charger();
  });

  afterEach(() => http.verify());

  it('montre la valeur en vigueur, les bornes, ce qui est à venir et l’historique', () => {
    expect(texte()).toContain('en vigueur : 14');
    expect(texte()).toContain('De 12 à 64. Par défaut : 12.');
    expect(texte()).toContain('À venir');
    expect(texte()).toContain('Historique (1)');
    const saisie = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('input[type="number"]')!;
    expect(saisie.min).toBe('12');
    expect(saisie.max).toBe('64');
  });

  it('fixe maintenant, ou à une date, et le dit', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    ecran['saisir']('identite' as never, champ as never, '16' as never);
    const immediat = ecran['fixer']('identite' as never, champ as never) as Promise<void>;
    const premier = http.expectOne((r) => r.method === 'PUT');
    expect(premier.request.url).toBe(`${racine}/identite/motDePasseLongueurMinimale`);
    expect(premier.request.body).toEqual({ valeur: '16', effectifDu: null });
    premier.flush({});
    await charger();
    await immediat;
    expect(succes).toHaveBeenCalledWith('Paramètre fixé', 'motDePasseLongueurMinimale vaut 16.');

    ecran['dater']('identite' as never, champ as never, '2027-02-01' as never);
    const differe = ecran['fixer']('identite' as never, champ as never) as Promise<void>;
    http.expectOne((r) => r.method === 'PUT').flush({});
    await charger();
    await differe;
    expect(succes).toHaveBeenCalledWith('Paramètre fixé', 'motDePasseLongueurMinimale vaudra 16 à partir du 2027-02-01.');
  });

  it('un refus ne recharge rien; une panne de lecture le dit', async () => {
    const refus = ecran['fixer']('identite' as never, champ as never) as Promise<void>;
    http.expectOne((r) => r.method === 'PUT').flush({}, { status: 422, statusText: 'Refus' });
    await refus;
    http.expectNone(racine);

    const vide = TestBed.createComponent(Parametres);
    vide.detectChanges();
    await vide.whenStable();
    http.expectOne(racine).flush('panne', { status: 503, statusText: 'Indisponible' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    vide.detectChanges();
    expect((vide.nativeElement as HTMLElement).textContent).toContain('Aucun paramètre pour vos modules.');
    expect(ecran['aide']({ ...champ, minimum: null, maximum: null, defaut: null } as never)).toBe('Par défaut : aucun.');
  });

  describe('dit chaque paramètre en mots, jamais par sa clé ni par un code', () => {
    const permanente = { cle: 'archivageConservationPermanente', type: 'boolean', obligatoire: true, defaut: 'false',
      choix: [], libelle: 'Conserver les archives en permanence' };
    const lieu = { cle: 'archivageLieu', type: 'string', obligatoire: true, defaut: 'NON_DECLARE',
      choix: ['NON_DECLARE', 'ENTREPOT_DE_LA_PLATEFORME', 'NOUVEAU_LIEU'], libelle: "Lieu d'archivage" };
    const destination = { cle: 'archivageDestination', type: 'string', obligatoire: false, choix: [] };
    const conservation = {
      module: 'conservation', libelle: 'Conservation, gel et épuration des données',
      champs: [permanente, lieu, destination],
      enVigueur: { archivageConservationPermanente: 'true', archivageLieu: 'ENTREPOT_DE_LA_PLATEFORME' },
      aVenir: [],
      historique: [{ cle: 'archivageLieu', valeur: 'ENTREPOT_DE_LA_PLATEFORME', effectifDu: '2026-11-01', auteur: 'admin',
        saisieA: '2026-11-01T12:00:00Z' }, { cle: 'retire', valeur: 'X', effectifDu: '2026-10-01', auteur: 'admin',
        saisieA: '2026-10-01T12:00:00Z' }],
    };

    beforeEach(async () => {
      ecran['charger']();
      await charger([conservation]);
    });

    it('le module et ses paramètres par leur libellé; un oui ou non; un choix par son libellé', () => {
      const page = fixture.nativeElement as HTMLElement;
      expect(page.querySelector('h2')?.textContent).toBe('Conservation, gel et épuration des données');
      expect(texte()).toContain('Conserver les archives en permanence — en vigueur : Oui');
      expect(texte()).toContain("Lieu d'archivage — en vigueur : Entrepôt de documents de la plateforme");
      expect(texte()).not.toContain('archivageLieu');
      expect(texte()).not.toContain('De  à');
      expect(texte()).toContain('Par défaut : Non.');
      expect(texte()).toContain('Par défaut : Non déclaré.');
      const listes = Array.from(page.querySelectorAll('select'));
      expect(listes.length).toBe(2);
      expect(Array.from(listes[0].options).map((option) => option.textContent?.trim()))
        .toEqual(['— Choisissez —', 'Oui', 'Non']);
      expect(Array.from(listes[1].options).map((option) => option.textContent?.trim()))
        .toEqual(['— Choisissez —', 'Non déclaré', 'Entrepôt de documents de la plateforme', 'NOUVEAU_LIEU']);
      expect(texte()).toContain("Lieu d'archivage = Entrepôt de documents de la plateforme");
      expect(texte()).toContain('retire = X');
      expect(page.querySelector('input[type="text"]')).not.toBeNull();
    });

    it('la valeur choisie part telle quelle, et l’avis la dit en mots', async () => {
      const succes = spyOn(TestBed.inject(Notifications), 'succes');
      const liste = (fixture.nativeElement as HTMLElement).querySelectorAll('select')[0];
      liste.value = 'false';
      liste.dispatchEvent(new Event('change'));
      const fixe = ecran['fixer']('conservation' as never, permanente as never) as Promise<void>;
      const requete = http.expectOne((r) => r.method === 'PUT');
      expect(requete.request.body).toEqual({ valeur: 'false', effectifDu: null });
      requete.flush({});
      await charger([conservation]);
      await fixe;
      expect(succes).toHaveBeenCalledWith('Paramètre fixé', 'Conserver les archives en permanence vaut Non.');
    });

    it('un module sans libellé se montre par sa clé', async () => {
      ecran['charger']();
      await charger([{ ...conservation, libelle: undefined }]);
      expect((fixture.nativeElement as HTMLElement).querySelector('h2')?.textContent).toBe('conservation');
    });
  });

  describe('US-636 — la voie de signature, interne ou VinaSign, au choix de l’établissement', () => {
    const sceau = { cle: 'signatureFournisseur', type: 'string', obligatoire: true, defaut: 'plateforme',
      choix: ['plateforme', 'interne'], libelle: "Signature des actes et du manifeste d'export" };
    const personnelle = { ...sceau, cle: 'signaturePersonnelleFournisseur', choix: ['plateforme', 'interne', 'vinasign'],
      libelle: 'Signature personnelle des documents' };
    const plateforme = { module: 'plateforme', libelle: 'Plateforme', champs: [sceau, personnelle],
      enVigueur: { signatureFournisseur: 'plateforme', signaturePersonnelleFournisseur: 'vinasign' }, aVenir: [], historique: [] };

    beforeEach(async () => {
      ecran['charger']();
      await charger([plateforme]);
    });

    it('dit chaque voie en mots, et ne propose que celles que le serveur offre', () => {
      const page = fixture.nativeElement as HTMLElement;
      expect(texte()).toContain("Signature des actes et du manifeste d'export — en vigueur : Selon la configuration de la plateforme");
      expect(texte()).toContain('Signature personnelle des documents — en vigueur : VinaSign');
      expect(texte()).toContain('Par défaut : Selon la configuration de la plateforme.');
      const listes = Array.from(page.querySelectorAll('select'));
      expect(Array.from(listes[0].options).map((option) => option.textContent?.trim()))
        .toEqual(['— Choisissez —', 'Selon la configuration de la plateforme', 'Signature interne de Télésoin']);
      expect(Array.from(listes[1].options).map((option) => option.textContent?.trim()))
        .toEqual(['— Choisissez —', 'Selon la configuration de la plateforme', 'Signature interne de Télésoin', 'VinaSign']);
    });

    it('US-653 — dit en mots si un document est horodaté, ou simplement signé', async () => {
      const plan = { ...sceau, cle: 'horodatageVersionDePlan', defaut: 'si-offert',
        choix: ['non-requis', 'si-offert', 'requis'], libelle: 'Horodatage des versions de plan' };
      ecran['charger']();
      await charger([{ ...plateforme, champs: [plan], enVigueur: { horodatageVersionDePlan: 'si-offert' } }]);
      expect(texte()).toContain(
        "Horodatage des versions de plan — en vigueur : Horodaté si l'autorité d'horodatage répond");
      const liste = (fixture.nativeElement as HTMLElement).querySelector('select') as HTMLSelectElement;
      expect(Array.from(liste.options).map((option) => option.textContent?.trim())).toEqual(['— Choisissez —',
        'Signature seule, sans horodatage', "Horodaté si l'autorité d'horodatage répond", 'Horodatage obligatoire']);
    });

    it('fixe VinaSign, et l’avis le dit en mots', async () => {
      const succes = spyOn(TestBed.inject(Notifications), 'succes');
      const liste = (fixture.nativeElement as HTMLElement).querySelectorAll('select')[1];
      liste.value = 'vinasign';
      liste.dispatchEvent(new Event('change'));
      const fixe = ecran['fixer']('plateforme' as never, personnelle as never) as Promise<void>;
      const requete = http.expectOne((r) => r.method === 'PUT');
      expect(requete.request.url).toBe(`${racine}/plateforme/signaturePersonnelleFournisseur`);
      expect(requete.request.body).toEqual({ valeur: 'vinasign', effectifDu: null });
      requete.flush({});
      await charger([plateforme]);
      await fixe;
      expect(succes).toHaveBeenCalledWith('Paramètre fixé', 'Signature personnelle des documents vaut VinaSign.');
    });
  });
});

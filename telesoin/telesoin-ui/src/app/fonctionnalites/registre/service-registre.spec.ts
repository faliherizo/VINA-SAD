import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { CompteRenduImport, ServiceRegistre, VueIdentite, VueUsager } from './service-registre';

/** Registre : recherche, dossier clinique et import alimentent une même liste; un refus se dit avec son motif. */
describe('ServiceRegistre', () => {
  let http: HttpTestingController;
  let service: ServiceRegistre;
  const tic = () => new Promise((resolve) => setTimeout(resolve, 0));
  const REFUS = { status: 422, statusText: 'Refusé' };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    service = TestBed.inject(ServiceRegistre);
  });

  afterEach(() => http.verify());

  const REGISTRE = urlApi('/api/registre-usagers');
  const CLINIQUE = `${REGISTRE}/dossier-clinique`;
  const IMPORT = `${REGISTRE}/import`;
  const IDENTITE = { nam: 'LAVJ50010111' } as VueIdentite;
  const SAISIE = { nam: 'LAVJ50010111', nom: 'Lavoie', prenom: 'Jean', dateDeNaissance: '1950-01-01', telephone: '',
    courriel: '' };
  const fiche = (identifiant: string) => ({ identifiant, nomAffichage: `Fiche ${identifiant}` }) as VueUsager;
  const page = (elements: VueUsager[], numeroPage = 0, total = elements.length, taillePage = 25) =>
    ({ elements, numeroPage, taillePage, total });
  const lire = () => http.expectOne((r) => r.method === 'GET' && r.url === REGISTRE);
  const annuaire = () => http.expectOne((r) => r.url === CLINIQUE);
  let erreur: jasmine.Spy;
  let succes: jasmine.Spy;

  beforeEach(() => {
    erreur = spyOn(TestBed.inject(Notifications), 'erreur');
    succes = spyOn(TestBed.inject(Notifications), 'succes');
  });

  describe('la liste', () => {
    it('lit par pages de dix, et la page suivante remplace la précédente', async () => {
      const debut = service.rafraichir();
      expect(service.enChargement()).toBeTrue();
      const requete = lire();
      expect(requete.request.params.get('archives')).toBe('false');
      expect(requete.request.params.get('taille')).toBe('10');
      requete.flush(page([fiche('1')], 0, 12, 10));
      await debut;
      service.pages.allerA(1);
      lire().flush(page([fiche('2')], 1, 12, 10));
      await tic();
      service.pages.allerA(1);
      expect(service.elements().map((f) => f.identifiant)).toEqual(['2']);
      expect(service.total()).toBe(12);
      expect(service.pages.page()).toBe(1);
    });

    it('une recherche et le filtre des archives remplacent la liste', async () => {
      service.rechercher('roy');
      const recherche = lire();
      expect(recherche.request.params.get('terme')).toBe('roy');
      recherche.flush(page([fiche('1')]));
      await tic();
      service.filtrerLesArchives(true);
      const archives = lire();
      expect(archives.request.params.get('archives')).toBe('true');
      archives.flush(page([fiche('2')]));
      await tic();
      expect(service.elements().map((f) => f.identifiant)).toEqual(['2']);
      expect([service.terme(), service.archives()]).toEqual(['roy', true]);
    });

    it('un échec se dit et rend la main', async () => {
      const fin = service.rafraichir();
      lire().flush(null, REFUS);
      await fin;
      expect(erreur).toHaveBeenCalledOnceWith('Le registre n’a pas pu être chargé.');
      expect(service.enChargement()).toBeFalse();
    });
  });

  describe('créer une fiche', () => {
    it('crée, annonce et relit', async () => {
      const fin = service.creer(SAISIE);
      const requete = http.expectOne({ method: 'POST', url: REGISTRE });
      expect(requete.request.body).toEqual(SAISIE);
      requete.flush(fiche('1'));
      await tic();
      lire().flush(page([fiche('1')]));
      expect((await fin)?.identifiant).toBe('1');
      expect(succes).toHaveBeenCalledOnceWith('Fiche créée.', 'Fiche 1');
    });

    for (const [corps, motif] of [[{ detail: 'NAM non conforme' }, 'NAM non conforme'],
      [{ message: 'Date manquante' }, 'Date manquante'], [null, undefined]] as const) {
      it(`un refus reprend le motif du serveur (${motif ?? 'aucun'})`, async () => {
        const fin = service.creer(SAISIE);
        http.expectOne({ method: 'POST', url: REGISTRE }).flush(corps, REFUS);
        expect(await fin).toBeNull();
        expect(erreur).toHaveBeenCalledOnceWith('La fiche n’a pas été créée.', motif);
      });
    }
  });

  describe('dossier clinique', () => {
    async function chercher(): Promise<void> {
      const fin = service.chercherAuDossierClinique('lav');
      expect(service.enRechercheAnnuaire()).toBeTrue();
      const requete = annuaire();
      expect(requete.request.params.get('terme')).toBe('lav');
      requete.flush({ source: 'DCI', identites: [IDENTITE] });
      await fin;
    }
    async function comparer(): Promise<void> {
      const fin = service.comparer(IDENTITE);
      http.expectOne(`${CLINIQUE}/LAVJ50010111/comparaison`).flush({ nam: 'x', issue: 'DIVERGENT',
        ecarts: [{ champ: 'nom', differe: true }, { champ: 'prenom', differe: false }] });
      await fin;
    }

    it('cherche, compare et ne retient que les écarts réels; oublier efface la comparaison', async () => {
      expect(service.ecartsReels()).toEqual([]);
      await chercher();
      expect(service.annuaire()?.identites.length).toBe(1);
      await comparer();
      expect(service.ecartsReels().map((ecart) => ecart.champ)).toEqual(['nom']);
      expect(service.identiteExaminee()).toEqual(IDENTITE);
      service.oublierLaComparaison();
      expect([service.comparaison(), service.identiteExaminee()]).toEqual([null, null]);
    });

    it('un annuaire muet se dit, et retire les résultats précédents', async () => {
      await chercher();
      const fin = service.chercherAuDossierClinique('x');
      annuaire().flush({ detail: 'DCI en panne' }, REFUS);
      await fin;
      expect(service.annuaire()).toBeNull();
      expect(erreur).toHaveBeenCalledOnceWith('Le dossier clinique n’a pas répondu.', 'DCI en panne');
      expect(service.enRechercheAnnuaire()).toBeFalse();
    });

    it('une comparaison qui échoue ne laisse pas celle d’une autre personne', async () => {
      await comparer();
      const fin = service.comparer({ nam: 'AUTRE' } as VueIdentite);
      expect(service.comparaison()).toBeNull();
      http.expectOne(`${CLINIQUE}/AUTRE/comparaison`).flush(null, REFUS);
      await fin;
      expect(service.comparaison()).toBeNull();
      expect(erreur).toHaveBeenCalledTimes(1);
    });

    for (const annuaireOuvert of [true, false]) {
      it(`rapatrie, ferme la comparaison et relit${annuaireOuvert ? ', annuaire compris' : ' le seul registre'}`, async () => {
        if (annuaireOuvert) {
          await chercher();
        }
        const fin = service.rapatrier('LAVJ50010111', true);
        const requete = http.expectOne(`${CLINIQUE}/rapatriement`);
        expect(requete.request.body).toEqual({ nam: 'LAVJ50010111', ecraserLesEcarts: true });
        requete.flush(fiche('1'));
        await tic();
        lire().flush(page([fiche('1')]));
        if (annuaireOuvert) {
          annuaire().flush({ source: 'DCI', identites: [{ ...IDENTITE, dejaInscrit: true }] });
        }
        expect(await fin).toBeTrue();
        expect(service.annuaire()?.identites[0].dejaInscrit).toBe(annuaireOuvert ? true : undefined);
        expect(service.identiteExaminee()).toBeNull();
      });
    }

    it('un rapatriement refusé garde la comparaison à arbitrer', async () => {
      await comparer();
      const fin = service.rapatrier('LAVJ50010111', false);
      http.expectOne(`${CLINIQUE}/rapatriement`).flush({ detail: 'Écarts non arbitrés' }, REFUS);
      expect(await fin).toBeFalse();
      expect(service.comparaison()).not.toBeNull();
      expect(erreur).toHaveBeenCalledOnceWith('Le rapatriement a été refusé.', 'Écarts non arbitrés');
    });
  });

  describe('import', () => {
    const FICHIER = new File(['a;b'], 'usagers.csv');
    const compteRendu = (creees: number, deja: number, refusees: number) =>
      ({ creees, deja, refusees }) as CompteRenduImport;

    async function importer(compte: CompteRenduImport): Promise<void> {
      const fin = service.importer(FICHIER);
      expect(service.enImport()).toBeTrue();
      const requete = http.expectOne(IMPORT);
      expect((requete.request.body as FormData).get('fichier')).toEqual(FICHIER);
      requete.flush(compte);
      await tic();
      lire().flush(page([]));
      await fin;
      expect(service.enImport()).toBeFalse();
    }

    it('sans refus, annonce les fiches créées, et celles qui y figuraient déjà s’il y en a', async () => {
      await importer(compteRendu(3, 0, 0));
      expect(succes).toHaveBeenCalledOnceWith('3 fiche(s) créée(s).', undefined);
      await importer(compteRendu(1, 2, 0));
      expect(succes.calls.mostRecent().args[1]).toContain('2 personne(s) figuraient déjà');
      service.oublierLeCompteRendu();
      expect(service.compteRendu()).toBeNull();
    });

    it('avec des lignes refusées, avertit sans présenter l’import comme un échec', async () => {
      const avertissement = spyOn(TestBed.inject(Notifications), 'avertissement');
      await importer(compteRendu(2, 0, 1));
      expect(avertissement.calls.mostRecent().args[0]).toContain('1 ligne(s) refusée(s)');
      expect(erreur).not.toHaveBeenCalled();
      expect(service.compteRendu()?.refusees).toBe(1);
    });

    it('un fichier refusé ne laisse aucun compte rendu', async () => {
      const fin = service.importer(FICHIER);
      http.expectOne(IMPORT).flush({ detail: 'Colonnes manquantes' }, REFUS);
      await fin;
      expect(service.compteRendu()).toBeNull();
      expect(erreur).toHaveBeenCalledOnceWith('Le fichier n’a pas pu être importé.', 'Colonnes manquantes');
      expect(service.enImport()).toBeFalse();
    });

    it('lit le format attendu une fois; son absence se retente en silence', async () => {
      const refuse = service.chargerLeFormat();
      http.expectOne(`${IMPORT}/format`).flush(null, REFUS);
      await refuse;
      expect(erreur).not.toHaveBeenCalled();
      const lu = service.chargerLeFormat();
      http.expectOne(`${IMPORT}/format`).flush({ attendues: ['nam'], exemple: 'x' });
      await lu;
      await service.chargerLeFormat();
      expect(service.format()?.attendues).toEqual(['nam']);
    });
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { GouvernanceIa } from './gouvernance-ia';
import { RegistreIa, VueAutorisationIa, VueGouvernanceIa } from './registre-ia';

export const AUTORISATION: VueAutorisationIa = {
  identifiant: 'a1',
  etat: 'EN_VIGUEUR',
  reference: 'CISSS-GIM/2027-014',
  dateDeLEcrit: '2027-03-01',
  valideDu: '2027-03-15',
  valideAu: '2027-12-31',
  natureEtFinalites: 'Assistant du domicile',
  typesDeDonnees: 'Questions de l’usager',
  categories: ['RENSEIGNEMENTS_DE_SANTE'],
  mesures: 'Moteur local; revue humaine',
  tiers: 'Aucun',
  lieuDeTraitement: 'Québec',
  conditions: 'Moteur local seulement',
  conditionsEnVigueur: ['Moteur local seulement', 'Usagers majeurs'],
  inscritePar: 'exploitation.a',
  inscriteA: '2027-03-16T15:00:00Z',
  decisions: [
    {
      nature: 'RESTRICTION',
      reference: 'CISSS-GIM/2027-020',
      dateDeLEcrit: '2027-03-16',
      effectifDu: '2027-03-16',
      texte: 'Usagers majeurs',
      saisiePar: 'exploitation.a',
      saisieA: '2027-03-16T16:00:00Z',
    },
  ],
};

export const GOUVERNANCE: VueGouvernanceIa = {
  etablissement: 'SQ-GIM',
  situation: 'AUTORISEE',
  autorisations: [AUTORISATION],
  usages: [
    {
      cle: 'assistant',
      module: 'ia-assistance',
      finalite: 'Répondre aux questions de l’usager',
      sources: 'Prochaines mesures',
      moteur: 'Assistant local v1',
      transmetHorsDuParc: false,
      soumisALAutorisation: true,
    },
    {
      cle: 'interpretation',
      module: 'dossier-sante',
      finalite: 'Proposer une lecture',
      sources: 'Mesures',
      moteur: 'Modèle distant',
      transmetHorsDuParc: true,
      soumisALAutorisation: false,
    },
  ],
};

/** Gouvernance de l'IA côté établissement (FONC-S13) : lecture du registre, sans action. */
describe('Gouvernance de l’IA — établissement', () => {
  let fixture: ComponentFixture<GouvernanceIa>;
  let http: HttpTestingController;

  async function charger(reponse: object | null, statut = 200): Promise<void> {
    await fixture.whenStable();
    const requete = http.expectOne(urlApi('/api/gouvernance-ia'));
    if (statut === 200) {
      requete.flush(reponse);
    } else {
      requete.flush('panne', { status: statut, statusText: 'Refus' });
    }
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [GouvernanceIa], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(GouvernanceIa);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('montre la situation, les rubriques a) à e), les conditions, les décisions et les usages', async () => {
    await charger(GOUVERNANCE);
    expect(texte()).toContain('IA autorisée.');
    expect(texte()).toContain('CISSS-GIM/2027-014');
    expect(texte()).toContain('e) Lieu d\'hébergement ou de traitement');
    expect(texte()).toContain('Renseignements de santé');
    expect(texte()).toContain('Moteur local seulement · Usagers majeurs');
    expect(texte()).toContain('Restriction');
    expect(texte()).toContain('des données sortent du parc');
    expect(texte()).toContain('(pas encore soumis à l’autorisation)');
    expect((fixture.nativeElement as HTMLElement).querySelector('button')).toBeNull();
  });

  it('dit qu’un registre indisponible l’est, sans rien inventer', async () => {
    await charger(null, 403);
    expect(texte()).toContain('Le registre est indisponible pour le moment.');
  });
});

/** Le registre seul : situations à signaler, états, et ce qui s'affiche quand rien n'est inscrit. */
describe('Registre de l’IA', () => {
  function rendre(vue: VueGouvernanceIa, modifiable = false): ComponentFixture<RegistreIa> {
    const registre = TestBed.createComponent(RegistreIa);
    registre.componentRef.setInput('gouvernance', vue);
    registre.componentRef.setInput('modifiable', modifiable);
    registre.detectChanges();
    return registre;
  }

  it('signale « actif sans autorisation enregistrée » comme un avertissement, en toutes lettres', () => {
    const registre = rendre({ ...GOUVERNANCE, situation: 'ACTIVE_SANS_AUTORISATION_ENREGISTREE', autorisations: [] });
    const avis = (registre.nativeElement as HTMLElement).querySelector('.ts-avis')!;
    expect(avis.classList).toContain('ts-avis--avertissement');
    expect(avis.textContent).toContain('Actif sans autorisation enregistrée');
    expect(registre.nativeElement.textContent).toContain('Aucune autorisation inscrite.');
  });

  it('suspendue, non autorisée; une retirée n’offre plus d’action; sans catégorie ni condition', () => {
    const retiree: VueAutorisationIa = {
      ...AUTORISATION,
      etat: 'RETIREE',
      valideAu: null,
      categories: [],
      conditionsEnVigueur: [],
      decisions: [{ ...AUTORISATION.decisions[0], nature: 'RETRAIT', texte: 'Risque' }],
    };
    const suspendue = rendre({ ...GOUVERNANCE, situation: 'SUSPENDUE', autorisations: [retiree] }, true);
    const texte = suspendue.nativeElement.textContent as string;
    expect(texte).toContain('Usage suspendu');
    expect(texte).toContain('Retirée');
    expect(texte).toContain('sans échéance');
    expect(texte).toContain('aucun renseignement personnel, de santé ni confidentiel');
    expect(texte).toContain('Retrait');
    expect((suspendue.nativeElement as HTMLElement).querySelector('button')).toBeNull();

    const nonAutorisee = rendre({ ...GOUVERNANCE, situation: 'NON_AUTORISEE', autorisations: [] });
    expect(nonAutorisee.nativeElement.querySelector('.ts-avis').classList).toContain('ts-avis--information');
    expect(nonAutorisee.nativeElement.textContent).toContain('IA non autorisée');
  });

  it('offre de restreindre ou de retirer une autorisation en vigueur quand il est modifiable', () => {
    const registre = rendre({ ...GOUVERNANCE, autorisations: [{ ...AUTORISATION, etat: 'A_VENIR' }] }, true);
    let choisie: VueAutorisationIa | null = null;
    registre.componentInstance.aDecider.subscribe((autorisation) => (choisie = autorisation));
    (registre.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('button')!.click();
    expect(choisie!.reference).toBe('CISSS-GIM/2027-014');
    expect(registre.nativeElement.textContent).toContain('À venir');
    const expiree = rendre({ ...GOUVERNANCE, autorisations: [{ ...AUTORISATION, etat: 'EXPIREE' }] }, true);
    expect(expiree.nativeElement.textContent).toContain('Expirée');
    expect((expiree.nativeElement as HTMLElement).querySelector('button')).toBeNull();
  });
});

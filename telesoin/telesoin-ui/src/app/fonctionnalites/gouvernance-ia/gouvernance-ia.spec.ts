import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { LibellesDeLInterface } from '../../noyau/libelles';
import { GouvernanceIa, PERMISSION_CHOISIR_LE_MOTEUR } from './gouvernance-ia';
import {
  RegistreIa,
  VueAutorisationIa,
  VueGouvernanceIa,
  VueMoteurIa,
  VueSystemeDIa,
  lieuDuMoteur,
  natureDuMoteur,
  regimeDuSysteme,
} from './registre-ia';

const FICHE = {
  resultats: 'Une synthèse relue',
  limites: 'Période bornée',
  decisions: 'Décisions cliniques de la personne soignante',
  supervision: 'Revue professionnelle obligatoire',
  evaluation: 'Aucune EFVP consignée',
};

const REGLES: VueMoteurIa = {
  cle: 'interpretation-local',
  signature: 'Règles locales v1',
  fournisseur: 'plateforme (moteur intégré, aucun tiers)',
  pays: 'CA',
  region: 'hébergement de la plateforme',
  fondeSurUnModele: false,
  transmetHorsDuParc: false,
};

/** Moteur d'essai : fournisseur et région fictifs, nommés comme tels. */
export const MODELE_D_ESSAI: VueMoteurIa = {
  cle: 'interpretation-essai',
  signature: 'Modèle d’essai v1',
  fournisseur: 'Fournisseur d’essai (fictif)',
  pays: 'CA',
  region: 'Région d’essai (fictive)',
  fondeSurUnModele: true,
  transmetHorsDuParc: true,
};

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
      nom: 'Assistant du domicile',
      module: 'ia-assistance',
      finalite: 'Répondre aux questions de l’usager',
      sources: 'Prochaines mesures',
      moteur: 'Assistant local v1',
      transmetHorsDuParc: false,
      soumisALAutorisation: true,
      assujettissement: 'PAR_SON_MODULE',
      langue: 'fr',
      fiche: FICHE,
      moteurs: {
        retenu: { ...REGLES, cle: 'assistant-local', signature: 'Assistant local v1' },
        offerts: [{ ...REGLES, cle: 'assistant-local', signature: 'Assistant local v1' }],
        offreUnChoix: false,
        choix: [],
        empechement: null,
        choixNonOffert: null,
      },
    },
    {
      cle: 'interpretation',
      nom: 'Aide à l’interprétation clinique',
      module: 'dossier-sante',
      finalite: 'Proposer une lecture',
      sources: 'Mesures',
      moteur: 'Règles locales v1',
      transmetHorsDuParc: false,
      soumisALAutorisation: false,
      assujettissement: 'AUCUN_REGLES_DETERMINISTES',
      langue: 'fr',
      fiche: FICHE,
      moteurs: {
        retenu: REGLES,
        offerts: [REGLES, MODELE_D_ESSAI],
        offreUnChoix: true,
        choix: [
          {
            moteur: 'interpretation-local',
            effectifDu: '2027-03-16',
            motif: 'Retour aux règles locales',
            saisiPar: 'admin.gim',
            saisiA: '2027-03-16T15:00:00Z',
          },
        ],
        empechement: null,
        choixNonOffert: null,
      },
    },
  ],
};

/** Gouvernance de l'IA côté établissement (FONC-S13, ADR-0027) : registre en lecture, choix du moteur, export. */
describe('Gouvernance de l’IA — établissement', () => {
  let fixture: ComponentFixture<GouvernanceIa>;
  let http: HttpTestingController;

  function definir(permissions: readonly string[] | undefined): void {
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'admin.gim',
      nomAffichage: 'Administration',
      etablissement: 'SQ-GIM',
      nomEtablissement: 'Gaspésie',
      roles: ['ROLE_TS_ADMINISTRATION'],
      permissions,
    });
  }

  function creer(): void {
    fixture = TestBed.createComponent(GouvernanceIa);
    fixture.detectChanges();
  }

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
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem('telesoin.langue');
    document.documentElement.lang = 'fr';
  });

  it('ADR-0122 — en anglais : fiche traduite sans annonce, fiche en repli et saisies annoncées en français', async () => {
    definir(undefined);
    creer();
    const choix = TestBed.inject(LibellesDeLInterface).choisirLaLangue('en');
    http.expectOne(urlApi('/api/interface/libelles')).flush({
      'ecran.registre-ia.sources': 'Sources: {{sources}}',
      'ecran.registre-ia.a-partir-2': 'from {{effectifDu}}: {{motif}}',
    });
    await choix;
    await charger({
      ...GOUVERNANCE,
      usages: [{ ...GOUVERNANCE.usages[0], nom: 'Home assistant', sources: 'Next measurements', langue: 'en' },
        { ...GOUVERNANCE.usages[1], moteurs: { ...GOUVERNANCE.usages[1].moteurs, empechement: 'Autorisation expirée' } }],
    });
    const racine = fixture.nativeElement as HTMLElement;

    const noms = Array.from(racine.querySelectorAll('.usage__nom'));
    expect(noms.map((nom) => nom.getAttribute('lang'))).toEqual([null, 'fr']);
    expect(racine.querySelector('.usage .attenue span')?.parentElement?.textContent).toBe('Sources: Next measurements');
    expect(racine.querySelector('.usage .attenue span')?.hasAttribute('lang')).toBeFalse();
    expect(racine.querySelector('.rubriques dd')?.getAttribute('lang')).withContext('rubrique saisie').toBe('fr');
    const enFrancais = Array.from(racine.querySelectorAll('[lang="fr"]')).map((noeud) => noeud.textContent?.trim());
    expect(enFrancais).toEqual(jasmine.arrayContaining(['Usagers majeurs', 'Retour aux règles locales', 'Autorisation expirée',
      'Moteur local seulement · Usagers majeurs']));
    expect(racine.querySelector('h3[id="choix-interpretation"]')?.getAttribute('lang')).toBe('fr');
    expect(racine.querySelector('h3[id="choix-assistant"]')?.hasAttribute('lang')).toBeFalse();
  });

  it('montre la situation, les rubriques a) à e), les conditions, les décisions et les usages', async () => {
    creer();
    await charger(GOUVERNANCE);
    expect(texte()).toContain('IA autorisée.');
    expect(texte()).toContain('CISSS-GIM/2027-014');
    expect(texte()).toContain('e) Lieu d\'hébergement ou de traitement');
    expect(texte()).toContain('Renseignements de santé');
    expect(texte()).toContain('Moteur local seulement · Usagers majeurs');
    expect(texte()).toContain('Restriction');
    expect(texte()).toContain('aucune donnée ne sort du parc');
    expect(texte()).toContain('Registre des usages et fiches');
    expect(texte()).toContain('soumis à l’autorisation par son module');
    expect(texte()).toContain('règles déterministes : pas un système d’IA au sens du contrat (10.26)');
    expect(texte()).toContain('Supervision humaine');
    expect(texte()).toContain('Revue professionnelle obligatoire');
    expect(texte()).toContain('Fournisseur d’essai (fictif)');
    expect(texte()).toContain('Retour aux règles locales');
    const registre = (fixture.nativeElement as HTMLElement).querySelector('section[aria-labelledby="titre-gouvernance"]')!;
    expect(registre.querySelector('button')).withContext('le registre reste en lecture seule').toBeNull();
  });

  it('dit qu’un registre indisponible l’est, sans rien inventer', async () => {
    creer();
    await charger(null, 403);
    expect(texte()).toContain('Le registre est indisponible pour le moment.');
    expect(texte()).not.toContain('Moteurs retenus et inventaire');
  });

  it('sans la permission, aucun choix n’est offert; un système à moteur unique n’offre rien à choisir', async () => {
    definir(['plateforme.gouvernance-ia.consulter']);
    creer();
    await charger(GOUVERNANCE);
    expect(texte()).toContain("Le choix du moteur est réservé à l'administration de l'établissement.");
    expect(texte()).toContain('il n\'y a rien à choisir');
    expect((fixture.nativeElement as HTMLElement).querySelector('form')).toBeNull();
  });

  it('retient un moteur : date, motif, puis relit le registre', async () => {
    definir([PERMISSION_CHOISIR_LE_MOTEUR, 'plateforme.gouvernance-ia.consulter']);
    creer();
    await charger(GOUVERNANCE);
    const element = fixture.nativeElement as HTMLElement;
    const choix = element.querySelector<HTMLSelectElement>('#moteur-interpretation')!;
    expect(choix.options.length).toBe(2);
    expect(choix.options[1].textContent).toContain('modèle d’intelligence artificielle, autorisation écrite requise');
    choix.value = 'interpretation-essai';
    choix.dispatchEvent(new Event('change'));
    const effet = element.querySelector<HTMLInputElement>('#effet-interpretation')!;
    effet.value = '2027-04-01';
    effet.dispatchEvent(new Event('input'));
    const motif = element.querySelector<HTMLTextAreaElement>('#motif-interpretation')!;
    motif.value = 'Décision du comité';
    motif.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    element.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));

    const envoi = http.expectOne(urlApi('/api/gouvernance-ia/systemes/interpretation/moteur'));
    expect(envoi.request.method).toBe('POST');
    expect(envoi.request.body).toEqual({ moteur: 'interpretation-essai', effectifDu: '2027-04-01', motif: 'Décision du comité' });
    envoi.flush({});
    await new Promise((resolution) => setTimeout(resolution, 0));
    await charger(GOUVERNANCE);
    expect(element.querySelector<HTMLSelectElement>('#moteur-interpretation')!.value)
      .withContext('la saisie est remise au moteur retenu').toBe('interpretation-local');
  });

  it('un refus du serveur laisse la saisie en place, sans relire', async () => {
    definir(undefined);
    creer();
    await charger(GOUVERNANCE);
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    const envoi = http.expectOne(urlApi('/api/gouvernance-ia/systemes/interpretation/moteur'));
    expect(envoi.request.body).toEqual({ moteur: 'interpretation-local', effectifDu: null, motif: '' });
    envoi.flush({ detail: 'Un choix de moteur d’IA se motive.' }, { status: 422, statusText: 'Règle métier' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    http.expectNone(urlApi('/api/gouvernance-ia'));
  });

  it('exporte l’inventaire en fichier et le dit', async () => {
    definir(['plateforme.gouvernance-ia.consulter']);
    creer();
    await charger(GOUVERNANCE);
    const creation = spyOn(URL, 'createObjectURL').and.returnValue('blob:inventaire');
    const revocation = spyOn(URL, 'revokeObjectURL');
    const clic = spyOn(HTMLAnchorElement.prototype, 'click');
    const bouton = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')]
      .find((candidat) => candidat.textContent?.includes('Exporter l'))!;
    bouton.click();
    http.expectOne(urlApi('/api/gouvernance-ia/inventaire')).flush(new Blob(['{}']));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    expect(creation).toHaveBeenCalled();
    expect(clic).toHaveBeenCalled();
    expect(revocation).toHaveBeenCalledWith('blob:inventaire');
    expect(texte()).toMatch(/Inventaire exporté : inventaire-ia-SQ-GIM-\d{4}-\d{2}-\d{2}\.json\./);
  });

  it('un export en échec ne laisse rien entendre', async () => {
    creer();
    await charger(GOUVERNANCE);
    const bouton = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')]
      .find((candidat) => candidat.textContent?.includes('Exporter l'))!;
    bouton.click();
    http.expectOne(urlApi('/api/gouvernance-ia/inventaire')).flush(new Blob(['panne']), { status: 500, statusText: 'Panne' });
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
    expect(texte()).not.toContain('Inventaire exporté');
    expect(bouton.disabled).toBeFalse();
  });
});

/** ADR-0020 : chaque système dit pourquoi il est soumis à l'autorisation, ou pourquoi il ne l'est pas. */
describe('Régime d’un système au registre des usages', () => {
  const [assistant, interpretation] = GOUVERNANCE.usages as readonly VueSystemeDIa[];

  it('un modèle est soumis par son moteur, quel que soit son module', () => {
    expect(regimeDuSysteme({ ...interpretation, assujettissement: 'PAR_SON_MOTEUR', soumisALAutorisation: true }))
      .toBe('modèle d’intelligence artificielle : soumis à l’autorisation, quel que soit son module');
  });

  it('des règles déterministes ne sont pas de l’IA, et le registre le dit', () => {
    expect(regimeDuSysteme(interpretation)).toContain('pas un système d’IA au sens du contrat (10.26)');
    expect(regimeDuSysteme(interpretation)).toContain('décrit ici par transparence');
  });

  it('par son module : soumis ou non selon le descripteur', () => {
    expect(regimeDuSysteme(assistant)).toBe('soumis à l’autorisation par son module');
    expect(regimeDuSysteme({ ...assistant, soumisALAutorisation: false })).toBe('non soumis à l’autorisation');
  });

  it('dit le lieu et la nature d’un moteur en toutes lettres', () => {
    expect(lieuDuMoteur(MODELE_D_ESSAI)).toBe('Canada, Région d’essai (fictive)');
    expect(lieuDuMoteur({ ...MODELE_D_ESSAI, pays: 'FR', region: 'Paris' })).toBe('FR, Paris');
    expect(natureDuMoteur(MODELE_D_ESSAI)).toContain('autorisation écrite requise');
    expect(natureDuMoteur(REGLES)).toBe('règles déclarées, sans modèle');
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

  it('dit qu’un moteur retenu ne sert pas aujourd’hui, et qu’un moteur choisi a été retiré', () => {
    const [assistant, interpretation] = GOUVERNANCE.usages;
    const registre = rendre({
      ...GOUVERNANCE,
      usages: [
        assistant,
        {
          ...interpretation,
          moteurs: {
            ...interpretation.moteurs,
            retenu: MODELE_D_ESSAI,
            empechement: 'l’autorisation « X » a été retirée',
            choixNonOffert: 'interpretation-ancien',
          },
        },
      ],
    });
    const texte = registre.nativeElement.textContent as string;
    expect(texte).toContain('Ne sert pas aujourd\'hui.');
    expect(texte).toContain('l’autorisation « X » a été retirée');
    expect(texte).toContain('« interpretation-ancien »');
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

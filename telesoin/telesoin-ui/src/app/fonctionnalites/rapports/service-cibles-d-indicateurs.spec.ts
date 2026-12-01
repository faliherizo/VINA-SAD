import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import {
  CiblesDIndicateurs,
  RAPPORT_DE_LA_DUREE,
  RAPPORT_DES_USAGERS,
  ServiceCiblesDIndicateurs,
  finDuJour,
  lignesNommees,
} from './service-cibles-d-indicateurs';
import { VueRapport } from './service-rapports';

/** Addenda 1, Q33 (ADR-0175) : les cibles se lisent et se déclarent; le suivi relit les deux rapports à une date. */
describe('Service des cibles de Santé Québec', () => {
  let service: ServiceCiblesDIndicateurs;
  let http: HttpTestingController;

  const VUE: CiblesDIndicateurs = { aujourdHui: '2026-11-30', indicateurs: [], regroupements: {}, versions: [],
    peutDeclarer: false };

  function rapport(colonnes: string[], lignes: string[][]): VueRapport {
    return { code: 'x', titre: 'x', description: 'x', colonnes, descriptionsColonnes: colonnes, lignes,
      debut: '2026-10-31T04:00:00Z', fin: '2026-12-01T05:00:00Z', produitA: '2026-12-01T05:00:00Z',
      vide: lignes.length === 0 };
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ServiceCiblesDIndicateurs);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lit les cibles de l’établissement', async () => {
    const lues = service.lire();
    http.expectOne(urlApi('/api/rapports/cibles')).flush(VUE);
    expect(await lues).toEqual(VUE);
  });

  it('déclare une cible : un texte vide part comme « aucun », l’établissement ne nomme pas de regroupement', async () => {
    const declaree = service.declarer({ indicateur: 'USAGERS_EN_ATTENTE', statistique: 'NOMBRE', niveau: 'ETABLISSEMENT',
      regroupement: 'r-1', cible: ' 12 ', du: '2026-01-01', au: '', source: '  ' });
    const requete = http.expectOne(urlApi('/api/rapports/cibles'));
    expect(requete.request.method).toBe('POST');
    expect(requete.request.body).toEqual({ indicateur: 'USAGERS_EN_ATTENTE', statistique: 'NOMBRE',
      niveau: 'ETABLISSEMENT', valeur: null, cible: '12', du: '2026-01-01', au: null, source: null });
    requete.flush(VUE);
    expect(await declaree).toEqual(VUE);

    void service.declarer({ indicateur: 'DUREE_DE_L_ATTENTE', statistique: 'MEDIANE', niveau: 'SERVICE',
      regroupement: 'r-1', cible: null, du: '2026-01-01', au: '2026-12-31', source: 'Entente' });
    const service2 = http.expectOne(urlApi('/api/rapports/cibles'));
    expect(service2.request.body.valeur).toBe('r-1');
    expect(service2.request.body.cible).toBeNull();
    service2.flush(VUE);

    void service.declarer({ indicateur: 'DUREE_DE_L_ATTENTE', statistique: 'MEDIANE', niveau: 'PRIORITE',
      regroupement: 'p-1', cible: 12.5, du: '2026-01-01', au: '', source: '' });
    const nombre = http.expectOne(urlApi('/api/rapports/cibles'));
    expect(nombre.request.body.cible).toBe('12.5');
    nombre.flush(VUE);
  });

  it('suit les deux indicateurs de l’établissement sur les 30 jours qui finissent avec le jour choisi', async () => {
    const suivi = service.suivre('2026-11-30');
    const usagers = http.expectOne((r) => r.url === urlApi(`/api/rapports/${RAPPORT_DES_USAGERS}`));
    const durees = http.expectOne((r) => r.url === urlApi(`/api/rapports/${RAPPORT_DE_LA_DUREE}`));
    const fin = finDuJour('2026-11-30');
    expect(usagers.request.params.get('fin')).toBe(fin.toISOString());
    expect(usagers.request.params.get('filtre')).toBe('niveau:EGAL:ETABLISSEMENT');
    expect(new Date(usagers.request.params.get('debut')!).getDate()).toBe(new Date(2026, 10, 1).getDate());
    usagers.flush(rapport(['niveau', 'usagers_en_attente'], [['ETABLISSEMENT', '2']]));
    durees.flush(rapport(['niveau', 'attente', 'demandes'], [['ETABLISSEMENT', 'EN_COURS', '3'],
      ['ETABLISSEMENT', 'ECOULEE', '1']]));

    const lu = await suivi;
    expect(lu.usagers).toEqual({ niveau: 'ETABLISSEMENT', usagers_en_attente: '2' });
    expect(lu.enCours?.['demandes']).toBe('3');
    expect(lu.ecoulee?.['demandes']).toBe('1');
  });

  it('nomme les cellules d’un rapport par ses colonnes, vides si la ligne est courte', () => {
    expect(lignesNommees(rapport(['a', 'b'], [['1']]))).toEqual([{ a: '1', b: '' }]);
    expect(finDuJour('2026-02-28').getDate()).toBe(1);
  });
});

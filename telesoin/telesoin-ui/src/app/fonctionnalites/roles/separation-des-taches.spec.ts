import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { SeparationDesTaches } from './separation-des-taches';

/**
 * Séparation des tâches (critère 18.8) : l'administration déclare deux permissions incompatibles avec un
 * motif, les voit listées, les lève; les erreurs évidentes se disent près du formulaire.
 */
describe('Séparation des tâches', () => {
  let fixture: ComponentFixture<SeparationDesTaches>;
  let http: HttpTestingController;
  let ecran: Record<string, (...args: never[]) => unknown>;

  const adresse = urlApi('/api/administration/roles/incompatibilites');
  const proposer = 'conservation.epurations.proposer';
  const approuver = 'conservation.epurations.approuver';
  const regle = {
    id: 'i1',
    premiere: approuver,
    seconde: proposer,
    motif: 'Qui propose n’approuve pas',
    declareePar: 'admin.gim',
    declareeLe: '2026-11-24T15:00:00Z',
  };

  async function repondre(regles: object[] = [regle]): Promise<void> {
    await fixture.whenStable();
    http.match((r) => r.method === 'GET' && r.url === adresse).forEach((r) => r.flush(regles));
    await new Promise((resolution) => setTimeout(resolution, 0));
    fixture.detectChanges();
  }

  function texte(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function saisir(une: string, autre: string, motif: string): void {
    (ecran['une'] as unknown as { set(v: string): void }).set(une);
    (ecran['autre'] as unknown as { set(v: string): void }).set(autre);
    (ecran['motif'] as unknown as { set(v: string): void }).set(motif);
  }

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [SeparationDesTaches],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(SeparationDesTaches);
    fixture.componentRef.setInput('permissions', [approuver, proposer]);
    ecran = fixture.componentInstance as never;
    fixture.detectChanges();
    await repondre();
  });

  afterEach(() => http.verify());

  it('liste les incompatibilités avec leur motif et leur signature, et offre les permissions', () => {
    expect(texte()).toContain(approuver);
    expect(texte()).toContain('Qui propose n’approuve pas');
    expect(texte()).toContain('déclarée par admin.gim');
    expect(texte()).toContain(`Lever l'incompatibilité ${approuver} et ${proposer}`);
    expect((fixture.nativeElement as HTMLElement).querySelectorAll('#incompatibilite-autre option').length).toBe(3);
  });

  it('sans règle, le dit; un échec de lecture aussi, sans rien inventer', async () => {
    void (ecran['charger'] as () => Promise<void>)();
    await repondre([]);
    expect(texte()).toContain('Aucune incompatibilité déclarée.');
    const lecture = ecran['charger']() as Promise<void>;
    http.expectOne(adresse).flush({}, { status: 500, statusText: 'Erreur' });
    await lecture;
    fixture.detectChanges();
    expect(texte()).toContain('Aucune incompatibilité déclarée.');
  });

  it('refuse près du formulaire une saisie incomplète ou une même permission deux fois, sans rien envoyer', async () => {
    saisir(proposer, '', 'm');
    await (ecran['declarer']() as Promise<void>);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')!.textContent).toContain('deux permissions');
    saisir(proposer, proposer, '  ');
    await (ecran['declarer']() as Promise<void>);
    expect((ecran['erreur'] as unknown as () => string)()).toContain('motif');
    saisir(proposer, proposer, 'm');
    await (ecran['declarer']() as Promise<void>);
    expect((ecran['erreur'] as unknown as () => string)()).toContain('différentes');
    saisir('', approuver, 'm');
    await (ecran['declarer']() as Promise<void>);
    expect((ecran['erreur'] as unknown as () => string)()).toContain('deux permissions');
  });

  it('déclare une incompatibilité, vide le formulaire et le dit; un refus garde la saisie', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    saisir(proposer, approuver, '  Qui propose n’approuve pas ');
    const refus = ecran['declarer']() as Promise<void>;
    http.expectOne((r) => r.method === 'POST').flush({}, { status: 422, statusText: 'Refus' });
    await refus;
    expect((ecran['une'] as unknown as () => string)()).toBe(proposer);

    const envoi = ecran['declarer']() as Promise<void>;
    const requete = http.expectOne((r) => r.method === 'POST' && r.url === adresse);
    expect(requete.request.body).toEqual({ une: proposer, autre: approuver, motif: 'Qui propose n’approuve pas' });
    requete.flush({});
    await repondre();
    await envoi;
    expect((ecran['une'] as unknown as () => string)()).toBe('');
    expect((ecran['motif'] as unknown as () => string)()).toBe('');
    expect((ecran['erreur'] as unknown as () => string)()).toBe('');
    expect(succes).toHaveBeenCalledWith('Incompatibilité déclarée', jasmine.stringContaining(proposer));
  });

  it('lève une incompatibilité et le dit', async () => {
    const succes = spyOn(TestBed.inject(Notifications), 'succes');
    const bouton = [...(fixture.nativeElement as HTMLElement).querySelectorAll('button')].find((candidat) =>
      candidat.textContent?.includes('Lever'),
    )!;
    bouton.click();
    http.expectOne(`${adresse}/i1/levee`).flush(null);
    await repondre([]);
    expect(succes).toHaveBeenCalledWith('Incompatibilité levée', jasmine.stringContaining('la levée reste inscrite'));
    expect(texte()).toContain('Aucune incompatibilité déclarée.');
  });

  it('les sélecteurs suivent la saisie', () => {
    const une = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('#incompatibilite-une')!;
    une.value = approuver;
    une.dispatchEvent(new Event('change'));
    const autre = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('#incompatibilite-autre')!;
    autre.value = proposer;
    autre.dispatchEvent(new Event('change'));
    const motif = (fixture.nativeElement as HTMLElement).querySelector<HTMLTextAreaElement>('#incompatibilite-motif')!;
    motif.value = 'Deux personnes';
    motif.dispatchEvent(new Event('input'));
    expect((ecran['une'] as unknown as () => string)()).toBe(approuver);
    expect((ecran['autre'] as unknown as () => string)()).toBe(proposer);
    expect((ecran['motif'] as unknown as () => string)()).toBe('Deux personnes');
  });
});

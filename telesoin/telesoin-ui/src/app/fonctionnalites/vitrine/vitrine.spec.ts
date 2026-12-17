import { ViewportScroller } from '@angular/common';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { CritereFilme, Manifeste, VideosDesExigences, adresseDuFichier } from './videos-des-exigences';
import { Vitrine } from './vitrine';

/**
 * Vitrine et démonstration filmée des exigences fonctionnelles (ADR-0147, US-546).
 *
 * <p>Ce qui est éprouvé, ce sont les décisions de l'écran : dire qu'aucune vidéo n'est disponible plutôt que d'en
 * inventer, ne jamais lire ni télécharger une vidéo avant qu'on la demande, décrire chaque vidéo à côté d'elle, et
 * nommer les cas sans vidéo avec leur raison.
 */

const VIDEO = { mp4: 'film/film-complet.mp4', webm: 'film/film-complet.webm', poster: 'film/film-complet.jpg', duree: 3725 };

function critere(id: string, section: number, video: CritereFilme['video'], cas: CritereFilme['cas']): CritereFilme {
  return { id, titre: `Critère ${id}`, statut: section === 1 ? 'implementee' : 'partielle', section, titreDeLaSection: `Section ${section} du Devis`, video, cas };
}

function manifeste(remplacements: Partial<Manifeste> = {}): Manifeste {
  return {
    version: 1,
    base: '',
    totaux: { criteres: 3, cas: 6, applicables: 4, reussis: 2, echoues: 1, nonFilmes: 1, nonApplicables: 2, dureeDuFilm: 3725 },
    film: VIDEO,
    criteres: [
      critere('1.1', 1, { mp4: 'criteres/1.1.mp4', webm: 'criteres/1.1.webm', poster: 'criteres/1.1.jpg', duree: 65 }, [
        { id: 'EF-1.1-1', titre: 'servi en français', resultat: 'reussi',
          video: { mp4: 'cas/EF-1.1-1.mp4', webm: 'cas/EF-1.1-1.webm', poster: 'cas/EF-1.1-1.jpg', duree: 12 } },
        { id: 'EF-1.1-4', titre: 'export PDF', resultat: 'non-applicable', motif: 'non livré' },
        { id: 'EF-1.1-5', titre: 'en échec', resultat: 'echoue' },
      ]),
      critere('1.2', 1, null, [
        { id: 'EF-1.2-1', titre: 'jamais joué', resultat: 'non-filme' },
        { id: 'EF-1.2-2', titre: 'externe', resultat: 'non-applicable', motif: 'QR-24' },
      ]),
      critere('7.1', 7, { mp4: 'criteres/7.1.mp4', webm: 'criteres/7.1.webm', poster: 'criteres/7.1.jpg', duree: 30 }, [
        { id: 'EF-7.1-1', titre: 'service rendu', resultat: 'reussi',
          video: { mp4: 'cas/EF-7.1-1.mp4', webm: 'cas/EF-7.1-1.webm', poster: 'cas/EF-7.1-1.jpg', duree: 30 } },
      ]),
    ],
    ...remplacements,
  };
}

describe('Vitrine', () => {
  let lire: jasmine.Spy<() => Promise<Manifeste | null>>;

  beforeEach(() => {
    lire = jasmine.createSpy('lire');
    TestBed.configureTestingModule({
      imports: [Vitrine],
      providers: [provideRouter([]), { provide: VideosDesExigences, useValue: { lire } }],
    });
  });

  async function ouvrir(contenu: Manifeste | null): Promise<ComponentFixture<Vitrine>> {
    lire.and.resolveTo(contenu);
    const fixture = TestBed.createComponent(Vitrine);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture;
  }

  function racine(fixture: ComponentFixture<Vitrine>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function bouton(fixture: ComponentFixture<Vitrine>, id: string): HTMLButtonElement {
    return racine(fixture).querySelector<HTMLButtonElement>(`button[aria-controls="critere-${id.replace('.', '-')}"]`)!;
  }

  it('replie les rubriques derrière « Menu » (ADR-0195) et les referme au choix d’une rubrique', async () => {
    const fixture = await ouvrir(null);
    const menu = racine(fixture).querySelector<HTMLButtonElement>('button[aria-controls="rubriques-vitrine"]')!;
    const rubriques = racine(fixture).querySelector<HTMLElement>('#rubriques-vitrine')!;
    expect(menu.textContent?.trim()).toBe('Menu');
    expect(menu.getAttribute('aria-expanded')).toBe('false');

    menu.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('true');
    expect(rubriques.classList).toContain('entete__nav--ouverte');

    rubriques.querySelector<HTMLAnchorElement>('a')!.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('false');
    expect(rubriques.classList).not.toContain('entete__nav--ouverte');

    menu.click();
    menu.click();
    fixture.detectChanges();
    expect(menu.getAttribute('aria-expanded')).toBe('false');
  });

  it('annonce le chargement tant que le manifeste n’est pas lu', () => {
    lire.and.returnValue(new Promise(() => undefined));
    const fixture = TestBed.createComponent(Vitrine);
    fixture.detectChanges();
    expect(racine(fixture).querySelector('#demonstration [role="status"]')?.textContent).toContain('Chargement de la démonstration');
  });

  it('dit qu’aucune vidéo n’est disponible sans manifeste, sans lecteur ni liste inventés', async () => {
    const fixture = await ouvrir(null);
    expect(racine(fixture).querySelector('#demonstration')?.textContent).toContain("Aucune vidéo n'est disponible");
    expect(racine(fixture).querySelectorAll('video').length).toBe(0);
    expect(racine(fixture).querySelectorAll('.critere').length).toBe(0);
  });

  it('dit aussi qu’aucune vidéo n’est disponible quand le manifeste n’a pas de film', async () => {
    const fixture = await ouvrir(manifeste({ film: null }));
    expect(racine(fixture).textContent).toContain("Aucune vidéo n'est disponible");
  });

  it('montre le film complet muet, sans préchargement ni sous-titre, décrit à côté de lui', async () => {
    const fixture = await ouvrir(manifeste());
    const film = racine(fixture).querySelector('video')!;
    expect(film.getAttribute('preload')).toBe('none');
    expect(film.hasAttribute('autoplay')).toBeFalse();
    expect(film.hasAttribute('controls')).toBeTrue();
    expect(film.querySelectorAll('track').length).toBe(0);
    expect(film.getAttribute('poster')).toBe('assets/videos-des-exigences/film/film-complet.jpg');
    expect([...film.querySelectorAll('source')].map((source) => source.getAttribute('type'))).toEqual(['video/mp4', 'video/webm']);

    const description = racine(fixture).querySelector(`#${film.getAttribute('aria-describedby')}`)!;
    expect(description.textContent).toContain('Durée : 1:02:05');
    expect(description.textContent).toContain('les 2 critères filmés');
  });

  it('dresse le bilan des cas, échecs exclus compris', async () => {
    const texte = racine(await ouvrir(manifeste())).textContent!;
    expect(texte).toContain('2 cas filmés et réussis sur 4 cas applicables, pour 3 critères fonctionnels');
    expect(texte).toContain('1 cas en échec à l\'enregistrement');
  });

  it('tait la ligne des échecs quand il n’y en a aucun', async () => {
    const contenu = manifeste();
    const texte = racine(await ouvrir({ ...contenu, totaux: { ...contenu.totaux, echoues: 0 } })).textContent!;
    expect(texte).not.toContain('en échec à l\'enregistrement');
  });

  it('range les critères par section, repliés, avec leur statut et leur durée', async () => {
    const fixture = await ouvrir(manifeste());
    const sections = [...racine(fixture).querySelectorAll('h4.demonstration__section')].map((titre) => titre.textContent!.trim());
    expect(sections).toEqual([jasmine.stringContaining('Section 1'), jasmine.stringContaining('Section 7')]);
    expect(sections[0]).toContain('Section 1 du Devis');
    expect(bouton(fixture, '1.1').getAttribute('aria-expanded')).toBe('false');
    expect(bouton(fixture, '1.1').textContent).toContain('Conforme');
    expect(bouton(fixture, '1.1').textContent).toContain('1:05');
    expect(bouton(fixture, '1.2').textContent).toContain('Sans vidéo');
    expect(bouton(fixture, '7.1').textContent).toContain('Partiel');
    expect(racine(fixture).querySelectorAll('video').length).toBe(1);
  });

  it('ouvre un critère : sa vidéo, la description de ses cas, et le lien vers chacun', async () => {
    const fixture = await ouvrir(manifeste());
    bouton(fixture, '1.1').click();
    fixture.detectChanges();

    expect(bouton(fixture, '1.1').getAttribute('aria-expanded')).toBe('true');
    const panneau = racine(fixture).querySelector('#critere-1-1')!;
    const video = panneau.querySelector('video')!;
    expect(video.getAttribute('preload')).toBe('none');
    const description = panneau.querySelector(`#${video.getAttribute('aria-describedby')}`)!;
    expect(description.textContent).toContain('EF-1.1-1');
    expect(description.textContent).toContain('servi en français');
    const lien = description.querySelector('a')!;
    expect(lien.getAttribute('href')).toBe('assets/videos-des-exigences/cas/EF-1.1-1.mp4');
    expect(lien.textContent).toContain('Vidéo du cas EF-1.1-1 seul (0:12)');
  });

  it('lit un film narré de la campagne OVH : MP4 seul, narration écrite à côté de chaque cas', async () => {
    const narre = { mp4: 'cas/OVH-7.1-1.mp4', poster: 'cas/OVH-7.1-1.jpg', duree: 21 };
    const fixture = await ouvrir(manifeste({
      film: { mp4: 'film/film-complet.mp4', poster: 'film/film-complet.jpg', duree: 2053 },
      criteres: [critere('7.1', 7, { mp4: 'criteres/7.1.mp4', poster: 'criteres/7.1.jpg', duree: 21 }, [
        { id: 'OVH-7.1-1', titre: 'service rendu', resultat: 'reussi', description: "L'infirmière confirme le service rendu.", video: narre },
      ])],
    }));
    const film = racine(fixture).querySelector('video')!;
    expect([...film.querySelectorAll('source')].map((source) => source.getAttribute('type'))).toEqual(['video/mp4']);

    bouton(fixture, '7.1').click();
    fixture.detectChanges();
    const panneau = racine(fixture).querySelector('#critere-7-1')!;
    const description = panneau.querySelector(`#${panneau.querySelector('video')!.getAttribute('aria-describedby')}`)!;
    expect(description.querySelector('.cas__description')?.textContent).toBe("L'infirmière confirme le service rendu.");
  });

  it('décrit le film par profil acte par acte : début, exigence et ce que montre chaque diapositive', async () => {
    const fixture = await ouvrir(manifeste({
      film: { mp4: 'film/film-complet.mp4', poster: 'film/film-complet.jpg', duree: 6400, actes: [
        { titre: 'Super-administration de la plateforme', debut: 0, chapitres: [
          { id: 'DEMO-SUP-01', titre: 'Solution en français', criteres: ['1.1'], debut: 0, description: "L'exploitant se connecte." },
          { id: 'DEMO-SUP-02', titre: 'Établissements', criteres: ['1.2', '1.3'], debut: 29, description: 'Deux établissements.' },
        ] },
        { titre: 'Sécurité du compte, VINA Time et IA', debut: 3725, chapitres: [
          { id: 'DEMO-SEC-01', titre: 'Second facteur', criteres: ['17.6'], debut: 3725, description: 'Le code est demandé.' },
        ] },
      ] },
    }));
    const film = racine(fixture).querySelector('video')!;
    const description = racine(fixture).querySelector(`#${film.getAttribute('aria-describedby')}`)!;
    expect(description.textContent).toContain('une démonstration en 2 actes, un par profil d\'utilisateur, en 3 diapositives');
    expect(description.textContent).not.toContain('critères filmés');

    const actes = [...racine(fixture).querySelectorAll('.actes-du-film > li')];
    expect(actes.map((acte) => acte.querySelector('summary')!.textContent!.trim())).toEqual([
      '0:00 — Super-administration de la plateforme (2 diapositives)',
      '1:02:05 — Sécurité du compte, VINA Time et IA (1 diapositives)',
    ]);
    const premier = actes[0]!.querySelectorAll('.actes-du-film__chapitres > li');
    expect(premier[1]!.querySelector('.actes-du-film__titre')!.textContent!.trim()).toBe('0:29 · 1.2, 1.3 — Établissements');
    expect(premier[1]!.textContent).toContain('Deux établissements.');
  });

  it('garde la description par critère quand le film n’a pas d’actes', async () => {
    const fixture = await ouvrir(manifeste());
    expect(racine(fixture).querySelector('.actes-du-film')).toBeNull();
  });

  it('tait la narration d’un cas qui n’en a pas', async () => {
    const fixture = await ouvrir(manifeste());
    bouton(fixture, '1.1').click();
    fixture.detectChanges();
    expect(racine(fixture).querySelector('#critere-1-1 .cas__description')).toBeNull();
  });

  it('nomme les cas sans vidéo et leur raison', async () => {
    const fixture = await ouvrir(manifeste());
    bouton(fixture, '1.1').click();
    bouton(fixture, '1.2').click();
    fixture.detectChanges();

    const premier = racine(fixture).querySelector('#critere-1-1')!.textContent!;
    expect(premier).toContain('Non applicable :');
    expect(premier).toContain('non livré');
    expect(premier).toContain("En échec à l'enregistrement : vidéo exclue.");
    const second = racine(fixture).querySelector('#critere-1-2')!;
    expect(second.querySelector('video')).toBeNull();
    expect(second.textContent).toContain('Aucune vidéo pour ce critère');
    expect(second.textContent).toContain('Pas encore filmé.');
    expect(second.textContent).toContain('QR-24');
  });

  it('replie un critère ouvert', async () => {
    const fixture = await ouvrir(manifeste());
    bouton(fixture, '7.1').click();
    fixture.detectChanges();
    bouton(fixture, '7.1').click();
    fixture.detectChanges();
    expect(bouton(fixture, '7.1').getAttribute('aria-expanded')).toBe('false');
    expect(racine(fixture).querySelector('#critere-7-1')).toBeNull();
  });

  it('marque en français les textes venus des données d’essai', async () => {
    const fixture = await ouvrir(manifeste());
    expect(bouton(fixture, '1.1').querySelector('.critere__nom')!.getAttribute('lang')).toBe('fr');
  });

  it('lit les fichiers sur le stockage que le manifeste désigne', async () => {
    const fixture = await ouvrir(manifeste({ base: 'https://stockage.example/videos/' }));
    expect(racine(fixture).querySelector('video source')!.getAttribute('src')).toBe('https://stockage.example/videos/film/film-complet.mp4');
  });

  it('formate les durées en minutes, et en heures passé l’heure', async () => {
    const fixture = await ouvrir(manifeste({ film: { ...VIDEO, duree: 59.6 } }));
    expect(racine(fixture).querySelector('.lecteur__duree')!.textContent).toContain('1:00');
  });

  it('propose de se connecter sans session, d’ouvrir l’application avec une session', async () => {
    let fixture = await ouvrir(null);
    expect(racine(fixture).textContent).toContain('Se connecter');
    TestBed.inject(ContexteUtilisateur).definir({
      identifiant: 'p', nomAffichage: 'P', etablissement: 'E', nomEtablissement: 'E', roles: ['ROLE_TS_INTERVENANT'],
    });
    fixture = await ouvrir(null);
    expect(racine(fixture).textContent).toContain("Ouvrir l'application");
  });

  it('redéfile vers l’ancre demandée une fois la démonstration rendue', async () => {
    const defilement = TestBed.inject(ViewportScroller);
    const vers = spyOn(defilement, 'scrollToAnchor');
    await TestBed.inject(Router).navigateByUrl('/#pour-qui');
    const fixture = await ouvrir(manifeste());
    fixture.detectChanges();
    await fixture.whenStable();
    expect(vers).toHaveBeenCalledWith('pour-qui');
  });
});

describe('VideosDesExigences', () => {
  let lecteur: VideosDesExigences;

  beforeEach(() => {
    lecteur = TestBed.inject(VideosDesExigences);
  });

  it('lit le manifeste servi à côté des vidéos, sans cache', async () => {
    const appel = spyOn(window, 'fetch').and.resolveTo(new Response(JSON.stringify(manifeste()), { status: 200 }));
    expect((await lecteur.lire())?.criteres.length).toBe(3);
    expect(appel).toHaveBeenCalledWith('assets/videos-des-exigences/manifeste.json', { cache: 'no-store' });
  });

  it('ne vaut rien quand il manque', async () => {
    spyOn(window, 'fetch').and.resolveTo(new Response('', { status: 404 }));
    expect(await lecteur.lire()).toBeNull();
  });

  it('ne vaut rien quand il est d’une autre version', async () => {
    spyOn(window, 'fetch').and.resolveTo(new Response(JSON.stringify({ version: 2, criteres: [], totaux: {} }), { status: 200 }));
    expect(await lecteur.lire()).toBeNull();
  });

  it('ne vaut rien quand il est illisible ou que le réseau manque', async () => {
    const appel = spyOn(window, 'fetch').and.resolveTo(new Response('pas du JSON', { status: 200 }));
    expect(await lecteur.lire()).toBeNull();
    appel.and.rejectWith(new TypeError('réseau'));
    expect(await lecteur.lire()).toBeNull();
    appel.and.resolveTo(new Response('null', { status: 200 }));
    expect(await lecteur.lire()).toBeNull();
  });

  it('résout l’adresse d’un fichier contre le dossier servi ou le stockage désigné', () => {
    expect(adresseDuFichier(manifeste(), 'cas/EF-1.1-1.mp4')).toBe('assets/videos-des-exigences/cas/EF-1.1-1.mp4');
    expect(adresseDuFichier(manifeste({ base: 'https://s.example/v/' }), 'a.mp4')).toBe('https://s.example/v/a.mp4');
  });
});

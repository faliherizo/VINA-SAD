import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { Jour } from './service-horaires';
import { SemaineDeLIntervenant } from './semaine-de-l-intervenant';

@Component({
  imports: [SemaineDeLIntervenant],
  template: `<ts-semaine-de-l-intervenant [jours]="jours()" [libelle]="libelle()" />`,
})
class Hote {
  readonly jours = signal<readonly Jour[]>([]);
  readonly libelle = signal<string | undefined>(undefined);
}

const LUNDI: Jour = {
  date: '2026-11-30', libelle: 'Lundi 30 novembre', statut: 'PARTIEL', libelleStatut: 'Partiellement disponible',
  disponibles: [{ debut: '08:00', fin: '12:00' }, { debut: '13:00', fin: '16:00' }],
  absences: [{ type: 'Formation', debut: '12:00', fin: '13:00' }],
};
const MARDI: Jour = {
  date: '2026-12-01', libelle: 'Mardi 1er décembre', statut: 'AUCUN_QUART', libelleStatut: 'Aucun quart',
  disponibles: [], absences: [],
};

/** La semaine d'un intervenant, un jour par entrée (critère 5.1, ADR-0033). */
describe('Semaine de l’intervenant', () => {
  function monter(libelle?: string): HTMLElement {
    const fixture = TestBed.createComponent(Hote);
    fixture.componentInstance.jours.set([LUNDI, MARDI]);
    fixture.componentInstance.libelle.set(libelle);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  const texte = (element: Element | null | undefined): string => element?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  it('dit chaque jour : statut en toutes lettres, heures disponibles en clair, plages dans l’ordre de la journée', () => {
    const page = monter();
    const jours = [...page.querySelectorAll('li.calendrier__colonne')];
    expect(jours.map((jour) => jour.getAttribute('data-statut'))).toEqual(['PARTIEL', 'AUCUN_QUART']);
    expect(texte(jours[0].querySelector('h3'))).toBe(
      'Lundi 30 novembre Partiellement disponible Heures disponibles : 08:00 – 12:00, 13:00 – 16:00');
    expect([...jours[0].querySelectorAll('.calendrier__plages > li')].map(texte)).toEqual([
      '08:00 – à 12:00 Disponible', '12:00 – à 13:00 Absence (Formation)', '13:00 – à 16:00 Disponible',
    ]);
    expect(jours[0].querySelectorAll('.calendrier__plage--absence').length).toBe(1);
    expect(texte(jours[1].querySelector('h3'))).toBe('Mardi 1er décembre Aucun quart Heures disponibles : aucune');
    expect(jours[1].querySelectorAll('.calendrier__plages > li').length).toBe(0);
  });

  it('place les plages à leur heure : grille de 8 h à 18 h, une heure par 72 px, sans voie superflue', () => {
    const page = monter();
    const grille = page.querySelector<HTMLElement>('.calendrier__grille')!;
    expect(grille.style.getPropertyValue('--hauteur')).toBe('720px');
    expect(grille.style.getPropertyValue('--colonnes')).toBe('2');
    const plages = [...page.querySelectorAll<HTMLElement>('.calendrier__plages > li')];
    expect(plages.map((plage) => plage.style.getPropertyValue('--haut'))).toEqual(['0px', '288px', '360px']);
    expect(plages.map((plage) => plage.style.getPropertyValue('--voies'))).toEqual(['1', '1', '1']);
    expect([...page.querySelectorAll('.calendrier__repere')].map(texte)[0]).toBe('08:00');
  });

  it('une absence d’une journée entière va dans la rangée « Toute la journée », pas sur la grille', () => {
    const fixture = TestBed.createComponent(Hote);
    fixture.componentInstance.jours.set([{
      ...MARDI, statut: 'ABSENT', libelleStatut: 'Absent',
      absences: [{ type: 'Vacances', debut: '00:00', fin: '24:00' }],
    }]);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(texte(page.querySelector('.calendrier__entiere'))).toBe('Absence (Vacances) : 00:00 – 24:00');
    expect(page.querySelectorAll('.calendrier__plages > li').length).toBe(0);
    expect(page.querySelector<HTMLElement>('.calendrier__grille')!.style.getPropertyValue('--hauteur')).toBe('720px');
  });

  it('une plage brève se montre sur une ligne, sans pousser sa voisine dans une autre voie', () => {
    const fixture = TestBed.createComponent(Hote);
    fixture.componentInstance.jours.set([{
      ...LUNDI, disponibles: [{ debut: '12:30', fin: '13:00' }], absences: [{ type: 'Formation', debut: '13:00', fin: '15:00' }],
    }]);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    const plages = [...page.querySelectorAll<HTMLElement>('.calendrier__plages > li')];
    expect(plages.map((plage) => plage.style.getPropertyValue('--voies'))).toEqual(['1', '1']);
    expect(plages[0].querySelector('.calendrier__plage--breve')).not.toBeNull();
    expect(plages[1].querySelector('.calendrier__plage--breve')).toBeNull();
  });

  it('nomme la liste par le libellé reçu, sinon « Jours de la semaine »', () => {
    expect(monter().querySelector('ol')?.getAttribute('aria-label')).toBe('Jours de la semaine');
    expect(monter('Semaine de inf.roy').querySelector('ol')?.getAttribute('aria-label')).toBe('Semaine de inf.roy');
  });
});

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

  it('dit chaque jour : statut en toutes lettres, heures disponibles en clair, absences', () => {
    const page = monter();
    const jours = [...page.querySelectorAll('li.jour')];
    expect(jours.map((jour) => jour.getAttribute('data-statut'))).toEqual(['PARTIEL', 'AUCUN_QUART']);
    expect(jours[0].querySelector('h3')?.textContent).toBe('Lundi 30 novembre');
    expect(jours[0].querySelector('.statut')?.textContent).toBe('Partiellement disponible');
    expect([...jours[0].querySelectorAll('.detail')].map((p) => p.textContent)).toEqual([
      'Heures disponibles : 08:00 – 12:00, 13:00 – 16:00', 'Absence (Formation) : 12:00 – 13:00',
    ]);
    expect([...jours[1].querySelectorAll('.detail')].map((p) => p.textContent)).toEqual(['Heures disponibles : aucune']);
  });

  it('nomme la liste par le libellé reçu, sinon « Jours de la semaine »', () => {
    expect(monter().querySelector('ol')?.getAttribute('aria-label')).toBe('Jours de la semaine');
    expect(monter('Semaine de inf.roy').querySelector('ol')?.getAttribute('aria-label')).toBe('Semaine de inf.roy');
  });
});

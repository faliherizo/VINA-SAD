// Essais de la page HTML hors ligne : node --test 'outils/releve-des-horaires/*.test.mjs'
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, it } from 'node:test';
import { echapper, rendreLeHtml } from './html.mjs';

const EXEMPLE = JSON.parse(readFileSync(new URL('./exemple/releve-exemple.json', import.meta.url), 'utf8'));

describe('rendreLeHtml', () => {
  const html = rendreLeHtml(EXEMPLE);

  it('est une page autonome en français, sans script ni ressource externe', () => {
    assert.match(html, /^<!DOCTYPE html>\n<html lang="fr">/);
    assert.match(html, /<meta name="viewport" content="width=device-width, initial-scale=1">/);
    assert.doesNotMatch(html, /<script|<link|src=|https?:\/\//);
    assert.match(html, /<title>Relevé des horaires — CISSS-GASPESIE — du 2026-12-11 au 2026-12-26<\/title>/);
  });

  it('regroupe les rendez-vous par jour, dans l\'ordre, avec un sommaire de liens', () => {
    assert.match(html, /<a href="#j-2026-12-12">samedi 12 décembre 2026 \(2\)<\/a>/);
    assert.match(html, /<a href="#j-2026-12-15">mardi 15 décembre 2026 \(1\)<\/a>/);
    assert.ok(html.indexOf('id="j-2026-12-12"') < html.indexOf('id="j-2026-12-15"'));
    assert.match(html, /3 rendez-vous/);
  });

  it('porte, pour chaque rendez-vous, ce que 17.6 exige : heure, intervenants, adresse, tâches', () => {
    assert.match(html, /<h3 id="rv-6f1c0b8e-0000-4000-8000-000000000001">09:00–09:45 · Louise Tremblay<\/h3>/);
    assert.match(html, /<dt>Intervenants<\/dt><dd>Julie Tremblay<\/dd>/);
    assert.match(html, /<dd>12, rue des Érables, Gaspé \(Québec\) G4X 1A1<br>Entrée arrière; sonner deux fois<\/dd>/);
    assert.match(html, /<li>Rappeler la pharmacie — échéance 2026-12-12<\/li>/);
    assert.match(html, /<dt>Statut<\/dt><dd>Déplacé<\/dd>/);
    assert.match(html, /<dd>Marc Côté, Julie Tremblay<\/dd>/);
  });

  it('dit ce qui manque plutôt que de laisser un vide', () => {
    assert.match(html, /10:00–10:45 · Rencontre sans usager/);
    assert.match(html, /<dd><span class="vide">aucun<\/span><\/dd>/);
  });

  it('se rabat sur l\'identifiant ou le code quand le nom ou le libellé manque', () => {
    const rv = { ...EXEMPLE.rendezVous[0], affectations: [{ intervenant: 'inf.x', nom: null }],
      service: { code: 'SOINS', libelle: null }, mode: { code: 'PRESENCE', libelle: null },
      usager: { ...EXEMPLE.rendezVous[0].usager, prenom: null, adresse: { ...EXEMPLE.rendezVous[0].usager.adresse,
        indications: null } }, taches: [{ libelle: 'Sans échéance', echeance: null }] };
    const page = rendreLeHtml({ ...EXEMPLE, rendezVous: [rv] });
    assert.match(page, /<dd>inf\.x<\/dd>/);
    assert.match(page, /<dd>SOINS<\/dd>/);
    assert.match(page, /09:00–09:45 · Tremblay</);
    assert.match(page, /<dd>12, rue des Érables, Gaspé \(Québec\) G4X 1A1<\/dd>/);
    assert.match(page, /<li>Sans échéance<\/li>/);
  });

  it('omet les lignes sans valeur, sans planter sur les listes absentes', () => {
    const rv = { ...EXEMPLE.rendezVous[2], equipe: null, service: null, mode: null, lieu: null, taches: undefined };
    const page = rendreLeHtml({ ...EXEMPLE, rendezVous: [rv] });
    assert.doesNotMatch(page, /<dt>(Équipe|Service|Mode|Lieu|Tâches|Adresse)<\/dt>/);
  });

  it('annonce un relevé vide sans sommaire', () => {
    const page = rendreLeHtml({ ...EXEMPLE, rendezVous: [] });
    assert.match(page, /Aucun rendez-vous dans la fenêtre relevée\./);
    assert.doesNotMatch(page, /<nav/);
  });

  it('échappe toute donnée venue du relevé', () => {
    const rv = { ...EXEMPLE.rendezVous[0], lieu: '<img src=x onerror=alert(1)>' };
    const page = rendreLeHtml({ ...EXEMPLE, etablissement: 'A&B', rendezVous: [rv] });
    assert.match(page, /&lt;img src=x onerror=alert\(1\)&gt;/);
    assert.match(page, /établissement A&amp;B/);
  });
});

describe('echapper', () => {
  it('neutralise les cinq caractères actifs et rend vide une valeur absente', () => {
    assert.equal(echapper(`<a href="x">'&'</a>`), '&lt;a href=&quot;x&quot;&gt;&#39;&amp;&#39;&lt;/a&gt;');
    assert.equal(echapper(null), '');
    assert.equal(echapper(45), '45');
  });
});

import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { describe, it } from 'node:test';

/**
 * Permissions de l'application mobile (cas d'essai : `cas-d-essai-permissions.md`).
 *
 * <p>Les essais compilés vivent dans `.essais/local/essais` : la racine du projet est trois niveaux plus haut.
 */
const RACINE = resolve(__dirname, '../../..');

interface ConfigurationAndroid {
  readonly allowBackup?: boolean;
  readonly permissions: readonly string[];
  readonly blockedPermissions: readonly string[];
}

const android = (
  JSON.parse(readFileSync(join(RACINE, 'app.json'), 'utf8')) as { expo: { android: ConfigurationAndroid } }
).expo.android;

const permission = (nom: string) => `android.permission.${nom}`;

describe('Permissions de l’application mobile', () => {
  it('CE-01 — ne déclare que la localisation pendant l’utilisation, et la caméra et le micro de l’appel (US-634)', () => {
    assert.deepEqual(
      [...android.permissions].sort(),
      [permission('ACCESS_COARSE_LOCATION'), permission('ACCESS_FINE_LOCATION'), permission('CAMERA'),
        permission('MODIFY_AUDIO_SETTINGS'), permission('RECORD_AUDIO')],
    );
  });

  it('CE-02 — bloque ce que les dépendances ou le gabarit de prebuild ajoutent sans usage', () => {
    const attendues = [
      'ACCESS_BACKGROUND_LOCATION',
      'SYSTEM_ALERT_WINDOW',
      'READ_EXTERNAL_STORAGE',
      'WRITE_EXTERNAL_STORAGE',
      'READ_MEDIA_IMAGES',
      'READ_MEDIA_VIDEO',
      'READ_MEDIA_VISUAL_USER_SELECTED',
    ].map(permission);
    for (const bloquee of attendues) {
      assert.ok(android.blockedPermissions.includes(bloquee), `${bloquee} n'est pas bloquée`);
    }
  });

  it('CE-03 — aucune permission n’est à la fois déclarée et bloquée', () => {
    const contradictoires = android.permissions.filter((nom) => android.blockedPermissions.includes(nom));
    assert.deepEqual(contradictoires, []);
  });

  it('CE-06 — Android ne copie pas les données de l’application dans la sauvegarde du téléphone (16.11, 23.9)', () => {
    assert.equal(android.allowBackup, false);
  });

  it('CE-05 — la caméra et le micro de l’appel s’expliquent avant la demande du système (US-634)', () => {
    const configuration = JSON.parse(readFileSync(join(RACINE, 'app.json'), 'utf8')) as {
      expo: { ios: { infoPlist: Record<string, unknown> } };
    };
    assert.match(String(configuration.expo.ios.infoPlist['NSCameraUsageDescription']), /audio/);
    assert.match(String(configuration.expo.ios.infoPlist['NSMicrophoneUsageDescription']), /entende/);
    const salle = readFileSync(join(RACINE, 'src', 'composants', 'SalleDAppel.tsx'), 'utf8');
    assert.ok(salle.indexOf('explication(avecVideo)') > 0);
    assert.ok(salle.indexOf("'explication-lue'") < salle.indexOf('demanderLesAccords(avecVideo)'),
      'la demande vient après l’explication');
  });

  it('CE-04 — le choix de la photo ouvre le sélecteur du système sans demander la photothèque', () => {
    const source = readFileSync(join(RACINE, 'src', 'ecrans', 'MonCompte.tsx'), 'utf8');
    assert.doesNotMatch(source, /requestMediaLibraryPermissionsAsync/);
    assert.match(source, /launchImageLibraryAsync\(/);
  });
});

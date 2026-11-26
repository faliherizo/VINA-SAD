/*
 * Plugin de configuration Expo : configuration gérée par MDM sur Android (critère 23.8 du Devis, ADR-0129).
 *
 * Android ne livre à l'application que les restrictions qu'elle déclare : un fichier `res/xml/app_restrictions.xml`
 * et sa mention `android.content.APP_RESTRICTIONS` au manifeste. Une console MDM (Intune, Workspace ONE, Google
 * Endpoint Management…) lit cette déclaration dans le magasin géré et propose les champs à l'administrateur. iOS n'a
 * rien à déclarer : AppConfig dépose les valeurs dans `NSUserDefaults` sous `com.apple.configuration.managed`.
 *
 * Les clés sont celles que lit `src/geree/configuration-geree.ts`; un essai contractuel compare les deux listes.
 */
const fs = require('node:fs');
const path = require('node:path');
const { AndroidConfig, withAndroidManifest, withDangerousMod } = require('@expo/config-plugins');

const RESSOURCE = 'app_restrictions';
const META_DONNEE = 'android.content.APP_RESTRICTIONS';

/** Les restrictions offertes à l'administrateur; toutes en chaîne, la validation est faite par l'application. */
const RESTRICTIONS = [
  {
    cle: 'racineApi',
    titre: 'Adresse de l’API Télésoin',
    description: 'Adresse https du serveur de l’établissement; remplace celle que la personne saisirait.',
  },
  {
    cle: 'etablissement',
    titre: 'Établissement',
    description: 'Code de l’établissement : un compte d’un autre établissement est refusé sur l’appareil.',
  },
  {
    cle: 'ordreDEffacement',
    titre: 'Ordre d’effacement sélectif',
    description: 'Une valeur nouvelle efface la tournée, les saisies en attente et la session; l’application reste.',
  },
];

function echapper(texte) {
  return texte.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

/** Une chaîne de ressource Android : en plus du XML, l'apostrophe et le guillemet droits s'échappent. */
function echapperLaChaine(texte) {
  return texte.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/'/g, "\\'")
    .replace(/"/g, '\\"');
}

const nomDeLaChaine = (cle, partie) => `restriction_${cle}_${partie}`;

/*
 * Le titre et la description d'une restriction sont des références à des chaînes, non du texte : `android:description`
 * n'accepte qu'une référence, et aapt refuse la construction sinon (constaté à la première construction native,
 * ADR-0132). Les chaînes vivent dans leur propre fichier de valeurs, que la console MDM lit par la même ressource.
 */

/** Le contenu de `res/xml/app_restrictions.xml`. */
function xmlDesRestrictions(restrictions = RESTRICTIONS) {
  const lignes = restrictions.map(({ cle }) => [
    '  <restriction',
    `    android:key="${echapper(cle)}"`,
    `    android:title="@string/${nomDeLaChaine(cle, 'titre')}"`,
    `    android:description="@string/${nomDeLaChaine(cle, 'description')}"`,
    '    android:restrictionType="string"',
    '    android:defaultValue="" />',
  ].join('\n'));
  return [
    '<?xml version="1.0" encoding="utf-8"?>',
    '<restrictions xmlns:android="http://schemas.android.com/apk/res/android">',
    ...lignes,
    '</restrictions>',
    '',
  ].join('\n');
}

/** Le contenu de `res/values/restrictions_gerees.xml` : titres et descriptions des restrictions. */
function chainesDesRestrictions(restrictions = RESTRICTIONS) {
  const lignes = restrictions.flatMap(({ cle, titre, description }) => [
    `  <string name="${nomDeLaChaine(cle, 'titre')}">${echapperLaChaine(titre)}</string>`,
    `  <string name="${nomDeLaChaine(cle, 'description')}">${echapperLaChaine(description)}</string>`,
  ]);
  return ['<?xml version="1.0" encoding="utf-8"?>', '<resources>', ...lignes, '</resources>', ''].join('\n');
}

/** Mentionne la ressource au manifeste, dans l'application principale. */
function declarerAuManifeste(manifeste) {
  const application = AndroidConfig.Manifest.getMainApplicationOrThrow(manifeste);
  AndroidConfig.Manifest.addMetaDataItemToMainApplication(application, META_DONNEE, `@xml/${RESSOURCE}`, 'resource');
  return manifeste;
}

/** Écrit la ressource dans le projet Android produit par `expo prebuild`. */
function ecrireLaRessource(racineAndroid) {
  const repertoire = path.join(racineAndroid, 'app', 'src', 'main', 'res', 'xml');
  fs.mkdirSync(repertoire, { recursive: true });
  fs.writeFileSync(path.join(repertoire, `${RESSOURCE}.xml`), xmlDesRestrictions());
  const valeurs = path.join(racineAndroid, 'app', 'src', 'main', 'res', 'values');
  fs.mkdirSync(valeurs, { recursive: true });
  fs.writeFileSync(path.join(valeurs, 'restrictions_gerees.xml'), chainesDesRestrictions());
}

function avecConfigurationGeree(config) {
  const avecManifeste = withAndroidManifest(config, (modifiee) => {
    modifiee.modResults = declarerAuManifeste(modifiee.modResults);
    return modifiee;
  });
  return withDangerousMod(avecManifeste, ['android', async (modifiee) => {
    ecrireLaRessource(modifiee.modRequest.platformProjectRoot);
    return modifiee;
  }]);
}

module.exports = avecConfigurationGeree;
module.exports.RESTRICTIONS = RESTRICTIONS;
module.exports.xmlDesRestrictions = xmlDesRestrictions;
module.exports.chainesDesRestrictions = chainesDesRestrictions;
module.exports.declarerAuManifeste = declarerAuManifeste;
module.exports.ecrireLaRessource = ecrireLaRessource;

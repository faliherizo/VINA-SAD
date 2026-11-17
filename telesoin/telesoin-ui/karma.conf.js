/**
 * Complément à la configuration Karma du constructeur Angular.
 *
 * N'y figure que ce qui doit s'ajouter : un rapport lisible par un programme (lcov), pour que la
 * porte de couverture puisse être contrôlée par un script plutôt qu'à l'œil sur une page HTML.
 * Karma remplace — et ne complète pas — les clés fournies ici : `frameworks` et `plugins` sont donc
 * redéclarés à l'identique, faute de quoi Jasmine n'est plus enregistré et aucun `describe`
 * n'existe.
 */
module.exports = function (config) {
  config.set({
    frameworks: ['jasmine'],
    plugins: [
      require('karma-jasmine'),
      require('karma-chrome-launcher'),
      require('karma-jasmine-html-reporter'),
      require('karma-coverage'),
    ],
    reporters: ['progress', 'kjhtml'],
    coverageReporter: {
      dir: require('path').join(__dirname, './coverage'),
      subdir: 'telesoin-ui',
      reporters: [{ type: 'html' }, { type: 'text-summary' }, { type: 'lcovonly' }],
    },
  });
};

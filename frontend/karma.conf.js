// Karma runs the Angular unit tests in Chrome. Locally: npm test (needs Chrome installed).
module.exports = function (config) {
  config.set({
    basePath: '',
    frameworks: ['jasmine', '@angular-devkit/build-angular'],
    plugins: [
      require('karma-jasmine'),
      require('karma-chrome-launcher'),
      require('karma-coverage'),
      require('@angular-devkit/build-angular/plugins/karma'),
    ],
    client: { jasmine: {}, clearContext: false },
    reporters: ['progress', 'coverage'],
    coverageReporter: { dir: 'coverage/', subdir: '.', reporters: [{ type: 'text-summary' }] },
    browsers: ['Chrome'],
    customLaunchers: {
      ChromeHeadless: { base: 'ChromeHeadless', flags: ['--no-sandbox'] },
    },
    restartOnFileChange: true,
  });
};

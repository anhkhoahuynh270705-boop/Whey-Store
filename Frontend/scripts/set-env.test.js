const { test } = require('node:test');
const assert = require('node:assert/strict');
const { parseEnv, environments } = require('./set-env');

test('only public API settings are read, including quoted values', () => {
  assert.deepEqual(parseEnv('API_URL="http://localhost:8080/api"\nSECRET=hidden\n# comment\nAPI_URL_PROD=\'/api\''),
    { API_URL: 'http://localhost:8080/api', API_URL_PROD: '/api' });
});
test('production never inherits the development URL', () => {
  assert.equal(environments({ API_URL: 'http://localhost:8080/api' }, {})['environment.prod.ts'].apiUrl, '/api');
});
test('shell and CI override file settings', () => {
  const result = environments({ API_URL_PROD: '/api' }, { API_URL_PROD: 'https://gateway.example/api' });
  assert.equal(result['environment.prod.ts'].apiUrl, 'https://gateway.example/api');
  assert.equal(result['environment.prod.ts'].production, true);
});

import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  extractCoupleEmailsFromRules,
  renderCoupleRules,
  renderFirebaserc,
  validateEmail,
  validateProjectId
} from '../setup-couple.mjs';
import { auditTrackedFiles } from '../check-privacy.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = path.resolve(__dirname, '..', '..');

const syntheticEmail = (localPart, domain) => `${localPart}@${domain}`;

test('validateEmail normaliza e rejeita dominios placeholder ou invalidos', () => {
  assert.equal(
    validateEmail(`  Pessoa1@${'RealMail'}.COM `),
    syntheticEmail('pessoa1', 'realmail.com')
  );
  assert.throws(() => validateEmail('conjuge1@exemplo.com'));
  assert.throws(() => validateEmail('user@example.com'));
  assert.throws(() => validateEmail('sem-arroba'));
  assert.throws(() => validateEmail('{{COUPLE_EMAIL_1}}'));
});

test('validateProjectId rejeita placeholder e formatos invalidos', () => {
  assert.equal(validateProjectId('meu-app-casal-01'), 'meu-app-casal-01');
  assert.throws(() => validateProjectId('SEU_FIREBASE_PROJECT_ID'));
  assert.throws(() => validateProjectId('ProjetoInvalido'));
  assert.throws(() => validateProjectId('ab'));
});

test('renderFirebaserc gera JSON com project ID valido', () => {
  const example = readFileSync(path.join(ROOT_DIR, '.firebaserc.example'), 'utf8');
  const rendered = renderFirebaserc(example, 'financas-do-casal');
  const parsed = JSON.parse(rendered);
  assert.equal(parsed.projects.default, 'financas-do-casal');
});

test('renderCoupleRules gera firestore.rules e storage.rules para 2 e-mails e 1 e-mail', () => {
  const firestoreTpl = readFileSync(path.join(ROOT_DIR, 'firestore.rules.template'), 'utf8');
  const storageTpl = readFileSync(path.join(ROOT_DIR, 'storage.rules.template'), 'utf8');

  const emailA = syntheticEmail('A', 'Dominio.com');
  const emailB = syntheticEmail('b', 'dominio.org');
  const solo = syntheticEmail('solo', 'dominio.com');
  const dupUpper = syntheticEmail('MESMO', 'dominio.com');
  const dupLower = syntheticEmail('mesmo', 'dominio.com');

  const fsTwo = renderCoupleRules(firestoreTpl, [emailA, emailB]);
  const stTwo = renderCoupleRules(storageTpl, [emailA, emailB]);
  assert.deepEqual(extractCoupleEmailsFromRules(fsTwo), [
    syntheticEmail('a', 'dominio.com'),
    syntheticEmail('b', 'dominio.org')
  ]);
  assert.deepEqual(extractCoupleEmailsFromRules(stTwo), [
    syntheticEmail('a', 'dominio.com'),
    syntheticEmail('b', 'dominio.org')
  ]);
  assert.equal(fsTwo.includes('{{COUPLE_EMAIL_'), false);
  assert.equal(stTwo.includes('{{COUPLE_EMAIL_'), false);

  const fsOne = renderCoupleRules(firestoreTpl, [solo]);
  const stOne = renderCoupleRules(storageTpl, [solo]);
  assert.deepEqual(extractCoupleEmailsFromRules(fsOne), [solo]);
  assert.deepEqual(extractCoupleEmailsFromRules(stOne), [solo]);

  assert.throws(() => renderCoupleRules(firestoreTpl, [dupLower, dupUpper]));
});

test('auditTrackedFiles bloqueia arquivos proibidos, chaves, caminhos locais e e-mails reais', () => {
  const fakeKey = 'AIza' + 'SyDummyKey1234567890123456789012345';
  const fakePath = ['C:', 'dev', 'MeuRepo'].join('\\');
  const fakeFirebaseUrl = 'https://console.firebase.google.com/' + 'project/meu-projeto-real/overview';
  const fakePersonalEmail = syntheticEmail('pessoal', 'realmail.org');
  const fakeGitEmail = syntheticEmail('user', 'realmail.org');

  const files = [
    'README.md',
    'firestore.rules',
    'app/google-services.json',
    'docs/assets/logo.jpg',
    'notes.md'
  ];
  const contents = {
    'README.md': [
      'Exemplo: conjuge1@exemplo.com',
      'Bot: 12345+usuario@users.noreply.github.com',
      'URL template: https://console.firebase.google.com/project/SEU_FIREBASE_PROJECT_ID/overview'
    ].join('\n'),
    'notes.md': [
      `apiKey=${fakeKey}`,
      `path=${fakePath}`,
      `contato=${fakePersonalEmail}`,
      `console=${fakeFirebaseUrl}`
    ].join('\n')
  };

  const result = auditTrackedFiles({
    files,
    readContent: (f) => contents[f] || '',
    gitEmail: fakeGitEmail
  });

  assert.equal(result.ok, false);
  const rules = new Set(result.violations.map((v) => v.rule));
  assert.equal(rules.has('forbidden-file'), true);
  assert.equal(rules.has('google-api-key'), true);
  assert.equal(rules.has('local-machine-path'), true);
  assert.equal(rules.has('personal-email'), true);
  assert.equal(rules.has('firebase-project-url'), true);
  assert.equal(rules.has('git-identity'), true);
});

test('auditTrackedFiles aprova arquivos limpos com e-mails de exemplo e noreply', () => {
  const result = auditTrackedFiles({
    files: ['README.md', 'firestore.rules.template', 'docs/assets/logo.jpg'],
    readContent: (f) => {
      if (f === 'README.md') {
        return 'Use conjuge1@exemplo.com e https://console.firebase.google.com/project/SEU_FIREBASE_PROJECT_ID/settings';
      }
      if (f === 'firestore.rules.template') {
        return readFileSync(path.join(ROOT_DIR, 'firestore.rules.template'), 'utf8');
      }
      return '';
    },
    gitEmail: '123456+TemplateOwner@users.noreply.github.com'
  });

  assert.equal(result.ok, true);
  assert.deepEqual(result.violations, []);
});

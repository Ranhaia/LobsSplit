import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const DEFAULT_ROOT_DIR = path.resolve(__dirname, '..');

export const FORBIDDEN_EXACT_PATHS = new Set([
  '.firebaserc',
  'firestore.rules',
  'storage.rules',
  'app/google-services.json',
  'local.properties',
  'couple.config.local.json',
  'sync-pluggy/.env',
  'sync-pluggy/.env.local',
  'loading-preview.html',
  'Logo.jpg',
  'M-Loading.png',
  'S-Loading.png'
]);

const BINARY_EXTENSIONS = new Set([
  '.png',
  '.jpg',
  '.jpeg',
  '.webp',
  '.gif',
  '.ico',
  '.jar',
  '.keystore',
  '.jks',
  '.pdf',
  '.zip'
]);

const ALLOWED_EMAIL_DOMAINS = new Set([
  'exemplo.com',
  'example.com',
  'users.noreply.github.com'
]);

const PRIVATE_KEY_REGEX = /-----BEGIN (?:[A-Z0-9 ]+ )?PRIVATE KEY-----/;
const GOOGLE_API_KEY_REGEX = /AIza[0-9A-Za-z_-]{35}/;
const LOCAL_MACHINE_PATH_REGEX = /(?:[A-Za-z]:\\(?:dev|Users)\\|\/Users\/[a-zA-Z0-9_.-]+\/)/i;
const FIREBASE_CONSOLE_PROJECT_REGEX =
  /https?:\/\/console\.firebase\.google\.com\/project\/([a-z0-9_-]+)/gi;
const EMAIL_CANDIDATE_REGEX = /[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}/g;

export function isForbiddenPath(relPath) {
  const normalized = String(relPath || '').replace(/\\/g, '/').replace(/^\.\//, '');
  if (!normalized) return false;
  if (FORBIDDEN_EXACT_PATHS.has(normalized)) return true;
  if (normalized.startsWith('_trabalho/')) return true;
  if (/^sync-pluggy\/service-account.*\.json$/i.test(normalized)) return true;
  if (/\.(jks|keystore)$/i.test(normalized)) return true;
  if (/(^|\/)keystore\.properties$/i.test(normalized)) return true;
  return false;
}

function isAllowedEmail(email) {
  const lower = email.toLowerCase();
  const atIdx = lower.indexOf('@');
  if (atIdx === -1) return false;
  const domain = lower.slice(atIdx + 1);
  return (
    ALLOWED_EMAIL_DOMAINS.has(domain) ||
    domain.endsWith('.exemplo.com') ||
    domain.endsWith('.example.com')
  );
}

function isBinaryPath(relPath) {
  const ext = path.extname(relPath).toLowerCase();
  return BINARY_EXTENSIONS.has(ext);
}

export function auditTrackedFiles({ files, readContent, gitEmail }) {
  const violations = [];

  if (gitEmail !== undefined) {
    const normalizedGitEmail = String(gitEmail || '').trim().toLowerCase();
    if (!normalizedGitEmail || !normalizedGitEmail.endsWith('@users.noreply.github.com')) {
      violations.push({
        file: '.git/config',
        line: 0,
        rule: 'git-identity',
        detail:
          'Configure `git config user.email` com um endereço `@users.noreply.github.com` antes do commit público.'
      });
    }
  }

  for (const rawFile of files || []) {
    const file = String(rawFile).replace(/\\/g, '/');

    if (isForbiddenPath(file)) {
      violations.push({
        file,
        line: 0,
        rule: 'forbidden-file',
        detail: 'Arquivo pessoal ou sensível não deve ser versionado.'
      });
      continue;
    }

    if (isBinaryPath(file)) {
      continue;
    }

    const content = readContent(file);
    if (typeof content !== 'string') continue;

    const lines = content.split(/\r?\n/);
    for (let idx = 0; idx < lines.length; idx++) {
      const lineNumber = idx + 1;
      const line = lines[idx];

      if (PRIVATE_KEY_REGEX.test(line)) {
        violations.push({
          file,
          line: lineNumber,
          rule: 'private-key',
          detail: 'Cabeçalho de chave privada detectado.'
        });
      }

      if (GOOGLE_API_KEY_REGEX.test(line)) {
        violations.push({
          file,
          line: lineNumber,
          rule: 'google-api-key',
          detail: 'Chave de API Google (AIza...) detectada.'
        });
      }

      if (LOCAL_MACHINE_PATH_REGEX.test(line)) {
        violations.push({
          file,
          line: lineNumber,
          rule: 'local-machine-path',
          detail: 'Caminho absoluto local de máquina detectado.'
        });
      }

      FIREBASE_CONSOLE_PROJECT_REGEX.lastIndex = 0;
      let fbMatch;
      while ((fbMatch = FIREBASE_CONSOLE_PROJECT_REGEX.exec(line)) !== null) {
        const projectSlug = fbMatch[1];
        if (projectSlug.toUpperCase() !== 'SEU_FIREBASE_PROJECT_ID') {
          violations.push({
            file,
            line: lineNumber,
            rule: 'firebase-project-url',
            detail: `URL do console Firebase aponta para projeto específico ("${projectSlug}").`
          });
        }
      }

      EMAIL_CANDIDATE_REGEX.lastIndex = 0;
      let emailMatch;
      while ((emailMatch = EMAIL_CANDIDATE_REGEX.exec(line)) !== null) {
        const candidate = emailMatch[0];
        if (!isAllowedEmail(candidate)) {
          violations.push({
            file,
            line: lineNumber,
            rule: 'personal-email',
            detail: `Possível e-mail real encontrado (${candidate}). Use @exemplo.com em documentação/exemplos.`
          });
        }
      }
    }
  }

  return {
    ok: violations.length === 0,
    violations
  };
}

function getTrackedFilesFromGit(rootDir) {
  const raw = execFileSync('git', ['ls-files', '-z'], {
    cwd: rootDir,
    encoding: 'utf8'
  });
  return raw.split('\0').filter(Boolean);
}

function getGitUserEmail(rootDir) {
  try {
    return execFileSync('git', ['config', 'user.email'], {
      cwd: rootDir,
      encoding: 'utf8'
    }).trim();
  } catch {
    return '';
  }
}

function main() {
  const args = new Set(process.argv.slice(2));
  if (args.has('--help') || args.has('-h')) {
    console.log('Uso: node scripts/check-privacy.mjs [--check-git-identity]');
    return;
  }

  let files;
  try {
    files = getTrackedFilesFromGit(DEFAULT_ROOT_DIR);
  } catch (err) {
    console.error(
      `[ERRO] Não foi possível listar arquivos com \`git ls-files\`: ${err.message}`
    );
    process.exitCode = 1;
    return;
  }

  const checkGitIdentity = args.has('--check-git-identity');
  const gitEmail = checkGitIdentity ? getGitUserEmail(DEFAULT_ROOT_DIR) : undefined;

  const result = auditTrackedFiles({
    files,
    readContent: (relPath) => {
      try {
        return readFileSync(path.join(DEFAULT_ROOT_DIR, relPath), 'utf8');
      } catch {
        return '';
      }
    },
    gitEmail
  });

  if (!result.ok) {
    console.error(`[FALHA] ${result.violations.length} violação(ões) de privacidade encontrada(s):`);
    for (const v of result.violations) {
      const loc = v.line > 0 ? `${v.file}:${v.line}` : v.file;
      console.error(`  - [${v.rule}] ${loc}: ${v.detail}`);
    }
    process.exitCode = 1;
    return;
  }

  console.log(`[OK] Auditoria de privacidade aprovada em ${files.length} arquivo(s) rastreado(s).`);
}

const isDirectExecution =
  process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href;

if (isDirectExecution) {
  main();
}

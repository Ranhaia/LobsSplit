import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const DEFAULT_ROOT_DIR = path.resolve(__dirname, '..');

const PLACEHOLDER_DOMAINS = new Set(['exemplo.com', 'example.com', 'teste.com', 'test.com']);
const EMAIL_REGEX = /^[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}$/;
const PROJECT_ID_REGEX = /^[a-z][a-z0-9-]{3,62}$/;

const FORBIDDEN_RULE_MARKERS = [
  'SEU_FIREBASE_PROJECT_ID',
  '{{COUPLE_EMAIL_',
  'exemplo.com',
  'example.com'
];

export function normalizeEmail(rawEmail) {
  return String(rawEmail ?? '').trim().toLowerCase();
}

export function validateEmail(rawEmail, label = 'e-mail') {
  const email = normalizeEmail(rawEmail);
  if (!email) {
    throw new Error(`Informe um ${label} válido.`);
  }
  if (email.length > 120) {
    throw new Error(`${label} excede o limite de 120 caracteres exigido pelas regras.`);
  }
  if (email.includes('{{') || email.includes('}}')) {
    throw new Error(`${label} ainda contém placeholder de template.`);
  }
  if (!EMAIL_REGEX.test(email)) {
    throw new Error(`Formato inválido para ${label}: "${rawEmail}".`);
  }
  const domain = email.split('@')[1] || '';
  if (
    PLACEHOLDER_DOMAINS.has(domain) ||
    domain.endsWith('.exemplo.com') ||
    domain.endsWith('.example.com')
  ) {
    throw new Error(
      `Substitua o domínio de exemplo em ${label} ("${email}") por um endereço real.`
    );
  }
  return email;
}

export function validateProjectId(rawProjectId) {
  const projectId = String(rawProjectId ?? '').trim();
  if (!projectId) {
    throw new Error('Informe o ID do projeto Firebase (--project).');
  }
  if (projectId.toUpperCase() === 'SEU_FIREBASE_PROJECT_ID') {
    throw new Error('Substitua "SEU_FIREBASE_PROJECT_ID" pelo ID real do seu projeto no Firebase.');
  }
  if (!PROJECT_ID_REGEX.test(projectId)) {
    throw new Error(
      `ID de projeto Firebase inválido: "${projectId}". Use apenas letras minúsculas, números e hífen (4 a 63 caracteres).`
    );
  }
  return projectId;
}

export function renderFirebaserc(exampleContent, rawProjectId) {
  const projectId = validateProjectId(rawProjectId);
  let parsed = {};
  if (exampleContent && exampleContent.trim()) {
    parsed = JSON.parse(exampleContent);
  }
  const out = {
    ...parsed,
    projects: {
      ...(parsed.projects || {}),
      default: projectId
    }
  };
  return `${JSON.stringify(out, null, 2)}\n`;
}

export function renderCoupleRules(templateContent, rawEmails) {
  if (!Array.isArray(rawEmails) || rawEmails.length < 1 || rawEmails.length > 2) {
    throw new Error('Informe 1 ou 2 e-mails para gerar a whitelist do casal.');
  }

  const normalized = [];
  for (let i = 0; i < rawEmails.length; i++) {
    const email = validateEmail(rawEmails[i], `e-mail ${i + 1}`);
    normalized.push(email);
  }
  if (normalized.length === 2 && normalized[0] === normalized[1]) {
    throw new Error(
      'Os dois e-mails informados são idênticos. Informe dois e-mails distintos ou passe apenas --email1.'
    );
  }

  if (
    !templateContent.includes('"{{COUPLE_EMAIL_1}}"') ||
    !templateContent.includes('"{{COUPLE_EMAIL_2}}"')
  ) {
    throw new Error(
      'Template de regras inválido: placeholders "{{COUPLE_EMAIL_1}}" e "{{COUPLE_EMAIL_2}}" não encontrados.'
    );
  }

  let rendered = templateContent;
  if (normalized.length === 1) {
    const twoLinePlaceholderRegex =
      /"\{\{COUPLE_EMAIL_1\}\}"\s*,\s*\r?\n[ \t]*"\{\{COUPLE_EMAIL_2\}\}"/;
    if (!twoLinePlaceholderRegex.test(rendered)) {
      throw new Error('Não foi possível substituir a lista de 2 placeholders por 1 e-mail no template.');
    }
    rendered = rendered.replace(twoLinePlaceholderRegex, `"${normalized[0]}"`);
  } else {
    rendered = rendered
      .replace('"{{COUPLE_EMAIL_1}}"', `"${normalized[0]}"`)
      .replace('"{{COUPLE_EMAIL_2}}"', `"${normalized[1]}"`);
  }

  // Atualiza cabeçalhos de template para deixar claro que o arquivo gerado é local.
  rendered = rendered
    .replace(
      'TEMPLATE VERSIONADO DE REGRAS DO FIRESTORE (`firestore.rules.template`)',
      'WHITELIST DO CASAL CONFIGURADA (ARQUIVO LOCAL - NAO COMMITAR)'
    )
    .replace(
      '// Template versionado do Firebase Storage Rules.',
      '// Whitelist configurada para o casal (arquivo local - NAO commitar no Git).'
    );

  if (rendered.includes('{{COUPLE_EMAIL_')) {
    throw new Error('Restaram placeholders não substituídos nas regras geradas.');
  }
  return rendered;
}

export function extractCoupleEmailsFromRules(rulesContent) {
  const fnMatch = /function\s+isCoupleMember\s*\(\s*\)\s*\{([\s\S]*?)\}/m.exec(rulesContent);
  if (!fnMatch) return [];
  const listMatch = /request\.auth\.token\.email\s+in\s*\[([\s\S]*?)\]/m.exec(fnMatch[1]);
  if (!listMatch) return [];

  const emails = [];
  const itemRegex = /["']([^"']+)["']/g;
  let m;
  while ((m = itemRegex.exec(listMatch[1])) !== null) {
    emails.push(normalizeEmail(m[1]));
  }
  return emails;
}

export function extractApplicationIdFromGradle(gradleContent) {
  const match = /applicationId\s*=\s*"([^"]+)"/.exec(String(gradleContent || ''));
  return match ? match[1].trim() : null;
}

export function parseArgs(argv) {
  const args = {
    project: null,
    email1: null,
    email2: null,
    config: null,
    force: false,
    check: false,
    help: false
  };

  for (let i = 0; i < argv.length; i++) {
    const token = argv[i];
    if (token === '--force' || token === '-f') {
      args.force = true;
    } else if (token === '--check' || token === '-c') {
      args.check = true;
    } else if (token === '--help' || token === '-h') {
      args.help = true;
    } else if (token.startsWith('--')) {
      const eqIdx = token.indexOf('=');
      let key;
      let val;
      if (eqIdx !== -1) {
        key = token.slice(2, eqIdx);
        val = token.slice(eqIdx + 1);
      } else {
        key = token.slice(2);
        val = argv[i + 1];
        i++;
      }
      if (val === undefined) {
        throw new Error(`Faltou valor para a flag --${key}.`);
      }
      if (key === 'project') args.project = val;
      else if (key === 'email1') args.email1 = val;
      else if (key === 'email2') args.email2 = val;
      else if (key === 'config') args.config = val;
      else throw new Error(`Opção desconhecida: --${key}`);
    } else {
      throw new Error(`Argumento inesperado: ${token}`);
    }
  }
  return args;
}

function findForbiddenMarkers(content) {
  const found = [];
  const lower = String(content || '').toLowerCase();
  for (const marker of FORBIDDEN_RULE_MARKERS) {
    if (lower.includes(marker.toLowerCase())) {
      found.push(marker);
    }
  }
  return found;
}

export function runCheck(rootDir = DEFAULT_ROOT_DIR) {
  const errors = [];
  const warnings = [];
  const info = [];

  const firebasercPath = path.join(rootDir, '.firebaserc');
  const firestoreRulesPath = path.join(rootDir, 'firestore.rules');
  const storageRulesPath = path.join(rootDir, 'storage.rules');
  const googleServicesPath = path.join(rootDir, 'app', 'google-services.json');
  const buildGradlePath = path.join(rootDir, 'app', 'build.gradle.kts');

  let configuredProjectId = null;
  if (!existsSync(firebasercPath)) {
    errors.push('.firebaserc não encontrado. Execute `node scripts/setup-couple.mjs ...`.');
  } else {
    try {
      const fb = JSON.parse(readFileSync(firebasercPath, 'utf8'));
      configuredProjectId = validateProjectId(fb?.projects?.default);
      info.push(`.firebaserc configurado para o projeto "${configuredProjectId}".`);
    } catch (err) {
      errors.push(`.firebaserc inválido: ${err.message}`);
    }
  }

  let firestoreEmails = [];
  if (!existsSync(firestoreRulesPath)) {
    errors.push('firestore.rules não encontrado. Execute `node scripts/setup-couple.mjs ...`.');
  } else {
    const content = readFileSync(firestoreRulesPath, 'utf8');
    const markers = findForbiddenMarkers(content);
    if (markers.length > 0) {
      errors.push(`firestore.rules ainda contém marcadores de exemplo (${markers.join(', ')}).`);
    }
    firestoreEmails = extractCoupleEmailsFromRules(content);
    if (firestoreEmails.length === 0 || firestoreEmails.length > 2) {
      errors.push('firestore.rules precisa ter 1 ou 2 e-mails na whitelist de isCoupleMember().');
    } else {
      for (let i = 0; i < firestoreEmails.length; i++) {
        try {
          validateEmail(firestoreEmails[i], `firestore.rules email ${i + 1}`);
        } catch (err) {
          errors.push(err.message);
        }
      }
    }
  }

  let storageEmails = [];
  if (!existsSync(storageRulesPath)) {
    errors.push('storage.rules não encontrado. Execute `node scripts/setup-couple.mjs ...`.');
  } else {
    const content = readFileSync(storageRulesPath, 'utf8');
    const markers = findForbiddenMarkers(content);
    if (markers.length > 0) {
      errors.push(`storage.rules ainda contém marcadores de exemplo (${markers.join(', ')}).`);
    }
    storageEmails = extractCoupleEmailsFromRules(content);
    if (storageEmails.length === 0 || storageEmails.length > 2) {
      errors.push('storage.rules precisa ter 1 ou 2 e-mails na whitelist de isCoupleMember().');
    } else {
      for (let i = 0; i < storageEmails.length; i++) {
        try {
          validateEmail(storageEmails[i], `storage.rules email ${i + 1}`);
        } catch (err) {
          errors.push(err.message);
        }
      }
    }
  }

  if (firestoreEmails.length > 0 && storageEmails.length > 0) {
    const fsSorted = [...firestoreEmails].sort().join(',');
    const stSorted = [...storageEmails].sort().join(',');
    if (fsSorted !== stSorted) {
      errors.push(
        `Whitelist dessincronizada entre firestore.rules (${firestoreEmails.length}) e storage.rules (${storageEmails.length}).`
      );
    } else {
      info.push(`Whitelist sincronizada em firestore.rules e storage.rules (${firestoreEmails.length} conta(s)).`);
    }
  }

  let expectedAppId = null;
  if (existsSync(buildGradlePath)) {
    expectedAppId = extractApplicationIdFromGradle(readFileSync(buildGradlePath, 'utf8'));
  }

  if (!existsSync(googleServicesPath)) {
    errors.push(
      'app/google-services.json não encontrado. Baixe-o no Firebase Console (Configurações do projeto -> App Android).'
    );
  } else {
    try {
      const gs = JSON.parse(readFileSync(googleServicesPath, 'utf8'));
      const gsProjectId = String(gs?.project_info?.project_id || '').trim();
      if (!gsProjectId) {
        errors.push('app/google-services.json não possui `project_info.project_id`.');
      } else if (configuredProjectId && gsProjectId !== configuredProjectId) {
        errors.push(
          `Divergência de projeto: .firebaserc aponta para "${configuredProjectId}", mas app/google-services.json aponta para "${gsProjectId}".`
        );
      } else {
        info.push(`app/google-services.json vinculado ao projeto "${gsProjectId}".`);
      }

      if (expectedAppId) {
        const clients = Array.isArray(gs?.client) ? gs.client : [];
        const packageMatch = clients.some(
          (c) => c?.client_info?.android_client_info?.package_name === expectedAppId
        );
        if (!packageMatch) {
          const foundPkgs = clients
            .map((c) => c?.client_info?.android_client_info?.package_name)
            .filter(Boolean);
          errors.push(
            `Divergência de package_name: app/build.gradle.kts usa "${expectedAppId}", mas google-services.json registra [${foundPkgs.join(', ') || 'nenhum'}].`
          );
        } else {
          info.push(`package_name "${expectedAppId}" confirmado em app/google-services.json.`);
        }
      }
    } catch (err) {
      errors.push(`app/google-services.json inválido: ${err.message}`);
    }
  }

  // Verificações opcionais informativas (não bloqueiam o build/deploy base)
  const localPropsPath = path.join(rootDir, 'local.properties');
  if (!existsSync(localPropsPath) && !process.env.ANDROID_HOME && !process.env.ANDROID_SDK_ROOT) {
    warnings.push(
      'local.properties (sdk.dir) não encontrado e ANDROID_HOME não definido; o Android Studio ou Gradle precisará localizar o Android SDK.'
    );
  } else {
    info.push('Android SDK localizado (local.properties ou variável de ambiente).');
  }

  const pluggyEnvPath = path.join(rootDir, 'sync-pluggy', '.env');
  const serviceAccPath = path.join(rootDir, 'sync-pluggy', 'service-account.json');
  if (existsSync(pluggyEnvPath) || existsSync(serviceAccPath)) {
    info.push('Módulo opcional sync-pluggy possui arquivos locais configurados.');
  } else {
    info.push('Módulo opcional sync-pluggy não configurado localmente (opcional para uso manual).');
  }

  return {
    ok: errors.length === 0,
    errors,
    warnings,
    info
  };
}

export function runSetup(rootDir = DEFAULT_ROOT_DIR, args) {
  let projectId = args.project;
  const emails = [];

  if (args.email1 || args.email2 || args.project) {
    if (args.email1) emails.push(args.email1);
    if (args.email2) emails.push(args.email2);
  } else {
    const configFile = path.resolve(rootDir, args.config || 'couple.config.local.json');
    if (!existsSync(configFile)) {
      throw new Error(
        `Arquivo de configuração não encontrado (${path.relative(rootDir, configFile)}). Copie couple.config.example.json ou passe --project, --email1 e --email2.`
      );
    }
    const parsed = JSON.parse(readFileSync(configFile, 'utf8'));
    projectId = parsed.firebaseProjectId;
    if (Array.isArray(parsed.coupleEmails)) {
      for (const item of parsed.coupleEmails) {
        if (String(item || '').trim()) emails.push(item);
      }
    }
  }

  const validatedProjectId = validateProjectId(projectId);

  const firebasercExample = readFileSync(path.join(rootDir, '.firebaserc.example'), 'utf8');
  const firestoreTemplate = readFileSync(path.join(rootDir, 'firestore.rules.template'), 'utf8');
  const storageTemplate = readFileSync(path.join(rootDir, 'storage.rules.template'), 'utf8');

  const renderedFirebaserc = renderFirebaserc(firebasercExample, validatedProjectId);
  const renderedFirestore = renderCoupleRules(firestoreTemplate, emails);
  const renderedStorage = renderCoupleRules(storageTemplate, emails);

  const targets = [
    { rel: '.firebaserc', abs: path.join(rootDir, '.firebaserc'), content: renderedFirebaserc },
    { rel: 'firestore.rules', abs: path.join(rootDir, 'firestore.rules'), content: renderedFirestore },
    { rel: 'storage.rules', abs: path.join(rootDir, 'storage.rules'), content: renderedStorage }
  ];

  if (!args.force) {
    const existing = targets.filter((t) => existsSync(t.abs)).map((t) => t.rel);
    if (existing.length > 0) {
      throw new Error(
        `Os arquivos locais [${existing.join(', ')}] já existem e não foram sobrescritos. Passe --force para recriá-los.`
      );
    }
  }

  for (const target of targets) {
    writeFileSync(target.abs, target.content, 'utf8');
  }

  return targets.map((t) => t.rel);
}

function printHelp() {
  console.log(`Uso:
  node scripts/setup-couple.mjs --project <FIREBASE_PROJECT_ID> --email1 <EMAIL_1> [--email2 <EMAIL_2>] [--force]
  node scripts/setup-couple.mjs [--config couple.config.local.json] [--force]
  node scripts/setup-couple.mjs --check

Opções:
  --project <id>   ID do projeto no Firebase (ex: meu-app-casal)
  --email1 <mail>  Primeiro e-mail autorizado na whitelist
  --email2 <mail>  Segundo e-mail autorizado na whitelist (opcional)
  --config <path>  Caminho do JSON de configuração (padrão: couple.config.local.json)
  --force          Sobrescreve .firebaserc, firestore.rules e storage.rules existentes
  --check          Valida arquivos locais, whitelist e app/google-services.json
  --help           Exibe esta ajuda`);
}

function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    printHelp();
    return;
  }

  if (args.check) {
    const result = runCheck(DEFAULT_ROOT_DIR);
    for (const item of result.info) console.log(`[OK] ${item}`);
    for (const warn of result.warnings) console.warn(`[AVISO] ${warn}`);
    for (const err of result.errors) console.error(`[ERRO] ${err}`);

    if (!result.ok) {
      console.error('\nVerificação falhou. Corrija os itens [ERRO] acima antes de compilar ou fazer deploy.');
      process.exitCode = 1;
      return;
    }
    console.log('\nTudo certo para compilar o APK e implantar as regras no Firebase.');
    return;
  }

  const generated = runSetup(DEFAULT_ROOT_DIR, args);
  console.log(`Arquivos locais gerados com sucesso: ${generated.join(', ')}`);
  console.log('Próximos passos:');
  console.log('  1. Coloque seu app/google-services.json baixado do Firebase Console.');
  console.log('  2. Rode `node scripts/setup-couple.mjs --check` para validar tudo.');
  console.log('  3. Faça deploy das regras: `npx -y firebase-tools@latest deploy --only firestore:rules,firestore:indexes`');
}

const isDirectExecution =
  process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href;

if (isDirectExecution) {
  try {
    main();
  } catch (err) {
    console.error(`[ERRO] ${err.message}`);
    process.exitCode = 1;
  }
}

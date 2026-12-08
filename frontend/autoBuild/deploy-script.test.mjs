import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, mkdirSync, readFileSync, writeFileSync, readdirSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';

const bash = process.env.BASH_EXE ?? 'C:\\Program Files\\Git\\bin\\bash.exe';
const script = readFileSync(new URL('./deploy.sh', import.meta.url), 'utf8');
const unix = path => path.replaceAll('\\', '/').replace(/^([A-Za-z]):/, (_, drive) => `/${drive.toLowerCase()}`);

function fixture(run) {
  const root = mkdtempSync(join(tmpdir(), 'church-deploy-test-'));
  try {
    const dir = unix(root);
    mkdirSync(join(root, 'backend'));
    mkdirSync(join(root, 'www', 'church'), { recursive: true });
    writeFileSync(join(root, 'backend', 'app.jar'), 'old-jar');
    writeFileSync(join(root, 'www', 'church', 'index.html'), 'old-index');
    writeFileSync(join(root, 'state'), 'active');
    writeFileSync(join(root, 'deploy-site.conf'), 'https://example.test\n');
    const isolated = script
      .replace('APP=/var/lib/church/app.jar', `APP='${dir}/backend/app.jar'`)
      .replace('WEB=/var/www/church', `WEB='${dir}/www/church'`)
      .replaceAll('/var/lib/church/.app-deploy.', `${dir}/backend/.app-deploy.`)
      .replaceAll('/var/www/.church-', `${dir}/www/.church-`);
    writeFileSync(join(root, 'deploy.sh'), isolated);
    writeFileSync(join(root, 'mock.sh'), `
id() { if [[ $1 == -un ]]; then echo churchadmin; else echo 1001; fi; }
flock() { return 0; }
sleep() { return 0; }
curl() { if [[ \${CURL_FAIL:-0} == 1 ]]; then return 22; fi; printf 200; }
sudo() {
  if [[ $1 == -u ]]; then
    shift 2
    shift 3
    [[ $1 == systemctl ]] || return 90
    shift 2
    case $1 in
      stop) echo "\${STOP_STATE:-inactive}" > '${dir}/state' ;;
      start) echo active > '${dir}/state' ;;
      is-active) [[ $(cat '${dir}/state') == active ]] ;;
      show)
        if [[ $* == *--value* ]]; then cat '${dir}/state'
        else printf 'ActiveState=%s\\nMainPID=1\\n' "$(cat '${dir}/state')"; fi ;;
      *) return 91 ;;
    esac
  else
    command "$@"
  fi
}
`);
    // Mock only account assignment; file copy, hashing and tar operations remain real.
    const mock = readFileSync(join(root, 'mock.sh'), 'utf8')
      .replace('command "$@"', `if [[ $1 == install ]]; then shift; shift 6; command cp -- "$2" "$3"; else command "$@"; fi`);
    writeFileSync(join(root, 'mock.sh'), mock);
    const exec = (args, input = '', extra = {}) => spawnSync(bash, [join(root, 'deploy.sh'), ...args], {
      encoding: 'utf8', input,
      env: { ...process.env, BASH_ENV: unix(join(root, 'mock.sh')), ...extra },
    });
    run({ root, dir, exec });
  } finally {
    rmSync(root, { recursive: true, force: true });
  }
}

const hash = content => createHash('sha256').update(content).digest('hex');

test('invalid target and upload mismatch cannot replace the JAR', () => fixture(({ root, exec }) => {
  writeFileSync(join(root, 'app-next.jar'), 'new-jar');
  assert.notEqual(exec(['deploy', 'unknown']).status, 0);
  assert.notEqual(exec(['deploy', 'backend'], `${'0'.repeat(64)}\n`).status, 0);
  assert.equal(readFileSync(join(root, 'backend', 'app.jar'), 'utf8'), 'old-jar');
}));

test('unchanged JAR is archived without stopping; failed stop blocks replacement', () => fixture(({ root, exec }) => {
  writeFileSync(join(root, 'app-next.jar'), 'old-jar');
  const unchanged = exec(['deploy', 'backend'], `${hash('old-jar')}\n`);
  assert.equal(unchanged.status, 0, unchanged.stderr);
  assert.match(unchanged.stdout, /BACKEND_UNCHANGED/);
  assert.equal(readFileSync(join(root, 'state'), 'utf8'), 'active');
  writeFileSync(join(root, 'app-next.jar'), 'new-jar');
  const failed = exec(['deploy', 'backend'], `${hash('new-jar')}\n`, { STOP_STATE: 'failed' });
  assert.notEqual(failed.status, 0);
  assert.match(failed.stderr, /No file replacement/);
  assert.equal(readFileSync(join(root, 'backend', 'app.jar'), 'utf8'), 'old-jar');
}));

test('backend deploy and explicit rollback preserve both versions', () => fixture(({ root, exec }) => {
  writeFileSync(join(root, 'app-next.jar'), 'new-jar');
  const deployed = exec(['deploy', 'backend'], `${hash('new-jar')}\n`);
  assert.equal(deployed.status, 0, deployed.stderr);
  const backup = readdirSync(root).find(name => name.startsWith('backup.'));
  assert.equal(readFileSync(join(root, 'backend', 'app.jar'), 'utf8'), 'new-jar');
  const restored = exec(['rollback', 'backend', backup]);
  assert.equal(restored.status, 0, restored.stderr);
  assert.equal(readFileSync(join(root, 'backend', 'app.jar'), 'utf8'), 'old-jar');
  assert.notEqual(exec(['rollback', 'backend', '../backup.invalid']).status, 0);
}));

test('frontend replacement and rollback remove newly added files from the live root', () => fixture(({ root, dir, exec }) => {
  mkdirSync(join(root, 'dist'));
  writeFileSync(join(root, 'dist', 'index.html'), 'new-index');
  writeFileSync(join(root, 'dist', 'new.js'), 'new-file');
  const packed = spawnSync(bash, ['-c', `tar -czf '${dir}/frontend-next.tar.gz' -C '${dir}/dist' .`]);
  assert.equal(packed.status, 0, packed.stderr?.toString());
  const archiveHash = createHash('sha256').update(readFileSync(join(root, 'frontend-next.tar.gz'))).digest('hex');
  const deployed = exec(['deploy', 'frontend'], `${archiveHash}\n`);
  assert.equal(deployed.status, 0, deployed.stderr);
  assert.equal(readFileSync(join(root, 'www', 'church', 'index.html'), 'utf8'), 'new-index');
  const backup = readdirSync(root).find(name => name.startsWith('backup.'));
  const restored = exec(['rollback', 'frontend', backup]);
  assert.equal(restored.status, 0, restored.stderr);
  assert.deepEqual(readdirSync(join(root, 'www', 'church')), ['index.html']);
}));

test('readiness failure is explicit and leaves backup for manual rollback', () => fixture(({ root, exec }) => {
  writeFileSync(join(root, 'app-next.jar'), 'new-jar');
  const result = exec(['deploy', 'backend'], `${hash('new-jar')}\n`, { CURL_FAIL: '1' });
  assert.notEqual(result.status, 0);
  assert.match(result.stderr, /Backend readiness failed/);
  assert.ok(readdirSync(root).some(name => name.startsWith('backup.')));
}));

test('invalid frontend archive cannot change the live web root', () => fixture(({ root, exec }) => {
  writeFileSync(join(root, 'frontend-next.tar.gz'), 'not-an-archive');
  const result = exec(['deploy', 'frontend'], `${hash('not-an-archive')}\n`);
  assert.notEqual(result.status, 0);
  assert.equal(readFileSync(join(root, 'www', 'church', 'index.html'), 'utf8'), 'old-index');
}));

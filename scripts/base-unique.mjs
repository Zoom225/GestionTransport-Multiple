import { execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const cwd = fileURLToPath(new URL('../', import.meta.url));
process.chdir(cwd);
const target = 'transport_multiples';
const legacy = 'tranport_multiples';
const demo = /^transport_demo_ci_[0-9a-f]{12}$/;
const args = process.argv.slice(2);
if (args.length > 1 || (args.length && args[0] !== '--appliquer')) {
  throw Error('Usage : node scripts/base-unique.mjs [--appliquer]');
}
function docker(command, options, input) {
  return execFileSync('docker', ['compose', 'exec', '-T', 'postgres', command, ...options],
    { input, maxBuffer: 256 * 1024 * 1024, stdio: ['pipe', 'pipe', 'inherit'] });
}
function sql(db, query) {
  return docker('psql', ['-XAtq', '-v', 'ON_ERROR_STOP=1', '-U', 'transport', '-d', db, '-c', query])
    .toString().trim();
}
function idle(db) {
  if (sql('postgres', "SELECT count(*) FROM pg_stat_activity WHERE datname='" + db + "'") !== '0') {
    throw Error('Fermer les connexions à ' + db + ' avant la migration.');
  }
}
function dump(db) {
  return docker('pg_dump', ['-U', 'transport', '--format=plain', db]);
}
function comparable(data) {
  // PostgreSQL ajoute deux clés aléatoires de protection du client psql.
  return data.toString('latin1').replace(/^\\(un)?restrict [a-zA-Z0-9]+$/gm, '');
}
const databases = sql('postgres', 'SELECT datname FROM pg_database ORDER BY datname')
  .split('\n').filter(db => db === target || db === legacy || demo.test(db));
if (!databases.length) throw Error('Aucune base du projet. Vérifier le volume PostgreSQL.');
const info = databases.map(db => {
  const tables = Number(sql(db, "SELECT count(*) FROM pg_tables WHERE schemaname='public'"));
  const counts = tables ? sql(db, 'SELECT (SELECT count(*) FROM administrateurs), (SELECT count(*) FROM voyageurs), (SELECT count(*) FROM reservations)') : '-';
  console.log(db, 'tables', tables, 'administrateurs|voyageurs|réservations', counts);
  return { db, tables };
});
if (!args.length) process.exit(0);
for (const db of databases) idle(db);
const source = databases.includes(target) ? target : databases.includes(legacy) ? legacy : databases[0];
const directory = '.local-validation/sauvegardes/' + Date.now();
mkdirSync(directory, { recursive: true, mode: 0o700 });
const backups = new Map();
for (const db of databases) {
  const data = dump(db);
  const file = directory + '/' + db + '.sql';
  writeFileSync(file, data, { mode: 0o600, flag: 'wx' });
  if (!readFileSync(file).equals(data)) throw Error('Sauvegarde illisible pour ' + db);
  backups.set(db, comparable(data));
}
console.log('Sauvegardes privées dans', directory);
const duplicates = databases.filter(db => db !== source);
for (const db of duplicates) {
  if (!demo.test(db) || backups.get(db) !== backups.get(source)) {
    throw Error('Bases distinctes ou coexistence des deux noms principaux. Rapprochement manuel requis. Aucune base modifiée.');
  }
}
if (source !== target) sql('postgres', 'ALTER DATABASE "' + source + '" RENAME TO ' + target);
if (!info.find(row => row.db === source).tables) {
  docker('psql', ['-X', '-v', 'ON_ERROR_STOP=1', '-U', 'transport', '-d', target, '-1', '-f', '-'],
    readFileSync('scripts/schema-cote-ivoire.sql'));
}
for (const db of duplicates) {
  idle(db);
  idle(target);
  if (comparable(dump(db)) !== backups.get(db) || comparable(dump(target)) !== backups.get(db)) {
    throw Error('Contenu modifié. Copie conservée : ' + db);
  }
  sql('postgres', 'DROP DATABASE "' + db + '"');
  console.log('Copie identique supprimée', db);
}
console.log('Base prête :', target);

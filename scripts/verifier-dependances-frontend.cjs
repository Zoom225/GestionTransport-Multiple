// Codes : 0 = conforme, 1 = installation necessaire, 2 = verification impossible.
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../frontend');
try {
  const manifest = JSON.parse(fs.readFileSync(path.join(root, 'package.json'), 'utf8'));
  const lock = JSON.parse(fs.readFileSync(path.join(root, 'package-lock.json'), 'utf8'));
  for (const name of Object.keys({...manifest.dependencies, ...manifest.devDependencies})) {
    const file = path.join(root, 'node_modules', name, 'package.json');
    if (!fs.existsSync(file)) process.exit(1);
    const installed = JSON.parse(fs.readFileSync(file, 'utf8'));
    if (installed.version !== lock.packages[`node_modules/${name}`]?.version) process.exit(1);
  }
  if (!fs.existsSync(path.join(root, 'node_modules/@angular/cli/bin/ng.js'))) process.exit(1);
  process.exit(0);
} catch {
  console.log('Verification des dependances impossible : verifier les manifestes frontend.');
  process.exit(2);
}

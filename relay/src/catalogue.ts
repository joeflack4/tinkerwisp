/** `catalogue.json` is a copy of `shared/catalogue.json` (a test compares them). Read once, at the start. */
import { existsSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import type { ActionSpec } from '../vendor/effects/types.js';
import { checkCatalogue } from '../vendor/effects/validate.js';

export type Action = ActionSpec & { counts: boolean };

/** The folder with package.json, from the source or from dist/. */
function root(): string {
  for (let folder = dirname(fileURLToPath(import.meta.url)); ; folder = dirname(folder)) {
    if (existsSync(join(folder, 'package.json'))) return folder;
    if (dirname(folder) === folder) throw new Error('package.json not found');
  }
}

export function loadCatalogue(path = join(root(), 'catalogue.json')): Action[] {
  const { actions } = JSON.parse(readFileSync(path, 'utf8')) as { actions: Action[] };
  checkCatalogue(actions);
  for (const a of actions) if (typeof a.counts !== 'boolean' || !a.done) throw new TypeError(`Catalogue: "${a.id}" needs "counts" and "done"`);
  return actions;
}

// CI: сгенерированный клиент должен совпадать с контрактом.
import { readFileSync } from 'node:fs';

const committed = readFileSync(new URL('../src/schema.d.ts', import.meta.url), 'utf8');
const fresh = readFileSync('/tmp/savebite-schema.d.ts', 'utf8');
if (committed !== fresh) {
  console.error('api-client drift: run `pnpm gen:client` and commit src/schema.d.ts');
  process.exit(1);
}
console.log('api-client is in sync with packages/contracts/openapi.yaml');

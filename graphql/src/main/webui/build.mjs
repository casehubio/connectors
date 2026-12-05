import * as esbuild from 'esbuild';
import { join } from 'node:path';

const dir = import.meta.dirname;

await esbuild.build({
  entryPoints: [join(dir, 'src/setup-dependency-wizard.ts')],
  bundle: true,
  format: 'esm',
  outfile: join(dir, '../resources/META-INF/resources/setup-wizard.js'),
  minify: true,
  sourcemap: false,
  target: 'es2022',
});

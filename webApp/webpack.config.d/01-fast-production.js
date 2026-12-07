// Fast, reliable production bundling for itch.io static HTML5 hosting.
// Kotlin/JS IR already performs full dead-code elimination (DCE); disabling
// Terser avoids Windows jest-worker stalls on large Compose bundles while
// itch.io serves gzip/brotli compressed assets automatically.
config.optimization = config.optimization || {};
config.optimization.minimize = false;

config.output = config.output || {};
config.output.publicPath = "";

// Inline the built web app's JS bundle and CSS into its index.html, in
// place, for the Android APK bundle.
//
// Why: the APK serves this page through WebViewAssetLoader, and the app
// bundle loads as an ES module (<script type="module" crossorigin>).
// Module scripts are fetched in CORS mode; on real devices that request
// can be blocked when it is served from the app-assets origin, leaving
// the installed app stuck on the boot splash (v1.0–v1.2 all failed on
// device while passing every desktop check). An inline module script
// needs no subresource request at all — there is nothing to block. The
// stylesheet is inlined for the same reason. The only subresources left
// are <img> files, which never needed CORS.
//
// Run by android/sync-web.sh after copying client/dist into
// android/app/src/main/assets/public/.
import { readFileSync, writeFileSync, readdirSync, rmSync } from "node:fs";
import { join } from "node:path";

const pub = process.argv[2];
if (!pub) { console.error("usage: node inline-web.mjs <public-dir>"); process.exit(1); }
const indexPath = join(pub, "index.html");
let html = readFileSync(indexPath, "utf8");
const assetsDir = join(pub, "assets");
const assets = readdirSync(assetsDir);

// --- CSS: <link rel="stylesheet" ... href="./assets/xxx.css"> -> <style>
const cssName = assets.find((f) => /^index-.*\.css$/.test(f));
if (!cssName) { console.error("no index-*.css in assets — nothing to inline"); process.exit(1); }
const css = readFileSync(join(assetsDir, cssName), "utf8");
if (css.includes("</style")) { console.error("CSS contains </style — refusing to inline"); process.exit(1); }
const linkRe = new RegExp(`<link rel="stylesheet"[^>]*href="\\./assets/${cssName.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")}"[^>]*>`);
if (!linkRe.test(html)) { console.error("stylesheet <link> for " + cssName + " not found in index.html"); process.exit(1); }
html = html.replace(linkRe, () => `<style>\n${css}\n</style>`);

// --- JS: <script type="module" ... src="./assets/xxx.js"></script> -> inline module
const jsName = assets.find((f) => /^index-.*\.js$/.test(f));
if (!jsName) { console.error("no index-*.js in assets — nothing to inline"); process.exit(1); }
let js = readFileSync(join(assetsDir, jsName), "utf8");
// Escape the one sequence that would end the script element early; in a
// JS string or regex literal "<\/script" means exactly "</script".
js = js.replaceAll("</script", "<\\/script");
const scriptRe = new RegExp(`<script type="module"[^>]*src="\\./assets/${jsName.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")}"[^>]*></script>`);
if (!scriptRe.test(html)) { console.error("module <script> for " + jsName + " not found in index.html"); process.exit(1); }
html = html.replace(scriptRe, () => `<script type="module">\n${js}\n</script>`);

if (html.includes(`src="./assets/${jsName}"`) || html.includes(`href="./assets/${cssName}"`)) {
  console.error("external bundle references remain after inlining");
  process.exit(1);
}
writeFileSync(indexPath, html);
// The external copies are dead weight once inlined — drop them so the
// APK carries the bundle exactly once.
rmSync(join(assetsDir, jsName));
rmSync(join(assetsDir, cssName));
console.log(`inlined ${jsName} (${js.length} bytes) and ${cssName} (${css.length} bytes) into index.html (${html.length} bytes total)`);

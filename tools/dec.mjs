import fs from "fs"; import path from "path"; import AdmZip from "adm-zip";
import { createRequire } from "module"; const require = createRequire(import.meta.url);
const { decompile } = require("@run-slicer/vf");
const [, , modJar, outDir, ...libJars] = process.argv;
const mod = new AdmZip(modJar);
const own = new Map();
for (const e of mod.getEntries()) if (e.entryName.endsWith(".class") && e.entryName.startsWith("com/riftwalk/")) own.set(e.entryName.slice(0, -6), e.getData());
const libs = libJars.map(j => new AdmZip(j));
const libIndex = new Map();
libs.forEach((z, i) => { for (const e of z.getEntries()) if (e.entryName.endsWith(".class") && !libIndex.has(e.entryName.slice(0, -6))) libIndex.set(e.entryName.slice(0, -6), e); });
const names = [...own.keys()];
const tops = names.filter(n => !n.includes("$"));
console.log("classes", names.length, "top-level", tops.length, "library classes", libIndex.size);
const batch = 40; let done = 0, failed = [];
for (let i = 0; i < tops.length; i += batch) {
  const part = tops.slice(i, i + batch);
  const want = names.filter(n => part.some(t => n === t || n.startsWith(t + "$")));
  let res;
  try {
    res = await decompile(want, {
      source: async n => own.get(n) ?? (libIndex.has(n) ? libIndex.get(n).getData() : null),
      resources: [],
      options: { "ban": "", "dgs": "1", "rsy": "1", "rbr": "1", "ind": "    ", "udv": "1", "ump": "1", "lit": "0", "mpm": "0", "nls": "1" },
      logger: { writeMessage() {}, startClass() {}, endClass() {}, startMethod() {}, endMethod() {}, startReadingClass() {}, endReadingClass() {}, startWriteClass() {}, endWriteClass() {} },
    });
  } catch (e) { console.log("batch failed", i, String(e).slice(0, 200)); failed.push(...part); continue; }
  for (const t of part) {
    const src = res[t];
    if (!src) { failed.push(t); continue; }
    const f = path.join(outDir, t + ".java"); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, src); done++;
  }
  process.stdout.write(`\r${done}/${tops.length}`);
}
console.log("\ndone", done, "failed", failed.length, failed.slice(0, 20));

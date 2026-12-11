// Runs the hairline kernel and the six figures under a fake DOM and writes what they draw
// as a Kotlin test fixture, so the Kotlin port can be checked against the JS.
//
//   node hairline/fixtures.mjs
//
// The protocol (the Kotlin tests repeat it exactly), per figure, at the middle of its range:
//   now = 10000; settle = 180 frames, each `now += 1000 / 60`, then every tick (1 / 60, now).
//   rest: one settle. Pegs only: off = move([5, 5]) from rest, settle, capture; then leave() and settle.
//   for i in 0, 1: move(tour[i]) at the current now, settle, capture at<i>.
//   leave(), settle, capture left.
// Run twice, the output is byte-identical. Nothing here is random and no real clock is read.

import { readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const kernelPath = join(root, ".agents/skills/hairline-create/kernel.js");
const outPath = join(root, "shared/src/commonTest/kotlin/com/faceentry/zenny/ui/figure/FigureFixtures.kt");
const NAMES = ["pegs", "blocks", "feed", "gates", "loupe", "scanner"];

// ---- the fake DOM: just what the kernel and the figures touch ----

class Node {
  constructor(tag) {
    this.tag = tag;
    this.attrs = new Map();
    this.children = [];
    this.textContent = "";
    const tokens = () => (this.attrs.get("class") ?? "").split(/\s+/).filter(Boolean);
    const write = (list) => this.attrs.set("class", list.join(" "));
    this.classList = {
      add: (...cs) => {
        const list = tokens();
        for (const c of cs) if (!list.includes(c)) list.push(c);
        write(list);
      },
      remove: (...cs) => write(tokens().filter((c) => !cs.includes(c))),
      contains: (c) => tokens().includes(c),
      toggle: (c, force) => {
        const has = tokens().includes(c);
        const on = force === undefined ? !has : !!force;
        if (on && !has) write([...tokens(), c]);
        if (!on && has) write(tokens().filter((x) => x !== c));
        return on;
      },
    };
  }
  setAttribute(k, v) { this.attrs.set(k, String(v)); }
  getAttribute(k) { return this.attrs.has(k) ? this.attrs.get(k) : null; }
  appendChild(c) { this.children.push(c); return c; }
  replaceChildren(...cs) { this.children = cs; }
}

let now = 0;
globalThis.document = { createElementNS: (_ns, tag) => new Node(tag) };
globalThis.window = { setTimeout: () => 0 };
Object.defineProperty(globalThis, "performance", { value: { now: () => now }, configurable: true, writable: true });

// The kernel evaluated afresh each time, so its gradient counter starts at zero.
const kernelSrc = readFileSync(kernelPath, "utf8");
const loadKernel = () => new Function(kernelSrc + "\nreturn HL;")();

// ---- capture: the svg as lines of text ----

function capture(svg) {
  const byId = new Map();
  const index = (n) => {
    if (n.getAttribute("id") !== null) byId.set(n.getAttribute("id"), n);
    n.children.forEach(index);
  };
  index(svg);
  const lines = [];
  const attr = (n, k, fallback = "0") => n.getAttribute(k) ?? fallback;
  // A class list as CSS reads it: gates.js writes "dot " with a trailing space.
  const cls = (n) => (n.getAttribute("class") ?? "").split(/\s+/).filter(Boolean).join(" ");
  const walk = (n, ghost) => {
    switch (n.tag) {
      case "defs": case "mask": case "linearGradient": case "stop": case "rect":
        return;
      case "g":
        if (n.getAttribute("class") === "ghost") {
          const id = /^url\(#(.+)\)$/.exec(n.getAttribute("mask"))[1];
          const gradient = byId.get(id + "g");
          const span = `${gradient.getAttribute("y1")}|${gradient.getAttribute("y2")}`;
          for (const c of n.children) lines.push(`ghost|ghost|${attr(c, "d", "")}|${span}`);
        } else n.children.forEach((c) => walk(c, ghost));
        return;
      case "path":
        lines.push(`path|${cls(n)}|${attr(n, "d", "")}`);
        return;
      case "circle":
        lines.push(`circle|${cls(n)}|${attr(n, "cx")} ${attr(n, "cy")} ${attr(n, "r")}`);
        return;
      case "ellipse":
        lines.push(`ellipse|${cls(n)}|${attr(n, "cx")} ${attr(n, "cy")} ${attr(n, "rx")} ${attr(n, "ry")}`);
        return;
      default:
        throw new Error(`fixtures.mjs does not know <${n.tag}>`);
    }
  };
  svg.children.forEach((c) => walk(c, false));
  return lines.join("\n");
}

// ---- the figures ----

function runFigure(name) {
  const HL = loadKernel();
  const ticks = [];
  let handlers = null;
  const HL2 = {
    ...HL,
    register: (_stage, tick) => { ticks.push(tick); return { wake() {}, unregister() {} }; },
    pointer: (_stage, on) => { handlers = on; return () => {}; },
  };
  let figure = null;
  new Function("HL", "hairline", readFileSync(join(root, "hairline", `${name}.js`), "utf8"))(HL2, (def) => { figure = def; });

  now = 10000;
  const svg = new Node("svg"), stage = {}, read = { textContent: "" };
  figure.mount({ stage, svg, read }, figure.range[1]);

  const settle = () => {
    for (let f = 0; f < 180; f++) {
      now += 1000 / 60;
      for (const tick of ticks) tick(1 / 60, now);
    }
  };

  const poses = {};
  settle();
  poses.rest = capture(svg);
  if (name === "pegs") {
    handlers.move([5, 5]);
    settle();
    poses.off = capture(svg);
    handlers.leave();
    settle();
  }
  for (const i of [0, 1]) {
    handlers.move(figure.tour[i]);
    settle();
    poses[`at${i}`] = capture(svg);
  }
  handlers.leave();
  settle();
  poses.left = capture(svg);
  return poses;
}

// ---- the kernel's own functions ----

function kernelCases() {
  const HL = loadKernel();
  const out = {};
  for (const t of [0.1, 0.25, 0.5, 0.75, 0.9]) out[`ease:${t}`] = String(HL.EASE_LIFT(t));

  const C = HL.Cam(45, 0.5, 1.66);
  HL.fit(C, [[0, 0, -6], [124, 110, -6], [124, 0, 0], [0, 110, 0], [0, 0, 38], [118, 110, 30]], 200, 166);
  const P = HL.proj(C);
  out.proj = P(10, 20, 5).join(" ");
  out.unproj = HL.unproj(C, 210, 150, 8).join(" ");
  const pr = HL.prism(P, HL.facing(C), ...HL.rings(0, 0, 124, 110, 9, 2), -6, 0);
  out.prism = `path|sil|${pr.sil}\npath|crease|${pr.crease}`;
  out.fillet = `path||${HL.open(HL.fillet([[0, 0], [40, 0], [40, 30], [0, 30]], [4, 4, 4, 4]))}`;
  const sp = HL.spring(0);
  sp.t = 10;
  for (let i = 0; i < 30; i++) HL.stepS(sp, 1 / 60);
  out.spring = String(sp.x);
  return out;
}

// ---- the Kotlin file ----

const raw = (text) => {
  if (text.includes('"""')) throw new Error("a fixture holds a triple quote");
  if (text.length > 60000) throw new Error(`a fixture is ${text.length} characters; the Native compiler caps a string at 64 KB`);
  return '"""' + text.replaceAll("$", "${'$'}") + '"""';
};
const ident = (name, pose) => name + pose[0].toUpperCase() + pose.slice(1);

const poseMap = {};
for (const name of NAMES) for (const [pose, text] of Object.entries(runFigure(name))) poseMap[`${name}:${pose}`] = text;
const kernel = kernelCases();

let kt = "// Generated by hairline/fixtures.mjs — do not edit.\n";
kt += "package com.faceentry.zenny.ui.figure\n\n";
kt += "internal object FigureFixtures {\n";
for (const [key, text] of Object.entries(poseMap)) {
  const [name, pose] = key.split(":");
  kt += `    private val ${ident(name, pose)} = ${raw(text)}\n\n`;
}
kt += "    val poses: Map<String, String> = mapOf(\n";
kt += Object.keys(poseMap).map((key) => { const [n, p] = key.split(":"); return `        "${key}" to ${ident(n, p)}`; }).join(",\n") + ",\n    )\n\n";
kt += "    val kernel: Map<String, String> = mapOf(\n";
kt += Object.entries(kernel).map(([key, text]) => `        "${key}" to ${raw(text)}`).join(",\n") + ",\n    )\n}\n";
writeFileSync(outPath, kt);
console.log(`wrote ${Object.keys(poseMap).length} poses and ${Object.keys(kernel).length} kernel cases to ${outPath}`);

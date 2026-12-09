/**
 * Gates: a stepped payday channel with four sliding bill-gate sluices and five
 * water-level basins stepping down from salary to what is left. Picking a gate
 * lifts it and ripples the levels downstream, staggered outward. The slider
 * sets how high the gate lifts.
 */
const {
  Cam, clamp, facing, fit, hull, open, poly, prism, proj, ringAt,
  rings, rrect, run, seg, tdone, tset, tval, tween, unproj,
  disposer, mk, place, pointer, put, reflect, register, solid,
} = HL;

const N = 4, W = 68, D = 142, WH = 22, WR = 6, WT = 4.6;
const GY = [28, 57, 86, 115], GT = 4.4, GH = 22, STAG = 50;
const REST_W = [19, 15.5, 12.5, 9.5, 7], REST_G = [2.5, 10, 2.5, 2.5], REST_MARK = 1;

const LR = (pts) => (pts[0][0] <= pts[pts.length - 1][0] ? pts : pts.slice().reverse());

function troughPaths(P, front, outer, inner) {
  const far = [
    [poly(hull(ringAt(P, outer, 0).concat(ringAt(P, outer, WH)))), "sil"],
    [poly(ringAt(P, inner, WH)), "nf"],
    [open(ringAt(P, run(inner, (q) => !front(q)), 2.5)), "nf lo"],
  ];
  const iF = LR(ringAt(P, run(inner, front), WH));
  const oT = LR(ringAt(P, run(outer, front), WH));
  const oB = LR(ringAt(P, run(outer, front), 0));
  const near = [
    [poly([...iF, oT[oT.length - 1], ...oB.slice().reverse(), oT[0]]), "fo"],
    [open(oT), "nf lo"],
    [open(iF), "nf"],
    [open([oT[0], ...oB, oT[oT.length - 1]]), "nf sil"],
  ];
  return { far, near };
}

function mount({ stage, svg, read }, value) {
  const bag = disposer();
  let liftMax = value;

  const C = Cam(45, 0.5, 1.72);
  fit(C, [
    [0, 0, 0], [W, D, -8], [W, 0, 0], [0, D, 0],
    [0, 0, WH + 24], [W, 0, WH + 24],
  ], 200, 168);
  const P = proj(C), front = facing(C);

  const outer = rrect(0, 0, W, D, WR, 6);
  const inner = rrect(WT, WT, W - WT, D - WT, WR - 2.5, 6);
  const tp = troughPaths(P, front, outer, inner);

  const g = mk("g", {}, svg);
  reflect(svg, g, P, front, outer, 0, 14);
  for (const [d, cls] of tp.far) mk("path", { d, class: cls }, g);

  // Interleave five water basins and four sluice gates strictly back-to-front (+y).
  const spans = [
    [WT + 1, GY[0] - 0.6],
    [GY[0] + GT + 0.6, GY[1] - 0.6],
    [GY[1] + GT + 0.6, GY[2] - 0.6],
    [GY[2] + GT + 0.6, GY[3] - 0.6],
    [GY[3] + GT + 0.6, D - WT - 1],
  ];
  const basins = [], gates = [];

  for (let k = 0; k < 5; k++) {
    const [y0, y1] = spans[k];
    const [br, bi] = rings(WT + 0.8, y0, W - WT - 0.8, y1, 2.2, 0.8);
    const el = solid(g);
    const ripple = mk("path", { class: "nf lo" }, el.g);
    basins.push({ y0, y1, br, bi, el, ripple, h: tween(REST_W[k]), drawn: NaN });

    if (k < N) {
      const gy = GY[k];
      const [gr, gi] = rings(WT + 0.6, gy, W - WT - 0.6, gy + GT, 1.8, 0.65);
      const [hr, hi] = rings(W / 2 - 9, gy + 0.4, W / 2 + 9, gy + GT - 0.4, 1.4, 0.5);
      const grp = mk("g", {}, g);
      const slab = solid(grp), handle = solid(grp);
      const dot = mk("circle", { r: 1.1, class: "dot " + (k === REST_MARK ? "" : "off") }, grp);
      slab.sil.classList.toggle("hi", k === REST_MARK);
      handle.sil.classList.toggle("hi", k === REST_MARK);
      gates.push({ gy, gr, gi, hr, hi, slab, handle, dot, z: tween(REST_G[k]), drawn: NaN });
    }
  }

  for (const [d, cls] of tp.near) mk("path", { d, class: cls }, g);

  function drawBasin(bs, h) {
    const q = Math.round(h * 40) / 40;
    if (q === bs.drawn) return;
    bs.drawn = q;
    put(bs.el, prism(P, front, bs.br, bs.bi, 2.0, q));
    const ym = (bs.y0 + bs.y1) / 2;
    bs.ripple.setAttribute("d", seg(P(WT + 10, ym, q), P(W - WT - 10, ym, q)));
  }

  function drawGate(gt, z0) {
    const q = Math.round(z0 * 40) / 40;
    if (q === gt.drawn) return;
    gt.drawn = q;
    put(gt.slab, prism(P, front, gt.gr, gt.gi, q, q + GH));
    put(gt.handle, prism(P, front, gt.hr, gt.hi, q + GH, q + GH + 4.5));
    place(gt.dot, P(W / 2, gt.gy + GT / 2, q + GH + 4.5));
  }

  const B = register(stage, (_dt, now) => {
    let m = false;
    for (const bs of basins) { drawBasin(bs, tval(bs.h, now)); if (!tdone(bs.h, now)) m = true; }
    for (const gt of gates) { drawGate(gt, tval(gt.z, now)); if (!tdone(gt.z, now)) m = true; }
    return m;
  });
  bag.add(B.unregister);

  function hit([sx, sy]) {
    const [wx, wy] = unproj(C, sx, sy, 14);
    if (wx < -6 || wx > W + 6 || wy < -4 || wy > D + 4) return -1;
    let best = 0, bestD = 1e9;
    GY.forEach((gy, i) => { const d = Math.abs(wy - (gy + GT / 2)); if (d < bestD) { bestD = d; best = i; } });
    return best;
  }

  let act = -1;
  function retarget(a, immediate) {
    const now = performance.now(), from = a >= 0 ? a : act >= 0 ? act : REST_MARK;
    act = a;
    const hiIdx = a >= 0 ? a : REST_MARK;
    gates.forEach((gt, i) => {
      const dist = a < 0 ? 0 : Math.abs(i - a);
      const target = a < 0 ? REST_G[i] : dist === 0 ? 2.5 + liftMax : dist === 1 ? 2.5 + liftMax * 0.28 : 2.5;
      tset(gt.z, target, now, immediate ? 0 : Math.abs(i - from) * STAG);
      gt.slab.sil.classList.toggle("hi", i === hiIdx);
      gt.handle.sil.classList.toggle("hi", i === hiIdx);
      gt.dot.setAttribute("class", "dot" + (i === hiIdx ? "" : " off"));
    });
    basins.forEach((bs, k) => {
      const delta = a < 0 ? 0 : k === a ? -3.2 : k === a + 1 ? 3.8 : k > a + 1 ? 2.0 : -0.8;
      const dist = a < 0 ? 0 : Math.abs(k - a);
      tset(bs.h, clamp(REST_W[k] + delta, 4.5, WH - 2), now, immediate ? 0 : dist * STAG);
    });
    read.textContent = a < 0 ? "rest" : `bill ${a + 1}`;
    B.wake();
  }

  bag.add(pointer(stage, {
    move: (p) => { const a = hit(p); if (a !== act) retarget(a, false); },
    leave: () => { if (act !== -1) retarget(-1, false); },
  }));
  bag.add(() => svg.replaceChildren());

  return {
    set: (v) => { liftMax = v; if (act >= 0) retarget(act, true); },
    destroy: bag.dispose,
  };
}

hairline({
  name: "gates",
  means: "Four bill-gate sluices along a payday channel: picking a gate lifts it and ripples the levels downstream.",
  rules: [1, 2, 4, 5, 6, 8, 9],
  range: [8, 14, 18],
  tour: [[250, 158], [180, 193], [144, 211], null],
  mount,
});

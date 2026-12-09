/**
 * Blocks: a recessed ledger plinth packed with seven proportional category
 * tiles in a treemap layout, echoing Zenny's BlockStage. At rest the largest
 * tile stands proud and bright; picking any tile lifts it cleanly while its
 * neighbours settle in turn, staggered outward by distance.
 */
const {
  Cam, facing, fit, prism, proj, rings, tdone, tset, tval, tween, unproj,
  disposer, flatDot, mk, place, pointer, put, reflect, register, solid,
} = HL;

const W = 124, D = 104, PAD = 6, BH = 7, STAG = 42;
// Binary-split treemap ordered strictly back-to-front for Cam(45, 0.5, S).
const SPEC = [
  { r: [0, 0, 66.4, 56.4], h0: 19, dots: 3, rank: 1 },
  { r: [0, 59.6, 32.4, 104], h0: 11, dots: 2, rank: 4 },
  { r: [35.6, 59.6, 66.4, 104], h0: 9.5, dots: 2, rank: 5 },
  { r: [69.6, 0, 124, 42.4], h0: 15, dots: 3, rank: 2 },
  { r: [69.6, 45.6, 124, 76.4], h0: 12.5, dots: 2, rank: 3 },
  { r: [69.6, 79.6, 96.4, 104], h0: 8, dots: 1, rank: 6 },
  { r: [99.6, 79.6, 124, 104], h0: 6.5, dots: 1, rank: 7 },
];
const REST_MARK = 0;

function mount({ stage, svg, read }, value) {
  const bag = disposer();
  let liftMax = value;

  const C = Cam(45, 0.5, 1.54);
  fit(C, [
    [-PAD, -PAD, -BH], [W + PAD, D + PAD, -BH], [W + PAD, -PAD, 0], [-PAD, D + PAD, 0],
    [0, 0, 19 + 28], [W, 0, 15 + 26],
  ], 200, 168);
  const P = proj(C), front = facing(C);

  const g = mk("g", {}, svg);
  const [pr, pi] = rings(-PAD, -PAD, W + PAD, D + PAD, 9, 2.2);
  reflect(svg, g, P, front, pr, -BH, 14);
  put(solid(g), prism(P, front, pr, pi, -BH, 0));

  const tiles = SPEC.map((sp, i) => {
    const [x0, y0, x1, y1] = sp.r;
    const [ring, inner] = rings(x0, y0, x1, y1, 4.0, 1.3);
    const el = solid(g);
    el.sil.classList.toggle("hi", i === REST_MARK);
    const dEls = [];
    for (let k = 0; k < sp.dots; k++) {
      dEls.push(flatDot(el.g, C, 0.9, i === REST_MARK ? "dot" : "dot off"));
    }
    return {
      i, sp, x0, y0, x1, y1,
      cx: (x0 + x1) / 2, cy: (y0 + y1) / 2,
      ring, inner, el, dEls,
      h: tween(sp.h0), drawn: NaN,
    };
  });

  function drawTile(tl, h) {
    const q = Math.round(h * 40) / 40;
    if (q === tl.drawn) return;
    tl.drawn = q;
    put(tl.el, prism(P, front, tl.ring, tl.inner, 0, q));
    // Place weight dots neatly near the tile's top-left inner corner.
    tl.dEls.forEach((el, k) => {
      place(el, P(tl.x0 + 7.5 + k * 5.2, tl.y0 + 7.5, q));
    });
  }

  const B = register(stage, (_dt, now) => {
    let m = false;
    for (const tl of tiles) {
      drawTile(tl, tval(tl.h, now));
      if (!tdone(tl.h, now)) m = true;
    }
    return m;
  });
  bag.add(B.unregister);

  function hit([sx, sy]) {
    const [wx, wy] = unproj(C, sx, sy, 10);
    if (wx < -3 || wx > W + 3 || wy < -3 || wy > D + 3) return -1;
    for (const tl of tiles) {
      if (wx >= tl.x0 - 2 && wx <= tl.x1 + 2 && wy >= tl.y0 - 2 && wy <= tl.y1 + 2) return tl.i;
    }
    return -1;
  }

  let act = -1;
  function retarget(a, immediate) {
    const now = performance.now(), ref = tiles[a >= 0 ? a : act >= 0 ? act : REST_MARK];
    act = a;
    const hiIdx = a >= 0 ? a : REST_MARK;
    tiles.forEach((tl, i) => {
      const dist = Math.hypot(tl.cx - ref.cx, tl.cy - ref.cy);
      const delay = immediate ? 0 : Math.round(dist / 34) * STAG;
      const target = a < 0 ? tl.sp.h0 : i === a ? tl.sp.h0 + liftMax : dist < 64 ? tl.sp.h0 * 0.65 : tl.sp.h0 * 0.85;
      tset(tl.h, target, now, delay);
      const hi = i === hiIdx;
      tl.el.sil.classList.toggle("hi", hi);
      tl.dEls.forEach((el) => el.setAttribute("class", hi ? "dot" : "dot off"));
    });
    read.textContent = a < 0 ? "rest" : `tile ${tiles[a].sp.rank}`;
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
  name: "blocks",
  means: "Seven proportional category tiles in a ledger plinth: picking a tile lifts it proud while neighbours settle.",
  rules: [1, 2, 4, 5, 6, 8, 9],
  range: [10, 18, 26],
  tour: [[195, 149], [228, 202], [211, 227], null],
  mount,
});

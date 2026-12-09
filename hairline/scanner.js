/**
 * Scanner: a desk receipt scanner holding a scalloped receipt with five line
 * items and a total row beneath a sliding optical scan bar. Scrubbing along
 * the receipt glides the scan bar on twin rails while each line item rises in
 * relief as the beam passes over it. The slider sets the falloff width.
 */
const {
  Cam, clamp, facing, fit, lerp, open, poly, prism, proj, rings, rrect,
  seg, spring, stepS, unproj,
  disposer, mk, place, pointer, put, reflect, register, solid,
} = HL;

const W = 108, D = 124, BH = 7;
const SX0 = 18, SX1 = 90, SY0 = 12, SY1 = 112;
const ROWS = [
  { y: 24, lw: 34, rw: 14, name: "item 1" },
  { y: 39, lw: 26, rw: 16, name: "item 2" },
  { y: 54, lw: 38, rw: 14, name: "item 3" },
  { y: 69, lw: 22, rw: 15, name: "item 4" },
  { y: 84, lw: 31, rw: 14, name: "item 5" },
  { y: 100, lw: 38, rw: 20, name: "total" },
];
const REST_Y = 39, H_BASE = 2.0, H_MAX = 11.5, BAR_Z = 18;

function receiptSheet(P) {
  const top = [], bot = [];
  for (let i = 0; i <= 12; i++) {
    const x = lerp(SX0, SX1, i / 12), bump = i % 2 === 1 ? 1.3 : 0;
    top.push(P(x, SY0 - bump, 0.6));
    bot.push(P(x, SY1 + bump, 0.6));
  }
  return {
    sheet: poly([...top, ...bot.reverse()]),
    div: seg(P(SX0 + 5, 92, 0.7), P(SX1 - 5, 92, 0.7)),
  };
}

function mount({ stage, svg, read }, value) {
  const bag = disposer();
  let sigma = value;

  const C = Cam(45, 0.5, 1.62);
  fit(C, [
    [0, 0, -BH], [W, D, -BH], [W, 0, 0], [0, D, 0],
    [0, 0, BAR_Z + 8], [W, D, BAR_Z + 4],
  ], 200, 166);
  const P = proj(C), front = facing(C);

  const g = mk("g", {}, svg);
  const [br, bi] = rings(0, 0, W, D, 9, 2.0);
  reflect(svg, g, P, front, br, -BH, 14);
  put(solid(g), prism(P, front, br, bi, -BH, 0));

  // Twin side guide rails along the scanner bed
  const [lr, li] = rings(5, 8, 11, D - 8, 2.5, 0.8);
  const [rr, ri] = rings(W - 11, 8, W - 5, D - 8, 2.5, 0.8);
  put(solid(g), prism(P, front, lr, li, 0, 4.5));
  put(solid(g), prism(P, front, rr, ri, 0, 4.5));

  // Scalloped receipt sheet lying on the scan bed
  const rs = receiptSheet(P);
  mk("path", { d: rs.sheet, class: "sil" }, g);
  mk("path", { d: rs.div, class: "dash" }, g);

  // Dashed scan line projected down onto the paper BEFORE items & bar (rule 06)
  const beam = mk("path", { class: "dash" }, g);

  // Six line-item relief rows (name pill + amount pill) painted back to front
  const items = ROWS.map((row) => {
    const h0 = H_BASE + (H_MAX - H_BASE) * Math.exp(-((row.y - REST_Y) ** 2) / (2 * 18 * 18)) * 0.55;
    const [lRing, lIn] = rings(SX0 + 5, row.y - 3.2, SX0 + 5 + row.lw, row.y + 3.2, 2.2, 0.8);
    const [rRing, rIn] = rings(SX1 - 5 - row.rw, row.y - 3.2, SX1 - 5, row.y + 3.2, 2.2, 0.8);
    return {
      row, h0, lRing, lIn, rRing, rIn,
      lEl: solid(g), rEl: solid(g),
      sp: spring(h0, { eps: 0.03 }), drawn: NaN,
    };
  });

  // Sliding optical scan carriage bridge (feet first, top beam seated cleanly on top)
  const bGrp = mk("g", {}, g);
  const footL = solid(bGrp), footR = solid(bGrp), bar = solid(bGrp);
  bar.sil.classList.add("hi");
  const led = mk("circle", { r: 1.25, class: "dot" }, bGrp);

  const spY = spring(REST_Y, { eps: 0.04 });
  let dY = NaN;

  function drawItem(it) {
    const h = Math.round(it.sp.x * 40) / 40;
    if (h === it.drawn) return;
    it.drawn = h;
    put(it.lEl, prism(P, front, it.lRing, it.lIn, 0.7, h));
    put(it.rEl, prism(P, front, it.rRing, it.rIn, 0.7, h));
  }

  function drawBar() {
    const y = Math.round(spY.x * 20) / 20;
    if (y === dY) return;
    dY = y;
    const [fl, fli] = rings(4, y - 4.8, 12, y + 4.8, 2.6, 0.8);
    const [fr, fri] = rings(W - 12, y - 4.8, W - 4, y + 4.8, 2.6, 0.8);
    const [brg, bri] = rings(4, y - 3.8, W - 4, y + 3.8, 2.8, 0.9);
    put(footL, prism(P, front, fl, fli, 4.5, BAR_Z));
    put(bar, prism(P, front, brg, bri, BAR_Z, BAR_Z + 5.2));
    put(footR, prism(P, front, fr, fri, 4.5, BAR_Z));
    place(led, P(W - 8, y, BAR_Z + 5.2));
    beam.setAttribute("d", seg(P(SX0 + 2, y, 0.8), P(SX1 - 2, y, 0.8)));
  }

  const B = register(stage, (dt) => {
    let m = false;
    if (stepS(spY, dt)) m = true;
    for (const it of items) {
      if (stepS(it.sp, dt)) m = true;
      drawItem(it);
    }
    drawBar();
    return m;
  });
  bag.add(B.unregister);

  let overY = null;
  function retarget() {
    const active = overY !== null;
    spY.t = active ? overY : REST_Y;
    let best = -1, bestD = 1e9;
    items.forEach((it, i) => {
      if (active) {
        const d = Math.abs(it.row.y - overY);
        if (d < bestD) { bestD = d; best = i; }
        it.sp.t = H_BASE + (H_MAX - H_BASE) * Math.exp(-(d * d) / (2 * sigma * sigma));
      } else {
        it.sp.t = it.h0;
      }
    });
    items.forEach((it, i) => {
      const hi = active && i === best;
      it.lEl.sil.classList.toggle("hi", hi);
      it.rEl.sil.classList.toggle("hi", hi);
    });
    bar.sil.classList.toggle("hi", !active);
    led.setAttribute("class", active ? "dot off" : "dot");
    read.textContent = active ? items[best].row.name : "rest";
    B.wake();
  }

  bag.add(pointer(stage, {
    move: (p) => {
      const [wx, wy] = unproj(C, p[0], p[1], 0);
      overY = wx >= -4 && wx <= W + 4 && wy >= -4 && wy <= D + 4 ? clamp(wy, 20, 102) : null;
      retarget();
    },
    leave: () => { overY = null; retarget(); },
  }));
  bag.add(() => svg.replaceChildren());
  items.forEach(drawItem);
  drawBar();

  return {
    set: (v) => { sigma = v; if (overY !== null) retarget(); },
    destroy: bag.dispose,
  };
}

hairline({
  name: "scanner",
  means: "A desk receipt scanner: scrubbing the optical bar lifts each line item and total off the slip in relief.",
  rules: [1, 3, 4, 5, 6, 8, 9],
  range: [11, 20, 32],
  tour: [[244, 158], [192, 183], [156, 201], null],
  mount,
});

/**
 * Feed: a compact counter receipt printer with a hinged paper hood, tactile
 * feed button, and a blank paper tongue resting past the tear slot. Scrubbing
 * forward along the paper axis depresses the button, turns the platen roller,
 * and drapes blank paper onto the counter with nothing printed.
 */
const {
  Cam, clamp, facing, fit, hull, lerp, open, poly, prism, proj,
  ringAt, rings, rrect, run, seg, spring, stepS, unproj,
  disposer, mk, place, pointer, put, reflect, register, solid,
} = HL;

const PW = 78, PD = 82, BH = 20, TH = 44;
const PX0 = 11, PX1 = 53, SY = 45, SZ = 43.5;
const L_REST = 34, Y_HIT0 = 28, Y_HIT1 = 122;

function tapered(P, front, foot, top, inner, z0, z1) {
  return {
    sil: poly(hull(ringAt(P, foot, z0).concat(ringAt(P, top, z1)))),
    crease: open(ringAt(P, run(inner, front), z1)),
  };
}

/** Smooth 3D trajectory [y, z]: arches out of the slot and settles gently onto the counter. */
function paperCurve(s, arch) {
  const k = 0.025 + arch * 0.007, th0 = 0.74 - arch * 0.12;
  let y = SY, z = SZ;
  const steps = Math.max(1, Math.ceil(s / 3)), ds = s / steps;
  for (let i = 0; i < steps; i++) {
    let ang = Math.max(-0.58, th0 - k * (i + 0.5) * ds);
    // Softly level out as the receipt approaches the counter plane (z = 2.5).
    if (ang < 0 && z < 16) ang *= clamp((z - 2.5) / 13.5, 0, 1);
    y += Math.cos(ang) * ds;
    z = Math.max(2.5, z + Math.sin(ang) * ds);
  }
  return [y, z];
}

function paperPaths(P, len, arch) {
  const segs = 18, left = [], right = [], thick = [];
  for (let i = 0; i <= segs; i++) {
    const [y, z] = paperCurve((len * i) / segs, arch);
    left.push(P(PX0, y, z));
    right.push(P(PX1, y, z));
    thick.push(P(PX1, y, z - 1.2));
  }
  const [ey, ez] = paperCurve(len, arch), [py, pz] = paperCurve(Math.max(0, len - 2), arch);
  const tl = Math.hypot(ey - py, ez - pz) || 1, dy = (ey - py) / tl, dz = (ez - pz) / tl;
  const tip = [];
  for (let i = 0; i <= 10; i++) {
    const bump = i % 2 === 1 ? 1.5 : 0;
    tip.push(P(lerp(PX0, PX1, i / 10), ey + dy * bump, ez + dz * bump));
  }
  let ticks = "";
  for (let s = 10; s < len - 6; s += 10) {
    const [y, z] = paperCurve(s, arch);
    ticks += seg(P(PX0 + 2.6, y, z), P(PX0 + 5.2, y, z));
  }
  return {
    sil: poly([...left, ...tip.slice(1, -1), ...right.slice().reverse()]),
    thick: open(thick),
    ticks,
    crease: seg(P(PX0 + 1.5, SY + 1, SZ + 0.5), P(PX1 - 1.5, SY + 1, SZ + 0.5)),
    tipEdge: open(tip),
  };
}

function mount({ stage, svg, read }, value) {
  const bag = disposer();
  let maxFeed = value;

  const C = Cam(45, 0.5, 2.0);
  const [farY, farZ] = paperCurve(L_REST + 60, 0.8);
  fit(C, [
    [0, 0, 0], [PW, PD, -8], [PW, 0, 0], [0, PD, 0],
    [0, 0, TH + 12], [PX0, farY + 3, farZ], [PX1, farY + 3, farZ],
  ], 204, 166);
  const P = proj(C), front = facing(C);

  const g = mk("g", {}, svg);
  const baseO = rrect(0, 0, PW, PD, 8, 6), baseI = rrect(2, 2, PW - 2, PD - 2, 6, 6);
  reflect(svg, g, P, front, baseO, 0, 14);
  put(solid(g), prism(P, front, baseO, baseI, 0, BH));

  // Front lower apron deck and back tapered paper-roll hood
  put(solid(g), tapered(P, front, rrect(3, 46, PW - 3, PD - 3, 5, 6), rrect(4, 48, PW - 4, PD - 5, 4.5, 6), rrect(5.4, 49.4, PW - 5.4, PD - 6.4, 3.2, 6), BH, BH + 10));
  put(solid(g), tapered(P, front, rrect(2, 2, PW - 2, 49, 7, 6), rrect(5, 6, PW - 5, 45, 6, 6), rrect(6.8, 7.8, PW - 6.8, 43.2, 4.4, 6), BH, TH));
  // Lid-release hinge groove across the paper-roll hood top
  mk("path", { d: seg(P(10, 19, TH), P(PW - 10, 19, TH)), class: "nf lo" }, g);

  // Recessed top exit slot, serrated tear lip, and platen roller dot
  mk("path", { d: poly(ringAt(P, rrect(PX0 - 3, SY - 2.2, PX1 + 3, SY + 2.8, 1.6, 4), TH)), class: "lo" }, g);
  const rollerDot = mk("circle", { r: 1.1, class: "dot m" }, g);

  // Tactile feed button (bright at rest) and secondary bezel indicator dot
  const [btnR, btnI] = rings(59, 60, 70, 71, 3.0, 1.0);
  const btn = solid(g);
  btn.sil.classList.add("hi");
  const statusDot = mk("circle", { r: 1.2, class: "dot" }, g);
  place(mk("circle", { r: 1.0, class: "dot off" }, g), P(64.5, 54.5, BH + 10));

  // Blank paper tongue curling forward over the bezel
  const pGrp = mk("g", {}, g);
  const pThick = mk("path", { class: "nf lo" }, pGrp);
  const pSil = mk("path", { class: "sil" }, pGrp);
  const pCrease = mk("path", { class: "nf lo" }, pGrp);
  const pTicks = mk("path", { class: "nf lo" }, pGrp);
  const pTip = mk("path", { class: "nf" }, pGrp);

  const spLen = spring(L_REST, { eps: 0.05 });
  const spArch = spring(0.22, { k: 82, c: 16, eps: 0.002 });
  const spBtn = spring(0, { eps: 0.01 });
  let dLen = NaN, dArch = NaN, dBtn = NaN;

  function drawAll() {
    const l = Math.round(spLen.x * 20) / 20, a = Math.round(spArch.x * 200) / 200, b = Math.round(spBtn.x * 50) / 50;
    if (b !== dBtn) {
      dBtn = b;
      const z1 = BH + 14.2 - b;
      put(btn, prism(P, front, btnR, btnI, BH + 9.5, z1));
      place(statusDot, P(64.5, 65.5, z1));
    }
    if (l !== dLen || a !== dArch) {
      dLen = l; dArch = a;
      const pp = paperPaths(P, l, a);
      pThick.setAttribute("d", pp.thick);
      pSil.setAttribute("d", pp.sil);
      pCrease.setAttribute("d", pp.crease);
      pTicks.setAttribute("d", pp.ticks);
      pTip.setAttribute("d", pp.tipEdge);
      place(rollerDot, P(PX1 + 1.5, SY + Math.sin(l * 0.25) * 1.3, TH));
    }
  }

  const B = register(stage, (dt) => {
    let m = false;
    if (stepS(spLen, dt)) m = true;
    if (stepS(spArch, dt)) m = true;
    if (stepS(spBtn, dt)) m = true;
    drawAll();
    return m;
  });
  bag.add(B.unregister);

  let overU = null;
  function retarget() {
    const active = overU !== null, u = active ? overU : 0;
    spLen.t = L_REST + maxFeed * u;
    spArch.t = active ? 0.22 + 0.58 * u : 0.22;
    spBtn.t = active ? 0.8 + 1.6 * u : 0;
    btn.sil.classList.toggle("hi", !active);
    statusDot.setAttribute("class", active ? "dot off" : "dot");
    pSil.classList.toggle("hi", active);
    pTip.classList.toggle("hi", active);
    read.textContent = active ? `line ${Math.max(1, Math.round(1 + u * (maxFeed / 10)))} · 0` : "rest";
    B.wake();
  }

  function hit([sx, sy]) {
    const [wx, wy] = unproj(C, sx, sy, 14);
    if (wx < -12 || wx > PW + 14 || wy < -6 || wy > Y_HIT1 + 10) return null;
    return clamp((wy - Y_HIT0) / (Y_HIT1 - Y_HIT0), 0, 1);
  }

  bag.add(pointer(stage, {
    move: (p) => { overU = hit(p); retarget(); },
    leave: () => { overU = null; retarget(); },
  }));
  bag.add(() => svg.replaceChildren());
  drawAll();

  return {
    set: (v) => { maxFeed = v; if (overU !== null) retarget(); },
    destroy: bag.dispose,
  };
}

hairline({
  name: "feed",
  means: "A counter receipt printer: scrubbing along the slot drapes blank paper onto the counter with nothing printed.",
  rules: [1, 3, 4, 5, 8, 9],
  range: [22, 42, 60],
  tour: [[208, 188], [156, 214], [112, 236], null],
  mount,
});

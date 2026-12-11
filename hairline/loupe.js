/**
 * Loupe: a round desk magnifying glass hovering over a bare scalloped receipt
 * slip on a counter mat. At rest the handle is bright; gliding the pointer
 * moves the loupe across four empty bands of the slip while the lens rim takes
 * the highlight and reveals nothing underneath. The slider sets the sweep reach.
 */
const {
  Cam, circ, clamp, facing, fit, hull, lerp, open, poly, prism, proj,
  ringAt, rings, rrect, run, seg, spring, stepS, unproj,
  disposer, mk, place, pointer, put, reflect, register, solid,
} = HL;

const MW = 112, MD = 124, MH = 4;
const SX0 = 22, SX1 = 90, SY0 = 14, SY1 = 110;
const RO = 21, RI = 16.2, LH = 5.5, HL_LEN = 36;
const CX0 = 46, CY0 = 46, Z_REST = 20, Z_INSPECT = 13;

/** Builds a bare receipt slip with gently scalloped top and bottom edges. */
function receiptPaths(P) {
  const top = [], bot = [];
  for (let i = 0; i <= 12; i++) {
    const x = lerp(SX0, SX1, i / 12), bump = i % 2 === 1 ? 1.4 : 0;
    top.push(P(x, SY0 - bump, 0.8));
    bot.push(P(x, SY1 + bump, 0.8));
  }
  const sheet = poly([...top, ...bot.reverse()]);
  const shadow = open([P(SX1, SY0, 0), P(SX1, SY1, 0), P(SX0, SY1, 0)]);
  // Four faint empty band margin ticks along the left edge (shows zero entries).
  let bands = "";
  for (let k = 0; k < 4; k++) {
    const y = lerp(SY0 + 14, SY1 - 14, k / 3);
    bands += seg(P(SX0 + 4, y, 0.8), P(SX0 + 9, y, 0.8));
    bands += seg(P(SX1 - 9, y, 0.8), P(SX1 - 4, y, 0.8));
  }
  return { sheet, shadow, bands };
}

/** Shifts a ring's {u, v} samples by (cx, cy). */
const shift = (ring, cx, cy) => ring.map((q) => ({ u: q.u + cx, v: q.v + cy, nu: q.nu, nv: q.nv }));

/** Signed area of screen polygon, so inner hole winds opposite to outer hull. */
function area2(pts) {
  let a = 0;
  for (let i = 0; i < pts.length; i++) {
    const p = pts[i], q = pts[(i + 1) % pts.length];
    a += p[0] * q[1] - q[0] * p[1];
  }
  return a;
}

const OUT_C = circ(RO, 40), IN_C = circ(RI, 36), CR_C = circ(RO - 1.5, 40);
const HD_O = rrect(-3.8, RO - 1.5, 3.8, RO + HL_LEN, 3.4, 5);
const HD_I = rrect(-2.4, RO, 2.4, RO + HL_LEN - 1.4, 2.0, 5);

function loupePose(P, front, cx, cy, z) {
  const ro = shift(OUT_C, cx, cy), ri = shift(IN_C, cx, cy), rc = shift(CR_C, cx, cy);
  const oHull = hull(ringAt(P, ro, z).concat(ringAt(P, ro, z + LH)));
  const iHole = ringAt(P, ri, z + LH);
  if (Math.sign(area2(oHull)) === Math.sign(area2(iHole))) iHole.reverse();
  const bezelSil = poly(oHull) + " " + poly(iHole);
  const bezelCr = open(ringAt(P, run(rc, front), z + LH));
  const innerRim = poly(ringAt(P, ri, z));
  // Subtle diagonal glass glint lines inside the open lens.
  const glint = seg(P(cx - 7, cy - 5, z + LH - 1), P(cx - 2, cy - 10, z + LH - 1)) +
    seg(P(cx - 4, cy - 1, z + LH - 1), P(cx + 3, cy - 8, z + LH - 1));
  // Dashed inspection ring projected straight down onto the bare receipt paper.
  const scanRing = poly(ringAt(P, shift(IN_C, cx, cy), 0.9));
  const drop = seg(P(cx - RI, cy, z), P(cx - RI, cy, 0.9)) + seg(P(cx + RI, cy, z), P(cx + RI, cy, 0.9));

  // Tapered rounded handle extending diagonally down-right (+x) without foreshortening.
  const ca = Math.cos(-0.08), sa = Math.sin(-0.08);
  const hp = (u, v, w) => P(cx + v * ca - u * sa, cy + v * sa + u * ca, z + 1.0 + w);
  const hTop = HD_O.map((q) => hp(q.u, q.v, 4.2));
  const hBot = HD_O.map((q) => hp(q.u, q.v, 0));
  const hCr = HD_I.map((q) => hp(q.u, q.v, 4.2));
  const pommel = hp(0, RO + HL_LEN - 5, 4.2);

  return {
    scanRing, drop,
    handleSil: poly(hull(hTop.concat(hBot))),
    handleCr: poly(hCr),
    pommel,
    bezelSil, bezelCr, innerRim, glint,
  };
}

function mount({ stage, svg, read }, value) {
  const bag = disposer();
  let reach = value;

  const C = Cam(45, 0.5, 1.68);
  fit(C, [
    [0, 0, -MH], [MW, MD, -MH], [MW + 22, MD + 6, 0], [0, MD, 0],
    [0, 0, Z_REST + LH + 6], [MW, 0, Z_REST + LH],
  ], 198, 166);
  const P = proj(C), front = facing(C);

  const g = mk("g", {}, svg);
  const [mr, mi] = rings(0, 0, MW, MD, 9, 2.0);
  reflect(svg, g, P, front, mr, -MH, 14);
  put(solid(g), prism(P, front, mr, mi, -MH, 0));

  // Bare scalloped receipt slip lying on the desk mat
  const rp = receiptPaths(P);
  mk("path", { d: rp.shadow, class: "nf lo" }, g);
  mk("path", { d: rp.sheet, class: "sil" }, g);
  mk("path", { d: rp.bands, class: "nf lo" }, g);

  // Dashed guide ring painted on the paper BEFORE the loupe (rule 06)
  const scanRing = mk("path", { class: "dash" }, g);
  const drop = mk("path", { class: "dash" }, g);

  // Magnifying glass: bezel ring (with transparent glass centre) + handle
  const lGrp = mk("g", {}, g);
  const innerRim = mk("path", { class: "nf lo" }, lGrp);
  const bezelSil = mk("path", { class: "sil" }, lGrp);
  const bezelCr = mk("path", { class: "nf lo" }, lGrp);
  const glint = mk("path", { class: "nf lo" }, lGrp);
  const handleSil = mk("path", { class: "sil hi" }, lGrp);
  const handleCr = mk("path", { class: "nf lo" }, lGrp);
  const pommel = mk("circle", { r: 1.2, class: "dot" }, lGrp);

  const spX = spring(CX0, { eps: 0.04 }), spY = spring(CY0, { eps: 0.04 }), spZ = spring(Z_REST, { eps: 0.04 });
  let dX = NaN, dY = NaN, dZ = NaN;

  function drawAll() {
    const x = Math.round(spX.x * 20) / 20, y = Math.round(spY.x * 20) / 20, z = Math.round(spZ.x * 20) / 20;
    if (x === dX && y === dY && z === dZ) return;
    dX = x; dY = y; dZ = z;
    const lp = loupePose(P, front, x, y, z);
    scanRing.setAttribute("d", lp.scanRing);
    drop.setAttribute("d", lp.drop);
    innerRim.setAttribute("d", lp.innerRim);
    bezelSil.setAttribute("d", lp.bezelSil);
    bezelCr.setAttribute("d", lp.bezelCr);
    glint.setAttribute("d", lp.glint);
    handleSil.setAttribute("d", lp.handleSil);
    handleCr.setAttribute("d", lp.handleCr);
    place(pommel, lp.pommel);
  }

  const B = register(stage, (dt) => {
    let m = false;
    if (stepS(spX, dt)) m = true;
    if (stepS(spY, dt)) m = true;
    if (stepS(spZ, dt)) m = true;
    drawAll();
    return m;
  });
  bag.add(B.unregister);

  let over = null;
  function retarget() {
    const active = over !== null;
    if (active) {
      const mx = (SX0 + SX1) / 2, my = (SY0 + SY1) / 2;
      const dx = over[0] - mx, dy = over[1] - my, d = Math.hypot(dx, dy) || 1;
      const sc = Math.min(1, reach / d);
      spX.t = clamp(mx + dx * sc, SX0 + 12, SX1 - 12);
      spY.t = clamp(my + dy * sc, SY0 + 14, SY1 - 14);
      spZ.t = Z_INSPECT;
      const band = clamp(1 + Math.floor(((spY.t - SY0) / (SY1 - SY0)) * 4), 1, 4);
      read.textContent = `band ${band} · 0`;
    } else {
      spX.t = CX0; spY.t = CY0; spZ.t = Z_REST;
      read.textContent = "rest";
    }
    handleSil.classList.toggle("hi", !active);
    pommel.setAttribute("class", active ? "dot off" : "dot");
    bezelSil.classList.toggle("hi", active);
    B.wake();
  }

  bag.add(pointer(stage, {
    move: (p) => {
      const [wx, wy] = unproj(C, p[0], p[1], 0);
      over = wx >= -4 && wx <= MW + 4 && wy >= -4 && wy <= MD + 4 ? [wx, wy] : null;
      retarget();
    },
    leave: () => { over = null; retarget(); },
  }));
  bag.add(() => svg.replaceChildren());
  drawAll();

  return {
    set: (v) => { reach = v; if (over) retarget(); },
    destroy: bag.dispose,
  };
}

hairline({
  name: "loupe",
  means: "A magnifying glass hovering over a bare receipt slip: moving it inspects four empty bands and finds nothing.",
  rules: [1, 3, 4, 5, 6, 8, 9],
  range: [20, 36, 48],
  tour: [[212, 146], [188, 192], [182, 212], null],
  mount,
});

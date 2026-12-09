/**
 * Pegs: a desk bill-calendar pegboard with four weekly rails, each drilled with
 * three bare peg sockets, and a turned marker pin sliding in a side track. At
 * rest the marker pin is bright beside week 2; picking a week slides the pin
 * along its track and lifts that rail, staggered outward, to show every socket
 * empty.
 */
const {
  Cam, circ, clamp, facing, fit, open, poly, prism, proj, ringAt,
  rings, rrect, run, tdone, tset, tval, tween, unproj,
  disposer, mk, place, pointer, put, reflect, register, solid,
} = HL;

const N = 4, BW = 124, BD = 110, BH = 6;
const RX0 = 10, RX1 = 94, RW = 14, STEP = 24, Y0 = 12;
const REST_H = [8, 13, 9, 7], REST_MARK = 1, STAG = 48;
const PIN_X = 111;

const SOCK = circ(3.8, 20);
const SOCK_X = [24, 52, 80];
const PIN_BASE = circ(3.2, 18), PIN_HEAD = circ(6.0, 24), PIN_CR = circ(4.6, 24);
const shift = (ring, cx, cy) => ring.map((q) => ({ u: q.u + cx, v: q.v + cy, nu: q.nu, nv: q.nv }));

function pinPose(P, front, y, z) {
  const stem = prism(P, front, shift(PIN_BASE, PIN_X, y), shift(circ(2.1, 18), PIN_X, y), z, z + 16);
  const head = prism(P, front, shift(PIN_HEAD, PIN_X, y), shift(PIN_CR, PIN_X, y), z + 14, z + 20);
  return { stem, head, dot: P(PIN_X, y, z + 20) };
}

function mount({ stage, svg, read }, value) {
  const bag = disposer();
  let liftMax = value;

  const C = Cam(45, 0.5, 1.66);
  fit(C, [
    [0, 0, -BH], [BW, BD, -BH], [BW, 0, 0], [0, BD, 0],
    [0, 0, 38], [PIN_X + 7, BD, 30],
  ], 200, 166);
  const P = proj(C), front = facing(C);

  const g = mk("g", {}, svg);
  const [br, bi] = rings(0, 0, BW, BD, 9, 2.0);
  reflect(svg, g, P, front, br, -BH, 14);
  put(solid(g), prism(P, front, br, bi, -BH, 0));

  // Side guide track groove for the sliding marker pin
  mk("path", { d: poly(ringAt(P, rrect(PIN_X - 4.4, Y0, PIN_X + 4.4, Y0 + (N - 1) * STEP + RW, 3.8, 5), 0)), class: "nf lo" }, g);
  for (let i = 0; i < N; i++) {
    place(mk("circle", { r: 1.0, class: "dot off" }, g), P(PIN_X, Y0 + i * STEP + RW / 2, 0));
  }

  // Four weekly rails, back to front along +y
  const rails = [];
  for (let i = 0; i < N; i++) {
    const ry0 = Y0 + i * STEP, ry1 = ry0 + RW, cy = ry0 + RW / 2;
    const [rr, ri] = rings(RX0, ry0, RX1, ry1, 3.4, 1.1);
    const el = solid(g);
    const sockets = SOCK_X.map(() => mk("path", { class: "nf" }, el.g));
    const depths = SOCK_X.map(() => mk("path", { class: "nf lo" }, el.g));
    rails.push({ i, cy, rr, ri, el, sockets, depths, h: tween(REST_H[i]), drawn: NaN });
  }

  // Turned brass marker pin seated in the right-hand track (+x > rails, painted last)
  const pGrp = mk("g", {}, g);
  const pinStem = solid(pGrp), pinHead = solid(pGrp);
  pinStem.sil.classList.add("hi");
  pinHead.sil.classList.add("hi");
  const pinDot = mk("circle", { r: 1.15, class: "dot" }, pGrp);

  const pinY = tween(rails[REST_MARK].cy), pinZ = tween(0.5);
  let dPinY = NaN, dPinZ = NaN;

  function drawRail(rl, h) {
    const q = Math.round(h * 40) / 40;
    if (q === rl.drawn) return;
    rl.drawn = q;
    put(rl.el, prism(P, front, rl.rr, rl.ri, 0, q));
    SOCK_X.forEach((sx, k) => {
      const sr = shift(SOCK, sx, rl.cy);
      rl.sockets[k].setAttribute("d", poly(ringAt(P, sr, q)));
      rl.depths[k].setAttribute("d", open(ringAt(P, run(sr, (s) => !front(s)), Math.max(1, q - 2.6))));
    });
  }

  function drawPin(y, z) {
    const qy = Math.round(y * 40) / 40, qz = Math.round(z * 40) / 40;
    if (qy === dPinY && qz === dPinZ) return;
    dPinY = qy; dPinZ = qz;
    const pp = pinPose(P, front, qy, qz);
    put(pinStem, pp.stem);
    put(pinHead, pp.head);
    place(pinDot, pp.dot);
  }

  const B = register(stage, (_dt, now) => {
    let m = false;
    for (const rl of rails) {
      drawRail(rl, tval(rl.h, now));
      if (!tdone(rl.h, now)) m = true;
    }
    drawPin(tval(pinY, now), tval(pinZ, now));
    if (!tdone(pinY, now) || !tdone(pinZ, now)) m = true;
    return m;
  });
  bag.add(B.unregister);

  function hit([sx, sy]) {
    const [wx, wy] = unproj(C, sx, sy, 8);
    if (wx < -4 || wx > BW + 4 || wy < -4 || wy > BD + 4) return -1;
    return clamp(Math.floor((wy - Y0 + (STEP - RW) / 2) / STEP), 0, N - 1);
  }

  let act = -1;
  function retarget(a, immediate) {
    const now = performance.now(), from = a >= 0 ? a : act >= 0 ? act : REST_MARK;
    act = a;
    const active = a >= 0;
    rails.forEach((rl, i) => {
      const dist = active ? Math.abs(i - a) : 0;
      const target = !active ? REST_H[i] : dist === 0 ? 10 + liftMax : dist === 1 ? 10 + liftMax * 0.36 : 7;
      const delay = immediate ? 0 : Math.abs(i - from) * STAG;
      tset(rl.h, target, now, delay);
      rl.el.sil.classList.toggle("hi", i === a);
    });
    tset(pinY, rails[active ? a : REST_MARK].cy, now, 0);
    tset(pinZ, active ? 2.5 : 0.5, now, 0);
    pinStem.sil.classList.toggle("hi", !active);
    pinHead.sil.classList.toggle("hi", !active);
    pinDot.setAttribute("class", active ? "dot off" : "dot");
    read.textContent = active ? `week ${a + 1} · 0` : "rest";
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
  name: "pegs",
  means: "Four empty weekly bill rails on a pegboard: picking a week slides the marker pin and lifts the bare sockets.",
  rules: [1, 2, 4, 5, 8, 9],
  range: [8, 16, 24],
  tour: [[231, 150], [174, 179], [146, 193], null],
  mount,
});

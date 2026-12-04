import * as T from "three";
import { buildCrops } from "./farm/crops";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";

export interface SceneField {
  key: number;
  name: string;
  crop: string;
  fallow: boolean;
  warning: boolean;
  review?: boolean;
  virtual?: boolean;
  badge?: string;
  accent?: string;
  environment?: boolean;
  task?: string;
  position?: { x: number; z: number };
}
export interface FarmWorld {
  fields(fields: SceneField[]): void;
  select(key: number, focus?: boolean): void;
  lighting(value: "day" | "sunset"): void;
  overview(): void;
  intro(): void;
  ambient(value: boolean): void;
  overhead(): void;
  zoom(factor: number): void;
  preview(crop: string, key?: number): void;
  active(value: boolean): void;
  motion(value: boolean): void;
  explore(value: boolean): void;
  dispose(): void;
}

// All scenery is generated locally. Real field records supply names/status, not geographic boundaries.
export function createFarmWorld(
  host: HTMLElement,
  choose: (key: number) => void,
  failed: () => void,
  hover: (key: number | null) => void = () => {},
): FarmWorld {
  const renderer = new T.WebGLRenderer({
    antialias: true,
    alpha: true,
    powerPreference: "low-power",
  });
  const compact = host.clientWidth < 700;
  renderer.setPixelRatio(Math.min(devicePixelRatio, compact ? 1.25 : 1.6));
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = T.PCFSoftShadowMap;
  renderer.outputColorSpace = T.SRGBColorSpace;
  renderer.toneMapping = T.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.08;
  host.appendChild(renderer.domElement);
  renderer.domElement.setAttribute(
    "aria-label",
    "交互三维农场：拖动旋转，Ctrl 加滚轮缩放；进入漫游可使用滚轮与双指操作",
  );
  const scene = new T.Scene();
  scene.fog = new T.Fog("#ddeef5", 65, 115);
  const camera = new T.PerspectiveCamera(39, 1, 0.1, 180);
  const controls = new OrbitControls(camera, renderer.domElement);
  let exploring = false;
  // Horizontal touch drags orbit; pan-y lets the browser keep vertical page scrolling.
  controls.touches.ONE = T.TOUCH.ROTATE;
  controls.touches.TWO = T.TOUCH.DOLLY_ROTATE;
  renderer.domElement.style.touchAction = "pan-y";
  function wheel(event: WheelEvent) {
    if (exploring) return;
    event.stopImmediatePropagation();
    if (!event.ctrlKey) return;
    event.preventDefault();
    flight = undefined;
    camera.position
      .sub(controls.target)
      .multiplyScalar(
        Math.exp(Math.max(-300, Math.min(300, event.deltaY)) * 0.002),
      )
      .clampLength(controls.minDistance, controls.maxDistance)
      .add(controls.target);
    controls.update();
  }
  renderer.domElement.addEventListener("wheel", wheel, {
    capture: true,
    passive: false,
  });
  controls.enableDamping = true;
  controls.dampingFactor = 0.14;
  controls.minDistance = 12;
  controls.maxDistance = 73;
  controls.minPolarAngle = 0.12;
  controls.maxPolarAngle = Math.PI / 2.15;
  controls.screenSpacePanning = false;
  controls.rotateSpeed = 1.05;
  controls.zoomSpeed = 0.8;
  controls.panSpeed = 1;
  controls.mouseButtons.LEFT = T.MOUSE.ROTATE;
  controls.mouseButtons.RIGHT = T.MOUSE.PAN;
  const ambient = new T.HemisphereLight("#e5f5ff", "#8e8468", 2.1);
  scene.add(ambient);
  const sun = new T.DirectionalLight("#fff1cd", 3.0);
  sun.position.set(-16, 30, 14);
  sun.castShadow = true;
  sun.shadow.mapSize.set(compact ? 768 : 1536, compact ? 768 : 1536);
  Object.assign(sun.shadow.camera, {
    left: -24,
    right: 24,
    top: 22,
    bottom: -22,
    far: 90,
  });
  sun.shadow.normalBias = 0.05;
  sun.shadow.bias = -0.0002;
  sun.shadow.radius = 4;
  scene.add(sun);
  const fill = new T.DirectionalLight("#dae9ff", 0.65);
  fill.position.set(16, 12, -16);
  scene.add(fill);
  const materials = new Map<string, T.MeshStandardMaterial>();
  const geometries = new Set<T.BufferGeometry>();
  const textures = new Set<T.Texture>();
  const geo = <G extends T.BufferGeometry>(g: G) => {
    geometries.add(g);
    return g;
  };
  const cube = geo(new T.BoxGeometry(1, 1, 1));
  const sphere = geo(new T.IcosahedronGeometry(1, 1));
  const cone = geo(new T.ConeGeometry(1, 1, 7));
  const cylinder = geo(new T.CylinderGeometry(1, 1, 1, 7));
  function material(color: string) {
    if (!materials.has(color))
      materials.set(
        color,
        new T.MeshStandardMaterial({
          color,
          roughness: 0.88,
          flatShading: true,
        }),
      );
    return materials.get(color)!;
  }
  function mesh(
    parent: T.Object3D,
    shape: T.BufferGeometry,
    color: string,
    x: number,
    y: number,
    z: number,
    sx: number,
    sy: number,
    sz: number,
  ) {
    const m = new T.Mesh(shape, material(color));
    m.position.set(x, y, z);
    m.scale.set(sx, sy, sz);
    m.castShadow = true;
    m.receiveShadow = true;
    parent.add(m);
    return m;
  }
  const terrain = new T.Group();
  scene.add(terrain);
  mesh(terrain, cube, "#a38b63", 0, -0.72, 0, 34, 1.4, 25);
  mesh(terrain, cube, "#96aa78", 0, 0.03, 0, 34.3, 0.28, 25.3);
  mesh(terrain, cube, "#c6a779", 0, 0.24, 0, 30, 0.15, 1.25);
  mesh(terrain, cube, "#d8bf91", -6.2, 0.26, -1, 0.8, 0.2, 20);
  mesh(terrain, cube, "#d8bf91", 2.1, 0.26, -1, 0.8, 0.2, 20);
  // A working-scale farm is framed by a blue canal, trees, fence and a tool shed.
  mesh(terrain, cube, "#c7c6a0", 14.5, 0.14, 0, 2.4, 0.2, 24);
  // Keep extra planting at the perimeter so field labels and clicks stay clear.
  for (let n = 0; n < 26; n++) {
    const grass = mesh(
      terrain,
      cone,
      n % 2 ? "#8d9c63" : "#788e55",
      -15.7 + (n % 2) * 0.4,
      0.32,
      -11 + n * 0.85,
      0.12,
      0.24 + (n % 3) * 0.06,
      0.1,
    );
    grass.rotation.z = Math.sin(n * 3.1) * 0.2;
  }
  const water = mesh(terrain, cube, "#69b9c5", 14.5, 0.27, 0, 1.85, 0.12, 24);
  water.material = new T.MeshStandardMaterial({
    color: "#69b9c5",
    roughness: 0.34,
    metalness: 0.12,
  });
  const ripples: T.Mesh[] = [];
  for (let i = 0; i < 16; i++)
    ripples.push(
      mesh(
        terrain,
        cube,
        "#bee6df",
        14.5 + ((i % 3) - 1) * 0.38,
        0.345,
        i * 1.45 - 11,
        0.5,
        0.015,
        0.045,
      ),
    );
  mesh(terrain, cube, "#be9971", 14.5, 0.45, 0, 3.2, 0.22, 1.7);
  for (let i = 0; i < 3; i++)
    mesh(terrain, cube, "#dfc5a0", 14.5, 0.6, (i - 1) * 0.48, 3.2, 0.12, 0.3);
  function tree(x: number, z: number, size: number) {
    mesh(terrain, cylinder, "#92724e", x, 0.9, z, 0.16, 1.6, 0.16);
    mesh(
      terrain,
      sphere,
      "#477a43",
      x,
      2.2 * size,
      z,
      1.05 * size,
      1.35 * size,
      size,
    );
    mesh(
      terrain,
      sphere,
      "#6c9b52",
      x - 0.35,
      2.5 * size,
      z + 0.15,
      0.7 * size,
      0.8 * size,
      0.75 * size,
    );
  }
  for (let i = 0; i < 9; i++) tree(-15 + i * 3.1, -10.9, 0.8 + (i % 3) * 0.12);
  tree(-15, 6.5, 1);
  tree(-15, 10, 0.85);
  for (let i = 0; i < 18; i++) {
    mesh(terrain, cube, "#f3dfb4", -15.6 + i * 1.6, 0.8, 12, 0.12, 1.2, 0.13);
  }
  mesh(terrain, cube, "#e6ce9e", -2, 1, 12, 28, 0.1, 0.12);
  mesh(terrain, cube, "#e6ce9e", -2, 0.55, 12, 28, 0.1, 0.12);
  mesh(terrain, cube, "#f1d8ab", 9.7, 1.25, -9, 3.4, 2.2, 2.8);
  const roof = mesh(terrain, cone, "#c37355", 9.7, 2.95, -9, 2.8, 1.3, 2.4);
  roof.rotation.y = Math.PI / 4;
  mesh(terrain, cube, "#406752", 9.7, 1.05, -7.58, 0.85, 1.8, 0.08);
  mesh(terrain, cube, "#9ccbd0", 8.6, 1.5, -7.57, 0.6, 0.65, 0.09);
  // Storage and boundary planting leave the paths and field entrances clear.
  mesh(terrain, cylinder, "#8ba9a5", 12.3, 0.95, -9, 0.65, 1.6, 0.65);
  mesh(terrain, cylinder, "#cee1d6", 12.3, 1.78, -9, 0.7, 0.12, 0.7);
  for (let i = 0; i < 12; i++) {
    const x = -14.6 + i * 2.15;
    mesh(
      terrain,
      sphere,
      i % 2 ? "#789858" : "#648849",
      x,
      0.46,
      11.5,
      0.3,
      0.28,
      0.24,
    );
    mesh(terrain, sphere, "#b6b39b", x + 0.4, 0.29, 11.55, 0.16, 0.1, 0.12);
  }
  for (let i = 0; i < 3; i++)
    mesh(
      terrain,
      cylinder,
      "#dfbd64",
      11.8,
      0.65,
      7 + i,
      0.65,
      0.9,
      0.65,
    ).rotation.z = Math.PI / 2;
  const clouds: T.Group[] = [];
  for (let i = 0; i < 3; i++) {
    const c = new T.Group();
    c.position.set(i * 12 - 15, 7 + i * 1.3, -14 - i * 2);
    for (let j = 0; j < 4; j++) {
      const m = mesh(
        c,
        sphere,
        "#ffffff",
        j * 0.95,
        Math.sin(j) * 0.25,
        0,
        1.15,
        0.65,
        0.8,
      );
      m.castShadow = false;
    }
    scene.add(c);
    clouds.push(c);
  }
  const plotsGroup = new T.Group();
  scene.add(plotsGroup);
  const cropGroups: T.Group[] = [],
    signGroups: T.Group[] = [];
  const pickables: T.Object3D[] = [];
  const centers = new Map<number, T.Vector3>();
  const fieldGroups = new Map<number, T.Group>();
  let fields: SceneField[] = [],
    previewCrop = "",
    previewKey = -1,
    selected = -1;
  function fieldFrame(color: string, width: number) {
    const frame = new T.Group();
    for (const z of [-3.2, 3.2])
      mesh(frame, cube, color, 0, 0.62, z, 7.6, 0.065, width);
    for (const x of [-3.75, 3.75])
      mesh(frame, cube, color, x, 0.62, 0, width, 0.065, 6.4);
    scene.add(frame);
    frame.visible = false;
    return frame;
  }
  const outline = fieldFrame("#ffe4a1", 0.09);
  const hoverFrame = fieldFrame("#c4f5eb", 0.055);
  let hovered: number | null = null;
  function setHover(key: number | null) {
    if (hovered === key) return;
    hovered = key;
    const center = key == null ? undefined : centers.get(key);
    hoverFrame.visible = !!center;
    if (center) hoverFrame.position.copy(center);
    renderer.domElement.style.cursor = center ? "pointer" : "grab";
    hover(key);
  }
  function sign(parent: T.Group, field: SceneField) {
    const canvas = document.createElement("canvas");
    canvas.width = 512;
    canvas.height = 176;
    const ctx = canvas.getContext("2d")!;
    ctx.fillStyle = field.environment
      ? "#e3f5fc"
      : field.virtual
        ? "#e6f2ed"
        : "#fff9e9";
    ctx.fillRect(0, 0, 512, 176);
    ctx.fillStyle = "#244b3c";
    ctx.font = 'bold 40px "Microsoft YaHei", sans-serif';
    ctx.textAlign = "center";
    const short =
      field.name.length > 11 ? field.name.slice(0, 10) + "…" : field.name;
    ctx.fillText(short, 256, 65);
    ctx.font = '30px "Microsoft YaHei", sans-serif';
    ctx.fillStyle = field.warning ? "#b35436" : "#668675";
    ctx.fillText(
      field.task && !field.badge
        ? `任务 · ${field.task}`
        : field.badge
          ? field.badge
          : field.key === previewKey && previewCrop
            ? `规划预览 · ${previewCrop}`
            : field.virtual
              ? "示意预留地 · 待规划"
              : `${field.fallow ? "休耕地" : field.crop || "作物未登记"}${field.warning ? " · 待关注" : ""}`,
      256,
      122,
      480,
    );
    const texture = new T.CanvasTexture(canvas);
    texture.colorSpace = T.SRGBColorSpace;
    textures.add(texture);
    mesh(parent, cube, "#a88a5e", 0, 1.03, 2.55, 0.1, 1.6, 0.1);
    const board = new T.Group();
    board.position.set(0, field.environment ? 3.15 : 2.05, 2.55);
    parent.add(board);
    signGroups.push(board);
    mesh(board, cube, "#b99c70", 0, 0, 0, 3.2, 1.1, 0.14);
    const surface = new T.Mesh(
      geo(new T.PlaneGeometry(3.05, 1.02)),
      new T.MeshBasicMaterial({
        map: texture,
        side: T.DoubleSide,
        toneMapped: false,
      }),
    );
    surface.position.z = 0.08;
    surface.userData.key = field.key;
    board.add(surface);
    pickables.push(surface);
    if (field.environment) {
      // A map marker for the environment layer, not a physical sensor installation.
      mesh(parent, cylinder, "#4baccb", 0, 1.65, 2.55, 0.045, 2.5, 0.045);
      mesh(parent, sphere, "#7cdbef", -2.9, 1.7, -2.5, 0.32, 0.32, 0.32);
      mesh(parent, cylinder, "#4baccb", -2.9, 1.05, -2.5, 0.04, 1.2, 0.04);
    }
  }
  function clearPlots() {
    plotsGroup.traverse((o) => {
      if (o instanceof T.InstancedMesh) o.dispose();
      if (o instanceof T.Mesh && o.material instanceof T.MeshBasicMaterial) {
        o.material.map?.dispose();
        if (o.material.map) textures.delete(o.material.map);
        o.material.dispose();
        geometries.delete(o.geometry);
        o.geometry.dispose();
      }
    });
    plotsGroup.clear();
    cropGroups.length = 0;
    signGroups.length = 0;
    pickables.length = 0;
    centers.clear();
    fieldGroups.clear();
  }
  function populate() {
    setHover(null);
    clearPlots();
    fields.forEach((f, i) => {
      const plantedIndex = fields
        .slice(0, i)
        .filter((field) => !field.fallow).length;
      const x =
          f.position?.x ?? (f.fallow ? 0 : (plantedIndex % 3) * 8.3 - 8.3),
        z =
          f.position?.z ??
          (f.fallow ? 4.1 : Math.floor(plantedIndex / 3) * 8.3 - 4.7);
      const group = new T.Group();
      group.position.set(x, 0, z);
      fieldGroups.set(f.key, group);
      plotsGroup.add(group);
      centers.set(f.key, group.position.clone());
      const soil = mesh(
        group,
        cube,
        f.virtual ? "#baa078" : "#a38359",
        0,
        0.31,
        0,
        7.25,
        0.35,
        6.3,
      );
      soil.userData.key = f.key;
      pickables.push(soil);
      const grains = new T.InstancedMesh(sphere, material("#baa17c"), 96);
      const grain = new T.Object3D();
      for (let n = 0; n < 96; n++) {
        grain.position.set(
          Math.sin(n * 13.37) * 3.42,
          0.493,
          Math.cos(n * 7.19) * 2.94,
        );
        grain.scale.set(0.025 + (n % 3) * 0.008, 0.008, 0.018);
        grain.updateMatrix();
        grains.setMatrixAt(n, grain.matrix);
        grains.setColorAt(
          n,
          new T.Color(
            n % 3 === 0 ? "#d9c7a2" : n % 3 === 1 ? "#ad9069" : "#baa17c",
          ),
        );
      }
      grains.receiveShadow = true;
      group.add(grains);
      for (let r = 0; r < 6; r++) {
        const ridge = mesh(
          group,
          cylinder,
          f.virtual ? "#cbb086" : r % 2 ? "#b89a6c" : "#b08e5e",
          0,
          0.45,
          (r - 2.5) * 0.88,
          0.18,
          7,
          0.18,
        );
        ridge.rotation.z = Math.PI / 2;
      }
      // Drip lines sit between raised beds; they remain visible on unplanted plots.
      for (let r = 0; r < 5; r++)
        mesh(
          group,
          cylinder,
          "#5d6656",
          0,
          0.55,
          (r - 2) * 0.88,
          0.025,
          6.8,
          0.025,
        ).rotation.z = Math.PI / 2;
      for (const zedge of [-3.2, 3.2])
        mesh(group, cube, "#d5be8a", 0, 0.4, zedge, 7.65, 0.3, 0.2);
      for (const xedge of [-3.72, 3.72])
        mesh(group, cube, "#b7b779", xedge, 0.4, 0, 0.2, 0.3, 6.6);
      if (f.accent) {
        for (const zedge of [-3.2, 3.2])
          mesh(group, cube, f.accent, 0, 0.59, zedge, 7.65, 0.12, 0.15);
        for (const xedge of [-3.72, 3.72])
          mesh(group, cube, f.accent, xedge, 0.59, 0, 0.15, 0.12, 6.6);
      }
      if (f.task) {
        mesh(group, cylinder, "#8278a6", -2.9, 1.0, -2.5, 0.035, 1, 0.035);
        mesh(group, sphere, "#a79aca", -2.9, 1.6, -2.5, 0.22, 0.22, 0.22);
      }
      const previewing =
        f.key === previewKey && !!previewCrop && (f.virtual || f.fallow);
      if (previewing || (!f.virtual && !f.fallow && f.crop))
        buildCrops(
          group,
          previewing ? previewCrop : f.crop,
          { mesh, cylinder, sphere, cone },
          cropGroups,
        );
      sign(group, f);
      if (f.warning)
        mesh(group, sphere, "#dd7657", 2.9, 1.15, -2.5, 0.24, 0.24, 0.24);
      if (f.review)
        mesh(group, sphere, "#c29b43", 2.9, 1.15, 2.5, 0.22, 0.22, 0.22);
    });
    const center = centers.get(selected);
    outline.visible = !!center;
    if (center) outline.position.copy(center);
  }
  let flight: { position: T.Vector3; target: T.Vector3 } | undefined;
  const defaultPosition = () =>
    new T.Vector3(10, 32, 40).multiplyScalar(host.clientWidth < 600 ? 1.45 : 1);
  camera.position.copy(defaultPosition());
  controls.target.set(0, 0, 0);
  controls.update();
  let tourUntil = 0;
  function fly(position: T.Vector3, target: T.Vector3) {
    controls.autoRotate = false;
    tourUntil = 0;
    flight = { position, target };
  }
  const raycaster = new T.Raycaster(),
    mouse = new T.Vector2();
  let down = new T.Vector2(),
    moved = false;
  const pointers = new Set<number>();
  function pointerDown(e: PointerEvent) {
    controls.autoRotate = false;
    tourUntil = 0;
    pointers.add(e.pointerId);
    down.set(e.clientX, e.clientY);
    moved = pointers.size > 1;
    flight = undefined;
    setHover(null);
  }
  let pointerInside = false,
    hoverDirty = false;
  function updatePointer(e: PointerEvent) {
    const rect = renderer.domElement.getBoundingClientRect();
    mouse.set(
      ((e.clientX - rect.left) / rect.width) * 2 - 1,
      -((e.clientY - rect.top) / rect.height) * 2 + 1,
    );
  }
  function pointerMove(e: PointerEvent) {
    if (e.buttons && down.distanceTo(new T.Vector2(e.clientX, e.clientY)) > 6)
      moved = true;
    pointerInside = e.pointerType !== "touch" && !e.buttons;
    updatePointer(e);
    hoverDirty = true;
    if (!pointerInside) setHover(null);
  }
  function pointerLeave() {
    pointerInside = false;
    setHover(null);
  }
  function pointerUp(e: PointerEvent) {
    const multiple = pointers.size > 1;
    pointers.delete(e.pointerId);
    if (multiple) moved = true;
    if (moved || e.button !== 0) return;
    const rect = renderer.domElement.getBoundingClientRect();
    mouse.set(
      ((e.clientX - rect.left) / rect.width) * 2 - 1,
      (-(e.clientY - rect.top) / rect.height) * 2 + 1,
    );
    raycaster.setFromCamera(mouse, camera);
    const hit = raycaster.intersectObjects(pickables, false)[0];
    if (hit) choose(hit.object.userData.key);
  }
  function pointerCancel(e: PointerEvent) {
    pointers.delete(e.pointerId);
    moved = true;
    setHover(null);
  }
  function lost(e: Event) {
    e.preventDefault();
    running = false;
    cancelAnimationFrame(frame);
    failed();
  }
  renderer.domElement.addEventListener("pointerdown", pointerDown);
  renderer.domElement.addEventListener("pointermove", pointerMove);
  renderer.domElement.addEventListener("pointerup", pointerUp);
  renderer.domElement.addEventListener("pointercancel", pointerCancel);
  renderer.domElement.addEventListener("pointerleave", pointerLeave);
  renderer.domElement.addEventListener("webglcontextlost", lost);
  controls.addEventListener("start", () => {
    flight = undefined;
  });
  const resize = new ResizeObserver(() => {
    if (!host.clientWidth || !host.clientHeight) return;
    camera.aspect = host.clientWidth / host.clientHeight;
    camera.fov = host.clientWidth < 600 ? 48 : 39;
    camera.updateProjectionMatrix();
    renderer.setSize(host.clientWidth, host.clientHeight);
  });
  resize.observe(host);
  let frame = 0,
    running = true,
    disposed = false,
    moving = !matchMedia("(prefers-reduced-motion: reduce)").matches,
    visible = true;
  let previous = 0,
    elapsed = 0;
  const panMin = new T.Vector3(-17, 0, -13);
  const panMax = new T.Vector3(17, 0, 13);
  const panCorrection = new T.Vector3();
  function render(now: number) {
    if (disposed || !running || !visible || document.hidden) {
      frame = 0;
      return;
    }
    frame = requestAnimationFrame(render);
    if (now - previous < 30) return;
    const dt = Math.min((now - previous) / 1000, 0.06);
    previous = now;
    if (moving) elapsed += dt;
    fieldGroups.forEach((group, key) => {
      const target = key === selected ? 0.16 : 0;
      group.position.y = T.MathUtils.lerp(
        group.position.y,
        target,
        moving ? 1 - Math.exp(-dt * 10) : 1,
      );
    });
    outline.position.y = fieldGroups.get(selected)?.position.y || 0;
    if (hovered != null)
      hoverFrame.position.y = fieldGroups.get(hovered)?.position.y || 0;
    if (tourUntil && now >= tourUntil) {
      controls.autoRotate = false;
      tourUntil = 0;
    }
    if (flight) {
      camera.position.lerp(flight.position, moving ? 0.12 : 1);
      controls.target.lerp(flight.target, moving ? 0.12 : 1);
      if (camera.position.distanceTo(flight.position) < 0.03)
        flight = undefined;
    }
    cropGroups.forEach((g, i) => {
      g.rotation.z = moving ? Math.sin(elapsed * 1.3 + i) * 0.012 : 0;
    });
    if (moving) {
      ripples.forEach((r, i) => {
        r.position.z = ((elapsed * 0.45 + i * 1.45) % 23) - 11.5;
        r.position.y = 0.35 + Math.sin(elapsed * 1.4 + i * 0.7) * 0.012;
        r.scale.x = 0.42 + Math.sin(elapsed * 0.8 + i) * 0.1;
      });
      clouds.forEach((c, i) => {
        c.position.x = ((elapsed * 0.13 + i * 12) % 42) - 21;
      });
    }
    signGroups.forEach((g) => {
      g.rotation.y = Math.atan2(
        camera.position.x - g.parent!.position.x,
        camera.position.z - (g.parent!.position.z + 2.55),
      );
    });
    controls.update();
    // Stop the camera and target together at the farm edge, without tilting the view.
    panCorrection.copy(controls.target);
    controls.target.clamp(panMin, panMax);
    panCorrection.sub(controls.target);
    camera.position.sub(panCorrection);
    if (pointerInside && (hoverDirty || flight)) {
      raycaster.setFromCamera(mouse, camera);
      const hit = raycaster.intersectObjects(pickables, false)[0];
      setHover(hit ? hit.object.userData.key : null);
      hoverDirty = false;
    }
    renderer.render(scene, camera);
  }
  function start() {
    if (!frame && running && visible && !document.hidden && !disposed)
      frame = requestAnimationFrame(render);
  }
  const observer = new IntersectionObserver((entries) => {
    visible = entries[0].isIntersecting;
    start();
  });
  observer.observe(host);
  document.addEventListener("visibilitychange", start);
  start();
  return {
    lighting(value) {
      const sunset = value === "sunset";
      sun.color.set(sunset ? "#ffc090" : "#fff1cd");
      sun.position.set(-16, sunset ? 13 : 30, 14);
      sun.intensity = sunset ? 2.6 : 3.0;
      ambient.color.set(sunset ? "#ead7eb" : "#e5f5ff");
      ambient.intensity = sunset ? 1.8 : 2.1;
      (scene.fog as T.Fog).color.set(sunset ? "#efd5c9" : "#ddeef5");
      water.material.color.set(sunset ? "#849fab" : "#69b9c5");
      hoverDirty = true;
    },
    fields(value) {
      fields = value;
      populate();
    },
    select(key, focus = false) {
      selected = key;
      const p = centers.get(key);
      outline.visible = !!p;
      if (p) {
        outline.position.copy(p);
        if (focus) fly(p.clone().add(new T.Vector3(8, 12, 13)), p.clone());
      }
    },
    overview() {
      fly(defaultPosition(), new T.Vector3());
    },
    intro() {
      if (!moving) return;
      flight = undefined;
      controls.autoRotate = true;
      controls.autoRotateSpeed = 3;
      tourUntil = performance.now() + 4500;
    },
    ambient(value) {
      tourUntil = 0;
      flight = undefined;
      controls.autoRotate = value;
      controls.autoRotateSpeed = 0.9;
    },
    overhead() {
      fly(new T.Vector3(0, 44, 0.5), new T.Vector3());
    },
    zoom(factor) {
      controls.autoRotate = false;
      tourUntil = 0;
      flight = undefined;
      camera.position
        .sub(controls.target)
        .multiplyScalar(factor)
        .clampLength(controls.minDistance, controls.maxDistance)
        .add(controls.target);
      controls.update();
    },
    preview(crop, key = -1) {
      previewCrop = crop;
      previewKey = key;
      populate();
    },
    active(value) {
      running = value;
      if (!value) {
        cancelAnimationFrame(frame);
        frame = 0;
      } else start();
    },
    motion(value) {
      moving = value;
      if (!value) {
        controls.autoRotate = false;
        tourUntil = 0;
      }
    },
    explore(value) {
      exploring = value;
      controls.touches.ONE = T.TOUCH.ROTATE;
      renderer.domElement.style.touchAction = value ? "none" : "pan-y";
    },
    dispose() {
      disposed = true;
      cancelAnimationFrame(frame);
      resize.disconnect();
      observer.disconnect();
      document.removeEventListener("visibilitychange", start);
      controls.dispose();
      renderer.domElement.removeEventListener("wheel", wheel, true);
      clearPlots();
      geometries.forEach((g) => g.dispose());
      textures.forEach((t) => t.dispose());
      materials.forEach((m) => m.dispose());
      water.material.dispose();
      renderer.domElement.removeEventListener("pointerleave", pointerLeave);
      renderer.domElement.removeEventListener("webglcontextlost", lost);
      renderer.domElement.removeEventListener("pointerdown", pointerDown);
      renderer.domElement.removeEventListener("pointermove", pointerMove);
      renderer.domElement.removeEventListener("pointerup", pointerUp);
      renderer.domElement.removeEventListener("pointercancel", pointerCancel);
      renderer.dispose();
      renderer.domElement.remove();
    },
  };
}

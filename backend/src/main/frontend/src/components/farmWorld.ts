import * as T from "three";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";

export interface SceneField {
  key: number;
  name: string;
  crop: string;
  fallow: boolean;
  warning: boolean;
  virtual?: boolean;
}
export interface FarmWorld {
  fields(fields: SceneField[]): void;
  select(key: number, focus?: boolean): void;
  overview(): void;
  overhead(): void;
  zoom(factor: number): void;
  preview(crop: string, key?: number): void;
  active(value: boolean): void;
  motion(value: boolean): void;
  dispose(): void;
}

// All scenery is generated locally. Real field records supply names/status, not geographic boundaries.
export function createFarmWorld(
  host: HTMLElement,
  choose: (key: number) => void,
  failed: () => void,
): FarmWorld {
  const renderer = new T.WebGLRenderer({
    antialias: true,
    alpha: true,
    powerPreference: "low-power",
  });
  renderer.setPixelRatio(Math.min(devicePixelRatio, 1.6));
  renderer.shadowMap.enabled = true;
  renderer.shadowMap.type = T.PCFSoftShadowMap;
  renderer.outputColorSpace = T.SRGBColorSpace;
  renderer.toneMapping = T.ACESFilmicToneMapping;
  renderer.toneMappingExposure = 1.18;
  host.appendChild(renderer.domElement);
  renderer.domElement.setAttribute(
    "aria-label",
    "交互三维农场：拖动旋转，滚轮缩放，右键平移",
  );
  const scene = new T.Scene();
  scene.fog = new T.Fog("#ddeef5", 65, 115);
  const camera = new T.PerspectiveCamera(39, 1, 0.1, 180);
  const controls = new OrbitControls(camera, renderer.domElement);
  controls.enableDamping = true;
  controls.dampingFactor = 0.08;
  controls.minDistance = 12;
  controls.maxDistance = 73;
  controls.minPolarAngle = 0.12;
  controls.maxPolarAngle = Math.PI / 2.15;
  controls.maxTargetRadius = 18;
  controls.rotateSpeed = 0.65;
  controls.zoomSpeed = 0.8;
  controls.panSpeed = 0.7;
  const ambient = new T.HemisphereLight("#e5f5ff", "#a49860", 2.4);
  scene.add(ambient);
  const sun = new T.DirectionalLight("#fff1cd", 3.2);
  sun.position.set(-16, 30, 14);
  sun.castShadow = true;
  sun.shadow.mapSize.set(1536, 1536);
  Object.assign(sun.shadow.camera, {
    left: -24,
    right: 24,
    top: 22,
    bottom: -22,
    far: 90,
  });
  sun.shadow.normalBias = 0.05;
  sun.shadow.bias = -0.0002;
  scene.add(sun);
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
  mesh(terrain, cube, "#91b66a", 0, 0.03, 0, 34.3, 0.28, 25.3);
  mesh(terrain, cube, "#c6a779", 0, 0.24, 0, 30, 0.15, 1.25);
  mesh(terrain, cube, "#d8bf91", -6.2, 0.26, -1, 0.8, 0.2, 20);
  mesh(terrain, cube, "#d8bf91", 2.1, 0.26, -1, 0.8, 0.2, 20);
  // A working-scale farm is framed by a blue canal, trees, fence and a tool shed.
  mesh(terrain, cube, "#c7c6a0", 14.5, 0.14, 0, 2.4, 0.2, 24);
  const water = mesh(terrain, cube, "#69b9c5", 14.5, 0.27, 0, 1.85, 0.12, 24);
  water.material = new T.MeshStandardMaterial({
    color: "#69b9c5",
    roughness: 0.26,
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
    c.position.set(i * 12 - 15, 10 + i * 1.3, -14 - i * 2);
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
  let fields: SceneField[] = [],
    previewCrop = "",
    previewKey = -1,
    selected = -1;
  const outline = new T.LineLoop(
    geo(
      new T.BufferGeometry().setFromPoints([
        new T.Vector3(-3.62, 0.6, -3.12),
        new T.Vector3(3.62, 0.6, -3.12),
        new T.Vector3(3.62, 0.6, 3.12),
        new T.Vector3(-3.62, 0.6, 3.12),
      ]),
    ),
    new T.LineBasicMaterial({ color: "#fff0a6", linewidth: 2 }),
  );
  scene.add(outline);
  outline.visible = false;
  function crops(parent: T.Group, type: string) {
    const prototype = new T.Group();
    const wheat = /麦/.test(type),
      maize = /玉米/.test(type),
      tomato = /番茄|西红柿/.test(type);
    mesh(
      prototype,
      cylinder,
      wheat ? "#b7953e" : "#49743d",
      0,
      0.42,
      0,
      0.035,
      0.85,
      0.035,
    );
    if (wheat) {
      for (let j = 0; j < 3; j++) {
        mesh(
          prototype,
          sphere,
          "#e5be62",
          -0.07,
          0.65 + j * 0.13,
          0,
          0.1,
          0.17,
          0.07,
        ).rotation.z = -0.35;
        mesh(
          prototype,
          sphere,
          "#f3d582",
          0.07,
          0.72 + j * 0.13,
          0,
          0.1,
          0.17,
          0.07,
        ).rotation.z = 0.35;
      }
    } else if (maize) {
      mesh(prototype, cylinder, "#638c41", 0, 0.72, 0, 0.045, 1.4, 0.045);
      for (let j = 0; j < 4; j++) {
        mesh(
          prototype,
          sphere,
          j % 2 ? "#88a94e" : "#528d49",
          (j % 2 ? -1 : 1) * 0.2,
          0.4 + j * 0.2,
          0,
          0.36,
          0.075,
          0.12,
        ).rotation.z = j % 2 ? -0.4 : 0.4;
      }
      mesh(prototype, sphere, "#edcb67", 0.11, 0.85, 0.08, 0.1, 0.26, 0.1);
      mesh(prototype, cone, "#ddc380", 0, 1.5, 0, 0.1, 0.3, 0.1);
    } else {
      for (let j = 0; j < 3; j++)
        mesh(
          prototype,
          sphere,
          j % 2 ? "#649a4d" : "#477a43",
          Math.sin(j * 3) * 0.2,
          0.4 + j * 0.18,
          Math.cos(j * 3) * 0.12,
          0.3,
          0.24,
          0.26,
        );
      if (tomato) {
        mesh(prototype, cylinder, "#bda478", 0.16, 0.65, 0, 0.025, 1.25, 0.025);
        mesh(
          prototype,
          sphere,
          "#dd7657",
          -0.15,
          0.45,
          0.2,
          0.115,
          0.12,
          0.115,
        );
        mesh(prototype, sphere, "#e8a14a", 0.15, 0.65, -0.18, 0.1, 0.1, 0.1);
      }
    }
    const dummy = new T.Object3D(),
      group = new T.Group();
    parent.add(group);
    cropGroups.push(group);
    prototype.updateMatrixWorld(true);
    prototype.children.forEach((child) => {
      const source = child as T.Mesh;
      const instances = new T.InstancedMesh(
        source.geometry,
        source.material,
        48,
      );
      for (let n = 0; n < 48; n++) {
        dummy.position.set(
          ((n % 8) - 3.5) * 0.77,
          0.51,
          (Math.floor(n / 8) - 2.5) * 0.88,
        );
        dummy.rotation.set(0, Math.sin(n * 12) * 0.2, 0);
        const s = 0.87 + (n % 5) * 0.045;
        dummy.scale.setScalar(s);
        dummy.updateMatrix();
        instances.setMatrixAt(
          n,
          dummy.matrix.clone().multiply(source.matrixWorld),
        );
      }
      instances.castShadow = true;
      instances.receiveShadow = true;
      group.add(instances);
    });
  }
  function sign(parent: T.Group, field: SceneField) {
    const canvas = document.createElement("canvas");
    canvas.width = 512;
    canvas.height = 176;
    const ctx = canvas.getContext("2d")!;
    ctx.fillStyle = field.virtual ? "#e6f2ed" : "#fff9e9";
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
      field.key === previewKey && previewCrop
        ? `规划预览 · ${previewCrop}`
        : field.virtual
          ? "示意预留地 · 待规划"
          : `${field.fallow ? "休耕地" : field.crop}${field.warning ? " · 待关注" : ""}`,
      256,
      122,
    );
    const texture = new T.CanvasTexture(canvas);
    texture.colorSpace = T.SRGBColorSpace;
    textures.add(texture);
    mesh(parent, cube, "#a88a5e", 0, 1.03, 2.55, 0.1, 1.6, 0.1);
    const board = new T.Group();
    board.position.set(0, 2.05, 2.55);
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
  }
  function populate() {
    clearPlots();
    fields.forEach((f, i) => {
      const x = (i % 3) * 8.3 - 10.35,
        z = Math.floor(i / 3) * 8.3 - 4.7;
      const group = new T.Group();
      group.position.set(x, 0, z);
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
      for (let r = 0; r < 6; r++)
        mesh(
          group,
          cube,
          f.virtual ? "#cbb086" : "#b59667",
          0,
          0.52,
          (r - 2.5) * 0.88,
          7,
          0.13,
          0.22,
        );
      for (const zedge of [-3.2, 3.2])
        mesh(group, cube, "#d5be8a", 0, 0.4, zedge, 7.65, 0.3, 0.2);
      for (const xedge of [-3.72, 3.72])
        mesh(group, cube, "#b7b779", xedge, 0.4, 0, 0.2, 0.3, 6.6);
      const previewing =
        f.key === previewKey && !!previewCrop && (f.virtual || f.fallow);
      if (previewing || (!f.virtual && !f.fallow))
        crops(group, previewing ? previewCrop : f.crop);
      sign(group, f);
      if (f.warning)
        mesh(group, sphere, "#dd7657", 2.9, 1.15, -2.5, 0.24, 0.24, 0.24);
    });
    const center = centers.get(selected);
    outline.visible = !!center;
    if (center) outline.position.copy(center);
  }
  let flight: { position: T.Vector3; target: T.Vector3 } | undefined;
  const defaultPosition = () =>
    new T.Vector3(29, 31, 38).multiplyScalar(host.clientWidth < 600 ? 1.45 : 1);
  camera.position.copy(defaultPosition());
  controls.target.set(0, 0, 0);
  controls.update();
  function fly(position: T.Vector3, target: T.Vector3) {
    flight = { position, target };
  }
  const raycaster = new T.Raycaster(),
    mouse = new T.Vector2();
  let down = new T.Vector2(),
    moved = false;
  function pointerDown(e: PointerEvent) {
    down.set(e.clientX, e.clientY);
    moved = false;
    flight = undefined;
  }
  function pointerMove(e: PointerEvent) {
    if (down.distanceTo(new T.Vector2(e.clientX, e.clientY)) > 6) moved = true;
  }
  function pointerUp(e: PointerEvent) {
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
  function lost(e: Event) {
    e.preventDefault();
    running = false;
    cancelAnimationFrame(frame);
    failed();
  }
  renderer.domElement.addEventListener("pointerdown", pointerDown);
  renderer.domElement.addEventListener("pointermove", pointerMove);
  renderer.domElement.addEventListener("pointerup", pointerUp);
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
    overhead() {
      fly(new T.Vector3(0, 44, 0.5), new T.Vector3());
    },
    zoom(factor) {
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
    },
    dispose() {
      disposed = true;
      cancelAnimationFrame(frame);
      resize.disconnect();
      observer.disconnect();
      document.removeEventListener("visibilitychange", start);
      controls.dispose();
      clearPlots();
      geometries.forEach((g) => g.dispose());
      textures.forEach((t) => t.dispose());
      materials.forEach((m) => m.dispose());
      water.material.dispose();
      (outline.material as T.Material).dispose();
      renderer.domElement.removeEventListener("webglcontextlost", lost);
      renderer.domElement.removeEventListener("pointerdown", pointerDown);
      renderer.domElement.removeEventListener("pointermove", pointerMove);
      renderer.domElement.removeEventListener("pointerup", pointerUp);
      renderer.dispose();
      renderer.domElement.remove();
    },
  };
}

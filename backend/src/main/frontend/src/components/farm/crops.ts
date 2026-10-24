import * as T from "three";

interface CropResources {
  mesh(
    parent: T.Object3D,
    shape: T.BufferGeometry,
    color: string,
    x: number,
    y: number,
    z: number,
    sx: number,
    sy: number,
    sz: number,
  ): T.Mesh;
  cylinder: T.BufferGeometry;
  sphere: T.BufferGeometry;
  cone: T.BufferGeometry;
}

export function buildCrops(
  parent: T.Group,
  type: string,
  resources: CropResources,
  cropGroups: T.Group[],
) {
  const { mesh, cylinder, sphere, cone } = resources;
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
      mesh(prototype, sphere, "#dd7657", -0.15, 0.45, 0.2, 0.115, 0.12, 0.115);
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
    const instances = new T.InstancedMesh(source.geometry, source.material, 48);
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
    for (let n = 0; n < 48; n++) {
      instances.setColorAt(n, new T.Color().setScalar(0.88 + (n % 7) * 0.02));
    }
    instances.castShadow = true;
    instances.receiveShadow = true;
    group.add(instances);
  });
}

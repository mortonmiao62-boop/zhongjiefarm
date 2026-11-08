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
    for (const side of [-1, 1]) {
      const leaf = mesh(
        prototype,
        sphere,
        "#a3a158",
        side * 0.14,
        0.36,
        side * 0.04,
        0.25,
        0.025,
        0.055,
      );
      leaf.rotation.z = side * 0.45;
    }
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
    for (const side of [-1, 1])
      mesh(
        prototype,
        cone,
        "#d6bf7c",
        side * 0.065,
        1.47,
        0,
        0.025,
        0.24,
        0.025,
      ).rotation.z = side * 0.4;
  } else if (tomato) {
    // Upright, staked tomato vines: open leaves keep the fruit clusters visible.
    mesh(prototype, cylinder, "#ad885e", 0.2, 0.7, -0.05, 0.025, 1.4, 0.025);
    mesh(prototype, cylinder, "#40793a", 0, 0.65, 0, 0.035, 1.25, 0.035);
    for (let j = 0; j < 5; j++) {
      const side = j % 2 ? -1 : 1,
        y = 0.36 + j * 0.18;
      const branch = mesh(
        prototype,
        cylinder,
        "#528246",
        side * 0.13,
        y,
        0,
        0.018,
        0.34,
        0.018,
      );
      branch.rotation.z = -side * 0.95;
      for (let k = 0; k < 2; k++) {
        const leaf = mesh(
          prototype,
          sphere,
          k ? "#639a46" : "#3b793d",
          side * (0.24 + k * 0.09),
          y + 0.1,
          k ? -0.12 : 0.12,
          0.17,
          0.035,
          0.085,
        );
        leaf.rotation.z = side * 0.3;
      }
    }
    const fruits = [
      [-0.21, 0.48, 0.21],
      [0.14, 0.68, 0.22],
      [-0.12, 0.85, 0.22],
      [0.24, 0.44, 0.04],
    ];
    fruits.forEach(([x, y, z], i) => {
      mesh(
        prototype,
        sphere,
        i === 3 ? "#ed9240" : "#e34429",
        x!,
        y!,
        z!,
        0.16,
        0.14,
        0.155,
      );
      mesh(
        prototype,
        cylinder,
        "#427a35",
        x!,
        y! + 0.16,
        z!,
        0.018,
        0.07,
        0.018,
      );
      for (let k = 0; k < 3; k++) {
        const sepal = mesh(
          prototype,
          sphere,
          "#3e7938",
          x!,
          y! + 0.13,
          z!,
          0.09,
          0.012,
          0.022,
        );
        sepal.rotation.y = (k * Math.PI) / 3;
      }
    });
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
  }
  const dummy = new T.Object3D(),
    group = new T.Group();
  parent.add(group);
  group.userData.cropType = type;
  cropGroups.push(group);
  prototype.updateMatrixWorld(true);
  prototype.children.forEach((child) => {
    const source = child as T.Mesh;
    const instances = new T.InstancedMesh(source.geometry, source.material, 48);
    for (let n = 0; n < 48; n++) {
      dummy.position.set(
        ((n % 8) - 3.5) * 0.77 + Math.sin(n * 17.3) * 0.055,
        0.51,
        (Math.floor(n / 8) - 2.5) * 0.88 + Math.cos(n * 9.1) * 0.035,
      );
      dummy.rotation.set(0, Math.sin(n * 12) * 0.2, 0);
      const s = 0.78 + (Math.sin(n * 13.7) + 1) * 0.16;
      dummy.scale.set(s, s * (0.94 + (n % 3) * 0.055), s);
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

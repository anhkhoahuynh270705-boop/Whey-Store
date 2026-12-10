import {
  AfterViewInit,
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  effect,
  input,
  OnDestroy,
  output,
  signal,
  viewChild,
} from '@angular/core';
import * as THREE from 'three';
import { Order } from '../../orders/model/order.model';
import {
  nationwideWheyAnalytics,
  provinceCodeForBoundaryName,
} from '../helper/whey-map-analytics';

interface BoundaryFeature {
  properties: { name: string; nameVi: string };
  geometry: {
    type: 'Polygon' | 'MultiPolygon';
    coordinates: number[][][][] | number[][][];
  };
}

interface BoundaryCollection {
  features: BoundaryFeature[];
}

@Component({
  selector: 'app-nationwide-whey-map',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './nationwide-whey-map.component.html',
  styleUrl: './nationwide-whey-map.component.scss',
})
export class NationwideWheyMapComponent implements AfterViewInit, OnDestroy {
  private readonly canvas = viewChild<ElementRef<HTMLCanvasElement>>('mapCanvas');
  private readonly renderer = signal<THREE.WebGLRenderer | null>(null);
  private readonly scene = signal<THREE.Scene | null>(null);
  private readonly camera = signal<THREE.PerspectiveCamera | null>(null);
  private readonly provinceMeshes = new Map<string, THREE.Mesh<THREE.ExtrudeGeometry, THREE.MeshStandardMaterial>>();
  private readonly raycaster = new THREE.Raycaster();
  private readonly pointer = new THREE.Vector2();
  private resizeObserver?: ResizeObserver;
  private currentHover: string | null = null;
  private viewReady = false;

  orders = input<Order[]>([]);
  selectedProvince = input<string | null>(null);
  provinceSelected = output<string>();
  hoveredCode = signal<string | null>(null);
  tooltipPosition = signal({ x: 0, y: 0 });
  mapReady = signal(false);
  mapError = signal(false);

  analytics = computed(() => nationwideWheyAnalytics(this.orders()));
  topProvinces = computed(() => this.analytics().provinces
    .filter((province) => province.buyers > 0)
    .sort((a, b) => b.buyers - a.buyers || b.units - a.units)
    .slice(0, 6));
  selectedRegion = computed(() => this.analytics().provinces.find((province) => province.code === this.selectedProvince()));
  hoveredRegion = computed(() => this.analytics().provinces.find((province) => province.code === this.hoveredCode()));
  maxBuyers = computed(() => Math.max(1, ...this.analytics().provinces.map((province) => province.buyers)));

  constructor() {
    // Rebuild the province extrusion heights and colors as the dashboard filters change.
    effect(() => {
      this.analytics();
      this.selectedProvince();
      if (this.viewReady) queueMicrotask(() => this.updateProvinceAppearance());
    });
  }

  async ngAfterViewInit(): Promise<void> {
    this.viewReady = true;
    const canvas = this.canvas()?.nativeElement;
    if (!canvas || typeof window === 'undefined') return;

    try {
      const response = await fetch('vietnam-provinces.json');
      if (!response.ok) throw new Error(`Could not load Vietnam province boundaries (${response.status})`);
      const boundaries = (await response.json()) as BoundaryCollection;
      this.createMap(canvas, boundaries);
      this.mapReady.set(true);
      this.resizeObserver = new ResizeObserver(() => this.resizeRenderer());
      this.resizeObserver.observe(canvas.parentElement ?? canvas);
      this.resizeRenderer();
    } catch {
      this.disposeMap();
      this.mapError.set(true);
    }
  }

  ngOnDestroy(): void {
    this.resizeObserver?.disconnect();
    this.disposeMap();
  }

  chooseProvince(code: string): void {
    this.provinceSelected.emit(code);
  }

  clearProvinceSelection(): void {
    const selected = this.selectedProvince();
    if (selected) this.chooseProvince(selected);
  }

  number(value: number): string {
    return new Intl.NumberFormat('vi-VN').format(value);
  }

  percent(value: number): string {
    return new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 }).format(value * 100);
  }

  onPointerMove(event: PointerEvent): void {
    const canvas = this.canvas()?.nativeElement;
    const camera = this.camera();
    const scene = this.scene();
    if (!canvas || !camera || !scene) return;
    const rect = canvas.getBoundingClientRect();
    this.pointer.set(((event.clientX - rect.left) / rect.width) * 2 - 1, -((event.clientY - rect.top) / rect.height) * 2 + 1);
    this.raycaster.setFromCamera(this.pointer, camera);
    const hit = this.raycaster.intersectObjects([...this.provinceMeshes.values()], false)[0];
    const code = hit?.object.userData['provinceCode'] as string | undefined;
    const nextHover = code ?? null;
    const hoverChanged = nextHover !== this.currentHover;
    this.currentHover = nextHover;
    this.hoveredCode.set(this.currentHover);
    this.tooltipPosition.set({
      x: Math.min(event.clientX - rect.left, Math.max(8, rect.width - 148)),
      y: Math.min(event.clientY - rect.top, Math.max(8, rect.height - 76)),
    });
    if (hoverChanged) this.updateProvinceAppearance();
  }

  onMapClick(): void {
    if (this.currentHover) this.chooseProvince(this.currentHover);
  }

  onPointerLeave(): void {
    this.currentHover = null;
    this.hoveredCode.set(null);
    this.updateProvinceAppearance();
  }

  activate(event: KeyboardEvent, code: string): void {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.chooseProvince(code);
    }
  }

  private createMap(canvas: HTMLCanvasElement, boundaries: BoundaryCollection): void {
    const renderer = new THREE.WebGLRenderer({ canvas, alpha: true, antialias: true, powerPreference: 'low-power' });
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.6));
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.2;
    this.renderer.set(renderer);

    const scene = new THREE.Scene();
    scene.background = null;
    scene.add(new THREE.HemisphereLight(0xaac7ff, 0x101828, 2.0));
    const keyLight = new THREE.DirectionalLight(0xe8f0ff, 3.2);
    keyLight.position.set(-5, 8, 10);
    scene.add(keyLight);
    const rimLight = new THREE.DirectionalLight(0x6e83ff, 2.2);
    rimLight.position.set(8, -5, 5);
    scene.add(rimLight);

    const bounds = this.projectedBounds(boundaries);
    const mapHeight = bounds.maxY - bounds.minY;
    const scale = 6.6 / mapHeight;
    const group = new THREE.Group();
    group.rotation.x = -0.18;
    group.rotation.z = 0.015;
    scene.add(group);

    for (const feature of boundaries.features) {
      const code = provinceCodeForBoundaryName(feature.properties.name);
      if (!code) continue;
      const geometry = this.createProvinceGeometry(feature, bounds, scale);
      if (!geometry) continue;
      const province = this.analytics().provinces.find((item) => item.code === code);
      const buyers = province?.buyers ?? 0;
      const height = 0.055 + (buyers ? (0.09 + Math.sqrt(buyers / this.maxBuyers()) * 0.3) : 0);
      const material = new THREE.MeshStandardMaterial({
        color: this.colorForProvince(buyers, code),
        emissive: 0x101d35,
        emissiveIntensity: 0.26,
        roughness: 0.5,
        metalness: 0.18,
        flatShading: false,
      });
      const mesh = new THREE.Mesh(geometry, material);
      mesh.userData['provinceCode'] = code;
      mesh.position.z = -0.04;
      mesh.scale.z = height / 0.07;
      mesh.receiveShadow = true;
      mesh.castShadow = false;
      const outlines = new THREE.LineSegments(
        new THREE.EdgesGeometry(geometry, 18),
        new THREE.LineBasicMaterial({ color: 0xa8baff, transparent: true, opacity: 0.36, depthWrite: false }),
      );
      outlines.position.z = 0.002;
      mesh.add(outlines);
      group.add(mesh);
      this.provinceMeshes.set(code, mesh);
    }

    const camera = new THREE.PerspectiveCamera(34, 1, 0.1, 100);
    camera.position.set(0.1, -1.8, 12.4);
    camera.lookAt(0, 0, 0);
    this.camera.set(camera);
    this.scene.set(scene);
    this.updateProvinceAppearance();
    renderer.render(scene, camera);
  }

  private projectedBounds(boundaries: BoundaryCollection): { minX: number; maxX: number; minY: number; maxY: number } {
    let minX = Infinity, maxX = -Infinity, minY = Infinity, maxY = -Infinity;
    for (const feature of boundaries.features) {
      for (const polygon of this.polygons(feature)) {
        for (const ring of polygon) for (const coordinate of ring) {
          const [x, y] = this.project(coordinate);
          minX = Math.min(minX, x); maxX = Math.max(maxX, x);
          minY = Math.min(minY, y); maxY = Math.max(maxY, y);
        }
      }
    }
    return { minX, maxX, minY, maxY };
  }

  private project(coordinate: number[]): [number, number] {
    const longitude = coordinate[0];
    const latitude = coordinate[1];
    return [longitude * Math.cos(16.5 * Math.PI / 180), latitude];
  }

  private polygons(feature: BoundaryFeature): number[][][][] {
    return feature.geometry.type === 'MultiPolygon'
      ? feature.geometry.coordinates as number[][][][]
      : [feature.geometry.coordinates as number[][][]];
  }

  private createProvinceGeometry(feature: BoundaryFeature, bounds: { minX: number; maxX: number; minY: number; maxY: number }, scale: number): THREE.ExtrudeGeometry | null {
    const shapes: THREE.Shape[] = [];
    for (const polygon of this.polygons(feature)) {
      const outer = polygon[0];
      if (!outer || outer.length < 4) continue;
      const first = this.mapPoint(outer[0], bounds, scale);
      const shape = new THREE.Shape();
      shape.moveTo(first[0], first[1]);
      for (const coordinate of outer.slice(1)) {
        const point = this.mapPoint(coordinate, bounds, scale);
        shape.lineTo(point[0], point[1]);
      }
      for (const ring of polygon.slice(1)) {
        if (ring.length < 4) continue;
        const holeFirst = this.mapPoint(ring[0], bounds, scale);
        const hole = new THREE.Path();
        hole.moveTo(holeFirst[0], holeFirst[1]);
        for (const coordinate of ring.slice(1)) {
          const point = this.mapPoint(coordinate, bounds, scale);
          hole.lineTo(point[0], point[1]);
        }
        shape.holes.push(hole);
      }
      shapes.push(shape);
    }
    if (!shapes.length) return null;
    const geometry = new THREE.ExtrudeGeometry(shapes, { depth: 0.07, bevelEnabled: true, bevelSegments: 1, steps: 1, bevelSize: 0.012, bevelThickness: 0.012, curveSegments: 1 });
    geometry.computeVertexNormals();
    return geometry;
  }

  private mapPoint(coordinate: number[], bounds: { minX: number; maxX: number; minY: number; maxY: number }, scale: number): [number, number] {
    const [x, y] = this.project(coordinate);
    return [(x - (bounds.minX + bounds.maxX) / 2) * scale, (y - (bounds.minY + bounds.maxY) / 2) * scale];
  }

  private colorForProvince(buyers: number, code: string): THREE.Color {
    const hash = [...code].reduce((value, character) => (value * 31 + character.charCodeAt(0)) >>> 0, 7);
    const hue = (hash % 360) / 360;
    if (buyers <= 0) return new THREE.Color().setHSL(hue, 0.38, 0.24);

    const ratio = Math.sqrt(buyers / this.maxBuyers());
    return new THREE.Color().setHSL(hue, 0.58 + ratio * 0.16, 0.34 + ratio * 0.2);
  }

  private updateProvinceAppearance(): void {
    const chosen = this.selectedProvince();
    const maxBuyers = this.maxBuyers();
    for (const [code, mesh] of this.provinceMeshes) {
      const province = this.analytics().provinces.find((item) => item.code === code);
      const buyers = province?.buyers ?? 0;
      const selected = chosen === code;
      const hovered = this.currentHover === code;
      mesh.material.color.set(hovered || selected ? 0xf1f5ff : this.colorForProvince(buyers, code));
      mesh.material.emissive.set(hovered || selected ? 0x5267e8 : 0x101d35);
      mesh.material.emissiveIntensity = hovered || selected ? 0.7 : 0.26;
      mesh.scale.z = (0.055 + (buyers ? (0.09 + Math.sqrt(buyers / maxBuyers) * 0.3) : 0)) / 0.07;
    }
    const renderer = this.renderer();
    const scene = this.scene();
    const camera = this.camera();
    if (renderer && scene && camera) renderer.render(scene, camera);
  }

  private resizeRenderer(): void {
    const canvas = this.canvas()?.nativeElement;
    const renderer = this.renderer();
    const camera = this.camera();
    if (!canvas || !renderer || !camera) return;
    const width = Math.max(canvas.clientWidth, 1);
    const height = Math.max(canvas.clientHeight, 1);
    renderer.setSize(width, height, false);
    camera.aspect = width / height;
    camera.updateProjectionMatrix();
    renderer.render(this.scene()!, camera);
  }

  private disposeMap(): void {
    for (const mesh of this.provinceMeshes.values()) {
      mesh.geometry.dispose();
      mesh.material.dispose();
    }
    this.provinceMeshes.clear();
    const scene = this.scene();
    scene?.traverse((object) => {
      if (object instanceof THREE.LineSegments) {
        object.geometry.dispose();
        const material = object.material;
        if (Array.isArray(material)) material.forEach((entry) => entry.dispose());
        else material.dispose();
      } else if (object instanceof THREE.Mesh && !this.provinceMeshes.has(object.userData['provinceCode'])) {
        if (object.userData['provinceCode'] === undefined) {
          object.geometry.dispose();
          const material = object.material;
          if (Array.isArray(material)) material.forEach((entry) => entry.dispose());
          else material.dispose();
        }
      }
    });
    this.renderer()?.dispose();
    this.renderer.set(null);
    this.scene.set(null);
  }
}

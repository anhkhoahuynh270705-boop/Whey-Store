  import {
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import * as THREE from 'three';

interface ProcessStage {
  id: 'empty' | 'pour' | 'seal' | 'ready';
  step: string;
  shortTitle: string;
  title: string;
  highlight: string;
  description: string;
  targetProgress: number;
  specs: { icon: string; label: string }[];
}

const STAGES: ProcessStage[] = [
  {
    id: 'empty',
    step: '01',
    shortTitle: 'Hũ trống',
    title: 'Chuẩn bị hũ',
    highlight: 'tiêu chuẩn',
    description:
      'Hũ HDPE nguyên sinh được tiệt trùng bằng tia UV, chống ẩm và tia cực tím để bảo vệ cấu trúc protein tinh khiết.',
    targetProgress: 0.1,
    specs: [
      { icon: 'fas fa-shield-alt', label: 'Nhựa HDPE an toàn' },
      { icon: 'fas fa-sun', label: 'Chống tia UV 100%' },
    ],
  },
  {
    id: 'pour',
    step: '02',
    shortTitle: 'Đổ bột',
    title: 'Chiết rót bột',
    highlight: 'Whey Isolate',
    description:
      'Bột Whey siêu mịn lọc lạnh CFM được định lượng chính xác, rót trực tiếp từ phễu chân không vào hũ giúp giữ trọn 27g Protein mỗi muỗng.',
    targetProgress: 0.42,
    specs: [
      { icon: 'fas fa-snowflake', label: 'Lọc lạnh CFM' },
      { icon: 'fas fa-bolt', label: '27g Protein / Scoop' },
    ],
  },
  {
    id: 'seal',
    step: '03',
    shortTitle: 'Đóng nắp',
    title: 'Đóng nắp &',
    highlight: 'niêm phong kín',
    description:
      'Nắp vặn đa rãnh siết chặt tự động kết hợp màng seal cảm ứng nhiệt, khóa chặt hương vị và độ tươi mới của từng hạt bột.',
    targetProgress: 0.7,
    specs: [
      { icon: 'fas fa-lock', label: 'Seal cảm ứng nhiệt' },
      { icon: 'fas fa-tint-slash', label: 'Chống ẩm tuyệt đối' },
    ],
  },
  {
    id: 'ready',
    step: '04',
    shortTitle: 'Thành phẩm',
    title: 'Hoàn thiện hũ',
    highlight: 'GAINOVA WHEY',
    description:
      'Kiểm định chất lượng từng lô trước khi xuất xưởng. Sẵn sàng đồng hành cùng bạn chinh phục mọi giới hạn tập luyện.',
    targetProgress: 0.96,
    specs: [
      { icon: 'fas fa-certificate', label: 'Kiểm định Lab' },
      { icon: 'fas fa-dumbbell', label: '5.5g BCAA tự nhiên' },
    ],
  },
];

@Component({
  selector: 'app-whey-process',
  standalone: true,
  imports: [],
  templateUrl: './whey-process.component.html',
  styleUrl: './whey-process.component.scss',
})
export class WheyProcessComponent {
  readonly stages = STAGES;

  private readonly processSection = viewChild.required<ElementRef<HTMLElement>>('processSection');
  private readonly canvasRef = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private readonly destroyRef = inject(DestroyRef);

  readonly scrollProgress = signal(0);
  readonly webglUnavailable = signal(false);

  readonly activeStageIndex = computed(() => {
    const p = this.scrollProgress();
    if (p < 0.22) return 0;
    if (p < 0.58) return 1;
    if (p < 0.8) return 2;
    return 3;
  });

  readonly activeStage = computed(() => this.stages[this.activeStageIndex()]);
  readonly progressPercent = computed(() => Math.round(this.scrollProgress() * 100));

  private targetProgress = 0;
  private currentProgress = 0;
  private reducedMotion = false;
  private isInView = true;
  private rafId = 0;

  // Three.js scene objects
  private renderer?: THREE.WebGLRenderer;
  private scene?: THREE.Scene;
  private camera?: THREE.PerspectiveCamera;
  private stageGroup?: THREE.Group;
  private tubGroup?: THREE.Group;
  private lidGroup?: THREE.Group;
  private nozzleGroup?: THREE.Group;
  private foilSeal?: THREE.Mesh;
  private foilSealMat?: THREE.MeshStandardMaterial;
  private labelMat?: THREE.MeshPhysicalMaterial;
  private powderBody?: THREE.Mesh;
  private powderMound?: THREE.Mesh;
  private pourStream?: THREE.Mesh;
  private pourStreamMat?: THREE.MeshStandardMaterial;
  private powderParticles?: THREE.Points;
  private powderParticleMat?: THREE.PointsMaterial;
  private dustCloud?: THREE.Points;
  private dustCloudMat?: THREE.PointsMaterial;
  private particleSeeds: { angle: number; radius: number; speed: number; offset: number }[] = [];
  private dustSeeds: { angle: number; radius: number; speed: number; offset: number }[] = [];
  private pedestalRingMat?: THREE.MeshBasicMaterial;
  private rimLight?: THREE.PointLight;

  private readonly disposables: { dispose: () => void }[] = [];
  private observer?: IntersectionObserver;
  private scrollListener?: () => void;
  private resizeListener?: () => void;

  constructor() {
    afterNextRender(() => {
      this.reducedMotion =
        typeof window.matchMedia === 'function' &&
        window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      this.initScrollTracking();
      this.initThreeScene();
    });

    this.destroyRef.onDestroy(() => {
      cancelAnimationFrame(this.rafId);
      if (this.scrollListener) window.removeEventListener('scroll', this.scrollListener);
      if (this.resizeListener) window.removeEventListener('resize', this.resizeListener);
      this.observer?.disconnect();
      this.disposables.forEach((d) => d.dispose());
      this.renderer?.dispose();
    });
  }

  scrollToStage(index: number): void {
    const section = this.processSection().nativeElement;
    const rect = section.getBoundingClientRect();
    const sectionTop = window.scrollY + rect.top;
    const scrollable = Math.max(section.offsetHeight - window.innerHeight, 1);
    const targetY = sectionTop + scrollable * this.stages[index].targetProgress;
    window.scrollTo({
      top: targetY,
      behavior: this.reducedMotion ? 'auto' : 'smooth',
    });
  }

  private initScrollTracking(): void {
    const updateTarget = () => {
      const section = this.processSection().nativeElement;
      const rect = section.getBoundingClientRect();
      const scrollable = Math.max(section.offsetHeight - window.innerHeight, 1);
      const raw = -rect.top / scrollable;
      this.targetProgress = Math.min(Math.max(raw, 0), 1);

      if (this.reducedMotion) {
        this.currentProgress = this.targetProgress;
        this.scrollProgress.set(this.currentProgress);
        if (this.scene && this.camera && this.renderer) {
          this.applyAnimation(this.currentProgress, 0);
          this.renderer.render(this.scene, this.camera);
        }
      }
    };

    this.scrollListener = updateTarget;
    window.addEventListener('scroll', updateTarget, { passive: true });
    updateTarget();

    if (typeof IntersectionObserver !== 'undefined') {
      this.observer = new IntersectionObserver(
        (entries) => {
          this.isInView = entries.some((e) => e.isIntersecting);
        },
        { rootMargin: '120px 0px' },
      );
      this.observer.observe(this.processSection().nativeElement);
    }
  }

  private initThreeScene(): void {
    const canvas = this.canvasRef().nativeElement;
    try {
      this.renderer = new THREE.WebGLRenderer({
        canvas,
        antialias: true,
        alpha: true,
        powerPreference: 'high-performance',
      });
    } catch {
      this.webglUnavailable.set(true);
      return;
    }

    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2.5));
    this.renderer.outputColorSpace = THREE.SRGBColorSpace;
    this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
    this.renderer.toneMappingExposure = 1.2;
    this.renderer.shadowMap.enabled = true;
    this.renderer.shadowMap.type = THREE.PCFSoftShadowMap;

    this.scene = new THREE.Scene();
    this.setupStudioEnvironment();

    this.camera = new THREE.PerspectiveCamera(35, 1, 0.1, 50);
    this.camera.position.set(0, 2.55, 6.1);

    this.setupLights();
    this.buildStageAndTub();
    this.buildNozzle();
    this.buildPowderSystem();
    this.buildLid();

    const handleResize = () => this.resizeRenderer();
    this.resizeListener = handleResize;
    window.addEventListener('resize', handleResize, { passive: true });
    this.resizeRenderer();

    if (this.reducedMotion) {
      this.applyAnimation(this.currentProgress, 0);
      this.renderer.render(this.scene, this.camera);
      return;
    }

    const clock = new THREE.Clock();
    const tick = () => {
      this.rafId = requestAnimationFrame(tick);
      if (!this.isInView || !this.renderer || !this.scene || !this.camera) return;

      const delta = this.targetProgress - this.currentProgress;
      this.currentProgress += delta * 0.1;
      if (Math.abs(delta) < 0.0005) this.currentProgress = this.targetProgress;

      if (Math.abs(this.currentProgress - this.scrollProgress()) > 0.002) {
        this.scrollProgress.set(this.currentProgress);
      }

      const elapsed = clock.getElapsedTime();
      this.applyAnimation(this.currentProgress, elapsed);
      this.renderer.render(this.scene, this.camera);
    };

    this.rafId = requestAnimationFrame(tick);
  }

  /** Studio light-box PMREM environment for photorealistic reflections on metal, foil, and polymer. */
  private setupStudioEnvironment(): void {
    if (!this.renderer || !this.scene) return;
    const pmrem = new THREE.PMREMGenerator(this.renderer);
    const envScene = new THREE.Scene();
    envScene.background = new THREE.Color(0x090d14);

    const softboxGeo = new THREE.PlaneGeometry(11, 6);
    const overheadMat = new THREE.MeshBasicMaterial({ color: 0xfff4e6, side: THREE.DoubleSide });
    const coolStripMat = new THREE.MeshBasicMaterial({ color: 0x7dd3fc, side: THREE.DoubleSide });
    const warmStripMat = new THREE.MeshBasicMaterial({ color: 0xff8c42, side: THREE.DoubleSide });
    const keyStripMat = new THREE.MeshBasicMaterial({ color: 0xffffff, side: THREE.DoubleSide });

    const topBox = new THREE.Mesh(softboxGeo, overheadMat);
    topBox.position.set(0, 6.5, 0);
    topBox.rotation.x = Math.PI / 2;
    envScene.add(topBox);

    const frontRightBox = new THREE.Mesh(softboxGeo, keyStripMat);
    frontRightBox.position.set(5, 3, 5);
    frontRightBox.lookAt(0, 0, 0);
    envScene.add(frontRightBox);

    const leftStrip = new THREE.Mesh(softboxGeo, coolStripMat);
    leftStrip.position.set(-7, 1.5, 2);
    leftStrip.rotation.y = Math.PI / 2.3;
    envScene.add(leftStrip);

    const rightStrip = new THREE.Mesh(softboxGeo, warmStripMat);
    rightStrip.position.set(7, 1.5, -2.5);
    rightStrip.rotation.y = -Math.PI / 2.3;
    envScene.add(rightStrip);

    const envRT = pmrem.fromScene(envScene, 0.03);
    this.scene.environment = envRT.texture;
    this.disposables.push(envRT, softboxGeo, overheadMat, coolStripMat, warmStripMat, keyStripMat);
    pmrem.dispose();
  }

  private resizeRenderer(): void {
    if (!this.renderer || !this.camera || !this.stageGroup) return;
    const canvas = this.canvasRef().nativeElement;
    const width = canvas.clientWidth || window.innerWidth;
    const height = canvas.clientHeight || window.innerHeight;
    this.renderer.setSize(width, height, false);
    this.camera.aspect = width / Math.max(height, 1);
    this.camera.updateProjectionMatrix();

    const isDesktop = width >= 960;
    this.stageGroup.position.set(0, isDesktop ? -0.02 : 0.02, 0);
    this.stageGroup.scale.setScalar(isDesktop ? 0.92 : 0.74);
  }

  private setupLights(): void {
    if (!this.scene) return;
    const hemi = new THREE.HemisphereLight(0xbae6fd, 0x070a0f, 0.55);
    this.scene.add(hemi);

    const key = new THREE.DirectionalLight(0xfff8f0, 2.7);
    key.position.set(4.5, 7.0, 5.5);
    key.castShadow = true;
    key.shadow.mapSize.set(2048, 2048);
    key.shadow.camera.near = 1;
    key.shadow.camera.far = 18;
    key.shadow.bias = -0.0004;
    this.scene.add(key);

    const fill = new THREE.DirectionalLight(0x38bdf8, 1.1);
    fill.position.set(-5.5, 2.5, 3.2);
    this.scene.add(fill);

    this.rimLight = new THREE.PointLight(0xff6b1a, 3.0, 14);
    this.rimLight.position.set(2.8, 2.0, -3.2);
    this.scene.add(this.rimLight);
  }

  private buildStageAndTub(): void {
    if (!this.scene) return;
    this.stageGroup = new THREE.Group();
    this.scene.add(this.stageGroup);

    // Subtle reflective studio floor
    const floorTex = this.createFloorFadeTexture();
    const floorGeo = new THREE.CircleGeometry(7.5, 96);
    const floorMat = new THREE.MeshStandardMaterial({
      color: 0x0b1018,
      metalness: 0.65,
      roughness: 0.28,
      alphaMap: floorTex,
      transparent: true,
      envMapIntensity: 0.85,
    });
    const floor = new THREE.Mesh(floorGeo, floorMat);
    floor.rotation.x = -Math.PI / 2;
    floor.position.y = -1.35;
    floor.receiveShadow = true;
    this.stageGroup.add(floor);
    this.disposables.push(floorTex, floorGeo, floorMat);

    // Sculpted brushed-metal pedestal
    const pedPoints = [
      new THREE.Vector2(0, -1.34),
      new THREE.Vector2(1.75, -1.34),
      new THREE.Vector2(1.72, -1.24),
      new THREE.Vector2(1.52, -1.18),
      new THREE.Vector2(0, -1.18),
    ];
    const pedGeo = new THREE.LatheGeometry(pedPoints, 96);
    const pedMat = new THREE.MeshStandardMaterial({
      color: 0x101621,
      metalness: 0.85,
      roughness: 0.22,
      envMapIntensity: 1.25,
    });
    const ped = new THREE.Mesh(pedGeo, pedMat);
    ped.receiveShadow = true;
    this.stageGroup.add(ped);
    this.disposables.push(pedGeo, pedMat);

    // Contact shadow disc under tub base
    const shadowTex = this.createContactShadowTexture();
    const shadowGeo = new THREE.PlaneGeometry(2.4, 2.4);
    const shadowMat = new THREE.MeshBasicMaterial({
      map: shadowTex,
      transparent: true,
      depthWrite: false,
      opacity: 0.78,
    });
    const shadowDisc = new THREE.Mesh(shadowGeo, shadowMat);
    shadowDisc.rotation.x = -Math.PI / 2;
    shadowDisc.position.y = -1.172;
    this.stageGroup.add(shadowDisc);
    this.disposables.push(shadowTex, shadowGeo, shadowMat);

    // Glowing accent ring
    const ringGeo = new THREE.TorusGeometry(1.53, 0.018, 24, 96);
    this.pedestalRingMat = new THREE.MeshBasicMaterial({
      color: 0xff6b1a,
      transparent: true,
      opacity: 0.65,
    });
    const ring = new THREE.Mesh(ringGeo, this.pedestalRingMat);
    ring.rotation.x = Math.PI / 2;
    ring.position.y = -1.175;
    this.stageGroup.add(ring);
    this.disposables.push(ringGeo, this.pedestalRingMat);

    // Tub group
    this.tubGroup = new THREE.Group();
    this.stageGroup.add(this.tubGroup);

    // Hollow cross-section LatheGeometry for real wall thickness & beveled rim
    const wallProfile = [
      // Outer profile (bottom -> foot -> body -> shoulder -> neck -> rim)
      new THREE.Vector2(0.0, -1.16),
      new THREE.Vector2(0.86, -1.16),
      new THREE.Vector2(0.96, -1.07),
      new THREE.Vector2(0.985, -0.88),
      new THREE.Vector2(0.992, 0.66),
      new THREE.Vector2(0.955, 0.81),
      new THREE.Vector2(0.87, 0.93),
      new THREE.Vector2(0.87, 1.11),
      // Rounded top lip thickness
      new THREE.Vector2(0.845, 1.135),
      new THREE.Vector2(0.815, 1.11),
      // Inner cavity wall down to inner floor
      new THREE.Vector2(0.815, 0.92),
      new THREE.Vector2(0.915, 0.76),
      new THREE.Vector2(0.935, 0.64),
      new THREE.Vector2(0.925, -0.88),
      new THREE.Vector2(0.88, -1.04),
      new THREE.Vector2(0.0, -1.05),
    ];
    const wallGeo = new THREE.LatheGeometry(wallProfile, 112);
    const polymerTex = this.createPolymerMicroTexture();
    const wallMat = new THREE.MeshPhysicalMaterial({
      color: 0x151c28,
      metalness: 0.08,
      roughness: 0.24,
      roughnessMap: polymerTex,
      transmission: 0.36,
      thickness: 0.45,
      ior: 1.5,
      clearcoat: 0.75,
      clearcoatRoughness: 0.2,
      transparent: true,
      opacity: 0.84,
    });
    const wall = new THREE.Mesh(wallGeo, wallMat);
    wall.castShadow = true;
    wall.receiveShadow = true;
    this.tubGroup.add(wall);
    this.disposables.push(wallGeo, polymerTex, wallMat);

    // Screw threads on the neck
    const threadMat = new THREE.MeshStandardMaterial({
      color: 0x2c3647,
      metalness: 0.65,
      roughness: 0.26,
    });
    this.disposables.push(threadMat);
    for (let i = 0; i < 3; i++) {
      const threadGeo = new THREE.TorusGeometry(0.878, 0.015, 16, 96);
      const thread = new THREE.Mesh(threadGeo, threadMat);
      thread.rotation.x = Math.PI / 2;
      thread.rotation.z = 0.03 * i;
      thread.position.y = 0.965 + i * 0.052;
      this.tubGroup.add(thread);
      this.disposables.push(threadGeo);
    }

    // Inner induction aluminum foil seal (appears as lid closes)
    const sealGeo = new THREE.CircleGeometry(0.835, 64);
    this.foilSealMat = new THREE.MeshStandardMaterial({
      color: 0xd9e2ec,
      metalness: 0.92,
      roughness: 0.16,
      transparent: true,
      opacity: 0,
      envMapIntensity: 1.4,
    });
    this.foilSeal = new THREE.Mesh(sealGeo, this.foilSealMat);
    this.foilSeal.rotation.x = -Math.PI / 2;
    this.foilSeal.position.y = 1.08;
    this.tubGroup.add(this.foilSeal);
    this.disposables.push(sealGeo, this.foilSealMat);

    // UHD 2048x1024 wrap-around label with paired metallic/roughness foil map
    const { colorTex, roughTex, metalTex } = this.createLabelTextures();
    if (this.renderer) {
      const maxAniso = this.renderer.capabilities.getMaxAnisotropy();
      colorTex.anisotropy = maxAniso;
      roughTex.anisotropy = maxAniso;
      metalTex.anisotropy = maxAniso;
    }
    const labelGeo = new THREE.CylinderGeometry(0.996, 0.988, 1.5, 112, 1, true);
    this.labelMat = new THREE.MeshPhysicalMaterial({
      map: colorTex,
      roughnessMap: roughTex,
      metalnessMap: metalTex,
      roughness: 1.0,
      metalness: 1.0,
      clearcoat: 0.55,
      clearcoatRoughness: 0.22,
      transparent: true,
      opacity: 0,
      envMapIntensity: 1.3,
    });
    const labelMesh = new THREE.Mesh(labelGeo, this.labelMat);
    labelMesh.position.y = -0.1;
    labelMesh.rotation.y = -Math.PI / 2;
    this.tubGroup.add(labelMesh);
    this.disposables.push(colorTex, roughTex, metalTex, labelGeo, this.labelMat);
  }

  /** Brushed stainless-steel dosing funnel that descends during Stage 2 pouring. */
  private buildNozzle(): void {
    if (!this.stageGroup) return;
    this.nozzleGroup = new THREE.Group();
    this.nozzleGroup.position.y = 4.6;
    this.stageGroup.add(this.nozzleGroup);

    const steelMat = new THREE.MeshStandardMaterial({
      color: 0xcbd5e1,
      metalness: 0.92,
      roughness: 0.2,
      envMapIntensity: 1.45,
    });
    const nozzleProfile = [
      new THREE.Vector2(0.14, 0.0),
      new THREE.Vector2(0.18, 0.02),
      new THREE.Vector2(0.24, 0.35),
      new THREE.Vector2(0.68, 1.15),
      new THREE.Vector2(0.68, 1.45),
    ];
    const nozzleGeo = new THREE.LatheGeometry(nozzleProfile, 64);
    const nozzleMesh = new THREE.Mesh(nozzleGeo, steelMat);
    nozzleMesh.castShadow = true;
    this.nozzleGroup.add(nozzleMesh);

    const collarGeo = new THREE.TorusGeometry(0.21, 0.024, 16, 48);
    const collar = new THREE.Mesh(collarGeo, steelMat);
    collar.rotation.x = Math.PI / 2;
    collar.position.y = 0.22;
    this.nozzleGroup.add(collar);
    this.disposables.push(steelMat, nozzleGeo, collarGeo);
  }

  private buildPowderSystem(): void {
    if (!this.tubGroup || !this.stageGroup) return;

    const powderTex = this.createPowderTexture();
    const powderMat = new THREE.MeshStandardMaterial({
      map: powderTex,
      bumpMap: powderTex,
      bumpScale: 0.032,
      color: 0xf7dfb0,
      roughness: 0.95,
      metalness: 0.0,
    });
    this.disposables.push(powderTex, powderMat);

    // Rising powder cylinder inside tub
    const bodyGeo = new THREE.CylinderGeometry(0.915, 0.88, 1.72, 64);
    bodyGeo.translate(0, 0.86, 0);
    this.powderBody = new THREE.Mesh(bodyGeo, powderMat);
    this.powderBody.position.y = -1.03;
    this.powderBody.scale.y = 0.001;
    this.powderBody.visible = false;
    this.tubGroup.add(this.powderBody);
    this.disposables.push(bodyGeo);

    // Organic sculpted mound on top of powder (deformed dome)
    const moundGeo = new THREE.SphereGeometry(0.9, 48, 24, 0, Math.PI * 2, 0, Math.PI / 2);
    const pos = moundGeo.getAttribute('position');
    for (let i = 0; i < pos.count; i++) {
      const x = pos.getX(i);
      const y = pos.getY(i);
      const z = pos.getZ(i);
      const ripple = 1 + 0.045 * Math.sin(x * 7) * Math.cos(z * 7);
      pos.setY(i, y * 0.26 * ripple);
    }
    moundGeo.computeVertexNormals();
    this.powderMound = new THREE.Mesh(moundGeo, powderMat);
    this.powderMound.position.y = -1.03;
    this.powderMound.visible = false;
    this.tubGroup.add(this.powderMound);
    this.disposables.push(moundGeo);

    // Continuous pouring stream from nozzle tip down into tub
    const streamGeo = new THREE.CylinderGeometry(0.085, 0.165, 3.2, 32);
    this.pourStreamMat = new THREE.MeshStandardMaterial({
      map: powderTex,
      color: 0xfce7bc,
      emissive: 0xffd28a,
      emissiveIntensity: 0.18,
      roughness: 0.9,
      transparent: true,
      opacity: 0,
    });
    this.pourStream = new THREE.Mesh(streamGeo, this.pourStreamMat);
    this.pourStream.position.y = 1.65;
    this.pourStream.visible = false;
    this.stageGroup.add(this.pourStream);
    this.disposables.push(streamGeo, this.pourStreamMat);

    // 600 fine falling powder particles
    const spriteTex = this.createParticleTexture();
    const count = 600;
    const positions = new Float32Array(count * 3);
    this.particleSeeds = [];
    for (let i = 0; i < count; i++) {
      const seed = {
        angle: Math.random() * Math.PI * 2,
        radius: Math.random() * 0.36,
        speed: 0.8 + Math.random() * 1.2,
        offset: Math.random(),
      };
      this.particleSeeds.push(seed);
      positions[i * 3] = Math.cos(seed.angle) * seed.radius;
      positions[i * 3 + 1] = 2.8 - seed.offset * 3.2;
      positions[i * 3 + 2] = Math.sin(seed.angle) * seed.radius;
    }

    const particleGeo = new THREE.BufferGeometry();
    particleGeo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    this.powderParticleMat = new THREE.PointsMaterial({
      color: 0xfef0ce,
      map: spriteTex,
      size: 0.068,
      transparent: true,
      opacity: 0,
      depthWrite: false,
    });
    this.powderParticles = new THREE.Points(particleGeo, this.powderParticleMat);
    this.powderParticles.visible = false;
    this.stageGroup.add(this.powderParticles);

    // Soft swirling dust cloud at impact surface
    const dustCount = 90;
    const dustPos = new Float32Array(dustCount * 3);
    this.dustSeeds = [];
    for (let i = 0; i < dustCount; i++) {
      const seed = {
        angle: Math.random() * Math.PI * 2,
        radius: 0.18 + Math.random() * 0.58,
        speed: 0.35 + Math.random() * 0.45,
        offset: Math.random(),
      };
      this.dustSeeds.push(seed);
      dustPos[i * 3] = Math.cos(seed.angle) * seed.radius;
      dustPos[i * 3 + 1] = 0;
      dustPos[i * 3 + 2] = Math.sin(seed.angle) * seed.radius;
    }
    const dustGeo = new THREE.BufferGeometry();
    dustGeo.setAttribute('position', new THREE.BufferAttribute(dustPos, 3));
    this.dustCloudMat = new THREE.PointsMaterial({
      color: 0xfbe8c2,
      map: spriteTex,
      size: 0.24,
      transparent: true,
      opacity: 0,
      depthWrite: false,
    });
    this.dustCloud = new THREE.Points(dustGeo, this.dustCloudMat);
    this.dustCloud.visible = false;
    this.stageGroup.add(this.dustCloud);

    this.disposables.push(particleGeo, dustGeo, spriteTex, this.powderParticleMat, this.dustCloudMat);
  }

  private buildLid(): void {
    if (!this.tubGroup) return;
    this.lidGroup = new THREE.Group();
    this.lidGroup.position.y = 4.2;
    this.tubGroup.add(this.lidGroup);

    const lidMat = new THREE.MeshPhysicalMaterial({
      color: 0x131922,
      metalness: 0.32,
      roughness: 0.26,
      clearcoat: 0.75,
      clearcoatRoughness: 0.16,
    });
    const lidProfile = [
      new THREE.Vector2(0.88, -0.16),
      new THREE.Vector2(0.99, -0.16),
      new THREE.Vector2(1.01, -0.12),
      new THREE.Vector2(1.01, 0.14),
      new THREE.Vector2(0.95, 0.19),
      new THREE.Vector2(0.82, 0.19),
      new THREE.Vector2(0.8, 0.15),
      new THREE.Vector2(0, 0.15),
    ];
    const capGeo = new THREE.LatheGeometry(lidProfile, 112);
    const cap = new THREE.Mesh(capGeo, lidMat);
    cap.castShadow = true;
    this.lidGroup.add(cap);
    this.disposables.push(lidMat, capGeo);

    // 44 knurled vertical grip ribs
    const ribGeo = new THREE.BoxGeometry(0.024, 0.22, 0.028);
    const ribCount = 44;
    const ribs = new THREE.InstancedMesh(ribGeo, lidMat, ribCount);
    const dummy = new THREE.Object3D();
    for (let i = 0; i < ribCount; i++) {
      const angle = (i / ribCount) * Math.PI * 2;
      dummy.position.set(Math.cos(angle) * 1.008, -0.01, Math.sin(angle) * 1.008);
      dummy.rotation.set(0, -angle, 0);
      dummy.updateMatrix();
      ribs.setMatrixAt(i, dummy.matrix);
    }
    ribs.instanceMatrix.needsUpdate = true;
    this.lidGroup.add(ribs);
    this.disposables.push(ribGeo);

    // Orange metallic seal ring on lid
    const accentGeo = new THREE.TorusGeometry(1.005, 0.019, 20, 96);
    const accentMat = new THREE.MeshStandardMaterial({
      color: 0xff6b1a,
      emissive: 0xff6b1a,
      emissiveIntensity: 0.35,
      metalness: 0.65,
      roughness: 0.2,
    });
    const accent = new THREE.Mesh(accentGeo, accentMat);
    accent.rotation.x = Math.PI / 2;
    accent.position.y = -0.13;
    this.lidGroup.add(accent);
    this.disposables.push(accentGeo, accentMat);

    // Brushed top emblem ring
    const emblemGeo = new THREE.RingGeometry(0.55, 0.61, 64);
    const emblem = new THREE.Mesh(emblemGeo, accentMat);
    emblem.rotation.x = -Math.PI / 2;
    emblem.position.y = 0.155;
    this.lidGroup.add(emblem);
    this.disposables.push(emblemGeo);
  }

  private applyAnimation(p: number, elapsed: number): void {
    if (
      !this.camera ||
      !this.tubGroup ||
      !this.lidGroup ||
      !this.nozzleGroup ||
      !this.foilSealMat ||
      !this.powderBody ||
      !this.powderMound ||
      !this.pourStream ||
      !this.pourStreamMat ||
      !this.powderParticles ||
      !this.powderParticleMat ||
      !this.dustCloud ||
      !this.dustCloudMat ||
      !this.labelMat ||
      !this.pedestalRingMat
    ) {
      return;
    }

    // 1. Camera elevation: starts looking down into empty tub, sweeps to dramatic hero angle
    const camY = THREE.MathUtils.lerp(2.75, 0.95, this.smoothstep(0.08, 0.95, p));
    const camZ = THREE.MathUtils.lerp(6.9, 6.25, this.smoothstep(0.65, 1.0, p));
    this.camera.position.set(0, camY, camZ);
    this.camera.lookAt(0, -0.15, 0);

    // 2. Dosing nozzle descends for Stage 2, retracts before Stage 3
    const nozzleIn = this.smoothstep(0.14, 0.24, p);
    const nozzleOut = this.smoothstep(0.54, 0.62, p);
    const nozzleY = THREE.MathUtils.lerp(4.6, 2.35, nozzleIn) + nozzleOut * 2.4;
    this.nozzleGroup.position.y = nozzleY;
    this.nozzleGroup.visible = nozzleY < 4.5;

    // 3. Powder fill (0.22 -> 0.58)
    const fill = this.smoothstep(0.22, 0.58, p);
    this.powderBody.visible = fill > 0.01;
    this.powderMound.visible = fill > 0.01;
    const surfaceY = -1.03 + fill * 1.72;
    if (fill > 0.01) {
      this.powderBody.scale.y = Math.max(fill, 0.001);
      this.powderMound.position.y = surfaceY;
    }

    // 4. Pouring stream, falling particles & impact dust cloud (0.20 -> 0.58)
    const pourIn = this.smoothstep(0.2, 0.27, p);
    const pourOut = 1 - this.smoothstep(0.52, 0.59, p);
    const pourAlpha = Math.min(pourIn, pourOut);

    this.pourStream.visible = pourAlpha > 0.01;
    this.pourStreamMat.opacity = pourAlpha * 0.9;
    const pulse = this.reducedMotion ? 1 : 0.92 + 0.08 * Math.sin(elapsed * 16);
    this.pourStream.scale.set(pulse, 1, pulse);

    this.powderParticles.visible = pourAlpha > 0.01;
    this.powderParticleMat.opacity = pourAlpha * 0.95;
    this.dustCloud.visible = pourAlpha > 0.01;
    this.dustCloudMat.opacity = pourAlpha * 0.38;

    if (this.powderParticles.visible && !this.reducedMotion) {
      const posAttr = this.powderParticles.geometry.getAttribute('position') as THREE.BufferAttribute;
      for (let i = 0; i < this.particleSeeds.length; i++) {
        const s = this.particleSeeds[i];
        const cycle = (s.offset + elapsed * s.speed * 0.68) % 1;
        const y = THREE.MathUtils.lerp(2.38, surfaceY + 0.05, cycle);
        const spread = s.radius * (0.3 + cycle * 1.45);
        posAttr.setXYZ(i, Math.cos(s.angle) * spread, y, Math.sin(s.angle) * spread);
      }
      posAttr.needsUpdate = true;

      const dustAttr = this.dustCloud.geometry.getAttribute('position') as THREE.BufferAttribute;
      for (let i = 0; i < this.dustSeeds.length; i++) {
        const d = this.dustSeeds[i];
        const cycle = (d.offset + elapsed * d.speed * 0.45) % 1;
        const r = d.radius * (0.4 + cycle * 0.9);
        const y = surfaceY + 0.06 + cycle * 0.55;
        dustAttr.setXYZ(i, Math.cos(d.angle + elapsed * 0.6) * r, y, Math.sin(d.angle + elapsed * 0.6) * r);
      }
      dustAttr.needsUpdate = true;
    }

    // 5. Induction foil seal + Lid descent & screw-on rotation (0.58 -> 0.80)
    const foilT = this.smoothstep(0.58, 0.68, p);
    this.foilSealMat.opacity = foilT;

    const sealT = this.smoothstep(0.6, 0.8, p);
    this.lidGroup.position.y = THREE.MathUtils.lerp(4.2, 1.07, sealT);
    this.lidGroup.rotation.y = sealT * Math.PI * 4;

    // 6. Final product label reveal & hero rotation (0.74 -> 1.0)
    const revealT = this.smoothstep(0.74, 0.88, p);
    this.labelMat.opacity = revealT;

    const idleSpin = this.reducedMotion ? 0 : elapsed * 0.28;
    const heroSpin = this.smoothstep(0.8, 1.0, p) * Math.PI * 2;
    this.tubGroup.rotation.y = heroSpin + idleSpin;

    const glowPulse = this.reducedMotion ? 0.65 : 0.55 + 0.25 * Math.sin(elapsed * 2.5);
    this.pedestalRingMat.opacity = THREE.MathUtils.lerp(0.45, 1.0, revealT) * glowPulse + 0.2;
    if (this.rimLight) {
      this.rimLight.intensity = THREE.MathUtils.lerp(2.2, 4.2, revealT);
    }
  }

  private smoothstep(edge0: number, edge1: number, x: number): number {
    const t = Math.min(Math.max((x - edge0) / (edge1 - edge0), 0), 1);
    return t * t * (3 - 2 * t);
  }

  /** UHD 2048x1024 label textures with paired metallic/roughness foil maps. */
  private createLabelTextures(): {
    colorTex: THREE.CanvasTexture;
    roughTex: THREE.CanvasTexture;
    metalTex: THREE.CanvasTexture;
  } {
    const W = 2048;
    const H = 1024;

    const colorCanvas = document.createElement('canvas');
    colorCanvas.width = W;
    colorCanvas.height = H;
    const ctx = colorCanvas.getContext('2d')!;

    const roughCanvas = document.createElement('canvas');
    roughCanvas.width = W;
    roughCanvas.height = H;
    const rCtx = roughCanvas.getContext('2d')!;

    const metalCanvas = document.createElement('canvas');
    metalCanvas.width = W;
    metalCanvas.height = H;
    const mCtx = metalCanvas.getContext('2d')!;

    // Base matte obsidian background
    const bg = ctx.createLinearGradient(0, 0, W, H);
    bg.addColorStop(0, '#090e16');
    bg.addColorStop(0.5, '#151f30');
    bg.addColorStop(1, '#090e16');
    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, W, H);

    rCtx.fillStyle = '#a8a8a8'; // ~0.66 matte roughness
    rCtx.fillRect(0, 0, W, H);
    mCtx.fillStyle = '#181818'; // ~0.10 low metalness
    mCtx.fillRect(0, 0, W, H);

    // Micro carbon stripes
    ctx.fillStyle = 'rgba(255, 255, 255, 0.022)';
    for (let x = 0; x < W; x += 16) {
      ctx.fillRect(x, 0, 4, H);
    }

    // Metallic orange top & bottom foil bands
    const foil = ctx.createLinearGradient(0, 0, W, 0);
    foil.addColorStop(0, '#d94e08');
    foil.addColorStop(0.5, '#ff8d3b');
    foil.addColorStop(1, '#d94e08');
    ctx.fillStyle = foil;
    ctx.fillRect(0, 108, W, 28);
    ctx.fillRect(0, 888, W, 28);

    // Foil bands are glossy & metallic
    rCtx.fillStyle = '#262626';
    rCtx.fillRect(0, 108, W, 28);
    rCtx.fillRect(0, 888, W, 28);
    mCtx.fillStyle = '#e5e5e5';
    mCtx.fillRect(0, 108, W, 28);
    mCtx.fillRect(0, 888, W, 28);

    // Front label (centered at x = 1024)
    const rad = ctx.createRadialGradient(1024, 512, 40, 1024, 512, 500);
    rad.addColorStop(0, 'rgba(255, 107, 26, 0.18)');
    rad.addColorStop(1, 'rgba(255, 107, 26, 0)');
    ctx.fillStyle = rad;
    ctx.fillRect(400, 136, 1248, 752);

    ctx.textAlign = 'center';
    ctx.fillStyle = '#ffffff';
    ctx.font = '900 192px system-ui, -apple-system, sans-serif';
    ctx.fillText('GAINOVA', 1024, 385);

    // Make GAINOVA title metallic foil
    rCtx.textAlign = 'center';
    rCtx.fillStyle = '#242424';
    rCtx.font = '900 192px system-ui, -apple-system, sans-serif';
    rCtx.fillText('GAINOVA', 1024, 385);
    mCtx.textAlign = 'center';
    mCtx.fillStyle = '#dedede';
    mCtx.font = '900 192px system-ui, -apple-system, sans-serif';
    mCtx.fillText('GAINOVA', 1024, 385);

    ctx.fillStyle = '#ff6b1a';
    ctx.font = '800 84px system-ui, -apple-system, sans-serif';
    ctx.fillText('100% GOLD WHEY ISOLATE', 1024, 510);

    ctx.fillStyle = '#38bdf8';
    ctx.font = '700 58px system-ui, -apple-system, sans-serif';
    ctx.fillText('27G PROTEIN   •   5.5G BCAA   •   0G SUGAR', 1024, 670);

    ctx.fillStyle = '#94a3b8';
    ctx.font = '600 40px system-ui, -apple-system, sans-serif';
    ctx.fillText('COLD-FILTERED CFM MICROFILTRATION  |  NET WT 2.27 KG', 1024, 780);

    // Back-side Supplement Facts panel (left/right edges of wrap)
    ctx.textAlign = 'left';
    ctx.strokeStyle = 'rgba(148, 163, 184, 0.45)';
    ctx.lineWidth = 4;
    ctx.strokeRect(80, 220, 340, 580);
    ctx.fillStyle = '#e2e8f0';
    ctx.font = '800 32px system-ui, -apple-system, sans-serif';
    ctx.fillText('SUPPLEMENT FACTS', 104, 275);
    ctx.fillStyle = '#94a3b8';
    ctx.font = '600 24px system-ui, -apple-system, sans-serif';
    ctx.fillText('Serving Size: 32g (1 Scoop)', 104, 325);
    ctx.fillText('Calories: 120 kcal', 104, 385);
    ctx.fillText('Protein: 27g (54% DV)', 104, 430);
    ctx.fillText('Total Fat: 0.5g', 104, 475);
    ctx.fillText('Total Carbs: 1g', 104, 520);
    ctx.fillText('Sugars: 0g', 104, 565);
    ctx.fillStyle = '#ff6b1a';
    ctx.font = '700 24px system-ui, -apple-system, sans-serif';
    ctx.fillText('GMP • HACCP • LAB TESTED', 104, 745);

    const colorTex = new THREE.CanvasTexture(colorCanvas);
    colorTex.colorSpace = THREE.SRGBColorSpace;
    const roughTex = new THREE.CanvasTexture(roughCanvas);
    const metalTex = new THREE.CanvasTexture(metalCanvas);
    return { colorTex, roughTex, metalTex };
  }

  /** Subtle HDPE micro-grain roughness map. */
  private createPolymerMicroTexture(): THREE.CanvasTexture {
    const canvas = document.createElement('canvas');
    canvas.width = 256;
    canvas.height = 256;
    const ctx = canvas.getContext('2d')!;
    ctx.fillStyle = '#b0b0b0';
    ctx.fillRect(0, 0, 256, 256);
    for (let i = 0; i < 3200; i++) {
      const v = 140 + Math.floor(Math.random() * 65);
      ctx.fillStyle = `rgb(${v},${v},${v})`;
      ctx.fillRect(Math.random() * 256, Math.random() * 256, 1.5, 1.5);
    }
    const tex = new THREE.CanvasTexture(canvas);
    tex.wrapS = THREE.RepeatWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    tex.repeat.set(4, 4);
    return tex;
  }

  /** Granular procedural texture for realistic whey powder surface. */
  private createPowderTexture(): THREE.CanvasTexture {
    const canvas = document.createElement('canvas');
    canvas.width = 512;
    canvas.height = 512;
    const ctx = canvas.getContext('2d')!;
    ctx.fillStyle = '#f3d9a4';
    ctx.fillRect(0, 0, 512, 512);
    for (let i = 0; i < 7500; i++) {
      const x = Math.random() * 512;
      const y = Math.random() * 512;
      const r = 0.5 + Math.random() * 1.9;
      ctx.fillStyle = i % 2 === 0 ? 'rgba(255, 248, 228, 0.48)' : 'rgba(210, 172, 108, 0.36)';
      ctx.beginPath();
      ctx.arc(x, y, r, 0, Math.PI * 2);
      ctx.fill();
    }
    const texture = new THREE.CanvasTexture(canvas);
    texture.wrapS = THREE.RepeatWrapping;
    texture.wrapT = THREE.RepeatWrapping;
    texture.repeat.set(3, 3);
    texture.colorSpace = THREE.SRGBColorSpace;
    return texture;
  }

  private createParticleTexture(): THREE.CanvasTexture {
    const canvas = document.createElement('canvas');
    canvas.width = 64;
    canvas.height = 64;
    const ctx = canvas.getContext('2d')!;
    const grad = ctx.createRadialGradient(32, 32, 0, 32, 32, 32);
    grad.addColorStop(0, 'rgba(255, 248, 225, 1)');
    grad.addColorStop(0.5, 'rgba(244, 215, 161, 0.65)');
    grad.addColorStop(1, 'rgba(244, 215, 161, 0)');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, 64, 64);
    return new THREE.CanvasTexture(canvas);
  }

  private createContactShadowTexture(): THREE.CanvasTexture {
    const canvas = document.createElement('canvas');
    canvas.width = 256;
    canvas.height = 256;
    const ctx = canvas.getContext('2d')!;
    const grad = ctx.createRadialGradient(128, 128, 24, 128, 128, 128);
    grad.addColorStop(0, 'rgba(0, 0, 0, 0.85)');
    grad.addColorStop(0.55, 'rgba(0, 0, 0, 0.38)');
    grad.addColorStop(1, 'rgba(0, 0, 0, 0)');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, 256, 256);
    return new THREE.CanvasTexture(canvas);
  }

  private createFloorFadeTexture(): THREE.CanvasTexture {
    const canvas = document.createElement('canvas');
    canvas.width = 256;
    canvas.height = 256;
    const ctx = canvas.getContext('2d')!;
    const grad = ctx.createRadialGradient(128, 128, 20, 128, 128, 128);
    grad.addColorStop(0, 'rgba(255, 255, 255, 1)');
    grad.addColorStop(0.65, 'rgba(255, 255, 255, 0.45)');
    grad.addColorStop(1, 'rgba(255, 255, 255, 0)');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, 256, 256);
    return new THREE.CanvasTexture(canvas);
  }
}

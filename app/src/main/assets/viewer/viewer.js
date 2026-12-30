import * as THREE from './engine.js';

// Enable fast BVH raycasting across thousands of anatomical meshes
THREE.BufferGeometry.prototype.computeBoundsTree = THREE.computeBoundsTree;
THREE.BufferGeometry.prototype.disposeBoundsTree = THREE.disposeBoundsTree;
THREE.Mesh.prototype.raycast = THREE.acceleratedRaycast;

const ASSET_BASE = 'https://appassets.androidplatform.net/assets';
const BODY_HEIGHT = 3.4;

const COVER_RE = /fascia|aponeuros|retinacul|peritone|pleura|dura mater|pericardi|omentum|epicardium|adipose|sheath|bursa|septum/i;
const DEEP_MUSCLE_RE = /profund|intercost|interosse|transvers|multifid|rotator|subscap|supraspin|infraspin|piriform|obturator|iliacus|psoas|quadratus|supinator|pronator|brachialis|coracobrach|pectoralis minor|serratus|rhomboid|levator|scalen|longus|subclav|popliteus|tibialis posterior|soleus|vastus intermedius|adductor|pectineus|gluteus minimus|gluteus medius|internal oblique|erector|semispinal|splenius|diaphragm|pelvic|perine|pterygoid|buccinator|geniogloss|hyogloss|mylohyoid|thyrohyoid|sternothyroid|omohyoid|cricothyroid|pharyng/i;

const SYSTEM_META = {
    iskelet: { latin: 'Systema skeletale', tr: 'İskelet Sistemi', hex: '#e6d7b9', roughness: 0.56, metalness: 0.04 },
    eklem: { latin: 'Systema articulare', tr: 'Eklemler ve Bağlar', hex: '#9ad0d8', roughness: 0.42, metalness: 0.05 },
    kas: { latin: 'Systema musculare', tr: 'Kas Sistemi', hex: '#bf4941', roughness: 0.62, metalness: 0.03 },
    dolasim: { latin: 'Systema cardiovasculare', tr: 'Dolaşım Sistemi', hex: '#d43d44', roughness: 0.38, metalness: 0.08 },
    sinir: { latin: 'Systema nervosum', tr: 'Sinir Sistemi', hex: '#ebc049', roughness: 0.48, metalness: 0.05 },
    'ic-organlar': { latin: 'Systemata visceralia', tr: 'İç Organlar', hex: '#c88362', roughness: 0.46, metalness: 0.04 },
    lenf: { latin: 'Systema lymphoideum', tr: 'Lenfatik Sistem', hex: '#59be68', roughness: 0.44, metalness: 0.06 },
    deri: { latin: 'Integumentum commune', tr: 'Deri', hex: '#d6a489', roughness: 0.72, metalness: 0.0 }
};

// Maps UI logical layer IDs -> GLB file system IDs
function glbSystemForLayer(layerId) {
    if (layerId === 'kas_deep' || layerId === 'kas_superficial') return 'kas';
    if (layerId === 'cover') return 'kas';
    return layerId;
}

const JOINT_ANIMATIONS = {
    hinge: { title: 'Ginglymus (Menteşe Eklem)', latin: 'Articulatio cubiti — Ginglymus', anchor: [0.56, 0.20, 0.02], camOffset: [0.42, 0.14, 0.62], type: 'hinge' },
    saddle: { title: 'Articulatio sellaris (Eyer Eklem)', latin: 'Articulatio carpometacarpalis pollicis', anchor: [0.74, -0.18, 0.10], camOffset: [0.35, 0.08, 0.46], type: 'saddle' },
    pivot: { title: 'Articulatio trochoidea (Pivot Eklem)', latin: 'Articulatio atlantoaxialis mediana', anchor: [0.0, 1.18, -0.02], camOffset: [0.32, 0.15, 0.56], type: 'pivot' },
    ball_socket: { title: 'Articulatio sphaeroidea (Top-Soket)', latin: 'Articulatio humeri', anchor: [0.42, 0.78, -0.03], camOffset: [0.48, 0.18, 0.65], type: 'ball_socket' },
    ellipsoid: { title: 'Articulatio ellipsoidea (Kondiler)', latin: 'Articulatio radiocarpea', anchor: [0.70, -0.12, 0.06], camOffset: [0.34, 0.12, 0.48], type: 'ellipsoid' },
    plane: { title: 'Articulatio plana (Düz Eklem)', latin: 'Articulatio acromioclavicularis', anchor: [0.36, 0.88, 0.02], camOffset: [0.38, 0.18, 0.56], type: 'plane' },
    elevation_depression: { title: 'Elevatio – Depressio', latin: 'Articulatio temporomandibularis', anchor: [0.0, 1.24, 0.12], camOffset: [0.44, 0.08, 0.48], type: 'hinge' },
    protraction_retraction: { title: 'Protractio – Retractio', latin: 'Mandibula & Scapula', anchor: [0.0, 1.22, 0.12], camOffset: [0.46, 0.06, 0.44], type: 'plane' },
    abduction_adduction: { title: 'Abductio – Adductio', latin: 'Articulatio humeri (Coronal düzlem)', anchor: [0.42, 0.78, -0.02], camOffset: [0.22, 0.12, 0.92], type: 'ball_socket' },
    flexion_extension: { title: 'Flexio – Extensio', latin: 'Articulatio cubiti (Sagittal düzlem)', anchor: [0.56, 0.20, 0.02], camOffset: [0.68, 0.12, 0.45], type: 'hinge' }
};

function notifyAndroid(method, payload) {
    try {
        if (window.AndroidBridge && typeof window.AndroidBridge[method] === 'function') {
            window.AndroidBridge[method](typeof payload === 'string' ? payload : JSON.stringify(payload));
        }
    } catch (e) {
        console.warn('Bridge call failed:', method, e);
    }
}

class AnatomyStudioEngine {
    constructor() {
        this.stageEl = document.getElementById('stage');
        this.loaderEl = document.getElementById('loader');
        this.loaderTextEl = document.getElementById('loader-text');
        this.drawCanvas = document.getElementById('draw-canvas');
        this.drawCtx = this.drawCanvas.getContext('2d');
        this.calloutEl = document.getElementById('callout');
        this.calloutPillEl = document.getElementById('callout-pill');

        this.lexicon = {};
        this.lexiconLower = {};
        this.definitions = {};
        this.definitionsLower = {};

        // Shared material pools (reduces ~2914 materials to ~20)
        this.materialPool = new Map();
        this.fadedMaterialPool = new Map();

        this.bodyGender = 'male';
        this.loadedSystems = new Map(); // `${gender}:${glbSysId}` -> { group, meshes, systemId }
        this.loadingPromises = new Map();
        // Logical dressable layers currently active
        this.activeLayers = new Set(['iskelet']);

        this.hiddenMeshes = new Set();
        this.undoStack = [];
        this.redoStack = [];
        this.selectedMesh = null;
        this.isolatedMesh = null;
        this.fadeOthersEnabled = false;
        this.ghostOpacity = 0.16;
        this.wireframeEnabled = false;
        this.autoRotate = false;
        this.showCalloutPin = true;

        // Exploded view (0..1)
        this.explodeFactor = 0.0;
        this.savedView = null;

        // Live 3D Dissection Quiz
        this.quiz3DTarget = null;
        this.quizCorrectMat = new THREE.MeshStandardMaterial({ color: 0x22c55e, emissive: 0x14532d, roughness: 0.3, side: THREE.DoubleSide });
        this.quizWrongMat = new THREE.MeshStandardMaterial({ color: 0xef4444, emissive: 0x7f1d1d, roughness: 0.3, side: THREE.DoubleSide });

        // Cross-section slice plane
        this.sliceAxis = 'none';
        this.sliceValue = 1.0;

        // Separate normalized pivots per gender (fixes male vs female coordinate offset!)
        this.genderPivots = {
            male: new THREE.Group(),
            female: new THREE.Group()
        };
        this.genderMeta = {
            male: { normalized: false, scale: 1 },
            female: { normalized: false, scale: 1 }
        };
        this.genderPivots.female.visible = false;

        this.camTween = null;

        // Render-on-demand & adaptive quality
        this.paused = false;
        this.awakeUntil = performance.now() + 1500;
        this.maxDpr = Math.min(window.devicePixelRatio || 1, 2);
        this.currentDpr = this.maxDpr;
        this.slowFrames = 0;
        this.perfOverlayEnabled = false;
        this.fpsFrames = 0;
        this.fpsWindowStart = performance.now();
        this.lastFps = 60;
        this.lastPerfSent = 0;
        this.lastAnimTickSent = 0;
        this.cachedActiveMeshCount = 0;

        // Joint animation state (real 3D bone motion + mechanical gizmo)
        this.animGroup = new THREE.Group();
        this.animBonePivot = null;
        this.animBonePivotBasePos = null;
        this.animMovedMeshes = [];
        this.animActiveId = null;
        this.animPlaying = false;
        this.animProgress = 0.0;
        this.animMovingPart = null;
        this.animType = null;
        this.lastFrameTime = performance.now();

        // 3D Bony Markings & Origo (Red) / Insertio (Blue) Landmarks Overlay
        this.landmarkGroup = new THREE.Group();
        this.landmarkGroup.visible = false;
        this.landmarksBuilt = false;
        this.landmarksVisible = false;

        // Drawing pen state
        this.drawMode = false;
        this.drawColor = '#2dd4bf';
        this.drawingStrokes = [];
        this.currentStroke = null;

        this.activeLoadCount = 0;
        this.bvhQueue = [];
        this.bvhTimer = null;

        this.initThree();
        this.initInteraction();
        this.initDrawing();
        // Start 3D skeleton immediately without waiting for 600KB JSON dictionaries
        this.loadDictionaries();
        this.loadSystem('iskelet').then(() => {
            this.renderer.render(this.scene, this.camera);
            notifyAndroid('onEngineReady', { ok: true });
        });

        this.loop = this.loop.bind(this);
        requestAnimationFrame(this.loop);
    }

    wake(ms = 650) {
        this.awakeUntil = Math.max(this.awakeUntil, performance.now() + ms);
    }

    setDpr(dpr) {
        if (Math.abs(this.currentDpr - dpr) < 0.05) return;
        this.currentDpr = dpr;
        this.renderer.setPixelRatio(dpr);
    }

    initThree() {
        const w = window.innerWidth || 400;
        const h = window.innerHeight || 700;

        this.scene = new THREE.Scene();
        this.camera = new THREE.PerspectiveCamera(38, w / h, 0.04, 150);
        this.camera.position.set(0, 0.25, 4.4);

        this.renderer = new THREE.WebGLRenderer({
            antialias: true,
            alpha: true,
            preserveDrawingBuffer: true,
            powerPreference: 'high-performance'
        });
        this.renderer.setPixelRatio(this.maxDpr);
        this.renderer.setSize(w, h);
        this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
        this.renderer.toneMappingExposure = 1.15;
        this.renderer.domElement.style.touchAction = 'none';
        this.stageEl.appendChild(this.renderer.domElement);

        this.controls = new THREE.OrbitControls(this.camera, this.renderer.domElement);
        this.controls.enableDamping = true;
        this.controls.dampingFactor = 0.065;
        this.controls.rotateSpeed = 1.15;
        this.controls.panSpeed = 1.1;
        this.controls.zoomSpeed = 1.25;
        this.controls.enablePan = true;
        this.controls.screenSpacePanning = true;
        this.controls.minPolarAngle = 0.05;
        this.controls.maxPolarAngle = Math.PI - 0.05;
        this.controls.minDistance = 0.28;
        this.controls.maxDistance = 10.5;
        this.controls.target.set(0, 0.05, 0);
        this.controls.addEventListener('change', () => this.wake(450));

        this.scene.add(new THREE.HemisphereLight(0xe4efff, 0x26211e, 0.85));
        const keyLight = new THREE.DirectionalLight(0xfff6ea, 1.55);
        keyLight.position.set(2.4, 3.8, 4.6);
        this.camera.add(keyLight);

        const fillLight = new THREE.DirectionalLight(0xffe0c6, 0.52);
        fillLight.position.set(-3.2, 0.6, 2.5);
        this.camera.add(fillLight);

        const rimLight = new THREE.DirectionalLight(0x88beff, 0.95);
        rimLight.position.set(-3.4, 3.0, -3.8);
        this.scene.add(rimLight);
        this.scene.add(this.camera);
        this.scene.add(this.genderPivots.male);
        this.scene.add(this.genderPivots.female);
        this.scene.add(this.animGroup);
        this.scene.add(this.landmarkGroup);

        this.raycaster = new THREE.Raycaster();
        this.raycaster.firstHitOnly = true;

        this.loader = new THREE.GLTFLoader();
        this.loader.setMeshoptDecoder(THREE.MeshoptDecoder);

        this.highlightMat = new THREE.MeshStandardMaterial({
            color: 0xffd15c,
            emissive: 0x6b4a00,
            roughness: 0.32,
            metalness: 0.12,
            side: THREE.DoubleSide
        });

        window.addEventListener('resize', () => this.onResize());
        this.onResize();
    }

    onResize() {
        const w = window.innerWidth || 400;
        const h = window.innerHeight || 700;
        this.camera.aspect = w / h;
        this.camera.updateProjectionMatrix();
        this.renderer.setSize(w, h);
        this.drawCanvas.width = w * this.maxDpr;
        this.drawCanvas.height = h * this.maxDpr;
        this.redrawAnnotations();
        this.wake(300);
    }

    initInteraction() {
        let downX = 0, downY = 0, downTime = 0, activePointers = 0;
        const dom = this.renderer.domElement;

        dom.addEventListener('touchstart', (e) => {
            if (!this.drawMode) e.preventDefault();
        }, { passive: false });
        dom.addEventListener('touchmove', (e) => {
            if (!this.drawMode) e.preventDefault();
        }, { passive: false });

        dom.addEventListener('pointerdown', (e) => {
            activePointers++;
            downX = e.clientX;
            downY = e.clientY;
            downTime = performance.now();
            this.camTween = null;
            this.wake(800);
        });

        dom.addEventListener('pointermove', () => {
            if (!this.drawMode) this.wake(500);
        });

        dom.addEventListener('pointerup', (e) => {
            const wasSingle = activePointers <= 1;
            activePointers = Math.max(0, activePointers - 1);
            if (this.drawMode || !wasSingle) return;
            const dist = Math.hypot(e.clientX - downX, e.clientY - downY);
            const elapsed = performance.now() - downTime;
            if (dist < 10 && elapsed < 420) {
                this.pickAt(e.clientX, e.clientY);
            }
            this.wake(600);
        });

        dom.addEventListener('pointercancel', () => {
            activePointers = 0;
        });
    }

    initDrawing() {
        const c = this.drawCanvas;
        const scale = () => c.width / (window.innerWidth || 1);
        c.addEventListener('pointerdown', (e) => {
            if (!this.drawMode) return;
            const s = scale();
            this.currentStroke = { color: this.drawColor, width: 4 * s, points: [{ x: e.clientX * s, y: e.clientY * s }] };
            this.drawingStrokes.push(this.currentStroke);
            this.redrawAnnotations();
        });
        c.addEventListener('pointermove', (e) => {
            if (!this.drawMode || !this.currentStroke) return;
            const s = scale();
            this.currentStroke.points.push({ x: e.clientX * s, y: e.clientY * s });
            this.redrawAnnotations();
        });
        const endStroke = () => { this.currentStroke = null; };
        c.addEventListener('pointerup', endStroke);
        c.addEventListener('pointercancel', endStroke);
    }

    redrawAnnotations() {
        const ctx = this.drawCtx;
        ctx.clearRect(0, 0, this.drawCanvas.width, this.drawCanvas.height);
        ctx.lineCap = 'round';
        ctx.lineJoin = 'round';
        for (const st of this.drawingStrokes) {
            if (st.points.length < 2) continue;
            ctx.strokeStyle = st.color;
            ctx.lineWidth = st.width;
            ctx.beginPath();
            ctx.moveTo(st.points[0].x, st.points[0].y);
            for (let i = 1; i < st.points.length; i++) ctx.lineTo(st.points[i].x, st.points[i].y);
            ctx.stroke();
        }
    }

    async loadDictionaries() {
        try {
            const [lexRes, defRes] = await Promise.all([
                fetch(`${ASSET_BASE}/data/lexicon.json`),
                fetch(`${ASSET_BASE}/data/definitions.json`)
            ]);
            if (lexRes.ok) {
                this.lexicon = await lexRes.json();
                for (const [k, v] of Object.entries(this.lexicon)) {
                    if (v && v.la) this.lexiconLower[k.toLowerCase()] = v.la;
                }
            }
            if (defRes.ok) {
                this.definitions = await defRes.json();
                for (const [k, v] of Object.entries(this.definitions)) {
                    this.definitionsLower[k.toLowerCase()] = v;
                }
            }
        } catch (e) {
            console.warn('Dictionary load warning:', e);
        }
    }

    setLoader(show, text = 'Yükleniyor…') {
        if (show) {
            this.activeLoadCount++;
            this.loaderTextEl.textContent = text;
            this.loaderEl.classList.add('show');
        } else {
            this.activeLoadCount = Math.max(0, this.activeLoadCount - 1);
            if (this.activeLoadCount === 0) {
                this.loaderEl.classList.remove('show');
            }
        }
    }

    scheduleBvhBuild(meshes) {
        for (const m of meshes) {
            if (m.geometry && !m.geometry.boundsTree) {
                this.bvhQueue.push(m.geometry);
            }
        }
        if (this.bvhTimer != null) return;
        const step = () => {
            const start = performance.now();
            while (this.bvhQueue.length > 0 && performance.now() - start < 8) {
                const geom = this.bvhQueue.shift();
                if (geom && !geom.boundsTree) {
                    try { geom.computeBoundsTree(); } catch (_) {}
                }
            }
            if (this.bvhQueue.length > 0) {
                this.bvhTimer = setTimeout(step, 16);
            } else {
                this.bvhTimer = null;
            }
        };
        this.bvhTimer = setTimeout(step, 40);
    }

    classifySubLayer(systemId, rawName) {
        const nm = rawName || '';
        if (systemId === 'kas') {
            if (COVER_RE.test(nm) || /ligament/i.test(nm)) return 'cover';
            if (DEEP_MUSCLE_RE.test(nm)) return 'kas_deep';
            return 'kas_superficial';
        }
        if (systemId === 'ic-organlar' && COVER_RE.test(nm)) return 'cover';
        if (systemId === 'lenf' && COVER_RE.test(nm)) return 'cover';
        return systemId;
    }

    parseName(raw) {
        let name = (raw || '').trim();
        let side = '';
        name = name.replace(/ \[male-derived\]$/i, '');
        const sideMatch = name.match(/\.(ol|or|l|r)(\.\d+)?$/i);
        if (sideMatch) {
            const code = sideMatch[1].toLowerCase();
            side = code.endsWith('l') ? 'sinister' : 'dexter';
            name = name.slice(0, -sideMatch[0].length);
        }
        name = name.replace(/\.\d+$/, '').replace(/\.[gjstie]$/i, '').replace(/['"]+$/, '').trim();
        const cleanParen = name.replace(/^\((.*)\)$/, '$1').trim();

        const latin = this.lexiconLower[name.toLowerCase()]
            || this.lexiconLower[cleanParen.toLowerCase()]
            || this.lexiconLower[cleanParen.replace(/^(right|left)\s+/i, '').toLowerCase()]
            || cleanParen;

        const sideTr = side === 'sinister' ? 'Sol' : side === 'dexter' ? 'Sağ' : '';
        const latinWithSide = side && !latin.toLowerCase().includes(side) ? `${latin} (${side})` : latin;
        const definition = this.definitionsLower[name.toLowerCase()]
            || this.definitionsLower[cleanParen.toLowerCase()]
            || '';

        return {
            raw,
            english: cleanParen,
            latin: latinWithSide,
            latinBase: latin,
            side: sideTr,
            definition: typeof definition === 'string' ? definition : (definition?.text || '')
        };
    }

    resolveMaterialSpec(systemId, subLayer, rawName) {
        const lower = (rawName || '').toLowerCase();
        const baseMeta = SYSTEM_META[systemId] || SYSTEM_META.iskelet;
        let hex = baseMeta.hex;
        let roughness = baseMeta.roughness;
        let opacity = systemId === 'deri' ? 0.34 : 1.0;

        if (subLayer === 'cover') {
            hex = '#e3dfd5';
            roughness = 0.5;
            opacity = 0.58; // Translucent fascia/membrane so underlying muscles remain legible
        } else if (subLayer === 'kas_deep') {
            hex = '#9f342e'; // Slightly richer deep crimson to visually distinguish deep vs superficial muscles!
            roughness = 0.58;
        } else if (subLayer === 'kas_superficial') {
            if (/tendon|aponeuros/.test(lower)) {
                hex = '#dfd7c8';
                roughness = 0.45;
            } else {
                hex = '#c95047';
            }
        } else if (systemId === 'dolasim') {
            if (/vein|vena|venous|sinus|azygos|jugular|saphen|cephalic|basilic|cava/.test(lower)) hex = '#336ec4';
            else if (/heart|atrium|ventric|pericard|coronary|myocard/.test(lower)) hex = '#a82a32';
            else hex = '#d9383f';
        } else if (systemId === 'eklem') {
            hex = /cartilage|menisc|disc|labrum/.test(lower) ? '#9ad8e6' : '#d8d0be';
        } else if (systemId === 'sinir') {
            if (/brain|cereb|gyrus|lobe|cortex|pons|medulla|thalam|hippocamp|amygdala|corpus callosum/.test(lower)) {
                hex = '#ddb6aa';
                roughness = 0.52;
            } else if (/eye|lens|cornea|sclera|iris|retina|optic/.test(lower)) {
                hex = '#e5eef5';
            }
        } else if (systemId === 'ic-organlar') {
            if (/liver|hepar/.test(lower)) hex = '#8a4036';
            else if (/lung|pulmo|lobe of.*lung/.test(lower)) hex = '#ca8d8d';
            else if (/trachea|bronch|larynx/.test(lower)) hex = '#9ac6d4';
            else if (/kidney|renal/.test(lower)) hex = '#914946';
            else if (/stomach|gaster|colon|intestin|duoden|rectum|esophag/.test(lower)) hex = '#d29b7e';
            else if (/spleen|pancreas/.test(lower)) hex = '#a86568';
        }

        return {
            hex,
            roughness,
            metalness: baseMeta.metalness,
            opacity,
            tissue: systemId === 'kas' && subLayer !== 'cover'
                ? 'muscle'
                : systemId === 'iskelet'
                    ? 'bone'
                    : (systemId === 'dolasim' || systemId === 'ic-organlar' || systemId === 'lenf')
                        ? 'wet'
                        : systemId === 'eklem'
                            ? 'cartilage'
                            : 'default'
        };
    }

    getPooledMaterial(spec, faded = false) {
        const key = `${spec.hex}_${spec.roughness}_${spec.metalness}_${spec.opacity}_${spec.tissue || 'default'}`;
        const pool = faded ? this.fadedMaterialPool : this.materialPool;
        if (!pool.has(key)) {
            const opacity = faded ? this.ghostOpacity : spec.opacity;
            const transparent = faded || spec.opacity < 1.0;
            const isWet = spec.tissue === 'wet';
            const isMuscle = spec.tissue === 'muscle';
            const isBone = spec.tissue === 'bone';
            const mat = new THREE.MeshStandardMaterial({
                color: new THREE.Color(spec.hex),
                roughness: isWet ? 0.28 : isBone ? 0.50 : isMuscle ? 0.48 : spec.roughness,
                metalness: isWet ? 0.12 : spec.metalness,
                envMapIntensity: isWet ? 1.25 : isMuscle ? 0.95 : 0.85,
                transparent,
                opacity,
                depthWrite: !transparent,
                wireframe: this.wireframeEnabled,
                side: THREE.DoubleSide
            });
            pool.set(key, mat);
        }
        return pool.get(key);
    }

    async loadSystem(systemId, gender = this.bodyGender) {
        const key = `${gender}:${systemId}`;
        if (this.loadedSystems.has(key)) {
            return this.loadedSystems.get(key);
        }
        if (this.loadingPromises.has(key)) {
            return this.loadingPromises.get(key);
        }

        const promise = (async () => {
            // Always ensure that gender's skeleton is normalized first so all subsequent layers align 100% identically!
            const gMeta = this.genderMeta[gender];
            const pivot = this.genderPivots[gender];
            if (!gMeta.normalized && systemId !== 'iskelet') {
                await this.loadSystem('iskelet', gender);
            }

            const meta = SYSTEM_META[systemId];
            this.setLoader(true, `${meta ? meta.tr : systemId} giydiriliyor…`);

            const url = `${ASSET_BASE}/models/${gender}/${systemId}.glb`;
            try {
                const gltf = await this.loader.loadAsync(url);
                const group = gltf.scene;
                const meshes = [];

                group.traverse((obj) => {
                    if (obj.isMesh && obj.geometry) {
                        if (!obj.geometry.attributes.normal) {
                            obj.geometry.computeVertexNormals();
                        }
                        if (!obj.geometry.boundingBox) {
                            obj.geometry.computeBoundingBox();
                        }
                        const subLayer = this.classifySubLayer(systemId, obj.name);
                        const spec = this.resolveMaterialSpec(systemId, subLayer, obj.name);
                        const hasEmbeddedTexture = obj.material && obj.material.map;
                        const baseMat = hasEmbeddedTexture ? obj.material : this.getPooledMaterial(spec, false);
                        const fadedMat = this.getPooledMaterial(spec, true);
                        obj.material = baseMat;
                        obj.userData = {
                            gender,
                            systemId,
                            subLayer,
                            rawName: obj.name || 'Unnamed',
                            baseMaterial: baseMat,
                            fadedMaterial: fadedMat,
                            basePos: null,
                            worldCenter: null,
                            normPos: null
                        };
                        meshes.push(obj);
                    }
                });

                if (!gMeta.normalized) {
                    const box = new THREE.Box3().setFromObject(group);
                    const size = box.getSize(new THREE.Vector3());
                    const center = box.getCenter(new THREE.Vector3());
                    const maxDim = Math.max(size.x, size.y, size.z) || 1;
                    gMeta.scale = BODY_HEIGHT / maxDim;
                    pivot.scale.setScalar(gMeta.scale);
                    pivot.position.set(
                        -center.x * gMeta.scale,
                        -center.y * gMeta.scale,
                        -center.z * gMeta.scale
                    );
                    gMeta.normalized = true;
                }

                pivot.add(group);
                pivot.updateMatrixWorld(true);

                const tmpCenter = new THREE.Vector3();
                for (const m of meshes) {
                    if (m.geometry.boundingBox) {
                        m.geometry.boundingBox.getCenter(tmpCenter);
                        tmpCenter.applyMatrix4(m.matrixWorld);
                    } else {
                        m.getWorldPosition(tmpCenter);
                    }
                    m.userData.basePos = m.position.clone();
                    m.userData.baseQuat = m.quaternion.clone();
                    m.userData.baseScale = m.scale.clone();
                    m.userData.origParent = m.parent;
                    m.userData.worldCenter = tmpCenter.clone();
                    m.userData.normPos = {
                        x: THREE.MathUtils.clamp(tmpCenter.x / 0.85, -1, 1),
                        y: THREE.MathUtils.clamp(tmpCenter.y / 1.72, -1, 1),
                        z: THREE.MathUtils.clamp(tmpCenter.z / 0.42, -1, 1)
                    };
                }

                const entry = { group, meshes, systemId, gender };
                this.loadedSystems.set(key, entry);
                if (this.explodeFactor > 0.001) this.applyExplode();
                this.applyVisibilityAndStyles();
                this.wake(900);
                this.renderer.render(this.scene, this.camera);
                this.scheduleBvhBuild(meshes);
                this.setLoader(false);
                notifyAndroid('onSystemLoaded', { systemId, gender, meshCount: meshes.length });
                return entry;
            } catch (err) {
                console.error('GLB load failed:', url, err);
                this.setLoader(false);
                notifyAndroid('onError', { message: `Model yüklenemedi: ${systemId}` });
                return null;
            } finally {
                this.loadingPromises.delete(key);
            }
        })();

        this.loadingPromises.set(key, promise);
        return promise;
    }

    getActiveMeshes() {
        const list = [];
        for (const [key, entry] of this.loadedSystems.entries()) {
            if (!key.startsWith(`${this.bodyGender}:`) || !entry.group.visible) continue;
            for (const m of entry.meshes) {
                if (m.visible) list.push(m);
            }
        }
        return list;
    }

    resolveRegionTag(systemId, rawName, normPos) {
        const nm = (rawName || '').toLowerCase();
        if (systemId === 'iskelet') {
            if (/frontal|parietal|temporal|occipital|mandib|maxilla|sphenoid|zygomatic|ethmoid|nasal|lacrimal|vomer|hyoid|tooth|incisor|canine|molar|premolar/.test(nm) || (normPos && normPos.y > 0.62)) {
                return { sectionId: 'bones', label: 'Ossa cranii' };
            }
            if (/humer|radi|ulna|clavic|scapul|carpal|metacarp|hand|scaphoid|lunate|trapez/.test(nm)) {
                return { sectionId: 'bones', label: 'Ossa membri sup.' };
            }
            if (/femur|tibia|fibula|patella|tarsal|metatars|foot|talus|calcane|navicular|cuboid/.test(nm)) {
                return { sectionId: 'bones', label: 'Ossa membri inf.' };
            }
            return { sectionId: 'bones', label: 'Ossa trunci' };
        }
        if (systemId === 'eklem') return { sectionId: 'joints', label: 'Articulationes' };
        if (systemId === 'kas') return { sectionId: 'muscles', label: 'Systema musculare' };
        if (systemId === 'dolasim') return { sectionId: 'vessels', label: 'Cardiovasculare' };
        if (systemId === 'sinir') return { sectionId: 'nerves', label: 'Systema nervosum' };
        if (systemId === 'lenf') return { sectionId: 'lymph', label: 'Lymphoideum' };
        return { sectionId: 'viscera', label: 'Visceralia' };
    }

    pickAt(clientX, clientY) {
        const rect = this.renderer.domElement.getBoundingClientRect();
        const pointer = new THREE.Vector2(
            ((clientX - rect.left) / rect.width) * 2 - 1,
            -((clientY - rect.top) / rect.height) * 2 + 1
        );
        this.raycaster.setFromCamera(pointer, this.camera);

        // Check 3D Bony Markings / Origo-Insertio markers first when visible
        if (this.landmarksVisible && this.landmarkGroup.children.length > 0 && !this.quiz3DTarget) {
            const lmHits = this.raycaster.intersectObjects(this.landmarkGroup.children, false);
            if (lmHits.length > 0) {
                const lm = lmHits[0].object.userData;
                notifyAndroid('onStructureSelected', {
                    rawName: lm.latin,
                    englishName: lm.kindLabel,
                    latinName: lm.latin,
                    latinBase: lm.latin,
                    side: lm.kind,
                    systemId: 'iskelet',
                    systemLatin: 'Signa ossea • Origo / Insertio',
                    systemTr: lm.kindLabel,
                    definition: lm.detail,
                    regionSectionId: 'bones',
                    regionLabel: 'Kemik İşaretleri',
                    neighbors: []
                });
                return;
            }
        }

        const candidates = this.getActiveMeshes();
        const hits = this.raycaster.intersectObjects(candidates, false);
        if (hits.length > 0) {
            const hitMesh = hits[0].object;
            if (this.quiz3DTarget) {
                this.evaluateQuiz3DTap(hitMesh);
                return;
            }
            this.selectMesh(hitMesh);
        } else if (!this.quiz3DTarget) {
            this.clearSelection();
        }
    }

    selectMesh(mesh, flyTo = false) {
        this.selectedMesh = mesh;
        this.applyVisibilityAndStyles();
        const parsed = this.parseName(mesh.userData.rawName);
        const sysMeta = SYSTEM_META[mesh.userData.systemId] || SYSTEM_META.iskelet;
        const neighbors = this.findNearestNeighbors(mesh, 5);
        const region = this.resolveRegionTag(mesh.userData.systemId, mesh.userData.rawName, mesh.userData.normPos);
        notifyAndroid('onStructureSelected', {
            rawName: parsed.raw,
            englishName: parsed.english,
            latinName: parsed.latin,
            latinBase: parsed.latinBase,
            side: parsed.side,
            systemId: mesh.userData.systemId,
            systemLatin: sysMeta.latin,
            systemTr: sysMeta.tr,
            definition: parsed.definition,
            regionSectionId: region.sectionId,
            regionLabel: region.label,
            neighbors
        });
        if (flyTo) this.focusOnMesh(mesh);
    }

    clearSelection() {
        this.selectedMesh = null;
        this.calloutEl.classList.remove('show');
        this.applyVisibilityAndStyles();
        notifyAndroid('onStructureCleared', {});
    }

    findNearestNeighbors(mesh, limit = 5) {
        const origin = mesh.userData.worldCenter;
        if (!origin) return [];
        const scored = [];
        for (const [key, entry] of this.loadedSystems.entries()) {
            if (!key.startsWith(`${this.bodyGender}:`) || !entry.group.visible) continue;
            for (const other of entry.meshes) {
                if (other === mesh || !other.visible || !other.userData.worldCenter) continue;
                const d = origin.distanceTo(other.userData.worldCenter);
                if (d < 0.48) scored.push({ mesh: other, dist: d });
            }
        }
        scored.sort((a, b) => a.dist - b.dist);
        const seen = new Set();
        const out = [];
        for (const item of scored) {
            const p = this.parseName(item.mesh.userData.rawName);
            if (seen.has(p.latin)) continue;
            seen.add(p.latin);
            out.push({ rawName: p.raw, latinName: p.latin, systemId: item.mesh.userData.systemId });
            if (out.length >= limit) break;
        }
        return out;
    }

    isMeshSlicedOut(mesh) {
        if (this.sliceAxis === 'none') return false;
        const pos = mesh.userData.normPos;
        if (!pos) return false;
        if (this.sliceAxis === 'axial') return pos.y > this.sliceValue;
        if (this.sliceAxis === 'sagittal') return pos.x > this.sliceValue;
        if (this.sliceAxis === 'coronal') return pos.z > this.sliceValue;
        return false;
    }

    isLayerActiveForMesh(mesh) {
        const sub = mesh.userData.subLayer;
        if (this.activeLayers.has(sub)) return true;
        // Backwards compatibility if 'kas' passed directly
        if ((sub === 'kas_deep' || sub === 'kas_superficial') && this.activeLayers.has('kas')) return true;
        return false;
    }

    applyVisibilityAndStyles() {
        this.genderPivots.male.visible = this.bodyGender === 'male';
        this.genderPivots.female.visible = this.bodyGender === 'female';

        this.highlightMat.wireframe = this.wireframeEnabled;
        for (const mat of this.materialPool.values()) mat.wireframe = this.wireframeEnabled;
        for (const mat of this.fadedMaterialPool.values()) mat.wireframe = this.wireframeEnabled;

        let activeCount = 0;
        const fadedMode = this.fadeOthersEnabled && this.selectedMesh != null;

        for (const [key, entry] of this.loadedSystems.entries()) {
            const isCurrentGender = key.startsWith(`${this.bodyGender}:`);
            entry.group.visible = isCurrentGender;
            if (!isCurrentGender) continue;

            for (const m of entry.meshes) {
                const layerOn = this.isLayerActiveForMesh(m);
                const isHidden = this.hiddenMeshes.has(m);
                const isSelected = m === this.selectedMesh;
                const isIsolatedOut = this.isolatedMesh && m !== this.isolatedMesh;
                const isSliced = !isSelected && this.isMeshSlicedOut(m);

                m.visible = layerOn && !isHidden && !isIsolatedOut && !isSliced;
                if (!m.visible) continue;
                activeCount++;

                if (isSelected) {
                    m.material = this.highlightMat;
                } else {
                    m.material = fadedMode ? m.userData.fadedMaterial : m.userData.baseMaterial;
                }
            }
        }
        this.cachedActiveMeshCount = activeCount;
        this.wake(350);
    }

    focusOnMesh(mesh) {
        const box = new THREE.Box3().setFromObject(mesh);
        const center = box.getCenter(new THREE.Vector3());
        const size = box.getSize(new THREE.Vector3());
        const radius = Math.max(size.length() * 0.5, 0.14);
        const dist = Math.min(Math.max(radius * 3.1, 0.55), 3.6);
        const dir = this.camera.position.clone().sub(this.controls.target).normalize();
        if (dir.lengthSq() < 0.001) dir.set(0, 0.15, 1).normalize();
        this.animateCameraTo(center.clone().addScaledVector(dir, dist), center);
    }

    animateCameraTo(targetPos, lookAt) {
        this.camTween = {
            startPos: this.camera.position.clone(),
            endPos: targetPos.clone(),
            startTarget: this.controls.target.clone(),
            endTarget: lookAt.clone(),
            startTime: performance.now(),
            duration: 500
        };
        this.wake(700);
    }

    // ---- Public Commands callable from Kotlin ----

    async setActiveLayers(layerIds) {
        const arr = Array.isArray(layerIds) ? layerIds : [];
        this.activeLayers = new Set(arr.length > 0 ? arr : ['iskelet']);
        const neededGlbs = new Set();
        for (const id of this.activeLayers) {
            if (id === 'deri' && this.bodyGender !== 'female') continue;
            neededGlbs.add(glbSystemForLayer(id));
            if (id === 'cover') neededGlbs.add('ic-organlar');
        }
        // Load required GLBs sequentially/cleanly so skeleton normalizes first
        if (neededGlbs.has('iskelet')) await this.loadSystem('iskelet', this.bodyGender);
        for (const glbId of neededGlbs) {
            if (glbId === 'iskelet') continue;
            await this.loadSystem(glbId, this.bodyGender);
        }
        this.applyVisibilityAndStyles();
    }

    async setSystemVisible(layerId, visible) {
        const next = new Set(this.activeLayers);
        if (visible) next.add(layerId);
        else next.delete(layerId);
        await this.setActiveLayers(Array.from(next));
    }

    async setGender(gender) {
        if (gender !== 'male' && gender !== 'female') return;
        if (this.bodyGender === gender) return;
        this.stopJointAnimation();
        this.stopQuiz3D();
        this.clearSelection();
        this.isolatedMesh = null;
        this.hiddenMeshes.clear();
        this.bodyGender = gender;
        if (gender === 'male') this.activeLayers.delete('deri');
        await this.setActiveLayers(Array.from(this.activeLayers));
        if (this.landmarksVisible) {
            await this.loadSystem('iskelet', this.bodyGender);
            this.buildLandmarksFromSkeleton();
            this.landmarkGroup.visible = true;
        }
        this.setCameraPreset('front');
    }

    setExplode(factor) {
        this.explodeFactor = THREE.MathUtils.clamp(Number(factor) || 0, 0, 1);
        this.applyExplode();
        this.wake(450);
    }

    applyExplode() {
        const scale = this.genderMeta[this.bodyGender]?.scale || 1;
        const invScale = 1 / scale;
        for (const [key, entry] of this.loadedSystems.entries()) {
            if (!key.startsWith(`${this.bodyGender}:`)) continue;
            for (const m of entry.meshes) {
                const base = m.userData.basePos;
                const wc = m.userData.worldCenter;
                if (!base || !wc) continue;
                if (this.explodeFactor <= 0.001) {
                    m.position.copy(base);
                } else {
                    const radial = wc.clone().normalize();
                    const shift = this.explodeFactor * 0.65 * invScale;
                    m.position.set(
                        base.x + radial.x * shift,
                        base.y + radial.y * shift * 0.65,
                        base.z + radial.z * shift
                    );
                }
            }
        }
    }

    setGhostOpacity(opacity) {
        this.ghostOpacity = THREE.MathUtils.clamp(Number(opacity) || 0.16, 0.06, 0.85);
        for (const mat of this.fadedMaterialPool.values()) {
            mat.opacity = this.ghostOpacity;
        }
        this.wake(300);
    }

    setShowCalloutPin(enabled) {
        this.showCalloutPin = !!enabled;
        if (!this.showCalloutPin) this.calloutEl.classList.remove('show');
        this.wake(250);
    }

    saveCurrentView() {
        this.savedView = {
            pos: this.camera.position.clone(),
            target: this.controls.target.clone(),
            explode: this.explodeFactor
        };
        notifyAndroid('onSnapshotCaptured', { ok: true, toastOnly: 'Kamera açısı yer imi kaydedildi' });
    }

    restoreSavedView() {
        if (!this.savedView) {
            notifyAndroid('onSnapshotCaptured', { ok: true, toastOnly: 'Henüz kayıtlı görünüm yok' });
            return;
        }
        this.setExplode(this.savedView.explode);
        this.animateCameraTo(this.savedView.pos, this.savedView.target);
    }

    async revealLocalSupply() {
        if (!this.selectedMesh) return;
        const target = this.selectedMesh;
        this.activeLayers.add('dolasim');
        this.activeLayers.add('sinir');
        await this.loadSystem('dolasim', this.bodyGender);
        await this.loadSystem('sinir', this.bodyGender);
        this.fadeOthersEnabled = true;
        this.applyVisibilityAndStyles();
        this.selectMesh(target, false);
    }

    async startQuiz3D(systemId = 'iskelet') {
        this.stopJointAnimation();
        this.clearSelection();
        this.isolatedMesh = null;
        this.hiddenMeshes.clear();
        this.sliceAxis = 'none';
        this.setExplode(0);
        const layers = systemId === 'kas' ? ['iskelet', 'kas_deep', 'kas_superficial'] : [systemId];
        await this.setActiveLayers(layers);
        const entry = this.loadedSystems.get(`${this.bodyGender}:${systemId}`);
        if (!entry || entry.meshes.length === 0) return;

        const good = entry.meshes.filter((m) => {
            if (!m.visible) return false;
            const p = this.parseName(m.userData.rawName);
            return p.latinBase.length >= 4 && !/phalanx|sesamoid|unnamed/i.test(p.english);
        });
        const pool = good.length >= 6 ? good : entry.meshes.filter((m) => m.visible);
        if (pool.length === 0) return;
        const picked = pool[Math.floor(Math.random() * pool.length)];
        this.quiz3DTarget = picked;
        this.applyVisibilityAndStyles();
        const parsed = this.parseName(picked.userData.rawName);
        notifyAndroid('onQuiz3DPrompt', {
            latinName: parsed.latin,
            englishName: parsed.english,
            side: parsed.side,
            systemId
        });
    }

    evaluateQuiz3DTap(hitMesh) {
        if (!this.quiz3DTarget) return;
        const targetParsed = this.parseName(this.quiz3DTarget.userData.rawName);
        const hitParsed = this.parseName(hitMesh.userData.rawName);
        const isCorrect = hitMesh === this.quiz3DTarget
            || hitParsed.latinBase.toLowerCase() === targetParsed.latinBase.toLowerCase();

        hitMesh.material = isCorrect ? this.quizCorrectMat : this.quizWrongMat;
        if (!isCorrect) this.quiz3DTarget.material = this.quizCorrectMat;
        this.wake(600);
        notifyAndroid('onQuiz3DResult', {
            isCorrect,
            tappedLatin: hitParsed.latin,
            targetLatin: targetParsed.latin
        });
    }

    hintQuiz3D() {
        if (!this.quiz3DTarget) return;
        this.quiz3DTarget.material = this.highlightMat;
        this.focusOnMesh(this.quiz3DTarget);
        this.wake(600);
    }

    stopQuiz3D() {
        this.quiz3DTarget = null;
        this.applyVisibilityAndStyles();
    }

    updateCalloutPin() {
        if (!this.showCalloutPin || !this.selectedMesh || !this.selectedMesh.visible || this.quiz3DTarget) {
            this.calloutEl.classList.remove('show');
            return;
        }
        const box = new THREE.Box3().setFromObject(this.selectedMesh);
        const center = box.getCenter(new THREE.Vector3());
        center.project(this.camera);
        if (center.z > 1) {
            this.calloutEl.classList.remove('show');
            return;
        }
        const x = (center.x * 0.5 + 0.5) * window.innerWidth;
        const y = (-center.y * 0.5 + 0.5) * window.innerHeight;
        const parsed = this.parseName(this.selectedMesh.userData.rawName);
        this.calloutPillEl.textContent = parsed.latin;
        this.calloutEl.style.left = `${x}px`;
        this.calloutEl.style.top = `${y}px`;
        this.calloutEl.classList.add('show');
    }

    pause() { this.paused = true; }
    resume() { this.paused = false; this.wake(500); }
    setPerfOverlay(enabled) { this.perfOverlayEnabled = !!enabled; this.wake(300); }

    setSlicePlane(axis, value) {
        this.sliceAxis = axis || 'none';
        this.sliceValue = THREE.MathUtils.clamp(Number(value), -1, 1);
        this.applyVisibilityAndStyles();
    }

    async focusStructure(systemId, query) {
        const glbSys = glbSystemForLayer(systemId);
        if (glbSys === 'kas') {
            this.activeLayers.add('kas_deep');
            this.activeLayers.add('kas_superficial');
        } else {
            this.activeLayers.add(glbSys);
        }
        const entry = await this.loadSystem(glbSys, this.bodyGender);
        if (!entry) return;
        const q = (query || '').toLowerCase();
        const found = entry.meshes.find((m) => {
            const parsed = this.parseName(m.userData.rawName);
            return parsed.raw.toLowerCase().includes(q)
                || parsed.english.toLowerCase().includes(q)
                || parsed.latin.toLowerCase().includes(q);
        });
        if (found) {
            this.activeLayers.add(found.userData.subLayer);
            this.isolatedMesh = null;
            this.sliceAxis = 'none';
            this.hiddenMeshes.delete(found);
            this.selectMesh(found, true);
        }
    }

    async openAtlasRegion(systemId, keywordRegex, preset) {
        this.stopJointAnimation();
        this.isolatedMesh = null;
        this.sliceAxis = 'none';
        this.hiddenMeshes.clear();
        const layers = new Set(['iskelet']);
        if (systemId === 'kas') {
            layers.add('kas_deep');
            layers.add('kas_superficial');
        } else {
            layers.add(systemId);
        }
        await this.setActiveLayers(Array.from(layers));
        const entry = this.loadedSystems.get(`${this.bodyGender}:${glbSystemForLayer(systemId)}`);

        if (keywordRegex && entry) {
            const re = new RegExp(keywordRegex, 'i');
            const matching = entry.meshes.filter((m) => m.visible && re.test(m.userData.rawName));
            if (matching.length > 0) {
                const box = new THREE.Box3();
                matching.forEach((m) => box.expandByObject(m));
                const center = box.getCenter(new THREE.Vector3());
                const size = box.getSize(new THREE.Vector3());
                const dist = Math.min(Math.max(size.length() * 1.45, 0.75), 3.4);
                this.animateCameraTo(new THREE.Vector3(center.x, center.y + 0.08, center.z + dist), center);
                this.selectMesh(matching[0], false);
                return;
            }
        }
        this.setCameraPreset(preset || 'front');
    }

    isolateSelected() {
        if (!this.selectedMesh) return;
        this.isolatedMesh = this.isolatedMesh === this.selectedMesh ? null : this.selectedMesh;
        this.applyVisibilityAndStyles();
        if (this.isolatedMesh) this.focusOnMesh(this.isolatedMesh);
    }

    toggleFadeOthers() {
        this.fadeOthersEnabled = !this.fadeOthersEnabled;
        this.applyVisibilityAndStyles();
        return this.fadeOthersEnabled;
    }

    hideSelected() {
        if (!this.selectedMesh) return;
        const target = this.selectedMesh;
        this.hiddenMeshes.add(target);
        this.undoStack.push({ type: 'hide', mesh: target });
        this.redoStack.length = 0;
        this.clearSelection();
        this.applyVisibilityAndStyles();
    }

    undo() {
        if (this.drawMode && this.drawingStrokes.length > 0) {
            this.drawingStrokes.pop();
            this.redrawAnnotations();
            return;
        }
        const action = this.undoStack.pop();
        if (!action) return;
        if (action.type === 'hide') {
            this.hiddenMeshes.delete(action.mesh);
            this.redoStack.push(action);
            this.selectMesh(action.mesh, false);
        }
    }

    redo() {
        const action = this.redoStack.pop();
        if (!action) return;
        if (action.type === 'hide') {
            this.hiddenMeshes.add(action.mesh);
            this.undoStack.push(action);
            if (this.selectedMesh === action.mesh) this.clearSelection();
            this.applyVisibilityAndStyles();
        }
    }

    showAll() {
        this.hiddenMeshes.clear();
        this.isolatedMesh = null;
        this.fadeOthersEnabled = false;
        this.sliceAxis = 'none';
        this.explodeFactor = 0;
        this.applyExplode();
        this.undoStack.length = 0;
        this.redoStack.length = 0;
        this.applyVisibilityAndStyles();
    }

    toggleWireframe() { this.wireframeEnabled = !this.wireframeEnabled; this.applyVisibilityAndStyles(); }
    toggleAutoRotate() {
        this.autoRotate = !this.autoRotate;
        this.controls.autoRotate = this.autoRotate;
        this.controls.autoRotateSpeed = 1.4;
        this.wake(600);
    }

    zoomBy(factor) {
        const dir = this.camera.position.clone().sub(this.controls.target);
        const nextLen = THREE.MathUtils.clamp(dir.length() * factor, 0.35, 10.5);
        dir.setLength(nextLen);
        this.animateCameraTo(this.controls.target.clone().add(dir), this.controls.target);
    }

    setCameraPreset(preset) {
        const map = {
            front: [[0, 0.15, 4.3], [0, 0.05, 0]],
            back: [[0, 0.15, -4.3], [0, 0.05, 0]],
            left: [[4.2, 0.15, 0], [0, 0.05, 0]],
            right: [[-4.2, 0.15, 0], [0, 0.05, 0]],
            head: [[0, 1.38, 1.05], [0, 1.32, 0]],
            thorax: [[0, 0.62, 1.65], [0, 0.55, 0]],
            upper_limb: [[0.85, 0.35, 1.8], [0.48, 0.25, 0]],
            lower_limb: [[0.25, -0.82, 2.2], [0.05, -0.85, 0]],
            reset: [[0, 0.15, 4.3], [0, 0.05, 0]]
        };
        const pair = map[preset] || map.front;
        this.animateCameraTo(new THREE.Vector3(...pair[0]), new THREE.Vector3(...pair[1]));
    }

    setDrawMode(enabled, colorHex) {
        this.drawMode = !!enabled;
        if (colorHex) this.drawColor = colorHex;
        this.drawCanvas.classList.toggle('active', this.drawMode);
        this.controls.enabled = !this.drawMode;
    }

    clearDrawing() { this.drawingStrokes.length = 0; this.redrawAnnotations(); }

    captureSnapshot() {
        try {
            this.setDpr(this.maxDpr);
            this.renderer.render(this.scene, this.camera);
            const webglCanvas = this.renderer.domElement;
            const out = document.createElement('canvas');
            out.width = webglCanvas.width;
            out.height = webglCanvas.height;
            const ctx = out.getContext('2d');
            const grad = ctx.createRadialGradient(
                out.width * 0.5, out.height * 0.42, out.width * 0.05,
                out.width * 0.5, out.height * 0.42, out.height * 0.72
            );
            grad.addColorStop(0, '#323a3f');
            grad.addColorStop(0.58, '#1d2226');
            grad.addColorStop(1, '#111417');
            ctx.fillStyle = grad;
            ctx.fillRect(0, 0, out.width, out.height);
            ctx.drawImage(webglCanvas, 0, 0);
            ctx.drawImage(this.drawCanvas, 0, 0, out.width, out.height);
            notifyAndroid('onSnapshotCaptured', { ok: true, dataUrl: out.toDataURL('image/png') });
        } catch (e) {
            notifyAndroid('onSnapshotCaptured', { ok: false });
        }
    }

    buildJointGizmo(type) {
        const root = new THREE.Group();
        const yellowMat = new THREE.MeshStandardMaterial({ color: 0xf5b800, roughness: 0.28, metalness: 0.18 });
        const cyanMat = new THREE.MeshStandardMaterial({ color: 0x22d3ee, roughness: 0.25, metalness: 0.18 });
        const moving = new THREE.Group();
        const makeBox = (sx, sy, sz, mat) => new THREE.Mesh(this.createUnitBoxGeometry(sx, sy, sz), mat);

        if (type === 'hinge') {
            const axis = makeBox(0.14, 0.045, 0.045, yellowMat);
            const post = makeBox(0.042, 0.12, 0.042, yellowMat);
            post.position.set(0, 0.06, 0);
            root.add(axis, post);
            const collar = makeBox(0.09, 0.055, 0.055, cyanMat);
            const arm = makeBox(0.042, 0.14, 0.042, cyanMat);
            arm.position.set(0, -0.08, 0);
            moving.add(collar, arm);
        } else if (type === 'pivot') {
            root.add(makeBox(0.045, 0.16, 0.045, yellowMat));
            const ring = makeBox(0.13, 0.045, 0.065, cyanMat);
            const pointer = makeBox(0.09, 0.03, 0.03, cyanMat);
            pointer.position.set(0.06, 0, 0.03);
            moving.add(ring, pointer);
        } else if (type === 'saddle') {
            const base = makeBox(0.12, 0.05, 0.07, yellowMat);
            const crest = makeBox(0.05, 0.08, 0.07, yellowMat);
            crest.position.set(-0.04, 0, 0);
            root.add(base, crest);
            const rider = makeBox(0.07, 0.055, 0.11, cyanMat);
            const stem = makeBox(0.11, 0.04, 0.04, cyanMat);
            stem.position.set(0.07, 0, 0);
            moving.add(rider, stem);
        } else if (type === 'ball_socket' || type === 'ellipsoid') {
            const cup = makeBox(0.10, 0.08, 0.10, yellowMat);
            cup.position.set(0, 0.05, 0);
            const stem = makeBox(0.045, 0.12, 0.045, yellowMat);
            stem.position.set(0, 0.13, 0);
            root.add(cup, stem);
            const ball = makeBox(0.08, 0.08, 0.08, cyanMat);
            const lever = makeBox(0.045, 0.15, 0.045, cyanMat);
            lever.position.set(0, -0.09, 0);
            moving.add(ball, lever);
        } else {
            const plateA = makeBox(0.13, 0.03, 0.11, yellowMat);
            plateA.position.set(0, 0.02, 0);
            root.add(plateA);
            const plateB = makeBox(0.13, 0.03, 0.11, cyanMat);
            plateB.position.set(0, -0.025, 0);
            moving.add(plateB);
        }
        root.add(moving);
        return { root, moving };
    }

    createUnitBoxGeometry(w, h, d) {
        const hw = w / 2, hh = h / 2, hd = d / 2;
        const positions = new Float32Array([
            -hw,-hh, hd,  hw,-hh, hd,  hw, hh, hd,  -hw,-hh, hd,  hw, hh, hd, -hw, hh, hd,
             hw,-hh,-hd, -hw,-hh,-hd, -hw, hh,-hd,   hw,-hh,-hd, -hw, hh,-hd,  hw, hh,-hd,
            -hw, hh, hd,  hw, hh, hd,  hw, hh,-hd,  -hw, hh, hd,  hw, hh,-hd, -hw, hh,-hd,
            -hw,-hh,-hd,  hw,-hh,-hd,  hw,-hh, hd,  -hw,-hh,-hd,  hw,-hh, hd, -hw,-hh, hd,
             hw,-hh, hd,  hw,-hh,-hd,  hw, hh,-hd,   hw,-hh, hd,  hw, hh,-hd,  hw, hh, hd,
            -hw,-hh,-hd, -hw,-hh, hd, -hw, hh, hd,  -hw,-hh,-hd, -hw, hh, hd, -hw, hh,-hd
        ]);
        const geom = new THREE.BufferGeometry();
        geom.setAttribute('position', new THREE.BufferAttribute(positions, 3));
        geom.computeVertexNormals();
        return geom;
    }

    async setLandmarksVisible(enabled) {
        this.landmarksVisible = !!enabled;
        if (this.landmarksVisible) {
            await this.loadSystem('iskelet', this.bodyGender);
            this.buildLandmarksFromSkeleton();
        }
        this.landmarkGroup.visible = this.landmarksVisible;
        this.wake(350);
    }

    buildLandmarksFromSkeleton() {
        while (this.landmarkGroup.children.length > 0) {
            this.landmarkGroup.remove(this.landmarkGroup.children[0]);
        }
        const entry = this.loadedSystems.get(`${this.bodyGender}:iskelet`);
        if (!entry) return;

        // Anatomical Origo (Red), Insertio (Blue), and Bony Landmarks (Gold) anchored directly onto real bone bounding boxes!
        const specs = [
            { bone: /^Mandible$/i, rel: [0.0, -0.35, 0.35], kind: 'Signum osseum', kindLabel: 'Kemik İşareti', latin: 'Protuberantia mentalis', color: 0xf5b800, detail: 'Mandibula ön orta hattındaki çene çıkıntısı; m. mentalis tutunma bölgesi.' },
            { bone: /^Temporal bone\.r$/i, rel: [0.25, -0.35, -0.15], kind: 'Insertio', kindLabel: 'Kas Bitişi (Insertio)', latin: 'Processus mastoideus', color: 0x3b82f6, detail: 'Insertio: Musculus sternocleidomastoideus (SCM) ve m. splenius capitis tutunma noktası.' },
            { bone: /^Sternum$/i, rel: [0.0, 0.38, 0.25], kind: 'Origo', kindLabel: 'Kas Başlangıcı (Origo)', latin: 'Manubrium sterni', color: 0xef4444, detail: 'Origo: M. sternocleidomastoideus (caput sternale) ve m. pectoralis major.' },
            { bone: /^Clavicle\.r$/i, rel: [-0.35, 0.1, 0.15], kind: 'Origo', kindLabel: 'Kas Başlangıcı (Origo)', latin: 'Extremitas acromialis claviculae', color: 0xef4444, detail: 'Origo: Musculus deltoideus (pars clavicularis) ve Insertio: m. trapezius.' },
            { bone: /^Humerus\.r$/i, rel: [-0.22, 0.12, 0.18], kind: 'Insertio', kindLabel: 'Kas Bitişi (Insertio)', latin: 'Tuberositas deltoidea', color: 0x3b82f6, detail: 'Insertio: Musculus deltoideus humerus cismi dış yüzüne buradan tutunur.' },
            { bone: /^Humerus\.r$/i, rel: [0.18, 0.44, 0.12], kind: 'Insertio', kindLabel: 'Kas Bitişi (Insertio)', latin: 'Tuberculum majus humeri', color: 0x3b82f6, detail: 'Insertio: Rotator manşet kasları (m. supraspinatus, infraspinatus, teres minor).' },
            { bone: /^Scapula\.r$/i, rel: [-0.3, 0.38, 0.22], kind: 'Origo', kindLabel: 'Kas Başlangıcı (Origo)', latin: 'Processus coracoideus', color: 0xef4444, detail: 'Origo: M. biceps brachii (caput breve) ve m. coracobrachialis; Insertio: m. pectoralis minor.' },
            { bone: /^Radius\.r$/i, rel: [0.12, 0.36, 0.2], kind: 'Insertio', kindLabel: 'Kas Bitişi (Insertio)', latin: 'Tuberositas radii', color: 0x3b82f6, detail: 'Insertio: Musculus biceps brachii esas tutunma noktası (güçlü supinasyon).' },
            { bone: /^Femur\.r$/i, rel: [-0.35, 0.4, 0.0], kind: 'Insertio', kindLabel: 'Kas Bitişi (Insertio)', latin: 'Trochanter major femoris', color: 0x3b82f6, detail: 'Insertio: M. gluteus medius, m. gluteus minimus ve m. piriformis.' },
            { bone: /^Tibia\.r$/i, rel: [0.0, 0.38, 0.32], kind: 'Insertio', kindLabel: 'Kas Bitişi (Insertio)', latin: 'Tuberositas tibiae', color: 0x3b82f6, detail: 'Insertio: Musculus quadriceps femoris (ligamentum patellae aracılığıyla).' },
            { bone: /^Patella\.r$/i, rel: [0.0, 0.0, 0.35], kind: 'Signum osseum', kindLabel: 'Sesamoid Kemik', latin: 'Apex & Basis patellae', color: 0xf5b800, detail: 'Vücudun en büyük sesamoid kemiği; quadriceps mekanik kaldıraç kolunu artırır.' }
        ];

        const box = new THREE.Box3();
        const center = new THREE.Vector3();
        const size = new THREE.Vector3();
        const geom = this.createUnitBoxGeometry(0.036, 0.036, 0.036);

        for (const sp of specs) {
            const boneMesh = entry.meshes.find((m) => sp.bone.test(m.userData.rawName));
            if (!boneMesh) continue;
            box.setFromObject(boneMesh);
            box.getCenter(center);
            box.getSize(size);
            const mat = new THREE.MeshStandardMaterial({
                color: sp.color,
                emissive: sp.color,
                emissiveIntensity: 0.35,
                roughness: 0.25,
                metalness: 0.2
            });
            const marker = new THREE.Mesh(geom, mat);
            marker.position.set(
                center.x + size.x * sp.rel[0],
                center.y + size.y * sp.rel[1],
                center.z + size.z * sp.rel[2]
            );
            marker.rotation.set(Math.PI / 4, Math.PI / 4, 0);
            marker.userData = sp;
            this.landmarkGroup.add(marker);
        }
        this.landmarksBuilt = true;
    }

    async startJointAnimation(animId) {
        const cfg = JOINT_ANIMATIONS[animId] || JOINT_ANIMATIONS.hinge;
        this.stopJointAnimation();
        this.sliceAxis = 'none';
        this.explodeFactor = 0;
        this.applyExplode();
        await this.setActiveLayers(['iskelet', 'eklem']);

        const skelEntry = this.loadedSystems.get(`${this.bodyGender}:iskelet`);
        let pivotWorld = new THREE.Vector3(...cfg.anchor);
        const movingMeshes = [];

        // Attach real 3D bone meshes to an anatomical joint pivot for authentic bone motion!
        if (skelEntry) {
            const findOne = (re) => skelEntry.meshes.find((m) => re.test(m.userData.rawName));
            const findAll = (re) => skelEntry.meshes.filter((m) => re.test(m.userData.rawName));
            const box = new THREE.Box3();

            if (animId === 'elevation_depression' || animId === 'protraction_retraction') {
                const mandible = findOne(/^Mandible$/i);
                if (mandible) {
                    box.setFromObject(mandible);
                    // TMJ Condyle pivot: top-back of Mandible!
                    pivotWorld.set((box.min.x + box.max.x) * 0.5, box.max.y - 0.015, box.min.z + 0.015);
                    movingMeshes.push(mandible, ...findAll(/^Lower /i));
                }
            } else if (animId === 'hinge' || animId === 'flexion_extension') {
                const ulna = findOne(/^Ulna\.r$/i);
                if (ulna) {
                    box.setFromObject(ulna);
                    pivotWorld.set((box.min.x + box.max.x) * 0.5, box.max.y - 0.02, (box.min.z + box.max.z) * 0.5);
                    movingMeshes.push(...findAll(/(Radius|Ulna|metacarpal|carpal|finger of hand|scaphoid|lunate|triquetrum|pisiform|trapezium|trapezoid|capitate|hamate).*\.r$/i));
                }
            } else if (animId === 'ball_socket' || animId === 'abduction_adduction') {
                const hum = findOne(/^Humerus\.r$/i);
                if (hum) {
                    box.setFromObject(hum);
                    pivotWorld.set((box.min.x + box.max.x) * 0.5, box.max.y - 0.03, (box.min.z + box.max.z) * 0.5);
                    movingMeshes.push(...findAll(/(Humerus|Radius|Ulna|metacarpal|carpal|finger of hand|scaphoid|lunate|triquetrum|pisiform|trapezium|trapezoid|capitate|hamate).*\.r$/i));
                }
            } else if (animId === 'saddle') {
                const thumbMc = findOne(/^First metacarpal bone\.r$/i);
                if (thumbMc) {
                    box.setFromObject(thumbMc);
                    pivotWorld.set((box.min.x + box.max.x) * 0.5, box.max.y, (box.min.z + box.max.z) * 0.5);
                    movingMeshes.push(...findAll(/(First metacarpal|first finger of hand).*\.r$/i));
                }
            } else if (animId === 'ellipsoid') {
                const wrist = findOne(/^Third metacarpal bone\.r$/i);
                if (wrist) {
                    box.setFromObject(wrist);
                    pivotWorld.set((box.min.x + box.max.x) * 0.5, box.max.y + 0.02, (box.min.z + box.max.z) * 0.5);
                    movingMeshes.push(...findAll(/(metacarpal|carpal|finger of hand|scaphoid|lunate|triquetrum|pisiform|trapezium|trapezoid|capitate|hamate).*\.r$/i));
                }
            } else if (animId === 'pivot') {
                const skull = findOne(/^Frontal bone$/i);
                if (skull) {
                    box.setFromObject(skull);
                    pivotWorld.set((box.min.x + box.max.x) * 0.5, box.min.y - 0.06, box.min.z + 0.02);
                    movingMeshes.push(...findAll(/(Frontal|Parietal|Temporal|Occipital|Sphenoid|Maxilla|Zygomatic|Nasal|Mandible|Upper |Lower )/i));
                }
            } else if (animId === 'plane') {
                const clav = findOne(/^Clavicle\.r$/i);
                if (clav) {
                    box.setFromObject(clav);
                    pivotWorld.set(box.min.x + 0.02, (box.min.y + box.max.y) * 0.5, (box.min.z + box.max.z) * 0.5);
                    movingMeshes.push(clav);
                }
            }
        }

        const uniqueMoving = Array.from(new Set(movingMeshes));
        if (uniqueMoving.length > 0) {
            this.animBonePivot = new THREE.Group();
            this.animBonePivot.position.copy(pivotWorld);
            this.animBonePivotBasePos = pivotWorld.clone();
            this.scene.add(this.animBonePivot);
            this.animBonePivot.updateMatrixWorld(true);
            for (const m of uniqueMoving) {
                this.animBonePivot.attach(m);
                this.animMovedMeshes.push(m);
            }
        }

        // Also show yellow/cyan mechanical joint gizmo for Joint Types (hide gizmo for clean Jaw bone motion!)
        if (animId !== 'elevation_depression' && animId !== 'protraction_retraction') {
            const { root, moving } = this.buildJointGizmo(cfg.type);
            root.position.copy(pivotWorld);
            this.animGroup.add(root);
            this.animMovingPart = moving;
        } else {
            this.animMovingPart = null;
        }

        this.animActiveId = animId;
        this.animType = cfg.type;
        this.animPlaying = true;
        this.animProgress = 0.25;
        this.applyJointPose(this.animProgress);

        const camPos = pivotWorld.clone().add(new THREE.Vector3(...cfg.camOffset));
        this.animateCameraTo(camPos, pivotWorld);
    }

    applyJointPose(t) {
        const phase = Math.sin(t * Math.PI * 2);
        const phase01 = 0.5 - 0.5 * Math.cos(t * Math.PI * 2); // 0 -> 1 -> 0 smooth cycle
        const phase2 = Math.cos(t * Math.PI * 2);

        if (this.animMovingPart) {
            this.animMovingPart.rotation.set(0, 0, 0);
            this.animMovingPart.position.set(0, 0, 0);
            switch (this.animType) {
                case 'hinge': this.animMovingPart.rotation.x = phase * 0.95; break;
                case 'pivot': this.animMovingPart.rotation.y = phase * 1.15; break;
                case 'saddle':
                    this.animMovingPart.rotation.z = phase * 0.55;
                    this.animMovingPart.rotation.y = phase2 * 0.45;
                    break;
                case 'ball_socket':
                    this.animMovingPart.rotation.z = phase * 0.65;
                    this.animMovingPart.rotation.x = phase2 * 0.55;
                    this.animMovingPart.rotation.y = phase * 0.4;
                    break;
                case 'ellipsoid':
                    this.animMovingPart.rotation.z = phase * 0.5;
                    this.animMovingPart.rotation.x = phase2 * 0.35;
                    break;
                case 'plane':
                    this.animMovingPart.position.x = phase * 0.05;
                    this.animMovingPart.position.z = phase2 * 0.03;
                    break;
            }
        }

        // Articulate the REAL 3D bone pivot cleanly!
        if (this.animBonePivot) {
            this.animBonePivot.rotation.set(0, 0, 0);
            if (this.animBonePivotBasePos) this.animBonePivot.position.copy(this.animBonePivotBasePos);
            switch (this.animActiveId) {
                case 'elevation_depression':
                    // Authentic jaw opening (Depressio) & closing (Elevatio)
                    this.animBonePivot.rotation.x = phase01 * 0.46;
                    break;
                case 'protraction_retraction':
                    // Authentic anterior-posterior mandible gliding (Protractio - Retractio)
                    this.animBonePivot.position.z += phase01 * 0.045;
                    this.animBonePivot.rotation.x = phase01 * 0.05;
                    break;
                case 'hinge':
                case 'flexion_extension':
                    this.animBonePivot.rotation.x = -phase01 * 1.35;
                    break;
                case 'ball_socket':
                    this.animBonePivot.rotation.z = -phase01 * 0.85;
                    this.animBonePivot.rotation.x = phase * 0.4;
                    break;
                case 'abduction_adduction':
                    this.animBonePivot.rotation.z = -phase01 * 1.25;
                    break;
                case 'saddle':
                    this.animBonePivot.rotation.z = phase * 0.42;
                    this.animBonePivot.rotation.x = phase2 * 0.28;
                    break;
                case 'ellipsoid':
                    this.animBonePivot.rotation.x = phase * 0.55;
                    this.animBonePivot.rotation.z = phase2 * 0.28;
                    break;
                case 'pivot':
                    this.animBonePivot.rotation.y = phase * 0.58;
                    break;
                case 'plane':
                    this.animBonePivot.rotation.z = phase * 0.14;
                    break;
            }
        }
        this.wake(250);
    }

    setAnimationPlaying(playing) { this.animPlaying = !!playing; this.wake(300); }
    setAnimationProgress(t) { this.animProgress = THREE.MathUtils.clamp(Number(t) || 0, 0, 1); this.applyJointPose(this.animProgress); }

    stopJointAnimation() {
        // Restore every articulated 3D bone cleanly to its exact original parent and resting transform
        if (this.animBonePivot) {
            this.animBonePivot.rotation.set(0, 0, 0);
            if (this.animBonePivotBasePos) this.animBonePivot.position.copy(this.animBonePivotBasePos);
            this.animBonePivot.updateMatrixWorld(true);
            for (const m of this.animMovedMeshes) {
                if (m.userData.origParent) {
                    m.userData.origParent.attach(m);
                    if (m.userData.basePos) m.position.copy(m.userData.basePos);
                    if (m.userData.baseQuat) m.quaternion.copy(m.userData.baseQuat);
                    if (m.userData.baseScale) m.scale.copy(m.userData.baseScale);
                }
            }
            this.scene.remove(this.animBonePivot);
            this.animBonePivot = null;
            this.animBonePivotBasePos = null;
            this.animMovedMeshes = [];
        }
        while (this.animGroup.children.length > 0) this.animGroup.remove(this.animGroup.children[0]);
        this.animActiveId = null;
        this.animMovingPart = null;
        this.animPlaying = false;
        this.wake(300);
    }

    reportPerf(now, sleeping) {
        if (!this.perfOverlayEnabled) return;
        if (now - this.lastPerfSent < 450) return;
        this.lastPerfSent = now;
        notifyAndroid('onPerfStats', {
            fps: sleeping ? 0 : this.lastFps,
            activeMeshes: this.cachedActiveMeshCount,
            pooledMaterials: this.materialPool.size + this.fadedMaterialPool.size + 1,
            dpr: Number(this.currentDpr.toFixed(2)),
            sleeping
        });
    }

    loop(now) {
        requestAnimationFrame(this.loop);
        if (this.paused) return;

        const dtMs = now - this.lastFrameTime;
        const dt = Math.min(dtMs / 1000, 0.05);
        this.lastFrameTime = now;

        const needsContinuous = this.autoRotate
            || (this.animActiveId != null && this.animPlaying)
            || this.camTween != null;

        if (this.controls.update()) this.wake(220);

        if (!needsContinuous && now > this.awakeUntil) {
            if (this.currentDpr !== this.maxDpr) {
                this.setDpr(this.maxDpr);
                this.renderer.render(this.scene, this.camera);
            }
            this.reportPerf(now, true);
            return;
        }

        if (dtMs > 34 && dtMs < 250) {
            this.slowFrames++;
            if (this.slowFrames > 12 && this.currentDpr > 1.0) {
                this.setDpr(Math.max(1.0, this.currentDpr * 0.75));
                this.slowFrames = 0;
            }
        } else {
            this.slowFrames = Math.max(0, this.slowFrames - 1);
        }

        if (this.camTween) {
            const elapsed = now - this.camTween.startTime;
            const rawT = Math.min(elapsed / this.camTween.duration, 1);
            const ease = 1 - Math.pow(1 - rawT, 3);
            this.camera.position.lerpVectors(this.camTween.startPos, this.camTween.endPos, ease);
            this.controls.target.lerpVectors(this.camTween.startTarget, this.camTween.endTarget, ease);
            if (rawT >= 1) this.camTween = null;
        }

        if (this.animActiveId && this.animPlaying) {
            this.animProgress = (this.animProgress + dt * 0.28) % 1.0;
            this.applyJointPose(this.animProgress);
            if (now - this.lastAnimTickSent > 60) {
                this.lastAnimTickSent = now;
                notifyAndroid('onAnimationTick', { progress: this.animProgress });
            }
        }

        this.renderer.render(this.scene, this.camera);
        this.updateCalloutPin();

        this.fpsFrames++;
        if (now - this.fpsWindowStart >= 500) {
            this.lastFps = Math.round((this.fpsFrames * 1000) / (now - this.fpsWindowStart));
            this.fpsFrames = 0;
            this.fpsWindowStart = now;
        }
        this.reportPerf(now, false);
    }
}

window.anatomyEngine = new AnatomyStudioEngine();

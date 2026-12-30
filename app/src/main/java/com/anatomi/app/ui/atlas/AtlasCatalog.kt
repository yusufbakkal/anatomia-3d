package com.anatomi.app.ui.atlas

import androidx.compose.ui.graphics.Color

data class AtlasBrowserCard(
    val id: String,
    val titleLatin: String,
    val titleTr: String,
    val systemId: String,
    val keywordRegex: String = "",
    val cameraPreset: String = "front",
    val accentHex: Color
)

data class AtlasBrowserSection(
    val id: String,
    val titleLatin: String,
    val titleTr: String,
    val accentColor: Color,
    val cards: List<AtlasBrowserCard>
)

data class JointAnimationCard(
    val id: String,
    val category: String,
    val titleLatin: String,
    val titleTr: String,
    val exampleJoint: String,
    val axesInfo: String,
    val accentColor: Color
)

data class SystemLayerOption(
    val id: String,
    val labelTr: String,
    val labelLatin: String,
    val color: Color,
    val femaleOnly: Boolean = false
)

object AtlasCatalog {
    // True medical inside-out dressing order: Bones -> Joints -> Organs -> Vessels -> Nerves -> Lymph -> Deep Muscles -> Superficial Muscles -> Fascia/Membranes -> Skin
    val systemLayers = listOf(
        SystemLayerOption("iskelet", "1. Kemikler", "Systema skeletale", Color(0xFFE6D7B9)),
        SystemLayerOption("eklem", "2. Eklemler", "Articulationes", Color(0xFF9AD0D8)),
        SystemLayerOption("ic-organlar", "3. Organlar", "Visceralia", Color(0xFFC88362)),
        SystemLayerOption("dolasim", "4. Damarlar", "Cardiovasculare", Color(0xFFD43D44)),
        SystemLayerOption("sinir", "5. Sinirler", "Systema nervosum", Color(0xFFEBC049)),
        SystemLayerOption("lenf", "6. Lenf", "Lymphoideum", Color(0xFF59BE68)),
        SystemLayerOption("kas_deep", "7. Derin Kas", "Musculi profundi", Color(0xFF9F342E)),
        SystemLayerOption("kas_superficial", "8. Yüzeyel Kas", "Musculi superficiales", Color(0xFFCC5248)),
        SystemLayerOption("cover", "9. Fasya/Zar", "Fasciae & Membranae", Color(0xFFE3DFD5)),
        SystemLayerOption("deri", "10. Deri", "Integumentum", Color(0xFFD6A489), femaleOnly = true)
    )

    fun layersForGender(gender: String): List<SystemLayerOption> =
        systemLayers.filter { !it.femaleOnly || gender == "female" }

    val browserSections = listOf(
        AtlasBrowserSection(
            id = "bones",
            titleLatin = "OSSA; SYSTEMA SKELETALE",
            titleTr = "Kemikler & İskelet Sistemi",
            accentColor = Color(0xFFE6D7B9),
            cards = listOf(
                AtlasBrowserCard("cranium", "Ossa cranii", "Kafatası kemikleri", "iskelet", "frontal|parietal|temporal|occipital|mandible|maxilla|sphenoid", "head", Color(0xFFE6D7B9)),
                AtlasBrowserCard("trunk_bones", "Ossa trunci", "Gövde, kaburga ve omurga", "iskelet", "sternum|rib|vertebra|sacrum|pelvis|ilium", "thorax", Color(0xFFDCC8A2)),
                AtlasBrowserCard("upper_limb_bones", "Ossa membri superioris", "Üst ekstremite kemikleri", "iskelet", "humerus|radius|ulna|clavicle|scapula|carpal|metacarpal", "upper_limb", Color(0xFFD6BE96)),
                AtlasBrowserCard("lower_limb_bones", "Ossa membri inferioris", "Alt ekstremite kemikleri", "iskelet", "femur|tibia|fibula|patella|tarsal|metatarsal", "lower_limb", Color(0xFFCBB187)),
                AtlasBrowserCard("femur_card", "Femur", "Uyluk kemiği", "iskelet", "femur", "lower_limb", Color(0xFFE8B84B)),
                AtlasBrowserCard("patella_card", "Patella", "Diz kapağı kemiği", "iskelet", "patella", "lower_limb", Color(0xFFE8B84B)),
                AtlasBrowserCard("tibia_card", "Tibia", "Kaval kemiği", "iskelet", "tibia", "lower_limb", Color(0xFFE8B84B)),
                AtlasBrowserCard("fibula_card", "Fibula", "Kamış kemiği", "iskelet", "fibula", "lower_limb", Color(0xFFE8B84B)),
                AtlasBrowserCard("tarsus_card", "Ossa tarsi", "Ayak bileği kemikleri", "iskelet", "talus|calcaneus|navicular|cuboid|cuneiform", "lower_limb", Color(0xFFE8B84B)),
                AtlasBrowserCard("metatarsus_card", "Ossa metatarsi", "Ayak tarağı kemikleri", "iskelet", "metatarsal", "lower_limb", Color(0xFFE8B84B))
            )
        ),
        AtlasBrowserSection(
            id = "joints",
            titleLatin = "ARTICULATIONES; SYSTEMA ARTICULARE",
            titleTr = "Eklemler & Bağlar",
            accentColor = Color(0xFF7FD1DF),
            cards = listOf(
                AtlasBrowserCard("joints_upper", "Articulationes membri superioris", "Omuz, dirsek ve el bağları", "eklem", "shoulder|glenohumeral|elbow|humer|ulnar|radial|carpal", "upper_limb", Color(0xFF7FD1DF)),
                AtlasBrowserCard("joints_lower", "Articulationes membri inferioris", "Kalça, diz ve ayak bağları", "eklem", "hip|cox|knee|cruciate|menisc|patellar|talofibular", "lower_limb", Color(0xFF6BC0CF)),
                AtlasBrowserCard("joints_spine", "Articulationes columnae vertebralis", "Omurga disk ve bağları", "eklem", "intervertebral|longitudinal|flavum|costovertebral", "thorax", Color(0xFF5BB0BF)),
                AtlasBrowserCard("joints_cranium", "Articulatio temporomandibularis", "Çene ve baş-boyun bağları", "eklem", "temporomandibular|atlanto|alar|transverse", "head", Color(0xFF8BDCE8))
            )
        ),
        AtlasBrowserSection(
            id = "muscles",
            titleLatin = "MUSCULI; SYSTEMA MUSCULARE",
            titleTr = "Kaslar & Kas Sistemi",
            accentColor = Color(0xFFD95B52),
            cards = listOf(
                AtlasBrowserCard("m_head_neck", "Musculi capitis et colli", "Baş ve boyun kasları", "kas", "sternocleidomastoid|masseter|temporalis|orbicularis|platysma|trapezius", "head", Color(0xFFD95B52)),
                AtlasBrowserCard("m_trunk", "Musculi trunci", "Gövde, göğüs ve karın kasları", "kas", "pectoralis|rectus abdominis|oblique|latissimus|diaphragm|intercostal", "thorax", Color(0xFFC94B43)),
                AtlasBrowserCard("m_upper", "Musculi membri superioris", "Omuz, kol ve el kasları", "kas", "deltoid|biceps brachii|triceps|brachioradialis|flexor carpi|extensor", "upper_limb", Color(0xFFDF6A61)),
                AtlasBrowserCard("m_lower", "Musculi membri inferioris", "Kalça, uyluk ve bacak kasları", "kas", "gluteus|quadriceps|rectus femoris|sartorius|gastrocnemius|soleus|tibialis", "lower_limb", Color(0xFFB83E37))
            )
        ),
        AtlasBrowserSection(
            id = "vessels",
            titleLatin = "ARTERIAE ET VENAE; CARDIOVASCULARE",
            titleTr = "Kalp, Arterler ve Venler",
            accentColor = Color(0xFFE0484F),
            cards = listOf(
                AtlasBrowserCard("v_heart", "Cor et Aorta", "Kalp ve ana damarlar", "dolasim", "heart|aorta|ventricle|atrium|coronary|vena cava", "thorax", Color(0xFFE0484F)),
                AtlasBrowserCard("v_head", "Arteriae capitis et colli", "Baş ve boyun arterleri", "dolasim", "carotid|vertebral|cerebral|facial|temporal|jugular", "head", Color(0xFFD63D44)),
                AtlasBrowserCard("v_upper", "Arteriae membri superioris", "Üst ekstremite damarları", "dolasim", "subclavian|axillary|brachial|radial|ulnar|palmar", "upper_limb", Color(0xFF3E78C9)),
                AtlasBrowserCard("v_lower", "Arteriae membri inferioris", "Alt ekstremite damarları", "dolasim", "iliac|femoral|popliteal|tibial|fibular|saphenous", "lower_limb", Color(0xFF3E78C9))
            )
        ),
        AtlasBrowserSection(
            id = "nerves",
            titleLatin = "SYSTEMA NERVOSUM",
            titleTr = "Merkezi ve Periferik Sinir Sistemi",
            accentColor = Color(0xFFF0C448),
            cards = listOf(
                AtlasBrowserCard("n_cns", "Encephalon & Medulla spinalis", "Beyin, beyincik ve omurilik", "sinir", "brain|cerebr|cerebell|spinal cord|pons|medulla|gyrus", "head", Color(0xFFF0C448)),
                AtlasBrowserCard("n_cranial", "Nervi craniales (CN I–XII)", "Kraniyal sinirler", "sinir", "vagus|trigeminal|facial nerve|optic|oculomotor|glossopharyng", "head", Color(0xFFE5B438)),
                AtlasBrowserCard("n_upper", "Plexus brachialis — Üst Ekstremite", "Kol ve el periferik sinirleri", "sinir", "brachial plexus|median nerve|ulnar nerve|radial nerve|axillary nerve", "upper_limb", Color(0xFFDDA82A)),
                AtlasBrowserCard("n_lower", "Plexus lumbosacralis — Alt Ekstremite", "Siyatik, femoral ve ayak sinirleri", "sinir", "sciatic|femoral nerve|tibial nerve|fibular nerve|obturator|plantar", "lower_limb", Color(0xFFD49D22))
            )
        ),
        AtlasBrowserSection(
            id = "lymph",
            titleLatin = "SYSTEMA LYMPHOIDEUM",
            titleTr = "Lenfatik Sistem & Lenf Nodları",
            accentColor = Color(0xFF5DC46D),
            cards = listOf(
                AtlasBrowserCard("l_primary", "Organa lymphoidea primaria", "Timus ve birincil lenfoid organlar", "lenf", "thymus|thoracic duct", "thorax", Color(0xFF5DC46D)),
                AtlasBrowserCard("l_secondary", "Organa lymphoidea secundaria", "Dalak ve tonsiller", "lenf", "spleen|tonsil", "thorax", Color(0xFF4BB35B)),
                AtlasBrowserCard("l_head", "Nodi lymphoidei capitis et colli", "Baş ve boyun lenf düğümleri", "lenf", "cervical|submandibular|parotid|occipital|jugular", "head", Color(0xFF6CD17C)),
                AtlasBrowserCard("l_abdomen", "Nodi lymphoidei thoracis et abdominis", "Toraks, abdomen ve pelvis lenf nodları", "lenf", "mediastinal|bronchopulmonary|mesenteric|iliac|inguinal|aortic", "thorax", Color(0xFF45A154))
            )
        ),
        AtlasBrowserSection(
            id = "viscera",
            titleLatin = "SYSTEMATA VISCERALIA",
            titleTr = "Solunum, Sindirim, Üriner & Endokrin",
            accentColor = Color(0xFFD48E65),
            cards = listOf(
                AtlasBrowserCard("vis_resp", "Systema respiratorium", "Trakea, bronşlar ve akciğerler", "ic-organlar", "lung|trachea|bronch|larynx|diaphragm", "thorax", Color(0xFF88C8DA)),
                AtlasBrowserCard("vis_dig", "Systema digestorium", "Karaciğer, mide, pankreas, bağırsaklar", "ic-organlar", "liver|stomach|pancreas|colon|duodenum|intestine|esophagus", "thorax", Color(0xFFD48E65)),
                AtlasBrowserCard("vis_urin", "Systema urinarium", "Böbrekler, üreterler ve mesane", "ic-organlar", "kidney|ureter|bladder|urethra", "thorax", Color(0xFFA9756B)),
                AtlasBrowserCard("vis_endo", "Systema endocrinum", "Tiroid, hipofiz ve adrenal bezler", "ic-organlar", "thyroid|pituitary|adrenal|suprarenal|pineal", "head", Color(0xFF52B8AA))
            )
        )
    )

    val jointAnimations = listOf(
        JointAnimationCard("plane", "EKLEM TİPLERİ", "Articulatio plana", "Düz (Kayma) Eklem", "Art. acromioclavicularis / Ossa carpi", "Çok eksenli kayma hareketi", Color(0xFF22D3EE)),
        JointAnimationCard("pivot", "EKLEM TİPLERİ", "Articulatio trochoidea", "Pivot (Döner) Eklem", "Art. atlantoaxialis mediana (C1–C2)", "Tek eksenli rotasyon", Color(0xFFF5B800)),
        JointAnimationCard("hinge", "EKLEM TİPLERİ", "Ginglymus", "Menteşe Eklem", "Articulatio cubiti (Dirsek)", "Tek eksenli: Flexio – Extensio", Color(0xFF22D3EE)),
        JointAnimationCard("saddle", "EKLEM TİPLERİ", "Articulatio sellaris", "Eyer Eklem", "Art. carpometacarpalis pollicis", "İki eksenli + sirkümdüksiyon", Color(0xFFF5B800)),
        JointAnimationCard("ellipsoid", "EKLEM TİPLERİ", "Articulatio ellipsoidea", "Kondiler / Elipsoid Eklem", "Articulatio radiocarpea (El bileği)", "İki eksenli fleksiyon ve deviasyon", Color(0xFF22D3EE)),
        JointAnimationCard("ball_socket", "EKLEM TİPLERİ", "Articulatio sphaeroidea", "Top ve Soket Eklem", "Articulatio humeri & coxae", "Üç eksenli tam hareket açıklığı", Color(0xFFF5B800)),
        JointAnimationCard("elevation_depression", "EKLEM HAREKETLERİ", "Elevatio – Depressio", "Yükseltme – Alçaltma", "Mandibula & Scapula", "Vertikal düzlemde hareket", Color(0xFF2DD4BF)),
        JointAnimationCard("protraction_retraction", "EKLEM HAREKETLERİ", "Protractio – Retractio", "Öne İtme – Geri Çekme", "Mandibula & Art. temporomandibularis", "Anteroposterior translasyon", Color(0xFF2DD4BF)),
        JointAnimationCard("abduction_adduction", "EKLEM HAREKETLERİ", "Abductio – Adductio", "Uzaklaştırma – Yaklaştırma", "Articulatio humeri (Coronal düzlem)", "Orta hattan uzaklaşma / yaklaşma", Color(0xFF2DD4BF)),
        JointAnimationCard("flexion_extension", "EKLEM HAREKETLERİ", "Flexio – Extensio", "Bükme – Germe", "Articulatio cubiti (Sagittal düzlem)", "Eklem açısının daralması / genişlemesi", Color(0xFF2DD4BF))
    )
}

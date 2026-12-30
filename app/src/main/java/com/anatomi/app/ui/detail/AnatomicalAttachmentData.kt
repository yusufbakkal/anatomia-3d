package com.anatomi.app.ui.detail

data class AnatomicalAttachment(
    val origo: String = "",
    val insertio: String = "",
    val function: String = "",
    val bonyMarkings: String = ""
)

object AnatomicalAttachmentData {
    private val map = mapOf(
        "m_sternocleidomastoideus" to AnatomicalAttachment(
            origo = "Caput sternale: Manubrium sterni ön yüzü • Caput claviculare: Clavicula medial 1/3 üst yüzü",
            insertio = "Processus mastoideus (os temporale) ve linea nuchalis superior lateral yarısı",
            function = "Tek taraflı: başı aynı tarafa eğme, çeneyi karşı tarafa çevirme • Çift taraflı: boyun fleksiyonu"
        ),
        "m_deltoideus" to AnatomicalAttachment(
            origo = "Clavicula lateral 1/3, acromion ve spina scapulae",
            insertio = "Tuberositas deltoidea (humerus lateral şaftı)",
            function = "Pars acromialis: kolun 15°–90° abduksiyonu • Ön lifler: fleksiyon/iç rotasyon • Arka lifler: ekstansiyon/dış rotasyon"
        ),
        "m_biceps_brachii" to AnatomicalAttachment(
            origo = "Caput longum: Tuberculum supraglenoidale • Caput breve: Processus coracoideus",
            insertio = "Tuberositas radii ve aponeurosis musculi bicipitis brachii",
            function = "Ön kolun en güçlü supinatörü; dirsek fleksiyonu ve omuz stabilizasyonu"
        ),
        "m_rectus_abdominis" to AnatomicalAttachment(
            origo = "Symphysis pubica ve crista pubica",
            insertio = "Processus xiphoideus ve 5.–7. kaburga kıkırdakları",
            function = "Gövde fleksiyonu, karın içi basıncını artırma ve pelvisi stabilize etme"
        ),
        "os_frontale" to AnatomicalAttachment(
            bonyMarkings = "Glabella, arcus superciliaris, margo supraorbitalis, foramen/incisura supraorbitalis, sinus frontalis, tuber frontale"
        ),
        "clavicula" to AnatomicalAttachment(
            bonyMarkings = "Extremitas sternalis, extremitas acromialis, tuberculum conoideum, linea trapezoidea, sulcus musculi subclavii"
        ),
        "sternum" to AnatomicalAttachment(
            bonyMarkings = "Incisura jugularis, angulus sterni (Louis açısı — 2. kaburga hizası), manubrium, corpus sterni, processus xiphoideus"
        ),
        "femur" to AnatomicalAttachment(
            bonyMarkings = "Caput femoris, fovea capitis, collum femoris, trochanter major et minor, crista intertrochanterica, linea aspera, condylus medialis et lateralis"
        )
    )

    fun forStructure(id: String): AnatomicalAttachment? = map[id]
}

package com.temizetiket.app.engine

/** Kayıtta açıklama (note) yoksa kategoriye göre dürüst bir yedek açıklama üretir. */
object DisplayNote {
    private val FALLBACK = listOf(
        "emulgator" to "Gıdalarda dokuyu iyileştirmek ve karışımın ayrışmasını önlemek için kullanılan bir emülgatördür; belirlenen kullanım miktarlarında genel olarak güvenli kabul edilir.",
        "kivam arttirici" to "Ürüne kıvam/doku kazandırmak için kullanılan bir katkı maddesidir; genel olarak güvenli kabul edilir ama varlığı ürünün işlenmiş olduğuna dair bir göstergedir.",
        "koruyucu" to "Ürünün raf ömrünü uzatmak için kullanılan bir koruyucudur; izin verilen miktarlarda genel olarak güvenli kabul edilir.",
        "stabilizor" to "Ürünün kıvamını/dokusunu korumak için kullanılan bir stabilizördür, genel olarak güvenli kabul edilir.",
        "kaplama" to "Gıdaların yüzeyini kaplamak/korumak için kullanılan bir maddedir, genel olarak güvenli kabul edilir.",
        "asitlik" to "Ürünün asitlik dengesini ayarlamak için kullanılan bir katkı maddesidir, genel olarak güvenli kabul edilir.",
        "hamur duzenleyici" to "Hamurun işlenme özelliklerini iyileştirmek için kullanılan bir katkı maddesidir.",
        "kopurtucu" to "Ürüne köpük dokusu kazandırmak için kullanılan bir katkı maddesidir.",
        "jellestirici" to "Ürüne jöle kıvamı kazandırmak için kullanılan doğal ya da yarı doğal bir maddedir.",
        "renklendirici" to "Ürüne renk katmak için kullanılan bir renklendiricidir; spesifik türüne göre değerlendirme değişebilir.",
        "gaz" to "Gıda işlemede paketleme ya da karbonatlaşma amacıyla kullanılan bir gazdır, genel olarak güvenli kabul edilir.",
        "meyve" to "Doğal bir meyvedir, katkı maddesi değildir.",
        "sebze" to "Doğal bir sebzedir, katkı maddesi değildir.",
        "tahil" to "Doğal bir tahıl bileşenidir, katkı maddesi değildir.",
        "nisasta" to "Doğal, işlenmemiş bir nişasta türüdür.",
        "baklagil" to "Doğal bir baklagildir, katkı maddesi değildir.",
        "kuruyemis" to "Doğal bir kuruyemiştir; yaygın bir alerjen olduğu için alerjisi olanların dikkat etmesi gerekir.",
        "tohum" to "Doğal bir tohumdur, katkı maddesi değildir.",
        "yag" to "Doğal bir bitkisel ya da hayvansal yağdır.",
        "sut urunu" to "Doğal bir süt ürünüdür.",
        "sut sekeri" to "Sütte doğal olarak bulunan bir şeker türüdür; laktoz intoleransı olanların dikkat etmesi gerekir.",
        "baharat" to "Doğal bir baharat/çeşnidir, katkı maddesi değildir.",
        "bitkisel icecek" to "Bitki kaynaklı, süt yerine tercih edilebilen doğal bir içecektir.",
        "lif" to "Sindirimi destekleyen bir lif kaynağı/katkısıdır; yüksek miktarlarda bazı kişilerde sindirim rahatsızlığına yol açabilir.",
        "protein" to "Yoğunlaştırılmış bir protein kaynağı/katkısıdır; genellikle işlenmiş gıdalarda kullanılır.",
        "tatlandirici" to "Bir tatlandırıcı/şeker formudur; tüketim miktarına dikkat edilmesi önerilir.",
        "aroma" to "Ürüne belirli bir tat/koku katmak için kullanılan bir aroma bileşenidir; ürünün yoğun işlendiğine dair bir göstergedir.",
        "soya urunu" to "Soya kaynaklı doğal bir üründür; soya alerjisi olanların dikkat etmesi gerekir.",
        "karbonhidrat" to "İşlenmiş bir karbonhidrat/dolgu maddesidir.",
        "kabartici" to "Hamurun kabarmasını sağlayan bir maddedir, genel olarak güvenli kabul edilir.",
        "fermantasyon" to "Doğal bir fermantasyon ajanıdır.",
        "temel bilesen" to "Doğal bir gıda bileşenidir, katkı maddesi değildir.",
    )

    fun of(item: Ingredient): String {
        if (!item.note.isNullOrEmpty()) return item.note
        val cat = TrText.normalize(item.cat)
        for ((k, v) in FALLBACK) if (cat.contains(k)) return v
        return if (item.tier == Tier.SAFE) "Doğal/temel bir bileşendir, katkı maddesi değildir."
        else "Bu madde hakkında ayrıntılı notumuz henüz yok; izin verilen kullanım miktarlarına göre değerlendirilir."
    }
}

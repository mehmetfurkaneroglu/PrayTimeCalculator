package com.eroglu.praytimecalculator

import com.google.gson.Gson
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun calculateNextPrayTime(jsonString: String, from: Date): Pair<Date, String>? { // jsonString: assets/vakitler.json dosyasının metin hali / from: kullanıcı tarafından seçilen tarih-saat / Pair<Date, String> → yani hem vakit zamanı hem de vakit adı (örnek: “İkindi”)
    val gson = Gson() // Gson → Google’ın JSON’u Kotlin sınıfına dönüştüren kütüphanesi - Amacı: JSON ↔ Nesne dönüşümünü kolaylaştırmak - Gson kütüphanesi Java ile yazılmış bir kütüphane.
    val prayTimeData = gson.fromJson(jsonString, PrayTimeData::class.java) // Bu JSON metnini al, PrayTimeData tipinde bir nesne haline getir.
    val prayTimes = prayTimeData.data

    // Tarih formatlayıcılar
    val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) // dateFormatter: sadece tarihi işler (“2025-11-12”)
    val dateTimeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) // dateTimeFormatter: tarih + saati işler (“2025-11-12 12:30”)

    // 1. Adım: Dün, Bugün ve Yarın tarihlerini belirle
    val calendar = Calendar.getInstance()
    calendar.time = from

    // Bugün
    val todayStr = dateFormatter.format(calendar.time)

    // Yarın
    calendar.add(Calendar.DATE, 1)
    val tomorrowStr = dateFormatter.format(calendar.time)

    // Dün (Tekrar bugüne dönüp 1 çıkararak)
    calendar.time = from
    calendar.add(Calendar.DATE, -1)
    val yesterdayStr = dateFormatter.format(calendar.time)

    // 2. Adım: Bu 3 günün verisini listeden bul
    val records = listOfNotNull(
        prayTimes.firstOrNull { it.tarih == yesterdayStr },
        prayTimes.firstOrNull { it.tarih == todayStr },
        prayTimes.firstOrNull { it.tarih == tomorrowStr }
    )

    // 3. Adım: Bulunan tüm günlerin vakitlerini "düzeltilmiş" olarak tek bir listeye at
    val combinedEvents = mutableListOf<Pair<String, Date>>()

    for (record in records) {
        combinedEvents.addAll(getCorrectedEventsForDay(record, dateTimeFormatter))
    }

    // 4. Adım: Tüm vakitleri kronolojik olarak sırala
    val sortedEvents = combinedEvents.sortedBy { it.second }

    // 5. Adım: Şu andan (from) sonraki İLK vakti bul
    val nextPrayer = sortedEvents.firstOrNull { it.second.after(from) }

    if (nextPrayer != null) {
        // Pair(Tarih, Vakit İsmi) formatında döndür
        return nextPrayer.second to nextPrayer.first
    }

    return null
}

/**
 * Bir güne ait vakitleri, "Öğle Pivotu" mantığıyla düzelterek (gerekirse gün ekleyip çıkararak) listeler.
 */
private fun getCorrectedEventsForDay(record: PrayTime, formatter: SimpleDateFormat): List<Pair<String, Date>> {
    val events = mutableListOf<Pair<String, Date>>()

    // Referans: O günün Öğle vakti (Tarih atlamaz, güvenli)
    val ogleDate = formatter.parse("${record.tarih} ${record.ogle}") ?: return emptyList()

    // İşlenecek vakitler
    val rawTimes = listOf(
        "İmsak" to record.imsak,
        "Sabah" to record.sabah,
        "Güneş" to record.gunes,
        "Öğle" to record.ogle,
        "İkindi" to record.ikindi,
        "Akşam" to record.aksam,
        "Yatsı" to record.yatsi
    )

    for ((name, timeStr) in rawTimes) {
        if (timeStr.isNotBlank()) {
            // Önce vakti, ait olduğu kaydın tarihiyle (record.tarih) parse et
            val pDate = formatter.parse("${record.tarih} $timeStr") ?: continue

            val cal = Calendar.getInstance()
            cal.time = pDate

            // --- PIVOT MANTIĞI ---
            // Eğer Sabah Grubu (İmsak, Güneş) Öğle'den SONRA ise (örn: 23:04), aslında DÜN'dür.
            if (name in listOf("İmsak", "Sabah", "Güneş")) {
                if (pDate.after(ogleDate)) {
                    cal.add(Calendar.DATE, -1)
                }
            }

            // Eğer Akşam Grubu (Yatsı, Akşam) Öğle'den ÖNCE ise (örn: 00:51), aslında YARIN'dır.
            if (name in listOf("İkindi", "Akşam", "Yatsı")) {
                if (pDate.before(ogleDate)) {
                    cal.add(Calendar.DATE, 1)
                }
            }

            events.add(name to cal.time)
        }
    }
    return events
}
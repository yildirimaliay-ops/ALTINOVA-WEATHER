package com.example.data.model

import kotlin.math.ln

enum class CoatingStatus(val label: String, val shortLabel: String) {
  SUITABLE("UYGUN", "Uygun"),
  CAUTION("RİSKLİ", "Riskli"),
  UNSUITABLE("UYGUN DEĞİL", "Durdur"),
}

enum class CoatingOperation(val label: String) {
  PAINTING("Boya"),
  BLASTING("Raspa"),
}

/** Major marine coating manufacturers with their exact TDS/AG atmospheric wording and mix temp ranges */
enum class CoatingBrand(
  val id: String,
  val displayName: String,
  val shortName: String,
  val mixTempRangeText: String,
  val mixTempMinC: Double,
  val mixTempMaxC: Double,
  val standardRhText: String,
  val sensitiveRhText: String,
  val windApproachNote: String,
) {
  JOTUN(
    id = "jotun",
    displayName = "Jotun",
    shortName = "Jotun",
    mixTempRangeText = "15–25°C",
    mixTempMinC = 15.0,
    mixTempMaxC = 25.0,
    standardRhText = "Epoksi / Zehirli: maks. %85",
    sensitiveRhText = "Su bazlı (Pilot WF): %75 • Nem hassas: %60",
    windApproachNote = "\"Do not apply in high wind conditions\" (ISO 8502-4 referansı)",
  ),
  HEMPEL(
    id = "hempel",
    displayName = "Hempel",
    shortName = "Hempel",
    mixTempRangeText = "20–25°C",
    mixTempMinC = 20.0,
    mixTempMaxC = 25.0,
    standardRhText = "Standart epoksi / Zehirli: maks. %85",
    sensitiveRhText = "Kış epoksi (Hemudur 18500 / Hempaline): %80",
    windApproachNote = "\"Wind loss\" (rüzgar kaybı) & overspray kontrolü sahaya bırakılır",
  ),
  INTERNATIONAL(
    id = "international",
    displayName = "International (AkzoNobel)",
    shortName = "International",
    mixTempRangeText = "21–27°C",
    mixTempMinC = 21.0,
    mixTempMaxC = 27.0,
    standardRhText = "Standart epoksi / Balast: maks. %85",
    sensitiveRhText = "Su bazlı (Intercryl): %70 • Kargo tankı (Interline 9001): %50",
    windApproachNote = "\"Apply in good weather\" & overspray zımpara uyarısı",
  );

  companion object {
    fun fromId(id: String?): CoatingBrand = entries.firstOrNull { it.id == id } ?: JOTUN
  }
}

/** Coating chemistry profiles reflecting exact TDS RH% and temperature limits */
enum class CoatingProfile(
  val id: String,
  val label: String,
  val shortLabel: String,
  val maxRhPercent: Int,
  val minSteelTempC: Double,
  val exampleProducts: String,
  val note: String,
) {
  STANDARD_EPOXY(
    id = "standard_epoxy",
    label = "Standart Epoksi / Balast / Zehirli",
    shortLabel = "Std Epoksi %85",
    maxRhPercent = 85,
    minSteelTempC = 10.0,
    exampleProducts = "Jotamastic 90, Hempadur Quattro, Intershield 300",
    note = "IMO PSPC & 3 marka standart üst nem sınırı %85",
  ),
  WINTER_EPOXY(
    id = "winter_epoxy",
    label = "Kış / Düşük Sıcaklık Epoksisi",
    shortLabel = "Kış Epoksi %80",
    maxRhPercent = 80,
    minSteelTempC = 5.0,
    exampleProducts = "Hempel Hemudur 18500, Hempaline",
    note = "Düşük sıcaklıkta kürlenme; üst nem sınırı %80",
  ),
  WATERBORNE_JOTUN(
    id = "waterborne_jotun",
    label = "Su Bazlı (Jotun Pilot WF)",
    shortLabel = "Su Bazlı %75",
    maxRhPercent = 75,
    minSteelTempC = 10.0,
    exampleProducts = "Jotun Pilot WF",
    note = "Su bazlı kaplama; kuruma için üst nem sınırı %75",
  ),
  WATERBORNE_INTL(
    id = "waterborne_intl",
    label = "Su Bazlı (Intercryl)",
    shortLabel = "Intercryl %70",
    maxRhPercent = 70,
    minSteelTempC = 10.0,
    exampleProducts = "International Intercryl",
    note = "Su bazlı akrilik; üst nem sınırı %70",
  ),
  MOISTURE_SENSITIVE(
    id = "moisture_sensitive",
    label = "Nem Hassas Özel Boya",
    shortLabel = "Nem Hassas %60",
    maxRhPercent = 60,
    minSteelTempC = 10.0,
    exampleProducts = "Jotun yüksek nem hassasiyetli ürünler",
    note = "Yüksek nemde yapışma / kabarcık riski; maks. %60",
  ),
  CARGO_TANK(
    id = "cargo_tank",
    label = "Kimyasal Kargo Tankı",
    shortLabel = "Kargo Tankı %50",
    maxRhPercent = 50,
    minSteelTempC = 15.0,
    exampleProducts = "International Interline 9001",
    note = "Kimyasal dirençli tank kaplaması; kesin sınır %50 RH",
  );

  companion object {
    fun fromId(id: String?): CoatingProfile = entries.firstOrNull { it.id == id } ?: STANDARD_EPOXY
  }
}

/** Field-standard application method wind limits enforced by coating advisors */
enum class CoatingMethod(
  val id: String,
  val label: String,
  val cautionWindKnots: Double,
  val stopWindKnots: Double,
  val fieldNote: String,
) {
  AIRLESS_SPRAY(
    id = "airless",
    label = "Airless Sprey",
    cautionWindKnots = 12.0,
    stopWindKnots = 15.0,
    fieldNote = "15 ktn (~7.5 m/s, 4 Beaufort) üstünde dry-spray ve overspray nedeniyle durdurulur",
  ),
  ROLLER_BRUSH(
    id = "roller",
    label = "Rulo / Fırça",
    cautionWindKnots = 20.0,
    stopWindKnots = 25.0,
    fieldNote = "Toz/raspa yapışmıyorsa 20–25 ktn seviyesine kadar devam edilebilir",
  );

  companion object {
    fun fromId(id: String?): CoatingMethod = entries.firstOrNull { it.id == id } ?: AIRLESS_SPRAY
  }
}

/** Selectable Classification Societies & IMO/IACS authorities enforcing PSPC & ISO 8502-4 rules */
enum class ClassSociety(
  val id: String,
  val organization: String,
  val shortName: String,
  val code: String,
  val maxRhPercent: Int,
  val minDewMarginC: Double,
  val surveyNote: String,
) {
  IMO_PSPC(
    id = "imo",
    organization = "IMO (PSPC)",
    shortName = "IMO PSPC",
    code = "MSC.215(82) & MSC.288(87)",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "Balast ve kargo tanklarında maks. %85 RH ve +3°C çiğ noktası zorunludur.",
  ),
  IACS(
    id = "iacs",
    organization = "IACS",
    shortName = "IACS",
    code = "Rec. 87 / UI SC223 & SC259",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "Yeni inşa ve havuzlamada yüzey hazırlığı, RH ve ΔT kayıt altına alınır.",
  ),
  TURK_LOYDU(
    id = "tl",
    organization = "Türk Loydu (TL)",
    shortName = "Türk Loydu",
    code = "TL Kuralları Kısım A / Bölüm 3",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "IACS üyesi olarak IMO PSPC ve UI SC223 limitlerini (%85 RH, +3°C ΔT) uygular.",
  ),
  DNV(
    id = "dnv",
    organization = "DNV",
    shortName = "DNV",
    code = "DNV-CG-0288",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "Nem, çiğ noktası, boya kalınlığı ve tersane ortam şartları DNV-CG-0288 ile denetlenir.",
  ),
  ABS(
    id = "abs",
    organization = "ABS",
    shortName = "ABS",
    code = "ABS Guidance Notes (303)",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "Boya öncesi kalibre ölçüm cihazlarıyla ortam şartlarının doğrulanması istenir.",
  ),
  LR(
    id = "lr",
    organization = "Lloyd's Register",
    shortName = "LR",
    code = "LR Rules & ShipRight",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "Balast tankları ve dış kaplama sistemlerinde sörvey öncesi ortam uygunluğu şarttır.",
  ),
  BV(
    id = "bv",
    organization = "Bureau Veritas",
    shortName = "BV",
    code = "BV Rule Note NR 530",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "IMO PSPC ve IACS limitleri BV sörveyörleri tarafından NR 530 ile denetlenir.",
  ),
  CLASS_NK(
    id = "classnk",
    organization = "ClassNK",
    shortName = "ClassNK",
    code = "Guidelines for Protective Coatings",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "Koruyucu kaplama ortam kontrolü %85 RH ve +3°C ΔT üzerinden yürütülür.",
  ),
  RINA(
    id = "rina",
    organization = "RINA",
    shortName = "RINA",
    code = "RINA Rules Pt B, Ch 12 & Guides",
    maxRhPercent = 85,
    minDewMarginC = 3.0,
    surveyNote = "Gövde/tank boyamasında atmosferik şartların eksiksiz kaydı talep edilir.",
  );

  companion object {
    fun fromId(id: String?): ClassSociety = entries.firstOrNull { it.id == id } ?: TURK_LOYDU
  }
}

enum class RainRiskLevel {
  CLEAR,
  CAUTION,
  RISK,
}

data class RainExpectationSummary(
  val level: RainRiskLevel,
  val currentRainMm: Double,
  val currentProbabilityPercent: Int,
  val maxProbabilityNext6h: Int,
  val totalRainNext6hMm: Double,
  val firstRainHourLabel: String?,
  val firstRainHoursAhead: Int?,
  val message: String,
)

data class ClassSocietyGuide(
  val organization: String,
  val code: String,
  val scope: String,
)

object CoatingStandardsReference {
  val CLASS_GUIDES: List<ClassSocietyGuide> = listOf(
    ClassSocietyGuide(
      organization = "IMO",
      code = "MSC.215(82) & MSC.288(87)",
      scope = "PSPC (Performance Standard for Protective Coatings): Tüm klasların temel aldığı ana kural. Balast ve kargo tankları için %85 nem ve +3°C çiğ noktası şartı.",
    ),
    ClassSocietyGuide(
      organization = "IACS",
      code = "Rec. 87 / UI SC223 & SC259",
      scope = "Guidelines for Coating Maintenance & Repairs: Yeni inşa ve tersane bakım/havuzlamada boya denetimi, yüzey hazırlığı ve ortam şartları rehberi.",
    ),
    ClassSocietyGuide(
      organization = "DNV",
      code = "DNV-CG-0288",
      scope = "Corrosion Protection of Ships: Nem, çiğ noktası, yüzey hazırlığı, boya kalınlığı ve tersane uygulama şartlarını detaylandıran klas rehberi.",
    ),
    ClassSocietyGuide(
      organization = "ABS",
      code = "ABS Guidance Notes (303)",
      scope = "Application and Inspection of Marine Coating Systems: Boya öncesi ortam ölçümleri, ekipman kalibrasyonu ve uygulama kontrolleri.",
    ),
    ClassSocietyGuide(
      organization = "Lloyd's Register (LR)",
      code = "LR Rules & ShipRight",
      scope = "Assessment of Coating Systems: Balast tankları ve dış kaplama sistemlerinin onay ve sörvey (denetim) prosedürleri.",
    ),
    ClassSocietyGuide(
      organization = "Bureau Veritas (BV)",
      code = "BV Rule Note NR 530",
      scope = "Coating Performance Standard: IMO PSPC ve IACS kurallarının BV sörveyörlerince sahada nasıl denetleneceğini belirler.",
    ),
    ClassSocietyGuide(
      organization = "ClassNK",
      code = "Guidelines for Protective Coatings",
      scope = "Yeni inşa ve onarım gemilerinde koruyucu kaplama standartları ve ortam kontrol rehberi.",
    ),
    ClassSocietyGuide(
      organization = "RINA",
      code = "RINA Rules Pt B, Ch 12 & Guides",
      scope = "Protection of Hull Structures: Gövde ve tank boyama standartları, yüzey hazırlığı ve atmosferik şartların kaydı.",
    ),
    ClassSocietyGuide(
      organization = "Türk Loydu (TL)",
      code = "TL Kuralları Kısım A / Bölüm 3",
      scope = "Korozyondan Koruma ve Boya Uygulamaları: IACS üyesi olarak IMO PSPC ve IACS UI SC223 standartlarını doğrudan uygular.",
    ),
  )
}

data class CoatingCheckItem(
  val title: String,
  val valueText: String,
  val targetText: String,
  val status: CoatingStatus,
  val note: String,
)

data class HourlyCoatingEval(
  val point: HourlyWindPoint,
  val airTempC: Double,
  val steelTempC: Double,
  val humidityPercent: Int,
  val dewPointC: Double,
  val dewPointDeltaC: Double,
  val paintingStatus: CoatingStatus,
  val blastingStatus: CoatingStatus,
  val paintingReasons: List<String>,
  val blastingReasons: List<String>,
  val checksForPainting: List<CoatingCheckItem>,
  val checksForBlasting: List<CoatingCheckItem>,
) {
  fun statusFor(op: CoatingOperation): CoatingStatus =
    if (op == CoatingOperation.PAINTING) paintingStatus else blastingStatus

  fun reasonsFor(op: CoatingOperation): List<String> =
    if (op == CoatingOperation.PAINTING) paintingReasons else blastingReasons

  fun checksFor(op: CoatingOperation): List<CoatingCheckItem> =
    if (op == CoatingOperation.PAINTING) checksForPainting else checksForBlasting
}

data class CoatingWindow(
  val operation: CoatingOperation,
  val startHour: String,
  val startDay: String,
  val endHour: String,
  val hoursCount: Int,
  val startsNow: Boolean,
)

data class UpcomingCoatingRisk(
  val stationName: String,
  val operation: CoatingOperation,
  val hourLabel: String,
  val isoTime: String,
  val hoursAhead: Int,
  val status: CoatingStatus,
  val primaryReason: String,
)

data class CoatingAnalysis(
  val station: ShipyardStation,
  val brand: CoatingBrand,
  val profile: CoatingProfile,
  val method: CoatingMethod,
  val classSociety: ClassSociety,
  val effectiveMaxRhPercent: Int,
  val effectiveMinDewMarginC: Double,
  val steelTempOffsetC: Double,
  val rainExpectation: RainExpectationSummary,
  val current: HourlyCoatingEval,
  val hourly: List<HourlyCoatingEval>,
  val bestPaintWindow: CoatingWindow?,
  val bestBlastWindow: CoatingWindow?,
  val paintWindows: List<CoatingWindow>,
  val blastWindows: List<CoatingWindow>,
  val upcomingPaintRisk: UpcomingCoatingRisk?,
  val upcomingBlastRisk: UpcomingCoatingRisk?,
) {
  fun bestWindowFor(op: CoatingOperation): CoatingWindow? =
    if (op == CoatingOperation.PAINTING) bestPaintWindow else bestBlastWindow

  fun windowsFor(op: CoatingOperation): List<CoatingWindow> =
    if (op == CoatingOperation.PAINTING) paintWindows else blastWindows

  fun upcomingRiskFor(op: CoatingOperation): UpcomingCoatingRisk? =
    if (op == CoatingOperation.PAINTING) upcomingPaintRisk else upcomingBlastRisk

  /** Overall verdict factoring current evaluation AND 6-hour rain curing window */
  fun overallStatusFor(op: CoatingOperation): CoatingStatus {
    val base = current.statusFor(op)
    return when {
      base == CoatingStatus.UNSUITABLE -> CoatingStatus.UNSUITABLE
      rainExpectation.level == RainRiskLevel.RISK -> CoatingStatus.UNSUITABLE
      base == CoatingStatus.CAUTION -> CoatingStatus.CAUTION
      rainExpectation.level == RainRiskLevel.CAUTION -> CoatingStatus.CAUTION
      else -> CoatingStatus.SUITABLE
    }
  }
}

/**
 * Ship painting & abrasive blasting (raspa) evaluator grounded in:
 * - Jotun / Hempel / International (AkzoNobel) TDS & AG atmospheric limits
 * - IMO PSPC (MSC.215(82) & MSC.288(87)), IACS Rec.87/UI SC223, ISO 8502-4 & Türk Loydu rules
 * - Field Coating Advisor wind limits: Airless Spray stop > 15 ktn (4 Bft); Roller/Brush up to 20–25 ktn
 */
object CoatingEvaluator {

  /** Magnus-Tetens dew point approximation (°C) when API dew_point_2m is absent */
  fun calculateDewPointC(tempC: Double, humidityPercent: Int): Double {
    val rh = humidityPercent.coerceIn(1, 100) / 100.0
    val a = 17.625
    val b = 243.04
    val alpha = ln(rh) + (a * tempC) / (b + tempC)
    return (b * alpha) / (a - alpha)
  }

  private fun worstStatus(vararg statuses: CoatingStatus): CoatingStatus {
    return when {
      statuses.any { it == CoatingStatus.UNSUITABLE } -> CoatingStatus.UNSUITABLE
      statuses.any { it == CoatingStatus.CAUTION } -> CoatingStatus.CAUTION
      else -> CoatingStatus.SUITABLE
    }
  }

  fun evaluatePoint(
    point: HourlyWindPoint,
    fallbackTempC: Double,
    fallbackHumidity: Int,
    fallbackDewPointC: Double?,
    steelTempOffsetC: Double,
    brand: CoatingBrand = CoatingBrand.JOTUN,
    profile: CoatingProfile = CoatingProfile.STANDARD_EPOXY,
    method: CoatingMethod = CoatingMethod.AIRLESS_SPRAY,
    classSociety: ClassSociety = ClassSociety.TURK_LOYDU,
  ): HourlyCoatingEval {
    val airTemp = point.temperatureC ?: fallbackTempC
    val humidity = (point.humidityPercent ?: fallbackHumidity).coerceIn(1, 100)
    val dewPoint = point.dewPointC ?: fallbackDewPointC ?: calculateDewPointC(airTemp, humidity)
    val steelTemp = airTemp + steelTempOffsetC
    val deltaT = steelTemp - dewPoint

    val minDewMargin = maxOf(3.0, classSociety.minDewMarginC)
    // 1. Dew point margin (stricter of ISO 8502-4 and selected Class Society)
    val dpStatus = when {
      deltaT >= minDewMargin -> CoatingStatus.SUITABLE
      deltaT >= (minDewMargin - 1.5).coerceAtLeast(1.0) -> CoatingStatus.CAUTION
      else -> CoatingStatus.UNSUITABLE
    }
    val dpNote = when (dpStatus) {
      CoatingStatus.SUITABLE -> "${classSociety.shortName} & ISO 8502-4 uyumlu (yoğuşma riski yok)"
      CoatingStatus.CAUTION -> "Sınırda yoğuşma riski; kızılötesi ölçümle teyit edin"
      CoatingStatus.UNSUITABLE -> "Sac, çiğ noktasından +${format1(minDewMargin)}°C yüksek değil (${classSociety.shortName} engel)!"
    }

    // 2. Relative Humidity — enforces the STRICTER of selected TDS profile and Class Society!
    val maxRh = minOf(profile.maxRhPercent, classSociety.maxRhPercent)
    val cautionRh = (maxRh - 5).coerceAtLeast(35)
    val rhStatus = when {
      humidity > maxRh -> CoatingStatus.UNSUITABLE
      humidity > cautionRh -> CoatingStatus.CAUTION
      else -> CoatingStatus.SUITABLE
    }
    val rhNote = when (rhStatus) {
      CoatingStatus.SUITABLE -> "${brand.shortName} / ${classSociety.shortName} için güvenli nem (%$maxRh limiti)"
      CoatingStatus.CAUTION -> "%$maxRh sınırına yakın; yüzey ve nem takibi yapın"
      CoatingStatus.UNSUITABLE -> "${profile.shortLabel} / ${classSociety.shortName} (%$maxRh) aşıldı — durdurun!"
    }

    // 3. Precipitation
    val rainStatus = when {
      point.precipitationMm >= 0.1 || point.rainProbabilityPercent >= 60 -> CoatingStatus.UNSUITABLE
      point.rainProbabilityPercent >= 30 -> CoatingStatus.CAUTION
      else -> CoatingStatus.SUITABLE
    }
    val rainNote = when (rainStatus) {
      CoatingStatus.SUITABLE -> "Yağış beklenmiyor"
      CoatingStatus.CAUTION -> "Olası yağış (%${point.rainProbabilityPercent}) — koruma örtüsü hazırlayın"
      CoatingStatus.UNSUITABLE -> "Aktif / yüksek yağış riski — açık işi durdurun"
    }

    // 4. Steel Temperature + Mix Temperature Guidance
    val minSteel = profile.minSteelTempC
    val tempStatus = when {
      steelTemp in minSteel..35.0 -> CoatingStatus.SUITABLE
      steelTemp in (minSteel - 5.0)..40.0 -> CoatingStatus.CAUTION
      else -> CoatingStatus.UNSUITABLE
    }
    val tempNote = when {
      steelTemp < minSteel - 5.0 -> "Sac çok soğuk — kürlenme durur"
      steelTemp < minSteel -> "Düşük sıcaklık — ${brand.shortName} kış sertleştiricisi gerekir"
      steelTemp > 40.0 -> "Sac çok sıcak — solvent kabarcığı riski"
      steelTemp > 35.0 -> "Yüksek sıcaklık — hızlı kuruma / portakal kabuğu riski"
      else -> "Sac uygun • Boya karışım hedefi (${brand.shortName}): ${brand.mixTempRangeText}"
    }

    // 5. Wind — Field Coating Advisor rules (Airless Spray vs Roller/Brush vs Blasting)
    val effectiveWind = maxOf(point.speedKnots, point.gustKnots * 0.85)
    val paintWindStatus = when {
      effectiveWind > method.stopWindKnots -> CoatingStatus.UNSUITABLE
      effectiveWind > method.cautionWindKnots -> CoatingStatus.CAUTION
      else -> CoatingStatus.SUITABLE
    }
    val paintWindNote = when (paintWindStatus) {
      CoatingStatus.SUITABLE -> if (method == CoatingMethod.AIRLESS_SPRAY) {
        "Airless sprey için uygun (15 ktn / 4 Beaufort altı)"
      } else {
        "Rulo/fırça için uygun (toz & raspa kalıntısı yoksa)"
      }
      CoatingStatus.CAUTION -> if (method == CoatingMethod.AIRLESS_SPRAY) {
        "15 ktn sınırına yakın — dry-spray ve overspray riski!"
      } else {
        "20–25 ktn bandı — toz ve raspa yapışmasına dikkat!"
      }
      CoatingStatus.UNSUITABLE -> if (method == CoatingMethod.AIRLESS_SPRAY) {
        "15 ktn (7.5 m/s) üstü — sprey durdurulmalı (rulo/fırça düşünün)"
      } else {
        "25 ktn üstü — açık rulo/fırça uygulaması durdurulmalı"
      }
    }

    val blastWindStatus = when {
      effectiveWind <= 12.0 -> CoatingStatus.SUITABLE
      effectiveWind <= 18.0 -> CoatingStatus.CAUTION
      else -> CoatingStatus.UNSUITABLE
    }
    val blastWindNote = when (blastWindStatus) {
      CoatingStatus.SUITABLE -> "Açık kumlama / raspa için uygun"
      CoatingStatus.CAUTION -> "Yoğun toz dağılımı — perdeleme ve yaş boyadan uzak tutun"
      CoatingStatus.UNSUITABLE -> "Aşırı rüzgar — açık raspa durdurulmalı"
    }

    val fmtDelta = format1(deltaT)
    val fmtSteel = format1(steelTemp)
    val fmtDew = format1(dewPoint)
    val fmtWind = format1(point.speedKnots)
    val fmtGust = format1(point.gustKnots)
    val fmtRain = format1(point.precipitationMm)

    val dpCheck = CoatingCheckItem(
      title = "Çiğ Noktası Farkı (ΔT)",
      valueText = "${fmtDelta}°C",
      targetText = "≥ +3.0°C (Sac ${fmtSteel}° / Çiğ ${fmtDew}°)",
      status = dpStatus,
      note = dpNote,
    )
    val rhCheck = CoatingCheckItem(
      title = "Bağıl Nem (${profile.shortLabel})",
      valueText = "%$humidity",
      targetText = "≤ %$maxRh (Uyarı >%$cautionRh)",
      status = rhStatus,
      note = rhNote,
    )
    val rainCheck = CoatingCheckItem(
      title = "Yağış Riski",
      valueText = if (point.precipitationMm > 0.0) "$fmtRain mm" else "%${point.rainProbabilityPercent}",
      targetText = "0 mm / <%30",
      status = rainStatus,
      note = rainNote,
    )
    val tempCheck = CoatingCheckItem(
      title = "Sac / Boya Sıcaklığı",
      valueText = "${fmtSteel}°C",
      targetText = "Sac ${minSteel.toInt()}–35°C • Karışım ${brand.mixTempRangeText}",
      status = tempStatus,
      note = tempNote,
    )
    val paintWindCheck = CoatingCheckItem(
      title = "Rüzgar (${method.label})",
      valueText = "$fmtWind ktn",
      targetText = "≤ ${method.cautionWindKnots.toInt()} ktn (Kesin ≤${method.stopWindKnots.toInt()} • hamle $fmtGust)",
      status = paintWindStatus,
      note = paintWindNote,
    )
    val blastWindCheck = CoatingCheckItem(
      title = "Rüzgar (Raspa)",
      valueText = "$fmtWind ktn",
      targetText = "≤ 12 ktn (Kesin ≤18 • hamle $fmtGust)",
      status = blastWindStatus,
      note = blastWindNote,
    )

    val paintChecks = listOf(dpCheck, rhCheck, paintWindCheck, rainCheck, tempCheck)
    val blastChecks = listOf(dpCheck, rhCheck, blastWindCheck, rainCheck, tempCheck)

    val paintStatus = worstStatus(dpStatus, rhStatus, rainStatus, tempStatus, paintWindStatus)
    val blastStatus = worstStatus(dpStatus, rhStatus, rainStatus, tempStatus, blastWindStatus)

    val paintReasons = paintChecks.filter { it.status != CoatingStatus.SUITABLE }.map { reasonShort(it) }
    val blastReasons = blastChecks.filter { it.status != CoatingStatus.SUITABLE }.map { reasonShort(it) }

    return HourlyCoatingEval(
      point = point,
      airTempC = airTemp,
      steelTempC = steelTemp,
      humidityPercent = humidity,
      dewPointC = dewPoint,
      dewPointDeltaC = deltaT,
      paintingStatus = paintStatus,
      blastingStatus = blastStatus,
      paintingReasons = paintReasons,
      blastingReasons = blastReasons,
      checksForPainting = paintChecks,
      checksForBlasting = blastChecks,
    )
  }

  private fun reasonShort(item: CoatingCheckItem): String = when {
    item.title.startsWith("Çiğ") -> "ΔT düşük (${item.valueText})"
    item.title.startsWith("Bağıl") -> "Nem yüksek (${item.valueText})"
    item.title.startsWith("Yağış") -> "Yağış riski (${item.valueText})"
    item.title.startsWith("Sac") -> "Sac sıcaklığı (${item.valueText})"
    else -> "Rüzgar (${item.valueText})"
  }

  fun analyze(
    reading: WindReading,
    steelTempOffsetC: Double = 0.0,
    brand: CoatingBrand = CoatingBrand.JOTUN,
    profile: CoatingProfile = CoatingProfile.STANDARD_EPOXY,
    method: CoatingMethod = CoatingMethod.AIRLESS_SPRAY,
    classSociety: ClassSociety = ClassSociety.TURK_LOYDU,
  ): CoatingAnalysis {
    val currentPoint = HourlyWindPoint(
      isoTime = reading.updatedAtIso,
      hourLabel = WindRoseUtils.formatClockFromIso(reading.updatedAtIso),
      dayLabel = "Şimdi",
      speedKnots = reading.speedKnots,
      directionDegrees = reading.directionDegrees,
      gustKnots = reading.gustKnots,
      precipitationMm = reading.precipitationMm,
      rainProbabilityPercent = reading.rainProbabilityPercent,
      temperatureC = reading.temperatureC,
      humidityPercent = reading.humidityPercent,
      dewPointC = reading.dewPointC,
    )
    val currentEval = evaluatePoint(
      point = currentPoint,
      fallbackTempC = reading.temperatureC,
      fallbackHumidity = reading.humidityPercent,
      fallbackDewPointC = reading.dewPointC,
      steelTempOffsetC = steelTempOffsetC,
      brand = brand,
      profile = profile,
      method = method,
      classSociety = classSociety,
    )

    val hourlyEvals = reading.hourlyForecast.map { pt ->
      evaluatePoint(
        point = pt,
        fallbackTempC = reading.temperatureC,
        fallbackHumidity = reading.humidityPercent,
        fallbackDewPointC = reading.dewPointC,
        steelTempOffsetC = steelTempOffsetC,
        brand = brand,
        profile = profile,
        method = method,
        classSociety = classSociety,
      )
    }

    val rainExpectation = evaluateRainNext6Hours(currentPoint, reading.hourlyForecast)
    val paintWindows = findSuitableWindows(hourlyEvals, CoatingOperation.PAINTING)
    val blastWindows = findSuitableWindows(hourlyEvals, CoatingOperation.BLASTING)

    val paintRisk = findUpcomingRisk(reading.station.name, hourlyEvals, CoatingOperation.PAINTING)
    val blastRisk = findUpcomingRisk(reading.station.name, hourlyEvals, CoatingOperation.BLASTING)

    return CoatingAnalysis(
      station = reading.station,
      brand = brand,
      profile = profile,
      method = method,
      classSociety = classSociety,
      effectiveMaxRhPercent = minOf(profile.maxRhPercent, classSociety.maxRhPercent),
      effectiveMinDewMarginC = maxOf(3.0, classSociety.minDewMarginC),
      steelTempOffsetC = steelTempOffsetC,
      rainExpectation = rainExpectation,
      current = currentEval,
      hourly = hourlyEvals,
      bestPaintWindow = paintWindows.maxByOrNull { it.hoursCount },
      bestBlastWindow = blastWindows.maxByOrNull { it.hoursCount },
      paintWindows = paintWindows,
      blastWindows = blastWindows,
      upcomingPaintRisk = paintRisk,
      upcomingBlastRisk = blastRisk,
    )
  }

  /** Checks active rain AND the next 6 hours (typical tack-free / curing window) for wet-film damage risk */
  private fun evaluateRainNext6Hours(
    current: HourlyWindPoint,
    hourly: List<HourlyWindPoint>,
  ): RainExpectationSummary {
    val window = hourly.take(7) // index 0 = current hour, 1..6 = next 6 hours
    val maxProb = maxOf(current.rainProbabilityPercent, window.maxOfOrNull { it.rainProbabilityPercent } ?: 0)
    val totalMm = window.sumOf { it.precipitationMm }
    val firstRiskIdx = window.indexOfFirst { it.precipitationMm >= 0.1 || it.rainProbabilityPercent >= 60 }
    val firstCautionIdx = window.indexOfFirst { it.rainProbabilityPercent >= 30 }

    val activeNow = current.precipitationMm >= 0.1 || current.rainProbabilityPercent >= 60
    val soonRisk = firstRiskIdx in 1..3
    val laterRisk = firstRiskIdx in 4..6

    return when {
      activeNow -> RainExpectationSummary(
        level = RainRiskLevel.RISK,
        currentRainMm = current.precipitationMm,
        currentProbabilityPercent = current.rainProbabilityPercent,
        maxProbabilityNext6h = maxProb,
        totalRainNext6hMm = totalMm,
        firstRainHourLabel = "Şimdi",
        firstRainHoursAhead = 0,
        message = "Şu an yağış / yüksek yağmur riski var (${format1(current.precipitationMm)} mm, %${current.rainProbabilityPercent}). Boya ve açık raspa yapılmamalı.",
      )
      soonRisk -> {
        val pt = window[firstRiskIdx]
        RainExpectationSummary(
          level = RainRiskLevel.RISK,
          currentRainMm = current.precipitationMm,
          currentProbabilityPercent = current.rainProbabilityPercent,
          maxProbabilityNext6h = maxProb,
          totalRainNext6hMm = totalMm,
          firstRainHourLabel = pt.hourLabel,
          firstRainHoursAhead = firstRiskIdx,
          message = "Şimdi kuru ancak $firstRiskIdx sa sonra (${pt.hourLabel}) yağmur bekleniyor (%${pt.rainProbabilityPercent}, ${format1(pt.precipitationMm)} mm). Boya kurumadan ıslanır — başlatmayın!",
        )
      }
      laterRisk -> {
        val pt = window[firstRiskIdx]
        RainExpectationSummary(
          level = RainRiskLevel.CAUTION,
          currentRainMm = current.precipitationMm,
          currentProbabilityPercent = current.rainProbabilityPercent,
          maxProbabilityNext6h = maxProb,
          totalRainNext6hMm = totalMm,
          firstRainHourLabel = pt.hourLabel,
          firstRainHoursAhead = firstRiskIdx,
          message = "$firstRiskIdx sa sonra (${pt.hourLabel}) yağmur bekleniyor (%${pt.rainProbabilityPercent}). Kısa kuruma süreli işler veya örtü planlayın.",
        )
      }
      firstCautionIdx >= 0 -> {
        val pt = window[firstCautionIdx]
        RainExpectationSummary(
          level = RainRiskLevel.CAUTION,
          currentRainMm = current.precipitationMm,
          currentProbabilityPercent = current.rainProbabilityPercent,
          maxProbabilityNext6h = maxProb,
          totalRainNext6hMm = totalMm,
          firstRainHourLabel = pt.hourLabel,
          firstRainHoursAhead = firstCautionIdx,
          message = "Önümüzdeki 6 saatte düşük-orta yağış ihtimali (en yüksek %$maxProb, ~${pt.hourLabel}). Koruma örtüsü hazır bulundurun.",
        )
      }
      else -> RainExpectationSummary(
        level = RainRiskLevel.CLEAR,
        currentRainMm = current.precipitationMm,
        currentProbabilityPercent = current.rainProbabilityPercent,
        maxProbabilityNext6h = maxProb,
        totalRainNext6hMm = totalMm,
        firstRainHourLabel = null,
        firstRainHoursAhead = null,
        message = "Önümüzdeki 6 saat yağış beklenmiyor (maks. %$maxProb, 0.0 mm). Boya kuruma penceresi güvende.",
      )
    }
  }

  private fun findSuitableWindows(
    evals: List<HourlyCoatingEval>,
    op: CoatingOperation,
  ): List<CoatingWindow> {
    if (evals.isEmpty()) return emptyList()
    val windows = mutableListOf<CoatingWindow>()
    var startIdx = -1
    for (i in evals.indices) {
      val ok = evals[i].statusFor(op) == CoatingStatus.SUITABLE
      if (ok && startIdx == -1) {
        startIdx = i
      } else if (!ok && startIdx != -1) {
        windows.add(buildWindow(evals, startIdx, i - 1, op))
        startIdx = -1
      }
    }
    if (startIdx != -1) {
      windows.add(buildWindow(evals, startIdx, evals.lastIndex, op))
    }
    return windows
  }

  private fun buildWindow(
    evals: List<HourlyCoatingEval>,
    startIdx: Int,
    endIdx: Int,
    op: CoatingOperation,
  ): CoatingWindow {
    val start = evals[startIdx]
    val end = evals[endIdx]
    val hours = endIdx - startIdx + 1
    val endLabel = if (endIdx + 1 < evals.size) evals[endIdx + 1].point.hourLabel else end.point.hourLabel
    return CoatingWindow(
      operation = op,
      startHour = start.point.hourLabel,
      startDay = start.point.dayLabel,
      endHour = endLabel,
      hoursCount = hours,
      startsNow = startIdx == 0,
    )
  }

  private fun findUpcomingRisk(
    stationName: String,
    evals: List<HourlyCoatingEval>,
    op: CoatingOperation,
    minLeadHours: Int = 1,
    maxLeadHours: Int = 4,
  ): UpcomingCoatingRisk? {
    if (evals.size <= minLeadHours) return null
    val upper = minOf(maxLeadHours, evals.lastIndex)
    for (h in minLeadHours..upper) {
      val ev = evals[h]
      val st = ev.statusFor(op)
      if (st == CoatingStatus.UNSUITABLE) {
        return UpcomingCoatingRisk(
          stationName = stationName,
          operation = op,
          hourLabel = ev.point.hourLabel,
          isoTime = ev.point.isoTime,
          hoursAhead = h,
          status = st,
          primaryReason = ev.reasonsFor(op).firstOrNull() ?: "Koşullar uygun değil",
        )
      }
    }
    return null
  }

  private fun format1(v: Double): String = String.format(java.util.Locale.US, "%.1f", v)
}

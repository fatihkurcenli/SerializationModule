import AppKit
import Foundation

// Run from the project root: swift docs/tools/generate-comparison-graphics.swift
let root = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
let output = root.appendingPathComponent("docs/images/comparison")
try FileManager.default.createDirectory(at: output, withIntermediateDirectories: true)

let width = 1600
let height = 900
let margin: CGFloat = 96
let contentWidth = CGFloat(width) - 2 * margin

func color(_ rgb: UInt32) -> NSColor {
    NSColor(
        srgbRed: CGFloat((rgb >> 16) & 255) / 255,
        green: CGFloat((rgb >> 8) & 255) / 255,
        blue: CGFloat(rgb & 255) / 255,
        alpha: 1
    )
}

let ink = color(0x18222C)
let muted = color(0x465462)
let line = color(0xCED6DB)
let paper = color(0xF0F3F5)
let blue = color(0x005A73)
var overflow: [String] = []
let pdfDirectory = root.appendingPathComponent("output/pdf")
try FileManager.default.createDirectory(at: pdfDirectory, withIntermediateDirectories: true)
var pageBounds = CGRect(x: 0, y: 0, width: width, height: height)
let pdfURL = pdfDirectory.appendingPathComponent("kotlinx-serialization.pdf")
let pdf = CGContext(pdfURL as CFURL, mediaBox: &pageBounds, nil)!
let slides = root.appendingPathComponent("docs/images/fragment-r8")
try FileManager.default.createDirectory(at: slides, withIntermediateDirectories: true)
var pageNumber = 0
var generatingSlides = false

func rect(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ fill: NSColor) {
    fill.setFill()
    NSBezierPath(rect: CGRect(x: x, y: y, width: w, height: h)).fill()
}

func rule(_ y: CGFloat) {
    rect(margin, y, contentWidth, 2, line)
}

func text(
    _ string: String, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat,
    _ size: CGFloat, _ weight: NSFont.Weight = .regular, _ fill: NSColor = ink,
    mono: Bool = false, align: NSTextAlignment = .left
) {
    let paragraph = NSMutableParagraphStyle()
    paragraph.alignment = align
    paragraph.lineSpacing = 5
    let font = mono
        ? NSFont.monospacedSystemFont(ofSize: size, weight: weight)
        : NSFont.systemFont(ofSize: size, weight: weight)
    let attributed = NSAttributedString(string: string, attributes: [
        .font: font, .foregroundColor: fill, .paragraphStyle: paragraph,
    ])
    let options: NSString.DrawingOptions = [.usesLineFragmentOrigin, .usesFontLeading]
    let needed = attributed.boundingRect(
        with: CGSize(width: w, height: .greatestFiniteMagnitude), options: options
    )
    if needed.height > h + 1 { overflow.append("\(string) needs \(needed.height) pt, has \(h) pt") }
    attributed.draw(with: CGRect(x: x, y: y, width: w, height: h), options: options)
}

func title(_ headline: String, _ detail: String) {
    text(headline, margin, 65, contentWidth, 82, 59, .bold)
    text(detail, margin, 155, contentWidth, 84, 31, .regular, muted)
}

func note(_ string: String) {
    rect(margin, 774, contentWidth, 100, paper)
    text(string, margin + 22, 789, contentWidth - 150, 79, 28, .medium, blue)
    text("\(pageNumber) / \(generatingSlides ? 7 : 9)", 1380, 803, 99, 45, 25, .medium, muted, align: .right)
}

func code(_ string: String, _ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, size: CGFloat = 27) {
    rect(x, y, w, h, paper)
    text(string, x + 24, y + 17, w - 48, h - 30, size, .medium, ink, mono: true)
}

func image(_ filename: String, _ draw: () -> Void) throws {
    let bitmap = NSBitmapImageRep(
        bitmapDataPlanes: nil, pixelsWide: width, pixelsHigh: height,
        bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false,
        colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0
    )!
    pageNumber += 1
    render(NSGraphicsContext(bitmapImageRep: bitmap)!.cgContext, draw)
    if generatingSlides {
        pdf.beginPDFPage(nil)
        render(pdf, draw)
        pdf.endPDFPage()
    }
    let directory = generatingSlides ? slides : output
    try bitmap.representation(using: .png, properties: [:])!.write(to: directory.appendingPathComponent(filename))
}

func render(_ context: CGContext, _ draw: () -> Void) {
    context.saveGState()
    context.translateBy(x: 0, y: CGFloat(height))
    context.scaleBy(x: 1, y: -1)
    NSGraphicsContext.saveGraphicsState()
    NSGraphicsContext.current = NSGraphicsContext(cgContext: context, flipped: true)
    rect(0, 0, CGFloat(width), CGFloat(height), .white)
    draw()
    NSGraphicsContext.restoreGraphicsState()
    context.restoreGState()
}

try image("01-avantaj-dezavantaj.png") {
    title("Profil aktarımında neden kotlinx.serialization?",
          "Form ekranında oluşturduğumuz profili Detay ekranında geri okuyoruz.")
    code("FormFragment   →   UserProfile   →   JSON   →   Bundle   →   DetailFragment", margin, 243, contentWidth, 84, size: 29)
    text("Kotlin modelinin kuralları", margin, 383, contentWidth, 54, 39, .semibold, blue)
    text("Zorunlu bir alan eksikse Detay hata göstermeli. Varsayılanı olan bir alan eksikse modeldeki değeri kullanmalıyız.", margin, 450, contentWidth, 105, 34)
    rule(572)
    text("Release sürümünde aynı JSON", margin, 602, contentWidth, 54, 39, .semibold, blue)
    text("R8 alan adlarını kısaltsa bile Detay, kaydedilmiş profildeki fullName anahtarını okuyabilmeli.", margin, 665, contentWidth, 100, 33)
    note("Önerimiz, Form ve Detay’da aynı UserProfile.serializer() çağrısını kullanmak.")
}

try image("02-calisma-mekanizmasi.png") {
    title("JSON alanlarını modele nasıl bağlıyoruz?",
          "Varsayılan Gson adaptörü ve projedeki doğrudan serializer çağrısı")
    let columnWidth: CGFloat = 665
    let right = CGFloat(width) - margin - columnWidth
    rule(263)
    text("Gson", margin, 287, columnWidth, 55, 38, .semibold)
    text("kotlinx.serialization", right, 287, columnWidth, 55, 38, .semibold, blue)
    code("gson.fromJson(\n    json, UserProfile::class.java\n)", margin, 369, columnWidth, 140)
    code("AppJson.decodeFromString(\n    UserProfile.serializer(), json\n)", right, 369, columnWidth, 140)
    text("Gson, JVM alanlarını reflection ile bulur. R8 alanı yeniden adlandırırsa JSON adı da değişebilir. @SerializedName ile JSON adını sabitleyebiliriz.",
         margin, 546, columnWidth, 191, 32)
    text("Kotlin eklentisi @Serializable model için serializer üretir. JSON anahtarları bu kodda tanımlıdır. İki ekran da aynı serializer’ı çağırır.",
         right, 546, columnWidth, 208, 31)
    note("Gson’da @SerializedName anahtarı sabitler. Kotlin’in null ve varsayılan değer kuralları için ayrıca doğrulama yapabilir veya TypeAdapter yazabiliriz.")
}

try image("02b-varsayilan-deger.png") {
    title("Modelde 3 yazıyor. Gson neden 0 döndürdü?",
          "Sözleşme testindeki WireExample modelinde retries için varsayılan değer 3.")
    code("val retries: Int = 3", margin, 240, contentWidth, 82, size: 32)
    text("Gelen JSON’da retries yok", margin, 365, contentWidth, 55, 35, .semibold)
    code(#"{"display_name":"Deniz","note":null}"#, margin, 427, contentWidth, 82, size: 31)
    text("Varsayılan Gson", margin, 549, 650, 50, 34, .medium)
    text("AppJson  ·  kotlinx.serialization", 817, 549, 685, 50, 34, .medium, blue)
    text("retries = 0", margin, 611, 650, 90, 55, .semibold, mono: true)
    text("retries = 3", 817, 611, 685, 90, 55, .semibold, blue, mono: true)
    note("Bu modelde parametresiz constructor yok. Gson nesneyi constructor’ı çağırmadan oluşturunca Int alanı 0 kalıyor. Üretilen serializer modeldeki 3 değerini kullanıyor.")
}

try image("03-kotlin-json-sozlesmesi.png") {
    title("Zorunlu bir ad nasıl null olabiliyor?",
          "WireExample’da display_name, name alanına karşılık gelir. AppJson, projedeki JSON ayarlarını içerir.")
    code("name: String     note: String?     retries: Int = 3", margin, 235, contentWidth, 74, size: 30)

    let gsonX: CGFloat = 739
    let appJsonX: CGFloat = 1046
    text("Gelen JSON", margin, 341, 610, 48, 30, .semibold)
    text("Varsayılan Gson", gsonX, 341, 291, 48, 30, .semibold)
    text("AppJson", appJsonX, 341, 454, 48, 30, .semibold, blue)
    let rows = [
        (#"{"display_name":"Deniz","note":null}"#, "retries = 0", "retries = 3"),
        (#"{"note":null}"#, "name = null", "MissingFieldException"),
        (#"{"display_name":null,"note":null}"#, "name = null", "JSON okuma hatası"),
        (#"{"display_name":"Deniz"}"#, "note = null", "MissingFieldException"),
    ]
    for (index, row) in rows.enumerated() {
        let y = CGFloat(392 + 85 * index)
        rule(y)
        text(row.0, margin, y + 20, 630, 49, 27, .medium, mono: true)
        text(row.1, gsonX, y + 20, 291, 49, 27, .medium, mono: true)
        text(row.2, appJsonX, y + 20, 454, 49, 28, .medium, blue)
    }
    note("Gson bu örnekte name alanını null bırakabiliyor. AppJson hatayı okurken yakalıyor. Son satırda explicitNulls = true olduğu için note anahtarı da gerekli.")
}

try image("03b-profil-akisi.png") {
    title("Detay geçersiz bir profili nasıl ele alıyor?",
          "Gerçek ekran akışında Form ve Detay, :core:navigator modülündeki UserProfile modelini kullanıyor.")
    text("Form profili JSON’a çevirir", margin, 264, contentWidth, 55, 36, .semibold)
    code("val profileJson = profile.toJson(UserProfile.serializer())", margin, 330, contentWidth, 79, size: 30)
    text("MainActivity metni Detay’a iletir. Detay, Bundle’a arg_profile_json anahtarıyla kaydeder.", margin, 439, contentWidth, 87, 31, .regular, muted)
    text("Detay aynı serializer ile okur", margin, 531, contentWidth, 55, 36, .semibold)
    code("val profile = profileJson.fromJsonOrNull(UserProfile.serializer())", margin, 597, contentWidth, 79, size: 30)
    note("Modele uygun JSON’dan UserProfile oluşur. Testte boş nesne ({}) gönderdiğimizde yardımcı fonksiyon null döndürür. Detay bu durumda hata görünümünü açar.")
}

try image("04-r8-moduller-arasi.png") {
    title("R8 sonrasında JSON anahtarı hâlâ fullName",
          "Sabit bir JSON örneğiyle karşılaştırmak, iki ekranın da yanlış anahtarı kullandığı bir hatayı yakalar.")
    rule(248)

    text("FormFragment", margin, 280, 420, 47, 35, .semibold)
    text("Bundle", 647, 280, 300, 47, 35, .semibold)
    text("DetailFragment", 1084, 280, 420, 47, 35, .semibold)
    text("UserProfile → JSON", margin, 337, 420, 41, 28)
    text("→", 531, 307, 70, 61, 42, .medium, blue, align: .center)
    text("arg_profile_json", 647, 337, 365, 41, 27, .medium, mono: true)
    text("→", 974, 307, 70, 61, 42, .medium, blue, align: .center)
    text("JSON → UserProfile?", 1084, 337, 420, 41, 28)

    rule(430)
    text("JVM mapping", margin, 474, 665, 48, 35, .semibold)
    text("Testin beklediği JSON’dan bir alan", 839, 474, 665, 48, 35, .semibold, blue)
    code("UserProfile → a.e\nfullName    → a", margin, 535, 665, 113, size: 30)
    code(#""fullName": "Deniz""#, 839, 535, 665, 113, size: 30)
    text("Küçültülmüş JVM JAR’ında 5 milyon yazma ve geri okuma turunda profil alanları eşleşti.",
         margin, 694, contentWidth, 80, 31)
    note("JVM testinde modele özel keep kuralı gerekmedi. API 37 emülatöründe uygulama süreci sonlandırılınca Detay aynı profille geri açıldı.")
}

struct Measurement {
    let payload: String
    let operation: String
    let library: String
    let nanoseconds: Double
    let bytes: Double
}

let csv = try String(
    contentsOf: root.appendingPathComponent("comparison/results/macos-arm64-jdk25.csv"),
    encoding: .utf8
)
let measurements = csv.split(separator: "\n").dropFirst().map { row in
    let fields = row.split(separator: ",", omittingEmptySubsequences: false)
    precondition(fields.count == 9, "Unexpected benchmark row: \(row)")
    return Measurement(
        payload: String(fields[1]), operation: String(fields[2]), library: String(fields[3]),
        nanoseconds: Double(fields[7])!, bytes: Double(fields[8])!
    )
}

func median(payload: String, operation: String, library: String, memory: Bool) -> Double {
    let values = measurements
        .filter { $0.payload == payload && $0.operation == operation && $0.library == library }
        .map { memory ? $0.bytes : $0.nanoseconds / 1000 }
        .sorted()
    precondition(!values.isEmpty, "Missing data for \(payload) \(operation) \(library)")
    let middle = values.count / 2
    return values.count.isMultiple(of: 2) ? (values[middle - 1] + values[middle]) / 2 : values[middle]
}

func number(_ value: Double, digits: Int) -> String {
    let formatter = NumberFormatter()
    formatter.locale = Locale(identifier: "tr_TR")
    formatter.numberStyle = .decimal
    formatter.minimumFractionDigits = digits
    formatter.maximumFractionDigits = digits
    return formatter.string(from: NSNumber(value: value))!
}

typealias BenchmarkCase = (label: String, payload: String, operation: String)

func benchmark(_ headline: String, unit: String, cases: [BenchmarkCase], memory: Bool) {
    let rows = cases.map { example in
        let gson = median(payload: example.payload, operation: example.operation, library: "gson", memory: memory)
        let kotlinx = median(payload: example.payload, operation: example.operation, library: "kotlinx", memory: memory)
        return (label: example.label, gson: gson, kotlinx: kotlinx, difference: 100 * (kotlinx / gson - 1))
    }
    title(headline, "M4 Pro · JDK 25 · 3 JVM’de 21 ölçümün medyanı (\(unit)). Eksi değerler Kotlinx lehine.")
    let digits = memory ? 0 : 3
    let axis: CGFloat = 1274
    let halfWidth: CGFloat = 120
    let limit = max(25, ceil(rows.map { abs($0.difference) }.max()! / 25) * 25)

    text("Veri ve işlem", margin, 246, 470, 46, 28, .semibold)
    text("Gson", 579, 246, 149, 46, 28, .semibold, align: .right)
    text("kotlinx.serialization", 766, 246, 313, 46, 28, .semibold, blue, align: .right)
    text("Gson’a göre fark", 1132, 246, 372, 46, 28, .semibold)
    for (index, row) in rows.enumerated() {
        let y = CGFloat(305 + 81 * index)
        rule(y)
        text(row.label, margin, y + 20, 470, 43, 29, .medium)
        text(number(row.gson, digits: digits), 554, y + 20, 174, 43, 28, .medium, mono: true, align: .right)
        text(number(row.kotlinx, digits: digits), 838, y + 20, 241, 43, 28, .medium, blue, mono: true, align: .right)

        let offset = CGFloat(row.difference / limit) * halfWidth
        rect(axis - halfWidth, y + 39, halfWidth * 2, 2, line)
        rect(axis - 1, y + 26, 2, 27, muted)
        rect(axis + min(offset, 0), y + 33, abs(offset), 14, blue)
        let sign = row.difference < 0 ? "−" : "+"
        text(sign + "%" + number(abs(row.difference), digits: 1),
             1407, y + 22, 97, 41, 24, .medium, align: .right)
    }
    note(memory
        ? "Profil okurken Kotlinx daha az, 300 hesap okurken Gson daha az bellek ayırdı. Kritik akışları kendi verileriyle Android cihazda ölçelim."
        : "3.000 Todo yazarken Kotlinx, 300 hesap yazarken Gson daha hızlı. Profil için seçimimizi Kotlin modelinin kuralları ve R8 testi belirliyor.")
}

try image("05-performans-sure.png") {
    benchmark("Profil okuma süreleri birbirine yakın", unit: "µs/işlem", cases: [
        ("Profil okuma", "UserProfile", "decode"),
        ("3.000 todo yazma", "Todos3000", "encode"),
        ("3.000 todo okuma", "Todos3000", "decode"),
        ("300 hesap yazma", "Accounts300", "encode"),
        ("300 hesap okuma", "Accounts300", "decode"),
    ], memory: false)
}

try image("06-performans-tahsis.png") {
    benchmark("İşlem başına ayrılan bellek modele göre değişiyor", unit: "bayt/işlem", cases: [
        ("Profil okuma", "UserProfile", "decode"),
        ("300 todo yazma", "Todos300", "encode"),
        ("3.000 todo okuma", "Todos3000", "decode"),
        ("300 hesap okuma", "Accounts300", "decode"),
        ("300 hesap okuma (null alanlı)", "Accounts300Sparse", "decode"),
    ], memory: true)
}

try image("07-gecis-karari.png") {
    title("Önce Form ve Detay’ı birlikte taşıyalım",
          "Yeni Kotlin modellerinde kotlinx.serialization kullanalım. Navigasyon ve Retrofit aynı AppJson ayarlarını kullansın.")
    let steps = [
        ("Modeli hazırla", "Gson’un yazdığı bir JSON örneğini sakla. Eklentiyi aç, modeli @Serializable yap. Eski adları @SerialName ile koru."),
        ("İki ucu birlikte değiştir", "Form’da ve Detay’da UserProfile.serializer() kullan. Bundle anahtarı arg_profile_json olarak kalsın."),
        ("Release’i doğrula", "Eski JSON’u oku. R8 sonrası fullName anahtarını ve süreç sonlandığında profilin geri yüklendiğini doğrula."),
    ]
    for (index, step) in steps.enumerated() {
        let y = CGFloat(260 + 156 * index)
        rule(y)
        text(step.0, margin, y + 27, 432, 64, 36, .semibold, blue)
        text(step.1, 546, y + 26, 958, 125, 30)
    }
    note("Gson’un varsayılan adaptörü Kotlin’in model kurallarını garanti etmiyor. Özel adaptörü olan akışlarda ve Java modellerinde geçişi ayrıca değerlendirelim.")
}

// The comparison images remain available in the README appendix.
generatingSlides = true
pageNumber = 0

func row(_ y: CGFloat, _ label: String, _ body: String) {
    rule(y)
    text(label, margin, y + 29, 430, 115, 35, .semibold, blue)
    text(body, 550, y + 28, 954, 135, 32)
}

try image("01-keep.png") {
    title("İki Fragment arasında @Keep gerekli mi?",
          "Form’dan Detay’a bir UserProfile gönderiyoruz. Release sürümünde R8 açık.")
    code("FormFragment   →   JSON   →   Bundle   →   DetailFragment", margin, 255, contentWidth, 91, size: 35)
    row(400, "Bu akışta hayır.", "UserProfile ve içindeki Address, @Serializable ile tanımlı. İki modelde de @Keep yok.")
    row(575, "Neyi kontrol ettik?", "R8 alan adlarını kısalttıktan sonra Detay aynı profili okuyabiliyor mu? JSON’da fullName anahtarı korunuyor mu?")
    note("İki Fragment da UserProfile.serializer() kullanıyor. Bu çağrıyla küçültülmüş uygulamada profil geçişi çalıştı.")
}

try image("02-model.png") {
    title("Serializer, modelin bulunduğu modülde üretiliyor",
          ":core:navigator modülünde Kotlin serialization eklentisi açık.")
    code("@Serializable\ndata class UserProfile(\n    val fullName: String,\n    val address: Address,\n    // …\n)", margin, 260, 690, 300, size: 31)
    code("@Serializable\ndata class Address(\n    val city: String,\n    val country: String,\n)", 814, 260, 690, 300, size: 31)
    text("Eklenti, iki sınıf için de okuma ve yazma kodu üretir. Profilin serializer’ı iç içe adresi işlerken Address için üretilen kodu kullanır.", margin, 602, contentWidth, 144, 35)
    note("@Serializable ile üretilen kod JSON anahtarlarını kendi tanımında tutar. Modelin JVM alan adları R8 tarafından kısaltılabilir.")
}

try image("03-fragment.png") {
    title("Bundle içinde yalnızca JSON metni taşınıyor",
          "FormFragment ve DetailFragment farklı modüllerde. İkisi de aynı modele ve serializer’a erişiyor.")
    text("FormFragment", margin, 252, contentWidth, 55, 37, .semibold, blue)
    code("val profileJson = profile.toJson(UserProfile.serializer())", margin, 318, contentWidth, 84, size: 31)
    text("MainActivity, metni DetailFragment.newInstance çağrısına iletir. Detay bu metni arguments içine arg_profile_json anahtarıyla kaydeder.", margin, 437, contentWidth, 105, 32)
    text("DetailFragment", margin, 559, contentWidth, 56, 37, .semibold, blue)
    code("val profile = profileJson.fromJsonOrNull(UserProfile.serializer())", margin, 625, contentWidth, 84, size: 31)
    note("R8 doğrudan serializer çağrısını görebilir. Okuma sırasında JSON anahtarını bulmak için JVM alan adını reflection ile aramıyoruz.")
}

try image("04-release.png") {
    title("R8 alan adını kısalttı. JSON’da fullName kaldı.",
          "Aynı Android release derlemesinin mapping.txt ve classes.dex çıktıları")
    text("R8 eşlemeleri", margin, 267, 675, 51, 36, .semibold)
    text("APK içindeki serializer", 822, 267, 682, 51, 36, .semibold, blue)
    code("UserProfile             → i40\nUserProfile$$serializer → g40\nfullName                → a\nAddress                 → v1", margin, 351, 680, 208, size: 30)
    code("g40.<clinit>\nconst-string v0, \"fullName\"\n\nJSON: \"fullName\": \"Deniz\"", 822, 351, 682, 208, size: 30)
    text("R8, UserProfile.fullName alanını i40.a olarak yeniden adlandırdı. Üretilen g40 sınıfı JSON anahtarını hâlâ “fullName” olarak tanımlıyor.", margin, 605, contentWidth, 145, 34)
    note("Bu derlemede alan adının değiştiğini mapping dosyasında, JSON anahtarının korunduğunu APK’nın içindeki kodda görebiliyoruz.")
}

try image("05-test.png") {
    title("Detay’ın doğru profili okuduğunu nasıl sınadık?",
          "ProfileNavigationTest, Form ve Detay’ın kullandığı dönüşümleri JVM’de çalıştırıyor.")
    row(246, "Sabit JSON örneği", "Form’un ürettiği JSON’u fullName, address ve interests anahtarlarını içeren sabit bir örnekle karşılaştırdık. İki JSON da aynı profile dönüştü.")
    row(421, "5 milyon tur", "R8 ile küçültülmüş JVM kodunda profili yazıp geri okuduk. Her turda adres ve liste dahil tüm alanlar kaynak profille eşleşti.")
    row(596, "Geçersiz profil", "Boş JSON nesnesinde ({}) zorunlu alanlar eksik. fromJsonOrNull bu durumda null döndürüyor. Detay hata görünümünü açıyor.")
    note("İki taraf aynı yanlış anahtarı kullanırsa yazıp geri okuma testi geçebilir. Sabit JSON karşılaştırması bu hatayı da yakalar.")
}

try image("06-android.png") {
    title("Android’de profil geri yüklendi mi?",
          "API 37 emülatöründe R8 ile küçültülmüş uygulamayla yapılan ekran testi")
    row(250, "Form → Detay", "Formdaki ad, şehir ve ilgi alanları Detay’da görüntülendi. Ekrandaki ham JSON ile okunan alanlar eşleşti.")
    row(422, "Süreç sonlandırıldı", "Detay açıkken uygulama arka plana alındı. Android süreci sonlandırıldıktan sonra aynı görev Son Uygulamalar’dan açıldı.")
    row(594, "Detay yeniden açıldı", "Detay aynı profil ve JSON ile geri geldi. Emülatör paketindeki classes.dex, release APK’daki dosyayla birebir aynı.")
    note("5 milyon tur JVM’deki JSON dönüşümünü ölçüyor. Ekran geçişi ve süreç sonrasında geri yükleme ayrı bir Android testinde doğrulandı.")
}

try image("07-karar.png") {
    title("Bu profil akışında modele @Keep eklemiyoruz",
          "UserProfile ve Address için @Serializable ve doğrudan serializer çağrısı yeterli oldu.")
    row(245, "R8 neden sorun çıkarmadı?", "İki ekran da üretilen serializer’ı çağırıyor. R8 alan adını değiştirse bile serializer JSON’da fullName anahtarını kullanıyor.")
    row(422, "Hangi kurallar etkin?", "Release yapılandırmasında kütüphanenin ve :core:serialization modülünün genel kuralları var. UserProfile veya Address adına özel bir kural yok.")
    row(598, "Ne zaman tekrar sınarız?", "Aynı modeli reflection ile okuyan başka bir akış eklenirse veya serializer çalışma zamanında aranırsa o yolu da küçültülmüş sürümde test ederiz.")
    note("Form → Detay için kararımız, model alanlarının yeniden adlandırılmasına izin vermek ve release testinde sabit JSON ile geri yüklemeyi kontrol etmek.")
}

pdf.closePDF()
if !overflow.isEmpty {
    print(Set(overflow).joined(separator: "\n"))
    exit(1)
}
print("9 comparison images, 7 slides and PDF generated from documentation and \(measurements.count) benchmark rows.")

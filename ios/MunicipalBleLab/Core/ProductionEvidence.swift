import CryptoKit
import Foundation

enum ProductionEvidence {
    static let serviceUUID = "A60C6017-68BD-491A-AD3D-0B0294B6A2CC"
    static let attemptMillis = 15_000
    static let bleBytes = 10
    private static let maximumStep: Int64 = 16_893_486_718
    private static let commitmentLabel = Data("asis-ble-commit-v3".utf8)

    struct QR {
        let step: Int64
        fileprivate let marks: [Data]

        func match(_ ble: Data, qrMillis: Int, bleMillis: Int) -> Int64? {
            guard ble.count == bleBytes, (0...attemptMillis).contains(qrMillis),
                  (0...attemptMillis).contains(bleMillis) else { return nil }
            for offset in -1...1 {
                guard (offset >= 0 || bleMillis <= qrMillis),
                      (offset <= 0 || bleMillis >= qrMillis) else { continue }
                let window = step + Int64(offset)
                if marks[offset + 1] == commitment(window, ble) { return window }
            }
            return nil
        }
    }

    static func parse(_ text: String) -> QR? {
        guard text.utf8.count <= 172 else { return nil }
        let fields = text.components(separatedBy: "|")
        guard fields.count == 8, fields[0] == "v3",
              fields[1...2].allSatisfy({ $0.range(of: #"\A[a-z0-9][a-z0-9_-]{0,31}\z"#, options: .regularExpression) != nil }),
              let step = Int64(fields[3]), (1...maximumStep).contains(step), String(step) == fields[3],
              decode(fields[7], count: 16) != nil else { return nil }
        let marks = fields[4...6].compactMap { decode($0, count: 16) }
        return marks.count == 3 ? QR(step: step, marks: marks) : nil
    }

    static func encode(_ data: Data) -> String {
        data.base64EncodedString().replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "")
    }

    static func decode(_ text: String, count: Int) -> Data? {
        guard text.utf8.count == (count * 8 + 5) / 6 else { return nil }
        let standard = text.replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        let padded = standard + String(repeating: "=", count: (4 - standard.utf8.count % 4) % 4)
        guard let data = Data(base64Encoded: padded), data.count == count, encode(data) == text else { return nil }
        return data
    }

    private static func commitment(_ step: Int64, _ ble: Data) -> Data {
        var bigEndian = UInt64(step).bigEndian
        let counter = withUnsafeBytes(of: &bigEndian) { Data($0) }
        return Data(SHA256.hash(data: commitmentLabel + counter + ble).prefix(16))
    }
}

struct CapturedEvidence {
    let qr: String
    let ble: String
    let qrMillis: Int
    let bleMillis: Int
}

struct ProductionCapture {
    private struct Reading { let code: Data; let millis: Int }
    private var readings: [Reading] = []
    private var qr: ProductionEvidence.QR?
    private var text = ""
    private var qrMillis = 0
    private var complete = false

    mutating func observeQR(_ value: String, millis: Int) -> CapturedEvidence? {
        guard !complete, (0...ProductionEvidence.attemptMillis).contains(millis),
              let parsed = ProductionEvidence.parse(value) else { return nil }
        qr = parsed
        text = value
        qrMillis = millis
        for reading in readings {
            if let pair = match(reading) { return pair }
        }
        return nil
    }

    mutating func observeBLE(_ value: Data, millis: Int) -> CapturedEvidence? {
        guard !complete, value.count == ProductionEvidence.bleBytes,
              (0...ProductionEvidence.attemptMillis).contains(millis) else { return nil }
        let reading = Reading(code: value, millis: millis)
        if !readings.contains(where: { $0.code == value }) {
            if readings.count >= 128 { readings.removeFirst() }
            readings.append(reading)
        }
        return match(reading)
    }

    private mutating func match(_ reading: Reading) -> CapturedEvidence? {
        guard qr?.match(reading.code, qrMillis: qrMillis, bleMillis: reading.millis) != nil else { return nil }
        complete = true
        return CapturedEvidence(qr: text, ble: ProductionEvidence.encode(reading.code),
                                qrMillis: qrMillis, bleMillis: reading.millis)
    }
}

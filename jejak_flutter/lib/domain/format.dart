import 'models.dart';

/// Number and date formatting, matching the Kotlin app (Indonesian names, US decimal point).
abstract final class Format {
  static const _days = ['Senin', 'Selasa', 'Rabu', 'Kamis', 'Jumat', 'Sabtu', 'Minggu'];
  static const _months = ['Jan', 'Feb', 'Mar', 'Apr', 'Mei', 'Jun', 'Jul', 'Agu', 'Sep', 'Okt', 'Nov', 'Des'];

  static String _two(int n) => n.toString().padLeft(2, '0');

  static String distanceKm(double meters) => (meters / 1000.0).toStringAsFixed(2);

  static String duration(int ms) {
    final total = ms ~/ 1000;
    final h = total ~/ 3600, m = (total % 3600) ~/ 60, s = total % 60;
    return h > 0 ? '$h:${_two(m)}:${_two(s)}' : '${_two(m)}:${_two(s)}';
  }

  /// "5:43" min per km, or "--:--" when not moving.
  static String pace(double speedMps) => speedMps < 0.3 ? '--:--' : paceFromSeconds(1000.0 / speedMps);

  static String paceFromSeconds(double secPerKm) {
    if (secPerKm <= 0 || secPerKm.isInfinite || secPerKm.isNaN || secPerKm > 3600) return '--:--';
    final total = secPerKm.round();
    return '${total ~/ 60}:${_two(total % 60)}';
  }

  static String speedKmh(double speedMps) => (speedMps * 3.6).toStringAsFixed(1);

  /// Main speed figure for a sport plus its unit: pace for running/walking, km/h for cycling.
  static (String, String) speedValue(ActivityType type, double speedMps) =>
      type.usesPace ? (pace(speedMps), '/km') : (speedKmh(speedMps), 'km/j');

  static String elevation(double m) => '${m.truncate()} m';

  /// Whole number with Indonesian thousands dots: 12345 -> "12.345".
  static String count(int n) {
    final digits = n.abs().toString();
    final out = StringBuffer(n < 0 ? '-' : '');
    for (var i = 0; i < digits.length; i++) {
      if (i > 0 && (digits.length - i) % 3 == 0) out.write('.');
      out.write(digits[i]);
    }
    return out.toString();
  }

  static DateTime _local(int epochMs) => DateTime.fromMillisecondsSinceEpoch(epochMs);

  /// "Selasa, 8 Des 2026 · 12:34"
  static String date(int epochMs) {
    final d = _local(epochMs);
    return '${_days[d.weekday - 1]}, ${d.day} ${_months[d.month - 1]} ${d.year} · ${_two(d.hour)}:${_two(d.minute)}';
  }

  /// "8 Des 2026"
  static String shortDate(int epochMs) {
    final d = _local(epochMs);
    return '${d.day} ${_months[d.month - 1]} ${d.year}';
  }

  static String partOfDay(int hour) => switch (hour) {
    >= 4 && <= 10 => 'Pagi',
    >= 11 && <= 14 => 'Siang',
    >= 15 && <= 17 => 'Sore',
    _ => 'Malam',
  };

  /// "Lari Pagi", "Sepeda Malam"…
  static String defaultTitle(ActivityType type, int epochMs) => '${type.label} ${partOfDay(_local(epochMs).hour)}';
}

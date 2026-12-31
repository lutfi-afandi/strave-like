// Same cases as app/src/test/.../DomainTest.kt, so both apps are held to the same numbers.
import 'package:flutter_test/flutter_test.dart';
import 'package:jejak/domain/format.dart';
import 'package:jejak/domain/geo.dart';
import 'package:jejak/domain/gpx.dart';
import 'package:jejak/domain/models.dart';
import 'package:jejak/domain/stats_calculator.dart';
import 'package:jejak/domain/week.dart';

// ~11.1 m per 0.0001 degree of latitude.
List<TrackPoint> line(int n, {double stepDeg = 0.0001, int secs = 4, double? Function(int)? alt}) => List.generate(
  n,
  (i) => TrackPoint(
    time: i * secs * 1000,
    lat: -6.2 + i * stepDeg,
    lon: 106.8,
    altitude: alt?.call(i),
    accuracy: 5,
    segment: 0,
  ),
);

void main() {
  group('stats', () {
    test('haversine: one degree of latitude', () {
      expect(Geo.distance(0, 0, 1, 0), closeTo(111195, 50));
    });

    test('distance, splits and pace', () {
      final s = StatsCalculator.compute(line(301), ActivityType.RUN, 70, 0); // ~3.34 km in 1200 s
      expect(s.distanceM, closeTo(3335, 10));
      expect(s.movingTimeMs, 1200000);
      expect(s.splits.length, 4); // 3 full km + remainder
      expect(s.splits[0].paceSecPerKm, closeTo(360, 3)); // 1 km in ~6 min
      expect(Format.pace(s.avgSpeedMps), '6:00');
      expect(s.maxSpeedMps, closeTo(s.avgSpeedMps, 0.05));
    });

    test('best pace ignores timestamp jitter', () {
      final pts = [for (final (i, p) in line(200).indexed) p.copyWith(time: p.time + (i.isEven ? 400 : -400))];
      final s = StatsCalculator.compute(pts, ActivityType.RUN, 70, 0);
      expect(s.maxSpeedMps, closeTo(s.avgSpeedMps, s.avgSpeedMps * 0.1));
    });

    test('pause gap adds no distance', () {
      final a = line(10);
      final b = [for (final p in line(10)) p.copyWith(time: p.time + 100000, lat: p.lat + 0.01, segment: 1)];
      expect(StatsCalculator.compute([...a, ...b], ActivityType.RUN, 70, 0).distanceM, closeTo(2 * 9 * 11.12, 2));
    });

    test('elevation ignores noise', () {
      final c = ElevationGainCounter(3);
      for (final a in [10.0, 11.0, 10.0, 12.0, 10.5, 11.5, 20.0, 19.0, 25.0]) {
        c.add(a);
      }
      expect(c.gain, closeTo(16, 0.01)); // 10->20 and 19->25
    });

    test('calories use kcal per kg per km', () {
      expect(StatsCalculator.calories(ActivityType.RUN, 70, 5000, 3), 362); // 1.036 * 70 * 5
    });

    test('treadmill calories count as walking below 7.2 km/h and running above', () {
      expect(StatsCalculator.calories(ActivityType.TREADMILL, 70, 5000, 1.5), 185); // 0.53 * 70 * 5
      expect(StatsCalculator.calories(ActivityType.TREADMILL, 70, 5000, 2.5), 362);
    });

    test('treadmill points encode distance in latitude', () {
      // One point per second at 2 m/s, a pause (segment 1 starts at the same distance), then 2 m/s again.
      final pts = [
        for (var i = 0; i <= 600; i++)
          TrackPoint(time: i * 1000, lat: Geo.latForDistance(i * 2.0), lon: 0, accuracy: 0, segment: 0),
        for (var i = 0; i <= 300; i++)
          TrackPoint(time: 700000 + i * 1000, lat: Geo.latForDistance(1200 + i * 2.0), lon: 0, accuracy: 0, segment: 1),
      ];
      final s = StatsCalculator.compute(pts, ActivityType.TREADMILL, 70, 1000000);
      expect(s.distanceM, closeTo(1800, 0.01));
      expect(s.movingTimeMs, 900000);
      expect(s.avgSpeedMps, closeTo(2, 0.0001));
      expect(s.splits.first.durationMs, closeTo(500000, 2)); // 1 km at 2 m/s
      expect(s.elevationGainM, 0);
    });
  });

  group('format', () {
    test('numbers', () {
      expect(Format.distanceKm(3335.4), '3.34');
      expect(Format.duration(84000), '01:24');
      expect(Format.duration(3723000), '1:02:03');
      expect(Format.pace(0.1), '--:--');
      expect(Format.speedValue(ActivityType.RIDE, 5), ('18.0', 'km/j'));
      expect(Format.count(0), '0');
      expect(Format.count(999), '999');
      expect(Format.count(12345), '12.345');
      expect(Format.count(1234567), '1.234.567');
    });

    test('dates in Indonesian', () {
      final t = DateTime(2026, 12, 8, 12, 34).millisecondsSinceEpoch;
      expect(Format.date(t), 'Selasa, 8 Des 2026 · 12:34');
      expect(Format.shortDate(t), '8 Des 2026');
      expect(Format.defaultTitle(ActivityType.RUN, t), 'Lari Siang');
      expect(Format.defaultTitle(ActivityType.RIDE, DateTime(2026, 12, 8, 6).millisecondsSinceEpoch), 'Sepeda Pagi');
    });
  });

  group('week', () {
    int at(int y, int m, int d, [int h = 7]) => DateTime(y, m, d, h).millisecondsSinceEpoch;

    test('week starts Monday and counts the streak', () {
      final now = at(2026, 12, 10, 20); // Thursday evening
      final w = WeekCalc.summarize([
        ActivityBrief(at(2026, 12, 7), 5000, 1800000, 300), // Mon
        ActivityBrief(at(2026, 12, 9), 3000, 1000000, 200), // Wed
        ActivityBrief(at(2026, 12, 10), 2000, 700000, 100), // Thu
        ActivityBrief(at(2026, 12, 6), 9000, 3000000, 500), // previous Sunday
      ], now);
      expect(w.days.map((d) => d.label), ['Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab', 'Min']);
      expect(w.days[0].dayOfMonth, 7);
      expect(w.days[3].isToday, isTrue);
      expect(w.days[4].isFuture, isTrue);
      expect(w.distanceM, closeTo(10000, 0.1));
      expect(w.count, 3);
      expect(w.streakDays, 2); // Wed + Thu
    });

    test('streak survives until the end of today', () {
      final w = WeekCalc.summarize([
        ActivityBrief(at(2026, 12, 9), 1000, 1, 1),
        ActivityBrief(at(2026, 12, 8), 1000, 1, 1),
      ], at(2026, 12, 10, 9));
      expect(w.streakDays, 2);
    });

    test('a week spanning the new year', () {
      final w = WeekCalc.summarize(const [], at(2027, 1, 1, 12)); // Friday
      expect(w.days.map((d) => d.dayOfMonth), [28, 29, 30, 31, 1, 2, 3]);
      expect(w.days[4].isToday, isTrue);
    });

    test('greeting by hour', () {
      expect(WeekCalc.greeting(at(2026, 12, 10, 6)), 'Selamat pagi');
      expect(WeekCalc.greeting(at(2026, 12, 10, 12)), 'Selamat siang');
      expect(WeekCalc.greeting(at(2026, 12, 10, 16)), 'Selamat sore');
      expect(WeekCalc.greeting(at(2026, 12, 10, 22)), 'Selamat malam');
    });
  });

  test('gpx splits segments and escapes the title', () {
    final pts = [
      TrackPoint(time: 0, lat: -6.2, lon: 106.8, altitude: 12.34, accuracy: 5, segment: 0),
      TrackPoint(time: 1000, lat: -6.2001, lon: 106.8, accuracy: 5, segment: 1),
    ];
    final gpx = GpxWriter.write(name: 'Lari & <santai>', type: 'RUN', points: pts);
    expect(gpx, contains('<name>Lari &amp; &lt;santai&gt;</name>'));
    expect('<trkseg>'.allMatches(gpx).length, 2);
    expect(gpx, contains('<trkpt lat="-6.2000000" lon="106.8000000"><ele>12.3</ele><time>1970-01-01T00:00:00Z</time>'));
  });
}

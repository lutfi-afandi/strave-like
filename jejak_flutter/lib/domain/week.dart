import 'format.dart';

/// The minimum an activity needs for weekly and streak summaries.
class ActivityBrief {
  const ActivityBrief(this.startTime, this.distanceM, this.movingTimeMs, this.calories);
  final int startTime;
  final double distanceM;
  final int movingTimeMs, calories;
}

class DayStat {
  const DayStat({
    required this.label,
    required this.dayOfMonth,
    required this.distanceM,
    required this.isToday,
    required this.isFuture,
  });

  /// "Sen"
  final String label;
  final int dayOfMonth;
  final double distanceM;
  final bool isToday, isFuture;
}

class WeekSummary {
  const WeekSummary({
    required this.days,
    required this.distanceM,
    required this.movingTimeMs,
    required this.calories,
    required this.count,
    required this.streakDays,
  });

  /// Monday..Sunday
  final List<DayStat> days;
  final double distanceM;
  final int movingTimeMs, calories, count;

  /// Consecutive days with activity, ending today or yesterday.
  final int streakDays;
}

/// Weekly summary and streak, in the device's local time (weeks start on Monday).
abstract final class WeekCalc {
  static const _labels = ['Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab', 'Min'];

  /// Calendar day, independent of the hour (and of DST shifts).
  static DateTime _day(DateTime d) => DateTime(d.year, d.month, d.day);
  static DateTime _local(int ms) => DateTime.fromMillisecondsSinceEpoch(ms);

  static WeekSummary summarize(List<ActivityBrief> items, int now) {
    final today = _day(_local(now));
    final monday = today.subtract(Duration(days: today.weekday - 1));
    final weekStart = monday.millisecondsSinceEpoch;

    final perDay = <DateTime, List<ActivityBrief>>{};
    for (final a in items) {
      perDay.putIfAbsent(_day(_local(a.startTime)), () => []).add(a);
    }
    final days = List.generate(7, (i) {
      final d = DateTime(monday.year, monday.month, monday.day + i);
      return DayStat(
        label: _labels[i],
        dayOfMonth: d.day,
        distanceM: (perDay[d] ?? const []).fold(0.0, (s, a) => s + a.distanceM),
        isToday: d == today,
        isFuture: d.isAfter(today),
      );
    });
    final week = items.where((a) => a.startTime >= weekStart && a.startTime <= now).toList();
    return WeekSummary(
      days: days,
      distanceM: week.fold(0.0, (s, a) => s + a.distanceM),
      movingTimeMs: week.fold(0, (s, a) => s + a.movingTimeMs),
      calories: week.fold(0, (s, a) => s + a.calories),
      count: week.length,
      streakDays: _streak(perDay.keys.toSet(), today),
    );
  }

  static int _streak(Set<DateTime> activeDays, DateTime today) {
    // A streak survives until the end of today even if today has no activity yet.
    var d = activeDays.contains(today) ? today : DateTime(today.year, today.month, today.day - 1);
    var n = 0;
    while (activeDays.contains(d)) {
      n++;
      d = DateTime(d.year, d.month, d.day - 1);
    }
    return n;
  }

  /// "Selamat pagi" etc. for the dashboard greeting.
  static String greeting(int now) => 'Selamat ${Format.partOfDay(_local(now).hour).toLowerCase()}';
}

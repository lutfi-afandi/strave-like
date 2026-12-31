import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../../data/activity_repository.dart';
import '../../domain/format.dart';
import '../../domain/models.dart';
import '../../domain/week.dart';
import '../../theme/jejak_colors.dart';
import '../../theme/palette.dart';
import '../../theme/typography.dart';
import '../../widgets/activity_row.dart';
import '../../widgets/brand_text.dart';
import '../../widgets/cards.dart';
import '../../widgets/controls.dart';
import '../../widgets/topo.dart';
import '../../widgets/week.dart';

class HomeDashboard extends StatelessWidget {
  const HomeDashboard({
    super.key,
    required this.greeting,
    required this.name,
    required this.week,
    required this.latest,
    required this.type,
    required this.onType,
    required this.onStart,
    required this.onOpenActivity,
    required this.onOpenHistory,
  });

  final String greeting, name;
  final WeekSummary week;
  final ActivityRecord? latest;
  final ActivityType type;
  final ValueChanged<ActivityType> onType;
  final VoidCallback onStart, onOpenHistory;
  final ValueChanged<int> onOpenActivity;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final latest = this.latest;
    return Stack(
      children: [
        SingleChildScrollView(
          padding: EdgeInsets.fromLTRB(20, MediaQuery.paddingOf(context).top + 12, 20, 24),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              // Greeting
              Row(
                children: [
                  Expanded(
                    child: _AnimatedGreeting(
                      greeting,
                      name.trim().isEmpty ? 'Siap bergerak hari ini?' : 'Halo, $name!',
                    ),
                  ),
                  _Avatar(name),
                ],
              ),
              const SizedBox(height: 20),
              WeekStrip(week.days),
              const SizedBox(height: 20),

              // Hero: start recording
              ClipRRect(
                borderRadius: BorderRadius.circular(28),
                child: ColoredBox(
                  color: jc.mint,
                  child: TopoBox(
                    color: jc.topo.withValues(alpha: 0.14),
                    seed: 11,
                    strokeWidth: 1,
                    hills: 2,
                    rings: 7,
                    child: Padding(
                      padding: const EdgeInsets.all(20),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      'Rekam Aktivitas',
                                      style: context.tt.headlineSmall?.copyWith(color: jc.onMint),
                                    ),
                                    Text(
                                      week.count == 0
                                          ? 'Belum ada aktivitas minggu ini'
                                          : '${week.count} aktivitas minggu ini',
                                      style: context.tt.bodySmall?.copyWith(color: jc.onMint.withValues(alpha: 0.7)),
                                    ),
                                  ],
                                ),
                              ),
                              _StreakBadge(week.streakDays),
                            ],
                          ),
                          const SizedBox(height: 16),
                          PillTabs<ActivityType>(
                            options: ActivityType.values,
                            selected: type,
                            label: (t) => t.label,
                            icon: (t) => t.icon,
                            onSelect: onType,
                            collapse: true,
                          ),
                          const SizedBox(height: 12),
                          InkButton('Mulai ${type.label}', onPressed: onStart, leading: Icons.play_arrow_rounded),
                        ],
                      ),
                    ),
                  ),
                ),
              ),

              const SizedBox(height: 28),
              const SectionHeader('Minggu ini'),
              Row(
                children: [
                  Expanded(
                    child: StatTile(
                      icon: Icons.route_rounded,
                      value: Format.distanceKm(week.distanceM),
                      unit: 'km',
                      label: 'Jarak',
                      container: jc.mint,
                      accent: context.cs.primary,
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: StatTile(
                      icon: Icons.timer_rounded,
                      value: Format.duration(week.movingTimeMs),
                      unit: '',
                      label: 'Waktu',
                      container: jc.mist,
                      accent: jc.mistDeep,
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: StatTile(
                      icon: Icons.local_fire_department_rounded,
                      value: '${week.calories}',
                      unit: 'kkal',
                      label: 'Kalori',
                      container: jc.amberSoft,
                      accent: jc.amber,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              JCard(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      crossAxisAlignment: CrossAxisAlignment.end,
                      children: [
                        Text(Format.distanceKm(week.distanceM), style: statStyle(32)),
                        Padding(
                          padding: const EdgeInsets.only(bottom: 6),
                          child: Text(' km minggu ini', style: context.tt.bodySmall?.copyWith(color: jc.muted)),
                        ),
                      ],
                    ),
                    const SizedBox(height: 16),
                    WeeklyBars(week.days),
                  ],
                ),
              ),

              const SizedBox(height: 28),
              SectionHeader(
                'Terakhir',
                trailing: TextButton(
                  onPressed: onOpenHistory,
                  child: Text('Lihat semua', style: context.tt.labelLarge?.copyWith(color: context.cs.primary)),
                ),
              ),
              if (latest != null)
                ActivityRow(latest, onTap: () => onOpenActivity(latest.id))
              else
                JCard(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('Belum ada rekaman', style: context.tt.titleMedium),
                      Text(
                        'Aktivitas pertamamu akan muncul di sini, lengkap dengan peta rutenya.',
                        style: context.tt.bodySmall?.copyWith(color: jc.muted),
                      ),
                    ],
                  ),
                ),
            ],
          ),
        ),
        StatusBarScrim(color: context.cs.surface),
      ],
    );
  }
}

class _Avatar extends StatelessWidget {
  const _Avatar(this.name);
  final String name;

  @override
  Widget build(BuildContext context) => Container(
    width: 48,
    height: 48,
    alignment: Alignment.center,
    decoration: BoxDecoration(shape: BoxShape.circle, color: context.cs.primary),
    child: Text(name.isEmpty ? 'J' : name[0].toUpperCase(), style: statStyle(20).copyWith(color: context.cs.onPrimary)),
  );
}

class _StreakBadge extends StatelessWidget {
  const _StreakBadge(this.days);
  final int days;

  @override
  Widget build(BuildContext context) => Semantics(
    label: 'Streak $days hari',
    excludeSemantics: true,
    child: Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
      decoration: BoxDecoration(color: context.jc.card, borderRadius: BorderRadius.circular(16)),
      child: Column(
        children: [
          Icon(Icons.local_fire_department_rounded, size: 20, color: context.jc.amber),
          Text('$days hari', style: context.tt.labelSmall),
        ],
      ),
    ),
  );
}

/// "Selamat pagi," is written on left to right like brush lettering, a hand waves, and the headline
/// rises in. Played once per app launch; afterwards shown static.
class _AnimatedGreeting extends StatefulWidget {
  const _AnimatedGreeting(this.greeting, this.headline);
  final String greeting, headline;

  /// Once per process, like the Kotlin `greeted` flag that survives tab switches.
  static bool played = false;

  @override
  State<_AnimatedGreeting> createState() => _AnimatedGreetingState();
}

class _AnimatedGreetingState extends State<_AnimatedGreeting> with TickerProviderStateMixin {
  late final bool _play = !_AnimatedGreeting.played;
  late final _write = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 950),
    value: _play ? 0 : 1,
  );
  late final _rise = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 520),
    value: _play ? 0 : 1,
  );
  late final _wave = AnimationController(vsync: this, duration: const Duration(milliseconds: 1400));
  final _timers = <Timer>[];

  @override
  void initState() {
    super.initState();
    if (!_play) return;
    _AnimatedGreeting.played = true; // mark immediately, so leaving mid-animation doesn't replay it
    _timers
      ..add(Timer(const Duration(milliseconds: 200), _write.forward))
      ..add(Timer(const Duration(milliseconds: 580), _rise.forward))
      ..add(Timer(const Duration(milliseconds: 1100), _wave.forward));
  }

  @override
  void dispose() {
    for (final t in _timers) {
      t.cancel();
    }
    _write.dispose();
    _rise.dispose();
    _wave.dispose();
    super.dispose();
  }

  /// Two and a half damped waves of the hand, pivoting at the wrist.
  static double _waveAngle(double t) =>
      t <= 0 || t >= 1 ? 0 : math.sin(t * 2 * math.pi * 2.5) * 20 * (1 - t) * math.pi / 180;

  @override
  Widget build(BuildContext context) => AnimatedBuilder(
    animation: Listenable.merge([_write, _rise, _wave]),
    builder: (context, _) {
      final w = Curves.linearToEaseOut.transform(_write.value);
      final r = Curves.fastOutSlowIn.transform(_rise.value);
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Flexible(
                child: WriteOn(
                  progress: w,
                  child: ScriptText('${widget.greeting},', fontSize: 26, gradient: brandGradient(context)),
                ),
              ),
              Opacity(
                opacity: ((w - 0.75) / 0.25).clamp(0.0, 1.0),
                child: Transform.rotate(
                  angle: _waveAngle(_wave.value),
                  alignment: const Alignment(0.5, 0.9), // (0.75, 0.95) of the box
                  child: const Icon(Icons.waving_hand_rounded, size: 24, color: Palette.amber),
                ),
              ),
            ],
          ),
          Semantics(
            header: true,
            child: Opacity(
              opacity: r,
              child: Transform.translate(
                offset: Offset(0, (1 - r) * 12),
                child: Text(widget.headline, style: context.tt.headlineMedium),
              ),
            ),
          ),
        ],
      );
    },
  );
}

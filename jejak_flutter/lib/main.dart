import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'theme/jejak_colors.dart';
import 'theme/palette.dart';
import 'theme/theme.dart';
import 'widgets/bottom_bar.dart';
import 'widgets/brand_text.dart';
import 'widgets/cards.dart';
import 'widgets/controls.dart';
import 'widgets/stat_pill.dart';
import 'widgets/topo.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  // Edge to edge with fully transparent system bars, like enableEdgeToEdge() in the Kotlin app.
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  SystemChrome.setSystemUIOverlayStyle(
    const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      systemNavigationBarColor: Colors.transparent,
      systemNavigationBarDividerColor: Colors.transparent,
      systemNavigationBarContrastEnforced: false,
      systemStatusBarContrastEnforced: false,
    ),
  );
  runApp(const JejakApp());
}

class JejakApp extends StatelessWidget {
  const JejakApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'Jejak',
    debugShowCheckedModeBanner: false,
    theme: jejakLightTheme,
    darkTheme: jejakDarkTheme,
    // System bar icons follow the theme: dark icons on paper, light icons on the dark background.
    builder: (context, child) => AnnotatedRegion<SystemUiOverlayStyle>(
      value: (context.isDark ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark).copyWith(
        statusBarColor: Colors.transparent,
        systemNavigationBarColor: Colors.transparent,
        systemNavigationBarContrastEnforced: false,
      ),
      child: child!,
    ),
    home: const ComponentGallery(),
  );
}

/// Stage 1 only: every base component on one page, to compare against the Kotlin app.
/// Replaced by the real app shell in stage 4.
class ComponentGallery extends StatefulWidget {
  const ComponentGallery({super.key});

  @override
  State<ComponentGallery> createState() => _ComponentGalleryState();
}

enum _Sport { lari, jalan, sepeda }

class _ComponentGalleryState extends State<ComponentGallery> with SingleTickerProviderStateMixin {
  var _sport = _Sport.lari;
  var _tab = 'record';
  late final _write = AnimationController(vsync: this, duration: const Duration(milliseconds: 950))..forward();

  @override
  void dispose() {
    _write.dispose();
    super.dispose();
  }

  void _toast(String msg) =>
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), duration: const Duration(seconds: 1)));

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    const gap = SizedBox(height: 16);
    return Scaffold(
      bottomNavigationBar: JejakBottomBar(
        items: const [
          NavItem('record', 'Aktivitas', Icons.directions_run_rounded),
          NavItem('history', 'Riwayat', Icons.calendar_month_rounded),
          NavItem('settings', 'Pengaturan', Icons.tune_rounded),
        ],
        selected: _tab,
        onSelect: (i) => setState(() => _tab = i.route),
      ),
      body: Stack(
        children: [
          SafeArea(
            bottom: false,
            child: ListView(
              padding: const EdgeInsets.fromLTRB(20, 16, 20, 32),
              children: [
                Row(
                  children: [
                    const Expanded(child: Wordmark(fontSize: 34)),
                    Text('tahap 1 · komponen', style: context.tt.labelMedium?.copyWith(color: jc.muted)),
                  ],
                ),
                gap,
                // Greeting: write-on reveal, tap to replay.
                GestureDetector(
                  onTap: () => _write.forward(from: 0),
                  child: AnimatedBuilder(
                    animation: _write,
                    builder: (_, child) =>
                        WriteOn(progress: Curves.linearToEaseOut.transform(_write.value), child: child!),
                    child: Row(
                      children: [
                        ScriptText('Selamat siang,', fontSize: 34, gradient: brandGradient(context)),
                        const Icon(Icons.waving_hand_rounded, color: Palette.amber, size: 30),
                      ],
                    ),
                  ),
                ),
                Text('Halo, Raka!', style: context.tt.headlineLarge),
                Text(
                  'Ketuk sapaan untuk mengulang animasi tulis.',
                  style: context.tt.bodySmall?.copyWith(color: jc.muted),
                ),
                gap,
                ClipRRect(
                  borderRadius: BorderRadius.circular(32),
                  child: Container(
                    color: jc.mint,
                    // Same as the Kotlin home card: topo @ 14%, 2 px lines, 2 hills × 7 rings, seed 11.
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
                            Text('Rekam Aktivitas', style: context.tt.headlineMedium?.copyWith(color: jc.onMint)),
                            Text(
                              'Belum ada aktivitas minggu ini',
                              style: context.tt.bodySmall?.copyWith(color: jc.onMint.withValues(alpha: 0.8)),
                            ),
                            gap,
                            PillTabs<_Sport>(
                              options: _Sport.values,
                              selected: _sport,
                              label: (s) => switch (s) {
                                _Sport.lari => 'Lari',
                                _Sport.jalan => 'Jalan',
                                _Sport.sepeda => 'Sepeda',
                              },
                              icon: (s) => switch (s) {
                                _Sport.lari => Icons.directions_run_rounded,
                                _Sport.jalan => Icons.directions_walk_rounded,
                                _Sport.sepeda => Icons.directions_bike_rounded,
                              },
                              onSelect: (s) => setState(() => _sport = s),
                            ),
                            gap,
                            InkButton(
                              'Mulai ${_sport.name[0].toUpperCase()}${_sport.name.substring(1)}',
                              leading: Icons.play_arrow_rounded,
                              onPressed: () => _toast('Mulai ditekan'),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ),
                gap,
                const SectionHeader('Minggu ini'),
                Row(
                  children: [
                    Expanded(
                      child: StatTile(
                        icon: Icons.route_rounded,
                        value: '12.40',
                        unit: 'km',
                        label: 'Jarak',
                        container: jc.mint,
                        accent: context.cs.primary,
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: StatTile(
                        icon: Icons.timer_rounded,
                        value: '01:24',
                        unit: '',
                        label: 'Waktu',
                        container: jc.mist,
                        accent: jc.mistDeep,
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: StatTile(
                        icon: Icons.local_fire_department_rounded,
                        value: '820',
                        unit: 'kkal',
                        label: 'Kalori',
                        container: jc.amberSoft,
                        accent: jc.amber,
                      ),
                    ),
                  ],
                ),
                gap,
                const StatPill(
                  items: [
                    StatItem('Durasi', '01:24'),
                    StatItem('Jarak', '0.26', 'km'),
                    StatItem('Pace', '5:29', '/km'),
                  ],
                ),
                gap,
                ScriptText(
                  'OTW 70 kg',
                  fontSize: 38,
                  gradient: brandGradient(context),
                  shadows: const [Shadow(color: Color(0x33000000), offset: Offset(0, 3), blurRadius: 6)],
                ),
                Text('Selasa, 8 Des 2026 · 12:34', style: context.tt.bodyMedium?.copyWith(color: jc.muted)),
                gap,
                MetricRow(
                  title: 'Pace terbaik',
                  helper: 'Rata-rata 10 detik tercepat',
                  value: '4:32',
                  unit: '/km',
                  accent: context.cs.primary,
                  trailing: HandNote('tercepat!', color: jc.amber),
                ),
                const SizedBox(height: 12),
                const MetricRow(title: 'Kalori', helper: 'Perkiraan energi terbakar', value: '20', unit: 'kkal'),
                gap,
                JCard(
                  onTap: () => _toast('Kartu ditekan'),
                  child: Row(
                    children: [
                      Expanded(child: Text('JCard yang bisa ditekan', style: context.tt.titleSmall)),
                      Icon(Icons.chevron_right_rounded, color: jc.muted),
                    ],
                  ),
                ),
                gap,
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                  children: [
                    SquareIconButton(
                      icon: Icons.arrow_back_rounded,
                      tooltip: 'Kembali',
                      onPressed: () => _toast('Kembali'),
                    ),
                    RoundAction(
                      icon: Icons.play_arrow_rounded,
                      tooltip: 'Lanjut',
                      color: context.cs.primary,
                      contentColor: Colors.white,
                      size: 80,
                      onPressed: () => _toast('Lanjut'),
                    ),
                    RoundAction(
                      icon: Icons.stop_rounded,
                      tooltip: 'Selesai',
                      color: jc.ink,
                      contentColor: jc.onInk,
                      size: 80,
                      onPressed: () => _toast('Selesai'),
                    ),
                  ],
                ),
                gap,
                Center(
                  child: ScriptText(
                    'jejak',
                    fontSize: 48,
                    color: Colors.white,
                    outline: Palette.emerald700,
                    outlineWidth: 4,
                  ),
                ),
              ],
            ),
          ),
          StatusBarScrim(color: context.cs.surface),
        ],
      ),
    );
  }
}

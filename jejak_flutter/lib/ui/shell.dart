import 'package:flutter/material.dart';

import '../app/motion.dart';
import '../app/services.dart';
import '../tracking/tracking_client.dart';
import '../widgets/bottom_bar.dart';
import 'detail/detail_screen.dart';
import 'history/history_screen.dart';
import 'record/record_screen.dart';
import 'settings/settings_screen.dart';

const _tabs = [
  NavItem('record', 'Aktivitas', Icons.directions_run_rounded),
  NavItem('history', 'Riwayat', Icons.calendar_month_rounded),
  NavItem('settings', 'Pengaturan', Icons.tune_rounded),
];

/// Main app: three tabs with a fade-through switch; detail screens slide in over everything.
/// Port of the Kotlin JejakNavHost.
class AppShell extends StatefulWidget {
  const AppShell({super.key});

  @override
  State<AppShell> createState() => _AppShellState();
}

class _AppShellState extends State<AppShell> {
  var _tab = 0;

  void _switchTab(String route) => setState(() => _tab = _tabs.indexWhere((t) => t.route == route));

  void _openDetail(int id, {bool fresh = false}) =>
      Navigator.of(context).push(SharedAxisRoute<void>(DetailScreen(activityId: id, fresh: fresh)));

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<LiveStats>(
    valueListenable: context.services.tracking,
    builder: (context, live, _) => Scaffold(
      // While recording, the map owns the whole screen.
      bottomNavigationBar: live.isActive
          ? null
          : JejakBottomBar(items: _tabs, selected: _tabs[_tab].route, onSelect: (i) => _switchTab(i.route)),
      body: FadeThroughTabs(
        index: _tab,
        builders: [
          (_) => RecordScreen(
            onFinished: (id) => _openDetail(id, fresh: true),
            onOpenActivity: _openDetail,
            onOpenHistory: () => _switchTab('history'),
          ),
          (_) => HistoryScreen(onOpen: _openDetail, onStartNew: () => _switchTab('record')),
          (_) => const SettingsScreen(),
        ],
      ),
    ),
  );
}

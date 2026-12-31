import 'package:flutter/material.dart';

import '../data/settings_repository.dart';
import '../ui/intro/brand_intro.dart';
import '../ui/onboarding/onboarding_screen.dart';
import '../ui/shell.dart';
import 'services.dart';

enum _Stage { intro, onboarding, app }

/// App entry flow: animated brand intro, first-run setup (only until completed once), main app.
/// Settings are loaded before runApp, so there is no loading stage; the system splash covers it.
class JejakRoot extends StatefulWidget {
  const JejakRoot({super.key});

  @override
  State<JejakRoot> createState() => _JejakRootState();
}

class _JejakRootState extends State<JejakRoot> {
  // Reopening the app mid-run (e.g. from the tracking notification) skips the intro.
  late bool _introDone = context.services.tracking.value.isActive;

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<Settings>(
    valueListenable: context.services.settings,
    builder: (context, settings, _) {
      final stage = !_introDone
          ? _Stage.intro
          : !settings.onboarded
          ? _Stage.onboarding
          : _Stage.app;
      return AnimatedSwitcher(
        duration: const Duration(milliseconds: 380),
        reverseDuration: const Duration(milliseconds: 260),
        child: KeyedSubtree(
          key: ValueKey(stage),
          child: switch (stage) {
            _Stage.intro => BrandIntro(onDone: () => setState(() => _introDone = true)),
            _Stage.onboarding => OnboardingScreen(onDone: context.services.settings.setOnboarded),
            _Stage.app => const AppShell(),
          },
        ),
      );
    },
  );
}

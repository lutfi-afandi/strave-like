import 'package:flutter/widgets.dart';

import '../data/activity_repository.dart';
import '../data/database.dart';
import '../data/settings_repository.dart';
import '../domain/models.dart';
import '../tracking/tracking_client.dart';

/// Hand-written dependency container, like the Kotlin app's AppContainer: no DI framework.
class AppServices {
  AppServices._(this.settings, this.activities, this.tracking) {
    // One shared history list for every screen, kept fresh by the repository's change stream.
    activities.watchHistory().listen((list) => history.value = list);
  }

  final SettingsRepository settings;
  final ActivityRepository activities;
  final TrackingClient tracking;

  /// All finished activities, newest first; empty until the first read completes.
  final history = ValueNotifier<List<ActivityRecord>>(const []);

  static Future<AppServices> open() async {
    final settings = SettingsRepository(PrefsSettingsStore());
    final db = await JejakDatabase.open();
    await settings.load();
    final activities = ActivityRepository(db, weightKg: () => settings.current.weightKg);
    final tracking = TrackingClient(onDatabaseChanged: activities.refresh)..connect();
    return AppServices._(settings, activities, tracking);
  }

  /// Starts a recording with the user's current settings.
  Future<void> startRecording(ActivityType type) => tracking.start(
    type,
    autoPause: settings.current.autoPause,
    weightKg: settings.current.weightKg,
    strideM: settings.current.strideM,
  );
}

/// Makes [AppServices] reachable from any widget via `context.services`.
class ServicesScope extends InheritedWidget {
  const ServicesScope({super.key, required this.services, required super.child});
  final AppServices services;

  @override
  bool updateShouldNotify(ServicesScope old) => old.services != services;
}

extension ServicesX on BuildContext {
  AppServices get services => getInheritedWidgetOfExactType<ServicesScope>()!.services;
}

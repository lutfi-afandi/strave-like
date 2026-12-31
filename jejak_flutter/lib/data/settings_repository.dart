import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'legacy_datastore.dart';

@immutable
class Settings {
  const Settings({
    this.name = '',
    this.weightKg = 65.0,
    this.autoPause = true,
    this.keepScreenOn = false,
    this.onboarded = false,
    this.strideM = defaultStrideM,
  });

  /// Starting guess for treadmill step length; corrected after each treadmill session.
  static const defaultStrideM = 0.75;

  final String name;
  final double weightKg;
  final bool autoPause;
  final bool keepScreenOn;

  /// False until the first-run setup (welcome → profile → permissions) has been completed or skipped.
  final bool onboarded;

  /// Treadmill: metres per step, calibrated from the distance the treadmill showed.
  final double strideM;

  Settings copyWith({
    String? name,
    double? weightKg,
    bool? autoPause,
    bool? keepScreenOn,
    bool? onboarded,
    double? strideM,
  }) => Settings(
    name: name ?? this.name,
    weightKg: weightKg ?? this.weightKg,
    autoPause: autoPause ?? this.autoPause,
    keepScreenOn: keepScreenOn ?? this.keepScreenOn,
    onboarded: onboarded ?? this.onboarded,
    strideM: strideM ?? this.strideM,
  );
}

/// Where settings are kept. The app uses shared_preferences; tests use [MemorySettingsStore].
abstract interface class SettingsStore {
  Future<Map<String, Object>> readAll();
  Future<void> write(String key, Object value);
}

class PrefsSettingsStore implements SettingsStore {
  final _prefs = SharedPreferencesAsync();

  @override
  Future<Map<String, Object>> readAll() async => {
    for (final e in (await _prefs.getAll()).entries)
      if (e.value != null) e.key: e.value!,
  };

  @override
  Future<void> write(String key, Object value) => switch (value) {
    final String v => _prefs.setString(key, v),
    final bool v => _prefs.setBool(key, v),
    final double v => _prefs.setDouble(key, v),
    final int v => _prefs.setInt(key, v),
    _ => throw ArgumentError('Unsupported setting type: ${value.runtimeType}'),
  };
}

class MemorySettingsStore implements SettingsStore {
  final values = <String, Object>{};

  @override
  Future<Map<String, Object>> readAll() async => Map.of(values);

  @override
  Future<void> write(String key, Object value) async => values[key] = value;
}

/// The Kotlin app's DataStore file, if this install still has one.
Future<Uint8List?> readKotlinSettingsFile() async {
  final file = File(p.join((await getApplicationSupportDirectory()).path, 'datastore', 'settings.preferences_pb'));
  return await file.exists() ? file.readAsBytes() : null;
}

/// App settings. Listen to it (it is a [ValueNotifier]) to rebuild when they change.
class SettingsRepository extends ValueNotifier<Settings> {
  SettingsRepository(this._store, {Future<Uint8List?> Function() legacyFile = readKotlinSettingsFile})
    : _legacyFile = legacyFile,
      super(const Settings());

  final SettingsStore _store;
  final Future<Uint8List?> Function() _legacyFile;

  // Same key names the Kotlin app used in DataStore.
  static const _name = 'name', _weight = 'weight_kg', _autoPause = 'auto_pause';
  static const _keepScreenOn = 'keep_screen_on', _onboarded = 'onboarded';
  static const _legacyChecked = 'legacy_checked';
  static const _stride = 'treadmill_stride_m';

  Settings get current => value;

  /// Loads settings; on the first run after updating from the Kotlin app, imports its settings once.
  Future<void> load() async {
    var all = await _store.readAll();
    if (all[_legacyChecked] != true) {
      await _importLegacy();
      await _store.write(_legacyChecked, true);
      all = await _store.readAll();
    }
    value = Settings(
      name: all[_name] as String? ?? '',
      weightKg: (all[_weight] as num?)?.toDouble() ?? 65.0,
      autoPause: all[_autoPause] as bool? ?? true,
      keepScreenOn: all[_keepScreenOn] as bool? ?? false,
      onboarded: all[_onboarded] as bool? ?? false,
      strideM: (all[_stride] as num?)?.toDouble() ?? Settings.defaultStrideM,
    );
  }

  Future<void> _importLegacy() async {
    final bytes = await _legacyFile();
    if (bytes == null) return;
    final Map<String, Object> old;
    try {
      old = LegacyDataStore.decode(bytes);
    } on FormatException {
      return; // A damaged file only costs the old settings, never the app.
    }
    for (final key in [_name, _weight, _autoPause, _keepScreenOn, _onboarded]) {
      final v = old[key];
      if (v is String || v is bool || v is double || v is int) await _store.write(key, v!);
    }
  }

  Future<void> setName(String v) async {
    final clean = v.trim();
    final name = clean.length > 24 ? clean.substring(0, 24) : clean;
    value = value.copyWith(name: name);
    await _store.write(_name, name);
  }

  Future<void> setWeight(double kg) async {
    final w = kg.clamp(20.0, 250.0);
    value = value.copyWith(weightKg: w);
    await _store.write(_weight, w);
  }

  Future<void> setAutoPause(bool on) async {
    value = value.copyWith(autoPause: on);
    await _store.write(_autoPause, on);
  }

  Future<void> setKeepScreenOn(bool on) async {
    value = value.copyWith(keepScreenOn: on);
    await _store.write(_keepScreenOn, on);
  }

  Future<void> setStride(double m) async {
    final v = m.clamp(minStrideM, maxStrideM);
    value = value.copyWith(strideM: v);
    await _store.write(_stride, v);
  }

  static const minStrideM = 0.3, maxStrideM = 1.6;

  Future<void> setOnboarded() async {
    value = value.copyWith(onboarded: true);
    await _store.write(_onboarded, true);
  }
}

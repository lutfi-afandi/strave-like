import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';
import 'package:jejak/data/activity_repository.dart';
import 'package:jejak/data/database.dart';
import 'package:jejak/data/legacy_datastore.dart';
import 'package:jejak/data/settings_repository.dart';
import 'package:jejak/domain/geo.dart';
import 'package:jejak/domain/models.dart';
import 'package:path/path.dart' as p;
import 'package:sqflite_common_ffi/sqflite_ffi.dart';

/// Builds a file exactly as the Kotlin app's Room left it: tables, Room's master table, user_version 1.
Future<String> makeRoomDatabase(Directory dir) async {
  final path = p.join(dir.path, 'jejak.db');
  final db = await databaseFactoryFfi.openDatabase(path);
  await db.execute(
    'CREATE TABLE IF NOT EXISTS `activities` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `startTime` INTEGER NOT NULL, `endTime` INTEGER NOT NULL, `distanceM` REAL NOT NULL, `movingTimeMs` INTEGER NOT NULL, `elapsedTimeMs` INTEGER NOT NULL, `avgSpeedMps` REAL NOT NULL, `maxSpeedMps` REAL NOT NULL, `elevationGainM` REAL NOT NULL, `calories` INTEGER NOT NULL, `preview` TEXT NOT NULL)',
  );
  await db.execute(
    'CREATE TABLE IF NOT EXISTS `track_points` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activityId` INTEGER NOT NULL, `time` INTEGER NOT NULL, `lat` REAL NOT NULL, `lon` REAL NOT NULL, `altitude` REAL, `speed` REAL, `accuracy` REAL NOT NULL, `segment` INTEGER NOT NULL, FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )',
  );
  await db.execute('CREATE INDEX IF NOT EXISTS `index_track_points_activityId` ON `track_points` (`activityId`)');
  await db.execute('CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)');
  await db.execute("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'abc')");
  await db.insert('activities', {
    'type': 'WALK',
    'title': 'OTW 70 kg',
    'startTime': 1000,
    'endTime': 61000,
    'distanceM': 33.3,
    'movingTimeMs': 8000,
    'elapsedTimeMs': 60000,
    'avgSpeedMps': 4.1,
    'maxSpeedMps': 4.1,
    'elevationGainM': 0.0,
    'calories': 1,
    'preview': '-6.20000,106.80000;-6.20030,106.80000',
  });
  // An unfinished one (endTime 0) must not show in the history.
  await db.insert('activities', {
    'type': 'RUN',
    'title': 'Lari Pagi',
    'startTime': 2000,
    'endTime': 0,
    'distanceM': 0.0,
    'movingTimeMs': 0,
    'elapsedTimeMs': 0,
    'avgSpeedMps': 0.0,
    'maxSpeedMps': 0.0,
    'elevationGainM': 0.0,
    'calories': 0,
    'preview': '',
  });
  for (var i = 0; i < 4; i++) {
    await db.insert('track_points', {
      'activityId': 1,
      'time': 1000 + i * 4000,
      'lat': -6.2 - i * 0.0001,
      'lon': 106.8,
      'altitude': null,
      'speed': null,
      'accuracy': 5.0,
      'segment': 0,
    });
  }
  await db.setVersion(1);
  await db.close();
  return path;
}

/// Minimal protobuf writer, to produce a DataStore file like the Kotlin app's.
class Pb {
  final _b = BytesBuilder();
  void varint(int v) {
    while (v >= 0x80) {
      _b.addByte((v & 0x7F) | 0x80);
      v >>= 7;
    }
    _b.addByte(v);
  }

  void tag(int field, int wire) => varint(field << 3 | wire);
  void bytes(int field, List<int> data) {
    tag(field, 2);
    varint(data.length);
    _b.add(data);
  }

  Uint8List done() => _b.toBytes();

  static Uint8List entry(String key, Uint8List value) =>
      (Pb()
            ..bytes(1, utf8.encode(key))
            ..bytes(2, value))
          .done();
}

Uint8List kotlinSettingsFile() {
  final double64 = ByteData(8)..setFloat64(0, 72.5, Endian.little);
  final map = Pb()
    ..bytes(1, Pb.entry('name', (Pb()..bytes(5, utf8.encode('Raka Ñ'))).done()))
    ..bytes(1, Pb.entry('weight_kg', Uint8List.fromList([7 << 3 | 1, ...double64.buffer.asUint8List()])))
    ..bytes(
      1,
      Pb.entry(
        'auto_pause',
        (Pb()
              ..tag(1, 0)
              ..varint(0))
            .done(),
      ),
    )
    ..bytes(
      1,
      Pb.entry(
        'onboarded',
        (Pb()
              ..tag(1, 0)
              ..varint(1))
            .done(),
      ),
    )
    ..bytes(9, utf8.encode('an unknown future field'));
  return map.done();
}

void main() {
  sqfliteFfiInit();
  late Directory dir;

  setUp(() async => dir = await Directory.systemTemp.createTemp('jejak_test'));
  tearDown(() async => dir.delete(recursive: true));

  group('treadmill distance', () {
    Future<(ActivityRepository, int)> treadmill({required double metersPerSecond}) async {
      final db = await JejakDatabase.open(path: p.join(dir.path, 't.db'), factory: databaseFactoryFfi);
      addTearDown(db.close);
      final id = await db.insert('activities', {
        'type': 'TREADMILL',
        'title': 'Treadmill Pagi',
        'startTime': 0,
        'endTime': 700000,
        'distanceM': metersPerSecond * 600,
        'movingTimeMs': 600000,
        'elapsedTimeMs': 700000,
        'avgSpeedMps': metersPerSecond,
        'maxSpeedMps': metersPerSecond,
        'elevationGainM': 0.0,
        'calories': 0,
        'preview': '',
      });
      // 600 s at a steady pace, 100 s paused, nothing after: segment 1 holds a single point.
      for (var i = 0; i <= 600; i++) {
        await db.insert('track_points', {
          'activityId': id,
          'time': i * 1000,
          'lat': Geo.latForDistance(i * metersPerSecond),
          'lon': 0.0,
          'accuracy': 0.0,
          'segment': 0,
        });
      }
      await db.insert('track_points', {
        'activityId': id,
        'time': 700000,
        'lat': Geo.latForDistance(600 * metersPerSecond),
        'lon': 0.0,
        'accuracy': 0.0,
        'segment': 1,
      });
      return (ActivityRepository(db, weightKg: () => 70), id);
    }

    test('scales a step-counted distance', () async {
      final (repo, id) = await treadmill(metersPerSecond: 1.5); // estimated 900 m
      expect(await repo.setTreadmillDistance(id, 1500), closeTo(900, 0.01));
      final a = (await repo.get(id))!;
      expect(a.distanceM, closeTo(1500, 0.01));
      expect(a.avgSpeedMps, closeTo(2.5, 0.0001));
      expect(a.calories, 108); // 9 km/h counts as running: 1.036 * 70 * 1.5
      final d = (await repo.detail(id))!;
      expect(d.stats.splits.first.durationMs, closeTo(400000, 2));
    });

    test('spreads the distance evenly when no steps were counted', () async {
      final (repo, id) = await treadmill(metersPerSecond: 0);
      expect(await repo.setTreadmillDistance(id, 600), 0);
      final a = (await repo.get(id))!;
      expect(a.distanceM, closeTo(600, 0.01));
      expect(a.movingTimeMs, 600000); // the pause adds no time
      expect(a.avgSpeedMps, closeTo(1, 0.0001));
    });
  });

  group('database left by the Kotlin app', () {
    test('history, detail, rename and cascading delete', () async {
      final db = await JejakDatabase.open(path: await makeRoomDatabase(dir), factory: databaseFactoryFfi);
      addTearDown(db.close);
      final repo = ActivityRepository(db, weightKg: () => 70);

      final history = await repo.history();
      expect(history.map((a) => a.title), ['OTW 70 kg']);
      expect(history.single.type, ActivityType.WALK);

      final d = (await repo.detail(1))!;
      expect(d.points.length, 4);
      expect(d.stats.distanceM, closeTo(33.4, 0.5));
      expect(d.stats.movingTimeMs, 12000);

      // The list re-emits after each change. Wait for each emission before the next edit.
      final seen = <List<String>>[];
      final sub = repo.watchHistory().listen((l) => seen.add([for (final a in l) a.title]));
      addTearDown(sub.cancel);
      Future<void> emissions(int n) async {
        while (seen.length < n) {
          await Future<void>.delayed(const Duration(milliseconds: 5));
        }
      }

      await emissions(1);
      expect(seen.last, ['OTW 70 kg']);
      await repo.rename(1, 'Jalan pagi di taman');
      await emissions(2);
      expect(seen.last, ['Jalan pagi di taman']);
      await repo.delete(1);
      await emissions(3);
      expect(seen.last, isEmpty);
      expect(await repo.points(1), isEmpty); // points went with it
    });

    test('a fresh install creates the same schema', () async {
      final db = await JejakDatabase.open(path: p.join(dir.path, 'new.db'), factory: databaseFactoryFfi);
      expect(await db.getVersion(), 1);
      final tables = await db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'");
      expect(tables.map((t) => t['name']), containsAll(['activities', 'track_points']));
      await db.close();
    });
  });

  test('route preview round-trips', () {
    final pts = [
      for (var i = 0; i < 200; i++) TrackPoint(time: i, lat: -6.2 + i * 1e-5, lon: 106.8, accuracy: 5, segment: 0),
    ];
    final encoded = ActivityRepository.encodePreview(pts);
    final decoded = ActivityRepository.decodePreview(encoded);
    expect(decoded.length, 101); // every 2nd point + the last
    expect(decoded.last.$1, closeTo(pts.last.lat, 1e-5));
    expect(ActivityRepository.decodePreview('rusak;1,2,3;-6.2,x'), isEmpty);
  });

  group('settings', () {
    test('imports the Kotlin app settings once', () async {
      final store = MemorySettingsStore();
      var reads = 0;
      final repo = SettingsRepository(
        store,
        legacyFile: () async {
          reads++;
          return kotlinSettingsFile();
        },
      );
      await repo.load();
      expect(repo.current.name, 'Raka Ñ');
      expect(repo.current.weightKg, 72.5);
      expect(repo.current.autoPause, isFalse);
      expect(repo.current.onboarded, isTrue);
      expect(repo.current.keepScreenOn, isFalse); // absent → default

      await repo.setName('  Nama yang panjang sekali melebihi batas  ');
      await SettingsRepository(
        store,
        legacyFile: () async {
          reads++;
          return kotlinSettingsFile();
        },
      ).load();
      expect(reads, 1); // never imported twice, so later edits stick
      expect(store.values['name'], 'Nama yang panjang sekali');
    });

    test('a damaged legacy file is ignored', () async {
      final repo = SettingsRepository(MemorySettingsStore(), legacyFile: () async => Uint8List.fromList([10, 99, 1]));
      await repo.load();
      expect(repo.current.name, '');
      expect(repo.current.onboarded, isFalse);
    });

    test('decoder reads every value kind', () {
      final f32 = ByteData(4)..setFloat32(0, 1.5, Endian.little);
      final file =
          (Pb()
                ..bytes(
                  1,
                  Pb.entry(
                    'i',
                    (Pb()
                          ..tag(3, 0)
                          ..varint(42))
                        .done(),
                  ),
                )
                ..bytes(
                  1,
                  Pb.entry(
                    'l',
                    (Pb()
                          ..tag(4, 0)
                          ..varint(1 << 40))
                        .done(),
                  ),
                )
                ..bytes(1, Pb.entry('f', Uint8List.fromList([2 << 3 | 5, ...f32.buffer.asUint8List()])))
                ..bytes(
                  1,
                  Pb.entry(
                    's',
                    (Pb()..bytes(
                          6,
                          (Pb()
                                ..bytes(1, utf8.encode('a'))
                                ..bytes(1, utf8.encode('b')))
                              .done(),
                        ))
                        .done(),
                  ),
                ))
              .done();
      expect(LegacyDataStore.decode(file), {
        'i': 42,
        'l': 1 << 40,
        'f': 1.5,
        's': ['a', 'b'],
      });
    });
  });
}

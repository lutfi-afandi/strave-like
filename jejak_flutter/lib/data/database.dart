import 'package:path/path.dart' as p;
import 'package:sqflite/sqflite.dart';

/// Opens `jejak.db` with exactly the schema Room created in the Kotlin app (version 1).
///
/// Once the Flutter app takes over the Kotlin app's package id, it finds the old file in the same
/// `databases/` folder and simply keeps using it: there is no data migration. Room's own
/// bookkeeping table (`room_master_table`) is left alone.
abstract final class JejakDatabase {
  static const fileName = 'jejak.db';
  static const version = 1;

  // Copied from app/schemas/com.mecut.track.data.AppDatabase/1.json; keep byte-for-byte compatible.
  static const _schema = [
    'CREATE TABLE IF NOT EXISTS `activities` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, '
        '`title` TEXT NOT NULL, `startTime` INTEGER NOT NULL, `endTime` INTEGER NOT NULL, `distanceM` REAL NOT NULL, '
        '`movingTimeMs` INTEGER NOT NULL, `elapsedTimeMs` INTEGER NOT NULL, `avgSpeedMps` REAL NOT NULL, '
        '`maxSpeedMps` REAL NOT NULL, `elevationGainM` REAL NOT NULL, `calories` INTEGER NOT NULL, `preview` TEXT NOT NULL)',
    'CREATE TABLE IF NOT EXISTS `track_points` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, '
        '`activityId` INTEGER NOT NULL, `time` INTEGER NOT NULL, `lat` REAL NOT NULL, `lon` REAL NOT NULL, '
        '`altitude` REAL, `speed` REAL, `accuracy` REAL NOT NULL, `segment` INTEGER NOT NULL, '
        'FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )',
    'CREATE INDEX IF NOT EXISTS `index_track_points_activityId` ON `track_points` (`activityId`)',
  ];

  /// [path] and [factory] are for tests; the app uses the platform databases folder.
  static Future<Database> open({String? path, DatabaseFactory? factory}) async {
    final f = factory ?? databaseFactory;
    final file = path ?? p.join(await f.getDatabasesPath(), fileName);
    return f.openDatabase(
      file,
      options: OpenDatabaseOptions(
        version: version,
        onConfigure: (db) async {
          // Deleting an activity cascades to its points, as it did under Room.
          await db.execute('PRAGMA foreign_keys = ON');
          // The native recorder (stage 3) writes through its own connection; WAL lets both work at once.
          await db.rawQuery('PRAGMA journal_mode = WAL');
        },
        onCreate: (db, _) async {
          for (final sql in _schema) {
            await db.execute(sql);
          }
        },
      ),
    );
  }
}

import 'dart:convert';
import 'dart:typed_data';

/// Reads a Jetpack DataStore `*.preferences_pb` file, the format the Kotlin app kept its settings in.
///
/// The file is a protobuf `PreferenceMap { map<string, Value> preferences = 1; }` where `Value` holds one
/// of: boolean (1), float (2), integer (3), long (4), string (5), string_set (6), double (7), bytes (8).
/// Unknown fields are skipped, so a newer file never breaks the import.
abstract final class LegacyDataStore {
  static Map<String, Object> decode(Uint8List bytes) {
    final out = <String, Object>{};
    final r = _Reader(bytes);
    while (!r.done) {
      final (field, wire) = r.tag();
      if (field == 1 && wire == 2) {
        final entry = r.sub();
        String? key;
        Object? value;
        while (!entry.done) {
          final (f, w) = entry.tag();
          if (f == 1 && w == 2) {
            key = entry.string();
          } else if (f == 2 && w == 2) {
            value = _value(entry.sub());
          } else {
            entry.skip(w);
          }
        }
        if (key != null && value != null) out[key] = value;
      } else {
        r.skip(wire);
      }
    }
    return out;
  }

  static Object? _value(_Reader r) {
    Object? v;
    while (!r.done) {
      final (f, w) = r.tag();
      switch ((f, w)) {
        case (1, 0):
          v = r.varint() != 0;
        case (2, 5):
          v = r.float32();
        case (3, 0):
          v = r.varint().toSigned(32);
        case (4, 0):
          v = r.varint();
        case (5, 2):
          v = r.string();
        case (6, 2):
          final set = r.sub();
          final strings = <String>[];
          while (!set.done) {
            final (sf, sw) = set.tag();
            if (sf == 1 && sw == 2) {
              strings.add(set.string());
            } else {
              set.skip(sw);
            }
          }
          v = strings;
        case (7, 1):
          v = r.float64();
        default:
          r.skip(w);
      }
    }
    return v;
  }
}

class _Reader {
  _Reader(this._b, [this._pos = 0, int? end]) : _end = end ?? _b.length;
  final Uint8List _b;
  int _pos;
  final int _end;

  bool get done => _pos >= _end;

  int varint() {
    var result = 0, shift = 0;
    while (true) {
      if (_pos >= _end) throw const FormatException('Truncated varint');
      final byte = _b[_pos++];
      result |= (byte & 0x7F) << shift;
      if (byte & 0x80 == 0) return result;
      shift += 7;
      if (shift > 63) throw const FormatException('Varint too long');
    }
  }

  (int, int) tag() {
    final t = varint();
    return (t >> 3, t & 7);
  }

  _Reader sub() {
    final len = varint();
    if (_pos + len > _end) throw const FormatException('Truncated field');
    final r = _Reader(_b, _pos, _pos + len);
    _pos += len;
    return r;
  }

  String string() {
    final s = sub();
    return utf8.decode(Uint8List.sublistView(_b, s._pos, s._end));
  }

  double float32() {
    final v = ByteData.sublistView(_b, _pos, _pos + 4).getFloat32(0, Endian.little);
    _pos += 4;
    return v;
  }

  double float64() {
    final v = ByteData.sublistView(_b, _pos, _pos + 8).getFloat64(0, Endian.little);
    _pos += 8;
    return v;
  }

  void skip(int wire) {
    switch (wire) {
      case 0:
        varint();
      case 1:
        _pos += 8;
      case 2:
        sub();
      case 5:
        _pos += 4;
      default:
        throw FormatException('Unsupported wire type $wire');
    }
  }
}

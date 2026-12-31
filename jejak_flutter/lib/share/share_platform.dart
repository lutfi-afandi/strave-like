import 'dart:ui' as ui;

import 'package:flutter/services.dart';

/// Dart side of the native ShareBridge: encoding, sharing, Instagram Story and gallery saving.
abstract final class SharePlatform {
  static const _ch = MethodChannel('jejak/share');

  static Future<bool> isInstagramInstalled() async => await _ch.invokeMethod<bool>('isInstagramInstalled') ?? false;

  static Future<Map<String, Object>> _pixels(ui.Image image, bool png) async {
    final data = await image.toByteData(format: ui.ImageByteFormat.rawRgba);
    return {'rgba': data!.buffer.asUint8List(), 'width': image.width, 'height': image.height, 'png': png};
  }

  /// Writes [image] as PNG (transparent sticker) or JPEG into cache/shared and returns its path.
  static Future<String> encode(ui.Image image, {required bool png}) async =>
      (await _ch.invokeMethod<String>('encode', await _pixels(image, png)))!;

  static Future<void> share(String path, String mime) => _ch.invokeMethod('share', {'path': path, 'mime': mime});

  static Future<bool> instagramStory(String path, {required bool asSticker}) async =>
      await _ch.invokeMethod<bool>('instagramStory', {'path': path, 'asSticker': asSticker}) ?? false;

  /// Saves to Pictures/Jejak; the native side shows the "Tersimpan" toast like the Kotlin app.
  static Future<bool> saveToGallery(ui.Image image, {required bool png}) async =>
      await _ch.invokeMethod<bool>('saveToGallery', await _pixels(image, png)) ?? false;
}

import 'package:flutter/material.dart';
import 'package:maplibre_gl/maplibre_gl.dart';

import '../domain/models.dart';
import '../theme/jejak_colors.dart';

const _styleLight = 'https://tiles.openfreemap.org/styles/liberty';
const _styleDark = 'https://tiles.openfreemap.org/styles/dark';
const _defaultCenter = LatLng(-6.1754, 106.8272); // Monas, Jakarta
const _routeSource = 'route', _headSource = 'head';

/// Vector map (MapLibre + free OpenFreeMap tiles) that draws the route, like the Kotlin RouteMap.
/// [follow] keeps the camera on the latest point; otherwise it fits the whole route.
class RouteMap extends StatefulWidget {
  const RouteMap({
    super.key,
    required this.points,
    this.follow = false,
    this.interactive = true,
    this.bottomInset = 0,
    this.topInset = 0,
  });

  final List<TrackPoint> points;
  final bool follow, interactive;

  /// Space covered by overlays (logical px), so the route is framed between them.
  final double bottomInset, topInset;

  @override
  State<RouteMap> createState() => _RouteMapState();
}

class _RouteMapState extends State<RouteMap> {
  MapLibreMapController? _map;
  bool _styleReady = false;
  int _drawn = -1;

  @override
  void didUpdateWidget(RouteMap old) {
    super.didUpdateWidget(old);
    if (old.points.length != widget.points.length ||
        old.bottomInset != widget.bottomInset ||
        old.topInset != widget.topInset ||
        old.follow != widget.follow) {
      _sync();
    }
  }

  Future<void> _onStyleLoaded() async {
    final m = _map;
    if (m == null) return;
    await m.addGeoJsonSource(_routeSource, _empty);
    await m.addGeoJsonSource(_headSource, _empty);
    await m.addLineLayer(
      _routeSource,
      'route-casing',
      const LineLayerProperties(lineColor: '#FFFFFF', lineWidth: 9, lineCap: 'round', lineJoin: 'round'),
    );
    await m.addLineLayer(
      _routeSource,
      'route-line',
      const LineLayerProperties(lineColor: '#059669', lineWidth: 5, lineCap: 'round', lineJoin: 'round'),
    );
    await m.addCircleLayer(
      _headSource,
      'route-head',
      const CircleLayerProperties(
        circleRadius: 7,
        circleColor: '#0E1A16',
        circleStrokeColor: '#FFFFFF',
        circleStrokeWidth: 3,
      ),
    );
    _styleReady = true;
    _drawn = -1;
    await _sync();
  }

  static const _empty = {'type': 'FeatureCollection', 'features': <Object>[]};

  Future<void> _sync() async {
    final m = _map;
    if (m == null || !_styleReady) return;
    final pts = widget.points;
    if (widget.follow) await m.updateContentInsets(EdgeInsets.only(top: widget.topInset, bottom: widget.bottomInset));
    if (_drawn != pts.length) {
      _drawn = pts.length;
      final segments = <int, List<List<double>>>{};
      for (final p in pts) {
        (segments[p.segment] ??= []).add([p.lon, p.lat]);
      }
      await m.setGeoJsonSource(_routeSource, {
        'type': 'FeatureCollection',
        'features': [
          {
            'type': 'Feature',
            'properties': <String, Object>{},
            'geometry': {
              'type': 'MultiLineString',
              'coordinates': [
                for (final s in segments.values)
                  if (s.length >= 2) s,
              ],
            },
          },
        ],
      });
      final last = pts.isEmpty ? null : pts.last;
      await m.setGeoJsonSource(
        _headSource,
        last == null
            ? _empty
            : {
                'type': 'FeatureCollection',
                'features': [
                  {
                    'type': 'Feature',
                    'properties': <String, Object>{},
                    'geometry': {
                      'type': 'Point',
                      'coordinates': [last.lon, last.lat],
                    },
                  },
                ],
              },
      );
    }
    if (pts.isEmpty) return;
    final last = pts.last;
    if (widget.follow) {
      await m.animateCamera(
        CameraUpdate.newLatLngZoom(LatLng(last.lat, last.lon), 16),
        duration: const Duration(milliseconds: 600),
      );
    } else if (pts.length >= 2) {
      var s = pts.first.lat, w = pts.first.lon, n = s, e = w;
      for (final p in pts) {
        if (p.lat < s) s = p.lat;
        if (p.lat > n) n = p.lat;
        if (p.lon < w) w = p.lon;
        if (p.lon > e) e = p.lon;
      }
      // Kotlin used 80 px around the route, about 30 dp on a typical phone.
      await m.moveCamera(
        CameraUpdate.newLatLngBounds(
          LatLngBounds(southwest: LatLng(s, w), northeast: LatLng(n, e)),
          left: 30,
          right: 30,
          top: 30 + widget.topInset,
          bottom: 30 + widget.bottomInset,
        ),
      );
    } else {
      await m.moveCamera(CameraUpdate.newLatLngZoom(LatLng(last.lat, last.lon), 16));
    }
  }

  @override
  Widget build(BuildContext context) {
    final interactive = widget.interactive;
    return MapLibreMap(
      // A new style means a new map: rebuild on theme change like the Kotlin LaunchedEffect(dark).
      key: ValueKey(context.isDark),
      styleString: context.isDark ? _styleDark : _styleLight,
      initialCameraPosition: const CameraPosition(target: _defaultCenter, zoom: 12),
      onMapCreated: (c) => _map = c,
      onStyleLoadedCallback: () {
        _styleReady = false;
        _onStyleLoaded();
      },
      compassEnabled: false,
      logoEnabled: false,
      attributionButtonPosition: AttributionButtonPosition.bottomRight,
      rotateGesturesEnabled: interactive,
      scrollGesturesEnabled: interactive,
      zoomGesturesEnabled: interactive,
      tiltGesturesEnabled: interactive,
      doubleClickZoomEnabled: interactive,
      dragEnabled: interactive,
      annotationOrder: const [],
    );
  }
}

import 'package:flutter/material.dart';

/// Material motion timings, as in the Kotlin JejakNavHost: the outgoing screen fades quickly,
/// the incoming one takes the rest.
const motionMs = 300;
const _outMs = 90;
const _slide = 30.0;

/// Interval of a [motionMs] animation that starts after the outgoing fade.
const _afterOut = Interval(_outMs / motionMs, 1);
const _outOnly = Interval(0, _outMs / motionMs);

/// Shared axis X (drill-down): forward slides in from the right, back reverses it.
class SharedAxisRoute<T> extends PageRouteBuilder<T> {
  SharedAxisRoute(Widget page)
    : super(
        transitionDuration: const Duration(milliseconds: motionMs),
        reverseTransitionDuration: const Duration(milliseconds: motionMs),
        pageBuilder: (_, _, _) => page,
        transitionsBuilder: (context, animation, secondary, child) =>
            _SharedAxis(animation: animation, secondary: secondary, child: child),
      );
}

class _SharedAxis extends StatelessWidget {
  const _SharedAxis({required this.animation, required this.secondary, required this.child});
  final Animation<double> animation, secondary;
  final Widget child;

  @override
  Widget build(BuildContext context) => AnimatedBuilder(
    animation: Listenable.merge([animation, secondary]),
    child: child,
    builder: (context, child) {
      // Entering (or coming back when popping): slide from +30 and fade in after the out phase.
      final inT = Curves.fastOutSlowIn.transform(animation.value);
      final inFade = Curves.linearToEaseOut.transform(_afterOut.transform(animation.value));
      // Being covered by a newer screen: slide to -30 and fade out quickly.
      final outT = Curves.fastOutSlowIn.transform(secondary.value);
      // Covered screen coming back (pop): fades in after the out phase, like Compose's popEnter.
      final outFade = secondary.status == AnimationStatus.reverse
          ? Curves.linearToEaseOut.transform(_afterOut.transform(1 - secondary.value))
          : 1 - Curves.easeIn.transform(_outOnly.transform(secondary.value));
      final dx = (1 - inT) * _slide - outT * _slide;
      // When popping, the leaving screen fades within the first 90 ms, not over the whole duration.
      final opacity = animation.status == AnimationStatus.reverse
          ? 1 - Curves.easeIn.transform(_outOnly.transform(1 - animation.value))
          : inFade;
      return Opacity(
        opacity: (opacity * outFade).clamp(0.0, 1.0),
        child: Transform.translate(offset: Offset(dx, 0), child: child),
      );
    },
  );
}

/// Fade through (tabs): siblings with no spatial relation, so no slide, just a soft zoom in.
/// Keeps every visited tab alive so its scroll position survives, like Compose's saveState.
class FadeThroughTabs extends StatefulWidget {
  const FadeThroughTabs({super.key, required this.index, required this.builders});
  final int index;
  final List<WidgetBuilder> builders;

  @override
  State<FadeThroughTabs> createState() => _FadeThroughTabsState();
}

class _FadeThroughTabsState extends State<FadeThroughTabs> with SingleTickerProviderStateMixin {
  late final _c = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: motionMs),
    value: 1,
  );
  late int _current = widget.index;
  int? _previous;
  late final _built = <int, Widget>{};

  @override
  void didUpdateWidget(FadeThroughTabs old) {
    super.didUpdateWidget(old);
    if (widget.index != _current) {
      _previous = _current;
      _current = widget.index;
      _c.forward(from: 0).then((_) {
        if (mounted) setState(() => _previous = null);
      });
    }
  }

  @override
  void dispose() {
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    _built.putIfAbsent(_current, () => Builder(builder: widget.builders[_current]));
    return AnimatedBuilder(
      animation: _c,
      builder: (context, _) {
        final t = _c.value;
        final inT = _afterOut.transform(t);
        return Stack(
          fit: StackFit.expand,
          children: [
            for (final MapEntry(key: i, value: page) in _built.entries)
              _layer(
                i,
                page,
                visible: i == _current || i == _previous,
                opacity: i == _current
                    ? Curves.linearToEaseOut.transform(inT)
                    : i == _previous
                    ? 1 - Curves.easeIn.transform(_outOnly.transform(t))
                    : 0,
                scale: i == _current ? 0.92 + 0.08 * Curves.fastOutSlowIn.transform(inT) : 1,
              ),
          ],
        );
      },
    );
  }

  Widget _layer(int i, Widget page, {required bool visible, required double opacity, required double scale}) =>
      Offstage(
        key: ValueKey(i),
        offstage: !visible,
        child: TickerMode(
          enabled: i == _current,
          child: IgnorePointer(
            ignoring: i != _current,
            child: Opacity(
              opacity: opacity.clamp(0.0, 1.0),
              child: Transform.scale(scale: scale, child: page),
            ),
          ),
        ),
      );
}

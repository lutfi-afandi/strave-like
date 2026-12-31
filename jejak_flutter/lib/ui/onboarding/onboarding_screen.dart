import 'package:flutter/material.dart';
import 'package:permission_handler/permission_handler.dart';

import '../../app/services.dart';
import '../../theme/jejak_colors.dart';
import '../../widgets/brand_text.dart';
import '../../widgets/cards.dart';
import '../../widgets/controls.dart';
import '../../widgets/topo.dart';
import '../settings/settings_screen.dart' show WeightField;

const _steps = 3;

/// First-run setup: welcome, profile (name, weight), permissions.
/// Everything here can be changed later in Pengaturan; skipping is always allowed.
class OnboardingScreen extends StatefulWidget {
  const OnboardingScreen({super.key, required this.onDone});
  final VoidCallback onDone;

  @override
  State<OnboardingScreen> createState() => _OnboardingScreenState();
}

class _OnboardingScreenState extends State<OnboardingScreen> {
  var _step = 0, _prevStep = 0;
  final _name = TextEditingController();
  double _weight = 65;

  @override
  void dispose() {
    _name.dispose();
    super.dispose();
  }

  void _go(int step) => setState(() {
    _prevStep = _step;
    _step = step;
  });

  void _saveProfile() {
    final s = context.services.settings;
    if (_name.text.trim().isNotEmpty) s.setName(_name.text);
    s.setWeight(_weight.truncateToDouble());
    _go(2);
  }

  @override
  Widget build(BuildContext context) {
    final forward = _step >= _prevStep;
    return PopScope(
      canPop: _step == 0,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop && _step > 0) _go(_step - 1);
      },
      child: Scaffold(
        body: SafeArea(
          child: Column(
            children: [
              // Header: back + progress segments
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                child: Row(
                  children: [
                    SizedBox.square(
                      dimension: 48,
                      child: _step > 0
                          ? SquareIconButton(
                              icon: Icons.arrow_back_rounded,
                              tooltip: 'Kembali',
                              onPressed: () => _go(_step - 1),
                            )
                          : null,
                    ),
                    const SizedBox(width: 16),
                    Expanded(
                      child: Semantics(label: 'Langkah ${_step + 1} dari $_steps', child: _Progress(_step)),
                    ),
                    const SizedBox(width: 64),
                  ],
                ),
              ),
              Expanded(
                child: AnimatedSwitcher(
                  duration: const Duration(milliseconds: 320),
                  reverseDuration: const Duration(milliseconds: 240),
                  transitionBuilder: (child, animation) {
                    final incoming = child.key == ValueKey(_step);
                    final dir = forward ? 1.0 : -1.0;
                    // Incoming slides a quarter width in from the travel side; outgoing leaves the other way.
                    final from = Offset((incoming ? 0.25 : -0.25) * dir, 0);
                    return FadeTransition(
                      opacity: animation,
                      child: SlideTransition(
                        position: Tween(begin: from, end: Offset.zero).animate(animation),
                        child: child,
                      ),
                    );
                  },
                  child: KeyedSubtree(
                    key: ValueKey(_step),
                    child: switch (_step) {
                      0 => _Welcome(onNext: () => _go(1)),
                      1 => _Profile(
                        name: _name,
                        weight: _weight,
                        onWeight: (w) => setState(() => _weight = w),
                        onNext: _saveProfile,
                      ),
                      _ => _Permissions(onFinish: widget.onDone),
                    },
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Progress extends StatelessWidget {
  const _Progress(this.step);
  final int step;

  @override
  Widget build(BuildContext context) => Row(
    children: [
      for (var i = 0; i < _steps; i++) ...[
        if (i > 0) const SizedBox(width: 6),
        Expanded(
          child: AnimatedContainer(
            duration: const Duration(milliseconds: 300),
            height: 5,
            decoration: BoxDecoration(
              color: i <= step ? context.cs.primary : context.jc.cardLine,
              borderRadius: BorderRadius.circular(3),
            ),
          ),
        ),
      ],
    ],
  );
}

/// Shared layout: scrollable content with a sticky primary action at the bottom.
class _StepScaffold extends StatelessWidget {
  const _StepScaffold({required this.action, required this.children});
  final List<Widget> action, children;

  @override
  Widget build(BuildContext context) => Column(
    children: [
      Expanded(
        child: SingleChildScrollView(
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: children),
        ),
      ),
      Padding(
        padding: const EdgeInsets.fromLTRB(24, 8, 24, 16),
        child: Column(children: action),
      ),
    ],
  );
}

class _Welcome extends StatelessWidget {
  const _Welcome({required this.onNext});
  final VoidCallback onNext;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return _StepScaffold(
      action: [InkButton('Mulai', onPressed: onNext)],
      children: [
        ClipRRect(
          borderRadius: BorderRadius.circular(28),
          child: Container(
            height: 168,
            width: double.infinity,
            color: jc.mint,
            child: TopoBox(
              color: jc.topo.withValues(alpha: 0.16),
              seed: 31,
              hills: 2,
              rings: 8,
              child: const Center(child: Wordmark(fontSize: 64)),
            ),
          ),
        ),
        const SizedBox(height: 24),
        Semantics(
          header: true,
          child: Text('Rekam setiap langkah, bagikan jejakmu.', style: context.tt.headlineMedium),
        ),
        const SizedBox(height: 10),
        Text(
          'Lari, jalan, atau gowes. Jejak mencatat rute, jarak, dan pace-mu, lalu mengubahnya jadi gambar yang siap dipamerkan.',
          style: context.tt.bodyLarge?.copyWith(color: jc.muted),
        ),
        const SizedBox(height: 24),
        const _Feature(Icons.route_rounded, 'Rute GPS akurat', 'Tetap merekam walau layar mati'),
        const _Feature(Icons.insights_rounded, 'Statistik lengkap', 'Pace, split per km, elevasi, kalori'),
        const _Feature(Icons.ios_share_rounded, 'Siap dibagikan', 'Gambar 9:16 untuk Story dalam sekali ketuk'),
      ],
    );
  }
}

class _IconBadge extends StatelessWidget {
  const _IconBadge(this.icon);
  final IconData icon;

  @override
  Widget build(BuildContext context) => Container(
    width: 44,
    height: 44,
    decoration: BoxDecoration(color: context.jc.mint, borderRadius: BorderRadius.circular(14)),
    child: Icon(icon, size: 22, color: context.jc.onMint),
  );
}

class _Feature extends StatelessWidget {
  const _Feature(this.icon, this.title, this.body);
  final IconData icon;
  final String title, body;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 8),
    child: Row(
      children: [
        _IconBadge(icon),
        const SizedBox(width: 14),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(title, style: context.tt.titleSmall),
              Text(body, style: context.tt.bodySmall?.copyWith(color: context.jc.muted)),
            ],
          ),
        ),
      ],
    ),
  );
}

class _Profile extends StatelessWidget {
  const _Profile({required this.name, required this.weight, required this.onWeight, required this.onNext});
  final TextEditingController name;
  final double weight;
  final ValueChanged<double> onWeight;
  final VoidCallback onNext;

  @override
  Widget build(BuildContext context) => _StepScaffold(
    action: [
      InkButton(
        'Lanjut',
        onPressed: () {
          FocusScope.of(context).unfocus();
          onNext();
        },
      ),
    ],
    children: [
      const SizedBox(height: 12),
      Semantics(header: true, child: ScriptText('Kenalan dulu, yuk', fontSize: 36, gradient: brandGradient(context))),
      const SizedBox(height: 6),
      Text(
        'Namamu dipakai untuk menyapa, berat badan untuk menghitung kalori. Bisa diubah kapan saja di Pengaturan.',
        style: context.tt.bodyMedium?.copyWith(color: context.jc.muted),
      ),
      const SizedBox(height: 24),
      JCard(
        child: Column(
          children: [
            TextField(
              controller: name,
              maxLength: 24,
              buildCounter: (_, {required currentLength, required isFocused, maxLength}) => null,
              decoration: const InputDecoration(labelText: 'Nama panggilan', hintText: 'mis. Raka'),
              textCapitalization: TextCapitalization.words,
              textInputAction: TextInputAction.done,
            ),
            const SizedBox(height: 20),
            WeightField(value: weight, onChanged: onWeight),
          ],
        ),
      ),
    ],
  );
}

class _Permissions extends StatefulWidget {
  const _Permissions({required this.onFinish});
  final VoidCallback onFinish;

  @override
  State<_Permissions> createState() => _PermissionsState();
}

class _PermissionsState extends State<_Permissions> {
  bool _location = false, _notif = false, _asked = false, _checked = false;

  @override
  void initState() {
    super.initState();
    _refresh().then((_) {
      // Everything already allowed (e.g. reinstall with granted permissions): nothing to ask.
      if (mounted) setState(() => _asked = _asked || (_location && _notif));
    });
  }

  Future<void> _refresh() async {
    final loc = await Permission.location.isGranted;
    final notif = await Permission.notification.isGranted;
    if (mounted) {
      setState(() {
        _location = loc;
        _notif = notif;
        _checked = true;
      });
    }
  }

  Future<void> _request() async {
    await [Permission.location, Permission.notification].request();
    await _refresh();
    if (mounted) setState(() => _asked = true);
  }

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final allGranted = _location && _notif;
    return _StepScaffold(
      action: !_checked
          ? const [SizedBox(height: 56)]
          : allGranted || _asked
          ? [InkButton(allGranted ? 'Selesai, ayo bergerak!' : 'Lanjut ke aplikasi', onPressed: widget.onFinish)]
          : [
              InkButton('Izinkan', onPressed: _request),
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: SizedBox(
                  width: double.infinity,
                  child: TextButton(
                    onPressed: widget.onFinish,
                    child: Text('Nanti saja', style: TextStyle(color: jc.muted)),
                  ),
                ),
              ),
            ],
      children: [
        const SizedBox(height: 12),
        Semantics(header: true, child: ScriptText('Satu langkah lagi', fontSize: 36, gradient: brandGradient(context))),
        const SizedBox(height: 6),
        Text(
          'Supaya rekamanmu akurat dan tidak terputus, Jejak butuh dua izin ini. Datamu tetap di HP, tidak dikirim ke mana pun.',
          style: context.tt.bodyMedium?.copyWith(color: jc.muted),
        ),
        const SizedBox(height: 24),
        _PermissionCard(
          Icons.location_on_rounded,
          'Lokasi presisi',
          'Untuk menggambar rute dan menghitung jarak. Hanya dipakai saat kamu merekam.',
          _location,
        ),
        const SizedBox(height: 12),
        _PermissionCard(
          Icons.notifications_rounded,
          'Notifikasi',
          'Menampilkan jarak dan waktu selama merekam, dan menjaga rekaman tetap jalan saat layar mati.',
          _notif,
        ),
        if (_asked && !allGranted) ...[
          const SizedBox(height: 16),
          Text(
            'Tidak apa-apa. Kamu bisa mengizinkannya nanti saat pertama kali menekan Mulai.',
            style: context.tt.bodySmall?.copyWith(color: jc.muted),
          ),
        ],
      ],
    );
  }
}

class _PermissionCard extends StatelessWidget {
  const _PermissionCard(this.icon, this.title, this.body, this.granted);
  final IconData icon;
  final String title, body;
  final bool granted;

  @override
  Widget build(BuildContext context) => MergeSemantics(
    child: JCard(
      child: Row(
        children: [
          _IconBadge(icon),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title, style: context.tt.titleSmall),
                Text(body, style: context.tt.bodySmall?.copyWith(color: context.jc.muted)),
              ],
            ),
          ),
          if (granted) ...[
            const SizedBox(width: 8),
            Icon(Icons.check_circle_rounded, color: context.cs.primary, semanticLabel: 'Diizinkan'),
          ],
        ],
      ),
    ),
  );
}

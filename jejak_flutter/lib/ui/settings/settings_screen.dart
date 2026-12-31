import 'package:flutter/material.dart';
import 'package:package_info_plus/package_info_plus.dart';

import '../../app/services.dart';
import '../../data/settings_repository.dart';
import '../../theme/jejak_colors.dart';
import '../../theme/typography.dart';
import '../../widgets/brand_text.dart';
import '../../widgets/cards.dart';
import '../../widgets/topo.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({super.key});

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  late final SettingsRepository _repo = context.services.settings;
  late final _name = TextEditingController(text: _repo.current.name);
  final _nameFocus = FocusNode();
  late double _weight = _repo.current.weightKg;
  bool _hadFocus = false;
  String? _version;

  @override
  void initState() {
    super.initState();
    _repo.addListener(_onSettings);
    // Save on leaving the field; only real edits, so a field that never had focus can't wipe the name.
    _nameFocus.addListener(() {
      if (_nameFocus.hasFocus) {
        _hadFocus = true;
      } else if (_hadFocus) {
        _saveName();
      }
    });
    PackageInfo.fromPlatform().then((i) {
      if (mounted) setState(() => _version = i.version);
    });
  }

  void _onSettings() {
    final s = _repo.current;
    if (!_nameFocus.hasFocus && _name.text != s.name) _name.text = s.name;
    if (_weight != s.weightKg) setState(() => _weight = s.weightKg);
  }

  void _saveName() {
    if (_name.text.trim() != _repo.current.name) _repo.setName(_name.text);
  }

  @override
  void dispose() {
    // Typed a name and switched tab without pressing Done: keep it.
    if (_hadFocus) _saveName();
    _repo.removeListener(_onSettings);
    _name.dispose();
    _nameFocus.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return ValueListenableBuilder<Settings>(
      valueListenable: _repo,
      builder: (context, settings, _) => Stack(
        children: [
          ListView(
            padding: EdgeInsets.fromLTRB(20, MediaQuery.paddingOf(context).top + 12, 20, 24),
            children: [
              Semantics(header: true, child: Text('Pengaturan', style: context.tt.headlineLarge)),
              const _Group('Profil'),
              JCard(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    TextField(
                      controller: _name,
                      focusNode: _nameFocus,
                      maxLength: 24,
                      buildCounter: (_, {required currentLength, required isFocused, maxLength}) => null,
                      decoration: const InputDecoration(labelText: 'Nama panggilan'),
                      textCapitalization: TextCapitalization.words,
                      textInputAction: TextInputAction.done,
                      onSubmitted: (_) {
                        _saveName();
                        _nameFocus.unfocus();
                      },
                    ),
                    const SizedBox(height: 20),
                    _WeightHeader(_weight),
                    Text('Dipakai untuk memperkirakan kalori', style: context.tt.bodySmall?.copyWith(color: jc.muted)),
                    _WeightSlider(
                      value: _weight,
                      onChanged: (v) => setState(() => _weight = v),
                      onChangeEnd: (v) => _repo.setWeight(v.truncateToDouble()),
                    ),
                  ],
                ),
              ),
              const _Group('Perekaman'),
              JCard(
                child: Column(
                  children: [
                    _ToggleRow(
                      title: 'Jeda otomatis',
                      subtitle: 'Waktu berhenti dihitung saat kamu diam',
                      checked: settings.autoPause,
                      onChanged: _repo.setAutoPause,
                    ),
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 12),
                      child: Divider(height: 1, color: jc.cardLine),
                    ),
                    _ToggleRow(
                      title: 'Layar tetap menyala',
                      subtitle: 'Selama merekam, lebih boros baterai',
                      checked: settings.keepScreenOn,
                      onChanged: _repo.setKeepScreenOn,
                    ),
                  ],
                ),
              ),
              const _Group('Tentang'),
              JCard(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      crossAxisAlignment: CrossAxisAlignment.end,
                      children: [
                        const Wordmark(fontSize: 34),
                        Padding(
                          padding: const EdgeInsets.only(left: 6, bottom: 10),
                          child: Text(
                            'versi ${_version ?? ''}',
                            style: context.tt.labelMedium?.copyWith(color: jc.muted),
                          ),
                        ),
                      ],
                    ),
                    Text(
                      'Peta © OpenFreeMap, data © kontributor OpenStreetMap. Font Poppins, Raleway, Kaushan Script & Caveat (SIL Open Font License).',
                      style: context.tt.bodySmall?.copyWith(color: jc.muted),
                    ),
                  ],
                ),
              ),
            ],
          ),
          StatusBarScrim(color: context.cs.surface),
        ],
      ),
    );
  }
}

/// "Berat badan ........ 65 kg", shared with onboarding.
class _WeightHeader extends StatelessWidget {
  const _WeightHeader(this.weight);
  final double weight;

  @override
  Widget build(BuildContext context) => Row(
    crossAxisAlignment: CrossAxisAlignment.end,
    children: [
      Expanded(child: Text('Berat badan', style: context.tt.titleSmall)),
      Text('${weight.truncate()}', style: statStyle(22)),
      Padding(
        padding: const EdgeInsets.only(bottom: 3),
        child: Text(' kg', style: context.tt.labelMedium?.copyWith(color: context.jc.muted)),
      ),
    ],
  );
}

class _WeightSlider extends StatelessWidget {
  const _WeightSlider({required this.value, required this.onChanged, this.onChangeEnd});
  final double value;
  final ValueChanged<double> onChanged;
  final ValueChanged<double>? onChangeEnd;

  @override
  Widget build(BuildContext context) => Semantics(
    label: 'Berat badan ${value.truncate()} kilogram',
    child: Slider(
      value: value.clamp(35, 130),
      min: 35,
      max: 130,
      onChanged: onChanged,
      onChangeEnd: onChangeEnd,
      padding: EdgeInsets.zero,
    ),
  );
}

class _Group extends StatelessWidget {
  const _Group(this.title);
  final String title;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: 24, bottom: 12),
    child: Semantics(header: true, child: Text(title, style: context.tt.titleLarge)),
  );
}

class _ToggleRow extends StatelessWidget {
  const _ToggleRow({required this.title, required this.subtitle, required this.checked, required this.onChanged});
  final String title, subtitle;
  final bool checked;
  final ValueChanged<bool> onChanged;

  @override
  Widget build(BuildContext context) => MergeSemantics(
    // Whole row toggles, so the label is part of the touch target and read with the switch.
    child: InkWell(
      onTap: () => onChanged(!checked),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title, style: context.tt.titleSmall),
                Text(subtitle, style: context.tt.bodySmall?.copyWith(color: context.jc.muted)),
              ],
            ),
          ),
          Switch(value: checked, onChanged: onChanged),
        ],
      ),
    ),
  );
}

/// Shared pieces for the onboarding profile step.
class WeightField extends StatelessWidget {
  const WeightField({super.key, required this.value, required this.onChanged});
  final double value;
  final ValueChanged<double> onChanged;

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      _WeightHeader(value),
      _WeightSlider(value: value, onChanged: onChanged),
    ],
  );
}

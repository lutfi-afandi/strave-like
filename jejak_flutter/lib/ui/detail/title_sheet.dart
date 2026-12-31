import 'package:flutter/material.dart';

import '../../domain/models.dart';
import '../../theme/jejak_colors.dart';
import '../../widgets/brand_text.dart';
import '../../widgets/controls.dart';

const titleMax = 40;

/// Quick picks per activity type, in the casual tone people actually use on Strava.
List<String> _suggestions(ActivityType type) => switch (type) {
  ActivityType.RUN => ['Lari pagi di taman', 'Long run santai', 'Interval biar kencang', 'OTW 70 kg'],
  ActivityType.WALK => ['Jalan pagi di taman', 'Jalan santai sore', 'Keliling komplek', 'OTW 70 kg'],
  ActivityType.RIDE => ['Gowes pagi', 'Gowes santai sore', 'Bike to work', 'Nanjak terus'],
  ActivityType.TREADMILL => ['Treadmill pagi', 'Jalan cepat di gym', 'Lari di tempat', 'OTW 70 kg'],
};

/// Bottom sheet to name an activity. Opens with the current title selected, so typing replaces it.
/// Saving an empty field restores the automatic title. Resolves to the new title, or null if dismissed.
Future<String?> showTitleSheet(
  BuildContext context, {
  required String current,
  required String defaultTitle,
  required ActivityType type,
  required String prompt,
}) => showModalBottomSheet<String>(
  context: context,
  isScrollControlled: true,
  showDragHandle: true,
  useSafeArea: true,
  builder: (_) => _TitleSheet(current: current, defaultTitle: defaultTitle, type: type, prompt: prompt),
);

class _TitleSheet extends StatefulWidget {
  const _TitleSheet({required this.current, required this.defaultTitle, required this.type, required this.prompt});
  final String current, defaultTitle, prompt;
  final ActivityType type;

  @override
  State<_TitleSheet> createState() => _TitleSheetState();
}

class _TitleSheetState extends State<_TitleSheet> {
  late final _field = TextEditingController(text: widget.current)
    ..selection = TextSelection(baseOffset: 0, extentOffset: widget.current.length);

  @override
  void initState() {
    super.initState();
    _field.addListener(() => setState(() {}));
  }

  @override
  void dispose() {
    _field.dispose();
    super.dispose();
  }

  void _save() {
    final t = _field.text.trim();
    Navigator.of(context).pop(t.isEmpty ? widget.defaultTitle : t);
  }

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(24, 0, 24, 16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: [
            Semantics(header: true, child: ScriptText(widget.prompt, fontSize: 32, gradient: brandGradient(context))),
            Text('Kosongkan untuk memakai judul otomatis.', style: context.tt.bodySmall?.copyWith(color: jc.muted)),
            const SizedBox(height: 16),
            TextField(
              controller: _field,
              autofocus: true,
              maxLength: titleMax,
              textCapitalization: TextCapitalization.sentences,
              textInputAction: TextInputAction.done,
              onSubmitted: (_) => _save(),
              decoration: InputDecoration(
                labelText: 'Judul aktivitas',
                hintText: widget.defaultTitle,
                counterText: '',
                helperText: '${_field.text.length}/$titleMax',
              ),
            ),
            const SizedBox(height: 4),
            Text('Atau pilih cepat', style: context.tt.labelMedium?.copyWith(color: jc.muted)),
            const SizedBox(height: 4),
            Wrap(
              spacing: 8,
              children: [
                for (final s in _suggestions(widget.type))
                  ActionChip(
                    label: Text(s),
                    // Compose SuggestionChip: 32 dp tall, labelLarge text.
                    labelStyle: context.tt.labelLarge,
                    padding: const EdgeInsets.symmetric(horizontal: 4),
                    visualDensity: const VisualDensity(vertical: -2),
                    backgroundColor: jc.card,
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                      side: BorderSide(color: context.cs.outlineVariant),
                    ),
                    onPressed: () => _field.value = TextEditingValue(
                      text: s,
                      selection: TextSelection.collapsed(offset: s.length),
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 20),
            InkButton('Simpan judul', onPressed: _save),
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: SizedBox(
                width: double.infinity,
                child: TextButton(
                  onPressed: () => Navigator.of(context).pop(),
                  child: Text('Nanti saja', style: TextStyle(color: jc.muted)),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

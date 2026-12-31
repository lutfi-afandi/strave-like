import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../theme/jejak_colors.dart';
import '../../widgets/brand_text.dart';
import '../../widgets/controls.dart';

/// Treadmill: asks for the distance the treadmill showed, in km. The field starts with the step
/// estimate (empty without a step counter). Resolves to metres, or null if skipped.
Future<double?> showDistanceSheet(BuildContext context, {required double estimateM, required String prompt}) =>
    showModalBottomSheet<double>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      useSafeArea: true,
      builder: (_) => _DistanceSheet(estimateM: estimateM, prompt: prompt),
    );

class _DistanceSheet extends StatefulWidget {
  const _DistanceSheet({required this.estimateM, required this.prompt});
  final double estimateM;
  final String prompt;

  @override
  State<_DistanceSheet> createState() => _DistanceSheetState();
}

class _DistanceSheetState extends State<_DistanceSheet> {
  late final _field = () {
    final text = widget.estimateM > 0 ? (widget.estimateM / 1000).toStringAsFixed(2) : '';
    return TextEditingController(text: text)..selection = TextSelection(baseOffset: 0, extentOffset: text.length);
  }();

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

  /// Accepts a comma as the decimal separator, as Indonesian keyboards type it.
  double? get _km {
    final v = double.tryParse(_field.text.trim().replaceAll(',', '.'));
    return v != null && v > 0 && v <= 100 ? v : null;
  }

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final km = _km;
    final estimated = widget.estimateM > 0;
    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(24, 0, 24, 16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: [
            Semantics(header: true, child: ScriptText(widget.prompt, fontSize: 32, gradient: brandGradient(context))),
            Text(
              estimated
                  ? 'Samakan dengan layar treadmill. Jejak memakainya untuk menyesuaikan panjang langkahmu, jadi lain kali lebih pas.'
                  : 'HP ini tidak menghitung langkah, jadi masukkan jarak dari layar treadmill.',
              style: context.tt.bodySmall?.copyWith(color: jc.muted),
            ),
            const SizedBox(height: 16),
            TextField(
              controller: _field,
              autofocus: true,
              keyboardType: const TextInputType.numberWithOptions(decimal: true),
              inputFormatters: [FilteringTextInputFormatter.allow(RegExp(r'[0-9.,]'))],
              textInputAction: TextInputAction.done,
              onSubmitted: (_) {
                if (km != null) Navigator.of(context).pop(km * 1000);
              },
              decoration: InputDecoration(
                labelText: 'Jarak di treadmill',
                hintText: 'mis. 3,20',
                suffixText: 'km',
                helperText: estimated
                    ? 'Perkiraan dari langkah: ${(widget.estimateM / 1000).toStringAsFixed(2)} km'
                    : null,
              ),
            ),
            const SizedBox(height: 20),
            InkButton('Simpan jarak', onPressed: km == null ? null : () => Navigator.of(context).pop(km * 1000)),
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: SizedBox(
                width: double.infinity,
                child: TextButton(
                  onPressed: () => Navigator.of(context).pop(),
                  child: Text(estimated ? 'Pakai perkiraan' : 'Lewati', style: TextStyle(color: jc.muted)),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

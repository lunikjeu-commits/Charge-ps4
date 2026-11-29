import 'package:flutter/material.dart';
import 'battery_service.dart';

Future<bool?> dialogueManette(BuildContext context, Manette m) {
  final ctrl = TextEditingController(text: m.nom);
  var principale = m.principale;
  return showDialog<bool>(
    context: context,
    builder: (_) => StatefulBuilder(
      builder: (ctx, setS) => AlertDialog(
        title: const Text('Ma manette'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(
            controller: ctrl,
            maxLength: 24,
            decoration: InputDecoration(labelText: 'Nom', hintText: m.origine),
          ),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            value: principale,
            onChanged: (v) => setS(() => principale = v),
            title: const Text('Manette principale'),
            subtitle: const Text('Prioritaire si une autre manette se connecte'),
          ),
        ]),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false), child: const Text('Annuler')),
          FilledButton(
            onPressed: () async {
              await BatteryService.enregistrer(m.desc, ctrl.text, principale);
              if (ctx.mounted) Navigator.pop(ctx, true);
            },
            child: const Text('Enregistrer'),
          ),
        ],
      ),
    ),
  );
}

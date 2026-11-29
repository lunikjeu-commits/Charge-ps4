import 'package:flutter/material.dart';
import 'battery_service.dart';

const _couleurs = [
  Color(0xFF0000FF), Color(0xFFFF0000), Color(0xFF00FF00),
  Color(0xFFFFFFFF), Color(0xFF8000FF),
];

class ReglagesPage extends StatefulWidget {
  const ReglagesPage({super.key});

  @override
  State<ReglagesPage> createState() => _ReglagesPageState();
}

class _ReglagesPageState extends State<ReglagesPage> {
  Reglages? _r;
  bool _ledOk = false;

  @override
  void initState() {
    super.initState();
    BatteryService.lireReglages().then((r) {
      if (mounted) setState(() => _r = r);
    });
    BatteryService.lire().then((l) {
      if (mounted) setState(() => _ledOk = l.any((m) => m.led));
    });
  }

  Future<void> _sauver() => BatteryService.ecrireReglages(_r!);

  Future<void> _auto(bool v) async {
    setState(() => _r!.auto = v);
    await _sauver();
    if (v) {
      await BatteryService.demarrerSuivi();
    } else {
      await BatteryService.arreterSuivi();
    }
  }

  @override
  Widget build(BuildContext context) {
    final r = _r;
    return Scaffold(
      backgroundColor: const Color(0xFF0B1426),
      appBar: AppBar(title: const Text('Réglages'), backgroundColor: Colors.transparent),
      body: r == null
          ? const Center(child: CircularProgressIndicator())
          : ListView(padding: const EdgeInsets.all(12), children: [
              SwitchListTile(
                value: r.auto,
                onChanged: _auto,
                title: const Text('Suivi automatique'),
                subtitle: const Text(
                    'Démarre avec le téléphone. L\'icône et le % apparaissent dès que la manette se connecte.'),
              ),
              ListTile(
                title: Text('Alerte batterie faible : ${r.seuil1} %'),
                subtitle: Slider(
                  min: 15, max: 50, divisions: 7,
                  value: r.seuil1.toDouble(),
                  onChanged: (v) => setState(() => r.seuil1 = v.round()),
                  onChangeEnd: (_) => _sauver(),
                ),
              ),
              ListTile(
                title: Text('Alerte critique : ${r.seuil2} %'),
                subtitle: Slider(
                  min: 5, max: 14, divisions: 9,
                  value: r.seuil2.toDouble(),
                  onChanged: (v) => setState(() => r.seuil2 = v.round()),
                  onChangeEnd: (_) => _sauver(),
                ),
              ),
              const Divider(height: 32),
              SwitchListTile(
                value: r.ledPerso,
                onChanged: (v) {
                  setState(() => r.ledPerso = v);
                  _sauver();
                },
                title: const Text('Personnaliser la barre LED'),
                subtitle: Text(_ledOk
                    ? 'Luminosité et couleur de la barre'
                    : 'Aucune manette compatible détectée (Android 12 minimum, manette connectée en Bluetooth)'),
              ),
              if (r.ledPerso) ...[
                ListTile(
                  title: Text(r.ledPct == 0 ? 'Luminosité : éteinte' : 'Luminosité : ${r.ledPct} %'),
                  subtitle: Slider(
                    min: 0, max: 100, divisions: 10,
                    value: r.ledPct.toDouble(),
                    onChanged: (v) => setState(() => r.ledPct = v.round()),
                    onChangeEnd: (_) => _sauver(),
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      for (var i = 0; i < _couleurs.length; i++)
                        GestureDetector(
                          onTap: () {
                            setState(() => r.ledCouleur = i);
                            _sauver();
                          },
                          child: Container(
                            width: 44, height: 44,
                            decoration: BoxDecoration(
                              color: _couleurs[i],
                              shape: BoxShape.circle,
                              border: Border.all(
                                color: r.ledCouleur == i ? Colors.white : Colors.white24,
                                width: r.ledCouleur == i ? 3 : 1,
                              ),
                            ),
                          ),
                        ),
                    ],
                  ),
                ),
              ],
            ]),
    );
  }
}

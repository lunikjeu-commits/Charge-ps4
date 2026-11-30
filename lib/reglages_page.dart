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

  void _msg(String? t) {
    if (t != null && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(t)));
    }
  }

  Future<void> _auto(bool v) async {
    setState(() => _r!.auto = v);
    await _sauver();
    if (v) {
      await BatteryService.demarrerSuivi();
    } else {
      await BatteryService.arreterSuivi();
    }
  }

  Future<void> _exporter() async {
    final s = await BatteryService.exporter();
    _msg(s == 'ok' ? 'Sauvegarde enregistrée' : s == 'erreur' ? 'Échec de la sauvegarde' : null);
  }

  Future<void> _importer() async {
    final s = await BatteryService.importer();
    if (s == 'ok') {
      final r = await BatteryService.lireReglages();
      if (r.auto) {
        await BatteryService.demarrerSuivi();
      } else {
        await BatteryService.arreterSuivi();
      }
      if (mounted) setState(() => _r = r);
    }
    _msg(s == 'ok' ? 'Sauvegarde restaurée' : s == 'erreur' ? 'Fichier de sauvegarde invalide' : null);
  }

  Future<void> _reinitialiser() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Réinitialiser l\'apprentissage ?'),
        content: const Text(
            'Les vitesses de décharge et de charge apprises sont effacées, ainsi que la session en cours. L\'estimation repart de la base : 8 h de jeu, charge en 2 h 30.'),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false), child: const Text('Annuler')),
          FilledButton(
              onPressed: () => Navigator.pop(ctx, true), child: const Text('Réinitialiser')),
        ],
      ),
    );
    if (ok != true) return;
    await BatteryService.reinitialiserApprentissage();
    _msg('Apprentissage réinitialisé');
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
                value: r.ledAlerte,
                onChanged: (v) {
                  setState(() => r.ledAlerte = v);
                  _sauver();
                },
                title: const Text('LED rouge sous le seuil critique'),
                subtitle: Text(_ledOk
                    ? 'La barre passe au rouge, même si elle est éteinte ou atténuée'
                    : 'Aucune manette compatible détectée (Android 12 minimum, manette connectée en Bluetooth)'),
              ),
              SwitchListTile(
                value: r.ledClignote,
                onChanged: r.ledAlerte
                    ? (v) {
                        setState(() => r.ledClignote = v);
                        _sauver();
                      }
                    : null,
                title: const Text('Rouge clignotant'),
                subtitle: const Text('Clignote au lieu de rester fixe'),
              ),
              SwitchListTile(
                value: r.ledPerso,
                onChanged: (v) {
                  setState(() => r.ledPerso = v);
                  _sauver();
                },
                title: const Text('Personnaliser la barre LED'),
                subtitle: const Text('Luminosité et couleur de la barre'),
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
              const Divider(height: 32),
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16),
                child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  const Text('Sauvegarde',
                      style: TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
                  const SizedBox(height: 4),
                  Text('Réglages, noms des manettes et manette principale (sans l\'apprentissage).',
                      style: TextStyle(fontSize: 13, color: Colors.white.withOpacity(0.6))),
                  const SizedBox(height: 12),
                  OutlinedButton.icon(
                    onPressed: _exporter,
                    icon: const Icon(Icons.save_alt_rounded),
                    label: const Text('Enregistrer une sauvegarde'),
                  ),
                  const SizedBox(height: 8),
                  OutlinedButton.icon(
                    onPressed: _importer,
                    icon: const Icon(Icons.settings_backup_restore_rounded),
                    label: const Text('Restaurer une sauvegarde'),
                  ),
                ]),
              ),
              const Divider(height: 32),
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16),
                child: OutlinedButton.icon(
                  onPressed: _reinitialiser,
                  icon: const Icon(Icons.restart_alt_rounded),
                  label: const Text('Réinitialiser l\'apprentissage'),
                ),
              ),
            ]),
    );
  }
}

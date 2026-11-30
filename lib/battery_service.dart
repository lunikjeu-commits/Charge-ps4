import 'package:flutter/services.dart';

class Manette {
  final String desc, nom, origine;
  final bool principale, supporte, led;
  final int niveau; // -1 = inconnu
  final int statut; // 1 = en charge, 4 = pleine

  const Manette(this.desc, this.nom, this.origine, this.principale, this.niveau,
      this.statut, this.supporte, this.led);

  bool get enCharge => statut == 1;
  bool get pleine => statut == 4;
}

class Reglages {
  int seuil1, seuil2, ledPct, ledCouleur;
  bool auto, ledPerso, ledAlerte, ledClignote;
  Reglages(this.seuil1, this.seuil2, this.auto, this.ledPerso, this.ledPct,
      this.ledCouleur, this.ledAlerte, this.ledClignote);
}

class Historique {
  final List<List<int>> points; // [temps_ms, niveau]
  final int? reste; // minutes (avant 100 % en charge, de jeu sinon)
  const Historique(this.points, this.reste);
}

class BatteryService {
  static const _canal = MethodChannel('lc/manette');

  static Future<List<Manette>> lire() async {
    try {
      final r = await _canal.invokeMethod<List<dynamic>>('getControllers') ?? [];
      return r.map((e) {
        final m = Map<String, dynamic>.from(e as Map);
        return Manette(
          m['desc'] as String? ?? '',
          m['name'] as String? ?? 'Manette',
          m['origine'] as String? ?? '',
          m['principale'] as bool? ?? false,
          m['level'] as int? ?? -1,
          m['status'] as int? ?? 0,
          m['supported'] as bool? ?? false,
          m['led'] as bool? ?? false,
        );
      }).toList();
    } catch (_) {
      return [];
    }
  }

  static Future<void> demarrerSuivi() async {
    try {
      await _canal.invokeMethod('startService');
    } catch (_) {}
  }

  static Future<void> arreterSuivi() async {
    try {
      await _canal.invokeMethod('stopService');
    } catch (_) {}
  }

  static Future<Reglages> lireReglages() async {
    try {
      final m = Map<String, dynamic>.from(await _canal.invokeMethod('getReglages') as Map);
      return Reglages(m['seuil1'] as int, m['seuil2'] as int, m['auto'] as bool,
          m['ledPerso'] as bool, m['ledPct'] as int, m['ledCouleur'] as int,
          m['ledAlerte'] as bool, m['ledClignote'] as bool);
    } catch (_) {
      return Reglages(20, 10, true, false, 30, 0, true, true);
    }
  }

  static Future<void> ecrireReglages(Reglages r) async {
    try {
      await _canal.invokeMethod('setReglages', {
        'seuil1': r.seuil1,
        'seuil2': r.seuil2,
        'auto': r.auto,
        'ledPerso': r.ledPerso,
        'ledPct': r.ledPct,
        'ledCouleur': r.ledCouleur,
        'ledAlerte': r.ledAlerte,
        'ledClignote': r.ledClignote,
      });
    } catch (_) {}
  }

  static Future<void> enregistrer(String desc, String nom, bool principale) async {
    try {
      await _canal.invokeMethod(
          'setManette', {'desc': desc, 'nom': nom, 'principale': principale});
    } catch (_) {}
  }

  static Future<void> reinitialiserApprentissage() async {
    try {
      await _canal.invokeMethod('resetApprentissage');
    } catch (_) {}
  }

  // Sauvegarde : renvoie 'ok', 'annule' ou 'erreur'
  static Future<String> exporter() async {
    try {
      return await _canal.invokeMethod<String>('exporter') ?? 'erreur';
    } catch (_) {
      return 'erreur';
    }
  }

  static Future<String> importer() async {
    try {
      return await _canal.invokeMethod<String>('importer') ?? 'erreur';
    } catch (_) {
      return 'erreur';
    }
  }

  static Future<Historique> lireHistorique() async {
    try {
      final m = Map<String, dynamic>.from(await _canal.invokeMethod('getHistorique') as Map);
      final pts = (m['points'] as List)
          .map((e) => (e as List).map((x) => (x as num).toInt()).toList())
          .toList();
      return Historique(pts, m['reste'] as int?);
    } catch (_) {
      return const Historique([], null);
    }
  }
}

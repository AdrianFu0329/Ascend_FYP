import 'dart:convert';
import 'dart:math' as math;

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart' show rootBundle;

/// Malaysian sports venues from Overture Maps, bundled with the app
/// (shared/data/sports_venues_my.json, built by
/// tool/build_sports_venues.py) and searched on the phone: no API key, no
/// server, works offline.
class VenueIndex {
  static const String assetPath = 'shared/data/sports_venues_my.json';
  static Future<VenueIndex>? _loading;

  final List<_Venue> _venues;
  VenueIndex._(this._venues);

  /// The shared index, loaded on first use. Parsing runs off the UI thread.
  static Future<VenueIndex> instance() => _loading ??= _load();

  /// An index over an already-loaded data file (used by tests).
  @visibleForTesting
  factory VenueIndex.fromJson(String raw) => VenueIndex._(_parse(raw));

  static Future<VenueIndex> _load() async {
    final raw = await rootBundle.loadString(assetPath);
    final venues = await compute(_parse, raw);
    return VenueIndex._(venues);
  }

  /// Up to [limit] labels such as "Arena Badminton Puchong, Puchong,
  /// Selangor, Malaysia" whose name has a word starting with every word of
  /// [query]. Names starting with the query come first; ties go to the
  /// nearest when [lat]/[lon] are known.
  List<String> search(String query, {double? lat, double? lon, int limit = 5}) {
    final words = _words(query);
    if (words.isEmpty) return const [];
    final whole = words.join(' ');

    final hits = <(_Venue, int, double)>[];
    for (final v in _venues) {
      if (!words.every((w) => v.words.any((nw) => nw.startsWith(w)))) continue;
      final rank = v.key.startsWith(whole) ? 0 : 1;
      final dist = (lat != null && lon != null)
          ? _km(lat, lon, v.lat, v.lon)
          : 0.0;
      hits.add((v, rank, dist));
    }
    hits.sort((a, b) {
      final byRank = a.$2.compareTo(b.$2);
      return byRank != 0 ? byRank : a.$3.compareTo(b.$3);
    });
    return [for (final h in hits.take(limit)) h.$1.label];
  }

  static List<_Venue> _parse(String raw) {
    final data = jsonDecode(raw) as Map<String, dynamic>;
    return [
      for (final p in data['places'] as List)
        _Venue(
          name: p[0] as String,
          lat: (p[2] as num).toDouble(),
          lon: (p[3] as num).toDouble(),
          town: p[4] as String,
          state: p[5] as String,
        ),
    ];
  }

  /// Lower-case words with accents and punctuation removed.
  static List<String> _words(String s) => s
      .toLowerCase()
      .replaceAll(RegExp(r"[’'`]"), '')
      .split(RegExp(r'[^a-z0-9]+'))
      .where((w) => w.isNotEmpty)
      .toList();

  static double _km(double lat1, double lon1, double lat2, double lon2) {
    const r = 6371.0;
    final dLat = (lat2 - lat1) * math.pi / 180;
    final dLon = (lon2 - lon1) * math.pi / 180;
    final a = math.pow(math.sin(dLat / 2), 2) +
        math.cos(lat1 * math.pi / 180) *
            math.cos(lat2 * math.pi / 180) *
            math.pow(math.sin(dLon / 2), 2);
    return 2 * r * math.asin(math.sqrt(a));
  }
}

class _Venue {
  final double lat, lon;
  final String label;
  final String key; // normalised name, for "starts with" ranking
  final List<String> words;

  _Venue({
    required String name,
    required this.lat,
    required this.lon,
    required String town,
    required String state,
  })  : label = [name, town, state, 'Malaysia']
            .where((s) => s.isNotEmpty)
            .toSet() // a town named like its state appears once
            .join(', '),
        key = VenueIndex._words(name).join(' '),
        words = VenueIndex._words(name);
}

import 'dart:convert';

import 'package:ascend_fyp/location/service/venue_index.dart';
import 'package:ascend_fyp/network/network_utils.dart';
import 'package:flutter/foundation.dart';

/// Free place search with no API key, replacing Google Places Autocomplete.
/// It combines two open sources:
///  * sports venues from Overture Maps, bundled with the app and searched
///    on the phone ([VenueIndex]); and
///  * everything else (streets, towns, parks, landmarks) from OpenStreetMap
///    through Photon (https://photon.komoot.io).
///
/// Photon's public server is community-run and asks for fair use: callers
/// should debounce typing (see SetLocationScreen) and stay well under one
/// request a second per user. To scale up, run your own Photon server and
/// point [baseUrl] at it.
///
/// Attribution required by both sources is shown under the results in
/// SetLocationScreen ([attribution]).
class PlaceSearch {
  static const String baseUrl = 'https://photon.komoot.io';
  static const String attribution =
      'Search data © OpenStreetMap contributors, Overture Maps Foundation';
  static const Map<String, String> _headers = {
    'User-Agent': 'AscendApp/1.0 (Flutter)',
    'Accept': 'application/json',
  };

  /// Up to [limit] place labels for [query]: matching sports venues first,
  /// then Photon's results, without repeats. If one source fails, the other
  /// still answers. When [lat] and [lon] are given, nearby places rank first.
  static Future<List<String>> search(
    String query, {
    double? lat,
    double? lon,
    int limit = 8,
  }) async {
    if (query.trim().length < 3) return const [];
    final results = await Future.wait([
      _venues(query, lat: lat, lon: lon),
      _photon(query, lat: lat, lon: lon, limit: limit),
    ]);

    final seen = <String>{};
    final merged = <String>[];
    for (final label in results.expand((r) => r)) {
      final name = label.split(',').first.trim().toLowerCase();
      if (seen.add(name)) merged.add(label);
      if (merged.length == limit) break;
    }
    return merged;
  }

  static Future<List<String>> _venues(String query,
      {double? lat, double? lon}) async {
    try {
      final index = await VenueIndex.instance();
      return index.search(query, lat: lat, lon: lon, limit: 5);
    } catch (e) {
      debugPrint('Venue search failed: $e');
      return const [];
    }
  }

  static Future<List<String>> _photon(
    String query, {
    double? lat,
    double? lon,
    int limit = 8,
  }) async {
    final q = query.trim();
    if (q.length < 3) return const [];

    final uri = Uri.parse('$baseUrl/api/').replace(queryParameters: {
      'q': q,
      'limit': '$limit',
      'lang': 'en',
      if (lat != null && lon != null) 'lat': lat.toStringAsFixed(4),
      if (lat != null && lon != null) 'lon': lon.toStringAsFixed(4),
    });

    try {
      final body = await NetworkUtils.fetchUri(uri, headers: _headers);
      if (body == null) return const [];

      final features = (jsonDecode(body)['features'] as List?) ?? const [];
      final labels = <String>{}; // a set: OSM often has duplicates
      for (final f in features) {
        final label = _label((f as Map)['properties'] as Map? ?? const {});
        if (label != null) labels.add(label);
      }
      return labels.toList();
    } catch (e) {
      debugPrint('Photon search failed: $e');
      return const [];
    }
  }

  /// "Name, District, City, State, Country", skipping blanks and repeats.
  /// The country is always last, which SetLocationScreen relies on.
  static String? _label(Map p) {
    final street =
        [p['street'], p['housenumber']].whereType<String>().join(' ').trim();
    final name = (p['name'] as String?) ??
        (street.isNotEmpty ? street : null) ??
        p['city'] as String? ??
        p['state'] as String?;
    if (name == null) return null;

    final parts = <String>[name];
    for (final part in [
      p['district'] ?? p['locality'],
      p['city'],
      p['state'],
      p['country'],
    ]) {
      if (part is String && part.isNotEmpty && !parts.contains(part)) {
        parts.add(part);
      }
    }
    return parts.join(', ');
  }
}

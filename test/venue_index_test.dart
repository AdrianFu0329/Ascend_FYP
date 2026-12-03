import 'dart:convert';

import 'package:ascend_fyp/location/service/venue_index.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  // [name, category index, lat, lon, town, state]
  final index = VenueIndex.fromJson(jsonEncode({
    'categories': ['badminton_court', 'gym'],
    'places': [
      ['Arena Badminton Puchong', 0, 3.0333, 101.6167, 'Puchong', 'Selangor'],
      ['Badminton Hall Kuching', 0, 1.5535, 110.3593, 'Kuching', 'Sarawak'],
      ['Puchong Badminton Centre', 0, 3.0200, 101.6200, 'Puchong', 'Selangor'],
      ["Fitness First Mid Valley", 1, 3.1179, 101.6772, '', 'Kuala Lumpur'],
      ['Kuala Lumpur Gym', 1, 3.1390, 101.6869, 'Kuala Lumpur', 'Kuala Lumpur'],
    ],
  }));

  test('every query word must start a word in the name', () {
    expect(index.search('badm puch'), [
      'Arena Badminton Puchong, Puchong, Selangor, Malaysia',
      'Puchong Badminton Centre, Puchong, Selangor, Malaysia',
    ]);
    expect(index.search('minton'), isEmpty);
  });

  test('names starting with the query rank first', () {
    expect(index.search('puchong badminton').first,
        'Puchong Badminton Centre, Puchong, Selangor, Malaysia');
  });

  test('nearer venues rank first among equals', () {
    final nearKuching = index.search('badminton', lat: 1.55, lon: 110.35);
    expect(nearKuching.first, startsWith('Badminton Hall Kuching'));
  });

  test('labels skip a blank town and repeat a place name only once', () {
    expect(index.search('fitness'),
        ['Fitness First Mid Valley, Kuala Lumpur, Malaysia']);
    expect(index.search('kuala lumpur gym'),
        ['Kuala Lumpur Gym, Kuala Lumpur, Malaysia']);
  });

  test('case and punctuation are ignored', () {
    expect(index.search('FITNESS-first'), hasLength(1));
  });
}

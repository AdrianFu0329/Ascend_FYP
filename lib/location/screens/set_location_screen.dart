import 'dart:async';

import 'package:ascend_fyp/location/service/Geolocation.dart';
import 'package:ascend_fyp/location/service/place_search.dart';
import 'package:ascend_fyp/location/widgets/location_list_tile.dart';
import 'package:flutter/material.dart';
import 'package:geolocator/geolocator.dart';

class SetLocationScreen extends StatefulWidget {
  final bool enableCurrentLocation;
  const SetLocationScreen({
    super.key,
    required this.enableCurrentLocation,
  });

  @override
  State<SetLocationScreen> createState() => _SetLocationScreenState();
}

class _SetLocationScreenState extends State<SetLocationScreen> {
  Map<String, dynamic> locationData = {};
  TextEditingController locationController = TextEditingController();
  List<String> placePredictions = [];
  GeoLocation geoLocation = GeoLocation();
  bool noResultsFound = false; // Flag to check if no results were found

  // Typing waits this long before searching, to respect Photon's fair use.
  static const Duration _debounce = Duration(milliseconds: 400);
  Timer? _debounceTimer;
  int _searchSeq = 0; // drops answers to queries the user has typed past
  Position? _bias; // last known position, to rank nearby places first

  @override
  void initState() {
    super.initState();
    Geolocator.getLastKnownPosition()
        .then((p) => _bias = p)
        .catchError((_) => null);
  }

  @override
  void dispose() {
    _debounceTimer?.cancel();
    locationController.dispose();
    super.dispose();
  }

  void placeAutocomplete(String query) {
    _debounceTimer?.cancel();
    if (query.trim().length < 3) {
      _searchSeq++;
      setState(() {
        placePredictions = [];
        noResultsFound = false;
      });
      return;
    }
    _debounceTimer = Timer(_debounce, () => _runSearch(query));
  }

  Future<void> _runSearch(String query) async {
    final seq = ++_searchSeq;
    List<String> results;
    try {
      results = await PlaceSearch.search(
        query,
        lat: _bias?.latitude,
        lon: _bias?.longitude,
      );
    } catch (e) {
      debugPrint('Place search failed: $e');
      results = const [];
    }
    if (!mounted || seq != _searchSeq) return;
    setState(() {
      placePredictions = results;
      noResultsFound = results.isEmpty;
    });
  }

  Future<void> selectLocation(String location) async {
    try {
      String? name;
      String? country;
      List<String> parts = location.split(',');

      if (parts.isNotEmpty) {
        name = parts[0].trim();
      }

      if (parts.length > 1) {
        country = parts.last.trim();
      }
      Map<String, dynamic> result = {
        'location': "$name, $country",
      };
      setState(() {
        locationController.text = location;
        locationData = result;
      });
    } catch (e) {
      debugPrint('Error obtaining location details: $e');
    }
  }

  Future<void> getCurrentPosition() async {
    Position position = await geoLocation.getLocation();

    String? address = await GeoLocation()
        .getCityFromCoordinates(position.latitude, position.longitude);

    Map<String, dynamic> result = {
      'location': address,
    };

    setState(() {
      Navigator.pop(context, result);
    });
  }

  @override
  Widget build(BuildContext context) {
    ButtonStyle currentLocationStyle = ButtonStyle(
      textStyle: WidgetStateProperty.all<TextStyle>(
        const TextStyle(
          fontSize: 14,
          fontFamily: 'Merriweather Sans',
          fontWeight: FontWeight.normal,
        ),
      ),
      foregroundColor: WidgetStateProperty.all<Color>(
          const Color.fromRGBO(247, 243, 237, 1)),
      backgroundColor: WidgetStateProperty.all<Color>(
        Theme.of(context).scaffoldBackgroundColor,
      ),
      shape: WidgetStateProperty.all<RoundedRectangleBorder>(
        RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(15.0),
          side: const BorderSide(
              color: Color.fromRGBO(247, 243, 237, 1), width: 1.5),
        ),
      ),
    );

    return Scaffold(
      appBar: AppBar(
        backgroundColor: Theme.of(context).scaffoldBackgroundColor,
        leading: IconButton(
          icon: const Icon(
            Icons.check,
            color: Color.fromRGBO(247, 243, 237, 1),
          ),
          onPressed: () {
            Navigator.pop(context, locationData);
          },
        ),
        title: Text(
          "Set Location",
          style: Theme.of(context).textTheme.bodyMedium,
        ),
      ),
      body: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          children: [
            Form(
              child: TextFormField(
                controller: locationController,
                onChanged: (value) {
                  placeAutocomplete(value);
                },
                textInputAction: TextInputAction.search,
                decoration: InputDecoration(
                  hintText: "Search a location",
                  hintStyle: Theme.of(context).textTheme.titleMedium,
                  prefixIcon: const Padding(
                    padding: EdgeInsets.symmetric(vertical: 12),
                    child: Icon(
                      Icons.location_on,
                      color: Color.fromRGBO(247, 243, 237, 1),
                      size: 20,
                    ),
                  ),
                  focusedBorder: const UnderlineInputBorder(
                    borderSide: BorderSide(
                      color: Color.fromRGBO(247, 243, 237, 1),
                      width: 2.5,
                    ),
                  ),
                ),
                style: Theme.of(context).textTheme.titleMedium,
                cursorColor: const Color.fromRGBO(247, 243, 237, 1),
              ),
            ),
            const SizedBox(height: 24),
            widget.enableCurrentLocation
                ? SizedBox(
                    width: double.infinity,
                    child: ElevatedButton.icon(
                      onPressed: () async {
                        await getCurrentPosition();
                      },
                      style: currentLocationStyle,
                      icon: Image.asset(
                        "lib/assets/images/location_icon.png",
                        width: 18,
                        height: 18,
                      ),
                      label: const Text("Use My Current Location"),
                    ),
                  )
                : Container(),
            const SizedBox(height: 24),
            noResultsFound
                ? Center(
                    child: Text(
                      "Oops! No Results Found...",
                      style: Theme.of(context).textTheme.titleMedium,
                    ),
                  )
                : Expanded(
                    child: ListView.builder(
                      itemCount: placePredictions.length,
                      itemBuilder: (context, index) => LocationListTile(
                        onPress: (selectedLocation) {
                          setState(() {
                            selectLocation(selectedLocation);
                          });
                        },
                        location: placePredictions[index],
                      ),
                    ),
                  ),
            // Attribution required by OpenStreetMap (ODbL) and Overture.
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: Text(
                PlaceSearch.attribution,
                textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.labelSmall,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

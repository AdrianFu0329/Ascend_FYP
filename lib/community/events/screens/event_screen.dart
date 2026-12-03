import 'package:ascend_fyp/database/database_service.dart';
import 'package:ascend_fyp/community/events/screens/create/create_events_screen.dart';
import 'package:ascend_fyp/general%20pages/filter_options_screen.dart';
import 'package:ascend_fyp/community/events/widgets/event_card.dart';
import 'package:ascend_fyp/general%20widgets/loading.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:flutter/material.dart';
import 'package:geolocator/geolocator.dart';

class EventScreen extends StatefulWidget {
  const EventScreen({super.key});

  @override
  State<EventScreen> createState() => _EventScreenState();
}

class _EventScreenState extends State<EventScreen> {
  Future<List<DocumentSnapshot>>? eventsFuture;
  Map<String, bool> filterOptions = {};
  Position? currentPosition;

  @override
  void initState() {
    super.initState();
    getCurrentLocation().then((position) {
      setState(() {
        currentPosition = position;
        eventsFuture = fetchAndSortEvents();
      });
    });
  }

  Future<Position> getCurrentLocation() async {
    return await Geolocator.getCurrentPosition(
        desiredAccuracy: LocationAccuracy.high);
  }

  // Past events are removed by the deleteOutdatedEvents scheduled Cloud
  // Function; clients may no longer delete events they do not own.

  Future<List<DocumentSnapshot>> fetchAndSortEvents() async {
    var eventsSnapshot =
        await FirebaseFirestore.instance.collection('events').get();
    var eventsList = eventsSnapshot.docs;
    return sortEventsByDistance(eventsList);
  }

  void refreshEvents() {
    setState(() {
      eventsFuture = fetchAndSortEvents();
    });
  }

  void modalBottomSheet(Widget screen) async {
    final shouldRefresh = await showModalBottomSheet(
      context: context,
      backgroundColor: Theme.of(context).scaffoldBackgroundColor,
      isScrollControlled: true,
      builder: (context) => screen,
    );

    if (shouldRefresh) {
      refreshEvents();
    }
  }

  void filterEvents() async {
    final selectedFilters = await showModalBottomSheet<Map<String, bool>>(
      context: context,
      backgroundColor: Theme.of(context).scaffoldBackgroundColor,
      isScrollControlled: true,
      builder: (context) =>
          const FilterOptionsScreen(pageTitle: 'Filter Events'),
    );

    if (selectedFilters != null) {
      setState(() {
        filterOptions = selectedFilters;
        eventsFuture = fetchAndSortEvents();
      });
    }
  }

  Stream<QuerySnapshot> getFilteredEventsFromDatabase(
      Map<String, bool> filters) {
    List<String> selectedSports = filters.entries
        .where((entry) => entry.value)
        .map((entry) => entry.key)
        .toList();

    List<String> excludedSports = [
      'Football',
      'Basketball',
      'Tennis',
      'Gym',
      'Jogging',
      'Hiking',
      'Futsal',
      'Badminton',
      'Cycling'
    ];

    if (selectedSports.isEmpty) {
      return getEventsFromDatabase();
    } else if (selectedSports.contains('Other') && selectedSports.length > 1) {
      excludedSports.removeWhere((sport) => selectedSports.contains(sport));
      return FirebaseFirestore.instance
          .collection('events')
          .where('sports', isNotEqualTo: excludedSports)
          .snapshots();
    } else if (selectedSports.contains('Other') && selectedSports.length == 1) {
      return FirebaseFirestore.instance
          .collection('events')
          .where('isOther', isEqualTo: true)
          .snapshots();
    } else {
      return FirebaseFirestore.instance
          .collection('events')
          .where('sports', arrayContainsAny: selectedSports)
          .snapshots();
    }
  }

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      onRefresh: () async {
        refreshEvents();
      },
      backgroundColor: Theme.of(context).cardColor,
      color: Colors.red,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const SizedBox(height: 24),
          Padding(
            padding:
                const EdgeInsets.symmetric(horizontal: 16.0, vertical: 8.0),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                IconButton(
                  onPressed: filterEvents,
                  icon: Row(
                    children: [
                      Text(
                        'Filter Options',
                        style: Theme.of(context).textTheme.bodyMedium,
                      ),
                      const Icon(
                        Icons.filter_alt_rounded,
                        color: Color.fromRGBO(247, 243, 237, 1),
                      ),
                    ],
                  ),
                ),
                IconButton(
                  onPressed: () {
                    modalBottomSheet(const CreateEventsScreen());
                  },
                  icon: const Icon(Icons.add),
                  color: Colors.red,
                  iconSize: 24,
                ),
              ],
            ),
          ),
          Expanded(
            child: FutureBuilder<List<DocumentSnapshot>>(
              future: eventsFuture,
              builder: (context, snapshot) {
                if (snapshot.connectionState == ConnectionState.waiting) {
                  return const Center(
                    child: CustomLoadingAnimation(page: "events"),
                  );
                } else if (snapshot.hasError) {
                  return Center(
                    child: Text('Error: ${snapshot.error}'),
                  );
                } else if (snapshot.hasData && snapshot.data!.isEmpty) {
                  return Center(
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      crossAxisAlignment: CrossAxisAlignment.center,
                      children: [
                        Image.asset(
                          "lib/assets/images/empty_events.png",
                          width: 250,
                          height: 250,
                        ),
                        const SizedBox(height: 8),
                        Text(
                          'No Events Found...',
                          style: Theme.of(context).textTheme.bodyMedium,
                        ),
                      ],
                    ),
                  );
                } else if (snapshot.hasData) {
                  List<DocumentSnapshot> sortedEventsList = snapshot.data!;
                  return ListView.builder(
                    itemCount: sortedEventsList.length,
                    itemBuilder: (BuildContext context, int index) {
                      DocumentSnapshot doc = sortedEventsList[index];
                      Map<String, dynamic> data =
                          doc.data() as Map<String, dynamic>;

                      return Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 16.0),
                        child: EventCard(
                          eventId: data['eventId'],
                          groupId: data['isGroupEvent']
                              ? data['groupId']
                              : "Unknown",
                          userId: data['userId'],
                          eventTitle: data['title'],
                          requestList: List<String>.from(data['requestList']),
                          acceptedList: List<String>.from(data['acceptedList']),
                          attendanceList:
                              List<String>.from(data['attendanceList']),
                          eventDate: data['date'],
                          eventStartTime: data['startTime'],
                          eventEndTime: data['endTime'],
                          eventFees: data['fees'],
                          eventLocation: data['location'],
                          eventSport: data['sports'],
                          posterURL: data['posterURL'],
                          participants: data['participants'],
                          isOther: data['isOther'],
                          isGroupEvent: data['isGroupEvent'],
                          toRefresh: (refresh) {
                            if (refresh) {
                              refreshEvents();
                            }
                          },
                        ),
                      );
                    },
                  );
                } else {
                  return const Center(
                    child: Text('No events at the moment!'),
                  );
                }
              },
            ),
          ),
        ],
      ),
    );
  }
}

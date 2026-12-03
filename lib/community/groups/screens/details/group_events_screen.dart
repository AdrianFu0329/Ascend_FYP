import 'package:ascend_fyp/database/database_service.dart';
import 'package:ascend_fyp/community/groups/screens/create/create_group_events_screen.dart';
import 'package:ascend_fyp/community/events/widgets/event_card.dart';
import 'package:ascend_fyp/general%20widgets/loading.dart';
import 'package:cloud_firestore/cloud_firestore.dart';
import 'package:firebase_auth/firebase_auth.dart';
import 'package:flutter/material.dart';

class GroupEventsScreen extends StatefulWidget {
  final String groupId;
  final String groupSport;
  final List<dynamic> groupMembers;
  final String groupName;
  const GroupEventsScreen({
    super.key,
    required this.groupId,
    required this.groupSport,
    required this.groupMembers,
    required this.groupName,
  });

  @override
  State<GroupEventsScreen> createState() => _GroupEventsScreenState();
}

class _GroupEventsScreenState extends State<GroupEventsScreen> {
  Stream<QuerySnapshot>? eventsStream;
  Map<String, bool> filterOptions = {};

  @override
  void initState() {
    eventsStream = getGroupEventsFromDatabase(widget.groupId);
    super.initState();
  }

  // Past events are removed by the deleteOutdatedEvents scheduled Cloud
  // Function; clients may no longer delete events they do not own.

  Future<void> refreshPosts() async {
    setState(() {
      eventsStream = getGroupEventsFromDatabase(widget.groupId);
    });
  }

  void modalBottomSheet(Widget screen) {
    showModalBottomSheet(
      context: context,
      backgroundColor: Theme.of(context).scaffoldBackgroundColor,
      isScrollControlled: true,
      builder: (context) => screen,
    );
  }

  @override
  Widget build(BuildContext context) {
    final currentUser = FirebaseAuth.instance.currentUser;
    return Scaffold(
      backgroundColor: Theme.of(context).cardColor,
      body: CustomScrollView(
        slivers: [
          SliverToBoxAdapter(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const SizedBox(height: 24),
                Padding(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 16.0, vertical: 0),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.end,
                    children: [
                      (widget.groupMembers.contains(currentUser!.uid))
                          ? IconButton(
                              onPressed: () {
                                modalBottomSheet(
                                  CreateGroupEventsScreen(
                                    groupId: widget.groupId,
                                    groupSport: widget.groupSport,
                                    groupMembers: widget.groupMembers,
                                    groupName: widget.groupName,
                                  ),
                                );
                              },
                              icon: const Icon(Icons.add),
                              color: Colors.red,
                              iconSize: 24,
                            )
                          : Container(),
                    ],
                  ),
                ),
              ],
            ),
          ),
          StreamBuilder<QuerySnapshot>(
            stream: eventsStream,
            builder: (context, snapshot) {
              if (snapshot.connectionState == ConnectionState.waiting) {
                return const SliverFillRemaining(
                  child: Center(
                    child: CustomLoadingAnimation(page: "events"),
                  ),
                );
              } else if (snapshot.hasError) {
                return SliverToBoxAdapter(
                  child: Center(
                    child: Text('Error: ${snapshot.error}'),
                  ),
                );
              } else if (snapshot.hasData && snapshot.data!.docs.isEmpty) {
                return const SliverToBoxAdapter(
                  child: Center(
                    child: Text('No Group Events Found.'),
                  ),
                );
              } else if (snapshot.hasData) {
                List<DocumentSnapshot> eventsList = snapshot.data!.docs;
                return FutureBuilder<List<DocumentSnapshot>>(
                  future: sortEventsByDistance(eventsList),
                  builder: (context, sortedSnapshot) {
                    if (sortedSnapshot.connectionState ==
                        ConnectionState.waiting) {
                      return const SliverFillRemaining(
                        child: Center(
                          child: CustomLoadingAnimation(),
                        ),
                      );
                    } else if (sortedSnapshot.hasError) {
                      return SliverToBoxAdapter(
                        child: Center(
                          child: Text('Error: ${sortedSnapshot.error}'),
                        ),
                      );
                    } else if (sortedSnapshot.hasData) {
                      List<DocumentSnapshot> sortedEventsList =
                          sortedSnapshot.data!;
                      return SliverList(
                        delegate: SliverChildBuilderDelegate(
                          (BuildContext context, int index) {
                            DocumentSnapshot doc = sortedEventsList[index];
                            Map<String, dynamic> data =
                                doc.data() as Map<String, dynamic>;

                            return Padding(
                              padding:
                                  const EdgeInsets.symmetric(horizontal: 16.0),
                              child: EventCard(
                                eventId: data['eventId'],
                                groupId: widget.groupId,
                                userId: data['userId'],
                                eventTitle: data['title'],
                                requestList:
                                    List<String>.from(data['requestList']),
                                acceptedList:
                                    List<String>.from(data['acceptedList']),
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
                                isGroupEvent: true,
                              ),
                            );
                          },
                          childCount: eventsList.length,
                        ),
                      );
                    } else {
                      return const SliverToBoxAdapter(
                        child: Column(
                          children: [
                            SizedBox(height: 16),
                            Center(
                              child: Text('No events at the moment!'),
                            ),
                          ],
                        ),
                      );
                    }
                  },
                );
              } else {
                return const SliverToBoxAdapter(
                  child: Column(
                    children: [
                      SizedBox(height: 16),
                      Center(
                        child: Text('No group events at the moment!'),
                      ),
                    ],
                  ),
                );
              }
            },
          ),
        ],
      ),
    );
  }
}

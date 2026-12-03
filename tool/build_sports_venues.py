#!/usr/bin/env python3
"""Builds shared/data/sports_venues_my.json from Overture Maps (open data).

The app searches this file on the phone, together with Photon (OpenStreetMap)
search, so finding a badminton hall or futsal court needs no API key and no
server. Only sports and recreation venues in Malaysia are kept, which keeps
the file around 1.5 MB.

What is kept:
  * places under Overture's sports_and_recreation taxonomy, plus stadiums and
    arenas, minus entries that are not venues (trainers, instructors,
    playgrounds, water parks)
  * confidence >= --min-confidence (default 0.6), not marked closed
  * not sourced from OpenStreetMap: Photon already searches OpenStreetMap, and
    leaving it out keeps this file free of ODbL share-alike terms
  * one entry per name within about 100 m (Overture has repeats)

Each venue gets its state from Overture's division boundaries, since most
Overture addresses have a town but no state.

    python3 -m venv .venv && .venv/bin/pip install duckdb
    .venv/bin/python tool/build_sports_venues.py                  # latest release
    .venv/bin/python tool/build_sports_venues.py --release 2026-11-18.0

The first run downloads Malaysia's places (about 85 MB, several minutes) into
--cache; later runs reuse it. Overture releases monthly:
https://docs.overturemaps.org/release-calendar/
"""

import argparse
import json
import os
import re
import sys
import urllib.request

BUCKET = 'overturemaps-us-west-2'
MY_BOX = (99.5, 0.8, 119.5, 7.5)  # lon/lat box around Malaysia
# Overture categories under sports_and_recreation that are not places to play.
NOT_VENUES = (
    'fitness_trainer', 'swimming_instructor', 'playground', 'water_park',
    'sports_and_recreation',  # the bare top-level category: too vague
)
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')


def latest_release():
    url = f'https://{BUCKET}.s3.amazonaws.com/?list-type=2&prefix=release/&delimiter=/'
    with urllib.request.urlopen(url, timeout=30) as r:
        releases = re.findall(r'release/([0-9][0-9.-]+)/', r.read().decode())
    if not releases:
        sys.exit('Could not list Overture releases')
    return sorted(releases)[-1]


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--release', help='Overture release, e.g. 2026-11-18.0 (default: latest)')
    ap.add_argument('--min-confidence', type=float, default=0.6)
    ap.add_argument('--cache', default=os.path.join(ROOT, 'build', 'overture'))
    ap.add_argument('--out', default=os.path.join(ROOT, 'shared', 'data', 'sports_venues_my.json'))
    args = ap.parse_args()

    try:
        import duckdb
    except ImportError:
        sys.exit('Needs DuckDB: pip install duckdb')

    release = args.release or latest_release()
    print(f'Overture release {release}')
    os.makedirs(args.cache, exist_ok=True)
    places_file = os.path.join(args.cache, f'my_places_{release}.parquet')
    states_file = os.path.join(args.cache, f'my_states_{release}.parquet')

    db = duckdb.connect()
    db.sql("INSTALL httpfs; LOAD httpfs; INSTALL spatial; LOAD spatial; SET s3_region='us-west-2';")
    s3 = f's3://{BUCKET}/release/{release}'
    xmin, ymin, xmax, ymax = MY_BOX

    if not os.path.exists(places_file):
        print('Downloading Malaysia places (several minutes)...')
        db.sql(f"""COPY (
            SELECT id, names."primary" AS name, taxonomy."primary" AS cat, taxonomy.hierarchy AS hier,
                   confidence, operating_status, addresses[1].locality AS locality,
                   addresses[1].country AS country, list_transform(sources, s -> s.dataset) AS datasets,
                   (bbox.xmin + bbox.xmax) / 2 AS lon, (bbox.ymin + bbox.ymax) / 2 AS lat
            FROM read_parquet('{s3}/theme=places/type=place/*', hive_partitioning = 1)
            WHERE bbox.xmin BETWEEN {xmin} AND {xmax} AND bbox.ymin BETWEEN {ymin} AND {ymax}
        ) TO '{places_file}.part' (FORMAT parquet)""")
        os.replace(places_file + '.part', places_file)  # only a finished download counts

    if not os.path.exists(states_file):
        print('Downloading Malaysia state boundaries...')
        db.sql(f"""COPY (
            SELECT names."primary" AS state, geometry
            FROM read_parquet('{s3}/theme=divisions/type=division_area/*', hive_partitioning = 1)
            WHERE country = 'MY' AND subtype = 'region' AND class = 'land'
              AND bbox.xmin < {xmax} AND bbox.xmax > {xmin} AND bbox.ymin < {ymax} AND bbox.ymax > {ymin}
        ) TO '{states_file}.part' (FORMAT parquet)""")
        os.replace(states_file + '.part', states_file)

    not_venues = ', '.join(f"'{c}'" for c in NOT_VENUES)
    rows = db.sql(f"""
        WITH venues AS (
            SELECT name, cat, confidence, locality, lat, lon
            FROM '{places_file}'
            WHERE country = 'MY' AND name IS NOT NULL AND trim(name) <> ''
              AND (hier[1] = 'sports_and_recreation' OR list_contains(hier, 'stadium_arena'))
              AND cat NOT IN ({not_venues})
              AND coalesce(operating_status, 'open') = 'open'
              AND confidence >= {args.min_confidence}
              AND NOT list_contains(datasets, 'OpenStreetMap')
        ),
        deduped AS (  -- keep the most confident of each name within ~100 m
            SELECT * FROM venues
            QUALIFY row_number() OVER (
                PARTITION BY lower(trim(name)), round(lat, 3), round(lon, 3)
                ORDER BY confidence DESC) = 1
        )
        SELECT d.name, d.cat, round(d.lat, 5), round(d.lon, 5), d.locality,
               (SELECT s.state FROM '{states_file}' s
                WHERE ST_Contains(s.geometry, ST_Point(d.lon, d.lat)) LIMIT 1)
        FROM deduped d
        ORDER BY d.name
    """).fetchall()

    cats = sorted({r[1] for r in rows})
    cat_index = {c: i for i, c in enumerate(cats)}
    data = {
        'version': 1,
        'source': f'Overture Maps Foundation, release {release}',
        'license': 'CDLA-Permissive-2.0 (see shared/data/NOTICE.txt)',
        # Each place: [name, category index, lat, lon, town or "", state or ""]
        'categories': cats,
        'places': [[r[0].strip(), cat_index[r[1]], r[2], r[3], r[4] or '', r[5] or ''] for r in rows],
    }
    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with open(args.out, 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, separators=(',', ':'))
    with_state = sum(1 for r in rows if r[5])
    print(f'Wrote {len(rows)} venues ({with_state} with a state) in {len(cats)} categories '
          f'to {os.path.relpath(args.out, ROOT)} ({os.path.getsize(args.out) / 1e6:.1f} MB)')


if __name__ == '__main__':
    main()

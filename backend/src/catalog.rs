//! The loaded dataset, its spatial index, and the queries the API serves.

use std::cmp::Ordering;
use std::collections::{HashMap, HashSet};
use std::path::Path;

use crate::index::{haversine_m, GeoRect, Point, SpatialIndex};
use crate::model::{Bundle, Difficulty, RouteType, Trail};

/// Path points closer than this to the previously kept one are not indexed. Queries widen their
/// search area by the same amount and then measure against the full path, so results stay exact.
pub const SAMPLE_SPACING_M: f64 = 25.0;

pub struct Catalog {
    pub attribution: String,
    pub trails: Vec<Trail>,
    by_id: HashMap<String, usize>,
    index: SpatialIndex,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Near {
    pub lat: f64,
    pub lng: f64,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Sort {
    Relevance,
    Distance,
    Length,
    ElevationGain,
    Name,
}

/// Same semantics as the Android `TrailFilter`: empty sets and `None` bounds mean "no constraint".
#[derive(Clone, Debug)]
pub struct Filter {
    pub query: String,
    pub difficulties: HashSet<Difficulty>,
    pub route_types: HashSet<RouteType>,
    pub min_length_m: Option<f64>,
    pub max_length_m: Option<f64>,
    pub max_gain_m: Option<f64>,
    pub tags: Vec<String>,
    pub near: Option<Near>,
    pub radius_m: Option<f64>,
    pub sort: Sort,
}

impl Default for Filter {
    fn default() -> Self {
        Filter {
            query: String::new(),
            difficulties: HashSet::new(),
            route_types: HashSet::new(),
            min_length_m: None,
            max_length_m: None,
            max_gain_m: None,
            tags: Vec::new(),
            near: None,
            radius_m: None,
            sort: Sort::Relevance,
        }
    }
}

impl Filter {
    /// Everything except the radius, which needs the distance.
    pub fn matches(&self, t: &Trail) -> bool {
        let q = self.query.trim().to_lowercase();
        (q.is_empty()
            || t.name.to_lowercase().contains(&q)
            || t.region.to_lowercase().contains(&q)
            || t.tags.iter().any(|tag| tag.contains(&q)))
            && (self.difficulties.is_empty() || self.difficulties.contains(&t.difficulty))
            && (self.route_types.is_empty() || self.route_types.contains(&t.route_type))
            && self.min_length_m.is_none_or(|m| t.length_meters >= m)
            && self.max_length_m.is_none_or(|m| t.length_meters <= m)
            && self.max_gain_m.is_none_or(|m| t.elevation_gain_meters <= m)
            && self.tags.iter().all(|tag| t.tags.contains(tag))
    }
}

/// A matched trail and its distance from the query point, when there was one.
pub struct Hit<'a> {
    pub trail: &'a Trail,
    pub distance_m: Option<f64>,
}

impl Catalog {
    pub fn load(path: &Path) -> Result<Catalog, String> {
        let bytes =
            std::fs::read(path).map_err(|e| format!("cannot read {}: {e}", path.display()))?;
        let bundle: Bundle = serde_json::from_slice(&bytes)
            .map_err(|e| format!("cannot parse {}: {e}", path.display()))?;
        Ok(Catalog::new(bundle.attribution, bundle.trails))
    }

    pub fn new(attribution: String, trails: Vec<Trail>) -> Catalog {
        let mut points = Vec::new();
        for (i, t) in trails.iter().enumerate() {
            let id = i as u32;
            points.push(Point {
                lat: t.trailhead.lat,
                lng: t.trailhead.lng,
                id,
            });
            let mut last: Option<(f64, f64)> = None;
            for p in &t.path {
                if last.is_none_or(|(la, ln)| haversine_m(la, ln, p.lat, p.lng) >= SAMPLE_SPACING_M)
                {
                    points.push(Point {
                        lat: p.lat,
                        lng: p.lng,
                        id,
                    });
                    last = Some((p.lat, p.lng));
                }
            }
        }
        let by_id = trails
            .iter()
            .enumerate()
            .map(|(i, t)| (t.id.clone(), i))
            .collect();
        Catalog {
            attribution,
            trails,
            by_id,
            index: SpatialIndex::build(points),
        }
    }

    pub fn indexed_points(&self) -> usize {
        self.index.len()
    }

    pub fn get(&self, id: &str) -> Option<&Trail> {
        self.by_id.get(id).map(|&i| &self.trails[i])
    }

    /// Distance from a point to the closest point of the trail (trailhead or any path point).
    pub fn distance_to_trail(t: &Trail, lat: f64, lng: f64) -> f64 {
        t.path
            .iter()
            .map(|p| haversine_m(lat, lng, p.lat, p.lng))
            .chain(std::iter::once(haversine_m(
                lat,
                lng,
                t.trailhead.lat,
                t.trailhead.lng,
            )))
            .fold(f64::INFINITY, f64::min)
    }

    /// Nearest trails within `radius_m`, by distance to their closest path point.
    pub fn nearby(&self, lat: f64, lng: f64, radius_m: f64, limit: usize) -> Vec<Hit<'_>> {
        let candidates: HashSet<u32> = self
            .index
            .within_radius(lat, lng, radius_m + SAMPLE_SPACING_M)
            .into_iter()
            .map(|(p, _)| p.id)
            .collect();
        let mut hits: Vec<Hit> = candidates
            .into_iter()
            .map(|i| {
                let trail = &self.trails[i as usize];
                Hit {
                    trail,
                    distance_m: Some(Self::distance_to_trail(trail, lat, lng)),
                }
            })
            .filter(|h| h.distance_m.is_some_and(|d| d <= radius_m))
            .collect();
        hits.sort_by(|a, b| {
            cmp_f64(a.distance_m, b.distance_m).then_with(|| a.trail.id.cmp(&b.trail.id))
        });
        hits.truncate(limit);
        hits
    }

    /// Trails with at least one path point (or the trailhead) inside the rectangle, by name.
    pub fn bbox(&self, rect: &GeoRect, limit: usize) -> Vec<Hit<'_>> {
        let candidates: HashSet<u32> = self
            .index
            .within_rect(&rect.grown(SAMPLE_SPACING_M))
            .into_iter()
            .map(|p| p.id)
            .collect();
        let mut hits: Vec<Hit> = candidates
            .into_iter()
            .map(|i| &self.trails[i as usize])
            .filter(|t| {
                rect_has(rect, t.trailhead.lat, t.trailhead.lng)
                    || t.path.iter().any(|p| rect_has(rect, p.lat, p.lng))
            })
            .map(|trail| Hit {
                trail,
                distance_m: None,
            })
            .collect();
        hits.sort_by(|a, b| {
            a.trail
                .name
                .cmp(&b.trail.name)
                .then_with(|| a.trail.id.cmp(&b.trail.id))
        });
        hits.truncate(limit);
        hits
    }

    /// Filtered search; distance (to the trailhead, like the Android app) when `near` is set.
    pub fn search(&self, f: &Filter, limit: usize) -> Vec<Hit<'_>> {
        let mut hits: Vec<Hit> = self
            .trails
            .iter()
            .filter(|t| f.matches(t))
            .map(|trail| Hit {
                trail,
                distance_m: f
                    .near
                    .map(|n| haversine_m(n.lat, n.lng, trail.trailhead.lat, trail.trailhead.lng)),
            })
            .filter(|h| match (f.radius_m, h.distance_m) {
                (Some(r), Some(d)) => d <= r,
                _ => true,
            })
            .collect();
        let by_name = |a: &Hit, b: &Hit| {
            a.trail
                .name
                .cmp(&b.trail.name)
                .then_with(|| a.trail.id.cmp(&b.trail.id))
        };
        match f.sort {
            Sort::Relevance | Sort::Distance if f.near.is_some() => {
                hits.sort_by(|a, b| cmp_f64(a.distance_m, b.distance_m).then_with(|| by_name(a, b)))
            }
            Sort::Relevance | Sort::Distance | Sort::Name => hits.sort_by(by_name),
            Sort::Length => hits.sort_by(|a, b| {
                a.trail
                    .length_meters
                    .total_cmp(&b.trail.length_meters)
                    .then_with(|| by_name(a, b))
            }),
            Sort::ElevationGain => hits.sort_by(|a, b| {
                a.trail
                    .elevation_gain_meters
                    .total_cmp(&b.trail.elevation_gain_meters)
                    .then_with(|| by_name(a, b))
            }),
        }
        hits.truncate(limit);
        hits
    }
}

fn rect_has(rect: &GeoRect, lat: f64, lng: f64) -> bool {
    rect.contains(lat, lng)
}

fn cmp_f64(a: Option<f64>, b: Option<f64>) -> Ordering {
    a.unwrap_or(f64::INFINITY)
        .total_cmp(&b.unwrap_or(f64::INFINITY))
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::model::{ElevationPoint, LatLng};

    fn trail(id: &str, name: &str, lat: f64, lng: f64) -> Trail {
        Trail {
            id: id.into(),
            name: name.into(),
            region: "Test Region, Nowhere".into(),
            summary: String::new(),
            difficulty: Difficulty::Easy,
            route_type: RouteType::Loop,
            length_meters: 5000.0,
            elevation_gain_meters: 100.0,
            min_elevation_meters: 0.0,
            max_elevation_meters: 100.0,
            estimated_minutes: 90,
            trailhead: LatLng { lat, lng },
            // A path running east, about 10 m per 0.0001 degree of longitude near the equator.
            path: (0..200)
                .map(|i| LatLng {
                    lat,
                    lng: lng + i as f64 * 0.0001,
                })
                .collect(),
            elevation_profile: vec![ElevationPoint {
                distance_meters: 0.0,
                elevation_meters: 0.0,
            }],
            tags: vec!["views".into(), "lake".into()],
            source: String::new(),
        }
    }

    fn sample() -> Catalog {
        let mut a = trail("a", "Alder Loop", 1.0, 1.0);
        let mut b = trail("b", "Birch Ridge", 1.0, 1.5);
        b.difficulty = Difficulty::Hard;
        b.route_type = RouteType::OutAndBack;
        b.length_meters = 12_000.0;
        b.elevation_gain_meters = 900.0;
        b.tags = vec!["summit".into()];
        let mut c = trail("c", "Cedar Falls", 3.0, 3.0);
        c.difficulty = Difficulty::Moderate;
        c.length_meters = 8000.0;
        c.elevation_gain_meters = 400.0;
        a.region = "Alder Valley".into();
        Catalog::new(String::new(), vec![a, b, c])
    }

    fn ids<'a>(hits: &[Hit<'a>]) -> Vec<&'a str> {
        hits.iter().map(|h| h.trail.id.as_str()).collect()
    }

    #[test]
    fn empty_filter_returns_all_by_name() {
        let c = sample();
        assert_eq!(ids(&c.search(&Filter::default(), 10)), ["a", "b", "c"]);
        assert_eq!(ids(&c.search(&Filter::default(), 2)), ["a", "b"]);
    }

    #[test]
    fn query_matches_name_region_and_tag_case_insensitively() {
        let c = sample();
        let q = |s: &str| Filter {
            query: s.into(),
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&q("  RIDGE "), 10)), ["b"]);
        assert_eq!(ids(&c.search(&q("valley"), 10)), ["a"]);
        assert_eq!(ids(&c.search(&q("summit"), 10)), ["b"]);
        assert_eq!(ids(&c.search(&q("nothing"), 10)), Vec::<&str>::new());
    }

    #[test]
    fn numeric_and_set_filters() {
        let c = sample();
        let f = Filter {
            min_length_m: Some(6000.0),
            max_length_m: Some(10_000.0),
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&f, 10)), ["c"]);
        let f = Filter {
            max_gain_m: Some(400.0),
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&f, 10)), ["a", "c"]);
        let f = Filter {
            difficulties: [Difficulty::Hard, Difficulty::Moderate].into(),
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&f, 10)), ["b", "c"]);
        let f = Filter {
            route_types: [RouteType::OutAndBack].into(),
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&f, 10)), ["b"]);
        let f = Filter {
            tags: vec!["views".into(), "lake".into()],
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&f, 10)), ["a", "c"]);
    }

    #[test]
    fn near_sorts_by_trailhead_distance_and_radius_limits() {
        let c = sample();
        let near = Some(Near { lat: 1.0, lng: 1.4 });
        let f = Filter {
            near,
            ..Filter::default()
        };
        let hits = c.search(&f, 10);
        assert_eq!(ids(&hits), ["b", "a", "c"]);
        assert!(hits[0].distance_m.unwrap() < hits[1].distance_m.unwrap());
        let f = Filter {
            near,
            radius_m: Some(50_000.0),
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&f, 10)), ["b", "a"]);
        let f = Filter {
            near,
            sort: Sort::Length,
            ..Filter::default()
        };
        assert_eq!(ids(&c.search(&f, 10)), ["a", "c", "b"]);
    }

    #[test]
    fn nearby_uses_closest_path_point_not_trailhead() {
        let c = sample();
        // 0.0100 degrees east of Alder's start is on its path (it runs to lng 1.0199) but 1.1 km from the trailhead.
        let hits = c.nearby(1.0, 1.01, 100.0, 10);
        assert_eq!(ids(&hits), ["a"]);
        assert!(hits[0].distance_m.unwrap() < 1.0);
        let hits = c.nearby(1.0, 1.25, 50_000.0, 10);
        assert_eq!(ids(&hits), ["a", "b"]);
        assert!(c.nearby(1.0, 1.25, 50_000.0, 1).len() == 1);
        assert!(c.nearby(40.0, 100.0, 50_000.0, 10).is_empty());
    }

    #[test]
    fn nearby_matches_brute_force() {
        let c = sample();
        for &(lat, lng, r) in &[
            (1.0, 1.0, 5_000.0),
            (1.002, 1.021, 300.0),
            (2.0, 2.0, 200_000.0),
            (3.001, 3.0, 50.0),
        ] {
            let mut want: Vec<(&str, f64)> = c
                .trails
                .iter()
                .map(|t| (t.id.as_str(), Catalog::distance_to_trail(t, lat, lng)))
                .filter(|(_, d)| *d <= r)
                .collect();
            want.sort_by(|a, b| a.1.total_cmp(&b.1));
            let got: Vec<&str> = ids(&c.nearby(lat, lng, r, 10));
            assert_eq!(
                got,
                want.iter().map(|w| w.0).collect::<Vec<_>>(),
                "{lat},{lng},{r}"
            );
        }
    }

    #[test]
    fn bbox_finds_trails_by_any_point() {
        let c = sample();
        // Only the far end of Alder's path (lng 1.015..1.02) is inside.
        let rect = GeoRect {
            min_lat: 0.99,
            max_lat: 1.01,
            min_lng: 1.015,
            max_lng: 1.03,
        };
        assert_eq!(ids(&c.bbox(&rect, 10)), ["a"]);
        let rect = GeoRect {
            min_lat: 0.0,
            max_lat: 4.0,
            min_lng: 0.0,
            max_lng: 4.0,
        };
        assert_eq!(ids(&c.bbox(&rect, 10)), ["a", "b", "c"]);
        assert_eq!(c.bbox(&rect, 2).len(), 2);
    }

    #[test]
    fn lookup_by_id() {
        let c = sample();
        assert_eq!(c.get("b").unwrap().name, "Birch Ridge");
        assert!(c.get("zzz").is_none());
    }
}
